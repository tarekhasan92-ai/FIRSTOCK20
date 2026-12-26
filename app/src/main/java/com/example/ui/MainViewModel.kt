package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BusinessAuditEntity
import com.example.data.local.DepositEntity
import com.example.data.local.ExpenseEntity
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
import com.example.data.remote.RemoteHealthResult
import com.example.data.repository.FirozaRepository
import com.example.domain.ActionPermissions
import com.example.domain.BackupPreviewInfo
import com.example.domain.BackupSummary
import com.example.domain.BatchPurchaseLine
import com.example.domain.BulkProductImportLine
import com.example.domain.BulkRetailerImportLine
import com.example.domain.BusinessInfo
import com.example.domain.CartLine
import com.example.domain.CloudSyncStatus
import com.example.domain.CurrentUser
import com.example.domain.DashboardInsights
import com.example.domain.DealerRiskRow
import com.example.domain.GroupedDueSummaryRow
import com.example.domain.ImeiCheckResult
import com.example.domain.ImeiLifecycleReport
import com.example.domain.LastBackupMeta
import com.example.domain.ProductStockRow
import com.example.domain.ReceiptItemLine
import com.example.domain.RecordUpdateValues
import com.example.domain.ResetMode
import com.example.domain.RestoreOptions
import com.example.domain.RetailerAssignmentInput
import com.example.domain.RetailerBalanceRow
import com.example.domain.RetailerLedgerEntry
import com.example.domain.SafetySnapshotMeta
import com.example.domain.SaleHistoryRow
import com.example.domain.SalesReturnHistoryRow
import com.example.domain.SalesmanDashboardRow
import com.example.domain.SalesmanSummaryData
import com.example.domain.SecuritySettings
import com.example.domain.SrBrandSalesAnalyticsRow
import com.example.domain.SrDailyTaskSummary
import com.example.domain.SupplierBalanceRow
import com.example.domain.SupplierLedgerEntry
import com.example.i18n.AppLang
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repo: FirozaRepository,
    private val onWidgetsInvalidated: () -> Unit = {}
) : ViewModel() {

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _lastBackupSummary = MutableStateFlow<BackupSummary?>(null)
    val lastBackupSummary: StateFlow<BackupSummary?> = _lastBackupSummary.asStateFlow()

    val lastBackupMeta: StateFlow<LastBackupMeta?> = repo.lastBackupMetaFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    val safetySnapshotMeta: StateFlow<SafetySnapshotMeta?> = repo.safetySnapshotMetaFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    val lang: StateFlow<AppLang> = repo.langFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), AppLang.BN
    )

    val businessInfo: StateFlow<BusinessInfo> = repo.businessInfoFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), BusinessInfo.DEFAULT
    )

    val currentUser: StateFlow<CurrentUser?> = repo.currentUserFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), null
    )

    val allUsers: StateFlow<List<UserEntity>> = repo.allUsersFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allProducts: StateFlow<List<ProductEntity>> = repo.allProductsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val productStockRows: StateFlow<List<ProductStockRow>> = repo.observeProductStockRows().stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allImeis: StateFlow<List<ImeiUnitEntity>> = repo.allImeisFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allRetailers: StateFlow<List<RetailerEntity>> = repo.allRetailersFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allSales: StateFlow<List<SaleEntity>> = repo.allSalesFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allMovements: StateFlow<List<StockMovementEntity>> = repo.allMovementsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allRetailerPayments: StateFlow<List<RetailerPaymentEntity>> = repo.allRetailerPaymentsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allSupplierPayments: StateFlow<List<SupplierPaymentEntity>> = repo.allSupplierPaymentsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allStockReceipts: StateFlow<List<StockReceiptEntity>> = repo.allStockReceiptsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allDeposits: StateFlow<List<DepositEntity>> = repo.allDepositsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allExpenses: StateFlow<List<ExpenseEntity>> = repo.allExpensesFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allSalesReturns: StateFlow<List<SalesReturnEntity>> = repo.allSalesReturnsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allPurchaseReturns: StateFlow<List<PurchaseReturnEntity>> = repo.allPurchaseReturnsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allRetailerAssignments: StateFlow<List<RetailerSalesmanAssignmentEntity>> = repo.allRetailerAssignmentsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allRetailerApprovals: StateFlow<List<RetailerApprovalRequestEntity>> = repo.allRetailerApprovalsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val auditLogs: StateFlow<List<BusinessAuditEntity>> = repo.auditFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val accessHistory: StateFlow<List<BusinessAuditEntity>> = repo.accessHistoryFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val overdueDaysThreshold: StateFlow<Int> = repo.overdueDaysFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), 30
    )

    val alertsEnabled: StateFlow<Boolean> = repo.alertsEnabledFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), false
    )

    val securitySettings: StateFlow<SecuritySettings> = repo.securitySettingsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), SecuritySettings()
    )

    val cloudSyncStatus: StateFlow<CloudSyncStatus> = repo.cloudSyncStatusFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), repo.cloudSyncStatusFlow.value
    )

    private val _pinUnlocked = MutableStateFlow(true)
    val pinUnlocked: StateFlow<Boolean> = _pinUnlocked.asStateFlow()

    init {
        viewModelScope.launch {
            val sec = repo.securitySettingsFlow.first()
            if (sec.hasPin && sec.lockOnLaunch) {
                _pinUnlocked.value = false
            }
        }
    }

    val dashboardInsights: StateFlow<DashboardInsights?> = currentUser.flatMapLatest { user ->
        if (user == null || !user.active) flowOf(null)
        else repo.observeDashboardInsights(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val srDailyTasks: StateFlow<SrDailyTaskSummary?> = currentUser.flatMapLatest { user ->
        if (user == null || !user.active || user.isAdmin) flowOf(null)
        else repo.observeSrDailyTaskSummary(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val saleHistoryRows: StateFlow<List<SaleHistoryRow>> = currentUser.flatMapLatest { user ->
        if (user == null || !user.active) flowOf(emptyList())
        else repo.observeSaleHistoryRows(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val salesmanDashboardRows: StateFlow<List<SalesmanDashboardRow>> = repo.observeSalesmanDashboardRows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val srBrandSalesAnalytics: StateFlow<List<SrBrandSalesAnalyticsRow>> = repo.observeSrBrandSalesAnalytics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val retailerBalances: StateFlow<List<RetailerBalanceRow>> = currentUser.flatMapLatest { user ->
        if (user == null || !user.active) flowOf(emptyList())
        else repo.observeRetailerBalances(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dealerRisks: StateFlow<List<DealerRiskRow>> = repo.observeDealerRisks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val salesReturnHistory: StateFlow<List<SalesReturnHistoryRow>> = currentUser.flatMapLatest { user ->
        if (user == null || !user.active) flowOf(emptyList())
        else repo.observeSalesReturnHistoryRows(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val brandDueSummaries: StateFlow<List<GroupedDueSummaryRow>> = currentUser.flatMapLatest { user ->
        if (user == null || !user.active) flowOf(emptyList())
        else repo.observeBrandDueSummaries(user)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeSalesmanSummary(salesmanId: String): Flow<SalesmanSummaryData> =
        repo.observeSalesmanSummary(salesmanId)

    fun observeRetailerLedger(
        retailerId: String,
        fromDate: String,
        toDate: String,
        salesmanFilterId: String? = null
    ): Flow<List<RetailerLedgerEntry>> {
        val user = currentUser.value
        return if (user != null) {
            repo.observeRetailerLedgerForUser(user, retailerId, fromDate, toDate, salesmanFilterId)
        } else {
            repo.observeRetailerLedger(retailerId, fromDate, toDate, salesmanFilterId)
        }
    }

    fun observeSupplierBalances(fromDate: String, toDate: String): Flow<List<SupplierBalanceRow>> =
        repo.observeSupplierBalances(fromDate, toDate)

    fun observeSupplierLedger(supplier: String, fromDate: String, toDate: String): Flow<List<SupplierLedgerEntry>> =
        repo.observeSupplierLedger(supplier, fromDate, toDate)

    suspend fun checkImei(imei: String, mode: String, salesmanId: String): ImeiCheckResult =
        repo.checkImei(imei, mode, salesmanId)

    suspend fun getProductReceipts(productId: String): List<StockReceiptEntity> =
        repo.getProductReceipts(productId)

    suspend fun getSaleReceiptItems(saleId: String): List<ReceiptItemLine> =
        repo.getSaleReceiptItems(saleId)

    fun setLang(newLang: AppLang) {
        viewModelScope.launch {
            repo.setLang(newLang)
            onWidgetsInvalidated()
        }
    }

    fun saveBusinessInfo(info: BusinessInfo, onSuccess: () -> Unit = {}) {
        runAction("Saved", onSuccess) {
            repo.saveBusinessInfo(info)
        }
    }

    fun signIn(email: String, password: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                repo.signIn(email, password)
                onWidgetsInvalidated()
            } catch (e: Exception) {
                onError(e.message ?: "Sign in failed")
            } finally {
                _busy.value = false
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repo.signOut()
            onWidgetsInvalidated()
        }
    }

    suspend fun lookupImeiLifecycle(imei: String): ImeiLifecycleReport? =
        repo.lookupImeiLifecycle(imei)

    fun setOverdueDaysThreshold(days: Int, successMsg: String) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg) {
            repo.setOverdueDaysThreshold(actorId, days)
        }
    }

    fun setAlertsEnabled(enabled: Boolean, successMsg: String = "") {
        runAction(successMsg) {
            repo.setAlertsEnabled(enabled)
        }
    }

    fun setOwnerPin(pin: String, lockOnLaunch: Boolean, successMsg: String, onDone: () -> Unit = {}) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.setOwnerPin(actorId, pin, lockOnLaunch)
            _pinUnlocked.value = true
        }
    }

    fun setPinLockOnLaunch(lockOnLaunch: Boolean, successMsg: String) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg) {
            repo.setPinLockOnLaunch(actorId, lockOnLaunch)
        }
    }

    fun clearOwnerPin(successMsg: String, onDone: () -> Unit = {}) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.clearOwnerPin(actorId)
            _pinUnlocked.value = true
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val ok = repo.verifyOwnerPin(pin)
        if (ok) {
            _pinUnlocked.value = true
        }
        return ok
    }

    fun lockAppNow() {
        if (securitySettings.value.hasPin) {
            _pinUnlocked.value = false
        }
    }

    fun updatePassword(newPassword: String, successMsg: String, onDone: () -> Unit = {}) {
        val uid = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.updatePassword(uid, newPassword)
        }
    }

    fun resetUserPassword(
        targetUserId: String,
        newPassword: String,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.resetUserPassword(actorId, targetUserId, newPassword, reason)
        }
    }

    fun createSalesman(
        fullName: String,
        phone: String?,
        email: String,
        password: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.createSalesman(actorId, fullName, phone, email, password)
        }
    }

    fun createUser(
        fullName: String,
        phone: String?,
        email: String,
        password: String,
        role: String,
        permissions: ActionPermissions,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.createUser(actorId, fullName, phone, email, password, role, permissions)
        }
    }

    fun addProduct(
        name: String,
        model: String?,
        sellingPrice: Double,
        isSmartphone: Boolean,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.addProduct(actorId, name, model, sellingPrice, isSmartphone)
        }
    }

    fun addProductsBatch(
        drafts: List<com.example.domain.NewProductDraft>,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.addProductsBatch(actorId, drafts)
        }
    }

    fun importProductsFromExcel(
        lines: List<BulkProductImportLine>,
        defaultSupplier: String,
        defaultPurchaseRef: String,
        defaultReceivedOn: String,
        onSuccess: (com.example.domain.BulkProductImportSummary) -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val summary = repo.importProductsWithStockBatch(
                    actorId = actorId,
                    lines = lines,
                    defaultSupplier = defaultSupplier,
                    defaultPurchaseRef = defaultPurchaseRef,
                    defaultReceivedOn = defaultReceivedOn
                )
                onWidgetsInvalidated()
                onSuccess(summary)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Import failed", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun updateLowStockThreshold(productId: String, threshold: Int, successMsg: String) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg) {
            repo.updateLowStockThreshold(actorId, productId, threshold)
        }
    }

    fun receiveStock(
        productId: String,
        imeis: List<String>,
        quantity: Int,
        supplier: String,
        purchaseReference: String,
        batchReference: String?,
        unitCost: Double,
        receivedOn: String,
        note: String?,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.receiveStock(
                actorId, productId, imeis, quantity, supplier, purchaseReference,
                batchReference, unitCost, receivedOn, note
            )
        }
    }

    fun receiveStockBatch(
        lines: List<BatchPurchaseLine>,
        supplier: String,
        purchaseReference: String,
        batchReference: String?,
        receivedOn: String,
        note: String?,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.receiveStockBatch(actorId, lines, supplier, purchaseReference, batchReference, receivedOn, note)
        }
    }

    fun issueStock(salesmanId: String, cart: List<CartLine>, successMsg: String, onDone: () -> Unit = {}) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.issueStock(actorId, salesmanId, cart)
        }
    }

    fun recordSale(
        retailerId: String,
        cart: List<CartLine>,
        paid: Double,
        successMsg: String,
        salesmanId: String? = null,
        discount: Double = 0.0,
        deliveryCharge: Double = 0.0,
        onSaleCreated: (String) -> Unit
    ) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val saleId = repo.recordSale(
                    actorId, retailerId, cart, paid, salesmanId, discount, deliveryCharge
                )
                onWidgetsInvalidated()
                _events.emit(UiEvent.ShowMessage(successMsg, false))
                onSaleCreated(saleId)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Error", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun recordSalesReturn(
        saleId: String,
        productId: String,
        imei: String?,
        qty: Int,
        refundAmount: Double,
        resolution: String,
        replacementImei: String?,
        note: String?,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.recordSalesReturn(actorId, saleId, productId, imei, qty, refundAmount, resolution, replacementImei, note)
        }
    }

    fun recordPurchaseReturn(
        supplier: String,
        productId: String,
        receiptId: String?,
        imei: String?,
        qty: Int,
        creditAmount: Double,
        note: String?,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.recordPurchaseReturn(actorId, supplier, productId, receiptId, imei, qty, creditAmount, note)
        }
    }

    fun addExpense(
        category: String,
        title: String,
        amount: Double,
        salesmanId: String?,
        spentOn: String,
        note: String?,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.addExpense(actorId, category, title, amount, salesmanId, spentOn, note)
        }
    }

    fun returnStock(
        salesmanId: String,
        cart: List<CartLine>,
        damaged: Boolean,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.returnStock(actorId, salesmanId, cart, damaged)
        }
    }

    fun addRetailer(
        name: String,
        phone: String?,
        address: String?,
        salesmanId: String,
        creditLimit: Double = 0.0,
        successMsg: String,
        defaultDiscountPercent: Double = 0.0,
        paymentDueDays: Int = 30,
        extraAssignments: List<RetailerAssignmentInput> = emptyList(),
        openingBalance: Double = 0.0,
        openingDate: String? = null,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.addRetailer(
                actorId = actorId,
                name = name,
                phone = phone,
                address = address,
                salesmanId = salesmanId,
                creditLimit = creditLimit,
                defaultDiscountPercent = defaultDiscountPercent,
                paymentDueDays = paymentDueDays,
                extraAssignments = extraAssignments,
                openingBalance = openingBalance,
                openingDate = openingDate
            )
        }
    }

    fun importRetailersFromExcel(
        lines: List<BulkRetailerImportLine>,
        defaultOpeningDate: String?,
        onSuccess: (com.example.domain.BulkRetailerImportSummary) -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val summary = repo.importRetailersBatch(
                    actorId = actorId,
                    lines = lines,
                    defaultOpeningDate = defaultOpeningDate
                )
                onWidgetsInvalidated()
                onSuccess(summary)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Import failed", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun importVouchersFromExcel(
        lines: List<com.example.domain.BulkVoucherImportLine>,
        onSuccess: (com.example.domain.BulkVoucherImportSummary) -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val summary = repo.importVouchersBatch(
                    actorId = actorId,
                    lines = lines
                )
                onWidgetsInvalidated()
                _events.emit(UiEvent.ShowMessage("Successfully imported ${summary.createdSales} sales, ${summary.createdReceipts} receipts, ${summary.createdExpenses} expenses", false))
                onSuccess(summary)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Voucher import failed", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun setRetailerAssignments(
        retailerId: String,
        primarySalesmanId: String,
        assignments: List<RetailerAssignmentInput>,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.setRetailerAssignments(actorId, retailerId, primarySalesmanId, assignments, reason)
        }
    }

    fun bulkReassignRetailers(
        retailerIds: List<String>,
        targetSalesmanId: String,
        reason: String,
        successMsg: String,
        reassignOpeningBalances: Boolean = true,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.bulkReassignRetailersToSalesman(actorId, retailerIds, targetSalesmanId, reason, reassignOpeningBalances)
        }
    }

    fun bulkUpdateRetailerContacts(
        updates: List<Triple<String, String?, String?>>,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.bulkUpdateRetailerContacts(actorId, updates)
        }
    }

    fun convertProductToImei(
        productId: String,
        imeis: List<String>,
        warrantyMonths: Int,
        note: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.convertProductToImeiTracked(actorId, productId, imeis, warrantyMonths, note)
        }
    }

    fun submitRetailerTermsChange(
        retailerId: String,
        proposedCreditLimit: Double,
        proposedDiscountPercent: Double,
        proposedPaymentDueDays: Int,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.submitRetailerTermsChangeRequest(
                actorId = actorId,
                retailerId = retailerId,
                proposedCreditLimit = proposedCreditLimit,
                proposedDiscountPercent = proposedDiscountPercent,
                proposedPaymentDueDays = proposedPaymentDueDays,
                reason = reason
            )
        }
    }

    fun reviewRetailerTermsChange(
        requestId: String,
        approve: Boolean,
        reviewNote: String?,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.reviewRetailerTermsChangeRequest(actorId, requestId, approve, reviewNote)
        }
    }

    fun collectRetailerPayment(
        retailerId: String,
        amount: Double,
        note: String?,
        successMsg: String,
        onPaid: (RetailerPaymentEntity) -> Unit = {},
        salesmanId: String? = null
    ) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val payment = repo.collectRetailerPayment(actorId, retailerId, amount, note, salesmanId)
                onWidgetsInvalidated()
                _events.emit(UiEvent.ShowMessage(successMsg, false))
                onPaid(payment)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Error", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun recordDeposit(
        salesmanId: String,
        amount: Double,
        note: String?,
        successMsg: String,
        onDeposited: (DepositEntity) -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val dep = repo.recordDeposit(actorId, salesmanId, amount, note)
                onWidgetsInvalidated()
                _events.emit(UiEvent.ShowMessage(successMsg, false))
                onDeposited(dep)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Error", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun recordSupplierPayment(
        supplier: String,
        amount: Double,
        note: String?,
        successMsg: String,
        onPaid: (SupplierPaymentEntity) -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val pay = repo.recordSupplierPayment(actorId, supplier, amount, note)
                onWidgetsInvalidated()
                _events.emit(UiEvent.ShowMessage(successMsg, false))
                onPaid(pay)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Error", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun assessDealerRisk(successMsg: String) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg) {
            repo.assessDealerRisk(actorId)
        }
    }

    fun setDealerBlock(retailerId: String, blocked: Boolean, successMsg: String) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg) {
            repo.setDealerBlock(actorId, retailerId, blocked, confirmed = true)
        }
    }

    fun manageUserAccess(
        targetUserId: String,
        role: String,
        active: Boolean,
        permissions: ActionPermissions,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.manageUserAccess(actorId, targetUserId, role, active, permissions, reason, confirmed = true)
        }
    }

    fun manageBusinessRecord(
        table: String,
        id: String,
        action: String,
        values: RecordUpdateValues?,
        reason: String,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.manageBusinessRecord(actorId, table, id, action, values, reason)
        }
    }

    fun inspectBackupJson(jsonText: String): BackupPreviewInfo = repo.inspectBackupJson(jsonText)

    fun createBackupSnapshot(onReady: (BackupSummary) -> Unit) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val summary = repo.exportBusinessData(actorId)
                _lastBackupSummary.value = summary
                onReady(summary)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Backup failed", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun exportSafetySnapshot(onReady: (BackupSummary) -> Unit) {
        val actorId = currentUser.value?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                val summary = repo.exportSafetySnapshotJson(actorId)
                onReady(summary)
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Safety export failed", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun restoreBackup(
        confirmation: String,
        backupJson: String,
        options: RestoreOptions = RestoreOptions(),
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        val safetyId = _lastBackupSummary.value?.backupId ?: ""
        runAction(successMsg, onDone) {
            repo.restoreBusinessData(actorId, confirmation, backupJson, safetyId, options)
        }
    }

    fun resetAllData(
        confirmation: String,
        mode: ResetMode = ResetMode.BUSINESS_ONLY,
        successMsg: String,
        onDone: () -> Unit = {}
    ) {
        val actorId = currentUser.value?.id ?: return
        val safetyId = _lastBackupSummary.value?.backupId ?: ""
        runAction(successMsg, onDone) {
            repo.resetBusinessData(actorId, confirmation, safetyId, mode)
        }
    }

    fun rollbackToSafetySnapshot(successMsg: String, onDone: () -> Unit = {}) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.rollbackToLastSafetySnapshot(actorId)
        }
    }

    fun syncCloudNow(successMsg: String = "", onDone: () -> Unit = {}) {
        runAction(successMsg, onDone) {
            repo.syncWithCloudNow().getOrThrow()
        }
    }

    fun pushCloudAll(successMsg: String = "", onDone: () -> Unit = {}) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.pushAllLocalToCloud(actorId).getOrThrow()
        }
    }

    fun pullCloudAll(successMsg: String = "", onDone: () -> Unit = {}) {
        val actorId = currentUser.value?.id ?: return
        runAction(successMsg, onDone) {
            repo.pullAllCloudToLocal(actorId).getOrThrow()
        }
    }

    fun setCloudAutoSync(enabled: Boolean, successMsg: String = "") {
        runAction(successMsg) {
            repo.setCloudAutoSyncEnabled(enabled)
        }
    }

    fun checkCloudTables(onResult: (RemoteHealthResult) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                onResult(repo.checkCloudTablesHealth())
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Cloud check failed", true))
            } finally {
                _busy.value = false
            }
        }
    }

    fun getSupabaseMigrationSql(): String = repo.getSupabaseMigrationSql()

    fun showMessage(message: String, isError: Boolean = false) {
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage(message, isError))
        }
    }

    private fun runAction(
        successMsg: String,
        onDone: () -> Unit = {},
        block: suspend () -> Unit
    ) {
        viewModelScope.launch {
            _busy.value = true
            try {
                block()
                onWidgetsInvalidated()
                if (successMsg.isNotBlank()) {
                    _events.emit(UiEvent.ShowMessage(successMsg, false))
                }
                onDone()
            } catch (e: Exception) {
                _events.emit(UiEvent.ShowMessage(e.message ?: "Operation failed", true))
            } finally {
                _busy.value = false
            }
        }
    }

    class Factory(
        private val repo: FirozaRepository,
        private val onWidgetsInvalidated: () -> Unit = {}
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repo, onWidgetsInvalidated) as T
        }
    }
}
