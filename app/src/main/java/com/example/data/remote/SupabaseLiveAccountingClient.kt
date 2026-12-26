package com.example.data.remote

import com.example.data.local.LiveAccountingStore
import com.example.domain.DualRolePartyLink
import com.example.domain.LiveVoucherLine
import com.example.domain.LiveVoucherRecord
import com.example.domain.LiveVoucherType
import com.example.domain.PartyRoleType
import com.example.domain.TradeAdjustmentEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Syncs Phase 3 live double-entry vouchers, bonus/other_less trade adjustments,
 * and dual-role parties with Supabase PostgREST tables defined in migration 008.
 */
class SupabaseLiveAccountingClient(
    private val config: SupabaseConfig = SupabaseConfig(),
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    val isConfigured: Boolean get() = config.isConfigured

    private fun Request.Builder.withAuth(prefer: String? = null): Request.Builder {
        val key = config.anonKey
        val userJwt = SupabaseAuthSession.activeAccessTokenOrNull()
        header("apikey", key)
        if (!userJwt.isNullOrBlank()) {
            header("Authorization", "Bearer $userJwt")
        } else if (key.count { it == '.' } == 2) {
            header("Authorization", "Bearer $key")
        }
        header("Accept", "application/json")
        if (!prefer.isNullOrBlank()) header("Prefer", prefer)
        return this
    }

    private suspend fun upsertRows(table: String, rows: JSONArray, onConflict: String) =
        withContext(Dispatchers.IO) {
            if (rows.length() == 0) return@withContext
            val req = Request.Builder()
                .url("${config.url}/rest/v1/$table?on_conflict=$onConflict")
                .withAuth(prefer = "resolution=merge-duplicates,return=minimal")
                .post(rows.toString().toRequestBody(jsonMediaType))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    throw IllegalStateException("Sync $table failed (HTTP ${resp.code}): ${body.take(160)}")
                }
            }
        }

    private suspend fun fetchRows(table: String, select: String = "*"): JSONArray =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("${config.url}/rest/v1/$table?select=$select&limit=2000")
                .withAuth()
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Fetch $table failed (HTTP ${resp.code}): ${body.take(160)}")
                }
                JSONArray(body)
            }
        }

    suspend fun pushSnapshot(snapshot: LiveAccountingStore.Snapshot) {
        if (!isConfigured) throw IllegalStateException("SUPABASE_ANON_KEY is not configured")

        val voucherRows = JSONArray()
        val lineRows = JSONArray()
        snapshot.vouchers.forEach { v ->
            voucherRows.put(
                JSONObject()
                    .put("id", v.id)
                    .put("voucher_no", v.voucherNo)
                    .put("voucher_type", v.voucherType.dbValue)
                    .put("voucher_date", v.voucherDate)
                    .put("narration", v.narration)
                    .put("total_debit", v.totalDebit)
                    .put("total_credit", v.totalCredit)
                    .put("voided", v.voided)
                    .put("created_at", v.createdAt)
            )
            v.lines.forEachIndexed { idx, l ->
                lineRows.put(
                    JSONObject()
                        .put("id", l.id)
                        .put("voucher_id", v.id)
                        .put("line_no", idx + 1)
                        .put("ledger_name", l.ledgerName)
                        .put("account_group", l.accountGroup)
                        .put("debit", l.debit)
                        .put("credit", l.credit)
                        .put("note", l.note)
                )
            }
        }
        upsertRows("live_vouchers", voucherRows, "id")
        upsertRows("live_voucher_lines", lineRows, "id")

        val adjRows = JSONArray()
        snapshot.adjustments.forEach { a ->
            adjRows.put(
                JSONObject()
                    .put("id", a.id)
                    .put("entry_date", a.date)
                    .put("party_name", a.partyName)
                    .put("invoice_ref", a.invoiceRef)
                    .put("role_type", a.roleType.dbValue)
                    .put("bonus_qty", a.bonusQty)
                    .put("other_less_amount", a.otherLessAmount)
                    .put("contra_amount", a.contraAmount)
                    .put("note", a.note)
                    .put("created_at", a.createdAt)
            )
        }
        upsertRows("trade_adjustments", adjRows, "id")

        val dualRows = JSONArray()
        snapshot.dualRoleParties.forEach { d ->
            dualRows.put(
                JSONObject()
                    .put("id", "dual-${d.partyName.lowercase().replace(Regex("[^a-z0-9]+"), "-")}")
                    .put("party_name", d.partyName)
                    .put("sales_count_hint", d.salesCountHint)
                    .put("purchase_count_hint", d.purchaseCountHint)
                    .put("note", d.note)
                    .put("created_at", System.currentTimeMillis())
            )
        }
        upsertRows("dual_role_parties", dualRows, "party_name")
    }

    suspend fun pullSnapshot(): LiveAccountingStore.Snapshot {
        if (!isConfigured) throw IllegalStateException("SUPABASE_ANON_KEY is not configured")

        val vouchersArr = fetchRows("live_vouchers")
        val linesArr = fetchRows("live_voucher_lines")
        val adjArr = fetchRows("trade_adjustments")
        val dualArr = fetchRows("dual_role_parties")

        val linesByVoucher = mutableMapOf<String, MutableList<Pair<Int, LiveVoucherLine>>>()
        for (i in 0 until linesArr.length()) {
            val o = linesArr.optJSONObject(i) ?: continue
            val vid = o.optString("voucher_id")
            if (vid.isBlank()) continue
            val line = LiveVoucherLine(
                id = o.optString("id", UUID.randomUUID().toString()),
                ledgerName = o.optString("ledger_name"),
                accountGroup = o.optString("account_group"),
                debit = o.optDouble("debit", 0.0),
                credit = o.optDouble("credit", 0.0),
                note = o.optString("note")
            )
            linesByVoucher.getOrPut(vid) { mutableListOf() }.add(o.optInt("line_no", i + 1) to line)
        }

        val vouchers = (0 until vouchersArr.length()).mapNotNull { i ->
            val o = vouchersArr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id")
            if (id.isBlank()) return@mapNotNull null
            val sortedLines = linesByVoucher[id].orEmpty().sortedBy { it.first }.map { it.second }
            LiveVoucherRecord(
                id = id,
                voucherNo = o.optString("voucher_no"),
                voucherType = LiveVoucherType.fromDb(o.optString("voucher_type")),
                voucherDate = o.optString("voucher_date"),
                narration = o.optString("narration"),
                lines = sortedLines,
                createdAt = o.optLong("created_at", 0L),
                voided = o.optBoolean("voided", false)
            )
        }.sortedByDescending { it.createdAt }

        val adjustments = (0 until adjArr.length()).mapNotNull { i ->
            val o = adjArr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id")
            if (id.isBlank()) return@mapNotNull null
            TradeAdjustmentEntry(
                id = id,
                date = o.optString("entry_date"),
                partyName = o.optString("party_name"),
                invoiceRef = o.optString("invoice_ref"),
                roleType = PartyRoleType.fromDb(o.optString("role_type")),
                bonusQty = o.optInt("bonus_qty", 0),
                otherLessAmount = o.optDouble("other_less_amount", 0.0),
                contraAmount = o.optDouble("contra_amount", 0.0),
                note = o.optString("note"),
                createdAt = o.optLong("created_at", 0L)
            )
        }.sortedByDescending { it.createdAt }

        val duals = (0 until dualArr.length()).mapNotNull { i ->
            val o = dualArr.optJSONObject(i) ?: return@mapNotNull null
            val name = o.optString("party_name")
            if (name.isBlank()) return@mapNotNull null
            DualRolePartyLink(
                partyName = name,
                note = o.optString("note"),
                salesCountHint = o.optInt("sales_count_hint", 0),
                purchaseCountHint = o.optInt("purchase_count_hint", 0)
            )
        }

        return LiveAccountingStore.Snapshot(vouchers, adjustments, duals)
    }
}
