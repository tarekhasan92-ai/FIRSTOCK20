package com.example.domain

import com.example.data.local.UserEntity

data class BusinessInfo(
    val name: String,
    val address: String,
    val phone: String
) {
    companion object {
        val DEFAULT = BusinessInfo(
            name = "FIROZA ENTERPRISE",
            address = "KONABARI, GAZIPUR",
            phone = "01817122232"
        )
    }
}

data class ActionPermissions(
    val sales: Boolean = true,
    val returns: Boolean = true,
    val retailerManage: Boolean = true,
    val collectPayment: Boolean = true
)

data class CurrentUser(
    val id: String,
    val email: String,
    val fullName: String,
    val phone: String?,
    val role: String,
    val active: Boolean,
    val isAdmin: Boolean,
    val permissions: ActionPermissions,
    val isSuperOrOwner: Boolean = false,
    val canApproveRetailerTerms: Boolean = false
) {
    companion object {
        val SUPER_OR_OWNER_ROLES = setOf("admin", "super_admin")
        val APPROVER_ROLES = setOf("admin", "super_admin", "dealer_admin", "dealer_manager")
        val ALL_ROLES = listOf("admin", "super_admin", "dealer_admin", "dealer_manager", "salesman")

        fun isSuperOrOwnerRole(role: String): Boolean = role in SUPER_OR_OWNER_ROLES
        fun isApproverRole(role: String): Boolean = role in APPROVER_ROLES

        fun fromEntity(user: UserEntity): CurrentUser {
            val isSuperOrOwner = user.active && isSuperOrOwnerRole(user.role)
            val canApprove = user.active && isApproverRole(user.role)
            val isAdmin = canApprove
            val perms = if (!user.active) {
                ActionPermissions(false, false, false, false)
            } else if (isAdmin) {
                ActionPermissions(true, true, true, true)
            } else {
                ActionPermissions(
                    sales = user.permSales,
                    returns = user.permReturns,
                    retailerManage = user.permRetailerManage,
                    collectPayment = user.permCollectPayment
                )
            }
            return CurrentUser(
                id = user.id,
                email = user.email,
                fullName = user.fullName,
                phone = user.phone,
                role = user.role,
                active = user.active,
                isAdmin = isAdmin,
                permissions = perms,
                isSuperOrOwner = isSuperOrOwner,
                canApproveRetailerTerms = canApprove
            )
        }
    }
}

data class OverdueRetailer(
    val id: String,
    val name: String,
    val phone: String?,
    val address: String?,
    val salesmanName: String?,
    val totalDue: Double,
    val overdueAmount: Double,
    val ageDays: Int
)

data class LowStockProduct(
    val id: String,
    val name: String,
    val model: String?,
    val qty: Int,
    val lowStockThreshold: Int
) {
    fun isLow(): Boolean = lowStockThreshold > 0 && qty < lowStockThreshold
}

data class DashboardInsights(
    val overdue: List<OverdueRetailer>,
    val overdueTotal: Double,
    val overdueDaysThreshold: Int = 30,
    val lowStock: List<LowStockProduct>,
    val warehouseQty: Int?,
    val warehouseValue: Double?,
    val warehouseUnknownCostQty: Int?,
    val todaySales: Double,
    val monthSales: Double,
    val salesTotal: Double,
    val invoiceCount: Int,
    val collected: Double,
    val cashInHand: Double,
    val deposited: Double,
    val retailerDue: Double,
    val heldQty: Int,
    val heldValue: Double,
    val heldUnknownCostQty: Int,
    val knownGrossProfit: Double,
    val totalExpenses: Double = 0.0,
    val monthExpenses: Double = 0.0,
    val netProfit: Double = knownGrossProfit,
    val unknownCostSoldQty: Int,
    val returnedQty: Int,
    val damagedQty: Int,
    val retailerCount: Int,
    val activeSalesmen: Int,
    val openingDueTotal: Double = 0.0,
    val customerAdvanceTotal: Double = 0.0
)

data class SalesmanProductHolding(
    val productId: String,
    val name: String,
    val isSmart: Boolean,
    val issued: Int,
    val sold: Int,
    val returned: Int,
    val damaged: Int,
    val hand: Int,
    val value: Double,
    val unknownCostHand: Int,
    val knownGrossProfit: Double
)

data class HandImei(
    val imei: String,
    val productId: String,
    val status: String
)

data class SalesmanSummaryData(
    val products: List<SalesmanProductHolding>,
    val handImeis: List<HandImei>,
    val salesTotal: Double,
    val monthSales: Double = 0.0,
    val monthlyTarget: Double = 0.0,
    val commissionRate: Double = 0.0,
    val estimatedCommission: Double = 0.0,
    val salesPaid: Double,
    val collected: Double,
    val cashInHand: Double,
    val deposited: Double,
    val retailerDue: Double,
    val owesDealer: Double,
    val owesDealerUnknownQty: Int,
    val unknownCostSoldQty: Int
)

data class SalesmanDashboardRow(
    val salesmanId: String,
    val fullName: String,
    val salesTotal: Double,
    val deposited: Double,
    val cashInHand: Double
)

data class SrBrandSalesAnalyticsRow(
    val salesmanId: String,
    val salesmanName: String,
    val totalSales: Double,
    val paidAtSale: Double,
    val dueCollected: Double,
    val totalCollected: Double,
    val deposited: Double,
    val cashInHand: Double,
    val outstandingDue: Double,
    val brandSales: Map<String, Double>,
    val totalUnitsSold: Int
)

data class ProductStockRow(
    val id: String,
    val name: String,
    val model: String?,
    val sellingPrice: Double,
    val costPrice: Double?,
    val isSmartphone: Boolean,
    val stockQty: Int,
    val lowStockThreshold: Int
)

data class NewProductDraft(
    val name: String,
    val model: String?,
    val sellingPrice: Double,
    val isSmartphone: Boolean,
    val lowStockThreshold: Int = 0
)

data class BatchPurchaseLine(
    val productId: String,
    val productName: String,
    val isSmartphone: Boolean,
    val imeis: List<String>,
    val qty: Int,
    val unitCost: Double
)

data class CartLine(
    val productId: String,
    val name: String,
    val isSmart: Boolean,
    val qty: Int,
    val unitPrice: Double,
    val imeis: List<String>
)

data class ImeiCheckResult(
    val ok: Boolean,
    val message: String,
    val productId: String? = null,
    val productName: String? = null,
    val sellingPrice: Double = 0.0
)

data class ImeiLifecycleReport(
    val imei: String,
    val productId: String,
    val productName: String,
    val productModel: String?,
    val sellingPrice: Double,
    val unitCost: Double?,
    val status: String,
    val supplier: String?,
    val purchaseReference: String?,
    val receivedOn: String?,
    val salesmanId: String?,
    val salesmanName: String?,
    val retailerId: String?,
    val retailerName: String?,
    val saleId: String?,
    val soldAt: Long?,
    val warrantyMonths: Int,
    val warrantyExpiresAt: Long?,
    val returnNotes: List<String>
)

data class RetailerAssignmentInput(
    val salesmanId: String,
    val brandScope: String = "",
    val creditLimit: Double = 0.0,
    val discountPercent: Double = 0.0,
    val paymentDueDays: Int = 30
)

data class RetailerSalesmanBreakdown(
    val salesmanId: String,
    val salesmanName: String,
    val brandScope: String,
    val creditLimit: Double,
    val discountPercent: Double,
    val paymentDueDays: Int,
    val salesTotal: Double,
    val paidTotal: Double,
    val returnsTotal: Double,
    val due: Double,
    val active: Boolean = true
)

data class RetailerBalanceRow(
    val id: String,
    val name: String,
    val phone: String?,
    val address: String?,
    val salesmanId: String,
    val salesTotal: Double,
    val paidTotal: Double,
    val returnsTotal: Double = 0.0,
    val due: Double,
    val creditLimit: Double = 0.0,
    val blocked: Boolean,
    val defaultDiscountPercent: Double = 0.0,
    val paymentDueDays: Int = 30,
    val assignedSalesmen: List<RetailerSalesmanBreakdown> = emptyList(),
    val pendingApprovalsCount: Int = 0,
    val advanceCredit: Double = 0.0
)

data class RetailerLedgerEntry(
    val id: String,
    val entryType: String, // "sale" | "payment" | "return"
    val createdAt: Long,
    val total: Double?,
    val paid: Double?,
    val amount: Double?,
    val note: String?,
    val salesmanId: String = "",
    val salesmanName: String? = null,
    val saleId: String? = null,
    val productName: String? = null,
    val imei: String? = null,
    val resolution: String? = null,
    val isOpeningBalance: Boolean = false
)

data class RetailerClosingBalanceRow(
    val retailerId: String,
    val retailerName: String,
    val phone: String?,
    val address: String?,
    val salesmanSummary: String,
    val salesTotal: Double,
    val returnsTotal: Double,
    val paidTotal: Double,
    val closingBalance: Double,
    val creditLimit: Double,
    val discountPercent: Double,
    val paymentDueDays: Int,
    val blocked: Boolean
)

data class GroupedDueSummaryRow(
    val groupKey: String,
    val groupLabel: String,
    val subtitle: String,
    val retailerCount: Int,
    val salesTotal: Double,
    val returnsTotal: Double,
    val paidTotal: Double,
    val totalDue: Double
)

data class SalesReturnHistoryRow(
    val id: String,
    val saleId: String,
    val retailerId: String,
    val retailerName: String,
    val salesmanId: String,
    val salesmanName: String,
    val productId: String,
    val productName: String,
    val imei: String?,
    val qty: Int,
    val refundAmount: Double,
    val resolution: String,
    val replacementImei: String?,
    val note: String?,
    val createdBy: String,
    val createdAt: Long
)

data class ReceiptItemLine(
    val productId: String = "",
    val name: String,
    val qty: Int,
    val unitPrice: Double,
    val imeis: List<String>,
    val isSmartphone: Boolean = imeis.isNotEmpty()
)

data class SaleHistoryRow(
    val id: String,
    val createdAt: Long,
    val retailerId: String,
    val retailerName: String,
    val retailerPhone: String?,
    val salesmanId: String,
    val salesmanName: String,
    val subtotal: Double,
    val discount: Double,
    val deliveryCharge: Double,
    val total: Double,
    val paid: Double,
    val due: Double,
    val returnedAmount: Double,
    val itemCount: Int,
    val imeis: List<String>,
    val isOpeningBalance: Boolean = false
)

data class SupplierBalanceRow(
    val supplier: String,
    val purchaseTotal: Double,
    val paidTotal: Double,
    val returnedTotal: Double = 0.0,
    val due: Double,
    val periodPurchases: Double,
    val periodPaid: Double,
    val receiptCount: Int,
    val paymentCount: Int
)

data class SupplierLedgerEntry(
    val id: String,
    val entryType: String, // "receipt" | "payment" | "return"
    val createdAt: Long,
    val supplier: String,
    val reference: String?,
    val productName: String?,
    val quantity: Int?,
    val unitCost: Double?,
    val amount: Double,
    val note: String?
)

data class DealerFacts(
    val id: String,
    val name: String,
    val phone: String?,
    val salesmanName: String?,
    val invoiceCount: Int,
    val salesTotal: Double,
    val paidAtSale: Double,
    val collected: Double,
    val paymentCount: Int,
    val lastPaymentAt: Long?,
    val lastSaleAt: Long?,
    val totalDue: Double,
    val overdueAmount: Double,
    val ageDays: Int,
    val linkedReturnQty: Int,
    val linkedReturnValue: Double,
    val unattributedReturnCount: Int,
    val blocked: Boolean
)

data class DealerRiskRow(
    val facts: DealerFacts,
    val score: Int?,
    val reasonBn: String?,
    val reasonEn: String?,
    val actionBn: String?,
    val actionEn: String?,
    val assessedAt: Long?,
    val stale: Boolean
)

data class BackupSummary(
    val json: String,
    val backupId: String,
    val exportedAt: Long,
    val counts: Map<String, Int>
)

data class LastBackupMeta(
    val exportedAt: Long,
    val totalRecords: Int,
    val countsSummary: String
)

data class SafetySnapshotMeta(
    val exportId: String,
    val createdAt: Long,
    val reasonTag: String
)

data class SecuritySettings(
    val hasPin: Boolean = false,
    val pinHash: String? = null,
    val lockOnLaunch: Boolean = false
)

data class BackupPreviewInfo(
    val valid: Boolean,
    val version: Int,
    val exportedAtIso: String,
    val businessName: String?,
    val checksumStatus: String, // "verified" | "legacy" | "corrupted" | "invalid"
    val errorMessage: String?,
    val counts: Map<String, Int>,
    val hasUsers: Boolean,
    val hasBusinessInfo: Boolean,
    val hasAuditLogs: Boolean,
    val hasRiskAndBlocks: Boolean
)

data class RestoreOptions(
    val restoreUsersAndAccess: Boolean = true,
    val restoreBusinessInfoAndLang: Boolean = true,
    val restoreRiskAndBlocks: Boolean = true,
    val restoreAuditLogs: Boolean = true
)

enum class ResetMode {
    BUSINESS_ONLY,
    FACTORY_FULL
}

data class CloudSyncStatus(
    val configured: Boolean = false,
    val supabaseUrl: String = "",
    val maskedKeyPreview: String = "",
    val online: Boolean = false,
    val realtimeConnected: Boolean = false,
    val syncing: Boolean = false,
    val autoSyncEnabled: Boolean = true,
    val lastSyncAt: Long? = null,
    val pendingCount: Int = 0,
    val remoteTablesReady: Boolean? = null,
    val lastError: String? = null
)

sealed interface RecordUpdateValues {
    data class ProductValues(val name: String, val model: String?, val sellingPrice: Double) : RecordUpdateValues
    data class RetailerValues(
        val name: String,
        val phone: String?,
        val address: String?,
        val salesmanId: String? = null,
        val creditLimit: Double? = null,
        val defaultDiscountPercent: Double? = null,
        val paymentDueDays: Int? = null
    ) : RecordUpdateValues
    data class ProfileValues(
        val fullName: String,
        val phone: String?,
        val monthlyTarget: Double? = null,
        val commissionRate: Double? = null
    ) : RecordUpdateValues
    data class AmountNoteValues(val amount: Double, val note: String?) : RecordUpdateValues
    data class ExpenseValues(
        val category: String,
        val title: String,
        val amount: Double,
        val salesmanId: String?,
        val spentOn: String,
        val note: String?
    ) : RecordUpdateValues
}

data class BulkProductImportLine(
    val rowNumbers: List<Int>,
    val name: String,
    val model: String?,
    val isSmartphone: Boolean,
    val sellingPrice: Double,
    val unitCost: Double?,
    val qty: Int,
    val imeis: List<String>,
    val supplier: String?,
    val purchaseReference: String?,
    val receivedOn: String?,
    val lowStockThreshold: Int = 0,
    val existingProductId: String? = null,
    val error: String? = null
) {
    val isValid: Boolean get() = error == null
}

data class BulkProductImportPreview(
    val lines: List<BulkProductImportLine>,
    val totalRowsRead: Int,
    val warningMessages: List<String> = emptyList(),
    val fatalError: String? = null
)

data class BulkProductImportSummary(
    val createdProducts: Int,
    val stockReceiptsCreated: Int,
    val imeisAdded: Int,
    val buttonQtyAdded: Int
)

data class BulkRetailerImportLine(
    val rowNumber: Int,
    val name: String,
    val phone: String?,
    val address: String?,
    val salesmanId: String,
    val salesmanName: String,
    val openingBalance: Double,
    val openingPaid: Double = 0.0,
    val openingDate: String?,
    val openingReference: String? = null,
    val openingNotes: String? = null,
    val creditLimit: Double = 0.0,
    val discountPercent: Double = 0.0,
    val paymentDueDays: Int = 30,
    val isDuplicate: Boolean = false,
    val error: String? = null
) {
    val isValid: Boolean get() = error == null && (!isDuplicate || openingBalance > 0.0 || openingPaid > 0.0)
}

data class BulkRetailerImportPreview(
    val lines: List<BulkRetailerImportLine>,
    val totalRowsRead: Int,
    val warningMessages: List<String> = emptyList(),
    val fatalError: String? = null
)

data class BulkRetailerImportSummary(
    val createdRetailers: Int,
    val openingEntriesCreated: Int,
    val totalOpeningBalance: Double,
    val skippedDuplicates: Int
)

enum class RetailerNavSection {
    DEFAULT,
    QUICK_COLLECT,
    DUE_LIST,
    ADD_RETAILER,
    CLOSING_SHEET,
    DUE_REPORTS
}

data class SrCustomerTaskRow(
    val retailerId: String,
    val retailerName: String,
    val phone: String?,
    val address: String?,
    val totalDue: Double,
    val todayCollected: Double,
    val isOverdue: Boolean,
    val overdueAgeDays: Int,
    val completedToday: Boolean
)

data class SrDailyTaskSummary(
    val pendingCustomers: List<SrCustomerTaskRow> = emptyList(),
    val completedCustomersToday: List<SrCustomerTaskRow> = emptyList(),
    val dealerSettlementPending: Boolean = false,
    val dealerSettlementDoneToday: Boolean = false,
    val cashInHand: Double = 0.0,
    val heldQty: Int = 0,
    val todayCollectedTotal: Double = 0.0,
    val todaySalesTotal: Double = 0.0,
    val totalCustomerDue: Double = 0.0
) {
    val totalPendingCount: Int
        get() = pendingCustomers.size + if (dealerSettlementPending) 1 else 0

    val completedTodayCount: Int
        get() = completedCustomersToday.size + if (dealerSettlementDoneToday) 1 else 0

    val totalWorkCount: Int
        get() = totalPendingCount + completedTodayCount
}

data class BulkVoucherImportLine(
    val rowNumber: Int,
    val voucherType: String,
    val date: String?,
    val partyName: String,
    val referenceNo: String?,
    val amount: Double,
    val paidAmount: Double,
    val notes: String?,
    val error: String? = null
) {
    val isValid: Boolean get() = error == null
}

data class BulkVoucherImportPreview(
    val lines: List<BulkVoucherImportLine>,
    val totalRowsRead: Int,
    val warningMessages: List<String> = emptyList(),
    val fatalError: String? = null
)

data class BulkVoucherImportSummary(
    val createdSales: Int,
    val createdReceipts: Int,
    val createdExpenses: Int,
    val totalAmount: Double
)

