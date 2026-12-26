package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TroyeeFinancialReportLine
import com.example.domain.TroyeeInvoiceItemRow
import com.example.domain.TroyeeReconciliationRow
import com.example.domain.TroyeeVoucherLineRow
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import kotlin.math.abs

data class ArchiveSummaryMetric(
    val label: String,
    val value: String,
    val color: Color? = null
)

internal fun reconciliationLabel(metric: String, bn: Boolean): String = when (metric) {
    "troyee_products" -> if (bn) "পণ্য ও ক্লোজিং স্টক" else "Products & Closing Stock"
    "troyee_customers_net_due" -> if (bn) "গ্রাহকের নিট পাওনা (Dr - Cr)" else "Customers Net Due (Dr - Cr)"
    "troyee_sales_invoices" -> if (bn) "বিক্রয় ইনভয়েস" else "Sales Invoices"
    "troyee_purchase_invoices" -> if (bn) "ক্রয় ইনভয়েস" else "Purchase Invoices"
    "troyee_voucher_lines_debit" -> if (bn) "ভাউচার ডেবিট (মোট লাইন)" else "Voucher Debit (Total Lines)"
    "troyee_voucher_lines_credit" -> if (bn) "ভাউচার ক্রেডিট (মোট লাইন)" else "Voucher Credit (Total Lines)"
    "troyee_cash_book_net" -> if (bn) "ক্যাশ বুক নিট ক্লোজিং" else "Cash Book Net Closing"
    "troyee_receivables_net" -> if (bn) "পাওনা খতিয়ান নিট (Dr - Cr)" else "Receivables Net (Dr - Cr)"
    else -> metric
}

@Composable
fun OverviewReconciliationCheckCard(
    reconRows: List<TroyeeReconciliationRow>,
    financialRows: List<TroyeeFinancialReportLine>,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    val map = reconRows.associateBy { it.metric }
    val vDr = map["troyee_voucher_lines_debit"]?.amountVal ?: 0.0
    val vCr = map["troyee_voucher_lines_credit"]?.amountVal ?: 0.0
    val voucherDiff = abs(vDr - vCr)
    val voucherOk = voucherDiff < 0.01

    val stockVal = map["troyee_products"]?.amountVal ?: 0.0
    val bsStock = financialRows.firstOrNull {
        it.reportName == "balance_sheet" && it.lineName.equals("Closing Stock", ignoreCase = true)
    }?.amount
    val stockDiff = if (bsStock != null) abs(stockVal - bsStock) else 0.0
    val stockOk = stockDiff < 0.01

    val custNet = map["troyee_customers_net_due"]?.amountVal ?: 0.0
    val recNet = map["troyee_receivables_net"]?.amountVal ?: 0.0
    val recDiff = abs(custNet - recNet)
    val recOk = recDiff < 0.05

    val cashNet = map["troyee_cash_book_net"]?.amountVal ?: 0.0
    val bsCash = financialRows.firstOrNull {
        it.reportName == "balance_sheet" && it.lineName.equals("Cash in Hand", ignoreCase = true)
    }?.amount
    val cashDiff = if (bsCash != null) abs(cashNet - bsCash) else 0.0
    val cashOk = cashDiff < 0.01

    val allExact = voucherOk && stockOk && recOk && cashOk

    Surface(
        shape = FirozaCardShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (bn) "রিকনসিলিয়েশন চেক (Troyee বনাম DB)" else "Reconciliation Checks",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (bn) "পিরিয়ড: ২০২৬-০১-০১ থেকে ২০২৬-১২-২৩" else "Period: 2026-01-01 to 2026-12-23",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ReconciliationStatusBadge(
                    label = if (allExact) (if (bn) "সব ঠিক আছে" else "All OK") else (if (bn) "রাউন্ডিং আছে" else "Check Diff"),
                    isOk = allExact
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ReconciliationCheckLine(
                label = if (bn) "ভাউচার ডাবল-এন্ট্রি (Dr = Cr)" else "Voucher Double-Entry (Dr = Cr)",
                diff = voucherDiff,
                isOk = voucherOk,
                bn = bn
            )
            ReconciliationCheckLine(
                label = if (bn) "গ্রাহক বনাম রিসিভেবল নিট" else "Customers vs Receivables Net",
                diff = recDiff,
                isOk = recOk,
                bn = bn
            )
            if (bsCash != null) {
                ReconciliationCheckLine(
                    label = if (bn) "ক্যাশ বুক বনাম ব্যালেন্স শিট ক্যাশ" else "Cash Book vs BS Cash",
                    diff = cashDiff,
                    isOk = cashOk,
                    bn = bn
                )
            }
            if (bsStock != null) {
                ReconciliationCheckLine(
                    label = if (bn) "স্টক সামারি বনাম BS ক্লোজিং স্টক" else "Stock Summary vs BS Closing Stock",
                    diff = stockDiff,
                    isOk = stockOk,
                    bn = bn,
                    diffLabel = if (!stockOk) (if (bn) "রাউন্ডিং" else "Rounding") else null
                )
            }
        }
    }
}

@Composable
private fun ReconciliationCheckLine(
    label: String,
    diff: Double,
    isOk: Boolean,
    bn: Boolean,
    diffLabel: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        ReconciliationStatusBadge(
            label = if (isOk) "OK" else (diffLabel ?: (if (bn) "পার্থক্য" else "Diff")),
            isOk = isOk,
            diffText = if (isOk) "Δ 0.00" else "Δ ${Formatters.money(diff)}"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArchiveSummaryTotalsCard(
    title: String,
    subtitle: String? = null,
    metrics: List<ArchiveSummaryMetric>,
    badgeLabel: String? = null,
    badgeOk: Boolean = true,
    badgeDiffText: String? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = FirozaCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!badgeLabel.isNullOrBlank()) {
                    ReconciliationStatusBadge(
                        label = badgeLabel,
                        isOk = badgeOk,
                        diffText = badgeDiffText
                    )
                }
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                metrics.forEach { m ->
                    Column(modifier = Modifier.padding(end = 4.dp)) {
                        Text(
                            text = m.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = m.value,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = m.color ?: MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArchiveDateRangeFilterBar(
    fromDate: String,
    toDate: String,
    onFromChange: (String) -> Unit,
    onToChange: (String) -> Unit,
    onClear: () -> Unit,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = FirozaCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FirozaResponsivePair(
                minTwoColumnWidth = 260.dp,
                spacing = 8.dp,
                first = { mod ->
                    DateInputField(
                        value = fromDate,
                        onValueChange = onFromChange,
                        label = if (bn) "তারিখ থেকে" else "From Date",
                        modifier = mod.testTag("archive_from_date_input")
                    )
                },
                second = { mod ->
                    DateInputField(
                        value = toDate,
                        onValueChange = onToChange,
                        label = if (bn) "তারিখ পর্যন্ত" else "To Date",
                        modifier = mod.testTag("archive_to_date_input")
                    )
                }
            )
            if (fromDate.isNotBlank() || toDate.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onClear,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("archive_clear_dates_btn")
                    ) {
                        androidx.compose.material3.Icon(Icons.Default.Close, contentDescription = null)
                        Text(if (bn) "তারিখ মুছুন" else "Clear Dates")
                    }
                }
            }
        }
    }
}

@Composable
fun ReconciliationMetricCard(row: TroyeeReconciliationRow, bn: Boolean) {
    val semantic = LocalSemanticColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = reconciliationLabel(row.metric, bn),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (bn) "মোট রেকর্ড" else "Count"}: ${row.countVal.toLong()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = Formatters.money(row.amountVal),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = semantic.success
            )
        }
    }
}

@Composable
fun ArchiveInvoiceDetailDialog(
    title: String,
    subtitle: String,
    loading: Boolean,
    error: String?,
    items: List<TroyeeInvoiceItemRow>,
    bn: Boolean,
    onViewVoucher: (() -> Unit)? = null,
    onPrint: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            when {
                loading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
                error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                items.isEmpty() -> Text(if (bn) "কোনো আইটেম পাওয়া যায়নি।" else "No line items found.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items, key = { it.id }) { line ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    line.productName,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                )
                                Text(
                                    Formatters.money(line.lineTotal),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text(
                                text = "${line.qty} ${line.unit ?: "pcs"} × ${Formatters.money(line.rate)}" +
                                    (if (line.bonusQty > 0) " (+${line.bonusQty} bonus)" else "") +
                                    (if (line.vatAmount > 0.0) " · VAT ${Formatters.money(line.vatAmount)}" else "") +
                                    (if (line.otherLessAmount > 0.0) " · Less ${Formatters.money(line.otherLessAmount)}" else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onViewVoucher != null) {
                    TextButton(onClick = onViewVoucher, modifier = Modifier.testTag("archive_invoice_view_voucher_btn")) {
                        Text(if (bn) "ভাউচার" else "Voucher")
                    }
                }
                if (onPrint != null && items.isNotEmpty()) {
                    TextButton(onClick = onPrint, modifier = Modifier.testTag("archive_invoice_print_btn")) {
                        Text(if (bn) "PDF / প্রিন্ট" else "PDF / Print")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (bn) "বন্ধ করুন" else "Close") }
        }
    )
}

@Composable
fun ArchiveVoucherDetailDialog(
    title: String,
    subtitle: String,
    loading: Boolean,
    error: String?,
    lines: List<TroyeeVoucherLineRow>,
    bn: Boolean,
    onPrint: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val totalDr = lines.sumOf { it.debit }
    val totalCr = lines.sumOf { it.credit }
    val diff = abs(totalDr - totalCr)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lines.isNotEmpty()) {
                        ReconciliationStatusBadge(
                            label = if (diff < 0.01) "Dr=Cr" else (if (bn) "পার্থক্য" else "Diff"),
                            isOk = diff < 0.01,
                            diffText = if (diff >= 0.01) "Δ ${Formatters.money(diff)}" else null
                        )
                    }
                }
            }
        },
        text = {
            when {
                loading -> Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) { CircularProgressIndicator() }
                error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                lines.isEmpty() -> Text(if (bn) "কোনো ভাউচার লাইন পাওয়া যায়নি।" else "No voucher lines found.")
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(lines, key = { it.id }) { line ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(line.ledgerName, fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Dr: ${Formatters.money(line.debit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (line.debit > 0.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Cr: ${Formatters.money(line.credit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (line.credit > 0.0) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                    item(key = "voucher_totals") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${if (bn) "মোট Dr" else "Total Dr"}: ${Formatters.money(totalDr)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "${if (bn) "মোট Cr" else "Total Cr"}: ${Formatters.money(totalCr)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.success
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (onPrint != null && lines.isNotEmpty()) {
                TextButton(onClick = onPrint, modifier = Modifier.testTag("archive_voucher_print_btn")) {
                    Text(if (bn) "PDF / প্রিন্ট" else "PDF / Print")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (bn) "বন্ধ করুন" else "Close") }
        }
    )
}
