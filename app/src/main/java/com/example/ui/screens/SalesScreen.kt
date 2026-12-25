package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.UserEntity
import com.example.domain.BusinessInfo
import com.example.domain.CartLine
import com.example.domain.CurrentUser
import com.example.domain.ImeiCheckResult
import com.example.domain.ProductStockRow
import com.example.domain.ReceiptItemLine
import com.example.domain.RecordUpdateValues
import com.example.domain.RetailerBalanceRow
import com.example.domain.SaleHistoryRow
import com.example.domain.SalesmanSummaryData
import com.example.i18n.AppLang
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
import com.example.ui.components.FirozaFormDialog
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.FirozaResponsiveTabBar
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.FirozaTabItem
import com.example.ui.components.ImeiScannerPanel
import com.example.ui.components.PermissionDisabledBanner
import com.example.ui.components.RecordActionDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.firozaFieldColors
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import com.example.util.PrintAndExport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

private data class CompletedSaleReceipt(
    val saleId: String,
    val retailerId: String,
    val retailerName: String,
    val retailerPhone: String?,
    val salesmanName: String,
    val subtotal: Double,
    val discount: Double,
    val deliveryCharge: Double,
    val total: Double,
    val paid: Double,
    val createdAt: Long
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    retailers: List<RetailerBalanceRow>,
    users: List<UserEntity>,
    products: List<ProductStockRow>,
    imeis: List<ImeiUnitEntity> = emptyList(),
    saleHistoryRows: List<SaleHistoryRow> = emptyList(),
    salesReturns: List<SalesReturnEntity> = emptyList(),
    busy: Boolean,
    initialRetailerId: String? = null,
    initialSalesmanId: String? = null,
    autoStartScan: Boolean = false,
    focusNonce: Int = 0,
    observeSummary: (String) -> Flow<SalesmanSummaryData>,
    onValidateImei: suspend (imei: String, mode: String, salesmanId: String) -> ImeiCheckResult,
    onLoadSaleItems: suspend (String) -> List<ReceiptItemLine>,
    onConfirmSale: (
        retailerId: String,
        salesmanId: String?,
        cart: List<CartLine>,
        paid: Double,
        discount: Double,
        deliveryCharge: Double,
        onCreated: (String) -> Unit
    ) -> Unit,
    onRecordSalesReturn: (
        saleId: String,
        productId: String,
        imei: String?,
        qty: Int,
        refundAmount: Double,
        resolution: String,
        replacementImei: String?,
        note: String?
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onManageRecord: (table: String, id: String, action: String, values: RecordUpdateValues?, reason: String) -> Unit = { _, _, _, _, _ -> },
    onNavigateToStockIssue: (String) -> Unit = {},
    onNavigateToRetailers: (retailerId: String?, dueOnly: Boolean) -> Unit = { _, _ -> },
    onShowToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current
    val scope = rememberCoroutineScope()

    // 0 = New Sale, 1 = Sales History
    var selectedTab by remember { mutableIntStateOf(0) }

    val activeSalesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }

    var selectedRetailerId by remember(retailers) {
        mutableStateOf(
            initialRetailerId?.takeIf { rid -> retailers.any { it.id == rid } }
                ?: retailers.firstOrNull()?.id
                ?: ""
        )
    }
    val selectedRetailer = retailers.find { it.id == selectedRetailerId }
        ?: retailers.firstOrNull()

    var selectedSalesmanId by remember(user.id, activeSalesmen) {
        mutableStateOf(
            if (user.isAdmin) {
                initialSalesmanId?.takeIf { sid -> activeSalesmen.any { it.id == sid } }
                    ?: selectedRetailer?.salesmanId?.takeIf { sid -> activeSalesmen.any { it.id == sid } }
                    ?: activeSalesmen.firstOrNull()?.id
                    ?: user.id
            } else user.id
        )
    }

    LaunchedEffect(focusNonce, initialRetailerId, initialSalesmanId) {
        if (focusNonce > 0) {
            selectedTab = 0
            if (initialRetailerId != null && retailers.any { it.id == initialRetailerId }) {
                selectedRetailerId = initialRetailerId
                val ret = retailers.find { it.id == initialRetailerId }
                if (user.isAdmin && ret != null && activeSalesmen.any { it.id == ret.salesmanId }) {
                    selectedSalesmanId = ret.salesmanId
                }
            }
            if (user.isAdmin && initialSalesmanId != null && activeSalesmen.any { it.id == initialSalesmanId }) {
                selectedSalesmanId = initialSalesmanId
            }
        }
    }

    val effectiveSalesmanId = if (user.isAdmin) selectedSalesmanId else user.id
    val effectiveSalesmanName = if (user.isAdmin) {
        activeSalesmen.find { it.id == effectiveSalesmanId }?.fullName ?: user.fullName
    } else user.fullName

    val actorSummary by remember(effectiveSalesmanId) {
        observeSummary(effectiveSalesmanId)
    }.collectAsState(initial = null)

    val activeSrBreakdown = remember(selectedRetailer, effectiveSalesmanId) {
        selectedRetailer?.assignedSalesmen?.find { it.salesmanId == effectiveSalesmanId }
    }
    val effectiveDiscountPercent = activeSrBreakdown?.discountPercent ?: selectedRetailer?.defaultDiscountPercent ?: 0.0
    val effectiveDueDays = activeSrBreakdown?.paymentDueDays ?: selectedRetailer?.paymentDueDays ?: 30
    val effectiveSrLimit = activeSrBreakdown?.creditLimit ?: 0.0
    val effectiveSrDue = activeSrBreakdown?.due ?: 0.0

    var cart by remember(effectiveSalesmanId) { mutableStateOf<List<CartLine>>(emptyList()) }
    var paidText by remember { mutableStateOf("0") }
    var discountText by remember { mutableStateOf("") }
    var discountManual by remember(selectedRetailer?.id, effectiveSalesmanId) { mutableStateOf(false) }
    var deliveryText by remember { mutableStateOf("") }
    var lastReceipt by remember { mutableStateOf<CompletedSaleReceipt?>(null) }

    val heldQtyByProduct = remember(actorSummary) {
        actorSummary?.products?.associate { it.productId to it.hand } ?: emptyMap()
    }
    val heldImeisByProduct = remember(imeis, effectiveSalesmanId) {
        imeis.filter { it.status == "with_salesman" && it.salesmanId == effectiveSalesmanId }
            .groupBy({ it.productId }, { it.imei })
    }
    val onlyHeldIds = remember(heldQtyByProduct) {
        heldQtyByProduct.filterValues { it > 0 }.keys
    }

    val cartSubtotal = remember(cart) { cart.sumOf { it.qty * it.unitPrice } }
    LaunchedEffect(cartSubtotal, selectedRetailer?.id, effectiveSalesmanId, effectiveDiscountPercent, discountManual) {
        if (!discountManual && effectiveDiscountPercent > 0.0 && cartSubtotal > 0.0) {
            discountText = Formatters.moneyInput(cartSubtotal * effectiveDiscountPercent / 100.0)
        } else if (!discountManual && (effectiveDiscountPercent <= 0.0 || cartSubtotal <= 0.0)) {
            discountText = ""
        }
    }
    val discountVal = (discountText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val deliveryVal = (deliveryText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val finalTotal = (cartSubtotal - discountVal + deliveryVal).coerceAtLeast(0.0)
    val paidAmount = (paidText.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val dueAmount = (finalTotal - paidAmount).coerceAtLeast(0.0)
    val canSell = user.isAdmin || user.permissions.sales
    val canReturn = user.isAdmin || user.permissions.returns

    val srLimitExceeded = selectedRetailer != null &&
        effectiveSrLimit > 0.0 &&
        (effectiveSrDue + dueAmount) > effectiveSrLimit + 0.01
    val retailerLimitExceeded = selectedRetailer != null &&
        selectedRetailer.creditLimit > 0.0 &&
        (selectedRetailer.due + dueAmount) > selectedRetailer.creditLimit + 0.01
    val creditLimitExceeded = srLimitExceeded || retailerLimitExceeded

    // Sales History state
    var historyQuery by remember { mutableStateOf("") }
    var historyFrom by remember { mutableStateOf("") }
    var historyTo by remember { mutableStateOf("") }
    var visibleHistoryCount by remember { mutableIntStateOf(20) }
    var returnTargetSale by remember { mutableStateOf<SaleHistoryRow?>(null) }
    var deleteSaleTarget by remember { mutableStateOf<SaleHistoryRow?>(null) }

    val visibleHistorySource = remember(saleHistoryRows, user.id, user.isAdmin) {
        if (user.isAdmin) saleHistoryRows else saleHistoryRows.filter { it.salesmanId == user.id }
    }
    val filteredHistory = remember(visibleHistorySource, historyQuery, historyFrom, historyTo) {
        val q = historyQuery.trim().lowercase()
        val fromMs = Formatters.parseLocalDateStartMillis(historyFrom)
        val toMs = Formatters.parseLocalDateEndExclusiveMillis(historyTo)
        visibleHistorySource.filter { row ->
            val matchQ = q.isEmpty() ||
                row.id.lowercase().contains(q) ||
                row.retailerName.lowercase().contains(q) ||
                (row.retailerPhone?.lowercase()?.contains(q) == true) ||
                row.salesmanName.lowercase().contains(q) ||
                row.imeis.any { it.lowercase().contains(q) }
            val matchFrom = fromMs == null || row.createdAt >= fromMs
            val matchTo = toMs == null || row.createdAt < toMs
            matchQ && matchFrom && matchTo
        }
    }

    val historyCsvHeaders = listOf(
        "ID",
        str(StrKey.date),
        str(StrKey.customer),
        str(StrKey.salesman),
        str(StrKey.subtotal),
        str(StrKey.discount),
        str(StrKey.deliveryCharge),
        str(StrKey.total),
        str(StrKey.paid),
        str(StrKey.due),
        str(StrKey.returned)
    )
    val historyCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = PrintAndExport.buildCsvBytes(
                headers = historyCsvHeaders,
                rows = filteredHistory.map { r ->
                    listOf(
                        r.id.take(8),
                        Formatters.formatDateTime(r.createdAt),
                        r.retailerName,
                        r.salesmanName,
                        r.subtotal.toString(),
                        r.discount.toString(),
                        r.deliveryCharge.toString(),
                        r.total.toString(),
                        r.paid.toString(),
                        r.due.toString(),
                        r.returnedAmount.toString()
                    )
                }
            )
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
    }

    val renderSalesmanCard: @Composable (Modifier) -> Unit = { mod ->
        val selectedSm = activeSalesmen.find { it.id == selectedSalesmanId }
        FirozaSectionCard(
            title = str(StrKey.selectSalesman),
            subtitle = selectedSm?.fullName ?: effectiveSalesmanName,
            modifier = mod,
            collapsible = true,
            initialExpanded = true,
            toggleTestTag = "sales_salesman_toggle"
        ) {
            FirozaEntityDropdown(
                label = str(StrKey.salesman),
                selectedText = selectedSm?.let {
                    "${it.fullName}${it.phone?.let { p -> " ($p)" } ?: ""}"
                } ?: effectiveSalesmanName,
                items = activeSalesmen,
                itemLabel = { it.fullName },
                itemSubLabel = { it.phone },
                isSelected = { it.id == selectedSalesmanId },
                searchable = activeSalesmen.size > 5,
                searchFilter = { s, q ->
                    s.fullName.lowercase().contains(q) || (s.phone?.lowercase()?.contains(q) == true)
                },
                leadingIcon = Icons.Default.Person,
                onSelect = { s ->
                    if (selectedSalesmanId != s.id) {
                        selectedSalesmanId = s.id
                        cart = emptyList()
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("sale_salesman_dropdown")
            )
        }
    }

    val renderRetailerCard: @Composable (Modifier) -> Unit = { mod ->
        FirozaSectionCard(
            title = str(StrKey.selectRetailer),
            subtitle = selectedRetailer?.name,
            modifier = mod,
            collapsible = true,
            initialExpanded = true,
            toggleTestTag = "sales_retailer_toggle"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val salesmanNameById = remember(users) { users.associate { it.id to it.fullName } }
                FirozaEntityDropdown(
                    label = str(StrKey.customer),
                    selectedText = selectedRetailer?.let {
                        "${it.name}${if (!it.phone.isNullOrBlank()) " (${it.phone})" else ""}"
                    } ?: "",
                    items = retailers,
                    itemLabel = { r ->
                        "${r.name}${if (r.blocked) " [${str(StrKey.blocked)}]" else ""}"
                    },
                    itemSubLabel = { r ->
                        listOfNotNull(
                            r.phone,
                            salesmanNameById[r.salesmanId],
                            "${str(StrKey.due)}: ${Formatters.money(r.due)}"
                        ).joinToString(" · ")
                    },
                    isSelected = { it.id == selectedRetailer?.id },
                    searchable = true,
                    searchFilter = { r, q ->
                        r.name.lowercase().contains(q) ||
                            (r.phone?.lowercase()?.contains(q) == true) ||
                            (r.address?.lowercase()?.contains(q) == true)
                    },
                    leadingIcon = Icons.Default.Storefront,
                    onSelect = { r ->
                        selectedRetailerId = r.id
                        val currentAlreadyAssigned = r.assignedSalesmen.any { it.salesmanId == selectedSalesmanId }
                        if (user.isAdmin && !currentAlreadyAssigned && activeSalesmen.any { it.id == r.salesmanId } && selectedSalesmanId != r.salesmanId) {
                            selectedSalesmanId = r.salesmanId
                            cart = emptyList()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("sale_retailer_dropdown")
                )

                selectedRetailer?.let { r ->
                    val displayDue = if (activeSrBreakdown != null && r.assignedSalesmen.size > 1) effectiveSrDue else r.due
                    val displayLimit = if (effectiveSrLimit > 0.0) effectiveSrLimit else r.creditLimit
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val dueInfo: @Composable (Modifier) -> Unit = { infoMod ->
                            Column(modifier = infoMod) {
                                Text(
                                    text = buildString {
                                        append("${str(StrKey.due)}: ${Formatters.money(displayDue)}")
                                        if (activeSrBreakdown != null && r.assignedSalesmen.size > 1) {
                                            append(" (${activeSrBreakdown.salesmanName}) · ${str(StrKey.total)}: ${Formatters.money(r.due)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (displayDue > 0.01) MaterialTheme.colorScheme.error else semantic.success
                                )
                                Text(
                                    text = buildString {
                                        if (displayLimit > 0.0) append("${str(StrKey.creditLimit)}: ${Formatters.money(displayLimit)} · ")
                                        append("${str(StrKey.discountPercent)}: ${Formatters.percent(effectiveDiscountPercent)}% · $effectiveDueDays ${str(StrKey.days)}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        val ledgerButton: @Composable (Modifier) -> Unit = { btnMod ->
                            OutlinedButton(
                                onClick = { onNavigateToRetailers(r.id, false) },
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = btnMod.heightIn(min = 48.dp).testTag("sale_retailer_ledger_btn")
                            ) {
                                Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(str(StrKey.ledger), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (maxWidth >= 340.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                dueInfo(Modifier.weight(1f))
                                ledgerButton(Modifier)
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                dueInfo(Modifier.fillMaxWidth())
                                ledgerButton(Modifier.fillMaxWidth())
                            }
                        }
                    }
                    if (r.assignedSalesmen.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            r.assignedSalesmen.forEach { b ->
                                val tag = b.brandScope.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                                StatusPill(
                                    text = "${b.salesmanName}$tag",
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    contentColor = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    if (r.blocked) {
                        StatusPill(
                            text = str(StrKey.blockConfirm),
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.error
                        )
                        Button(
                            onClick = { onNavigateToRetailers(r.id, false) },
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.collectPayment), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    val renderCheckoutCard: @Composable (Modifier) -> Unit = { mod ->
        FirozaSectionCard(
            title = str(StrKey.total),
            subtitle = "${Formatters.money(finalTotal)} · ${str(StrKey.due)}: ${Formatters.money(dueAmount)}",
            modifier = mod,
            collapsible = true,
            initialExpanded = true,
            toggleTestTag = "sales_checkout_toggle"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FirozaResponsivePair(
                    minTwoColumnWidth = 260.dp,
                    spacing = 8.dp,
                    first = { fMod ->
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { discountText = it; discountManual = true },
                            label = { Text(str(StrKey.discount), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = fMod.testTag("sale_discount_input")
                        )
                    },
                    second = { sMod ->
                        OutlinedTextField(
                            value = deliveryText,
                            onValueChange = { deliveryText = it },
                            label = { Text(str(StrKey.deliveryCharge), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = sMod.testTag("sale_delivery_input")
                        )
                    }
                )

                OutlinedTextField(
                    value = paidText,
                    onValueChange = { paidText = it },
                    label = { Text(str(StrKey.paid)) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("sale_paid_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AssistChip(
                        onClick = {
                            paidText = Formatters.moneyInput(finalTotal)
                        },
                        label = { Text("${str(StrKey.quickPayAllChip)} (${Formatters.money(finalTotal)})") }
                    )
                    AssistChip(
                        onClick = { paidText = "0" },
                        label = { Text(str(StrKey.creditSaleChip)) }
                    )
                    if (effectiveDiscountPercent > 0.0 && cartSubtotal > 0.0) {
                        AssistChip(
                            onClick = {
                                discountManual = false
                                discountText = Formatters.moneyInput(cartSubtotal * effectiveDiscountPercent / 100.0)
                            },
                            label = { Text("${str(StrKey.applyRetailerDiscount)} (${Formatters.percent(effectiveDiscountPercent)}%)") }
                        )
                    }
                }

                if (discountVal > 0.005 || deliveryVal > 0.005) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(str(StrKey.subtotal), style = MaterialTheme.typography.bodyMedium)
                        Text(Formatters.money(cartSubtotal), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (discountVal > 0.005) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(str(StrKey.discount), style = MaterialTheme.typography.bodyMedium)
                            Text("-${Formatters.money(discountVal)}", color = semantic.success)
                        }
                    }
                    if (deliveryVal > 0.005) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(str(StrKey.deliveryCharge), style = MaterialTheme.typography.bodyMedium)
                            Text("+${Formatters.money(deliveryVal)}")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(str(StrKey.total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(Formatters.money(finalTotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(str(StrKey.due), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = Formatters.money(dueAmount),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (dueAmount > 0.01) MaterialTheme.colorScheme.error else semantic.success
                    )
                }

                if (creditLimitExceeded) {
                    val limitText = if (srLimitExceeded) {
                        val proj = effectiveSrDue + dueAmount
                        "${str(StrKey.creditLimitExceeded)} (${activeSrBreakdown?.salesmanName ?: effectiveSalesmanName}): ${Formatters.money(proj)} > ${Formatters.money(effectiveSrLimit)}"
                    } else {
                        val rDue = selectedRetailer?.due ?: 0.0
                        val rLim = selectedRetailer?.creditLimit ?: 0.0
                        val proj = rDue + dueAmount
                        "${str(StrKey.creditLimitExceeded)}: ${Formatters.money(proj)} > ${Formatters.money(rLim)}"
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(
                                text = limitText,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val r = selectedRetailer ?: return@Button
                        val subtotalSnap = cartSubtotal
                        val discSnap = discountVal
                        val delivSnap = deliveryVal
                        val totalSnap = finalTotal
                        val paidSnap = paidAmount
                        val smNameSnap = effectiveSalesmanName
                        onConfirmSale(
                            r.id,
                            if (user.isAdmin) effectiveSalesmanId else null,
                            cart,
                            paidSnap,
                            discSnap,
                            delivSnap
                        ) { saleId ->
                            lastReceipt = CompletedSaleReceipt(
                                saleId = saleId,
                                retailerId = r.id,
                                retailerName = r.name,
                                retailerPhone = r.phone,
                                salesmanName = smNameSnap,
                                subtotal = subtotalSnap,
                                discount = discSnap,
                                deliveryCharge = delivSnap,
                                total = totalSnap,
                                paid = paidSnap,
                                createdAt = System.currentTimeMillis()
                            )
                            cart = emptyList()
                            paidText = "0"
                            discountText = ""
                            deliveryText = ""
                        }
                    },
                    enabled = !busy && cart.isNotEmpty() && canSell && discountVal <= cartSubtotal + 0.005,
                    shape = FirozaButtonShape,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sale_confirm_btn")
                ) {
                    Text(str(StrKey.confirm))
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useTwoColumns = maxWidth >= 820.dp
        val contentPadding = if (maxWidth >= 600.dp) 20.dp else 14.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "sales_tab_switcher") {
                FirozaResponsiveTabBar(
                    tabs = listOf(
                        FirozaTabItem(
                            label = str(StrKey.newSale),
                            icon = Icons.Default.PointOfSale,
                            testTag = "sales_tab_new"
                        ),
                        FirozaTabItem(
                            label = "${str(StrKey.salesHistory)} (${visibleHistorySource.size})",
                            icon = Icons.Default.ReceiptLong,
                            testTag = "sales_tab_history"
                        )
                    ),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    minSingleRowWidthPerTab = 150.dp,
                    modifier = Modifier
                        .widthIn(max = 1120.dp)
                        .fillMaxWidth()
                )
            }

            if (selectedTab == 0) {
                if (!canSell) {
                    item(key = "perm_disabled") {
                        Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                            PermissionDisabledBanner(modifier = Modifier.testTag("sales_permission_disabled_banner"))
                        }
                    }
                }

                lastReceipt?.let { rec ->
                    item(key = "last_receipt_card") {
                        Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                            FirozaSectionCard(
                                title = str(StrKey.done),
                                subtitle = "${rec.retailerName} · ${Formatters.money(rec.total)}",
                                headerAction = {
                                    Icon(Icons.Default.CheckCircle, contentDescription = str(StrKey.done), tint = semantic.success)
                                },
                                containerColor = semantic.successContainer,
                                collapsible = true,
                                initialExpanded = true,
                                toggleTestTag = "sales_last_receipt_toggle"
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FirozaResponsivePair(
                                        minTwoColumnWidth = 280.dp,
                                        spacing = 8.dp,
                                        first = { mod ->
                                            Button(
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                onClick = {
                                                    scope.launch {
                                                        val items = onLoadSaleItems(rec.saleId)
                                                        PrintAndExport.printSaleInvoice(
                                                            context = context,
                                                            lang = lang,
                                                            business = businessInfo,
                                                            invoiceId = rec.saleId,
                                                            dateMillis = rec.createdAt,
                                                            retailerName = rec.retailerName,
                                                            retailerPhone = rec.retailerPhone,
                                                            salesmanName = rec.salesmanName,
                                                            items = items,
                                                            total = rec.total,
                                                            paid = rec.paid,
                                                            subtotal = rec.subtotal,
                                                            discount = rec.discount,
                                                            deliveryCharge = rec.deliveryCharge
                                                        )
                                                    }
                                                },
                                                modifier = mod.heightIn(min = 48.dp).testTag("sale_print_receipt_btn")
                                            ) {
                                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.printReceipt), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                            }
                                        },
                                        second = { mod ->
                                            OutlinedButton(
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                onClick = {
                                                    scope.launch {
                                                        val items = onLoadSaleItems(rec.saleId)
                                                        PrintAndExport.shareSaleInvoicePdf(
                                                            context = context,
                                                            lang = lang,
                                                            business = businessInfo,
                                                            invoiceId = rec.saleId,
                                                            dateMillis = rec.createdAt,
                                                            retailerName = rec.retailerName,
                                                            retailerPhone = rec.retailerPhone,
                                                            salesmanName = rec.salesmanName,
                                                            items = items,
                                                            subtotal = rec.subtotal,
                                                            discount = rec.discount,
                                                            deliveryCharge = rec.deliveryCharge,
                                                            total = rec.total,
                                                            paid = rec.paid
                                                        )
                                                    }
                                                },
                                                modifier = mod.heightIn(min = 48.dp).testTag("sale_share_pdf_btn")
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = str(StrKey.sharePdf), modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.sharePdf), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    )
                                    OutlinedButton(
                                        onClick = { onNavigateToRetailers(rec.retailerId, false) },
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("${str(StrKey.ledger)} · ${rec.retailerName}", maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                if (retailers.isEmpty()) {
                    item(key = "no_retailers") {
                        Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                            EmptyStateBanner(message = str(StrKey.noData))
                        }
                    }
                } else {
                    if (useTwoColumns && user.isAdmin && activeSalesmen.isNotEmpty()) {
                        item(key = "actors_row") {
                            Row(
                                modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                renderSalesmanCard(Modifier.weight(0.85f))
                                renderRetailerCard(Modifier.weight(1.15f))
                            }
                        }
                    } else {
                        if (user.isAdmin && activeSalesmen.isNotEmpty()) {
                            item(key = "select_salesman_card") {
                                renderSalesmanCard(Modifier.widthIn(max = 1120.dp).fillMaxWidth())
                            }
                        }
                        item(key = "select_retailer_card") {
                            renderRetailerCard(Modifier.widthIn(max = 1120.dp).fillMaxWidth())
                        }
                    }

                    if (canSell && selectedRetailer != null && !selectedRetailer.blocked) {
                        if (onlyHeldIds.isEmpty()) {
                            item(key = "no_held_stock") {
                                Column(
                                    modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PermissionDisabledBanner(
                                        message = str(StrKey.noHeldStock),
                                        modifier = Modifier.testTag("sales_no_held_stock_banner")
                                    )
                                    if (user.isAdmin) {
                                        OutlinedButton(
                                            onClick = { onNavigateToStockIssue(effectiveSalesmanId) },
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sales_goto_stock_issue_btn")
                                        ) {
                                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(str(StrKey.stockIssue), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        } else if (useTwoColumns) {
                            item(key = "pos_two_pane") {
                                Row(
                                    modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(modifier = Modifier.weight(1.2f)) {
                                        CartBuilder(
                                            mode = "sale",
                                            salesmanId = effectiveSalesmanId,
                                            products = products,
                                            cart = cart,
                                            onCartChange = { cart = it },
                                            onValidateImei = onValidateImei,
                                            editPrice = true,
                                            onlyProductIds = onlyHeldIds,
                                            heldQtyByProduct = heldQtyByProduct,
                                            availableImeisByProduct = heldImeisByProduct,
                                            autoStartScan = autoStartScan,
                                            autoStartNonce = focusNonce
                                        )
                                    }
                                    renderCheckoutCard(Modifier.weight(0.9f))
                                }
                            }
                        } else {
                            item(key = "cart_builder_card") {
                                Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                                    CartBuilder(
                                        mode = "sale",
                                        salesmanId = effectiveSalesmanId,
                                        products = products,
                                        cart = cart,
                                        onCartChange = { cart = it },
                                        onValidateImei = onValidateImei,
                                        editPrice = true,
                                        onlyProductIds = onlyHeldIds,
                                        heldQtyByProduct = heldQtyByProduct,
                                        availableImeisByProduct = heldImeisByProduct,
                                        autoStartScan = autoStartScan,
                                        autoStartNonce = focusNonce
                                    )
                                }
                            }

                            item(key = "checkout_card") {
                                renderCheckoutCard(Modifier.widthIn(max = 1120.dp).fillMaxWidth())
                            }
                        }
                    }
                }
            } else {
                // SALES HISTORY TAB
                item(key = "history_filters") {
                    Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        FirozaSectionCard(
                            title = str(StrKey.salesHistory),
                            subtitle = "${filteredHistory.size} / ${visibleHistorySource.size}",
                            collapsible = true,
                            initialExpanded = true,
                            toggleTestTag = "sales_history_filter_toggle"
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = historyQuery,
                                        onValueChange = { historyQuery = it; visibleHistoryCount = 20 },
                                        placeholder = { Text(if (lang == AppLang.BN) "খুঁজুন (ID / ক্রেতা / IMEI)" else "Search (ID / Customer / IMEI)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        singleLine = true,
                                        shape = FirozaFieldShape,
                                        colors = firozaFieldColors(),
                                        modifier = Modifier.weight(1f).testTag("sales_history_search_input")
                                    )
                                    OutlinedButton(
                                        onClick = { historyCsvLauncher.launch("firoza_sales_history.csv") },
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 14.dp),
                                        modifier = Modifier.height(56.dp).testTag("sales_history_export_csv_btn")
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = str(StrKey.export))
                                    }
                                }
                                FirozaResponsivePair(
                                    minTwoColumnWidth = 280.dp,
                                    spacing = 8.dp,
                                    first = { mod ->
                                        DateInputField(
                                            value = historyFrom,
                                            onValueChange = { historyFrom = it; visibleHistoryCount = 20 },
                                            label = str(StrKey.dateFrom),
                                            modifier = mod
                                        )
                                    },
                                    second = { mod ->
                                        DateInputField(
                                            value = historyTo,
                                            onValueChange = { historyTo = it; visibleHistoryCount = 20 },
                                            label = str(StrKey.dateTo),
                                            modifier = mod
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                if (filteredHistory.isEmpty()) {
                    item(key = "history_empty") {
                        Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                            EmptyStateBanner(message = str(StrKey.noData))
                        }
                    }
                } else {
                    val visibleRows = filteredHistory.take(visibleHistoryCount)
                    if (useTwoColumns) {
                        val historyPairs = visibleRows.chunked(2)
                        items(historyPairs, key = { pair -> pair.joinToString("_") { it.id } }) { pair ->
                            Row(
                                modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                pair.forEach { row ->
                                    SaleHistoryItemCard(
                                        row = row,
                                        canReturn = canReturn,
                                        isAdmin = user.isAdmin,
                                        onPrint = {
                                            scope.launch {
                                                val items = onLoadSaleItems(row.id)
                                                PrintAndExport.printSaleInvoice(
                                                    context, lang, businessInfo, row.id, row.createdAt,
                                                    row.retailerName, row.retailerPhone, row.salesmanName,
                                                    items, row.total, row.paid, row.subtotal, row.discount, row.deliveryCharge
                                                )
                                            }
                                        },
                                        onShare = {
                                            scope.launch {
                                                val items = onLoadSaleItems(row.id)
                                                PrintAndExport.shareSaleInvoicePdf(
                                                    context, lang, businessInfo, row.id, row.createdAt,
                                                    row.retailerName, row.retailerPhone, row.salesmanName,
                                                    items, row.subtotal, row.discount, row.deliveryCharge, row.total, row.paid
                                                )
                                            }
                                        },
                                        onReturn = { returnTargetSale = row },
                                        onDelete = { deleteSaleTarget = row },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        items(visibleRows, key = { it.id }) { row ->
                            SaleHistoryItemCard(
                                row = row,
                                canReturn = canReturn,
                                isAdmin = user.isAdmin,
                                onPrint = {
                                    scope.launch {
                                        val items = onLoadSaleItems(row.id)
                                        PrintAndExport.printSaleInvoice(
                                            context, lang, businessInfo, row.id, row.createdAt,
                                            row.retailerName, row.retailerPhone, row.salesmanName,
                                            items, row.total, row.paid, row.subtotal, row.discount, row.deliveryCharge
                                        )
                                    }
                                },
                                onShare = {
                                    scope.launch {
                                        val items = onLoadSaleItems(row.id)
                                        PrintAndExport.shareSaleInvoicePdf(
                                            context, lang, businessInfo, row.id, row.createdAt,
                                            row.retailerName, row.retailerPhone, row.salesmanName,
                                            items, row.subtotal, row.discount, row.deliveryCharge, row.total, row.paid
                                        )
                                    }
                                },
                                onReturn = { returnTargetSale = row },
                                onDelete = { deleteSaleTarget = row },
                                modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()
                            )
                        }
                    }

                    if (filteredHistory.size > visibleHistoryCount) {
                        item(key = "history_show_more") {
                            OutlinedButton(
                                onClick = { visibleHistoryCount += 20 },
                                shape = FirozaButtonShape,
                                modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth().height(48.dp)
                                    .testTag("sales_history_show_more")
                            ) {
                                Text("${str(StrKey.showMore)} (${filteredHistory.size - visibleHistoryCount})")
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    returnTargetSale?.let { sale ->
        SalesReturnDialog(
            sale = sale,
            existingReturns = salesReturns.filter { it.saleId == sale.id },
            allImeis = imeis,
            onLoadSaleItems = onLoadSaleItems,
            onDismiss = { returnTargetSale = null },
            onSubmit = { productId, imei, qty, refundAmt, resolution, replImei, note ->
                onRecordSalesReturn(sale.id, productId, imei, qty, refundAmt, resolution, replImei, note)
                returnTargetSale = null
            }
        )
    }

    deleteSaleTarget?.let { sale ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = "${sale.retailerName} (${Formatters.money(sale.total)})",
            onDismiss = { deleteSaleTarget = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onManageRecord("sales", sale.id, "delete", null, reason)
                deleteSaleTarget = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SaleHistoryItemCard(
    row: SaleHistoryRow,
    canReturn: Boolean,
    isAdmin: Boolean,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onReturn: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var expanded by rememberSaveable("sale_hist_card_${row.id}") { mutableStateOf(true) }

    Card(
        modifier = modifier,
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = row.retailerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "#${row.id.take(8)} · ${Formatters.formatDateTime(row.createdAt)} · ${row.salesmanName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = Formatters.money(row.total),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (row.due > 0.01) {
                            Text(
                                text = "${str(StrKey.due)}: ${Formatters.money(row.due)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    IconButton(
                        onClick = { expanded = !expanded },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("history_card_toggle_${row.id}")
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (expanded) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (row.isOpeningBalance) {
                    StatusPill(
                        text = if (LocalAppLang.current == AppLang.BN) "ওপেনিং ব্যালেন্স (পূর্বের বাকি)" else "Opening Balance (Prev Due)",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                } else {
                    Text(
                        text = "${str(StrKey.items)}: ${row.itemCount} | ${str(StrKey.paid)}: ${Formatters.money(row.paid)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (row.returnedAmount > 0.005) {
                    StatusPill(
                        text = "${str(StrKey.returnAmountLabel)}: ${Formatters.money(row.returnedAmount)}",
                        containerColor = semantic.warningContainer,
                        contentColor = semantic.warning
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    if (row.discount > 0.005 || row.deliveryCharge > 0.005) {
                        Text(
                            text = buildString {
                                append("${str(StrKey.subtotal)}: ${Formatters.money(row.subtotal)}")
                                if (row.discount > 0.005) append(" · -${str(StrKey.discount)}: ${Formatters.money(row.discount)}")
                                if (row.deliveryCharge > 0.005) append(" · +${str(StrKey.deliveryCharge)}: ${Formatters.money(row.deliveryCharge)}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (row.imeis.isNotEmpty()) {
                        Text(
                            text = "IMEI: ${row.imeis.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPrint,
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("history_print_${row.id}")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.print), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = onShare,
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("history_share_${row.id}")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = str(StrKey.sharePdf), modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.sharePdf), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (canReturn && !row.isOpeningBalance) {
                            OutlinedButton(
                                onClick = onReturn,
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("history_return_${row.id}")
                            ) {
                                Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(str(StrKey.customerReturn), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (isAdmin) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("history_delete_${row.id}")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = str(StrKey.remove), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SalesReturnDialog(
    sale: SaleHistoryRow,
    existingReturns: List<SalesReturnEntity>,
    allImeis: List<ImeiUnitEntity>,
    onLoadSaleItems: suspend (String) -> List<ReceiptItemLine>,
    onDismiss: () -> Unit,
    onSubmit: (
        productId: String,
        imei: String?,
        qty: Int,
        refundAmount: Double,
        resolution: String,
        replacementImei: String?,
        note: String?
    ) -> Unit
) {
    var items by remember(sale.id) { mutableStateOf<List<ReceiptItemLine>?>(null) }
    LaunchedEffect(sale.id) {
        items = onLoadSaleItems(sale.id)
    }

    val loaded = items
    var selectedItem by remember(sale.id, loaded) { mutableStateOf(loaded?.firstOrNull()) }
    val returnedImeis = remember(existingReturns) { existingReturns.mapNotNull { it.imei }.toSet() }
    val availableReturnImeis = remember(selectedItem, returnedImeis) {
        selectedItem?.imeis?.filter { it !in returnedImeis }.orEmpty()
    }
    val returnedQtyForSelected = remember(selectedItem, existingReturns) {
        val pid = selectedItem?.productId ?: return@remember 0
        existingReturns.filter { it.productId == pid }.sumOf { it.qty }
    }

    var selectedImei by remember(selectedItem, availableReturnImeis) {
        mutableStateOf(availableReturnImeis.firstOrNull() ?: "")
    }
    var qtyText by remember(selectedItem) { mutableStateOf("1") }
    var resolution by remember(selectedItem) { mutableStateOf("refund_stock") }
    var replacementImei by remember(sale.id, selectedItem) { mutableStateOf("") }
    var showReplScanner by remember(sale.id, selectedItem) { mutableStateOf(false) }
    var refundText by remember(selectedItem) {
        mutableStateOf(selectedItem?.let { Formatters.moneyInput(it.unitPrice) } ?: "0")
    }
    var note by remember(sale.id, selectedItem) { mutableStateOf("") }
    var err by remember(sale.id, selectedItem) { mutableStateOf<String?>(null) }

    val availableReplImeis = remember(allImeis, selectedItem, sale.salesmanId) {
        val pid = selectedItem?.productId ?: return@remember emptyList()
        allImeis.filter {
            it.productId == pid && (it.status == "in_stock" || (it.status == "with_salesman" && it.salesmanId == sale.salesmanId))
        }.map { it.imei }
    }

    val alreadyProcessedMsg = str(StrKey.returnAlreadyProcessed)
    val imeiWrongMsg = str(StrKey.imeiWrong)

    FirozaFormDialog(
        title = str(StrKey.customerReturn),
        subtitle = "${sale.retailerName} · #${sale.id.take(8)}",
        onDismissRequest = onDismiss,
        actions = {
            TextButton(onClick = onDismiss, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
            Button(
                shape = FirozaButtonShape,
                enabled = selectedItem != null,
                onClick = {
                    val item = selectedItem ?: return@Button
                    val pid = item.productId
                    if (pid.isBlank()) {
                        err = "Missing product reference"
                        return@Button
                    }
                    if (item.isSmartphone) {
                        if (selectedImei.isBlank()) {
                            err = alreadyProcessedMsg
                            return@Button
                        }
                        if (resolution == "replaced" && !Formatters.isValidImeiFormat(Formatters.extractImei(replacementImei))) {
                            err = imeiWrongMsg
                            return@Button
                        }
                    }
                    val q = if (item.isSmartphone) 1 else (qtyText.toIntOrNull() ?: 0)
                    val maxQ = (item.qty - returnedQtyForSelected).coerceAtLeast(0)
                    if (!item.isSmartphone && (q <= 0 || q > maxQ)) {
                        err = "Valid qty 1..$maxQ required"
                        return@Button
                    }
                    val refund = if (resolution == "replaced") 0.0 else (refundText.toDoubleOrNull() ?: -1.0)
                    if (refund < 0.0) {
                        err = "Valid refund amount required"
                        return@Button
                    }
                    onSubmit(
                        pid,
                        if (item.isSmartphone) selectedImei else null,
                        q,
                        refund,
                        resolution,
                        if (resolution == "replaced") Formatters.extractImei(replacementImei) else null,
                        note.ifBlank { null }
                    )
                },
                modifier = Modifier.testTag("sales_return_confirm_btn")
            ) {
                Text(str(StrKey.confirm))
            }
        }
    ) {
        if (loaded == null) {
            Text(str(StrKey.loading))
        } else if (loaded.isEmpty()) {
            EmptyStateBanner(message = str(StrKey.noData))
        } else {
            FirozaEntityDropdown(
                label = str(StrKey.selectProduct),
                selectedText = selectedItem?.name ?: "",
                items = loaded,
                itemLabel = { it.name },
                itemSubLabel = { "x${it.qty} · ${Formatters.money(it.unitPrice)}" },
                isSelected = { it == selectedItem },
                leadingIcon = Icons.Default.PhoneAndroid,
                onSelect = {
                    selectedItem = it
                    resolution = "refund_stock"
                    refundText = Formatters.moneyInput(it.unitPrice)
                    err = null
                },
                modifier = Modifier.fillMaxWidth().testTag("sales_return_item_dropdown")
            )

            selectedItem?.let { item ->
                if (item.isSmartphone) {
                    if (availableReturnImeis.isEmpty()) {
                        Text(
                            text = str(StrKey.returnAlreadyProcessed),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        FirozaEntityDropdown(
                            label = "IMEI",
                            selectedText = selectedImei,
                            items = availableReturnImeis,
                            itemLabel = { it },
                            isSelected = { it == selectedImei },
                            onSelect = { selectedImei = it; err = null },
                            modifier = Modifier.fillMaxWidth().testTag("sales_return_imei_dropdown")
                        )
                    }
                } else {
                    val remaining = (item.qty - returnedQtyForSelected).coerceAtLeast(0)
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = {
                            qtyText = it.filter(Char::isDigit)
                            val q = qtyText.toIntOrNull() ?: 0
                            refundText = Formatters.moneyInput(item.unitPrice * q)
                            err = null
                        },
                        label = { Text("${str(StrKey.quantity)} (max $remaining)") },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(str(StrKey.returnResolution), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                val resOptions = buildList {
                    add("refund_stock" to str(StrKey.refundToStock))
                    add("damaged_rma" to str(StrKey.damagedRma))
                    if (item.isSmartphone) {
                        add("replaced" to str(StrKey.warrantyReplace))
                    }
                }
                resOptions.forEach { (key, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = resolution == key,
                            onClick = { resolution = key; err = null }
                        )
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (resolution == "replaced") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = replacementImei,
                            onValueChange = { replacementImei = it.filter(Char::isDigit).take(15); err = null },
                            label = { Text(str(StrKey.replacementImei)) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f).testTag("sales_return_repl_imei_input")
                        )
                        OutlinedButton(
                            onClick = { showReplScanner = !showReplScanner },
                            shape = FirozaButtonShape,
                            modifier = Modifier.heightIn(min = 52.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = str(StrKey.scan))
                        }
                    }
                    if (availableReplImeis.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableReplImeis.take(8).forEach { avail ->
                                AssistChip(
                                    onClick = { replacementImei = avail; err = null },
                                    label = { Text(avail.takeLast(6)) }
                                )
                            }
                        }
                    }
                    if (showReplScanner) {
                        ImeiScannerPanel(
                            mode = "receive",
                            salesmanId = sale.salesmanId,
                            alreadyInCart = emptySet(),
                            autoStartScan = true,
                            onValidateImei = { raw, _, _ ->
                                val clean = Formatters.extractImei(raw)
                                val ok = Formatters.isValidImeiFormat(clean)
                                ImeiCheckResult(ok, clean, if (ok) "ok" else null, clean, 0.0)
                            },
                            onAccepted = { imei, _, _, _ ->
                                replacementImei = imei
                                showReplScanner = false
                            }
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = refundText,
                        onValueChange = { refundText = it; err = null },
                        label = { Text(str(StrKey.returnAmountLabel)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("sales_return_refund_input")
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(str(StrKey.note)) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (err != null) {
                Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
