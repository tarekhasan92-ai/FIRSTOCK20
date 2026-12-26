package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TroyeeInvoiceItemRow
import com.example.domain.TroyeePurchaseInvoiceRow
import com.example.domain.TroyeeReceivableRow
import com.example.domain.TroyeeSalesInvoiceRow
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters

@Composable
fun CustomerHistoryDrilldownDialog(
    customerName: String,
    summarySubtitle: String,
    loading: Boolean,
    error: String?,
    salesInvoices: List<TroyeeSalesInvoiceRow>,
    receivables: List<TroyeeReceivableRow>,
    bn: Boolean,
    onOpenSalesInvoice: (TroyeeSalesInvoiceRow) -> Unit,
    onDismiss: () -> Unit,
    cashBookEntries: List<com.example.domain.TroyeeCashBookRow> = emptyList(),
    unifiedStatement: com.example.domain.UnifiedCustomerStatement? = null
) {
    val semantic = LocalSemanticColors.current
    val hasStatement = unifiedStatement != null
    var tab by remember(hasStatement) { mutableIntStateOf(if (hasStatement) 0 else 1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(customerName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    summarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (unifiedStatement != null) {
                    androidx.compose.material3.Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (bn) "ওপেনিং ব্যালেন্স" else "Opening",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    Formatters.money(unifiedStatement.openingBalanceDr),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (bn) "মোট বিক্রি / ডেবিট" else "Total Debit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    Formatters.money(unifiedStatement.historicalDebit + unifiedStatement.liveSalesDebit),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (bn) "মোট জমা / ক্রেডিট" else "Total Credit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    Formatters.money(unifiedStatement.historicalCredit + unifiedStatement.livePaymentsCredit),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = semantic.success
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (bn) "বর্তমান নিট ব্যালেন্স" else "Current Balance",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val net = unifiedStatement.authoritativeCurrentBalanceDr
                                val suffix = if (net >= 0.0) " Dr" else " Cr"
                                Text(
                                    Formatters.money(kotlin.math.abs(net)) + suffix,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (net > 0.005) MaterialTheme.colorScheme.error else semantic.success
                                )
                            }
                        }
                    }
                }
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasStatement) {
                        item {
                            FilterChip(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                label = { Text(if (bn) "পূর্ণ বিবরণী (${unifiedStatement?.lines?.size ?: 0})" else "Statement (${unifiedStatement?.lines?.size ?: 0})") }
                            )
                        }
                    }
                    item {
                        FilterChip(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            label = { Text(if (bn) "ইনভয়েস (${salesInvoices.size})" else "Invoices (${salesInvoices.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = tab == 2,
                            onClick = { tab = 2 },
                            label = { Text(if (bn) "বাকি বিল (${receivables.size})" else "Bills (${receivables.size})") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = tab == 3,
                            onClick = { tab = 3 },
                            label = { Text(if (bn) "ক্যাশ/জমা (${cashBookEntries.size})" else "Cash (${cashBookEntries.size})") }
                        )
                    }
                }
                when {
                    loading -> Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.Center
                    ) { CircularProgressIndicator() }
                    error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                    tab == 0 && unifiedStatement != null -> {
                        if (unifiedStatement.lines.isEmpty()) {
                            Text(if (bn) "কোনো লেনদেন পাওয়া যায়নি।" else "No transactions found.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(unifiedStatement.lines, key = { it.id }) { line ->
                                    val clickableInv = line.linkedSalesInvoice
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(
                                                if (clickableInv != null) {
                                                    Modifier.clickable { onOpenSalesInvoice(clickableInv) }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                line.title,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (line.debit > 0.005) {
                                                Text(
                                                    "Dr ${Formatters.money(line.debit)}",
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            } else {
                                                Text(
                                                    "Cr ${Formatters.money(line.credit)}",
                                                    fontWeight = FontWeight.Bold,
                                                    color = semantic.success,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            val tag = if (line.source == com.example.domain.StatementSource.LIVE) {
                                                if (bn) "লাইভ" else "LIVE"
                                            } else {
                                                line.refNo
                                            }
                                            Text(
                                                listOf(line.date, tag, line.subtitle).filter { it.isNotBlank() }.joinToString(" · "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val bal = line.runningBalanceDr
                                            Text(
                                                "Bal ${Formatters.money(kotlin.math.abs(bal))}${if (bal >= 0) " Dr" else " Cr"}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        HorizontalDivider(
                                            modifier = Modifier.padding(top = 6.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    tab == 1 -> {
                        if (salesInvoices.isEmpty()) {
                            Text(if (bn) "কোনো বিক্রয় ইনভয়েস পাওয়া যায়নি।" else "No sales invoices found.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(salesInvoices, key = { it.id }) { inv ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenSalesInvoice(inv) }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("#${inv.invoiceNo}", fontWeight = FontWeight.SemiBold)
                                            Text(
                                                Formatters.money(inv.totalAmount),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            "${inv.invoiceDate ?: "-"} · ${inv.totalQty} pcs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(top = 6.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    tab == 2 -> {
                        if (receivables.isEmpty()) {
                            Text(if (bn) "কোনো রিসিভেবল এন্ট্রি পাওয়া যায়নি।" else "No receivable entries found.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(receivables, key = { it.id }) { r ->
                                    val isDr = r.debit > 0.0
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                listOfNotNull(r.billDate, r.billNo?.let { "Bill #$it" }).joinToString(" · ").ifBlank { "-" },
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Text(
                                                "${if (isDr) "Dr " else "Cr "}${Formatters.money(if (isDr) r.debit else r.credit)}",
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDr) MaterialTheme.colorScheme.error else semantic.success,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        val sub = listOfNotNull(
                                            r.voucherNo?.let { "V #$it" },
                                            r.overdueDays?.takeIf { it > 0 }?.let { "${it}d overdue" },
                                            if (r.receiptDateWasSentinel) (if (bn) "রিসিপ্ট ডেট নেই" else "No rcpt date") else null
                                        ).joinToString(" · ")
                                        if (sub.isNotBlank()) {
                                            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        HorizontalDivider(
                                            modifier = Modifier.padding(top = 6.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (cashBookEntries.isEmpty()) {
                            Text(if (bn) "কোনো ক্যাশ/ব্যাংক জমা পাওয়া যায়নি।" else "No cash/bank entries found.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(cashBookEntries, key = { it.id }) { cb ->
                                    val isReceipt = cb.debit >= cb.credit
                                    val amt = if (isReceipt) cb.debit else cb.credit
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                listOfNotNull(cb.entryDate, cb.voucherType).joinToString(" · ").ifBlank { "-" },
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            Text(
                                                "${if (isReceipt) "Cr " else "Dr "}${Formatters.money(amt)}",
                                                fontWeight = FontWeight.Bold,
                                                color = if (isReceipt) semantic.success else MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        Text(
                                            listOfNotNull(cb.accountName, cb.voucherNo?.let { "V#$it" }).joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(top = 6.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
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
fun SupplierHistoryDrilldownDialog(
    supplierName: String,
    summarySubtitle: String,
    loading: Boolean,
    error: String?,
    purchaseInvoices: List<TroyeePurchaseInvoiceRow>,
    salesInvoicesAsParty: List<TroyeeSalesInvoiceRow>,
    bn: Boolean,
    onOpenPurchaseInvoice: (TroyeePurchaseInvoiceRow) -> Unit,
    onOpenSalesInvoice: (TroyeeSalesInvoiceRow) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    var tab by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(supplierName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    summarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        label = { Text(if (bn) "ক্রয় (${purchaseInvoices.size})" else "Purchases (${purchaseInvoices.size})") }
                    )
                    if (salesInvoicesAsParty.isNotEmpty()) {
                        FilterChip(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            label = { Text(if (bn) "সেলস পার্টি (${salesInvoicesAsParty.size})" else "As Sales (${salesInvoicesAsParty.size})") }
                        )
                    }
                }
                when {
                    loading -> Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.Center
                    ) { CircularProgressIndicator() }
                    error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                    tab == 0 -> {
                        if (purchaseInvoices.isEmpty()) {
                            Text(if (bn) "কোনো ক্রয় ইনভয়েস পাওয়া যায়নি।" else "No purchase invoices found.")
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(purchaseInvoices, key = { it.id }) { inv ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenPurchaseInvoice(inv) }
                                            .padding(vertical = 4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("#${inv.invoiceNo}", fontWeight = FontWeight.SemiBold)
                                            Text(
                                                Formatters.money(inv.totalAmount),
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.warning
                                            )
                                        }
                                        Text(
                                            "${inv.invoiceDate ?: "-"} · ${inv.totalQty} pcs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        HorizontalDivider(
                                            modifier = Modifier.padding(top = 6.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(salesInvoicesAsParty, key = { it.id }) { inv ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenSalesInvoice(inv) }
                                        .padding(vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("#${inv.invoiceNo}", fontWeight = FontWeight.SemiBold)
                                        Text(
                                            Formatters.money(inv.totalAmount),
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        "${inv.invoiceDate ?: "-"} · ${inv.totalQty} pcs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(top = 6.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                            }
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
fun ProductMovementDrilldownDialog(
    productName: String,
    summarySubtitle: String,
    loading: Boolean,
    error: String?,
    salesLines: List<TroyeeInvoiceItemRow>,
    purchaseLines: List<TroyeeInvoiceItemRow>,
    bn: Boolean,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    var tab by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(productName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    summarySubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        label = { Text(if (bn) "বিক্রয় (${salesLines.size})" else "Sales (${salesLines.size})") }
                    )
                    FilterChip(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        label = { Text(if (bn) "ক্রয় (${purchaseLines.size})" else "Purchases (${purchaseLines.size})") }
                    )
                }
                val activeList = if (tab == 0) salesLines else purchaseLines
                when {
                    loading -> Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.Center
                    ) { CircularProgressIndicator() }
                    error != null -> Text(error, color = MaterialTheme.colorScheme.error)
                    activeList.isEmpty() -> Text(if (bn) "কোনো মুভমেন্ট পাওয়া যায়নি।" else "No movements found.")
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(activeList, key = { it.id }) { line ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        line.partyName ?: "#${line.invoiceNo}",
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                                    )
                                    Text(
                                        Formatters.money(line.lineTotal),
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (tab == 0) MaterialTheme.colorScheme.primary else semantic.warning
                                    )
                                }
                                Text(
                                    text = listOfNotNull(
                                        line.invoiceDate,
                                        "#${line.invoiceNo}",
                                        "${line.qty} ${line.unit ?: "pcs"} × ${Formatters.money(line.rate)}"
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(top = 6.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            }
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
