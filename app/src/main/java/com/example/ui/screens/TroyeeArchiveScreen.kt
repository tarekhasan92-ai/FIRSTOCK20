package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhoneDisabled
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.SupabaseArchiveClient
import com.example.domain.ArchiveReceivableFilter
import com.example.domain.ArchiveTab
import com.example.domain.ArchiveVoucherType
import com.example.domain.BulkVoucherImportLine
import com.example.domain.FinancialStatementType
import com.example.domain.TroyeeAccountGroupSummaryRow
import com.example.domain.TroyeeAnalyticsBundle
import com.example.domain.TroyeeCashBookRow
import com.example.domain.TroyeeCompanyInfo
import com.example.domain.TroyeeCustomerRow
import com.example.domain.TroyeeFinancialReportLine
import com.example.domain.TroyeeInvoiceItemRow
import com.example.domain.TroyeeLedgerRow
import com.example.domain.TroyeeProductSummaryRow
import com.example.domain.TroyeePurchaseInvoiceRow
import com.example.domain.TroyeeReceivableRow
import com.example.domain.TroyeeReconciliationRow
import com.example.domain.TroyeeSalesInvoiceRow
import com.example.domain.TroyeeSupplierRow
import com.example.domain.TroyeeTrialBalanceRow
import com.example.domain.TroyeeVoucherLineRow
import com.example.domain.TroyeeVoucherRow
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.ArchiveDateRangeFilterBar
import com.example.ui.components.ArchiveInvoiceDetailDialog
import com.example.ui.components.ArchiveSummaryMetric
import com.example.ui.components.ArchiveSummaryTotalsCard
import com.example.ui.components.ArchiveVoucherDetailDialog
import com.example.ui.components.CustomerHistoryDrilldownDialog
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FinancialStatementSelectorRow
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FormattedFinancialStatementCard
import com.example.ui.components.OverviewReconciliationCheckCard
import com.example.ui.components.ProductMovementDrilldownDialog
import com.example.ui.components.ReconciliationMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SupplierHistoryDrilldownDialog
import com.example.ui.components.TroyeeAnalyticsView
import com.example.ui.components.TroyeeDataQualityView
import com.example.ui.components.TroyeeTreasuryCard
import com.example.ui.components.VoucherExcelImportDialog
import com.example.ui.components.firozaFieldColors
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import com.example.util.PrintAndExport
import com.example.util.TroyeeExportHelper
import com.example.util.TroyeeTabExport
import com.example.data.local.LiveAccountingStore
import com.example.data.local.TroyeeArchiveCache
import com.example.data.remote.SupabaseLiveAccountingClient
import com.example.domain.LiveVoucherRecord
import com.example.ui.components.LiveAccountingTabView
import com.example.ui.components.LiveVoucherDialog
import com.example.ui.components.TradeAdjustmentDialog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun TroyeeArchiveScreen(
    archiveClient: SupabaseArchiveClient = remember { SupabaseArchiveClient() },
    busy: Boolean = false,
    onBulkImportVouchersExcel: ((lines: List<BulkVoucherImportLine>, onDone: () -> Unit) -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    onShowToast: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val semantic = LocalSemanticColors.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(ArchiveTab.OVERVIEW) }
    var searchQuery by remember { mutableStateOf("") }
    var ledgerModeGroupSummary by remember { mutableStateOf(false) }

    // Filters
    var showDateFilters by remember { mutableStateOf(false) }
    var fromDate by remember { mutableStateOf("") }
    var toDate by remember { mutableStateOf("") }
    var voucherTypeFilter by remember { mutableStateOf(ArchiveVoucherType.ALL) }
    var receivableFilter by remember { mutableStateOf(ArchiveReceivableFilter.ALL) }
    var missingContactOnly by remember { mutableStateOf(false) }
    var selectedStatement by remember { mutableStateOf(FinancialStatementType.BALANCE_SHEET) }
    var showVoucherImportDialog by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var totalCount by remember { mutableIntStateOf(0) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    val archiveCache = remember(context) { TroyeeArchiveCache(context) }
    var offlineCacheTimestamp by remember { mutableStateOf<Long?>(null) }

    val liveStore = remember(context) { LiveAccountingStore(context) }
    val liveSyncClient = remember { SupabaseLiveAccountingClient() }
    var liveSnapshot by remember { mutableStateOf(liveStore.loadSnapshot()) }
    var liveSyncing by remember { mutableStateOf(false) }
    var showLiveVoucherDialog by remember { mutableStateOf(false) }
    var editingLiveVoucher by remember { mutableStateOf<LiveVoucherRecord?>(null) }
    var showTradeAdjustmentDialog by remember { mutableStateOf(false) }

    // Per-tab cached state
    var companyInfo by remember { mutableStateOf<TroyeeCompanyInfo?>(null) }
    var reconRows by remember { mutableStateOf<List<TroyeeReconciliationRow>>(emptyList()) }
    var financialRows by remember { mutableStateOf<List<TroyeeFinancialReportLine>>(emptyList()) }
    var analyticsBundle by remember { mutableStateOf<TroyeeAnalyticsBundle?>(null) }
    var validationCounts by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var salesInvoices by remember { mutableStateOf<List<TroyeeSalesInvoiceRow>>(emptyList()) }
    var purchaseInvoices by remember { mutableStateOf<List<TroyeePurchaseInvoiceRow>>(emptyList()) }
    var vouchers by remember { mutableStateOf<List<TroyeeVoucherRow>>(emptyList()) }
    var receivables by remember { mutableStateOf<List<TroyeeReceivableRow>>(emptyList()) }
    var cashBook by remember { mutableStateOf<List<TroyeeCashBookRow>>(emptyList()) }
    var stockSummary by remember { mutableStateOf<List<TroyeeProductSummaryRow>>(emptyList()) }
    var customers by remember { mutableStateOf<List<TroyeeCustomerRow>>(emptyList()) }
    var suppliers by remember { mutableStateOf<List<TroyeeSupplierRow>>(emptyList()) }
    var trialBalance by remember { mutableStateOf<List<TroyeeTrialBalanceRow>>(emptyList()) }
    var ledgers by remember { mutableStateOf<List<TroyeeLedgerRow>>(emptyList()) }
    var groupSummaries by remember { mutableStateOf<List<TroyeeAccountGroupSummaryRow>>(emptyList()) }

    // Invoice & Voucher drill-down dialogs
    var invoiceDialogTitle by remember { mutableStateOf<String?>(null) }
    var invoiceDialogSub by remember { mutableStateOf("") }
    var invoiceDialogVoucherId by remember { mutableStateOf<String?>(null) }
    var invoiceDialogLoading by remember { mutableStateOf(false) }
    var invoiceDialogError by remember { mutableStateOf<String?>(null) }
    var invoiceDialogItems by remember { mutableStateOf<List<TroyeeInvoiceItemRow>>(emptyList()) }

    var voucherDialogTitle by remember { mutableStateOf<String?>(null) }
    var voucherDialogSub by remember { mutableStateOf("") }
    var voucherDialogLoading by remember { mutableStateOf(false) }
    var voucherDialogError by remember { mutableStateOf<String?>(null) }
    var voucherDialogLines by remember { mutableStateOf<List<TroyeeVoucherLineRow>>(emptyList()) }

    // Cross-entity drill-downs
    var custDrillName by remember { mutableStateOf<String?>(null) }
    var custDrillSub by remember { mutableStateOf("") }
    var custDrillLoading by remember { mutableStateOf(false) }
    var custDrillError by remember { mutableStateOf<String?>(null) }
    var custDrillSales by remember { mutableStateOf<List<TroyeeSalesInvoiceRow>>(emptyList()) }
    var custDrillReceivables by remember { mutableStateOf<List<TroyeeReceivableRow>>(emptyList()) }
    var custDrillCashBook by remember { mutableStateOf<List<com.example.domain.TroyeeCashBookRow>>(emptyList()) }
    var custDrillMaster by remember { mutableStateOf<TroyeeCustomerRow?>(null) }

    var supDrillName by remember { mutableStateOf<String?>(null) }
    var supDrillSub by remember { mutableStateOf("") }
    var supDrillLoading by remember { mutableStateOf(false) }
    var supDrillError by remember { mutableStateOf<String?>(null) }
    var supDrillPurchases by remember { mutableStateOf<List<TroyeePurchaseInvoiceRow>>(emptyList()) }
    var supDrillSales by remember { mutableStateOf<List<TroyeeSalesInvoiceRow>>(emptyList()) }

    var prodDrillName by remember { mutableStateOf<String?>(null) }
    var prodDrillSub by remember { mutableStateOf("") }
    var prodDrillLoading by remember { mutableStateOf(false) }
    var prodDrillError by remember { mutableStateOf<String?>(null) }
    var prodDrillSales by remember { mutableStateOf<List<TroyeeInvoiceItemRow>>(emptyList()) }
    var prodDrillPurchases by remember { mutableStateOf<List<TroyeeInvoiceItemRow>>(emptyList()) }

    fun openVoucherDialogById(voucherId: String, fallbackTitle: String = "Voucher", fallbackSub: String = "-") {
        voucherDialogTitle = fallbackTitle
        voucherDialogSub = fallbackSub
        voucherDialogLoading = true
        voucherDialogError = null
        voucherDialogLines = emptyList()
        scope.launch {
            try {
                val hdr = archiveClient.fetchVoucherById(voucherId)
                if (hdr != null) {
                    voucherDialogTitle = "${hdr.voucherType} #${hdr.voucherNo}"
                    voucherDialogSub = hdr.voucherDate ?: fallbackSub
                }
                voucherDialogLines = archiveClient.fetchVoucherLines(voucherId)
            } catch (e: Exception) {
                voucherDialogError = e.message
            } finally {
                voucherDialogLoading = false
            }
        }
    }

    fun openSalesInvoiceDetail(inv: TroyeeSalesInvoiceRow) {
        invoiceDialogTitle = "#${inv.invoiceNo}"
        invoiceDialogSub = "${inv.partyName} · ${inv.invoiceDate ?: "-"}"
        invoiceDialogVoucherId = inv.voucherId
        invoiceDialogLoading = true
        invoiceDialogError = null
        invoiceDialogItems = emptyList()
        scope.launch {
            try {
                invoiceDialogItems = archiveClient.fetchSalesInvoiceItems(inv.id)
            } catch (e: Exception) {
                invoiceDialogError = e.message
            } finally {
                invoiceDialogLoading = false
            }
        }
    }

    fun openPurchaseInvoiceDetail(inv: TroyeePurchaseInvoiceRow) {
        invoiceDialogTitle = "#${inv.invoiceNo}"
        invoiceDialogSub = "${inv.partyName} · ${inv.invoiceDate ?: "-"}"
        invoiceDialogVoucherId = inv.voucherId
        invoiceDialogLoading = true
        invoiceDialogError = null
        invoiceDialogItems = emptyList()
        scope.launch {
            try {
                invoiceDialogItems = archiveClient.fetchPurchaseInvoiceItems(inv.id)
            } catch (e: Exception) {
                invoiceDialogError = e.message
            } finally {
                invoiceDialogLoading = false
            }
        }
    }

    val currentExportPayload = remember(
        activeTab, ledgerModeGroupSummary, selectedStatement,
        reconRows, financialRows, salesInvoices, purchaseInvoices, vouchers,
        receivables, cashBook, stockSummary, customers, suppliers, trialBalance,
        ledgers, groupSummaries, analyticsBundle, validationCounts, liveSnapshot
    ) {
        TroyeeTabExport.buildPayload(
            activeTab, ledgerModeGroupSummary, selectedStatement,
            reconRows, financialRows, salesInvoices, purchaseInvoices, vouchers,
            receivables, cashBook, stockSummary, customers, suppliers, trialBalance,
            ledgers, groupSummaries,
            analyticsTrends = analyticsBundle?.monthlyTrends.orEmpty(),
            validationCounts = validationCounts,
            liveVouchers = liveSnapshot.vouchers
        )
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val payload = currentExportPayload
        if (uri != null && payload != null) {
            val bytes = PrintAndExport.buildCsvBytes(payload.headers, payload.rows)
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast(if (bn) "CSV এক্সপোর্ট সম্পন্ন: ${payload.fileName}" else "CSV exported: ${payload.fileName}")
        }
    }

    val hasSearchBar = activeTab in setOf(
        ArchiveTab.SALES, ArchiveTab.PURCHASES, ArchiveTab.VOUCHERS,
        ArchiveTab.RECEIVABLES, ArchiveTab.CASH_BOOK, ArchiveTab.STOCK_SUMMARY,
        ArchiveTab.CUSTOMERS, ArchiveTab.SUPPLIERS, ArchiveTab.LEDGERS
    )
    val supportsDateRange = activeTab in setOf(
        ArchiveTab.SALES, ArchiveTab.PURCHASES, ArchiveTab.VOUCHERS,
        ArchiveTab.RECEIVABLES, ArchiveTab.CASH_BOOK
    )
    val dateFilterActive = fromDate.isNotBlank() || toDate.isNotBlank()

    suspend fun loadTabData(reset: Boolean) {
        if (activeTab == ArchiveTab.LIVE_ACCOUNTING) {
            liveSnapshot = liveStore.loadSnapshot()
            errorMsg = null
            loading = false
            loadingMore = false
            totalCount = liveSnapshot.vouchers.size + liveSnapshot.adjustments.size
            return
        }
        if (!archiveClient.isConfigured) {
            errorMsg = if (bn) {
                "AI Studio Secrets প্যানেলে SUPABASE_ANON_KEY সেট করুন।"
            } else {
                "Configure SUPABASE_ANON_KEY in AI Studio Secrets panel."
            }
            return
        }
        if (reset) {
            loading = true
            errorMsg = null
            offlineCacheTimestamp = null
        } else {
            loadingMore = true
        }
        try {
            when (activeTab) {
                ArchiveTab.LIVE_ACCOUNTING -> Unit
                ArchiveTab.OVERVIEW -> {
                    val (c, rec, fin) = archiveClient.fetchOverview()
                    companyInfo = c
                    reconRows = rec
                    financialRows = fin
                    archiveCache.saveOverview(c, rec, fin)
                    if (trialBalance.isEmpty()) {
                        val tb = archiveClient.fetchTrialBalance()
                        trialBalance = tb
                        archiveCache.saveTrialBalance(tb)
                    }
                    totalCount = rec.size
                }
                ArchiveTab.ANALYTICS -> {
                    if (financialRows.isEmpty()) {
                        val fin = archiveClient.fetchFinancialReports()
                        financialRows = fin
                        archiveCache.saveFinancials(fin)
                    }
                    if (trialBalance.isEmpty()) {
                        val tb = archiveClient.fetchTrialBalance()
                        trialBalance = tb
                        archiveCache.saveTrialBalance(tb)
                    }
                    val bundle = archiveClient.fetchAnalyticsBundle()
                    analyticsBundle = bundle
                    archiveCache.saveAnalytics(bundle)
                    totalCount = bundle.monthlyTrends.size
                }
                ArchiveTab.VALIDATION -> {
                    val (c, rec, fin) = archiveClient.fetchOverview()
                    companyInfo = c
                    reconRows = rec
                    financialRows = fin
                    archiveCache.saveOverview(c, rec, fin)
                    if (trialBalance.isEmpty()) {
                        val tb = archiveClient.fetchTrialBalance()
                        trialBalance = tb
                        archiveCache.saveTrialBalance(tb)
                    }
                    val counts = archiveClient.fetchValidationTableCounts()
                    validationCounts = counts
                    archiveCache.saveValidationCounts(counts)
                    totalCount = counts.size
                }
                ArchiveTab.SALES -> {
                    val off = if (reset) 0 else salesInvoices.size
                    val page = archiveClient.fetchSalesInvoices(searchQuery, off, 50, fromDate, toDate)
                    salesInvoices = if (reset) page.items else salesInvoices + page.items
                    totalCount = page.totalCount
                    if (reset && searchQuery.isBlank() && fromDate.isBlank() && toDate.isBlank()) {
                        archiveCache.saveSales(page.items, page.totalCount)
                    }
                }
                ArchiveTab.PURCHASES -> {
                    val off = if (reset) 0 else purchaseInvoices.size
                    val page = archiveClient.fetchPurchaseInvoices(searchQuery, off, 50, fromDate, toDate)
                    purchaseInvoices = if (reset) page.items else purchaseInvoices + page.items
                    totalCount = page.totalCount
                    if (reset && searchQuery.isBlank() && fromDate.isBlank() && toDate.isBlank()) {
                        archiveCache.savePurchases(page.items, page.totalCount)
                    }
                }
                ArchiveTab.VOUCHERS -> {
                    val off = if (reset) 0 else vouchers.size
                    val page = archiveClient.fetchVouchers(searchQuery, off, 50, fromDate, toDate, voucherTypeFilter)
                    vouchers = if (reset) page.items else vouchers + page.items
                    totalCount = page.totalCount
                    if (reset && searchQuery.isBlank() && fromDate.isBlank() && toDate.isBlank() && voucherTypeFilter == ArchiveVoucherType.ALL) {
                        archiveCache.saveVouchers(page.items, page.totalCount)
                    }
                }
                ArchiveTab.RECEIVABLES -> {
                    val off = if (reset) 0 else receivables.size
                    val page = archiveClient.fetchReceivables(searchQuery, off, 50, fromDate, toDate, receivableFilter)
                    receivables = if (reset) page.items else receivables + page.items
                    totalCount = page.totalCount
                    if (reset && searchQuery.isBlank() && fromDate.isBlank() && toDate.isBlank() && receivableFilter == ArchiveReceivableFilter.ALL) {
                        archiveCache.saveReceivables(page.items, page.totalCount)
                    }
                }
                ArchiveTab.CASH_BOOK -> {
                    val off = if (reset) 0 else cashBook.size
                    val page = archiveClient.fetchCashBook(searchQuery, off, 50, fromDate, toDate)
                    cashBook = if (reset) page.items else cashBook + page.items
                    totalCount = page.totalCount
                    if (reset && searchQuery.isBlank() && fromDate.isBlank() && toDate.isBlank()) {
                        archiveCache.saveCashBook(page.items, page.totalCount)
                    }
                }
                ArchiveTab.STOCK_SUMMARY -> {
                    val off = if (reset) 0 else stockSummary.size
                    val page = archiveClient.fetchStockSummary(searchQuery, off, 80)
                    stockSummary = if (reset) page.items else stockSummary + page.items
                    totalCount = page.totalCount
                    if (reset && searchQuery.isBlank()) {
                        archiveCache.saveStockSummary(page.items, page.totalCount)
                    }
                }
                ArchiveTab.CUSTOMERS -> {
                    val off = if (reset) 0 else customers.size
                    val page = archiveClient.fetchCustomers(searchQuery, off, 80, missingContactOnly)
                    customers = if (reset) page.items else customers + page.items
                    totalCount = page.totalCount
                    if (reset && searchQuery.isBlank() && !missingContactOnly) {
                        archiveCache.saveCustomers(page.items, page.totalCount)
                    }
                }
                ArchiveTab.SUPPLIERS -> {
                    val list = archiveClient.fetchSuppliers(searchQuery)
                    suppliers = list
                    totalCount = list.size
                    if (searchQuery.isBlank()) archiveCache.saveSuppliers(list)
                }
                ArchiveTab.TRIAL_BALANCE -> {
                    val list = archiveClient.fetchTrialBalance()
                    trialBalance = list
                    archiveCache.saveTrialBalance(list)
                    totalCount = list.size
                }
                ArchiveTab.FINANCIALS -> {
                    val list = archiveClient.fetchFinancialReports()
                    financialRows = list
                    archiveCache.saveFinancials(list)
                    totalCount = list.size
                }
                ArchiveTab.LEDGERS -> {
                    if (ledgerModeGroupSummary) {
                        val off = if (reset) 0 else groupSummaries.size
                        val page = archiveClient.fetchAccountGroupSummary(searchQuery, off, 80)
                        groupSummaries = if (reset) page.items else groupSummaries + page.items
                        totalCount = page.totalCount
                        if (reset && searchQuery.isBlank()) archiveCache.saveGroupSummaries(page.items, page.totalCount)
                    } else {
                        val off = if (reset) 0 else ledgers.size
                        val page = archiveClient.fetchLedgers(searchQuery, off, 80)
                        ledgers = if (reset) page.items else ledgers + page.items
                        totalCount = page.totalCount
                        if (reset && searchQuery.isBlank()) archiveCache.saveLedgers(page.items, page.totalCount)
                    }
                }
            }
        } catch (e: Exception) {
            val restoredAt: Long? = when (activeTab) {
                ArchiveTab.OVERVIEW -> archiveCache.loadOverview()?.let { cached ->
                    companyInfo = cached.company
                    reconRows = cached.reconRows
                    financialRows = cached.financialRows
                    if (trialBalance.isEmpty()) {
                        archiveCache.loadTrialBalance()?.let { tb -> trialBalance = tb.items }
                    }
                    totalCount = cached.reconRows.size
                    cached.savedAtMillis
                }
                ArchiveTab.ANALYTICS -> archiveCache.loadAnalytics()?.let { cached ->
                    if (financialRows.isEmpty()) archiveCache.loadFinancials()?.let { financialRows = it.items }
                    if (trialBalance.isEmpty()) archiveCache.loadTrialBalance()?.let { trialBalance = it.items }
                    analyticsBundle = cached.bundle
                    totalCount = cached.bundle.monthlyTrends.size
                    cached.savedAtMillis
                }
                ArchiveTab.VALIDATION -> {
                    val ov = archiveCache.loadOverview()
                    val vc = archiveCache.loadValidationCounts()
                    if (trialBalance.isEmpty()) archiveCache.loadTrialBalance()?.let { trialBalance = it.items }
                    if (ov != null || vc != null) {
                        if (ov != null) {
                            companyInfo = ov.company
                            reconRows = ov.reconRows
                            financialRows = ov.financialRows
                        }
                        if (vc != null) {
                            validationCounts = vc.counts
                            totalCount = vc.counts.size
                        }
                        vc?.savedAtMillis ?: ov?.savedAtMillis
                    } else null
                }
                ArchiveTab.TRIAL_BALANCE -> archiveCache.loadTrialBalance()?.let { cached ->
                    trialBalance = cached.items
                    totalCount = cached.items.size
                    cached.savedAtMillis
                }
                ArchiveTab.FINANCIALS -> archiveCache.loadFinancials()?.let { cached ->
                    financialRows = cached.items
                    totalCount = cached.items.size
                    cached.savedAtMillis
                }
                ArchiveTab.SALES -> archiveCache.loadSales()?.let { (cached, total) ->
                    salesInvoices = cached.items; totalCount = total; cached.savedAtMillis
                }
                ArchiveTab.PURCHASES -> archiveCache.loadPurchases()?.let { (cached, total) ->
                    purchaseInvoices = cached.items; totalCount = total; cached.savedAtMillis
                }
                ArchiveTab.VOUCHERS -> archiveCache.loadVouchers()?.let { (cached, total) ->
                    vouchers = cached.items; totalCount = total; cached.savedAtMillis
                }
                ArchiveTab.RECEIVABLES -> archiveCache.loadReceivables()?.let { (cached, total) ->
                    receivables = cached.items; totalCount = total; cached.savedAtMillis
                }
                ArchiveTab.CASH_BOOK -> archiveCache.loadCashBook()?.let { (cached, total) ->
                    cashBook = cached.items; totalCount = total; cached.savedAtMillis
                }
                ArchiveTab.STOCK_SUMMARY -> archiveCache.loadStockSummary()?.let { (cached, total) ->
                    stockSummary = cached.items; totalCount = total; cached.savedAtMillis
                }
                ArchiveTab.CUSTOMERS -> archiveCache.loadCustomers()?.let { (cached, total) ->
                    customers = cached.items; totalCount = total; cached.savedAtMillis
                }
                ArchiveTab.SUPPLIERS -> archiveCache.loadSuppliers()?.let { cached ->
                    suppliers = cached.items; totalCount = cached.items.size; cached.savedAtMillis
                }
                ArchiveTab.LEDGERS -> if (ledgerModeGroupSummary) {
                    archiveCache.loadGroupSummaries()?.let { (cached, total) ->
                        groupSummaries = cached.items; totalCount = total; cached.savedAtMillis
                    }
                } else {
                    archiveCache.loadLedgers()?.let { (cached, total) ->
                        ledgers = cached.items; totalCount = total; cached.savedAtMillis
                    }
                }
                ArchiveTab.LIVE_ACCOUNTING -> null
            }
            if (restoredAt != null) {
                offlineCacheTimestamp = restoredAt
                errorMsg = null
            } else {
                errorMsg = e.message ?: if (bn) "সুপাবেজ থেকে ডাটা লোড ব্যর্থ হয়েছে" else "Failed to load data from Supabase"
            }
        } finally {
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(
        activeTab, searchQuery, ledgerModeGroupSummary, fromDate, toDate,
        voucherTypeFilter, receivableFilter, missingContactOnly, reloadNonce
    ) {
        if (searchQuery.isNotBlank()) delay(300L)
        loadTabData(reset = true)
    }

    val loadedCount = when (activeTab) {
        ArchiveTab.OVERVIEW -> reconRows.size
        ArchiveTab.ANALYTICS -> if (analyticsBundle != null) 1 else 0
        ArchiveTab.VALIDATION -> if (validationCounts.isNotEmpty() || reconRows.isNotEmpty()) 1 else 0
        ArchiveTab.SALES -> salesInvoices.size
        ArchiveTab.PURCHASES -> purchaseInvoices.size
        ArchiveTab.VOUCHERS -> vouchers.size
        ArchiveTab.RECEIVABLES -> receivables.size
        ArchiveTab.CASH_BOOK -> cashBook.size
        ArchiveTab.STOCK_SUMMARY -> stockSummary.size
        ArchiveTab.CUSTOMERS -> customers.size
        ArchiveTab.SUPPLIERS -> suppliers.size
        ArchiveTab.TRIAL_BALANCE -> trialBalance.size
        ArchiveTab.FINANCIALS -> financialRows.count { it.reportName == selectedStatement.dbName }
        ArchiveTab.LEDGERS -> if (ledgerModeGroupSummary) groupSummaries.size else ledgers.size
        ArchiveTab.LIVE_ACCOUNTING -> 1
    }
    val canLoadMore = loadedCount in 1 until totalCount && activeTab in setOf(
        ArchiveTab.SALES, ArchiveTab.PURCHASES, ArchiveTab.VOUCHERS,
        ArchiveTab.RECEIVABLES, ArchiveTab.CASH_BOOK, ArchiveTab.STOCK_SUMMARY,
        ArchiveTab.CUSTOMERS, ArchiveTab.LEDGERS
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 1120.dp).fillMaxSize()) {
            // Header strip with Export CSV, Print PDF, Voucher Excel & Refresh
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 4.dp)) {
                    Text(
                        text = if (bn) "হিসাব, লেজার ও পূর্ণ লেনদেন" else "Accounts, Ledger & Full History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = companyInfo?.let { "${it.name}${it.address?.let { a -> " • $a" } ?: ""}" }
                            ?: if (bn) "মোট ২৮,৮৪৫টি আসল লেনদেন ও খতিয়ান রেকর্ড" else "All live & historical business records from Supabase",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (currentExportPayload != null && currentExportPayload.rows.isNotEmpty()) {
                    IconButton(
                        onClick = { exportCsvLauncher.launch(currentExportPayload.fileName) },
                        modifier = Modifier.testTag("archive_export_csv_btn")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = if (bn) "CSV এক্সপোর্ট" else "Export CSV")
                    }
                    IconButton(
                        onClick = {
                            TroyeeExportHelper.printTableReport(
                                context = context,
                                company = companyInfo,
                                title = currentExportPayload.title,
                                subtitle = if (bn) "মোট রেকর্ড: ${currentExportPayload.rows.size}" else "Rows: ${currentExportPayload.rows.size}",
                                headers = currentExportPayload.headers,
                                rows = currentExportPayload.rows,
                                numericColumnIndexes = currentExportPayload.numericCols
                            )
                        },
                        modifier = Modifier.testTag("archive_print_pdf_btn")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = if (bn) "PDF / প্রিন্ট" else "Print / PDF")
                    }
                }
                if (onBulkImportVouchersExcel != null) {
                    IconButton(
                        onClick = { showVoucherImportDialog = true },
                        modifier = Modifier.testTag("archive_voucher_excel_btn")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = if (bn) "ভাউচার এক্সেল ইমপোর্ট" else "Import Voucher Excel")
                    }
                }
                IconButton(
                    onClick = { reloadNonce++ },
                    modifier = Modifier.testTag("archive_refresh_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = if (bn) "রিফ্রেশ" else "Refresh")
                }
            }

            // Scrollable tab chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ArchiveTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = {
                            if (activeTab != tab) {
                                activeTab = tab
                                searchQuery = ""
                            }
                        },
                        label = { Text(if (bn) tab.bnLabel else tab.enLabel, maxLines = 1) },
                        modifier = Modifier.testTag("archive_tab_${tab.name.lowercase()}")
                    )
                }
            }

            if (activeTab == ArchiveTab.FINANCIALS) {
                FinancialStatementSelectorRow(
                    selected = selectedStatement,
                    onSelect = { selectedStatement = it },
                    bn = bn,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            if (activeTab == ArchiveTab.VOUCHERS) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ArchiveVoucherType.entries.forEach { vt ->
                        FilterChip(
                            selected = voucherTypeFilter == vt,
                            onClick = { voucherTypeFilter = vt },
                            label = { Text(if (bn) vt.bnLabel else vt.enLabel, maxLines = 1) },
                            modifier = Modifier.testTag("archive_vtype_${vt.name.lowercase()}")
                        )
                    }
                }
            }

            if (activeTab == ArchiveTab.RECEIVABLES) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ArchiveReceivableFilter.entries.forEach { rf ->
                        FilterChip(
                            selected = receivableFilter == rf,
                            onClick = { receivableFilter = rf },
                            label = { Text(if (bn) rf.bnLabel else rf.enLabel, maxLines = 1) },
                            modifier = Modifier.testTag("archive_rec_filter_${rf.name.lowercase()}")
                        )
                    }
                }
            }

            if (activeTab == ArchiveTab.CUSTOMERS) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = missingContactOnly,
                        onClick = { missingContactOnly = !missingContactOnly },
                        leadingIcon = { Icon(Icons.Default.PhoneDisabled, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (bn) "ফোন/কন্টাক্ট নেই" else "Missing Contact", maxLines = 1) },
                        modifier = Modifier.testTag("archive_missing_contact_chip")
                    )
                }
            }

            if (activeTab == ArchiveTab.LEDGERS) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !ledgerModeGroupSummary,
                        onClick = { ledgerModeGroupSummary = false },
                        label = { Text(if (bn) "লেজার (২১৫)" else "Ledgers (215)") }
                    )
                    FilterChip(
                        selected = ledgerModeGroupSummary,
                        onClick = { ledgerModeGroupSummary = true },
                        label = { Text(if (bn) "গ্রুপ সামারি (৩৮৭)" else "Group Summary (387)") }
                    )
                }
            }

            if (hasSearchBar) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        label = { Text(if (bn) "নাম, ভাউচার, বিল বা ইনভয়েস খুঁজুন" else "Search name, invoice, bill or voucher") },
                        modifier = Modifier.weight(1f).testTag("archive_search_input")
                    )
                    if (supportsDateRange) {
                        FilterChip(
                            selected = showDateFilters || dateFilterActive,
                            onClick = { showDateFilters = !showDateFilters },
                            leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            label = {
                                Text(
                                    if (dateFilterActive) (if (bn) "তারিখ চালু" else "Date On")
                                    else (if (bn) "তারিখ" else "Date"),
                                    maxLines = 1
                                )
                            },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("archive_date_filter_toggle")
                        )
                    }
                }
            }

            AnimatedVisibility(visible = supportsDateRange && showDateFilters) {
                ArchiveDateRangeFilterBar(
                    fromDate = fromDate,
                    toDate = toDate,
                    onFromChange = { fromDate = it },
                    onToChange = { toDate = it },
                    onClear = { fromDate = ""; toDate = "" },
                    bn = bn,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            if (offlineCacheTimestamp != null && errorMsg == null) {
                Surface(
                    shape = FirozaCardShape,
                    color = semantic.warningContainer,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CloudOff, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (bn) "অফলাইন ক্যাশ দেখানো হচ্ছে • সর্বশেষ সংরক্ষণ: ${Formatters.formatDateTime(offlineCacheTimestamp!!)}"
                            else "Showing offline cache • Saved: ${Formatters.formatDateTime(offlineCacheTimestamp!!)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning
                        )
                    }
                }
            }

            if (archiveClient.isConfigured && !loading && errorMsg == null && totalCount > 0 &&
                activeTab !in setOf(ArchiveTab.FINANCIALS, ArchiveTab.ANALYTICS, ArchiveTab.VALIDATION, ArchiveTab.LIVE_ACCOUNTING)
            ) {
                Text(
                    text = if (bn) "দেখানো হচ্ছে $loadedCount / $totalCount টি রেকর্ড" else "Showing $loadedCount of $totalCount records",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            when {
                !archiveClient.isConfigured && activeTab != ArchiveTab.LIVE_ACCOUNTING -> {
                    Surface(
                        shape = FirozaCardShape,
                        color = semantic.warningContainer,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, tint = semantic.warning)
                                Text(str(StrKey.secretMissingHint), color = semantic.warning, fontWeight = FontWeight.Medium)
                            }
                            Button(onClick = onOpenSettings, shape = FirozaButtonShape, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(str(StrKey.openSyncSettings))
                            }
                        }
                    }
                }
                loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                errorMsg != null -> {
                    Surface(
                        shape = FirozaCardShape,
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { reloadNonce++ }, shape = FirozaButtonShape, modifier = Modifier.heightIn(min = 48.dp)) {
                                Text(if (bn) "আবার চেষ্টা করুন" else "Retry")
                            }
                        }
                    }
                }
                loadedCount == 0 -> {
                    EmptyStateBanner(message = if (bn) "কোনো রেকর্ড পাওয়া যায়নি।" else "No records found.")
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (activeTab) {
                            ArchiveTab.OVERVIEW -> {
                                item(key = "overview_recon_check") {
                                    OverviewReconciliationCheckCard(reconRows = reconRows, financialRows = financialRows, bn = bn)
                                }
                                item(key = "overview_treasury") {
                                    TroyeeTreasuryCard(trialBalance = trialBalance, financialRows = financialRows, bn = bn)
                                }
                                items(reconRows, key = { it.metric }) { row ->
                                    ReconciliationMetricCard(row, bn)
                                }
                                item(key = "overview_note") {
                                    Surface(
                                        shape = FirozaCardShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = companyInfo?.note ?: if (bn) {
                                                "লাইভ অপারেশনাল টেবিলে শুধুমাত্র ক্লোজিং স্টক ও ক্লোজিং বাকি নেওয়া হয়েছে (ডাবল-কাউন্টিং মুক্ত)।"
                                            } else {
                                                "Live tables hold reconciled closing stock and customer balances only (zero double-counting)."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                            ArchiveTab.ANALYTICS -> {
                                analyticsBundle?.let { bundle ->
                                    item(key = "analytics_body") {
                                        TroyeeAnalyticsView(
                                            analytics = bundle,
                                            trialBalance = trialBalance,
                                            financialRows = financialRows,
                                            bn = bn
                                        )
                                    }
                                }
                            }
                            ArchiveTab.VALIDATION -> {
                                item(key = "validation_body") {
                                    TroyeeDataQualityView(
                                        tableCounts = validationCounts,
                                        reconRows = reconRows,
                                        financialRows = financialRows,
                                        bn = bn,
                                        trialBalance = trialBalance
                                    )
                                }
                            }
                            ArchiveTab.SALES -> {
                                item(key = "sales_summary") {
                                    val netSum = salesInvoices.sumOf { it.totalAmount }
                                    val lessSum = salesInvoices.sumOf { it.otherLessAmount }
                                    val vatSum = salesInvoices.sumOf { it.vatAmount }
                                    val bonusSum = salesInvoices.sumOf { it.bonusQty }
                                    ArchiveSummaryTotalsCard(
                                        title = if (bn) "লোডকৃত বিক্রয় সারাংশ (${salesInvoices.size} ইনভয়েস)" else "Loaded Sales Summary (${salesInvoices.size} invoices)",
                                        subtitle = if (bn) "মোট ম্যাচিং রেকর্ড: $totalCount" else "Total matching records: $totalCount",
                                        metrics = listOf(
                                            ArchiveSummaryMetric(if (bn) "মোট বিক্রয়" else "Total", Formatters.money(netSum), MaterialTheme.colorScheme.primary),
                                            ArchiveSummaryMetric(if (bn) "অন্যান্য ছাড়" else "Other Less", Formatters.money(lessSum), semantic.warning),
                                            ArchiveSummaryMetric("VAT", Formatters.money(vatSum)),
                                            ArchiveSummaryMetric(if (bn) "বোনাস" else "Bonus", "$bonusSum pcs")
                                        )
                                    )
                                }
                                items(salesInvoices, key = { it.id }) { inv ->
                                    val badges = buildList {
                                        if (inv.customerId == null) {
                                            add(
                                                (if (inv.partyName.equals("Cash", ignoreCase = true)) {
                                                    if (bn) "ক্যাশ সেল" else "Cash Sale"
                                                } else {
                                                    if (bn) "সাপ্লায়ার সেলস পার্টি" else "Supplier Party"
                                                }) to true
                                            )
                                        }
                                        add((if (bn) "আইটেম দেখুন" else "Tap for items") to false)
                                    }
                                    ArchiveRowCard(
                                        title = inv.partyName,
                                        subtitle = "#${inv.invoiceNo} · ${inv.invoiceDate ?: "-"} · ${inv.totalQty} pcs" +
                                            (if (inv.bonusQty > 0) " (+${inv.bonusQty} bonus)" else "") +
                                            (if (inv.otherLessAmount > 0.0) " · Less ${Formatters.money(inv.otherLessAmount)}" else ""),
                                        amountText = Formatters.money(inv.totalAmount),
                                        amountColor = MaterialTheme.colorScheme.primary,
                                        badges = badges,
                                        onClick = { openSalesInvoiceDetail(inv) }
                                    )
                                }
                            }
                            ArchiveTab.PURCHASES -> {
                                item(key = "purchase_summary") {
                                    val netSum = purchaseInvoices.sumOf { it.totalAmount }
                                    val lessSum = purchaseInvoices.sumOf { it.otherLessAmount }
                                    val qtySum = purchaseInvoices.sumOf { it.totalQty }
                                    ArchiveSummaryTotalsCard(
                                        title = if (bn) "লোডকৃত ক্রয় সারাংশ (${purchaseInvoices.size} ইনভয়েস)" else "Loaded Purchase Summary (${purchaseInvoices.size} invoices)",
                                        subtitle = if (bn) "মোট ম্যাচিং রেকর্ড: $totalCount" else "Total matching records: $totalCount",
                                        metrics = listOf(
                                            ArchiveSummaryMetric(if (bn) "মোট ক্রয়" else "Total", Formatters.money(netSum), semantic.warning),
                                            ArchiveSummaryMetric(if (bn) "অন্যান্য ছাড়" else "Other Less", Formatters.money(lessSum)),
                                            ArchiveSummaryMetric(if (bn) "পরিমাণ" else "Qty", "$qtySum pcs")
                                        )
                                    )
                                }
                                items(purchaseInvoices, key = { it.id }) { inv ->
                                    ArchiveRowCard(
                                        title = inv.partyName,
                                        subtitle = "#${inv.invoiceNo} · ${inv.invoiceDate ?: "-"} · ${inv.totalQty} pcs" +
                                            (if (inv.otherLessAmount > 0.0) " · Less ${Formatters.money(inv.otherLessAmount)}" else ""),
                                        amountText = Formatters.money(inv.totalAmount),
                                        amountColor = semantic.warning,
                                        badge = if (bn) "আইটেম দেখুন" else "Tap for items",
                                        onClick = { openPurchaseInvoiceDetail(inv) }
                                    )
                                }
                            }
                            ArchiveTab.VOUCHERS -> {
                                item(key = "voucher_summary") {
                                    val sumAmt = vouchers.sumOf { it.totalAmount }
                                    ArchiveSummaryTotalsCard(
                                        title = if (bn) "ভাউচার সারাংশ (${voucherTypeFilter.bnLabel})" else "Vouchers (${voucherTypeFilter.enLabel})",
                                        subtitle = if (bn) "লোডকৃত: ${vouchers.size} / মোট ম্যাচিং: $totalCount" else "Loaded: ${vouchers.size} / Matching: $totalCount",
                                        metrics = listOf(
                                            ArchiveSummaryMetric(if (bn) "মোট মূল্য (লোডকৃত)" else "Loaded Total", Formatters.money(sumAmt), MaterialTheme.colorScheme.primary)
                                        ),
                                        badgeLabel = if (bn) "ডাবল-এন্ট্রি" else "Balanced",
                                        badgeOk = true
                                    )
                                }
                                items(vouchers, key = { it.id }) { v ->
                                    ArchiveRowCard(
                                        title = "${v.voucherType} #${v.voucherNo}",
                                        subtitle = "${v.voucherDate ?: "-"}${v.narration?.let { " · $it" } ?: ""}",
                                        amountText = Formatters.money(v.totalAmount),
                                        amountColor = MaterialTheme.colorScheme.primary,
                                        badge = v.reportSection,
                                        onClick = { openVoucherDialogById(v.id, "${v.voucherType} #${v.voucherNo}", v.voucherDate ?: "-") }
                                    )
                                }
                            }
                            ArchiveTab.RECEIVABLES -> {
                                item(key = "receivables_summary") {
                                    val drSum = receivables.sumOf { it.debit }
                                    val crSum = receivables.sumOf { it.credit }
                                    val overdueCnt = receivables.count { (it.overdueDays ?: 0) > 0 }
                                    val sentinelCnt = receivables.count { it.receiptDateWasSentinel }
                                    ArchiveSummaryTotalsCard(
                                        title = if (bn) "পাওনা খতিয়ান সারাংশ (${receivableFilter.bnLabel})" else "Receivables (${receivableFilter.enLabel})",
                                        subtitle = if (bn) "লোডকৃত: ${receivables.size} / মোট ম্যাচিং: $totalCount" else "Loaded: ${receivables.size} / Matching: $totalCount",
                                        metrics = listOf(
                                            ArchiveSummaryMetric("Dr", Formatters.money(drSum), MaterialTheme.colorScheme.error),
                                            ArchiveSummaryMetric("Cr", Formatters.money(crSum), semantic.success),
                                            ArchiveSummaryMetric(if (bn) "ওভারডিউ" else "Overdue", "$overdueCnt", semantic.warning),
                                            ArchiveSummaryMetric(if (bn) "রিসিপ্ট ডেট নেই" else "No Rcpt Date", "$sentinelCnt")
                                        )
                                    )
                                }
                                items(receivables, key = { it.id }) { r ->
                                    val amt = if (r.debit > 0.0) "Dr ${Formatters.money(r.debit)}" else "Cr ${Formatters.money(r.credit)}"
                                    val col = if (r.debit > 0.0) MaterialTheme.colorScheme.error else semantic.success
                                    val badges = buildList {
                                        r.balanceAmount?.let { add("${Formatters.money(it)} ${r.balanceType ?: ""}".trim() to false) }
                                        if ((r.overdueDays ?: 0) > 0) add("${r.overdueDays}d overdue" to true)
                                        if (r.receiptDateWasSentinel) add((if (bn) "রিসিপ্ট ডেট নেই" else "No receipt date") to true)
                                    }
                                    ArchiveRowCard(
                                        title = r.partyName,
                                        subtitle = listOfNotNull(
                                            r.billDate,
                                            r.billNo?.let { "Bill #$it" },
                                            r.voucherNo?.let { "V #$it" },
                                            r.dueDate?.let { "Due: $it" }
                                        ).joinToString(" · "),
                                        amountText = amt,
                                        amountColor = col,
                                        badges = badges
                                    )
                                }
                            }
                            ArchiveTab.CASH_BOOK -> {
                                item(key = "cashbook_summary") {
                                    val drSum = cashBook.sumOf { it.debit }
                                    val crSum = cashBook.sumOf { it.credit }
                                    ArchiveSummaryTotalsCard(
                                        title = if (bn) "ক্যাশ বুক সারাংশ (লোডকৃত ${cashBook.size})" else "Cash Book (Loaded ${cashBook.size})",
                                        subtitle = if (bn) "মোট ম্যাচিং রেকর্ড: $totalCount" else "Total matching records: $totalCount",
                                        metrics = listOf(
                                            ArchiveSummaryMetric(if (bn) "প্রাপ্তি (Dr)" else "In (Dr)", Formatters.money(drSum), semantic.success),
                                            ArchiveSummaryMetric(if (bn) "পরিশোধ (Cr)" else "Out (Cr)", Formatters.money(crSum), MaterialTheme.colorScheme.error),
                                            ArchiveSummaryMetric(if (bn) "নিট" else "Net", Formatters.money(drSum - crSum), MaterialTheme.colorScheme.primary)
                                        )
                                    )
                                }
                                items(cashBook, key = { it.id }) { c ->
                                    val isIn = c.debit > 0.0
                                    ArchiveRowCard(
                                        title = c.particularName ?: c.accountName,
                                        subtitle = listOfNotNull(c.entryDate, c.voucherType, c.voucherNo?.let { "#$it" }).joinToString(" · "),
                                        amountText = "${if (isIn) "Dr " else "Cr "}${Formatters.money(if (isIn) c.debit else c.credit)}",
                                        amountColor = if (isIn) semantic.success else MaterialTheme.colorScheme.error,
                                        badge = if (!c.voucherId.isNullOrBlank()) (if (bn) "ভাউচার দেখুন" else "Tap for voucher") else c.accountName,
                                        onClick = c.voucherId?.takeIf { it.isNotBlank() }?.let { vid ->
                                            { openVoucherDialogById(vid, "${c.voucherType ?: "Voucher"} #${c.voucherNo ?: ""}", c.entryDate ?: "-") }
                                        }
                                    )
                                }
                            }
                            ArchiveTab.STOCK_SUMMARY -> {
                                item(key = "stock_summary_card") {
                                    val qtySum = stockSummary.sumOf { it.closingQty }
                                    val valSum = stockSummary.sumOf { it.closingValue }
                                    val inStockCnt = stockSummary.count { it.closingQty > 0 }
                                    ArchiveSummaryTotalsCard(
                                        title = if (bn) "স্টক সামারি (${stockSummary.size} পণ্য)" else "Stock Summary (${stockSummary.size} products)",
                                        subtitle = if (bn) "পিরিয়ড: ২০২৫-০৭-০১ (ওপেনিং ০) · ইন স্টক: $inStockCnt" else "Period: 2025-07-01 (Opening 0) · In stock: $inStockCnt",
                                        metrics = listOf(
                                            ArchiveSummaryMetric(if (bn) "ক্লোজিং পরিমাণ" else "Closing Qty", "$qtySum pcs"),
                                            ArchiveSummaryMetric(if (bn) "ক্লোজিং মূল্য" else "Closing Value", Formatters.money(valSum), MaterialTheme.colorScheme.primary)
                                        )
                                    )
                                }
                                items(stockSummary, key = { it.id }) { s ->
                                    ArchiveRowCard(
                                        title = s.productName,
                                        subtitle = "${s.productGroup ?: "-"} · Op: ${s.openingQty} | In: ${s.inwardQty} | Out: ${s.outwardQty} | Cl: ${s.closingQty} ${s.unit ?: "pcs"}",
                                        amountText = Formatters.money(s.closingValue),
                                        amountColor = if (s.closingQty > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        badges = buildList {
                                            if (s.closingRate > 0.0) add("Rate: ${Formatters.money(s.closingRate)}" to false)
                                            add((if (bn) "মুভমেন্ট দেখুন" else "Tap for history") to false)
                                        },
                                        onClick = {
                                            prodDrillName = s.productName
                                            prodDrillSub = "In: ${s.inwardQty} | Out: ${s.outwardQty} | Closing: ${s.closingQty} ${s.unit ?: "pcs"}"
                                            prodDrillLoading = true
                                            prodDrillError = null
                                            prodDrillSales = emptyList()
                                            prodDrillPurchases = emptyList()
                                            scope.launch {
                                                try {
                                                    prodDrillSales = archiveClient.fetchProductSalesMovement(s.productName)
                                                    prodDrillPurchases = archiveClient.fetchProductPurchaseMovement(s.productName)
                                                } catch (e: Exception) {
                                                    prodDrillError = e.message
                                                } finally {
                                                    prodDrillLoading = false
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            ArchiveTab.CUSTOMERS -> {
                                item(key = "customers_summary") {
                                    val drSum = customers.sumOf { it.closingDebit }
                                    val crSum = customers.sumOf { it.closingCredit }
                                    val noPhoneCnt = customers.count { !it.hasContact }
                                    ArchiveSummaryTotalsCard(
                                        title = if (bn) "গ্রাহক সারাংশ (${customers.size} লোডকৃত)" else "Customers (${customers.size} loaded)",
                                        subtitle = if (bn) "মোট ম্যাচিং: $totalCount" else "Total matching: $totalCount",
                                        metrics = listOf(
                                            ArchiveSummaryMetric("Dr", Formatters.money(drSum), MaterialTheme.colorScheme.error),
                                            ArchiveSummaryMetric("Cr", Formatters.money(crSum), semantic.success),
                                            ArchiveSummaryMetric(if (bn) "ফোন নেই" else "No Contact", "$noPhoneCnt", semantic.warning)
                                        )
                                    )
                                }
                                items(customers, key = { it.id }) { c ->
                                    val isCr = c.closingCredit > 0.0
                                    val netAmt = if (isCr) c.closingCredit else c.closingDebit
                                    val badges = buildList {
                                        add("Op: ${Formatters.money(c.openingBalance)}" to false)
                                        if (!c.hasContact) add((if (bn) "কন্টাক্ট নেই" else "Missing Contact") to true)
                                        add((if (bn) "লেজার দেখুন" else "Tap for history") to false)
                                    }
                                    ArchiveRowCard(
                                        title = c.name,
                                        subtitle = listOfNotNull(c.mobile ?: c.phone, c.address, c.accountGroup).joinToString(" • ").ifBlank { "-" },
                                        amountText = if (netAmt > 0.0) "${Formatters.money(netAmt)} ${if (isCr) "Cr" else "Dr"}" else Formatters.money(0.0),
                                        amountColor = if (isCr) semantic.success else if (c.closingDebit > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        badges = badges,
                                        onClick = {
                                            custDrillName = c.name
                                            custDrillMaster = c
                                            custDrillSub = "Op: ${Formatters.money(c.openingBalance)} · Closing: ${Formatters.money(netAmt)} ${if (isCr) "Cr" else "Dr"}"
                                            custDrillLoading = true
                                            custDrillError = null
                                            custDrillSales = emptyList()
                                            custDrillReceivables = emptyList()
                                            custDrillCashBook = emptyList()
                                            scope.launch {
                                                try {
                                                    custDrillSales = archiveClient.fetchCustomerSalesInvoices(c.id, c.name)
                                                    custDrillReceivables = archiveClient.fetchCustomerReceivables(c.id, c.name)
                                                    custDrillCashBook = runCatching { archiveClient.fetchCustomerCashBookEntries(c.name) }.getOrDefault(emptyList())
                                                } catch (e: Exception) {
                                                    custDrillError = e.message
                                                } finally {
                                                    custDrillLoading = false
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            ArchiveTab.SUPPLIERS -> {
                                items(suppliers, key = { it.id }) { s ->
                                    val bal = when {
                                        s.closingCredit != null && s.closingCredit > 0.0 -> "${Formatters.money(s.closingCredit)} Cr"
                                        s.closingDebit != null && s.closingDebit > 0.0 -> "${Formatters.money(s.closingDebit)} Dr"
                                        else -> if (bn) "বিস্তারিত নোট" else "Aggregate"
                                    }
                                    ArchiveRowCard(
                                        title = s.name,
                                        subtitle = listOfNotNull(s.mobile ?: s.phone, s.address, s.balanceNote).joinToString(" • ").ifBlank { s.accountGroup ?: "-" },
                                        amountText = bal,
                                        amountColor = MaterialTheme.colorScheme.primary,
                                        badges = listOfNotNull(
                                            s.accountGroup?.let { it to false },
                                            (if (bn) "ইনভয়েস দেখুন" else "Tap for invoices") to false
                                        ),
                                        onClick = {
                                            supDrillName = s.name
                                            supDrillSub = s.accountGroup ?: "Sundry Creditors"
                                            supDrillLoading = true
                                            supDrillError = null
                                            supDrillPurchases = emptyList()
                                            supDrillSales = emptyList()
                                            scope.launch {
                                                try {
                                                    supDrillPurchases = archiveClient.fetchSupplierPurchaseInvoices(s.id, s.name)
                                                    supDrillSales = archiveClient.fetchSupplierSalesInvoices(s.id, s.name)
                                                } catch (e: Exception) {
                                                    supDrillError = e.message
                                                } finally {
                                                    supDrillLoading = false
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            ArchiveTab.TRIAL_BALANCE -> {
                                item(key = "tb_summary") {
                                    val clDr = trialBalance.sumOf { it.closingDebit }
                                    val clCr = trialBalance.sumOf { it.closingCredit }
                                    val txDr = trialBalance.sumOf { it.transactionDebit }
                                    val txCr = trialBalance.sumOf { it.transactionCredit }
                                    val clDiff = abs(clDr - clCr)
                                    val txDiff = abs(txDr - txCr)
                                    val balanced = clDiff < 0.05 && txDiff < 0.05
                                    val period = trialBalance.firstOrNull { !it.periodTo.isNullOrBlank() }?.let {
                                        "${it.periodFrom ?: "-"} – ${it.periodTo ?: "-"}"
                                    }
                                    ArchiveSummaryTotalsCard(
                                        title = if (bn) "ট্রায়াল ব্যালেন্স সারসংক্ষেপ" else "Trial Balance Totals",
                                        subtitle = period,
                                        metrics = listOf(
                                            ArchiveSummaryMetric("Cl Dr", Formatters.money(clDr), MaterialTheme.colorScheme.primary),
                                            ArchiveSummaryMetric("Cl Cr", Formatters.money(clCr), semantic.success),
                                            ArchiveSummaryMetric("Tx Dr", Formatters.money(txDr)),
                                            ArchiveSummaryMetric("Tx Cr", Formatters.money(txCr))
                                        ),
                                        badgeLabel = if (balanced) (if (bn) "মিলেছে" else "Balanced") else (if (bn) "পার্থক্য" else "Diff"),
                                        badgeOk = balanced,
                                        badgeDiffText = "Δ ${Formatters.money(clDiff)}"
                                    )
                                }
                                items(trialBalance, key = { it.id }) { tb ->
                                    val isDr = tb.closingDebit >= tb.closingCredit
                                    val amt = if (isDr) tb.closingDebit else tb.closingCredit
                                    ArchiveRowCard(
                                        title = tb.ledgerName,
                                        subtitle = "${tb.accountGroup} · Tx Dr: ${Formatters.money(tb.transactionDebit)} | Cr: ${Formatters.money(tb.transactionCredit)}",
                                        amountText = "${Formatters.money(amt)} ${if (isDr) "Dr" else "Cr"}",
                                        amountColor = if (isDr) MaterialTheme.colorScheme.primary else semantic.success
                                    )
                                }
                            }
                            ArchiveTab.FINANCIALS -> {
                                item(key = "formatted_financial_statement") {
                                    FormattedFinancialStatementCard(
                                        statementType = selectedStatement,
                                        allLines = financialRows,
                                        bn = bn
                                    )
                                }
                            }
                            ArchiveTab.LEDGERS -> {
                                if (ledgerModeGroupSummary) {
                                    items(groupSummaries, key = { it.id }) { g ->
                                        val isDr = g.closingDebit >= g.closingCredit
                                        val amt = if (isDr) g.closingDebit else g.closingCredit
                                        val typeBadge = g.summaryType?.let {
                                            when (it) {
                                                "transaction_and_closing" -> if (bn) "লেনদেন ও ক্লোজিং" else "Tx & Closing"
                                                "closing_only" -> if (bn) "শুধু ক্লোজিং" else "Closing Only"
                                                else -> it
                                            }
                                        }
                                        ArchiveRowCard(
                                            title = g.ledgerName,
                                            subtitle = "${g.accountGroup} · Tx Dr: ${Formatters.money(g.transactionDebit)} | Cr: ${Formatters.money(g.transactionCredit)}",
                                            amountText = "${Formatters.money(amt)} ${if (isDr) "Dr" else "Cr"}",
                                            amountColor = if (isDr) MaterialTheme.colorScheme.primary else semantic.success,
                                            badge = typeBadge
                                        )
                                    }
                                } else {
                                    items(ledgers, key = { it.id }) { l ->
                                        val isDr = l.closingDebit >= l.closingCredit
                                        val amt = if (isDr) l.closingDebit else l.closingCredit
                                        ArchiveRowCard(
                                            title = l.name,
                                            subtitle = listOfNotNull(l.accountGroup, l.ledgerType).joinToString(" · ").ifBlank { "-" },
                                            amountText = "${Formatters.money(amt)} ${if (isDr) "Dr" else "Cr"}",
                                            amountColor = if (isDr) MaterialTheme.colorScheme.primary else semantic.success
                                        )
                                    }
                                }
                            }
                            ArchiveTab.LIVE_ACCOUNTING -> {
                                item(key = "live_accounting_body") {
                                    LiveAccountingTabView(
                                        vouchers = liveSnapshot.vouchers,
                                        adjustments = liveSnapshot.adjustments,
                                        dualRoleParties = liveSnapshot.dualRoleParties,
                                        bn = bn,
                                        syncing = liveSyncing,
                                        onSyncCloud = if (liveSyncClient.isConfigured) {
                                            {
                                                scope.launch {
                                                    liveSyncing = true
                                                    try {
                                                        liveSyncClient.pushSnapshot(liveSnapshot)
                                                        val remote = liveSyncClient.pullSnapshot()
                                                        liveSnapshot = liveStore.mergeFromCloud(remote)
                                                        onShowToast(if (bn) "ক্লাউড সিঙ্ক সম্পন্ন হয়েছে" else "Live accounting synced")
                                                    } catch (e: Exception) {
                                                        onShowToast(e.message ?: if (bn) "ক্লাউড সিঙ্ক ব্যর্থ (আগে 008 মাইগ্রেশন চালান)" else "Cloud sync failed")
                                                    } finally {
                                                        liveSyncing = false
                                                    }
                                                }
                                            }
                                        } else null,
                                        onOpenNewVoucher = {
                                            editingLiveVoucher = null
                                            showLiveVoucherDialog = true
                                        },
                                        onEditVoucher = { v ->
                                            editingLiveVoucher = v
                                            showLiveVoucherDialog = true
                                        },
                                        onOpenNewAdjustment = { showTradeAdjustmentDialog = true },
                                        onToggleVoidVoucher = { v ->
                                            liveStore.setVoucherVoided(v.id, !v.voided)
                                            liveSnapshot = liveStore.loadSnapshot()
                                        },
                                        onPrintVoucher = { v ->
                                            TroyeeExportHelper.printLiveVoucher(context, companyInfo, v)
                                        },
                                        onDeleteAdjustment = { adj ->
                                            liveStore.deleteAdjustment(adj.id)
                                            liveSnapshot = liveStore.loadSnapshot()
                                        }
                                    )
                                }
                            }
                        }

                        if (canLoadMore) {
                            item(key = "archive_load_more") {
                                OutlinedButton(
                                    onClick = { scope.launch { loadTabData(reset = false) } },
                                    enabled = !loadingMore,
                                    shape = FirozaButtonShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("archive_load_more_btn")
                                ) {
                                    if (loadingMore) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(if (bn) "আরও দেখুন (${totalCount - loadedCount})" else "Load More (${totalCount - loadedCount})")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Invoice Detail Dialog (with View Voucher + PDF/Print)
    if (invoiceDialogTitle != null) {
        ArchiveInvoiceDetailDialog(
            title = invoiceDialogTitle.orEmpty(),
            subtitle = invoiceDialogSub,
            loading = invoiceDialogLoading,
            error = invoiceDialogError,
            items = invoiceDialogItems,
            bn = bn,
            onViewVoucher = invoiceDialogVoucherId?.takeIf { it.isNotBlank() }?.let { vid ->
                {
                    val sub = invoiceDialogSub
                    invoiceDialogTitle = null
                    openVoucherDialogById(vid, "Linked Voucher", sub)
                }
            },
            onPrint = {
                TroyeeExportHelper.printArchiveInvoice(
                    context = context,
                    company = companyInfo,
                    title = invoiceDialogTitle.orEmpty(),
                    subtitle = invoiceDialogSub,
                    items = invoiceDialogItems
                )
            },
            onDismiss = { invoiceDialogTitle = null }
        )
    }

    // Voucher Detail Dialog (with PDF/Print)
    if (voucherDialogTitle != null) {
        ArchiveVoucherDetailDialog(
            title = voucherDialogTitle.orEmpty(),
            subtitle = voucherDialogSub,
            loading = voucherDialogLoading,
            error = voucherDialogError,
            lines = voucherDialogLines,
            bn = bn,
            onPrint = {
                TroyeeExportHelper.printArchiveVoucher(
                    context = context,
                    company = companyInfo,
                    title = voucherDialogTitle.orEmpty(),
                    subtitle = voucherDialogSub,
                    lines = voucherDialogLines
                )
            },
            onDismiss = { voucherDialogTitle = null }
        )
    }

    // Cross-entity Drill-Down Dialogs
    if (custDrillName != null) {
        val unified = remember(custDrillName, custDrillMaster, custDrillSales, custDrillCashBook) {
            com.example.domain.UnifiedStatementBuilder.buildCustomerStatement(
                customerName = custDrillName.orEmpty(),
                customerMaster = custDrillMaster,
                salesInvoices = custDrillSales,
                cashBookEntries = custDrillCashBook,
                liveLedgerEntries = emptyList()
            )
        }
        CustomerHistoryDrilldownDialog(
            customerName = custDrillName.orEmpty(),
            summarySubtitle = custDrillSub,
            loading = custDrillLoading,
            error = custDrillError,
            salesInvoices = custDrillSales,
            receivables = custDrillReceivables,
            cashBookEntries = custDrillCashBook,
            unifiedStatement = unified,
            bn = bn,
            onOpenSalesInvoice = { inv ->
                custDrillName = null
                openSalesInvoiceDetail(inv)
            },
            onDismiss = { custDrillName = null }
        )
    }

    if (supDrillName != null) {
        SupplierHistoryDrilldownDialog(
            supplierName = supDrillName.orEmpty(),
            summarySubtitle = supDrillSub,
            loading = supDrillLoading,
            error = supDrillError,
            purchaseInvoices = supDrillPurchases,
            salesInvoicesAsParty = supDrillSales,
            bn = bn,
            onOpenPurchaseInvoice = { inv ->
                supDrillName = null
                openPurchaseInvoiceDetail(inv)
            },
            onOpenSalesInvoice = { inv ->
                supDrillName = null
                openSalesInvoiceDetail(inv)
            },
            onDismiss = { supDrillName = null }
        )
    }

    if (prodDrillName != null) {
        ProductMovementDrilldownDialog(
            productName = prodDrillName.orEmpty(),
            summarySubtitle = prodDrillSub,
            loading = prodDrillLoading,
            error = prodDrillError,
            salesLines = prodDrillSales,
            purchaseLines = prodDrillPurchases,
            bn = bn,
            onDismiss = { prodDrillName = null }
        )
    }

    if (showVoucherImportDialog && onBulkImportVouchersExcel != null) {
        VoucherExcelImportDialog(
            busy = busy,
            onDismiss = { showVoucherImportDialog = false },
            onConfirmImport = { lines ->
                onBulkImportVouchersExcel(lines) {
                    showVoucherImportDialog = false
                }
            },
            onShowToast = onShowToast
        )
    }

    if (showLiveVoucherDialog) {
        val ledgerPool = remember(ledgers, liveStore) {
            (liveStore.defaultLedgers + ledgers.map { it.name }).distinct()
        }
        val targetEdit = editingLiveVoucher
        LiveVoucherDialog(
            ledgerSuggestions = ledgerPool,
            bn = bn,
            initialVoucher = targetEdit,
            onDismiss = {
                showLiveVoucherDialog = false
                editingLiveVoucher = null
            },
            onSave = { vType, vDate, vNarration, vLines ->
                try {
                    val saved = if (targetEdit != null) {
                        liveStore.updateVoucher(targetEdit.id, vType, vDate, vNarration, vLines)
                    } else {
                        liveStore.addVoucher(vType, vDate, vNarration, vLines)
                    }
                    liveSnapshot = liveStore.loadSnapshot()
                    onShowToast(
                        if (targetEdit != null) {
                            if (bn) "ভাউচার #${saved.voucherNo} আপডেট হয়েছে" else "Updated voucher #${saved.voucherNo}"
                        } else {
                            if (bn) "ভাউচার #${saved.voucherNo} সেভ হয়েছে" else "Saved voucher #${saved.voucherNo}"
                        }
                    )
                    editingLiveVoucher = null
                    null
                } catch (e: Exception) {
                    e.message ?: "Invalid voucher"
                }
            }
        )
    }

    if (showTradeAdjustmentDialog) {
        val dualPool = remember(liveSnapshot.dualRoleParties) {
            liveSnapshot.dualRoleParties.map { it.partyName }.distinct()
        }
        TradeAdjustmentDialog(
            dualRoleSuggestions = dualPool,
            bn = bn,
            onDismiss = { showTradeAdjustmentDialog = false },
            onSave = { date, party, ref, role, bonus, less, contra, note ->
                try {
                    liveStore.addAdjustment(date, party, ref, role, bonus, less, contra, note)
                    liveSnapshot = liveStore.loadSnapshot()
                    onShowToast(if (bn) "এডজাস্টমেন্ট সেভ হয়েছে" else "Adjustment saved")
                    null
                } catch (e: Exception) {
                    e.message ?: "Invalid entry"
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchiveRowCard(
    title: String,
    subtitle: String,
    amountText: String,
    amountColor: Color,
    badge: String? = null,
    badges: List<Pair<String, Boolean>> = emptyList(),
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val semantic = LocalSemanticColors.current
    val resolvedBadges = remember(badge, badges) {
        if (badges.isNotEmpty()) badges else listOfNotNull(badge?.takeIf { it.isNotBlank() }?.let { it to false })
    }
    val cardMod = Modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    Card(
        modifier = cardMod,
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (highlight) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
            }
            if (resolvedBadges.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    resolvedBadges.forEach { (label, isWarning) ->
                        StatusPill(
                            text = label,
                            containerColor = if (isWarning) semantic.warningContainer else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (isWarning) semantic.warning else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }
    }
}
