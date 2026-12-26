package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.SupabaseArchiveClient
import com.example.domain.RetailerLedgerEntry
import com.example.domain.TroyeeCashBookRow
import com.example.domain.TroyeeCustomerRow
import com.example.domain.TroyeeInvoiceItemRow
import com.example.domain.TroyeePurchaseInvoiceRow
import com.example.domain.TroyeeReceivableRow
import com.example.domain.TroyeeSalesInvoiceRow
import com.example.domain.UnifiedCustomerStatement
import com.example.domain.UnifiedStatementBuilder
import com.example.util.Formatters

/**
 * Self-contained real-database Customer Statement dialog callable directly from RetailersScreen.
 * Merges Supabase historical sales invoices, receivables & cash book receipts with live
 * post-migration Room ledger entries (automatically excluding tr-open-* opening checkpoints).
 */
@Composable
fun ConnectedCustomerStatementDialog(
    customerId: String,
    customerName: String,
    fallbackLiveDue: Double,
    liveLedgerEntries: List<RetailerLedgerEntry>,
    bn: Boolean,
    onDismiss: () -> Unit
) {
    val client = remember { SupabaseArchiveClient() }
    var loading by remember(customerId) { mutableStateOf(true) }
    var error by remember(customerId) { mutableStateOf<String?>(null) }
    var salesInvoices by remember(customerId) { mutableStateOf<List<TroyeeSalesInvoiceRow>>(emptyList()) }
    var receivables by remember(customerId) { mutableStateOf<List<TroyeeReceivableRow>>(emptyList()) }
    var cashBook by remember(customerId) { mutableStateOf<List<TroyeeCashBookRow>>(emptyList()) }
    var master by remember(customerId) { mutableStateOf<TroyeeCustomerRow?>(null) }
    var selectedInvoice by remember { mutableStateOf<TroyeeSalesInvoiceRow?>(null) }
    var invoiceItems by remember { mutableStateOf<List<TroyeeInvoiceItemRow>>(emptyList()) }
    var invoiceLoading by remember { mutableStateOf(false) }

    LaunchedEffect(customerId, customerName) {
        loading = true
        error = null
        try {
            master = runCatching { client.fetchCustomerByIdOrName(customerId, customerName) }.getOrNull()
            salesInvoices = runCatching { client.fetchCustomerSalesInvoices(customerId, customerName) }.getOrDefault(emptyList())
            receivables = runCatching { client.fetchCustomerReceivables(customerId, customerName) }.getOrDefault(emptyList())
            cashBook = runCatching { client.fetchCustomerCashBookEntries(customerName) }.getOrDefault(emptyList())
        } catch (e: Exception) {
            error = e.message ?: if (bn) "ডাটা লোড করা যায়নি" else "Failed to load history"
        } finally {
            loading = false
        }
    }

    val statement: UnifiedCustomerStatement = remember(
        customerName, master, salesInvoices, cashBook, liveLedgerEntries, fallbackLiveDue
    ) {
        UnifiedStatementBuilder.buildCustomerStatement(
            customerName = customerName,
            customerMaster = master,
            salesInvoices = salesInvoices,
            cashBookEntries = cashBook,
            liveLedgerEntries = liveLedgerEntries,
            fallbackLiveDue = fallbackLiveDue
        )
    }

    val subtitle = buildString {
        append(if (bn) "পূর্ণ কাস্টমার লেজার ও লেনদেন ইতিহাস" else "Unified Account Ledger & History")
        master?.mobile?.takeIf { it.isNotBlank() }?.let { append(" • $it") }
    }

    LaunchedEffect(selectedInvoice?.id) {
        val inv = selectedInvoice ?: return@LaunchedEffect
        invoiceLoading = true
        invoiceItems = runCatching { client.fetchSalesInvoiceItems(inv.id) }.getOrDefault(emptyList())
        invoiceLoading = false
    }

    CustomerHistoryDrilldownDialog(
        customerName = customerName,
        summarySubtitle = subtitle,
        loading = loading,
        error = error,
        salesInvoices = salesInvoices,
        receivables = receivables,
        cashBookEntries = cashBook,
        unifiedStatement = statement,
        bn = bn,
        onOpenSalesInvoice = { selectedInvoice = it },
        onDismiss = onDismiss
    )

    selectedInvoice?.let { inv ->
        InvoiceLineItemsPreviewDialog(
            title = if (bn) "বিক্রয় ইনভয়েস #${inv.invoiceNo}" else "Sales Invoice #${inv.invoiceNo}",
            subtitle = "${inv.invoiceDate ?: "-"} • ${Formatters.money(inv.totalAmount)}",
            loading = invoiceLoading,
            items = invoiceItems,
            bn = bn,
            onDismiss = { selectedInvoice = null }
        )
    }
}

/**
 * Self-contained Supplier History dialog callable directly from SupplierDuesScreen.
 */
@Composable
fun ConnectedSupplierHistoryDialog(
    supplierName: String,
    bn: Boolean,
    onDismiss: () -> Unit
) {
    val client = remember { SupabaseArchiveClient() }
    var loading by remember(supplierName) { mutableStateOf(true) }
    var error by remember(supplierName) { mutableStateOf<String?>(null) }
    var purchases by remember(supplierName) { mutableStateOf<List<TroyeePurchaseInvoiceRow>>(emptyList()) }
    var salesAsParty by remember(supplierName) { mutableStateOf<List<TroyeeSalesInvoiceRow>>(emptyList()) }
    var selectedPurchase by remember { mutableStateOf<TroyeePurchaseInvoiceRow?>(null) }
    var selectedSale by remember { mutableStateOf<TroyeeSalesInvoiceRow?>(null) }
    var items by remember { mutableStateOf<List<TroyeeInvoiceItemRow>>(emptyList()) }
    var itemsLoading by remember { mutableStateOf(false) }

    LaunchedEffect(supplierName) {
        loading = true
        error = null
        try {
            val supRow = runCatching { client.fetchSuppliers(supplierName).firstOrNull { it.name.equals(supplierName, ignoreCase = true) } }.getOrNull()
            val supId = supRow?.id.orEmpty()
            purchases = runCatching { client.fetchSupplierPurchaseInvoices(supId, supplierName) }.getOrDefault(emptyList())
            salesAsParty = runCatching { client.fetchSupplierSalesInvoices(supId, supplierName) }.getOrDefault(emptyList())
        } catch (e: Exception) {
            error = e.message ?: if (bn) "ডাটা লোড করা যায়নি" else "Failed to load history"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(selectedPurchase?.id, selectedSale?.id) {
        val p = selectedPurchase
        val s = selectedSale
        if (p == null && s == null) return@LaunchedEffect
        itemsLoading = true
        items = when {
            p != null -> runCatching { client.fetchPurchaseInvoiceItems(p.id) }.getOrDefault(emptyList())
            s != null -> runCatching { client.fetchSalesInvoiceItems(s.id) }.getOrDefault(emptyList())
            else -> emptyList()
        }
        itemsLoading = false
    }

    SupplierHistoryDrilldownDialog(
        supplierName = supplierName,
        summarySubtitle = if (bn) "ক্রয় ও ডুয়াল-রোল লেনদেন ইতিহাস" else "Purchase & Dual-Role History",
        loading = loading,
        error = error,
        purchaseInvoices = purchases,
        salesInvoicesAsParty = salesAsParty,
        bn = bn,
        onOpenPurchaseInvoice = { selectedSale = null; selectedPurchase = it },
        onOpenSalesInvoice = { selectedPurchase = null; selectedSale = it },
        onDismiss = onDismiss
    )

    val activeTitle = selectedPurchase?.let { if (bn) "ক্রয় ইনভয়েস #${it.invoiceNo}" else "Purchase #${it.invoiceNo}" }
        ?: selectedSale?.let { if (bn) "বিক্রয় ইনভয়েস #${it.invoiceNo}" else "Sales #${it.invoiceNo}" }
    if (activeTitle != null) {
        val sub = selectedPurchase?.let { "${it.invoiceDate ?: "-"} • ${Formatters.money(it.totalAmount)}" }
            ?: selectedSale?.let { "${it.invoiceDate ?: "-"} • ${Formatters.money(it.totalAmount)}" }.orEmpty()
        InvoiceLineItemsPreviewDialog(
            title = activeTitle,
            subtitle = sub,
            loading = itemsLoading,
            items = items,
            bn = bn,
            onDismiss = { selectedPurchase = null; selectedSale = null }
        )
    }
}

/**
 * Self-contained Product Movement dialog callable directly from ProductsScreen.
 */
@Composable
fun ConnectedProductMovementDialog(
    productName: String,
    bn: Boolean,
    onDismiss: () -> Unit
) {
    val client = remember { SupabaseArchiveClient() }
    var loading by remember(productName) { mutableStateOf(true) }
    var error by remember(productName) { mutableStateOf<String?>(null) }
    var salesMoves by remember(productName) { mutableStateOf<List<TroyeeInvoiceItemRow>>(emptyList()) }
    var purchaseMoves by remember(productName) { mutableStateOf<List<TroyeeInvoiceItemRow>>(emptyList()) }

    LaunchedEffect(productName) {
        loading = true
        error = null
        try {
            salesMoves = runCatching { client.fetchProductSalesMovement(productName) }.getOrDefault(emptyList())
            purchaseMoves = runCatching { client.fetchProductPurchaseMovement(productName) }.getOrDefault(emptyList())
        } catch (e: Exception) {
            error = e.message ?: if (bn) "মুভমেন্ট লোড করা যায়নি" else "Failed to load movement"
        } finally {
            loading = false
        }
    }

    ProductMovementDrilldownDialog(
        productName = productName,
        summarySubtitle = if (bn) "বিক্রয় ও ক্রয় মুভমেন্ট ইতিহাস" else "Sales & Purchase Movement History",
        loading = loading,
        error = error,
        salesLines = salesMoves,
        purchaseLines = purchaseMoves,
        bn = bn,
        onDismiss = onDismiss
    )
}

@Composable
private fun InvoiceLineItemsPreviewDialog(
    title: String,
    subtitle: String,
    loading: Boolean,
    items: List<TroyeeInvoiceItemRow>,
    bn: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            when {
                loading -> Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator()
                }
                items.isEmpty() -> Text(if (bn) "কোনো আইটেম পাওয়া যায়নি।" else "No line items found.")
                else -> LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(items, key = { it.id }) { item ->
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.productName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(Formatters.money(item.lineTotal), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                "${item.qty} pcs × ${Formatters.money(item.rate)}" + (if (item.bonusQty > 0) " (+${item.bonusQty} bonus)" else ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (bn) "বন্ধ করুন" else "Close") }
        }
    )
}
