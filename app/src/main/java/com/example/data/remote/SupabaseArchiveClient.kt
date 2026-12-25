package com.example.data.remote

import com.example.domain.ArchivePage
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class SupabaseArchiveClient(
    private val config: SupabaseConfig = SupabaseConfig(),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    val isConfigured: Boolean get() = config.isConfigured

    private fun requireConfig() {
        if (!config.isConfigured) {
            throw IllegalStateException("SUPABASE_ANON_KEY is not configured")
        }
    }

    private fun Request.Builder.withAuth(exactCount: Boolean = false): Request.Builder {
        val key = config.anonKey
        header("apikey", key)
        if (key.count { it == '.' } == 2) {
            header("Authorization", "Bearer $key")
        }
        header("Accept", "application/json")
        if (exactCount) {
            header("Prefer", "count=exact")
        }
        return this
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun sanitizeSearch(raw: String): String =
        raw.trim().replace(",", " ").replace("(", " ").replace(")", " ").replace("*", "")

    private suspend fun getPaged(
        tableOrView: String,
        orderBy: String? = null,
        limit: Int = 50,
        offset: Int = 0,
        orFilter: String? = null,
        eqFilters: Map<String, String> = emptyMap(),
        exactCount: Boolean = true
    ): Pair<JSONArray, Int> = withContext(Dispatchers.IO) {
        requireConfig()
        val params = mutableListOf("select=*")
        if (!orderBy.isNullOrBlank()) params.add("order=$orderBy")
        params.add("limit=$limit")
        params.add("offset=$offset")
        eqFilters.forEach { (col, v) -> params.add("$col=eq.${enc(v)}") }
        if (!orFilter.isNullOrBlank()) params.add("or=${enc(orFilter)}")

        val url = "${config.url}/rest/v1/$tableOrView?${params.joinToString("&")}"
        val req = Request.Builder().url(url).withAuth(exactCount = exactCount).get().build()
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Supabase GET $tableOrView failed (${resp.code}): ${body.take(220)}")
            }
            val arr = JSONArray(if (body.isBlank()) "[]" else body)
            val rangeHeader = resp.header("Content-Range")
            val total = rangeHeader
                ?.substringAfter("/", missingDelimiterValue = "")
                ?.toIntOrNull()
                ?: (offset + arr.length())
            arr to total
        }
    }

    private fun optStr(o: JSONObject, key: String): String? =
        if (o.isNull(key)) null else o.optString(key).ifBlank { null }

    private fun optDbl(o: JSONObject, key: String): Double =
        if (o.isNull(key)) 0.0 else o.optDouble(key, 0.0)

    private fun optNullableDbl(o: JSONObject, key: String): Double? =
        if (o.isNull(key)) null else o.optDouble(key)

    suspend fun fetchOverview(): Triple<TroyeeCompanyInfo?, List<TroyeeReconciliationRow>, List<TroyeeFinancialReportLine>> {
        val (compArr, _) = getPaged("troyee_companies", limit = 1, offset = 0, exactCount = false)
        val company = if (compArr.length() > 0) {
            val o = compArr.getJSONObject(0)
            TroyeeCompanyInfo(
                id = o.optString("id"),
                name = o.optString("name"),
                address = optStr(o, "address"),
                addressLine2 = optStr(o, "address_line_2"),
                currency = o.optString("currency", "BDT"),
                sourceSystem = optStr(o, "source_system"),
                note = optStr(o, "note")
            )
        } else null

        val (recArr, _) = getPaged("v_troyee_reconciliation", limit = 30, offset = 0, exactCount = false)
        val recRows = List(recArr.length()) { i ->
            val o = recArr.getJSONObject(i)
            TroyeeReconciliationRow(
                metric = o.optString("metric"),
                countVal = optDbl(o, "count_val"),
                amountVal = optDbl(o, "amount_val")
            )
        }

        val (finArr, _) = getPaged(
            "troyee_financial_report_lines",
            orderBy = "report_name.asc,sort_order.asc",
            limit = 200,
            offset = 0,
            exactCount = false
        )
        val finRows = List(finArr.length()) { i -> parseFinancialLine(finArr.getJSONObject(i)) }
        return Triple(company, recRows, finRows)
    }

    suspend fun fetchSalesInvoices(query: String, offset: Int, limit: Int = 50): ArchivePage<TroyeeSalesInvoiceRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(invoice_no.ilike.*$q*,party_name.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_sales_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeSalesInvoiceRow(
                id = o.optString("id"),
                invoiceNo = o.optString("invoice_no"),
                invoiceDate = optStr(o, "invoice_date"),
                partyName = o.optString("party_name"),
                totalQty = o.optInt("total_qty", 0),
                bonusQty = o.optInt("bonus_qty", 0),
                grossAmount = optDbl(o, "gross_amount"),
                otherLessAmount = optDbl(o, "other_less_amount"),
                vatAmount = optDbl(o, "vat_amount"),
                totalAmount = optDbl(o, "total_amount")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchSalesInvoiceItems(invoiceId: String): List<TroyeeInvoiceItemRow> {
        val (arr, _) = getPaged(
            "troyee_sales_invoice_items",
            orderBy = "id.asc",
            limit = 300,
            offset = 0,
            eqFilters = mapOf("invoice_id" to invoiceId),
            exactCount = false
        )
        return List(arr.length()) { i -> parseInvoiceItem(arr.getJSONObject(i)) }
    }

    suspend fun fetchPurchaseInvoices(query: String, offset: Int, limit: Int = 50): ArchivePage<TroyeePurchaseInvoiceRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(invoice_no.ilike.*$q*,party_name.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_purchase_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeePurchaseInvoiceRow(
                id = o.optString("id"),
                invoiceNo = o.optString("invoice_no"),
                invoiceDate = optStr(o, "invoice_date"),
                partyName = o.optString("party_name"),
                totalQty = o.optInt("total_qty", 0),
                bonusQty = o.optInt("bonus_qty", 0),
                grossAmount = optDbl(o, "gross_amount"),
                otherLessAmount = optDbl(o, "other_less_amount"),
                vatAmount = optDbl(o, "vat_amount"),
                totalAmount = optDbl(o, "total_amount")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchPurchaseInvoiceItems(invoiceId: String): List<TroyeeInvoiceItemRow> {
        val (arr, _) = getPaged(
            "troyee_purchase_invoice_items",
            orderBy = "id.asc",
            limit = 300,
            offset = 0,
            eqFilters = mapOf("invoice_id" to invoiceId),
            exactCount = false
        )
        return List(arr.length()) { i -> parseInvoiceItem(arr.getJSONObject(i)) }
    }

    private fun parseInvoiceItem(o: JSONObject): TroyeeInvoiceItemRow = TroyeeInvoiceItemRow(
        id = o.optString("id"),
        invoiceId = o.optString("invoice_id"),
        invoiceNo = o.optString("invoice_no"),
        productName = o.optString("product_name"),
        qty = o.optInt("qty", 0),
        unit = optStr(o, "unit"),
        bonusQty = o.optInt("bonus_qty", 0),
        rate = optDbl(o, "rate"),
        otherLessAmount = optDbl(o, "other_less_amount"),
        vatAmount = optDbl(o, "vat_amount"),
        lineTotal = optDbl(o, "line_total")
    )

    suspend fun fetchVouchers(query: String, offset: Int, limit: Int = 50): ArchivePage<TroyeeVoucherRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(voucher_no.ilike.*$q*,voucher_type.ilike.*$q*,narration.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_vouchers",
            orderBy = "voucher_date.desc.nullslast,voucher_no.desc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeVoucherRow(
                id = o.optString("id"),
                voucherNo = o.optString("voucher_no"),
                voucherType = o.optString("voucher_type"),
                reportSection = optStr(o, "report_section"),
                voucherDate = optStr(o, "voucher_date"),
                narration = optStr(o, "narration"),
                totalAmount = optDbl(o, "total_amount")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchVoucherLines(voucherId: String): List<TroyeeVoucherLineRow> {
        val (arr, _) = getPaged(
            "troyee_voucher_lines",
            orderBy = "line_no.asc,id.asc",
            limit = 200,
            offset = 0,
            eqFilters = mapOf("voucher_id" to voucherId),
            exactCount = false
        )
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeVoucherLineRow(
                id = o.optString("id"),
                voucherId = o.optString("voucher_id"),
                voucherNo = o.optString("voucher_no"),
                lineNo = o.optInt("line_no", i + 1),
                ledgerName = o.optString("ledger_name"),
                debit = optDbl(o, "debit"),
                credit = optDbl(o, "credit")
            )
        }
    }

    suspend fun fetchReceivables(query: String, offset: Int, limit: Int = 50): ArchivePage<TroyeeReceivableRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(party_name.ilike.*$q*,voucher_no.ilike.*$q*,bill_no.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_receivable_entries",
            orderBy = "bill_date.desc.nullslast,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeReceivableRow(
                id = o.optString("id"),
                partyName = o.optString("party_name"),
                voucherNo = optStr(o, "voucher_no"),
                billNo = optStr(o, "bill_no"),
                billDate = optStr(o, "bill_date"),
                dueDate = optStr(o, "due_date"),
                receiptDate = optStr(o, "receipt_date"),
                debit = optDbl(o, "debit"),
                credit = optDbl(o, "credit"),
                balanceAmount = optNullableDbl(o, "balance_amount"),
                balanceType = optStr(o, "balance_type"),
                overdueDays = if (o.isNull("overdue_days")) null else o.optInt("overdue_days")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchCashBook(query: String, offset: Int, limit: Int = 50): ArchivePage<TroyeeCashBookRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(particular_name.ilike.*$q*,voucher_no.ilike.*$q*,voucher_type.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_cash_book_entries",
            orderBy = "entry_date.desc.nullslast,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeCashBookRow(
                id = o.optString("id"),
                accountName = o.optString("account_name"),
                entryDate = optStr(o, "entry_date"),
                particularName = optStr(o, "particular_name"),
                voucherType = optStr(o, "voucher_type"),
                voucherNo = optStr(o, "voucher_no"),
                debit = optDbl(o, "debit"),
                credit = optDbl(o, "credit")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchStockSummary(query: String, offset: Int, limit: Int = 100): ArchivePage<TroyeeProductSummaryRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(product_name.ilike.*$q*,product_group.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_stock_summary",
            orderBy = "closing_value.desc,product_name.asc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeProductSummaryRow(
                id = o.optString("id"),
                productName = o.optString("product_name"),
                productGroup = optStr(o, "product_group"),
                unit = optStr(o, "unit"),
                openingQty = o.optInt("opening_qty", 0),
                openingValue = optDbl(o, "opening_value"),
                inwardQty = o.optInt("inward_qty", 0),
                inwardValue = optDbl(o, "inward_value"),
                outwardQty = o.optInt("outward_qty", 0),
                outwardValue = optDbl(o, "outward_value"),
                closingQty = o.optInt("closing_qty", 0),
                closingRate = optDbl(o, "closing_rate"),
                closingValue = optDbl(o, "closing_value")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchCustomers(query: String, offset: Int, limit: Int = 100): ArchivePage<TroyeeCustomerRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(name.ilike.*$q*,phone.ilike.*$q*,mobile.ilike.*$q*,address.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_customers",
            orderBy = "closing_debit.desc.nullslast,name.asc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeCustomerRow(
                id = o.optString("id"),
                name = o.optString("name"),
                accountGroup = optStr(o, "account_group"),
                phone = optStr(o, "phone"),
                mobile = optStr(o, "mobile"),
                address = optStr(o, "address"),
                openingBalance = optDbl(o, "opening_balance"),
                transactionDebit = optDbl(o, "transaction_debit"),
                transactionCredit = optDbl(o, "transaction_credit"),
                closingDebit = optDbl(o, "closing_debit"),
                closingCredit = optDbl(o, "closing_credit"),
                balanceType = optStr(o, "balance_type")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchSuppliers(query: String): List<TroyeeSupplierRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(name.ilike.*$q*,phone.ilike.*$q*,mobile.ilike.*$q*)" else null
        val (arr, _) = getPaged(
            "troyee_suppliers",
            orderBy = "name.asc,id.asc",
            limit = 100,
            offset = 0,
            orFilter = orFilter,
            exactCount = false
        )
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeSupplierRow(
                id = o.optString("id"),
                name = o.optString("name"),
                accountGroup = optStr(o, "account_group"),
                phone = optStr(o, "phone"),
                mobile = optStr(o, "mobile"),
                address = optStr(o, "address"),
                closingDebit = optNullableDbl(o, "closing_debit"),
                closingCredit = optNullableDbl(o, "closing_credit"),
                balanceNote = optStr(o, "balance_note")
            )
        }
    }

    suspend fun fetchTrialBalance(): List<TroyeeTrialBalanceRow> {
        val (arr, _) = getPaged(
            "troyee_trial_balance",
            orderBy = "account_group.asc,ledger_name.asc,id.asc",
            limit = 200,
            offset = 0,
            exactCount = false
        )
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeTrialBalanceRow(
                id = o.optString("id"),
                accountGroup = o.optString("account_group"),
                ledgerName = o.optString("ledger_name"),
                openingDebit = optDbl(o, "opening_debit"),
                openingCredit = optDbl(o, "opening_credit"),
                transactionDebit = optDbl(o, "transaction_debit"),
                transactionCredit = optDbl(o, "transaction_credit"),
                closingDebit = optDbl(o, "closing_debit"),
                closingCredit = optDbl(o, "closing_credit")
            )
        }
    }

    suspend fun fetchFinancialReports(): List<TroyeeFinancialReportLine> {
        val (arr, _) = getPaged(
            "troyee_financial_report_lines",
            orderBy = "report_name.asc,sort_order.asc,id.asc",
            limit = 300,
            offset = 0,
            exactCount = false
        )
        return List(arr.length()) { i -> parseFinancialLine(arr.getJSONObject(i)) }
    }

    private fun parseFinancialLine(o: JSONObject): TroyeeFinancialReportLine = TroyeeFinancialReportLine(
        id = o.optString("id"),
        reportName = o.optString("report_name"),
        section = optStr(o, "section"),
        side = optStr(o, "side"),
        lineName = o.optString("line_name"),
        amount = optNullableDbl(o, "amount"),
        isTotal = o.optBoolean("is_total", false),
        sortOrder = o.optInt("sort_order", 0)
    )

    suspend fun fetchLedgers(query: String, offset: Int, limit: Int = 80): ArchivePage<TroyeeLedgerRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(name.ilike.*$q*,account_group.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_ledgers",
            orderBy = "account_group.asc,name.asc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeLedgerRow(
                id = o.optString("id"),
                name = o.optString("name"),
                ledgerType = optStr(o, "ledger_type"),
                accountGroup = optStr(o, "account_group"),
                openingDebit = optDbl(o, "opening_debit"),
                openingCredit = optDbl(o, "opening_credit"),
                transactionDebit = optDbl(o, "transaction_debit"),
                transactionCredit = optDbl(o, "transaction_credit"),
                closingDebit = optDbl(o, "closing_debit"),
                closingCredit = optDbl(o, "closing_credit")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchAccountGroupSummary(query: String, offset: Int, limit: Int = 80): ArchivePage<TroyeeAccountGroupSummaryRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(account_group.ilike.*$q*,ledger_name.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_account_group_summary",
            orderBy = "account_group.asc,ledger_name.asc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter
        )
        val items = List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TroyeeAccountGroupSummaryRow(
                id = o.optString("id"),
                accountGroup = o.optString("account_group"),
                ledgerName = o.optString("ledger_name"),
                openingBalance = optDbl(o, "opening_balance"),
                transactionDebit = optDbl(o, "transaction_debit"),
                transactionCredit = optDbl(o, "transaction_credit"),
                closingDebit = optDbl(o, "closing_debit"),
                closingCredit = optDbl(o, "closing_credit")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }
}
