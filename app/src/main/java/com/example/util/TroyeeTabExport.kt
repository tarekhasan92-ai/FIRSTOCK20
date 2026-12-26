package com.example.util

import com.example.domain.ArchiveTab
import com.example.domain.FinancialStatementType
import com.example.domain.TroyeeAccountGroupSummaryRow
import com.example.domain.TroyeeCashBookRow
import com.example.domain.TroyeeCustomerRow
import com.example.domain.TroyeeFinancialReportLine
import com.example.domain.TroyeeLedgerRow
import com.example.domain.TroyeeProductSummaryRow
import com.example.domain.TroyeePurchaseInvoiceRow
import com.example.domain.TroyeeReceivableRow
import com.example.domain.TroyeeReconciliationRow
import com.example.domain.TroyeeSalesInvoiceRow
import com.example.domain.TroyeeSupplierRow
import com.example.domain.TroyeeTrialBalanceRow
import com.example.domain.TroyeeVoucherRow

data class ArchiveExportPayload(
    val fileName: String,
    val title: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val numericCols: Set<Int>
)

object TroyeeTabExport {
    fun buildPayload(
        activeTab: ArchiveTab,
        ledgerModeGroupSummary: Boolean,
        selectedStatement: FinancialStatementType,
        reconRows: List<TroyeeReconciliationRow>,
        financialRows: List<TroyeeFinancialReportLine>,
        salesInvoices: List<TroyeeSalesInvoiceRow>,
        purchaseInvoices: List<TroyeePurchaseInvoiceRow>,
        vouchers: List<TroyeeVoucherRow>,
        receivables: List<TroyeeReceivableRow>,
        cashBook: List<TroyeeCashBookRow>,
        stockSummary: List<TroyeeProductSummaryRow>,
        customers: List<TroyeeCustomerRow>,
        suppliers: List<TroyeeSupplierRow>,
        trialBalance: List<TroyeeTrialBalanceRow>,
        ledgers: List<TroyeeLedgerRow>,
        groupSummaries: List<TroyeeAccountGroupSummaryRow>,
        analyticsTrends: List<com.example.domain.TroyeeMonthlyTrendPoint> = emptyList(),
        validationCounts: Map<String, Int> = emptyMap(),
        liveVouchers: List<com.example.domain.LiveVoucherRecord> = emptyList()
    ): ArchiveExportPayload? = when (activeTab) {
        ArchiveTab.OVERVIEW -> ArchiveExportPayload(
            fileName = "troyee_reconciliation.csv",
            title = "Troyee Reconciliation Overview",
            headers = listOf("Metric", "Count", "Amount"),
            rows = reconRows.map { listOf(it.metric, it.countVal.toLong().toString(), it.amountVal.toString()) },
            numericCols = setOf(1, 2)
        )
        ArchiveTab.SALES -> ArchiveExportPayload(
            fileName = "troyee_sales_invoices.csv",
            title = "Troyee Sales Invoices",
            headers = listOf("Invoice No", "Date", "Party", "Qty", "Bonus", "Gross", "Other Less", "VAT", "Total"),
            rows = salesInvoices.map {
                listOf(it.invoiceNo, it.invoiceDate ?: "", it.partyName, it.totalQty.toString(), it.bonusQty.toString(), it.grossAmount.toString(), it.otherLessAmount.toString(), it.vatAmount.toString(), it.totalAmount.toString())
            },
            numericCols = setOf(3, 4, 5, 6, 7, 8)
        )
        ArchiveTab.PURCHASES -> ArchiveExportPayload(
            fileName = "troyee_purchase_invoices.csv",
            title = "Troyee Purchase Invoices",
            headers = listOf("Invoice No", "Date", "Party", "Qty", "Bonus", "Gross", "Other Less", "VAT", "Total"),
            rows = purchaseInvoices.map {
                listOf(it.invoiceNo, it.invoiceDate ?: "", it.partyName, it.totalQty.toString(), it.bonusQty.toString(), it.grossAmount.toString(), it.otherLessAmount.toString(), it.vatAmount.toString(), it.totalAmount.toString())
            },
            numericCols = setOf(3, 4, 5, 6, 7, 8)
        )
        ArchiveTab.VOUCHERS -> ArchiveExportPayload(
            fileName = "troyee_vouchers.csv",
            title = "Troyee Vouchers / Day Book",
            headers = listOf("Voucher No", "Type", "Section", "Date", "Narration", "Amount"),
            rows = vouchers.map {
                listOf(it.voucherNo, it.voucherType, it.reportSection ?: "", it.voucherDate ?: "", it.narration ?: "", it.totalAmount.toString())
            },
            numericCols = setOf(5)
        )
        ArchiveTab.RECEIVABLES -> ArchiveExportPayload(
            fileName = "troyee_receivables.csv",
            title = "Troyee Receivable Entries",
            headers = listOf("Party", "Bill Date", "Bill No", "Voucher No", "Due Date", "Receipt Date", "Sentinel", "Debit", "Credit", "Balance", "Type", "Overdue Days"),
            rows = receivables.map {
                listOf(it.partyName, it.billDate ?: "", it.billNo ?: "", it.voucherNo ?: "", it.dueDate ?: "", it.receiptDate ?: "", it.receiptDateWasSentinel.toString(), it.debit.toString(), it.credit.toString(), it.balanceAmount?.toString() ?: "", it.balanceType ?: "", it.overdueDays?.toString() ?: "")
            },
            numericCols = setOf(7, 8, 9, 11)
        )
        ArchiveTab.CASH_BOOK -> ArchiveExportPayload(
            fileName = "troyee_cash_book.csv",
            title = "Troyee Cash Book",
            headers = listOf("Date", "Account", "Particular", "Voucher Type", "Voucher No", "Debit", "Credit"),
            rows = cashBook.map {
                listOf(it.entryDate ?: "", it.accountName, it.particularName ?: "", it.voucherType ?: "", it.voucherNo ?: "", it.debit.toString(), it.credit.toString())
            },
            numericCols = setOf(5, 6)
        )
        ArchiveTab.STOCK_SUMMARY -> ArchiveExportPayload(
            fileName = "troyee_stock_summary.csv",
            title = "Troyee Stock Summary",
            headers = listOf("Product", "Group", "Unit", "Op Qty", "In Qty", "Out Qty", "Closing Qty", "Rate", "Closing Value"),
            rows = stockSummary.map {
                listOf(it.productName, it.productGroup ?: "", it.unit ?: "pcs", it.openingQty.toString(), it.inwardQty.toString(), it.outwardQty.toString(), it.closingQty.toString(), it.closingRate.toString(), it.closingValue.toString())
            },
            numericCols = setOf(3, 4, 5, 6, 7, 8)
        )
        ArchiveTab.CUSTOMERS -> ArchiveExportPayload(
            fileName = "troyee_customers.csv",
            title = "Troyee Customers Archive",
            headers = listOf("Name", "Group", "Phone", "Mobile", "Address", "Opening", "Tx Dr", "Tx Cr", "Closing Dr", "Closing Cr"),
            rows = customers.map {
                listOf(it.name, it.accountGroup ?: "", it.phone ?: "", it.mobile ?: "", it.address ?: "", it.openingBalance.toString(), it.transactionDebit.toString(), it.transactionCredit.toString(), it.closingDebit.toString(), it.closingCredit.toString())
            },
            numericCols = setOf(5, 6, 7, 8, 9)
        )
        ArchiveTab.SUPPLIERS -> ArchiveExportPayload(
            fileName = "troyee_suppliers.csv",
            title = "Troyee Suppliers Archive",
            headers = listOf("Name", "Group", "Phone", "Mobile", "Address", "Closing Dr", "Closing Cr", "Note"),
            rows = suppliers.map {
                listOf(it.name, it.accountGroup ?: "", it.phone ?: "", it.mobile ?: "", it.address ?: "", it.closingDebit?.toString() ?: "", it.closingCredit?.toString() ?: "", it.balanceNote ?: "")
            },
            numericCols = setOf(5, 6)
        )
        ArchiveTab.TRIAL_BALANCE -> ArchiveExportPayload(
            fileName = "troyee_trial_balance.csv",
            title = "Troyee Trial Balance",
            headers = listOf("Account Group", "Ledger", "Op Dr", "Op Cr", "Tx Dr", "Tx Cr", "Cl Dr", "Cl Cr"),
            rows = trialBalance.map {
                listOf(it.accountGroup, it.ledgerName, it.openingDebit.toString(), it.openingCredit.toString(), it.transactionDebit.toString(), it.transactionCredit.toString(), it.closingDebit.toString(), it.closingCredit.toString())
            },
            numericCols = setOf(2, 3, 4, 5, 6, 7)
        )
        ArchiveTab.FINANCIALS -> {
            val filtered = financialRows.filter { it.reportName == selectedStatement.dbName }.sortedBy { it.sortOrder }
            ArchiveExportPayload(
                fileName = "troyee_${selectedStatement.dbName}.csv",
                title = "Troyee ${selectedStatement.enLabel}",
                headers = listOf("Section", "Side", "Line Name", "Amount", "Source", "Period To"),
                rows = filtered.map {
                    listOf(it.section ?: "", it.side ?: "", it.lineName, it.amount?.toString() ?: "", it.amountSource ?: "", it.periodTo ?: "")
                },
                numericCols = setOf(3)
            )
        }
        ArchiveTab.LEDGERS -> if (ledgerModeGroupSummary) {
            ArchiveExportPayload(
                fileName = "troyee_account_group_summary.csv",
                title = "Troyee Account Group Summary",
                headers = listOf("Group", "Ledger", "Type", "Opening", "Tx Dr", "Tx Cr", "Cl Dr", "Cl Cr"),
                rows = groupSummaries.map {
                    listOf(it.accountGroup, it.ledgerName, it.summaryType ?: "", it.openingBalance.toString(), it.transactionDebit.toString(), it.transactionCredit.toString(), it.closingDebit.toString(), it.closingCredit.toString())
                },
                numericCols = setOf(3, 4, 5, 6, 7)
            )
        } else {
            ArchiveExportPayload(
                fileName = "troyee_ledgers.csv",
                title = "Troyee Ledgers",
                headers = listOf("Name", "Group", "Type", "Op Dr", "Op Cr", "Tx Dr", "Tx Cr", "Cl Dr", "Cl Cr"),
                rows = ledgers.map {
                    listOf(it.name, it.accountGroup ?: "", it.ledgerType ?: "", it.openingDebit.toString(), it.openingCredit.toString(), it.transactionDebit.toString(), it.transactionCredit.toString(), it.closingDebit.toString(), it.closingCredit.toString())
                },
                numericCols = setOf(3, 4, 5, 6, 7, 8)
            )
        }
        ArchiveTab.ANALYTICS -> ArchiveExportPayload(
            fileName = "troyee_monthly_analytics.csv",
            title = "Troyee Monthly Trends & Analytics",
            headers = listOf("Month", "Sales", "Purchases", "Collections"),
            rows = analyticsTrends.map { listOf(it.monthKey, it.sales.toString(), it.purchases.toString(), it.collections.toString()) },
            numericCols = setOf(1, 2, 3)
        )
        ArchiveTab.VALIDATION -> ArchiveExportPayload(
            fileName = "troyee_validation_counts.csv",
            title = "Troyee Data Quality Table Counts",
            headers = listOf("Table Name", "Live Row Count"),
            rows = validationCounts.entries.map { listOf(it.key, it.value.toString()) },
            numericCols = setOf(1)
        )
        ArchiveTab.LIVE_ACCOUNTING -> ArchiveExportPayload(
            fileName = "firoza_live_vouchers.csv",
            title = "Live Double-Entry Vouchers",
            headers = listOf("Voucher No", "Type", "Date", "Narration", "Total Debit", "Total Credit", "Voided"),
            rows = liveVouchers.map {
                listOf(it.voucherNo, it.voucherType.dbValue, it.voucherDate, it.narration, it.totalDebit.toString(), it.totalCredit.toString(), it.voided.toString())
            },
            numericCols = setOf(4, 5)
        )
    }
}
