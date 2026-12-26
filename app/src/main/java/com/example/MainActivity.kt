package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.MainViewModel
import com.example.ui.UiEvent
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaCardShape
import com.example.ui.components.ImeiTrackerDialog
import com.example.ui.components.PinLockOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.RetailersScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SalesmenScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SettlementScreen
import com.example.ui.screens.StockIssueScreen
import com.example.ui.screens.SupplierDuesScreen
import com.example.ui.screens.TroyeeArchiveScreen
import com.example.ui.screens.UserAccessScreen
import com.example.ui.components.userRoleDisplayLabel
import com.example.ui.theme.FirozaTheme
import com.example.ui.theme.LocalSemanticColors
import com.example.util.AlertNotifier
import com.example.widget.WidgetDeepLinks
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

enum class AppRoute(
    val key: StrKey,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val adminOnly: Boolean = false,
    val superOrOwnerOnly: Boolean = false
) {
    DASHBOARD(StrKey.dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    PRODUCTS(StrKey.products, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    STOCK_ISSUE(StrKey.stockIssue, Icons.Filled.LocalShipping, Icons.Outlined.LocalShipping, adminOnly = true),
    SALES(StrKey.sales, Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
    RETAILERS(StrKey.retailers, Icons.Filled.Storefront, Icons.Outlined.Storefront),
    SALESMEN(StrKey.salesmen, Icons.Filled.Group, Icons.Outlined.Group, adminOnly = true),
    SETTLEMENT(StrKey.settlement, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    SUPPLIER_DUES(StrKey.supplierDues, Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, adminOnly = true),
    EXPENSES(StrKey.expenses, Icons.Filled.Receipt, Icons.Outlined.Receipt),
    ARCHIVE(StrKey.troyeeArchive, Icons.Filled.History, Icons.Outlined.History, adminOnly = true),
    USER_ACCESS(StrKey.userAccess, Icons.Filled.ManageAccounts, Icons.Outlined.ManageAccounts, adminOnly = true, superOrOwnerOnly = true),
    SETTINGS(StrKey.settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

private data class NavDeepLinkContext(
    val retailerId: String? = null,
    val retailerDueOnly: Boolean = false,
    val retailerSection: com.example.domain.RetailerNavSection = com.example.domain.RetailerNavSection.DEFAULT,
    val lowStockOnly: Boolean = false,
    val openReceiveStock: Boolean = false,
    val salesmanId: String? = null,
    val supplierName: String? = null,
    val autoScan: Boolean = false,
    val nonce: Int = 0
)

private data class WidgetNavRequest(
    val routeName: String,
    val retailerId: String?,
    val dueOnly: Boolean,
    val lowStockOnly: Boolean,
    val salesmanId: String?,
    val autoScan: Boolean,
    val id: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        val app = application as FirozaApplication
        MainViewModel.Factory(app.repository) { app.requestWidgetRefresh() }
    }

    private var pendingWidgetNav by mutableStateOf<WidgetNavRequest?>(null)

    private fun parseWidgetIntent(intent: Intent?): WidgetNavRequest? {
        val route = intent?.getStringExtra(WidgetDeepLinks.EXTRA_ROUTE) ?: return null
        return WidgetNavRequest(
            routeName = route,
            retailerId = intent.getStringExtra(WidgetDeepLinks.EXTRA_RETAILER_ID),
            dueOnly = intent.getBooleanExtra(WidgetDeepLinks.EXTRA_DUE_ONLY, false),
            lowStockOnly = intent.getBooleanExtra(WidgetDeepLinks.EXTRA_LOW_STOCK_ONLY, false),
            salesmanId = intent.getStringExtra(WidgetDeepLinks.EXTRA_SALESMAN_ID),
            autoScan = intent.getBooleanExtra(WidgetDeepLinks.EXTRA_AUTO_SCAN, false)
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseWidgetIntent(intent)?.let { pendingWidgetNav = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingWidgetNav = parseWidgetIntent(intent)
        enableEdgeToEdge()
        setContent {
            val lang by viewModel.lang.collectAsStateWithLifecycle()
            val businessInfo by viewModel.businessInfo.collectAsStateWithLifecycle()
            val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
            val busy by viewModel.busy.collectAsStateWithLifecycle()
            val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
            val pinUnlocked by viewModel.pinUnlocked.collectAsStateWithLifecycle()
            val alertsEnabled by viewModel.alertsEnabled.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            val appContext = LocalContext.current

            LaunchedEffect(Unit) {
                viewModel.events.collect { evt ->
                    when (evt) {
                        is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(evt.message)
                    }
                }
            }

            LaunchedEffect(currentUser?.id, alertsEnabled, pinUnlocked) {
                val u = currentUser
                if (u != null && u.active) {
                    runCatching { AlertNotifier.schedulePeriodicChecks(appContext, alertsEnabled) }
                    if (alertsEnabled && (!securitySettings.hasPin || pinUnlocked)) {
                        runCatching { AlertNotifier.evaluateAndNotify(appContext, forceCheck = false) }
                    }
                }
            }

            CompositionLocalProvider(LocalAppLang provides lang) {
                FirozaTheme {
                    val user = currentUser
                    if (user == null) {
                        AuthScreen(
                            businessInfo = businessInfo,
                            busy = busy,
                            onToggleLang = { viewModel.setLang(it) },
                            onSignIn = { email, password, onErr ->
                                viewModel.signIn(email, password, onErr)
                            }
                        )
                    } else if (!user.active) {
                        InactiveAccountScreen(
                            onSignOut = { viewModel.signOut() }
                        )
                    } else if (!pinUnlocked && securitySettings.hasPin) {
                        PinLockOverlay(
                            businessName = businessInfo.name,
                            userName = user.fullName,
                            onVerifyPin = { viewModel.verifyPin(it) },
                            onSignOut = { viewModel.signOut() }
                        )
                    } else {
                        FirozaMainShell(
                            viewModel = viewModel,
                            user = user,
                            businessInfo = businessInfo,
                            lang = lang,
                            busy = busy,
                            snackbarHostState = snackbarHostState,
                            pendingWidgetNav = pendingWidgetNav,
                            onConsumeWidgetNav = { pendingWidgetNav = null }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InactiveAccountScreen(onSignOut: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            EmptyStateBanner(message = str(StrKey.accountDisabled))
            Spacer(Modifier.height(12.dp))
            Button(onClick = onSignOut, shape = FirozaButtonShape) {
                Text(str(StrKey.signOut))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FirozaMainShell(
    viewModel: MainViewModel,
    user: com.example.domain.CurrentUser,
    businessInfo: com.example.domain.BusinessInfo,
    lang: AppLang,
    busy: Boolean,
    snackbarHostState: SnackbarHostState,
    pendingWidgetNav: WidgetNavRequest?,
    onConsumeWidgetNav: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val navStack = remember(user.id) { mutableStateListOf(AppRoute.DASHBOARD) }
    var deepLink by remember(user.id) { mutableStateOf(NavDeepLinkContext()) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showImeiTracker by remember { mutableStateOf(false) }

    val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current

    val allowedRoutes = remember(user.isAdmin, user.isSuperOrOwner) {
        AppRoute.entries.filter {
            (!it.adminOnly || user.isAdmin) && (!it.superOrOwnerOnly || user.isSuperOrOwner)
        }
    }
    val currentRoute = navStack.lastOrNull()?.takeIf { it in allowedRoutes } ?: AppRoute.DASHBOARD

    BackHandler(enabled = navStack.size > 1) {
        if (navStack.size > 1) {
            navStack.removeAt(navStack.lastIndex)
        }
    }

    fun navigateTo(
        route: AppRoute,
        retailerId: String? = null,
        retailerDueOnly: Boolean = false,
        retailerSection: com.example.domain.RetailerNavSection = com.example.domain.RetailerNavSection.DEFAULT,
        lowStockOnly: Boolean = false,
        openReceiveStock: Boolean = false,
        salesmanId: String? = null,
        supplierName: String? = null,
        autoScan: Boolean = false,
        resetRoot: Boolean = false
    ) {
        if (route !in allowedRoutes) return
        deepLink = NavDeepLinkContext(
            retailerId = retailerId,
            retailerDueOnly = retailerDueOnly,
            retailerSection = retailerSection,
            lowStockOnly = lowStockOnly,
            openReceiveStock = openReceiveStock,
            salesmanId = salesmanId,
            supplierName = supplierName,
            autoScan = autoScan,
            nonce = deepLink.nonce + 1
        )
        if (resetRoot && route == AppRoute.DASHBOARD) {
            navStack.clear()
            navStack.add(AppRoute.DASHBOARD)
        } else if (navStack.lastOrNull() != route) {
            navStack.removeAll { it == route }
            navStack.add(route)
        }
    }

    LaunchedEffect(pendingWidgetNav, user.id) {
        val req = pendingWidgetNav ?: return@LaunchedEffect
        val target = AppRoute.entries.find { it.name == req.routeName }
            ?.takeIf { it in allowedRoutes }
            ?: AppRoute.DASHBOARD
        navigateTo(
            route = target,
            retailerId = req.retailerId,
            retailerDueOnly = req.dueOnly,
            lowStockOnly = req.lowStockOnly,
            salesmanId = req.salesmanId,
            autoScan = req.autoScan,
            resetRoot = target == AppRoute.DASHBOARD
        )
        onConsumeWidgetNav()
    }

    val primaryBottomTabs = remember(user.isAdmin) {
        if (user.isAdmin) {
            listOf(AppRoute.DASHBOARD, AppRoute.PRODUCTS, AppRoute.SALES, AppRoute.RETAILERS)
        } else {
            listOf(AppRoute.DASHBOARD, AppRoute.SALES, AppRoute.RETAILERS, AppRoute.SETTLEMENT)
        }
    }

    // Core shared flows kept warm across primary operational screens
    val productRows by viewModel.productStockRows.collectAsStateWithLifecycle()
    val users by viewModel.allUsers.collectAsStateWithLifecycle()
    val retailers by viewModel.retailerBalances.collectAsStateWithLifecycle()

    val doneMsg = str(StrKey.done)
    val pwdUpdatedMsg = str(StrKey.passwordUpdated)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = currentRoute != AppRoute.DASHBOARD) {
                                        navigateTo(AppRoute.DASHBOARD, resetRoot = true)
                                    }
                                    .padding(end = 6.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.firoza_logo),
                                    contentDescription = businessInfo.name,
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = str(currentRoute.key),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = {
                                    if (cloudSyncStatus.configured && cloudSyncStatus.online) {
                                        viewModel.syncCloudNow(doneMsg)
                                    } else {
                                        navigateTo(AppRoute.SETTINGS)
                                    }
                                },
                                modifier = Modifier.testTag("topbar_cloud_sync_btn")
                            ) {
                                val icon = when {
                                    !cloudSyncStatus.configured || !cloudSyncStatus.online -> Icons.Default.CloudOff
                                    cloudSyncStatus.realtimeConnected -> Icons.Default.CloudDone
                                    else -> Icons.Default.CloudSync
                                }
                                val tint = when {
                                    !cloudSyncStatus.configured || !cloudSyncStatus.online -> semantic.warning
                                    cloudSyncStatus.realtimeConnected -> semantic.success
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Icon(icon, contentDescription = str(StrKey.cloudSync), tint = tint)
                            }
                            IconButton(
                                onClick = { showImeiTracker = true },
                                modifier = Modifier.testTag("topbar_imei_tracker_btn")
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = str(StrKey.imeiTracker))
                            }
                            if (securitySettings.hasPin) {
                                IconButton(
                                    onClick = { viewModel.lockAppNow() },
                                    modifier = Modifier.testTag("topbar_lock_btn")
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = str(StrKey.securityPin))
                                }
                            }
                            IconButton(
                                onClick = { viewModel.setLang(if (lang == AppLang.BN) AppLang.EN else AppLang.BN) },
                                modifier = Modifier.testTag("topbar_lang_btn")
                            ) {
                                Icon(Icons.Default.Language, contentDescription = str(StrKey.language))
                            }
                            IconButton(
                                onClick = { showSignOutDialog = true },
                                modifier = Modifier.testTag("topbar_signout_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = str(StrKey.signOut))
                            }
                        }
                    )
                    AnimatedVisibility(visible = busy) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(2.5.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                        )
                    }
                    HorizontalDivider(
                        thickness = 0.8.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    FirozaBottomNavBar(
                        tabs = primaryBottomTabs,
                        currentRoute = currentRoute,
                        onSelectRoute = { route ->
                            navigateTo(route, resetRoot = route == AppRoute.DASHBOARD)
                        },
                        onOpenMore = { showMoreSheet = true }
                    )
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        allowedRoutes.forEach { route ->
                            val selected = currentRoute == route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(route, resetRoot = route == AppRoute.DASHBOARD) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) route.selectedIcon else route.unselectedIcon,
                                        contentDescription = str(route.key)
                                    )
                                },
                                label = {
                                    Text(
                                        text = str(route.key),
                                        maxLines = 2,
                                        textAlign = TextAlign.Center,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("rail_nav_${route.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    AnimatedContent(
                        targetState = currentRoute,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.985f, animationSpec = tween(180)))
                                .togetherWith(fadeOut(tween(110)))
                        },
                        label = "route_transition"
                    ) { route ->
                        when (route) {
                            AppRoute.DASHBOARD -> {
                                val dashboardInsights by viewModel.dashboardInsights.collectAsStateWithLifecycle()
                                val srDailyTasks by viewModel.srDailyTasks.collectAsStateWithLifecycle()
                                val salesmanRows by viewModel.salesmanDashboardRows.collectAsStateWithLifecycle()
                                val dealerRisks by viewModel.dealerRisks.collectAsStateWithLifecycle()
                                val srBrandAnalytics by viewModel.srBrandSalesAnalytics.collectAsStateWithLifecycle()
                                val selfSummary by remember(user.id, user.isAdmin) {
                                    if (user.isAdmin) flowOf(null) else viewModel.observeSalesmanSummary(user.id)
                                }.collectAsState(initial = null)

                                DashboardScreen(
                                    user = user,
                                    businessInfo = businessInfo,
                                    insights = dashboardInsights,
                                    salesmanRows = salesmanRows,
                                    selfSummary = selfSummary,
                                    dealerRisks = dealerRisks,
                                    cloudSyncStatus = cloudSyncStatus,
                                    srBrandAnalytics = srBrandAnalytics,
                                    srDailyTasks = srDailyTasks,
                                    busy = busy,
                                    onAssessRisk = { viewModel.assessDealerRisk(doneMsg) },
                                    onSetDealerBlock = { id, blocked -> viewModel.setDealerBlock(id, blocked, doneMsg) },
                                    onNavigateToProducts = { lowOnly, openReceive ->
                                        navigateTo(AppRoute.PRODUCTS, lowStockOnly = lowOnly, openReceiveStock = openReceive)
                                    },
                                    onNavigateToStockIssue = {
                                        navigateTo(AppRoute.STOCK_ISSUE)
                                    },
                                    onNavigateToSales = { retId ->
                                        navigateTo(AppRoute.SALES, retailerId = retId?.takeIf { it.isNotBlank() })
                                    },
                                    onNavigateToRetailers = { retId, dueOnly, section ->
                                        navigateTo(
                                            AppRoute.RETAILERS,
                                            retailerId = retId,
                                            retailerDueOnly = dueOnly,
                                            retailerSection = section
                                        )
                                    },
                                    onNavigateToSalesmen = {
                                        navigateTo(AppRoute.SALESMEN)
                                    },
                                    onNavigateToSettlement = { smId ->
                                        navigateTo(AppRoute.SETTLEMENT, salesmanId = smId)
                                    },
                                    onNavigateToSupplierDues = {
                                        navigateTo(AppRoute.SUPPLIER_DUES)
                                    },
                                    onNavigateToExpenses = {
                                        navigateTo(AppRoute.EXPENSES)
                                    },
                                    onNavigateToUserAccess = {
                                        navigateTo(AppRoute.USER_ACCESS)
                                    },
                                    onNavigateToArchive = {
                                        navigateTo(AppRoute.ARCHIVE)
                                    },
                                    onOpenImeiTracker = { showImeiTracker = true },
                                    onSyncCloudNow = { viewModel.syncCloudNow(doneMsg) },
                                    onVerifyCloudTables = {
                                        viewModel.checkCloudTables { res ->
                                            viewModel.showMessage(if (res.ok) "All cloud tables verified ready" else "Missing: ${res.missingTables.joinToString()}")
                                        }
                                    },
                                    onOpenSyncSettings = { navigateTo(AppRoute.SETTINGS) },
                                    onShowToast = { viewModel.showMessage(it) }
                                )
                            }
                            AppRoute.PRODUCTS -> {
                                val allImeis by viewModel.allImeis.collectAsStateWithLifecycle()
                                val stockReceipts by viewModel.allStockReceipts.collectAsStateWithLifecycle()
                                ProductsScreen(
                                    user = user,
                                    businessInfo = businessInfo,
                                    products = productRows,
                                    imeis = allImeis,
                                    receipts = stockReceipts,
                                    users = users,
                                    retailers = retailers,
                                    busy = busy,
                                    initialLowStockOnly = deepLink.lowStockOnly,
                                    initialSupplierName = deepLink.supplierName,
                                    initialOpenReceive = deepLink.openReceiveStock,
                                    focusNonce = deepLink.nonce,
                                    onAddProduct = { name, model, price, smart ->
                                        viewModel.addProduct(name, model, price, smart, doneMsg)
                                    },
                                    onAddProductsBatch = { drafts ->
                                        viewModel.addProductsBatch(drafts, doneMsg)
                                    },
                                    onUpdateThreshold = { pid, th ->
                                        viewModel.updateLowStockThreshold(pid, th, doneMsg)
                                    },
                                    onValidateImei = { imei, mode, sid -> viewModel.checkImei(imei, mode, sid) },
                                    onReceiveStock = { pid, ims, qty, sup, purRef, batchRef, cost, dt, note ->
                                        viewModel.receiveStock(pid, ims, qty, sup, purRef, batchRef, cost, dt, note, doneMsg)
                                    },
                                    onReceiveStockBatch = { lines, sup, purRef, batchRef, dt, note ->
                                        viewModel.receiveStockBatch(lines, sup, purRef, batchRef, dt, note, doneMsg)
                                    },
                                    onLoadReceipts = { pid -> viewModel.getProductReceipts(pid) },
                                    onManageRecord = { table, id, act, vals, reason ->
                                        viewModel.manageBusinessRecord(table, id, act, vals, reason, doneMsg)
                                    },
                                    onBulkImportExcel = { lines, defSup, defRef, defDate, onDone ->
                                        viewModel.importProductsFromExcel(lines, defSup, defRef, defDate) { res ->
                                            onDone()
                                            val msg = if (lang == AppLang.BN) {
                                                "ইমপোর্ট সম্পন্ন: নতুন পণ্য ${res.createdProducts}টি, রসিদ ${res.stockReceiptsCreated}টি, IMEI ${res.imeisAdded}টি, বাটন ${res.buttonQtyAdded} পিস"
                                            } else {
                                                "Imported: ${res.createdProducts} products, ${res.stockReceiptsCreated} receipts, ${res.imeisAdded} IMEIs, ${res.buttonQtyAdded} non-IMEI pcs"
                                            }
                                            viewModel.showMessage(msg)
                                        }
                                    },
                                    onNavigateToStockIssue = { navigateTo(AppRoute.STOCK_ISSUE) },
                                    onOpenImeiTracker = { showImeiTracker = true },
                                    onConvertToImei = { pid, imeiList, warrantyMonths, convNote, onDone ->
                                        viewModel.convertProductToImei(pid, imeiList, warrantyMonths, convNote, doneMsg, onDone)
                                    },
                                    onShowToast = { viewModel.showMessage(it) }
                                )
                            }
                            AppRoute.STOCK_ISSUE -> {
                                val allImeis by viewModel.allImeis.collectAsStateWithLifecycle()
                                StockIssueScreen(
                                    users = users,
                                    products = productRows,
                                    imeis = allImeis,
                                    busy = busy,
                                    initialSalesmanId = deepLink.salesmanId,
                                    autoStartScan = deepLink.autoScan,
                                    focusNonce = deepLink.nonce,
                                    onValidateImei = { imei, mode, sid -> viewModel.checkImei(imei, mode, sid) },
                                    onConfirmIssue = { sid, cart, onDone ->
                                        viewModel.issueStock(sid, cart, doneMsg, onDone)
                                    },
                                    onNavigateToProducts = { navigateTo(AppRoute.PRODUCTS) },
                                    onNavigateToSales = { sid -> navigateTo(AppRoute.SALES, salesmanId = sid) },
                                    onNavigateToSettlement = { sid -> navigateTo(AppRoute.SETTLEMENT, salesmanId = sid) }
                                )
                            }
                            AppRoute.SALES -> {
                                val allImeis by viewModel.allImeis.collectAsStateWithLifecycle()
                                val saleHistoryRows by viewModel.saleHistoryRows.collectAsStateWithLifecycle()
                                val salesReturns by viewModel.allSalesReturns.collectAsStateWithLifecycle()
                                SalesScreen(
                                    user = user,
                                    businessInfo = businessInfo,
                                    retailers = retailers,
                                    users = users,
                                    products = productRows,
                                    imeis = allImeis,
                                    saleHistoryRows = saleHistoryRows,
                                    salesReturns = salesReturns,
                                    busy = busy,
                                    initialRetailerId = deepLink.retailerId,
                                    initialSalesmanId = deepLink.salesmanId,
                                    autoStartScan = deepLink.autoScan,
                                    focusNonce = deepLink.nonce,
                                    observeSummary = { sid -> viewModel.observeSalesmanSummary(sid) },
                                    onValidateImei = { imei, mode, sid -> viewModel.checkImei(imei, mode, sid) },
                                    onLoadSaleItems = { saleId -> viewModel.getSaleReceiptItems(saleId) },
                                    onConfirmSale = { rid, sid, cart, paid, discount, deliveryCharge, onCreated ->
                                        viewModel.recordSale(rid, cart, paid, doneMsg, sid, discount, deliveryCharge, onCreated)
                                    },
                                    onRecordSalesReturn = { saleId, pid, imei, qty, refund, res, repImei, note ->
                                        viewModel.recordSalesReturn(saleId, pid, imei, qty, refund, res, repImei, note, doneMsg)
                                    },
                                    onManageRecord = { table, id, act, vals, reason ->
                                        viewModel.manageBusinessRecord(table, id, act, vals, reason, doneMsg)
                                    },
                                    onNavigateToStockIssue = { sid ->
                                        navigateTo(AppRoute.STOCK_ISSUE, salesmanId = sid)
                                    },
                                    onNavigateToRetailers = { retId, dueOnly ->
                                        navigateTo(AppRoute.RETAILERS, retailerId = retId, retailerDueOnly = dueOnly)
                                    },
                                    onShowToast = { viewModel.showMessage(it) }
                                )
                            }
                            AppRoute.RETAILERS -> {
                                val assignments by viewModel.allRetailerAssignments.collectAsStateWithLifecycle()
                                val approvals by viewModel.allRetailerApprovals.collectAsStateWithLifecycle()
                                val saleHistoryRows by viewModel.saleHistoryRows.collectAsStateWithLifecycle()
                                val salesReturns by viewModel.allSalesReturns.collectAsStateWithLifecycle()
                                val salesReturnHistory by viewModel.salesReturnHistory.collectAsStateWithLifecycle()
                                val brandDueSummaries by viewModel.brandDueSummaries.collectAsStateWithLifecycle()
                                val allImeis by viewModel.allImeis.collectAsStateWithLifecycle()
                                RetailersScreen(
                                    user = user,
                                    businessInfo = businessInfo,
                                    retailers = retailers,
                                    users = users,
                                    busy = busy,
                                    initialRetailerId = deepLink.retailerId,
                                    initialDueOnly = deepLink.retailerDueOnly,
                                    initialSection = deepLink.retailerSection,
                                    focusNonce = deepLink.nonce,
                                    observeLedger = { rid, f, t -> viewModel.observeRetailerLedger(rid, f, t) },
                                    onLoadSaleItems = { sid -> viewModel.getSaleReceiptItems(sid) },
                                    onAddRetailer = { n, p, a, sm, limit ->
                                        viewModel.addRetailer(n, p, a, sm, limit, doneMsg)
                                    },
                                    onCollectPayment = { rid, amt, note, onPaid ->
                                        viewModel.collectRetailerPayment(rid, amt, note, doneMsg, onPaid)
                                    },
                                    onManageRecord = { table, id, act, vals, reason ->
                                        viewModel.manageBusinessRecord(table, id, act, vals, reason, doneMsg)
                                    },
                                    onStartSale = { retId ->
                                        navigateTo(AppRoute.SALES, retailerId = retId)
                                    },
                                    onShowToast = { viewModel.showMessage(it) },
                                    assignments = assignments,
                                    approvals = approvals,
                                    saleHistoryRows = saleHistoryRows,
                                    salesReturns = salesReturns,
                                    salesReturnHistory = salesReturnHistory,
                                    brandDueSummaries = brandDueSummaries,
                                    allImeis = allImeis,
                                    observeLedgerFiltered = { rid, f, t, sr ->
                                        viewModel.observeRetailerLedger(rid, f, t, sr)
                                    },
                                    onAddRetailerWithTerms = { n, p, a, sm, limit, disc, days, extra ->
                                        viewModel.addRetailer(n, p, a, sm, limit, doneMsg, disc, days, extra)
                                    },
                                    onCollectPaymentForSr = { rid, amt, note, srId, onPaid ->
                                        viewModel.collectRetailerPayment(rid, amt, note, doneMsg, onPaid, srId)
                                    },
                                    onSaveAssignments = { rid, primary, list, reason ->
                                        viewModel.setRetailerAssignments(rid, primary, list, reason, doneMsg)
                                    },
                                    onSubmitTermsChange = { rid, lim, disc, days, reason ->
                                        viewModel.submitRetailerTermsChange(rid, lim, disc, days, reason, doneMsg)
                                    },
                                    onReviewTermsChange = { reqId, approve, note ->
                                        viewModel.reviewRetailerTermsChange(reqId, approve, note, doneMsg)
                                    },
                                    onRecordSalesReturn = { saleId, pid, imei, qty, refund, res, replImei, note ->
                                        viewModel.recordSalesReturn(saleId, pid, imei, qty, refund, res, replImei, note, doneMsg)
                                    },
                                    onAddRetailerWithTermsAndOpening = { n, p, a, sm, limit, disc, days, extra, openingBal ->
                                        viewModel.addRetailer(n, p, a, sm, limit, doneMsg, disc, days, extra, openingBal)
                                    },
                                    onBulkImportRetailersExcel = { lines, defDate, onDone ->
                                        viewModel.importRetailersFromExcel(lines, defDate) { res ->
                                            onDone()
                                            val msg = if (lang == AppLang.BN) {
                                                "ইমপোর্ট সম্পন্ন: নতুন রিটেইলার ${res.createdRetailers}টি, ওপেনিং বাকি ${res.openingEntriesCreated}টি (${com.example.util.Formatters.money(res.totalOpeningBalance)})"
                                            } else {
                                                "Imported ${res.createdRetailers} retailers, ${res.openingEntriesCreated} opening balances (${com.example.util.Formatters.money(res.totalOpeningBalance)})"
                                            }
                                            viewModel.showMessage(msg)
                                        }
                                    },
                                    onBulkReassignRetailers = { ids, targetSmId, reason, reassignOpening, onDone ->
                                        viewModel.bulkReassignRetailers(ids, targetSmId, reason, doneMsg, reassignOpening, onDone)
                                    },
                                    onBulkUpdateContacts = { updates, onDone ->
                                        viewModel.bulkUpdateRetailerContacts(updates, doneMsg, onDone)
                                    }
                                )
                            }
                            AppRoute.SALESMEN -> SalesmenScreen(
                                users = users,
                                busy = busy,
                                observeSummary = { sid -> viewModel.observeSalesmanSummary(sid) },
                                onCreateSalesman = { n, p, e, pwd ->
                                    viewModel.createSalesman(n, p, e, pwd, doneMsg)
                                },
                                onManageRecord = { table, id, act, vals, reason ->
                                    viewModel.manageBusinessRecord(table, id, act, vals, reason, doneMsg)
                                },
                                onNavigateToUserAccess = { navigateTo(AppRoute.USER_ACCESS) },
                                onNavigateToSettlement = { sid -> navigateTo(AppRoute.SETTLEMENT, salesmanId = sid) },
                                onNavigateToStockIssue = { sid -> navigateTo(AppRoute.STOCK_ISSUE, salesmanId = sid) },
                                onNavigateToSales = { sid -> navigateTo(AppRoute.SALES, salesmanId = sid) },
                                onShowToast = { viewModel.showMessage(it) }
                            )
                            AppRoute.SETTLEMENT -> {
                                val deposits by viewModel.allDeposits.collectAsStateWithLifecycle()
                                SettlementScreen(
                                    user = user,
                                    businessInfo = businessInfo,
                                    users = users,
                                    products = productRows,
                                    deposits = deposits,
                                    busy = busy,
                                    initialSalesmanId = deepLink.salesmanId,
                                    focusNonce = deepLink.nonce,
                                    observeSummary = { sid -> viewModel.observeSalesmanSummary(sid) },
                                    onValidateImei = { imei, mode, sid -> viewModel.checkImei(imei, mode, sid) },
                                    onReturnStock = { sid, cart, dmg, onDone ->
                                        viewModel.returnStock(sid, cart, dmg, doneMsg, onDone)
                                    },
                                    onRecordDeposit = { sid, amt, note, onDep ->
                                        viewModel.recordDeposit(sid, amt, note, doneMsg, onDep)
                                    },
                                    onManageRecord = { table, id, act, vals, reason ->
                                        viewModel.manageBusinessRecord(table, id, act, vals, reason, doneMsg)
                                    },
                                    onNavigateToSales = { sid -> navigateTo(AppRoute.SALES, salesmanId = sid) },
                                    onNavigateToStockIssue = { sid -> navigateTo(AppRoute.STOCK_ISSUE, salesmanId = sid) },
                                    onShowToast = { viewModel.showMessage(it) }
                                )
                            }
                            AppRoute.SUPPLIER_DUES -> {
                                val allImeis by viewModel.allImeis.collectAsStateWithLifecycle()
                                SupplierDuesScreen(
                                    user = user,
                                    businessInfo = businessInfo,
                                    products = productRows,
                                    imeis = allImeis,
                                    busy = busy,
                                    observeBalances = { f, t -> viewModel.observeSupplierBalances(f, t) },
                                    observeLedger = { s, f, t -> viewModel.observeSupplierLedger(s, f, t) },
                                    onPaySupplier = { s, amt, note, onPaid ->
                                        viewModel.recordSupplierPayment(s, amt, note, doneMsg, onPaid)
                                    },
                                    onRecordPurchaseReturn = { sup, pid, rid, imei, qty, credit, note ->
                                        viewModel.recordPurchaseReturn(sup, pid, rid, imei, qty, credit, note, doneMsg)
                                    },
                                    onManageRecord = { table, id, act, vals, reason ->
                                        viewModel.manageBusinessRecord(table, id, act, vals, reason, doneMsg)
                                    },
                                    onNavigateToProducts = { navigateTo(AppRoute.PRODUCTS) },
                                    onNavigateToPurchase = { supName ->
                                        navigateTo(AppRoute.PRODUCTS, supplierName = supName)
                                    },
                                    onNavigateToArchive = { navigateTo(AppRoute.ARCHIVE) },
                                    onShowToast = { viewModel.showMessage(it) }
                                )
                            }
                            AppRoute.EXPENSES -> {
                                val expenses by viewModel.allExpenses.collectAsStateWithLifecycle()
                                ExpensesScreen(
                                    user = user,
                                    expenses = expenses,
                                    users = users,
                                    busy = busy,
                                    onAddExpense = { cat, title, amt, smId, spentOn, note ->
                                        viewModel.addExpense(cat, title, amt, smId, spentOn, note, doneMsg)
                                    },
                                    onManageRecord = { table, id, act, vals, reason ->
                                        viewModel.manageBusinessRecord(table, id, act, vals, reason, doneMsg)
                                    },
                                    onBulkImportVouchersExcel = { lines, onDone ->
                                        viewModel.importVouchersFromExcel(lines) { onDone() }
                                    },
                                    onShowToast = { viewModel.showMessage(it) }
                                )
                            }
                            AppRoute.ARCHIVE -> {
                                TroyeeArchiveScreen(
                                    busy = busy,
                                    onBulkImportVouchersExcel = { lines, onDone ->
                                        viewModel.importVouchersFromExcel(lines) { onDone() }
                                    },
                                    onOpenSettings = { navigateTo(AppRoute.SETTINGS) },
                                    onShowToast = { viewModel.showMessage(it) }
                                )
                            }
                            AppRoute.USER_ACCESS -> {
                                val accessHistory by viewModel.accessHistory.collectAsStateWithLifecycle()
                                UserAccessScreen(
                                    currentUser = user,
                                    users = users,
                                    accessHistory = accessHistory,
                                    busy = busy,
                                    onManageUserAccess = { uid, role, active, perms, reason ->
                                        viewModel.manageUserAccess(uid, role, active, perms, reason, doneMsg)
                                    },
                                    onResetUserPassword = { uid, newPwd, reason ->
                                        viewModel.resetUserPassword(uid, newPwd, reason, pwdUpdatedMsg)
                                    }
                                )
                            }
                            AppRoute.SETTINGS -> {
                                val sales by viewModel.allSales.collectAsStateWithLifecycle()
                                val movements by viewModel.allMovements.collectAsStateWithLifecycle()
                                val retailerPayments by viewModel.allRetailerPayments.collectAsStateWithLifecycle()
                                val deposits by viewModel.allDeposits.collectAsStateWithLifecycle()
                                val supplierPayments by viewModel.allSupplierPayments.collectAsStateWithLifecycle()
                                val stockReceipts by viewModel.allStockReceipts.collectAsStateWithLifecycle()
                                val imeis by viewModel.allImeis.collectAsStateWithLifecycle()
                                val expenses by viewModel.allExpenses.collectAsStateWithLifecycle()
                                val salesReturns by viewModel.allSalesReturns.collectAsStateWithLifecycle()
                                val purchaseReturns by viewModel.allPurchaseReturns.collectAsStateWithLifecycle()
                                val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
                                val assignments by viewModel.allRetailerAssignments.collectAsStateWithLifecycle()
                                val approvals by viewModel.allRetailerApprovals.collectAsStateWithLifecycle()
                                val overdueDays by viewModel.overdueDaysThreshold.collectAsStateWithLifecycle()
                                val alertsEnabled by viewModel.alertsEnabled.collectAsStateWithLifecycle()
                                val lastBackupSummary by viewModel.lastBackupSummary.collectAsStateWithLifecycle()
                                val lastBackupMeta by viewModel.lastBackupMeta.collectAsStateWithLifecycle()
                                val safetySnapshotMeta by viewModel.safetySnapshotMeta.collectAsStateWithLifecycle()

                                SettingsScreen(
                                    user = user,
                                    businessInfo = businessInfo,
                                    lastBackupSummary = lastBackupSummary,
                                    lastBackupMeta = lastBackupMeta,
                                    safetySnapshotMeta = safetySnapshotMeta,
                                    productCount = productRows.size,
                                    retailerCount = retailers.size,
                                    userCount = users.size,
                                    sales = sales,
                                    movements = movements,
                                    retailerPayments = retailerPayments,
                                    deposits = deposits,
                                    supplierPayments = supplierPayments,
                                    stockReceipts = stockReceipts,
                                    imeis = imeis,
                                    expenses = expenses,
                                    salesReturns = salesReturns,
                                    purchaseReturns = purchaseReturns,
                                    assignmentCount = assignments.size,
                                    approvalCount = approvals.size,
                                    auditLogs = auditLogs,
                                    overdueDaysThreshold = overdueDays,
                                    alertsEnabled = alertsEnabled,
                                    securitySettings = securitySettings,
                                    cloudSyncStatus = cloudSyncStatus,
                                    busy = busy,
                                    onSetLang = { viewModel.setLang(it) },
                                    onSaveBusinessInfo = { viewModel.saveBusinessInfo(it) },
                                    onUpdatePassword = { viewModel.updatePassword(it, pwdUpdatedMsg) },
                                    onSaveOverdueDays = { viewModel.setOverdueDaysThreshold(it, doneMsg) },
                                    onToggleAlerts = { enabled ->
                                        viewModel.setAlertsEnabled(enabled, doneMsg)
                                        runCatching { AlertNotifier.schedulePeriodicChecks(context, enabled) }
                                    },
                                    onCheckAlertsNow = {
                                        scope.launch {
                                            val (low, due) = runCatching {
                                                AlertNotifier.evaluateAndNotify(context, forceCheck = true)
                                            }.getOrDefault(0 to 0)
                                            viewModel.showMessage(
                                                if (lang == AppLang.BN) "কম স্টক: $low টি · ওভারডিউ: $due টি"
                                                else "Low stock: $low · Overdue: $due"
                                            )
                                        }
                                    },
                                    onSetOwnerPin = { pin, lockOnLaunch ->
                                        viewModel.setOwnerPin(pin, lockOnLaunch, doneMsg)
                                    },
                                    onSetPinLockOnLaunch = { lockOnLaunch ->
                                        viewModel.setPinLockOnLaunch(lockOnLaunch, doneMsg)
                                    },
                                    onClearOwnerPin = { viewModel.clearOwnerPin(doneMsg) },
                                    onLockNow = { viewModel.lockAppNow() },
                                    onSyncCloudNow = { viewModel.syncCloudNow(doneMsg) },
                                    onPushCloudAll = { viewModel.pushCloudAll(doneMsg) },
                                    onPullCloudAll = { viewModel.pullCloudAll(doneMsg) },
                                    onToggleCloudAutoSync = { enabled -> viewModel.setCloudAutoSync(enabled, doneMsg) },
                                    onVerifyCloudTables = { onRes -> viewModel.checkCloudTables(onRes) },
                                    onGetMigrationSql = { viewModel.getSupabaseMigrationSql() },
                                    onCreateBackupSnapshot = { onReady -> viewModel.createBackupSnapshot(onReady) },
                                    onExportSafetySnapshot = { onReady -> viewModel.exportSafetySnapshot(onReady) },
                                    onInspectBackupJson = { json -> viewModel.inspectBackupJson(json) },
                                    onRestoreBackup = { phrase, json, options, onDone ->
                                        viewModel.restoreBackup(phrase, json, options, doneMsg, onDone)
                                    },
                                    onResetAll = { phrase, mode, onDone ->
                                        viewModel.resetAllData(phrase, mode, doneMsg, onDone)
                                    },
                                    onRollbackSafety = { onDone ->
                                        viewModel.rollbackToSafetySnapshot(doneMsg, onDone)
                                    },
                                    onManageRecord = { table, id, act, vals, reason ->
                                        viewModel.manageBusinessRecord(table, id, act, vals, reason, doneMsg)
                                    },
                                                                         onCreateUser = { n, p, e, pwd, role, perms ->
                                         viewModel.createUser(n, p, e, pwd, role, perms, doneMsg)
                                     },
                                     onShowToast = { viewModel.showMessage(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = str(StrKey.menu),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${user.fullName} · ${userRoleDisplayLabel(user.role)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.clickable {
                            viewModel.setLang(if (lang == AppLang.BN) AppLang.EN else AppLang.BN)
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Language,
                                contentDescription = str(StrKey.language),
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (lang == AppLang.BN) "EN" else "বাংলা",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val sheetCols = if (maxWidth >= 560.dp) 3 else 2
                    val tileWidth = (maxWidth - (10.dp * (sheetCols - 1))) / sheetCols
                    val compactTile = tileWidth < 175.dp
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        allowedRoutes.chunked(sheetCols).forEach { rowRoutes ->
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowRoutes.forEach { route ->
                                    val selected = currentRoute == route
                                    Surface(
                                        onClick = {
                                            navigateTo(route, resetRoot = route == AppRoute.DASHBOARD)
                                            showMoreSheet = false
                                        },
                                        shape = FirozaCardShape,
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .minimumInteractiveComponentSize()
                                            .testTag("sheet_nav_${route.name.lowercase()}")
                                    ) {
                                        if (compactTile) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = if (selected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.surface
                                                    ) {
                                                        Icon(
                                                            imageVector = if (selected) route.selectedIcon else route.unselectedIcon,
                                                            contentDescription = str(route.key),
                                                            tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                                            else MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.padding(8.dp).size(20.dp)
                                                        )
                                                    }
                                                    if (selected) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(MaterialTheme.colorScheme.primary)
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.height(8.dp))
                                                Text(
                                                    text = str(route.key),
                                                    style = MaterialTheme.typography.titleSmall.copy(lineHeight = 19.sp),
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                                    else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 3,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (selected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.surface
                                                ) {
                                                    Icon(
                                                        imageVector = if (selected) route.selectedIcon else route.unselectedIcon,
                                                        contentDescription = str(route.key),
                                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(8.dp).size(20.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = str(route.key),
                                                        style = MaterialTheme.typography.labelLarge.copy(lineHeight = 19.sp),
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                                        else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 3,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (selected) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.primary)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                repeat(sheetCols - rowRoutes.size) {
                                    Spacer(Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(str(StrKey.signOutPendingTitle)) },
            text = { Text(str(StrKey.signOutPendingBody)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = FirozaButtonShape,
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut()
                    },
                    modifier = Modifier.testTag("confirm_signout_btn")
                ) { Text(str(StrKey.signOutAnyway)) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }, shape = FirozaButtonShape) { Text(str(StrKey.cancel)) }
            }
        )
    }

    if (showImeiTracker) {
        ImeiTrackerDialog(
            onLookupImei = { viewModel.lookupImeiLifecycle(it) },
            onDismiss = { showImeiTracker = false }
        )
    }
}

private fun bottomNavLabel(route: AppRoute, lang: AppLang): String {
    val bn = lang == AppLang.BN
    return when (route) {
        AppRoute.DASHBOARD -> if (bn) "হোম" else "Home"
        AppRoute.PRODUCTS -> if (bn) "পণ্য" else "Products"
        AppRoute.STOCK_ISSUE -> if (bn) "ইস্যু" else "Issue"
        AppRoute.SALES -> if (bn) "বিক্রয়" else "Sales"
        AppRoute.RETAILERS -> if (bn) "দোকান" else "Retailers"
        AppRoute.SALESMEN -> if (bn) "SR দল" else "Team"
        AppRoute.SETTLEMENT -> if (bn) "জমা-ফেরত" else "Settle"
        AppRoute.SUPPLIER_DUES -> if (bn) "সাপ্লায়ার" else "Suppliers"
        AppRoute.EXPENSES -> if (bn) "খরচ" else "Expenses"
        AppRoute.ARCHIVE -> if (bn) "আর্কাইভ" else "Archive"
        AppRoute.USER_ACCESS -> if (bn) "অ্যাক্সেস" else "Access"
        AppRoute.SETTINGS -> if (bn) "সেটিংস" else "Settings"
    }
}

@Composable
private fun FirozaBottomNavBar(
    tabs: List<AppRoute>,
    currentRoute: AppRoute,
    onSelectRoute: (AppRoute) -> Unit,
    onOpenMore: () -> Unit
) {
    val lang = LocalAppLang.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 2.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.78f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { route ->
                    val selected = currentRoute == route
                    BottomNavItemCell(
                        label = bottomNavLabel(route, lang),
                        accessibilityLabel = str(route.key),
                        icon = if (selected) route.selectedIcon else route.unselectedIcon,
                        selected = selected,
                        onClick = { onSelectRoute(route) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bottom_nav_${route.name.lowercase()}")
                    )
                }
                val moreSelected = currentRoute !in tabs
                BottomNavItemCell(
                    label = str(StrKey.more),
                    accessibilityLabel = str(StrKey.more),
                    icon = if (moreSelected) Icons.Filled.Apps else Icons.Outlined.Apps,
                    selected = moreSelected,
                    onClick = onOpenMore,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bottom_nav_more")
                )
            }
        }
    }
}

@Composable
private fun BottomNavItemCell(
    label: String,
    accessibilityLabel: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        animationSpec = tween(200),
        label = "nav_pill_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(200),
        label = "nav_content_color"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "nav_icon_scale"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false),
                onClick = onClick
            )
            .minimumInteractiveComponentSize()
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(pillBg)
                .padding(horizontal = 12.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = accessibilityLabel,
                tint = contentColor,
                modifier = Modifier
                    .size(21.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                lineHeight = 15.sp
            ),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = contentColor,
            textAlign = TextAlign.Center,
            softWrap = true,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 1.dp)
        )
    }
}
