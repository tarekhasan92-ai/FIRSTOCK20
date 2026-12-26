package com.example.util

import android.content.Context
import com.example.domain.TroyeeCompanyInfo
import com.example.domain.TroyeeInvoiceItemRow
import com.example.domain.TroyeeVoucherLineRow

object TroyeeExportHelper {

    private fun esc(text: String?): String = (text ?: "")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    fun printTableReport(
        context: Context,
        company: TroyeeCompanyInfo?,
        title: String,
        subtitle: String,
        headers: List<String>,
        rows: List<List<String>>,
        numericColumnIndexes: Set<Int> = emptySet()
    ) {
        val companyName = company?.name ?: "itel (Troyee 2.4 Archive)"
        val companySub = listOfNotNull(company?.address, company?.sourceSystem).joinToString(" • ")
        val headerHtml = headers.mapIndexed { idx, h ->
            val cls = if (idx in numericColumnIndexes) """ class="num"""" else ""
            "<th$cls>${esc(h)}</th>"
        }.joinToString("")
        val bodyRowsHtml = rows.joinToString("") { r ->
            val cells = r.mapIndexed { idx, v ->
                val cls = if (idx in numericColumnIndexes) """ class="num"""" else ""
                "<td$cls>${esc(v)}</td>"
            }.joinToString("")
            "<tr>$cells</tr>"
        }
        val html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8" />
              <style>
                body { font-family: sans-serif; color: #182c2e; margin: 18px; font-size: 11px; }
                .hdr { border-bottom: 2px solid #0f766e; padding-bottom: 8px; margin-bottom: 10px; }
                .co { font-size: 17px; font-weight: 700; color: #0f766e; margin: 0; }
                .sub { font-size: 10px; color: #566b6e; margin: 2px 0 0 0; }
                h2 { font-size: 13px; margin: 6px 0 2px 0; color: #0f766e; }
                .meta { font-size: 10px; color: #475569; margin-bottom: 8px; }
                table { width: 100%; border-collapse: collapse; margin-top: 6px; }
                th, td { border: 1px solid #cbd5e1; padding: 5px 6px; text-align: left; vertical-align: top; }
                th { background: #f1f5f9; font-weight: 700; }
                .num { text-align: right; font-variant-numeric: tabular-nums; white-space: nowrap; }
              </style>
            </head>
            <body>
              <div class="hdr">
                <p class="co">${esc(companyName)}</p>
                <p class="sub">${esc(companySub)}</p>
              </div>
              <h2>${esc(title)}</h2>
              <div class="meta">${esc(subtitle)}</div>
              <table>
                <thead><tr>$headerHtml</tr></thead>
                <tbody>$bodyRowsHtml</tbody>
              </table>
            </body>
            </html>
        """.trimIndent()
        val safeJob = title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(28).ifBlank { "Troyee_Report" }
        PrintAndExport.printHtml(context, safeJob, html)
    }

    fun printArchiveInvoice(
        context: Context,
        company: TroyeeCompanyInfo?,
        title: String,
        subtitle: String,
        items: List<TroyeeInvoiceItemRow>
    ) {
        val headers = listOf("Product", "Qty", "Bonus", "Rate", "Other Less", "VAT", "Line Total")
        val rows = items.map { line ->
            listOf(
                line.productName,
                "${line.qty} ${line.unit ?: "pcs"}",
                line.bonusQty.toString(),
                Formatters.money(line.rate),
                Formatters.money(line.otherLessAmount),
                Formatters.money(line.vatAmount),
                Formatters.money(line.lineTotal)
            )
        }
        val total = items.sumOf { it.lineTotal }
        printTableReport(
            context = context,
            company = company,
            title = "Invoice $title",
            subtitle = "$subtitle  |  Total: ${Formatters.money(total)}",
            headers = headers,
            rows = rows,
            numericColumnIndexes = setOf(1, 2, 3, 4, 5, 6)
        )
    }

    fun printArchiveVoucher(
        context: Context,
        company: TroyeeCompanyInfo?,
        title: String,
        subtitle: String,
        lines: List<TroyeeVoucherLineRow>
    ) {
        val totalDr = lines.sumOf { it.debit }
        val totalCr = lines.sumOf { it.credit }
        val headers = listOf("#", "Ledger", "Debit", "Credit")
        val rows = lines.map { line ->
            listOf(
                line.lineNo.toString(),
                line.ledgerName,
                Formatters.money(line.debit),
                Formatters.money(line.credit)
            )
        } + listOf(
            listOf("", "TOTAL", Formatters.money(totalDr), Formatters.money(totalCr))
        )
        printTableReport(
            context = context,
            company = company,
            title = "Voucher $title",
            subtitle = subtitle,
            headers = headers,
            rows = rows,
            numericColumnIndexes = setOf(2, 3)
        )
    }

    fun printLiveVoucher(
        context: Context,
        company: TroyeeCompanyInfo?,
        voucher: com.example.domain.LiveVoucherRecord
    ) {
        val headers = listOf("#", "Ledger", "Debit", "Credit", "Note")
        val rows = voucher.lines.mapIndexed { idx, line ->
            listOf(
                (idx + 1).toString(),
                line.ledgerName,
                Formatters.money(line.debit),
                Formatters.money(line.credit),
                line.note
            )
        } + listOf(
            listOf("", "TOTAL", Formatters.money(voucher.totalDebit), Formatters.money(voucher.totalCredit), "")
        )
        val statusTag = if (voucher.voided) " [VOIDED]" else ""
        val sub = "Type: ${voucher.voucherType.enLabel}  |  Date: ${voucher.voucherDate}" +
            (if (voucher.narration.isNotBlank()) "  |  ${voucher.narration}" else "")
        printTableReport(
            context = context,
            company = company,
            title = "Live Voucher #${voucher.voucherNo}$statusTag",
            subtitle = sub,
            headers = headers,
            rows = rows,
            numericColumnIndexes = setOf(2, 3)
        )
    }
}
