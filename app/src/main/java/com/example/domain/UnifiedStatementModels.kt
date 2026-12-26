package com.example.domain

import com.example.data.remote.SupabaseSchema

enum class StatementSource {
    HISTORICAL,
    LIVE
}

data class UnifiedCustomerStatementLine(
    val id: String,
    val date: String,
    val refNo: String,
    val title: String,
    val subtitle: String,
    val debit: Double,
    val credit: Double,
    val runningBalanceDr: Double,
    val source: StatementSource,
    val linkedSalesInvoice: TroyeeSalesInvoiceRow? = null
)

data class UnifiedCustomerStatement(
    val customerName: String,
    val openingBalanceDr: Double,
    val historicalDebit: Double,
    val historicalCredit: Double,
    val historicalClosingDr: Double,
    val liveSalesDebit: Double,
    val livePaymentsCredit: Double,
    val authoritativeCurrentBalanceDr: Double,
    val lines: List<UnifiedCustomerStatementLine>
)

object UnifiedStatementBuilder {
    /**
     * Checks if a live ledger entry is a reconciled opening balance checkpoint row
     * inserted by 003_itel_firoza_app_import.sql (must be excluded when merging
     * with full historical invoices/receipts to prevent double-counting).
     */
    fun isOpeningCheckpoint(entry: RetailerLedgerEntry): Boolean =
        entry.isOpeningBalance ||
            entry.id.startsWith(SupabaseSchema.TROYEE_OPENING_SALE_PREFIX) ||
            entry.id.startsWith(SupabaseSchema.TROYEE_OPENING_CREDIT_PREFIX)

    private fun formatIsoDate(epochMs: Long): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return sdf.format(java.util.Date(epochMs))
    }

    fun buildCustomerStatement(
        customerName: String,
        customerMaster: TroyeeCustomerRow?,
        salesInvoices: List<TroyeeSalesInvoiceRow>,
        cashBookEntries: List<TroyeeCashBookRow>,
        liveLedgerEntries: List<RetailerLedgerEntry>,
        fallbackLiveDue: Double? = null
    ): UnifiedCustomerStatement {
        val rawLines = mutableListOf<UnifiedCustomerStatementLine>()

        salesInvoices.forEach { inv ->
            rawLines += UnifiedCustomerStatementLine(
                id = "inv:${inv.id}",
                date = inv.invoiceDate ?: "0000-00-00",
                refNo = "#${inv.invoiceNo}",
                title = "Sales Invoice #${inv.invoiceNo}",
                subtitle = "${inv.totalQty} pcs" + (if (inv.bonusQty > 0) " (+${inv.bonusQty} bonus)" else ""),
                debit = inv.totalAmount,
                credit = 0.0,
                runningBalanceDr = 0.0,
                source = StatementSource.HISTORICAL,
                linkedSalesInvoice = inv
            )
        }

        cashBookEntries.forEach { cb ->
            // In cash book, customer paying us is Debit in Cash Book (Cash Dr / Party Cr) and payment to party is Credit.
            val partyCredit = cb.debit
            val partyDebit = cb.credit
            rawLines += UnifiedCustomerStatementLine(
                id = "cb:${cb.id}",
                date = cb.entryDate ?: "0000-00-00",
                refNo = cb.voucherNo?.let { "V#$it" }.orEmpty(),
                title = cb.voucherType?.replaceFirstChar { it.uppercase() } ?: "Cash Book Entry",
                subtitle = cb.accountName + (cb.particularName?.let { " • $it" }.orEmpty()),
                debit = partyDebit,
                credit = partyCredit,
                runningBalanceDr = 0.0,
                source = StatementSource.HISTORICAL
            )
        }

        // Only include live post-migration operational entries (exclude tr-open-* checkpoints)
        val postMigrationLive = liveLedgerEntries.filterNot { isOpeningCheckpoint(it) }
        var liveSalesDr = 0.0
        var livePayCr = 0.0
        postMigrationLive.forEach { entry ->
            val dateStr = formatIsoDate(entry.createdAt)
            when (entry.entryType) {
                "sale" -> {
                    val dr = entry.total ?: 0.0
                    val paidCr = entry.paid ?: 0.0
                    liveSalesDr += dr
                    livePayCr += paidCr
                    rawLines += UnifiedCustomerStatementLine(
                        id = "live_sale:${entry.id}",
                        date = dateStr,
                        refNo = entry.id.takeLast(6),
                        title = "Live Sale Invoice",
                        subtitle = listOfNotNull(entry.salesmanName, entry.note).joinToString(" • ").ifBlank { "Live" },
                        debit = dr,
                        credit = 0.0,
                        runningBalanceDr = 0.0,
                        source = StatementSource.LIVE
                    )
                    if (paidCr > 0.005) {
                        rawLines += UnifiedCustomerStatementLine(
                            id = "live_sale_paid:${entry.id}",
                            date = dateStr,
                            refNo = entry.id.takeLast(6),
                            title = "Upfront Sale Payment",
                            subtitle = listOfNotNull(entry.salesmanName, entry.note).joinToString(" • ").ifBlank { "Paid on sale" },
                            debit = 0.0,
                            credit = paidCr,
                            runningBalanceDr = 0.0,
                            source = StatementSource.LIVE
                        )
                    }
                }
                "return" -> {
                    val cr = entry.amount ?: 0.0
                    livePayCr += cr
                    rawLines += UnifiedCustomerStatementLine(
                        id = "live_ret:${entry.id}",
                        date = dateStr,
                        refNo = entry.id.takeLast(6),
                        title = "Sales Return" + (entry.productName?.let { ": $it" }.orEmpty()),
                        subtitle = listOfNotNull(entry.imei, entry.resolution, entry.note).joinToString(" • ").ifBlank { "Return" },
                        debit = 0.0,
                        credit = cr,
                        runningBalanceDr = 0.0,
                        source = StatementSource.LIVE
                    )
                }
                else -> {
                    val cr = entry.amount ?: 0.0
                    livePayCr += cr
                    rawLines += UnifiedCustomerStatementLine(
                        id = "live_pay:${entry.id}",
                        date = dateStr,
                        refNo = entry.id.takeLast(6),
                        title = "Customer Payment",
                        subtitle = listOfNotNull(entry.salesmanName, entry.note).joinToString(" • ").ifBlank { "Collection" },
                        debit = 0.0,
                        credit = cr,
                        runningBalanceDr = 0.0,
                        source = StatementSource.LIVE
                    )
                }
            }
        }

        val openingDr = customerMaster?.openingBalance ?: 0.0
        val histDr = customerMaster?.transactionDebit ?: salesInvoices.sumOf { it.totalAmount }
        val histCr = customerMaster?.transactionCredit ?: cashBookEntries.sumOf { it.debit }
        val histClosingDr = when {
            customerMaster != null -> customerMaster.closingDebit - customerMaster.closingCredit
            fallbackLiveDue != null -> fallbackLiveDue - (liveSalesDr - livePayCr)
            else -> openingDr + histDr - histCr
        }

        val chronological = rawLines.sortedWith(compareBy<UnifiedCustomerStatementLine> { it.date }.thenBy { it.id })
        var running = openingDr
        val withRunning = chronological.map { line ->
            running += (line.debit - line.credit)
            line.copy(runningBalanceDr = running)
        }.reversed() // newest first for display

        return UnifiedCustomerStatement(
            customerName = customerName,
            openingBalanceDr = openingDr,
            historicalDebit = histDr,
            historicalCredit = histCr,
            historicalClosingDr = histClosingDr,
            liveSalesDebit = liveSalesDr,
            livePaymentsCredit = livePayCr,
            authoritativeCurrentBalanceDr = histClosingDr + liveSalesDr - livePayCr,
            lines = withRunning
        )
    }
}
