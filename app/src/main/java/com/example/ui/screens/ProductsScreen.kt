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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.UploadFile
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.StockReceiptEntity
import com.example.data.local.UserEntity
import com.example.domain.BatchPurchaseLine
import com.example.domain.BulkProductImportLine
import com.example.domain.BusinessInfo
import com.example.domain.CurrentUser
import com.example.domain.ImeiCheckResult
import com.example.domain.NewProductDraft
import com.example.domain.ProductStockRow
import com.example.domain.RecordUpdateValues
import com.example.domain.RetailerBalanceRow
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.BrandFilterDropdown
import com.example.ui.components.CatalogPresets
import com.example.ui.components.ColorFilterDropdown
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaComboDropdown
import com.example.ui.components.FirozaEntityDropdown
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FirozaFormDialog
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.FirozaResponsiveTabBar
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.FirozaTabItem
import com.example.ui.components.ImeiScannerPanel
import com.example.ui.components.ProductAddComposer
import com.example.ui.components.RecordActionDialog
import com.example.ui.components.RecordActionsInline
import com.example.ui.components.RecordEditKind
import com.example.ui.components.StatusPill
import com.example.ui.components.firozaFieldColors
import com.example.ui.theme.LocalSemanticColors
import com.example.util.CsvImportHelper
import com.example.util.ExcelImportHelper
import com.example.util.Formatters
import com.example.util.PrintAndExport

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductsScreen(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    products: List<ProductStockRow>,
    imeis: List<ImeiUnitEntity> = emptyList(),
    receipts: List<StockReceiptEntity> = emptyList(),
    users: List<UserEntity> = emptyList(),
    retailers: List<RetailerBalanceRow> = emptyList(),
    busy: Boolean,
    initialLowStockOnly: Boolean = false,
    initialSupplierName: String? = null,
    initialOpenReceive: Boolean = false,
    focusNonce: Int = 0,
    onAddProduct: (name: String, model: String?, price: Double, isSmartphone: Boolean) -> Unit,
    onAddProductsBatch: (drafts: List<NewProductDraft>) -> Unit = { drafts ->
        drafts.forEach { onAddProduct(it.name, it.model, it.sellingPrice, it.isSmartphone) }
    },
    onUpdateThreshold: (productId: String, threshold: Int) -> Unit,
    onValidateImei: suspend (imei: String, mode: String, salesmanId: String) -> ImeiCheckResult = { imei, _, _ ->
        val clean = Formatters.extractImei(imei)
        ImeiCheckResult(Formatters.isValidImeiFormat(clean), clean, "receive", clean, 0.0)
    },
    onReceiveStock: (
        productId: String,
        imeis: List<String>,
        qty: Int,
        supplier: String,
        purchaseRef: String,
        batchRef: String?,
        unitCost: Double,
        receivedOn: String,
        note: String?
    ) -> Unit,
    onReceiveStockBatch: (
        lines: List<BatchPurchaseLine>,
        supplier: String,
        purchaseRef: String,
        batchRef: String?,
        receivedOn: String,
        note: String?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onLoadReceipts: suspend (productId: String) -> List<StockReceiptEntity>,
    onManageRecord: (table: String, id: String, action: String, values: RecordUpdateValues?, reason: String) -> Unit,
    onBulkImportExcel: (
        lines: List<BulkProductImportLine>,
        defaultSupplier: String,
        defaultPurchaseRef: String,
        defaultReceivedOn: String,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, onDone -> onDone() },
    onNavigateToStockIssue: () -> Unit = {},
    onOpenImeiTracker: () -> Unit = {},
    onConvertToImei: (productId: String, imeis: List<String>, warrantyMonths: Int, note: String, onDone: () -> Unit) -> Unit = { _, _, _, _, onDone -> onDone() },
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current

    var search by remember { mutableStateOf("") }
    var lowStockOnly by remember { mutableStateOf(initialLowStockOnly) }
    // 0 = All, 1 = Smartphone, 2 = Button Phone
    var typeFilter by remember { mutableIntStateOf(0) }
    var selectedBrandFilter by remember { mutableStateOf<String?>(null) }
    var selectedColorFilter by remember { mutableStateOf<String?>(null) }

    var showReceiveDialog by remember { mutableStateOf(false) }
    var receiveInitialProduct by remember { mutableStateOf<ProductStockRow?>(null) }
    var receiveInitialSupplier by remember { mutableStateOf(initialSupplierName) }

    LaunchedEffect(focusNonce) {
        if (focusNonce > 0) {
            lowStockOnly = initialLowStockOnly
            if ((!initialSupplierName.isNullOrBlank() || initialOpenReceive) && products.isNotEmpty()) {
                receiveInitialSupplier = initialSupplierName
                receiveInitialProduct = products.firstOrNull()
                showReceiveDialog = true
            }
        }
    }

    var historyTarget by remember { mutableStateOf<ProductStockRow?>(null) }
    var imeiInspectorTarget by remember { mutableStateOf<ProductStockRow?>(null) }
    var thresholdTarget by remember { mutableStateOf<ProductStockRow?>(null) }
    var editTarget by remember { mutableStateOf<ProductStockRow?>(null) }
    var deleteTarget by remember { mutableStateOf<ProductStockRow?>(null) }
    var imeiConvertTarget by remember { mutableStateOf<ProductStockRow?>(null) }
    var movementTarget by remember { mutableStateOf<ProductStockRow?>(null) }

    val imeisByProduct = remember(imeis) { imeis.groupBy { it.productId } }
    val recentSuppliers = remember(receipts) {
        receipts.map { it.supplier.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
    }
    val allBrandOptions = remember(products) { CatalogPresets.extractAllBrands(products) }
    val allColorOptions = remember(products) { CatalogPresets.extractColorsFromProducts(products) }

    val filtered = remember(products, search, lowStockOnly, typeFilter, selectedBrandFilter, selectedColorFilter) {
        val q = search.trim().lowercase()
        products.filter { p ->
            val matchesQ = q.isEmpty() || p.name.lowercase().contains(q) || (p.model?.lowercase()?.contains(q) == true)
            val isLow = p.lowStockThreshold > 0 && p.stockQty < p.lowStockThreshold
            val matchesType = when (typeFilter) {
                1 -> p.isSmartphone
                2 -> !p.isSmartphone
                else -> true
            }
            val matchesBrand = CatalogPresets.productMatchesBrand(p, selectedBrandFilter)
            val matchesColor = CatalogPresets.productMatchesColor(p, selectedColorFilter)
            matchesQ && matchesType && matchesBrand && matchesColor && (!lowStockOnly || isLow)
        }
    }

    var showExcelImportDialog by remember { mutableStateOf(false) }

    val csvHeaders = listOf(str(StrKey.labelName), str(StrKey.model), str(StrKey.stock), str(StrKey.sellingPrice), str(StrKey.latestPurchaseCost))
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = PrintAndExport.buildCsvBytes(
                headers = csvHeaders,
                rows = filtered.map {
                    listOf(it.name, it.model ?: "", it.stockQty.toString(), it.sellingPrice.toString(), it.costPrice?.toString() ?: "")
                }
            )
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useTwoColumns = maxWidth >= 740.dp
        val contentPadding = if (maxWidth >= 600.dp) 20.dp else 14.dp
        val productRows = remember(filtered, useTwoColumns) {
            if (useTwoColumns) filtered.chunked(2) else emptyList()
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (user.isAdmin) {
                item(key = "add_product_card") {
                    Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        ProductAddComposer(
                            busy = busy,
                            existingProducts = products,
                            onAddBatch = onAddProductsBatch,
                            onShowToast = onShowToast
                        )
                    }
                }
            }

            item(key = "filter_bar") {
                Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                    FirozaSectionCard(
                        title = str(StrKey.products),
                        subtitle = "${filtered.size} / ${products.size}",
                        collapsible = true,
                        initialExpanded = true,
                        toggleTestTag = "products_filters_toggle"
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 360.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedTextField(
                                            value = search,
                                            onValueChange = { search = it },
                                            placeholder = { Text(str(StrKey.searchProduct), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                            singleLine = true,
                                            shape = FirozaFieldShape,
                                            colors = firozaFieldColors(),
                                            modifier = Modifier.weight(1f).testTag("product_search_input")
                                        )
                                        OutlinedButton(
                                            onClick = { exportCsvLauncher.launch("firoza_products.csv") },
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 14.dp),
                                            modifier = Modifier.height(56.dp).testTag("product_export_csv_btn")
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = str(StrKey.export))
                                        }
                                        OutlinedButton(
                                            onClick = { PrintAndExport.printStockReport(context, lang, businessInfo, filtered) },
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 14.dp),
                                            modifier = Modifier.height(56.dp).testTag("product_print_pdf_btn")
                                        ) {
                                            Icon(Icons.Default.Print, contentDescription = str(StrKey.stockReport))
                                        }
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = search,
                                            onValueChange = { search = it },
                                            placeholder = { Text(str(StrKey.searchProduct), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                            singleLine = true,
                                            shape = FirozaFieldShape,
                                            colors = firozaFieldColors(),
                                            modifier = Modifier.fillMaxWidth().testTag("product_search_input")
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { exportCsvLauncher.launch("firoza_products.csv") },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("product_export_csv_btn")
                                            ) {
                                                Icon(Icons.Default.Download, contentDescription = str(StrKey.export), modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.export), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                            }
                                            OutlinedButton(
                                                onClick = { PrintAndExport.printStockReport(context, lang, businessInfo, filtered) },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("product_print_pdf_btn")
                                            ) {
                                                Icon(Icons.Default.Print, contentDescription = str(StrKey.stockReport), modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.stockReport), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }

                            // Brand & Color Variation Dropdown filters
                            FirozaResponsivePair(
                                minTwoColumnWidth = 280.dp,
                                spacing = 8.dp,
                                first = { mod ->
                                    BrandFilterDropdown(
                                        selectedBrand = selectedBrandFilter,
                                        brands = allBrandOptions,
                                        onSelectBrand = { selectedBrandFilter = it },
                                        modifier = mod.testTag("product_filter_brand_dropdown")
                                    )
                                },
                                second = { mod ->
                                    ColorFilterDropdown(
                                        selectedColor = selectedColorFilter,
                                        colors = allColorOptions,
                                        onSelectColor = { selectedColorFilter = it },
                                        modifier = mod.testTag("product_filter_color_dropdown")
                                    )
                                }
                            )

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = typeFilter == 0,
                                    onClick = { typeFilter = 0 },
                                    label = { Text("${str(StrKey.allTypes)} (${products.size})") }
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
                                    selected = lowStockOnly,
                                    onClick = { lowStockOnly = !lowStockOnly },
                                    label = { Text(str(StrKey.lowStockOnly)) },
                                    modifier = Modifier.testTag("product_low_stock_chip")
                                )
                            }

                            if (user.isAdmin) {
                                if (products.isNotEmpty()) {
                                    FirozaResponsivePair(
                                        minTwoColumnWidth = 320.dp,
                                        spacing = 8.dp,
                                        first = { mod ->
                                            Button(
                                                onClick = {
                                                    receiveInitialProduct = filtered.firstOrNull() ?: products.firstOrNull()
                                                    receiveInitialSupplier = null
                                                    showReceiveDialog = true
                                                },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = mod.heightIn(min = 48.dp).testTag("product_quick_purchase_btn")
                                            ) {
                                                Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.quickPurchase), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                            }
                                        },
                                        second = { mod ->
                                            OutlinedButton(
                                                onClick = onNavigateToStockIssue,
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = mod.heightIn(min = 48.dp).testTag("product_goto_issue_btn")
                                            ) {
                                                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.stockIssue), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    )
                                } else {
                                    OutlinedButton(
                                        onClick = onNavigateToStockIssue,
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("product_goto_issue_btn")
                                    ) {
                                        Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(str(StrKey.stockIssue), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                FirozaResponsivePair(
                                    minTwoColumnWidth = 320.dp,
                                    spacing = 8.dp,
                                    first = { mod ->
                                        OutlinedButton(
                                            onClick = { showExcelImportDialog = true },
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = mod.heightIn(min = 48.dp).testTag("product_import_csv_btn")
                                        ) {
                                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(str(StrKey.importProductsExcel), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                        }
                                    },
                                    second = { mod ->
                                        OutlinedButton(
                                            onClick = onOpenImeiTracker,
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                            modifier = mod.heightIn(min = 48.dp).testTag("product_imei_tracker_btn")
                                        ) {
                                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(str(StrKey.imeiTracker), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                )
                            } else {
                                OutlinedButton(
                                    onClick = onOpenImeiTracker,
                                    shape = FirozaButtonShape,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("product_imei_tracker_btn")
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(str(StrKey.imeiTracker), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty") {
                    Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        EmptyStateBanner(message = str(StrKey.noData))
                    }
                }
            } else if (useTwoColumns) {
                items(productRows, key = { row -> row.joinToString("_") { it.id } }) { row ->
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1120.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        row.forEach { p ->
                            ProductItemCard(
                                p = p,
                                isAdmin = user.isAdmin,
                                imeisCount = imeisByProduct[p.id]?.size ?: 0,
                                onOpenImeiInspector = { imeiInspectorTarget = p },
                                onOpenThreshold = { thresholdTarget = p },
                                onEdit = { editTarget = p },
                                onDelete = { deleteTarget = p },
                                onReceiveStock = {
                                    receiveInitialProduct = p
                                    receiveInitialSupplier = null
                                    showReceiveDialog = true
                                },
                                onOpenHistory = { historyTarget = p },
                                onConvertToImei = { imeiConvertTarget = p },
                                onOpenMovement = { movementTarget = p },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (row.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { p ->
                    ProductItemCard(
                        p = p,
                        isAdmin = user.isAdmin,
                        imeisCount = imeisByProduct[p.id]?.size ?: 0,
                        onOpenImeiInspector = { imeiInspectorTarget = p },
                        onOpenThreshold = { thresholdTarget = p },
                        onEdit = { editTarget = p },
                        onDelete = { deleteTarget = p },
                        onReceiveStock = {
                            receiveInitialProduct = p
                            receiveInitialSupplier = null
                            showReceiveDialog = true
                        },
                        onOpenHistory = { historyTarget = p },
                        onConvertToImei = { imeiConvertTarget = p },
                        onOpenMovement = { movementTarget = p },
                        modifier = Modifier
                            .widthIn(max = 1120.dp)
                            .fillMaxWidth()
                    )
                }
            }
            item(key = "bottom_spacer") {
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showExcelImportDialog) {
        com.example.ui.components.ProductExcelImportDialog(
            products = products,
            imeis = imeis,
            busy = busy,
            onDismiss = { showExcelImportDialog = false },
            onConfirmImport = { lines, defSup, defRef, defDate ->
                onBulkImportExcel(lines, defSup, defRef, defDate) {
                    showExcelImportDialog = false
                }
            },
            onShowToast = onShowToast
        )
    }

    if (showReceiveDialog && products.isNotEmpty()) {
        ReceiveStockDialog(
            products = products,
            initialProduct = receiveInitialProduct,
            initialSupplier = receiveInitialSupplier,
            recentSuppliers = recentSuppliers,
            onValidateImei = onValidateImei,
            onDismiss = { showReceiveDialog = false },
            onSubmit = { productId, imeisList, qty, supplier, purRef, batchRef, cost, date, note ->
                onReceiveStock(productId, imeisList, qty, supplier, purRef, batchRef, cost, date, note)
                showReceiveDialog = false
            },
            onSubmitBatch = { lines, supplier, purRef, batchRef, date, note ->
                onReceiveStockBatch(lines, supplier, purRef, batchRef, date, note)
                showReceiveDialog = false
            },
            onShowToast = onShowToast
        )
    }

    imeiInspectorTarget?.let { p ->
        ImeiInventoryDialog(
            product = p,
            imeis = imeisByProduct[p.id].orEmpty(),
            users = users,
            retailers = retailers,
            canDelete = user.isAdmin,
            onDeleteImei = { unit, reason ->
                onManageRecord("imei_units", unit.id, "delete", null, reason)
            },
            onCopied = { onShowToast("IMEI copied") },
            onDismiss = { imeiInspectorTarget = null }
        )
    }

    historyTarget?.let { p ->
        ReceiptHistoryDialog(
            product = p,
            canDelete = user.isAdmin,
            busy = busy,
            onLoadReceipts = onLoadReceipts,
            onDeleteReceipt = { receipt, reason ->
                onManageRecord("stock_receipts", receipt.id, "delete", null, reason)
            },
            onDismiss = { historyTarget = null }
        )
    }

    thresholdTarget?.let { p ->
        var thText by remember(p.id) { mutableStateOf(p.lowStockThreshold.toString()) }
        var thErr by remember { mutableStateOf<String?>(null) }
        FirozaFormDialog(
            title = str(StrKey.stockThreshold),
            subtitle = p.name,
            onDismissRequest = { thresholdTarget = null },
            actions = {
                TextButton(onClick = { thresholdTarget = null }, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
                Button(
                    shape = FirozaButtonShape,
                    onClick = {
                        val v = thText.toIntOrNull()
                        if (v == null || v < 0) {
                            thErr = "Non-negative whole number required"
                        } else {
                            onUpdateThreshold(p.id, v)
                            thresholdTarget = null
                        }
                    }
                ) { Text(str(StrKey.save)) }
            }
        ) {
            OutlinedTextField(
                value = thText,
                onValueChange = { thText = it.filter { ch -> ch.isDigit() }; thErr = null },
                label = { Text(str(StrKey.stockThreshold)) },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            if (thErr != null) {
                Text(thErr!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    editTarget?.let { p ->
        RecordActionDialog(
            isDelete = false,
            editKind = RecordEditKind.PRODUCT,
            initialTitle = p.name,
            initialField1 = p.name,
            initialField2 = p.model ?: "",
            initialField3 = p.sellingPrice.toString(),
            onDismiss = { editTarget = null },
            onConfirmEdit = { values, reason ->
                onManageRecord("products", p.id, "update", values, reason)
                editTarget = null
            },
            onConfirmDelete = {}
        )
    }

    deleteTarget?.let { p ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = p.name,
            onDismiss = { deleteTarget = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onManageRecord("products", p.id, "delete", null, reason)
                deleteTarget = null
            }
        )
    }

    imeiConvertTarget?.let { p ->
        val existingSet = remember(imeis) { imeis.map { it.imei }.toSet() }
        com.example.ui.components.ImeiConversionWizardDialog(
            product = p,
            existingImeis = existingSet,
            onValidateImei = onValidateImei,
            onDismiss = { imeiConvertTarget = null },
            onConfirmConvert = { imeiList, warrantyMonths, convNote ->
                onConvertToImei(p.id, imeiList, warrantyMonths, convNote) {
                    imeiConvertTarget = null
                }
            },
            onShowToast = onShowToast
        )
    }

    movementTarget?.let { p ->
        com.example.ui.components.ConnectedProductMovementDialog(
            productName = p.name,
            bn = LocalAppLang.current == com.example.i18n.AppLang.BN,
            onDismiss = { movementTarget = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductItemCard(
    p: ProductStockRow,
    isAdmin: Boolean,
    imeisCount: Int,
    onOpenImeiInspector: () -> Unit,
    onOpenThreshold: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onReceiveStock: () -> Unit,
    onOpenHistory: () -> Unit,
    onConvertToImei: () -> Unit = {},
    onOpenMovement: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val isLow = p.lowStockThreshold > 0 && p.stockQty < p.lowStockThreshold
    val hasSecondarySection = (p.isSmartphone && imeisCount > 0) || isAdmin
    var expanded by rememberSaveable("prod_card_${p.id}") { mutableStateOf(true) }

    Card(
        modifier = modifier,
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(
            1.dp,
            if (isLow) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { m ->
                        if (hasSecondarySection) {
                            m.clip(RoundedCornerShape(10.dp)).clickable { expanded = !expanded }
                        } else m
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                    Text(
                        text = p.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val sub = listOfNotNull(
                        p.model,
                        if (p.isSmartphone) str(StrKey.smartphone) else str(StrKey.buttonPhone)
                    ).joinToString(" • ")
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatusPill(
                        text = "${str(StrKey.stock)}: ${p.stockQty}",
                        containerColor = if (isLow) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (isLow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (hasSecondarySection) {
                        IconButton(
                            onClick = { expanded = !expanded },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(40.dp)
                                .testTag("product_card_toggle_${p.id}")
                        ) {
                            Icon(
                                imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = if (expanded) "Collapse" else "Expand",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            FirozaResponsivePair(
                minTwoColumnWidth = 260.dp,
                spacing = 6.dp,
                first = { mod ->
                    Text(
                        text = "${str(StrKey.sellingPrice)}: ${Formatters.money(p.sellingPrice)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = mod
                    )
                },
                second = { mod ->
                    Text(
                        text = if (p.costPrice != null) "${str(StrKey.latestPurchaseCost)}: ${Formatters.money(p.costPrice)}"
                        else str(StrKey.unknownCost),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (p.costPrice != null) MaterialTheme.colorScheme.onSurfaceVariant else semantic.warning,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = mod
                    )
                }
            )

            if (hasSecondarySection) {
                AnimatedVisibility(
                    visible = expanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        if (p.isSmartphone && imeisCount > 0) {
                            OutlinedButton(
                                onClick = onOpenImeiInspector,
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("product_imei_inspector_${p.id}")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${str(StrKey.imeiInventory)} ($imeisCount)", maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        if (isAdmin) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TextButton(
                                    onClick = onOpenThreshold,
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("product_threshold_btn_${p.id}")
                                ) {
                                    Text(
                                        if (p.lowStockThreshold > 0) "${str(StrKey.stockThreshold)}: ${p.lowStockThreshold}"
                                        else str(StrKey.thresholdUnset),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                RecordActionsInline(
                                    canEdit = true,
                                    canDelete = true,
                                    onEditClick = onEdit,
                                    onDeleteClick = onDelete,
                                    tagPrefix = "product_${p.id}"
                                )
                            }

                            FirozaResponsivePair(
                                minTwoColumnWidth = 280.dp,
                                spacing = 8.dp,
                                first = { mod ->
                                    Button(
                                        onClick = onReceiveStock,
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = mod.heightIn(min = 48.dp).testTag("product_receive_btn_${p.id}")
                                    ) {
                                        Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(str(StrKey.receiveStock), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                    }
                                },
                                second = { mod ->
                                    OutlinedButton(
                                        onClick = onOpenHistory,
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = mod.heightIn(min = 48.dp).testTag("product_history_btn_${p.id}")
                                    ) {
                                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(str(StrKey.receiptHistory), maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            )
                            if (isAdmin) {
                                OutlinedButton(
                                    onClick = onOpenMovement,
                                    shape = FirozaButtonShape,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("product_movement_btn_${p.id}")
                                ) {
                                    Text(
                                        text = if (LocalAppLang.current == com.example.i18n.AppLang.BN) "পূর্ণ বিক্রয় ও ক্রয় মুভমেন্ট ইতিহাস" else "Full Sales & Purchase Movement",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isAdmin && !p.isSmartphone && p.stockQty > 0) {
                                OutlinedButton(
                                    onClick = onConvertToImei,
                                    shape = FirozaButtonShape,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("product_convert_imei_btn_${p.id}")
                                ) {
                                    Text(
                                        text = if (LocalAppLang.current == com.example.i18n.AppLang.BN) "IMEI-ট্র্যাকড মোডে রূপান্তর (${p.stockQty})" else "Convert to IMEI-Tracked (${p.stockQty})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImeiInventoryDialog(
    product: ProductStockRow,
    imeis: List<ImeiUnitEntity>,
    users: List<UserEntity>,
    retailers: List<RetailerBalanceRow>,
    canDelete: Boolean,
    onDeleteImei: (ImeiUnitEntity, String) -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val semantic = LocalSemanticColors.current
    val userById = remember(users) { users.associateBy { it.id } }
    val retailerById = remember(retailers) { retailers.associateBy { it.id } }

    var imeiQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }
    var deleteTarget by remember { mutableStateOf<ImeiUnitEntity?>(null) }

    val filtered = remember(imeis, imeiQuery, statusFilter) {
        val q = imeiQuery.trim().lowercase()
        imeis.filter { u ->
            val matchStatus = statusFilter == "all" || u.status == statusFilter
            val smName = u.salesmanId?.let { userById[it]?.fullName }?.lowercase() ?: ""
            val retName = u.retailerId?.let { retailerById[it]?.name }?.lowercase() ?: ""
            val matchQ = q.isEmpty() || u.imei.lowercase().contains(q) || smName.contains(q) || retName.contains(q)
            matchStatus && matchQ
        }
    }

    FirozaFormDialog(
        title = str(StrKey.imeiInventory),
        subtitle = product.name,
        onDismissRequest = onDismiss,
        scrollableBody = false,
        actions = {
            TextButton(onClick = onDismiss, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
        }
    ) {
        OutlinedTextField(
            value = imeiQuery,
            onValueChange = { imeiQuery = it },
            placeholder = { Text(str(StrKey.typeImei)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                "all" to "${str(StrKey.allTypes)} (${imeis.size})",
                "in_stock" to "${str(StrKey.inStockStatus)} (${imeis.count { it.status == "in_stock" }})",
                "with_salesman" to "${str(StrKey.withSalesmanStatus)} (${imeis.count { it.status == "with_salesman" }})",
                "sold" to "${str(StrKey.soldStatus)} (${imeis.count { it.status == "sold" }})",
                "damaged" to "${str(StrKey.damagedStatus)} (${imeis.count { it.status == "damaged" }})"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = statusFilter == key,
                    onClick = { statusFilter = key },
                    label = { Text(label) }
                )
            }
        }

        if (filtered.isEmpty()) {
            EmptyStateBanner(message = str(StrKey.noData))
        } else {
            Column(
                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filtered.forEach { u ->
                    val (statusLabel, fg, bg) = when (u.status) {
                        "in_stock" -> Triple(str(StrKey.inStockStatus), semantic.success, semantic.successContainer)
                        "with_salesman" -> Triple(
                            "${str(StrKey.withSalesmanStatus)} · ${u.salesmanId?.let { userById[it]?.fullName } ?: ""}",
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primaryContainer
                        )
                        "sold" -> Triple(
                            "${str(StrKey.soldStatus)} · ${u.retailerId?.let { retailerById[it]?.name } ?: ""}",
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            MaterialTheme.colorScheme.surfaceVariant
                        )
                        else -> Triple(str(StrKey.damagedStatus), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.errorContainer)
                    }
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = u.imei,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                StatusPill(text = statusLabel, containerColor = bg, contentColor = fg)
                            }
                            Row {
                                IconButton(onClick = {
                                    clipboard.setText(AnnotatedString(u.imei))
                                    onCopied()
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(18.dp))
                                }
                                if (canDelete && u.status == "in_stock") {
                                    IconButton(onClick = { deleteTarget = u }) {
                                        Icon(Icons.Default.Delete, contentDescription = str(StrKey.remove), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = target.imei,
            onDismiss = { deleteTarget = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onDeleteImei(target, reason)
                deleteTarget = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ReceiveStockDialog(
    products: List<ProductStockRow>,
    initialProduct: ProductStockRow?,
    initialSupplier: String?,
    recentSuppliers: List<String>,
    onValidateImei: suspend (imei: String, mode: String, salesmanId: String) -> ImeiCheckResult,
    onDismiss: () -> Unit,
    onSubmit: (
        productId: String,
        imeis: List<String>,
        qty: Int,
        supplier: String,
        purchaseRef: String,
        batchRef: String?,
        unitCost: Double,
        receivedOn: String,
        note: String?
    ) -> Unit,
    onSubmitBatch: (
        lines: List<BatchPurchaseLine>,
        supplier: String,
        purchaseRef: String,
        batchRef: String?,
        receivedOn: String,
        note: String?
    ) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val initialProd = initialProduct ?: products.first()
    var batchMode by remember { mutableStateOf(false) }
    var pendingLines by remember { mutableStateOf<List<BatchPurchaseLine>>(emptyList()) }

    var brandFilter by remember(initialProd.id) {
        mutableStateOf(
            if (initialProduct != null) CatalogPresets.extractBrandFromName(initialProd.name)
            else null
        )
    }
    var colorFilter by remember { mutableStateOf<String?>(null) }

    val allBrandOptions = remember(products) { CatalogPresets.extractAllBrands(products) }
    val allColorOptions = remember(products) { CatalogPresets.extractColorsFromProducts(products) }
    val supplierOptions = remember(recentSuppliers) { CatalogPresets.mergeSuppliers(recentSuppliers) }

    val matchingProducts = remember(products, brandFilter, colorFilter) {
        products.filter {
            CatalogPresets.productMatchesBrand(it, brandFilter) &&
                CatalogPresets.productMatchesColor(it, colorFilter)
        }.ifEmpty { products }
    }

    var selectedProductId by remember(initialProd.id) { mutableStateOf(initialProd.id) }
    val product = remember(matchingProducts, products, selectedProductId) {
        matchingProducts.find { it.id == selectedProductId }
            ?: products.find { it.id == selectedProductId }
            ?: matchingProducts.first()
    }

    var supplier by remember(initialSupplier) { mutableStateOf(initialSupplier ?: recentSuppliers.firstOrNull() ?: "") }
    var purchaseRef by remember { mutableStateOf("PO-${Formatters.todayIsoDhaka().replace("-", "")}") }
    var batchRef by remember { mutableStateOf("") }
    var unitCost by remember(product.id) { mutableStateOf(product.costPrice?.let { Formatters.moneyInput(it) } ?: "") }
    var receivedOn by remember { mutableStateOf(Formatters.todayIsoDhaka()) }
    var note by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var imeiLines by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    val invalidReceiptMsg = str(StrKey.invalidReceipt)
    val dupImeiMsg = str(StrKey.duplicateImei)
    val csvImportedTpl = str(StrKey.csvImportedCount)

    val parsedImeis = remember(imeiLines) {
        imeiLines.lines().map { Formatters.extractImei(it) }.filter { it.isNotEmpty() }
    }
    val effectiveQty = if (product.isSmartphone) parsedImeis.size else (qtyText.toIntOrNull() ?: 0)
    val costVal = unitCost.toDoubleOrNull()

    val importImeiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val read = ExcelImportHelper.readSpreadsheetFromUri(context, uri)
            val text = if (read.rows.isNotEmpty()) {
                read.rows.flatten().joinToString("\n")
            } else {
                PrintAndExport.readTextFromUri(context, uri)
            }
            val res = CsvImportHelper.parseImeiList(text)
            if (res.validImeis.isEmpty()) {
                err = "No valid 15-digit IMEIs found in file"
            } else {
                val existing = parsedImeis.toSet()
                val merged = (parsedImeis + res.validImeis.filter { it !in existing })
                imeiLines = merged.joinToString("\n")
                err = null
                onShowToast(csvImportedTpl.format(res.validImeis.size))
            }
        }
    }

    fun buildCurrentLine(): BatchPurchaseLine? {
        val cost = unitCost.toDoubleOrNull()
        if (cost == null || cost < 0) {
            err = invalidReceiptMsg
            return null
        }
        return if (product.isSmartphone) {
            val list = parsedImeis
            if (list.isEmpty()) {
                err = invalidReceiptMsg
                return null
            }
            if (list.toSet().size != list.size) {
                err = dupImeiMsg
                return null
            }
            val queuedImeis = pendingLines.flatMap { it.imeis }.toSet()
            if (list.any { it in queuedImeis }) {
                err = dupImeiMsg
                return null
            }
            val bad = list.firstOrNull { !Formatters.isValidImeiFormat(it) }
            if (bad != null) {
                err = "Invalid Luhn IMEI: $bad"
                return null
            }
            BatchPurchaseLine(product.id, product.name, true, list, list.size, cost)
        } else {
            val qty = qtyText.toIntOrNull() ?: 0
            if (qty <= 0) {
                err = invalidReceiptMsg
                return null
            }
            BatchPurchaseLine(product.id, product.name, false, emptyList(), qty, cost)
        }
    }

    FirozaFormDialog(
        title = str(StrKey.receiveStock),
        subtitle = if (batchMode) "${str(StrKey.batchPurchase)} (${pendingLines.size})" else product.name,
        onDismissRequest = onDismiss,
        actions = {
            TextButton(onClick = onDismiss, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
            Button(
                shape = FirozaButtonShape,
                enabled = !batchMode || pendingLines.isNotEmpty(),
                onClick = {
                    if (supplier.isBlank() || purchaseRef.isBlank() || Formatters.parseLocalDateStartMillis(receivedOn) == null) {
                        err = invalidReceiptMsg
                        return@Button
                    }
                    if (batchMode) {
                        if (pendingLines.isEmpty()) {
                            err = invalidReceiptMsg
                            return@Button
                        }
                        onSubmitBatch(pendingLines, supplier, purchaseRef, batchRef.ifBlank { null }, receivedOn, note.ifBlank { null })
                    } else {
                        val line = buildCurrentLine() ?: return@Button
                        onSubmit(line.productId, line.imeis, line.qty, supplier, purchaseRef, batchRef.ifBlank { null }, line.unitCost, receivedOn, note.ifBlank { null })
                    }
                },
                modifier = Modifier.testTag("receive_confirm_btn")
            ) {
                Text(if (batchMode) "${str(StrKey.saveBatchPurchase)} (${pendingLines.size})" else str(StrKey.confirm))
            }
        }
    ) {
        FirozaResponsiveTabBar(
            tabs = listOf(
                FirozaTabItem(label = str(StrKey.singleAdd), testTag = "receive_mode_single"),
                FirozaTabItem(label = str(StrKey.batchPurchase), testTag = "receive_mode_batch")
            ),
            selectedIndex = if (batchMode) 1 else 0,
            onSelect = { idx -> batchMode = (idx == 1); err = null },
            minSingleRowWidthPerTab = 140.dp
        )
        FirozaResponsivePair(
            minTwoColumnWidth = 260.dp,
            spacing = 8.dp,
            first = { mod ->
                BrandFilterDropdown(
                    selectedBrand = brandFilter,
                    brands = allBrandOptions,
                    onSelectBrand = { nextBrand ->
                        brandFilter = nextBrand
                        val firstMatch = products.firstOrNull { CatalogPresets.productMatchesBrand(it, nextBrand) }
                        if (firstMatch != null) {
                            selectedProductId = firstMatch.id
                            imeiLines = ""
                        }
                    },
                    modifier = mod.testTag("receive_brand_dropdown")
                )
            },
            second = { mod ->
                ColorFilterDropdown(
                    selectedColor = colorFilter,
                    colors = allColorOptions,
                    onSelectColor = { nextColor ->
                        colorFilter = nextColor
                        val firstMatch = products.firstOrNull {
                            CatalogPresets.productMatchesBrand(it, brandFilter) &&
                                CatalogPresets.productMatchesColor(it, nextColor)
                        }
                        if (firstMatch != null) {
                            selectedProductId = firstMatch.id
                            imeiLines = ""
                        }
                    },
                    modifier = mod.testTag("receive_color_dropdown")
                )
            }
        )

        FirozaEntityDropdown(
            label = str(StrKey.selectProduct),
            selectedText = "${product.name}${product.model?.let { " · $it" } ?: ""}",
            items = matchingProducts,
            itemLabel = { "${it.name}${it.model?.let { m -> " ($m)" } ?: ""}" },
            itemSubLabel = {
                "${str(StrKey.stock)}: ${it.stockQty} · ${if (it.isSmartphone) str(StrKey.smartphone) else str(StrKey.buttonPhone)}"
            },
            isSelected = { it.id == product.id },
            searchable = true,
            searchFilter = { p, q ->
                p.name.lowercase().contains(q) || (p.model?.lowercase()?.contains(q) == true)
            },
            onSelect = {
                selectedProductId = it.id
                imeiLines = ""
                err = null
            },
            leadingIcon = Icons.Default.PhoneAndroid,
            modifier = Modifier.fillMaxWidth().testTag("receive_product_dropdown")
        )

        FirozaComboDropdown(
            value = supplier,
            onValueChange = { supplier = it; err = null },
            label = str(StrKey.supplier),
            options = supplierOptions,
            leadingIcon = Icons.Default.Store,
            modifier = Modifier.fillMaxWidth().testTag("receive_supplier_input")
        )

        if (recentSuppliers.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                recentSuppliers.take(5).forEach { sup ->
                    AssistChip(
                        onClick = { supplier = sup; err = null },
                        label = { Text(sup) }
                    )
                }
            }
        }

        FirozaResponsivePair(
            minTwoColumnWidth = 280.dp,
            spacing = 8.dp,
            first = { mod ->
                OutlinedTextField(
                    value = purchaseRef,
                    onValueChange = { purchaseRef = it; err = null },
                    label = { Text(str(StrKey.purchaseReference)) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    modifier = mod.testTag("receive_pur_ref_input")
                )
            },
            second = { mod ->
                OutlinedTextField(
                    value = batchRef,
                    onValueChange = { batchRef = it },
                    label = { Text(str(StrKey.batchReference)) },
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
                OutlinedTextField(
                    value = unitCost,
                    onValueChange = { unitCost = it; err = null },
                    label = { Text(str(StrKey.unitCost)) },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = mod.testTag("receive_cost_input")
                )
            },
            second = { mod ->
                DateInputField(
                    value = receivedOn,
                    onValueChange = { receivedOn = it; err = null },
                    label = str(StrKey.receivedOn),
                    allowClear = false,
                    modifier = mod.testTag("receive_date_input")
                )
            }
        )

        if (product.isSmartphone) {
            val currentImeis = parsedImeis.toSet()
            ImeiScannerPanel(
                mode = "receive",
                salesmanId = "",
                alreadyInCart = currentImeis,
                onValidateImei = onValidateImei,
                onAccepted = { imei, _, _, _ ->
                    val clean = Formatters.extractImei(imei)
                    if (clean.isNotEmpty() && clean !in currentImeis) {
                        imeiLines = if (imeiLines.isBlank()) clean else "${imeiLines.trimEnd()}\n$clean"
                        err = null
                    }
                }
            )
            OutlinedButton(
                onClick = { importImeiLauncher.launch(arrayOf("text/*", "text/csv", "text/plain")) },
                shape = FirozaButtonShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("receive_import_imei_csv_btn")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(str(StrKey.importCsvImeis))
            }
            OutlinedTextField(
                value = imeiLines,
                onValueChange = { imeiLines = it; err = null },
                label = { Text(str(StrKey.imeiList)) },
                minLines = 3,
                maxLines = 6,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                modifier = Modifier.fillMaxWidth().testTag("receive_imei_list_input")
            )
        } else {
            OutlinedTextField(
                value = qtyText,
                onValueChange = { qtyText = it.filter { ch -> ch.isDigit() }; err = null },
                label = { Text(str(StrKey.quantity)) },
                singleLine = true,
                shape = FirozaFieldShape,
                colors = firozaFieldColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().testTag("receive_qty_input")
            )
        }
        if (costVal != null && costVal >= 0 && effectiveQty > 0) {
            Text(
                text = "${str(StrKey.total)}: $effectiveQty × ${Formatters.money(costVal)} = ${Formatters.money(effectiveQty * costVal)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (batchMode) {
            OutlinedButton(
                onClick = {
                    val line = buildCurrentLine()
                    if (line != null) {
                        pendingLines = pendingLines + line
                        imeiLines = ""
                        qtyText = "1"
                        err = null
                    }
                },
                shape = FirozaButtonShape,
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).testTag("receive_add_batch_line_btn")
            ) {
                Icon(Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(str(StrKey.addPurchaseLine))
            }
            if (pendingLines.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "${str(StrKey.pendingPurchaseLines)} (${pendingLines.size}) · ${Formatters.money(pendingLines.sumOf { it.qty * it.unitCost })}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                pendingLines.forEachIndexed { idx, line ->
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(line.productName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "x${line.qty} @ ${Formatters.money(line.unitCost)} = ${Formatters.money(line.qty * line.unitCost)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = {
                                pendingLines = pendingLines.filterIndexed { i, _ -> i != idx }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = str(StrKey.remove), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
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
        if (err != null) {
            Text(err!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReceiptHistoryDialog(
    product: ProductStockRow,
    canDelete: Boolean,
    busy: Boolean,
    onLoadReceipts: suspend (String) -> List<StockReceiptEntity>,
    onDeleteReceipt: (StockReceiptEntity, String) -> Unit,
    onDismiss: () -> Unit
) {
    var receipts by remember(product.id) { mutableStateOf<List<StockReceiptEntity>?>(null) }
    var deleteTarget by remember { mutableStateOf<StockReceiptEntity?>(null) }

    LaunchedEffect(product.id, busy) {
        if (!busy) {
            receipts = onLoadReceipts(product.id)
        }
    }

    FirozaFormDialog(
        title = str(StrKey.receiptHistory),
        subtitle = product.name,
        onDismissRequest = onDismiss,
        actions = {
            TextButton(onClick = onDismiss, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
        }
    ) {
        val list = receipts
        if (list == null) {
            Text(str(StrKey.loading))
        } else if (list.isEmpty()) {
            Text(str(StrKey.noReceipts))
        } else {
            list.forEachIndexed { idx, r ->
                if (idx > 0) HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${r.supplier} · ${r.receivedOn}", fontWeight = FontWeight.SemiBold)
                        Text(
                            "${str(StrKey.quantityReceived)}: ${r.quantityReceived} | ${str(StrKey.quantityRemaining)}: ${r.quantityRemaining} | ${str(StrKey.unitCost)}: ${Formatters.money(r.unitCost)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!r.purchaseReference.isNullOrBlank()) {
                            Text("Ref: ${r.purchaseReference}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (canDelete && r.quantityRemaining == r.quantityReceived) {
                        IconButton(
                            onClick = { deleteTarget = r },
                            modifier = Modifier.testTag("receipt_delete_btn_${r.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = str(StrKey.remove),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = "${target.supplier} · ${target.receivedOn}",
            onDismiss = { deleteTarget = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onDeleteReceipt(target, reason)
                deleteTarget = null
            }
        )
    }
}

