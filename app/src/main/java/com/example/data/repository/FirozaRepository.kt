package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppPreferences
import com.example.data.local.BusinessAuditEntity
import com.example.data.local.BusinessExportEntity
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
import com.example.data.local.UserEntity
import com.example.domain.ActionPermissions
import com.example.domain.BackupPreviewInfo
import com.example.domain.BackupSummary
import com.example.domain.BatchPurchaseLine
import com.example.domain.BulkProductImportLine
import com.example.domain.BulkProductImportSummary
import com.example.domain.BulkRetailerImportLine
import com.example.domain.BulkRetailerImportSummary
import com.example.domain.BusinessInfo
import com.example.domain.CartLine
import com.example.domain.CurrentUser
import com.example.domain.DashboardInsights
import com.example.domain.DealerFacts
import com.example.domain.DealerRiskRow
import com.example.domain.GroupedDueSummaryRow
import com.example.domain.HandImei
import com.example.domain.ImeiCheckResult
import com.example.domain.ImeiLifecycleReport
import com.example.domain.LastBackupMeta
import com.example.domain.LowStockProduct
import com.example.domain.NewProductDraft
import com.example.domain.OverdueRetailer
import com.example.domain.ProductStockRow
import com.example.domain.ReceiptItemLine
import com.example.domain.RecordUpdateValues
import com.example.domain.ResetMode
import com.example.domain.RestoreOptions
import com.example.domain.RetailerAssignmentInput
import com.example.domain.RetailerBalanceRow
import com.example.domain.RetailerLedgerEntry
import com.example.domain.RetailerSalesmanBreakdown
import com.example.domain.SafetySnapshotMeta
import com.example.domain.SaleHistoryRow
import com.example.domain.SalesReturnHistoryRow
import com.example.domain.SalesmanDashboardRow
import com.example.domain.SalesmanProductHolding
import com.example.domain.SalesmanSummaryData
import com.example.domain.SecuritySettings
import com.example.domain.SrCustomerTaskRow
import com.example.domain.SrDailyTaskSummary
import com.example.domain.SupplierBalanceRow
import com.example.domain.SupplierLedgerEntry
import com.example.data.remote.CloudSyncTransport
import com.example.data.remote.RemoteHealthResult
import com.example.data.remote.SupabaseSchema
import com.example.data.remote.SupabaseSyncEngine
import com.example.domain.CloudSyncStatus
import com.example.i18n.AppLang
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class FirozaRepository(
    private val db: FirozaDatabase,
    private val prefs: AppPreferences,
    private val cloudTransport: CloudSyncTransport? = null,
    private val onRemoteDataMerged: () -> Unit = {}
) {
    companion object {
        const val RESET_PHRASE = "RESET FIROZA"
        const val RESTORE_PHRASE = "RESTORE FIROZA"
        const val DEMO_OWNER_EMAIL = "owner@firoza.com"
        const val DEMO_OWNER_PASS = "FirozaOwner@2026"
        const val DEMO_SALESMAN_EMAIL = "sr@firoza.com"
        const val DEMO_SALESMAN_PASS = "FirozaSales@2026"

        private val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L
        private val THIRTY_MIN_MS = 30L * 60L * 1000L

        fun isOpeningBalanceSale(id: String): Boolean =
            id.startsWith(SupabaseSchema.TROYEE_OPENING_SALE_PREFIX)

        fun isClosingStockReceipt(batchReference: String?): Boolean =
            batchReference == SupabaseSchema.TROYEE_CLOSING_STOCK_BATCH

        fun resolveDisplayUserName(userMap: Map<String, UserEntity>, id: String): String =
            userMap[id]?.fullName ?: if (id == SupabaseSchema.TROYEE_FALLBACK_OWNER_ID) "itel Opening Import" else id

        fun hashPassword(raw: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(("firoza-salt-v1:" + raw).toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }

    val langFlow: Flow<AppLang> = prefs.langFlow
    val businessInfoFlow: Flow<BusinessInfo> = prefs.businessInfoFlow
    val lastBackupMetaFlow: Flow<LastBackupMeta?> = prefs.lastBackupMetaFlow
    val safetySnapshotMetaFlow: Flow<SafetySnapshotMeta?> = prefs.safetySnapshotMetaFlow
    val overdueDaysFlow: Flow<Int> = prefs.overdueDaysFlow
    val alertsEnabledFlow: Flow<Boolean> = prefs.alertsEnabledFlow
    val securitySettingsFlow: Flow<SecuritySettings> = prefs.securitySettingsFlow

    private val syncEngine = SupabaseSyncEngine(
        db = db,
        prefs = prefs,
        transport = cloudTransport,
        snapshotSupplier = { buildBusinessSnapshotJson() },
        prefsSnapshotSupplier = { buildPreferencesSnapshotJson() },
        onRemoteDataMerged = onRemoteDataMerged
    )

    val cloudSyncStatusFlow: StateFlow<CloudSyncStatus> = syncEngine.statusFlow

    fun setCloudNetworkOnline(online: Boolean) = syncEngine.setNetworkOnline(online)

    fun startCloudRealtimeAndAutoSync() = syncEngine.startRealtimeAndAutoSync()

    suspend fun setCloudAutoSyncEnabled(enabled: Boolean) = syncEngine.setAutoSyncEnabled(enabled)

    suspend fun checkCloudTablesHealth(): RemoteHealthResult = syncEngine.checkHealth()

    suspend fun syncWithCloudNow(forceFullPush: Boolean = false): Result<Unit> =
        syncEngine.syncBidirectional(forceFullPush)

    suspend fun pushAllLocalToCloud(actorId: String): Result<Unit> {
        requireActiveSuperOrOwner(actorId)
        return syncEngine.pushOnly(forceAll = true)
    }

    suspend fun pullAllCloudToLocal(actorId: String): Result<Unit> {
        requireActiveSuperOrOwner(actorId)
        return syncEngine.pullOnly(force = true)
    }

    fun getSupabaseMigrationSql(): String = SupabaseSchema.FULL_MIGRATION_SQL

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val currentUserFlow: Flow<CurrentUser?> = prefs.currentUserIdFlow.flatMapLatest { uid ->
        if (uid == null) flowOf(null)
        else db.userDao().observeById(uid).map { entity -> entity?.let { CurrentUser.fromEntity(it) } }
    }

    val allUsersFlow: Flow<List<UserEntity>> = db.userDao().observeAll()
    val allProductsFlow: Flow<List<ProductEntity>> = db.productDao().observeAll()
    val allImeisFlow: Flow<List<ImeiUnitEntity>> = db.imeiUnitDao().observeAll()
    val allRetailersFlow: Flow<List<RetailerEntity>> = db.retailerDao().observeAll()
    val allSalesFlow: Flow<List<SaleEntity>> = db.saleDao().observeAll()
    val allMovementsFlow: Flow<List<StockMovementEntity>> = db.stockMovementDao().observeAll()
    val allRetailerPaymentsFlow: Flow<List<RetailerPaymentEntity>> = db.retailerPaymentDao().observeAll()
    val allSupplierPaymentsFlow: Flow<List<SupplierPaymentEntity>> = db.supplierPaymentDao().observeAll()
    val allStockReceiptsFlow: Flow<List<StockReceiptEntity>> = db.stockReceiptDao().observeAll()
    val allDepositsFlow: Flow<List<DepositEntity>> = db.depositDao().observeAll()
    val allBlocksFlow: Flow<List<DealerBlockEntity>> = db.dealerRiskDao().observeBlocks()
    val allRiskAssessmentsFlow: Flow<List<DealerRiskAssessmentEntity>> = db.dealerRiskDao().observeAssessments()
    val auditFlow: Flow<List<BusinessAuditEntity>> = db.auditAndExportDao().observeAudit()
    val accessHistoryFlow: Flow<List<BusinessAuditEntity>> = db.auditAndExportDao().observeAccessHistory()
    val allExpensesFlow: Flow<List<ExpenseEntity>> = db.expenseDao().observeAll()
    val allSalesReturnsFlow: Flow<List<SalesReturnEntity>> = db.salesReturnDao().observeAll()
    val allPurchaseReturnsFlow: Flow<List<PurchaseReturnEntity>> = db.purchaseReturnDao().observeAll()
    val allRetailerAssignmentsFlow: Flow<List<RetailerSalesmanAssignmentEntity>> = db.retailerAssignmentDao().observeAll()
    val allRetailerApprovalsFlow: Flow<List<RetailerApprovalRequestEntity>> = db.retailerApprovalDao().observeAll()

    suspend fun ensureSeededAccounts() {
        if (db.userDao().count() == 0) {
            val now = System.currentTimeMillis()
            db.userDao().insert(
                UserEntity(
                    id = UUID.randomUUID().toString(),
                    email = DEMO_OWNER_EMAIL,
                    passwordHash = hashPassword(DEMO_OWNER_PASS),
                    fullName = "FIROZA ENTERPRISE Owner",
                    phone = "01817122232",
                    role = "admin",
                    active = true,
                    permSales = true,
                    permReturns = true,
                    permRetailerManage = true,
                    permCollectPayment = true,
                    createdAt = now
                )
            )
            db.userDao().insert(
                UserEntity(
                    id = UUID.randomUUID().toString(),
                    email = DEMO_SALESMAN_EMAIL,
                    passwordHash = hashPassword(DEMO_SALESMAN_PASS),
                    fullName = "Rahim Uddin",
                    phone = "01711000001",
                    role = "salesman",
                    active = true,
                    permSales = true,
                    permReturns = true,
                    permRetailerManage = true,
                    permCollectPayment = true,
                    createdAt = now + 1
                )
            )
        }
    }

    suspend fun setLang(lang: AppLang) {
        prefs.setLang(lang)
        prefs.markSettingsUpdated()
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun saveBusinessInfo(info: BusinessInfo) {
        prefs.saveBusinessInfo(info)
        prefs.markSettingsUpdated()
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun setOverdueDaysThreshold(actorId: String, days: Int) {
        requireActiveSuperOrOwner(actorId)
        if (days !in 1..365) throw IllegalArgumentException("Days must be between 1 and 365")
        prefs.setOverdueDaysThreshold(days)
        prefs.markSettingsUpdated()
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun setAlertsEnabled(enabled: Boolean) {
        prefs.setAlertsEnabled(enabled)
        prefs.markSettingsUpdated()
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun setOwnerPin(actorId: String, pin: String, lockOnLaunch: Boolean) {
        requireActiveSuperOrOwner(actorId)
        val clean = pin.trim()
        if (clean.length !in 4..6 || !clean.all { it.isDigit() }) {
            throw IllegalArgumentException("PIN must be 4 to 6 digits")
        }
        prefs.savePinSettings(hashPassword(clean), lockOnLaunch)
        prefs.markSettingsUpdated()
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun setPinLockOnLaunch(actorId: String, lockOnLaunch: Boolean) {
        requireActiveSuperOrOwner(actorId)
        val cur = prefs.securitySettingsFlow.first()
        if (!cur.hasPin) throw IllegalStateException("Set a PIN first")
        prefs.savePinSettings(cur.pinHash, lockOnLaunch)
        prefs.markSettingsUpdated()
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun clearOwnerPin(actorId: String) {
        requireActiveSuperOrOwner(actorId)
        prefs.savePinSettings(null, false)
        prefs.markSettingsUpdated()
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun verifyOwnerPin(pin: String): Boolean {
        val cur = prefs.securitySettingsFlow.first()
        val expected = cur.pinHash ?: return true
        return hashPassword(pin.trim()) == expected
    }

    suspend fun signIn(email: String, password: String): CurrentUser {
        ensureSeededAccounts()
        val cleanEmail = email.trim()
        var user = db.userDao().getByEmail(cleanEmail)
        if (user == null || (user.passwordHash != hashPassword(password) && user.passwordHash != password)) {
            syncEngine.pullUsersForSignIn()
            user = db.userDao().getByEmail(cleanEmail)
        }
        val hashedInput = hashPassword(password)
        val validUser = when {
            user != null && user.passwordHash == hashedInput -> user
            user != null && user.passwordHash == password -> {
                // Auto-upgrade plain text password in DB to hashed password for Supabase direct inserts
                val upgraded = user.copy(passwordHash = hashedInput)
                db.userDao().update(upgraded)
                syncEngine.scheduleDebouncedPush()
                upgraded
            }
            else -> null
        }
        if (validUser == null || !validUser.active) {
            throw IllegalArgumentException("Invalid email or password or account inactive")
        }
        prefs.setCurrentUserId(validUser.id)
        syncEngine.scheduleDebouncedPush()
        return CurrentUser.fromEntity(validUser)
    }

    suspend fun signOut() {
        prefs.setCurrentUserId(null)
    }

    suspend fun updatePassword(userId: String, newPassword: String) {
        if (newPassword.length < 12) {
            throw IllegalArgumentException("Password must be at least 12 characters")
        }
        val user = db.userDao().getById(userId) ?: throw IllegalStateException("User not found")
        db.userDao().update(user.copy(passwordHash = hashPassword(newPassword)))
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun resetUserPassword(
        actorId: String,
        targetUserId: String,
        newPassword: String,
        reason: String
    ) {
        val actor = requireActiveSuperOrOwner(actorId)
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) {
            throw IllegalArgumentException("Reason (>= 3 chars) required")
        }
        if (newPassword.length < 12) {
            throw IllegalArgumentException("Password must be at least 12 characters")
        }
        val target = db.userDao().getById(targetUserId) ?: throw IllegalArgumentException("User not found")
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.userDao().update(target.copy(passwordHash = hashPassword(newPassword)))
            db.auditAndExportDao().insertAudit(
                BusinessAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actor = actor.id,
                    action = "password_reset",
                    entity = "user_roles",
                    entityId = target.id,
                    reason = cleanReason,
                    beforeData = target.email,
                    afterData = "Password reset by owner",
                    createdAt = now
                )
            )
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun createSalesman(
        actorId: String,
        fullName: String,
        phone: String?,
        email: String,
        password: String
    ) {
        createUser(actorId, fullName, phone, email, password, "salesman", ActionPermissions(true, true, true, true))
    }

    suspend fun createUser(
        actorId: String,
        fullName: String,
        phone: String?,
        email: String,
        password: String,
        role: String,
        permissions: ActionPermissions
    ) {
        val actor = requireActiveSuperOrOwner(actorId)
        val cleanName = fullName.trim()
        val cleanEmail = email.trim().lowercase()
        val cleanRole = role.trim().lowercase()
        if (cleanName.isEmpty() || cleanEmail.isEmpty()) {
            throw IllegalArgumentException("Full name and email are required")
        }
        if (password.length < 12) {
            throw IllegalArgumentException("Password must be at least 12 characters")
        }
        if (db.userDao().getByEmail(cleanEmail) != null) {
            throw IllegalArgumentException("Email already exists")
        }
        val isApprover = CurrentUser.isApproverRole(cleanRole)
        val now = System.currentTimeMillis()
        val newUser = UserEntity(
            id = UUID.randomUUID().toString(),
            email = cleanEmail,
            passwordHash = hashPassword(password),
            fullName = cleanName,
            phone = phone?.trim()?.ifBlank { null },
            role = cleanRole,
            active = true,
            permSales = if (isApprover) true else permissions.sales,
            permReturns = if (isApprover) true else permissions.returns,
            permRetailerManage = if (isApprover) true else permissions.retailerManage,
            permCollectPayment = if (isApprover) true else permissions.collectPayment,
            createdAt = now
        )
        db.userDao().insert(newUser)
        db.auditAndExportDao().insertAudit(
            BusinessAuditEntity(
                id = UUID.randomUUID().toString(),
                actor = actor.id,
                action = "create_user",
                entity = "profiles",
                entityId = newUser.id,
                reason = "Admin provisioned user account with role $cleanRole",
                beforeData = null,
                afterData = JSONObject().put("full_name", cleanName).put("email", cleanEmail).put("role", cleanRole).toString(),
                createdAt = now
            )
        )
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun addProduct(
        actorId: String,
        name: String,
        model: String?,
        sellingPrice: Double,
        isSmartphone: Boolean
    ) {
        requireActiveAdmin(actorId)
        val cleanName = name.trim()
        if (cleanName.isEmpty() || sellingPrice < 0) {
            throw IllegalArgumentException("Valid product name and non-negative price required")
        }
        db.productDao().insert(
            ProductEntity(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                model = model?.trim()?.ifBlank { null },
                sellingPrice = sellingPrice,
                costPrice = null,
                isSmartphone = isSmartphone,
                stockQty = 0,
                lowStockThreshold = 0,
                createdAt = System.currentTimeMillis()
            )
        )
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun addProductsBatch(actorId: String, drafts: List<NewProductDraft>): Int {
        val actor = requireActiveAdmin(actorId)
        if (drafts.isEmpty()) throw IllegalArgumentException("At least one product is required")
        val cleaned = drafts.map { d ->
            val cleanName = d.name.trim()
            if (cleanName.isEmpty() || d.sellingPrice < 0 || d.lowStockThreshold < 0) {
                throw IllegalArgumentException("Each product needs a valid name and non-negative price")
            }
            d.copy(
                name = cleanName,
                model = d.model?.trim()?.ifBlank { null }
            )
        }
        val baseTime = System.currentTimeMillis()
        db.withTransaction {
            cleaned.forEachIndexed { idx, d ->
                db.productDao().insert(
                    ProductEntity(
                        id = UUID.randomUUID().toString(),
                        name = d.name,
                        model = d.model,
                        sellingPrice = d.sellingPrice,
                        costPrice = null,
                        isSmartphone = d.isSmartphone,
                        stockQty = 0,
                        lowStockThreshold = d.lowStockThreshold,
                        createdAt = baseTime + idx
                    )
                )
            }
            db.auditAndExportDao().insertAudit(
                BusinessAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actor = actor.id,
                    action = "product_batch_add",
                    entity = "products",
                    entityId = UUID.randomUUID().toString(),
                    reason = "Added ${cleaned.size} product(s)",
                    beforeData = null,
                    afterData = JSONObject().put("count", cleaned.size).toString(),
                    createdAt = baseTime
                )
            )
        }
        syncEngine.scheduleDebouncedPush()
        return cleaned.size
    }

    suspend fun importProductsWithStockBatch(
        actorId: String,
        lines: List<BulkProductImportLine>,
        defaultSupplier: String,
        defaultPurchaseRef: String,
        defaultReceivedOn: String
    ): BulkProductImportSummary {
        val actor = requireActiveAdmin(actorId)
        val validLines = lines.filter { it.isValid }
        if (validLines.isEmpty()) {
            throw IllegalArgumentException("No valid product rows to import")
        }
        val cleanDefaultSupplier = defaultSupplier.trim().ifBlank { "Opening / Excel Import" }
        val cleanDefaultRef = defaultPurchaseRef.trim().ifBlank { "XLSX-${Formatters.todayIsoDhaka()}" }
        val cleanDefaultDate = defaultReceivedOn.trim().ifBlank { Formatters.todayIsoDhaka() }

        var createdProducts = 0
        var receiptsCreated = 0
        var imeisAdded = 0
        var buttonQtyAdded = 0

        db.withTransaction {
            val now = System.currentTimeMillis()
            var nextOrder = db.stockReceiptDao().maxOrder()
            val batchImeisSeen = mutableSetOf<String>()

            // Build lookup of current catalog products by normalized name + model
            val existingByKey = db.productDao().getAll().associateBy {
                "${it.name.trim().lowercase()}|${it.model?.trim()?.lowercase().orEmpty()}"
            }.toMutableMap()

            validLines.forEachIndexed { idx, line ->
                val cleanName = line.name.trim()
                val cleanModel = line.model?.trim()?.ifBlank { null }
                if (cleanName.isEmpty() || line.sellingPrice < 0.0) {
                    throw IllegalArgumentException("Invalid product name or price: $cleanName")
                }

                val key = "${cleanName.lowercase()}|${cleanModel?.lowercase().orEmpty()}"
                var product = line.existingProductId?.let { db.productDao().getById(it) } ?: existingByKey[key]
                if (product == null) {
                    val created = ProductEntity(
                        id = UUID.randomUUID().toString(),
                        name = cleanName,
                        model = cleanModel,
                        sellingPrice = line.sellingPrice,
                        costPrice = line.unitCost?.takeIf { it >= 0.0 },
                        isSmartphone = line.isSmartphone,
                        stockQty = 0,
                        lowStockThreshold = line.lowStockThreshold.coerceAtLeast(0),
                        createdAt = now + idx
                    )
                    db.productDao().insert(created)
                    product = created
                    existingByKey[key] = created
                    createdProducts++
                } else {
                    val updatedSelling = if (line.sellingPrice > 0.0) line.sellingPrice else product.sellingPrice
                    val updatedThreshold = maxOf(product.lowStockThreshold, line.lowStockThreshold)
                    if (updatedSelling != product.sellingPrice || updatedThreshold != product.lowStockThreshold) {
                        product = product.copy(sellingPrice = updatedSelling, lowStockThreshold = updatedThreshold)
                        db.productDao().update(product)
                    }
                }

                val cleanImeis = line.imeis.map { it.trim() }.filter { it.isNotEmpty() }
                val receiveQty = if (product.isSmartphone) cleanImeis.size else line.qty.coerceAtLeast(0)

                if (receiveQty > 0) {
                    val effectiveCost = (line.unitCost ?: product.costPrice ?: 0.0).coerceAtLeast(0.0)
                    if (product.isSmartphone) {
                        for (im in cleanImeis) {
                            if (!Formatters.isValidImeiFormat(im)) {
                                throw IllegalArgumentException("Invalid IMEI checksum: $im")
                            }
                            if (!batchImeisSeen.add(im)) {
                                throw IllegalArgumentException("Duplicate IMEI in Excel import: $im")
                            }
                            if (db.imeiUnitDao().getByImei(im) != null) {
                                throw IllegalArgumentException("IMEI already exists in stock: $im")
                            }
                        }
                    } else if (cleanImeis.isNotEmpty()) {
                        throw IllegalArgumentException("${product.name}: button phone cannot have IMEIs")
                    }

                    nextOrder += 1L
                    val receiptId = UUID.randomUUID().toString()
                    val recSupplier = line.supplier?.trim()?.ifBlank { null } ?: cleanDefaultSupplier
                    val recRef = line.purchaseReference?.trim()?.ifBlank { null } ?: cleanDefaultRef
                    val recDate = line.receivedOn?.trim()?.ifBlank { null } ?: cleanDefaultDate
                    val recMillis = Formatters.parseLocalDateStartMillis(recDate) ?: now

                    db.stockReceiptDao().insert(
                        StockReceiptEntity(
                            id = receiptId,
                            receiptOrder = nextOrder,
                            productId = product.id,
                            supplier = recSupplier,
                            purchaseReference = recRef,
                            batchReference = "EXCEL_IMPORT",
                            quantityReceived = receiveQty,
                            quantityRemaining = receiveQty,
                            unitCost = effectiveCost,
                            receivedOn = recDate,
                            note = "Excel Bulk Import",
                            createdBy = actor.id,
                            createdAt = now + idx
                        )
                    )
                    receiptsCreated++

                    if (product.isSmartphone) {
                        val units = cleanImeis.map { im ->
                            ImeiUnitEntity(
                                id = UUID.randomUUID().toString(),
                                imei = im,
                                productId = product.id,
                                receiptId = receiptId,
                                status = "in_stock",
                                salesmanId = null,
                                retailerId = null,
                                createdAt = recMillis
                            )
                        }
                        db.imeiUnitDao().insertAll(units)
                        db.productDao().update(product.copy(costPrice = effectiveCost))
                        imeisAdded += units.size
                    } else {
                        val updated = product.copy(
                            stockQty = product.stockQty + receiveQty,
                            costPrice = effectiveCost
                        )
                        db.productDao().update(updated)
                        existingByKey[key] = updated
                        buttonQtyAdded += receiveQty
                    }
                }
            }

            db.auditAndExportDao().insertAudit(
                BusinessAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actor = actor.id,
                    action = "product_excel_bulk_import",
                    entity = "products",
                    entityId = UUID.randomUUID().toString(),
                    reason = "Excel import: $createdProducts new products, $receiptsCreated receipts, $imeisAdded IMEIs, $buttonQtyAdded non-IMEI qty",
                    beforeData = null,
                    afterData = JSONObject()
                        .put("created_products", createdProducts)
                        .put("receipts", receiptsCreated)
                        .put("imeis", imeisAdded)
                        .put("button_qty", buttonQtyAdded)
                        .toString(),
                    createdAt = now
                )
            )
        }

        syncEngine.scheduleDebouncedPush()
        return BulkProductImportSummary(
            createdProducts = createdProducts,
            stockReceiptsCreated = receiptsCreated,
            imeisAdded = imeisAdded,
            buttonQtyAdded = buttonQtyAdded
        )
    }

    suspend fun updateLowStockThreshold(actorId: String, productId: String, threshold: Int) {
        requireActiveAdmin(actorId)
        if (threshold < 0) throw IllegalArgumentException("Threshold must be >= 0")
        val p = db.productDao().getById(productId) ?: throw IllegalArgumentException("Product not found")
        db.productDao().update(p.copy(lowStockThreshold = threshold))
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun receiveStock(
        actorId: String,
        productId: String,
        imeis: List<String>,
        quantity: Int,
        supplier: String,
        purchaseReference: String,
        batchReference: String?,
        unitCost: Double,
        receivedOn: String,
        note: String?
    ) {
        val actor = requireActiveAdmin(actorId)
        val cleanSupplier = supplier.trim()
        val cleanPurchaseRef = purchaseReference.trim()
        if (cleanSupplier.isEmpty() || cleanPurchaseRef.isEmpty() || quantity <= 0 || unitCost < 0 || receivedOn.isBlank()) {
            throw IllegalArgumentException("Supplier, purchase reference, positive quantity, non-negative unit cost, and receiving date are required")
        }

        db.withTransaction {
            val product = db.productDao().getById(productId)
                ?: throw IllegalArgumentException("Product not found")

            val cleanImeis = imeis.map { it.trim() }.filter { it.isNotEmpty() }
            if (product.isSmartphone) {
                if (cleanImeis.size != quantity) {
                    throw IllegalArgumentException("Smartphone quantity must match the IMEI list")
                }
                if (cleanImeis.toSet().size != cleanImeis.size) {
                    throw IllegalArgumentException("Duplicate IMEI in receipt")
                }
                for (im in cleanImeis) {
                    if (!Formatters.isValidImeiFormat(im)) {
                        throw IllegalArgumentException("Invalid IMEI checksum: $im")
                    }
                    if (db.imeiUnitDao().getByImei(im) != null) {
                        throw IllegalArgumentException("IMEI already registered: $im")
                    }
                }
            } else if (cleanImeis.isNotEmpty()) {
                throw IllegalArgumentException("Button-phone receipt must not include IMEIs")
            }

            val nextOrder = db.stockReceiptDao().maxOrder() + 1L
            val now = System.currentTimeMillis()
            val receiptId = UUID.randomUUID().toString()
            val receipt = StockReceiptEntity(
                id = receiptId,
                receiptOrder = nextOrder,
                productId = productId,
                supplier = cleanSupplier,
                purchaseReference = cleanPurchaseRef,
                batchReference = batchReference?.trim()?.ifBlank { null },
                quantityReceived = quantity,
                quantityRemaining = quantity,
                unitCost = unitCost,
                receivedOn = receivedOn.trim(),
                note = note?.trim()?.ifBlank { null },
                createdBy = actor.id,
                createdAt = now
            )
            db.stockReceiptDao().insert(receipt)

            if (product.isSmartphone) {
                val receivedAtMillis = Formatters.parseLocalDateStartMillis(receivedOn) ?: now
                val units = cleanImeis.map { im ->
                    ImeiUnitEntity(
                        id = UUID.randomUUID().toString(),
                        imei = im,
                        productId = productId,
                        receiptId = receiptId,
                        status = "in_stock",
                        salesmanId = null,
                        retailerId = null,
                        createdAt = receivedAtMillis
                    )
                }
                db.imeiUnitDao().insertAll(units)
                db.productDao().update(product.copy(costPrice = unitCost))
            } else {
                db.productDao().update(
                    product.copy(
                        stockQty = product.stockQty + quantity,
                        costPrice = unitCost
                    )
                )
            }

            db.auditAndExportDao().insertAudit(
                BusinessAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actor = actor.id,
                    action = "stock_receive",
                    entity = "stock_receipts",
                    entityId = receiptId,
                    reason = note?.trim()?.ifBlank { null } ?: "Stock receipt",
                    beforeData = null,
                    afterData = JSONObject()
                        .put("product_id", productId)
                        .put("supplier", cleanSupplier)
                        .put("quantity", quantity)
                        .put("unit_cost", unitCost)
                        .toString(),
                    createdAt = now
                )
            )
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun receiveStockBatch(
        actorId: String,
        lines: List<BatchPurchaseLine>,
        supplier: String,
        purchaseReference: String,
        batchReference: String?,
        receivedOn: String,
        note: String?
    ): Int {
        val actor = requireActiveAdmin(actorId)
        val cleanSupplier = supplier.trim()
        val cleanPurchaseRef = purchaseReference.trim()
        if (cleanSupplier.isEmpty() || cleanPurchaseRef.isEmpty() || receivedOn.isBlank() || lines.isEmpty()) {
            throw IllegalArgumentException("Supplier, purchase reference, date, and at least one purchase item are required")
        }
        db.withTransaction {
            var nextOrder = db.stockReceiptDao().maxOrder()
            val now = System.currentTimeMillis()
            val receivedAtMillis = Formatters.parseLocalDateStartMillis(receivedOn) ?: now
            val batchImeisSeen = mutableSetOf<String>()
            val cleanBatch = batchReference?.trim()?.ifBlank { null }
            val cleanNote = note?.trim()?.ifBlank { null }

            for (line in lines) {
                val product = db.productDao().getById(line.productId)
                    ?: throw IllegalArgumentException("Product not found: ${line.productName}")
                if (line.qty <= 0 || line.unitCost < 0) {
                    throw IllegalArgumentException("Valid quantity and non-negative cost required for ${product.name}")
                }
                val cleanImeis = line.imeis.map { it.trim() }.filter { it.isNotEmpty() }
                if (product.isSmartphone) {
                    if (cleanImeis.size != line.qty) {
                        throw IllegalArgumentException("${product.name}: smartphone quantity must match IMEIs")
                    }
                    for (im in cleanImeis) {
                        if (!Formatters.isValidImeiFormat(im)) {
                            throw IllegalArgumentException("Invalid IMEI checksum: $im")
                        }
                        if (!batchImeisSeen.add(im)) {
                            throw IllegalArgumentException("Duplicate IMEI across batch: $im")
                        }
                        if (db.imeiUnitDao().getByImei(im) != null) {
                            throw IllegalArgumentException("IMEI already registered: $im")
                        }
                    }
                } else if (cleanImeis.isNotEmpty()) {
                    throw IllegalArgumentException("${product.name}: button phone must not include IMEIs")
                }

                nextOrder += 1L
                val receiptId = UUID.randomUUID().toString()
                db.stockReceiptDao().insert(
                    StockReceiptEntity(
                        id = receiptId,
                        receiptOrder = nextOrder,
                        productId = product.id,
                        supplier = cleanSupplier,
                        purchaseReference = cleanPurchaseRef,
                        batchReference = cleanBatch,
                        quantityReceived = line.qty,
                        quantityRemaining = line.qty,
                        unitCost = line.unitCost,
                        receivedOn = receivedOn.trim(),
                        note = cleanNote,
                        createdBy = actor.id,
                        createdAt = now
                    )
                )
                if (product.isSmartphone) {
                    val units = cleanImeis.map { im ->
                        ImeiUnitEntity(
                            id = UUID.randomUUID().toString(),
                            imei = im,
                            productId = product.id,
                            receiptId = receiptId,
                            status = "in_stock",
                            salesmanId = null,
                            retailerId = null,
                            createdAt = receivedAtMillis
                        )
                    }
                    db.imeiUnitDao().insertAll(units)
                    db.productDao().update(product.copy(costPrice = line.unitCost))
                } else {
                    db.productDao().update(
                        product.copy(
                            stockQty = product.stockQty + line.qty,
                            costPrice = line.unitCost
                        )
                    )
                }
            }

            db.auditAndExportDao().insertAudit(
                BusinessAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actor = actor.id,
                    action = "stock_batch_receive",
                    entity = "stock_receipts",
                    entityId = cleanPurchaseRef,
                    reason = cleanNote ?: "Batch purchase receive (${lines.size} items)",
                    beforeData = null,
                    afterData = JSONObject()
                        .put("supplier", cleanSupplier)
                        .put("ref", cleanPurchaseRef)
                        .put("lines", lines.size)
                        .toString(),
                    createdAt = now
                )
            )
        }
        syncEngine.scheduleDebouncedPush()
        return lines.size
    }

    suspend fun getProductReceipts(productId: String): List<StockReceiptEntity> =
        db.stockReceiptDao().getForProduct(productId)

    suspend fun checkImei(imei: String, mode: String, salesmanId: String): ImeiCheckResult {
        val clean = Formatters.extractImei(imei)
        if (!Formatters.isValidImeiFormat(clean)) {
            return ImeiCheckResult(ok = false, message = "Invalid 15-digit IMEI")
        }
        val unit = db.imeiUnitDao().getByImei(clean)
        if (mode == "receive") {
            return if (unit != null) {
                ImeiCheckResult(ok = false, message = "IMEI already exists (${unit.status})")
            } else {
                ImeiCheckResult(ok = true, message = clean, productId = "receive", productName = clean, sellingPrice = 0.0)
            }
        }
        if (unit == null) {
            return ImeiCheckResult(ok = false, message = "IMEI not found in inventory")
        }
        val product = db.productDao().getById(unit.productId)
            ?: return ImeiCheckResult(ok = false, message = "Product missing")

        return when (mode) {
            "issue" -> {
                if (unit.status != "in_stock") {
                    ImeiCheckResult(ok = false, message = "Status: ${unit.status}")
                } else {
                    ImeiCheckResult(true, product.name, product.id, product.name, product.sellingPrice)
                }
            }
            "sale", "return" -> {
                if (unit.status != "with_salesman" || unit.salesmanId != salesmanId) {
                    ImeiCheckResult(ok = false, message = "IMEI not held by this salesman")
                } else {
                    ImeiCheckResult(true, product.name, product.id, product.name, product.sellingPrice)
                }
            }
            else -> ImeiCheckResult(ok = false, message = "Unsupported scan mode")
        }
    }

    suspend fun issueStock(actorId: String, salesmanId: String, cart: List<CartLine>) {
        requireActiveAdmin(actorId)
        if (cart.isEmpty()) throw IllegalArgumentException("At least one issue item is required")
        val salesman = db.userDao().getById(salesmanId)
            ?: throw IllegalArgumentException("Salesman not found")
        if (!salesman.active || salesman.role != "salesman") {
            throw IllegalArgumentException("Active salesman not found")
        }

        db.withTransaction {
            val now = System.currentTimeMillis()
            for (line in cart) {
                val product = db.productDao().getById(line.productId)
                    ?: throw IllegalArgumentException("Product not found")
                if (product.isSmartphone) {
                    if (line.imeis.isEmpty()) throw IllegalArgumentException("Smartphone issue requires IMEIs")
                    for (im in line.imeis) {
                        val unit = db.imeiUnitDao().getByImei(im)
                        if (unit == null || unit.productId != product.id || unit.status != "in_stock" || unit.receiptId == null) {
                            throw IllegalArgumentException("IMEI $im not available")
                        }
                        val receipt = db.stockReceiptDao().getById(unit.receiptId)
                            ?: throw IllegalArgumentException("Receipt missing for IMEI $im")
                        if (receipt.quantityRemaining <= 0) {
                            throw IllegalArgumentException("Receipt balance is inconsistent for $im")
                        }
                        db.imeiUnitDao().update(unit.copy(status = "with_salesman", salesmanId = salesmanId))
                        db.stockReceiptDao().update(receipt.copy(quantityRemaining = receipt.quantityRemaining - 1))
                        db.stockMovementDao().insert(
                            StockMovementEntity(
                                id = UUID.randomUUID().toString(),
                                salesmanId = salesmanId,
                                productId = product.id,
                                kind = "issue",
                                qty = 1,
                                unitPrice = product.sellingPrice,
                                unitCost = receipt.unitCost,
                                receiptId = receipt.id,
                                imei = im,
                                saleId = null,
                                retailerId = null,
                                createdAt = now
                            )
                        )
                    }
                } else {
                    if (line.qty <= 0) throw IllegalArgumentException("Quantity must be positive")
                    if (product.stockQty < line.qty) {
                        throw IllegalArgumentException("Not enough stock for ${product.name}")
                    }
                    var remaining = line.qty
                    val lots = db.stockReceiptDao().getAvailableFifo(product.id)
                    for (lot in lots) {
                        if (remaining == 0) break
                        val takeQty = min(remaining, lot.quantityRemaining)
                        db.stockReceiptDao().update(lot.copy(quantityRemaining = lot.quantityRemaining - takeQty))
                        db.stockMovementDao().insert(
                            StockMovementEntity(
                                id = UUID.randomUUID().toString(),
                                salesmanId = salesmanId,
                                productId = product.id,
                                kind = "issue",
                                qty = takeQty,
                                unitPrice = product.sellingPrice,
                                unitCost = lot.unitCost,
                                receiptId = lot.id,
                                imei = null,
                                saleId = null,
                                retailerId = null,
                                createdAt = now
                            )
                        )
                        remaining -= takeQty
                    }
                    if (remaining != 0) {
                        throw IllegalArgumentException("Receipt balances do not cover ${product.name}")
                    }
                    db.productDao().update(product.copy(stockQty = product.stockQty - line.qty))
                }
            }
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun recordSale(
        actorId: String,
        retailerId: String,
        cart: List<CartLine>,
        paid: Double,
        onBehalfOfSalesmanId: String? = null,
        discount: Double = 0.0,
        deliveryCharge: Double = 0.0
    ): String {
        val actor = requireActiveUser(actorId)
        val actorIsManager = isManager(actor)
        if (!actor.active || (!actorIsManager && !actor.permSales)) {
            throw IllegalStateException("Sales permission denied")
        }
        if (paid < 0) throw IllegalArgumentException("Paid amount cannot be negative")
        if (discount < 0 || deliveryCharge < 0) {
            throw IllegalArgumentException("Discount and delivery charge cannot be negative")
        }
        if (cart.isEmpty()) throw IllegalArgumentException("At least one sale item is required")

        val effectiveSalesmanId = if (actorIsManager && !onBehalfOfSalesmanId.isNullOrBlank()) {
            val sm = db.userDao().getById(onBehalfOfSalesmanId)
                ?: throw IllegalArgumentException("Salesman not found")
            if (!sm.active) throw IllegalStateException("Selected salesman is inactive")
            sm.id
        } else {
            actor.id
        }

        val result = db.withTransaction {
            val retailer = db.retailerDao().getById(retailerId)
                ?: throw IllegalArgumentException("Retailer not found")
            val retAssignments = db.retailerAssignmentDao().getForRetailer(retailerId)
            if (!actorIsManager && !isSalesmanAssigned(retailer, actor.id, retAssignments)) {
                throw IllegalStateException("Retailer not assigned to this salesman")
            }
            val block = db.dealerRiskDao().getBlock(retailerId)
            if (block?.blocked == true) {
                throw IllegalStateException("Dealer blocked by owner. New sales are not allowed; payments remain available.")
            }

            val now = System.currentTimeMillis()
            val saleId = UUID.randomUUID().toString()
            var subtotal = 0.0

            for (line in cart) {
                val product = db.productDao().getById(line.productId)
                    ?: throw IllegalArgumentException("Product not found")
                val price = line.unitPrice
                if (price < 0) throw IllegalArgumentException("Unit price cannot be negative")

                if (product.isSmartphone) {
                    if (line.imeis.isEmpty()) throw IllegalArgumentException("Smartphone sale requires valid IMEIs")
                    for (im in line.imeis) {
                        val unit = db.imeiUnitDao().getByImei(im)
                        if (unit == null || unit.productId != product.id || unit.status != "with_salesman" || unit.salesmanId != effectiveSalesmanId) {
                            throw IllegalArgumentException("IMEI $im not with salesman")
                        }
                        val receipt = unit.receiptId?.let { db.stockReceiptDao().getById(it) }
                        db.imeiUnitDao().update(unit.copy(status = "sold", retailerId = retailerId, soldAt = now))
                        db.stockMovementDao().insert(
                            StockMovementEntity(
                                id = UUID.randomUUID().toString(),
                                salesmanId = effectiveSalesmanId,
                                productId = product.id,
                                kind = "sale",
                                qty = 1,
                                unitPrice = price,
                                unitCost = receipt?.unitCost,
                                receiptId = receipt?.id,
                                imei = im,
                                saleId = saleId,
                                retailerId = retailerId,
                                createdAt = now
                            )
                        )
                        subtotal += price
                    }
                } else {
                    if (line.qty <= 0) throw IllegalArgumentException("Quantity must be positive")
                    val heldLots = getSalesmanHeldLotsFifo(effectiveSalesmanId, product.id)
                    val totalHeld = heldLots.sumOf { it.heldQty }
                    if (totalHeld < line.qty) {
                        throw IllegalArgumentException("Not enough ${product.name} in hand")
                    }
                    var remaining = line.qty
                    for (lot in heldLots) {
                        if (remaining == 0) break
                        val takeQty = min(remaining, lot.heldQty)
                        db.stockMovementDao().insert(
                            StockMovementEntity(
                                id = UUID.randomUUID().toString(),
                                salesmanId = effectiveSalesmanId,
                                productId = product.id,
                                kind = "sale",
                                qty = takeQty,
                                unitPrice = price,
                                unitCost = lot.unitCost,
                                receiptId = lot.receiptId,
                                imei = null,
                                saleId = saleId,
                                retailerId = retailerId,
                                createdAt = now
                            )
                        )
                        remaining -= takeQty
                        subtotal += price * takeQty
                    }
                }
            }

            if (discount > subtotal + 0.005) {
                throw IllegalArgumentException("Discount cannot exceed subtotal")
            }
            val saleTotal = (subtotal - discount + deliveryCharge).coerceAtLeast(0.0)
            if (paid > saleTotal + 0.005) throw IllegalArgumentException("Paid more than total")

            val srAssign = retAssignments.firstOrNull { it.salesmanId == effectiveSalesmanId && it.active }
            val allRetSales = db.saleDao().getByRetailer(retailerId)
            val allRetPays = db.retailerPaymentDao().getByRetailer(retailerId)
            val allRetRets = db.salesReturnDao().getByRetailer(retailerId).filter { it.resolution != "replaced" }

            if (srAssign != null && srAssign.creditLimit > 0.0) {
                val srExistingDue = (
                    allRetSales.filter { it.salesmanId == effectiveSalesmanId }.sumOf { it.total - it.paid } -
                        allRetPays.filter { it.salesmanId == effectiveSalesmanId }.sumOf { it.amount } -
                        allRetRets.filter { it.salesmanId == effectiveSalesmanId }.sumOf { it.refundAmount }
                    ).coerceAtLeast(0.0)
                val srProjected = srExistingDue + (saleTotal - paid)
                if (srProjected > srAssign.creditLimit + 0.01) {
                    throw IllegalStateException(
                        "SR credit limit exceeded: ${Formatters.money(srProjected)} > ${Formatters.money(srAssign.creditLimit)}"
                    )
                }
            }

            if (retailer.creditLimit > 0.0) {
                val existingSalesDue = allRetSales.sumOf { it.total - it.paid }
                val existingPaid = allRetPays.sumOf { it.amount }
                val existingReturns = allRetRets.sumOf { it.refundAmount }
                val existingDue = (existingSalesDue - existingPaid - existingReturns).coerceAtLeast(0.0)
                val projectedDue = existingDue + (saleTotal - paid)
                if (projectedDue > retailer.creditLimit + 0.01) {
                    throw IllegalStateException(
                        "Credit limit exceeded: ${Formatters.money(projectedDue)} > ${Formatters.money(retailer.creditLimit)}"
                    )
                }
            }

            db.saleDao().insert(
                SaleEntity(
                    id = saleId,
                    salesmanId = effectiveSalesmanId,
                    retailerId = retailerId,
                    subtotal = subtotal,
                    discount = discount,
                    deliveryCharge = deliveryCharge,
                    total = saleTotal,
                    paid = paid,
                    createdAt = now
                )
            )
            saleId
        }
        syncEngine.scheduleDebouncedPush()
        return result
    }

    suspend fun recordSalesReturn(
        actorId: String,
        saleId: String,
        productId: String,
        imei: String?,
        qty: Int,
        refundAmount: Double,
        resolution: String, // "refund_stock" | "damaged_rma" | "replaced"
        replacementImei: String? = null,
        note: String? = null
    ): SalesReturnEntity {
        val actor = requireActiveUser(actorId)
        val actorIsManager = isManager(actor)
        if (!actorIsManager && !actor.permReturns) {
            throw IllegalStateException("Returns permission denied")
        }
        if (resolution !in setOf("refund_stock", "damaged_rma", "replaced")) {
            throw IllegalArgumentException("Unsupported return resolution")
        }
        val cleanImei = imei?.trim()?.ifBlank { null }
        val cleanRepl = replacementImei?.trim()?.ifBlank { null }
        val effectiveRefund = if (resolution == "replaced") 0.0 else refundAmount
        if (effectiveRefund < 0.0) throw IllegalArgumentException("Refund amount cannot be negative")

        val res = db.withTransaction {
            val sale = db.saleDao().getById(saleId) ?: throw IllegalArgumentException("Invoice not found")
            if (!actorIsManager && sale.salesmanId != actor.id) {
                throw IllegalStateException("Invoice not yours")
            }
            val product = db.productDao().getById(productId) ?: throw IllegalArgumentException("Product not found")
            val saleMoves = db.stockMovementDao().getBySaleId(saleId).filter { it.productId == productId && it.kind == "sale" }
            if (saleMoves.isEmpty()) throw IllegalArgumentException("Product is not part of this invoice")
            val existingReturns = db.salesReturnDao().getBySaleId(saleId)
            val now = System.currentTimeMillis()

            val effectiveQty = if (product.isSmartphone) 1 else qty
            if (effectiveQty <= 0) throw IllegalArgumentException("Quantity must be positive")

            if (product.isSmartphone) {
                val targetImei = cleanImei ?: throw IllegalArgumentException("Smartphone return requires an IMEI")
                if (saleMoves.none { it.imei == targetImei }) {
                    throw IllegalArgumentException("IMEI $targetImei is not in this invoice")
                }
                if (existingReturns.any { it.imei == targetImei }) {
                    throw IllegalStateException("Return already recorded for IMEI $targetImei")
                }
                val unit = db.imeiUnitDao().getByImei(targetImei)
                    ?: throw IllegalArgumentException("IMEI not found in inventory")
                if (unit.status != "sold") {
                    throw IllegalStateException("IMEI status must be sold (found ${unit.status})")
                }
                when (resolution) {
                    "refund_stock" -> {
                        db.imeiUnitDao().update(unit.copy(status = "in_stock", salesmanId = null, retailerId = null, soldAt = null))
                        unit.receiptId?.let { rid ->
                            db.stockReceiptDao().getById(rid)?.let { rec ->
                                db.stockReceiptDao().update(
                                    rec.copy(quantityRemaining = min(rec.quantityReceived, rec.quantityRemaining + 1))
                                )
                            }
                        }
                    }
                    "damaged_rma" -> {
                        db.imeiUnitDao().update(unit.copy(status = "damaged", salesmanId = null, retailerId = null))
                    }
                    "replaced" -> {
                        val newImei = cleanRepl ?: throw IllegalArgumentException("Replacement IMEI is required")
                        if (!Formatters.isValidImeiFormat(newImei)) throw IllegalArgumentException("Invalid replacement IMEI")
                        if (newImei == targetImei) throw IllegalArgumentException("Replacement IMEI must be different")
                        val replUnit = db.imeiUnitDao().getByImei(newImei)
                            ?: throw IllegalArgumentException("Replacement IMEI not found")
                        val allowedSource = replUnit.productId == product.id && (
                            replUnit.status == "in_stock" ||
                                (replUnit.status == "with_salesman" && replUnit.salesmanId == sale.salesmanId)
                            )
                        if (!allowedSource) {
                            throw IllegalStateException("Replacement IMEI is not available in warehouse or with the salesman")
                        }
                        if (replUnit.status == "in_stock" && replUnit.receiptId != null) {
                            val rec = db.stockReceiptDao().getById(replUnit.receiptId)
                                ?: throw IllegalStateException("Receipt missing for replacement IMEI")
                            if (rec.quantityRemaining <= 0) throw IllegalStateException("Replacement receipt depleted")
                            db.stockReceiptDao().update(rec.copy(quantityRemaining = rec.quantityRemaining - 1))
                        }
                        db.imeiUnitDao().update(unit.copy(status = "damaged", salesmanId = null, retailerId = null))
                        db.imeiUnitDao().update(
                            replUnit.copy(
                                status = "sold",
                                salesmanId = sale.salesmanId,
                                retailerId = sale.retailerId,
                                soldAt = now
                            )
                        )
                    }
                }
            } else {
                if (resolution == "replaced") {
                    throw IllegalArgumentException("Warranty IMEI swap is only for smartphones")
                }
                val soldQty = saleMoves.sumOf { it.qty }
                val alreadyReturned = existingReturns.filter { it.productId == productId }.sumOf { it.qty }
                if (alreadyReturned + effectiveQty > soldQty) {
                    throw IllegalArgumentException("Return qty exceeds remaining sold qty (${soldQty - alreadyReturned})")
                }
                if (resolution == "refund_stock") {
                    db.productDao().update(product.copy(stockQty = product.stockQty + effectiveQty))
                    var rem = effectiveQty
                    for (m in saleMoves) {
                        if (rem == 0) break
                        val rid = m.receiptId ?: continue
                        val rec = db.stockReceiptDao().getById(rid) ?: continue
                        val room = max(0, rec.quantityReceived - rec.quantityRemaining)
                        val restoreQty = minOf(rem, m.qty, room)
                        if (restoreQty > 0) {
                            db.stockReceiptDao().update(rec.copy(quantityRemaining = rec.quantityRemaining + restoreQty))
                            rem -= restoreQty
                        }
                    }
                }
            }

            val ret = SalesReturnEntity(
                id = UUID.randomUUID().toString(),
                saleId = sale.id,
                retailerId = sale.retailerId,
                salesmanId = sale.salesmanId,
                productId = product.id,
                imei = if (product.isSmartphone) cleanImei else null,
                qty = effectiveQty,
                refundAmount = effectiveRefund,
                resolution = resolution,
                replacementImei = if (resolution == "replaced") cleanRepl else null,
                note = note?.trim()?.ifBlank { null },
                createdBy = actor.id,
                createdAt = now
            )
            db.salesReturnDao().insert(ret)
            insertAudit(
                actor.id,
                "sales_return",
                "sales_returns",
                ret.id,
                note?.trim()?.ifBlank { null } ?: resolution,
                saleId,
                "${product.name} x$effectiveQty ($resolution) = ${Formatters.money(effectiveRefund)}",
                now
            )
            ret
        }
        syncEngine.scheduleDebouncedPush()
        return res
    }

    suspend fun recordPurchaseReturn(
        actorId: String,
        supplier: String,
        productId: String,
        receiptId: String? = null,
        imei: String? = null,
        qty: Int,
        creditAmount: Double,
        note: String? = null
    ): PurchaseReturnEntity {
        val actor = requireActiveAdmin(actorId)
        val cleanSupplier = supplier.trim()
        if (cleanSupplier.isEmpty()) throw IllegalArgumentException("Supplier is required")
        if (creditAmount < 0) throw IllegalArgumentException("Credit amount cannot be negative")
        val cleanImei = imei?.trim()?.ifBlank { null }

        val res = db.withTransaction {
            val product = db.productDao().getById(productId) ?: throw IllegalArgumentException("Product not found")
            val now = System.currentTimeMillis()
            val effectiveQty = if (product.isSmartphone) 1 else qty
            if (effectiveQty <= 0) throw IllegalArgumentException("Quantity must be positive")
            var resolvedReceiptId = receiptId

            if (product.isSmartphone) {
                val targetImei = cleanImei ?: throw IllegalArgumentException("Smartphone return requires an IMEI")
                if (!Formatters.isValidImeiFormat(targetImei)) throw IllegalArgumentException("Invalid IMEI")
                val unit = db.imeiUnitDao().getByImei(targetImei) ?: throw IllegalArgumentException("IMEI not found")
                if (unit.productId != productId || unit.status != "in_stock") {
                    throw IllegalStateException("Only in-stock IMEIs can be returned to supplier (status: ${unit.status})")
                }
                val rec = unit.receiptId?.let { db.stockReceiptDao().getById(it) }
                if (rec != null) {
                    if (!rec.supplier.trim().equals(cleanSupplier, ignoreCase = true)) {
                        throw IllegalArgumentException("IMEI belongs to supplier ${rec.supplier}, not $cleanSupplier")
                    }
                    if (rec.quantityRemaining > 0) {
                        db.stockReceiptDao().update(rec.copy(quantityRemaining = rec.quantityRemaining - 1))
                    }
                    resolvedReceiptId = rec.id
                }
                db.imeiUnitDao().update(unit.copy(status = "returned_supplier", salesmanId = null, retailerId = null))
            } else {
                if (product.stockQty < effectiveQty) {
                    throw IllegalStateException("Insufficient warehouse stock for ${product.name}")
                }
                val allSupplierRecs = db.stockReceiptDao().getForProduct(productId)
                    .filter { it.supplier.trim().equals(cleanSupplier, ignoreCase = true) && it.quantityRemaining > 0 }
                val ordered = if (!receiptId.isNullOrBlank()) {
                    val chosen = allSupplierRecs.filter { it.id == receiptId }
                    chosen + allSupplierRecs.filter { it.id != receiptId }
                } else {
                    allSupplierRecs
                }
                if (ordered.sumOf { it.quantityRemaining } < effectiveQty) {
                    throw IllegalStateException("Supplier receipt balance does not cover return qty")
                }
                var rem = effectiveQty
                for (rec in ordered) {
                    if (rem == 0) break
                    val deduct = min(rem, rec.quantityRemaining)
                    db.stockReceiptDao().update(rec.copy(quantityRemaining = rec.quantityRemaining - deduct))
                    if (resolvedReceiptId == null) resolvedReceiptId = rec.id
                    rem -= deduct
                }
                db.productDao().update(product.copy(stockQty = product.stockQty - effectiveQty))
            }

            val pr = PurchaseReturnEntity(
                id = UUID.randomUUID().toString(),
                supplier = cleanSupplier,
                productId = product.id,
                receiptId = resolvedReceiptId,
                imei = if (product.isSmartphone) cleanImei else null,
                qty = effectiveQty,
                creditAmount = creditAmount,
                note = note?.trim()?.ifBlank { null },
                createdBy = actor.id,
                createdAt = now
            )
            db.purchaseReturnDao().insert(pr)
            insertAudit(
                actor.id,
                "purchase_return",
                "purchase_returns",
                pr.id,
                note?.trim()?.ifBlank { null } ?: "Supplier purchase return",
                cleanSupplier,
                "${product.name} x$effectiveQty = ${Formatters.money(creditAmount)}",
                now
            )
            pr
        }
        syncEngine.scheduleDebouncedPush()
        return res
    }

    suspend fun addExpense(
        actorId: String,
        category: String,
        title: String,
        amount: Double,
        salesmanId: String?,
        spentOn: String,
        note: String?
    ): ExpenseEntity {
        val actor = requireActiveUser(actorId)
        val cleanTitle = title.trim()
        val cleanCat = category.trim().ifBlank { "other" }
        val cleanDate = spentOn.trim().ifBlank { Formatters.todayIsoDhaka() }
        if (cleanTitle.isEmpty()) throw IllegalArgumentException("Expense title is required")
        if (amount <= 0) throw IllegalArgumentException("Positive expense amount required")
        val targetSalesman = if (isManager(actor)) salesmanId?.ifBlank { null } else actor.id
        val now = System.currentTimeMillis()
        val entity = ExpenseEntity(
            id = UUID.randomUUID().toString(),
            category = cleanCat,
            title = cleanTitle,
            amount = amount,
            salesmanId = targetSalesman,
            spentOn = cleanDate,
            note = note?.trim()?.ifBlank { null },
            createdBy = actor.id,
            createdAt = now
        )
        db.withTransaction {
            db.expenseDao().insert(entity)
            insertAudit(
                actor.id,
                "add_expense",
                "expenses",
                entity.id,
                cleanTitle,
                null,
                "$cleanCat: ${Formatters.money(amount)}",
                now
            )
        }
        syncEngine.scheduleDebouncedPush()
        return entity
    }

    suspend fun returnStock(
        actorId: String,
        salesmanId: String,
        cart: List<CartLine>,
        damaged: Boolean
    ) {
        val actor = requireActiveUser(actorId)
        val actorIsManager = isManager(actor)
        if (!actorIsManager && actor.id != salesmanId) {
            throw IllegalStateException("Forbidden")
        }
        if (!actorIsManager && !actor.permReturns) {
            throw IllegalStateException("Returns permission denied")
        }
        if (cart.isEmpty()) throw IllegalArgumentException("At least one return item is required")

        db.withTransaction {
            val now = System.currentTimeMillis()
            val kind = if (damaged) "damage" else "return"
            for (line in cart) {
                val product = db.productDao().getById(line.productId)
                    ?: throw IllegalArgumentException("Product not found")
                if (product.isSmartphone) {
                    if (line.imeis.isEmpty()) throw IllegalArgumentException("Smartphone return requires valid IMEIs")
                    for (im in line.imeis) {
                        val unit = db.imeiUnitDao().getByImei(im)
                        if (unit == null || unit.productId != product.id || unit.status != "with_salesman" || unit.salesmanId != salesmanId) {
                            throw IllegalArgumentException("IMEI $im not with this salesman")
                        }
                        val receipt = unit.receiptId?.let { db.stockReceiptDao().getById(it) }
                        db.imeiUnitDao().update(
                            unit.copy(
                                status = if (damaged) "damaged" else "in_stock",
                                salesmanId = null
                            )
                        )
                        if (!damaged && receipt != null) {
                            if (receipt.quantityRemaining >= receipt.quantityReceived) {
                                throw IllegalStateException("IMEI receipt stock is inconsistent")
                            }
                            db.stockReceiptDao().update(
                                receipt.copy(quantityRemaining = receipt.quantityRemaining + 1)
                            )
                        }
                        db.stockMovementDao().insert(
                            StockMovementEntity(
                                id = UUID.randomUUID().toString(),
                                salesmanId = salesmanId,
                                productId = product.id,
                                kind = kind,
                                qty = 1,
                                unitPrice = product.sellingPrice,
                                unitCost = receipt?.unitCost,
                                receiptId = receipt?.id,
                                imei = im,
                                saleId = null,
                                retailerId = null,
                                createdAt = now
                            )
                        )
                    }
                } else {
                    if (line.qty <= 0) throw IllegalArgumentException("Quantity must be positive")
                    val heldLots = getSalesmanHeldLotsFifo(salesmanId, product.id).reversed()
                    val totalHeld = heldLots.sumOf { it.heldQty }
                    if (totalHeld < line.qty) {
                        throw IllegalArgumentException("Return more than held for ${product.name}")
                    }
                    var remaining = line.qty
                    for (lot in heldLots) {
                        if (remaining == 0) break
                        val takeQty = min(remaining, lot.heldQty)
                        db.stockMovementDao().insert(
                            StockMovementEntity(
                                id = UUID.randomUUID().toString(),
                                salesmanId = salesmanId,
                                productId = product.id,
                                kind = kind,
                                qty = takeQty,
                                unitPrice = product.sellingPrice,
                                unitCost = lot.unitCost,
                                receiptId = lot.receiptId,
                                imei = null,
                                saleId = null,
                                retailerId = null,
                                createdAt = now
                            )
                        )
                        if (!damaged) {
                            val receipt = db.stockReceiptDao().getById(lot.receiptId)
                                ?: throw IllegalStateException("Receipt missing")
                            if (receipt.quantityRemaining + takeQty > receipt.quantityReceived) {
                                throw IllegalStateException("Receipt stock is inconsistent")
                            }
                            db.stockReceiptDao().update(
                                receipt.copy(quantityRemaining = receipt.quantityRemaining + takeQty)
                            )
                        }
                        remaining -= takeQty
                    }
                    if (!damaged) {
                        db.productDao().update(product.copy(stockQty = product.stockQty + line.qty))
                    }
                }
            }
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun addRetailer(
        actorId: String,
        name: String,
        phone: String?,
        address: String?,
        salesmanId: String,
        creditLimit: Double = 0.0,
        defaultDiscountPercent: Double = 0.0,
        paymentDueDays: Int = 30,
        extraAssignments: List<RetailerAssignmentInput> = emptyList(),
        openingBalance: Double = 0.0,
        openingDate: String? = null
    ) {
        val actor = requireActiveUser(actorId)
        val actorIsManager = isManager(actor)
        if (!actorIsManager && !actor.permRetailerManage) {
            throw IllegalStateException("Retailer management permission denied")
        }
        val cleanName = name.trim()
        if (cleanName.isEmpty()) throw IllegalArgumentException("Retailer name is required")
        if (creditLimit < 0.0) throw IllegalArgumentException("Credit limit cannot be negative")
        if (openingBalance < 0.0) throw IllegalArgumentException("Opening balance cannot be negative")
        if (defaultDiscountPercent < 0.0 || defaultDiscountPercent > 100.0) {
            throw IllegalArgumentException("Discount percent must be between 0 and 100")
        }
        val cleanDueDays = if (paymentDueDays <= 0) 30 else paymentDueDays.coerceIn(1, 365)
        val targetSalesman = if (actorIsManager) salesmanId else actor.id
        val effectiveLimit = if (actorIsManager) creditLimit else 0.0
        val effectiveDiscount = if (actorIsManager) defaultDiscountPercent else 0.0
        val effectiveDueDays = if (actorIsManager) cleanDueDays else 30
        val now = System.currentTimeMillis()
        val retailerId = UUID.randomUUID().toString()

        db.withTransaction {
            db.retailerDao().insert(
                RetailerEntity(
                    id = retailerId,
                    name = cleanName,
                    phone = phone?.trim()?.ifBlank { null },
                    address = address?.trim()?.ifBlank { null },
                    salesmanId = targetSalesman,
                    creditLimit = effectiveLimit,
                    defaultDiscountPercent = effectiveDiscount,
                    paymentDueDays = effectiveDueDays,
                    createdAt = now
                )
            )
            val assignmentInputs = if (actorIsManager) {
                val combined = (listOf(RetailerAssignmentInput(targetSalesman, "", effectiveLimit, effectiveDiscount, effectiveDueDays)) + extraAssignments)
                    .filter { it.salesmanId.isNotBlank() }
                    .distinctBy { it.salesmanId }
                combined
            } else {
                listOf(RetailerAssignmentInput(targetSalesman, "", 0.0, 0.0, 30))
            }
            val assignEntities = assignmentInputs.mapIndexed { idx, input ->
                RetailerSalesmanAssignmentEntity(
                    id = "${retailerId}_${input.salesmanId}",
                    retailerId = retailerId,
                    salesmanId = input.salesmanId,
                    brandScope = input.brandScope.trim(),
                    creditLimit = input.creditLimit.coerceAtLeast(0.0),
                    discountPercent = input.discountPercent.coerceIn(0.0, 100.0),
                    paymentDueDays = if (input.paymentDueDays <= 0) effectiveDueDays else input.paymentDueDays.coerceIn(1, 365),
                    active = true,
                    assignedBy = actor.id,
                    createdAt = now + idx
                )
            }
            if (assignEntities.isNotEmpty()) {
                db.retailerAssignmentDao().insertAll(assignEntities)
            }

            if (openingBalance > 0.0) {
                val openingMillis = resolveOpeningBalanceTimestamp(openingDate, now)
                db.saleDao().insert(
                    SaleEntity(
                        id = UUID.randomUUID().toString(),
                        salesmanId = targetSalesman,
                        retailerId = retailerId,
                        subtotal = openingBalance,
                        discount = 0.0,
                        deliveryCharge = 0.0,
                        total = openingBalance,
                        paid = 0.0,
                        createdAt = openingMillis
                    )
                )
            }
        }
        syncEngine.scheduleDebouncedPush()
    }

    private fun resolveOpeningBalanceTimestamp(openingDate: String?, fallbackNow: Long): Long {
        if (!openingDate.isNullOrBlank()) {
            Formatters.parseLocalDateStartMillis(openingDate)?.let { return it }
        }
        // Default opening balance date to start of yesterday in Dhaka time so it counts in dues/ledger without inflating Today's Sales
        return runCatching {
            LocalDate.now(Formatters.DHAKA_ZONE)
                .minusDays(1)
                .atStartOfDay(Formatters.DHAKA_ZONE)
                .toInstant()
                .toEpochMilli()
        }.getOrElse { fallbackNow - 86_400_000L }
    }

    suspend fun importRetailersBatch(
        actorId: String,
        lines: List<BulkRetailerImportLine>,
        defaultOpeningDate: String?
    ): BulkRetailerImportSummary {
        val actor = requireActiveUser(actorId)
        val actorIsManager = isManager(actor)
        if (!actorIsManager && !actor.permRetailerManage) {
            throw IllegalStateException("Retailer management permission denied")
        }
        val validLines = lines.filter { it.isValid }
        if (validLines.isEmpty()) {
            throw IllegalArgumentException("No valid new retailers to import")
        }

        var createdRetailers = 0
        var openingEntries = 0
        var openingTotal = 0.0
        var skipped = lines.count { it.isDuplicate }

        db.withTransaction {
            val now = System.currentTimeMillis()
            val existingRetailerMap = db.retailerDao().getAll().associateBy { r ->
                val cleanName = r.name.trim().lowercase().replace(Regex("\\s+"), " ")
                val cleanPhone = r.phone?.filter { it.isDigit() }?.takeLast(10).orEmpty()
                "$cleanName|$cleanPhone"
            }.toMutableMap()

            validLines.forEachIndexed { idx, line ->
                val cleanName = line.name.trim()
                val cleanPhone = line.phone?.trim()?.ifBlank { null }
                val key = "${cleanName.lowercase().replace(Regex("\\s+"), " ")}|${cleanPhone?.filter { it.isDigit() }?.takeLast(10).orEmpty()}"

                var retailerId: String
                val existingRetailer = existingRetailerMap[key]

                val targetSr = if (actorIsManager && line.salesmanId.isNotBlank()) line.salesmanId else actor.id
                val effectiveLimit = if (actorIsManager) line.creditLimit.coerceAtLeast(0.0) else 0.0
                val effectiveDisc = if (actorIsManager) line.discountPercent.coerceIn(0.0, 100.0) else 0.0
                val effectiveDays = if (actorIsManager) (if (line.paymentDueDays <= 0) 30 else line.paymentDueDays.coerceIn(1, 365)) else 30

                if (existingRetailer != null) {
                    retailerId = existingRetailer.id
                } else {
                    retailerId = UUID.randomUUID().toString()
                    db.retailerDao().insert(
                        RetailerEntity(
                            id = retailerId,
                            name = cleanName,
                            phone = cleanPhone,
                            address = line.address?.trim()?.ifBlank { null },
                            salesmanId = targetSr,
                            creditLimit = effectiveLimit,
                            defaultDiscountPercent = effectiveDisc,
                            paymentDueDays = effectiveDays,
                            createdAt = now + idx
                        )
                    )
                    db.retailerAssignmentDao().insertAll(
                        listOf(
                            RetailerSalesmanAssignmentEntity(
                                id = "${retailerId}_$targetSr",
                                retailerId = retailerId,
                                salesmanId = targetSr,
                                brandScope = "",
                                creditLimit = effectiveLimit,
                                discountPercent = effectiveDisc,
                                paymentDueDays = effectiveDays,
                                active = true,
                                assignedBy = actor.id,
                                createdAt = now + idx
                            )
                        )
                    )
                    val newR = db.retailerDao().getById(retailerId)
                    if (newR != null) existingRetailerMap[key] = newR
                    createdRetailers++
                }

                val targetSrForEntry = existingRetailer?.salesmanId ?: targetSr

                if (line.openingBalance > 0.0) {
                    val openingMillis = resolveOpeningBalanceTimestamp(line.openingDate ?: defaultOpeningDate, now + idx)
                    db.saleDao().insert(
                        SaleEntity(
                            id = UUID.randomUUID().toString(),
                            salesmanId = targetSrForEntry,
                            retailerId = retailerId,
                            subtotal = line.openingBalance,
                            discount = 0.0,
                            deliveryCharge = 0.0,
                            total = line.openingBalance,
                            paid = 0.0,
                            createdAt = openingMillis + idx
                        )
                    )
                    openingEntries++
                    openingTotal += line.openingBalance
                }
                if (line.openingPaid > 0.0) {
                    val openingMillis = resolveOpeningBalanceTimestamp(line.openingDate ?: defaultOpeningDate, now + idx)
                    db.retailerPaymentDao().insert(
                        RetailerPaymentEntity(
                            id = UUID.randomUUID().toString(),
                            retailerId = retailerId,
                            salesmanId = targetSrForEntry,
                            amount = line.openingPaid,
                            note = line.openingNotes?.takeIf { it.isNotBlank() }
                                ?: "Opening Paid / Previous Advance (${line.openingReference ?: "Excel"})",
                            createdAt = openingMillis + idx + 1L
                        )
                    )
                }
            }

            db.auditAndExportDao().insertAudit(
                BusinessAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actor = actor.id,
                    action = "retailer_excel_bulk_import",
                    entity = "retailers",
                    entityId = UUID.randomUUID().toString(),
                    reason = "Excel import: $createdRetailers retailers, $openingEntries opening balances (total $openingTotal)",
                    beforeData = null,
                    afterData = JSONObject()
                        .put("created_retailers", createdRetailers)
                        .put("opening_entries", openingEntries)
                        .put("opening_total", openingTotal)
                        .toString(),
                    createdAt = now
                )
            )
        }

        syncEngine.scheduleDebouncedPush()
        return BulkRetailerImportSummary(
            createdRetailers = createdRetailers,
            openingEntriesCreated = openingEntries,
            totalOpeningBalance = openingTotal,
            skippedDuplicates = skipped
        )
    }

    suspend fun setRetailerAssignments(
        actorId: String,
        retailerId: String,
        primarySalesmanId: String,
        assignments: List<RetailerAssignmentInput>,
        reason: String = "Updated SR assignments"
    ) {
        val actor = requireActiveAdmin(actorId)
        val cleanReason = reason.trim().ifBlank { "Updated SR assignments" }
        db.withTransaction {
            val retailer = db.retailerDao().getById(retailerId)
                ?: throw IllegalArgumentException("Retailer not found")
            val merged = (
                assignments.filter { it.salesmanId.isNotBlank() } +
                    listOf(
                        RetailerAssignmentInput(
                            salesmanId = primarySalesmanId.ifBlank { retailer.salesmanId },
                            brandScope = "",
                            creditLimit = retailer.creditLimit,
                            discountPercent = retailer.defaultDiscountPercent,
                            paymentDueDays = retailer.paymentDueDays
                        )
                    )
                ).distinctBy { it.salesmanId }

            val chosenPrimary = primarySalesmanId.takeIf { it.isNotBlank() }
                ?: merged.firstOrNull()?.salesmanId
                ?: retailer.salesmanId
            val primaryUser = db.userDao().getById(chosenPrimary)
                ?: throw IllegalArgumentException("Primary salesman not found")
            if (!primaryUser.active) throw IllegalStateException("Primary salesman is inactive")

            for (a in merged) {
                val u = db.userDao().getById(a.salesmanId) ?: throw IllegalArgumentException("Assigned salesman not found")
                if (!u.active) throw IllegalStateException("Assigned salesman ${u.fullName} is inactive")
                if (a.creditLimit < 0.0) throw IllegalArgumentException("Credit limit cannot be negative")
                if (a.discountPercent < 0.0 || a.discountPercent > 100.0) throw IllegalArgumentException("Discount must be 0..100%")
            }

            val existing = db.retailerAssignmentDao().getForRetailer(retailerId)
            val now = System.currentTimeMillis()
            val newIds = merged.map { "${retailerId}_${it.salesmanId}" }.toSet()
            val removedPairs = existing
                .filter { it.id !in newIds }
                .map { "retailer_salesman_assignments" to it.id }
            if (removedPairs.isNotEmpty()) {
                syncEngine.enqueueDeletes(removedPairs)
            }
            db.retailerAssignmentDao().deleteByRetailer(retailerId)
            db.retailerAssignmentDao().insertAll(
                merged.mapIndexed { idx, input ->
                    RetailerSalesmanAssignmentEntity(
                        id = "${retailerId}_${input.salesmanId}",
                        retailerId = retailerId,
                        salesmanId = input.salesmanId,
                        brandScope = input.brandScope.trim(),
                        creditLimit = input.creditLimit.coerceAtLeast(0.0),
                        discountPercent = input.discountPercent.coerceIn(0.0, 100.0),
                        paymentDueDays = if (input.paymentDueDays <= 0) retailer.paymentDueDays.coerceIn(1, 365) else input.paymentDueDays.coerceIn(1, 365),
                        active = true,
                        assignedBy = actor.id,
                        createdAt = now + idx
                    )
                }
            )
            db.retailerDao().update(retailer.copy(salesmanId = chosenPrimary))
            insertAudit(
                actor = actor.id,
                action = "retailer_assignments",
                entity = "retailer_salesman_assignments",
                entityId = retailerId,
                reason = cleanReason,
                before = existing.joinToString(",") { "${it.salesmanId}(${it.brandScope})" },
                after = merged.joinToString(",") { "${it.salesmanId}(${it.brandScope})" },
                createdAt = now
            )
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun bulkReassignRetailersToSalesman(
        actorId: String,
        retailerIds: List<String>,
        targetSalesmanId: String,
        reason: String = "Bulk SR reassignment",
        reassignOpeningBalances: Boolean = true
    ): Int {
        val actor = requireActiveAdmin(actorId)
        val cleanIds = retailerIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        require(cleanIds.isNotEmpty()) { "Select at least one retailer" }
        val cleanReason = reason.trim().ifBlank { "Bulk SR reassignment" }
        var updatedCount = 0
        db.withTransaction {
            val targetUser = db.userDao().getById(targetSalesmanId)
                ?: throw IllegalArgumentException("Target salesman not found")
            if (!targetUser.active) throw IllegalStateException("Target salesman is inactive")
            val now = System.currentTimeMillis()
            cleanIds.forEachIndexed { idx, rid ->
                val retailer = db.retailerDao().getById(rid) ?: return@forEachIndexed
                val oldSm = retailer.salesmanId
                db.retailerDao().update(retailer.copy(salesmanId = targetSalesmanId))
                val existingAssign = db.retailerAssignmentDao().getForRetailer(rid)
                val targetAssign = existingAssign.firstOrNull { it.salesmanId == targetSalesmanId }
                if (targetAssign == null) {
                    db.retailerAssignmentDao().insertAll(
                        listOf(
                            RetailerSalesmanAssignmentEntity(
                                id = "${rid}_${targetSalesmanId}",
                                retailerId = rid,
                                salesmanId = targetSalesmanId,
                                brandScope = "",
                                creditLimit = retailer.creditLimit,
                                discountPercent = retailer.defaultDiscountPercent,
                                paymentDueDays = retailer.paymentDueDays.coerceIn(1, 365),
                                active = true,
                                assignedBy = actor.id,
                                createdAt = now + idx
                            )
                        )
                    )
                } else if (!targetAssign.active) {
                    db.retailerAssignmentDao().insertAll(listOf(targetAssign.copy(active = true, assignedBy = actor.id)))
                }
                if (reassignOpeningBalances) {
                    db.saleDao().getByRetailer(rid).forEach { s ->
                        if (s.id.startsWith(SupabaseSchema.TROYEE_OPENING_SALE_PREFIX) && s.salesmanId != targetSalesmanId) {
                            db.saleDao().update(s.copy(salesmanId = targetSalesmanId))
                        }
                    }
                    db.retailerPaymentDao().getByRetailer(rid).forEach { p ->
                        if (p.id.startsWith(SupabaseSchema.TROYEE_OPENING_CREDIT_PREFIX) && p.salesmanId != targetSalesmanId) {
                            db.retailerPaymentDao().update(p.copy(salesmanId = targetSalesmanId))
                        }
                    }
                }
                insertAudit(
                    actor = actor.id,
                    action = "bulk_sr_reassign",
                    entity = "retailers",
                    entityId = rid,
                    reason = cleanReason,
                    before = oldSm,
                    after = "$targetSalesmanId (opening=$reassignOpeningBalances)",
                    createdAt = now + idx
                )
                updatedCount++
            }
        }
        syncEngine.scheduleDebouncedPush()
        return updatedCount
    }

    suspend fun bulkUpdateRetailerContacts(
        actorId: String,
        updates: List<Triple<String, String?, String?>> // retailerId, phone, address
    ): Int {
        val actor = requireActiveAdmin(actorId)
        var count = 0
        db.withTransaction {
            val now = System.currentTimeMillis()
            updates.forEachIndexed { idx, (rid, phone, addr) ->
                val retailer = db.retailerDao().getById(rid) ?: return@forEachIndexed
                val cleanPhone = phone?.trim()?.ifBlank { null }
                val cleanAddr = addr?.trim()?.ifBlank { null }
                if (cleanPhone == null && cleanAddr == null) return@forEachIndexed
                val updated = retailer.copy(
                    phone = cleanPhone ?: retailer.phone,
                    address = cleanAddr ?: retailer.address
                )
                if (updated != retailer) {
                    db.retailerDao().update(updated)
                    insertAudit(
                        actor = actor.id,
                        action = "bulk_contact_update",
                        entity = "retailers",
                        entityId = rid,
                        reason = "Bulk contact enrichment",
                        before = "phone=${retailer.phone},addr=${retailer.address}",
                        after = "phone=${updated.phone},addr=${updated.address}",
                        createdAt = now + idx
                    )
                    count++
                }
            }
        }
        if (count > 0) syncEngine.scheduleDebouncedPush()
        return count
    }

    suspend fun convertProductToImeiTracked(
        actorId: String,
        productId: String,
        imeis: List<String>,
        warrantyMonths: Int = 12,
        note: String? = null
    ) {
        val actor = requireActiveAdmin(actorId)
        val cleanImeis = imeis.map { Formatters.extractImei(it) }.filter { it.isNotEmpty() }
        require(warrantyMonths in 1..60) { "Warranty must be between 1 and 60 months" }
        db.withTransaction {
            val product = db.productDao().getById(productId)
                ?: throw IllegalArgumentException("Product not found")
            if (product.isSmartphone) throw IllegalStateException("Product is already IMEI-tracked")
            if (product.stockQty <= 0) throw IllegalStateException("Product has zero closing stock to convert")
            if (cleanImeis.isEmpty() || cleanImeis.size > product.stockQty) {
                throw IllegalArgumentException("Provide between 1 and ${product.stockQty} unique IMEIs to preserve stock value")
            }
            if (cleanImeis.toSet().size != cleanImeis.size) {
                throw IllegalArgumentException("Duplicate IMEI found in conversion list")
            }
            for (im in cleanImeis) {
                if (!Formatters.isValidImeiFormat(im)) {
                    throw IllegalArgumentException("Invalid 15-digit IMEI checksum: $im")
                }
                if (db.imeiUnitDao().getByImei(im) != null) {
                    throw IllegalArgumentException("IMEI already registered: $im")
                }
            }
            val now = System.currentTimeMillis()
            val today = Formatters.todayIsoDhaka()
            val remainingQty = product.stockQty - cleanImeis.size
            val receiptId = UUID.randomUUID().toString()
            val nextOrder = db.stockReceiptDao().maxOrder() + 1L
            val cleanNote = note?.trim()?.ifBlank { null } ?: "Converted closing stock to IMEI tracking"
            db.stockReceiptDao().insert(
                StockReceiptEntity(
                    id = receiptId,
                    receiptOrder = nextOrder,
                    productId = productId,
                    supplier = "IMEI Conversion (Closing Stock)",
                    purchaseReference = "CONV-$today-${nextOrder}",
                    batchReference = "TROYEE_IMEI_CONV",
                    quantityReceived = cleanImeis.size,
                    quantityRemaining = cleanImeis.size,
                    unitCost = product.costPrice ?: 0.0,
                    receivedOn = today,
                    note = cleanNote,
                    createdBy = actor.id,
                    createdAt = now
                )
            )
            val units = cleanImeis.mapIndexed { idx, im ->
                ImeiUnitEntity(
                    id = UUID.randomUUID().toString(),
                    imei = im,
                    productId = productId,
                    receiptId = receiptId,
                    status = "in_stock",
                    salesmanId = null,
                    retailerId = null,
                    warrantyMonths = warrantyMonths,
                    createdAt = now + idx
                )
            }
            db.imeiUnitDao().insertAll(units)

            if (remainingQty > 0) {
                val remainderId = UUID.randomUUID().toString()
                db.productDao().insert(
                    ProductEntity(
                        id = remainderId,
                        name = "${product.name} (Non-IMEI Remaining)",
                        model = product.model,
                        sellingPrice = product.sellingPrice,
                        costPrice = product.costPrice,
                        isSmartphone = false,
                        stockQty = remainingQty,
                        lowStockThreshold = 0,
                        createdAt = now
                    )
                )
                db.productDao().update(product.copy(isSmartphone = true, stockQty = cleanImeis.size))
            } else {
                db.productDao().update(product.copy(isSmartphone = true))
            }

            insertAudit(
                actor = actor.id,
                action = "imei_conversion",
                entity = "products",
                entityId = productId,
                reason = cleanNote,
                before = "is_smartphone=false,qty=${product.stockQty}",
                after = "is_smartphone=true,imeis=${cleanImeis.size},remaining=$remainingQty,warranty=${warrantyMonths}m",
                createdAt = now
            )
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun submitRetailerTermsChangeRequest(
        actorId: String,
        retailerId: String,
        proposedCreditLimit: Double,
        proposedDiscountPercent: Double,
        proposedPaymentDueDays: Int,
        reason: String
    ): RetailerApprovalRequestEntity {
        val actor = requireActiveUser(actorId)
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) throw IllegalArgumentException("Reason (>= 3 chars) required")
        if (proposedCreditLimit < 0.0) throw IllegalArgumentException("Credit limit cannot be negative")
        if (proposedDiscountPercent < 0.0 || proposedDiscountPercent > 100.0) {
            throw IllegalArgumentException("Discount percent must be between 0 and 100")
        }
        if (proposedPaymentDueDays !in 1..365) {
            throw IllegalArgumentException("Payment due days must be between 1 and 365")
        }
        val res = db.withTransaction {
            val retailer = db.retailerDao().getById(retailerId)
                ?: throw IllegalArgumentException("Retailer not found")
            val retAssignments = db.retailerAssignmentDao().getForRetailer(retailerId)
            if (!isManager(actor) && (!actor.permRetailerManage || !isSalesmanAssigned(retailer, actor.id, retAssignments))) {
                throw IllegalStateException("Retailer management permission denied")
            }
            val now = System.currentTimeMillis()
            val req = RetailerApprovalRequestEntity(
                id = UUID.randomUUID().toString(),
                retailerId = retailerId,
                requestedBy = actor.id,
                requestedByName = actor.fullName,
                currentCreditLimit = retailer.creditLimit,
                proposedCreditLimit = proposedCreditLimit,
                currentDiscountPercent = retailer.defaultDiscountPercent,
                proposedDiscountPercent = proposedDiscountPercent,
                currentPaymentDueDays = retailer.paymentDueDays,
                proposedPaymentDueDays = proposedPaymentDueDays,
                reason = cleanReason,
                status = "pending",
                reviewedBy = null,
                reviewedByName = null,
                reviewNote = null,
                createdAt = now,
                reviewedAt = null
            )
            db.retailerApprovalDao().insert(req)
            insertAudit(
                actor = actor.id,
                action = "retailer_terms_request",
                entity = "retailer_approval_requests",
                entityId = req.id,
                reason = cleanReason,
                before = "limit=${retailer.creditLimit}, disc=${retailer.defaultDiscountPercent}%, days=${retailer.paymentDueDays}",
                after = "limit=$proposedCreditLimit, disc=$proposedDiscountPercent%, days=$proposedPaymentDueDays",
                createdAt = now
            )
            req
        }
        syncEngine.scheduleDebouncedPush()
        return res
    }

    suspend fun reviewRetailerTermsChangeRequest(
        actorId: String,
        requestId: String,
        approve: Boolean,
        reviewNote: String? = null
    ): RetailerApprovalRequestEntity {
        val actor = requireActiveAdmin(actorId)
        val cleanNote = reviewNote?.trim()?.ifBlank { null }
        val res = db.withTransaction {
            val req = db.retailerApprovalDao().getById(requestId)
                ?: throw IllegalArgumentException("Approval request not found")
            if (req.status != "pending") {
                throw IllegalStateException("Request already ${req.status}")
            }
            val retailer = db.retailerDao().getById(req.retailerId)
                ?: throw IllegalArgumentException("Retailer not found")
            val now = System.currentTimeMillis()
            val newStatus = if (approve) "approved" else "rejected"
            val updatedReq = req.copy(
                status = newStatus,
                reviewedBy = actor.id,
                reviewedByName = actor.fullName,
                reviewNote = cleanNote,
                reviewedAt = now
            )
            db.retailerApprovalDao().update(updatedReq)
            val oldLimit = retailer.creditLimit
            val oldDisc = retailer.defaultDiscountPercent
            val oldDays = retailer.paymentDueDays
            if (approve) {
                db.retailerDao().update(
                    retailer.copy(
                        creditLimit = req.proposedCreditLimit,
                        defaultDiscountPercent = req.proposedDiscountPercent,
                        paymentDueDays = req.proposedPaymentDueDays
                    )
                )
                val existingAssigns = db.retailerAssignmentDao().getForRetailer(req.retailerId)
                val updatedAssigns = existingAssigns.mapNotNull { a ->
                    val isRequesterOrPrimary = a.salesmanId == req.requestedBy || a.salesmanId == retailer.salesmanId
                    val newLimit = if (isRequesterOrPrimary || a.creditLimit <= 0.0 || kotlin.math.abs(a.creditLimit - oldLimit) < 0.01) {
                        req.proposedCreditLimit
                    } else a.creditLimit
                    val newDisc = if (isRequesterOrPrimary || a.discountPercent <= 0.0 || kotlin.math.abs(a.discountPercent - oldDisc) < 0.01) {
                        req.proposedDiscountPercent
                    } else a.discountPercent
                    val newDays = if (isRequesterOrPrimary || a.paymentDueDays <= 0 || a.paymentDueDays == oldDays) {
                        req.proposedPaymentDueDays
                    } else a.paymentDueDays
                    if (newLimit != a.creditLimit || newDisc != a.discountPercent || newDays != a.paymentDueDays) {
                        a.copy(
                            creditLimit = newLimit,
                            discountPercent = newDisc,
                            paymentDueDays = newDays
                        )
                    } else null
                }
                if (updatedAssigns.isNotEmpty()) {
                    db.retailerAssignmentDao().insertAll(updatedAssigns)
                }
            }
            insertAudit(
                actor = actor.id,
                action = if (approve) "retailer_terms_approve" else "retailer_terms_reject",
                entity = "retailer_approval_requests",
                entityId = req.id,
                reason = cleanNote ?: req.reason,
                before = "limit=${oldLimit}, disc=${oldDisc}%, days=${oldDays}",
                after = "$newStatus: limit=${req.proposedCreditLimit}, disc=${req.proposedDiscountPercent}%, days=${req.proposedPaymentDueDays}",
                createdAt = now
            )
            updatedReq
        }
        syncEngine.scheduleDebouncedPush()
        return res
    }

    suspend fun collectRetailerPayment(
        actorId: String,
        retailerId: String,
        amount: Double,
        note: String?,
        salesmanId: String? = null
    ): RetailerPaymentEntity {
        val actor = requireActiveUser(actorId)
        val actorIsManager = isManager(actor)
        if (!actorIsManager && !actor.permCollectPayment) {
            throw IllegalStateException("Collection permission denied")
        }
        if (amount <= 0) throw IllegalArgumentException("Positive payment amount required")

        val res = db.withTransaction {
            val retailer = db.retailerDao().getById(retailerId)
                ?: throw IllegalArgumentException("Retailer not found")
            val retAssignments = db.retailerAssignmentDao().getForRetailer(retailerId)
            if (!actorIsManager && !isSalesmanAssigned(retailer, actor.id, retAssignments)) {
                throw IllegalStateException("Retailer not assigned to this salesman")
            }

            val sales = db.saleDao().getByRetailer(retailerId)
            val payments = db.retailerPaymentDao().getByRetailer(retailerId)
            val returns = db.salesReturnDao().getByRetailer(retailerId).filter { it.resolution != "replaced" }

            val targetSalesmanId = if (actorIsManager) {
                val explicit = salesmanId?.trim()?.ifBlank { null }
                if (explicit != null) {
                    explicit
                } else {
                    val srIds = (sales.map { it.salesmanId } + listOf(retailer.salesmanId)).distinct()
                    srIds.maxByOrNull { srId ->
                        sales.filter { it.salesmanId == srId }.sumOf { it.total - it.paid } -
                            payments.filter { it.salesmanId == srId }.sumOf { it.amount } -
                            returns.filter { it.salesmanId == srId }.sumOf { it.refundAmount }
                    } ?: retailer.salesmanId
                }
            } else {
                actor.id
            }

            val overallDue = sales.sumOf { it.total - it.paid } - payments.sumOf { it.amount } - returns.sumOf { it.refundAmount }
            val srDue = sales.filter { it.salesmanId == targetSalesmanId }.sumOf { it.total - it.paid } -
                payments.filter { it.salesmanId == targetSalesmanId }.sumOf { it.amount } -
                returns.filter { it.salesmanId == targetSalesmanId }.sumOf { it.refundAmount }

            if (!actorIsManager) {
                if (amount > srDue + 0.005) {
                    throw IllegalArgumentException("Payment exceeds your salesman due (${Formatters.money(srDue.coerceAtLeast(0.0))})")
                }
            } else {
                if (amount > overallDue + 0.005) {
                    throw IllegalArgumentException("Payment exceeds retailer due")
                }
                if (!salesmanId.isNullOrBlank() && amount > srDue + 0.005) {
                    throw IllegalArgumentException("Payment exceeds selected SR due (${Formatters.money(srDue.coerceAtLeast(0.0))})")
                }
            }

            val payment = RetailerPaymentEntity(
                id = UUID.randomUUID().toString(),
                retailerId = retailerId,
                salesmanId = targetSalesmanId,
                amount = amount,
                note = note?.trim()?.ifBlank { null },
                createdAt = System.currentTimeMillis()
            )
            db.retailerPaymentDao().insert(payment)
            payment
        }
        syncEngine.scheduleDebouncedPush()
        return res
    }

    suspend fun recordDeposit(
        actorId: String,
        salesmanId: String,
        amount: Double,
        note: String?
    ): DepositEntity {
        val actor = requireActiveAdmin(actorId)
        if (amount <= 0) throw IllegalArgumentException("Positive deposit amount required")
        val deposit = DepositEntity(
            id = UUID.randomUUID().toString(),
            salesmanId = salesmanId,
            amount = amount,
            note = note?.trim()?.ifBlank { null },
            receivedBy = actor.id,
            createdAt = System.currentTimeMillis()
        )
        db.depositDao().insert(deposit)
        syncEngine.scheduleDebouncedPush()
        return deposit
    }

    suspend fun recordSupplierPayment(
        actorId: String,
        supplier: String,
        amount: Double,
        note: String?
    ): SupplierPaymentEntity {
        val actor = requireActiveAdmin(actorId)
        val cleanSupplier = supplier.trim()
        if (cleanSupplier.isEmpty() || amount <= 0) {
            throw IllegalArgumentException("Supplier and positive payment amount required")
        }
        val res = db.withTransaction {
            val receipts = db.stockReceiptDao().getAll()
                .filter { it.supplier.trim().equals(cleanSupplier, ignoreCase = true) && it.unitCost != null }
            val payments = db.supplierPaymentDao().getAll()
                .filter { it.supplier.trim().equals(cleanSupplier, ignoreCase = true) }
            val returns = db.purchaseReturnDao().getAll()
                .filter { it.supplier.trim().equals(cleanSupplier, ignoreCase = true) }
            val due = receipts.sumOf { it.quantityReceived * (it.unitCost ?: 0.0) } -
                payments.sumOf { it.amount } - returns.sumOf { it.creditAmount }
            if (amount > due + 0.005) {
                throw IllegalArgumentException("Payment exceeds supplier due")
            }
            val payment = SupplierPaymentEntity(
                id = UUID.randomUUID().toString(),
                supplier = cleanSupplier,
                amount = amount,
                note = note?.trim()?.ifBlank { null },
                receivedBy = actor.id,
                createdAt = System.currentTimeMillis()
            )
            db.supplierPaymentDao().insert(payment)
            payment
        }
        syncEngine.scheduleDebouncedPush()
        return res
    }

    suspend fun getSaleReceiptItems(saleId: String): List<ReceiptItemLine> {
        val movements = db.stockMovementDao().getBySaleId(saleId)
        val products = db.productDao().getAll().associateBy { it.id }
        val grouped = linkedMapOf<Pair<String, Double>, MutableList<StockMovementEntity>>()
        for (m in movements) {
            val key = m.productId to m.unitPrice
            grouped.getOrPut(key) { mutableListOf() }.add(m)
        }
        return grouped.map { (key, list) ->
            val p = products[key.first]
            ReceiptItemLine(
                productId = key.first,
                name = p?.name ?: "",
                qty = list.sumOf { it.qty },
                unitPrice = key.second,
                imeis = list.mapNotNull { it.imei },
                isSmartphone = p?.isSmartphone ?: list.any { it.imei != null }
            )
        }
    }

    fun observeProductStockRows(): Flow<List<ProductStockRow>> {
        return combine(allProductsFlow, allImeisFlow) { products, imeis ->
            val inStockCounts = imeis.filter { it.status == "in_stock" }.groupingBy { it.productId }.eachCount()
            products.map { p ->
                ProductStockRow(
                    id = p.id,
                    name = p.name,
                    model = p.model,
                    sellingPrice = p.sellingPrice,
                    costPrice = p.costPrice,
                    isSmartphone = p.isSmartphone,
                    stockQty = if (p.isSmartphone) (inStockCounts[p.id] ?: 0) else p.stockQty,
                    lowStockThreshold = p.lowStockThreshold
                )
            }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeSaleHistoryRows(user: CurrentUser): Flow<List<SaleHistoryRow>> {
        return combine(
            allSalesFlow,
            allRetailersFlow,
            allUsersFlow,
            allMovementsFlow,
            allSalesReturnsFlow
        ) { sales, retailers, users, movements, salesReturns ->
            val scopedSales = if (user.isAdmin) sales else sales.filter { it.salesmanId == user.id }
            val rMap = retailers.associateBy { it.id }
            val uMap = users.associateBy { it.id }
            val movesBySale = movements.filter { it.saleId != null && it.kind == "sale" }.groupBy { it.saleId!! }
            val returnsBySale = salesReturns.groupBy { it.saleId }

            scopedSales.map { s ->
                val sMoves = movesBySale[s.id].orEmpty()
                val sReturns = returnsBySale[s.id].orEmpty()
                val returnedAmt = sReturns.filter { it.resolution != "replaced" }.sumOf { it.refundAmount }
                val ret = rMap[s.retailerId]
                val effectiveSubtotal = if (s.subtotal > 0.0) s.subtotal else (s.total + s.discount - s.deliveryCharge).coerceAtLeast(0.0)
                SaleHistoryRow(
                    id = s.id,
                    createdAt = s.createdAt,
                    retailerId = s.retailerId,
                    retailerName = ret?.name ?: "-",
                    retailerPhone = ret?.phone,
                    salesmanId = s.salesmanId,
                    salesmanName = resolveDisplayUserName(uMap, s.salesmanId),
                    subtotal = effectiveSubtotal,
                    discount = s.discount,
                    deliveryCharge = s.deliveryCharge,
                    total = s.total,
                    paid = s.paid,
                    due = (s.total - s.paid - returnedAmt).coerceAtLeast(0.0),
                    returnedAmount = returnedAmt,
                    itemCount = sMoves.sumOf { it.qty },
                    imeis = sMoves.mapNotNull { it.imei },
                    isOpeningBalance = isOpeningBalanceSale(s.id)
                )
            }.sortedByDescending { it.createdAt }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeSalesReturnHistoryRows(user: CurrentUser): Flow<List<SalesReturnHistoryRow>> {
        return combine(
            allSalesReturnsFlow,
            allRetailersFlow,
            allUsersFlow,
            allProductsFlow
        ) { returns, retailers, users, products ->
            val scoped = if (user.canApproveRetailerTerms) returns else returns.filter { it.salesmanId == user.id }
            val rMap = retailers.associateBy { it.id }
            val uMap = users.associateBy { it.id }
            val pMap = products.associateBy { it.id }
            scoped.map { sr ->
                SalesReturnHistoryRow(
                    id = sr.id,
                    saleId = sr.saleId,
                    retailerId = sr.retailerId,
                    retailerName = rMap[sr.retailerId]?.name ?: "-",
                    salesmanId = sr.salesmanId,
                    salesmanName = uMap[sr.salesmanId]?.fullName ?: "-",
                    productId = sr.productId,
                    productName = pMap[sr.productId]?.name ?: "-",
                    imei = sr.imei,
                    qty = sr.qty,
                    refundAmount = sr.refundAmount,
                    resolution = sr.resolution,
                    replacementImei = sr.replacementImei,
                    note = sr.note,
                    createdBy = sr.createdBy,
                    createdAt = sr.createdAt
                )
            }.sortedByDescending { it.createdAt }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeDashboardInsights(user: CurrentUser): Flow<DashboardInsights> {
        val baseStockAndPeople = combine(
            allProductsFlow,
            allImeisFlow,
            allStockReceiptsFlow,
            allMovementsFlow,
            allUsersFlow
        ) { products, imeis, receipts, movements, users ->
            FiveTuple(products, imeis, receipts, movements, users)
        }
        val salesAndMoney = combine(
            allSalesFlow,
            allRetailerPaymentsFlow,
            allDepositsFlow,
            allRetailersFlow,
            allExpensesFlow
        ) { sales, payments, deposits, retailers, expenses ->
            FiveTuple(sales, payments, deposits, retailers, expenses)
        }
        return combine(
            baseStockAndPeople,
            salesAndMoney,
            allSalesReturnsFlow,
            allRetailerAssignmentsFlow,
            overdueDaysFlow
        ) { base, money, salesReturns, assignments, overdueDays ->
            val products = base.a
            val imeis = base.b
            val receipts = base.c
            val movements = base.d
            val users = base.e

            val sales = money.a
            val payments = money.b
            val deposits = money.c
            val retailers = money.d
            val expenses = money.e

            val userById = users.associateBy { it.id }
            val scopedRetailers = if (user.isAdmin) retailers else retailers.filter { isSalesmanAssigned(it, user.id, assignments) }
            val scopedSales = if (user.isAdmin) sales else sales.filter { it.salesmanId == user.id }
            val scopedPayments = if (user.isAdmin) payments else payments.filter { it.salesmanId == user.id }
            val scopedDeposits = if (user.isAdmin) deposits else deposits.filter { it.salesmanId == user.id }
            val scopedMovements = if (user.isAdmin) movements else movements.filter { it.salesmanId == user.id }
            val scopedReturns = if (user.isAdmin) salesReturns else salesReturns.filter { it.salesmanId == user.id }
            val scopedExpenses = if (user.isAdmin) expenses else expenses.filter { it.salesmanId == user.id }

            val srDueDaysOverride = if (!user.isAdmin) {
                assignments.filter { it.salesmanId == user.id && it.active && it.paymentDueDays > 0 }
                    .associate { it.retailerId to it.paymentDueDays }
            } else emptyMap()
            val now = System.currentTimeMillis()
            val overdue = computeOverdueRetailers(scopedRetailers, scopedSales, scopedPayments, scopedReturns, userById, now, overdueDays, srDueDaysOverride)
            val overdueTotal = overdue.sumOf { it.overdueAmount }

            val inStockCounts = imeis.filter { it.status == "in_stock" }.groupingBy { it.productId }.eachCount()
            val stockRows = products.map { p ->
                val q = if (p.isSmartphone) (inStockCounts[p.id] ?: 0) else p.stockQty
                LowStockProduct(p.id, p.name, p.model, q, p.lowStockThreshold)
            }
            val lowStock = if (user.isAdmin) {
                stockRows.filter { it.isLow() }.sortedWith(compareBy({ it.qty }, { it.name }))
            } else emptyList()

            val warehouseQty = if (user.isAdmin) stockRows.sumOf { it.qty } else null
            val warehouseValue = if (user.isAdmin) {
                receipts.filter { it.unitCost != null }.sumOf { it.quantityRemaining * (it.unitCost ?: 0.0) }
            } else null
            val warehouseUnknownCostQty = if (user.isAdmin) {
                receipts.filter { it.unitCost == null }.sumOf { it.quantityRemaining }
            } else null

            val liveSales = scopedSales.filterNot { isOpeningBalanceSale(it.id) }
            val openingSales = scopedSales.filter { isOpeningBalanceSale(it.id) }
            val todayDhaka = LocalDate.now(Formatters.DHAKA_ZONE)
            val monthPrefix = "%04d-%02d".format(todayDhaka.year, todayDhaka.monthValue)
            val todaySales = liveSales.filter {
                Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate() == todayDhaka
            }.sumOf { it.total }
            val monthSales = liveSales.filter {
                val d = Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate()
                d.year == todayDhaka.year && d.month == todayDhaka.month
            }.sumOf { it.total }

            val salesTotal = liveSales.sumOf { it.total }
            val allSalesTotal = scopedSales.sumOf { it.total }
            val openingDueTotal = openingSales.sumOf { it.total }
            val salesPaid = scopedSales.sumOf { it.paid }
            val paymentSum = scopedPayments.sumOf { it.amount }
            val depositedSum = scopedDeposits.sumOf { it.amount }
            val creditReturnsSum = scopedReturns.filter { it.resolution != "replaced" }.sumOf { it.refundAmount }

            val salesByRet = scopedSales.groupBy { it.retailerId }
            val paysByRet = scopedPayments.groupBy { it.retailerId }
            val retsByRet = scopedReturns.filter { it.resolution != "replaced" }.groupBy { it.retailerId }
            val customerAdvanceTotal = scopedRetailers.sumOf { r ->
                val rs = salesByRet[r.id].orEmpty()
                val rp = paysByRet[r.id].orEmpty()
                val rr = retsByRet[r.id].orEmpty()
                val bal = rs.sumOf { it.total } - (rs.sumOf { it.paid } + rp.sumOf { it.amount }) - rr.sumOf { it.refundAmount }
                if (bal < 0.0) -bal else 0.0
            }

            var heldQty = 0
            var heldValue = 0.0
            var heldUnknownQty = 0
            var knownGrossProfit = 0.0
            var unknownSoldQty = 0
            var returnedQty = 0
            var damagedQty = 0

            val saleCostByKey = mutableMapOf<Pair<String, String>, Double>()
            for (m in scopedMovements) {
                val sign = if (m.kind == "issue") 1 else -1
                heldQty += sign * m.qty
                if (m.unitCost != null) {
                    heldValue += sign * m.qty * m.unitCost
                } else {
                    heldUnknownQty += sign * m.qty
                }
                if (m.kind == "sale") {
                    if (m.unitCost != null) {
                        knownGrossProfit += m.qty * (m.unitPrice - m.unitCost)
                        if (m.saleId != null) saleCostByKey[m.saleId to m.productId] = m.unitCost
                    } else {
                        unknownSoldQty += m.qty
                    }
                } else if (m.kind == "return") {
                    returnedQty += m.qty
                } else if (m.kind == "damage") {
                    damagedQty += m.qty
                }
            }
            knownGrossProfit -= scopedSales.sumOf { it.discount }
            for (ret in scopedReturns) {
                when (ret.resolution) {
                    "refund_stock" -> {
                        val knownCost = saleCostByKey[ret.saleId to ret.productId]
                        if (knownCost != null) {
                            knownGrossProfit -= (ret.refundAmount - ret.qty * knownCost)
                        }
                    }
                    "damaged_rma" -> {
                        knownGrossProfit -= ret.refundAmount
                    }
                }
            }

            val totalExpenses = scopedExpenses.sumOf { it.amount }
            val monthExpenses = scopedExpenses.filter { it.spentOn.startsWith(monthPrefix) }.sumOf { it.amount }
            val netProfit = knownGrossProfit - totalExpenses

            DashboardInsights(
                overdue = overdue,
                overdueTotal = overdueTotal,
                overdueDaysThreshold = overdueDays,
                lowStock = lowStock,
                warehouseQty = warehouseQty,
                warehouseValue = warehouseValue,
                warehouseUnknownCostQty = warehouseUnknownCostQty,
                todaySales = todaySales,
                monthSales = monthSales,
                salesTotal = salesTotal,
                invoiceCount = liveSales.size,
                collected = salesPaid + paymentSum,
                cashInHand = salesPaid + paymentSum - depositedSum,
                deposited = depositedSum,
                retailerDue = (allSalesTotal - salesPaid - paymentSum - creditReturnsSum).coerceAtLeast(0.0),
                heldQty = heldQty,
                heldValue = heldValue,
                heldUnknownCostQty = heldUnknownQty,
                knownGrossProfit = knownGrossProfit,
                totalExpenses = totalExpenses,
                monthExpenses = monthExpenses,
                netProfit = netProfit,
                unknownCostSoldQty = unknownSoldQty,
                returnedQty = returnedQty + scopedReturns.filter { it.resolution == "refund_stock" }.sumOf { it.qty },
                damagedQty = damagedQty + scopedReturns.filter { it.resolution != "refund_stock" }.sumOf { it.qty },
                retailerCount = scopedRetailers.size,
                activeSalesmen = users.count { it.role == "salesman" && it.active },
                openingDueTotal = openingDueTotal,
                customerAdvanceTotal = customerAdvanceTotal
            )
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    private data class FiveTuple<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

    fun observeSalesmanDashboardRows(): Flow<List<SalesmanDashboardRow>> {
        return combine(allUsersFlow, allSalesFlow, allRetailerPaymentsFlow, allDepositsFlow) { users, sales, payments, deposits ->
            users.filter { it.role == "salesman" }.map { s ->
                val sSales = sales.filter { it.salesmanId == s.id }
                val sPay = payments.filter { it.salesmanId == s.id }
                val sDep = deposits.filter { it.salesmanId == s.id }
                val salesTotal = sSales.sumOf { it.total }
                val paidAtSale = sSales.sumOf { it.paid }
                val collected = sPay.sumOf { it.amount }
                val deposited = sDep.sumOf { it.amount }
                SalesmanDashboardRow(
                    salesmanId = s.id,
                    fullName = s.fullName,
                    salesTotal = salesTotal,
                    deposited = deposited,
                    cashInHand = paidAtSale + collected - deposited
                )
            }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeSrBrandSalesAnalytics(): Flow<List<com.example.domain.SrBrandSalesAnalyticsRow>> {
        val core = combine(
            allUsersFlow,
            allSalesFlow,
            allMovementsFlow,
            allProductsFlow,
            allRetailerPaymentsFlow
        ) { users, sales, movements, products, payments ->
            FiveTuple(users, sales, movements, products, payments)
        }
        return combine(core, allDepositsFlow, allSalesReturnsFlow) { tuple, deposits, salesReturns ->
            val users = tuple.a
            val sales = tuple.b
            val movements = tuple.c
            val prodMap = tuple.d.associateBy { it.id }
            val payments = tuple.e
            val userById = users.associateBy { it.id }

            val movesBySale = movements
                .filter { it.kind == "sale" && it.saleId != null }
                .groupBy { it.saleId!! }

            val candidateSrIds = linkedSetOf<String>()
            users.filter { it.role == "salesman" }.forEach { candidateSrIds += it.id }
            sales.forEach { candidateSrIds += it.salesmanId }
            payments.forEach { candidateSrIds += it.salesmanId }

            candidateSrIds.mapNotNull { srId ->
                val user = userById[srId] ?: return@mapNotNull null
                val sSales = sales.filter { it.salesmanId == srId }
                val sPayments = payments.filter { it.salesmanId == srId }
                val sDeposits = deposits.filter { it.salesmanId == srId }
                val sReturns = salesReturns.filter { it.salesmanId == srId && it.resolution != "replaced" }

                val brandMap = linkedMapOf<String, Double>()
                var unitsSold = 0
                for (sale in sSales) {
                    val sMoves = movesBySale[sale.id].orEmpty()
                    val grossByBrand = linkedMapOf<String, Double>()
                    for (m in sMoves) {
                        unitsSold += m.qty
                        val brand = inferProductBrand(prodMap[m.productId]?.name.orEmpty())
                        val lineVal = (m.qty * m.unitPrice).coerceAtLeast(0.0)
                        grossByBrand[brand] = (grossByBrand[brand] ?: 0.0) + lineVal
                    }
                    if (grossByBrand.isEmpty()) {
                        grossByBrand["Other"] = sale.total.coerceAtLeast(1.0)
                    }
                    val totalWeight = grossByBrand.values.sum().coerceAtLeast(1.0)
                    for ((brand, weight) in grossByBrand) {
                        val allocated = sale.total * (weight / totalWeight)
                        brandMap[brand] = (brandMap[brand] ?: 0.0) + allocated
                    }
                }
                val sortedBrands = brandMap.entries
                    .filter { it.value > 0.0 }
                    .sortedByDescending { it.value }
                    .associate { it.key to it.value }

                val totalSales = sSales.sumOf { it.total }
                val paidAtSale = sSales.sumOf { it.paid }
                val dueCollected = sPayments.sumOf { it.amount }
                val totalCollected = paidAtSale + dueCollected
                val deposited = sDeposits.sumOf { it.amount }
                val cashInHand = totalCollected - deposited
                val outstandingDue = (totalSales - totalCollected - sReturns.sumOf { it.refundAmount }).coerceAtLeast(0.0)

                com.example.domain.SrBrandSalesAnalyticsRow(
                    salesmanId = srId,
                    salesmanName = user.fullName,
                    totalSales = totalSales,
                    paidAtSale = paidAtSale,
                    dueCollected = dueCollected,
                    totalCollected = totalCollected,
                    deposited = deposited,
                    cashInHand = cashInHand,
                    outstandingDue = outstandingDue,
                    brandSales = sortedBrands,
                    totalUnitsSold = unitsSold
                )
            }.sortedWith(
                compareByDescending<com.example.domain.SrBrandSalesAnalyticsRow> { it.totalSales }
                    .thenByDescending { it.totalCollected }
                    .thenBy { it.salesmanName.lowercase() }
            )
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeSalesmanSummary(salesmanId: String): Flow<SalesmanSummaryData> {
        val core = combine(
            allProductsFlow,
            allMovementsFlow,
            allImeisFlow,
            allSalesFlow,
            allRetailerPaymentsFlow
        ) { products, movements, imeis, sales, payments ->
            FiveTuple(products, movements, imeis, sales, payments)
        }
        return combine(
            core,
            allDepositsFlow,
            allUsersFlow,
            allSalesReturnsFlow
        ) { tuple, depositsAll, users, salesReturns ->
            val products = tuple.a.associateBy { it.id }
            val movements = tuple.b.filter { it.salesmanId == salesmanId }
            val imeis = tuple.c.filter { it.salesmanId == salesmanId && it.status == "with_salesman" }
            val sales = tuple.d.filter { it.salesmanId == salesmanId }
            val payments = tuple.e.filter { it.salesmanId == salesmanId }
            val deposits = depositsAll.filter { it.salesmanId == salesmanId }
            val returns = salesReturns.filter { it.salesmanId == salesmanId && it.resolution != "replaced" }
            val salesman = users.find { it.id == salesmanId }

            val byProduct = movements.groupBy { it.productId }
            val holdings = byProduct.mapNotNull { (pid, list) ->
                val p = products[pid] ?: return@mapNotNull null
                var issued = 0
                var sold = 0
                var returned = 0
                var damaged = 0
                var hand = 0
                var value = 0.0
                var unknownHand = 0
                var grossProfit = 0.0
                for (m in list) {
                    val sign = if (m.kind == "issue") 1 else -1
                    when (m.kind) {
                        "issue" -> issued += m.qty
                        "sale" -> sold += m.qty
                        "return" -> returned += m.qty
                        "damage" -> damaged += m.qty
                    }
                    hand += sign * m.qty
                    if (m.unitCost != null) {
                        value += sign * m.qty * m.unitCost
                        if (m.kind == "sale") grossProfit += m.qty * (m.unitPrice - m.unitCost)
                    } else {
                        unknownHand += sign * m.qty
                    }
                }
                SalesmanProductHolding(
                    productId = pid,
                    name = p.name,
                    isSmart = p.isSmartphone,
                    issued = issued,
                    sold = sold,
                    returned = returned,
                    damaged = damaged,
                    hand = hand,
                    value = value,
                    unknownCostHand = unknownHand,
                    knownGrossProfit = grossProfit
                )
            }.sortedBy { it.name.lowercase() }

            val todayDhaka = LocalDate.now(Formatters.DHAKA_ZONE)
            val monthSales = sales.filter {
                val d = Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate()
                d.year == todayDhaka.year && d.month == todayDhaka.month
            }.sumOf { it.total }
            val monthlyTarget = salesman?.monthlyTarget ?: 0.0
            val commissionRate = salesman?.commissionRate ?: 0.0
            val estimatedCommission = monthSales * (commissionRate / 100.0)

            val salesTotal = sales.sumOf { it.total }
            val salesPaid = sales.sumOf { it.paid }
            val collected = payments.sumOf { it.amount }
            val deposited = deposits.sumOf { it.amount }
            val returnsSum = returns.sumOf { it.refundAmount }

            var knownOwedCost = 0.0
            var unknownOwedQty = 0
            var unknownSoldQty = 0
            for (m in movements) {
                when (m.kind) {
                    "issue" -> {
                        if (m.unitCost != null) knownOwedCost += m.qty * m.unitCost
                        else unknownOwedQty += m.qty
                    }
                    "return", "damage" -> {
                        if (m.unitCost != null) knownOwedCost -= m.qty * m.unitCost
                        else unknownOwedQty -= m.qty
                    }
                    "sale" -> {
                        if (m.unitCost == null) unknownSoldQty += m.qty
                    }
                }
            }

            SalesmanSummaryData(
                products = holdings,
                handImeis = imeis.sortedBy { it.imei }.map { HandImei(it.imei, it.productId, it.status) },
                salesTotal = salesTotal,
                monthSales = monthSales,
                monthlyTarget = monthlyTarget,
                commissionRate = commissionRate,
                estimatedCommission = estimatedCommission,
                salesPaid = salesPaid,
                collected = collected,
                cashInHand = salesPaid + collected - deposited,
                deposited = deposited,
                retailerDue = (salesTotal - salesPaid - collected - returnsSum).coerceAtLeast(0.0),
                owesDealer = knownOwedCost - deposited,
                owesDealerUnknownQty = unknownOwedQty,
                unknownCostSoldQty = unknownSoldQty
            )
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeSrDailyTaskSummary(user: CurrentUser): Flow<SrDailyTaskSummary> {
        return combine(
            observeRetailerBalances(user),
            observeDashboardInsights(user),
            allRetailerPaymentsFlow,
            allDepositsFlow,
            allMovementsFlow
        ) { retailers, insights, payments, deposits, movements ->
            val todayDhaka = LocalDate.now(Formatters.DHAKA_ZONE)
            val overdueById = insights.overdue.associateBy { it.id }

            val srPaymentsToday = payments.filter {
                it.salesmanId == user.id &&
                    Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate() == todayDhaka
            }
            val todayCollectedByRetailer = srPaymentsToday
                .groupBy { it.retailerId }
                .mapValues { (_, list) -> list.sumOf { it.amount } }

            val pendingCustomers = mutableListOf<SrCustomerTaskRow>()
            val completedCustomers = mutableListOf<SrCustomerTaskRow>()

            for (r in retailers) {
                val paidToday = todayCollectedByRetailer[r.id] ?: 0.0
                val overdueInfo = overdueById[r.id]
                val hasDue = r.due > 0.01
                val didCollectToday = paidToday > 0.01

                if (!hasDue && !didCollectToday) continue

                val row = SrCustomerTaskRow(
                    retailerId = r.id,
                    retailerName = r.name,
                    phone = r.phone,
                    address = r.address,
                    totalDue = r.due,
                    todayCollected = paidToday,
                    isOverdue = overdueInfo != null,
                    overdueAgeDays = overdueInfo?.ageDays ?: 0,
                    completedToday = didCollectToday
                )
                if (didCollectToday) {
                    completedCustomers += row
                } else {
                    pendingCustomers += row
                }
            }

            val sortedPending = pendingCustomers.sortedWith(
                compareByDescending<SrCustomerTaskRow> { it.isOverdue }
                    .thenByDescending { it.overdueAgeDays }
                    .thenByDescending { it.totalDue }
                    .thenBy { it.retailerName.lowercase() }
            )
            val sortedCompleted = completedCustomers.sortedWith(
                compareByDescending<SrCustomerTaskRow> { it.todayCollected }
                    .thenBy { it.retailerName.lowercase() }
            )

            val cashInHand = insights.cashInHand.coerceAtLeast(0.0)
            val heldQty = insights.heldQty.coerceAtLeast(0)
            val dealerSettlementPending = cashInHand > 0.01 || heldQty > 0

            val todayDeposited = deposits.filter {
                it.salesmanId == user.id &&
                    Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate() == todayDhaka
            }.sumOf { it.amount }
            val todayReturnedQty = movements.filter {
                it.salesmanId == user.id &&
                    (it.kind == "return" || it.kind == "damage") &&
                    Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate() == todayDhaka
            }.sumOf { it.qty }
            val dealerSettlementDoneToday = !dealerSettlementPending &&
                (todayDeposited > 0.01 || todayReturnedQty > 0 || insights.todaySales > 0.01)

            SrDailyTaskSummary(
                pendingCustomers = sortedPending,
                completedCustomersToday = sortedCompleted,
                dealerSettlementPending = dealerSettlementPending,
                dealerSettlementDoneToday = dealerSettlementDoneToday,
                cashInHand = cashInHand,
                heldQty = heldQty,
                todayCollectedTotal = srPaymentsToday.sumOf { it.amount },
                todaySalesTotal = insights.todaySales,
                totalCustomerDue = retailers.sumOf { it.due }
            )
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeRetailerBalances(user: CurrentUser): Flow<List<RetailerBalanceRow>> {
        val core = combine(
            allRetailersFlow,
            allSalesFlow,
            allRetailerPaymentsFlow,
            allBlocksFlow,
            allSalesReturnsFlow
        ) { retailers, sales, payments, blocks, returns ->
            FiveTuple(retailers, sales, payments, blocks, returns)
        }
        return combine(
            core,
            allRetailerAssignmentsFlow,
            allUsersFlow,
            allRetailerApprovalsFlow
        ) { tuple, assignments, users, approvals ->
            val retailers = tuple.a
            val sales = tuple.b
            val payments = tuple.c
            val blocks = tuple.d
            val returns = tuple.e

            val userMap = users.associateBy { it.id }
            val assignByRet = assignments.groupBy { it.retailerId }
            val pendingByRet = approvals.filter { it.status == "pending" }.groupingBy { it.retailerId }.eachCount()
            val blockMap = blocks.associateBy { it.retailerId }

            val canSeeAll = user.canApproveRetailerTerms
            val scoped = if (canSeeAll) {
                retailers
            } else {
                retailers.filter { isSalesmanAssigned(it, user.id, assignments) }
            }

            scoped.map { r ->
                val rSalesAll = sales.filter { it.retailerId == r.id }
                val rPayAll = payments.filter { it.retailerId == r.id }
                val rRetAll = returns.filter { it.retailerId == r.id && it.resolution != "replaced" }
                val rAssigns = assignByRet[r.id].orEmpty().filter { it.active }

                // Strict SR isolation: non-approvers only see their own sales/payments/returns & terms
                val rSales = if (canSeeAll) rSalesAll else rSalesAll.filter { it.salesmanId == user.id }
                val rPay = if (canSeeAll) rPayAll else rPayAll.filter { it.salesmanId == user.id }
                val rRet = if (canSeeAll) rRetAll else rRetAll.filter { it.salesmanId == user.id }

                val total = rSales.sumOf { it.total }
                val paid = rSales.sumOf { it.paid } + rPay.sumOf { it.amount }
                val retTotal = rRet.sumOf { it.refundAmount }

                val srIdsInvolved = if (canSeeAll) {
                    (rAssigns.map { it.salesmanId } + listOf(r.salesmanId) + rSalesAll.map { it.salesmanId } + rPayAll.map { it.salesmanId } + rRetAll.map { it.salesmanId })
                        .filter { it.isNotBlank() }
                        .distinct()
                } else {
                    listOf(user.id)
                }

                val breakdowns = srIdsInvolved.map { srId ->
                    val assign = rAssigns.firstOrNull { it.salesmanId == srId }
                    val srSales = rSalesAll.filter { it.salesmanId == srId }
                    val srPays = rPayAll.filter { it.salesmanId == srId }
                    val srRets = rRetAll.filter { it.salesmanId == srId }
                    val srSalesSum = srSales.sumOf { it.total }
                    val srPaidSum = srSales.sumOf { it.paid } + srPays.sumOf { it.amount }
                    val srRetSum = srRets.sumOf { it.refundAmount }
                    RetailerSalesmanBreakdown(
                        salesmanId = srId,
                        salesmanName = resolveDisplayUserName(userMap, srId),
                        brandScope = assign?.brandScope ?: "",
                        creditLimit = assign?.creditLimit?.takeIf { it > 0.0 } ?: r.creditLimit,
                        discountPercent = assign?.discountPercent?.takeIf { it > 0.0 } ?: r.defaultDiscountPercent,
                        paymentDueDays = assign?.paymentDueDays?.takeIf { it > 0 } ?: r.paymentDueDays,
                        salesTotal = srSalesSum,
                        paidTotal = srPaidSum,
                        returnsTotal = srRetSum,
                        due = (srSalesSum - srPaidSum - srRetSum).coerceAtLeast(0.0),
                        active = assign?.active ?: true
                    )
                }.sortedWith(compareByDescending<RetailerSalesmanBreakdown> { it.due }.thenBy { it.salesmanName })

                val myAssign = if (!canSeeAll) rAssigns.firstOrNull { it.salesmanId == user.id } else null
                val rawBalance = total - paid - retTotal

                RetailerBalanceRow(
                    id = r.id,
                    name = r.name,
                    phone = r.phone,
                    address = r.address,
                    salesmanId = r.salesmanId,
                    salesTotal = total,
                    paidTotal = paid,
                    returnsTotal = retTotal,
                    due = rawBalance.coerceAtLeast(0.0),
                    creditLimit = myAssign?.creditLimit?.takeIf { it > 0.0 } ?: r.creditLimit,
                    blocked = blockMap[r.id]?.blocked == true,
                    defaultDiscountPercent = myAssign?.discountPercent?.takeIf { it > 0.0 } ?: r.defaultDiscountPercent,
                    paymentDueDays = myAssign?.paymentDueDays?.takeIf { it > 0 } ?: r.paymentDueDays,
                    assignedSalesmen = breakdowns,
                    pendingApprovalsCount = pendingByRet[r.id] ?: 0,
                    advanceCredit = (-rawBalance).coerceAtLeast(0.0)
                )
            }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeRetailerLedger(
        retailerId: String,
        fromDate: String,
        toDate: String,
        salesmanFilterId: String? = null
    ): Flow<List<RetailerLedgerEntry>> {
        return combine(
            allSalesFlow,
            allRetailerPaymentsFlow,
            allSalesReturnsFlow,
            allProductsFlow,
            allUsersFlow
        ) { sales, payments, returns, products, users ->
            val startMs = if (fromDate.isNotBlank()) Formatters.parseLocalDateStartMillis(fromDate) else null
            val endMs = if (toDate.isNotBlank()) Formatters.parseLocalDateEndExclusiveMillis(toDate) else null
            val prodMap = products.associateBy { it.id }
            val userMap = users.associateBy { it.id }
            val srFilter = salesmanFilterId?.trim()?.takeIf { it.isNotBlank() && it != "ALL" }

            val saleEntries = sales.filter {
                it.retailerId == retailerId &&
                    (srFilter == null || it.salesmanId == srFilter) &&
                    (startMs == null || it.createdAt >= startMs) &&
                    (endMs == null || it.createdAt < endMs)
            }.map {
                val isOpening = isOpeningBalanceSale(it.id)
                RetailerLedgerEntry(
                    id = it.id,
                    entryType = "sale",
                    createdAt = it.createdAt,
                    total = it.total,
                    paid = it.paid,
                    amount = null,
                    note = if (isOpening) "Opening Balance (Troyee Closing Due)" else null,
                    salesmanId = it.salesmanId,
                    salesmanName = resolveDisplayUserName(userMap, it.salesmanId),
                    saleId = it.id,
                    isOpeningBalance = isOpening
                )
            }

            val payEntries = payments.filter {
                it.retailerId == retailerId &&
                    (srFilter == null || it.salesmanId == srFilter) &&
                    (startMs == null || it.createdAt >= startMs) &&
                    (endMs == null || it.createdAt < endMs)
            }.map {
                RetailerLedgerEntry(
                    id = it.id,
                    entryType = "payment",
                    createdAt = it.createdAt,
                    total = null,
                    paid = null,
                    amount = it.amount,
                    note = it.note,
                    salesmanId = it.salesmanId,
                    salesmanName = userMap[it.salesmanId]?.fullName
                )
            }

            val returnEntries = returns.filter {
                it.retailerId == retailerId &&
                    (srFilter == null || it.salesmanId == srFilter) &&
                    (startMs == null || it.createdAt >= startMs) &&
                    (endMs == null || it.createdAt < endMs)
            }.map { r ->
                val pName = prodMap[r.productId]?.name ?: ""
                val detail = listOfNotNull(pName.ifBlank { null }, r.imei, r.resolution, r.note).joinToString(" • ")
                RetailerLedgerEntry(
                    id = r.id,
                    entryType = "return",
                    createdAt = r.createdAt,
                    total = null,
                    paid = null,
                    amount = r.refundAmount,
                    note = detail,
                    salesmanId = r.salesmanId,
                    salesmanName = userMap[r.salesmanId]?.fullName,
                    saleId = r.saleId,
                    productName = pName.ifBlank { null },
                    imei = r.imei,
                    resolution = r.resolution
                )
            }

            (saleEntries + payEntries + returnEntries)
                .sortedWith(compareByDescending<RetailerLedgerEntry> { it.createdAt }.thenByDescending { it.id })
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeRetailerLedgerForUser(
        user: CurrentUser,
        retailerId: String,
        fromDate: String,
        toDate: String,
        adminSelectedSalesmanId: String? = null
    ): Flow<List<RetailerLedgerEntry>> {
        val srFilter = if (user.canApproveRetailerTerms) {
            adminSelectedSalesmanId?.trim()?.takeIf { it.isNotBlank() && it != "ALL" }
        } else {
            user.id
        }
        return observeRetailerLedger(retailerId, fromDate, toDate, srFilter)
    }

    private fun inferProductBrand(productName: String): String {
        val clean = productName.trim()
        if (clean.isEmpty()) return "Other"
        val knownBrands = listOf(
            "Itel", "Tecno", "Infinix", "Vivo", "Oppo",
            "Xiaomi", "Realme", "Walton", "Honor", "Samsung", "Symphony", "Nokia"
        )
        knownBrands.firstOrNull { brand ->
            clean.equals(brand, ignoreCase = true) || clean.startsWith("$brand ", ignoreCase = true)
        }?.let { return it }
        if (clean.startsWith("Redmi ", ignoreCase = true) || clean.startsWith("Poco ", ignoreCase = true)) {
            return "Xiaomi"
        }
        val firstToken = clean.substringBefore(' ').trim()
        return if (firstToken.length >= 2 && firstToken.any(Char::isLetter)) firstToken else "Other"
    }

    fun observeBrandDueSummaries(user: CurrentUser): Flow<List<GroupedDueSummaryRow>> {
        val core = combine(
            allSalesFlow,
            allMovementsFlow,
            allProductsFlow,
            allRetailerPaymentsFlow,
            allSalesReturnsFlow
        ) { sales, movements, products, payments, returns ->
            FiveTuple(sales, movements, products, payments, returns)
        }
        return core.map { tuple ->
            val canSeeAll = user.canApproveRetailerTerms
            val scopedSales = if (canSeeAll) tuple.a else tuple.a.filter { it.salesmanId == user.id }
            val scopedMoves = if (canSeeAll) tuple.b else tuple.b.filter { it.salesmanId == user.id }
            val prodMap = tuple.c.associateBy { it.id }
            val scopedPayments = if (canSeeAll) tuple.d else tuple.d.filter { it.salesmanId == user.id }
            val scopedReturns = if (canSeeAll) {
                tuple.e.filter { it.resolution != "replaced" }
            } else {
                tuple.e.filter { it.salesmanId == user.id && it.resolution != "replaced" }
            }

            val movesBySale = scopedMoves.filter { it.kind == "sale" && it.saleId != null }.groupBy { it.saleId!! }

            data class BrandAcc(
                var sales: Double = 0.0,
                var paidAtSale: Double = 0.0,
                var payments: Double = 0.0,
                var returns: Double = 0.0,
                val retailers: MutableSet<String> = mutableSetOf(),
                var count: Int = 0
            )
            val accByBrand = linkedMapOf<String, BrandAcc>()
            // Track retailer+SR brand weights so unlinked retailer payments allocate proportionally
            val retSrBrandWeights = mutableMapOf<Pair<String, String>, MutableMap<String, Double>>()

            for (s in scopedSales) {
                val sMoves = movesBySale[s.id].orEmpty()
                val grossByBrand = linkedMapOf<String, Double>()
                for (m in sMoves) {
                    val pName = prodMap[m.productId]?.name.orEmpty()
                    val brand = inferProductBrand(pName)
                    val lineVal = (m.qty * m.unitPrice).coerceAtLeast(0.0)
                    grossByBrand[brand] = (grossByBrand[brand] ?: 0.0) + lineVal
                }
                if (grossByBrand.isEmpty()) {
                    grossByBrand["Other"] = s.total.coerceAtLeast(1.0)
                }
                val totalWeight = grossByBrand.values.sum().coerceAtLeast(1.0)
                val rsKey = s.retailerId to s.salesmanId
                val wMap = retSrBrandWeights.getOrPut(rsKey) { linkedMapOf() }

                for ((brand, weight) in grossByBrand) {
                    val share = weight / totalWeight
                    val acc = accByBrand.getOrPut(brand) { BrandAcc() }
                    acc.sales += s.total * share
                    acc.paidAtSale += s.paid * share
                    acc.retailers += s.retailerId
                    acc.count += 1
                    wMap[brand] = (wMap[brand] ?: 0.0) + (s.total * share)
                }
            }

            for (ret in scopedReturns) {
                val brand = inferProductBrand(prodMap[ret.productId]?.name.orEmpty())
                val acc = accByBrand.getOrPut(brand) { BrandAcc() }
                acc.returns += ret.refundAmount
                acc.retailers += ret.retailerId
            }

            for (pay in scopedPayments) {
                val weights = retSrBrandWeights[pay.retailerId to pay.salesmanId]
                val totalW = weights?.values?.sum() ?: 0.0
                if (weights == null || totalW <= 0.0) {
                    val acc = accByBrand.getOrPut("Other") { BrandAcc() }
                    acc.payments += pay.amount
                    acc.retailers += pay.retailerId
                } else {
                    for ((brand, w) in weights) {
                        val share = w / totalW
                        val acc = accByBrand.getOrPut(brand) { BrandAcc() }
                        acc.payments += pay.amount * share
                        acc.retailers += pay.retailerId
                    }
                }
            }

            accByBrand.entries.map { (brand, acc) ->
                val paid = acc.paidAtSale + acc.payments
                val due = (acc.sales - paid - acc.returns).coerceAtLeast(0.0)
                GroupedDueSummaryRow(
                    groupKey = brand,
                    groupLabel = brand,
                    subtitle = "${acc.count} invoices",
                    retailerCount = acc.retailers.size,
                    salesTotal = acc.sales,
                    returnsTotal = acc.returns,
                    paidTotal = paid,
                    totalDue = due
                )
            }.sortedWith(compareByDescending<GroupedDueSummaryRow> { it.totalDue }.thenBy { it.groupLabel })
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeSupplierBalances(fromDate: String, toDate: String): Flow<List<SupplierBalanceRow>> {
        return combine(allStockReceiptsFlow, allSupplierPaymentsFlow, allPurchaseReturnsFlow) { allReceipts, payments, returns ->
            // Exclude reconciled closing stock valuation receipts so they aren't double-counted as unpaid supplier debt
            val receipts = allReceipts.filterNot { isClosingStockReceipt(it.batchReference) }
            val startMs = if (fromDate.isNotBlank()) Formatters.parseLocalDateStartMillis(fromDate) else null
            val endMs = if (toDate.isNotBlank()) Formatters.parseLocalDateEndExclusiveMillis(toDate) else null

            val namesByKey = linkedMapOf<String, String>()
            for (r in receipts) {
                val clean = r.supplier.trim()
                if (clean.isNotEmpty()) namesByKey.putIfAbsent(clean.lowercase(), clean)
            }
            for (p in payments) {
                val clean = p.supplier.trim()
                if (clean.isNotEmpty()) namesByKey.putIfAbsent(clean.lowercase(), clean)
            }
            for (ret in returns) {
                val clean = ret.supplier.trim()
                if (clean.isNotEmpty()) namesByKey.putIfAbsent(clean.lowercase(), clean)
            }

            namesByKey.entries.sortedBy { it.value.lowercase() }.map { (key, display) ->
                val rList = receipts.filter { it.supplier.trim().lowercase() == key }
                val pList = payments.filter { it.supplier.trim().lowercase() == key }
                val retList = returns.filter { it.supplier.trim().lowercase() == key }

                val purchaseTotal = rList.filter { it.unitCost != null }.sumOf { it.quantityReceived * (it.unitCost ?: 0.0) }
                val paidTotal = pList.sumOf { it.amount }
                val retTotal = retList.sumOf { it.creditAmount }

                val periodReceipts = rList.filter {
                    val recMs = Formatters.parseLocalDateStartMillis(it.receivedOn) ?: it.createdAt
                    (startMs == null || recMs >= startMs) && (endMs == null || recMs < endMs)
                }
                val periodPayments = pList.filter {
                    (startMs == null || it.createdAt >= startMs) && (endMs == null || it.createdAt < endMs)
                }

                SupplierBalanceRow(
                    supplier = display,
                    purchaseTotal = purchaseTotal,
                    paidTotal = paidTotal,
                    returnedTotal = retTotal,
                    due = (purchaseTotal - paidTotal - retTotal).coerceAtLeast(0.0),
                    periodPurchases = periodReceipts.filter { it.unitCost != null }.sumOf { it.quantityReceived * (it.unitCost ?: 0.0) },
                    periodPaid = periodPayments.sumOf { it.amount },
                    receiptCount = periodReceipts.size,
                    paymentCount = periodPayments.size
                )
            }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeSupplierLedger(supplier: String, fromDate: String, toDate: String): Flow<List<SupplierLedgerEntry>> {
        return combine(allStockReceiptsFlow, allSupplierPaymentsFlow, allPurchaseReturnsFlow, allProductsFlow) { receipts, payments, returns, products ->
            val key = supplier.trim().lowercase()
            val productMap = products.associateBy { it.id }
            val startMs = if (fromDate.isNotBlank()) Formatters.parseLocalDateStartMillis(fromDate) else null
            val endMs = if (toDate.isNotBlank()) Formatters.parseLocalDateEndExclusiveMillis(toDate) else null

            val recEntries = receipts.filter {
                !isClosingStockReceipt(it.batchReference) &&
                    it.supplier.trim().lowercase() == key && it.unitCost != null
            }.map { r ->
                val recMs = Formatters.parseLocalDateStartMillis(r.receivedOn) ?: r.createdAt
                SupplierLedgerEntry(
                    id = r.id,
                    entryType = "receipt",
                    createdAt = recMs,
                    supplier = r.supplier,
                    reference = r.purchaseReference,
                    productName = productMap[r.productId]?.name,
                    quantity = r.quantityReceived,
                    unitCost = r.unitCost,
                    amount = r.quantityReceived * (r.unitCost ?: 0.0),
                    note = r.note
                )
            }.filter { (startMs == null || it.createdAt >= startMs) && (endMs == null || it.createdAt < endMs) }

            val payEntries = payments.filter {
                it.supplier.trim().lowercase() == key &&
                    (startMs == null || it.createdAt >= startMs) &&
                    (endMs == null || it.createdAt < endMs)
            }.map { p ->
                SupplierLedgerEntry(
                    id = p.id,
                    entryType = "payment",
                    createdAt = p.createdAt,
                    supplier = p.supplier,
                    reference = null,
                    productName = null,
                    quantity = null,
                    unitCost = null,
                    amount = p.amount,
                    note = p.note
                )
            }

            val retEntries = returns.filter {
                it.supplier.trim().lowercase() == key &&
                    (startMs == null || it.createdAt >= startMs) &&
                    (endMs == null || it.createdAt < endMs)
            }.map { ret ->
                SupplierLedgerEntry(
                    id = ret.id,
                    entryType = "return",
                    createdAt = ret.createdAt,
                    supplier = ret.supplier,
                    reference = ret.imei,
                    productName = productMap[ret.productId]?.name,
                    quantity = ret.qty,
                    unitCost = null,
                    amount = ret.creditAmount,
                    note = ret.note
                )
            }

            (recEntries + payEntries + retEntries)
                .sortedWith(compareByDescending<SupplierLedgerEntry> { it.createdAt }.thenByDescending { it.id })
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    fun observeDealerRisks(): Flow<List<DealerRiskRow>> {
        val core = combine(allRetailersFlow, allUsersFlow, allSalesFlow, allRetailerPaymentsFlow, allMovementsFlow) { r, u, s, p, m ->
            FiveTuple(r, u, s, p, m)
        }
        return combine(
            core,
            allBlocksFlow,
            allRiskAssessmentsFlow,
            allSalesReturnsFlow,
            overdueDaysFlow
        ) { tuple, blocksRaw, assessmentsRaw, salesReturns, overdueDays ->
            val retailers = tuple.a
            val users = tuple.b.associateBy { it.id }
            val sales = tuple.c
            val payments = tuple.d
            val movements = tuple.e
            val blocks = blocksRaw.associateBy { it.retailerId }
            val assessments = assessmentsRaw.associateBy { it.retailerId }

            val now = System.currentTimeMillis()
            val factsList = buildDealerFacts(retailers, users, sales, payments, salesReturns, movements, blocks, now, overdueDays)

            factsList.map { f ->
                val a = assessments[f.id]
                val stale = a != null && a.factsJson != factsSignature(f)
                DealerRiskRow(
                    facts = f,
                    score = a?.score,
                    reasonBn = a?.reasonBn,
                    reasonEn = a?.reasonEn,
                    actionBn = a?.actionBn,
                    actionEn = a?.actionEn,
                    assessedAt = a?.assessedAt,
                    stale = stale
                )
            }.sortedWith(
                compareByDescending<DealerRiskRow> { it.score ?: -1 }
                    .thenByDescending { it.facts.overdueAmount }
                    .thenByDescending { it.facts.totalDue }
                    .thenBy { it.facts.name }
            )
        }.flowOn(Dispatchers.Default).distinctUntilChanged()
    }

    suspend fun assessDealerRisk(actorId: String) {
        val actor = requireActiveAdmin(actorId)
        val retailers = db.retailerDao().getAll()
        if (retailers.isEmpty()) return
        val users = db.userDao().getAll().associateBy { it.id }
        val sales = db.saleDao().getAll()
        val payments = db.retailerPaymentDao().getAll()
        val returns = db.salesReturnDao().getAll()
        val movements = db.stockMovementDao().getAll()
        val blocks = db.dealerRiskDao().getBlocks().associateBy { it.retailerId }
        val overdueDays = prefs.overdueDaysFlow.first()
        val now = System.currentTimeMillis()

        val factsList = buildDealerFacts(retailers, users, sales, payments, returns, movements, blocks, now, overdueDays)
        val assessments = factsList.map { f ->
            val scored = evaluateDealerRisk(f)
            DealerRiskAssessmentEntity(
                retailerId = f.id,
                score = scored.score,
                reasonBn = scored.reasonBn,
                reasonEn = scored.reasonEn,
                actionBn = scored.actionBn,
                actionEn = scored.actionEn,
                assessedAt = now,
                assessedBy = actor.id,
                model = "firoza-local-risk-v1",
                factsJson = factsSignature(f)
            )
        }
        db.dealerRiskDao().upsertAssessments(assessments)
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun setDealerBlock(actorId: String, retailerId: String, blocked: Boolean, confirmed: Boolean) {
        val actor = requireActiveAdmin(actorId)
        if (!confirmed) throw IllegalArgumentException("Explicit owner confirmation required")
        db.retailerDao().getById(retailerId) ?: throw IllegalArgumentException("Dealer not found")
        db.dealerRiskDao().upsertBlock(
            DealerBlockEntity(
                retailerId = retailerId,
                blocked = blocked,
                confirmedBy = actor.id,
                confirmedAt = System.currentTimeMillis()
            )
        )
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun manageUserAccess(
        actorId: String,
        targetUserId: String,
        role: String,
        active: Boolean,
        permissions: ActionPermissions,
        reason: String,
        confirmed: Boolean
    ) {
        val actor = requireActiveSuperOrOwner(actorId)
        if (!confirmed || reason.trim().length < 3) {
            throw IllegalArgumentException("Confirmation and reason (>= 3 chars) required")
        }
        if (targetUserId == actor.id && (!CurrentUser.isSuperOrOwnerRole(role) || !active)) {
            throw IllegalArgumentException("Cannot remove your own owner/super admin access")
        }
        if (role !in CurrentUser.ALL_ROLES) {
            throw IllegalArgumentException("Invalid role")
        }

        db.withTransaction {
            val target = db.userDao().getById(targetUserId)
                ?: throw IllegalArgumentException("User not found")
            val allUsers = db.userDao().getAll()
            if (CurrentUser.isSuperOrOwnerRole(target.role) && (!CurrentUser.isSuperOrOwnerRole(role) || !active)) {
                val otherActiveOwners = allUsers.count {
                    it.id != targetUserId && CurrentUser.isSuperOrOwnerRole(it.role) && it.active
                }
                if (otherActiveOwners == 0) {
                    throw IllegalArgumentException("At least one active owner or super admin account must remain")
                }
            }
            if (!active && role == "salesman") {
                val heldByProd = db.stockMovementDao().getForSalesman(targetUserId)
                    .groupBy { it.productId }
                    .mapValues { (_, list) -> list.sumOf { if (it.kind == "issue") it.qty else -it.qty } }
                if (heldByProd.values.any { it != 0 }) {
                    throw IllegalArgumentException("Return or reconcile held stock before deactivating this salesman")
                }
                val salesPaid = db.saleDao().getAll().filter { it.salesmanId == targetUserId }.sumOf { it.paid }
                val paySum = db.retailerPaymentDao().getAll().filter { it.salesmanId == targetUserId }.sumOf { it.amount }
                val depSum = db.depositDao().getAll().filter { it.salesmanId == targetUserId }.sumOf { it.amount }
                if (kotlin.math.abs(salesPaid + paySum - depSum) > 0.01) {
                    throw IllegalArgumentException("Reconcile salesman cash before deactivation")
                }
            }

            val beforeJson = JSONObject()
                .put("role", target.role)
                .put("active", target.active)
                .put("sales", target.permSales)
                .put("returns", target.permReturns)
                .put("retailer_manage", target.permRetailerManage)
                .put("collect_payment", target.permCollectPayment)
                .toString()

            val updated = target.copy(
                role = role,
                active = active,
                permSales = permissions.sales,
                permReturns = permissions.returns,
                permRetailerManage = permissions.retailerManage,
                permCollectPayment = permissions.collectPayment
            )
            db.userDao().update(updated)

            val afterJson = JSONObject()
                .put("role", role)
                .put("active", active)
                .put("sales", permissions.sales)
                .put("returns", permissions.returns)
                .put("retailer_manage", permissions.retailerManage)
                .put("collect_payment", permissions.collectPayment)
                .toString()

            db.auditAndExportDao().insertAudit(
                BusinessAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actor = actor.id,
                    action = "access_change",
                    entity = "user_roles",
                    entityId = targetUserId,
                    reason = reason.trim(),
                    beforeData = beforeJson,
                    afterData = afterJson,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun manageBusinessRecord(
        actorId: String,
        table: String,
        id: String,
        action: String, // "update" | "delete"
        values: RecordUpdateValues?,
        reason: String
    ) {
        val actor = requireActiveUser(actorId)
        val actorIsManager = isManager(actor)
        val cleanReason = reason.trim()
        if (cleanReason.length < 3) throw IllegalArgumentException("Reason (>= 3 chars) required")

        if (table != "retailers" && !actorIsManager) {
            throw IllegalStateException("Manager or owner account required")
        }

        if (action == "delete" && (table == "sales" || table == "stock_movements")) {
            cancelBusinessHistory(actor.id, table, id, cleanReason)
            return
        }

        db.withTransaction {
            val now = System.currentTimeMillis()
            when (table) {
                "products" -> {
                    val p = db.productDao().getById(id) ?: throw IllegalArgumentException("Product not found")
                    if (action == "delete") {
                        val hasMovements = db.stockMovementDao().getAll().any { it.productId == id }
                        val hasImeis = db.imeiUnitDao().getAll().any { it.productId == id }
                        val hasReceipts = db.stockReceiptDao().getForProduct(id).isNotEmpty()
                        if (hasMovements || hasImeis || hasReceipts) {
                            throw IllegalStateException("Product has stock or transaction history and cannot be deleted")
                        }
                        db.productDao().deleteById(id)
                        syncEngine.enqueueDeletes(listOf("products" to id))
                        insertAudit(actor.id, "delete", table, id, cleanReason, p.name, null, now)
                    } else {
                        val v = values as? RecordUpdateValues.ProductValues
                            ?: throw IllegalArgumentException("Invalid product fields")
                        if (v.name.isBlank() || v.sellingPrice < 0) throw IllegalArgumentException("Invalid name or price")
                        db.productDao().update(p.copy(name = v.name.trim(), model = v.model?.trim()?.ifBlank { null }, sellingPrice = v.sellingPrice))
                        insertAudit(actor.id, "update", table, id, cleanReason, p.name, v.name.trim(), now)
                    }
                }
                "retailers" -> {
                    val r = db.retailerDao().getById(id) ?: throw IllegalArgumentException("Retailer not found")
                    val retAssignments = db.retailerAssignmentDao().getForRetailer(id)
                    if (!actorIsManager && !(actor.permRetailerManage && isSalesmanAssigned(r, actor.id, retAssignments))) {
                        throw IllegalStateException("Retailer management permission denied")
                    }
                    if (action == "delete") {
                        val hasSales = db.saleDao().getByRetailer(id).isNotEmpty()
                        val hasPays = db.retailerPaymentDao().getByRetailer(id).isNotEmpty()
                        if (hasSales || hasPays) {
                            throw IllegalStateException("Retailer has ledger history and cannot be deleted")
                        }
                        val delAppr = db.retailerApprovalDao().getAll().filter { it.retailerId == id }
                            .map { "retailer_approval_requests" to it.id }
                        val delAsgn = retAssignments.map { "retailer_salesman_assignments" to it.id }
                        db.retailerApprovalDao().deleteByRetailer(id)
                        db.retailerAssignmentDao().deleteByRetailer(id)
                        db.retailerDao().deleteById(id)
                        syncEngine.enqueueDeletes(delAppr + delAsgn + listOf("retailers" to id))
                        insertAudit(actor.id, "delete", table, id, cleanReason, r.name, null, now)
                    } else {
                        val v = values as? RecordUpdateValues.RetailerValues
                            ?: throw IllegalArgumentException("Invalid retailer fields")
                        if (v.name.isBlank()) throw IllegalArgumentException("Name is required")
                        val newSalesmanId = if (actorIsManager && !v.salesmanId.isNullOrBlank()) {
                            val sm = db.userDao().getById(v.salesmanId)
                                ?: throw IllegalArgumentException("Assigned salesman not found")
                            if (!sm.active) throw IllegalStateException("Assigned salesman is inactive")
                            sm.id
                        } else {
                            r.salesmanId
                        }
                        val newLimit = if (actorIsManager && v.creditLimit != null) {
                            if (v.creditLimit < 0) throw IllegalArgumentException("Credit limit cannot be negative")
                            v.creditLimit
                        } else {
                            r.creditLimit
                        }
                        val newDiscount = if (actorIsManager && v.defaultDiscountPercent != null) {
                            if (v.defaultDiscountPercent < 0.0 || v.defaultDiscountPercent > 100.0) {
                                throw IllegalArgumentException("Discount percent must be 0..100")
                            }
                            v.defaultDiscountPercent
                        } else {
                            r.defaultDiscountPercent
                        }
                        val newDueDays = if (actorIsManager && v.paymentDueDays != null) {
                            if (v.paymentDueDays !in 1..365) throw IllegalArgumentException("Payment due days must be 1..365")
                            v.paymentDueDays
                        } else {
                            r.paymentDueDays
                        }
                        db.retailerDao().update(
                            r.copy(
                                name = v.name.trim(),
                                phone = v.phone?.trim()?.ifBlank { null },
                                address = v.address?.trim()?.ifBlank { null },
                                salesmanId = newSalesmanId,
                                creditLimit = newLimit,
                                defaultDiscountPercent = newDiscount,
                                paymentDueDays = newDueDays
                            )
                        )
                        val limitChanged = kotlin.math.abs(newLimit - r.creditLimit) > 0.005
                        val discChanged = kotlin.math.abs(newDiscount - r.defaultDiscountPercent) > 0.005
                        val daysChanged = newDueDays != r.paymentDueDays
                        if (actorIsManager && (limitChanged || discChanged || daysChanged)) {
                            val syncedAssigns = retAssignments.mapNotNull { a ->
                                val updLimit = if (limitChanged && (a.creditLimit <= 0.0 || kotlin.math.abs(a.creditLimit - r.creditLimit) < 0.01)) newLimit else a.creditLimit
                                val updDisc = if (discChanged && (a.discountPercent <= 0.0 || kotlin.math.abs(a.discountPercent - r.defaultDiscountPercent) < 0.01)) newDiscount else a.discountPercent
                                val updDays = if (daysChanged && (a.paymentDueDays <= 0 || a.paymentDueDays == r.paymentDueDays)) newDueDays else a.paymentDueDays
                                if (updLimit != a.creditLimit || updDisc != a.discountPercent || updDays != a.paymentDueDays) {
                                    a.copy(creditLimit = updLimit, discountPercent = updDisc, paymentDueDays = updDays)
                                } else null
                            }
                            if (syncedAssigns.isNotEmpty()) {
                                db.retailerAssignmentDao().insertAll(syncedAssigns)
                            }
                        }
                        if (retAssignments.none { it.salesmanId == newSalesmanId }) {
                            db.retailerAssignmentDao().insert(
                                RetailerSalesmanAssignmentEntity(
                                    id = "${id}_$newSalesmanId",
                                    retailerId = id,
                                    salesmanId = newSalesmanId,
                                    brandScope = "",
                                    creditLimit = newLimit,
                                    discountPercent = newDiscount,
                                    paymentDueDays = newDueDays,
                                    active = true,
                                    assignedBy = actor.id,
                                    createdAt = now
                                )
                            )
                        }
                        insertAudit(
                            actor.id,
                            "update",
                            table,
                            id,
                            cleanReason,
                            "${r.name} (sr=${r.salesmanId}, limit=${r.creditLimit}, disc=${r.defaultDiscountPercent}%, days=${r.paymentDueDays})",
                            "${v.name.trim()} (sr=$newSalesmanId, limit=$newLimit, disc=$newDiscount%, days=$newDueDays)",
                            now
                        )
                    }
                }
                "profiles" -> {
                    if (action == "delete") throw IllegalArgumentException("Use Users & Access to deactivate accounts")
                    val u = db.userDao().getById(id) ?: throw IllegalArgumentException("Profile not found")
                    val v = values as? RecordUpdateValues.ProfileValues
                        ?: throw IllegalArgumentException("Invalid profile fields")
                    if (v.fullName.isBlank()) throw IllegalArgumentException("Full name is required")
                    val target = v.monthlyTarget ?: u.monthlyTarget
                    val rate = v.commissionRate ?: u.commissionRate
                    if (target < 0 || rate < 0 || rate > 100) {
                        throw IllegalArgumentException("Target must be >= 0 and commission 0..100%")
                    }
                    val compChanged = (target != u.monthlyTarget || rate != u.commissionRate)
                    db.userDao().update(
                        u.copy(
                            fullName = v.fullName.trim(),
                            phone = v.phone?.trim()?.ifBlank { null },
                            monthlyTarget = target,
                            commissionRate = rate
                        )
                    )
                    insertAudit(
                        actor.id,
                        if (compChanged) "salesman_compensation" else "update",
                        table,
                        id,
                        cleanReason,
                        "${u.fullName} (T=${u.monthlyTarget}, C=${u.commissionRate}%)",
                        "${v.fullName.trim()} (T=$target, C=$rate%)",
                        now
                    )
                }
                "expenses" -> {
                    val exp = db.expenseDao().getById(id) ?: throw IllegalArgumentException("Expense not found")
                    if (action == "delete") {
                        db.expenseDao().deleteById(id)
                        syncEngine.enqueueDeletes(listOf("expenses" to id))
                        insertAudit(actor.id, "delete", table, id, cleanReason, "${exp.title} (${exp.amount})", null, now)
                    } else {
                        val v = values as? RecordUpdateValues.ExpenseValues
                            ?: throw IllegalArgumentException("Invalid expense fields")
                        if (v.title.isBlank() || v.amount <= 0) throw IllegalArgumentException("Valid title and positive amount required")
                        db.expenseDao().update(
                            exp.copy(
                                category = v.category.trim().ifBlank { "other" },
                                title = v.title.trim(),
                                amount = v.amount,
                                salesmanId = v.salesmanId?.ifBlank { null },
                                spentOn = v.spentOn.trim().ifBlank { exp.spentOn },
                                note = v.note?.trim()?.ifBlank { null }
                            )
                        )
                        insertAudit(actor.id, "update", table, id, cleanReason, "${exp.title} (${exp.amount})", "${v.title} (${v.amount})", now)
                    }
                }
                "retailer_payments" -> {
                    val pay = db.retailerPaymentDao().getById(id) ?: throw IllegalArgumentException("Payment not found")
                    if (action == "delete") {
                        db.retailerPaymentDao().deleteById(id)
                        syncEngine.enqueueDeletes(listOf("retailer_payments" to id))
                        insertAudit(actor.id, "delete", table, id, cleanReason, pay.amount.toString(), null, now)
                    } else {
                        val v = values as? RecordUpdateValues.AmountNoteValues
                            ?: throw IllegalArgumentException("Invalid payment fields")
                        if (v.amount <= 0) throw IllegalArgumentException("Positive amount required")
                        val salesDue = db.saleDao().getByRetailer(pay.retailerId).sumOf { it.total - it.paid }
                        val otherPay = db.retailerPaymentDao().getByRetailer(pay.retailerId)
                            .filter { it.id != id }.sumOf { it.amount }
                        val returnsCredit = db.salesReturnDao().getByRetailer(pay.retailerId)
                            .filter { it.resolution != "replaced" }.sumOf { it.refundAmount }
                        if (v.amount > salesDue - otherPay - returnsCredit + 0.005) {
                            throw IllegalArgumentException("Payment exceeds retailer due")
                        }
                        db.retailerPaymentDao().update(pay.copy(amount = v.amount, note = v.note?.trim()?.ifBlank { null }))
                        insertAudit(actor.id, "update", table, id, cleanReason, pay.amount.toString(), v.amount.toString(), now)
                    }
                }
                "deposits" -> {
                    val dep = db.depositDao().getById(id) ?: throw IllegalArgumentException("Deposit not found")
                    if (action == "delete") {
                        db.depositDao().deleteById(id)
                        syncEngine.enqueueDeletes(listOf("deposits" to id))
                        insertAudit(actor.id, "delete", table, id, cleanReason, dep.amount.toString(), null, now)
                    } else {
                        val v = values as? RecordUpdateValues.AmountNoteValues
                            ?: throw IllegalArgumentException("Invalid deposit fields")
                        if (v.amount <= 0) throw IllegalArgumentException("Positive amount required")
                        db.depositDao().update(dep.copy(amount = v.amount, note = v.note?.trim()?.ifBlank { null }))
                        insertAudit(actor.id, "update", table, id, cleanReason, dep.amount.toString(), v.amount.toString(), now)
                    }
                }
                "supplier_payments" -> {
                    val sp = db.supplierPaymentDao().getById(id) ?: throw IllegalArgumentException("Supplier payment not found")
                    if (action == "delete") {
                        db.supplierPaymentDao().deleteById(id)
                        syncEngine.enqueueDeletes(listOf("supplier_payments" to id))
                        insertAudit(actor.id, "delete", table, id, cleanReason, sp.amount.toString(), null, now)
                    } else {
                        val v = values as? RecordUpdateValues.AmountNoteValues
                            ?: throw IllegalArgumentException("Invalid payment fields")
                        if (v.amount <= 0) throw IllegalArgumentException("Positive amount required")
                        val key = sp.supplier.trim().lowercase()
                        val purchased = db.stockReceiptDao().getAll()
                            .filter { it.supplier.trim().lowercase() == key && it.unitCost != null }
                            .sumOf { it.quantityReceived * (it.unitCost ?: 0.0) }
                        val otherPaid = db.supplierPaymentDao().getAll()
                            .filter { it.supplier.trim().lowercase() == key && it.id != id }
                            .sumOf { it.amount }
                        val returnedSup = db.purchaseReturnDao().getAll()
                            .filter { it.supplier.trim().lowercase() == key }
                            .sumOf { it.creditAmount }
                        if (v.amount > purchased - otherPaid - returnedSup + 0.005) {
                            throw IllegalArgumentException("Payment exceeds supplier due")
                        }
                        db.supplierPaymentDao().update(sp.copy(amount = v.amount, note = v.note?.trim()?.ifBlank { null }))
                        insertAudit(actor.id, "update", table, id, cleanReason, sp.amount.toString(), v.amount.toString(), now)
                    }
                }
                "imei_units" -> {
                    if (action != "delete") throw IllegalArgumentException("IMEI units can only be deleted if unused")
                    val unit = db.imeiUnitDao().getById(id) ?: throw IllegalArgumentException("IMEI not found")
                    if (unit.status != "in_stock") {
                        throw IllegalStateException("Only in-stock IMEIs can be removed")
                    }
                    val hasMoves = db.stockMovementDao().getAll().any { it.imei == unit.imei }
                    if (hasMoves) throw IllegalStateException("IMEI has movement history")
                    if (unit.receiptId != null) {
                        val rec = db.stockReceiptDao().getById(unit.receiptId)
                            ?: throw IllegalStateException("Receipt missing")
                        if (rec.quantityRemaining <= 0) throw IllegalStateException("IMEI receipt stock is inconsistent")
                        db.stockReceiptDao().update(rec.copy(quantityRemaining = rec.quantityRemaining - 1))
                    }
                    db.imeiUnitDao().deleteById(id)
                    syncEngine.enqueueDeletes(listOf("imei_units" to id))
                    insertAudit(actor.id, "delete", table, id, cleanReason, unit.imei, null, now)
                }
                "stock_receipts" -> {
                    if (action != "delete") throw IllegalArgumentException("Stock receipts can only be deleted if unused")
                    val rec = db.stockReceiptDao().getById(id) ?: throw IllegalArgumentException("Receipt not found")
                    if (rec.quantityRemaining != rec.quantityReceived) {
                        throw IllegalStateException("Receipt stock has already been issued or consumed")
                    }
                    val hasMoves = db.stockMovementDao().getAll().any { it.receiptId == id }
                    if (hasMoves) throw IllegalStateException("Receipt has stock movement history")
                    val product = db.productDao().getById(rec.productId)
                        ?: throw IllegalStateException("Product not found")
                    val delImeis = if (product.isSmartphone) {
                        val recImeis = db.imeiUnitDao().getAll().filter { it.receiptId == id }
                        if (recImeis.any { it.status != "in_stock" }) {
                            throw IllegalStateException("Some IMEIs in this receipt are no longer in stock")
                        }
                        db.imeiUnitDao().deleteByReceiptId(id)
                        recImeis.map { "imei_units" to it.id }
                    } else {
                        if (product.stockQty < rec.quantityReceived) {
                            throw IllegalStateException("Insufficient warehouse stock to reverse receipt")
                        }
                        db.productDao().update(product.copy(stockQty = product.stockQty - rec.quantityReceived))
                        emptyList()
                    }
                    db.stockReceiptDao().deleteById(id)
                    syncEngine.enqueueDeletes(delImeis + listOf("stock_receipts" to id))
                    insertAudit(actor.id, "delete", table, id, cleanReason, "${rec.supplier} x ${rec.quantityReceived}", null, now)
                }
                else -> throw IllegalArgumentException("Unsupported table: $table")
            }
        }
        syncEngine.scheduleDebouncedPush()
    }

    private suspend fun cancelBusinessHistory(actorId: String, table: String, id: String, reason: String) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            val allMovements = db.stockMovementDao().getAll()
            if (table == "sales") {
                val sale = db.saleDao().getById(id) ?: throw IllegalArgumentException("Invoice not found")
                if (db.retailerPaymentDao().getByRetailer(sale.retailerId).isNotEmpty()) {
                    throw IllegalStateException("Retailer has payments; reconcile them before cancelling invoice")
                }
                val items = db.stockMovementDao().getBySaleId(id)
                for (m in items) {
                    if (m.imei != null) {
                        val laterImei = allMovements.any {
                            it.imei == m.imei && it.saleId != id &&
                                (it.createdAt > m.createdAt || (it.createdAt == m.createdAt && it.id > m.id))
                        }
                        if (laterImei) throw IllegalStateException("Later IMEI history prevents cancellation")
                        val unit = db.imeiUnitDao().getByImei(m.imei)
                        if (unit == null || unit.status != "sold" || unit.salesmanId != m.salesmanId) {
                            throw IllegalStateException("IMEI state has changed")
                        }
                        db.imeiUnitDao().update(unit.copy(status = "with_salesman", retailerId = null))
                    } else if (m.receiptId != null) {
                        val laterReceipt = allMovements.any {
                            it.receiptId == m.receiptId && it.saleId != id &&
                                (it.createdAt > m.createdAt || (it.createdAt == m.createdAt && it.id > m.id))
                        }
                        if (laterReceipt) throw IllegalStateException("Later receipt history prevents cancellation")
                    }
                }
                db.stockMovementDao().deleteBySaleId(id)
                db.saleDao().deleteById(id)
                syncEngine.enqueueDeletes(items.map { "stock_movements" to it.id } + listOf("sales" to id))
                insertAudit(actorId, "cancel", table, id, reason, "sale total ${sale.total}", null, now)
            } else if (table == "stock_movements") {
                val m = db.stockMovementDao().getById(id) ?: throw IllegalArgumentException("Movement not found")
                if (m.kind == "sale") throw IllegalStateException("Cancel the whole invoice instead")
                val laterStock = allMovements.any {
                    it.salesmanId == m.salesmanId && it.productId == m.productId &&
                        (it.createdAt > m.createdAt || (it.createdAt == m.createdAt && it.id > m.id))
                }
                if (laterStock) throw IllegalStateException("Later stock history prevents cancellation")
                val receiptId = m.receiptId ?: throw IllegalStateException("Movement has no purchase receipt")
                val laterRec = allMovements.any {
                    it.receiptId == receiptId &&
                        (it.createdAt > m.createdAt || (it.createdAt == m.createdAt && it.id > m.id))
                }
                if (laterRec) throw IllegalStateException("Later receipt history prevents cancellation")

                val product = db.productDao().getById(m.productId) ?: throw IllegalStateException("Product not found")
                val receipt = db.stockReceiptDao().getById(receiptId) ?: throw IllegalStateException("Receipt not found")

                if (m.imei != null) {
                    val unit = db.imeiUnitDao().getByImei(m.imei) ?: throw IllegalStateException("IMEI missing")
                    when (m.kind) {
                        "issue" -> {
                            if (unit.status != "with_salesman" || unit.salesmanId != m.salesmanId) {
                                throw IllegalStateException("IMEI state has changed")
                            }
                            db.imeiUnitDao().update(unit.copy(status = "in_stock", salesmanId = null, retailerId = null))
                            db.stockReceiptDao().update(receipt.copy(quantityRemaining = receipt.quantityRemaining + 1))
                        }
                        "return" -> {
                            if (unit.status != "in_stock" || unit.salesmanId != null) {
                                throw IllegalStateException("IMEI state has changed")
                            }
                            if (receipt.quantityRemaining <= 0) throw IllegalStateException("Receipt stock inconsistent")
                            db.imeiUnitDao().update(unit.copy(status = "with_salesman", salesmanId = m.salesmanId, retailerId = null))
                            db.stockReceiptDao().update(receipt.copy(quantityRemaining = receipt.quantityRemaining - 1))
                        }
                        "damage" -> {
                            if (unit.status != "damaged" || unit.salesmanId != null) {
                                throw IllegalStateException("IMEI state has changed")
                            }
                            db.imeiUnitDao().update(unit.copy(status = "with_salesman", salesmanId = m.salesmanId, retailerId = null))
                        }
                    }
                } else {
                    when (m.kind) {
                        "issue" -> {
                            val held = getSalesmanHeldLotsFifo(m.salesmanId, m.productId).sumOf { it.heldQty }
                            if (held < m.qty) throw IllegalStateException("Issued stock is no longer in hand")
                            db.stockReceiptDao().update(receipt.copy(quantityRemaining = receipt.quantityRemaining + m.qty))
                            db.productDao().update(product.copy(stockQty = product.stockQty + m.qty))
                        }
                        "return" -> {
                            if (product.stockQty < m.qty) throw IllegalStateException("Returned stock is no longer available")
                            if (receipt.quantityRemaining < m.qty) throw IllegalStateException("Receipt balance inconsistent")
                            db.stockReceiptDao().update(receipt.copy(quantityRemaining = receipt.quantityRemaining - m.qty))
                            db.productDao().update(product.copy(stockQty = product.stockQty - m.qty))
                        }
                        "damage" -> {
                            // No warehouse stock update needed
                        }
                    }
                }
                db.stockMovementDao().deleteById(id)
                syncEngine.enqueueDeletes(listOf("stock_movements" to id))
                insertAudit(actorId, "cancel", table, id, reason, "${m.kind} x ${m.qty}", null, now)
            }
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun exportBusinessData(actorId: String): BackupSummary {
        val actor = requireActiveSuperOrOwner(actorId)
        val exportId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val tablesObj = buildBusinessSnapshotJson()
        val prefsObj = buildPreferencesSnapshotJson()
        val checksum = computePayloadSha256(tablesObj, prefsObj)

        val root = JSONObject()
            .put("format", "firoza-business-data")
            .put("version", 6)
            .put("source", exportId)
            .put("exported_at", Instant.ofEpochMilli(now).toString())
            .put("checksum_sha256", checksum)
            .put("preferences", prefsObj)
            .put("tables", tablesObj)

        db.auditAndExportDao().insertExport(
            BusinessExportEntity(
                id = exportId,
                actor = actor.id,
                snapshotJson = root.toString(),
                createdAt = now
            )
        )

        val counts = linkedMapOf<String, Int>()
        val keys = tablesObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            counts[k] = tablesObj.getJSONArray(k).length()
        }
        val totalRecords = counts.values.sum()
        val summaryText = listOf(
            "products",
            "imei_units",
            "retailers",
            "retailer_salesman_assignments",
            "sales",
            "expenses",
            "stock_receipts",
            "users"
        )
            .mapNotNull { k -> counts[k]?.let { "$k:$it" } }
            .joinToString(", ")
        prefs.saveLastBackupMeta(now, totalRecords, summaryText)

        return BackupSummary(
            json = root.toString(2),
            backupId = exportId,
            exportedAt = now,
            counts = counts
        )
    }

    private suspend fun saveInternalSafetySnapshot(actorId: String, reasonTag: String): String {
        val exportId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val tablesObj = buildBusinessSnapshotJson()
        val prefsObj = buildPreferencesSnapshotJson()
        val checksum = computePayloadSha256(tablesObj, prefsObj)
        val root = JSONObject()
            .put("format", "firoza-business-data")
            .put("version", 6)
            .put("source", exportId)
            .put("exported_at", Instant.ofEpochMilli(now).toString())
            .put("checksum_sha256", checksum)
            .put("preferences", prefsObj)
            .put("tables", tablesObj)
        db.auditAndExportDao().insertExport(
            BusinessExportEntity(
                id = exportId,
                actor = actorId,
                snapshotJson = root.toString(),
                createdAt = now
            )
        )
        prefs.saveSafetySnapshotMeta(exportId, now, reasonTag)
        return exportId
    }

    suspend fun exportSafetySnapshotJson(actorId: String): BackupSummary {
        requireActiveSuperOrOwner(actorId)
        val meta = prefs.safetySnapshotMetaFlow.first()
            ?: throw IllegalStateException("No auto-safety snapshot available")
        val export = db.auditAndExportDao().getExportById(meta.exportId)
            ?: throw IllegalStateException("Safety snapshot record not found")
        val root = JSONObject(export.snapshotJson)
        val tablesObj = root.optJSONObject("tables") ?: JSONObject()
        val counts = linkedMapOf<String, Int>()
        val keys = tablesObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            counts[k] = tablesObj.optJSONArray(k)?.length() ?: 0
        }
        return BackupSummary(
            json = root.toString(2),
            backupId = export.id,
            exportedAt = export.createdAt,
            counts = counts
        )
    }

    fun inspectBackupJson(backupJsonText: String): BackupPreviewInfo {
        if (backupJsonText.isBlank()) {
            return BackupPreviewInfo(
                valid = false, version = 0, exportedAtIso = "", businessName = null,
                checksumStatus = "invalid", errorMessage = "Empty file",
                counts = emptyMap(), hasUsers = false, hasBusinessInfo = false,
                hasAuditLogs = false, hasRiskAndBlocks = false
            )
        }
        return try {
            val root = JSONObject(backupJsonText)
            if (root.optString("format") != "firoza-business-data") {
                return BackupPreviewInfo(
                    valid = false, version = 0, exportedAtIso = "", businessName = null,
                    checksumStatus = "invalid", errorMessage = "Not a FIROZA backup file",
                    counts = emptyMap(), hasUsers = false, hasBusinessInfo = false,
                    hasAuditLogs = false, hasRiskAndBlocks = false
                )
            }
            val version = root.optInt("version", -1)
            if (version !in 1..6) {
                return BackupPreviewInfo(
                    valid = false, version = version, exportedAtIso = "", businessName = null,
                    checksumStatus = "invalid", errorMessage = "Unsupported backup version: v$version",
                    counts = emptyMap(), hasUsers = false, hasBusinessInfo = false,
                    hasAuditLogs = false, hasRiskAndBlocks = false
                )
            }
            val tables = root.getJSONObject("tables")
            val prefsObj = root.optJSONObject("preferences")
            val expectedHash = root.optString("checksum_sha256", "")
            val checksumStatus = when {
                version >= 4 && expectedHash.isNotBlank() -> {
                    val actualHash = computePayloadSha256(tables, prefsObj)
                    if (actualHash.equals(expectedHash, ignoreCase = true)) "verified" else "corrupted"
                }
                else -> "legacy"
            }
            if (checksumStatus == "corrupted") {
                return BackupPreviewInfo(
                    valid = false, version = version,
                    exportedAtIso = root.optString("exported_at", ""),
                    businessName = prefsObj?.optJSONObject("business_info")?.optString("name")?.ifBlank { null },
                    checksumStatus = "corrupted",
                    errorMessage = "Checksum mismatch — file is corrupted or modified",
                    counts = emptyMap(), hasUsers = false, hasBusinessInfo = false,
                    hasAuditLogs = false, hasRiskAndBlocks = false
                )
            }
            val counts = linkedMapOf<String, Int>()
            val keys = tables.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                counts[k] = tables.optJSONArray(k)?.length() ?: 0
            }
            val bizName = prefsObj?.optJSONObject("business_info")?.optString("name")?.ifBlank { null }
            BackupPreviewInfo(
                valid = true,
                version = version,
                exportedAtIso = root.optString("exported_at", ""),
                businessName = bizName,
                checksumStatus = checksumStatus,
                errorMessage = null,
                counts = counts,
                hasUsers = (counts["users"] ?: 0) > 0,
                hasBusinessInfo = prefsObj != null,
                hasAuditLogs = (counts["business_audit"] ?: 0) > 0,
                hasRiskAndBlocks = (counts["dealer_blocks"] ?: 0) > 0 || (counts["dealer_risk_assessments"] ?: 0) > 0
            )
        } catch (e: Exception) {
            BackupPreviewInfo(
                valid = false, version = 0, exportedAtIso = "", businessName = null,
                checksumStatus = "invalid", errorMessage = e.message ?: "Invalid JSON format",
                counts = emptyMap(), hasUsers = false, hasBusinessInfo = false,
                hasAuditLogs = false, hasRiskAndBlocks = false
            )
        }
    }

    suspend fun resetBusinessData(
        actorId: String,
        confirmation: String,
        safetyBackupId: String,
        mode: ResetMode = ResetMode.BUSINESS_ONLY
    ) {
        val actor = requireActiveSuperOrOwner(actorId)
        if (confirmation != RESET_PHRASE) {
            throw IllegalArgumentException("Owner confirmation phrase required")
        }
        val now = System.currentTimeMillis()
        val autoSafetyId = saveInternalSafetySnapshot(
            actor.id,
            if (mode == ResetMode.FACTORY_FULL) "pre_factory_reset" else "pre_business_reset"
        )

        db.withTransaction {
            val tombstones = syncEngine.collectAllBusinessRecordIds(
                includeUsersExceptId = if (mode == ResetMode.FACTORY_FULL) actor.id else null,
                includeAudit = mode == ResetMode.FACTORY_FULL
            )
            clearBusinessTables()
            if (mode == ResetMode.FACTORY_FULL) {
                db.auditAndExportDao().deleteAllAudit()
                db.auditAndExportDao().deleteExportsExcept(autoSafetyId)
                db.userDao().deleteOtherUsers(actor.id)
                db.userDao().update(actor.copy(monthlyTarget = 0.0, commissionRate = 0.0))
                insertAudit(actor.id, "factory_reset", null, null, RESET_PHRASE, autoSafetyId, "FACTORY_FULL", now)
            } else {
                insertAudit(actor.id, "reset", null, null, RESET_PHRASE, autoSafetyId, "BUSINESS_ONLY", now)
            }
            if (tombstones.isNotEmpty()) {
                syncEngine.enqueueDeletes(tombstones)
            }
        }
        if (mode == ResetMode.FACTORY_FULL) {
            prefs.saveBusinessInfo(BusinessInfo.DEFAULT)
            prefs.setOverdueDaysThreshold(30)
            prefs.setAlertsEnabled(true)
            prefs.savePinSettings(null, false)
            prefs.clearLastBackupMeta()
            prefs.markSettingsUpdated()
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun restoreBusinessData(
        actorId: String,
        confirmation: String,
        backupJsonText: String,
        safetyBackupId: String,
        options: RestoreOptions = RestoreOptions()
    ) {
        val actor = requireActiveSuperOrOwner(actorId)
        if (confirmation != RESTORE_PHRASE) {
            throw IllegalArgumentException("Owner confirmation phrase required")
        }
        val root = JSONObject(backupJsonText)
        if (root.optString("format") != "firoza-business-data") {
            throw IllegalArgumentException("Invalid backup format")
        }
        val version = root.optInt("version", -1)
        if (version !in 1..6) {
            throw IllegalArgumentException("Unsupported backup version")
        }
        val tables = root.getJSONObject("tables")
        val prefsObj = root.optJSONObject("preferences")
        val expectedHash = root.optString("checksum_sha256", "")
        if (version >= 4 && expectedHash.isNotBlank()) {
            val actualHash = computePayloadSha256(tables, prefsObj)
            if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                throw IllegalArgumentException("Backup integrity check failed (checksum mismatch)")
            }
        }

        val now = System.currentTimeMillis()
        val autoSafetyId = saveInternalSafetySnapshot(actor.id, "pre_restore")

        val products = parseProducts(tables.optJSONArray("products"))
        val retailers = parseRetailers(tables.optJSONArray("retailers"))
        val assignmentsRaw = parseRetailerAssignments(tables.optJSONArray("retailer_salesman_assignments"))
        val assignments = if (assignmentsRaw.isNotEmpty()) {
            assignmentsRaw
        } else {
            retailers.filter { it.salesmanId.isNotBlank() }.map { r ->
                RetailerSalesmanAssignmentEntity(
                    id = "${r.id}_${r.salesmanId}",
                    retailerId = r.id,
                    salesmanId = r.salesmanId,
                    brandScope = "",
                    creditLimit = r.creditLimit,
                    discountPercent = r.defaultDiscountPercent,
                    paymentDueDays = r.paymentDueDays,
                    active = true,
                    assignedBy = actor.id,
                    createdAt = r.createdAt
                )
            }
        }
        val approvals = parseRetailerApprovals(tables.optJSONArray("retailer_approval_requests"))
        val receipts = parseReceipts(tables.optJSONArray("stock_receipts"))
        val imeis = parseImeis(tables.optJSONArray("imei_units"))
        val sales = parseSales(tables.optJSONArray("sales"))
        val movements = parseMovements(tables.optJSONArray("stock_movements"))
        val retPayments = parseRetailerPayments(tables.optJSONArray("retailer_payments"))
        val supPayments = parseSupplierPayments(tables.optJSONArray("supplier_payments"))
        val deposits = parseDeposits(tables.optJSONArray("deposits"))
        val expenses = parseExpenses(tables.optJSONArray("expenses"))
        val salesReturns = parseSalesReturns(tables.optJSONArray("sales_returns"))
        val purchaseReturns = parsePurchaseReturns(tables.optJSONArray("purchase_returns"))
        val blocks = parseDealerBlocks(tables.optJSONArray("dealer_blocks"))
        val riskAssessments = parseDealerRiskAssessments(tables.optJSONArray("dealer_risk_assessments"))
        val restoredUsers = parseUsers(tables.optJSONArray("users"))
        val restoredAudit = parseAuditLogs(tables.optJSONArray("business_audit"))

        var activeUserIdAfterRestore = actor.id

        db.withTransaction {
            val oldIds = syncEngine.collectAllBusinessRecordIds(
                includeUsersExceptId = if (options.restoreUsersAndAccess && restoredUsers.isNotEmpty()) "" else null,
                includeAudit = options.restoreAuditLogs && restoredAudit.isNotEmpty()
            ).toSet()
            clearBusinessTables()
            if (products.isNotEmpty()) db.productDao().insertAll(products)
            if (retailers.isNotEmpty()) db.retailerDao().insertAll(retailers)
            if (assignments.isNotEmpty()) db.retailerAssignmentDao().insertAll(assignments)
            if (approvals.isNotEmpty()) db.retailerApprovalDao().insertAll(approvals)
            if (receipts.isNotEmpty()) db.stockReceiptDao().insertAll(receipts)
            if (imeis.isNotEmpty()) db.imeiUnitDao().insertAll(imeis)
            if (sales.isNotEmpty()) db.saleDao().insertAll(sales)
            if (movements.isNotEmpty()) db.stockMovementDao().insertAll(movements)
            if (retPayments.isNotEmpty()) db.retailerPaymentDao().insertAll(retPayments)
            if (supPayments.isNotEmpty()) db.supplierPaymentDao().insertAll(supPayments)
            if (deposits.isNotEmpty()) db.depositDao().insertAll(deposits)
            if (expenses.isNotEmpty()) db.expenseDao().insertAll(expenses)
            if (salesReturns.isNotEmpty()) db.salesReturnDao().insertAll(salesReturns)
            if (purchaseReturns.isNotEmpty()) db.purchaseReturnDao().insertAll(purchaseReturns)

            if (options.restoreRiskAndBlocks) {
                if (blocks.isNotEmpty()) db.dealerRiskDao().insertAllBlocks(blocks)
                if (riskAssessments.isNotEmpty()) db.dealerRiskDao().upsertAssessments(riskAssessments)
            }

            if (options.restoreUsersAndAccess && restoredUsers.isNotEmpty()) {
                val matchingAdmin = restoredUsers.find {
                    it.email.equals(actor.email, ignoreCase = true) && CurrentUser.isSuperOrOwnerRole(it.role) && it.active
                } ?: restoredUsers.find { CurrentUser.isSuperOrOwnerRole(it.role) && it.active }

                db.userDao().deleteAll()
                db.userDao().insertAll(restoredUsers)
                if (matchingAdmin != null) {
                    activeUserIdAfterRestore = matchingAdmin.id
                } else {
                    db.userDao().insertAll(listOf(actor))
                    activeUserIdAfterRestore = actor.id
                }
            }

            if (options.restoreAuditLogs && restoredAudit.isNotEmpty()) {
                db.auditAndExportDao().deleteAllAudit()
                db.auditAndExportDao().insertAllAudit(restoredAudit)
            }

            val newIds = syncEngine.collectAllBusinessRecordIds(
                includeUsersExceptId = if (options.restoreUsersAndAccess && restoredUsers.isNotEmpty()) "" else null,
                includeAudit = options.restoreAuditLogs && restoredAudit.isNotEmpty()
            ).toSet()
            val removedIds = (oldIds - newIds).toList()
            if (removedIds.isNotEmpty()) {
                syncEngine.enqueueDeletes(removedIds)
            }

            insertAudit(
                activeUserIdAfterRestore,
                "restore",
                null,
                null,
                RESTORE_PHRASE,
                autoSafetyId,
                "v$version (p=${products.size}, r=${retailers.size}, asgn=${assignments.size}, appr=${approvals.size}, s=${sales.size}, e=${expenses.size}, u=${restoredUsers.size})",
                now
            )
        }

        prefs.setCurrentUserId(activeUserIdAfterRestore)
        if (options.restoreBusinessInfoAndLang && prefsObj != null) {
            prefsObj.optJSONObject("business_info")?.let { bi ->
                val name = bi.optString("name").trim()
                val address = bi.optString("address").trim()
                val phone = bi.optString("phone").trim()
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
            val code = prefsObj.optString("lang")
            if (code == "bn" || code == "en") {
                prefs.setLang(AppLang.fromCode(code))
            }
            if (prefsObj.has("overdue_days")) {
                prefs.setOverdueDaysThreshold(prefsObj.optInt("overdue_days", 30))
            }
            if (prefsObj.has("alerts_enabled")) {
                prefs.setAlertsEnabled(prefsObj.optBoolean("alerts_enabled", true))
            }
            if (prefsObj.has("pin_hash")) {
                val restoredPinHash = prefsObj.optString("pin_hash").ifBlank { null }
                val lockOnLaunch = prefsObj.optBoolean("pin_lock_on_launch", false)
                prefs.savePinSettings(restoredPinHash, lockOnLaunch)
            }
            prefs.markSettingsUpdated()
        }
        syncEngine.scheduleDebouncedPush()
    }

    suspend fun rollbackToLastSafetySnapshot(actorId: String) {
        requireActiveSuperOrOwner(actorId)
        val meta = prefs.safetySnapshotMetaFlow.first()
            ?: throw IllegalStateException("No auto-safety snapshot available")
        val export = db.auditAndExportDao().getExportById(meta.exportId)
            ?: throw IllegalStateException("Safety snapshot record not found")
        restoreBusinessData(
            actorId = actorId,
            confirmation = RESTORE_PHRASE,
            backupJsonText = export.snapshotJson,
            safetyBackupId = export.id,
            options = RestoreOptions()
        )
    }

    private suspend fun clearBusinessTables() {
        db.dealerRiskDao().deleteAllAssessments()
        db.dealerRiskDao().deleteAllBlocks()
        db.retailerApprovalDao().deleteAll()
        db.retailerAssignmentDao().deleteAll()
        db.salesReturnDao().deleteAll()
        db.purchaseReturnDao().deleteAll()
        db.expenseDao().deleteAll()
        db.stockMovementDao().deleteAll()
        db.supplierPaymentDao().deleteAll()
        db.retailerPaymentDao().deleteAll()
        db.depositDao().deleteAll()
        db.saleDao().deleteAll()
        db.imeiUnitDao().deleteAll()
        db.stockReceiptDao().deleteAll()
        db.retailerDao().deleteAll()
        db.productDao().deleteAll()
    }

    private suspend fun buildPreferencesSnapshotJson(): JSONObject {
        val biz = prefs.businessInfoFlow.first()
        val lang = prefs.langFlow.first()
        val overdueDays = prefs.overdueDaysFlow.first()
        val alertsEnabled = prefs.alertsEnabledFlow.first()
        val security = prefs.securitySettingsFlow.first()
        return JSONObject()
            .put("lang", lang.code)
            .put("overdue_days", overdueDays)
            .put("alerts_enabled", alertsEnabled)
            .put("pin_hash", security.pinHash ?: "")
            .put("pin_lock_on_launch", security.lockOnLaunch)
            .put(
                "business_info",
                JSONObject()
                    .put("name", biz.name)
                    .put("address", biz.address)
                    .put("phone", biz.phone)
            )
    }

    private suspend fun buildBusinessSnapshotJson(): JSONObject {
        val users = JSONArray().apply {
            db.userDao().getAll().sortedBy { it.id }.forEach { u ->
                put(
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
        val products = JSONArray().apply {
            db.productDao().getAll().sortedBy { it.id }.forEach { p ->
                put(
                    JSONObject()
                        .put("id", p.id)
                        .put("name", p.name)
                        .put("model", p.model)
                        .put("selling_price", p.sellingPrice)
                        .put("cost_price", p.costPrice)
                        .put("is_smartphone", p.isSmartphone)
                        .put("stock_qty", p.stockQty)
                        .put("low_stock_threshold", p.lowStockThreshold)
                        .put("created_at", p.createdAt)
                )
            }
        }
        val retailers = JSONArray().apply {
            db.retailerDao().getAll().sortedBy { it.id }.forEach { r ->
                put(
                    JSONObject()
                        .put("id", r.id)
                        .put("name", r.name)
                        .put("phone", r.phone)
                        .put("address", r.address)
                        .put("salesman_id", r.salesmanId)
                        .put("credit_limit", r.creditLimit)
                        .put("default_discount_percent", r.defaultDiscountPercent)
                        .put("payment_due_days", r.paymentDueDays)
                        .put("created_at", r.createdAt)
                )
            }
        }
        val assignments = JSONArray().apply {
            db.retailerAssignmentDao().getAll().sortedBy { it.id }.forEach { a ->
                put(
                    JSONObject()
                        .put("id", a.id)
                        .put("retailer_id", a.retailerId)
                        .put("salesman_id", a.salesmanId)
                        .put("brand_scope", a.brandScope)
                        .put("credit_limit", a.creditLimit)
                        .put("discount_percent", a.discountPercent)
                        .put("payment_due_days", a.paymentDueDays)
                        .put("active", a.active)
                        .put("assigned_by", a.assignedBy)
                        .put("created_at", a.createdAt)
                )
            }
        }
        val approvals = JSONArray().apply {
            db.retailerApprovalDao().getAll().sortedBy { it.id }.forEach { req ->
                put(
                    JSONObject()
                        .put("id", req.id)
                        .put("retailer_id", req.retailerId)
                        .put("requested_by", req.requestedBy)
                        .put("requested_by_name", req.requestedByName)
                        .put("current_credit_limit", req.currentCreditLimit)
                        .put("proposed_credit_limit", req.proposedCreditLimit)
                        .put("current_discount_percent", req.currentDiscountPercent)
                        .put("proposed_discount_percent", req.proposedDiscountPercent)
                        .put("current_payment_due_days", req.currentPaymentDueDays)
                        .put("proposed_payment_due_days", req.proposedPaymentDueDays)
                        .put("reason", req.reason)
                        .put("status", req.status)
                        .put("reviewed_by", req.reviewedBy)
                        .put("reviewed_by_name", req.reviewedByName)
                        .put("review_note", req.reviewNote)
                        .put("created_at", req.createdAt)
                        .put("reviewed_at", req.reviewedAt)
                )
            }
        }
        val receipts = JSONArray().apply {
            db.stockReceiptDao().getAll().forEach { r ->
                put(
                    JSONObject()
                        .put("id", r.id)
                        .put("receipt_order", r.receiptOrder)
                        .put("product_id", r.productId)
                        .put("supplier", r.supplier)
                        .put("purchase_reference", r.purchaseReference)
                        .put("batch_reference", r.batchReference)
                        .put("quantity_received", r.quantityReceived)
                        .put("quantity_remaining", r.quantityRemaining)
                        .put("unit_cost", r.unitCost)
                        .put("received_on", r.receivedOn)
                        .put("note", r.note)
                        .put("created_by", r.createdBy)
                        .put("created_at", r.createdAt)
                )
            }
        }
        val imeis = JSONArray().apply {
            db.imeiUnitDao().getAll().forEach { u ->
                put(
                    JSONObject()
                        .put("id", u.id)
                        .put("imei", u.imei)
                        .put("product_id", u.productId)
                        .put("receipt_id", u.receiptId)
                        .put("status", u.status)
                        .put("salesman_id", u.salesmanId)
                        .put("retailer_id", u.retailerId)
                        .put("warranty_months", u.warrantyMonths)
                        .put("sold_at", u.soldAt)
                        .put("created_at", u.createdAt)
                )
            }
        }
        val sales = JSONArray().apply {
            db.saleDao().getAll().forEach { s ->
                put(
                    JSONObject()
                        .put("id", s.id)
                        .put("salesman_id", s.salesmanId)
                        .put("retailer_id", s.retailerId)
                        .put("subtotal", s.subtotal)
                        .put("discount", s.discount)
                        .put("delivery_charge", s.deliveryCharge)
                        .put("total", s.total)
                        .put("paid", s.paid)
                        .put("created_at", s.createdAt)
                )
            }
        }
        val movements = JSONArray().apply {
            db.stockMovementDao().getAll().forEach { m ->
                put(
                    JSONObject()
                        .put("id", m.id)
                        .put("salesman_id", m.salesmanId)
                        .put("product_id", m.productId)
                        .put("kind", m.kind)
                        .put("qty", m.qty)
                        .put("unit_price", m.unitPrice)
                        .put("unit_cost", m.unitCost)
                        .put("receipt_id", m.receiptId)
                        .put("imei", m.imei)
                        .put("sale_id", m.saleId)
                        .put("retailer_id", m.retailerId)
                        .put("created_at", m.createdAt)
                )
            }
        }
        val retPays = JSONArray().apply {
            db.retailerPaymentDao().getAll().forEach { p ->
                put(
                    JSONObject()
                        .put("id", p.id)
                        .put("retailer_id", p.retailerId)
                        .put("salesman_id", p.salesmanId)
                        .put("amount", p.amount)
                        .put("note", p.note)
                        .put("created_at", p.createdAt)
                )
            }
        }
        val supPays = JSONArray().apply {
            db.supplierPaymentDao().getAll().forEach { p ->
                put(
                    JSONObject()
                        .put("id", p.id)
                        .put("supplier", p.supplier)
                        .put("amount", p.amount)
                        .put("note", p.note)
                        .put("received_by", p.receivedBy)
                        .put("created_at", p.createdAt)
                )
            }
        }
        val deposits = JSONArray().apply {
            db.depositDao().getAll().forEach { d ->
                put(
                    JSONObject()
                        .put("id", d.id)
                        .put("salesman_id", d.salesmanId)
                        .put("amount", d.amount)
                        .put("note", d.note)
                        .put("received_by", d.receivedBy)
                        .put("created_at", d.createdAt)
                )
            }
        }
        val expenses = JSONArray().apply {
            db.expenseDao().getAll().forEach { e ->
                put(
                    JSONObject()
                        .put("id", e.id)
                        .put("category", e.category)
                        .put("title", e.title)
                        .put("amount", e.amount)
                        .put("salesman_id", e.salesmanId)
                        .put("spent_on", e.spentOn)
                        .put("note", e.note)
                        .put("created_by", e.createdBy)
                        .put("created_at", e.createdAt)
                )
            }
        }
        val salesReturns = JSONArray().apply {
            db.salesReturnDao().getAll().forEach { sr ->
                put(
                    JSONObject()
                        .put("id", sr.id)
                        .put("sale_id", sr.saleId)
                        .put("retailer_id", sr.retailerId)
                        .put("salesman_id", sr.salesmanId)
                        .put("product_id", sr.productId)
                        .put("imei", sr.imei)
                        .put("qty", sr.qty)
                        .put("refund_amount", sr.refundAmount)
                        .put("resolution", sr.resolution)
                        .put("replacement_imei", sr.replacementImei)
                        .put("note", sr.note)
                        .put("created_by", sr.createdBy)
                        .put("created_at", sr.createdAt)
                )
            }
        }
        val purchaseReturns = JSONArray().apply {
            db.purchaseReturnDao().getAll().forEach { pr ->
                put(
                    JSONObject()
                        .put("id", pr.id)
                        .put("supplier", pr.supplier)
                        .put("product_id", pr.productId)
                        .put("receipt_id", pr.receiptId)
                        .put("imei", pr.imei)
                        .put("qty", pr.qty)
                        .put("credit_amount", pr.creditAmount)
                        .put("note", pr.note)
                        .put("created_by", pr.createdBy)
                        .put("created_at", pr.createdAt)
                )
            }
        }
        val blocks = JSONArray().apply {
            db.dealerRiskDao().getBlocks().forEach { b ->
                put(
                    JSONObject()
                        .put("retailer_id", b.retailerId)
                        .put("blocked", b.blocked)
                        .put("confirmed_by", b.confirmedBy)
                        .put("confirmed_at", b.confirmedAt)
                )
            }
        }
        val risks = JSONArray().apply {
            db.dealerRiskDao().getAssessments().forEach { a ->
                put(
                    JSONObject()
                        .put("retailer_id", a.retailerId)
                        .put("score", a.score)
                        .put("reason_bn", a.reasonBn)
                        .put("reason_en", a.reasonEn)
                        .put("action_bn", a.actionBn)
                        .put("action_en", a.actionEn)
                        .put("assessed_at", a.assessedAt)
                        .put("assessed_by", a.assessedBy)
                        .put("model", a.model)
                        .put("facts_json", a.factsJson)
                )
            }
        }
        val audits = JSONArray().apply {
            db.auditAndExportDao().getAllAudit().forEach { a ->
                put(
                    JSONObject()
                        .put("id", a.id)
                        .put("actor", a.actor)
                        .put("action", a.action)
                        .put("entity", a.entity)
                        .put("entity_id", a.entityId)
                        .put("reason", a.reason)
                        .put("before_data", a.beforeData)
                        .put("after_data", a.afterData)
                        .put("created_at", a.createdAt)
                )
            }
        }

        return JSONObject()
            .put("users", users)
            .put("products", products)
            .put("retailers", retailers)
            .put("retailer_salesman_assignments", assignments)
            .put("retailer_approval_requests", approvals)
            .put("stock_receipts", receipts)
            .put("imei_units", imeis)
            .put("sales", sales)
            .put("stock_movements", movements)
            .put("retailer_payments", retPays)
            .put("supplier_payments", supPays)
            .put("deposits", deposits)
            .put("expenses", expenses)
            .put("sales_returns", salesReturns)
            .put("purchase_returns", purchaseReturns)
            .put("dealer_blocks", blocks)
            .put("dealer_risk_assessments", risks)
            .put("business_audit", audits)
    }

    private fun computePayloadSha256(tables: JSONObject, preferences: JSONObject?): String {
        val canonical = buildString {
            append(canonicalJson(tables))
            if (preferences != null) {
                append("|")
                append(canonicalJson(preferences))
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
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

    private suspend fun insertAudit(
        actor: String,
        action: String,
        entity: String?,
        entityId: String?,
        reason: String,
        before: String?,
        after: String?,
        createdAt: Long
    ) {
        db.auditAndExportDao().insertAudit(
            BusinessAuditEntity(
                id = UUID.randomUUID().toString(),
                actor = actor,
                action = action,
                entity = entity,
                entityId = entityId,
                reason = reason,
                beforeData = before,
                afterData = after,
                createdAt = createdAt
            )
        )
    }

    private data class HeldLot(val receiptId: String, val unitCost: Double?, val heldQty: Int)

    private suspend fun getSalesmanHeldLotsFifo(salesmanId: String, productId: String): List<HeldLot> {
        val movements = db.stockMovementDao().getForSalesmanProduct(salesmanId, productId)
        val receipts = db.stockReceiptDao().getForProduct(productId).associateBy { it.id }
        val byReceipt = movements.filter { it.receiptId != null }.groupBy { it.receiptId!! }
        return byReceipt.mapNotNull { (rid, list) ->
            val held = list.sumOf { if (it.kind == "issue") it.qty else -it.qty }
            if (held <= 0) return@mapNotNull null
            val r = receipts[rid]
            HeldLot(rid, r?.unitCost ?: list.firstOrNull()?.unitCost, held)
        }.sortedWith(compareBy({ receipts[it.receiptId]?.receivedOn ?: "" }, { receipts[it.receiptId]?.receiptOrder ?: 0L }))
    }

    private suspend fun requireActiveUser(userId: String): UserEntity {
        val user = db.userDao().getById(userId)
            ?: throw IllegalStateException("Authentication required")
        if (!user.active) throw IllegalStateException("Account inactive")
        return user
    }

    private fun isManager(user: UserEntity): Boolean = CurrentUser.isApproverRole(user.role)

    private fun isSalesmanAssigned(
        retailer: RetailerEntity,
        salesmanId: String,
        assignments: List<RetailerSalesmanAssignmentEntity>
    ): Boolean {
        val retAssignments = assignments.filter { it.retailerId == retailer.id }
        return if (retAssignments.isEmpty()) {
            retailer.salesmanId == salesmanId
        } else {
            retAssignments.any { it.salesmanId == salesmanId && it.active } || retailer.salesmanId == salesmanId
        }
    }

    private suspend fun requireActiveAdmin(userId: String): UserEntity {
        val user = requireActiveUser(userId)
        if (!CurrentUser.isApproverRole(user.role)) throw IllegalStateException("Manager or owner account required")
        return user
    }

    private suspend fun requireActiveSuperOrOwner(userId: String): UserEntity {
        val user = requireActiveUser(userId)
        if (!CurrentUser.isSuperOrOwnerRole(user.role)) throw IllegalStateException("Owner or super admin account required")
        return user
    }

    private fun computeOverdueRetailers(
        retailers: List<RetailerEntity>,
        sales: List<SaleEntity>,
        payments: List<RetailerPaymentEntity>,
        returns: List<SalesReturnEntity>,
        usersById: Map<String, UserEntity>,
        nowMs: Long,
        overdueDaysThreshold: Int = 30,
        assignmentDueDaysByRetailer: Map<String, Int> = emptyMap()
    ): List<OverdueRetailer> {
        val payTotals = payments.groupBy { it.retailerId }.mapValues { (_, list) -> list.sumOf { it.amount } }
        val retTotals = returns.filter { it.resolution != "replaced" }
            .groupBy { it.retailerId }
            .mapValues { (_, list) -> list.sumOf { it.refundAmount } }
        val salesByRet = sales.groupBy { it.retailerId }
        val globalThresholdDays = overdueDaysThreshold.coerceIn(1, 365)
        val out = mutableListOf<OverdueRetailer>()

        for (r in retailers) {
            val rSales = salesByRet[r.id].orEmpty().sortedWith(compareBy<SaleEntity> { it.createdAt }.thenBy { it.id })
            if (rSales.isEmpty()) continue
            val rThreshold = (assignmentDueDaysByRetailer[r.id]?.takeIf { it > 0 }
                ?: r.paymentDueDays.takeIf { it > 0 }
                ?: globalThresholdDays).coerceIn(1, 365)
            val cutoff = nowMs - (rThreshold.toLong() * 24L * 60L * 60L * 1000L)
            var remainingCredit = (payTotals[r.id] ?: 0.0) + (retTotals[r.id] ?: 0.0)
            var totalDue = 0.0
            var overdueAmount = 0.0
            var oldestUnpaidAt: Long? = null

            for (s in rSales) {
                val initBal = max(s.total - s.paid, 0.0)
                val applied = min(initBal, max(remainingCredit, 0.0))
                remainingCredit -= applied
                val rem = max(initBal - applied, 0.0)
                if (rem > 0.005) {
                    totalDue += rem
                    if (s.createdAt <= cutoff) overdueAmount += rem
                    if (oldestUnpaidAt == null || s.createdAt < oldestUnpaidAt) {
                        oldestUnpaidAt = s.createdAt
                    }
                }
            }
            if (overdueAmount > 0.005 && oldestUnpaidAt != null) {
                val ageDays = ((nowMs - oldestUnpaidAt) / (24L * 60L * 60L * 1000L)).toInt()
                out.add(
                    OverdueRetailer(
                        id = r.id,
                        name = r.name,
                        phone = r.phone,
                        address = r.address,
                        salesmanName = usersById[r.salesmanId]?.fullName,
                        totalDue = totalDue,
                        overdueAmount = overdueAmount,
                        ageDays = ageDays
                    )
                )
            }
        }
        return out.sortedWith(compareByDescending<OverdueRetailer> { it.ageDays }.thenBy { it.name })
    }

    private fun buildDealerFacts(
        retailers: List<RetailerEntity>,
        users: Map<String, UserEntity>,
        sales: List<SaleEntity>,
        payments: List<RetailerPaymentEntity>,
        returns: List<SalesReturnEntity>,
        movements: List<StockMovementEntity>,
        blocks: Map<String, DealerBlockEntity>,
        nowMs: Long,
        overdueDaysThreshold: Int = 30,
        assignmentDueDaysByRetailer: Map<String, Int> = emptyMap()
    ): List<DealerFacts> {
        val unattributedCount = movements.count { (it.kind == "return" || it.kind == "damage") && it.retailerId == null }
        val globalDays = overdueDaysThreshold.coerceIn(1, 365)
        val salesByRet = sales.groupBy { it.retailerId }
        val payByRet = payments.groupBy { it.retailerId }
        val salesReturnsByRet = returns.groupBy { it.retailerId }
        val retMovesByRet = movements.filter { (it.kind == "return" || it.kind == "damage") && it.retailerId != null }
            .groupBy { it.retailerId!! }

        return retailers.map { r ->
            val rDays = (assignmentDueDaysByRetailer[r.id]?.takeIf { it > 0 }
                ?: r.paymentDueDays.takeIf { it > 0 }
                ?: globalDays).coerceIn(1, 365)
            val cutoff = nowMs - (rDays.toLong() * 24L * 60L * 60L * 1000L)
            val rSales = salesByRet[r.id].orEmpty().sortedWith(compareBy<SaleEntity> { it.createdAt }.thenBy { it.id })
            val rPays = payByRet[r.id].orEmpty()
            val rSalesRets = salesReturnsByRet[r.id].orEmpty()
            val paySum = rPays.sumOf { it.amount }
            val returnCreditSum = rSalesRets.filter { it.resolution != "replaced" }.sumOf { it.refundAmount }
            var remainingCredit = paySum + returnCreditSum
            var totalDue = 0.0
            var overdueAmount = 0.0
            var oldestUnpaidAt: Long? = null

            for (s in rSales) {
                val initBal = max(s.total - s.paid, 0.0)
                val applied = min(initBal, max(remainingCredit, 0.0))
                remainingCredit -= applied
                val rem = max(initBal - applied, 0.0)
                if (rem > 0.005) {
                    totalDue += rem
                    if (s.createdAt <= cutoff) overdueAmount += rem
                    if (oldestUnpaidAt == null || s.createdAt < oldestUnpaidAt) {
                        oldestUnpaidAt = s.createdAt
                    }
                }
            }
            val ageDays = oldestUnpaidAt?.let { ((nowMs - it) / (24L * 60L * 60L * 1000L)).toInt() } ?: 0
            val rMoves = retMovesByRet[r.id].orEmpty()

            DealerFacts(
                id = r.id,
                name = r.name,
                phone = r.phone,
                salesmanName = users[r.salesmanId]?.fullName,
                invoiceCount = rSales.size,
                salesTotal = rSales.sumOf { it.total },
                paidAtSale = rSales.sumOf { it.paid },
                collected = paySum,
                paymentCount = rPays.size,
                lastPaymentAt = rPays.maxOfOrNull { it.createdAt },
                lastSaleAt = rSales.maxOfOrNull { it.createdAt },
                totalDue = totalDue,
                overdueAmount = overdueAmount,
                ageDays = ageDays,
                linkedReturnQty = rMoves.sumOf { it.qty } + rSalesRets.sumOf { it.qty },
                linkedReturnValue = rMoves.sumOf { it.qty * it.unitPrice } + returnCreditSum,
                unattributedReturnCount = unattributedCount,
                blocked = blocks[r.id]?.blocked == true
            )
        }
    }

    private fun factsSignature(f: DealerFacts): String {
        return listOf(
            f.invoiceCount,
            f.salesTotal.roundToInt(),
            f.paidAtSale.roundToInt(),
            f.collected.roundToInt(),
            f.paymentCount,
            f.totalDue.roundToInt(),
            f.overdueAmount.roundToInt(),
            f.ageDays,
            f.linkedReturnQty
        ).joinToString("|")
    }

    private data class ScoredRisk(
        val score: Int,
        val reasonBn: String,
        val reasonEn: String,
        val actionBn: String,
        val actionEn: String
    )

    private fun evaluateDealerRisk(f: DealerFacts): ScoredRisk {
        if (f.invoiceCount == 0) {
            return ScoredRisk(
                score = 15,
                reasonBn = "এখনো কোনো বিক্রয় ইনভয়েস নেই; ঝুঁকি নির্ধারণ অনিশ্চিত।",
                reasonEn = "No sales invoices recorded yet; payment history is uncertain.",
                actionBn = "প্রথম বিক্রয়ে নগদ সংগ্রহ ও সীমিত ক্রেডিট দিয়ে শুরু করুন।",
                actionEn = "Start with partial cash collection and a conservative credit limit."
            )
        }
        val totalPaid = f.paidAtSale + f.collected
        val collectionRatio = if (f.salesTotal > 0) (totalPaid / f.salesTotal).coerceIn(0.0, 1.0) else 1.0
        val unpaidRatio = 1.0 - collectionRatio
        val overdueRatio = if (f.totalDue > 0) (f.overdueAmount / f.totalDue).coerceIn(0.0, 1.0) else 0.0

        var score = 5.0
        score += unpaidRatio * 35.0
        score += overdueRatio * 30.0
        score += min(f.ageDays / 90.0, 1.0) * 25.0
        if (f.totalDue > 0 && f.paymentCount == 0 && f.ageDays >= 15) score += 10.0
        val finalScore = score.roundToInt().coerceIn(0, 100)

        val pctCollected = (collectionRatio * 100).roundToInt()
        val reasonBn = if (f.totalDue <= 0.01) {
            "মোট ${Formatters.money(f.salesTotal)} বিক্রির বিপরীতে $pctCollected% আদায় হয়েছে; কোনো বকেয়া নেই।"
        } else if (f.overdueAmount > 0) {
            "মোট বাকি ${Formatters.money(f.totalDue)}, যার মধ্যে ${Formatters.money(f.overdueAmount)} ৩০+ দিন পুরোনো (${f.ageDays} দিন); আদায় হার $pctCollected%।"
        } else {
            "মোট বাকি ${Formatters.money(f.totalDue)} (${f.ageDays} দিন); আদায় হার $pctCollected%।"
        }

        val reasonEn = if (f.totalDue <= 0.01) {
            "$pctCollected% collected against ${Formatters.money(f.salesTotal)} in sales; no outstanding balance."
        } else if (f.overdueAmount > 0) {
            "Total due ${Formatters.money(f.totalDue)} with ${Formatters.money(f.overdueAmount)} overdue 30+ days (${f.ageDays}d); $pctCollected% collected."
        } else {
            "Total due ${Formatters.money(f.totalDue)} (${f.ageDays}d); $pctCollected% collected."
        }

        val (actionBn, actionEn) = when {
            finalScore >= 70 -> (
                "অবিলম্বে ফোনে যোগাযোগ করে বকেয়া আদায়ের তারিখ নিন এবং নতুন বাকি নিয়ন্ত্রণ করুন।" to
                    "Follow up immediately for collection commitment and hold additional credit until overdue balance drops."
                )
            finalScore >= 40 -> (
                "পরবর্তী ভিজিটে পুরোনো ইনভয়েস থেকে আংশিক টাকা আদায় নিশ্চিত করুন।" to
                    "Schedule collection on the next route visit targeting oldest open invoices."
                )
            else -> (
                "স্বাভাবিক নিয়মে ফলো-আপ ও নিয়মিত আদায় বজায় রাখুন।" to
                    "Maintain routine follow-up and standard credit terms."
                )
        }

        return ScoredRisk(finalScore, reasonBn, reasonEn, actionBn, actionEn)
    }

    private fun parseProducts(arr: JSONArray?): List<ProductEntity> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ProductEntity(
                id = o.getString("id"),
                name = o.getString("name"),
                model = o.optString("model").ifBlank { null },
                sellingPrice = o.optDouble("selling_price", o.optDouble("price", 0.0)),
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
                phone = o.optString("phone").ifBlank { null },
                address = o.optString("address").ifBlank { null },
                salesmanId = o.getString("salesman_id"),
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
                assignedBy = o.optString("assigned_by").ifBlank { null },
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
                reviewedBy = o.optString("reviewed_by").ifBlank { null },
                reviewedByName = o.optString("reviewed_by_name").ifBlank { null },
                reviewNote = o.optString("review_note").ifBlank { null },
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
                purchaseReference = o.optString("purchase_reference").ifBlank { null },
                batchReference = o.optString("batch_reference").ifBlank { null },
                quantityReceived = o.getInt("quantity_received"),
                quantityRemaining = o.getInt("quantity_remaining"),
                unitCost = if (o.isNull("unit_cost")) null else o.optDouble("unit_cost"),
                receivedOn = o.optString("received_on", Formatters.todayIsoDhaka()),
                note = o.optString("note").ifBlank { null },
                createdBy = o.optString("created_by").ifBlank { null },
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
                receiptId = o.optString("receipt_id").ifBlank { null },
                status = o.getString("status"),
                salesmanId = o.optString("salesman_id").ifBlank { null },
                retailerId = o.optString("retailer_id").ifBlank { null },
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
                receiptId = o.optString("receipt_id").ifBlank { null },
                imei = o.optString("imei").ifBlank { null },
                saleId = o.optString("sale_id").ifBlank { null },
                retailerId = o.optString("retailer_id").ifBlank { null },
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
                note = o.optString("note").ifBlank { null },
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
                note = o.optString("note").ifBlank { null },
                receivedBy = o.optString("received_by").ifBlank { null },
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
                note = o.optString("note").ifBlank { null },
                receivedBy = o.optString("received_by").ifBlank { null },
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
                salesmanId = o.optString("salesman_id").ifBlank { null },
                spentOn = o.optString("spent_on", Formatters.todayIsoDhaka()),
                note = o.optString("note").ifBlank { null },
                createdBy = o.optString("created_by").ifBlank { null },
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
                imei = o.optString("imei").ifBlank { null },
                qty = o.optInt("qty", 1),
                refundAmount = o.optDouble("refund_amount", 0.0),
                resolution = o.optString("resolution", "refund_stock"),
                replacementImei = o.optString("replacement_imei").ifBlank { null },
                note = o.optString("note").ifBlank { null },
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
                receiptId = o.optString("receipt_id").ifBlank { null },
                imei = o.optString("imei").ifBlank { null },
                qty = o.optInt("qty", 1),
                creditAmount = o.optDouble("credit_amount", 0.0),
                note = o.optString("note").ifBlank { null },
                createdBy = o.optString("created_by", ""),
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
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
                phone = o.optString("phone").ifBlank { null },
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
                entity = o.optString("entity").ifBlank { null },
                entityId = o.optString("entity_id").ifBlank { null },
                reason = o.optString("reason").ifBlank { null },
                beforeData = o.optString("before_data").ifBlank { null },
                afterData = o.optString("after_data").ifBlank { null },
                createdAt = parseTimestamp(o.opt("created_at"))
            )
        }
    }

    suspend fun getCurrentActiveUser(): CurrentUser? {
        val uid = prefs.currentUserIdFlow.first() ?: return null
        val entity = db.userDao().getById(uid) ?: return null
        return CurrentUser.fromEntity(entity).takeIf { it.active }
    }

    suspend fun lookupImeiDetails(rawImei: String): com.example.widget.WidgetImeiLookupDetail? {
        val clean = Formatters.extractImei(rawImei)
        val candidate = if (clean.length == 15) clean else rawImei.trim()
        if (candidate.isBlank()) return null
        val unit = db.imeiUnitDao().getByImei(candidate) ?: return null
        val product = db.productDao().getById(unit.productId) ?: return null
        val salesman = unit.salesmanId?.let { db.userDao().getById(it) }
        val retailer = unit.retailerId?.let { db.retailerDao().getById(it) }
        val receipt = unit.receiptId?.let { db.stockReceiptDao().getById(it) }
        return com.example.widget.WidgetImeiLookupDetail(
            imei = unit.imei,
            productId = product.id,
            productName = product.name,
            productModel = product.model,
            sellingPrice = product.sellingPrice,
            unitCost = receipt?.unitCost,
            status = unit.status,
            salesmanId = unit.salesmanId,
            salesmanName = salesman?.fullName,
            retailerId = unit.retailerId,
            retailerName = retailer?.name,
            supplier = receipt?.supplier,
            receivedOn = receipt?.receivedOn
        )
    }

    suspend fun lookupImeiLifecycle(rawImei: String): ImeiLifecycleReport? {
        val clean = Formatters.extractImei(rawImei)
        val candidate = if (clean.length == 15) clean else rawImei.trim()
        if (candidate.isBlank()) return null
        val unit = db.imeiUnitDao().getByImei(candidate) ?: return null
        val product = db.productDao().getById(unit.productId) ?: return null
        val salesman = unit.salesmanId?.let { db.userDao().getById(it) }
        val retailer = unit.retailerId?.let { db.retailerDao().getById(it) }
        val receipt = unit.receiptId?.let { db.stockReceiptDao().getById(it) }
        val saleMoves = db.stockMovementDao().getAll().filter { it.imei == unit.imei && it.kind == "sale" }
        val latestSaleMove = saleMoves.maxByOrNull { it.createdAt }
        val soldAtMillis = unit.soldAt ?: latestSaleMove?.createdAt
        val warrantyExpiresAt = soldAtMillis?.let {
            Instant.ofEpochMilli(it)
                .atZone(Formatters.DHAKA_ZONE)
                .plusMonths(unit.warrantyMonths.toLong().coerceAtLeast(0L))
                .toInstant()
                .toEpochMilli()
        }
        val salesRetNotes = db.salesReturnDao().getAll()
            .filter { it.imei == unit.imei || it.replacementImei == unit.imei }
            .map { "${it.resolution}: ${it.note ?: it.imei ?: ""}" }
        val purchaseRetNotes = db.purchaseReturnDao().getAll()
            .filter { it.imei == unit.imei }
            .map { "purchase_return (${it.supplier}): ${it.note ?: it.imei ?: ""}" }

        return ImeiLifecycleReport(
            imei = unit.imei,
            productId = product.id,
            productName = product.name,
            productModel = product.model,
            sellingPrice = product.sellingPrice,
            unitCost = receipt?.unitCost,
            status = unit.status,
            supplier = receipt?.supplier,
            purchaseReference = receipt?.purchaseReference,
            receivedOn = receipt?.receivedOn,
            salesmanId = unit.salesmanId,
            salesmanName = salesman?.fullName,
            retailerId = unit.retailerId,
            retailerName = retailer?.name,
            saleId = latestSaleMove?.saleId,
            soldAt = soldAtMillis,
            warrantyMonths = unit.warrantyMonths,
            warrantyExpiresAt = warrantyExpiresAt,
            returnNotes = salesRetNotes + purchaseRetNotes
        )
    }

    suspend fun loadWidgetSnapshot(): com.example.widget.WidgetSnapshot {
        val lang = prefs.langFlow.first()
        val biz = prefs.businessInfoFlow.first()
        val uid = prefs.currentUserIdFlow.first()
        val userEntity = uid?.let { db.userDao().getById(it) }
        val user = userEntity?.let { CurrentUser.fromEntity(it) }
        val now = System.currentTimeMillis()

        if (user == null || !user.active) {
            return com.example.widget.WidgetSnapshot(
                signedIn = false,
                userName = "",
                isAdmin = false,
                canSell = false,
                canCollectPayment = false,
                canReturn = false,
                lang = lang,
                businessName = biz.name,
                todaySales = 0.0,
                monthSales = 0.0,
                todayCollected = 0.0,
                totalCollected = 0.0,
                cashInHand = 0.0,
                totalRetailerDue = 0.0,
                overdueTotal = 0.0,
                overdueCount = 0,
                warehouseQty = 0,
                heldQty = 0,
                lowStockCount = 0,
                todayGrossProfit = 0.0,
                knownGrossProfit = 0.0,
                returnedQty = 0,
                damagedQty = 0,
                totalSupplierPurchase = 0.0,
                totalSupplierPaid = 0.0,
                totalSupplierDue = 0.0,
                imeiInStockCount = 0,
                imeiWithSalesmanCount = 0,
                imeiSoldCount = 0,
                imeiDamagedCount = 0,
                recentImeis = emptyList(),
                dueRetailers = emptyList(),
                overdueRetailers = emptyList(),
                stockItems = emptyList(),
                lowStockItems = emptyList(),
                salesmenCash = emptyList(),
                supplierDues = emptyList(),
                dealerRisks = emptyList(),
                updatedAtMillis = now
            )
        }

        val users = db.userDao().getAll()
        val products = db.productDao().getAll()
        val imeis = db.imeiUnitDao().getAll()
        val receipts = db.stockReceiptDao().getAll()
        val retailers = db.retailerDao().getAll()
        val assignments = db.retailerAssignmentDao().getAll()
        val sales = db.saleDao().getAll()
        val payments = db.retailerPaymentDao().getAll()
        val supplierPayments = db.supplierPaymentDao().getAll()
        val salesReturns = db.salesReturnDao().getAll()
        val purchaseReturns = db.purchaseReturnDao().getAll()
        val overdueDays = prefs.overdueDaysFlow.first()
        val deposits = db.depositDao().getAll()
        val movements = db.stockMovementDao().getAll()
        val blocks = db.dealerRiskDao().getBlocks()
        val assessments = db.dealerRiskDao().getAssessments()

        val userById = users.associateBy { it.id }
        val productById = products.associateBy { it.id }
        val retailerById = retailers.associateBy { it.id }
        val blockMap = blocks.associateBy { it.retailerId }
        val assessmentMap = assessments.associateBy { it.retailerId }
        val blockedSet = blocks.filter { it.blocked }.map { it.retailerId }.toSet()

        val scopedRetailers = if (user.isAdmin) retailers else retailers.filter { isSalesmanAssigned(it, user.id, assignments) }
        val scopedSales = if (user.isAdmin) sales else sales.filter { it.salesmanId == user.id }
        val scopedPayments = if (user.isAdmin) payments else payments.filter { it.salesmanId == user.id }
        val scopedDeposits = if (user.isAdmin) deposits else deposits.filter { it.salesmanId == user.id }
        val scopedMovements = if (user.isAdmin) movements else movements.filter { it.salesmanId == user.id }
        val scopedReturns = if (user.isAdmin) salesReturns else salesReturns.filter { it.salesmanId == user.id }

        val todayDhaka = LocalDate.now(Formatters.DHAKA_ZONE)
        val todaySalesList = scopedSales.filter {
            Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate() == todayDhaka
        }
        val todaySales = todaySalesList.sumOf { it.total }
        val todayCollected = todaySalesList.sumOf { it.paid } + scopedPayments.filter {
            Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate() == todayDhaka
        }.sumOf { it.amount }
        val monthSales = scopedSales.filter {
            val d = Instant.ofEpochMilli(it.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate()
            d.year == todayDhaka.year && d.month == todayDhaka.month
        }.sumOf { it.total }

        val salesTotal = scopedSales.sumOf { it.total }
        val salesPaid = scopedSales.sumOf { it.paid }
        val paymentSum = scopedPayments.sumOf { it.amount }
        val depositedSum = scopedDeposits.sumOf { it.amount }
        val creditReturnsSum = scopedReturns.filter { it.resolution != "replaced" }.sumOf { it.refundAmount }
        val heldQty = scopedMovements.sumOf { if (it.kind == "issue") it.qty else -it.qty }

        var knownGrossProfit = 0.0
        var todayGrossProfit = 0.0
        var returnedQty = 0
        var damagedQty = 0
        val saleCostByKey = mutableMapOf<Pair<String, String>, Double>()
        for (m in scopedMovements) {
            when (m.kind) {
                "sale" -> {
                    val c = m.unitCost
                    if (c != null) {
                        val profit = m.qty * (m.unitPrice - c)
                        knownGrossProfit += profit
                        if (m.saleId != null) saleCostByKey[m.saleId to m.productId] = c
                        if (Instant.ofEpochMilli(m.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate() == todayDhaka) {
                            todayGrossProfit += profit
                        }
                    }
                }
                "return" -> returnedQty += m.qty
                "damage" -> damagedQty += m.qty
            }
        }
        knownGrossProfit -= scopedSales.sumOf { it.discount }
        todayGrossProfit -= todaySalesList.sumOf { it.discount }
        for (ret in scopedReturns) {
            val isTodayRet = Instant.ofEpochMilli(ret.createdAt).atZone(Formatters.DHAKA_ZONE).toLocalDate() == todayDhaka
            when (ret.resolution) {
                "refund_stock" -> {
                    returnedQty += ret.qty
                    val knownCost = saleCostByKey[ret.saleId to ret.productId]
                    if (knownCost != null) {
                        val delta = ret.refundAmount - ret.qty * knownCost
                        knownGrossProfit -= delta
                        if (isTodayRet) todayGrossProfit -= delta
                    }
                }
                "damaged_rma" -> {
                    damagedQty += ret.qty
                    knownGrossProfit -= ret.refundAmount
                    if (isTodayRet) todayGrossProfit -= ret.refundAmount
                }
                else -> {
                    damagedQty += ret.qty
                }
            }
        }

        val inStockCounts = imeis.filter { it.status == "in_stock" }.groupingBy { it.productId }.eachCount()
        val stockList = products.map { p ->
            val q = if (p.isSmartphone) (inStockCounts[p.id] ?: 0) else p.stockQty
            val isLow = p.lowStockThreshold > 0 && q < p.lowStockThreshold
            com.example.widget.WidgetLowStockItem(
                id = p.id,
                name = p.name,
                model = p.model,
                qty = q,
                threshold = p.lowStockThreshold,
                isLow = isLow
            )
        }
        val lowStockList = stockList.filter { it.isLow }.sortedWith(compareBy({ it.qty }, { it.name }))
        val topStockList = stockList.sortedWith(compareBy({ it.qty }, { it.name }))
        val warehouseQty = stockList.sumOf { it.qty }

        val scopedImeis = if (user.isAdmin) imeis else imeis.filter { it.salesmanId == user.id || it.status == "in_stock" }
        val imeiInStockCount = scopedImeis.count { it.status == "in_stock" }
        val imeiWithSalesmanCount = scopedImeis.count { it.status == "with_salesman" }
        val imeiSoldCount = scopedImeis.count { it.status == "sold" }
        val imeiDamagedCount = scopedImeis.count { it.status == "damaged" }
        val recentImeis = scopedImeis
            .sortedByDescending { it.createdAt }
            .take(8)
            .map { u ->
                val holder = when (u.status) {
                    "with_salesman" -> u.salesmanId?.let { userById[it]?.fullName }
                    "sold" -> u.retailerId?.let { retailerById[it]?.name } ?: u.salesmanId?.let { userById[it]?.fullName }
                    else -> null
                }
                com.example.widget.WidgetImeiPreview(
                    imei = u.imei,
                    productName = productById[u.productId]?.name ?: "",
                    status = u.status,
                    holderName = holder
                )
            }

        val srDueDaysOverride = if (!user.isAdmin) {
            assignments.filter { it.salesmanId == user.id && it.active && it.paymentDueDays > 0 }
                .associate { it.retailerId to it.paymentDueDays }
        } else emptyMap()
        val overdue = computeOverdueRetailers(scopedRetailers, scopedSales, scopedPayments, scopedReturns, userById, now, overdueDays, srDueDaysOverride)
        val overdueById = overdue.associateBy { it.id }

        val salesByRetailer = scopedSales.groupBy { it.retailerId }
        val paymentsByRetailer = scopedPayments.groupBy { it.retailerId }
        val returnsByRetailer = scopedReturns.filter { it.resolution != "replaced" }.groupBy { it.retailerId }
        val dueRetailers = scopedRetailers.mapNotNull { r ->
            val rSales = salesByRetailer[r.id].orEmpty()
            val rPay = paymentsByRetailer[r.id].orEmpty()
            val rRet = returnsByRetailer[r.id].orEmpty()
            val due = (rSales.sumOf { it.total - it.paid } - rPay.sumOf { it.amount } - rRet.sumOf { it.refundAmount }).coerceAtLeast(0.0)
            if (due <= 0.01) null
            else {
                val od = overdueById[r.id]
                com.example.widget.WidgetRetailerDueItem(
                    id = r.id,
                    name = r.name,
                    phone = r.phone,
                    due = due,
                    overdueAmount = od?.overdueAmount ?: 0.0,
                    ageDays = od?.ageDays ?: 0,
                    blocked = r.id in blockedSet
                )
            }
        }.sortedByDescending { it.due }

        val overdueItems = overdue.map { o ->
            com.example.widget.WidgetRetailerDueItem(
                id = o.id,
                name = o.name,
                phone = o.phone,
                due = o.totalDue,
                overdueAmount = o.overdueAmount,
                ageDays = o.ageDays,
                blocked = o.id in blockedSet
            )
        }

        val candidateSalesmen = if (user.isAdmin) {
            users.filter { it.role == "salesman" }
        } else {
            users.filter { it.id == user.id }
        }
        val salesmenCash = candidateSalesmen.mapNotNull { s ->
            val sSales = sales.filter { it.salesmanId == s.id }
            val sPay = payments.filter { it.salesmanId == s.id }
            val sDep = deposits.filter { it.salesmanId == s.id }
            val sMov = movements.filter { it.salesmanId == s.id }
            val cash = sSales.sumOf { it.paid } + sPay.sumOf { it.amount } - sDep.sumOf { it.amount }
            val held = sMov.sumOf { if (it.kind == "issue") it.qty else -it.qty }
            if (!s.active && user.isAdmin && kotlin.math.abs(cash) <= 0.01 && held <= 0) {
                null
            } else {
                com.example.widget.WidgetSalesmanCashItem(
                    id = s.id,
                    fullName = s.fullName,
                    phone = s.phone,
                    salesTotal = sSales.sumOf { it.total },
                    deposited = sDep.sumOf { it.amount },
                    cashInHand = cash,
                    heldQty = held
                )
            }
        }.sortedByDescending { it.cashInHand }

        val supplierDues = if (user.isAdmin) {
            val namesByKey = linkedMapOf<String, String>()
            for (r in receipts) {
                val clean = r.supplier.trim()
                if (clean.isNotEmpty()) namesByKey.putIfAbsent(clean.lowercase(), clean)
            }
            for (p in supplierPayments) {
                val clean = p.supplier.trim()
                if (clean.isNotEmpty()) namesByKey.putIfAbsent(clean.lowercase(), clean)
            }
            for (ret in purchaseReturns) {
                val clean = ret.supplier.trim()
                if (clean.isNotEmpty()) namesByKey.putIfAbsent(clean.lowercase(), clean)
            }
            namesByKey.entries.map { (key, display) ->
                val rList = receipts.filter { it.supplier.trim().lowercase() == key }
                val pList = supplierPayments.filter { it.supplier.trim().lowercase() == key }
                val retList = purchaseReturns.filter { it.supplier.trim().lowercase() == key }
                val purchaseTotal = rList.filter { it.unitCost != null }.sumOf { it.quantityReceived * (it.unitCost ?: 0.0) }
                val paidTotal = pList.sumOf { it.amount }
                val returnedTotal = retList.sumOf { it.creditAmount }
                com.example.widget.WidgetSupplierDueItem(
                    supplier = display,
                    purchaseTotal = purchaseTotal,
                    paidTotal = paidTotal,
                    due = (purchaseTotal - paidTotal - returnedTotal).coerceAtLeast(0.0),
                    receiptCount = rList.size
                )
            }.sortedWith(compareByDescending<com.example.widget.WidgetSupplierDueItem> { it.due }.thenBy { it.supplier.lowercase() })
        } else {
            emptyList()
        }
        val totalSupplierPurchase = supplierDues.sumOf { it.purchaseTotal }
        val totalSupplierPaid = supplierDues.sumOf { it.paidTotal }
        val totalSupplierDue = supplierDues.sumOf { it.due }

        val dealerFacts = buildDealerFacts(scopedRetailers, userById, scopedSales, scopedPayments, scopedReturns, scopedMovements, blockMap, now, overdueDays, srDueDaysOverride)
        val dealerRisks = dealerFacts.map { f ->
            val a = assessmentMap[f.id]
            com.example.widget.WidgetDealerRiskItem(
                retailerId = f.id,
                name = f.name,
                phone = f.phone,
                salesmanName = f.salesmanName,
                totalDue = f.totalDue,
                overdueAmount = f.overdueAmount,
                ageDays = f.ageDays,
                blocked = f.blocked,
                riskScore = a?.score,
                reasonBn = a?.reasonBn,
                reasonEn = a?.reasonEn
            )
        }.filter { it.blocked || it.totalDue > 0.01 || (it.riskScore ?: 0) >= 40 }
            .sortedWith(
                compareByDescending<com.example.widget.WidgetDealerRiskItem> { it.blocked }
                    .thenByDescending { it.riskScore ?: -1 }
                    .thenByDescending { it.overdueAmount }
                    .thenByDescending { it.totalDue }
                    .thenBy { it.name }
            )

        return com.example.widget.WidgetSnapshot(
            signedIn = true,
            userName = user.fullName,
            isAdmin = user.isAdmin,
            canSell = user.isAdmin || user.permissions.sales,
            canCollectPayment = user.isAdmin || user.permissions.collectPayment,
            canReturn = user.isAdmin || user.permissions.returns,
            lang = lang,
            businessName = biz.name,
            todaySales = todaySales,
            monthSales = monthSales,
            todayCollected = todayCollected,
            totalCollected = salesPaid + paymentSum,
            cashInHand = salesPaid + paymentSum - depositedSum,
            totalRetailerDue = (salesTotal - salesPaid - paymentSum - creditReturnsSum).coerceAtLeast(0.0),
            overdueTotal = overdue.sumOf { it.overdueAmount },
            overdueCount = overdueItems.size,
            warehouseQty = warehouseQty,
            heldQty = heldQty,
            lowStockCount = lowStockList.size,
            todayGrossProfit = todayGrossProfit,
            knownGrossProfit = knownGrossProfit,
            returnedQty = returnedQty,
            damagedQty = damagedQty,
            totalSupplierPurchase = totalSupplierPurchase,
            totalSupplierPaid = totalSupplierPaid,
            totalSupplierDue = totalSupplierDue,
            imeiInStockCount = imeiInStockCount,
            imeiWithSalesmanCount = imeiWithSalesmanCount,
            imeiSoldCount = imeiSoldCount,
            imeiDamagedCount = imeiDamagedCount,
            recentImeis = recentImeis,
            dueRetailers = dueRetailers,
            overdueRetailers = overdueItems,
            stockItems = topStockList,
            lowStockItems = lowStockList,
            salesmenCash = salesmenCash,
            supplierDues = supplierDues,
            dealerRisks = dealerRisks,
            updatedAtMillis = now
        )
    }

    suspend fun importVouchersBatch(
        actorId: String,
        lines: List<com.example.domain.BulkVoucherImportLine>
    ): com.example.domain.BulkVoucherImportSummary {
        val actor = requireActiveUser(actorId)
        val actorIsManager = isManager(actor)
        val validLines = lines.filter { it.isValid }
        if (validLines.isEmpty()) {
            throw IllegalArgumentException("No valid voucher rows to import")
        }

        var createdSales = 0
        var createdReceipts = 0
        var createdExpenses = 0
        var totalAmount = 0.0

        db.withTransaction {
            val now = System.currentTimeMillis()
            val retailersByName = db.retailerDao().getAll().associateBy { it.name.trim().lowercase() }
            val defaultSalesmanId = actor.id

            validLines.forEachIndexed { idx, line ->
                val vDateMillis = Formatters.parseLocalDateStartMillis(line.date ?: "") ?: (now + idx)
                val typeLower = line.voucherType.trim().lowercase()
                val partyClean = line.partyName.trim()

                when {
                    typeLower.contains("sale") || typeLower.contains("invoice") || typeLower.contains("বিক্রয়") -> {
                        val matchedRetailer = retailersByName[partyClean.lowercase()]
                        val retailerId = matchedRetailer?.id ?: run {
                            val newId = UUID.randomUUID().toString()
                            db.retailerDao().insert(
                                RetailerEntity(
                                    id = newId,
                                    name = partyClean,
                                    phone = null,
                                    address = null,
                                    salesmanId = defaultSalesmanId,
                                    createdAt = now + idx
                                )
                            )
                            newId
                        }
                        db.saleDao().insert(
                            SaleEntity(
                                id = UUID.randomUUID().toString(),
                                salesmanId = matchedRetailer?.salesmanId ?: defaultSalesmanId,
                                retailerId = retailerId,
                                subtotal = line.amount,
                                total = line.amount,
                                paid = line.paidAmount,
                                createdAt = vDateMillis
                            )
                        )
                        if (line.paidAmount > 0.0) {
                            db.retailerPaymentDao().insert(
                                RetailerPaymentEntity(
                                    id = UUID.randomUUID().toString(),
                                    retailerId = retailerId,
                                    salesmanId = matchedRetailer?.salesmanId ?: defaultSalesmanId,
                                    amount = line.paidAmount,
                                    note = "Advance / Paid on sale ${line.referenceNo ?: ""}",
                                    createdAt = vDateMillis + 1L
                                )
                            )
                        }
                        createdSales++
                        totalAmount += line.amount
                    }
                    typeLower.contains("receipt") || typeLower.contains("collection") || typeLower.contains("জমা") -> {
                        val matchedRetailer = retailersByName[partyClean.lowercase()]
                        val retailerId = matchedRetailer?.id ?: run {
                            val newId = UUID.randomUUID().toString()
                            db.retailerDao().insert(
                                RetailerEntity(
                                    id = newId,
                                    name = partyClean,
                                    phone = null,
                                    address = null,
                                    salesmanId = defaultSalesmanId,
                                    createdAt = now + idx
                                )
                            )
                            newId
                        }
                        db.retailerPaymentDao().insert(
                            RetailerPaymentEntity(
                                id = UUID.randomUUID().toString(),
                                retailerId = retailerId,
                                salesmanId = matchedRetailer?.salesmanId ?: defaultSalesmanId,
                                amount = line.amount,
                                note = line.notes ?: "Collection (${line.referenceNo ?: "Excel"})",
                                createdAt = vDateMillis + idx
                            )
                        )
                        createdReceipts++
                        totalAmount += line.amount
                    }
                    typeLower.contains("expense") || typeLower.contains("cost") || typeLower.contains("খরচ") -> {
                        db.expenseDao().insert(
                            ExpenseEntity(
                                id = UUID.randomUUID().toString(),
                                category = line.notes ?: "General Expense",
                                title = partyClean,
                                amount = line.amount,
                                salesmanId = null,
                                spentOn = line.date ?: Formatters.todayIsoDhaka(),
                                note = line.notes,
                                createdBy = actor.id,
                                createdAt = vDateMillis + idx
                            )
                        )
                        createdExpenses++
                        totalAmount += line.amount
                    }
                    typeLower.contains("payment") || typeLower.contains("supplier") -> {
                        db.supplierPaymentDao().insert(
                            SupplierPaymentEntity(
                                id = UUID.randomUUID().toString(),
                                supplier = partyClean,
                                amount = line.amount,
                                note = line.notes ?: "Supplier payment (${line.referenceNo ?: "Excel"})",
                                receivedBy = actor.id,
                                createdAt = vDateMillis + idx
                            )
                        )
                        createdExpenses++
                        totalAmount += line.amount
                    }
                    else -> {
                        val matchedRetailer = retailersByName[partyClean.lowercase()]
                        if (matchedRetailer != null) {
                            db.retailerPaymentDao().insert(
                                RetailerPaymentEntity(
                                    id = UUID.randomUUID().toString(),
                                    retailerId = matchedRetailer.id,
                                    salesmanId = matchedRetailer.salesmanId,
                                    amount = line.amount,
                                    note = line.notes ?: "Voucher (${line.referenceNo ?: "Excel"})",
                                    createdAt = vDateMillis + idx
                                )
                            )
                            createdReceipts++
                        } else {
                            db.expenseDao().insert(
                                ExpenseEntity(
                                    id = UUID.randomUUID().toString(),
                                    category = line.notes ?: "Voucher Expense",
                                    title = partyClean,
                                    amount = line.amount,
                                    salesmanId = null,
                                    spentOn = line.date ?: Formatters.todayIsoDhaka(),
                                    note = line.notes,
                                    createdBy = actor.id,
                                    createdAt = vDateMillis + idx
                                )
                            )
                            createdExpenses++
                        }
                        totalAmount += line.amount
                    }
                }
            }

            db.auditAndExportDao().insertAudit(
                BusinessAuditEntity(
                    id = UUID.randomUUID().toString(),
                    actor = actor.id,
                    action = "voucher_excel_bulk_import",
                    entity = "vouchers",
                    entityId = UUID.randomUUID().toString(),
                    reason = "Imported $createdSales sales, $createdReceipts receipts, $createdExpenses expenses (total $totalAmount)",
                    beforeData = null,
                    afterData = JSONObject()
                        .put("sales", createdSales)
                        .put("receipts", createdReceipts)
                        .put("expenses", createdExpenses)
                        .put("total_amount", totalAmount)
                        .toString(),
                    createdAt = now
                )
            )
        }

        syncEngine.scheduleDebouncedPush()
        return com.example.domain.BulkVoucherImportSummary(
            createdSales = createdSales,
            createdReceipts = createdReceipts,
            createdExpenses = createdExpenses,
            totalAmount = totalAmount
        )
    }

    private fun parseTimestamp(raw: Any?): Long {
        return when (raw) {
            is Number -> raw.toLong()
            is String -> runCatching { Instant.parse(raw).toEpochMilli() }.getOrElse { System.currentTimeMillis() }
            else -> System.currentTimeMillis()
        }
    }
}
