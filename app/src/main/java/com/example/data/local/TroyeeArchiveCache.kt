package com.example.data.local

import android.content.Context
import com.example.domain.TroyeeAgeingBucket
import com.example.domain.TroyeeAnalyticsBundle
import com.example.domain.TroyeeCompanyInfo
import com.example.domain.TroyeeFinancialReportLine
import com.example.domain.TroyeeMonthlyTrendPoint
import com.example.domain.TroyeeReconciliationRow
import com.example.domain.TroyeeTopRankItem
import com.example.domain.TroyeeTrialBalanceRow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Lightweight local snapshot cache for Troyee 2.4 summary reports so that
 * Overview, Reconciliation, Trial Balance, Financial Statements, Analytics,
 * and Data Quality counts stay viewable offline without touching Room schemas.
 */
class TroyeeArchiveCache(context: Context) {

    private val cacheDir = File(context.filesDir, "troyee_cache").apply { mkdirs() }

    data class CachedOverview(
        val company: TroyeeCompanyInfo?,
        val reconRows: List<TroyeeReconciliationRow>,
        val financialRows: List<TroyeeFinancialReportLine>,
        val savedAtMillis: Long
    )

    data class CachedList<T>(
        val items: List<T>,
        val savedAtMillis: Long
    )

    data class CachedAnalytics(
        val bundle: TroyeeAnalyticsBundle,
        val savedAtMillis: Long
    )

    data class CachedCounts(
        val counts: Map<String, Int>,
        val savedAtMillis: Long
    )

    private fun fileFor(name: String): File = File(cacheDir, "$name.json")

    private fun writeJson(name: String, obj: JSONObject) {
        try {
            obj.put("saved_at", System.currentTimeMillis())
            fileFor(name).writeText(obj.toString())
        } catch (_: Exception) {
            // Best-effort offline cache write
        }
    }

    private fun readJson(name: String): JSONObject? = try {
        val f = fileFor(name)
        if (!f.exists()) null else JSONObject(f.readText())
    } catch (_: Exception) {
        null
    }

    fun saveOverview(
        company: TroyeeCompanyInfo?,
        reconRows: List<TroyeeReconciliationRow>,
        financialRows: List<TroyeeFinancialReportLine>
    ) {
        val root = JSONObject()
        if (company != null) {
            root.put(
                "company",
                JSONObject()
                    .put("id", company.id)
                    .put("name", company.name)
                    .put("address", company.address ?: JSONObject.NULL)
                    .put("address_line2", company.addressLine2 ?: JSONObject.NULL)
                    .put("currency", company.currency)
                    .put("source_system", company.sourceSystem ?: JSONObject.NULL)
                    .put("note", company.note ?: JSONObject.NULL)
            )
        }
        val reconArr = JSONArray()
        reconRows.forEach {
            reconArr.put(
                JSONObject()
                    .put("metric", it.metric)
                    .put("count_val", it.countVal)
                    .put("amount_val", it.amountVal)
            )
        }
        root.put("recon", reconArr)
        root.put("financials", encodeFinancials(financialRows))
        writeJson("overview", root)
    }

    fun loadOverview(): CachedOverview? {
        val root = readJson("overview") ?: return null
        val compObj = root.optJSONObject("company")
        val company = compObj?.let {
            TroyeeCompanyInfo(
                id = it.optString("id"),
                name = it.optString("name"),
                address = it.optString("address").takeIf { s -> s.isNotBlank() && s != "null" },
                addressLine2 = it.optString("address_line2").takeIf { s -> s.isNotBlank() && s != "null" },
                currency = it.optString("currency", "BDT"),
                sourceSystem = it.optString("source_system").takeIf { s -> s.isNotBlank() && s != "null" },
                note = it.optString("note").takeIf { s -> s.isNotBlank() && s != "null" }
            )
        }
        val reconArr = root.optJSONArray("recon") ?: JSONArray()
        val recon = (0 until reconArr.length()).mapNotNull { i ->
            val o = reconArr.optJSONObject(i) ?: return@mapNotNull null
            TroyeeReconciliationRow(
                metric = o.optString("metric"),
                countVal = o.optDouble("count_val", 0.0),
                amountVal = o.optDouble("amount_val", 0.0)
            )
        }
        val fin = decodeFinancials(root.optJSONArray("financials") ?: JSONArray())
        return CachedOverview(company, recon, fin, root.optLong("saved_at", 0L))
    }

    fun saveFinancials(rows: List<TroyeeFinancialReportLine>) {
        writeJson("financials", JSONObject().put("items", encodeFinancials(rows)))
    }

    fun loadFinancials(): CachedList<TroyeeFinancialReportLine>? {
        val root = readJson("financials") ?: return null
        val rows = decodeFinancials(root.optJSONArray("items") ?: JSONArray())
        return if (rows.isEmpty()) null else CachedList(rows, root.optLong("saved_at", 0L))
    }

    fun saveTrialBalance(rows: List<TroyeeTrialBalanceRow>) {
        val arr = JSONArray()
        rows.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("account_group", it.accountGroup)
                    .put("ledger_name", it.ledgerName)
                    .put("opening_debit", it.openingDebit)
                    .put("opening_credit", it.openingCredit)
                    .put("transaction_debit", it.transactionDebit)
                    .put("transaction_credit", it.transactionCredit)
                    .put("closing_debit", it.closingDebit)
                    .put("closing_credit", it.closingCredit)
                    .put("period_from", it.periodFrom ?: JSONObject.NULL)
                    .put("period_to", it.periodTo ?: JSONObject.NULL)
            )
        }
        writeJson("trial_balance", JSONObject().put("items", arr))
    }

    fun loadTrialBalance(): CachedList<TroyeeTrialBalanceRow>? {
        val root = readJson("trial_balance") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val rows = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            TroyeeTrialBalanceRow(
                id = o.optString("id"),
                accountGroup = o.optString("account_group"),
                ledgerName = o.optString("ledger_name"),
                openingDebit = o.optDouble("opening_debit", 0.0),
                openingCredit = o.optDouble("opening_credit", 0.0),
                transactionDebit = o.optDouble("transaction_debit", 0.0),
                transactionCredit = o.optDouble("transaction_credit", 0.0),
                closingDebit = o.optDouble("closing_debit", 0.0),
                closingCredit = o.optDouble("closing_credit", 0.0),
                periodFrom = o.optString("period_from").takeIf { s -> s.isNotBlank() && s != "null" },
                periodTo = o.optString("period_to").takeIf { s -> s.isNotBlank() && s != "null" }
            )
        }
        return if (rows.isEmpty()) null else CachedList(rows, root.optLong("saved_at", 0L))
    }

    fun saveAnalytics(bundle: TroyeeAnalyticsBundle) {
        val root = JSONObject()
            .put("total_sales", bundle.totalSales)
            .put("total_purchases", bundle.totalPurchases)
            .put("total_collections", bundle.totalCollections)
            .put("overdue_row_count", bundle.overdueRowCount)
            .put("sentinel_date_count", bundle.sentinelDateCount)
        root.put(
            "monthly_trends",
            JSONArray().apply {
                bundle.monthlyTrends.forEach {
                    put(
                        JSONObject()
                            .put("month_key", it.monthKey)
                            .put("sales", it.sales)
                            .put("purchases", it.purchases)
                            .put("collections", it.collections)
                    )
                }
            }
        )
        root.put(
            "ageing_buckets",
            JSONArray().apply {
                bundle.ageingBuckets.forEach {
                    put(JSONObject().put("label", it.label).put("count", it.count).put("amount", it.amount))
                }
            }
        )
        root.put("top_customers_due", encodeTopRank(bundle.topCustomersByDue))
        root.put("top_customers_sales", encodeTopRank(bundle.topCustomersBySales))
        root.put("top_products", encodeTopRank(bundle.topProductsByOutward))
        writeJson("analytics", root)
    }

    fun loadAnalytics(): CachedAnalytics? {
        val root = readJson("analytics") ?: return null
        val mtArr = root.optJSONArray("monthly_trends") ?: JSONArray()
        val trends = (0 until mtArr.length()).mapNotNull { i ->
            val o = mtArr.optJSONObject(i) ?: return@mapNotNull null
            TroyeeMonthlyTrendPoint(
                monthKey = o.optString("month_key"),
                sales = o.optDouble("sales", 0.0),
                purchases = o.optDouble("purchases", 0.0),
                collections = o.optDouble("collections", 0.0)
            )
        }
        val agArr = root.optJSONArray("ageing_buckets") ?: JSONArray()
        val buckets = (0 until agArr.length()).mapNotNull { i ->
            val o = agArr.optJSONObject(i) ?: return@mapNotNull null
            TroyeeAgeingBucket(
                label = o.optString("label"),
                count = o.optInt("count", 0),
                amount = o.optDouble("amount", 0.0)
            )
        }
        val bundle = TroyeeAnalyticsBundle(
            monthlyTrends = trends,
            ageingBuckets = buckets,
            topCustomersByDue = decodeTopRank(root.optJSONArray("top_customers_due") ?: JSONArray()),
            topCustomersBySales = decodeTopRank(root.optJSONArray("top_customers_sales") ?: JSONArray()),
            topProductsByOutward = decodeTopRank(root.optJSONArray("top_products") ?: JSONArray()),
            totalSales = root.optDouble("total_sales", 0.0),
            totalPurchases = root.optDouble("total_purchases", 0.0),
            totalCollections = root.optDouble("total_collections", 0.0),
            overdueRowCount = root.optInt("overdue_row_count", 0),
            sentinelDateCount = root.optInt("sentinel_date_count", 0)
        )
        return CachedAnalytics(bundle, root.optLong("saved_at", 0L))
    }

    fun saveValidationCounts(counts: Map<String, Int>) {
        val obj = JSONObject()
        counts.forEach { (k, v) -> obj.put(k, v) }
        writeJson("validation_counts", JSONObject().put("counts", obj))
    }

    fun loadValidationCounts(): CachedCounts? {
        val root = readJson("validation_counts") ?: return null
        val obj = root.optJSONObject("counts") ?: return null
        val map = linkedMapOf<String, Int>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optInt(k, 0)
        }
        return if (map.isEmpty()) null else CachedCounts(map, root.optLong("saved_at", 0L))
    }

    fun saveSales(items: List<com.example.domain.TroyeeSalesInvoiceRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("invoice_no", it.invoiceNo).put("invoice_date", it.invoiceDate ?: JSONObject.NULL)
                    .put("party_name", it.partyName).put("customer_id", it.customerId ?: JSONObject.NULL).put("supplier_id", it.supplierId ?: JSONObject.NULL)
                    .put("voucher_id", it.voucherId ?: JSONObject.NULL).put("total_qty", it.totalQty).put("bonus_qty", it.bonusQty)
                    .put("gross_amount", it.grossAmount).put("other_less_amount", it.otherLessAmount).put("vat_amount", it.vatAmount).put("total_amount", it.totalAmount))
            }
        }
        writeJson("sales", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadSales(): Pair<CachedList<com.example.domain.TroyeeSalesInvoiceRow>, Int>? {
        val root = readJson("sales") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeSalesInvoiceRow(
                id = o.optString("id"), invoiceNo = o.optString("invoice_no"),
                invoiceDate = o.optString("invoice_date").takeIf { it.isNotBlank() && it != "null" },
                partyName = o.optString("party_name"),
                customerId = o.optString("customer_id").takeIf { it.isNotBlank() && it != "null" },
                supplierId = o.optString("supplier_id").takeIf { it.isNotBlank() && it != "null" },
                voucherId = o.optString("voucher_id").takeIf { it.isNotBlank() && it != "null" },
                totalQty = o.optInt("total_qty"), bonusQty = o.optInt("bonus_qty"),
                grossAmount = o.optDouble("gross_amount"), otherLessAmount = o.optDouble("other_less_amount"),
                vatAmount = o.optDouble("vat_amount"), totalAmount = o.optDouble("total_amount")
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    fun savePurchases(items: List<com.example.domain.TroyeePurchaseInvoiceRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("invoice_no", it.invoiceNo).put("invoice_date", it.invoiceDate ?: JSONObject.NULL)
                    .put("party_name", it.partyName).put("customer_id", it.customerId ?: JSONObject.NULL).put("supplier_id", it.supplierId ?: JSONObject.NULL)
                    .put("voucher_id", it.voucherId ?: JSONObject.NULL).put("total_qty", it.totalQty).put("bonus_qty", it.bonusQty)
                    .put("gross_amount", it.grossAmount).put("other_less_amount", it.otherLessAmount).put("vat_amount", it.vatAmount).put("total_amount", it.totalAmount))
            }
        }
        writeJson("purchases", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadPurchases(): Pair<CachedList<com.example.domain.TroyeePurchaseInvoiceRow>, Int>? {
        val root = readJson("purchases") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeePurchaseInvoiceRow(
                id = o.optString("id"), invoiceNo = o.optString("invoice_no"),
                invoiceDate = o.optString("invoice_date").takeIf { it.isNotBlank() && it != "null" },
                partyName = o.optString("party_name"),
                customerId = o.optString("customer_id").takeIf { it.isNotBlank() && it != "null" },
                supplierId = o.optString("supplier_id").takeIf { it.isNotBlank() && it != "null" },
                voucherId = o.optString("voucher_id").takeIf { it.isNotBlank() && it != "null" },
                totalQty = o.optInt("total_qty"), bonusQty = o.optInt("bonus_qty"),
                grossAmount = o.optDouble("gross_amount"), otherLessAmount = o.optDouble("other_less_amount"),
                vatAmount = o.optDouble("vat_amount"), totalAmount = o.optDouble("total_amount")
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    fun saveVouchers(items: List<com.example.domain.TroyeeVoucherRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("voucher_no", it.voucherNo).put("voucher_type", it.voucherType)
                    .put("report_section", it.reportSection ?: JSONObject.NULL).put("voucher_date", it.voucherDate ?: JSONObject.NULL)
                    .put("narration", it.narration ?: JSONObject.NULL).put("total_amount", it.totalAmount))
            }
        }
        writeJson("vouchers", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadVouchers(): Pair<CachedList<com.example.domain.TroyeeVoucherRow>, Int>? {
        val root = readJson("vouchers") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeVoucherRow(
                id = o.optString("id"), voucherNo = o.optString("voucher_no"), voucherType = o.optString("voucher_type"),
                reportSection = o.optString("report_section").takeIf { it.isNotBlank() && it != "null" },
                voucherDate = o.optString("voucher_date").takeIf { it.isNotBlank() && it != "null" },
                narration = o.optString("narration").takeIf { it.isNotBlank() && it != "null" },
                totalAmount = o.optDouble("total_amount")
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    fun saveReceivables(items: List<com.example.domain.TroyeeReceivableRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("customer_id", it.customerId ?: JSONObject.NULL).put("party_name", it.partyName)
                    .put("bill_date", it.billDate ?: JSONObject.NULL).put("bill_no", it.billNo ?: JSONObject.NULL).put("voucher_no", it.voucherNo ?: JSONObject.NULL)
                    .put("due_date", it.dueDate ?: JSONObject.NULL).put("receipt_date", it.receiptDate ?: JSONObject.NULL)
                    .put("receipt_date_was_sentinel", it.receiptDateWasSentinel).put("debit", it.debit).put("credit", it.credit)
                    .put("balance_amount", it.balanceAmount ?: JSONObject.NULL).put("balance_type", it.balanceType ?: JSONObject.NULL)
                    .put("overdue_days", it.overdueDays ?: JSONObject.NULL))
            }
        }
        writeJson("receivables", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadReceivables(): Pair<CachedList<com.example.domain.TroyeeReceivableRow>, Int>? {
        val root = readJson("receivables") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeReceivableRow(
                id = o.optString("id"),
                customerId = o.optString("customer_id").takeIf { it.isNotBlank() && it != "null" },
                partyName = o.optString("party_name"),
                billDate = o.optString("bill_date").takeIf { it.isNotBlank() && it != "null" },
                billNo = o.optString("bill_no").takeIf { it.isNotBlank() && it != "null" },
                voucherNo = o.optString("voucher_no").takeIf { it.isNotBlank() && it != "null" },
                dueDate = o.optString("due_date").takeIf { it.isNotBlank() && it != "null" },
                receiptDate = o.optString("receipt_date").takeIf { it.isNotBlank() && it != "null" },
                receiptDateWasSentinel = o.optBoolean("receipt_date_was_sentinel", false),
                debit = o.optDouble("debit"), credit = o.optDouble("credit"),
                balanceAmount = if (o.isNull("balance_amount")) null else o.optDouble("balance_amount"),
                balanceType = o.optString("balance_type").takeIf { it.isNotBlank() && it != "null" },
                overdueDays = if (o.isNull("overdue_days")) null else o.optInt("overdue_days")
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    fun saveStockSummary(items: List<com.example.domain.TroyeeProductSummaryRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("product_name", it.productName)
                    .put("product_group", it.productGroup ?: JSONObject.NULL).put("unit", it.unit ?: JSONObject.NULL)
                    .put("opening_qty", it.openingQty).put("opening_value", it.openingValue)
                    .put("inward_qty", it.inwardQty).put("inward_value", it.inwardValue)
                    .put("outward_qty", it.outwardQty).put("outward_value", it.outwardValue)
                    .put("closing_qty", it.closingQty).put("closing_rate", it.closingRate).put("closing_value", it.closingValue))
            }
        }
        writeJson("stock_summary", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadStockSummary(): Pair<CachedList<com.example.domain.TroyeeProductSummaryRow>, Int>? {
        val root = readJson("stock_summary") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeProductSummaryRow(
                id = o.optString("id"), productName = o.optString("product_name"),
                productGroup = o.optString("product_group").takeIf { it.isNotBlank() && it != "null" },
                unit = o.optString("unit").takeIf { it.isNotBlank() && it != "null" },
                openingQty = o.optInt("opening_qty"), openingValue = o.optDouble("opening_value"),
                inwardQty = o.optInt("inward_qty"), inwardValue = o.optDouble("inward_value"),
                outwardQty = o.optInt("outward_qty"), outwardValue = o.optDouble("outward_value"),
                closingQty = o.optInt("closing_qty"),
                closingRate = o.optDouble("closing_rate"), closingValue = o.optDouble("closing_value")
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    fun saveSuppliers(items: List<com.example.domain.TroyeeSupplierRow>) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("name", it.name).put("account_group", it.accountGroup ?: JSONObject.NULL)
                    .put("phone", it.phone ?: JSONObject.NULL).put("mobile", it.mobile ?: JSONObject.NULL).put("address", it.address ?: JSONObject.NULL)
                    .put("closing_debit", it.closingDebit ?: JSONObject.NULL).put("closing_credit", it.closingCredit ?: JSONObject.NULL)
                    .put("balance_note", it.balanceNote ?: JSONObject.NULL))
            }
        }
        writeJson("suppliers", JSONObject().put("items", arr))
    }

    fun loadSuppliers(): CachedList<com.example.domain.TroyeeSupplierRow>? {
        val root = readJson("suppliers") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeSupplierRow(
                id = o.optString("id"), name = o.optString("name"),
                accountGroup = o.optString("account_group").takeIf { it.isNotBlank() && it != "null" },
                phone = o.optString("phone").takeIf { it.isNotBlank() && it != "null" },
                mobile = o.optString("mobile").takeIf { it.isNotBlank() && it != "null" },
                address = o.optString("address").takeIf { it.isNotBlank() && it != "null" },
                closingDebit = if (o.isNull("closing_debit")) null else o.optDouble("closing_debit"),
                closingCredit = if (o.isNull("closing_credit")) null else o.optDouble("closing_credit"),
                balanceNote = o.optString("balance_note").takeIf { it.isNotBlank() && it != "null" }
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at"))
    }

    fun saveCashBook(items: List<com.example.domain.TroyeeCashBookRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("entry_date", it.entryDate ?: JSONObject.NULL).put("account_name", it.accountName)
                    .put("particular_name", it.particularName ?: JSONObject.NULL).put("voucher_type", it.voucherType ?: JSONObject.NULL)
                    .put("voucher_no", it.voucherNo ?: JSONObject.NULL).put("debit", it.debit).put("credit", it.credit))
            }
        }
        writeJson("cash_book", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadCashBook(): Pair<CachedList<com.example.domain.TroyeeCashBookRow>, Int>? {
        val root = readJson("cash_book") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeCashBookRow(
                id = o.optString("id"),
                entryDate = o.optString("entry_date").takeIf { it.isNotBlank() && it != "null" },
                accountName = o.optString("account_name"),
                particularName = o.optString("particular_name").takeIf { it.isNotBlank() && it != "null" },
                voucherType = o.optString("voucher_type").takeIf { it.isNotBlank() && it != "null" },
                voucherNo = o.optString("voucher_no").takeIf { it.isNotBlank() && it != "null" },
                debit = o.optDouble("debit"), credit = o.optDouble("credit")
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    fun saveCustomers(items: List<com.example.domain.TroyeeCustomerRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("name", it.name).put("account_group", it.accountGroup ?: JSONObject.NULL)
                    .put("phone", it.phone ?: JSONObject.NULL).put("mobile", it.mobile ?: JSONObject.NULL).put("address", it.address ?: JSONObject.NULL)
                    .put("opening_balance", it.openingBalance)
                    .put("transaction_debit", it.transactionDebit).put("transaction_credit", it.transactionCredit)
                    .put("closing_debit", it.closingDebit).put("closing_credit", it.closingCredit)
                    .put("balance_type", it.balanceType ?: JSONObject.NULL))
            }
        }
        writeJson("customers", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadCustomers(): Pair<CachedList<com.example.domain.TroyeeCustomerRow>, Int>? {
        val root = readJson("customers") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeCustomerRow(
                id = o.optString("id"), name = o.optString("name"),
                accountGroup = o.optString("account_group").takeIf { it.isNotBlank() && it != "null" },
                phone = o.optString("phone").takeIf { it.isNotBlank() && it != "null" },
                mobile = o.optString("mobile").takeIf { it.isNotBlank() && it != "null" },
                address = o.optString("address").takeIf { it.isNotBlank() && it != "null" },
                openingBalance = o.optDouble("opening_balance"),
                transactionDebit = o.optDouble("transaction_debit"),
                transactionCredit = o.optDouble("transaction_credit"),
                closingDebit = o.optDouble("closing_debit"),
                closingCredit = o.optDouble("closing_credit"),
                balanceType = o.optString("balance_type").takeIf { it.isNotBlank() && it != "null" }
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    fun saveLedgers(items: List<com.example.domain.TroyeeLedgerRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("name", it.name).put("account_group", it.accountGroup ?: JSONObject.NULL)
                    .put("ledger_type", it.ledgerType ?: JSONObject.NULL)
                    .put("opening_debit", it.openingDebit).put("opening_credit", it.openingCredit)
                    .put("transaction_debit", it.transactionDebit).put("transaction_credit", it.transactionCredit)
                    .put("closing_debit", it.closingDebit).put("closing_credit", it.closingCredit))
            }
        }
        writeJson("ledgers", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadLedgers(): Pair<CachedList<com.example.domain.TroyeeLedgerRow>, Int>? {
        val root = readJson("ledgers") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeLedgerRow(
                id = o.optString("id"), name = o.optString("name"),
                accountGroup = o.optString("account_group").takeIf { it.isNotBlank() && it != "null" },
                ledgerType = o.optString("ledger_type").takeIf { it.isNotBlank() && it != "null" },
                openingDebit = o.optDouble("opening_debit"), openingCredit = o.optDouble("opening_credit"),
                transactionDebit = o.optDouble("transaction_debit"), transactionCredit = o.optDouble("transaction_credit"),
                closingDebit = o.optDouble("closing_debit"), closingCredit = o.optDouble("closing_credit")
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    fun saveGroupSummaries(items: List<com.example.domain.TroyeeAccountGroupSummaryRow>, totalCount: Int) {
        val arr = JSONArray().apply {
            items.forEach {
                put(JSONObject().put("id", it.id).put("account_group", it.accountGroup).put("ledger_name", it.ledgerName)
                    .put("summary_type", it.summaryType ?: JSONObject.NULL).put("opening_balance", it.openingBalance)
                    .put("transaction_debit", it.transactionDebit).put("transaction_credit", it.transactionCredit)
                    .put("closing_debit", it.closingDebit).put("closing_credit", it.closingCredit))
            }
        }
        writeJson("group_summaries", JSONObject().put("items", arr).put("total", totalCount))
    }

    fun loadGroupSummaries(): Pair<CachedList<com.example.domain.TroyeeAccountGroupSummaryRow>, Int>? {
        val root = readJson("group_summaries") ?: return null
        val arr = root.optJSONArray("items") ?: JSONArray()
        val list = (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            com.example.domain.TroyeeAccountGroupSummaryRow(
                id = o.optString("id"), accountGroup = o.optString("account_group"), ledgerName = o.optString("ledger_name"),
                summaryType = o.optString("summary_type").takeIf { it.isNotBlank() && it != "null" },
                openingBalance = o.optDouble("opening_balance"),
                transactionDebit = o.optDouble("transaction_debit"),
                transactionCredit = o.optDouble("transaction_credit"),
                closingDebit = o.optDouble("closing_debit"),
                closingCredit = o.optDouble("closing_credit")
            )
        }
        return if (list.isEmpty()) null else CachedList(list, root.optLong("saved_at")) to root.optInt("total", list.size)
    }

    private fun encodeFinancials(rows: List<TroyeeFinancialReportLine>): JSONArray = JSONArray().apply {
        rows.forEach {
            put(
                JSONObject()
                    .put("id", it.id)
                    .put("report_name", it.reportName)
                    .put("section", it.section ?: JSONObject.NULL)
                    .put("side", it.side ?: JSONObject.NULL)
                    .put("line_name", it.lineName)
                    .put("amount", it.amount ?: JSONObject.NULL)
                    .put("is_total", it.isTotal)
                    .put("amount_source", it.amountSource ?: JSONObject.NULL)
                    .put("sort_order", it.sortOrder)
                    .put("period_from", it.periodFrom ?: JSONObject.NULL)
                    .put("period_to", it.periodTo ?: JSONObject.NULL)
            )
        }
    }

    private fun decodeFinancials(arr: JSONArray): List<TroyeeFinancialReportLine> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            TroyeeFinancialReportLine(
                id = o.optString("id"),
                reportName = o.optString("report_name"),
                section = o.optString("section").takeIf { s -> s.isNotBlank() && s != "null" },
                side = o.optString("side").takeIf { s -> s.isNotBlank() && s != "null" },
                lineName = o.optString("line_name"),
                amount = if (o.isNull("amount")) null else o.optDouble("amount"),
                isTotal = o.optBoolean("is_total", false),
                amountSource = o.optString("amount_source").takeIf { s -> s.isNotBlank() && s != "null" },
                sortOrder = o.optInt("sort_order", i),
                periodFrom = o.optString("period_from").takeIf { s -> s.isNotBlank() && s != "null" },
                periodTo = o.optString("period_to").takeIf { s -> s.isNotBlank() && s != "null" }
            )
        }

    private fun encodeTopRank(items: List<TroyeeTopRankItem>): JSONArray = JSONArray().apply {
        items.forEach {
            put(
                JSONObject()
                    .put("name", it.name)
                    .put("amount", it.amount)
                    .put("qty", it.qty)
                    .put("sub_label", it.subLabel ?: JSONObject.NULL)
            )
        }
    }

    private fun decodeTopRank(arr: JSONArray): List<TroyeeTopRankItem> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            TroyeeTopRankItem(
                name = o.optString("name"),
                amount = o.optDouble("amount", 0.0),
                qty = o.optInt("qty", 0),
                subLabel = o.optString("sub_label").takeIf { s -> s.isNotBlank() && s != "null" }
            )
        }
}
