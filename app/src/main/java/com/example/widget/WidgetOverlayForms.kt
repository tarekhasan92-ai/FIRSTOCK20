package com.example.widget

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.StockMovementEntity
import com.example.data.local.StockReceiptEntity
import com.example.data.local.UserEntity
import com.example.data.repository.FirozaRepository
import com.example.domain.CartLine
import com.example.domain.CurrentUser
import com.example.domain.DealerRiskRow
import com.example.domain.ImeiCheckResult
import com.example.domain.ProductStockRow
import com.example.domain.RetailerBalanceRow
import com.example.domain.SupplierBalanceRow
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.BrandFilterDropdown
import com.example.ui.components.CartBuilder
import com.example.ui.components.CatalogPresets
import com.example.ui.components.ColorFilterDropdown
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaComboDropdown
import com.example.ui.components.FirozaEntityDropdown
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.ImeiScannerPanel
import com.example.ui.components.StatusPill
import com.example.ui.components.firozaFieldColors
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import kotlinx.coroutines.launch

private fun moneyInput(d: Double): String = if (d % 1.0 == 0.0) d.toLong().toString() else d.toString()

@Composable
fun <T> OverlayPickerDropdown(
    label: String,
    selectedText: String,
    items: List<T>,
    itemLabel: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val renderedLabels = items.map { itemLabel(it) }
    FirozaEntityDropdown(
        label = label,
        selectedText = selectedText,
        items = items,
        itemLabel = itemLabel,
        searchable = items.size > 6,
        searchFilter = { item, q ->
            val idx = items.indexOf(item)
            val txt = if (idx in renderedLabels.indices) renderedLabels[idx] else item.toString()
            txt.lowercase().contains(q)
        },
        onSelect = onSelect,
        modifier = modifier
    )
}

@Composable
private fun OverlayWarningBanner(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = FirozaCardShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
fun QuickSaleOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    products: List<ProductStockRow>,
    imeis: List<ImeiUnitEntity>,
    movements: List<StockMovementEntity>,
    retailers: List<RetailerBalanceRow>,
    users: List<UserEntity>,
    initialSalesmanId: String?,
    initialRetailerId: String?,
    initialProductId: String? = null,
    initialImei: String?,
    autoScan: Boolean,
    autoStartNonce: Int = 0,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onSwitchToCollect: (String) -> Unit,
    onCompleted: (String) -> Unit
) {
    val semantic = LocalSemanticColors.current
    val lang = LocalAppLang.current
    val scope = rememberCoroutineScope()
    val bn = lang == AppLang.BN
    val canSell = user.isAdmin || user.permissions.sales

    val activeSalesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }
    var selectedSalesmanId by remember(initialSalesmanId, activeSalesmen, user.id) {
        mutableStateOf(
            if (user.isAdmin) initialSalesmanId ?: activeSalesmen.firstOrNull()?.id ?: user.id
            else user.id
        )
    }

    val eligibleRetailers = retailers
    var selectedRetailerId by remember(initialRetailerId, eligibleRetailers) {
        mutableStateOf(
            initialRetailerId?.takeIf { id -> eligibleRetailers.any { it.id == id } }
                ?: eligibleRetailers.firstOrNull()?.id
                ?: ""
        )
    }
    val selectedRetailer = remember(eligibleRetailers, selectedRetailerId) {
        eligibleRetailers.find { it.id == selectedRetailerId }
    }
    val activeSrBreakdown = remember(selectedRetailer, selectedSalesmanId) {
        selectedRetailer?.assignedSalesmen?.find { it.salesmanId == selectedSalesmanId }
    }
    val effectiveDiscountPct = activeSrBreakdown?.discountPercent ?: selectedRetailer?.defaultDiscountPercent ?: 0.0
    val effectiveSrLimit = activeSrBreakdown?.creditLimit ?: 0.0
    val effectiveSrDue = activeSrBreakdown?.due ?: 0.0

    var cart by remember { mutableStateOf<List<CartLine>>(emptyList()) }
    var paidInput by remember { mutableStateOf("") }
    var deliveryChargeInput by remember { mutableStateOf("") }
    var discountInput by remember(selectedRetailer?.id, selectedSalesmanId) { mutableStateOf("") }
    var discountManual by remember(selectedRetailer?.id, selectedSalesmanId) { mutableStateOf(false) }
    var autoAddedInitial by remember(initialImei) { mutableStateOf(false) }

    LaunchedEffect(initialImei, selectedSalesmanId, products) {
        if (!autoAddedInitial && !initialImei.isNullOrBlank() && selectedSalesmanId.isNotBlank()) {
            autoAddedInitial = true
            val res = repo.checkImei(initialImei, "sale", selectedSalesmanId)
            if (res.ok && res.productId != null) {
                cart = listOf(
                    CartLine(
                        productId = res.productId,
                        name = res.productName ?: initialImei,
                        isSmart = true,
                        qty = 1,
                        unitPrice = res.sellingPrice,
                        imeis = listOf(Formatters.extractImei(initialImei))
                    )
                )
            }
        }
    }

    val heldQtyByProduct = remember(movements, selectedSalesmanId) {
        movements.filter { it.salesmanId == selectedSalesmanId }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { if (it.kind == "issue") it.qty else -it.qty } }
    }
    val salesmanImeisByProduct = remember(imeis, selectedSalesmanId) {
        imeis.filter { it.status == "with_salesman" && it.salesmanId == selectedSalesmanId }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.map { it.imei }.sorted() }
    }
    val cartSubtotal = remember(cart) { cart.sumOf { it.qty * it.unitPrice } }
    LaunchedEffect(cartSubtotal, selectedRetailer?.id, selectedSalesmanId, effectiveDiscountPct, discountManual) {
        if (!discountManual && effectiveDiscountPct > 0.0 && cartSubtotal > 0.0) {
            discountInput = Formatters.moneyInput(cartSubtotal * effectiveDiscountPct / 100.0)
        } else if (!discountManual && (effectiveDiscountPct <= 0.0 || cartSubtotal <= 0.0)) {
            discountInput = ""
        }
    }
    val discountVal = (discountInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val deliveryChargeVal = (deliveryChargeInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val saleTotal = (cartSubtotal - discountVal + deliveryChargeVal).coerceAtLeast(0.0)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!canSell) {
            OverlayWarningBanner(str(StrKey.permissionDisabledBanner))
        }
        if (eligibleRetailers.isEmpty()) {
            OverlayWarningBanner(
                if (bn) "বিক্রির জন্য আগে মূল এ্যাপে একটি রিটেইলার যোগ করুন।"
                else "Add a retailer in the main app before recording a sale."
            )
        }
        if (user.isAdmin && activeSalesmen.isNotEmpty()) {
            val sm = activeSalesmen.find { it.id == selectedSalesmanId }
            OverlayPickerDropdown(
                label = str(StrKey.salesman),
                selectedText = sm?.fullName ?: "",
                items = activeSalesmen,
                itemLabel = { it.fullName },
                onSelect = {
                    selectedSalesmanId = it.id
                    cart = emptyList()
                    paidInput = ""
                    deliveryChargeInput = ""
                    onError(null)
                }
            )
        }

        OverlayPickerDropdown(
            label = str(StrKey.retailer),
            selectedText = selectedRetailer?.let { "${it.name} (${str(StrKey.due)}: ${Formatters.money(it.due)})" } ?: "",
            items = eligibleRetailers,
            itemLabel = { r ->
                buildString {
                    append(r.name)
                    if (r.due > 0.01) append(" · ${Formatters.money(r.due)}")
                    if (r.blocked) append(" [${if (bn) "ব্লক" else "Blocked"}]")
                }
            },
            onSelect = { selectedRetailerId = it.id }
        )

        if (selectedRetailer?.blocked == true) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = FirozaCardShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (bn) "ডিলার ব্লকড — আগে টাকা আদায় করুন" else "Dealer blocked — collect payment",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onSwitchToCollect(selectedRetailer.id) },
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Text(str(StrKey.collectPayment), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        CartBuilder(
            mode = "sale",
            salesmanId = selectedSalesmanId,
            products = products,
            cart = cart,
            onCartChange = { cart = it },
            onValidateImei = { imei, m, smId -> repo.checkImei(imei, m, smId) },
            editPrice = true,
            heldQtyByProduct = heldQtyByProduct,
            availableImeisByProduct = salesmanImeisByProduct,
            autoStartScan = autoScan,
            autoStartNonce = autoStartNonce,
            initialProductId = initialProductId
        )

        if (cart.isNotEmpty()) {
            Card(
                shape = FirozaCardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(str(StrKey.total), fontWeight = FontWeight.SemiBold)
                        Text(Formatters.money(saleTotal), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AssistChip(
                            onClick = { paidInput = Formatters.moneyInput(saleTotal) },
                            label = { Text(str(StrKey.quickPayAllChip)) }
                        )
                        AssistChip(
                            onClick = { paidInput = "0" },
                            label = { Text(str(StrKey.creditSaleChip)) }
                        )
                        if (effectiveDiscountPct > 0.0 && cartSubtotal > 0.0) {
                            AssistChip(
                                onClick = {
                                    discountManual = false
                                    discountInput = Formatters.moneyInput(cartSubtotal * effectiveDiscountPct / 100.0)
                                },
                                label = { Text("${str(StrKey.applyRetailerDiscount)} (${Formatters.percent(effectiveDiscountPct)}%)") }
                            )
                        }
                    }
                    FirozaResponsivePair(
                        spacing = 8.dp,
                        first = { mod ->
                            OutlinedTextField(
                                value = discountInput,
                                onValueChange = { discountInput = it; discountManual = true; onError(null) },
                                label = { Text(str(StrKey.discount)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = mod
                            )
                        },
                        second = { mod ->
                            OutlinedTextField(
                                value = deliveryChargeInput,
                                onValueChange = { deliveryChargeInput = it; onError(null) },
                                label = { Text(str(StrKey.deliveryCharge)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = mod
                            )
                        }
                    )
                    OutlinedTextField(
                        value = paidInput,
                        onValueChange = { paidInput = it; onError(null) },
                        label = { Text(str(StrKey.paid)) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                    val paidVal = (paidInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val paidExceedsTotal = paidVal > saleTotal + 0.005
                    val saleDue = (saleTotal - paidVal).coerceAtLeast(0.0)
                    val srExceeded = selectedRetailer != null && effectiveSrLimit > 0.0 && (effectiveSrDue + saleDue) > effectiveSrLimit + 0.01
                    val retExceeded = selectedRetailer != null && selectedRetailer.creditLimit > 0.0 && (selectedRetailer.due + saleDue) > selectedRetailer.creditLimit + 0.01
                    Text(
                        text = "${str(StrKey.due)}: ${Formatters.money(saleDue)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (saleDue > 0.01) semantic.warning else semantic.success
                    )
                    if (paidExceedsTotal) {
                        Text(
                            text = if (bn) "জমা টাকা মোট বিলের চেয়ে বেশি হতে পারবে না" else "Paid amount cannot exceed total",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (srExceeded || retExceeded) {
                        Text(
                            text = if (srExceeded) {
                                "${str(StrKey.creditLimitExceeded)}: ${Formatters.money(effectiveSrDue + saleDue)} > ${Formatters.money(effectiveSrLimit)}"
                            } else {
                                "${str(StrKey.creditLimitExceeded)}: ${Formatters.money(selectedRetailer.due + saleDue)} > ${Formatters.money(selectedRetailer.creditLimit)}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        val currentPaidVal = (paidInput.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        val paidTooHigh = cart.isNotEmpty() && currentPaidVal > saleTotal + 0.005

        Button(
            onClick = {
                if (selectedRetailerId.isBlank() || cart.isEmpty()) return@Button
                val paidVal = if (paidInput.isBlank()) 0.0 else (paidInput.toDoubleOrNull() ?: -1.0)
                if (paidVal < 0) {
                    onError(if (bn) "সঠিক জমা টাকা লিখুন" else "Enter valid paid amount")
                    return@Button
                }
                if (paidVal > saleTotal + 0.005) {
                    onError(if (bn) "জমা টাকা মোট বিলের চেয়ে বেশি হতে পারবে না" else "Paid amount cannot exceed total")
                    return@Button
                }
                scope.launch {
                    onSetBusy(true)
                    onError(null)
                    try {
                        repo.recordSale(
                            actorId = user.id,
                            retailerId = selectedRetailerId,
                            cart = cart,
                            paid = paidVal,
                            discount = discountVal,
                            deliveryCharge = deliveryChargeVal,
                            onBehalfOfSalesmanId = if (user.isAdmin) selectedSalesmanId else null
                        )
                        onCompleted(if (bn) "বিক্রি সম্পন্ন হয়েছে!" else "Sale completed!")
                    } catch (e: Exception) {
                        onError(e.message ?: "Sale failed")
                    } finally {
                        onSetBusy(false)
                    }
                }
            },
            enabled = !busy && canSell && selectedRetailerId.isNotBlank() && cart.isNotEmpty() && selectedRetailer?.blocked != true && !paidTooHigh,
            shape = FirozaButtonShape,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(str(StrKey.confirm))
        }
    }
}

@Composable
fun CollectPaymentOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    retailers: List<RetailerBalanceRow>,
    initialRetailerId: String?,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onCompleted: (String) -> Unit
) {
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val scope = rememberCoroutineScope()
    val canCollect = user.isAdmin || user.permissions.collectPayment
    val eligible = remember(retailers) {
        retailers.sortedByDescending { it.due }
    }
    var selectedId by remember(initialRetailerId, eligible) {
        mutableStateOf(
            initialRetailerId?.takeIf { id -> eligible.any { it.id == id } }
                ?: eligible.firstOrNull { it.due > 0.01 }?.id
                ?: eligible.firstOrNull()?.id
                ?: ""
        )
    }
    val selected = remember(eligible, selectedId) { eligible.find { it.id == selectedId } }
    var paySrId by remember(selectedId, selected?.assignedSalesmen) {
        mutableStateOf(
            selected?.assignedSalesmen?.maxByOrNull { it.due }?.salesmanId
                ?: selected?.salesmanId
                ?: user.id
        )
    }
    val hasPositiveAssignedSr = selected?.assignedSalesmen?.any { it.due > 0.01 } == true
    val useSpecificSr = user.canApproveRetailerTerms && selected != null && selected.assignedSalesmen.isNotEmpty() &&
        (selected.assignedSalesmen.size > 1 || hasPositiveAssignedSr || selected.due <= 0.01)
    val selectedDue = if (useSpecificSr) {
        selected?.assignedSalesmen?.find { it.salesmanId == paySrId }?.due ?: (selected?.due ?: 0.0)
    } else {
        selected?.due ?: 0.0
    }
    var amount by remember(selectedId, paySrId, useSpecificSr) {
        mutableStateOf(selectedDue.takeIf { it > 0.01 }?.let { Formatters.moneyInput(it) } ?: "")
    }
    var note by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!canCollect) {
            OverlayWarningBanner(str(StrKey.permissionDisabledBanner))
        }
        OverlayPickerDropdown(
            label = str(StrKey.retailer),
            selectedText = selected?.let { "${it.name} · ${Formatters.money(it.due)}" } ?: "",
            items = eligible,
            itemLabel = { "${it.name} (${str(StrKey.due)}: ${Formatters.money(it.due)})" },
            onSelect = { selectedId = it.id }
        )

        if (useSpecificSr && selected != null && selected.assignedSalesmen.size > 1) {
            val chosenSr = selected.assignedSalesmen.find { it.salesmanId == paySrId } ?: selected.assignedSalesmen.first()
            OverlayPickerDropdown(
                label = str(StrKey.selectSrAccount),
                selectedText = "${chosenSr.salesmanName}${chosenSr.brandScope.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""} · ${Formatters.money(chosenSr.due)}",
                items = selected.assignedSalesmen,
                itemLabel = { "${it.salesmanName}${it.brandScope.takeIf { b -> b.isNotBlank() }?.let { b -> " ($b)" } ?: ""} · ${Formatters.money(it.due)}" },
                onSelect = { paySrId = it.salesmanId }
            )
        }

        if (selected != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${str(StrKey.totalDue)}: ${Formatters.money(selectedDue)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selectedDue > 0.01) MaterialTheme.colorScheme.error else LocalSemanticColors.current.success,
                    fontWeight = FontWeight.Bold
                )
                if (selectedDue > 0.01) {
                    AssistChip(
                        onClick = { amount = Formatters.moneyInput(selectedDue) },
                        label = { Text(str(StrKey.fullDueChip)) }
                    )
                }
            }
        }

        FirozaResponsivePair(
            spacing = 8.dp,
            first = { mod ->
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; onError(null) },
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
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(str(StrKey.note)) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = mod
                )
            }
        )

        val amtInputVal = amount.toDoubleOrNull() ?: 0.0
        val amountExceedsDue = amtInputVal > selectedDue + 0.005 && selectedDue > 0.01
        if (amountExceedsDue) {
            Text(
                text = if (bn) "আদায়ের টাকা বাকি টাকার চেয়ে বেশি হতে পারবে না" else "Amount cannot exceed due",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }

        Button(
            onClick = {
                val amt = amount.toDoubleOrNull() ?: 0.0
                if (selectedId.isBlank() || amt <= 0) {
                    onError(if (bn) "সঠিক টাকা লিখুন" else "Enter valid amount")
                    return@Button
                }
                if (amt > selectedDue + 0.005) {
                    onError(if (bn) "আদায়ের টাকা বাকি টাকার চেয়ে বেশি হতে পারবে না" else "Amount cannot exceed due")
                    return@Button
                }
                scope.launch {
                    onSetBusy(true)
                    onError(null)
                    try {
                        repo.collectRetailerPayment(
                            actorId = user.id,
                            retailerId = selectedId,
                            amount = amt,
                            note = note.ifBlank { null },
                            salesmanId = if (useSpecificSr) paySrId else null
                        )
                        onCompleted(if (bn) "টাকা আদায় সম্পন্ন হয়েছে!" else "Payment collected!")
                    } catch (e: Exception) {
                        onError(e.message ?: "Collection failed")
                    } finally {
                        onSetBusy(false)
                    }
                }
            },
            enabled = !busy && canCollect && selectedId.isNotBlank() && selectedDue > 0.01 && !amountExceedsDue,
            shape = FirozaButtonShape,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(str(StrKey.collectPayment))
        }
    }
}

@Composable
fun DepositOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    users: List<UserEntity>,
    salesmanCashMap: Map<String, Double>,
    initialSalesmanId: String?,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onCompleted: (String) -> Unit
) {
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val scope = rememberCoroutineScope()
    val salesmen = remember(users, salesmanCashMap) {
        users.filter {
            it.role == "salesman" && (it.active || kotlin.math.abs(salesmanCashMap[it.id] ?: 0.0) > 0.01)
        }
    }
    var selectedId by remember(initialSalesmanId, salesmen) {
        mutableStateOf(
            initialSalesmanId?.takeIf { id -> salesmen.any { it.id == id } }
                ?: salesmen.maxByOrNull { salesmanCashMap[it.id] ?: 0.0 }?.id
                ?: ""
        )
    }
    val cashInHand = salesmanCashMap[selectedId] ?: 0.0
    var amount by remember(selectedId) {
        mutableStateOf(cashInHand.takeIf { it > 0.01 }?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var note by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!user.isAdmin) {
            OverlayWarningBanner(str(StrKey.permissionDisabledBanner))
        }
        val inactiveTag = " [${str(StrKey.inactive)}]"
        OverlayPickerDropdown(
            label = str(StrKey.salesman),
            selectedText = salesmen.find { it.id == selectedId }?.let {
                "${it.fullName}${if (!it.active) inactiveTag else ""} · ${Formatters.money(salesmanCashMap[it.id] ?: 0.0)}"
            } ?: "",
            items = salesmen,
            itemLabel = {
                "${it.fullName}${if (!it.active) inactiveTag else ""} (${str(StrKey.cashInHand)}: ${Formatters.money(salesmanCashMap[it.id] ?: 0.0)})"
            },
            onSelect = { selectedId = it.id }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${str(StrKey.cashInHand)}: ${Formatters.money(cashInHand)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (cashInHand > 0.01) LocalSemanticColors.current.warning else LocalSemanticColors.current.success
            )
            if (cashInHand > 0.01) {
                AssistChip(
                    onClick = { amount = if (cashInHand % 1.0 == 0.0) cashInHand.toLong().toString() else cashInHand.toString() },
                    label = { Text(str(StrKey.cashAvailableChip)) }
                )
            }
        }

        FirozaResponsivePair(
            spacing = 8.dp,
            first = { mod ->
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; onError(null) },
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
                    value = note,
                    onValueChange = { note = it },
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
                val amt = amount.toDoubleOrNull() ?: 0.0
                if (selectedId.isBlank() || amt <= 0) {
                    onError(if (bn) "সঠিক জমা টাকা লিখুন" else "Enter valid deposit amount")
                    return@Button
                }
                scope.launch {
                    onSetBusy(true)
                    onError(null)
                    try {
                        repo.recordDeposit(user.id, selectedId, amt, note.ifBlank { null })
                        onCompleted(if (bn) "ক্যাশ জমা সংরক্ষিত হয়েছে!" else "Deposit recorded!")
                    } catch (e: Exception) {
                        onError(e.message ?: "Deposit failed")
                    } finally {
                        onSetBusy(false)
                    }
                }
            },
            enabled = !busy && selectedId.isNotBlank() && user.isAdmin,
            shape = FirozaButtonShape,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(str(StrKey.deposit))
        }
    }
}

@Composable
fun StockIssueOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    products: List<ProductStockRow>,
    imeis: List<ImeiUnitEntity>,
    users: List<UserEntity>,
    initialSalesmanId: String?,
    initialImei: String?,
    autoScan: Boolean,
    autoStartNonce: Int = 0,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onCompleted: (String) -> Unit
) {
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val scope = rememberCoroutineScope()
    val salesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }
    var selectedSalesmanId by remember(initialSalesmanId, salesmen) {
        mutableStateOf(initialSalesmanId ?: salesmen.firstOrNull()?.id ?: "")
    }
    var cart by remember { mutableStateOf<List<CartLine>>(emptyList()) }
    var autoAddedInitial by remember(initialImei) { mutableStateOf(false) }

    LaunchedEffect(initialImei, products) {
        if (!autoAddedInitial && !initialImei.isNullOrBlank()) {
            autoAddedInitial = true
            val res = repo.checkImei(initialImei, "issue", "")
            if (res.ok && res.productId != null) {
                cart = listOf(
                    CartLine(
                        productId = res.productId,
                        name = res.productName ?: initialImei,
                        isSmart = true,
                        qty = 1,
                        unitPrice = res.sellingPrice,
                        imeis = listOf(Formatters.extractImei(initialImei))
                    )
                )
            }
        }
    }

    val warehouseImeisByProduct = remember(imeis) {
        imeis.filter { it.status == "in_stock" }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.map { it.imei }.sorted() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!user.isAdmin) {
            OverlayWarningBanner(str(StrKey.permissionDisabledBanner))
        }
        OverlayPickerDropdown(
            label = str(StrKey.salesman),
            selectedText = salesmen.find { it.id == selectedSalesmanId }?.fullName ?: "",
            items = salesmen,
            itemLabel = { it.fullName },
            onSelect = { selectedSalesmanId = it.id }
        )

        CartBuilder(
            mode = "issue",
            salesmanId = selectedSalesmanId,
            products = products,
            cart = cart,
            onCartChange = { cart = it },
            onValidateImei = { imei, m, smId -> repo.checkImei(imei, m, smId) },
            editPrice = false,
            availableImeisByProduct = warehouseImeisByProduct,
            autoStartScan = autoScan,
            autoStartNonce = autoStartNonce
        )

        Button(
            onClick = {
                if (selectedSalesmanId.isBlank() || cart.isEmpty()) return@Button
                scope.launch {
                    onSetBusy(true)
                    onError(null)
                    try {
                        repo.issueStock(user.id, selectedSalesmanId, cart)
                        onCompleted(if (bn) "মাল ইস্যু সম্পন্ন হয়েছে!" else "Stock issued to salesman!")
                    } catch (e: Exception) {
                        onError(e.message ?: "Stock issue failed")
                    } finally {
                        onSetBusy(false)
                    }
                }
            },
            enabled = !busy && user.isAdmin && selectedSalesmanId.isNotBlank() && cart.isNotEmpty(),
            shape = FirozaButtonShape,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(str(StrKey.stockIssue))
        }
    }
}

@Composable
fun ReturnDamageOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    products: List<ProductStockRow>,
    imeis: List<ImeiUnitEntity>,
    movements: List<StockMovementEntity>,
    users: List<UserEntity>,
    initialSalesmanId: String?,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onCompleted: (String) -> Unit
) {
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val scope = rememberCoroutineScope()
    val canReturn = user.isAdmin || user.permissions.returns
    val salesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }
    var selectedSalesmanId by remember(initialSalesmanId, salesmen, user) {
        mutableStateOf(
            if (user.isAdmin) initialSalesmanId ?: salesmen.firstOrNull()?.id ?: ""
            else user.id
        )
    }
    var damaged by remember { mutableStateOf(false) }
    var cart by remember { mutableStateOf<List<CartLine>>(emptyList()) }

    val heldQtyByProduct = remember(movements, selectedSalesmanId) {
        movements.filter { it.salesmanId == selectedSalesmanId }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.sumOf { if (it.kind == "issue") it.qty else -it.qty } }
    }
    val salesmanImeisByProduct = remember(imeis, selectedSalesmanId) {
        imeis.filter { it.status == "with_salesman" && it.salesmanId == selectedSalesmanId }
            .groupBy { it.productId }
            .mapValues { (_, list) -> list.map { it.imei }.sorted() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!canReturn) {
            OverlayWarningBanner(str(StrKey.permissionDisabledBanner))
        }
        if (user.isAdmin) {
            OverlayPickerDropdown(
                label = str(StrKey.salesman),
                selectedText = salesmen.find { it.id == selectedSalesmanId }?.fullName ?: "",
                items = salesmen,
                itemLabel = { it.fullName },
                onSelect = {
                    selectedSalesmanId = it.id
                    cart = emptyList()
                }
            )
        }

        Surface(
            shape = FirozaCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(str(StrKey.markDamaged), fontWeight = FontWeight.Medium)
                Switch(checked = damaged, onCheckedChange = { damaged = it })
            }
        }

        CartBuilder(
            mode = "return",
            salesmanId = selectedSalesmanId,
            products = products,
            cart = cart,
            onCartChange = { cart = it },
            onValidateImei = { imei, m, smId -> repo.checkImei(imei, m, smId) },
            editPrice = false,
            heldQtyByProduct = heldQtyByProduct,
            availableImeisByProduct = salesmanImeisByProduct
        )

        Button(
            onClick = {
                if (selectedSalesmanId.isBlank() || cart.isEmpty()) return@Button
                scope.launch {
                    onSetBusy(true)
                    onError(null)
                    try {
                        repo.returnStock(user.id, selectedSalesmanId, cart, damaged)
                        onCompleted(
                            if (damaged) (if (bn) "ড্যামেজ রেকর্ড হয়েছে!" else "Damaged stock recorded!")
                            else (if (bn) "মাল ফেরত নেওয়া হয়েছে!" else "Stock returned to warehouse!")
                        )
                    } catch (e: Exception) {
                        onError(e.message ?: "Return failed")
                    } finally {
                        onSetBusy(false)
                    }
                }
            },
            enabled = !busy && canReturn && selectedSalesmanId.isNotBlank() && cart.isNotEmpty(),
            colors = if (damaged) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            else ButtonDefaults.buttonColors(),
            shape = FirozaButtonShape,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(if (damaged) str(StrKey.markDamaged) else str(StrKey.returnGoods))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiveStockOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    products: List<ProductStockRow>,
    receipts: List<StockReceiptEntity>,
    initialProductId: String?,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onCompleted: (String) -> Unit
) {
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val scope = rememberCoroutineScope()

    var brandFilter by remember { mutableStateOf<String?>(null) }
    var colorFilter by remember { mutableStateOf<String?>(null) }
    val brandOptions = remember(products) { CatalogPresets.extractAllBrands(products) }
    val colorOptions = remember(products) { CatalogPresets.extractColorsFromProducts(products) }

    val matchingProducts = remember(products, brandFilter, colorFilter) {
        products.filter {
            CatalogPresets.productMatchesBrand(it, brandFilter) &&
                CatalogPresets.productMatchesColor(it, colorFilter)
        }.ifEmpty { products }
    }

    var selectedProductId by remember(initialProductId, products) {
        mutableStateOf(initialProductId ?: products.firstOrNull()?.id ?: "")
    }
    val product = remember(matchingProducts, products, selectedProductId) {
        matchingProducts.find { it.id == selectedProductId }
            ?: products.find { it.id == selectedProductId }
            ?: matchingProducts.firstOrNull()
    }
    val recentSuppliers = remember(receipts) {
        receipts.map { it.supplier.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    }
    val supplierOptions = remember(recentSuppliers) { CatalogPresets.mergeSuppliers(recentSuppliers) }

    var supplier by remember { mutableStateOf(recentSuppliers.firstOrNull() ?: "") }
    var supplierEdited by remember { mutableStateOf(false) }
    LaunchedEffect(recentSuppliers) {
        if (!supplierEdited && supplier.isBlank() && recentSuppliers.isNotEmpty()) {
            supplier = recentSuppliers.first()
        }
    }
    var purchaseRef by remember { mutableStateOf("PO-${Formatters.todayIsoDhaka().replace("-", "")}") }
    var unitCost by remember(selectedProductId) { mutableStateOf("") }
    var unitCostEdited by remember(selectedProductId) { mutableStateOf(false) }
    LaunchedEffect(selectedProductId, product?.costPrice) {
        if (!unitCostEdited && unitCost.isBlank() && product != null) {
            unitCost = Formatters.moneyInput(product.costPrice)
        }
    }
    var buttonQty by remember { mutableStateOf("1") }
    var scannedImeis by remember { mutableStateOf<List<String>>(emptyList()) }
    var note by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!user.isAdmin) {
            OverlayWarningBanner(str(StrKey.permissionDisabledBanner))
        }
        if (products.isEmpty()) {
            OverlayWarningBanner(
                if (bn) "স্টক নেওয়ার আগে মূল এ্যাপে কমপক্ষে একটি প্রোডাক্ট যোগ করুন।"
                else "Add at least one product in the main app before receiving stock."
            )
        }
        FirozaResponsivePair(
            spacing = 8.dp,
            first = { mod ->
                BrandFilterDropdown(
                    selectedBrand = brandFilter,
                    brands = brandOptions,
                    onSelectBrand = { nextBrand ->
                        brandFilter = nextBrand
                        val first = products.firstOrNull { CatalogPresets.productMatchesBrand(it, nextBrand) }
                        if (first != null) {
                            selectedProductId = first.id
                            scannedImeis = emptyList()
                        }
                    },
                    modifier = mod
                )
            },
            second = { mod ->
                ColorFilterDropdown(
                    selectedColor = colorFilter,
                    colors = colorOptions,
                    onSelectColor = { nextColor ->
                        colorFilter = nextColor
                        val first = products.firstOrNull {
                            CatalogPresets.productMatchesBrand(it, brandFilter) &&
                                CatalogPresets.productMatchesColor(it, nextColor)
                        }
                        if (first != null) {
                            selectedProductId = first.id
                            scannedImeis = emptyList()
                        }
                    },
                    modifier = mod
                )
            }
        )

        FirozaEntityDropdown(
            label = str(StrKey.products),
            selectedText = product?.let { "${it.name}${it.model?.let { m -> " ($m)" } ?: ""}" } ?: "",
            items = matchingProducts,
            itemLabel = { "${it.name}${it.model?.let { m -> " ($m)" } ?: ""}" },
            itemSubLabel = { "${str(StrKey.stock)}: ${it.stockQty} · ${Formatters.money(it.sellingPrice)}" },
            isSelected = { it.id == selectedProductId },
            searchable = matchingProducts.size > 6,
            searchFilter = { p, q -> p.name.lowercase().contains(q) || (p.model?.lowercase()?.contains(q) == true) },
            leadingIcon = Icons.Default.PhoneAndroid,
            onSelect = {
                selectedProductId = it.id
                scannedImeis = emptyList()
            }
        )

        FirozaComboDropdown(
            value = supplier,
            onValueChange = { supplier = it; supplierEdited = true; onError(null) },
            label = str(StrKey.supplier),
            options = supplierOptions,
            leadingIcon = Icons.Default.Store,
            modifier = Modifier.fillMaxWidth()
        )

        if (recentSuppliers.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                recentSuppliers.take(5).forEach { sup ->
                    AssistChip(onClick = { supplier = sup; supplierEdited = true }, label = { Text(sup) })
                }
            }
        }

        FirozaResponsivePair(
            spacing = 8.dp,
            first = { mod ->
                OutlinedTextField(
                    value = unitCost,
                    onValueChange = { unitCost = it; unitCostEdited = true; onError(null) },
                    label = { Text(str(StrKey.unitCost)) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = mod
                )
            },
            second = { mod ->
                OutlinedTextField(
                    value = purchaseRef,
                    onValueChange = { purchaseRef = it; onError(null) },
                    label = { Text(str(StrKey.purchaseReference)) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = mod
                )
            }
        )

        if (product?.isSmartphone == true) {
            ImeiScannerPanel(
                mode = "receive",
                salesmanId = "",
                alreadyInCart = scannedImeis.toSet(),
                onValidateImei = { imei, m, sm -> repo.checkImei(imei, m, sm) },
                onAccepted = { imei, _, _, _ ->
                    if (imei !in scannedImeis) scannedImeis = scannedImeis + imei
                }
            )
            if (scannedImeis.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    scannedImeis.forEach { im ->
                        InputChip(
                            selected = true,
                            onClick = { scannedImeis = scannedImeis - im },
                            label = { Text(im, fontFamily = FontFamily.Monospace) }
                        )
                    }
                }
            }
        } else {
            OutlinedTextField(
                value = buttonQty,
                onValueChange = { buttonQty = it; onError(null) },
                label = { Text(str(StrKey.quantity)) },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }

        val effectiveQty = if (product?.isSmartphone == true) scannedImeis.size else (buttonQty.toIntOrNull() ?: 0)
        val costVal = unitCost.toDoubleOrNull() ?: -1.0
        if (effectiveQty > 0 && costVal >= 0) {
            Text(
                text = "${str(StrKey.total)}: ${Formatters.money(effectiveQty * costVal)} ($effectiveQty pcs)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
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

        Button(
            onClick = {
                val p = product ?: return@Button
                val qty = if (p.isSmartphone) scannedImeis.size else (buttonQty.toIntOrNull() ?: 0)
                val cost = unitCost.toDoubleOrNull() ?: -1.0
                if (supplier.isBlank() || purchaseRef.isBlank() || qty <= 0 || cost < 0) {
                    onError(if (bn) "সাপ্লায়ার, রেফারেন্স, পরিমাণ এবং ক্রয়মূল্য দিন" else "Enter supplier, reference, quantity and unit cost")
                    return@Button
                }
                scope.launch {
                    onSetBusy(true)
                    onError(null)
                    try {
                        repo.receiveStock(
                            actorId = user.id,
                            productId = p.id,
                            imeis = if (p.isSmartphone) scannedImeis else emptyList(),
                            quantity = qty,
                            supplier = supplier,
                            purchaseReference = purchaseRef,
                            batchReference = null,
                            unitCost = cost,
                            receivedOn = Formatters.todayIsoDhaka(),
                            note = note.ifBlank { null }
                        )
                        onCompleted(if (bn) "নতুন স্টক যুক্ত হয়েছে!" else "Stock received!")
                    } catch (e: Exception) {
                        onError(e.message ?: "Receive failed")
                    } finally {
                        onSetBusy(false)
                    }
                }
            },
            enabled = !busy && user.isAdmin && product != null && effectiveQty > 0,
            shape = FirozaButtonShape,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(str(StrKey.receiveStock))
        }
    }
}

@Composable
fun PaySupplierOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    suppliers: List<SupplierBalanceRow>,
    initialSupplier: String?,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onCompleted: (String) -> Unit
) {
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val scope = rememberCoroutineScope()
    val sorted = remember(suppliers) { suppliers.sortedByDescending { it.due } }
    var selectedName by remember(initialSupplier, sorted) {
        mutableStateOf(
            initialSupplier?.takeIf { s -> sorted.any { it.supplier.equals(s, true) } }
                ?: sorted.firstOrNull { it.due > 0.01 }?.supplier
                ?: sorted.firstOrNull()?.supplier
                ?: ""
        )
    }
    val selected = remember(sorted, selectedName) { sorted.find { it.supplier.equals(selectedName, true) } }
    var amount by remember(selectedName) {
        mutableStateOf(selected?.due?.takeIf { it > 0.01 }?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var note by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!user.isAdmin) {
            OverlayWarningBanner(str(StrKey.permissionDisabledBanner))
        }
        OverlayPickerDropdown(
            label = str(StrKey.supplier),
            selectedText = selected?.let { "${it.supplier} · ${Formatters.money(it.due)}" } ?: "",
            items = sorted,
            itemLabel = { "${it.supplier} (${str(StrKey.due)}: ${Formatters.money(it.due)})" },
            onSelect = { selectedName = it.supplier }
        )

        if (selected != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${str(StrKey.due)}: ${Formatters.money(selected.due)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected.due > 0.01) MaterialTheme.colorScheme.error else LocalSemanticColors.current.success,
                    fontWeight = FontWeight.Bold
                )
                if (selected.due > 0.01) {
                    AssistChip(
                        onClick = { amount = if (selected.due % 1.0 == 0.0) selected.due.toLong().toString() else selected.due.toString() },
                        label = { Text(str(StrKey.fullDueChip)) }
                    )
                }
            }
        }

        FirozaResponsivePair(
            spacing = 8.dp,
            first = { mod ->
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it; onError(null) },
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
                    value = note,
                    onValueChange = { note = it },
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
                val amt = amount.toDoubleOrNull() ?: 0.0
                if (selectedName.isBlank() || amt <= 0) {
                    onError(if (bn) "সঠিক পরিশোধ পরিমাণ লিখুন" else "Enter valid amount")
                    return@Button
                }
                scope.launch {
                    onSetBusy(true)
                    onError(null)
                    try {
                        repo.recordSupplierPayment(user.id, selectedName, amt, note.ifBlank { null })
                        onCompleted(if (bn) "সাপ্লায়ার পরিশোধ সম্পন্ন!" else "Supplier payment recorded!")
                    } catch (e: Exception) {
                        onError(e.message ?: "Payment failed")
                    } finally {
                        onSetBusy(false)
                    }
                }
            },
            enabled = !busy && user.isAdmin && selectedName.isNotBlank() && (selected?.due ?: 0.0) > 0.01,
            shape = FirozaButtonShape,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(str(StrKey.paySupplier))
        }
    }
}

@Composable
fun ImeiLookupOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    initialImei: String?,
    autoScan: Boolean,
    autoStartNonce: Int = 0,
    onTriggerSell: (imei: String, salesmanId: String?) -> Unit,
    onTriggerIssue: (imei: String) -> Unit
) {
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val semantic = LocalSemanticColors.current
    val scope = rememberCoroutineScope()

    var query by remember(initialImei) { mutableStateOf(initialImei.orEmpty()) }
    var detail by remember(initialImei) { mutableStateOf<WidgetImeiLookupDetail?>(null) }
    var searched by remember(initialImei) { mutableStateOf(false) }

    LaunchedEffect(initialImei) {
        if (!initialImei.isNullOrBlank()) {
            query = initialImei
            detail = repo.lookupImeiDetails(initialImei)
            searched = true
        } else {
            detail = null
            searched = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ImeiScannerPanel(
            mode = "lookup",
            salesmanId = "",
            alreadyInCart = emptySet(),
            autoStartScan = autoScan,
            autoStartNonce = autoStartNonce,
            onValidateImei = { imei, _, _ ->
                val d = repo.lookupImeiDetails(imei)
                if (d == null) {
                    ImeiCheckResult(ok = false, message = if (bn) "এই IMEI ডাটাবেজে নেই" else "IMEI not found in inventory")
                } else {
                    ImeiCheckResult(ok = true, message = d.productName, productId = d.productId, productName = d.productName, sellingPrice = d.sellingPrice)
                }
            },
            onAccepted = { imei, _, _, _ ->
                query = imei
                scope.launch {
                    detail = repo.lookupImeiDetails(imei)
                    searched = true
                }
            }
        )

        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; searched = false },
                label = { Text(if (bn) "IMEI লিখুন" else "Enter IMEI") },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    scope.launch {
                        detail = repo.lookupImeiDetails(query)
                        searched = true
                    }
                },
                enabled = query.isNotBlank(),
                shape = FirozaButtonShape,
                modifier = Modifier.padding(top = 6.dp).height(52.dp)
            ) {
                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (bn) "খুঁজুন" else "Find")
            }
        }

        if (searched && detail == null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = FirozaCardShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (bn) "কোনো ফলাফল পাওয়া যায়নি।" else "No matching IMEI found.",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        detail?.let { d ->
            val (statusLabel, sBg, sFg) = when (d.status) {
                "in_stock" -> Triple(str(StrKey.inStockStatus), MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                "with_salesman" -> Triple(str(StrKey.withSalesmanStatus), semantic.warningContainer, semantic.warning)
                "sold" -> Triple(str(StrKey.soldStatus), semantic.successContainer, semantic.success)
                else -> Triple(str(StrKey.damagedStatus), MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error)
            }
            Card(
                shape = FirozaCardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = d.productName + (d.productModel?.let { " ($it)" } ?: ""),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(d.imei, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                        }
                        StatusPill(statusLabel, sBg, sFg)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${str(StrKey.sellingPrice)}: ${Formatters.money(d.sellingPrice)}", style = MaterialTheme.typography.bodySmall)
                        d.unitCost?.let {
                            Text("${str(StrKey.unitCost)}: ${Formatters.money(it)}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    d.salesmanName?.let {
                        Text("${str(StrKey.salesman)}: $it", style = MaterialTheme.typography.bodySmall)
                    }
                    d.retailerName?.let {
                        Text("${str(StrKey.retailer)}: $it", style = MaterialTheme.typography.bodySmall)
                    }
                    if (!d.supplier.isNullOrBlank()) {
                        Text("${str(StrKey.supplier)}: ${d.supplier} (${d.receivedOn ?: ""})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (d.status == "in_stock" && user.isAdmin) {
                            Button(
                                onClick = { onTriggerIssue(d.imei) },
                                shape = FirozaButtonShape,
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                            ) {
                                Text(str(StrKey.stockIssue), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (d.status == "with_salesman" && (user.isAdmin || user.permissions.sales)) {
                            Button(
                                onClick = { onTriggerSell(d.imei, d.salesmanId) },
                                shape = FirozaButtonShape,
                                modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                            ) {
                                Text(str(StrKey.newSale), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DealerBlockOverlayForm(
    user: CurrentUser,
    repo: FirozaRepository,
    riskRows: List<DealerRiskRow>,
    initialRetailerId: String?,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onSwitchToCollect: (String) -> Unit,
    onCompleted: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val scope = rememberCoroutineScope()

    var selectedId by remember(initialRetailerId, riskRows) {
        mutableStateOf(
            initialRetailerId?.takeIf { id -> riskRows.any { it.facts.id == id } }
                ?: riskRows.firstOrNull()?.facts?.id
                ?: ""
        )
    }
    val row = remember(riskRows, selectedId) { riskRows.find { it.facts.id == selectedId } }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OverlayPickerDropdown(
            label = str(StrKey.retailer),
            selectedText = row?.let { "${it.facts.name} · ${Formatters.money(it.facts.totalDue)}" } ?: "",
            items = riskRows,
            itemLabel = { r ->
                val scoreTxt = r.score?.let { " [$it/100]" } ?: ""
                "${r.facts.name}$scoreTxt · ${Formatters.money(r.facts.totalDue)}"
            },
            onSelect = { selectedId = it.facts.id }
        )

        row?.let { r ->
            val isBlocked = r.facts.blocked
            Card(
                shape = FirozaCardShape,
                colors = CardDefaults.cardColors(
                    containerColor = if (isBlocked) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f)
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(
                    1.dp,
                    if (isBlocked) MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            r.facts.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        r.score?.let { sc ->
                            val bg = when {
                                sc >= 70 -> MaterialTheme.colorScheme.errorContainer
                                sc >= 40 -> LocalSemanticColors.current.warningContainer
                                else -> LocalSemanticColors.current.successContainer
                            }
                            val fg = when {
                                sc >= 70 -> MaterialTheme.colorScheme.error
                                sc >= 40 -> LocalSemanticColors.current.warning
                                else -> LocalSemanticColors.current.success
                            }
                            StatusPill("${str(StrKey.riskScore)}: $sc/100", bg, fg)
                        }
                    }
                    Text("${str(StrKey.totalDue)}: ${Formatters.money(r.facts.totalDue)} · ${str(StrKey.overdueBalance)}: ${Formatters.money(r.facts.overdueAmount)} (${r.facts.ageDays}d)")
                    val reason = if (bn) r.reasonBn else r.reasonEn
                    if (!reason.isNullOrBlank()) {
                        Text(reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = if (isBlocked) str(StrKey.unblockConfirm) else str(StrKey.blockConfirm),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (!r.facts.phone.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${r.facts.phone}"))
                            context.startActivity(dial)
                        },
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (bn) "কল" else "Call", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = { onSwitchToCollect(r.facts.id) },
                    shape = FirozaButtonShape,
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                ) {
                    Text(str(StrKey.collectPayment), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            if (user.isAdmin) {
                Button(
                    onClick = {
                        scope.launch {
                            onSetBusy(true)
                            onError(null)
                            try {
                                repo.setDealerBlock(user.id, r.facts.id, !isBlocked, confirmed = true)
                                onCompleted(
                                    if (!isBlocked) (if (bn) "ডিলার ব্লক করা হয়েছে" else "Dealer blocked")
                                    else (if (bn) "ডিলার আনব্লক করা হয়েছে" else "Dealer unblocked")
                                )
                            } catch (e: Exception) {
                                onError(e.message ?: "Action failed")
                            } finally {
                                onSetBusy(false)
                            }
                        }
                    },
                    enabled = !busy,
                    shape = FirozaButtonShape,
                    colors = if (!isBlocked) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    else ButtonDefaults.buttonColors(),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(if (isBlocked) Icons.Default.CheckCircle else Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBlocked) str(StrKey.unblockDealer) else str(StrKey.blockDealer))
                }
            }
        }
    }
}
