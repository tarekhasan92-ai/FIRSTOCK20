package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.ExpenseEntity
import com.example.data.local.UserEntity
import com.example.domain.BulkVoucherImportLine
import com.example.domain.CurrentUser
import com.example.domain.RecordUpdateValues
import com.example.ui.components.VoucherExcelImportDialog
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
import com.example.ui.components.FirozaSectionCard
import com.example.ui.components.RecordActionDialog
import com.example.ui.components.RecordActionsInline
import com.example.ui.components.RecordEditKind
import com.example.ui.components.StatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.firozaFieldColors
import com.example.util.Formatters
import com.example.util.PrintAndExport

private val EXPENSE_CATEGORY_KEYS = listOf(
    "rent",
    "salary",
    "transport",
    "utility",
    "marketing",
    "other"
)

@Composable
fun ExpensesScreen(
    user: CurrentUser,
    expenses: List<ExpenseEntity>,
    users: List<UserEntity>,
    busy: Boolean,
    onAddExpense: (
        category: String,
        title: String,
        amount: Double,
        salesmanId: String?,
        spentOn: String,
        note: String?
    ) -> Unit,
    onManageRecord: (table: String, id: String, action: String, values: RecordUpdateValues?, reason: String) -> Unit,
    onBulkImportVouchersExcel: ((lines: List<BulkVoucherImportLine>, onDone: () -> Unit) -> Unit)? = null,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val salesmen = remember(users) { users.filter { it.role == "salesman" && it.active } }
    val userById = remember(users) { users.associateBy { it.id } }

    var category by remember { mutableStateOf("transport") }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedSalesmanId by remember(user.id) {
        mutableStateOf(if (user.isAdmin) "" else user.id)
    }
    var spentOn by remember { mutableStateOf(Formatters.todayIsoDhaka()) }
    var note by remember { mutableStateOf("") }

    var search by remember { mutableStateOf("") }
    var filterCat by remember { mutableStateOf("all") }
    var editTarget by remember { mutableStateOf<ExpenseEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ExpenseEntity?>(null) }
    var showVoucherImportDialog by remember { mutableStateOf(false) }

    @Composable
    fun categoryLabel(key: String): String = when (key) {
        "rent" -> str(StrKey.expenseRent)
        "salary" -> str(StrKey.expenseSalary)
        "transport" -> str(StrKey.expenseTransport)
        "utility" -> str(StrKey.expenseUtility)
        "marketing" -> str(StrKey.expenseMarketing)
        else -> str(StrKey.expenseOther)
    }

    val visibleExpenses = remember(expenses, user.id, user.isAdmin, search, filterCat) {
        val q = search.trim().lowercase()
        expenses.filter { e ->
            val owned = user.isAdmin || e.createdBy == user.id || e.salesmanId == user.id
            val matchCat = filterCat == "all" || e.category.equals(filterCat, ignoreCase = true)
            val smName = e.salesmanId?.let { userById[it]?.fullName }?.lowercase() ?: ""
            val matchQ = q.isEmpty() || e.title.lowercase().contains(q) ||
                e.category.lowercase().contains(q) ||
                (e.note?.lowercase()?.contains(q) == true) ||
                smName.contains(q)
            owned && matchCat && matchQ
        }
    }

    val monthPrefix = Formatters.todayIsoDhaka().take(7) // YYYY-MM
    val monthTotal = remember(visibleExpenses, monthPrefix) {
        visibleExpenses.filter { it.spentOn.startsWith(monthPrefix) }.sumOf { it.amount }
    }
    val allTotal = remember(visibleExpenses) { visibleExpenses.sumOf { it.amount } }

    val lang = LocalAppLang.current
    val csvHeaders = listOf(str(StrKey.date), str(StrKey.expenseCategory), str(StrKey.expenseTitle), str(StrKey.amount), str(StrKey.salesman), str(StrKey.note))
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            val bytes = PrintAndExport.buildCsvBytes(
                headers = csvHeaders,
                rows = visibleExpenses.map {
                    listOf(
                        it.spentOn,
                        it.category,
                        it.title,
                        it.amount.toString(),
                        it.salesmanId?.let { sid -> userById[sid]?.fullName } ?: "",
                        it.note ?: ""
                    )
                }
            )
            PrintAndExport.writeBytesToUri(context, uri, bytes)
            onShowToast("CSV exported")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "kpi") {
            Row(
                modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    label = str(StrKey.monthExpenses),
                    value = Formatters.money(monthTotal),
                    highlightColor = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                StatCard(
                    label = str(StrKey.totalExpenses),
                    value = Formatters.money(allTotal),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        item(key = "add_expense") {
            Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                FirozaSectionCard(title = str(StrKey.addExpense)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FirozaResponsivePair(
                            minTwoColumnWidth = 280.dp,
                            spacing = 8.dp,
                            first = { mod ->
                                val catLabels = EXPENSE_CATEGORY_KEYS.associateWith { categoryLabel(it) }
                                FirozaEntityDropdown(
                                    label = str(StrKey.expenseCategory),
                                    selectedText = catLabels[category] ?: category,
                                    items = EXPENSE_CATEGORY_KEYS,
                                    itemLabel = { catLabels[it] ?: it },
                                    isSelected = { it == category },
                                    leadingIcon = Icons.Default.Category,
                                    onSelect = { category = it },
                                    modifier = mod.testTag("expense_category_dropdown")
                                )
                            },
                            second = { mod ->
                                DateInputField(
                                    value = spentOn,
                                    onValueChange = { spentOn = it },
                                    label = str(StrKey.date),
                                    allowClear = false,
                                    modifier = mod
                                )
                            }
                        )

                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text(str(StrKey.expenseTitle)) },
                            singleLine = true,
                            shape = FirozaFieldShape,
                            colors = firozaFieldColors(),
                            modifier = Modifier.fillMaxWidth().testTag("expense_title_input")
                        )

                        FirozaResponsivePair(
                            minTwoColumnWidth = 280.dp,
                            spacing = 8.dp,
                            first = { mod ->
                                OutlinedTextField(
                                    value = amountText,
                                    onValueChange = { amountText = it },
                                    label = { Text(str(StrKey.amount)) },
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = mod.testTag("expense_amount_input")
                                )
                            },
                            second = { mod ->
                                OutlinedTextField(
                                    value = note,
                                    onValueChange = { note = it },
                                    label = { Text(str(StrKey.note)) },
                                    singleLine = true,
                                    shape = FirozaFieldShape,
                                    colors = firozaFieldColors(),
                                    modifier = mod
                                )
                            }
                        )

                        if (user.isAdmin && salesmen.isNotEmpty()) {
                            val generalLabel = str(StrKey.expenseOther)
                            val options = remember(salesmen) { listOf<UserEntity?>(null) + salesmen }
                            val selectedSm = salesmen.find { it.id == selectedSalesmanId }
                            FirozaEntityDropdown(
                                label = if (lang == AppLang.BN) "${str(StrKey.salesman)} (ঐচ্ছিক)" else "${str(StrKey.salesman)} (Optional)",
                                selectedText = selectedSm?.fullName ?: generalLabel,
                                items = options,
                                itemLabel = { it?.fullName ?: generalLabel },
                                isSelected = { (it?.id ?: "") == selectedSalesmanId },
                                leadingIcon = Icons.Default.Person,
                                onSelect = { selectedSalesmanId = it?.id ?: "" },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Button(
                            onClick = {
                                val amt = amountText.toDoubleOrNull() ?: 0.0
                                if (title.isBlank() || amt <= 0) {
                                    onShowToast("Enter expense title & positive amount")
                                    return@Button
                                }
                                onAddExpense(
                                    category,
                                    title,
                                    amt,
                                    selectedSalesmanId.ifBlank { null },
                                    spentOn.ifBlank { Formatters.todayIsoDhaka() },
                                    note.ifBlank { null }
                                )
                                title = ""
                                amountText = ""
                                note = ""
                            },
                            enabled = !busy && title.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0,
                            shape = FirozaButtonShape,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("expense_add_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(str(StrKey.addExpense))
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
                        placeholder = { Text(if (lang == AppLang.BN) "খুঁজুন..." else "Search...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = FirozaFieldShape,
                        colors = firozaFieldColors(),
                        modifier = Modifier.weight(1f).testTag("expense_search_input")
                    )
                    if (user.isAdmin && onBulkImportVouchersExcel != null) {
                        OutlinedButton(
                            onClick = { showVoucherImportDialog = true },
                            shape = FirozaButtonShape,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.height(56.dp).testTag("expense_voucher_excel_btn")
                        ) {
                            Icon(
                                Icons.Default.UploadFile,
                                contentDescription = if (lang == AppLang.BN) "ভাউচার এক্সেল ইমপোর্ট" else "Import Voucher Excel"
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { exportLauncher.launch("firoza_expenses.csv") },
                        shape = FirozaButtonShape,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.height(56.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = str(StrKey.export))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterCat == "all",
                        onClick = { filterCat = "all" },
                        label = { Text(str(StrKey.allCategories)) }
                    )
                    EXPENSE_CATEGORY_KEYS.forEach { catKey ->
                        FilterChip(
                            selected = filterCat == catKey,
                            onClick = { filterCat = catKey },
                            label = { Text(categoryLabel(catKey)) }
                        )
                    }
                }
            }
        }

        if (visibleExpenses.isEmpty()) {
            item(key = "empty") {
                Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth()) {
                    EmptyStateBanner(message = str(StrKey.noData))
                }
            }
        } else {
            items(visibleExpenses, key = { it.id }) { e ->
                Card(
                    modifier = Modifier.widthIn(max = 880.dp).fillMaxWidth(),
                    shape = FirozaCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    text = categoryLabel(e.category),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(e.spentOn, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            val meta = listOfNotNull(
                                e.salesmanId?.let { userById[it]?.fullName },
                                e.note
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.money(e.amount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            if (user.isAdmin) {
                                RecordActionsInline(
                                    canEdit = true,
                                    canDelete = true,
                                    onEditClick = { editTarget = e },
                                    onDeleteClick = { deleteTarget = e },
                                    tagPrefix = "expense_${e.id}"
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "bottom") {
            Spacer(Modifier.height(12.dp))
        }
    }

    editTarget?.let { e ->
        RecordActionDialog(
            isDelete = false,
            editKind = RecordEditKind.EXPENSE,
            initialTitle = e.title,
            initialField1 = e.title,
            initialField2 = e.amount.toString(),
            initialField3 = e.note ?: "",
            initialExtra1 = e.category,
            initialExtra2 = e.spentOn,
            initialSalesmanId = e.salesmanId ?: "",
            salesmen = salesmen,
            onDismiss = { editTarget = null },
            onConfirmEdit = { vals, reason ->
                onManageRecord("expenses", e.id, "update", vals, reason)
                editTarget = null
            },
            onConfirmDelete = {}
        )
    }

    deleteTarget?.let { e ->
        RecordActionDialog(
            isDelete = true,
            editKind = null,
            initialTitle = "${e.title} (${Formatters.money(e.amount)})",
            onDismiss = { deleteTarget = null },
            onConfirmEdit = { _, _ -> },
            onConfirmDelete = { reason ->
                onManageRecord("expenses", e.id, "delete", null, reason)
                deleteTarget = null
            }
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
}
