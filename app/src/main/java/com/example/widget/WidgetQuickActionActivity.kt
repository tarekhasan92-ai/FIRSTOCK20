package com.example.widget

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.FirozaApplication
import com.example.R
import com.example.data.repository.FirozaRepository
import com.example.i18n.AppLang
import com.example.i18n.LocalAppLang
import com.example.i18n.StrKey
import com.example.i18n.str
import com.example.ui.components.FirozaButtonShape
import com.example.ui.components.FirozaFieldShape
import com.example.ui.components.FirozaResponsivePair
import com.example.ui.components.firozaFieldColors
import com.example.ui.theme.FirozaTheme
import kotlinx.coroutines.launch

class WidgetQuickActionActivity : ComponentActivity() {

    private var activeOpState = mutableStateOf(WidgetOverlayOps.OP_QUICK_SALE)
    private var initialRetailerIdState = mutableStateOf<String?>(null)
    private var initialSalesmanIdState = mutableStateOf<String?>(null)
    private var initialProductIdState = mutableStateOf<String?>(null)
    private var initialSupplierState = mutableStateOf<String?>(null)
    private var initialImeiState = mutableStateOf<String?>(null)
    private var autoScanState = mutableStateOf(false)
    private var launchNonceState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        readExtras(intent)

        val app = application as FirozaApplication
        val repo = app.repository

        setContent {
            val lang by repo.langFlow.collectAsState(initial = AppLang.BN)
            val user by repo.currentUserFlow.collectAsState(initial = null)
            val products by repo.observeProductStockRows().collectAsState(initial = emptyList())
            val imeis by repo.allImeisFlow.collectAsState(initial = emptyList())
            val movements by repo.allMovementsFlow.collectAsState(initial = emptyList())
            val receipts by repo.allStockReceiptsFlow.collectAsState(initial = emptyList())
            val users by repo.allUsersFlow.collectAsState(initial = emptyList())
            val supplierBalances by repo.observeSupplierBalances("", "").collectAsState(initial = emptyList())
            val dealerRisks by repo.observeDealerRisks().collectAsState(initial = emptyList())
            val salesmanRows by repo.observeSalesmanDashboardRows().collectAsState(initial = emptyList())
            val retailers by remember(user) {
                val u = user
                if (u != null && u.active) repo.observeRetailerBalances(u)
                else kotlinx.coroutines.flow.flowOf(emptyList())
            }.collectAsState(initial = emptyList())

            val salesmanCashMap = remember(salesmanRows) {
                salesmanRows.associate { it.salesmanId to it.cashInHand }
            }

            FirozaTheme {
                CompositionLocalProvider(LocalAppLang provides lang) {
                    val op = activeOpState.value
                    val launchNonce = launchNonceState.intValue
                    var busy by remember(op, launchNonce) { mutableStateOf(false) }
                    var errorText by remember(op, launchNonce) { mutableStateOf<String?>(null) }

                    val opTitle = when (op) {
                        WidgetOverlayOps.OP_QUICK_SALE -> str(StrKey.newSale)
                        WidgetOverlayOps.OP_COLLECT_PAYMENT -> str(StrKey.collectPayment)
                        WidgetOverlayOps.OP_DEPOSIT -> str(StrKey.deposit)
                        WidgetOverlayOps.OP_STOCK_ISSUE -> str(StrKey.stockIssue)
                        WidgetOverlayOps.OP_RETURN_DAMAGE -> str(StrKey.returnGoods)
                        WidgetOverlayOps.OP_RECEIVE_STOCK -> str(StrKey.receiveStock)
                        WidgetOverlayOps.OP_PAY_SUPPLIER -> str(StrKey.paySupplier)
                        WidgetOverlayOps.OP_IMEI_LOOKUP -> str(StrKey.imeiLookupTitle)
                        WidgetOverlayOps.OP_DEALER_BLOCK -> str(StrKey.dealerRiskWidgetTitle)
                        else -> str(StrKey.quickActions)
                    }

                    val targetAppRoute = when (op) {
                        WidgetOverlayOps.OP_QUICK_SALE -> "SALES"
                        WidgetOverlayOps.OP_COLLECT_PAYMENT -> "RETAILERS"
                        WidgetOverlayOps.OP_DEPOSIT, WidgetOverlayOps.OP_RETURN_DAMAGE -> "SETTLEMENT"
                        WidgetOverlayOps.OP_STOCK_ISSUE -> "STOCK_ISSUE"
                        WidgetOverlayOps.OP_RECEIVE_STOCK, WidgetOverlayOps.OP_IMEI_LOOKUP -> "PRODUCTS"
                        WidgetOverlayOps.OP_PAY_SUPPLIER -> "SUPPLIER_DUES"
                        else -> "DASHBOARD"
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { finish() }
                            .systemBarsPadding()
                            .imePadding()
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp,
                            shadowElevation = 10.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .heightIn(max = 700.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { /* consume clicks inside card */ }
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                // Floating Overlay Header
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.firoza_logo),
                                        contentDescription = null,
                                        modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = opTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        user?.let { u ->
                                            Text(
                                                text = u.fullName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            startActivity(WidgetDeepLinks.launchIntent(this@WidgetQuickActionActivity, targetAppRoute))
                                            finish()
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.OpenInNew,
                                            contentDescription = str(StrKey.openFullApp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { finish() }) {
                                        Icon(Icons.Default.Close, contentDescription = str(StrKey.cancel))
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (!errorText.isNullOrBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = FirozaFieldShape,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = errorText!!,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }

                                    val current = user
                                    if (current == null || !current.active) {
                                        InlineWidgetSignInCard(
                                            repo = repo,
                                            busy = busy,
                                            onSetBusy = { busy = it },
                                            onError = { errorText = it },
                                            onSignedIn = { app.requestWidgetRefresh() }
                                        )
                                    } else {
                                        val finishSuccess: (String) -> Unit = { msg ->
                                            app.requestWidgetRefresh()
                                            Toast.makeText(this@WidgetQuickActionActivity, msg, Toast.LENGTH_SHORT).show()
                                            finish()
                                        }
                                        key(op, launchNonce) {
                                            when (op) {
                                                WidgetOverlayOps.OP_QUICK_SALE -> QuickSaleOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    products = products,
                                                    imeis = imeis,
                                                    movements = movements,
                                                    retailers = retailers,
                                                    users = users,
                                                    initialSalesmanId = initialSalesmanIdState.value,
                                                    initialRetailerId = initialRetailerIdState.value,
                                                    initialProductId = initialProductIdState.value,
                                                    initialImei = initialImeiState.value,
                                                    autoScan = autoScanState.value,
                                                    autoStartNonce = launchNonce,
                                                    busy = busy,
                                                    onSetBusy = { busy = it },
                                                    onError = { errorText = it },
                                                    onSwitchToCollect = { rid ->
                                                        initialRetailerIdState.value = rid
                                                        activeOpState.value = WidgetOverlayOps.OP_COLLECT_PAYMENT
                                                    },
                                                    onCompleted = finishSuccess
                                                )
                                                WidgetOverlayOps.OP_COLLECT_PAYMENT -> CollectPaymentOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    retailers = retailers,
                                                    initialRetailerId = initialRetailerIdState.value,
                                                    busy = busy,
                                                    onSetBusy = { busy = it },
                                                    onError = { errorText = it },
                                                    onCompleted = finishSuccess
                                                )
                                                WidgetOverlayOps.OP_DEPOSIT -> DepositOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    users = users,
                                                    salesmanCashMap = salesmanCashMap,
                                                    initialSalesmanId = initialSalesmanIdState.value,
                                                    busy = busy,
                                                    onSetBusy = { busy = it },
                                                    onError = { errorText = it },
                                                    onCompleted = finishSuccess
                                                )
                                                WidgetOverlayOps.OP_STOCK_ISSUE -> StockIssueOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    products = products,
                                                    imeis = imeis,
                                                    users = users,
                                                    initialSalesmanId = initialSalesmanIdState.value,
                                                    initialImei = initialImeiState.value,
                                                    autoScan = autoScanState.value,
                                                    autoStartNonce = launchNonce,
                                                    busy = busy,
                                                    onSetBusy = { busy = it },
                                                    onError = { errorText = it },
                                                    onCompleted = finishSuccess
                                                )
                                                WidgetOverlayOps.OP_RETURN_DAMAGE -> ReturnDamageOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    products = products,
                                                    imeis = imeis,
                                                    movements = movements,
                                                    users = users,
                                                    initialSalesmanId = initialSalesmanIdState.value,
                                                    busy = busy,
                                                    onSetBusy = { busy = it },
                                                    onError = { errorText = it },
                                                    onCompleted = finishSuccess
                                                )
                                                WidgetOverlayOps.OP_RECEIVE_STOCK -> ReceiveStockOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    products = products,
                                                    receipts = receipts,
                                                    initialProductId = initialProductIdState.value,
                                                    busy = busy,
                                                    onSetBusy = { busy = it },
                                                    onError = { errorText = it },
                                                    onCompleted = finishSuccess
                                                )
                                                WidgetOverlayOps.OP_PAY_SUPPLIER -> PaySupplierOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    suppliers = supplierBalances,
                                                    initialSupplier = initialSupplierState.value,
                                                    busy = busy,
                                                    onSetBusy = { busy = it },
                                                    onError = { errorText = it },
                                                    onCompleted = finishSuccess
                                                )
                                                WidgetOverlayOps.OP_IMEI_LOOKUP -> ImeiLookupOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    initialImei = initialImeiState.value,
                                                    autoScan = autoScanState.value,
                                                    autoStartNonce = launchNonce,
                                                    onTriggerSell = { imei, smId ->
                                                        initialImeiState.value = imei
                                                        initialSalesmanIdState.value = smId
                                                        autoScanState.value = false
                                                        activeOpState.value = WidgetOverlayOps.OP_QUICK_SALE
                                                    },
                                                    onTriggerIssue = { imei ->
                                                        initialImeiState.value = imei
                                                        autoScanState.value = false
                                                        activeOpState.value = WidgetOverlayOps.OP_STOCK_ISSUE
                                                    }
                                                )
                                                WidgetOverlayOps.OP_DEALER_BLOCK -> DealerBlockOverlayForm(
                                                    user = current,
                                                    repo = repo,
                                                    riskRows = dealerRisks,
                                                    initialRetailerId = initialRetailerIdState.value,
                                                    busy = busy,
                                                    onSetBusy = { busy = it },
                                                    onError = { errorText = it },
                                                    onSwitchToCollect = { rid ->
                                                        initialRetailerIdState.value = rid
                                                        activeOpState.value = WidgetOverlayOps.OP_COLLECT_PAYMENT
                                                    },
                                                    onCompleted = finishSuccess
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
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
    }

    private fun readExtras(intent: Intent?) {
        intent ?: return
        activeOpState.value = intent.getStringExtra(WidgetOverlayOps.EXTRA_OP) ?: WidgetOverlayOps.OP_QUICK_SALE
        initialRetailerIdState.value = intent.getStringExtra(WidgetOverlayOps.EXTRA_RETAILER_ID)
        initialSalesmanIdState.value = intent.getStringExtra(WidgetOverlayOps.EXTRA_SALESMAN_ID)
        initialProductIdState.value = intent.getStringExtra(WidgetOverlayOps.EXTRA_PRODUCT_ID)
        initialSupplierState.value = intent.getStringExtra(WidgetOverlayOps.EXTRA_SUPPLIER)
        initialImeiState.value = intent.getStringExtra(WidgetOverlayOps.EXTRA_IMEI)
        autoScanState.value = intent.getBooleanExtra(WidgetOverlayOps.EXTRA_AUTO_SCAN, false)
        launchNonceState.intValue += 1
    }
}

@Composable
private fun InlineWidgetSignInCard(
    repo: FirozaRepository,
    busy: Boolean,
    onSetBusy: (Boolean) -> Unit,
    onError: (String?) -> Unit,
    onSignedIn: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val bn = LocalAppLang.current == AppLang.BN
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = if (bn) "হোম স্ক্রিন থেকেই সাইন ইন করুন" else "Sign in right from the home screen",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it; onError(null) },
            label = { Text(str(StrKey.email)) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it; onError(null) },
            label = { Text(str(StrKey.password)) },
            singleLine = true,
            shape = FirozaFieldShape,
            colors = firozaFieldColors(),
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        FirozaResponsivePair(
            spacing = 8.dp,
            first = { mod ->
                OutlinedButton(
                    onClick = {
                        email = FirozaRepository.DEMO_OWNER_EMAIL
                        password = FirozaRepository.DEMO_OWNER_PASS
                    },
                    shape = FirozaButtonShape,
                    modifier = mod.heightIn(min = 44.dp)
                ) {
                    Text(str(StrKey.quickSignInOwner), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            second = { mod ->
                OutlinedButton(
                    onClick = {
                        email = FirozaRepository.DEMO_SALESMAN_EMAIL
                        password = FirozaRepository.DEMO_SALESMAN_PASS
                    },
                    shape = FirozaButtonShape,
                    modifier = mod.heightIn(min = 44.dp)
                ) {
                    Text(str(StrKey.quickSignInSalesman), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        )
        Button(
            onClick = {
                scope.launch {
                    onSetBusy(true)
                    onError(null)
                    try {
                        repo.signIn(email, password)
                        onSignedIn()
                    } catch (e: Exception) {
                        onError(e.message ?: "Sign in failed")
                    } finally {
                        onSetBusy(false)
                    }
                }
            },
            enabled = !busy && email.isNotBlank() && password.isNotBlank(),
            shape = FirozaButtonShape,
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(str(StrKey.signIn))
        }
    }
}
