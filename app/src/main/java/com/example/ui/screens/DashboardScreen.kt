package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.BusinessInfo
import com.example.domain.CloudSyncStatus
import com.example.domain.CurrentUser
import com.example.domain.DashboardInsights
import com.example.domain.DealerRiskRow
import com.example.domain.RetailerNavSection
import com.example.domain.SalesmanDashboardRow
import com.example.domain.SalesmanSummaryData
import com.example.domain.SrBrandSalesAnalyticsRow
import com.example.domain.SrDailyTaskSummary
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.DealerRiskSection
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.SalesmanSummaryView
import com.example.ui.components.SrBrandSalesAnalyticsCard
import com.example.ui.components.StatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SupabaseSyncMonitorCard
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import com.example.util.PrintAndExport

private data class KpiTileSpec(
    val label: String,
    val value: String,
    val subtext: String? = null,
    val highlightColor: Color? = null,
    val icon: ImageVector? = null,
    val onClick: (() -> Unit)? = null
)

private data class QuickActionTileSpec(
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector,
    val accentColor: Color,
    val containerColor: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    user: CurrentUser,
    businessInfo: BusinessInfo,
    insights: DashboardInsights?,
    salesmanRows: List<SalesmanDashboardRow>,
    selfSummary: SalesmanSummaryData?,
    dealerRisks: List<DealerRiskRow>,
    cloudSyncStatus: CloudSyncStatus = CloudSyncStatus(),
    srBrandAnalytics: List<SrBrandSalesAnalyticsRow> = emptyList(),
    srDailyTasks: SrDailyTaskSummary? = null,
    busy: Boolean,
    onAssessRisk: () -> Unit,
    onSetDealerBlock: (String, Boolean) -> Unit,
    onNavigateToProducts: (lowOnly: Boolean, openReceive: Boolean) -> Unit,
    onNavigateToStockIssue: () -> Unit,
    onNavigateToSales: (retailerId: String?) -> Unit,
    onNavigateToRetailers: (retailerId: String?, dueOnly: Boolean, section: RetailerNavSection) -> Unit,
    onNavigateToSalesmen: () -> Unit,
    onNavigateToSettlement: (salesmanId: String?) -> Unit,
    onNavigateToSupplierDues: () -> Unit,
    onNavigateToExpenses: () -> Unit = {},
    onNavigateToUserAccess: () -> Unit = {},
    onNavigateToArchive: () -> Unit = {},
    onOpenImeiTracker: () -> Unit = {},
    onSyncCloudNow: () -> Unit = {},
    onVerifyCloudTables: () -> Unit = {},
    onOpenSyncSettings: () -> Unit = {},
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current
    val bn = lang == AppLang.BN

    val csvHeaders = listOf(str(StrKey.salesmen), str(StrKey.sales), str(StrKey.deposited), str(StrKey.cashInHand))
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = PrintAndExport.buildCsvBytes(
                headers = csvHeaders,
                rows = salesmanRows.map {
                    listOf(it.fullName, it.salesTotal.toString(), it.deposited.toString(), it.cashInHand.toString())
                }
            )
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
    }

    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val innerWidth = (maxWidth - 64.dp).coerceAtLeast(200.dp)
        val kpiColumns = when {
            innerWidth >= 780.dp * fontScale -> 4
            innerWidth >= 500.dp * fontScale -> 3
            innerWidth >= 280.dp * fontScale -> 2
            else -> 1
        }
        val actionColumns = when {
            innerWidth >= 780.dp * fontScale -> 4
            innerWidth >= 520.dp * fontScale -> 3
            innerWidth >= 280.dp * fontScale -> 2
            else -> 1
        }
        val tileWidth = (innerWidth - (8.dp * (actionColumns - 1))) / actionColumns
        val compactQuickTile = tileWidth < (210.dp * fontScale)

        val primaryColor = MaterialTheme.colorScheme.primary
        val primaryBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.68f)
        val secondaryColor = MaterialTheme.colorScheme.onSecondaryContainer
        val secondaryBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f)
        val tertiaryColor = MaterialTheme.colorScheme.tertiary
        val tertiaryBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.68f)
        val errorColor = MaterialTheme.colorScheme.error
        val errorBg = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.58f)

        val quickTiles = buildList {
            if (user.isAdmin) {
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.newSale),
                        subtitle = if (bn) "POS বিক্রয়" else "Create sale",
                        icon = Icons.Default.PointOfSale,
                        accentColor = primaryColor,
                        containerColor = primaryBg,
                        testTag = "dash_action_new_sale",
                        onClick = { onNavigateToSales(null) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.stockIssue),
                        subtitle = if (bn) "SR-কে মাল দিন" else "Issue to SR",
                        icon = Icons.Default.LocalShipping,
                        accentColor = secondaryColor,
                        containerColor = secondaryBg,
                        testTag = "dash_action_stock_issue",
                        onClick = onNavigateToStockIssue
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.receiveStock),
                        subtitle = if (bn) "নতুন ক্রয়/স্টক" else "Purchase stock",
                        icon = Icons.Default.Inventory,
                        accentColor = semantic.success,
                        containerColor = semantic.successContainer.copy(alpha = 0.55f),
                        testTag = "dash_action_receive_stock",
                        onClick = { onNavigateToProducts(false, true) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.products),
                        subtitle = insights?.warehouseQty?.let {
                            if (bn) "গুদাম: $it পিস" else "Stock: $it pcs"
                        },
                        icon = Icons.Default.Inventory2,
                        accentColor = tertiaryColor,
                        containerColor = tertiaryBg,
                        testTag = "dash_action_products",
                        onClick = { onNavigateToProducts(false, false) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.collectDueAction),
                        subtitle = if (bn) "দ্রুত বাকি আদায়" else "Quick collect",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = semantic.success,
                        containerColor = semantic.successContainer.copy(alpha = 0.55f),
                        testTag = "dash_action_collect_due",
                        onClick = { onNavigateToRetailers(null, true, RetailerNavSection.QUICK_COLLECT) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.customerDueListAction),
                        subtitle = insights?.let { Formatters.money(it.retailerDue) },
                        icon = Icons.Default.Storefront,
                        accentColor = errorColor,
                        containerColor = errorBg,
                        testTag = "dash_action_due_list",
                        onClick = { onNavigateToRetailers(null, true, RetailerNavSection.DUE_LIST) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.supplierDues),
                        subtitle = if (bn) "সাপ্লায়ার পেমেন্ট" else "Supplier ledger",
                        icon = Icons.Default.ReceiptLong,
                        accentColor = semantic.warning,
                        containerColor = semantic.warningContainer.copy(alpha = 0.55f),
                        testTag = "dash_action_supplier_dues",
                        onClick = onNavigateToSupplierDues
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.settlement),
                        subtitle = insights?.let { Formatters.money(it.cashInHand) },
                        icon = Icons.Default.TaskAlt,
                        accentColor = primaryColor,
                        containerColor = primaryBg,
                        testTag = "dash_action_settlement",
                        onClick = { onNavigateToSettlement(null) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.salesmen),
                        subtitle = insights?.let {
                            if (bn) "সক্রিয়: ${it.activeSalesmen}" else "Active: ${it.activeSalesmen}"
                        },
                        icon = Icons.Default.Group,
                        accentColor = secondaryColor,
                        containerColor = secondaryBg,
                        testTag = "dash_action_salesmen",
                        onClick = onNavigateToSalesmen
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.expenses),
                        subtitle = insights?.let { Formatters.money(it.monthExpenses) },
                        icon = Icons.Default.Receipt,
                        accentColor = semantic.warning,
                        containerColor = semantic.warningContainer.copy(alpha = 0.55f),
                        testTag = "dash_action_expenses",
                        onClick = onNavigateToExpenses
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.imeiTracker),
                        subtitle = if (bn) "স্ক্যান ও চেক" else "Scan & trace",
                        icon = Icons.Default.QrCodeScanner,
                        accentColor = tertiaryColor,
                        containerColor = tertiaryBg,
                        testTag = "dash_action_imei_tracker",
                        onClick = onOpenImeiTracker
                    )
                )
                if (user.isSuperOrOwner) {
                    add(
                        QuickActionTileSpec(
                            title = str(StrKey.userAccess),
                            subtitle = if (bn) "রোল ও অনুমতি" else "Roles & perms",
                            icon = Icons.Default.ManageAccounts,
                            accentColor = primaryColor,
                            containerColor = primaryBg,
                            testTag = "dash_action_user_access",
                            onClick = onNavigateToUserAccess
                        )
                    )
                }
                add(
                    QuickActionTileSpec(
                        title = if (bn) "হিসাব ও লেজার" else "Accounts & Ledger",
                        subtitle = if (bn) "পূর্ণ লেনদেন ও আর্থিক রিপোর্ট" else "Full ledger & financial reports",
                        icon = Icons.Default.Assessment,
                        accentColor = secondaryColor,
                        containerColor = secondaryBg,
                        testTag = "dash_action_troyee_archive",
                        onClick = onNavigateToArchive
                    )
                )
            } else {
                if (user.permissions.sales) {
                    add(
                        QuickActionTileSpec(
                            title = str(StrKey.sellProductAction),
                            subtitle = insights?.let {
                                if (bn) "হাতে মাল: ${it.heldQty} পিস" else "In hand: ${it.heldQty} pcs"
                            },
                            icon = Icons.Default.PointOfSale,
                            accentColor = primaryColor,
                            containerColor = primaryBg,
                            testTag = "sr_action_sell_product",
                            onClick = { onNavigateToSales(null) }
                        )
                    )
                }
                if (user.permissions.collectPayment) {
                    add(
                        QuickActionTileSpec(
                            title = str(StrKey.collectDueAction),
                            subtitle = srDailyTasks?.let {
                                if (bn) "বাকি কাস্টমার: ${it.pendingCustomers.size} জন"
                                else "Due left: ${it.pendingCustomers.size}"
                            },
                            icon = Icons.Default.AccountBalanceWallet,
                            accentColor = semantic.success,
                            containerColor = semantic.successContainer.copy(alpha = 0.55f),
                            testTag = "sr_action_collect_due",
                            onClick = { onNavigateToRetailers(null, true, RetailerNavSection.QUICK_COLLECT) }
                        )
                    )
                }
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.customerDueListAction),
                        subtitle = insights?.let { Formatters.money(it.retailerDue) },
                        icon = Icons.Default.Storefront,
                        accentColor = errorColor,
                        containerColor = errorBg,
                        testTag = "sr_action_due_list",
                        onClick = { onNavigateToRetailers(null, true, RetailerNavSection.DUE_LIST) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.dueReportsAction),
                        subtitle = if (bn) "ক্লোজিং শিট" else "Closing sheet",
                        icon = Icons.Default.Assessment,
                        accentColor = secondaryColor,
                        containerColor = secondaryBg,
                        testTag = "sr_action_due_reports",
                        onClick = { onNavigateToRetailers(null, false, RetailerNavSection.CLOSING_SHEET) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.myStockCashAction),
                        subtitle = insights?.let {
                            if (bn) "নগদ: ${Formatters.money(it.cashInHand)}"
                            else "Cash: ${Formatters.money(it.cashInHand)}"
                        },
                        icon = Icons.Default.LocalShipping,
                        accentColor = semantic.warning,
                        containerColor = semantic.warningContainer.copy(alpha = 0.55f),
                        testTag = "sr_action_settlement",
                        onClick = { onNavigateToSettlement(user.id) }
                    )
                )
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.dailyExpenseAction),
                        subtitle = insights?.let { Formatters.money(it.monthExpenses) },
                        icon = Icons.Default.Receipt,
                        accentColor = tertiaryColor,
                        containerColor = tertiaryBg,
                        testTag = "sr_action_expenses",
                        onClick = onNavigateToExpenses
                    )
                )
                if (user.permissions.retailerManage) {
                    add(
                        QuickActionTileSpec(
                            title = str(StrKey.addRetailerAction),
                            subtitle = if (bn) "নতুন দোকান" else "New shop",
                            icon = Icons.Default.PersonAdd,
                            accentColor = primaryColor,
                            containerColor = primaryBg,
                            testTag = "sr_action_add_retailer",
                            onClick = { onNavigateToRetailers(null, false, RetailerNavSection.ADD_RETAILER) }
                        )
                    )
                }
                add(
                    QuickActionTileSpec(
                        title = str(StrKey.imeiTracker),
                        subtitle = if (bn) "স্ক্যান ও চেক" else "Scan & trace",
                        icon = Icons.Default.QrCodeScanner,
                        accentColor = secondaryColor,
                        containerColor = secondaryBg,
                        testTag = "sr_action_imei_tracker",
                        onClick = onOpenImeiTracker
                    )
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "quick_actions") {
                Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                    FirozaSectionCard(
                        title = str(StrKey.quickActions),
                        subtitle = if (user.isAdmin) {
                            if (bn) "দৈনিক প্রয়োজনীয় কাজসমূহ ১ ক্লিকে" else "One-tap admin shortcuts"
                        } else {
                            if (bn) "১ ক্লিকে বিক্রি, আদায় ও তালিকা দেখুন" else "One-tap daily SR shortcuts"
                        },
                        collapsible = true,
                        initialExpanded = true,
                        toggleTestTag = "dashboard_quick_actions_toggle"
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            quickTiles.chunked(actionColumns).forEach { rowTiles ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowTiles.forEach { tile ->
                                        DashboardQuickActionTile(
                                            spec = tile,
                                            compactLayout = compactQuickTile,
                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                        )
                                    }
                                    repeat(actionColumns - rowTiles.size) {
                                        Spacer(Modifier.weight(1f).fillMaxHeight())
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!user.isAdmin && srDailyTasks != null) {
                item(key = "sr_daily_tasks") {
                    Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        SrDailyPendingTasksCard(
                            user = user,
                            summary = srDailyTasks,
                            onCollectCustomer = { retailerId ->
                                onNavigateToRetailers(retailerId, false, RetailerNavSection.QUICK_COLLECT)
                            },
                            onSellToCustomer = { retailerId ->
                                onNavigateToSales(retailerId)
                            },
                            onOpenDueList = {
                                onNavigateToRetailers(null, true, RetailerNavSection.DUE_LIST)
                            },
                            onOpenSettlement = {
                                onNavigateToSettlement(user.id)
                            }
                        )
                    }
                }
            }

            if (insights == null) {
                item(key = "loading") {
                    Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        EmptyStateBanner(message = str(StrKey.loading))
                    }
                }
                return@LazyColumn
            }

            item(key = "kpi_grid") {
                val errorColor = MaterialTheme.colorScheme.error
                val baseKpis = buildList {
                    add(
                        KpiTileSpec(
                            label = str(StrKey.todaySales),
                            value = Formatters.money(insights.todaySales),
                            icon = Icons.Default.TrendingUp,
                            onClick = { onNavigateToSales(null) }
                        )
                    )
                    add(
                        KpiTileSpec(
                            label = str(StrKey.monthSales),
                            value = Formatters.money(insights.monthSales),
                            onClick = { onNavigateToSales(null) }
                        )
                    )
                    add(
                        KpiTileSpec(
                            label = str(StrKey.totalCollected),
                            value = Formatters.money(insights.collected),
                            highlightColor = semantic.success,
                            onClick = { onNavigateToRetailers(null, false, RetailerNavSection.DEFAULT) }
                        )
                    )
                    add(
                        KpiTileSpec(
                            label = str(StrKey.cashInHand),
                            value = Formatters.money(insights.cashInHand),
                            highlightColor = if (insights.cashInHand > 0.01) semantic.warning else semantic.success,
                            icon = Icons.Default.AccountBalanceWallet,
                            onClick = { onNavigateToSettlement(null) }
                        )
                    )
                    add(
                        KpiTileSpec(
                            label = str(StrKey.retailerDue),
                            value = Formatters.money(insights.retailerDue),
                            subtext = if (insights.openingDueTotal > 0.005 || insights.customerAdvanceTotal > 0.005) {
                                buildString {
                                    if (insights.openingDueTotal > 0.005) {
                                        append(if (bn) "ওপেনিং: " else "Opening: ")
                                        append(Formatters.money(insights.openingDueTotal))
                                    }
                                    if (insights.customerAdvanceTotal > 0.005) {
                                        if (isNotEmpty()) append(" • ")
                                        append(if (bn) "অগ্রিম: -" else "Cr: -")
                                        append(Formatters.money(insights.customerAdvanceTotal))
                                    }
                                }
                            } else null,
                            highlightColor = if (insights.retailerDue > 0.01) errorColor else null,
                            onClick = { onNavigateToRetailers(null, true, RetailerNavSection.DUE_LIST) }
                        )
                    )
                    add(
                        KpiTileSpec(
                            label = str(StrKey.knownGrossProfit),
                            value = Formatters.money(insights.knownGrossProfit),
                            subtext = if (insights.unknownCostSoldQty > 0) "${str(StrKey.unknownCostSold)}: ${insights.unknownCostSoldQty}" else null,
                            highlightColor = semantic.success,
                            onClick = { onNavigateToProducts(false, false) }
                        )
                    )
                    add(
                        KpiTileSpec(
                            label = str(StrKey.monthExpenses),
                            value = Formatters.money(insights.monthExpenses),
                            subtext = "${str(StrKey.totalExpenses)}: ${Formatters.money(insights.totalExpenses)}",
                            highlightColor = semantic.warning,
                            icon = Icons.Default.Receipt,
                            onClick = onNavigateToExpenses
                        )
                    )
                    if (user.isAdmin) {
                        add(
                            KpiTileSpec(
                                label = str(StrKey.netProfit),
                                value = Formatters.money(insights.netProfit),
                                highlightColor = if (insights.netProfit >= 0.0) semantic.success else errorColor,
                                icon = Icons.Default.TrendingUp,
                                onClick = onNavigateToExpenses
                            )
                        )
                        add(
                            KpiTileSpec(
                                label = str(StrKey.warehouseStock),
                                value = "${insights.warehouseQty ?: 0}",
                                subtext = "${str(StrKey.warehouseValue)}: ${Formatters.money(insights.warehouseValue)}",
                                icon = Icons.Default.Inventory,
                                onClick = { onNavigateToProducts(false, false) }
                            )
                        )
                        add(
                            KpiTileSpec(
                                label = str(StrKey.inHand),
                                value = "${insights.heldQty}",
                                subtext = "${str(StrKey.goodsValue)}: ${Formatters.money(insights.heldValue)}",
                                onClick = onNavigateToStockIssue
                            )
                        )
                        add(
                            KpiTileSpec(
                                label = str(StrKey.retailerCount),
                                value = "${insights.retailerCount}",
                                onClick = { onNavigateToRetailers(null, false, RetailerNavSection.DEFAULT) }
                            )
                        )
                        add(
                            KpiTileSpec(
                                label = str(StrKey.activeSalesmen),
                                value = "${insights.activeSalesmen}",
                                subtext = "${str(StrKey.invoiceCount)}: ${insights.invoiceCount}",
                                icon = Icons.Default.Group,
                                onClick = onNavigateToSalesmen
                            )
                        )
                    }
                }

                Box(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                    FirozaSectionCard(
                        title = str(StrKey.dashboard),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        collapsible = true,
                        initialExpanded = true,
                        toggleTestTag = "dashboard_kpi_toggle"
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            baseKpis.chunked(kpiColumns).forEach { rowSpecs ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowSpecs.forEach { spec ->
                                        StatCard(
                                            label = spec.label,
                                            value = spec.value,
                                            subtext = spec.subtext,
                                            highlightColor = spec.highlightColor,
                                            icon = spec.icon,
                                            onClick = spec.onClick,
                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                        )
                                    }
                                    repeat(kpiColumns - rowSpecs.size) {
                                        Spacer(Modifier.weight(1f).fillMaxHeight())
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "overdue_section") {
                Column(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                    FirozaSectionCard(
                        title = "${str(StrKey.overdueRetailers)} (${insights.overdueDaysThreshold} ${str(StrKey.days)}+)",
                        collapsible = true,
                        initialExpanded = true,
                        toggleTestTag = "dashboard_overdue_toggle",
                        headerAction = if (insights.overdue.isNotEmpty()) {
                            {
                                OutlinedButton(
                                    onClick = {
                                        PrintAndExport.printOverdueRetailers(context, lang, businessInfo, insights.overdue)
                                    },
                                    shape = FirozaButtonShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("dashboard_print_overdue_btn")
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = str(StrKey.pdfExport),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else null
                    ) {
                        if (insights.overdue.isEmpty()) {
                            Text(
                                text = str(StrKey.noOverdue),
                                style = MaterialTheme.typography.bodyMedium,
                                color = semantic.success
                            )
                        } else {
                            Text(
                                text = "${str(StrKey.overdueBalance)}: ${Formatters.money(insights.overdueTotal)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                insights.overdue.forEachIndexed { idx, r ->
                                    if (idx > 0) HorizontalDivider()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onNavigateToRetailers(r.id, false, RetailerNavSection.DEFAULT) }
                                            .padding(vertical = 6.dp, horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(r.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                                            val sub = listOfNotNull(r.salesmanName, r.phone).joinToString(" • ")
                                            if (sub.isNotBlank()) {
                                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                Formatters.money(r.overdueAmount),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                            Text(
                                                "${r.ageDays} ${str(StrKey.days)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                PrintAndExport.shareOverdueReminder(
                                                    context = context,
                                                    lang = lang,
                                                    business = businessInfo,
                                                    retailerName = r.name,
                                                    phone = r.phone,
                                                    totalDue = r.totalDue,
                                                    overdueAmount = r.overdueAmount,
                                                    ageDays = r.ageDays
                                                )
                                            },
                                            modifier = Modifier.testTag("dashboard_overdue_share_${r.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Share,
                                                contentDescription = str(StrKey.shareDueReminder),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = str(StrKey.retailers),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            TextButton(onClick = { onNavigateToRetailers(null, true, RetailerNavSection.DUE_LIST) }) {
                                Text(str(StrKey.retailers))
                            }
                        }
                    }
                }
            }

            if (user.isAdmin && insights.lowStock.isNotEmpty()) {
                item(key = "low_stock_alert") {
                    Column(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        FirozaSectionCard(
                            title = str(StrKey.lowStockAlert),
                            containerColor = semantic.warningContainer.copy(alpha = 0.45f),
                            collapsible = true,
                            initialExpanded = true,
                            toggleTestTag = "dashboard_low_stock_toggle"
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                insights.lowStock.forEach { p ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onNavigateToProducts(true, false) }
                                            .padding(vertical = 4.dp, horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(
                                                Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = semantic.warning,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "${p.name}${if (!p.model.isNullOrBlank()) " (${p.model})" else ""}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        StatusPill(
                                            text = "${p.qty} / ${p.lowStockThreshold}",
                                            containerColor = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                TextButton(onClick = { onNavigateToProducts(true, false) }) {
                                    Text(str(StrKey.products))
                                }
                            }
                        }
                    }
                }
            }

            if (user.isAdmin) {
                item(key = "supabase_sync_monitor") {
                    Column(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        SupabaseSyncMonitorCard(
                            status = cloudSyncStatus,
                            busy = busy,
                            onSyncNow = onSyncCloudNow,
                            onVerifyTables = onVerifyCloudTables,
                            onOpenSyncSettings = onOpenSyncSettings
                        )
                    }
                }

                item(key = "sr_brand_analytics") {
                    Column(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        SrBrandSalesAnalyticsCard(rows = srBrandAnalytics)
                    }
                }

                item(key = "dealer_risk") {
                    Column(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        DealerRiskSection(
                            risks = dealerRisks,
                            businessInfo = businessInfo,
                            busy = busy,
                            onAssessRisk = onAssessRisk,
                            onSetBlock = onSetDealerBlock,
                            onOpenRetailers = { retId -> onNavigateToRetailers(retId, false, RetailerNavSection.DEFAULT) }
                        )
                    }
                }

                item(key = "salesmen_summary") {
                    Column(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        FirozaSectionCard(
                            title = str(StrKey.salesmen),
                            collapsible = true,
                            initialExpanded = true,
                            toggleTestTag = "dashboard_salesmen_toggle",
                            headerAction = {
                                OutlinedButton(
                                    onClick = { exportCsvLauncher.launch("firoza_salesmen_summary.csv") },
                                    shape = FirozaButtonShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("dashboard_export_salesmen_btn")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = str(StrKey.export),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        ) {
                            if (salesmanRows.isEmpty()) {
                                EmptyStateBanner(message = str(StrKey.noData))
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    salesmanRows.forEach { s ->
                                        Card(
                                            shape = FirozaCardShape,
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(FirozaCardShape)
                                                .clickable { onNavigateToSettlement(s.salesmanId) }
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(s.fullName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        "${str(StrKey.sales)}: ${Formatters.money(s.salesTotal)} • ${str(StrKey.deposited)}: ${Formatters.money(s.deposited)}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(str(StrKey.cashInHand), style = MaterialTheme.typography.labelSmall)
                                                    Text(
                                                        Formatters.money(s.cashInHand),
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (s.cashInHand > 0.01) semantic.warning else semantic.success
                                                    )
                                                }
                                                Icon(
                                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = str(StrKey.settlement),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    TextButton(onClick = { onNavigateToSettlement(null) }) {
                                        Text(str(StrKey.settlement))
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (selfSummary != null) {
                item(key = "self_summary") {
                    Column(modifier = Modifier.widthIn(max = 1120.dp).fillMaxWidth()) {
                        SalesmanSummaryView(summary = selfSummary)
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun DashboardQuickActionTile(
    spec: QuickActionTileSpec,
    compactLayout: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = spec.onClick,
        shape = FirozaCardShape,
        color = spec.containerColor,
        border = BorderStroke(1.dp, spec.accentColor.copy(alpha = 0.28f)),
        modifier = modifier
            .heightIn(min = 68.dp)
            .minimumInteractiveComponentSize()
            .testTag(spec.testTag)
    ) {
        if (compactLayout) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = spec.accentColor.copy(alpha = 0.16f)
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = spec.title,
                            tint = spec.accentColor,
                            modifier = Modifier.padding(8.dp).size(20.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = spec.accentColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall.copy(lineHeight = 19.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!spec.subtitle.isNullOrBlank()) {
                        Text(
                            text = spec.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = spec.accentColor.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.title,
                        tint = spec.accentColor,
                        modifier = Modifier.padding(8.dp).size(20.dp)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.labelLarge.copy(lineHeight = 19.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!spec.subtitle.isNullOrBlank()) {
                        Text(
                            text = spec.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = spec.accentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SrDailyPendingTasksCard(
    user: CurrentUser,
    summary: SrDailyTaskSummary,
    onCollectCustomer: (retailerId: String) -> Unit,
    onSellToCustomer: (retailerId: String) -> Unit,
    onOpenDueList: () -> Unit,
    onOpenSettlement: () -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLang.current
    val semantic = LocalSemanticColors.current
    val bn = lang == AppLang.BN

    var showAllPendingCustomers by remember { mutableStateOf(false) }
    var showCompletedToday by remember { mutableStateOf(false) }

    val pendingCount = summary.totalPendingCount
    val doneCount = summary.completedTodayCount
    val totalWork = summary.totalWorkCount

    val badgeText = if (pendingCount > 0) {
        if (bn) "${pendingCount}${str(StrKey.tasksRemainingBadge)}"
        else "$pendingCount ${str(StrKey.tasksRemainingBadge)}"
    } else {
        if (bn) "সব সম্পন্ন ✓" else "All Done ✓"
    }

    FirozaSectionCard(
        title = str(StrKey.dailyPendingTasks),
        subtitle = if (bn) {
            "সম্পন্ন: ${doneCount}টি · আজ আদায়: ${Formatters.money(summary.todayCollectedTotal)}"
        } else {
            "Done today: $doneCount · Collected: ${Formatters.money(summary.todayCollectedTotal)}"
        },
        containerColor = if (pendingCount > 0) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            semantic.successContainer.copy(alpha = 0.42f)
        },
        headerAction = {
            StatusPill(
                text = badgeText,
                containerColor = if (pendingCount > 0) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    semantic.successContainer
                },
                contentColor = if (pendingCount > 0) {
                    MaterialTheme.colorScheme.error
                } else {
                    semantic.success
                }
            )
        },
        collapsible = true,
        initialExpanded = true,
        toggleTestTag = "sr_daily_tasks_toggle"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (totalWork > 0) {
                val progress = (doneCount.toFloat() / totalWork.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (pendingCount == 0) semantic.success else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (bn) "$doneCount / $totalWork টি কাজ সম্পন্ন" else "$doneCount of $totalWork tasks done",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (summary.totalCustomerDue > 0.01) {
                            Text(
                                text = "${str(StrKey.totalDue)}: ${Formatters.money(summary.totalCustomerDue)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (pendingCount == 0) {
                Surface(
                    shape = FirozaCardShape,
                    color = semantic.successContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = semantic.success
                            )
                            Text(
                                text = str(StrKey.allDailyTasksDone),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = semantic.success
                            )
                        }
                        Text(
                            text = str(StrKey.allDailyTasksDoneSub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (summary.totalCustomerDue > 0.01) {
                            OutlinedButton(
                                onClick = onOpenDueList,
                                shape = FirozaButtonShape,
                                modifier = Modifier.heightIn(min = 44.dp).testTag("sr_tasks_view_due_list_btn")
                            ) {
                                Icon(Icons.Default.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("${str(StrKey.customerDueListAction)} (${Formatters.money(summary.totalCustomerDue)})")
                            }
                        }
                    }
                }
            } else {
                // 1) Dealer House Settlement Task (disappears automatically once cash == 0 and heldQty == 0)
                if (summary.dealerSettlementPending) {
                    Card(
                        shape = FirozaCardShape,
                        colors = CardDefaults.cardColors(
                            containerColor = semantic.warningContainer.copy(alpha = 0.45f)
                        ),
                        border = BorderStroke(1.dp, semantic.warning.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth().testTag("sr_task_dealer_settlement_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(
                                    text = str(StrKey.dealerHouseLabel),
                                    containerColor = semantic.warningContainer,
                                    contentColor = semantic.warning
                                )
                                Text(
                                    text = if (bn) "১টি কাজ বাকি" else "1 task pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = semantic.warning
                                )
                            }
                            Text(
                                text = str(StrKey.dealerSettlementTaskTitle),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = str(StrKey.dealerSettlementTaskPendingSub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (summary.cashInHand > 0.01) {
                                    StatusPill(
                                        text = "${str(StrKey.cashInHand)}: ${Formatters.money(summary.cashInHand)}",
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                }
                                if (summary.heldQty > 0) {
                                    StatusPill(
                                        text = if (bn) "${str(StrKey.inHand)}: ${summary.heldQty} পিস" else "${str(StrKey.inHand)}: ${summary.heldQty} pcs",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onOpenSettlement,
                                    shape = FirozaButtonShape,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semantic.warning,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).testTag("sr_task_settle_btn")
                                ) {
                                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = str(StrKey.myStockCashAction),
                                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 17.sp),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (summary.heldQty > 0 && user.permissions.sales) {
                                    OutlinedButton(
                                        onClick = { onSellToCustomer("") },
                                        shape = FirozaButtonShape,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                        modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).testTag("sr_task_sell_held_btn")
                                    ) {
                                        Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = str(StrKey.sellNowShort),
                                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 17.sp),
                                            maxLines = 2,
                                            textAlign = TextAlign.Center,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 2) Pending Customer Collection Queue (each partial/full payment today reduces count by 1)
                val displayCustomers = if (showAllPendingCustomers) {
                    summary.pendingCustomers
                } else {
                    summary.pendingCustomers.take(6)
                }

                displayCustomers.forEach { c ->
                    Card(
                        shape = FirozaCardShape,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (c.isOverdue) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("sr_pending_customer_${c.retailerId}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                        Text(
                                            text = c.retailerName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (c.isOverdue) {
                                            StatusPill(
                                                text = "${c.overdueAgeDays} ${str(StrKey.days)}",
                                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                                contentColor = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    val sub = listOfNotNull(c.phone, c.address).joinToString(" • ")
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = str(StrKey.due),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = Formatters.money(c.totalDue),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    if (!c.phone.isNullOrBlank()) {
                                        IconButton(
                                            onClick = {
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${c.phone.trim()}"))
                                                    )
                                                }
                                            },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.Call,
                                                contentDescription = c.phone,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            if (user.permissions.collectPayment || user.permissions.sales) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (user.permissions.collectPayment) {
                                        FilledTonalButton(
                                            onClick = { onCollectCustomer(c.retailerId) },
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .heightIn(min = 48.dp)
                                                .testTag("sr_task_collect_${c.retailerId}")
                                        ) {
                                            Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = str(StrKey.collectNowShort),
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 17.sp),
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (user.permissions.sales) {
                                        OutlinedButton(
                                            onClick = { onSellToCustomer(c.retailerId) },
                                            shape = FirozaButtonShape,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .heightIn(min = 48.dp)
                                                .testTag("sr_task_sell_${c.retailerId}")
                                        ) {
                                            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = str(StrKey.sellNowShort),
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 17.sp),
                                                maxLines = 2,
                                                textAlign = TextAlign.Center,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (summary.pendingCustomers.size > 6) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { showAllPendingCustomers = !showAllPendingCustomers }) {
                            Text(
                                if (showAllPendingCustomers) {
                                    if (bn) "সংক্ষিপ্ত করুন" else "Show fewer"
                                } else {
                                    "${str(StrKey.viewAllPendingCustomers)} (${summary.pendingCustomers.size})"
                                }
                            )
                        }
                        TextButton(onClick = onOpenDueList) {
                            Text(str(StrKey.customerDueListAction))
                        }
                    }
                }
            }

            if (summary.completedCustomersToday.isNotEmpty() || summary.dealerSettlementDoneToday) {
                Surface(
                    onClick = { showCompletedToday = !showCompletedToday },
                    shape = FirozaCardShape,
                    color = semantic.successContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = semantic.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "${str(StrKey.completedTodayLabel)} ($doneCount)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.success
                            )
                        }
                        Icon(
                            imageVector = if (showCompletedToday) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = semantic.success
                        )
                    }
                }

                AnimatedVisibility(visible = showCompletedToday) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (summary.dealerSettlementDoneToday) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, semantic.success.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = str(StrKey.dealerHouseLabel),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = semantic.success,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        summary.completedCustomersToday.forEach { c ->
                            Surface(
                                onClick = { onCollectCustomer(c.retailerId) },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = c.retailerName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (c.totalDue > 0.01) {
                                            Text(
                                                text = "${str(StrKey.remainingDueLabel)}: ${Formatters.money(c.totalDue)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${str(StrKey.paidTodayLabel)}: ${Formatters.money(c.todayCollected)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = semantic.success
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
