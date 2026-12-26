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
