package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.UserEntity
import com.example.domain.BulkProductImportLine
import com.example.domain.BulkProductImportPreview
import com.example.domain.BulkRetailerImportLine
import com.example.domain.BulkRetailerImportPreview
import com.example.domain.ProductStockRow
import com.example.domain.RetailerBalanceRow
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.theme.LocalSemanticColors
import com.example.util.ExcelImportHelper
import com.example.util.Formatters
import com.example.util.PrintAndExport
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductExcelImportDialog(
    products: List<ProductStockRow>,
    imeis: List<ImeiUnitEntity>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (
        lines: List<BulkProductImportLine>,
        defaultSupplier: String,
        defaultPurchaseRef: String,
        defaultReceivedOn: String
    ) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current

    var pickedFileName by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<BulkProductImportPreview?>(null) }
    var defaultSupplier by remember { mutableStateOf("Opening / Excel Import") }
    var defaultPurchaseRef by remember { mutableStateOf("XLSX-${Formatters.todayIsoDhaka()}") }
    var defaultReceivedOn by remember { mutableStateOf(Formatters.todayIsoDhaka()) }

    val pickFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "selected.xlsx"
            val read = ExcelImportHelper.readSpreadsheetFromUri(context, uri)
            preview = ExcelImportHelper.parseProductsPreview(
                tableRows = read.rows,
                existingProducts = products,
                existingImeis = imeis,
                readError = read.errorMessage
            )
        }
    }

    val saveSampleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            val bytes = ExcelImportHelper.buildSampleProductsXlsxBytes()
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast(
                if (lang == AppLang.BN) "স্যাম্পল প্রোডাক্ট এক্সেল (.xlsx) সেভ হয়েছে"
                else "Sample Products Excel (.xlsx) saved"
            )
        }
    }

    val validLines = preview?.lines?.filter { it.isValid }.orEmpty()
    val errorLines = preview?.lines?.filter { !it.isValid }.orEmpty()
    val newProductsCount = validLines.count { it.existingProductId == null }
    val existingStockInCount = validLines.count { it.existingProductId != null }
    val totalImeisCount = validLines.sumOf { if (it.isSmartphone) it.imeis.size else 0 }
    val totalButtonQty = validLines.sumOf { if (!it.isSmartphone) it.qty else 0 }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 720.dp),
            shape = FirozaCardShape,
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.TableView,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = str(StrKey.importProductsExcel),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Card(
                    shape = FirozaCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (lang == AppLang.BN)
                                "সমর্থিত ফরম্যাট: .xlsx (Excel) অথবা .csv (UTF-8)"
                            else
                                "Supported formats: .xlsx (Excel) or .csv (UTF-8)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (lang == AppLang.BN)
                                "কলাম: product_name, model, type (Smartphone / Button Phone), selling_price, cost_price, qty, imeis, supplier, purchase_ref, received_on, low_stock_threshold।\nস্মার্টফোনের ক্ষেত্রে এক সেলে কমা দিয়ে একাধিক IMEI অথবা একই পণ্যের একাধিক সারিতে ১টি করে IMEI দেওয়া যাবে। বাটন ফোনে শুধু qty দিলেই স্টক যুক্ত হবে।"
                            else
                                "Columns: product_name, model, type (Smartphone / Button Phone), selling_price, cost_price, qty, imeis, supplier, purchase_ref, received_on, low_stock_threshold.\nSmartphones accept comma-separated IMEIs in one cell or 1 IMEI per row (auto-grouped). Button Phones take qty without IMEIs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FirozaResponsivePair(
                    minTwoColumnWidth = 300.dp,
                    spacing = 8.dp,
                    first = { mod ->
                        Button(
                            onClick = {
                                pickFileLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/*",
                                        "*/*"
                                    )
                                )
                            },
                            shape = FirozaButtonShape,
                            modifier = mod.heightIn(min = 48.dp).testTag("product_excel_pick_file_btn")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.chooseExcelFile), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    second = { mod ->
                        OutlinedButton(
                            onClick = { saveSampleLauncher.launch("firoza_products_bulk_sample.xlsx") },
                            shape = FirozaButtonShape,
                            modifier = mod.heightIn(min = 48.dp).testTag("product_excel_download_sample_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.downloadSampleExcel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                )

                FirozaResponsivePair(
                    minTwoColumnWidth = 280.dp,
                    spacing = 8.dp,
                    first = { mod ->
                        OutlinedTextField(
                            value = defaultSupplier,
                            onValueChange = { defaultSupplier = it },
                            label = { Text(str(StrKey.supplier)) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = mod.testTag("product_excel_default_supplier_input")
                        )
                    },
                    second = { mod ->
                        OutlinedTextField(
                            value = defaultPurchaseRef,
                            onValueChange = { defaultPurchaseRef = it },
                            label = { Text(str(StrKey.purchaseReference)) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = mod.testTag("product_excel_default_ref_input")
                        )
                    }
                )

                DateInputField(
                    value = defaultReceivedOn,
                    onValueChange = { defaultReceivedOn = it },
                    label = str(StrKey.date),
                    modifier = Modifier.fillMaxWidth().testTag("product_excel_default_date_input")
                )

                if (pickedFileName != null) {
                    Text(
                        text = "${if (lang == AppLang.BN) "নির্বাচিত ফাইল" else "File"}: $pickedFileName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                val currentPreview = preview
                if (currentPreview != null) {
                    HorizontalDivider()
                    if (currentPreview.fatalError != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = FirozaCardShape
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(currentPreview.fatalError, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    } else {
                        Text(
                            text = str(StrKey.excelImportSummary),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = if (lang == AppLang.BN) "নতুন পণ্য: $newProductsCount" else "New Products: $newProductsCount",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (existingStockInCount > 0) {
                                StatusPill(
                                    text = if (lang == AppLang.BN) "বিদ্যমান স্টক-ইন: $existingStockInCount" else "Existing Stock-In: $existingStockInCount",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            StatusPill(
                                text = "IMEI: $totalImeisCount",
                                containerColor = semantic.successContainer,
                                contentColor = semantic.success
                            )
                            StatusPill(
                                text = if (lang == AppLang.BN) "বাটন স্টক: $totalButtonQty" else "Non-IMEI Qty: $totalButtonQty",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            if (errorLines.isNotEmpty()) {
                                StatusPill(
                                    text = if (lang == AppLang.BN) "ত্রুটি: ${errorLines.size}" else "Errors: ${errorLines.size}",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (currentPreview.warningMessages.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                currentPreview.warningMessages.take(4).forEach { w ->
                                    Text(
                                        text = "• $w",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.warning
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            currentPreview.lines.forEach { line ->
                                Card(
                                    shape = FirozaCardShape,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (line.isValid) MaterialTheme.colorScheme.surfaceContainerLow
                                        else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (line.isValid) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = line.name + (line.model?.let { " ($it)" } ?: ""),
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(
                                                imageVector = if (line.isValid) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                                contentDescription = null,
                                                tint = if (line.isValid) semantic.success else MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        val typeStr = if (line.isSmartphone) str(StrKey.smartphone) else str(StrKey.buttonPhone)
                                        val actionTag = if (line.existingProductId != null) {
                                            if (lang == AppLang.BN) "স্টক-ইন" else "Stock-In"
                                        } else {
                                            if (lang == AppLang.BN) "নতুন" else "New"
                                        }
                                        Text(
                                            text = "$actionTag · $typeStr · ${str(StrKey.sellingPrice)}: ${Formatters.money(line.sellingPrice)} · ${str(StrKey.latestPurchaseCost)}: ${line.unitCost?.let { Formatters.money(it) } ?: "-"} · Qty: ${line.qty}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (line.imeis.isNotEmpty()) {
                                            val sampleImeis = line.imeis.take(3).joinToString(", ") +
                                                if (line.imeis.size > 3) " +${line.imeis.size - 3} more" else ""
                                            Text(
                                                text = "IMEIs (${line.imeis.size}): $sampleImeis",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        if (line.error != null) {
                                            Text(
                                                text = line.error,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(str(StrKey.cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirmImport(validLines, defaultSupplier, defaultPurchaseRef, defaultReceivedOn)
                        },
                        enabled = !busy && validLines.isNotEmpty(),
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("product_excel_confirm_btn")
                    ) {
                        Text(
                            if (validLines.isNotEmpty()) "${str(StrKey.confirmAndImport)} (${validLines.size})"
                            else str(StrKey.confirmAndImport)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RetailerExcelImportDialog(
    existingRetailers: List<RetailerBalanceRow>,
    users: List<UserEntity>,
    currentUserId: String,
    canSelectAnySalesman: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (lines: List<BulkRetailerImportLine>, defaultOpeningDate: String?) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current

    val salesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }
    var defaultSalesmanId by remember(salesmen, currentUserId, canSelectAnySalesman) {
        mutableStateOf(if (canSelectAnySalesman) (salesmen.firstOrNull()?.id ?: currentUserId) else currentUserId)
    }
    var defaultOpeningDate by remember {
        mutableStateOf(
            LocalDate.now(Formatters.DHAKA_ZONE).minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)
        )
    }
    var pickedFileName by remember { mutableStateOf<String?>(null) }
    var lastReadRows by remember { mutableStateOf<List<List<String>>?>(null) }
    var lastReadError by remember { mutableStateOf<String?>(null) }

    val preview = remember(lastReadRows, lastReadError, existingRetailers, users, defaultSalesmanId) {
        val rows = lastReadRows ?: return@remember null
        ExcelImportHelper.parseRetailersPreview(
            tableRows = rows,
            existingRetailers = existingRetailers,
            users = users,
            defaultSalesmanId = defaultSalesmanId,
            readError = lastReadError
        )
    }

    val pickFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "retailers.xlsx"
            val read = ExcelImportHelper.readSpreadsheetFromUri(context, uri)
            lastReadRows = read.rows
            lastReadError = read.errorMessage
        }
    }

    val saveSampleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            val srName = users.find { it.id == defaultSalesmanId }?.fullName ?: "Rahim Salesman"
            val bytes = ExcelImportHelper.buildSampleRetailersXlsxBytes(srName)
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast(
                if (lang == AppLang.BN) "স্যাম্পল রিটেইলার এক্সেল (.xlsx) সেভ হয়েছে"
                else "Sample Retailers Excel (.xlsx) saved"
            )
        }
    }

    val validLines = preview?.lines?.filter { it.isValid }.orEmpty()
    val duplicateLines = preview?.lines?.filter { it.isDuplicate }.orEmpty()
    val errorLines = preview?.lines?.filter { it.error != null }.orEmpty()
    val openingCount = validLines.count { it.openingBalance > 0.0 }
    val totalOpeningSum = validLines.sumOf { it.openingBalance }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 720.dp),
            shape = FirozaCardShape,
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.TableView,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = str(StrKey.importRetailersExcel),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Card(
                    shape = FirozaCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (lang == AppLang.BN)
                                "সমর্থিত ফরম্যাট: .xlsx (Excel) অথবা .csv (UTF-8)"
                            else
                                "Supported formats: .xlsx (Excel) or .csv (UTF-8)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (lang == AppLang.BN)
                                "কলাম: retailer_name, phone, address, salesman, opening_balance, opening_paid, opening_date, opening_reference, opening_notes, credit_limit, discount_percent, payment_due_days।\nওপেনিং ব্যালান্স ও পূর্বের পরিশোধ (opening_paid) থাকলে স্বয়ংক্রিয়ভাবে রিটেইলারের লেজার, জমা ও আগের লেনদেন হিসাব যুক্ত হবে।"
                            else
                                "Columns: retailer_name, phone, address, salesman, opening_balance, opening_paid, opening_date, opening_reference, opening_notes, credit_limit, discount_percent, payment_due_days.\nOpening balance & previous payments automatically post to each retailer's ledger and previous transactions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FirozaResponsivePair(
                    minTwoColumnWidth = 300.dp,
                    spacing = 8.dp,
                    first = { mod ->
                        Button(
                            onClick = {
                                pickFileLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/*",
                                        "*/*"
                                    )
                                )
                            },
                            shape = FirozaButtonShape,
                            modifier = mod.heightIn(min = 48.dp).testTag("retailer_excel_pick_file_btn")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.chooseExcelFile), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    second = { mod ->
                        OutlinedButton(
                            onClick = { saveSampleLauncher.launch("firoza_retailers_bulk_sample.xlsx") },
                            shape = FirozaButtonShape,
                            modifier = mod.heightIn(min = 48.dp).testTag("retailer_excel_download_sample_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.downloadSampleExcel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                )

                if (canSelectAnySalesman && salesmen.isNotEmpty()) {
                    val selectedSm = salesmen.find { it.id == defaultSalesmanId }
                    FirozaEntityDropdown(
                        label = "${str(StrKey.salesman)} (Default)",
                        selectedText = selectedSm?.fullName ?: "",
                        items = salesmen,
                        itemLabel = { it.fullName },
                        itemSubLabel = { it.phone ?: it.email },
                        isSelected = { it.id == defaultSalesmanId },
                        leadingIcon = Icons.Default.Person,
                        onSelect = { defaultSalesmanId = it.id },
                        modifier = Modifier.fillMaxWidth().testTag("retailer_excel_default_sr_dropdown")
                    )
                }

                DateInputField(
                    value = defaultOpeningDate,
                    onValueChange = { defaultOpeningDate = it },
                    label = str(StrKey.openingDateLabel),
                    modifier = Modifier.fillMaxWidth().testTag("retailer_excel_default_date_input")
                )

                if (pickedFileName != null) {
                    Text(
                        text = "${if (lang == AppLang.BN) "নির্বাচিত ফাইল" else "File"}: $pickedFileName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (preview != null) {
                    HorizontalDivider()
                    if (preview.fatalError != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = FirozaCardShape
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(preview.fatalError, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    } else {
                        Text(
                            text = str(StrKey.excelImportSummary),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = if (lang == AppLang.BN) "নতুন রিটেইলার: ${validLines.size}" else "New Retailers: ${validLines.size}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            StatusPill(
                                text = if (lang == AppLang.BN) "মোট ওপেনিং বাকি: ${Formatters.money(totalOpeningSum)} ($openingCount)" else "Opening Due: ${Formatters.money(totalOpeningSum)} ($openingCount)",
                                containerColor = semantic.warningContainer,
                                contentColor = semantic.warning
                            )
                            if (duplicateLines.isNotEmpty()) {
                                StatusPill(
                                    text = if (lang == AppLang.BN) "ডুপ্লিকেট বাদ: ${duplicateLines.size}" else "Duplicates Skipped: ${duplicateLines.size}",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (errorLines.isNotEmpty()) {
                                StatusPill(
                                    text = if (lang == AppLang.BN) "ত্রুটি: ${errorLines.size}" else "Errors: ${errorLines.size}",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (preview.warningMessages.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                preview.warningMessages.take(4).forEach { w ->
                                    Text(
                                        text = "• $w",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.warning
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            preview.lines.forEach { line ->
                                Card(
                                    shape = FirozaCardShape,
                                    colors = CardDefaults.cardColors(
                                        containerColor = when {
                                            line.error != null -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                            line.isDuplicate -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (line.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = line.name + (line.phone?.let { " ($it)" } ?: ""),
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (line.isDuplicate) {
                                                StatusPill(
                                                    text = if (lang == AppLang.BN) "আগে থেকেই আছে" else "Duplicate",
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (line.isValid) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                                    contentDescription = null,
                                                    tint = if (line.isValid) semantic.success else MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "SR: ${line.salesmanName} · ${str(StrKey.openingBalance)}: ${Formatters.money(line.openingBalance)} · ${str(StrKey.creditLimit)}: ${Formatters.money(line.creditLimit)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (line.openingBalance > 0.0) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!line.address.isNullOrBlank()) {
                                            Text(
                                                text = line.address,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (line.error != null) {
                                            Text(
                                                text = line.error,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(str(StrKey.cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirmImport(validLines, defaultOpeningDate.ifBlank { null })
                        },
                        enabled = !busy && validLines.isNotEmpty(),
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_excel_confirm_btn")
                    ) {
                        Text(
                            if (validLines.isNotEmpty()) "${str(StrKey.confirmAndImport)} (${validLines.size})"
                            else str(StrKey.confirmAndImport)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoucherExcelImportDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (lines: List<com.example.domain.BulkVoucherImportLine>) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current

    var pickedFileName by remember { mutableStateOf<String?>(null) }
    var lastReadRows by remember { mutableStateOf<List<List<String>>?>(null) }
    var lastReadError by remember { mutableStateOf<String?>(null) }

    val preview = remember(lastReadRows, lastReadError) {
        val rows = lastReadRows ?: return@remember null
        ExcelImportHelper.parseVouchersPreview(rows, lastReadError)
    }

    val pickFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedFileName = uri.lastPathSegment?.substringAfterLast('/') ?: "vouchers.xlsx"
            val read = ExcelImportHelper.readSpreadsheetFromUri(context, uri)
            lastReadRows = read.rows
            lastReadError = read.errorMessage
        }
    }

    val saveSampleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        if (uri != null) {
            val bytes = ExcelImportHelper.buildSampleVouchersXlsxBytes()
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast(
                if (lang == AppLang.BN) "স্যাম্পল ভাউচার এক্সেল (.xlsx) সেভ হয়েছে"
                else "Sample Vouchers Excel (.xlsx) saved"
            )
        }
    }

    val validLines = preview?.lines?.filter { it.isValid }.orEmpty()
    val errorLines = preview?.lines?.filter { !it.isValid }.orEmpty()
    val totalAmountSum = validLines.sumOf { it.amount }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 720.dp),
            shape = FirozaCardShape,
            tonalElevation = 4.dp,
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Default.TableView,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (lang == AppLang.BN) "ভাউচার ও পূর্বের ইনভয়েস ইমপোর্ট" else "Import Vouchers & Past Invoices",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Card(
                    shape = FirozaCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (lang == AppLang.BN)
                                "সমর্থিত ফরম্যাট: .xlsx (Excel) অথবা .csv (UTF-8)"
                            else
                                "Supported formats: .xlsx (Excel) or .csv (UTF-8)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (lang == AppLang.BN)
                                "কলাম: voucher_type (Sale/Receipt/Expense/Payment), voucher_date, party_name, reference_no, amount, paid_amount, notes।\nপুর্বের সমস্ত বিক্রয়, কালেকশন, খরচ এবং পেমেন্ট ভাউচার এক ক্লিকে লেজারে যোগ হবে।"
                            else
                                "Columns: voucher_type (Sale/Receipt/Expense/Payment), voucher_date, party_name, reference_no, amount, paid_amount, notes.\nPast sales, collections, expenses, and payments automatically post to ledger and reports.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FirozaResponsivePair(
                    minTwoColumnWidth = 300.dp,
                    spacing = 8.dp,
                    first = { mod ->
                        Button(
                            onClick = {
                                pickFileLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/*",
                                        "*/*"
                                    )
                                )
                            },
                            shape = FirozaButtonShape,
                            modifier = mod.heightIn(min = 48.dp).testTag("voucher_excel_pick_file_btn")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (lang == AppLang.BN) "ফাইল বেছে নিন" else "Choose File", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    },
                    second = { mod ->
                        OutlinedButton(
                            onClick = { saveSampleLauncher.launch("firoza_vouchers_bulk_sample.xlsx") },
                            shape = FirozaButtonShape,
                            modifier = mod.heightIn(min = 48.dp).testTag("voucher_excel_download_sample_btn")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (lang == AppLang.BN) "স্যাম্পল ডাউনলোড" else "Download Sample", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                )

                if (pickedFileName != null) {
                    Text(
                        text = "${if (lang == AppLang.BN) "নির্বাচিত ফাইল" else "File"}: $pickedFileName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (preview != null) {
                    HorizontalDivider()
                    if (preview.fatalError != null) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = FirozaCardShape
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(preview.fatalError, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    } else {
                        Text(
                            text = str(StrKey.excelImportSummary),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = if (lang == AppLang.BN) "সঠিক এন্ট্রি: ${validLines.size}" else "Valid Vouchers: ${validLines.size}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            StatusPill(
                                text = if (lang == AppLang.BN) "মোট পরিমাণ: ${Formatters.money(totalAmountSum)}" else "Total Amount: ${Formatters.money(totalAmountSum)}",
                                containerColor = semantic.successContainer,
                                contentColor = semantic.success
                            )
                            if (errorLines.isNotEmpty()) {
                                StatusPill(
                                    text = if (lang == AppLang.BN) "ত্রুটি: ${errorLines.size}" else "Errors: ${errorLines.size}",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            preview.lines.forEach { line ->
                                Card(
                                    shape = FirozaCardShape,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (line.error != null) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (line.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${line.voucherType}: ${line.partyName}",
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodyMedium,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Icon(
                                                imageVector = if (line.isValid) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                                contentDescription = null,
                                                tint = if (line.isValid) semantic.success else MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = "${str(StrKey.date)}: ${line.date ?: "-"} · ${str(StrKey.amount)}: ${Formatters.money(line.amount)} · Paid: ${Formatters.money(line.paidAmount)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (!line.notes.isNullOrBlank()) {
                                            Text(
                                                text = line.notes,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (line.error != null) {
                                            Text(
                                                text = line.error,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(str(StrKey.cancel))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirmImport(validLines)
                        },
                        enabled = !busy && validLines.isNotEmpty(),
                        shape = FirozaButtonShape,
                        modifier = Modifier.heightIn(min = 48.dp).testTag("voucher_excel_confirm_btn")
                    ) {
                        Text(
                            if (validLines.isNotEmpty()) "${str(StrKey.confirmAndImport)} (${validLines.size})"
                            else str(StrKey.confirmAndImport)
                        )
                    }
                }
            }
        }
    }
}
