package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.DualRolePartyLink
import com.example.domain.LiveVoucherLine
import com.example.domain.LiveVoucherRecord
import com.example.domain.LiveVoucherType
import com.example.domain.PartyRoleType
import com.example.domain.TradeAdjustmentEntry
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import java.util.UUID
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveAccountingTabView(
    vouchers: List<LiveVoucherRecord>,
    adjustments: List<TradeAdjustmentEntry>,
    dualRoleParties: List<DualRolePartyLink>,
    bn: Boolean,
    syncing: Boolean = false,
    onSyncCloud: (() -> Unit)? = null,
    onOpenNewVoucher: () -> Unit,
    onEditVoucher: (LiveVoucherRecord) -> Unit = {},
    onOpenNewAdjustment: () -> Unit,
    onToggleVoidVoucher: (LiveVoucherRecord) -> Unit,
    onPrintVoucher: (LiveVoucherRecord) -> Unit,
    onDeleteAdjustment: (TradeAdjustmentEntry) -> Unit
) {
    val semantic = LocalSemanticColors.current
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<LiveVoucherType?>(null) }

    val filteredVouchers = remember(vouchers, searchQuery, typeFilter) {
        val q = searchQuery.trim().lowercase()
        vouchers.filter { v ->
            val matchType = typeFilter == null || v.voucherType == typeFilter
            val matchSearch = q.isEmpty() ||
                v.voucherNo.lowercase().contains(q) ||
                v.narration.lowercase().contains(q) ||
                v.voucherDate.contains(q) ||
                v.lines.any { it.ledgerName.lowercase().contains(q) }
            matchType && matchSearch
        }
    }
    val activeVouchers = remember(vouchers) { vouchers.filterNot { it.voided } }
    val totalVoucherAmt = remember(activeVouchers) { activeVouchers.sumOf { it.totalDebit } }
    val totalBonusQty = remember(adjustments) { adjustments.sumOf { it.bonusQty } }
    val totalOtherLess = remember(adjustments) { adjustments.sumOf { it.otherLessAmount } }
    val totalContra = remember(adjustments) { adjustments.sumOf { it.contraAmount } }
    val ledgerImpact = remember(activeVouchers) {
        val m = linkedMapOf<String, Double>()
        activeVouchers.forEach { v ->
            v.lines.forEach { l -> m[l.ledgerName] = (m[l.ledgerName] ?: 0.0) + (l.debit - l.credit) }
        }
        m.entries.filter { abs(it.value) >= 0.01 }.sortedByDescending { abs(it.value) }.take(6)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Action Bar
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onOpenNewVoucher,
                shape = FirozaButtonShape,
                modifier = Modifier.heightIn(min = 48.dp).testTag("live_voucher_new_btn")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (bn) "নতুন ডাবল-এন্ট্রি ভাউচার" else "New Double-Entry Voucher")
            }
            OutlinedButton(
                onClick = onOpenNewAdjustment,
                shape = FirozaButtonShape,
                modifier = Modifier.heightIn(min = 48.dp).testTag("trade_adjustment_new_btn")
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (bn) "বোনাস / ছাড় / ডুয়াল পার্টি" else "Bonus / Less / Dual-Role")
            }
            if (onSyncCloud != null) {
                OutlinedButton(
                    onClick = onSyncCloud,
                    enabled = !syncing,
                    shape = FirozaButtonShape,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("live_voucher_sync_btn")
                ) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (syncing) (if (bn) "সিঙ্ক হচ্ছে..." else "Syncing...") else (if (bn) "ক্লাউড সিঙ্ক" else "Sync Cloud"))
                }
            }
        }

        // Summary KPI Card
        ArchiveSummaryTotalsCard(
            title = if (bn) "লাইভ ডাবল-এন্ট্রি ও এডজাস্টমেন্ট সারাংশ" else "Live Vouchers & Trade Adjustments",
            subtitle = if (bn) {
                "রিয়েল-টাইম সেলস মোট থেকে আলাদা রাখা হয়েছে (ডাবল-কাউন্টিং মুক্ত)"
            } else {
                "Isolated from Room live sales totals (zero double-counting)"
            },
            metrics = listOf(
                ArchiveSummaryMetric(if (bn) "সক্রিয় ভাউচার" else "Vouchers", activeVouchers.size.toString(), MaterialTheme.colorScheme.primary),
                ArchiveSummaryMetric(if (bn) "মোট Dr=Cr" else "Total Dr=Cr", Formatters.money(totalVoucherAmt), semantic.success),
                ArchiveSummaryMetric(if (bn) "বোনাস qty" else "Bonus Qty", "$totalBonusQty pcs"),
                ArchiveSummaryMetric("Other Less", Formatters.money(totalOtherLess), semantic.warning),
                ArchiveSummaryMetric(if (bn) "ডুয়াল কন্ট্রা" else "Dual Contra", Formatters.money(totalContra))
            )
        )

        // Dual-Role Parties Card
        if (dualRoleParties.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = FirozaCardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (bn) "ডুয়াল-রোল পার্টি (ক্রেতা ও সাপ্লায়ার)" else "Dual-Role Parties (Buyer & Supplier)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    dualRoleParties.forEach { d ->
                        Surface(
                            shape = FirozaCardShape,
                            color = semantic.warningContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(d.partyName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = semantic.warning)
                                    if (d.salesCountHint > 0) {
                                        StatusPill(
                                            text = if (bn) "সেলস: ${d.salesCountHint}" else "Sales: ${d.salesCountHint}",
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                                if (d.note.isNotBlank()) {
                                    Text(d.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Ledger Net Impact Card
        if (ledgerImpact.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = FirozaCardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (bn) "লাইভ লেজার নেট প্রভাব (ট্রায়াল ব্যালেন্স সামারি)" else "Live Ledger Net Impact",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    ledgerImpact.forEach { (ledger, delta) ->
                        val isDr = delta >= 0
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(ledger, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(
                                "${Formatters.money(abs(delta))} ${if (isDr) "Dr" else "Cr"}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDr) MaterialTheme.colorScheme.primary else semantic.success
                            )
                        }
                    }
                }
            }
        }

        // Search & Voucher Type Filters
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            label = { Text(if (bn) "ভাউচার নম্বর, তারিখ বা লেজার খুঁজুন" else "Search voucher no, date or ledger") },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            modifier = Modifier.fillMaxWidth().testTag("live_voucher_search_input")
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = typeFilter == null,
                onClick = { typeFilter = null },
                label = { Text(if (bn) "সব (${vouchers.size})" else "All (${vouchers.size})") }
            )
            LiveVoucherType.entries.forEach { vt ->
                FilterChip(
                    selected = typeFilter == vt,
                    onClick = { typeFilter = vt },
                    label = { Text(if (bn) vt.bnLabel else vt.enLabel) }
                )
            }
        }

        // Live Vouchers List
        Text(
            text = if (bn) "লাইভ ডাবল-এন্ট্রি ভাউচার (${filteredVouchers.size})" else "Live Double-Entry Vouchers (${filteredVouchers.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (filteredVouchers.isEmpty()) {
            EmptyStateBanner(
                message = if (bn) {
                    "কোনো মিলিত ভাউচার পাওয়া যায়নি।"
                } else {
                    "No matching live vouchers found."
                }
            )
        } else {
            filteredVouchers.forEach { v ->
                val balanced = abs(v.totalDebit - v.totalCredit) < 0.01
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = FirozaCardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (v.voided) MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "#${v.voucherNo} · ${if (bn) v.voucherType.bnLabel else v.voucherType.enLabel}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = if (v.voided) TextDecoration.LineThrough else TextDecoration.None
                                )
                                Text(
                                    text = "${v.voucherDate}${if (v.narration.isNotBlank()) " · ${v.narration}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = Formatters.money(v.totalDebit),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (v.voided) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                            )
                        }
                        v.lines.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = line.ledgerName,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (line.debit > 0) "Dr ${Formatters.money(line.debit)}" else "Cr ${Formatters.money(line.credit)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = if (line.debit > 0) MaterialTheme.colorScheme.primary else semantic.success
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = if (v.voided) (if (bn) "বাতিল" else "Voided")
                                    else if (balanced) (if (bn) "Dr=Cr মিলেছে" else "Balanced")
                                    else (if (bn) "অমিল" else "Unbalanced"),
                                    containerColor = when {
                                        v.voided -> MaterialTheme.colorScheme.errorContainer
                                        balanced -> semantic.successContainer
                                        else -> semantic.warningContainer
                                    },
                                    contentColor = when {
                                        v.voided -> MaterialTheme.colorScheme.error
                                        balanced -> semantic.success
                                        else -> semantic.warning
                                    }
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onEditVoucher(v) },
                                    modifier = Modifier.testTag("live_voucher_edit_${v.id}")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = if (bn) "সম্পাদনা" else "Edit")
                                }
                                IconButton(
                                    onClick = { onPrintVoucher(v) },
                                    modifier = Modifier.testTag("live_voucher_print_${v.id}")
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = if (bn) "প্রিন্ট/PDF" else "Print/PDF")
                                }
                                IconButton(
                                    onClick = { onToggleVoidVoucher(v) },
                                    modifier = Modifier.testTag("live_voucher_void_${v.id}")
                                ) {
                                    Icon(
                                        imageVector = if (v.voided) Icons.Default.Undo else Icons.Default.Delete,
                                        contentDescription = if (v.voided) (if (bn) "পুনরুদ্ধার" else "Restore") else (if (bn) "বাতিল" else "Void"),
                                        tint = if (v.voided) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Trade Adjustments List
        Text(
            text = if (bn) "বোনাস, other_less ও ডুয়াল-রোল এডজাস্টমেন্ট (${adjustments.size})" else "Bonus, other_less & Dual-Role Adjustments (${adjustments.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (adjustments.isEmpty()) {
            EmptyStateBanner(
                message = if (bn) {
                    "কোনো বোনাস, other_less বা ডুয়াল-রোল এডজাস্টমেন্ট এখনো যোগ করা হয়নি।"
                } else {
                    "No bonus qty, other_less, or dual-role settlements recorded yet."
                }
            )
        } else {
            adjustments.forEach { a ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = FirozaCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(a.partyName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = listOfNotNull(
                                    a.date,
                                    a.invoiceRef.takeIf { it.isNotBlank() }?.let { "#$it" },
                                    if (bn) a.roleType.bnLabel else a.roleType.enLabel
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (a.bonusQty > 0) {
                                    StatusPill(
                                        text = "${if (bn) "বোনাস" else "Bonus"}: ${a.bonusQty} pcs",
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                                if (a.otherLessAmount > 0.0) {
                                    StatusPill(
                                        text = "Other Less: ${Formatters.money(a.otherLessAmount)}",
                                        containerColor = semantic.warningContainer,
                                        contentColor = semantic.warning
                                    )
                                }
                                if (a.contraAmount > 0.0) {
                                    StatusPill(
                                        text = "${if (bn) "কন্ট্রা" else "Contra"}: ${Formatters.money(a.contraAmount)}",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            if (a.note.isNotBlank()) {
                                Text(a.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(
                            onClick = { onDeleteAdjustment(a) },
                            modifier = Modifier.testTag("adjustment_delete_${a.id}")
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = if (bn) "মুছুন" else "Delete", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

private class EditableVoucherLine(
    val id: String = UUID.randomUUID().toString(),
    ledger: String = "",
    debit: String = "",
    credit: String = ""
) {
    var ledger by mutableStateOf(ledger)
    var debit by mutableStateOf(debit)
    var credit by mutableStateOf(credit)
}

@Composable
fun LiveVoucherDialog(
    ledgerSuggestions: List<String>,
    bn: Boolean,
    initialVoucher: LiveVoucherRecord? = null,
    onDismiss: () -> Unit,
    onSave: (LiveVoucherType, String, String, List<LiveVoucherLine>) -> String?
) {
    val semantic = LocalSemanticColors.current
    var voucherType by remember(initialVoucher) { mutableStateOf(initialVoucher?.voucherType ?: LiveVoucherType.JOURNAL) }
    var voucherDate by remember(initialVoucher) { mutableStateOf(initialVoucher?.voucherDate ?: Formatters.todayIsoDhaka()) }
    var narration by remember(initialVoucher) { mutableStateOf(initialVoucher?.narration ?: "") }
    var activeLineIndex by remember { mutableStateOf(0) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val lines = remember(initialVoucher) {
        val seed = initialVoucher?.lines?.map {
            EditableVoucherLine(
                id = it.id,
                ledger = it.ledgerName,
                debit = if (it.debit > 0.0) Formatters.moneyInput(it.debit) else "",
                credit = if (it.credit > 0.0) Formatters.moneyInput(it.credit) else ""
            )
        }?.takeIf { it.size >= 2 } ?: listOf(EditableVoucherLine(), EditableVoucherLine())
        mutableStateListOf<EditableVoucherLine>().apply { addAll(seed) }
    }

    val totalDr = lines.sumOf { it.debit.toDoubleOrNull() ?: 0.0 }
    val totalCr = lines.sumOf { it.credit.toDoubleOrNull() ?: 0.0 }
    val diff = abs(totalDr - totalCr)
    val isBalanced = totalDr > 0.0 && diff < 0.01

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Balance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(if (bn) "নতুন ডাবল-এন্ট্রি ভাউচার" else "New Double-Entry Voucher")
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveVoucherType.entries.forEach { vt ->
                        FilterChip(
                            selected = voucherType == vt,
                            onClick = { voucherType = vt },
                            label = { Text(if (bn) vt.bnLabel else vt.enLabel, maxLines = 1) },
                            modifier = Modifier.testTag("live_vtype_${vt.name.lowercase()}")
                        )
                    }
                }

                DateInputField(
                    value = voucherDate,
                    onValueChange = { voucherDate = it },
                    label = if (bn) "ভাউচারের তারিখ (YYYY-MM-DD)" else "Voucher Date (YYYY-MM-DD)",
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it },
                    label = { Text(if (bn) "বিবরণ / ন্যারেশন" else "Narration / Description") },
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                Text(
                    text = if (bn) "দ্রুত লেজার বেছে নিন (লাইন ${activeLineIndex + 1})" else "Quick Ledger Pick (Line ${activeLineIndex + 1})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ledgerSuggestions.take(16).forEach { name ->
                        FilterChip(
                            selected = lines.getOrNull(activeLineIndex)?.ledger == name,
                            onClick = { lines.getOrNull(activeLineIndex)?.ledger = name },
                            label = { Text(name, maxLines = 1) }
                        )
                    }
                }

                lines.forEachIndexed { idx, row ->
                    Surface(
                        shape = FirozaCardShape,
                        color = if (idx == activeLineIndex) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                        else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (idx == activeLineIndex) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { activeLineIndex = idx },
                                    contentPadding = PaddingValues(horizontal = 4.dp)
                                ) {
                                    Text(if (bn) "লাইন ${idx + 1}" else "Line ${idx + 1}", fontWeight = FontWeight.Bold)
                                }
                                if (lines.size > 2) {
                                    IconButton(
                                        onClick = {
                                            lines.removeAt(idx)
                                            if (activeLineIndex >= lines.size) activeLineIndex = lines.lastIndex
                                        }
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = if (bn) "লাইন মুছুন" else "Remove line", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = row.ledger,
                                onValueChange = {
                                    activeLineIndex = idx
                                    row.ledger = it
                                },
                                label = { Text(if (bn) "লেজার নাম" else "Ledger Name") },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = row.debit,
                                    onValueChange = {
                                        row.debit = it
                                        if (it.toDoubleOrNull() ?: 0.0 > 0.0) row.credit = ""
                                    },
                                    label = { Text("Dr") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = row.credit,
                                    onValueChange = {
                                        row.credit = it
                                        if (it.toDoubleOrNull() ?: 0.0 > 0.0) row.debit = ""
                                    },
                                    label = { Text("Cr") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        lines.add(EditableVoucherLine())
                        activeLineIndex = lines.lastIndex
                    },
                    shape = FirozaButtonShape,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (bn) "আরও লাইন যোগ করুন" else "Add Line")
                }

                Surface(
                    shape = FirozaCardShape,
                    color = if (isBalanced) semantic.successContainer else semantic.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Dr: ${Formatters.money(totalDr)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Text("Cr: ${Formatters.money(totalCr)}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (isBalanced) (if (bn) "Dr=Cr মিলেছে" else "Balanced")
                            else "Δ ${Formatters.money(diff)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isBalanced) semantic.success else semantic.warning
                        )
                    }
                }

                if (errorText != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val mapped = lines.map {
                        LiveVoucherLine(
                            id = it.id,
                            ledgerName = it.ledger.trim(),
                            debit = it.debit.toDoubleOrNull() ?: 0.0,
                            credit = it.credit.toDoubleOrNull() ?: 0.0
                        )
                    }
                    val err = onSave(voucherType, voucherDate, narration, mapped)
                    if (err != null) errorText = err else onDismiss()
                },
                enabled = isBalanced,
                shape = FirozaButtonShape,
                modifier = Modifier.heightIn(min = 48.dp).testTag("live_voucher_save_btn")
            ) {
                Text(if (bn) "সেভ করুন" else "Save Voucher")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (bn) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
fun TradeAdjustmentDialog(
    dualRoleSuggestions: List<String>,
    bn: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        date: String,
        partyName: String,
        invoiceRef: String,
        roleType: PartyRoleType,
        bonusQty: Int,
        otherLessAmount: Double,
        contraAmount: Double,
        note: String
    ) -> String?
) {
    var date by remember { mutableStateOf(Formatters.todayIsoDhaka()) }
    var partyName by remember { mutableStateOf(dualRoleSuggestions.firstOrNull() ?: "") }
    var invoiceRef by remember { mutableStateOf("") }
    var roleType by remember { mutableStateOf(PartyRoleType.DUAL_ROLE) }
    var bonusQtyText by remember { mutableStateOf("") }
    var otherLessText by remember { mutableStateOf("") }
    var contraText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (bn) "বোনাস, other_less ও ডুয়াল পার্টি এন্ট্রি" else "Bonus, other_less & Dual-Role Entry")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DateInputField(
                    value = date,
                    onValueChange = { date = it },
                    label = if (bn) "তারিখ (YYYY-MM-DD)" else "Date (YYYY-MM-DD)",
                    modifier = Modifier.fillMaxWidth()
                )
                if (dualRoleSuggestions.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        dualRoleSuggestions.forEach { name ->
                            FilterChip(
                                selected = partyName == name,
                                onClick = { partyName = name },
                                label = { Text(name, maxLines = 1) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = partyName,
                    onValueChange = { partyName = it },
                    label = { Text(if (bn) "পার্টির নাম *" else "Party Name *") },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PartyRoleType.entries.forEach { rt ->
                        FilterChip(
                            selected = roleType == rt,
                            onClick = { roleType = rt },
                            label = { Text(if (bn) rt.bnLabel else rt.enLabel, maxLines = 1) }
                        )
                    }
                }
                OutlinedTextField(
                    value = invoiceRef,
                    onValueChange = { invoiceRef = it },
                    label = { Text(if (bn) "ইনভয়েস/বিল রেফারেন্স" else "Invoice / Bill Ref") },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = bonusQtyText,
                        onValueChange = { bonusQtyText = it },
                        label = { Text(if (bn) "বোনাস pcs" else "Bonus Qty") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = otherLessText,
                        onValueChange = { otherLessText = it },
                        label = { Text("Other Less") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = contraText,
                    onValueChange = { contraText = it },
                    label = { Text(if (bn) "ডুয়াল-রোল কন্ট্রা / সেটেলমেন্ট" else "Dual-Role Contra / Settlement") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(if (bn) "মন্তব্য" else "Note") },
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorText != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = onSave(
                        date,
                        partyName,
                        invoiceRef,
                        roleType,
                        bonusQtyText.toIntOrNull() ?: 0,
                        otherLessText.toDoubleOrNull() ?: 0.0,
                        contraText.toDoubleOrNull() ?: 0.0,
                        note
                    )
                    if (err != null) errorText = err else onDismiss()
                },
                shape = FirozaButtonShape,
                modifier = Modifier.heightIn(min = 48.dp).testTag("trade_adjustment_save_btn")
            ) {
                Text(if (bn) "সেভ করুন" else "Save Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (bn) "বাতিল" else "Cancel")
            }
        }
    )
}
