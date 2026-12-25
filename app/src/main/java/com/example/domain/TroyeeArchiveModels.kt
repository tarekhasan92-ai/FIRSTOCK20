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
    val partyName: String,
    val voucherNo: String?,
    val billNo: String?,
    val billDate: String?,
    val dueDate: String?,
    val receiptDate: String?,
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
)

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
    val sortOrder: Int
)

data class TroyeeAccountGroupSummaryRow(
    val id: String,
    val accountGroup: String,
    val ledgerName: String,
    val openingBalance: Double,
    val transactionDebit: Double,
    val transactionCredit: Double,
    val closingDebit: Double,
    val closingCredit: Double
)

enum class ArchiveTab(val bnLabel: String, val enLabel: String) {
    OVERVIEW("সারাংশ ও রিকন", "Overview"),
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
    LEDGERS("লেজার ও গ্রুপ", "Ledgers")
}
