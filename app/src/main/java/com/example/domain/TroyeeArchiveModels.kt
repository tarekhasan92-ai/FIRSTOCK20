package com.example.domain

data class ArchivePage<T>(
    val items: List<T>,
    val totalCount: Int,
    val offset: Int,
    val limit: Int
) {
    val hasMore: Boolean get() = offset + items.size < totalCount
}

data class TroyeeReconciliationRow(
    val metric: String,
    val countVal: Double,
    val amountVal: Double
)

data class TroyeeCompanyInfo(
    val id: String,
    val name: String,
    val address: String?,
    val addressLine2: String?,
    val currency: String,
    val sourceSystem: String?,
    val note: String?
)

data class TroyeeSalesInvoiceRow(
    val id: String,
    val invoiceNo: String,
    val invoiceDate: String?,
    val partyName: String,
    val customerId: String? = null,
    val supplierId: String? = null,
    val voucherId: String? = null,
    val totalQty: Int,
    val bonusQty: Int,
    val grossAmount: Double,
    val otherLessAmount: Double,
    val vatAmount: Double,
    val totalAmount: Double
)

data class TroyeePurchaseInvoiceRow(
    val id: String,
    val invoiceNo: String,
    val invoiceDate: String?,
    val partyName: String,
    val customerId: String? = null,
    val supplierId: String? = null,
    val voucherId: String? = null,
    val totalQty: Int,
    val bonusQty: Int,
    val grossAmount: Double,
    val otherLessAmount: Double,
    val vatAmount: Double,
    val totalAmount: Double
)

data class TroyeeInvoiceItemRow(
    val id: String,
    val invoiceId: String,
    val invoiceNo: String,
    val invoiceDate: String? = null,
    val partyName: String? = null,
    val productId: String? = null,
    val productName: String,
    val qty: Int,
    val unit: String?,
    val bonusQty: Int,
    val rate: Double,
    val otherLessAmount: Double,
    val vatAmount: Double,
    val lineTotal: Double
)

data class TroyeeVoucherRow(
    val id: String,
    val voucherNo: String,
    val voucherType: String,
    val reportSection: String?,
    val voucherDate: String?,
    val narration: String?,
    val totalAmount: Double
)

data class TroyeeVoucherLineRow(
    val id: String,
    val voucherId: String,
    val voucherNo: String,
    val lineNo: Int,
    val ledgerName: String,
    val debit: Double,
    val credit: Double
)

data class TroyeeReceivableRow(
    val id: String,
    val customerId: String? = null,
    val partyName: String,
    val voucherNo: String?,
    val billNo: String?,
    val billDate: String?,
    val dueDate: String?,
    val receiptDate: String?,
    val receiptDateWasSentinel: Boolean = false,
    val debit: Double,
    val credit: Double,
    val balanceAmount: Double?,
    val balanceType: String?,
    val overdueDays: Int?
)

data class TroyeeCashBookRow(
    val id: String,
    val accountName: String,
    val entryDate: String?,
    val particularName: String?,
    val voucherType: String?,
    val voucherNo: String?,
    val voucherId: String? = null,
    val debit: Double,
    val credit: Double
)

data class TroyeeCustomerRow(
    val id: String,
    val name: String,
    val accountGroup: String?,
    val phone: String?,
    val mobile: String?,
    val address: String?,
    val openingBalance: Double,
    val transactionDebit: Double,
    val transactionCredit: Double,
    val closingDebit: Double,
    val closingCredit: Double,
    val balanceType: String?
) {
    val hasContact: Boolean
        get() = !phone.isNullOrBlank() || !mobile.isNullOrBlank()
}

data class TroyeeSupplierRow(
    val id: String,
    val name: String,
    val accountGroup: String?,
    val phone: String?,
    val mobile: String?,
    val address: String?,
    val closingDebit: Double?,
    val closingCredit: Double?,
    val balanceNote: String?
)

data class TroyeeProductSummaryRow(
    val id: String,
    val productName: String,
    val productGroup: String?,
    val unit: String?,
    val openingQty: Int,
    val openingValue: Double,
    val inwardQty: Int,
    val inwardValue: Double,
    val outwardQty: Int,
    val outwardValue: Double,
    val closingQty: Int,
    val closingRate: Double,
    val closingValue: Double
)

data class TroyeeLedgerRow(
    val id: String,
    val name: String,
    val ledgerType: String?,
    val accountGroup: String?,
    val openingDebit: Double,
    val openingCredit: Double,
    val transactionDebit: Double,
    val transactionCredit: Double,
    val closingDebit: Double,
    val closingCredit: Double
)

data class TroyeeTrialBalanceRow(
    val id: String,
    val accountGroup: String,
    val ledgerName: String,
    val periodFrom: String? = null,
    val periodTo: String? = null,
    val openingDebit: Double,
    val openingCredit: Double,
    val transactionDebit: Double,
    val transactionCredit: Double,
    val closingDebit: Double,
    val closingCredit: Double
)

data class TroyeeFinancialReportLine(
    val id: String,
    val reportName: String,
    val section: String?,
    val side: String?,
    val lineName: String,
    val amount: Double?,
    val isTotal: Boolean,
    val amountSource: String? = null,
    val periodFrom: String? = null,
    val periodTo: String? = null,
    val sortOrder: Int
)

data class TroyeeAccountGroupSummaryRow(
    val id: String,
    val accountGroup: String,
    val ledgerName: String,
    val summaryType: String? = null,
    val openingBalance: Double,
    val transactionDebit: Double,
    val transactionCredit: Double,
    val closingDebit: Double,
    val closingCredit: Double
)

// Phase 2 analytics & validation models
data class TroyeeMonthlyTrendPoint(
    val monthKey: String,
    val sales: Double,
    val purchases: Double,
    val collections: Double
)

data class TroyeeAgeingBucket(
    val label: String,
    val count: Int,
    val amount: Double
)

data class TroyeeTopRankItem(
    val name: String,
    val amount: Double,
    val qty: Int = 0,
    val subLabel: String? = null
)

data class TroyeeAnalyticsBundle(
    val monthlyTrends: List<TroyeeMonthlyTrendPoint>,
    val ageingBuckets: List<TroyeeAgeingBucket>,
    val topCustomersByDue: List<TroyeeTopRankItem>,
    val topCustomersBySales: List<TroyeeTopRankItem>,
    val topProductsByOutward: List<TroyeeTopRankItem>,
    val totalSales: Double,
    val totalPurchases: Double,
    val totalCollections: Double,
    val overdueRowCount: Int,
    val sentinelDateCount: Int
)

data class BankLoanCapitalItem(
    val name: String,
    val group: String,
    val amount: Double,
    val isDebit: Boolean,
    val isCrossRef: Boolean
)

data class ArchiveValidationCheck(
    val check: String,
    val expected: Double,
    val actual: Double,
    val difference: Double,
    val isOk: Boolean,
    val note: String
)

data class ArchiveQualityNote(
    val severity: String, // "important", "warning", "info"
    val issueEn: String,
    val issueBn: String
)

enum class ArchiveTab(val bnLabel: String, val enLabel: String) {
    OVERVIEW("সারাংশ ও রিকন", "Overview"),
    ANALYTICS("চার্ট ও ব্যাংক", "Charts & Bank"),
    SALES("বিক্রয় ইনভয়েস", "Sales Inv"),
    PURCHASES("ক্রয় ইনভয়েস", "Purchase Inv"),
    VOUCHERS("ভাউচার / ডে-বুক", "Vouchers"),
    RECEIVABLES("পাওনা খতিয়ান", "Receivables"),
    CASH_BOOK("ক্যাশ বুক", "Cash Book"),
    STOCK_SUMMARY("স্টক সামারি", "Stock"),
    CUSTOMERS("গ্রাহক আর্কাইভ", "Customers"),
    SUPPLIERS("সাপ্লায়ার", "Suppliers"),
    TRIAL_BALANCE("ট্রায়াল ব্যালেন্স", "Trial Bal"),
    FINANCIALS("আর্থিক রিপোর্ট", "Reports"),
    LEDGERS("লেজার ও গ্রুপ", "Ledgers"),
    VALIDATION("ডাটা কোয়ালিটি", "Data Quality"),
    LIVE_ACCOUNTING("লাইভ ভাউচার ও এডজাস্ট", "Live Vouchers")
}

enum class FinancialStatementType(
    val dbName: String,
    val bnLabel: String,
    val enLabel: String
) {
    BALANCE_SHEET("balance_sheet", "ব্যালেন্স শিট", "Balance Sheet"),
    PROFIT_AND_LOSS("profit_and_loss", "লাভ-ক্ষতি", "Profit & Loss"),
    TRADING_ACCOUNT("trading_account", "ট্রেডিং একাউন্ট", "Trading A/c"),
    CASH_FLOW("cash_flow", "ক্যাশ ফ্লো", "Cash Flow")
}

enum class ArchiveVoucherType(
    val dbValue: String?,
    val bnLabel: String,
    val enLabel: String
) {
    ALL(null, "সব", "All"),
    RECEIPT("receipt", "রিসিপ্ট", "Receipt"),
    SALES_INVOICE("sales_invoice", "সেলস", "Sales"),
    PAYMENT("payment", "পেমেন্ট", "Payment"),
    JOURNAL("journal", "জার্নাল", "Journal"),
    PURCHASE_INVOICE("purchase_invoice", "পারচেজ", "Purchase"),
    SALES_RETURN("sales_return", "রিটার্ন", "Return")
}

enum class ArchiveReceivableFilter(
    val bnLabel: String,
    val enLabel: String
) {
    ALL("সব", "All"),
    OVERDUE("মেয়াদোত্তীর্ণ", "Overdue"),
    BUCKET_0_30("১–৩০ দিন", "1–30d"),
    BUCKET_31_60("৩১–৬০ দিন", "31–60d"),
    BUCKET_61_90("৬১–৯০ দিন", "61–90d"),
    BUCKET_90_PLUS("৯০+ দিন", "90+d"),
    MISSING_RECEIPT_DATE("রিসিপ্ট ডেট নেই", "No Rcpt Date")
}
