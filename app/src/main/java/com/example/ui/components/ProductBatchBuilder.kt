package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.NewProductDraft
import com.example.domain.ProductStockRow
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.util.Formatters

private data class SmartphoneVariantRowState(
    val id: Int,
    val ramRom: String = "",
    val color: String = "",
    val price: String = ""
)

private data class ButtonModelRowState(
    val id: Int,
    val brand: String = "",
    val modelName: String = "",
    val color: String = "",
    val price: String = ""
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductAddComposer(
    busy: Boolean,
    existingProducts: List<ProductStockRow> = emptyList(),
    onAddBatch: (List<NewProductDraft>) -> Unit,
    onShowToast: (String) -> Unit
) {
    // 0 = Smartphone with Variants, 1 = Button Phone multi-model list
    var tabIndex by remember { mutableIntStateOf(0) }
    var nextRowId by remember { mutableIntStateOf(100) }
    val expandedRowMap = remember { mutableStateMapOf<Int, Boolean>() }

    val brandOptions = remember(existingProducts) {
        CatalogPresets.extractAllBrands(existingProducts)
    }

    // Smartphone with variants state
    var smartBrand by remember { mutableStateOf("") }
    var smartModel by remember { mutableStateOf("") }
    var smartThreshold by remember { mutableStateOf("") }
    val smartVariants = remember {
        mutableStateListOf(
            SmartphoneVariantRowState(id = 1),
            SmartphoneVariantRowState(id = 2)
        )
    }

    // Button phone sequential list state
    val buttonRows = remember {
        mutableStateListOf(
            ButtonModelRowState(id = 51),
            ButtonModelRowState(id = 52)
        )
    }

    val queuedDrafts = remember { mutableStateListOf<NewProductDraft>() }

    fun extractActiveSmartDrafts(): List<NewProductDraft> {
        val fullName = CatalogPresets.composeProductName(smartBrand, smartModel)
        if (fullName.isEmpty()) return emptyList()
        val th = smartThreshold.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val nonEmptyRows = smartVariants.count {
            it.ramRom.isNotBlank() || it.color.isNotBlank() || it.price.isNotBlank()
        }
        return smartVariants.mapNotNull { row ->
            val p = row.price.trim().toDoubleOrNull()
            val spec = CatalogPresets.buildVariantSpec(row.ramRom, row.color)
            if (p != null && p >= 0 && (spec != null || nonEmptyRows <= 1)) {
                NewProductDraft(
                    name = fullName,
                    model = spec,
                    sellingPrice = p,
                    isSmartphone = true,
                    lowStockThreshold = th
                )
            } else {
                null
            }
        }
    }

    fun extractActiveButtonDrafts(): List<NewProductDraft> {
        return buttonRows.mapNotNull { row ->
            val fullName = CatalogPresets.composeProductName(row.brand, row.modelName)
            val p = row.price.trim().toDoubleOrNull()
            if (fullName.isNotEmpty() && p != null && p >= 0) {
                NewProductDraft(
                    name = fullName,
                    model = row.color.trim().ifBlank { null },
                    sellingPrice = p,
                    isSmartphone = false,
                    lowStockThreshold = 0
                )
            } else {
                null
            }
        }
    }

    fun clearSmartForm() {
        smartBrand = ""
        smartModel = ""
        smartThreshold = ""
        smartVariants.clear()
        smartVariants.add(SmartphoneVariantRowState(id = nextRowId++))
        smartVariants.add(SmartphoneVariantRowState(id = nextRowId++))
    }

    fun clearButtonRows() {
        buttonRows.clear()
        buttonRows.add(ButtonModelRowState(id = nextRowId++))
        buttonRows.add(ButtonModelRowState(id = nextRowId++))
    }

    val activeValidCount = if (tabIndex == 0) {
        extractActiveSmartDrafts().size
    } else {
        extractActiveButtonDrafts().size
    }
    val totalReadyCount = queuedDrafts.size + activeValidCount

    FirozaSectionCard(
        title = "${str(StrKey.add)} ${str(StrKey.products)}",
        subtitle = if (totalReadyCount > 0) {
            "${str(StrKey.pendingBatchQueue)}: $totalReadyCount"
        } else {
            "${str(StrKey.smartphoneWithVariants)} / ${str(StrKey.buttonPhoneList)}"
        },
        headerAction = if (totalReadyCount > 0) {
            {
                StatusPill(
                    text = "$totalReadyCount",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        } else null,
        collapsible = true,
        initialExpanded = existingProducts.isEmpty(),
        toggleTestTag = "products_add_section_toggle"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FirozaResponsiveTabBar(
                tabs = listOf(
                    FirozaTabItem(
                        label = str(StrKey.smartphoneWithVariants),
                        icon = Icons.Default.Smartphone,
                        testTag = "product_mode_smart_btn"
                    ),
                    FirozaTabItem(
                        label = str(StrKey.buttonPhoneList),
                        icon = Icons.Default.Dialpad,
                        testTag = "product_mode_button_btn"
                    )
                ),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it },
                minSingleRowWidthPerTab = 152.dp
            )

            if (tabIndex == 0) {
                FirozaResponsivePair(
                    minTwoColumnWidth = 300.dp,
                    firstWeight = 1.25f,
                    secondWeight = 0.75f,
                    first = { mod ->
                        FirozaComboDropdown(
                            value = smartBrand,
                            onValueChange = { smartBrand = it },
                            label = str(StrKey.brand),
                            options = brandOptions,
                            leadingIcon = Icons.Default.PhoneAndroid,
                            modifier = mod.testTag("product_brand_dropdown")
                        )
                    },
                    second = { mod ->
                        OutlinedTextField(
                            value = smartThreshold,
                            onValueChange = { smartThreshold = it.filter(Char::isDigit) },
                            label = { Text(str(StrKey.stockThreshold), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            placeholder = { Text("0") },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = mod
                        )
                    }
                )

                OutlinedTextField(
                    value = smartModel,
                    onValueChange = { smartModel = it },
                    label = { Text("${str(StrKey.modelName)} (e.g. Spark 20, Note 13)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    smartVariants.forEachIndexed { idx, row ->
                        val rowExpanded = expandedRowMap[row.id] ?: true
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { expandedRowMap[row.id] = !rowExpanded }
                                        .minimumInteractiveComponentSize(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val combinedSpec = CatalogPresets.buildVariantSpec(row.ramRom, row.color)
                                    Text(
                                        text = if (combinedSpec != null) "#${idx + 1} · $combinedSpec"
                                        else "#${idx + 1} · ${str(StrKey.variantSpecHint)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                smartVariants.add(
                                                    idx + 1,
                                                    SmartphoneVariantRowState(
                                                        id = nextRowId++,
                                                        ramRom = row.ramRom,
                                                        color = "",
                                                        price = row.price
                                                    )
                                                )
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize().size(40.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.ContentCopy,
                                                contentDescription = "Duplicate variant",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        if (smartVariants.size > 1) {
                                            IconButton(
                                                onClick = { smartVariants.removeAt(idx) },
                                                modifier = Modifier.minimumInteractiveComponentSize().size(40.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = str(StrKey.remove),
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { expandedRowMap[row.id] = !rowExpanded },
                                            modifier = Modifier.minimumInteractiveComponentSize().size(40.dp)
                                                .testTag("smart_variant_toggle_$idx")
                                        ) {
                                            Icon(
                                                if (rowExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = if (rowExpanded) "Collapse" else "Expand",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(
                                    visible = rowExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        FirozaResponsivePair(
                                            minTwoColumnWidth = 280.dp,
                                            first = { mod ->
                                                FirozaComboDropdown(
                                                    value = row.ramRom,
                                                    onValueChange = { next ->
                                                        smartVariants[idx] = row.copy(ramRom = next)
                                                    },
                                                    label = str(StrKey.ramStorage),
                                                    options = CatalogPresets.RAM_ROM_OPTIONS,
                                                    leadingIcon = Icons.Default.Memory,
                                                    modifier = mod.testTag(if (idx == 0) "product_model_input" else "product_variant_ram_$idx")
                                                )
                                            },
                                            second = { mod ->
                                                ColorVariationDropdown(
                                                    value = row.color,
                                                    onValueChange = { next ->
                                                        smartVariants[idx] = row.copy(color = next)
                                                    },
                                                    modifier = mod.testTag(if (idx == 0) "product_color_input" else "product_variant_color_$idx")
                                                )
                                            }
                                        )

                                        OutlinedTextField(
                                            value = row.price,
                                            onValueChange = { next ->
                                                smartVariants[idx] = row.copy(price = next)
                                            },
                                            label = { Text(str(StrKey.sellingPrice)) },
                                            singleLine = true,
                                            shape = FirozaFieldShape,
                                            colors = firozaFieldColors(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag(if (idx == 0) "product_price_input" else "product_variant_price_$idx")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                FirozaResponsivePair(
                    minTwoColumnWidth = 320.dp,
                    first = { mod ->
                        OutlinedButton(
                            onClick = {
                                val last = smartVariants.lastOrNull()
                                smartVariants.add(
                                    SmartphoneVariantRowState(
                                        id = nextRowId++,
                                        ramRom = last?.ramRom ?: "",
                                        price = last?.price ?: ""
                                    )
                                )
                            },
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = mod.heightIn(min = 48.dp).testTag("add_variant_row_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = str(StrKey.addVariantRow),
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    second = { mod ->
                        FilledTonalButton(
                            onClick = {
                                val drafts = extractActiveSmartDrafts()
                                if (drafts.isEmpty()) {
                                    onShowToast("Select brand/model, variant, and valid price")
                                    return@FilledTonalButton
                                }
                                queuedDrafts.addAll(drafts)
                                clearSmartForm()
                            },
                            enabled = activeValidCount > 0,
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = mod.heightIn(min = 48.dp).testTag("queue_smart_variants_btn")
                        ) {
                            Icon(Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = str(StrKey.queueVariantsAndNext),
                                maxLines = 2,
                                textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    buttonRows.forEachIndexed { idx, row ->
                        val rowExpanded = expandedRowMap[row.id] ?: true
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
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
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { expandedRowMap[row.id] = !rowExpanded }
                                        .minimumInteractiveComponentSize(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val preview = CatalogPresets.composeProductName(row.brand, row.modelName)
                                        .ifBlank { str(StrKey.buttonPhone) }
                                    Text(
                                        text = "#${idx + 1} · $preview",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                buttonRows.add(
                                                    idx + 1,
                                                    ButtonModelRowState(
                                                        id = nextRowId++,
                                                        brand = row.brand,
                                                        modelName = "",
                                                        color = row.color,
                                                        price = row.price
                                                    )
                                                )
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.ContentCopy,
                                                contentDescription = "Duplicate row",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        if (buttonRows.size > 1) {
                                            IconButton(
                                                onClick = { buttonRows.removeAt(idx) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = str(StrKey.remove),
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = { expandedRowMap[row.id] = !rowExpanded },
                                            modifier = Modifier.size(48.dp)
                                                .testTag("button_variant_toggle_$idx")
                                        ) {
                                            Icon(
                                                if (rowExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                                contentDescription = if (rowExpanded) "Collapse" else "Expand",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                AnimatedVisibility(
                                    visible = rowExpanded,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut()
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        FirozaResponsivePair(
                                            minTwoColumnWidth = 280.dp,
                                            firstWeight = 0.95f,
                                            secondWeight = 1.05f,
                                            first = { mod ->
                                                FirozaComboDropdown(
                                                    value = row.brand,
                                                    onValueChange = { buttonRows[idx] = row.copy(brand = it) },
                                                    label = str(StrKey.brand),
                                                    options = brandOptions,
                                                    modifier = mod.testTag("button_row_brand_$idx")
                                                )
                                            },
                                            second = { mod ->
                                                OutlinedTextField(
                                                    value = row.modelName,
                                                    onValueChange = { buttonRows[idx] = row.copy(modelName = it) },
                                                    label = { Text("${str(StrKey.modelName)} (e.g. it2163)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                    singleLine = true,
                                                    shape = FirozaFieldShape,
                                                    colors = firozaFieldColors(),
                                                    modifier = mod.testTag("button_row_name_$idx")
                                                )
                                            }
                                        )

                                        FirozaResponsivePair(
                                            minTwoColumnWidth = 280.dp,
                                            first = { mod ->
                                                ColorVariationDropdown(
                                                    value = row.color,
                                                    onValueChange = { buttonRows[idx] = row.copy(color = it) },
                                                    modifier = mod.testTag("button_row_color_$idx")
                                                )
                                            },
                                            second = { mod ->
                                                OutlinedTextField(
                                                    value = row.price,
                                                    onValueChange = { buttonRows[idx] = row.copy(price = it) },
                                                    label = { Text(str(StrKey.sellingPrice), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                    singleLine = true,
                                                    shape = FirozaFieldShape,
                                                    colors = firozaFieldColors(),
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    modifier = mod.testTag("button_row_price_$idx")
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FirozaResponsivePair(
                        minTwoColumnWidth = 320.dp,
                        first = { mod ->
                            OutlinedButton(
                                onClick = { buttonRows.add(ButtonModelRowState(id = nextRowId++)) },
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = mod.heightIn(min = 48.dp).testTag("add_button_model_row_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = str(StrKey.addButtonModelRow),
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        second = { mod ->
                            FilledTonalButton(
                                onClick = {
                                    val drafts = extractActiveButtonDrafts()
                                    if (drafts.isEmpty()) {
                                        onShowToast("Enter at least one button phone model and valid price")
                                        return@FilledTonalButton
                                    }
                                    queuedDrafts.addAll(drafts)
                                    clearButtonRows()
                                },
                                enabled = activeValidCount > 0,
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = mod.heightIn(min = 48.dp).testTag("queue_button_models_btn")
                            ) {
                                Icon(Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = str(StrKey.queueVariantsAndNext),
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    )
                }
            }

            // Shared batch queue preview
            if (queuedDrafts.isNotEmpty()) {
                var queueExpanded by remember { mutableStateOf(true) }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Card(
                    shape = FirozaFieldShape,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { queueExpanded = !queueExpanded }
                                .minimumInteractiveComponentSize(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${str(StrKey.pendingBatchQueue)} (${queuedDrafts.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                if (queueExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (queueExpanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        AnimatedVisibility(visible = queueExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                queuedDrafts.forEachIndexed { qIdx, item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = buildString {
                                                append(item.name)
                                                if (!item.model.isNullOrBlank()) append(" (${item.model})")
                                                append(" · ")
                                                append(if (item.isSmartphone) str(StrKey.smartphone) else str(StrKey.buttonPhone))
                                                append(" · ")
                                                append(Formatters.money(item.sellingPrice))
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        IconButton(
                                            onClick = { queuedDrafts.removeAt(qIdx) },
                                            modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = str(StrKey.remove),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Primary Save All CTA
            Button(
                onClick = {
                    val active = if (tabIndex == 0) extractActiveSmartDrafts() else extractActiveButtonDrafts()
                    val all = (queuedDrafts.toList() + active)
                    if (all.isEmpty()) {
                        onShowToast("Enter product brand/model, variant and valid price")
                        return@Button
                    }
                    onAddBatch(all)
                    queuedDrafts.clear()
                    clearSmartForm()
                    clearButtonRows()
                },
                enabled = !busy && totalReadyCount > 0,
                shape = FirozaButtonShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_product_btn")
            ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (totalReadyCount > 0) "${str(StrKey.saveAllProducts)} ($totalReadyCount)"
                    else str(StrKey.saveAllProducts)
                )
            }
        }
    }
}
