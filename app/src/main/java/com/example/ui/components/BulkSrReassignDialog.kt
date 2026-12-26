package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.UserEntity
import com.example.data.remote.SupabaseSchema
import com.example.domain.RetailerBalanceRow
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.util.Formatters

/**
 * Admin tool to reassign imported ('itel-owner-0001' / "itel Opening Import")
 * or any filtered retailers to an active field salesman in bulk.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkSrReassignDialog(
    retailers: List<RetailerBalanceRow>,
    salesmen: List<UserEntity>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirmAssign: (retailerIds: List<String>, targetSalesmanId: String, reason: String, reassignOpeningBalances: Boolean) -> Unit
) {
    val bn = LocalAppLang.current == AppLang.BN
    var importedOnly by remember { mutableStateOf(true) }
    var reassignOpening by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var targetSalesmanId by remember(salesmen) { mutableStateOf(salesmen.firstOrNull()?.id ?: "") }
    var reason by remember { mutableStateOf(if (bn) "বাল্ক SR অ্যাসাইনমেন্ট" else "Bulk SR reassignment") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    val smNameById = remember(salesmen) { salesmen.associate { it.id to it.fullName } }

    fun displayOwner(r: RetailerBalanceRow): String = when {
        r.salesmanId == SupabaseSchema.TROYEE_FALLBACK_OWNER_ID -> "itel Opening Import"
        smNameById[r.salesmanId] != null -> smNameById[r.salesmanId]!!
        else -> r.assignedSalesmen.firstOrNull { it.salesmanId == r.salesmanId }?.salesmanName ?: r.salesmanId
    }

    val filtered = remember(retailers, importedOnly, search, smNameById) {
        val q = search.trim().lowercase()
        retailers.filter { r ->
            val matchImported = !importedOnly ||
                r.salesmanId == SupabaseSchema.TROYEE_FALLBACK_OWNER_ID ||
                displayOwner(r).contains("itel Opening", ignoreCase = true)
            val matchSearch = q.isEmpty() ||
                r.name.lowercase().contains(q) ||
                (r.phone ?: "").lowercase().contains(q) ||
                (r.address ?: "").lowercase().contains(q)
            matchImported && matchSearch
        }
    }

    val selectedTargetName = remember(salesmen, targetSalesmanId) {
        salesmen.firstOrNull { it.id == targetSalesmanId }?.fullName ?: ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (bn) "বাল্ক SR অ্যাসাইনমেন্ট" else "Bulk SR Assignment",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (salesmen.isEmpty()) {
                    Text(
                        text = if (bn) {
                            "কোনো সক্রিয় সেলসম্যান পাওয়া যায়নি। প্রথমে সেলসম্যান তৈরি করুন।"
                        } else {
                            "No active salesmen found. Create a salesman account first."
                        },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    FirozaEntityDropdown(
                        label = if (bn) "টার্গেট সক্রিয় SR" else "Target Active SR",
                        selectedText = selectedTargetName,
                        items = salesmen,
                        itemLabel = { it.fullName },
                        itemSubLabel = { it.phone ?: it.email },
                        isSelected = { it.id == targetSalesmanId },
                        onSelect = { targetSalesmanId = it.id },
                        modifier = Modifier.fillMaxWidth().testTag("bulk_sr_target_dropdown")
                    )
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text(if (bn) "দোকান/ফোন খুঁজুন" else "Search retailer/phone") },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = importedOnly,
                        onClick = { importedOnly = !importedOnly },
                        label = { Text(if (bn) "ইমপোর্টেড (itel Opening)" else "Imported Only", maxLines = 1) }
                    )
                    FilterChip(
                        selected = filtered.isNotEmpty() && filtered.all { it.id in selectedIds },
                        onClick = {
                            selectedIds = if (filtered.all { it.id in selectedIds }) {
                                selectedIds - filtered.map { it.id }.toSet()
                            } else {
                                selectedIds + filtered.map { it.id }.toSet()
                            }
                        },
                        label = { Text(if (bn) "সব নির্বাচন (${filtered.size})" else "Select All (${filtered.size})", maxLines = 1) }
                    )
                    if (selectedIds.isNotEmpty()) {
                        FilterChip(
                            selected = false,
                            onClick = { selectedIds = emptySet() },
                            label = { Text(if (bn) "ক্লিয়ার" else "Clear", maxLines = 1) }
                        )
                    }
                }

                Text(
                    text = if (bn) "নির্বাচিত: ${selectedIds.size} টি রিটেইলার" else "Selected: ${selectedIds.size} retailers",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.id }) { r ->
                        val checked = r.id in selectedIds
                        Surface(
                            shape = FirozaCardShape,
                            color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                1.dp,
                                if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedIds = if (checked) selectedIds - r.id else selectedIds + r.id
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isOn ->
                                        selectedIds = if (isOn) selectedIds + r.id else selectedIds - r.id
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${displayOwner(r)} · ${if (bn) "বাকি" else "Due"}: ${Formatters.money(r.due)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().clickable { reassignOpening = !reassignOpening },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = reassignOpening, onCheckedChange = { reassignOpening = it })
                    Text(
                        text = if (bn) "ওপেনিং বাকিও (tr-open-*) এই SR-এ স্থানান্তর করুন" else "Also attribute opening balance (tr-open-*) to this SR",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(if (bn) "কারণ / নোট" else "Reason / Note") },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmAssign(selectedIds.toList(), targetSalesmanId, reason, reassignOpening) },
                enabled = !busy && selectedIds.isNotEmpty() && targetSalesmanId.isNotBlank(),
                shape = FirozaButtonShape,
                modifier = Modifier.heightIn(min = 48.dp).testTag("bulk_sr_confirm_btn")
            ) {
                Text(if (bn) "অ্যাসাইন করুন (${selectedIds.size})" else "Assign (${selectedIds.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (bn) "বাতিল" else "Cancel")
            }
        }
    )
}
