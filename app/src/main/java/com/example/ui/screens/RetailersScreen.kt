package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import com.example.domain.ImeiCheckResult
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.AssignmentInd
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import com.example.data.local.ImeiUnitEntity
import com.example.data.local.RetailerApprovalRequestEntity
import com.example.data.local.RetailerPaymentEntity
import com.example.data.local.RetailerSalesmanAssignmentEntity
import com.example.data.local.SalesReturnEntity
import com.example.data.local.UserEntity
import com.example.domain.BulkRetailerImportLine
import com.example.domain.BusinessInfo
import com.example.domain.CurrentUser
import com.example.domain.GroupedDueSummaryRow
import com.example.domain.ReceiptItemLine
import com.example.domain.RecordUpdateValues
import com.example.domain.RetailerAssignmentInput
import com.example.domain.RetailerBalanceRow
import com.example.domain.RetailerLedgerEntry
import com.example.domain.RetailerNavSection
import com.example.domain.SaleHistoryRow
import com.example.domain.SalesReturnHistoryRow
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.DateInputField
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaEntityDropdown
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.FirozaResponsiveTabBar
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.FirozaTabItem
import com.example.ui.components.PermissionDisabledBanner
import com.example.ui.components.RecordActionDialog
import com.example.ui.components.RecordActionsInline
import com.example.ui.components.RecordEditKind
import com.example.ui.components.RetailerApprovalsAndReturnsSection
import com.example.ui.components.RetailerAssignmentsDialog
import com.example.ui.components.RetailerClosingBalanceSection
import com.example.ui.components.RetailerGroupedAndCustomReportsSection
import com.example.ui.components.RetailerProductReturnDialog
import com.example.ui.components.RetailerTermsRequestDialog
import com.example.ui.components.StatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.firozaFieldColors
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import com.example.util.PrintAndExport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RetailersScreen(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    retailers: List<RetailerBalanceRow>,
    users: List<UserEntity>,
    busy: Boolean,
    initialRetailerId: String? = null,
    initialDueOnly: Boolean = false,
    initialSection: RetailerNavSection = RetailerNavSection.DEFAULT,
    focusNonce: Int = 0,
    observeLedger: (retailerId: String, fromDate: String, toDate: String) -> Flow<List<RetailerLedgerEntry>>,
    onLoadSaleItems: suspend (String) -> List<ReceiptItemLine>,
    onAddRetailer: (name: String, phone: String?, address: String?, salesmanId: String, creditLimit: Double) -> Unit,
    onCollectPayment: (retailerId: String, amount: Double, note: String?, onPaid: (RetailerPaymentEntity) -> Unit) -> Unit,
    onManageRecord: (table: String, id: String, action: String, values: RecordUpdateValues?, reason: String) -> Unit,
    onStartSale: (retailerId: String) -> Unit = {},
    onShowToast: (String) -> Unit,
    assignments: List<RetailerSalesmanAssignmentEntity> = emptyList(),
    approvals: List<RetailerApprovalRequestEntity> = emptyList(),
    saleHistoryRows: List<SaleHistoryRow> = emptyList(),
    salesReturns: List<SalesReturnEntity> = emptyList(),
    salesReturnHistory: List<SalesReturnHistoryRow> = emptyList(),
    brandDueSummaries: List<GroupedDueSummaryRow> = emptyList(),
    allImeis: List<ImeiUnitEntity> = emptyList(),
    observeLedgerFiltered: ((retailerId: String, fromDate: String, toDate: String, salesmanFilterId: String?) -> Flow<List<RetailerLedgerEntry>>)? = null,
    onAddRetailerWithTerms: ((name: String, phone: String?, address: String?, salesmanId: String, creditLimit: Double, discountPercent: Double, paymentDueDays: Int, extraAssignments: List<RetailerAssignmentInput>) -> Unit)? = null,
    onCollectPaymentForSr: ((retailerId: String, amount: Double, note: String?, salesmanId: String?, onPaid: (RetailerPaymentEntity) -> Unit) -> Unit)? = null,
    onSaveAssignments: (retailerId: String, primarySalesmanId: String, assignments: List<RetailerAssignmentInput>, reason: String) -> Unit = { _, _, _, _ -> },
    onSubmitTermsChange: (retailerId: String, creditLimit: Double, discountPercent: Double, paymentDueDays: Int, reason: String) -> Unit = { _, _, _, _, _ -> },
    onReviewTermsChange: (requestId: String, approve: Boolean, reviewNote: String?) -> Unit = { _, _, _ -> },
    onRecordSalesReturn: (saleId: String, productId: String, imei: String?, qty: Int, refundAmount: Double, resolution: String, replacementImei: String?, note: String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onAddRetailerWithTermsAndOpening: ((name: String, phone: String?, address: String?, salesmanId: String, creditLimit: Double, discountPercent: Double, paymentDueDays: Int, extraAssignments: List<RetailerAssignmentInput>, openingBalance: Double) -> Unit)? = null,
    onBulkImportRetailersExcel: (lines: List<BulkRetailerImportLine>, defaultOpeningDate: String?, onDone: () -> Unit) -> Unit = { _, _, onDone -> onDone() },
    onBulkReassignRetailers: (retailerIds: List<String>, targetSalesmanId: String, reason: String, reassignOpeningBalances: Boolean, onDone: () -> Unit) -> Unit = { _, _, _, _, onDone -> onDone() },
    onBulkUpdateContacts: (updates: List<Triple<String, String?, String?>>, onDone: () -> Unit) -> Unit = { _, onDone -> onDone() }
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current
    val scope = rememberCoroutineScope()

    val salesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }
    val userById = remember(users) { users.associateBy { it.id } }

    val listState = rememberLazyListState()
    // 0 = Directory & Ledger, 1 = Closing Balance Sheet, 2 = Grouped & Custom Reports, 3 = Approvals & Returns
    var activeTab by remember {
        mutableIntStateOf(
            when (initialSection) {
                RetailerNavSection.CLOSING_SHEET -> 1
                RetailerNavSection.DUE_REPORTS -> 2
                else -> 0
            }
        )
    }
    var addSectionExpanded by remember {
        mutableStateOf(
            initialSection != RetailerNavSection.QUICK_COLLECT &&
                initialSection != RetailerNavSection.DUE_LIST
        )
    }

    var search by remember { mutableStateOf("") }
    var dueOnly by remember { mutableStateOf(initialDueOnly || initialSection == RetailerNavSection.DUE_LIST) }
    var missingContactOnly by remember { mutableStateOf(false) }
    var filterSalesmanId by remember { mutableStateOf<String?>(null) }

    // Add Retailer form
    var newName by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newAddress by remember { mutableStateOf("") }
    var newCreditLimit by remember { mutableStateOf("") }
    var newDiscountPct by remember { mutableStateOf("") }
    var newDueDays by remember { mutableStateOf("30") }
    var newOpeningBalance by remember { mutableStateOf("") }
    var showExcelImportDialog by remember { mutableStateOf(false) }
    var showBulkSrDialog by remember { mutableStateOf(false) }
    var showBulkContactDialog by remember { mutableStateOf(false) }
    var newSalesmanId by remember(salesmen, user) {
        mutableStateOf(if (user.isAdmin) (salesmen.firstOrNull()?.id ?: user.id) else user.id)
    }

    var expandedId by remember { mutableStateOf<String?>(initialRetailerId) }

    LaunchedEffect(focusNonce, initialRetailerId, initialDueOnly, initialSection) {
        if (focusNonce > 0) {
            dueOnly = initialDueOnly || initialSection == RetailerNavSection.DUE_LIST
            when (initialSection) {
                RetailerNavSection.CLOSING_SHEET -> {
                    activeTab = 1
                    listState.scrollToItem(0)
                }
                RetailerNavSection.DUE_REPORTS -> {
                    activeTab = 2
                    listState.scrollToItem(0)
                }
                RetailerNavSection.ADD_RETAILER -> {
                    activeTab = 0
                    addSectionExpanded = true
                    listState.scrollToItem(0)
                }
                RetailerNavSection.QUICK_COLLECT -> {
                    activeTab = 0
                    addSectionExpanded = false
                    expandedId = initialRetailerId
                    listState.scrollToItem(0)
                }
                RetailerNavSection.DUE_LIST -> {
                    activeTab = 0
                    addSectionExpanded = false
                    expandedId = initialRetailerId
                    listState.scrollToItem(0)
                }
                RetailerNavSection.DEFAULT -> {
                    activeTab = 0
                    if (initialRetailerId != null) {
                        expandedId = initialRetailerId
                    }
                }
            }
        }
    }
    var editRetailer by remember { mutableStateOf<RetailerBalanceRow?>(null) }
    var deleteRetailer by remember { mutableStateOf<RetailerBalanceRow?>(null) }
    var assignTargetRetailer by remember { mutableStateOf<RetailerBalanceRow?>(null) }
    var termsTargetRetailer by remember { mutableStateOf<RetailerBalanceRow?>(null) }
    var returnTargetRetailer by remember { mutableStateOf<RetailerBalanceRow?>(null) }
    var editPayment by remember { mutableStateOf<RetailerLedgerEntry?>(null) }
    var deletePayment by remember { mutableStateOf<RetailerLedgerEntry?>(null) }
    var deleteSale by remember { mutableStateOf<RetailerLedgerEntry?>(null) }
    var statementTargetRetailer by remember { mutableStateOf<Pair<RetailerBalanceRow, List<RetailerLedgerEntry>>?>(null) }

    val pendingApprovalsCount = remember(approvals) { approvals.count { it.status == "pending" } }

    val filtered = remember(retailers, search, dueOnly, missingContactOnly, filterSalesmanId) {
        val q = search.trim().lowercase()
        retailers.filter { r ->
            val matchQ = q.isEmpty() || r.name.lowercase().contains(q) ||
                (r.phone?.lowercase()?.contains(q) == true) ||
                (r.address?.lowercase()?.contains(q) == true) ||
                r.assignedSalesmen.any { it.salesmanName.lowercase().contains(q) || it.brandScope.lowercase().contains(q) }
            val matchDue = !dueOnly || r.due > 0.01
            val matchMissingContact = !missingContactOnly || r.phone.isNullOrBlank()
            val matchSm = filterSalesmanId == null || r.salesmanId == filterSalesmanId ||
                r.assignedSalesmen.any { it.salesmanId == filterSalesmanId }
            matchQ && matchDue && matchMissingContact && matchSm
        }
    }

    val totalDue = remember(filtered) { filtered.sumOf { it.due } }

    val csvHeaders = listOf(str(StrKey.labelName), str(StrKey.phone), str(StrKey.address), str(StrKey.sales), str(StrKey.paid), str(StrKey.due))
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = PrintAndExport.buildCsvBytes(
                headers = csvHeaders,
                rows = filtered.map {
                    listOf(it.name, it.phone ?: "", it.address ?: "", it.salesTotal.toString(), it.paidTotal.toString(), it.due.toString())
                }
            )
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "retailer_mode_tabs") {
            val approvalsLabel = if (pendingApprovalsCount > 0) {
                "${str(StrKey.approvalsAndReturnsTab)} ($pendingApprovalsCount)"
            } else {
                str(StrKey.approvalsAndReturnsTab)
            }
            FirozaResponsiveTabBar(
                tabs = listOf(
                    FirozaTabItem(label = str(StrKey.directoryAndLedgerTab), testTag = "retailer_tab_directory"),
                    FirozaTabItem(label = str(StrKey.closingBalanceSheet), testTag = "retailer_tab_closing"),
                    FirozaTabItem(label = str(StrKey.dueReports), testTag = "retailer_tab_reports"),
                    FirozaTabItem(label = approvalsLabel, testTag = "retailer_tab_approvals_returns")
                ),
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                minSingleRowWidthPerTab = 148.dp,
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth()
            )
        }

        if (!user.canApproveRetailerTerms) {
            item(key = "sr_isolation_banner") {
                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    StatusPill(
                        text = str(StrKey.srIsolatedLedger),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        if (activeTab == 1) {
            item(key = "closing_balance_tab") {
                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    RetailerClosingBalanceSection(
                        user = user,
                        businessInfo = businessInfo,
                        retailers = retailers,
                        users = users,
                        onShowToast = onShowToast
                    )
                }
            }
        } else if (activeTab == 2) {
            item(key = "grouped_reports_tab") {
                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    RetailerGroupedAndCustomReportsSection(
                        user = user,
                        businessInfo = businessInfo,
                        retailers = retailers,
                        users = users,
                        brandDueSummaries = brandDueSummaries,
                        onShowToast = onShowToast
                    )
                }
            }
        } else if (activeTab == 3) {
            item(key = "approvals_returns_tab") {
                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    RetailerApprovalsAndReturnsSection(
                        user = user,
                        businessInfo = businessInfo,
                        retailers = retailers,
                        approvals = approvals,
                        returnHistory = salesReturnHistory,
                        busy = busy,
                        onReviewApproval = onReviewTermsChange,
                        onOpenReturnForRetailer = { returnTargetRetailer = it },
                        onRequestTermsForRetailer = { termsTargetRetailer = it }
                    )
                }
            }
        } else {
        item(key = "total_due_card") {
            Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                StatCard(
                    label = str(StrKey.totalDue),
                    value = Formatters.money(totalDue),
                    highlightColor = if (totalDue > 0.01) MaterialTheme.colorScheme.error else semantic.success
                )
            }
        }

        item(key = "add_retailer_card") {
            Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                if (user.isAdmin || user.permissions.retailerManage) {
                    FirozaSectionCard(
                        title = "${str(StrKey.add)} ${str(StrKey.retailers)}",
                        collapsible = true,
                        initialExpanded = true,
                        expandedOverride = addSectionExpanded,
                        onExpandedChange = { addSectionExpanded = it },
                        toggleTestTag = "retailer_add_section_toggle",
                        headerAction = {
                            OutlinedButton(
                                onClick = { showExcelImportDialog = true },
                                shape = FirozaButtonShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_import_excel_btn")
                            ) {
                                Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(str(StrKey.bulkExcelImport), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = newName,
                                onValueChange = { newName = it },
                                label = { Text(str(StrKey.labelName)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                modifier = Modifier.fillMaxWidth().testTag("retailer_name_input")
                            )
                            FirozaResponsivePair(
                                minTwoColumnWidth = 280.dp,
                                spacing = 8.dp,
                                first = { mod ->
                                    OutlinedTextField(
                                        value = newPhone,
                                        onValueChange = { newPhone = it },
                                        label = { Text(str(StrKey.phone)) },
                                        singleLine = true,
                                        shape = FirozaFieldShape,
                                        colors = firozaFieldColors(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = mod.testTag("retailer_phone_input")
                                    )
                                },
                                second = { mod ->
                                    OutlinedTextField(
                                        value = newAddress,
                                        onValueChange = { newAddress = it },
                                        label = { Text(str(StrKey.address)) },
                                        singleLine = true,
                                        shape = FirozaFieldShape,
                                        colors = firozaFieldColors(),
                                        modifier = mod.testTag("retailer_address_input")
                                    )
                                }
                            )
                            if (user.canApproveRetailerTerms) {
                                if (salesmen.isNotEmpty()) {
                                    val selectedSm = salesmen.find { it.id == newSalesmanId }
                                    FirozaEntityDropdown(
                                        label = str(StrKey.salesman),
                                        selectedText = selectedSm?.let {
                                            "${it.fullName}${it.phone?.let { p -> " ($p)" } ?: ""}"
                                        } ?: "",
                                        items = salesmen,
                                        itemLabel = { it.fullName },
                                        itemSubLabel = { it.phone },
                                        isSelected = { it.id == newSalesmanId },
                                        searchable = salesmen.size > 5,
                                        searchFilter = { s, q ->
                                            s.fullName.lowercase().contains(q) || (s.phone?.lowercase()?.contains(q) == true)
                                        },
                                        leadingIcon = Icons.Default.Person,
                                        onSelect = { newSalesmanId = it.id },
                                        modifier = Modifier.fillMaxWidth().testTag("retailer_add_salesman_dropdown")
                                    )
                                }
                                OutlinedTextField(
                                    value = newCreditLimit,
                                    onValueChange = { newCreditLimit = it },
                                    label = { Text(str(StrKey.creditLimit)) },
                                    supportingText = { Text(str(StrKey.creditLimitHint)) },
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.fillMaxWidth().testTag("retailer_credit_limit_input")
                                )
                                FirozaResponsivePair(
                                    minTwoColumnWidth = 260.dp,
                                    spacing = 8.dp,
                                    first = { mod ->
                                        OutlinedTextField(
                                            value = newDiscountPct,
                                            onValueChange = { newDiscountPct = it },
                                            label = { Text(str(StrKey.discountPercent)) },
                                            singleLine = true,
                                            shape = FirozaFieldShape,
                                            colors = firozaFieldColors(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = mod.testTag("retailer_discount_input")
                                        )
                                    },
                                    second = { mod ->
                                        OutlinedTextField(
                                            value = newDueDays,
                                            onValueChange = { newDueDays = it.filter(Char::isDigit) },
                                            label = { Text(str(StrKey.paymentDueDays)) },
                                            singleLine = true,
                                            shape = FirozaFieldShape,
                                            colors = firozaFieldColors(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = mod.testTag("retailer_due_days_input")
                                        )
                                    }
                                )
                            }
                            OutlinedTextField(
                                value = newOpeningBalance,
                                onValueChange = { newOpeningBalance = it },
                                label = { Text(str(StrKey.openingBalance)) },
                                singleLine = true,
                                shape = FirozaFieldShape,
                                colors = firozaFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth().testTag("retailer_opening_balance_input")
                            )
                            Button(
                                onClick = {
                                    val limitVal = newCreditLimit.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    val discVal = newDiscountPct.trim().toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                                    val dueDaysVal = newDueDays.trim().toIntOrNull()?.coerceIn(1, 365) ?: 30
                                    val openingVal = newOpeningBalance.trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                    if (onAddRetailerWithTermsAndOpening != null) {
                                        onAddRetailerWithTermsAndOpening(
                                            newName,
                                            newPhone.ifBlank { null },
                                            newAddress.ifBlank { null },
                                            newSalesmanId,
                                            limitVal,
                                            discVal,
                                            dueDaysVal,
                                            emptyList(),
                                            openingVal
                                        )
                                    } else if (onAddRetailerWithTerms != null) {
                                        onAddRetailerWithTerms(
                                            newName,
                                            newPhone.ifBlank { null },
                                            newAddress.ifBlank { null },
                                            newSalesmanId,
                                            limitVal,
                                            discVal,
                                            dueDaysVal,
                                            emptyList()
                                        )
                                    } else {
                                        onAddRetailer(newName, newPhone.ifBlank { null }, newAddress.ifBlank { null }, newSalesmanId, limitVal)
                                    }
                                    newName = ""
                                    newPhone = ""
                                    newAddress = ""
                                    newCreditLimit = ""
                                    newDiscountPct = ""
                                    newDueDays = "30"
                                    newOpeningBalance = ""
                                },
                                enabled = !busy && newName.isNotBlank(),
                                shape = FirozaButtonShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_retailer_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(str(StrKey.add))
                            }
                        }
                    }
                } else {
                    PermissionDisabledBanner(modifier = Modifier.testTag("retailer_manage_disabled_banner"))
                }
            }
        }

        if (retailers.any { it.due > 0.01 } && (user.isAdmin || user.permissions.collectPayment)) {
            item(key = "quick_collect_card") {
                val dueRetailers = remember(retailers) {
                    retailers.filter { it.due > 0.01 }.sortedByDescending { it.due }
                }
                var quickRetId by remember(dueRetailers) {
                    mutableStateOf(
                        initialRetailerId?.takeIf { id -> dueRetailers.any { it.id == id } }
                            ?: dueRetailers.firstOrNull()?.id
                            ?: ""
                    )
                }
                LaunchedEffect(focusNonce, initialRetailerId, dueRetailers) {
                    if (initialRetailerId != null && dueRetailers.any { it.id == initialRetailerId }) {
                        quickRetId = initialRetailerId
                    } else if (quickRetId.isBlank() || dueRetailers.none { it.id == quickRetId }) {
                        quickRetId = dueRetailers.firstOrNull()?.id ?: ""
                    }
                }
                val quickRet = dueRetailers.find { it.id == quickRetId } ?: dueRetailers.firstOrNull()
                var quickAmt by remember(quickRet?.id) { mutableStateOf("") }
                var quickNote by remember(quickRet?.id) { mutableStateOf("") }
                var quickSrId by remember(quickRet?.id) {
                    mutableStateOf(
                        quickRet?.assignedSalesmen?.firstOrNull { it.due > 0.005 }?.salesmanId
                            ?: quickRet?.salesmanId
                            ?: user.id
                    )
                }

                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    FirozaSectionCard(
                        title = str(StrKey.quickCollectTitle),
                        headerAction = quickRet?.let { qr ->
                            {
                                val selectedSrDue = qr.assignedSalesmen.find { it.salesmanId == quickSrId }?.due ?: qr.due
                                AssistChip(
                                    onClick = { quickAmt = Formatters.moneyInput(selectedSrDue) },
                                    label = { Text("${str(StrKey.fullDueChip)} (${Formatters.money(selectedSrDue)})") }
                                )
                            }
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FirozaEntityDropdown(
                                label = str(StrKey.customer),
                                selectedText = quickRet?.let {
                                    "${it.name} · ${str(StrKey.due)}: ${Formatters.money(it.due)}"
                                } ?: "",
                                items = dueRetailers,
                                itemLabel = { it.name },
                                itemSubLabel = { r ->
                                    listOfNotNull(
                                        r.phone,
                                        userById[r.salesmanId]?.fullName,
                                        "${str(StrKey.due)}: ${Formatters.money(r.due)}"
                                    ).joinToString(" · ")
                                },
                                isSelected = { it.id == quickRet?.id },
                                searchable = true,
                                searchFilter = { r, q ->
                                    r.name.lowercase().contains(q) || (r.phone?.lowercase()?.contains(q) == true)
                                },
                                leadingIcon = Icons.Default.Storefront,
                                onSelect = { quickRetId = it.id },
                                modifier = Modifier.fillMaxWidth().testTag("retailer_quick_collect_dropdown")
                            )
                            if (user.canApproveRetailerTerms && quickRet != null && quickRet.assignedSalesmen.isNotEmpty()) {
                                val srOptions = quickRet.assignedSalesmen
                                val chosenSr = srOptions.find { it.salesmanId == quickSrId } ?: srOptions.first()
                                FirozaEntityDropdown(
                                    label = str(StrKey.selectSrAccount),
                                    selectedText = "${chosenSr.salesmanName}${chosenSr.brandScope.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""} · ${Formatters.money(chosenSr.due)}",
                                    items = srOptions,
                                    itemLabel = { "${it.salesmanName}${it.brandScope.takeIf { b -> b.isNotBlank() }?.let { b -> " ($b)" } ?: ""}" },
                                    itemSubLabel = { "${str(StrKey.due)}: ${Formatters.money(it.due)}" },
                                    isSelected = { it.salesmanId == quickSrId },
                                    leadingIcon = Icons.Default.Person,
                                    onSelect = { quickSrId = it.salesmanId },
                                    modifier = Modifier.fillMaxWidth().testTag("retailer_quick_collect_sr_dropdown")
                                )
                            }
                            FirozaResponsivePair(
                                minTwoColumnWidth = 280.dp,
                                spacing = 8.dp,
                                first = { mod ->
                                    OutlinedTextField(
                                        value = quickAmt,
                                        onValueChange = { quickAmt = it },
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
                                        value = quickNote,
                                        onValueChange = { quickNote = it },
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
                                    val target = quickRet ?: return@Button
                                    val amt = quickAmt.toDoubleOrNull() ?: 0.0
                                    if (amt <= 0) {
                                        onShowToast("Positive amount required")
                                        return@Button
                                    }
                                    val srToCredit = if (user.canApproveRetailerTerms) quickSrId else null
                                    if (onCollectPaymentForSr != null) {
                                        onCollectPaymentForSr(target.id, amt, quickNote.ifBlank { null }, srToCredit) {
                                            quickAmt = ""
                                            quickNote = ""
                                        }
                                    } else {
                                        onCollectPayment(target.id, amt, quickNote.ifBlank { null }) {
                                            quickAmt = ""
                                            quickNote = ""
                                        }
                                    }
                                },
                                enabled = !busy && quickRet != null && quickAmt.isNotBlank(),
                                shape = FirozaButtonShape,
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(str(StrKey.collectPayment))
                            }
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
                        placeholder = { Text(str(StrKey.searchNamePhone)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.weight(1f).testTag("retailer_search_input")
                    )
                    OutlinedButton(
                        onClick = { exportCsvLauncher.launch("firoza_retailers.csv") },
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.height(56.dp).testTag("retailer_export_csv_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = str(StrKey.export))
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = dueOnly,
                            onClick = { dueOnly = !dueOnly },
                            label = { Text(str(StrKey.dueOnly), maxLines = 1) }
                        )
                        FilterChip(
                            selected = missingContactOnly,
                            onClick = { missingContactOnly = !missingContactOnly },
                            label = { Text(if (lang == AppLang.BN) "ফোন নেই" else "No Contact", maxLines = 1) },
                            modifier = Modifier.testTag("retailer_missing_contact_chip")
                        )
                        if (user.isAdmin && salesmen.isNotEmpty()) {
                            FilterChip(
                                selected = false,
                                onClick = { showBulkSrDialog = true },
                                label = { Text(if (lang == AppLang.BN) "বাল্ক SR অ্যাসাইন" else "Bulk SR Assign", maxLines = 1) },
                                modifier = Modifier.testTag("retailer_bulk_sr_chip")
                            )
                        }
                        if (user.isAdmin) {
                            FilterChip(
                                selected = false,
                                onClick = { showBulkContactDialog = true },
                                label = { Text(if (lang == AppLang.BN) "বাল্ক কন্টাক্ট আপডেট" else "Bulk Contacts", maxLines = 1) },
                                modifier = Modifier.testTag("retailer_bulk_contact_chip")
                            )
                        }
                    }
                    if (user.canApproveRetailerTerms && salesmen.isNotEmpty()) {
                        val allSmLabel = str(StrKey.allSalesmen)
                        val filterItems = remember(salesmen) { listOf<UserEntity?>(null) + salesmen }
                        val selectedSmText = filterSalesmanId?.let { userById[it]?.fullName } ?: allSmLabel
                        FirozaEntityDropdown(
                            label = str(StrKey.salesman),
                            selectedText = selectedSmText,
                            items = filterItems,
                            itemLabel = { it?.fullName ?: allSmLabel },
                            itemSubLabel = { it?.phone },
                            isSelected = { it?.id == filterSalesmanId },
                            onSelect = { filterSalesmanId = it?.id },
                            modifier = Modifier.fillMaxWidth().testTag("retailer_filter_salesman_dropdown")
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty") {
                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    EmptyStateBanner(message = str(StrKey.noData))
                }
            }
        } else {
            items(filtered, key = { it.id }) { r ->
                val isExpanded = expandedId == r.id
                var payAmountText by remember(r.id) { mutableStateOf("") }
                var payNoteText by remember(r.id) { mutableStateOf("") }
                var paySrId by remember(r.id, r.assignedSalesmen) {
                    mutableStateOf(
                        r.assignedSalesmen.firstOrNull { it.due > 0.005 }?.salesmanId
                            ?: r.salesmanId
                    )
                }
                var ledgerSrFilter by remember(r.id) { mutableStateOf<String?>(null) }
                var fromDate by remember(r.id) { mutableStateOf("") }
                var toDate by remember(r.id) { mutableStateOf("") }
                var page by remember(r.id) { mutableIntStateOf(0) }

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
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(r.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            if (r.blocked) {
                                                StatusPill(
                                                    text = str(StrKey.blocked),
                                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                                    contentColor = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                        val sub = listOfNotNull(
                                            r.phone,
                                            r.address,
                                            userById[r.salesmanId]?.fullName
                                        ).joinToString(" • ")
                                        if (sub.isNotBlank()) {
                                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        if (r.advanceCredit > 0.005 && r.due <= 0.005) {
                                            Text(
                                                Formatters.money(r.advanceCredit),
                                                fontWeight = FontWeight.Bold,
                                                color = semantic.success
                                            )
                                            Text(
                                                if (lang == com.example.i18n.AppLang.BN) "অগ্রিম (Cr)" else "Advance (Cr)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.success
                                            )
                                        } else {
                                            Text(
                                                Formatters.money(r.due),
                                                fontWeight = FontWeight.Bold,
                                                color = if (r.due > 0.01) MaterialTheme.colorScheme.error else semantic.success
                                            )
                                            Text(str(StrKey.due), style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                    IconButton(
                                        onClick = { expandedId = if (isExpanded) null else r.id },
                                        modifier = Modifier.testTag("retailer_expand_${r.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = str(StrKey.ledger)
                                        )
                                    }
                                }

                                Text(
                                    buildString {
                                        append("${str(StrKey.total)}: ${Formatters.money(r.salesTotal)} | ${str(StrKey.paid)}: ${Formatters.money(r.paidTotal)}")
                                        if (r.returnsTotal > 0.005) {
                                            append(" | ${str(StrKey.returned)}: ${Formatters.money(r.returnsTotal)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (r.creditLimit > 0.0) {
                                    val overLimit = r.due > r.creditLimit
                                    val nearLimit = !overLimit && r.due >= r.creditLimit * 0.85
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StatusPill(
                                            text = "${str(StrKey.creditLimit)}: ${Formatters.money(r.due)} / ${Formatters.money(r.creditLimit)}",
                                            containerColor = when {
                                                overLimit -> MaterialTheme.colorScheme.errorContainer
                                                nearLimit -> semantic.warningContainer
                                                else -> MaterialTheme.colorScheme.secondaryContainer
                                            },
                                            contentColor = when {
                                                overLimit -> MaterialTheme.colorScheme.error
                                                nearLimit -> semantic.warning
                                                else -> MaterialTheme.colorScheme.secondary
                                            }
                                        )
                                        if (overLimit) {
                                            Text(
                                                text = str(StrKey.creditLimitExceeded),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }

                                if (r.defaultDiscountPercent > 0.0 || r.paymentDueDays != 30) {
                                    Text(
                                        text = "${str(StrKey.discountPercent)}: ${Formatters.percent(r.defaultDiscountPercent)}% · ${str(StrKey.paymentDueDays)}: ${r.paymentDueDays} ${str(StrKey.days)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (r.assignedSalesmen.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        r.assignedSalesmen.forEach { br ->
                                            val brandPart = br.brandScope.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
                                            StatusPill(
                                                text = "${br.salesmanName}$brandPart: ${Formatters.money(br.due)}",
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                contentColor = if (br.due > 0.01) MaterialTheme.colorScheme.error else semantic.success
                                            )
                                        }
                                    }
                                }
                                if (r.pendingApprovalsCount > 0) {
                                    StatusPill(
                                        text = "${str(StrKey.pendingApprovals)}: ${r.pendingApprovalsCount}",
                                        containerColor = semantic.warningContainer,
                                        contentColor = semantic.warning
                                    )
                                }

                                if (user.isAdmin || (user.permissions.retailerManage && r.salesmanId == user.id)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        RecordActionsInline(
                                            canEdit = true,
                                            canDelete = true,
                                            onEditClick = { editRetailer = r },
                                            onDeleteClick = { deleteRetailer = r },
                                            tagPrefix = "retailer_${r.id}"
                                        )
                                    }
                                }

                                if (isExpanded) {
                                    HorizontalDivider()

                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (!r.blocked && (user.isAdmin || user.permissions.sales)) {
                                            OutlinedButton(
                                                onClick = { onStartSale(r.id) },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_new_sale_btn_${r.id}")
                                            ) {
                                                Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.newSale), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (user.canApproveRetailerTerms || user.permissions.returns) {
                                            OutlinedButton(
                                                onClick = { returnTargetRetailer = r },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_return_btn_${r.id}")
                                            ) {
                                                Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.returnFromRetailer), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (user.canApproveRetailerTerms) {
                                            OutlinedButton(
                                                onClick = { assignTargetRetailer = r },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_assign_sr_btn_${r.id}")
                                            ) {
                                                Icon(Icons.Default.AssignmentInd, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.assignSalesmen), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (user.canApproveRetailerTerms || user.permissions.retailerManage) {
                                            OutlinedButton(
                                                onClick = { termsTargetRetailer = r },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_terms_req_btn_${r.id}")
                                            ) {
                                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.requestTermsChange), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (!r.phone.isNullOrBlank()) {
                                            OutlinedButton(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${r.phone}")))
                                                    }
                                                },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Call, contentDescription = str(StrKey.phone), modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(r.phone, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        if (r.due > 0.01) {
                                            OutlinedButton(
                                                onClick = {
                                                    PrintAndExport.shareOverdueReminder(
                                                        context = context,
                                                        lang = lang,
                                                        business = businessInfo,
                                                        retailerName = r.name,
                                                        phone = r.phone,
                                                        totalDue = r.due,
                                                        overdueAmount = r.due,
                                                        ageDays = 0
                                                    )
                                                },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_share_reminder_${r.id}")
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = str(StrKey.shareDueReminder), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }

                                    // Collect payment form (allowed even if retailer is blocked!)
                                    if (user.isAdmin || user.permissions.collectPayment) {
                                        val selectedPayDue = if (user.canApproveRetailerTerms && r.assignedSalesmen.isNotEmpty()) {
                                            r.assignedSalesmen.find { it.salesmanId == paySrId }?.due ?: r.due
                                        } else r.due
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(str(StrKey.collectPayment), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                                            if (selectedPayDue > 0.005) {
                                                AssistChip(
                                                    onClick = {
                                                        payAmountText = if (selectedPayDue % 1.0 == 0.0) selectedPayDue.toLong().toString()
                                                        else String.format(java.util.Locale.US, "%.2f", selectedPayDue)
                                                    },
                                                    label = { Text("${str(StrKey.fullDueChip)} (${Formatters.money(selectedPayDue)})") }
                                                )
                                            }
                                        }
                                        if (user.canApproveRetailerTerms && r.assignedSalesmen.size > 1) {
                                            val chosenPaySr = r.assignedSalesmen.find { it.salesmanId == paySrId } ?: r.assignedSalesmen.first()
                                            FirozaEntityDropdown(
                                                label = str(StrKey.selectSrAccount),
                                                selectedText = "${chosenPaySr.salesmanName}${chosenPaySr.brandScope.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""} · ${Formatters.money(chosenPaySr.due)}",
                                                items = r.assignedSalesmen,
                                                itemLabel = { "${it.salesmanName}${it.brandScope.takeIf { b -> b.isNotBlank() }?.let { b -> " ($b)" } ?: ""}" },
                                                itemSubLabel = { "${str(StrKey.due)}: ${Formatters.money(it.due)}" },
                                                isSelected = { it.salesmanId == paySrId },
                                                leadingIcon = Icons.Default.Person,
                                                onSelect = { paySrId = it.salesmanId },
                                                modifier = Modifier.fillMaxWidth().testTag("retailer_pay_sr_dropdown_${r.id}")
                                            )
                                        }
                                        FirozaResponsivePair(
                                            minTwoColumnWidth = 280.dp,
                                            spacing = 8.dp,
                                            first = { mod ->
                                                OutlinedTextField(
                                                    value = payAmountText,
                                                    onValueChange = { payAmountText = it },
                                                    label = { Text(str(StrKey.amount)) },
                                                    singleLine = true,
                                                    shape = FirozaFieldShape,
                                                    colors = firozaFieldColors(),
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    modifier = mod.testTag("retailer_pay_amount_${r.id}")
                                                )
                                            },
                                            second = { mod ->
                                                OutlinedTextField(
                                                    value = payNoteText,
                                                    onValueChange = { payNoteText = it },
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
                                                val amt = payAmountText.toDoubleOrNull() ?: 0.0
                                                if (amt <= 0) {
                                                    onShowToast("Positive amount required")
                                                    return@Button
                                                }
                                                val srToCredit = if (user.canApproveRetailerTerms) paySrId else null
                                                if (onCollectPaymentForSr != null) {
                                                    onCollectPaymentForSr(r.id, amt, payNoteText.ifBlank { null }, srToCredit) {
                                                        payAmountText = ""
                                                        payNoteText = ""
                                                    }
                                                } else {
                                                    onCollectPayment(r.id, amt, payNoteText.ifBlank { null }) {
                                                        payAmountText = ""
                                                        payNoteText = ""
                                                    }
                                                }
                                            },
                                            enabled = !busy && payAmountText.isNotBlank() && selectedPayDue > 0.005,
                                            shape = FirozaButtonShape,
                                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("retailer_collect_btn_${r.id}")
                                        ) {
                                            Text(str(StrKey.collectPayment))
                                        }
                                    } else {
                                        PermissionDisabledBanner(modifier = Modifier.testTag("collect_payment_disabled_banner"))
                                    }

                                    if (user.canApproveRetailerTerms && r.assignedSalesmen.size > 1) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            FilterChip(
                                                selected = ledgerSrFilter == null,
                                                onClick = { ledgerSrFilter = null; page = 0 },
                                                label = { Text(str(StrKey.allSrsView)) }
                                            )
                                            r.assignedSalesmen.forEach { br ->
                                                FilterChip(
                                                    selected = ledgerSrFilter == br.salesmanId,
                                                    onClick = { ledgerSrFilter = br.salesmanId; page = 0 },
                                                    label = { Text(br.salesmanName) }
                                                )
                                            }
                                        }
                                    }

                                    val ledger by remember(r.id, fromDate, toDate, ledgerSrFilter) {
                                        observeLedgerFiltered?.invoke(r.id, fromDate, toDate, ledgerSrFilter)
                                            ?: observeLedger(r.id, fromDate, toDate)
                                    }.collectAsState(initial = emptyList())

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(str(StrKey.ledger), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    PrintAndExport.shareRetailerLedgerPdf(
                                                        context, lang, businessInfo, r.name, r.phone,
                                                        r.salesTotal, r.paidTotal, r.due, ledger
                                                    )
                                                },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_share_ledger_${r.id}")
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = str(StrKey.sharePdf), modifier = Modifier.size(16.dp))
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    PrintAndExport.printRetailerLedger(
                                                        context, lang, businessInfo, r.name, r.phone,
                                                        r.salesTotal, r.paidTotal, r.due, ledger
                                                    )
                                                },
                                                shape = FirozaButtonShape,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                                modifier = Modifier.heightIn(min = 48.dp).testTag("retailer_print_ledger_${r.id}")
                                            ) {
                                                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text(str(StrKey.print), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = { statementTargetRetailer = r to ledger },
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("retailer_full_statement_${r.id}")
                                    ) {
                                        Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            if (LocalAppLang.current == com.example.i18n.AppLang.BN) {
                                                "পূর্ণ হিসাব ও লেনদেন ইতিহাস (ইনভয়েস, বিল ও জমা)"
                                            } else {
                                                "Full Account Statement (Invoices, Bills & Cash)"
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    FirozaResponsivePair(
                                        minTwoColumnWidth = 300.dp,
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

                                    if (ledger.isEmpty()) {
                                        Text(str(StrKey.noData), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    } else {
                                        val pageSize = 10
                                        val pageItems = ledger.drop(page * pageSize).take(pageSize)
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            pageItems.forEach { e ->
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
                                                                    text = when {
                                                                        e.isOpeningBalance && e.entryType == "sale" ->
                                                                            if (LocalAppLang.current == com.example.i18n.AppLang.BN) "প্রারম্ভিক বকেয়া জের (Dr)" else "Opening Balance Checkpoint (Dr)"
                                                                        e.isOpeningBalance ->
                                                                            if (LocalAppLang.current == com.example.i18n.AppLang.BN) "প্রারম্ভিক অগ্রিম জের (Cr)" else "Opening Balance Checkpoint (Cr)"
                                                                        e.entryType == "sale" -> str(StrKey.sales)
                                                                        e.entryType == "return" -> str(StrKey.customerReturn)
                                                                        else -> str(StrKey.collectPayment)
                                                                    },
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    style = MaterialTheme.typography.bodyMedium,
                                                                    color = when {
                                                                        e.isOpeningBalance -> MaterialTheme.colorScheme.primary
                                                                        e.entryType == "return" -> semantic.warning
                                                                        else -> MaterialTheme.colorScheme.onSurface
                                                                    }
                                                                )
                                                                Text(
                                                                    listOfNotNull(
                                                                        Formatters.formatDateTime(e.createdAt),
                                                                        e.salesmanName
                                                                    ).joinToString(" · "),
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            Text(
                                                                text = if (e.entryType == "sale") Formatters.money(e.total)
                                                                else if (e.entryType == "return") "-${Formatters.money(e.amount)}"
                                                                else Formatters.money(e.amount),
                                                                fontWeight = FontWeight.Bold,
                                                                color = when (e.entryType) {
                                                                    "return" -> semantic.warning
                                                                    "payment" -> semantic.success
                                                                    else -> MaterialTheme.colorScheme.onSurface
                                                                }
                                                            )
                                                        }
                                                        if (e.entryType == "sale") {
                                                            Text(
                                                                "${str(StrKey.paid)}: ${Formatters.money(e.paid)}",
                                                                style = MaterialTheme.typography.bodySmall
                                                            )
                                                        } else if (!e.note.isNullOrBlank()) {
                                                            Text(e.note, style = MaterialTheme.typography.bodySmall)
                                                        }
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            if (e.entryType != "return") {
                                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                                    OutlinedButton(
                                                                        onClick = {
                                                                            scope.launch {
                                                                                val entrySrName = e.salesmanName
                                                                                    ?: userById[e.salesmanId]?.fullName
                                                                                    ?: userById[r.salesmanId]?.fullName
                                                                                    ?: ""
                                                                                if (e.entryType == "sale") {
                                                                                    val items = onLoadSaleItems(e.id)
                                                                                    PrintAndExport.printSaleInvoice(
                                                                                        context, lang, businessInfo, e.id, e.createdAt,
                                                                                        r.name, r.phone, entrySrName,
                                                                                        items, e.total ?: 0.0, e.paid ?: 0.0
                                                                                    )
                                                                                } else {
                                                                                    PrintAndExport.printMoneyReceipt(
                                                                                        context, lang, businessInfo, e.id, e.createdAt,
                                                                                        r.name, entrySrName.ifBlank { user.fullName },
                                                                                        e.amount ?: 0.0, e.note
                                                                                    )
                                                                                }
                                                                            }
                                                                        },
                                                                        shape = FirozaButtonShape
                                                                    ) {
                                                                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                                                        Spacer(Modifier.width(4.dp))
                                                                        Text(str(StrKey.receipt))
                                                                    }
                                                                    OutlinedButton(
                                                                        onClick = {
                                                                            scope.launch {
                                                                                val entrySrName = e.salesmanName
                                                                                    ?: userById[e.salesmanId]?.fullName
                                                                                    ?: userById[r.salesmanId]?.fullName
                                                                                    ?: ""
                                                                                if (e.entryType == "sale") {
                                                                                    val items = onLoadSaleItems(e.id)
                                                                                    PrintAndExport.shareSaleInvoicePdf(
                                                                                        context, lang, businessInfo, e.id, e.createdAt,
                                                                                        r.name, r.phone, entrySrName,
                                                                                        items, e.total ?: 0.0, 0.0, 0.0, e.total ?: 0.0, e.paid ?: 0.0
                                                                                    )
                                                                                } else {
                                                                                    PrintAndExport.shareMoneyReceiptPdf(
                                                                                        context, lang, businessInfo, e.id, e.createdAt,
                                                                                        r.name, entrySrName.ifBlank { user.fullName },
                                                                                        e.amount ?: 0.0, e.note
                                                                                    )
                                                                                }
                                                                            }
                                                                        },
                                                                        shape = FirozaButtonShape
                                                                    ) {
                                                                        Icon(Icons.Default.Share, contentDescription = str(StrKey.sharePdf), modifier = Modifier.size(16.dp))
                                                                    }
                                                                }
                                                            } else {
                                                                Spacer(Modifier.width(1.dp))
                                                            }
                                                            if (user.isAdmin && e.entryType != "return") {
                                                                RecordActionsInline(
                                                                    canEdit = e.entryType == "payment",
                                                                    canDelete = true,
                                                                    onEditClick = { editPayment = e },
                                                                    onDeleteClick = {
                                                                        if (e.entryType == "payment") deletePayment = e
                                                                        else deleteSale = e
                                                                    },
                                                                    tagPrefix = "ret_entry_${e.id}"
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            if (ledger.size > pageSize) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    OutlinedButton(
                                                        onClick = { if (page > 0) page-- },
                                                        enabled = page > 0,
                                                        shape = FirozaButtonShape
                                                    ) { Text(str(StrKey.previousPage)) }
                                                    OutlinedButton(
                                                        onClick = { if ((page + 1) * pageSize < ledger.size) page++ },
                                                        enabled = (page + 1) * pageSize < ledger.size,
                                                        shape = FirozaButtonShape
                                                    ) { Text(str(StrKey.nextPage)) }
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

    assignTargetRetailer?.let { r ->
        RetailerAssignmentsDialog(
            retailer = r,
            salesmen = salesmen,
            existingAssignments = assignments,
            onDismiss = { assignTargetRetailer = null },
            onSave = { primarySr, list, reason ->
                onSaveAssignments(r.id, primarySr, list, reason)
                assignTargetRetailer = null
            }
        )
    }

    termsTargetRetailer?.let { r ->
        RetailerTermsRequestDialog(
            retailer = r,
            onDismiss = { termsTargetRetailer = null },
            onSubmit = { lim, disc, days, reason ->
                onSubmitTermsChange(r.id, lim, disc, days, reason)
                termsTargetRetailer = null
            }
        )
    }

    returnTargetRetailer?.let { r ->
        RetailerProductReturnDialog(
            retailer = r,
            user = user,
            saleHistoryRows = saleHistoryRows,
            existingReturns = salesReturns,
            allImeis = allImeis,
            onLoadSaleItems = onLoadSaleItems,
            onDismiss = { returnTargetRetailer = null },
            onSubmit = { saleId, pid, imei, qty, refundAmt, res, replImei, note ->
                onRecordSalesReturn(saleId, pid, imei, qty, refundAmt, res, replImei, note)
                returnTargetRetailer = null
            }
        )
    }

    editRetailer?.let { r ->
        RecordActionDialog(
            isDelete = false,
            editKind = RecordEditKind.RETAILER,
            initialTitle = r.name,
            initialField1 = r.name,
            initialField2 = r.phone ?: "",
            initialField3 = r.address ?: "",
            initialExtra1 = if (r.creditLimit > 0.0) Formatters.moneyInput(r.creditLimit) else "",
            initialExtra2 = if (r.defaultDiscountPercent > 0.0) Formatters.percent(r.defaultDiscountPercent) else "",
            initialExtra3 = r.paymentDueDays.toString(),
            initialSalesmanId = r.salesmanId,
            salesmen = if (user.canApproveRetailerTerms) salesmen else emptyList(),
            canEditTerms = user.canApproveRetailerTerms,
            onDismiss = { editRetailer = null },
            onConfirmEdit = { values, reason ->
                onManageRecord("retailers", r.id, "update", values, reason)
                editRetailer = null
            },
            onConfirmDelete = {}
        )
    }

    deleteRetailer?.let { r ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = r.name,
            onDismiss = { deleteRetailer = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onManageRecord("retailers", r.id, "delete", null, reason)
                deleteRetailer = null
            }
        )
    }

    editPayment?.let { p ->
        RecordActionDialog(
            isDelete = false,
            editKind = RecordEditKind.AMOUNT_NOTE,
            initialTitle = Formatters.money(p.amount),
            initialField1 = p.amount?.toString() ?: "",
            initialField2 = p.note ?: "",
            onDismiss = { editPayment = null },
            onConfirmEdit = { values, reason ->
                onManageRecord("retailer_payments", p.id, "update", values, reason)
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
                onManageRecord("retailer_payments", p.id, "delete", null, reason)
                deletePayment = null
            }
        )
    }

    deleteSale?.let { s ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = "${str(StrKey.saleInvoice)} (${Formatters.money(s.total)})",
            onDismiss = { deleteSale = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onManageRecord("sales", s.id, "delete", null, reason)
                deleteSale = null
            }
        )
    }

    if (showExcelImportDialog) {
        com.example.ui.components.RetailerExcelImportDialog(
            existingRetailers = retailers,
            users = users,
            currentUserId = user.id,
            canSelectAnySalesman = user.canApproveRetailerTerms,
            busy = busy,
            onDismiss = { showExcelImportDialog = false },
            onConfirmImport = { lines, defDate ->
                onBulkImportRetailersExcel(lines, defDate) {
                    showExcelImportDialog = false
                }
            },
            onShowToast = onShowToast
        )
    }

    if (showBulkSrDialog) {
        com.example.ui.components.BulkSrReassignDialog(
            retailers = retailers,
            salesmen = salesmen,
            busy = busy,
            onDismiss = { showBulkSrDialog = false },
            onConfirmAssign = { ids, targetSmId, reason, reassignOpening ->
                onBulkReassignRetailers(ids, targetSmId, reason, reassignOpening) {
                    showBulkSrDialog = false
                }
            }
        )
    }

    if (showBulkContactDialog) {
        com.example.ui.components.BulkContactUpdateDialog(
            retailers = retailers,
            busy = busy,
            onDismiss = { showBulkContactDialog = false },
            onConfirmUpdate = { updates ->
                onBulkUpdateContacts(updates) {
                    showBulkContactDialog = false
                }
            }
        )
    }

    statementTargetRetailer?.let { (retRow, liveEntries) ->
        com.example.ui.components.ConnectedCustomerStatementDialog(
            customerId = retRow.id,
            customerName = retRow.name,
            fallbackLiveDue = retRow.due,
            liveLedgerEntries = liveEntries,
            bn = LocalAppLang.current == com.example.i18n.AppLang.BN,
            onDismiss = { statementTargetRetailer = null }
        )
    }
}
