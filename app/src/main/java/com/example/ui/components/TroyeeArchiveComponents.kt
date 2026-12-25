package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TroyeeInvoiceItemRow
import com.example.domain.TroyeeReconciliationRow
import com.example.domain.TroyeeVoucherLineRow
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters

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
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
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
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (bn) "বন্ধ করুন" else "Close") }
        }
    )
}
