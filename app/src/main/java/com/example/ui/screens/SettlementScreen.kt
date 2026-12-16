package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DepositEntity
import com.example.data.local.UserEntity
import com.example.domain.BusinessInfo
import com.example.domain.CartLine
import com.example.domain.CurrentUser
import com.example.domain.ImeiCheckResult
import com.example.domain.ProductStockRow
import com.example.domain.RecordUpdateValues
import com.example.domain.SalesmanSummaryData
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.CartBuilder
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaEntityDropdown
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.PermissionDisabledBanner
import com.example.ui.components.RecordActionDialog
import com.example.ui.components.RecordActionsInline
import com.example.ui.components.RecordEditKind
import com.example.ui.components.SalesmanSummaryView
import com.example.ui.components.firozaFieldColors
import com.example.util.Formatters
import com.example.util.PrintAndExport
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettlementScreen(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    users: List<UserEntity>,
    products: List<ProductStockRow>,
    deposits: List<DepositEntity>,
    busy: Boolean,
    initialSalesmanId: String? = null,
    focusNonce: Int = 0,
    observeSummary: (String) -> Flow<SalesmanSummaryData>,
    onValidateImei: suspend (imei: String, mode: String, salesmanId: String) -> ImeiCheckResult,
    onReturnStock: (salesmanId: String, cart: List<CartLine>, damaged: Boolean, onDone: () -> Unit) -> Unit,
    onRecordDeposit: (salesmanId: String, amount: Double, note: String?, onDeposited: (DepositEntity) -> Unit) -> Unit,
    onManageRecord: (table: String, id: String, action: String, values: RecordUpdateValues?, reason: String) -> Unit,
    onNavigateToSales: (String) -> Unit = {},
    onNavigateToStockIssue: (String) -> Unit = {},
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current

    val salesmen = remember(users) { users.filter { it.role == "salesman" } }
    val userById = remember(users) { users.associateBy { it.id } }

    var selectedSalesmanId by remember(user, salesmen) {
        mutableStateOf(
            if (user.isAdmin) {
                initialSalesmanId?.takeIf { sid -> salesmen.any { it.id == sid } }
                    ?: salesmen.firstOrNull()?.id
                    ?: ""
            } else user.id
        )
    }

    LaunchedEffect(focusNonce, initialSalesmanId) {
        if (focusNonce > 0 && user.isAdmin && initialSalesmanId != null && salesmen.any { it.id == initialSalesmanId }) {
            selectedSalesmanId = initialSalesmanId
        }
    }
    val selectedSalesman = if (user.isAdmin) salesmen.find { it.id == selectedSalesmanId } else userById[user.id]
    val activeSalesmanId = selectedSalesman?.id ?: user.id
    val summary by remember(activeSalesmanId) { observeSummary(activeSalesmanId) }.collectAsState(initial = null)

    var cart by remember(activeSalesmanId) { mutableStateOf<List<CartLine>>(emptyList()) }
    var markDamaged by remember { mutableStateOf(false) }

    var depositAmt by remember(activeSalesmanId) { mutableStateOf("") }
    var depositNote by remember(activeSalesmanId) { mutableStateOf("") }

    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(0) }

    var editDeposit by remember { mutableStateOf<DepositEntity?>(null) }
    var deleteDeposit by remember { mutableStateOf<DepositEntity?>(null) }

    val csvHeaders = listOf(str(StrKey.products), str(StrKey.issued), str(StrKey.sold), str(StrKey.returned), str(StrKey.damaged), str(StrKey.inHand), str(StrKey.knownCostValue))
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val sum = summary ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val bytes = PrintAndExport.buildCsvBytes(
                headers = csvHeaders,
                rows = sum.products.map {
                    listOf(it.name, it.issued.toString(), it.sold.toString(), it.returned.toString(), it.damaged.toString(), it.hand.toString(), it.value.toString())
                }
            )
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
    }

    val filteredDeposits = remember(deposits, activeSalesmanId, fromDate, toDate) {
        val startMs = if (fromDate.isNotBlank()) Formatters.parseLocalDateStartMillis(fromDate) else null
        val endMs = if (toDate.isNotBlank()) Formatters.parseLocalDateEndExclusiveMillis(toDate) else null
        deposits.filter { d ->
            d.salesmanId == activeSalesmanId &&
                (startMs == null || d.createdAt >= startMs) &&
                (endMs == null || d.createdAt < endMs)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (user.isAdmin && salesmen.isNotEmpty()) {
                FirozaSectionCard(title = str(StrKey.selectSalesman)) {
                    FirozaEntityDropdown(
                        label = str(StrKey.salesman),
                        selectedText = selectedSalesman?.let {
                            "${it.fullName}${it.phone?.let { p -> " ($p)" } ?: ""}"
                        } ?: "",
                        items = salesmen,
                        itemLabel = { s ->
                            "${s.fullName}${if (!s.active) " [${str(StrKey.inactive)}]" else ""}"
                        },
                        itemSubLabel = { it.phone },
                        isSelected = { it.id == selectedSalesmanId },
                        searchable = salesmen.size > 5,
                        searchFilter = { s, q ->
                            s.fullName.lowercase().contains(q) || (s.phone?.lowercase()?.contains(q) == true)
                        },
                        leadingIcon = Icons.Default.Person,
                        onSelect = { selectedSalesmanId = it.id },
                        modifier = Modifier.fillMaxWidth().testTag("settlement_salesman_dropdown")
                    )
                }
            }

            summary?.let { sum ->
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportCsvLauncher.launch("firoza_settlement.csv") },
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("settlement_export_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(str(StrKey.export), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            PrintAndExport.printSettlementReport(
                                context, lang, businessInfo,
                                selectedSalesman?.fullName ?: user.fullName, sum
                            )
                        },
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("settlement_print_btn")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(str(StrKey.print), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (user.isAdmin || user.permissions.sales) {
                        OutlinedButton(
                            onClick = { onNavigateToSales(activeSalesmanId) },
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.newSale), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (user.isAdmin) {
                        OutlinedButton(
                            onClick = { onNavigateToStockIssue(activeSalesmanId) },
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.stockIssue), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                SalesmanSummaryView(summary = sum)

                // Return Stock section
                if (user.isAdmin || user.permissions.returns) {
                    val heldMap = remember(sum) { sum.products.associate { it.productId to it.hand } }
                    val onlyHeldIds = remember(heldMap) { heldMap.filterValues { it > 0 }.keys }
                    val heldImeisByProduct = remember(sum.handImeis) {
                        sum.handImeis.groupBy({ it.productId }, { it.imei })
                    }

                    FirozaSectionCard(title = str(StrKey.returnGoods)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(str(StrKey.markDamaged), fontWeight = FontWeight.Medium)
                                Switch(
                                    checked = markDamaged,
                                    onCheckedChange = { markDamaged = it },
                                    modifier = Modifier.testTag("settlement_damaged_switch")
                                )
                            }

                            CartBuilder(
                                mode = "return",
                                salesmanId = activeSalesmanId,
                                products = products,
                                cart = cart,
                                onCartChange = { cart = it },
                                onValidateImei = onValidateImei,
                                editPrice = false,
                                onlyProductIds = onlyHeldIds,
                                heldQtyByProduct = heldMap,
                                availableImeisByProduct = heldImeisByProduct
                            )

                            Button(
                                onClick = {
                                    onReturnStock(activeSalesmanId, cart, markDamaged) {
                                        cart = emptyList()
                                    }
                                },
                                enabled = !busy && cart.isNotEmpty(),
                                shape = FirozaButtonShape,
                                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settlement_return_btn")
                            ) {
                                Text(str(StrKey.returnGoods))
                            }
                        }
                    }
                } else {
                    FirozaSectionCard(title = str(StrKey.returnGoods)) {
                        PermissionDisabledBanner(modifier = Modifier.testTag("return_disabled_banner"))
                    }
                }
            }

            // Admin-only Record Cash Deposit
            if (user.isAdmin && selectedSalesman != null) {
                FirozaSectionCard(
                    title = str(StrKey.deposit),
                    headerAction = summary?.takeIf { it.cashInHand > 0.005 }?.let { sum ->
                        {
                            AssistChip(
                                onClick = {
                                    depositAmt = if (sum.cashInHand % 1.0 == 0.0) sum.cashInHand.toLong().toString()
                                    else String.format(java.util.Locale.US, "%.2f", sum.cashInHand)
                                },
                                label = { Text("${str(StrKey.cashAvailableChip)} (${Formatters.money(sum.cashInHand)})") }
                            )
                        }
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FirozaResponsivePair(
                            minTwoColumnWidth = 360.dp,
                            spacing = 8.dp,
                            first = { mod ->
                                OutlinedTextField(
                                    value = depositAmt,
                                    onValueChange = { depositAmt = it },
                                    label = { Text(str(StrKey.amount)) },
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = mod.testTag("deposit_amount_input")
                                )
                            },
                            second = { mod ->
                                OutlinedTextField(
                                    value = depositNote,
                                    onValueChange = { depositNote = it },
                                    label = { Text(str(StrKey.note)) },
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    modifier = mod.testTag("deposit_note_input")
                                )
                            }
                        )
                        Button(
                            onClick = {
                                val amt = depositAmt.toDoubleOrNull() ?: 0.0
                                if (amt <= 0) {
                                    onShowToast("Positive amount required")
                                    return@Button
                                }
                                onRecordDeposit(activeSalesmanId, amt, depositNote.ifBlank { null }) {
                                    depositAmt = ""
                                    depositNote = ""
                                }
                            },
                            enabled = !busy && depositAmt.isNotBlank(),
                            shape = FirozaButtonShape,
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("deposit_confirm_btn")
                        ) {
                            Text(str(StrKey.deposit))
                        }
                    }
                }
            }

            // Deposit History
            FirozaSectionCard(title = "${str(StrKey.deposited)} · ${str(StrKey.history)}") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FirozaResponsivePair(
                        minTwoColumnWidth = 320.dp,
                        spacing = 8.dp,
                        first = { mod ->
                            DateInputField(
                                value = fromDate,
                                onValueChange = { fromDate = it; page = 0 },
                                label = str(StrKey.dateFrom),
                                modifier = mod
                            )
                        },
                        second = { mod ->
                            DateInputField(
                                value = toDate,
                                onValueChange = { toDate = it; page = 0 },
                                label = str(StrKey.dateTo),
                                modifier = mod
                            )
                        }
                    )

                    if (filteredDeposits.isEmpty()) {
                        EmptyStateBanner(message = str(StrKey.noData))
                    } else {
                        val pageSize = 10
                        val pageItems = filteredDeposits.drop(page * pageSize).take(pageSize)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            pageItems.forEach { dep ->
                                Card(
                                    shape = FirozaCardShape,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(Formatters.money(dep.amount), fontWeight = FontWeight.Bold)
                                                Text(
                                                    Formatters.formatDateTime(dep.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                OutlinedButton(
                                                    onClick = {
                                                        PrintAndExport.printMoneyReceipt(
                                                            context, lang, businessInfo, dep.id, dep.createdAt,
                                                            userById[dep.salesmanId]?.fullName ?: "",
                                                            userById[dep.receivedBy]?.fullName ?: user.fullName,
                                                            dep.amount, dep.note
                                                        )
                                                    },
                                                    shape = FirozaButtonShape,
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(str(StrKey.receipt), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                                if (user.isAdmin) {
                                                    RecordActionsInline(
                                                        canEdit = true,
                                                        canDelete = true,
                                                        onEditClick = { editDeposit = dep },
                                                        onDeleteClick = { deleteDeposit = dep },
                                                        tagPrefix = "deposit_${dep.id}"
                                                    )
                                                }
                                            }
                                        }
                                        if (!dep.note.isNullOrBlank()) {
                                            Text(dep.note, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            if (filteredDeposits.size > pageSize) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { if (page > 0) page-- },
                                        enabled = page > 0,
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Text(str(StrKey.previousPage), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = { if ((page + 1) * pageSize < filteredDeposits.size) page++ },
                                        enabled = (page + 1) * pageSize < filteredDeposits.size,
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text(str(StrKey.nextPage), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    editDeposit?.let { dep ->
        RecordActionDialog(
            isDelete = false,
            editKind = RecordEditKind.AMOUNT_NOTE,
            initialTitle = Formatters.money(dep.amount),
            initialField1 = dep.amount.toString(),
            initialField2 = dep.note ?: "",
            onDismiss = { editDeposit = null },
            onConfirmEdit = { values, reason ->
                onManageRecord("deposits", dep.id, "update", values, reason)
                editDeposit = null
            },
            onConfirmDelete = {}
        )
    }

    deleteDeposit?.let { dep ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = Formatters.money(dep.amount),
            onDismiss = { deleteDeposit = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onManageRecord("deposits", dep.id, "delete", null, reason)
                deleteDeposit = null
            }
        )
    }
}
