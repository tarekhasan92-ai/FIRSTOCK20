package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RetailerApprovalRequestEntity
import com.example.data.local.UserEntity
import com.example.domain.BusinessInfo
import com.example.domain.CurrentUser
import com.example.domain.GroupedDueSummaryRow
import com.example.domain.RetailerBalanceRow
import com.example.domain.RetailerClosingBalanceRow
import com.example.domain.SalesReturnHistoryRow
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import com.example.util.PrintAndExport

private fun buildClosingRows(
    retailers: List<RetailerBalanceRow>,
    userById: Map<String, UserEntity>,
    singleRetailerId: String?,
    srFilterId: String?,
    brandFilter: String?,
    includeZeroBalance: Boolean,
    settledLabel: String,
    dueLabel: String
): List<RetailerClosingBalanceRow> {
    return retailers.filter { r ->
        (singleRetailerId == null || r.id == singleRetailerId) &&
            (srFilterId == null || r.salesmanId == srFilterId || r.assignedSalesmen.any { it.salesmanId == srFilterId }) &&
            (brandFilter.isNullOrBlank() || r.assignedSalesmen.any {
                it.brandScope.contains(brandFilter, ignoreCase = true)
            })
    }.mapNotNull { r ->
        val srRows = if (srFilterId != null) {
            r.assignedSalesmen.filter { it.salesmanId == srFilterId }
        } else {
            r.assignedSalesmen
        }
        val salesVal = if (srFilterId != null) srRows.sumOf { it.salesTotal } else r.salesTotal
        val paidVal = if (srFilterId != null) srRows.sumOf { it.paidTotal } else r.paidTotal
        val retVal = if (srFilterId != null) srRows.sumOf { it.returnsTotal } else r.returnsTotal
        val dueVal = if (srFilterId != null) srRows.sumOf { it.due } else r.due

        if (!includeZeroBalance && dueVal <= 0.01) return@mapNotNull null

        val srSummary = if (srRows.isNotEmpty()) {
            srRows.joinToString(", ") { b ->
                val scope = b.brandScope.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                "${b.salesmanName}$scope"
            }
        } else {
            userById[r.salesmanId]?.fullName ?: "-"
        }
        val brandText = srRows.mapNotNull { it.brandScope.takeIf { s -> s.isNotBlank() } }.distinct().joinToString(", ")
        val combinedSr = if (brandText.isNotBlank()) "$srSummary · $brandText" else srSummary
        RetailerClosingBalanceRow(
            retailerId = r.id,
            retailerName = r.name,
            phone = r.phone,
            address = r.address,
            salesmanSummary = combinedSr,
            salesTotal = salesVal,
            returnsTotal = retVal,
            paidTotal = paidVal,
            closingBalance = dueVal,
            creditLimit = r.creditLimit,
            discountPercent = r.defaultDiscountPercent,
            paymentDueDays = r.paymentDueDays,
            blocked = r.blocked
        )
    }.sortedByDescending { it.closingBalance }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RetailerClosingBalanceSection(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    retailers: List<RetailerBalanceRow>,
    users: List<UserEntity>,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current
    val userById = remember(users) { users.associateBy { it.id } }
    val salesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }

    var selectedRetailerId by remember { mutableStateOf<String?>(null) } // null = All Retailers
    var srFilterId by remember { mutableStateOf<String?>(null) }
    var includeZero by remember { mutableStateOf(true) }

    val allLabel = str(StrKey.allRetailersOption)
    val allSrsLabel = str(StrKey.allSrsView)
    val settledLabel = str(StrKey.settledStatus)
    val dueStatusLabel = str(StrKey.currentDueStatus)

    val rows = remember(retailers, selectedRetailerId, srFilterId, includeZero, userById, user.id, user.canApproveRetailerTerms) {
        buildClosingRows(
            retailers = retailers,
            userById = userById,
            singleRetailerId = selectedRetailerId,
            srFilterId = if (user.canApproveRetailerTerms) srFilterId else user.id,
            brandFilter = null,
            includeZeroBalance = includeZero,
            settledLabel = settledLabel,
            dueLabel = dueStatusLabel
        )
    }

    var pendingCsvBytes by remember { mutableStateOf<ByteArray?>(null) }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val bytes = pendingCsvBytes
        if (uri != null && bytes != null) {
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
        pendingCsvBytes = null
    }

    val title = str(StrKey.closingBalanceSheet)
    val scopeSub = selectedRetailerId?.let { id -> retailers.find { it.id == id }?.name } ?: allLabel

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FirozaSectionCard(title = title) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val retDropdownItems = remember(retailers) { listOf<RetailerBalanceRow?>(null) + retailers }
                FirozaEntityDropdown(
                    label = str(StrKey.singleOrAllRetailers),
                    selectedText = selectedRetailerId?.let { id -> retailers.find { it.id == id }?.name } ?: allLabel,
                    items = retDropdownItems,
                    itemLabel = { it?.name ?: allLabel },
                    itemSubLabel = { it?.let { "${str(StrKey.due)}: ${Formatters.money(it.due)}" } },
                    isSelected = { it?.id == selectedRetailerId },
                    searchable = retDropdownItems.size > 6,
                    searchFilter = { r, q -> r == null || r.name.lowercase().contains(q) || (r.phone?.lowercase()?.contains(q) == true) },
                    leadingIcon = Icons.Default.Storefront,
                    onSelect = { selectedRetailerId = it?.id },
                    modifier = Modifier.fillMaxWidth().testTag("closing_balance_retailer_dropdown")
                )

                if (user.canApproveRetailerTerms && salesmen.isNotEmpty()) {
                    val srItems = remember(salesmen) { listOf<UserEntity?>(null) + salesmen }
                    FirozaEntityDropdown(
                        label = str(StrKey.salesman),
                        selectedText = srFilterId?.let { userById[it]?.fullName } ?: allSrsLabel,
                        items = srItems,
                        itemLabel = { it?.fullName ?: allSrsLabel },
                        isSelected = { it?.id == srFilterId },
                        onSelect = { srFilterId = it?.id },
                        modifier = Modifier.fillMaxWidth().testTag("closing_balance_sr_dropdown")
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = includeZero,
                        onClick = { includeZero = !includeZero },
                        label = { Text(str(StrKey.includeZeroBalance)) },
                        modifier = Modifier.testTag("closing_balance_zero_chip")
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            PrintAndExport.printClosingBalanceReport(context, lang, businessInfo, title, scopeSub, rows)
                        },
                        enabled = rows.isNotEmpty(),
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("closing_balance_print_btn")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(str(StrKey.print), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            PrintAndExport.shareClosingBalancePdf(context, lang, businessInfo, title, scopeSub, rows)
                        },
                        enabled = rows.isNotEmpty(),
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("closing_balance_pdf_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(str(StrKey.sharePdf), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            pendingCsvBytes = PrintAndExport.buildClosingBalanceCsvBytes(lang, rows)
                            csvLauncher.launch("firoza_closing_balances.csv")
                        },
                        enabled = rows.isNotEmpty(),
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("closing_balance_csv_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CSV", maxLines = 1)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                label = str(StrKey.retailers),
                value = "${rows.size}",
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatCard(
                label = str(StrKey.sales),
                value = Formatters.money(rows.sumOf { it.salesTotal }),
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            StatCard(
                label = str(StrKey.closingBalance),
                value = Formatters.money(rows.sumOf { it.closingBalance }),
                highlightColor = if (rows.sumOf { it.closingBalance } > 0.01) MaterialTheme.colorScheme.error else semantic.success,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }

        if (rows.isEmpty()) {
            EmptyStateBanner(message = str(StrKey.noData))
        } else {
            rows.forEach { row ->
                ClosingBalanceRowCard(row = row)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClosingBalanceRowCard(row: RetailerClosingBalanceRow) {
    val semantic = LocalSemanticColors.current
    Card(
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.retailerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (!row.phone.isNullOrBlank()) {
                        Text(row.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = Formatters.money(row.closingBalance),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (row.closingBalance > 0.01) MaterialTheme.colorScheme.error else semantic.success
                    )
                    StatusPill(
                        text = when {
                            row.blocked -> str(StrKey.blocked)
                            row.closingBalance > 0.01 -> str(StrKey.currentDueStatus)
                            else -> str(StrKey.settledStatus)
                        },
                        containerColor = when {
                            row.blocked -> MaterialTheme.colorScheme.errorContainer
                            row.closingBalance > 0.01 -> semantic.warningContainer
                            else -> semantic.successContainer
                        },
                        contentColor = when {
                            row.blocked -> MaterialTheme.colorScheme.error
                            row.closingBalance > 0.01 -> semantic.warning
                            else -> semantic.success
                        }
                    )
                }
            }
            if (row.salesmanSummary.isNotBlank()) {
                Text(
                    text = "${str(StrKey.assignedSrAndBrand)}: ${row.salesmanSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("${str(StrKey.sales)}: ${Formatters.money(row.salesTotal)}", style = MaterialTheme.typography.bodySmall)
                Text("${str(StrKey.paid)}: ${Formatters.money(row.paidTotal)}", style = MaterialTheme.typography.bodySmall, color = semantic.success)
                if (row.returnsTotal > 0.005) {
                    Text("${str(StrKey.returned)}: ${Formatters.money(row.returnsTotal)}", style = MaterialTheme.typography.bodySmall, color = semantic.warning)
                }
            }
            Text(
                text = "${str(StrKey.creditLimit)}: ${if (row.creditLimit > 0.0) Formatters.money(row.creditLimit) else "Unlimited"} · ${str(StrKey.discountPercent)}: ${Formatters.percent(row.discountPercent)}% · ${row.paymentDueDays} ${str(StrKey.days)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RetailerGroupedAndCustomReportsSection(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    retailers: List<RetailerBalanceRow>,
    users: List<UserEntity>,
    brandDueSummaries: List<GroupedDueSummaryRow>,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current
    val userById = remember(users) { users.associateBy { it.id } }
    val salesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }

    // 0 = By Salesman, 1 = By Brand, 2 = By Due Status, 3 = Custom Report Builder
    var reportMode by remember { mutableIntStateOf(0) }

    val srGroups = remember(retailers) {
        val acc = linkedMapOf<String, MutableList<com.example.domain.RetailerSalesmanBreakdown>>()
        retailers.forEach { r ->
            r.assignedSalesmen.forEach { b ->
                acc.getOrPut(b.salesmanId) { mutableListOf() }.add(b)
            }
        }
        acc.entries.map { (srId, list) ->
            val brandSub = list.mapNotNull { it.brandScope.takeIf { s -> s.isNotBlank() } }.distinct().joinToString(", ")
            GroupedDueSummaryRow(
                groupKey = srId,
                groupLabel = list.firstOrNull()?.salesmanName ?: srId,
                subtitle = brandSub,
                retailerCount = list.count { it.salesTotal > 0.0 || it.due > 0.0 || it.paidTotal > 0.0 }.coerceAtLeast(list.size),
                salesTotal = list.sumOf { it.salesTotal },
                returnsTotal = list.sumOf { it.returnsTotal },
                paidTotal = list.sumOf { it.paidTotal },
                totalDue = list.sumOf { it.due }
            )
        }.sortedByDescending { it.totalDue }
    }

    val settledTitle = str(StrKey.settledStatus)
    val currentTitle = str(StrKey.currentDueStatus)
    val overLimitTitle = str(StrKey.creditLimitExceeded)
    val statusGroups = remember(retailers, settledTitle, currentTitle, overLimitTitle) {
        val over = retailers.filter { it.creditLimit > 0.0 && it.due > it.creditLimit }
        val activeDue = retailers.filter { it.due > 0.01 && !(it.creditLimit > 0.0 && it.due > it.creditLimit) }
        val settled = retailers.filter { it.due <= 0.01 }
        listOf(
            Triple("over_limit", overLimitTitle, over),
            Triple("current_due", currentTitle, activeDue),
            Triple("settled", settledTitle, settled)
        ).map { (k, label, list) ->
            GroupedDueSummaryRow(
                groupKey = k,
                groupLabel = label,
                subtitle = "",
                retailerCount = list.size,
                salesTotal = list.sumOf { it.salesTotal },
                returnsTotal = list.sumOf { it.returnsTotal },
                paidTotal = list.sumOf { it.paidTotal },
                totalDue = list.sumOf { it.due }
            )
        }
    }

    // Custom Report state
    var customRetId by remember { mutableStateOf<String?>(null) }
    var customSrId by remember { mutableStateOf<String?>(null) }
    var customBrand by remember { mutableStateOf<String?>(null) }
    var customIncludeZero by remember { mutableStateOf(false) }

    val allRetailersLabel = str(StrKey.allRetailersOption)
    val allSrsLabel = str(StrKey.allSrsView)
    val customRows = remember(retailers, customRetId, customSrId, customBrand, customIncludeZero, userById, user.id, user.canApproveRetailerTerms) {
        buildClosingRows(
            retailers = retailers,
            userById = userById,
            singleRetailerId = customRetId,
            srFilterId = if (user.canApproveRetailerTerms) customSrId else user.id,
            brandFilter = customBrand,
            includeZeroBalance = customIncludeZero,
            settledLabel = settledTitle,
            dueLabel = currentTitle
        )
    }

    var pendingCustomCsv by remember { mutableStateOf<ByteArray?>(null) }
    val customCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val bytes = pendingCustomCsv
        if (uri != null && bytes != null) {
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
        pendingCustomCsv = null
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FirozaResponsiveTabBar(
            tabs = listOf(
                FirozaTabItem(label = str(StrKey.groupBySalesman), testTag = "report_mode_sr"),
                FirozaTabItem(label = str(StrKey.groupByBrand), testTag = "report_mode_brand"),
                FirozaTabItem(label = str(StrKey.groupByDueStatus), testTag = "report_mode_status"),
                FirozaTabItem(label = str(StrKey.customReport), testTag = "report_mode_custom")
            ),
            selectedIndex = reportMode,
            onSelect = { reportMode = it },
            minSingleRowWidthPerTab = 148.dp
        )

        when (reportMode) {
            0 -> GroupedSummaryList(srGroups)
            1 -> GroupedSummaryList(brandDueSummaries)
            2 -> GroupedSummaryList(statusGroups)
            3 -> {
                FirozaSectionCard(title = str(StrKey.customReport)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val retItems = remember(retailers) { listOf<RetailerBalanceRow?>(null) + retailers }
                        FirozaEntityDropdown(
                            label = str(StrKey.singleOrAllRetailers),
                            selectedText = customRetId?.let { id -> retailers.find { it.id == id }?.name } ?: allRetailersLabel,
                            items = retItems,
                            itemLabel = { it?.name ?: allRetailersLabel },
                            isSelected = { it?.id == customRetId },
                            onSelect = { customRetId = it?.id },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (user.canApproveRetailerTerms && salesmen.isNotEmpty()) {
                            val srItems = remember(salesmen) { listOf<UserEntity?>(null) + salesmen }
                            FirozaEntityDropdown(
                                label = str(StrKey.salesman),
                                selectedText = customSrId?.let { userById[it]?.fullName } ?: allSrsLabel,
                                items = srItems,
                                itemLabel = { it?.fullName ?: allSrsLabel },
                                isSelected = { it?.id == customSrId },
                                onSelect = { customSrId = it?.id },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        BrandFilterDropdown(
                            selectedBrand = customBrand,
                            brands = CatalogPresets.DEFAULT_MOBILE_BRANDS,
                            onSelectBrand = { customBrand = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                        FilterChip(
                            selected = customIncludeZero,
                            onClick = { customIncludeZero = !customIncludeZero },
                            label = { Text(str(StrKey.includeZeroBalance)) }
                        )
                        val customSub = listOfNotNull(
                            customRetId?.let { id -> retailers.find { it.id == id }?.name } ?: allRetailersLabel,
                            customSrId?.let { userById[it]?.fullName },
                            customBrand
                        ).joinToString(" • ")

                        val customReportTitle = str(StrKey.customReport)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    PrintAndExport.printClosingBalanceReport(
                                        context, lang, businessInfo, customReportTitle, customSub, customRows
                                    )
                                },
                                enabled = customRows.isNotEmpty(),
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("custom_report_print_btn")
                            ) {
                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(str(StrKey.print), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    PrintAndExport.shareClosingBalancePdf(
                                        context, lang, businessInfo, customReportTitle, customSub, customRows
                                    )
                                },
                                enabled = customRows.isNotEmpty(),
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("custom_report_pdf_btn")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(str(StrKey.sharePdf), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    pendingCustomCsv = PrintAndExport.buildClosingBalanceCsvBytes(lang, customRows)
                                    customCsvLauncher.launch("firoza_custom_report.csv")
                                },
                                enabled = customRows.isNotEmpty(),
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("custom_report_csv_btn")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("CSV", maxLines = 1)
                            }
                        }
                    }
                }
                if (customRows.isEmpty()) {
                    EmptyStateBanner(message = str(StrKey.noData))
                } else {
                    customRows.forEach { ClosingBalanceRowCard(it) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupedSummaryList(rows: List<GroupedDueSummaryRow>) {
    val semantic = LocalSemanticColors.current
    if (rows.isEmpty()) {
        EmptyStateBanner(message = str(StrKey.noData))
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { g ->
                Card(
                    shape = FirozaCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(g.groupLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${str(StrKey.retailers)}: ${g.retailerCount}" +
                                        if (g.subtitle.isNotBlank()) " · ${g.subtitle}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = Formatters.money(g.totalDue),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (g.totalDue > 0.01) MaterialTheme.colorScheme.error else semantic.success
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("${str(StrKey.sales)}: ${Formatters.money(g.salesTotal)}", style = MaterialTheme.typography.bodySmall)
                            Text("${str(StrKey.paid)}: ${Formatters.money(g.paidTotal)}", style = MaterialTheme.typography.bodySmall, color = semantic.success)
                            if (g.returnsTotal > 0.005) {
                                Text("${str(StrKey.returned)}: ${Formatters.money(g.returnsTotal)}", style = MaterialTheme.typography.bodySmall, color = semantic.warning)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RetailerApprovalsAndReturnsSection(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    retailers: List<RetailerBalanceRow>,
    approvals: List<RetailerApprovalRequestEntity>,
    returnHistory: List<SalesReturnHistoryRow>,
    busy: Boolean,
    onReviewApproval: (requestId: String, approve: Boolean, reviewNote: String?) -> Unit,
    onOpenReturnForRetailer: (RetailerBalanceRow) -> Unit,
    onRequestTermsForRetailer: (RetailerBalanceRow) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current
    val retailerNameById = remember(retailers) { retailers.associate { it.id to it.name } }

    var reviewDialogTarget by remember { mutableStateOf<Pair<RetailerApprovalRequestEntity, Boolean>?>(null) }
    var selectedActionRetailerId by remember(retailers) { mutableStateOf(retailers.firstOrNull()?.id ?: "") }
    val selectedActionRetailer = retailers.find { it.id == selectedActionRetailerId } ?: retailers.firstOrNull()

    val visibleApprovals = remember(approvals, user.id, user.canApproveRetailerTerms) {
        if (user.canApproveRetailerTerms) approvals
        else approvals.filter { it.requestedBy == user.id || retailers.any { r -> r.id == it.retailerId } }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (selectedActionRetailer != null) {
            FirozaSectionCard(title = str(StrKey.quickActions)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FirozaEntityDropdown(
                        label = str(StrKey.selectRetailer),
                        selectedText = selectedActionRetailer.name,
                        items = retailers,
                        itemLabel = { it.name },
                        itemSubLabel = { "${str(StrKey.due)}: ${Formatters.money(it.due)}" },
                        isSelected = { it.id == selectedActionRetailer.id },
                        searchable = retailers.size > 5,
                        searchFilter = { r, q -> r.name.lowercase().contains(q) || (r.phone?.lowercase()?.contains(q) == true) },
                        leadingIcon = Icons.Default.Storefront,
                        onSelect = { selectedActionRetailerId = it.id },
                        modifier = Modifier.fillMaxWidth()
                    )
                    FirozaResponsivePair(
                        minTwoColumnWidth = 280.dp,
                        spacing = 8.dp,
                        first = { mod ->
                            if (user.canApproveRetailerTerms || user.permissions.returns) {
                                Button(
                                    onClick = { onOpenReturnForRetailer(selectedActionRetailer) },
                                    enabled = !busy,
                                    shape = FirozaButtonShape,
                                    modifier = mod.heightIn(min = 46.dp).testTag("approvals_tab_return_btn")
                                ) {
                                    Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(str(StrKey.returnFromRetailer))
                                }
                            } else Spacer(mod)
                        },
                        second = { mod ->
                            if (user.canApproveRetailerTerms || user.permissions.retailerManage) {
                                OutlinedButton(
                                    onClick = { onRequestTermsForRetailer(selectedActionRetailer) },
                                    enabled = !busy,
                                    shape = FirozaButtonShape,
                                    modifier = mod.heightIn(min = 46.dp).testTag("approvals_tab_request_terms_btn")
                                ) {
                                    Text(str(StrKey.requestTermsChange))
                                }
                            } else Spacer(mod)
                        }
                    )
                }
            }
        }

        FirozaSectionCard(title = str(StrKey.pendingApprovals)) {
            if (visibleApprovals.isEmpty()) {
                EmptyStateBanner(message = str(StrKey.noData))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    visibleApprovals.forEach { req ->
                        val retName = retailerNameById[req.retailerId] ?: req.retailerId.take(8)
                        Card(
                            shape = FirozaCardShape,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(retName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${str(StrKey.requestedByLabel)}: ${req.requestedByName} · ${Formatters.formatDateTime(req.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = when (req.status) {
                                            "approved" -> str(StrKey.approved)
                                            "rejected" -> str(StrKey.rejected)
                                            else -> str(StrKey.pendingApprovals)
                                        },
                                        containerColor = when (req.status) {
                                            "approved" -> semantic.successContainer
                                            "rejected" -> MaterialTheme.colorScheme.errorContainer
                                            else -> semantic.warningContainer
                                        },
                                        contentColor = when (req.status) {
                                            "approved" -> semantic.success
                                            "rejected" -> MaterialTheme.colorScheme.error
                                            else -> semantic.warning
                                        }
                                    )
                                }
                                Text(
                                    "${str(StrKey.proposedTerms)}: ${Formatters.money(req.proposedCreditLimit)} | ${Formatters.percent(req.proposedDiscountPercent)}% | ${req.proposedPaymentDueDays} ${str(StrKey.days)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "${str(StrKey.reason)}: ${req.reason}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!req.reviewedByName.isNullOrBlank()) {
                                    Text(
                                        "${str(StrKey.reviewedByLabel)}: ${req.reviewedByName}${req.reviewNote?.let { " · $it" } ?: ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (req.status == "pending" && user.canApproveRetailerTerms) {
                                    FirozaResponsivePair(
                                        minTwoColumnWidth = 240.dp,
                                        spacing = 8.dp,
                                        first = { mod ->
                                            Button(
                                                onClick = { reviewDialogTarget = req to true },
                                                enabled = !busy,
                                                shape = FirozaButtonShape,
                                                modifier = mod.heightIn(min = 44.dp).testTag("approve_req_${req.id}")
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(str(StrKey.approve))
                                            }
                                        },
                                        second = { mod ->
                                            OutlinedButton(
                                                onClick = { reviewDialogTarget = req to false },
                                                enabled = !busy,
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                shape = FirozaButtonShape,
                                                modifier = mod.heightIn(min = 44.dp).testTag("reject_req_${req.id}")
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(str(StrKey.reject))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FirozaSectionCard(title = str(StrKey.returnHistory)) {
            if (returnHistory.isEmpty()) {
                EmptyStateBanner(message = str(StrKey.noData))
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    returnHistory.forEach { sr ->
                        Card(
                            shape = FirozaCardShape,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(sr.retailerName, fontWeight = FontWeight.Bold)
                                        Text(
                                            "${sr.productName} x${sr.qty}${sr.imei?.let { " · IMEI $it" } ?: ""}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "${sr.salesmanName} · ${Formatters.formatDateTime(sr.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            Formatters.money(sr.refundAmount),
                                            fontWeight = FontWeight.Bold,
                                            color = semantic.warning
                                        )
                                        StatusPill(
                                            text = when (sr.resolution) {
                                                "refund_stock" -> str(StrKey.refundToStock)
                                                "damaged_rma" -> str(StrKey.damagedRma)
                                                else -> str(StrKey.warrantyReplace)
                                            },
                                            containerColor = semantic.warningContainer,
                                            contentColor = semantic.warning
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { PrintAndExport.printReturnCreditNote(context, lang, businessInfo, sr) },
                                        shape = FirozaButtonShape,
                                        modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                    ) {
                                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(str(StrKey.print))
                                    }
                                    OutlinedButton(
                                        onClick = { PrintAndExport.shareReturnCreditNotePdf(context, lang, businessInfo, sr) },
                                        shape = FirozaButtonShape,
                                        modifier = Modifier.weight(1f).heightIn(min = 42.dp)
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(str(StrKey.sharePdf))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reviewDialogTarget?.let { (req, approve) ->
        ApprovalReviewNoteDialog(
            request = req,
            retailerName = retailerNameById[req.retailerId] ?: req.retailerId.take(8),
            approve = approve,
            onDismiss = { reviewDialogTarget = null },
            onConfirm = { note ->
                onReviewApproval(req.id, approve, note)
                reviewDialogTarget = null
            }
        )
    }
}
