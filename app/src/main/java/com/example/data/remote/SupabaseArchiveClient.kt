package com.example.data.remote

import com.example.domain.ArchivePage
import com.example.domain.ArchiveReceivableFilter
import com.example.domain.ArchiveVoucherType
import com.example.domain.TroyeeAccountGroupSummaryRow
import com.example.domain.TroyeeAgeingBucket
import com.example.domain.TroyeeAnalyticsBundle
import com.example.domain.TroyeeCashBookRow
import com.example.domain.TroyeeCompanyInfo
import com.example.domain.TroyeeCustomerRow
import com.example.domain.TroyeeFinancialReportLine
import com.example.domain.TroyeeInvoiceItemRow
import com.example.domain.TroyeeLedgerRow
import com.example.domain.TroyeeMonthlyTrendPoint
import com.example.domain.TroyeeProductSummaryRow
import com.example.domain.TroyeePurchaseInvoiceRow
import com.example.domain.TroyeeReceivableRow
import com.example.domain.TroyeeReconciliationRow
import com.example.domain.TroyeeSalesInvoiceRow
import com.example.domain.TroyeeSupplierRow
import com.example.domain.TroyeeTopRankItem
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

    private val isoDateRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")

    private fun validDateOrNull(raw: String): String? =
        raw.trim().takeIf { isoDateRegex.matches(it) }

    private fun dateFilters(column: String, fromDate: String, toDate: String): List<String> {
        val out = mutableListOf<String>()
        validDateOrNull(fromDate)?.let { out.add("$column=gte.${enc(it)}") }
        validDateOrNull(toDate)?.let { out.add("$column=lte.${enc(it)}") }
        return out
    }

    private fun requireConfig() {
        if (!config.isConfigured) {
            throw IllegalStateException("SUPABASE_ANON_KEY is not configured")
        }
    }

    private fun Request.Builder.withAuth(exactCount: Boolean = false): Request.Builder {
        val key = config.anonKey
        val userJwt = SupabaseAuthSession.activeAccessTokenOrNull()
        header("apikey", key)
        if (!userJwt.isNullOrBlank()) {
            header("Authorization", "Bearer $userJwt")
        } else if (key.count { it == '.' } == 2) {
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
        select: String = "*",
        orderBy: String? = null,
        limit: Int = 50,
        offset: Int = 0,
        orFilter: String? = null,
        eqFilters: Map<String, String> = emptyMap(),
        rawFilters: List<String> = emptyList(),
        exactCount: Boolean = true
    ): Pair<JSONArray, Int> = withContext(Dispatchers.IO) {
        requireConfig()
        val params = mutableListOf("select=$select")
        if (!orderBy.isNullOrBlank()) params.add("order=$orderBy")
        params.add("limit=$limit")
        params.add("offset=$offset")
        eqFilters.forEach { (col, v) -> params.add("$col=eq.${enc(v)}") }
        rawFilters.forEach { params.add(it) }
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

    private suspend fun fetchAllProjected(
        table: String,
        select: String,
        orderBy: String,
        eqFilters: Map<String, String> = emptyMap(),
        rawFilters: List<String> = emptyList(),
        pageSize: Int = 1000,
        maxRows: Int = 8000
    ): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        var offset = 0
        while (offset < maxRows) {
            val (arr, _) = getPaged(
                tableOrView = table,
                select = select,
                orderBy = orderBy,
                limit = pageSize,
                offset = offset,
                eqFilters = eqFilters,
                rawFilters = rawFilters,
                exactCount = false
            )
            for (i in 0 until arr.length()) out.add(arr.getJSONObject(i))
            if (arr.length() < pageSize) break
            offset += pageSize
        }
        return out
    }

    suspend fun fetchTableCount(table: String, rawFilters: List<String> = emptyList()): Int {
        val (_, total) = getPaged(
            tableOrView = table,
            select = "id",
            limit = 1,
            offset = 0,
            rawFilters = rawFilters,
            exactCount = true
        )
        return total
    }

    suspend fun fetchValidationTableCounts(): Map<String, Int> {
        val tables = listOf(
            "troyee_companies",
            "troyee_account_groups",
            "troyee_ledgers",
            "troyee_customers",
            "troyee_suppliers",
            "troyee_products",
            "troyee_stock_summary",
            "troyee_vouchers",
            "troyee_voucher_lines",
            "troyee_sales_invoices",
            "troyee_sales_invoice_items",
            "troyee_purchase_invoices",
            "troyee_purchase_invoice_items",
            "troyee_receivable_entries",
            "troyee_cash_book_entries",
            "troyee_account_group_summary",
            "troyee_trial_balance",
            "troyee_financial_report_lines"
        )
        val result = linkedMapOf<String, Int>()
        tables.forEach { t ->
            result[t] = fetchTableCount(t)
        }
        return result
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
            orderBy = "report_name.asc,sort_order.asc,id.asc",
            limit = 200,
            offset = 0,
            exactCount = false
        )
        val finRows = List(finArr.length()) { i -> parseFinancialLine(finArr.getJSONObject(i)) }
        return Triple(company, recRows, finRows)
    }

    suspend fun fetchAnalyticsBundle(): TroyeeAnalyticsBundle {
        // 1. Sales invoices -> monthly sales + top customers by sales
        val salesRows = fetchAllProjected(
            table = "troyee_sales_invoices",
            select = "invoice_date,party_name,total_amount",
            orderBy = "invoice_date.asc.nullslast,id.asc",
            maxRows = 5000
        )
        val monthSales = mutableMapOf<String, Double>()
        val salesByParty = mutableMapOf<String, Pair<Double, Int>>()
        var totalSales = 0.0
        for (o in salesRows) {
            val amt = optDbl(o, "total_amount")
            totalSales += amt
            val m = optStr(o, "invoice_date")?.take(7) ?: "Unknown"
            monthSales[m] = (monthSales[m] ?: 0.0) + amt
            val party = optStr(o, "party_name") ?: "Unknown"
            val prev = salesByParty[party] ?: (0.0 to 0)
            salesByParty[party] = (prev.first + amt) to (prev.second + 1)
        }

        // 2. Purchase invoices -> monthly purchases
        val purchaseRows = fetchAllProjected(
            table = "troyee_purchase_invoices",
            select = "invoice_date,total_amount",
            orderBy = "invoice_date.asc.nullslast,id.asc",
            maxRows = 2000
        )
        val monthPurchases = mutableMapOf<String, Double>()
        var totalPurchases = 0.0
        for (o in purchaseRows) {
            val amt = optDbl(o, "total_amount")
            totalPurchases += amt
            val m = optStr(o, "invoice_date")?.take(7) ?: "Unknown"
            monthPurchases[m] = (monthPurchases[m] ?: 0.0) + amt
        }

        // 3. Cash book receipts -> monthly collections
        val cashRows = fetchAllProjected(
            table = "troyee_cash_book_entries",
            select = "entry_date,debit",
            orderBy = "entry_date.asc.nullslast,id.asc",
            rawFilters = listOf("debit=gt.0"),
            maxRows = 5000
        )
        val monthCollections = mutableMapOf<String, Double>()
        var totalCollections = 0.0
        for (o in cashRows) {
            val amt = optDbl(o, "debit")
            totalCollections += amt
            val m = optStr(o, "entry_date")?.take(7) ?: "Unknown"
            monthCollections[m] = (monthCollections[m] ?: 0.0) + amt
        }

        val allMonths = (monthSales.keys + monthPurchases.keys + monthCollections.keys)
            .filter { it != "Unknown" && it.length == 7 }
            .sorted()
        val trends = allMonths.map { m ->
            TroyeeMonthlyTrendPoint(
                monthKey = m,
                sales = monthSales[m] ?: 0.0,
                purchases = monthPurchases[m] ?: 0.0,
                collections = monthCollections[m] ?: 0.0
            )
        }

        // 4. Receivable ageing buckets (overdue > 0) + sentinel date count
        val overdueRows = fetchAllProjected(
            table = "troyee_receivable_entries",
            select = "overdue_days,debit,credit",
            orderBy = "id.asc",
            rawFilters = listOf("overdue_days=gt.0"),
            maxRows = 6000
        )
        var c1 = 0; var a1 = 0.0
        var c2 = 0; var a2 = 0.0
        var c3 = 0; var a3 = 0.0
        var c4 = 0; var a4 = 0.0
        for (o in overdueRows) {
            val days = o.optInt("overdue_days", 0)
            val amt = optDbl(o, "debit").takeIf { it > 0.0 } ?: optDbl(o, "credit")
            when {
                days in 1..30 -> { c1++; a1 += amt }
                days in 31..60 -> { c2++; a2 += amt }
                days in 61..90 -> { c3++; a3 += amt }
                days > 90 -> { c4++; a4 += amt }
            }
        }
        val ageingBuckets = listOf(
            TroyeeAgeingBucket("1–30d", c1, a1),
            TroyeeAgeingBucket("31–60d", c2, a2),
            TroyeeAgeingBucket("61–90d", c3, a3),
            TroyeeAgeingBucket("90+d", c4, a4)
        )
        val sentinelCount = fetchTableCount("troyee_receivable_entries", listOf("receipt_date_was_sentinel=eq.true"))

        // 5. Top 10 Customers by closing debit due
        val custRows = fetchAllProjected(
            table = "troyee_customers",
            select = "name,closing_debit",
            orderBy = "closing_debit.desc.nullslast,id.asc",
            rawFilters = listOf("closing_debit=gt.0"),
            pageSize = 20,
            maxRows = 20
        )
        val topDue = custRows.take(10).map { o ->
            TroyeeTopRankItem(
                name = o.optString("name"),
                amount = optDbl(o, "closing_debit")
            )
        }
        val topSalesCustomers = salesByParty.entries
            .sortedByDescending { it.value.first }
            .take(10)
            .map { (name, pair) ->
                TroyeeTopRankItem(name = name, amount = pair.first, qty = pair.second, subLabel = "${pair.second} inv")
            }

        // 6. Top 10 Products by outward value
        val prodRows = fetchAllProjected(
            table = "troyee_stock_summary",
            select = "product_name,product_group,outward_qty,outward_value",
            orderBy = "outward_value.desc.nullslast,id.asc",
            pageSize = 20,
            maxRows = 20
        )
        val topProducts = prodRows.take(10).map { o ->
            TroyeeTopRankItem(
                name = o.optString("product_name"),
                amount = optDbl(o, "outward_value"),
                qty = o.optInt("outward_qty", 0),
                subLabel = optStr(o, "product_group")
            )
        }

        return TroyeeAnalyticsBundle(
            monthlyTrends = trends,
            ageingBuckets = ageingBuckets,
            topCustomersByDue = topDue,
            topCustomersBySales = topSalesCustomers,
            topProductsByOutward = topProducts,
            totalSales = totalSales,
            totalPurchases = totalPurchases,
            totalCollections = totalCollections,
            overdueRowCount = overdueRows.size,
            sentinelDateCount = sentinelCount
        )
    }

    suspend fun fetchSalesInvoices(
        query: String,
        offset: Int,
        limit: Int = 50,
        fromDate: String = "",
        toDate: String = ""
    ): ArchivePage<TroyeeSalesInvoiceRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(invoice_no.ilike.*$q*,party_name.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_sales_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter,
            rawFilters = dateFilters("invoice_date", fromDate, toDate)
        )
        val items = List(arr.length()) { i -> parseSalesInvoice(arr.getJSONObject(i)) }
        return ArchivePage(items, total, offset, limit)
    }

    private fun parseSalesInvoice(o: JSONObject) = TroyeeSalesInvoiceRow(
        id = o.optString("id"),
        invoiceNo = o.optString("invoice_no"),
        invoiceDate = optStr(o, "invoice_date"),
        partyName = o.optString("party_name"),
        customerId = optStr(o, "customer_id"),
        supplierId = optStr(o, "supplier_id"),
        voucherId = optStr(o, "voucher_id"),
        totalQty = o.optInt("total_qty", 0),
        bonusQty = o.optInt("bonus_qty", 0),
        grossAmount = optDbl(o, "gross_amount"),
        otherLessAmount = optDbl(o, "other_less_amount"),
        vatAmount = optDbl(o, "vat_amount"),
        totalAmount = optDbl(o, "total_amount")
    )

    suspend fun fetchCustomerSalesInvoices(customerId: String, partyName: String): List<TroyeeSalesInvoiceRow> {
        val (arr, _) = getPaged(
            "troyee_sales_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = 150,
            offset = 0,
            eqFilters = mapOf("customer_id" to customerId),
            exactCount = false
        )
        if (arr.length() > 0) return List(arr.length()) { i -> parseSalesInvoice(arr.getJSONObject(i)) }
        val (arr2, _) = getPaged(
            "troyee_sales_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = 150,
            offset = 0,
            eqFilters = mapOf("party_name" to partyName),
            exactCount = false
        )
        return List(arr2.length()) { i -> parseSalesInvoice(arr2.getJSONObject(i)) }
    }

    suspend fun fetchSupplierSalesInvoices(supplierId: String, partyName: String): List<TroyeeSalesInvoiceRow> {
        val (arr, _) = getPaged(
            "troyee_sales_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = 100,
            offset = 0,
            orFilter = "(supplier_id.eq.$supplierId,party_name.eq.${partyName.replace(",", " ")})",
            exactCount = false
        )
        return List(arr.length()) { i -> parseSalesInvoice(arr.getJSONObject(i)) }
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

    suspend fun fetchProductSalesMovement(productName: String): List<TroyeeInvoiceItemRow> {
        val (arr, _) = getPaged(
            "troyee_sales_invoice_items",
            orderBy = "invoice_date.desc.nullslast,id.asc",
            limit = 150,
            offset = 0,
            eqFilters = mapOf("product_name" to productName),
            exactCount = false
        )
        return List(arr.length()) { i -> parseInvoiceItem(arr.getJSONObject(i)) }
    }

    suspend fun fetchPurchaseInvoices(
        query: String,
        offset: Int,
        limit: Int = 50,
        fromDate: String = "",
        toDate: String = ""
    ): ArchivePage<TroyeePurchaseInvoiceRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(invoice_no.ilike.*$q*,party_name.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_purchase_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter,
            rawFilters = dateFilters("invoice_date", fromDate, toDate)
        )
        val items = List(arr.length()) { i -> parsePurchaseInvoice(arr.getJSONObject(i)) }
        return ArchivePage(items, total, offset, limit)
    }

    private fun parsePurchaseInvoice(o: JSONObject) = TroyeePurchaseInvoiceRow(
        id = o.optString("id"),
        invoiceNo = o.optString("invoice_no"),
        invoiceDate = optStr(o, "invoice_date"),
        partyName = o.optString("party_name"),
        customerId = optStr(o, "customer_id"),
        supplierId = optStr(o, "supplier_id"),
        voucherId = optStr(o, "voucher_id"),
        totalQty = o.optInt("total_qty", 0),
        bonusQty = o.optInt("bonus_qty", 0),
        grossAmount = optDbl(o, "gross_amount"),
        otherLessAmount = optDbl(o, "other_less_amount"),
        vatAmount = optDbl(o, "vat_amount"),
        totalAmount = optDbl(o, "total_amount")
    )

    suspend fun fetchSupplierPurchaseInvoices(supplierId: String, partyName: String): List<TroyeePurchaseInvoiceRow> {
        val (arr, _) = getPaged(
            "troyee_purchase_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = 150,
            offset = 0,
            eqFilters = mapOf("supplier_id" to supplierId),
            exactCount = false
        )
        if (arr.length() > 0) return List(arr.length()) { i -> parsePurchaseInvoice(arr.getJSONObject(i)) }
        val (arr2, _) = getPaged(
            "troyee_purchase_invoices",
            orderBy = "invoice_date.desc.nullslast,invoice_no.desc,id.asc",
            limit = 150,
            offset = 0,
            eqFilters = mapOf("party_name" to partyName),
            exactCount = false
        )
        return List(arr2.length()) { i -> parsePurchaseInvoice(arr2.getJSONObject(i)) }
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

    suspend fun fetchProductPurchaseMovement(productName: String): List<TroyeeInvoiceItemRow> {
        val (arr, _) = getPaged(
            "troyee_purchase_invoice_items",
            orderBy = "invoice_date.desc.nullslast,id.asc",
            limit = 150,
            offset = 0,
            eqFilters = mapOf("product_name" to productName),
            exactCount = false
        )
        return List(arr.length()) { i -> parseInvoiceItem(arr.getJSONObject(i)) }
    }

    private fun parseInvoiceItem(o: JSONObject): TroyeeInvoiceItemRow = TroyeeInvoiceItemRow(
        id = o.optString("id"),
        invoiceId = o.optString("invoice_id"),
        invoiceNo = o.optString("invoice_no"),
        invoiceDate = optStr(o, "invoice_date"),
        partyName = optStr(o, "party_name"),
        productId = optStr(o, "product_id"),
        productName = o.optString("product_name"),
        qty = o.optInt("qty", 0),
        unit = optStr(o, "unit"),
        bonusQty = o.optInt("bonus_qty", 0),
        rate = optDbl(o, "rate"),
        otherLessAmount = optDbl(o, "other_less_amount"),
        vatAmount = optDbl(o, "vat_amount"),
        lineTotal = optDbl(o, "line_total")
    )

    suspend fun fetchVouchers(
        query: String,
        offset: Int,
        limit: Int = 50,
        fromDate: String = "",
        toDate: String = "",
        voucherType: ArchiveVoucherType = ArchiveVoucherType.ALL
    ): ArchivePage<TroyeeVoucherRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(voucher_no.ilike.*$q*,voucher_type.ilike.*$q*,narration.ilike.*$q*)" else null
        val eqFilters = voucherType.dbValue?.let { mapOf("voucher_type" to it) } ?: emptyMap()
        val (arr, total) = getPaged(
            "troyee_vouchers",
            orderBy = "voucher_date.desc.nullslast,voucher_no.desc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter,
            eqFilters = eqFilters,
            rawFilters = dateFilters("voucher_date", fromDate, toDate)
        )
        val items = List(arr.length()) { i -> parseVoucher(arr.getJSONObject(i)) }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchVoucherById(voucherId: String): TroyeeVoucherRow? {
        val (arr, _) = getPaged(
            "troyee_vouchers",
            limit = 1,
            offset = 0,
            eqFilters = mapOf("id" to voucherId),
            exactCount = false
        )
        return if (arr.length() > 0) parseVoucher(arr.getJSONObject(0)) else null
    }

    private fun parseVoucher(o: JSONObject) = TroyeeVoucherRow(
        id = o.optString("id"),
        voucherNo = o.optString("voucher_no"),
        voucherType = o.optString("voucher_type"),
        reportSection = optStr(o, "report_section"),
        voucherDate = optStr(o, "voucher_date"),
        narration = optStr(o, "narration"),
        totalAmount = optDbl(o, "total_amount")
    )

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

    suspend fun fetchReceivables(
        query: String,
        offset: Int,
        limit: Int = 50,
        fromDate: String = "",
        toDate: String = "",
        ageingFilter: ArchiveReceivableFilter = ArchiveReceivableFilter.ALL
    ): ArchivePage<TroyeeReceivableRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(party_name.ilike.*$q*,voucher_no.ilike.*$q*,bill_no.ilike.*$q*)" else null
        val raw = mutableListOf<String>()
        raw.addAll(dateFilters("bill_date", fromDate, toDate))
        when (ageingFilter) {
            ArchiveReceivableFilter.ALL -> Unit
            ArchiveReceivableFilter.OVERDUE -> raw.add("overdue_days=gt.0")
            ArchiveReceivableFilter.BUCKET_0_30 -> {
                raw.add("overdue_days=gte.1")
                raw.add("overdue_days=lte.30")
            }
            ArchiveReceivableFilter.BUCKET_31_60 -> {
                raw.add("overdue_days=gte.31")
                raw.add("overdue_days=lte.60")
            }
            ArchiveReceivableFilter.BUCKET_61_90 -> {
                raw.add("overdue_days=gte.61")
                raw.add("overdue_days=lte.90")
            }
            ArchiveReceivableFilter.BUCKET_90_PLUS -> raw.add("overdue_days=gt.90")
            ArchiveReceivableFilter.MISSING_RECEIPT_DATE -> raw.add("receipt_date_was_sentinel=eq.true")
        }
        val orderBy = if (ageingFilter != ArchiveReceivableFilter.ALL &&
            ageingFilter != ArchiveReceivableFilter.MISSING_RECEIPT_DATE
        ) {
            "overdue_days.desc.nullslast,bill_date.desc.nullslast,id.asc"
        } else {
            "bill_date.desc.nullslast,id.asc"
        }
        val (arr, total) = getPaged(
            "troyee_receivable_entries",
            orderBy = orderBy,
            limit = limit,
            offset = offset,
            orFilter = orFilter,
            rawFilters = raw
        )
        val items = List(arr.length()) { i -> parseReceivable(arr.getJSONObject(i)) }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchCustomerReceivables(customerId: String, partyName: String): List<TroyeeReceivableRow> {
        val (arr, _) = getPaged(
            "troyee_receivable_entries",
            orderBy = "bill_date.desc.nullslast,id.asc",
            limit = 200,
            offset = 0,
            eqFilters = mapOf("customer_id" to customerId),
            exactCount = false
        )
        if (arr.length() > 0) return List(arr.length()) { i -> parseReceivable(arr.getJSONObject(i)) }
        val (arr2, _) = getPaged(
            "troyee_receivable_entries",
            orderBy = "bill_date.desc.nullslast,id.asc",
            limit = 200,
            offset = 0,
            eqFilters = mapOf("party_name" to partyName),
            exactCount = false
        )
        return List(arr2.length()) { i -> parseReceivable(arr2.getJSONObject(i)) }
    }

    private fun parseReceivable(o: JSONObject) = TroyeeReceivableRow(
        id = o.optString("id"),
        customerId = optStr(o, "customer_id"),
        partyName = o.optString("party_name"),
        voucherNo = optStr(o, "voucher_no"),
        billNo = optStr(o, "bill_no"),
        billDate = optStr(o, "bill_date"),
        dueDate = optStr(o, "due_date"),
        receiptDate = optStr(o, "receipt_date"),
        receiptDateWasSentinel = o.optBoolean("receipt_date_was_sentinel", false),
        debit = optDbl(o, "debit"),
        credit = optDbl(o, "credit"),
        balanceAmount = optNullableDbl(o, "balance_amount"),
        balanceType = optStr(o, "balance_type"),
        overdueDays = if (o.isNull("overdue_days")) null else o.optInt("overdue_days")
    )

    suspend fun fetchCashBook(
        query: String,
        offset: Int,
        limit: Int = 50,
        fromDate: String = "",
        toDate: String = ""
    ): ArchivePage<TroyeeCashBookRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(particular_name.ilike.*$q*,voucher_no.ilike.*$q*,voucher_type.ilike.*$q*)" else null
        val (arr, total) = getPaged(
            "troyee_cash_book_entries",
            orderBy = "entry_date.desc.nullslast,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter,
            rawFilters = dateFilters("entry_date", fromDate, toDate)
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
                voucherId = optStr(o, "voucher_id"),
                debit = optDbl(o, "debit"),
                credit = optDbl(o, "credit")
            )
        }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchCustomerCashBookEntries(partyName: String): List<TroyeeCashBookRow> {
        val cleanName = partyName.trim()
        if (cleanName.isEmpty()) return emptyList()
        val (arr, _) = getPaged(
            "troyee_cash_book_entries",
            orderBy = "entry_date.desc.nullslast,id.asc",
            limit = 200,
            offset = 0,
            eqFilters = mapOf("particular_name" to cleanName),
            exactCount = false
        )
        val matched = if (arr.length() > 0) {
            arr
        } else {
            val q = sanitizeSearch(cleanName)
            if (q.isEmpty()) return emptyList()
            getPaged(
                "troyee_cash_book_entries",
                orderBy = "entry_date.desc.nullslast,id.asc",
                limit = 200,
                offset = 0,
                orFilter = "(particular_name.ilike.*$q*)",
                exactCount = false
            ).first
        }
        return List(matched.length()) { i ->
            val o = matched.getJSONObject(i)
            TroyeeCashBookRow(
                id = o.optString("id"),
                accountName = o.optString("account_name"),
                entryDate = optStr(o, "entry_date"),
                particularName = optStr(o, "particular_name"),
                voucherType = optStr(o, "voucher_type"),
                voucherNo = optStr(o, "voucher_no"),
                voucherId = optStr(o, "voucher_id"),
                debit = optDbl(o, "debit"),
                credit = optDbl(o, "credit")
            )
        }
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

    suspend fun fetchCustomers(
        query: String,
        offset: Int,
        limit: Int = 100,
        missingContactOnly: Boolean = false
    ): ArchivePage<TroyeeCustomerRow> {
        val q = sanitizeSearch(query)
        val orFilter = if (q.isNotEmpty()) "(name.ilike.*$q*,phone.ilike.*$q*,mobile.ilike.*$q*,address.ilike.*$q*)" else null
        val raw = if (missingContactOnly) {
            listOf("and=${enc("(phone.is.null,mobile.is.null)")}")
        } else {
            emptyList()
        }
        val (arr, total) = getPaged(
            "troyee_customers",
            orderBy = "closing_debit.desc.nullslast,name.asc,id.asc",
            limit = limit,
            offset = offset,
            orFilter = orFilter,
            rawFilters = raw
        )
        val items = List(arr.length()) { i -> parseCustomer(arr.getJSONObject(i)) }
        return ArchivePage(items, total, offset, limit)
    }

    suspend fun fetchCustomerByIdOrName(customerId: String, partyName: String): TroyeeCustomerRow? {
        val (byId, _) = getPaged(
            "troyee_customers",
            orderBy = "id.asc",
            limit = 1,
            offset = 0,
            eqFilters = mapOf("id" to customerId),
            exactCount = false
        )
        if (byId.length() > 0) return parseCustomer(byId.getJSONObject(0))
        val cleanName = partyName.trim()
        if (cleanName.isEmpty()) return null
        val (byName, _) = getPaged(
            "troyee_customers",
            orderBy = "id.asc",
            limit = 1,
            offset = 0,
            eqFilters = mapOf("name" to cleanName),
            exactCount = false
        )
        return if (byName.length() > 0) parseCustomer(byName.getJSONObject(0)) else null
    }

    private fun parseCustomer(o: JSONObject) = TroyeeCustomerRow(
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
                periodFrom = optStr(o, "period_from"),
                periodTo = optStr(o, "period_to"),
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
        amountSource = optStr(o, "amount_source"),
        periodFrom = optStr(o, "period_from"),
        periodTo = optStr(o, "period_to"),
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
                summaryType = optStr(o, "summary_type"),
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
