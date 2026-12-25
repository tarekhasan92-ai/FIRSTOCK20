package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.SupabaseArchiveClient
import com.example.domain.ArchiveTab
import com.example.domain.TroyeeAccountGroupSummaryRow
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
import com.example.ui.components.ArchiveInvoiceDetailDialog
import com.example.ui.components.ArchiveVoucherDetailDialog
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.ReconciliationMetricCard
import com.example.ui.components.StatusPill
import com.example.ui.components.firozaFieldColors
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TroyeeArchiveScreen(
    archiveClient: SupabaseArchiveClient = remember { SupabaseArchiveClient() },
    onOpenSettings: () -> Unit = {}
) {
    val lang = LocalAppLang.current
    val bn = lang == AppLang.BN
    val semantic = LocalSemanticColors.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(ArchiveTab.OVERVIEW) }
    var searchQuery by remember { mutableStateOf("") }
    var ledgerModeGroupSummary by remember { mutableStateOf(false) }

    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var totalCount by remember { mutableIntStateOf(0) }
    var reloadNonce by remember { mutableIntStateOf(0) }

    // Per-tab cached state
    var companyInfo by remember { mutableStateOf<TroyeeCompanyInfo?>(null) }
    var reconRows by remember { mutableStateOf<List<TroyeeReconciliationRow>>(emptyList()) }
    var financialRows by remember { mutableStateOf<List<TroyeeFinancialReportLine>>(emptyList()) }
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

    // Drill-down dialogs
    var invoiceDialogTitle by remember { mutableStateOf<String?>(null) }
    var invoiceDialogSub by remember { mutableStateOf("") }
    var invoiceDialogLoading by remember { mutableStateOf(false) }
    var invoiceDialogError by remember { mutableStateOf<String?>(null) }
    var invoiceDialogItems by remember { mutableStateOf<List<TroyeeInvoiceItemRow>>(emptyList()) }

    var voucherDialogTitle by remember { mutableStateOf<String?>(null) }
    var voucherDialogSub by remember { mutableStateOf("") }
    var voucherDialogLoading by remember { mutableStateOf(false) }
    var voucherDialogError by remember { mutableStateOf<String?>(null) }
    var voucherDialogLines by remember { mutableStateOf<List<TroyeeVoucherLineRow>>(emptyList()) }

    val hasSearchBar = activeTab in setOf(
        ArchiveTab.SALES, ArchiveTab.PURCHASES, ArchiveTab.VOUCHERS,
        ArchiveTab.RECEIVABLES, ArchiveTab.CASH_BOOK, ArchiveTab.STOCK_SUMMARY,
        ArchiveTab.CUSTOMERS, ArchiveTab.SUPPLIERS, ArchiveTab.LEDGERS
    )

    suspend fun loadTabData(reset: Boolean) {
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
        } else {
            loadingMore = true
        }
        try {
            when (activeTab) {
                ArchiveTab.OVERVIEW -> {
                    val (c, rec, fin) = archiveClient.fetchOverview()
                    companyInfo = c
                    reconRows = rec
                    financialRows = fin
                    totalCount = rec.size
                }
                ArchiveTab.SALES -> {
                    val off = if (reset) 0 else salesInvoices.size
                    val page = archiveClient.fetchSalesInvoices(searchQuery, off, 50)
                    salesInvoices = if (reset) page.items else salesInvoices + page.items
                    totalCount = page.totalCount
                }
                ArchiveTab.PURCHASES -> {
                    val off = if (reset) 0 else purchaseInvoices.size
                    val page = archiveClient.fetchPurchaseInvoices(searchQuery, off, 50)
                    purchaseInvoices = if (reset) page.items else purchaseInvoices + page.items
                    totalCount = page.totalCount
                }
                ArchiveTab.VOUCHERS -> {
                    val off = if (reset) 0 else vouchers.size
                    val page = archiveClient.fetchVouchers(searchQuery, off, 50)
                    vouchers = if (reset) page.items else vouchers + page.items
                    totalCount = page.totalCount
                }
                ArchiveTab.RECEIVABLES -> {
                    val off = if (reset) 0 else receivables.size
                    val page = archiveClient.fetchReceivables(searchQuery, off, 50)
                    receivables = if (reset) page.items else receivables + page.items
                    totalCount = page.totalCount
                }
                ArchiveTab.CASH_BOOK -> {
                    val off = if (reset) 0 else cashBook.size
                    val page = archiveClient.fetchCashBook(searchQuery, off, 50)
                    cashBook = if (reset) page.items else cashBook + page.items
                    totalCount = page.totalCount
                }
                ArchiveTab.STOCK_SUMMARY -> {
                    val off = if (reset) 0 else stockSummary.size
                    val page = archiveClient.fetchStockSummary(searchQuery, off, 80)
                    stockSummary = if (reset) page.items else stockSummary + page.items
                    totalCount = page.totalCount
                }
                ArchiveTab.CUSTOMERS -> {
                    val off = if (reset) 0 else customers.size
                    val page = archiveClient.fetchCustomers(searchQuery, off, 80)
                    customers = if (reset) page.items else customers + page.items
                    totalCount = page.totalCount
                }
                ArchiveTab.SUPPLIERS -> {
                    val list = archiveClient.fetchSuppliers(searchQuery)
                    suppliers = list
                    totalCount = list.size
                }
                ArchiveTab.TRIAL_BALANCE -> {
                    val list = archiveClient.fetchTrialBalance()
                    trialBalance = list
                    totalCount = list.size
                }
                ArchiveTab.FINANCIALS -> {
                    val list = archiveClient.fetchFinancialReports()
                    financialRows = list
                    totalCount = list.size
                }
                ArchiveTab.LEDGERS -> {
                    if (ledgerModeGroupSummary) {
                        val off = if (reset) 0 else groupSummaries.size
                        val page = archiveClient.fetchAccountGroupSummary(searchQuery, off, 80)
                        groupSummaries = if (reset) page.items else groupSummaries + page.items
                        totalCount = page.totalCount
                    } else {
                        val off = if (reset) 0 else ledgers.size
                        val page = archiveClient.fetchLedgers(searchQuery, off, 80)
                        ledgers = if (reset) page.items else ledgers + page.items
                        totalCount = page.totalCount
                    }
                }
            }
        } catch (e: Exception) {
            errorMsg = e.message ?: if (bn) "সুপাবেজ থেকে ডাটা লোড ব্যর্থ হয়েছে" else "Failed to load data from Supabase"
        } finally {
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(activeTab, searchQuery, ledgerModeGroupSummary, reloadNonce) {
        if (searchQuery.isNotBlank()) delay(300L)
        loadTabData(reset = true)
    }

    val loadedCount = when (activeTab) {
        ArchiveTab.OVERVIEW -> reconRows.size
        ArchiveTab.SALES -> salesInvoices.size
        ArchiveTab.PURCHASES -> purchaseInvoices.size
        ArchiveTab.VOUCHERS -> vouchers.size
        ArchiveTab.RECEIVABLES -> receivables.size
        ArchiveTab.CASH_BOOK -> cashBook.size
        ArchiveTab.STOCK_SUMMARY -> stockSummary.size
        ArchiveTab.CUSTOMERS -> customers.size
        ArchiveTab.SUPPLIERS -> suppliers.size
        ArchiveTab.TRIAL_BALANCE -> trialBalance.size
        ArchiveTab.FINANCIALS -> financialRows.size
        ArchiveTab.LEDGERS -> if (ledgerModeGroupSummary) groupSummaries.size else ledgers.size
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
            // Header strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (bn) "ট্রয়ী ২.৪ সুপাবেজ আর্কাইভ" else "Troyee 2.4 Supabase Archive",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = companyInfo?.let { "${it.name}${it.address?.let { a -> " • $a" } ?: ""}" }
                            ?: if (bn) "মোট ২৮,৮৪৫টি মাইগ্রেটেড রেকর্ড সরাসরি ক্লাউড থেকে" else "All migrated records directly from Supabase",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    shape = FirozaFieldShape,
                    colors = firozaFieldColors(),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = {
                        Text(if (bn) "নাম, ভাউচার, বিল বা ইনভয়েস খুঁজুন" else "Search name, invoice, bill or voucher")
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).testTag("archive_search_input")
                )
            }

            if (archiveClient.isConfigured && !loading && errorMsg == null && totalCount > 0) {
                Text(
                    text = if (bn) "দেখানো হচ্ছে $loadedCount / $totalCount টি রেকর্ড" else "Showing $loadedCount of $totalCount records",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            when {
                !archiveClient.isConfigured -> {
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
                    EmptyStateBanner(
                        message = if (bn) "কোনো রেকর্ড পাওয়া যায়নি।" else "No records found."
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (activeTab) {
                            ArchiveTab.OVERVIEW -> {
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
                            ArchiveTab.SALES -> {
                                items(salesInvoices, key = { it.id }) { inv ->
                                    ArchiveRowCard(
                                        title = inv.partyName,
                                        subtitle = "#${inv.invoiceNo} · ${inv.invoiceDate ?: "-"} · ${inv.totalQty} pcs" +
                                            (if (inv.bonusQty > 0) " (+${inv.bonusQty} bonus)" else ""),
                                        amountText = Formatters.money(inv.totalAmount),
                                        amountColor = MaterialTheme.colorScheme.primary,
                                        badge = if (bn) "আইটেম দেখুন" else "Tap for items",
                                        onClick = {
                                            invoiceDialogTitle = "#${inv.invoiceNo}"
                                            invoiceDialogSub = "${inv.partyName} · ${inv.invoiceDate ?: "-"}"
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
                                    )
                                }
                            }
                            ArchiveTab.PURCHASES -> {
                                items(purchaseInvoices, key = { it.id }) { inv ->
                                    ArchiveRowCard(
                                        title = inv.partyName,
                                        subtitle = "#${inv.invoiceNo} · ${inv.invoiceDate ?: "-"} · ${inv.totalQty} pcs",
                                        amountText = Formatters.money(inv.totalAmount),
                                        amountColor = semantic.warning,
                                        badge = if (bn) "আইটেম দেখুন" else "Tap for items",
                                        onClick = {
                                            invoiceDialogTitle = "#${inv.invoiceNo}"
                                            invoiceDialogSub = "${inv.partyName} · ${inv.invoiceDate ?: "-"}"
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
                                    )
                                }
                            }
                            ArchiveTab.VOUCHERS -> {
                                items(vouchers, key = { it.id }) { v ->
                                    ArchiveRowCard(
                                        title = "${v.voucherType} #${v.voucherNo}",
                                        subtitle = "${v.voucherDate ?: "-"}${v.narration?.let { " · $it" } ?: ""}",
                                        amountText = Formatters.money(v.totalAmount),
                                        amountColor = MaterialTheme.colorScheme.primary,
                                        badge = v.reportSection,
                                        onClick = {
                                            voucherDialogTitle = "${v.voucherType} #${v.voucherNo}"
                                            voucherDialogSub = v.voucherDate ?: "-"
                                            voucherDialogLoading = true
                                            voucherDialogError = null
                                            voucherDialogLines = emptyList()
                                            scope.launch {
                                                try {
                                                    voucherDialogLines = archiveClient.fetchVoucherLines(v.id)
                                                } catch (e: Exception) {
                                                    voucherDialogError = e.message
                                                } finally {
                                                    voucherDialogLoading = false
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            ArchiveTab.RECEIVABLES -> {
                                items(receivables, key = { it.id }) { r ->
                                    val amt = if (r.debit > 0.0) "Dr ${Formatters.money(r.debit)}" else "Cr ${Formatters.money(r.credit)}"
                                    val col = if (r.debit > 0.0) MaterialTheme.colorScheme.error else semantic.success
                                    ArchiveRowCard(
                                        title = r.partyName,
                                        subtitle = listOfNotNull(
                                            r.billDate,
                                            r.billNo?.let { "Bill #$it" },
                                            r.voucherNo?.let { "V #$it" },
                                            r.overdueDays?.let { "${it}d" }
                                        ).joinToString(" · "),
                                        amountText = amt,
                                        amountColor = col,
                                        badge = r.balanceAmount?.let { "${Formatters.money(it)} ${r.balanceType ?: ""}".trim() }
                                    )
                                }
                            }
                            ArchiveTab.CASH_BOOK -> {
                                items(cashBook, key = { it.id }) { c ->
                                    val isIn = c.debit > 0.0
                                    ArchiveRowCard(
                                        title = c.particularName ?: c.accountName,
                                        subtitle = listOfNotNull(c.entryDate, c.voucherType, c.voucherNo?.let { "#$it" }).joinToString(" · "),
                                        amountText = "${if (isIn) "Dr " else "Cr "}${Formatters.money(if (isIn) c.debit else c.credit)}",
                                        amountColor = if (isIn) semantic.success else MaterialTheme.colorScheme.error,
                                        badge = c.accountName
                                    )
                                }
                            }
                            ArchiveTab.STOCK_SUMMARY -> {
                                items(stockSummary, key = { it.id }) { s ->
                                    ArchiveRowCard(
                                        title = s.productName,
                                        subtitle = "${s.productGroup ?: "-"} · Op: ${s.openingQty} | In: ${s.inwardQty} | Out: ${s.outwardQty} | Cl: ${s.closingQty} ${s.unit ?: "pcs"}",
                                        amountText = Formatters.money(s.closingValue),
                                        amountColor = if (s.closingQty > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        badge = if (s.closingRate > 0.0) "Rate: ${Formatters.money(s.closingRate)}" else null
                                    )
                                }
                            }
                            ArchiveTab.CUSTOMERS -> {
                                items(customers, key = { it.id }) { c ->
                                    val isCr = c.closingCredit > 0.0
                                    val netAmt = if (isCr) c.closingCredit else c.closingDebit
                                    ArchiveRowCard(
                                        title = c.name,
                                        subtitle = listOfNotNull(c.mobile ?: c.phone, c.address, c.accountGroup).joinToString(" • ").ifBlank { "-" },
                                        amountText = if (netAmt > 0.0) "${Formatters.money(netAmt)} ${if (isCr) "Cr" else "Dr"}" else Formatters.money(0.0),
                                        amountColor = if (isCr) semantic.success else if (c.closingDebit > 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                        badge = "Op: ${Formatters.money(c.openingBalance)}"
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
                                        badge = s.accountGroup
                                    )
                                }
                            }
                            ArchiveTab.TRIAL_BALANCE -> {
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
                                items(financialRows, key = { it.id }) { f ->
                                    ArchiveRowCard(
                                        title = f.lineName,
                                        subtitle = listOfNotNull(f.reportName, f.section, f.side).joinToString(" · "),
                                        amountText = f.amount?.let { Formatters.money(it) } ?: "-",
                                        amountColor = if (f.isTotal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        highlight = f.isTotal
                                    )
                                }
                            }
                            ArchiveTab.LEDGERS -> {
                                if (ledgerModeGroupSummary) {
                                    items(groupSummaries, key = { it.id }) { g ->
                                        val isDr = g.closingDebit >= g.closingCredit
                                        val amt = if (isDr) g.closingDebit else g.closingCredit
                                        ArchiveRowCard(
                                            title = g.ledgerName,
                                            subtitle = "${g.accountGroup} · Tx Dr: ${Formatters.money(g.transactionDebit)} | Cr: ${Formatters.money(g.transactionCredit)}",
                                            amountText = "${Formatters.money(amt)} ${if (isDr) "Dr" else "Cr"}",
                                            amountColor = if (isDr) MaterialTheme.colorScheme.primary else semantic.success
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

    if (invoiceDialogTitle != null) {
        ArchiveInvoiceDetailDialog(
            title = invoiceDialogTitle.orEmpty(),
            subtitle = invoiceDialogSub,
            loading = invoiceDialogLoading,
            error = invoiceDialogError,
            items = invoiceDialogItems,
            bn = bn,
            onDismiss = { invoiceDialogTitle = null }
        )
    }

    if (voucherDialogTitle != null) {
        ArchiveVoucherDetailDialog(
            title = voucherDialogTitle.orEmpty(),
            subtitle = voucherDialogSub,
            loading = voucherDialogLoading,
            error = voucherDialogError,
            lines = voucherDialogLines,
            bn = bn,
            onDismiss = { voucherDialogTitle = null }
        )
    }
}

@Composable
private fun ArchiveRowCard(
    title: String,
    subtitle: String,
    amountText: String,
    amountColor: androidx.compose.ui.graphics.Color,
    badge: String? = null,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null
) {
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
            if (!badge.isNullOrBlank()) {
                StatusPill(
                    text = badge,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }
}
