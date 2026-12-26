package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.SupplierPaymentEntity
import com.example.domain.BusinessInfo
import com.example.domain.CurrentUser
import com.example.domain.ImeiCheckResult
import com.example.domain.ProductStockRow
import com.example.domain.RecordUpdateValues
import com.example.domain.SupplierBalanceRow
import com.example.domain.SupplierLedgerEntry
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaEntityDropdown
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FirozaFormDialog
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.ImeiScannerPanel
import com.example.ui.components.RecordActionDialog
import com.example.ui.components.RecordActionsInline
import com.example.ui.components.RecordEditKind
import com.example.ui.components.StatCard
import com.example.ui.components.firozaFieldColors
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import com.example.util.PrintAndExport
import kotlinx.coroutines.flow.Flow

@Composable
fun SupplierDuesScreen(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    products: List<ProductStockRow> = emptyList(),
    imeis: List<ImeiUnitEntity> = emptyList(),
    busy: Boolean,
    observeBalances: (fromDate: String, toDate: String) -> Flow<List<SupplierBalanceRow>>,
    observeLedger: (supplier: String, fromDate: String, toDate: String) -> Flow<List<SupplierLedgerEntry>>,
    onPaySupplier: (supplier: String, amount: Double, note: String?, onPaid: (SupplierPaymentEntity) -> Unit) -> Unit,
    onRecordPurchaseReturn: (
        supplier: String,
        productId: String,
        receiptId: String?,
        imei: String?,
        qty: Int,
        creditAmount: Double,
        note: String?
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onManageRecord: (table: String, id: String, action: String, values: RecordUpdateValues?, reason: String) -> Unit,
    onNavigateToProducts: () -> Unit = {},
    onNavigateToPurchase: (String) -> Unit = { onNavigateToProducts() },
    onNavigateToArchive: () -> Unit = {},
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current

    var search by remember { mutableStateOf("") }
    var dueOnly by remember { mutableStateOf(false) }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var expandedSupplier by remember { mutableStateOf<String?>(null) }

    var purchaseReturnSupplier by remember { mutableStateOf<String?>(null) }
    var historySupplier by remember { mutableStateOf<String?>(null) }
    var editPayment by remember { mutableStateOf<SupplierLedgerEntry?>(null) }
    var deletePayment by remember { mutableStateOf<SupplierLedgerEntry?>(null) }

    val balances by remember(fromDate, toDate) {
        observeBalances(fromDate, toDate)
    }.collectAsState(initial = emptyList())

    val filtered = remember(balances, search, dueOnly) {
        val q = search.trim().lowercase()
        balances.filter { b ->
            val matchQ = q.isEmpty() || b.supplier.lowercase().contains(q)
            val matchDue = !dueOnly || b.due > 0.01
            matchQ && matchDue
        }
    }

    val totalPurchases = remember(filtered) { filtered.sumOf { it.purchaseTotal } }
    val totalPaid = remember(filtered) { filtered.sumOf { it.paidTotal } }
    val totalDue = remember(filtered) { filtered.sumOf { it.due } }

    val exceedsDueMsg = str(StrKey.paymentExceedsDue)

    val csvHeaders = listOf(str(StrKey.supplier), str(StrKey.purchases), str(StrKey.paidToSupplier), str(StrKey.supplierDue))
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = PrintAndExport.buildCsvBytes(
                headers = csvHeaders,
                rows = filtered.map {
                    listOf(it.supplier, it.purchaseTotal.toString(), it.paidTotal.toString(), it.due.toString())
                }
            )
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "kpi_header") {
            Column(
                modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(label = str(StrKey.purchases), value = Formatters.money(totalPurchases), modifier = Modifier.weight(1f).fillMaxHeight())
                    StatCard(label = str(StrKey.paidToSupplier), value = Formatters.money(totalPaid), highlightColor = semantic.success, modifier = Modifier.weight(1f).fillMaxHeight())
                }
                StatCard(
                    label = str(StrKey.supplierDue),
                    value = Formatters.money(totalDue),
                    highlightColor = if (totalDue > 0.01) MaterialTheme.colorScheme.error else semantic.success,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item(key = "troyee_supplier_note") {
            val bn = lang == com.example.i18n.AppLang.BN
            Card(
                modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
                shape = FirozaCardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (bn) "ক্লোজিং স্টক ভ্যালুয়েশন সাপ্লায়ার বাকিতে যোগ হয়নি" else "Closing stock valuation is excluded from payables",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (bn) {
                                "৭ জন সাপ্লায়ারের পূর্ণ ক্রয় ইনভয়েস ও মোট Sundry Creditors (৳৬৬,৬১,২৪৫.১০ Cr) দেখতে হিসাব ও লেজার খুলুন।"
                            } else {
                                "Open Accounts & Ledger for all 7 suppliers' purchase invoices and Sundry Creditors (৳6,661,245.10 Cr)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onNavigateToArchive,
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("supplier_open_archive_btn")
                    ) {
                        Text(if (bn) "হিসাব ও লেজার" else "Accounts", maxLines = 1)
                    }
                }
            }
        }

        if (balances.any { it.due > 0.005 }) {
            item(key = "quick_pay_supplier") {
                val dueSuppliers = remember(balances) {
                    balances.filter { it.due > 0.005 }.sortedByDescending { it.due }
                }
                var quickSupName by remember(dueSuppliers) {
                    mutableStateOf(dueSuppliers.firstOrNull()?.supplier ?: "")
                }
                val quickSup = dueSuppliers.find { it.supplier == quickSupName } ?: dueSuppliers.firstOrNull()
                var quickPayAmt by remember(quickSup?.supplier) { mutableStateOf("") }
                var quickPayNote by remember(quickSup?.supplier) { mutableStateOf("") }

                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    FirozaSectionCard(
                        title = str(StrKey.quickPaySupplier),
                        headerAction = quickSup?.let { qs ->
                            {
                                AssistChip(
                                    onClick = { quickPayAmt = Formatters.moneyInput(qs.due) },
                                    label = { Text("${str(StrKey.fullDueChip)} (${Formatters.money(qs.due)})") }
                                )
                            }
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FirozaEntityDropdown(
                                label = str(StrKey.supplier),
                                selectedText = quickSup?.let {
                                    "${it.supplier} · ${str(StrKey.due)}: ${Formatters.money(it.due)}"
                                } ?: "",
                                items = dueSuppliers,
                                itemLabel = { it.supplier },
                                itemSubLabel = {
                                    "${str(StrKey.purchases)}: ${Formatters.money(it.purchaseTotal)} · ${str(StrKey.due)}: ${Formatters.money(it.due)}"
                                },
                                isSelected = { it.supplier == quickSup?.supplier },
                                searchable = dueSuppliers.size > 6,
                                searchFilter = { s, q -> s.supplier.lowercase().contains(q) },
                                leadingIcon = Icons.Default.Store,
                                onSelect = { quickSupName = it.supplier },
                                modifier = Modifier.fillMaxWidth().testTag("supplier_quick_pay_dropdown")
                            )
                            FirozaResponsivePair(
                                minTwoColumnWidth = 280.dp,
                                spacing = 8.dp,
                                first = { mod ->
                                    OutlinedTextField(
                                        value = quickPayAmt,
                                        onValueChange = { quickPayAmt = it },
                                        label = { Text(str(StrKey.amount)) },
                                        singleLine = true,
                                        shape = FirozaFieldShape,
                                        colors = firozaFieldColors(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = mod
                                    )
                                },
                                second = { mod ->
                                    OutlinedTextField(
                                        value = quickPayNote,
                                        onValueChange = { quickPayNote = it },
                                        label = { Text(str(StrKey.note)) },
                                        singleLine = true,
                                        shape = FirozaFieldShape,
                                        colors = firozaFieldColors(),
                                        modifier = mod
                                    )
                                }
                            )
                            FirozaResponsivePair(
                                minTwoColumnWidth = 280.dp,
                                spacing = 8.dp,
                                first = { mod ->
                                    Button(
                                        onClick = {
                                            val target = quickSup ?: return@Button
                                            val amt = quickPayAmt.toDoubleOrNull() ?: 0.0
                                            if (amt <= 0) {
                                                onShowToast("Positive amount required")
                                                return@Button
                                            }
                                            if (amt > target.due + 0.005) {
                                                onShowToast(exceedsDueMsg)
                                                return@Button
                                            }
                                            onPaySupplier(target.supplier, amt, quickPayNote.ifBlank { null }) {
                                                quickPayAmt = ""
                                                quickPayNote = ""
                                            }
                                        },
                                        enabled = !busy && quickSup != null && quickPayAmt.isNotBlank(),
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = mod.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = str(StrKey.paySupplier),
                                            maxLines = 2,
                                            textAlign = TextAlign.Center,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                second = { mod ->
                                    quickSup?.let { qs ->
                                        OutlinedButton(
                                            onClick = { onNavigateToPurchase(qs.supplier) },
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                            modifier = mod.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = str(StrKey.receiveStock),
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        item(key = "filter_bar") {
            Column(
                modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(str(StrKey.searchSupplier)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.weight(1f).testTag("supplier_search_input")
                    )
                    OutlinedButton(
                        onClick = { exportCsvLauncher.launch("firoza_suppliers.csv") },
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.height(56.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = str(StrKey.export))
                    }
                }

                FirozaResponsivePair(
                    minTwoColumnWidth = 300.dp,
                    spacing = 8.dp,
                    first = { mod ->
                        DateInputField(
                            value = fromDate,
                            onValueChange = { fromDate = it },
                            label = str(StrKey.dateFrom),
                            modifier = mod
                        )
                    },
                    second = { mod ->
                        DateInputField(
                            value = toDate,
                            onValueChange = { toDate = it },
                            label = str(StrKey.dateTo),
                            modifier = mod
                        )
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = dueOnly,
                        onClick = { dueOnly = !dueOnly },
                        label = { Text(str(StrKey.dueOnly)) }
                    )
                    OutlinedButton(
                        onClick = onNavigateToProducts,
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(str(StrKey.receiveStock), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty") {
                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    EmptyStateBanner(message = str(StrKey.noSupplierDue))
                }
            }
        } else {
            items(filtered, key = { it.supplier }) { sup ->
                val isExpanded = expandedSupplier == sup.supplier
                var payAmt by remember(sup.supplier) { mutableStateOf("") }
                var payNote by remember(sup.supplier) { mutableStateOf("") }

                Card(
                    modifier = Modifier
                        .widthIn(max = 880.dp)
                        .fillMaxWidth(),
                    shape = FirozaCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
                ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        val isDualRole = remember(sup.supplier) {
                                            sup.supplier.equals("E Samprity BD LTD", ignoreCase = true) ||
                                                com.example.data.local.LiveAccountingStore(context).loadSnapshot().dualRoleParties
                                                    .any { it.partyName.equals(sup.supplier.trim(), ignoreCase = true) }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(sup.supplier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            if (isDualRole) {
                                                com.example.ui.components.StatusPill(
                                                    text = if (lang == com.example.i18n.AppLang.BN) "ডুয়াল-রোল" else "Dual-Role",
                                                    containerColor = semantic.warningContainer,
                                                    contentColor = semantic.warning
                                                )
                                            }
                                        }
                                        Text(
                                            buildString {
                                                append("${str(StrKey.purchases)}: ${Formatters.money(sup.purchaseTotal)} | ${str(StrKey.paid)}: ${Formatters.money(sup.paidTotal)}")
                                                if (sup.returnedTotal > 0.005) {
                                                    append(" | ${str(StrKey.returned)}: ${Formatters.money(sup.returnedTotal)}")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            "${str(StrKey.periodPurchases)}: ${Formatters.money(sup.periodPurchases)} (${sup.receiptCount}) | ${str(StrKey.periodPayments)}: ${Formatters.money(sup.periodPaid)} (${sup.paymentCount})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.money(sup.due),
                                            fontWeight = FontWeight.Bold,
                                            color = if (sup.due > 0.01) MaterialTheme.colorScheme.error else semantic.success
                                        )
                                        Text(str(StrKey.supplierDue), style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { expandedSupplier = if (isExpanded) null else sup.supplier }) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = str(StrKey.ledger)
                                        )
                                    }
                                }

                                if (isExpanded) {
                                    HorizontalDivider()

                                    FirozaResponsivePair(
                                        minTwoColumnWidth = 280.dp,
                                        spacing = 8.dp,
                                        first = { mod ->
                                            OutlinedButton(
                                                onClick = { onNavigateToPurchase(sup.supplier) },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = mod.heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.quickPurchase), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                            }
                                        },
                                        second = { mod ->
                                            if (products.isNotEmpty()) {
                                                OutlinedButton(
                                                    onClick = { purchaseReturnSupplier = sup.supplier },
                                                    shape = FirozaButtonShape,
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                    modifier = mod.heightIn(min = 48.dp).testTag("supplier_return_btn_${sup.supplier}")
                                                ) {
                                                    Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(str(StrKey.purchaseReturn), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                                }
                                            } else {
                                                Spacer(mod)
                                            }
                                        }
                                    )

                                    OutlinedButton(
                                        onClick = { historySupplier = sup.supplier },
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("supplier_full_history_${sup.supplier}")
                                    ) {
                                        Text(
                                            if (lang == com.example.i18n.AppLang.BN) "পূর্ণ ক্রয় ও লেনদেন ইতিহাস দেখুন" else "View Full Purchase & Sales History",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (sup.due > 0.005) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(str(StrKey.paySupplier), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                                            AssistChip(
                                                onClick = {
                                                    payAmt = if (sup.due % 1.0 == 0.0) sup.due.toLong().toString()
                                                    else String.format(java.util.Locale.US, "%.2f", sup.due)
                                                },
                                                label = { Text("${str(StrKey.fullDueChip)} (${Formatters.money(sup.due)})") }
                                            )
                                        }
                                        FirozaResponsivePair(
                                            minTwoColumnWidth = 280.dp,
                                            spacing = 8.dp,
                                            first = { mod ->
                                                OutlinedTextField(
                                                    value = payAmt,
                                                    onValueChange = { payAmt = it },
                                                    label = { Text(str(StrKey.amount)) },
                                                    singleLine = true,
                                                    shape = FirozaFieldShape,
                                                    colors = firozaFieldColors(),
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    modifier = mod.testTag("supplier_pay_amt_${sup.supplier}")
                                                )
                                            },
                                            second = { mod ->
                                                OutlinedTextField(
                                                    value = payNote,
                                                    onValueChange = { payNote = it },
                                                    label = { Text(str(StrKey.note)) },
                                                    singleLine = true,
                                                    shape = FirozaFieldShape,
                                                    colors = firozaFieldColors(),
                                                    modifier = mod
                                                )
                                            }
                                        )
                                        Button(
                                            onClick = {
                                                val amt = payAmt.toDoubleOrNull() ?: 0.0
                                                if (amt <= 0) {
                                                    onShowToast("Positive amount required")
                                                    return@Button
                                                }
                                                if (amt > sup.due + 0.005) {
                                                    onShowToast(exceedsDueMsg)
                                                    return@Button
                                                }
                                                onPaySupplier(sup.supplier, amt, payNote.ifBlank { null }) {
                                                    payAmt = ""
                                                    payNote = ""
                                                }
                                            },
                                            enabled = !busy && payAmt.isNotBlank(),
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("supplier_pay_btn_${sup.supplier}")
                                        ) {
                                            Text(str(StrKey.paySupplier))
                                        }
                                    }

                                    val ledger by remember(sup.supplier, fromDate, toDate) {
                                        observeLedger(sup.supplier, fromDate, toDate)
                                    }.collectAsState(initial = emptyList())

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(str(StrKey.ledger), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    PrintAndExport.shareSupplierLedgerPdf(
                                                        context, lang, businessInfo, sup, ledger
                                                    )
                                                },
                                                shape = FirozaButtonShape,
                                                modifier = Modifier.heightIn(min = 42.dp).testTag("supplier_share_ledger_${sup.supplier}")
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = str(StrKey.sharePdf), modifier = Modifier.size(16.dp))
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    PrintAndExport.printSupplierLedger(
                                                        context, lang, businessInfo, sup, ledger
                                                    )
                                                },
                                                shape = FirozaButtonShape,
                                                modifier = Modifier.heightIn(min = 42.dp).testTag("supplier_print_ledger_${sup.supplier}")
                                            ) {
                                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(str(StrKey.print))
                                            }
                                        }
                                    }

                                    if (ledger.isEmpty()) {
                                        Text(str(StrKey.noData), style = MaterialTheme.typography.bodySmall)
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ledger.forEach { entry ->
                                                Card(
                                                    shape = FirozaCardShape,
                                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                                ) {
                                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(
                                                                    text = when (entry.entryType) {
                                                                        "receipt" -> "${entry.productName ?: str(StrKey.receiveStock)} (x${entry.quantity ?: 0})"
                                                                        "return" -> "${str(StrKey.purchaseReturn)} ${entry.productName?.let { "($it)" }.orEmpty()}"
                                                                        else -> str(StrKey.paySupplier)
                                                                    },
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = if (entry.entryType == "return") semantic.warning else MaterialTheme.colorScheme.onSurface
                                                                )
                                                                Text(
                                                                    Formatters.formatDate(entry.createdAt) +
                                                                        (entry.reference?.let { " · $it" } ?: ""),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            Text(
                                                                text = if (entry.entryType == "return") "-${Formatters.money(entry.amount)}" else Formatters.money(entry.amount),
                                                                fontWeight = FontWeight.Bold,
                                                                color = when (entry.entryType) {
                                                                    "return" -> semantic.warning
                                                                    "payment" -> semantic.success
                                                                    else -> MaterialTheme.colorScheme.onSurface
                                                                }
                                                            )
                                                        }
                                                        if (!entry.note.isNullOrBlank()) {
                                                            Text(entry.note, style = MaterialTheme.typography.bodySmall)
                                                        }
                                                        if (entry.entryType == "payment") {
                                                            Row(
                                                                modifier = Modifier.fillMaxWidth(),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                                    OutlinedButton(
                                                                        onClick = {
                                                                            PrintAndExport.printPaymentVoucher(
                                                                                context, lang, businessInfo, entry.id,
                                                                                entry.createdAt, entry.supplier, user.fullName,
                                                                                entry.amount, entry.note
                                                                            )
                                                                        },
                                                                        shape = FirozaButtonShape
                                                                    ) {
                                                                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                        Spacer(Modifier.width(4.dp))
                                                                        Text(str(StrKey.paymentVoucher))
                                                                    }
                                                                    OutlinedButton(
                                                                        onClick = {
                                                                            PrintAndExport.sharePaymentVoucherPdf(
                                                                                context, lang, businessInfo, entry.id,
                                                                                entry.createdAt, entry.supplier, user.fullName,
                                                                                entry.amount, entry.note
                                                                            )
                                                                        },
                                                                        shape = FirozaButtonShape
                                                                    ) {
                                                                        Icon(Icons.Default.Share, contentDescription = str(StrKey.sharePdf), modifier = Modifier.size(16.dp))
                                                                    }
                                                                }
                                                                RecordActionsInline(
                                                                    canEdit = true,
                                                                    canDelete = true,
                                                                    onEditClick = { editPayment = entry },
                                                                    onDeleteClick = { deletePayment = entry },
                                                                    tagPrefix = "sup_pay_${entry.id}"
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
            }
        }
        item(key = "bottom_spacer") {
            Spacer(Modifier.height(12.dp))
        }
    }

    historySupplier?.let { supName ->
        com.example.ui.components.ConnectedSupplierHistoryDialog(
            supplierName = supName,
            bn = lang == com.example.i18n.AppLang.BN,
            onDismiss = { historySupplier = null }
        )
    }

    editPayment?.let { p ->
        RecordActionDialog(
            isDelete = false,
            editKind = RecordEditKind.AMOUNT_NOTE,
            initialTitle = Formatters.money(p.amount),
            initialField1 = p.amount.toString(),
            initialField2 = p.note ?: "",
            onDismiss = { editPayment = null },
            onConfirmEdit = { values, reason ->
                onManageRecord("supplier_payments", p.id, "update", values, reason)
                editPayment = null
            },
            onConfirmDelete = {}
        )
    }

    deletePayment?.let { p ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = Formatters.money(p.amount),
            onDismiss = { deletePayment = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onManageRecord("supplier_payments", p.id, "delete", null, reason)
                deletePayment = null
            }
        )
    }

    purchaseReturnSupplier?.let { supName ->
        if (products.isNotEmpty()) {
            PurchaseReturnDialog(
                supplier = supName,
                products = products,
                imeis = imeis,
                onDismiss = { purchaseReturnSupplier = null },
                onSubmit = { productId, imei, qty, creditAmt, note ->
                    onRecordPurchaseReturn(supName, productId, null, imei, qty, creditAmt, note)
                    purchaseReturnSupplier = null
                }
            )
        }
    }
}

@Composable
private fun PurchaseReturnDialog(
    supplier: String,
    products: List<ProductStockRow>,
    imeis: List<ImeiUnitEntity>,
    onDismiss: () -> Unit,
    onSubmit: (productId: String, imei: String?, qty: Int, creditAmount: Double, note: String?) -> Unit
) {
    var selectedProductId by remember(products) { mutableStateOf(products.first().id) }
    val selectedProd = products.find { it.id == selectedProductId } ?: products.first()
    val inStockImeis = remember(imeis, selectedProd.id) {
        imeis.filter { it.productId == selectedProd.id && it.status == "in_stock" }.map { it.imei }
    }
    var imeiInput by remember(selectedProd.id) { mutableStateOf(inStockImeis.firstOrNull() ?: "") }
    var qtyText by remember(selectedProd.id) { mutableStateOf("1") }
    var creditText by remember(selectedProd.id) {
        mutableStateOf(Formatters.moneyInput(selectedProd.costPrice ?: 0.0))
    }
    var note by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    val imeiWrongMsg = str(StrKey.imeiWrong)

    FirozaFormDialog(
        title = str(StrKey.purchaseReturn),
        subtitle = supplier,
        onDismissRequest = onDismiss,
        actions = {
            TextButton(onClick = onDismiss, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
            Button(
                shape = FirozaButtonShape,
                onClick = {
                    val credit = creditText.toDoubleOrNull()
                    if (credit == null || credit < 0.0) {
                        err = "Valid credit amount required"
                        return@Button
                    }
                    if (selectedProd.isSmartphone) {
                        val clean = Formatters.extractImei(imeiInput)
                        if (!Formatters.isValidImeiFormat(clean)) {
                            err = imeiWrongMsg
                            return@Button
                        }
                        onSubmit(selectedProd.id, clean, 1, credit, note.ifBlank { null })
                    } else {
                        val qty = qtyText.toIntOrNull() ?: 0
                        if (qty <= 0) {
                            err = "Positive quantity required"
                            return@Button
                        }
                        onSubmit(selectedProd.id, null, qty, credit, note.ifBlank { null })
                    }
                },
                modifier = Modifier.testTag("purchase_return_confirm_btn")
            ) {
                Text(str(StrKey.confirm))
            }
        }
    ) {
        FirozaEntityDropdown(
            label = str(StrKey.selectProduct),
            selectedText = selectedProd.name,
            items = products,
            itemLabel = { it.name },
            itemSubLabel = { "${str(StrKey.stock)}: ${it.stockQty}" },
            isSelected = { it.id == selectedProd.id },
            searchable = products.size > 6,
            searchFilter = { p, q -> p.name.lowercase().contains(q) },
            leadingIcon = Icons.Default.PhoneAndroid,
            onSelect = { selectedProductId = it.id; err = null },
            modifier = Modifier.fillMaxWidth().testTag("purchase_return_product_dropdown")
        )

        if (selectedProd.isSmartphone) {
            if (inStockImeis.isNotEmpty()) {
                FirozaEntityDropdown(
                    label = "IMEI (${str(StrKey.inStockStatus)})",
                    selectedText = imeiInput,
                    items = inStockImeis,
                    itemLabel = { it },
                    isSelected = { it == imeiInput },
                    searchable = inStockImeis.size > 5,
                    searchFilter = { im, q -> im.contains(q) },
                    onSelect = { imeiInput = it; err = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = imeiInput,
                    onValueChange = { imeiInput = it.filter(Char::isDigit).take(15); err = null },
                    label = { Text(str(StrKey.typeImei)) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f).testTag("purchase_return_imei_input")
                )
                OutlinedButton(
                    onClick = { showScanner = !showScanner },
                    shape = FirozaButtonShape,
                    modifier = Modifier.heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = str(StrKey.scan))
                }
            }
            if (showScanner) {
                ImeiScannerPanel(
                    mode = "receive",
                    salesmanId = "",
                    alreadyInCart = emptySet(),
                    autoStartScan = true,
                    onValidateImei = { raw, _, _ ->
                        val clean = Formatters.extractImei(raw)
                        val ok = Formatters.isValidImeiFormat(clean)
                        ImeiCheckResult(ok, clean, if (ok) "ok" else null, clean, 0.0)
                    },
                    onAccepted = { imei, _, _, _ ->
                        imeiInput = imei
                        showScanner = false
                    }
                )
            }
        } else {
            OutlinedTextField(
                value = qtyText,
                onValueChange = {
                    qtyText = it.filter(Char::isDigit)
                    val q = qtyText.toIntOrNull() ?: 0
                    creditText = Formatters.moneyInput((selectedProd.costPrice ?: 0.0) * q)
                    err = null
                },
                label = { Text("${str(StrKey.quantity)} (${str(StrKey.stock)}: ${selectedProd.stockQty})") },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("purchase_return_qty_input")
            )
        }

        OutlinedTextField(
            value = creditText,
            onValueChange = { creditText = it; err = null },
            label = { Text(str(StrKey.creditAmount)) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("purchase_return_credit_input")
        )

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(str(StrKey.note)) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
