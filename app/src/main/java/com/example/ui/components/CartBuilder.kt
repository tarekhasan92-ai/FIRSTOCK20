package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CartLine
import com.example.domain.ImeiCheckResult
import com.example.domain.ProductStockRow
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CartBuilder(
    mode: String, // "issue" | "sale" | "return"
    salesmanId: String,
    products: List<ProductStockRow>,
    cart: List<CartLine>,
    onCartChange: (List<CartLine>) -> Unit,
    onValidateImei: suspend (imei: String, mode: String, salesmanId: String) -> ImeiCheckResult,
    editPrice: Boolean = false,
    onlyProductIds: Set<String>? = null,
    heldQtyByProduct: Map<String, Int>? = null,
    availableImeisByProduct: Map<String, List<String>> = emptyMap(),
    autoStartScan: Boolean = false,
    autoStartNonce: Int = 0,
    initialProductId: String? = null
) {
    val semantic = LocalSemanticColors.current
    val alreadyImeis = remember(cart) { cart.flatMap { it.imeis }.toSet() }
    val cartByProductId = remember(cart) { cart.associateBy { it.productId } }

    var catalogSearch by remember { mutableStateOf("") }
    var selectedBrand by remember { mutableStateOf<String?>(null) }
    var selectedColor by remember { mutableStateOf<String?>(null) }
    var quickPickProductId by remember { mutableStateOf<String?>(null) }
    // 0 = All, 1 = Smartphone, 2 = Button Phone, 3 = Selected only
    var typeFilter by remember { mutableIntStateOf(0) }
    val expandedProducts = remember { mutableStateMapOf<String, Boolean>() }

    fun availFor(p: ProductStockRow): Int {
        return if (heldQtyByProduct != null) {
            heldQtyByProduct[p.id] ?: 0
        } else if (p.isSmartphone) {
            availableImeisByProduct[p.id]?.size ?: p.stockQty
        } else {
            p.stockQty
        }
    }

    val eligibleProducts = remember(products, onlyProductIds, heldQtyByProduct, availableImeisByProduct, cartByProductId) {
        products.filter { p ->
            val allowed = onlyProductIds == null || p.id in onlyProductIds
            val avail = availFor(p)
            allowed && (avail > 0 || p.id in cartByProductId)
        }
    }

    val availableBrands = remember(eligibleProducts) {
        CatalogPresets.extractAllBrands(eligibleProducts)
    }
    val availableColors = remember(eligibleProducts) {
        CatalogPresets.extractColorsFromProducts(eligibleProducts)
    }

    val filteredCatalog = remember(eligibleProducts, catalogSearch, typeFilter, selectedBrand, selectedColor, quickPickProductId, cartByProductId, availableImeisByProduct) {
        val q = catalogSearch.trim().lowercase()
        val list = eligibleProducts.filter { p ->
            val matchesType = when (typeFilter) {
                1 -> p.isSmartphone
                2 -> !p.isSmartphone
                3 -> p.id in cartByProductId
                else -> true
            }
            val matchesBrand = CatalogPresets.productMatchesBrand(p, selectedBrand)
            val matchesColor = CatalogPresets.productMatchesColor(p, selectedColor)
            val imeiList = availableImeisByProduct[p.id].orEmpty()
            val matchesSearch = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                (p.model?.lowercase()?.contains(q) == true) ||
                imeiList.any { it.lowercase().contains(q) }
            matchesType && matchesBrand && matchesColor && matchesSearch
        }
        if (quickPickProductId != null) {
            list.sortedByDescending { it.id == quickPickProductId }
        } else {
            list
        }
    }

    fun addImeiToCart(imei: String, productId: String, productName: String, sellingPrice: Double) {
        val existing = cart.find { it.productId == productId && it.isSmart }
        if (existing != null && imei in existing.imeis) return
        val updated = if (existing != null) {
            cart.map {
                if (it.productId == productId && it.isSmart) {
                    val nextImeis = it.imeis + imei
                    it.copy(imeis = nextImeis, qty = nextImeis.size)
                } else it
            }
        } else {
            cart + CartLine(
                productId = productId,
                name = productName,
                isSmart = true,
                qty = 1,
                unitPrice = sellingPrice,
                imeis = listOf(imei)
            )
        }
        onCartChange(updated)
    }

    fun toggleImei(p: ProductStockRow, imei: String) {
        val existing = cart.find { it.productId == p.id && it.isSmart }
        if (existing != null && imei in existing.imeis) {
            val next = existing.imeis.filter { it != imei }
            val updated = if (next.isEmpty()) {
                cart.filterNot { it.productId == p.id && it.isSmart }
            } else {
                cart.map {
                    if (it.productId == p.id && it.isSmart) it.copy(imeis = next, qty = next.size) else it
                }
            }
            onCartChange(updated)
        } else {
            addImeiToCart(imei, p.id, p.name, p.sellingPrice)
        }
    }

    fun setImeisForProduct(p: ProductStockRow, imeis: List<String>) {
        val clean = imeis.distinct()
        val updated = if (clean.isEmpty()) {
            cart.filterNot { it.productId == p.id && it.isSmart }
        } else {
            val existing = cart.find { it.productId == p.id && it.isSmart }
            if (existing != null) {
                cart.map {
                    if (it.productId == p.id && it.isSmart) it.copy(imeis = clean, qty = clean.size) else it
                }
            } else {
                cart + CartLine(
                    productId = p.id,
                    name = p.name,
                    isSmart = true,
                    qty = clean.size,
                    unitPrice = p.sellingPrice,
                    imeis = clean
                )
            }
        }
        onCartChange(updated)
    }

    fun setButtonQty(p: ProductStockRow, rawQty: Int) {
        val maxAvail = availFor(p).coerceAtLeast(0)
        val clamped = rawQty.coerceIn(0, maxAvail)
        val existing = cart.find { it.productId == p.id && !it.isSmart }
        val updated = when {
            clamped <= 0 -> cart.filterNot { it.productId == p.id && !it.isSmart }
            existing != null -> cart.map {
                if (it.productId == p.id && !it.isSmart) it.copy(qty = clamped) else it
            }
            else -> cart + CartLine(
                productId = p.id,
                name = p.name,
                isSmart = false,
                qty = clamped,
                unitPrice = p.sellingPrice,
                imeis = emptyList()
            )
        }
        onCartChange(updated)
    }

    var appliedInitialProduct by remember(initialProductId) { mutableStateOf(false) }
    LaunchedEffect(initialProductId, eligibleProducts) {
        if (!appliedInitialProduct && !initialProductId.isNullOrBlank()) {
            val match = eligibleProducts.find { it.id == initialProductId }
            if (match != null) {
                appliedInitialProduct = true
                quickPickProductId = match.id
                if (match.isSmartphone) {
                    expandedProducts[match.id] = true
                } else if ((cartByProductId[match.id]?.qty ?: 0) == 0 && availFor(match) > 0) {
                    setButtonQty(match, 1)
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Barcode / IMEI scanner panel
        FirozaSectionCard(
            title = str(StrKey.scanBarcodeTitle),
            collapsible = true,
            initialExpanded = true,
            toggleTestTag = "cart_scanner_toggle"
        ) {
            ImeiScannerPanel(
                mode = mode,
                salesmanId = salesmanId,
                alreadyInCart = alreadyImeis,
                onValidateImei = onValidateImei,
                autoStartScan = autoStartScan,
                autoStartNonce = autoStartNonce,
                onAccepted = { imei, productId, productName, sellingPrice ->
                    addImeiToCart(imei, productId, productName, sellingPrice)
                }
            )
        }

        // Unified multi-product selector list (Smartphones with variants & IMEIs + Button phones with qty steppers)
        if (eligibleProducts.isNotEmpty()) {
            FirozaSectionCard(
                title = str(StrKey.multiSelectCatalog),
                subtitle = "${filteredCatalog.size} / ${eligibleProducts.size}",
                collapsible = true,
                initialExpanded = true,
                toggleTestTag = "cart_catalog_toggle"
            ) {
                Column(
                    modifier = Modifier.animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = catalogSearch,
                        onValueChange = { catalogSearch = it },
                        placeholder = { Text(str(StrKey.searchProduct)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (catalogSearch.isNotEmpty()) {
                                IconButton(onClick = { catalogSearch = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = str(StrKey.clearAll))
                                }
                            }
                        },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cart_catalog_search_input")
                    )

                    FirozaResponsivePair(
                        minTwoColumnWidth = 280.dp,
                        first = { mod ->
                            BrandFilterDropdown(
                                selectedBrand = selectedBrand,
                                brands = availableBrands,
                                onSelectBrand = {
                                    selectedBrand = it
                                    quickPickProductId = null
                                },
                                modifier = mod.testTag("cart_brand_dropdown")
                            )
                        },
                        second = { mod ->
                            ColorFilterDropdown(
                                selectedColor = selectedColor,
                                colors = availableColors,
                                onSelectColor = {
                                    selectedColor = it
                                    quickPickProductId = null
                                },
                                modifier = mod.testTag("cart_color_dropdown")
                            )
                        }
                    )

                    val quickSelectedProd = filteredCatalog.find { it.id == quickPickProductId }
                    FirozaEntityDropdown(
                        label = str(StrKey.selectProduct),
                        selectedText = quickSelectedProd?.let {
                            "${it.name}${it.model?.let { m -> " ($m)" } ?: ""} · ${Formatters.money(it.sellingPrice)}"
                        } ?: "",
                        items = filteredCatalog,
                        itemLabel = { p ->
                            "${p.name}${p.model?.let { m -> " ($m)" } ?: ""}"
                        },
                        itemSubLabel = { p ->
                            val qty = cartByProductId[p.id]?.qty ?: 0
                            val avail = availFor(p)
                            "${Formatters.money(p.sellingPrice)} · ${str(StrKey.stock)}: $avail" +
                                if (qty > 0) " · ${str(StrKey.selectedCountLabel)}: $qty" else ""
                        },
                        isSelected = { it.id == quickPickProductId || it.id in cartByProductId },
                        searchable = true,
                        searchFilter = { p, q ->
                            p.name.lowercase().contains(q) || (p.model?.lowercase()?.contains(q) == true)
                        },
                        onSelect = { p ->
                            quickPickProductId = p.id
                            if (p.isSmartphone) {
                                expandedProducts[p.id] = true
                            } else if ((cartByProductId[p.id]?.qty ?: 0) == 0 && availFor(p) > 0) {
                                setButtonQty(p, 1)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cart_quick_product_dropdown")
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = typeFilter == 0,
                            onClick = { typeFilter = 0 },
                            label = { Text("${str(StrKey.allTypes)} (${eligibleProducts.size})") }
                        )
                        FilterChip(
                            selected = typeFilter == 1,
                            onClick = { typeFilter = 1 },
                            label = { Text(str(StrKey.smartphone)) }
                        )
                        FilterChip(
                            selected = typeFilter == 2,
                            onClick = { typeFilter = 2 },
                            label = { Text(str(StrKey.buttonPhone)) }
                        )
                        FilterChip(
                            selected = typeFilter == 3,
                            onClick = { typeFilter = 3 },
                            label = { Text("${str(StrKey.selectedOnly)} (${cart.sumOf { it.qty }})") }
                        )
                    }

                    // Batch helper actions: Select All In-Hand (great for SR settlement/return) + Clear Cart
                    if (mode == "return" || cart.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (mode == "return") {
                                OutlinedButton(
                                    onClick = {
                                        val allLines = eligibleProducts.mapNotNull { p ->
                                            val avail = availFor(p)
                                            if (p.isSmartphone) {
                                                val ims = availableImeisByProduct[p.id].orEmpty()
                                                if (ims.isEmpty()) null
                                                else CartLine(p.id, p.name, true, ims.size, p.sellingPrice, ims)
                                            } else {
                                                if (avail <= 0) null
                                                else CartLine(p.id, p.name, false, avail, p.sellingPrice, emptyList())
                                            }
                                        }
                                        onCartChange(allLines)
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("cart_select_all_held_btn")
                                ) {
                                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(str(StrKey.selectAllHeld), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (cart.isNotEmpty()) {
                                TextButton(
                                    onClick = { onCartChange(emptyList()) },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("cart_clear_all_btn")
                                ) {
                                    Text(str(StrKey.clearAll), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    if (filteredCatalog.isEmpty()) {
                        EmptyStateBanner(message = str(StrKey.noData))
                    } else {
                        val autoExpandSmart = filteredCatalog.count { it.isSmartphone } <= 3
                        filteredCatalog.forEach { p ->
                            key(p.id) {
                                val avail = availFor(p)
                                val cartLine = cartByProductId[p.id]

                                if (p.isSmartphone) {
                                    val availImeis = availableImeisByProduct[p.id].orEmpty()
                                    val selectedImeis = cartLine?.imeis.orEmpty()
                                    val isSelected = selectedImeis.isNotEmpty()
                                    val expanded = expandedProducts[p.id] ?: (autoExpandSmart || isSelected || catalogSearch.isNotBlank())

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { expandedProducts[p.id] = !expanded }
                                                    .minimumInteractiveComponentSize()
                                                    .padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = p.name + if (!p.model.isNullOrBlank()) " · ${p.model}" else "",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${Formatters.money(p.sellingPrice)} · ${str(StrKey.stock)}: ${availImeis.size.coerceAtLeast(avail)} · ${selectedImeis.size} ${str(StrKey.selectedCountLabel)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Icon(
                                                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                    contentDescription = if (expanded) "Collapse" else "Expand",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(start = 8.dp)
                                                )
                                            }

                                            AnimatedVisibility(visible = expanded) {
                                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    if (availImeis.isNotEmpty()) {
                                                        val allChecked = availImeis.all { it in selectedImeis }
                                                        FilterChip(
                                                            selected = allChecked,
                                                            onClick = {
                                                                if (allChecked) setImeisForProduct(p, emptyList())
                                                                else setImeisForProduct(p, availImeis)
                                                            },
                                                            leadingIcon = if (allChecked) {
                                                                {
                                                                    Icon(
                                                                        Icons.Default.DoneAll,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(16.dp)
                                                                    )
                                                                }
                                                            } else null,
                                                            label = {
                                                                Text(
                                                                    text = "${str(StrKey.selectAllImeis)} (${availImeis.size})",
                                                                    style = MaterialTheme.typography.labelSmall
                                                                )
                                                            }
                                                        )
                                                    }
                                                    if (availImeis.isEmpty()) {
                                                        Text(
                                                            text = str(StrKey.noAvailableImeis),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    } else {
                                                        val q = catalogSearch.trim().lowercase()
                                                        val shownImeis = if (q.isEmpty() || p.name.lowercase().contains(q) || (p.model?.lowercase()?.contains(q) == true)) {
                                                            availImeis
                                                        } else {
                                                            availImeis.filter { it.lowercase().contains(q) }
                                                        }
                                                        FlowRow(
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            shownImeis.forEach { im ->
                                                                val checked = im in selectedImeis
                                                                FilterChip(
                                                                    selected = checked,
                                                                    onClick = { toggleImei(p, im) },
                                                                    leadingIcon = if (checked) {
                                                                        {
                                                                            Icon(
                                                                                Icons.Default.Check,
                                                                                contentDescription = null,
                                                                                modifier = Modifier.size(15.dp)
                                                                            )
                                                                        }
                                                                    } else null,
                                                                    label = {
                                                                        Text(
                                                                            text = im,
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            fontFamily = FontFamily.Monospace
                                                                        )
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    // BUTTON PHONE ROW (clean compact stepper pill)
                                    val selectedQty = cartLine?.qty ?: 0
                                    val isSelected = selectedQty > 0
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSelected) {
                                            semantic.successContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) semantic.success.copy(alpha = 0.6f)
                                            else MaterialTheme.colorScheme.outlineVariant
                                        )
                                    ) {
                                        val stepper: @Composable () -> Unit = {
                                            Surface(
                                                shape = FirozaFieldShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isSelected) semantic.success else MaterialTheme.colorScheme.outline
                                                )
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.height(44.dp)
                                                ) {
                                                    IconButton(
                                                        onClick = { setButtonQty(p, selectedQty - 1) },
                                                        enabled = selectedQty > 0,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .size(40.dp)
                                                            .testTag("catalog_btn_minus_${p.id}")
                                                    ) {
                                                        Icon(Icons.Default.Remove, contentDescription = "-", modifier = Modifier.size(16.dp))
                                                    }
                                                    Box(
                                                        modifier = Modifier.width(40.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        BasicTextField(
                                                            value = if (selectedQty == 0) "" else selectedQty.toString(),
                                                            onValueChange = { txt ->
                                                                val digits = txt.filter(Char::isDigit)
                                                                setButtonQty(p, digits.toIntOrNull() ?: 0)
                                                            },
                                                            singleLine = true,
                                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                fontWeight = FontWeight.Bold,
                                                                textAlign = TextAlign.Center
                                                            ),
                                                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                            decorationBox = { innerTextField ->
                                                                if (selectedQty == 0) {
                                                                    Text(
                                                                        text = "0",
                                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                                                            fontWeight = FontWeight.Medium,
                                                                            textAlign = TextAlign.Center
                                                                        ),
                                                                        modifier = Modifier.fillMaxWidth()
                                                                    )
                                                                }
                                                                innerTextField()
                                                            },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("catalog_btn_qty_${p.id}")
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { setButtonQty(p, selectedQty + 1) },
                                                        enabled = selectedQty < avail,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .size(40.dp)
                                                            .testTag("catalog_btn_plus_${p.id}")
                                                    ) {
                                                        Icon(Icons.Default.Add, contentDescription = "+", modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        BoxWithConstraints(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                        ) {
                                            if (maxWidth >= 320.dp) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = p.name + if (!p.model.isNullOrBlank()) " (${p.model})" else "",
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${Formatters.money(p.sellingPrice)} · ${str(StrKey.stock)}: $avail",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    stepper()
                                                }
                                            } else {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Text(
                                                        text = p.name + if (!p.model.isNullOrBlank()) " (${p.model})" else "",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "${Formatters.money(p.sellingPrice)} · ${str(StrKey.stock)}: $avail",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                                                        )
                                                        stepper()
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

        // Consolidated Cart lines summary & editable sale pricing
        if (cart.isNotEmpty()) {
            FirozaSectionCard(
                title = "${str(StrKey.items)} (${cart.sumOf { it.qty }})",
                subtitle = Formatters.money(cart.sumOf { it.qty * it.unitPrice }),
                collapsible = true,
                initialExpanded = true,
                toggleTestTag = "cart_summary_toggle"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    cart.forEachIndexed { idx, line ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = line.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${str(StrKey.qty)}: ${line.qty} × ${Formatters.money(line.unitPrice)} = ${Formatters.money(line.qty * line.unitPrice)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            onCartChange(cart.filterIndexed { i, _ -> i != idx })
                                        },
                                        modifier = Modifier.testTag("cart_remove_line_$idx")
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = str(StrKey.remove),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                if (editPrice) {
                                    var priceStr by remember(line.productId, line.unitPrice) {
                                        mutableStateOf(
                                            if (line.unitPrice % 1.0 == 0.0) line.unitPrice.toLong().toString()
                                            else line.unitPrice.toString()
                                        )
                                    }
                                    OutlinedTextField(
                                        value = priceStr,
                                        onValueChange = { raw ->
                                            priceStr = raw
                                            val parsed = raw.toDoubleOrNull()
                                            if (parsed != null && parsed >= 0) {
                                                onCartChange(
                                                    cart.mapIndexed { i, item ->
                                                        if (i == idx) item.copy(unitPrice = parsed) else item
                                                    }
                                                )
                                            }
                                        },
                                        label = { Text(str(StrKey.price)) },
                                        singleLine = true,
                                        shape = FirozaFieldShape,
                                        colors = firozaFieldColors(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("cart_price_input_$idx")
                                    )
                                }

                                if (line.imeis.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        line.imeis.forEach { im ->
                                            InputChip(
                                                selected = false,
                                                onClick = {
                                                    val nextImeis = line.imeis.filter { it != im }
                                                    if (nextImeis.isEmpty()) {
                                                        onCartChange(cart.filterIndexed { i, _ -> i != idx })
                                                    } else {
                                                        onCartChange(
                                                            cart.mapIndexed { i, item ->
                                                                if (i == idx) item.copy(imeis = nextImeis, qty = nextImeis.size)
                                                                else item
                                                            }
                                                        )
                                                    }
                                                },
                                                label = { Text(im, style = MaterialTheme.typography.labelSmall) },
                                                trailingIcon = {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = str(StrKey.remove)
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = str(StrKey.total),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = Formatters.money(cart.sumOf { it.qty * it.unitPrice }),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
