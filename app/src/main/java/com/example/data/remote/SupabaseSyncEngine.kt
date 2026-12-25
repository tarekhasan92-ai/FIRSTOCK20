package com.example.data.remote

import androidx.room.withTransaction
import com.example.data.local.AppPreferences
import com.example.data.local.BusinessAuditEntity
import com.example.data.local.DealerBlockEntity
import com.example.data.local.DealerRiskAssessmentEntity
import com.example.data.local.DepositEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FirozaDatabase
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.ProductEntity
import com.example.data.local.PurchaseReturnEntity
import com.example.data.local.RetailerApprovalRequestEntity
import com.example.data.local.RetailerEntity
import com.example.data.local.RetailerPaymentEntity
import com.example.data.local.RetailerSalesmanAssignmentEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.StockReceiptEntity
import com.example.data.local.SupplierPaymentEntity
import com.example.data.local.SyncOutboxEntity
import com.example.data.local.UserEntity
import com.example.domain.BusinessInfo
import com.example.domain.CloudSyncStatus
import com.example.i18n.AppLang
import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID

class SupabaseSyncEngine(
    private val db: FirozaDatabase,
    private val prefs: AppPreferences,
    private val transport: CloudSyncTransport?,
    private val snapshotSupplier: suspend () -> JSONObject,
    private val prefsSnapshotSupplier: suspend () -> JSONObject,
    private val onRemoteDataMerged: () -> Unit = {}
) {
    private val engineExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("SupabaseSyncEngine", "Sync coroutine failed", throwable)
    }
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + engineExceptionHandler)
    private val syncMutex = Mutex()

    private val _online = MutableStateFlow(false)
    private val _realtimeConnected = MutableStateFlow(false)
    private val _syncing = MutableStateFlow(false)
    private val _remoteTablesReady = MutableStateFlow<Boolean?>(null)
    private val _liveError = MutableStateFlow<String?>(null)

    private var debouncedPushJob: Job? = null
    private var debouncedPullJob: Job? = null
    private var realtimeHandle: AutoCloseable? = null
    private var fallbackPollJob: Job? = null

    private data class RuntimeFlags(
        val online: Boolean,
        val realtime: Boolean,
        val syncing: Boolean,
        val tablesReady: Boolean?,
        val liveError: String?
    )

    val statusFlow: StateFlow<CloudSyncStatus> = MutableStateFlow(buildInitialStatus()).also { outFlow ->
        val config = transport?.config ?: SupabaseConfig()
        engineScope.launch {
            val runtimeFlow = combine(
                _online,
                _realtimeConnected,
                _syncing,
                _remoteTablesReady,
                _liveError
            ) { online, realtime, syncing, tablesReady, liveErr ->
                RuntimeFlags(online, realtime, syncing, tablesReady, liveErr)
            }
            runCatching {
                combine(
                    runtimeFlow,
                    prefs.autoSyncEnabledFlow,
                    prefs.lastSyncAtFlow,
                    prefs.lastSyncErrorFlow,
                    db.syncOutboxDao().observeCount()
                ) { rt, autoSync, lastSyncAt, storedErr, pendingCount ->
                    CloudSyncStatus(
                        configured = config.isConfigured,
                        supabaseUrl = config.url,
                        maskedKeyPreview = config.maskedKeyPreview,
                        online = rt.online,
                        realtimeConnected = rt.realtime,
                        syncing = rt.syncing,
                        autoSyncEnabled = autoSync,
                        lastSyncAt = lastSyncAt,
                        pendingCount = pendingCount,
                        remoteTablesReady = rt.tablesReady,
                        lastError = rt.liveError ?: storedErr
                    )
                }.collect { status ->
                    outFlow.value = status
                }
            }
        }
    }.asStateFlow()

    private fun buildInitialStatus(): CloudSyncStatus {
        val cfg = transport?.config ?: SupabaseConfig()
        return CloudSyncStatus(
            configured = cfg.isConfigured,
            supabaseUrl = cfg.url,
            maskedKeyPreview = cfg.maskedKeyPreview
        )
    }

    fun setNetworkOnline(isOnline: Boolean) {
        val wasOffline = !_online.value
        _online.value = isOnline
        if (isOnline && wasOffline) {
            scheduleAutoSync("network_regained")
            ensureRealtimeStarted()
        } else if (!isOnline) {
            _realtimeConnected.value = false
        }
    }

    fun startRealtimeAndAutoSync() {
        ensureRealtimeStarted()
        if (fallbackPollJob == null) {
            fallbackPollJob = engineScope.launch {
                while (isActive) {
                    delay(45_000L)
                    if (transport != null &&
                        transport.config.isConfigured &&
                        _online.value &&
                        !_realtimeConnected.value &&
                        prefs.autoSyncEnabledFlow.first()
                    ) {
                        runCatching { syncBidirectional() }
                    }
                }
            }
        }
    }

    private fun ensureRealtimeStarted() {
        val activeTransport = transport ?: return
        if (!activeTransport.config.isConfigured) return
        if (realtimeHandle != null) return
        realtimeHandle = activeTransport.observeRealtimeEvents(
            onStateChanged = { connected ->
                _realtimeConnected.value = connected
            },
            onTableChanged = { _ ->
                scheduleRealtimePull()
            }
        )
    }

    fun scheduleDebouncedPush() {
        if (transport == null || !transport.config.isConfigured) return
        debouncedPushJob?.cancel()
        debouncedPushJob = engineScope.launch {
            delay(500L)
            if (prefs.autoSyncEnabledFlow.first() && (_online.value || transport !is SupabaseHttpTransport)) {
                runCatching { syncBidirectional() }
            }
        }
    }

    private fun scheduleAutoSync(reason: String) {
        if (transport == null || !transport.config.isConfigured) return
        debouncedPushJob?.cancel()
        debouncedPushJob = engineScope.launch {
            delay(350L)
            if (prefs.autoSyncEnabledFlow.first()) {
                runCatching { syncBidirectional() }
            }
        }
    }

    private fun scheduleRealtimePull() {
        if (transport == null || !transport.config.isConfigured) return
        debouncedPullJob?.cancel()
        debouncedPullJob = engineScope.launch {
            delay(450L)
            if (prefs.autoSyncEnabledFlow.first()) {
                runCatching { pullOnly(force = false) }
            }
        }
    }

    suspend fun enqueueDeletes(pairs: List<Pair<String, String>>) {
        if (pairs.isEmpty()) return
        val now = System.currentTimeMillis()
        val items = pairs.distinct().map { (table, recordId) ->
            SyncOutboxEntity(
                id = "${table}_$recordId",
                tableName = table,
                recordId = recordId,
                operation = "delete",
                payloadJson = "",
                createdAt = now
            )
        }
        db.syncOutboxDao().upsertAll(items)
    }

    suspend fun clearOutbox() {
        db.syncOutboxDao().deleteAll()
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        prefs.setAutoSyncEnabled(enabled)
        if (enabled && transport?.config?.isConfigured == true) {
            scheduleAutoSync("enabled")
        }
    }

    suspend fun checkHealth(): RemoteHealthResult {
        val activeTransport = transport ?: return RemoteHealthResult(ok = false, error = "Offline mode")
        val health = activeTransport.checkTablesReady()
        _remoteTablesReady.value = health.ok
        if (!health.ok && health.error != null) {
            _liveError.value = health.error
        } else if (health.ok) {
            _liveError.value = null
        }
        return health
    }

    /**
     * Used during signIn if email is missing locally (new device or freshly created SR).
     */
    suspend fun pullUsersForSignIn() {
        val activeTransport = transport ?: return
        if (!activeTransport.config.isConfigured) return
        syncMutex.withLock {
            runCatching {
                val remoteUsers = parseUsers(activeTransport.fetchTableRows("users"))
                if (remoteUsers.isNotEmpty()) {
                    mergeRemoteUsers(remoteUsers, emptySet())
                }
            }
        }
    }

    suspend fun syncBidirectional(forceFullPush: Boolean = false): Result<Unit> = syncMutex.withLock {
        val activeTransport = transport ?: return Result.failure(IllegalStateException("Cloud transport unavailable"))
        if (!activeTransport.config.isConfigured) {
            val msg = "SUPABASE_ANON_KEY is not configured"
            _liveError.value = msg
            prefs.recordSyncResult(null, msg)
            return Result.failure(IllegalStateException(msg))
        }
        _syncing.value = true
        return try {
            val localEmpty = db.productDao().getAll().isEmpty() && db.retailerDao().getAll().isEmpty()
            val changed = if (localEmpty && !forceFullPush) {
                val pulled = pullLocked(activeTransport, applySettingsUnconditionally = true)
                pulled
            } else {
                pushLocked(activeTransport, forceAll = forceFullPush)
                pullLocked(activeTransport)
            }
            val now = System.currentTimeMillis()
            _remoteTablesReady.value = true
            _liveError.value = null
            prefs.recordSyncResult(now, null)
            if (changed) onRemoteDataMerged()
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message ?: "Cloud sync failed"
            if (msg.contains("PGRST205") || msg.contains("does not exist")) {
                _remoteTablesReady.value = false
            }
            _liveError.value = msg
            prefs.recordSyncResult(null, msg)
            Result.failure(e)
        } finally {
            _syncing.value = false
        }
    }

    suspend fun pushOnly(forceAll: Boolean = true): Result<Unit> = syncMutex.withLock {
        val activeTransport = transport ?: return Result.failure(IllegalStateException("Cloud transport unavailable"))
        if (!activeTransport.config.isConfigured) {
            return Result.failure(IllegalStateException("SUPABASE_ANON_KEY is not configured"))
        }
        _syncing.value = true
        return try {
            pushLocked(activeTransport, forceAll = forceAll)
            val now = System.currentTimeMillis()
            _remoteTablesReady.value = true
            _liveError.value = null
            prefs.recordSyncResult(now, null)
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message ?: "Push to cloud failed"
            if (msg.contains("PGRST205") || msg.contains("does not exist")) {
                _remoteTablesReady.value = false
            }
            _liveError.value = msg
            prefs.recordSyncResult(null, msg)
            Result.failure(e)
        } finally {
            _syncing.value = false
        }
    }

    suspend fun pullOnly(force: Boolean = true): Result<Unit> = syncMutex.withLock {
        val activeTransport = transport ?: return Result.failure(IllegalStateException("Cloud transport unavailable"))
        if (!activeTransport.config.isConfigured) {
            return Result.failure(IllegalStateException("SUPABASE_ANON_KEY is not configured"))
        }
        _syncing.value = true
        return try {
            val changed = pullLocked(activeTransport, applySettingsUnconditionally = force)
            val now = System.currentTimeMillis()
            _remoteTablesReady.value = true
            _liveError.value = null
            prefs.recordSyncResult(now, null)
            if (changed) onRemoteDataMerged()
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message ?: "Pull from cloud failed"
            if (msg.contains("PGRST205") || msg.contains("does not exist")) {
                _remoteTablesReady.value = false
            }
            _liveError.value = msg
            prefs.recordSyncResult(null, msg)
            Result.failure(e)
        } finally {
            _syncing.value = false
        }
    }

    private suspend fun pushLocked(activeTransport: CloudSyncTransport, forceAll: Boolean) {
        // 1. Flush delete tombstones first so removed rows don't get resurrected
        val outboxItems = db.syncOutboxDao().getAll()
        val deleteItems = outboxItems.filter { it.operation == "delete" }
        if (deleteItems.isNotEmpty()) {
            val tombstones = mutableListOf<RemoteTombstone>()
            val deletedOutboxIds = mutableListOf<String>()
            for (item in deleteItems) {
                val spec = SupabaseSchema.TABLE_SPECS_BY_NAME[item.tableName] ?: continue
                activeTransport.deleteRow(spec.name, spec.primaryKey, item.recordId)
                tombstones.add(
                    RemoteTombstone(
                        id = "${spec.name}_${item.recordId}_${item.createdAt}",
                        tableName = spec.name,
                        recordId = item.recordId,
                        deletedAt = item.createdAt
                    )
                )
                deletedOutboxIds.add(item.id)
            }
            if (tombstones.isNotEmpty()) {
                activeTransport.insertDeletedRecords(tombstones)
            }
            if (deletedOutboxIds.isNotEmpty()) {
                db.syncOutboxDao().deleteByIds(deletedOutboxIds)
            }
        }

        // 2. Push changed (or all if forceAll) tables in FK order
        val snapshot = snapshotSupplier()
        val prevHashes = loadTableHashes()
        val newHashes = prevHashes.toMutableMap()

        // Reconcile any email uniqueness collisions on seeded users before pushing users
        reconcileUsersBeforePush(activeTransport, snapshot.optJSONArray("users"))

        for (spec in SupabaseSchema.BUSINESS_TABLES) {
            val rows = snapshot.optJSONArray(spec.name) ?: JSONArray()
            val tableHash = sha256(canonicalJson(rows))
            if ((forceAll || prevHashes[spec.name] != tableHash) && rows.length() > 0) {
                activeTransport.upsertRows(spec.name, spec.conflictColumns, rows)
            }
            newHashes[spec.name] = tableHash
        }

        // 3. Push business_settings if changed or forced
        val prefsObj = prefsSnapshotSupplier()
        val settingsHash = sha256(canonicalJson(prefsObj))
        val localSettingsUpdatedAt = prefs.settingsUpdatedAtFlow.first()
        if (forceAll || prevHashes[SupabaseSchema.TABLE_SETTINGS] != settingsHash) {
            val remoteSettings = runCatching { activeTransport.fetchSettings() }.getOrNull()
            val remoteUpdatedAt = remoteSettings?.optLong("updated_at", 0L) ?: 0L
            if (forceAll || remoteSettings == null || localSettingsUpdatedAt >= remoteUpdatedAt) {
                val row = JSONObject()
                    .put("id", "global")
                    .put("lang", prefsObj.optString("lang", "bn"))
                    .put("overdue_days", prefsObj.optInt("overdue_days", 30))
                    .put("alerts_enabled", prefsObj.optBoolean("alerts_enabled", true))
                    .put("pin_hash", prefsObj.optString("pin_hash", ""))
                    .put("pin_lock_on_launch", prefsObj.optBoolean("pin_lock_on_launch", false))
                    .put("business_info_json", prefsObj.optJSONObject("business_info") ?: JSONObject())
                    .put("updated_at", maxOf(localSettingsUpdatedAt, System.currentTimeMillis()))
                activeTransport.upsertSettings(row)
            }
            newHashes[SupabaseSchema.TABLE_SETTINGS] = settingsHash
        }

        saveTableHashes(newHashes)
    }

    private suspend fun reconcileUsersBeforePush(
        activeTransport: CloudSyncTransport,
        localUsersArr: JSONArray?
    ) {
        if (localUsersArr == null || localUsersArr.length() == 0) return
        val remoteUsersArr = runCatching { activeTransport.fetchTableRows("users") }.getOrNull() ?: return
        if (remoteUsersArr.length() == 0) return

        val remoteByEmail = mutableMapOf<String, UserEntity>()
        for (u in parseUsers(remoteUsersArr)) {
            remoteByEmail[u.email.trim().lowercase()] = u
        }

        val currentUid = prefs.currentUserIdFlow.first()
        val localUsers = db.userDao().getAll()
        var remappedCurrentUid: String? = null
        var mutated = false

        db.withTransaction {
            for (local in localUsers) {
                val remote = remoteByEmail[local.email.trim().lowercase()] ?: continue
                if (remote.id != local.id) {
                    db.userDao().deleteById(local.id)
                    db.userDao().insertAll(listOf(remote))
                    if (currentUid == local.id) {
                        remappedCurrentUid = remote.id
                    }
                    mutated = true
                }
            }
        }
        if (remappedCurrentUid != null) {
            prefs.setCurrentUserId(remappedCurrentUid)
        }
        if (mutated) {
            // Refresh local JSON array with reconciled IDs
            val updated = db.userDao().getAll().sortedBy { it.id }
            while (localUsersArr.length() > 0) {
                localUsersArr.remove(localUsersArr.length() - 1)
            }
            updated.forEach { u ->
                localUsersArr.put(
                    JSONObject()
                        .put("id", u.id)
                        .put("email", u.email)
                        .put("password_hash", u.passwordHash)
                        .put("full_name", u.fullName)
                        .put("phone", u.phone)
                        .put("role", u.role)
                        .put("active", u.active)
                        .put("perm_sales", u.permSales)
                        .put("perm_returns", u.permReturns)
                        .put("perm_retailer_manage", u.permRetailerManage)
                        .put("perm_collect_payment", u.permCollectPayment)
                        .put("monthly_target", u.monthlyTarget)
                        .put("commission_rate", u.commissionRate)
                        .put("created_at", u.createdAt)
                )
            }
        }
    }

    private suspend fun pullLocked(
        activeTransport: CloudSyncTransport,
        applySettingsUnconditionally: Boolean = false
    ): Boolean {
        val tombstones = runCatching { activeTransport.fetchDeletedRecords() }.getOrDefault(emptyList())
        val deletedByTable: Map<String, Map<String, Long>> = tombstones
            .groupBy { it.tableName }
            .mapValues { (_, list) -> list.associate { it.recordId to it.deletedAt } }

        val pendingOutbox = db.syncOutboxDao().getAll()
        val pendingIdsByTable = pendingOutbox
            .groupBy { it.tableName }
            .mapValues { (_, list) -> list.map { it.recordId }.toSet() }

        val remoteTables = linkedMapOf<String, JSONArray>()
        for (spec in SupabaseSchema.BUSINESS_TABLES) {
            remoteTables[spec.name] = activeTransport.fetchTableRows(spec.name)
        }

        val users = parseUsers(remoteTables["users"])
        val products = parseProducts(remoteTables["products"])
        val retailers = parseRetailers(remoteTables["retailers"])
        val assignments = parseRetailerAssignments(remoteTables["retailer_salesman_assignments"])
        val approvals = parseRetailerApprovals(remoteTables["retailer_approval_requests"])
        val receipts = parseReceipts(remoteTables["stock_receipts"])
        val imeis = parseImeis(remoteTables["imei_units"])
        val sales = parseSales(remoteTables["sales"])
        val movements = parseMovements(remoteTables["stock_movements"])
        val retPays = parseRetailerPayments(remoteTables["retailer_payments"])
        val supPays = parseSupplierPayments(remoteTables["supplier_payments"])
        val deposits = parseDeposits(remoteTables["deposits"])
        val expenses = parseExpenses(remoteTables["expenses"])
        val salesReturns = parseSalesReturns(remoteTables["sales_returns"])
        val purchaseReturns = parsePurchaseReturns(remoteTables["purchase_returns"])
        val blocks = parseDealerBlocks(remoteTables["dealer_blocks"])
        val risks = parseDealerRiskAssessments(remoteTables["dealer_risk_assessments"])
        val audits = parseAuditLogs(remoteTables["business_audit"])

        val beforeDigest = sha256(canonicalJson(snapshotSupplier()))

        mergeRemoteUsers(users, pendingIdsByTable["users"].orEmpty())

        fun <T> filterLive(table: String, items: List<T>, idOf: (T) -> String): List<T> {
            val pending = pendingIdsByTable[table].orEmpty()
            val deleted = deletedByTable[table].orEmpty()
            return items.filter { item ->
                val id = idOf(item)
                id !in pending && id !in deleted
            }
        }

        db.withTransaction {
            val fProducts = filterLive("products", products) { it.id }
            val fRetailers = filterLive("retailers", retailers) { it.id }
            val fAssignments = filterLive("retailer_salesman_assignments", assignments) { it.id }
            val fApprovals = filterLive("retailer_approval_requests", approvals) { it.id }
            val fReceipts = filterLive("stock_receipts", receipts) { it.id }
            val fImeis = filterLive("imei_units", imeis) { it.id }
            val fSales = filterLive("sales", sales) { it.id }
            val fMovements = filterLive("stock_movements", movements) { it.id }
            val fRetPays = filterLive("retailer_payments", retPays) { it.id }
            val fSupPays = filterLive("supplier_payments", supPays) { it.id }
            val fDeposits = filterLive("deposits", deposits) { it.id }
            val fExpenses = filterLive("expenses", expenses) { it.id }
            val fSalesReturns = filterLive("sales_returns", salesReturns) { it.id }
            val fPurchaseReturns = filterLive("purchase_returns", purchaseReturns) { it.id }
            val fBlocks = filterLive("dealer_blocks", blocks) { it.retailerId }
            val fRisks = filterLive("dealer_risk_assessments", risks) { it.retailerId }
            val fAudits = filterLive("business_audit", audits) { it.id }

            if (fProducts.isNotEmpty()) db.productDao().insertAll(fProducts)
            if (fRetailers.isNotEmpty()) db.retailerDao().insertAll(fRetailers)
            if (fAssignments.isNotEmpty()) db.retailerAssignmentDao().insertAll(fAssignments)
            if (fApprovals.isNotEmpty()) db.retailerApprovalDao().insertAll(fApprovals)
            if (fReceipts.isNotEmpty()) db.stockReceiptDao().insertAll(fReceipts)
            if (fImeis.isNotEmpty()) db.imeiUnitDao().upsertAll(fImeis)
            if (fSales.isNotEmpty()) db.saleDao().insertAll(fSales)
            if (fMovements.isNotEmpty()) db.stockMovementDao().insertAll(fMovements)
            if (fRetPays.isNotEmpty()) db.retailerPaymentDao().insertAll(fRetPays)
            if (fSupPays.isNotEmpty()) db.supplierPaymentDao().insertAll(fSupPays)
            if (fDeposits.isNotEmpty()) db.depositDao().insertAll(fDeposits)
            if (fExpenses.isNotEmpty()) db.expenseDao().insertAll(fExpenses)
            if (fSalesReturns.isNotEmpty()) db.salesReturnDao().insertAll(fSalesReturns)
            if (fPurchaseReturns.isNotEmpty()) db.purchaseReturnDao().insertAll(fPurchaseReturns)
            if (fBlocks.isNotEmpty()) db.dealerRiskDao().insertAllBlocks(fBlocks)
            if (fRisks.isNotEmpty()) db.dealerRiskDao().upsertAssessments(fRisks)
            if (fAudits.isNotEmpty()) db.auditAndExportDao().insertAllAudit(fAudits)

            // Apply remote tombstones to Room
            for (t in tombstones) {
                val pending = pendingIdsByTable[t.tableName].orEmpty()
                if (t.recordId in pending) continue
                deleteLocalRecordByTable(t.tableName, t.recordId)
            }
        }

        // Pull and merge remote business settings
        val remoteSettings = runCatching { activeTransport.fetchSettings() }.getOrNull()
        if (remoteSettings != null) {
            val remoteUpdatedAt = remoteSettings.optLong("updated_at", 0L)
            val localUpdatedAt = prefs.settingsUpdatedAtFlow.first()
            if (applySettingsUnconditionally || remoteUpdatedAt > localUpdatedAt) {
                applyRemoteSettings(remoteSettings, remoteUpdatedAt)
            }
        }

        // Refresh stored table hashes to current post-pull snapshot
        val afterSnapshot = snapshotSupplier()
        val afterDigest = sha256(canonicalJson(afterSnapshot))
        val updatedHashes = mutableMapOf<String, String>()
        for (spec in SupabaseSchema.BUSINESS_TABLES) {
            updatedHashes[spec.name] = sha256(canonicalJson(afterSnapshot.optJSONArray(spec.name) ?: JSONArray()))
        }
        updatedHashes[SupabaseSchema.TABLE_SETTINGS] = sha256(canonicalJson(prefsSnapshotSupplier()))
        saveTableHashes(updatedHashes)

        return beforeDigest != afterDigest
    }

    private suspend fun mergeRemoteUsers(
        remoteUsers: List<UserEntity>,
        pendingUserIds: Set<String>
    ) {
        if (remoteUsers.isEmpty()) return
        val currentUid = prefs.currentUserIdFlow.first()
        val localUsers = db.userDao().getAll()
        val localByEmail = localUsers.associateBy { it.email.trim().lowercase() }
        var remappedCurrentUid: String? = null

        db.withTransaction {
            for (remote in remoteUsers) {
                if (remote.id in pendingUserIds) continue
                val sameEmailLocal = localByEmail[remote.email.trim().lowercase()]
                if (sameEmailLocal != null && sameEmailLocal.id != remote.id) {
                    db.userDao().deleteById(sameEmailLocal.id)
                    if (currentUid == sameEmailLocal.id) {
                        remappedCurrentUid = remote.id
                    }
                }
                db.userDao().insertAll(listOf(remote))
            }
        }
        if (remappedCurrentUid != null) {
            prefs.setCurrentUserId(remappedCurrentUid)
        }
    }

    private suspend fun deleteLocalRecordByTable(tableName: String, recordId: String) {
        when (tableName) {
            "users" -> db.userDao().deleteById(recordId)
            "products" -> db.productDao().deleteById(recordId)
            "retailers" -> db.retailerDao().deleteById(recordId)
            "retailer_salesman_assignments" -> db.retailerAssignmentDao().deleteById(recordId)
            "retailer_approval_requests" -> db.retailerApprovalDao().deleteById(recordId)
            "stock_receipts" -> db.stockReceiptDao().deleteById(recordId)
            "imei_units" -> db.imeiUnitDao().deleteById(recordId)
            "sales" -> db.saleDao().deleteById(recordId)
            "stock_movements" -> db.stockMovementDao().deleteById(recordId)
            "retailer_payments" -> db.retailerPaymentDao().deleteById(recordId)
            "supplier_payments" -> db.supplierPaymentDao().deleteById(recordId)
            "deposits" -> db.depositDao().deleteById(recordId)
            "expenses" -> db.expenseDao().deleteById(recordId)
            "sales_returns" -> db.salesReturnDao().deleteById(recordId)
            "purchase_returns" -> db.purchaseReturnDao().deleteById(recordId)
            "dealer_blocks" -> db.dealerRiskDao().deleteBlockByRetailer(recordId)
            "dealer_risk_assessments" -> db.dealerRiskDao().deleteAssessmentByRetailer(recordId)
            "business_audit" -> db.auditAndExportDao().deleteAuditById(recordId)
        }
    }

    private suspend fun applyRemoteSettings(row: JSONObject, remoteUpdatedAt: Long) {
        val bizJson = row.optJSONObject("business_info_json")
            ?: row.optString("business_info_json").takeIf { it.startsWith("{") }?.let { JSONObject(it) }
        if (bizJson != null) {
            val name = bizJson.optString("name").trim()
            val address = bizJson.optString("address").trim()
            val phone = bizJson.optString("phone").trim()
            if (name.isNotEmpty()) {
                prefs.saveBusinessInfo(
                    BusinessInfo(
                        name = name,
                        address = address.ifBlank { BusinessInfo.DEFAULT.address },
                        phone = phone.ifBlank { BusinessInfo.DEFAULT.phone }
                    )
                )
            }
        }
        val langCode = row.optString("lang")
        if (langCode == "bn" || langCode == "en") {
            prefs.setLang(AppLang.fromCode(langCode))
        }
        if (row.has("overdue_days")) {
            prefs.setOverdueDaysThreshold(row.optInt("overdue_days", 30))
        }
        if (row.has("alerts_enabled")) {
            prefs.setAlertsEnabled(row.optBoolean("alerts_enabled", true))
        }
        if (row.has("pin_hash")) {
            val hash = row.optString("pin_hash").ifBlank { null }
            val lock = row.optBoolean("pin_lock_on_launch", false)
            prefs.savePinSettings(hash, lock)
        }
        if (remoteUpdatedAt > 0L) {
            prefs.markSettingsUpdated(remoteUpdatedAt)
        }
    }

    private suspend fun loadTableHashes(): Map<String, String> {
        val raw = prefs.tablePushHashesJsonFlow.first()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.optString(k)
            }
            map
        }.getOrDefault(emptyMap())
    }

    private suspend fun saveTableHashes(hashes: Map<String, String>) {
        val obj = JSONObject()
        hashes.forEach { (k, v) -> obj.put(k, v) }
        prefs.saveTablePushHashesJson(obj.toString())
    }

    private fun parseUsers(arr: JSONArray?): List<UserEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            UserEntity(
                id = o.getString("id"),
                email = o.getString("email"),
                passwordHash = o.getString("password_hash"),
                fullName = o.getString("full_name"),
                phone = optNullableString(o, "phone"),
                role = o.optString("role", "salesman"),
                active = o.optBoolean("active", true),
                permSales = o.optBoolean("perm_sales", true),
                permReturns = o.optBoolean("perm_returns", true),
                permRetailerManage = o.optBoolean("perm_retailer_manage", true),
                permCollectPayment = o.optBoolean("perm_collect_payment", true),
                monthlyTarget = o.optDouble("monthly_target", 0.0),
                commissionRate = o.optDouble("commission_rate", 0.0),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseProducts(arr: JSONArray?): List<ProductEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ProductEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                model = optNullableString(o, "model"),
                sellingPrice = o.optDouble("selling_price", 0.0),
                costPrice = if (o.isNull("cost_price")) null else o.optDouble("cost_price"),
                isSmartphone = o.optBoolean("is_smartphone", true),
                stockQty = o.optInt("stock_qty", 0),
                lowStockThreshold = o.optInt("low_stock_threshold", 0),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseRetailers(arr: JSONArray?): List<RetailerEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RetailerEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                phone = optNullableString(o, "phone"),
                address = optNullableString(o, "address"),
                salesmanId = o.optString("salesman_id", ""),
                creditLimit = o.optDouble("credit_limit", 0.0),
                defaultDiscountPercent = o.optDouble("default_discount_percent", 0.0),
                paymentDueDays = o.optInt("payment_due_days", 30).let { if (it <= 0) 30 else it },
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseRetailerAssignments(arr: JSONArray?): List<RetailerSalesmanAssignmentEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RetailerSalesmanAssignmentEntity(
                id = o.getString("id"),
                retailerId = o.getString("retailer_id"),
                salesmanId = o.getString("salesman_id"),
                brandScope = o.optString("brand_scope", ""),
                creditLimit = o.optDouble("credit_limit", 0.0),
                discountPercent = o.optDouble("discount_percent", 0.0),
                paymentDueDays = o.optInt("payment_due_days", 30).let { if (it <= 0) 30 else it },
                active = o.optBoolean("active", true),
                assignedBy = optNullableString(o, "assigned_by"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseRetailerApprovals(arr: JSONArray?): List<RetailerApprovalRequestEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RetailerApprovalRequestEntity(
                id = o.getString("id"),
                retailerId = o.getString("retailer_id"),
                requestedBy = o.optString("requested_by", ""),
                requestedByName = o.optString("requested_by_name", ""),
                currentCreditLimit = o.optDouble("current_credit_limit", 0.0),
                proposedCreditLimit = o.optDouble("proposed_credit_limit", 0.0),
                currentDiscountPercent = o.optDouble("current_discount_percent", 0.0),
                proposedDiscountPercent = o.optDouble("proposed_discount_percent", 0.0),
                currentPaymentDueDays = o.optInt("current_payment_due_days", 30),
                proposedPaymentDueDays = o.optInt("proposed_payment_due_days", 30),
                reason = o.optString("reason", ""),
                status = o.optString("status", "pending"),
                reviewedBy = optNullableString(o, "reviewed_by"),
                reviewedByName = optNullableString(o, "reviewed_by_name"),
                reviewNote = optNullableString(o, "review_note"),
                createdAt = parseTimestamp(o.opt("created_at")),
                reviewedAt = if (o.isNull("reviewed_at")) null else o.optLong("reviewed_at").takeIf { it > 0L }
            )
        }
    }

    private fun parseReceipts(arr: JSONArray?): List<StockReceiptEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            StockReceiptEntity(
                id = o.getString("id"),
                receiptOrder = o.optLong("receipt_order", (i + 1).toLong()),
                productId = o.getString("product_id"),
                supplier = o.getString("supplier"),
                purchaseReference = optNullableString(o, "purchase_reference"),
                batchReference = optNullableString(o, "batch_reference"),
                quantityReceived = o.getInt("quantity_received"),
                quantityRemaining = o.getInt("quantity_remaining"),
                unitCost = if (o.isNull("unit_cost")) null else o.optDouble("unit_cost"),
                receivedOn = o.optString("received_on", ""),
                note = optNullableString(o, "note"),
                createdBy = optNullableString(o, "created_by"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseImeis(arr: JSONArray?): List<ImeiUnitEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ImeiUnitEntity(
                id = o.getString("id"),
                imei = o.getString("imei"),
                productId = o.getString("product_id"),
                receiptId = optNullableString(o, "receipt_id"),
                status = o.getString("status"),
                salesmanId = optNullableString(o, "salesman_id"),
                retailerId = optNullableString(o, "retailer_id"),
                warrantyMonths = o.optInt("warranty_months", 12),
                soldAt = if (o.isNull("sold_at")) null else o.optLong("sold_at").takeIf { it > 0L },
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseSales(arr: JSONArray?): List<SaleEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val total = o.getDouble("total")
            val discount = o.optDouble("discount", 0.0)
            val delivery = o.optDouble("delivery_charge", 0.0)
            val subtotal = o.optDouble("subtotal", (total + discount - delivery).coerceAtLeast(0.0))
            SaleEntity(
                id = o.getString("id"),
                salesmanId = o.getString("salesman_id"),
                retailerId = o.getString("retailer_id"),
                subtotal = subtotal,
                discount = discount,
                deliveryCharge = delivery,
                total = total,
                paid = o.getDouble("paid"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseMovements(arr: JSONArray?): List<StockMovementEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            StockMovementEntity(
                id = o.getString("id"),
                salesmanId = o.getString("salesman_id"),
                productId = o.getString("product_id"),
                kind = o.getString("kind"),
                qty = o.getInt("qty"),
                unitPrice = o.optDouble("unit_price", 0.0),
                unitCost = if (o.isNull("unit_cost")) null else o.optDouble("unit_cost"),
                receiptId = optNullableString(o, "receipt_id"),
                imei = optNullableString(o, "imei"),
                saleId = optNullableString(o, "sale_id"),
                retailerId = optNullableString(o, "retailer_id"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseRetailerPayments(arr: JSONArray?): List<RetailerPaymentEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            RetailerPaymentEntity(
                id = o.getString("id"),
                retailerId = o.getString("retailer_id"),
                salesmanId = o.getString("salesman_id"),
                amount = o.getDouble("amount"),
                note = optNullableString(o, "note"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseSupplierPayments(arr: JSONArray?): List<SupplierPaymentEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SupplierPaymentEntity(
                id = o.getString("id"),
                supplier = o.getString("supplier"),
                amount = o.getDouble("amount"),
                note = optNullableString(o, "note"),
                receivedBy = optNullableString(o, "received_by"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseDeposits(arr: JSONArray?): List<DepositEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            DepositEntity(
                id = o.getString("id"),
                salesmanId = o.getString("salesman_id"),
                amount = o.getDouble("amount"),
                note = optNullableString(o, "note"),
                receivedBy = optNullableString(o, "received_by"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseExpenses(arr: JSONArray?): List<ExpenseEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ExpenseEntity(
                id = o.getString("id"),
                category = o.optString("category", "other"),
                title = o.getString("title"),
                amount = o.getDouble("amount"),
                salesmanId = optNullableString(o, "salesman_id"),
                spentOn = o.optString("spent_on", ""),
                note = optNullableString(o, "note"),
                createdBy = optNullableString(o, "created_by"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseSalesReturns(arr: JSONArray?): List<SalesReturnEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            SalesReturnEntity(
                id = o.getString("id"),
                saleId = o.getString("sale_id"),
                retailerId = o.getString("retailer_id"),
                salesmanId = o.getString("salesman_id"),
                productId = o.getString("product_id"),
                imei = optNullableString(o, "imei"),
                qty = o.optInt("qty", 1),
                refundAmount = o.optDouble("refund_amount", 0.0),
                resolution = o.optString("resolution", "refund_stock"),
                replacementImei = optNullableString(o, "replacement_imei"),
                note = optNullableString(o, "note"),
                createdBy = o.optString("created_by", ""),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parsePurchaseReturns(arr: JSONArray?): List<PurchaseReturnEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PurchaseReturnEntity(
                id = o.getString("id"),
                supplier = o.getString("supplier"),
                productId = o.getString("product_id"),
                receiptId = optNullableString(o, "receipt_id"),
                imei = optNullableString(o, "imei"),
                qty = o.optInt("qty", 1),
                creditAmount = o.optDouble("credit_amount", 0.0),
                note = optNullableString(o, "note"),
                createdBy = o.optString("created_by", ""),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun parseDealerBlocks(arr: JSONArray?): List<DealerBlockEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            DealerBlockEntity(
                retailerId = o.getString("retailer_id"),
                blocked = o.optBoolean("blocked", false),
                confirmedBy = o.optString("confirmed_by", ""),
                confirmedAt = parseTimestamp(o.opt("confirmed_at"))
            )
        }
    }

    private fun parseDealerRiskAssessments(arr: JSONArray?): List<DealerRiskAssessmentEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            DealerRiskAssessmentEntity(
                retailerId = o.getString("retailer_id"),
                score = o.optInt("score", 0),
                reasonBn = o.optString("reason_bn", ""),
                reasonEn = o.optString("reason_en", ""),
                actionBn = o.optString("action_bn", ""),
                actionEn = o.optString("action_en", ""),
                assessedAt = parseTimestamp(o.opt("assessed_at")),
                assessedBy = o.optString("assessed_by", ""),
                model = o.optString("model", "local-rules-v1"),
                factsJson = o.optString("facts_json", "{}")
            )
        }
    }

    private fun parseAuditLogs(arr: JSONArray?): List<BusinessAuditEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            BusinessAuditEntity(
                id = o.getString("id"),
                actor = o.getString("actor"),
                action = o.getString("action"),
                entity = optNullableString(o, "entity"),
                entityId = optNullableString(o, "entity_id"),
                reason = optNullableString(o, "reason"),
                beforeData = optNullableString(o, "before_data"),
                afterData = optNullableString(o, "after_data"),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    private fun optNullableString(o: JSONObject, key: String): String? {
        if (o.isNull(key)) return null
        return o.optString(key).ifBlank { null }
    }

    private fun parseTimestamp(raw: Any?): Long {
        return when (raw) {
            is Number -> raw.toLong()
            is String -> runCatching { Instant.parse(raw).toEpochMilli() }.getOrElse { System.currentTimeMillis() }
            else -> System.currentTimeMillis()
        }
    }

    private fun sha256(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun canonicalJson(value: Any?): String {
        return when (value) {
            null, JSONObject.NULL -> "null"
            is JSONObject -> {
                val sortedKeys = buildList {
                    val it = value.keys()
                    while (it.hasNext()) add(it.next())
                }.sorted()
                sortedKeys.joinToString(",", "{", "}") { k ->
                    JSONObject.quote(k) + ":" + canonicalJson(value.opt(k))
                }
            }
            is JSONArray -> {
                (0 until value.length()).joinToString(",", "[", "]") { idx ->
                    canonicalJson(value.opt(idx))
                }
            }
            is String -> JSONObject.quote(value)
            is Boolean -> value.toString()
            is Int, is Long, is Short, is Byte -> value.toString()
            is Number -> {
                val d = value.toDouble()
                if (!d.isFinite()) "null"
                else {
                    val bd = java.math.BigDecimal.valueOf(d)
                    if (bd.compareTo(java.math.BigDecimal.ZERO) == 0) "0"
                    else bd.stripTrailingZeros().toPlainString()
                }
            }
            else -> JSONObject.quote(value.toString())
        }
    }

    suspend fun collectAllBusinessRecordIds(
        includeUsersExceptId: String? = null,
        includeAudit: Boolean = false
    ): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        db.dealerRiskDao().getAssessments().forEach { out.add("dealer_risk_assessments" to it.retailerId) }
        db.dealerRiskDao().getBlocks().forEach { out.add("dealer_blocks" to it.retailerId) }
        db.retailerApprovalDao().getAll().forEach { out.add("retailer_approval_requests" to it.id) }
        db.retailerAssignmentDao().getAll().forEach { out.add("retailer_salesman_assignments" to it.id) }
        db.salesReturnDao().getAll().forEach { out.add("sales_returns" to it.id) }
        db.purchaseReturnDao().getAll().forEach { out.add("purchase_returns" to it.id) }
        db.expenseDao().getAll().forEach { out.add("expenses" to it.id) }
        db.stockMovementDao().getAll().forEach { out.add("stock_movements" to it.id) }
        db.supplierPaymentDao().getAll().forEach { out.add("supplier_payments" to it.id) }
        db.retailerPaymentDao().getAll().forEach { out.add("retailer_payments" to it.id) }
        db.depositDao().getAll().forEach { out.add("deposits" to it.id) }
        db.saleDao().getAll().forEach { out.add("sales" to it.id) }
        db.imeiUnitDao().getAll().forEach { out.add("imei_units" to it.id) }
        db.stockReceiptDao().getAll().forEach { out.add("stock_receipts" to it.id) }
        db.retailerDao().getAll().forEach { out.add("retailers" to it.id) }
        db.productDao().getAll().forEach { out.add("products" to it.id) }
        if (includeAudit) {
            db.auditAndExportDao().getAllAudit().forEach { out.add("business_audit" to it.id) }
        }
        if (includeUsersExceptId != null) {
            db.userDao().getAll().filter { it.id != includeUsersExceptId }.forEach { out.add("users" to it.id) }
        }
        return out
    }
}
