package com.example.data.local

import android.content.Context
import com.example.domain.DualRolePartyLink
import com.example.domain.LiveVoucherLine
import com.example.domain.LiveVoucherRecord
import com.example.domain.LiveVoucherType
import com.example.domain.PartyRoleType
import com.example.domain.TradeAdjustmentEntry
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.abs

/**
 * Local JSON store for live double-entry vouchers, bonus qty / other_less
 * trade adjustments, and dual-role party mappings. Stored separately from
 * Room v4 operational sales so zero double-counting or migration risk occurs.
 */
class LiveAccountingStore(context: Context) {

    private val storeFile = File(context.filesDir, "live_accounting_store.json")
    private val lock = Any()

    data class Snapshot(
        val vouchers: List<LiveVoucherRecord>,
        val adjustments: List<TradeAdjustmentEntry>,
        val dualRoleParties: List<DualRolePartyLink>
    )

    val defaultLedgers: List<String> = listOf(
        "Cash in Hand",
        "Brac Bank",
        "City Bank",
        "City Bank Load 2",
        "Lankabangla",
        "Capital Of Uazzal",
        "Sales Account",
        "Purchase Account",
        "E Samprity BD LTD",
        "Discount / Other Less",
        "Operating Expense",
        "Salary & Allowance",
        "Conveyance",
        "Rent",
        "VAT Payable",
        "Rounding Off"
    )

    private val seededDualRoleParties: List<DualRolePartyLink> = listOf(
        DualRolePartyLink(
            partyName = "E Samprity BD LTD",
            note = "Verified dual-role party in Troyee 2.4 (listed as Supplier and appears on 4 Sales invoices).",
            salesCountHint = 4,
            purchaseCountHint = 0
        )
    )

    fun loadSnapshot(): Snapshot = synchronized(lock) {
        if (!storeFile.exists()) {
            return Snapshot(emptyList(), emptyList(), seededDualRoleParties)
        }
        return try {
            val root = JSONObject(storeFile.readText())
            val vouchers = decodeVouchers(root.optJSONArray("vouchers") ?: JSONArray())
            val adjustments = decodeAdjustments(root.optJSONArray("adjustments") ?: JSONArray())
            val dual = decodeDualRoleParties(root.optJSONArray("dual_role_parties") ?: JSONArray())
                .ifEmpty { seededDualRoleParties }
            Snapshot(vouchers, adjustments, dual)
        } catch (_: Exception) {
            Snapshot(emptyList(), emptyList(), seededDualRoleParties)
        }
    }

    private fun saveSnapshot(snapshot: Snapshot) {
        val root = JSONObject()
            .put("vouchers", encodeVouchers(snapshot.vouchers))
            .put("adjustments", encodeAdjustments(snapshot.adjustments))
            .put("dual_role_parties", encodeDualRoleParties(snapshot.dualRoleParties))
        storeFile.writeText(root.toString())
    }

    fun addVoucher(
        voucherType: LiveVoucherType,
        voucherDate: String,
        narration: String,
        rawLines: List<LiveVoucherLine>
    ): LiveVoucherRecord = synchronized(lock) {
        val cleanDate = voucherDate.trim()
        require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            "Valid date (YYYY-MM-DD) is required"
        }
        val cleanLines = rawLines
            .map {
                it.copy(
                    ledgerName = it.ledgerName.trim(),
                    accountGroup = it.accountGroup.trim(),
                    note = it.note.trim()
                )
            }
            .filter { it.ledgerName.isNotEmpty() && (it.debit > 0.0 || it.credit > 0.0) }
        require(cleanLines.size >= 2) {
            "At least two Dr/Cr lines are required"
        }
        require(cleanLines.all { it.debit >= 0.0 && it.credit >= 0.0 }) {
            "Debit and credit amounts must be non-negative"
        }
        require(cleanLines.none { it.debit > 0.0 && it.credit > 0.0 }) {
            "Each line must carry either Debit or Credit, not both"
        }
        val totalDr = cleanLines.sumOf { it.debit }
        val totalCr = cleanLines.sumOf { it.credit }
        require(totalDr > 0.0 && abs(totalDr - totalCr) < 0.01) {
            "Voucher is unbalanced: Dr ($totalDr) must equal Cr ($totalCr)"
        }

        val current = loadSnapshot()
        val seq = current.vouchers.count { it.voucherType == voucherType } + 1
        val compactDate = cleanDate.replace("-", "")
        val record = LiveVoucherRecord(
            id = UUID.randomUUID().toString(),
            voucherNo = "${voucherType.prefix}-$compactDate-${seq.toString().padStart(3, '0')}",
            voucherType = voucherType,
            voucherDate = cleanDate,
            narration = narration.trim(),
            lines = cleanLines,
            createdAt = System.currentTimeMillis(),
            voided = false
        )
        saveSnapshot(current.copy(vouchers = listOf(record) + current.vouchers))
        return record
    }

    fun setVoucherVoided(voucherId: String, voided: Boolean) = synchronized(lock) {
        val current = loadSnapshot()
        val updated = current.vouchers.map {
            if (it.id == voucherId) it.copy(voided = voided) else it
        }
        saveSnapshot(current.copy(vouchers = updated))
    }

    fun updateVoucher(
        voucherId: String,
        voucherType: LiveVoucherType,
        voucherDate: String,
        narration: String,
        rawLines: List<LiveVoucherLine>
    ): LiveVoucherRecord = synchronized(lock) {
        val cleanDate = voucherDate.trim()
        require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            "Valid date (YYYY-MM-DD) is required"
        }
        val cleanLines = rawLines
            .map {
                it.copy(
                    ledgerName = it.ledgerName.trim(),
                    accountGroup = it.accountGroup.trim(),
                    note = it.note.trim()
                )
            }
            .filter { it.ledgerName.isNotEmpty() && (it.debit > 0.0 || it.credit > 0.0) }
        require(cleanLines.size >= 2) { "At least two Dr/Cr lines are required" }
        require(cleanLines.all { it.debit >= 0.0 && it.credit >= 0.0 }) { "Debit and credit amounts must be non-negative" }
        require(cleanLines.none { it.debit > 0.0 && it.credit > 0.0 }) { "Each line must carry either Debit or Credit, not both" }
        val totalDr = cleanLines.sumOf { it.debit }
        val totalCr = cleanLines.sumOf { it.credit }
        require(totalDr > 0.0 && abs(totalDr - totalCr) < 0.01) {
            "Voucher is unbalanced: Dr ($totalDr) must equal Cr ($totalCr)"
        }
        val current = loadSnapshot()
        val existing = current.vouchers.firstOrNull { it.id == voucherId }
            ?: throw IllegalArgumentException("Voucher not found")
        val updatedRecord = existing.copy(
            voucherType = voucherType,
            voucherDate = cleanDate,
            narration = narration.trim(),
            lines = cleanLines
        )
        saveSnapshot(
            current.copy(
                vouchers = current.vouchers.map { if (it.id == voucherId) updatedRecord else it }
            )
        )
        return updatedRecord
    }

    fun mergeFromCloud(remote: Snapshot): Snapshot = synchronized(lock) {
        val local = loadSnapshot()
        val vouchersMerged = (local.vouchers + remote.vouchers)
            .associateBy { it.id }
            .values
            .sortedByDescending { it.createdAt }
        val adjMerged = (local.adjustments + remote.adjustments)
            .associateBy { it.id }
            .values
            .sortedByDescending { it.createdAt }
        val dualMerged = (local.dualRoleParties + remote.dualRoleParties)
            .distinctBy { it.partyName.lowercase() }
        val merged = Snapshot(vouchersMerged, adjMerged, dualMerged.ifEmpty { seededDualRoleParties })
        saveSnapshot(merged)
        return merged
    }

    fun computeLedgerNetImpact(vouchers: List<LiveVoucherRecord> = loadSnapshot().vouchers): Map<String, Double> {
        val out = linkedMapOf<String, Double>()
        vouchers.filterNot { it.voided }.forEach { v ->
            v.lines.forEach { l ->
                val prev = out[l.ledgerName] ?: 0.0
                out[l.ledgerName] = prev + (l.debit - l.credit)
            }
        }
        return out
    }

    fun addAdjustment(
        date: String,
        partyName: String,
        invoiceRef: String,
        roleType: PartyRoleType,
        bonusQty: Int,
        otherLessAmount: Double,
        contraAmount: Double,
        note: String
    ): TradeAdjustmentEntry = synchronized(lock) {
        val cleanDate = date.trim()
        val cleanParty = partyName.trim()
        require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Valid date (YYYY-MM-DD) is required" }
        require(cleanParty.isNotEmpty()) { "Party name is required" }
        require(bonusQty >= 0 && otherLessAmount >= 0.0 && contraAmount >= 0.0) {
            "Bonus qty, other less, and contra amounts must be non-negative"
        }
        require(bonusQty > 0 || otherLessAmount > 0.0 || contraAmount > 0.0) {
            "Enter at least one of Bonus Qty, Other Less, or Contra Amount"
        }
        val entry = TradeAdjustmentEntry(
            id = UUID.randomUUID().toString(),
            date = cleanDate,
            partyName = cleanParty,
            invoiceRef = invoiceRef.trim(),
            roleType = roleType,
            bonusQty = bonusQty,
            otherLessAmount = otherLessAmount,
            contraAmount = contraAmount,
            note = note.trim(),
            createdAt = System.currentTimeMillis()
        )
        val current = loadSnapshot()
        val updatedDual = if (roleType == PartyRoleType.DUAL_ROLE &&
            current.dualRoleParties.none { it.partyName.equals(cleanParty, ignoreCase = true) }
        ) {
            current.dualRoleParties + DualRolePartyLink(
                partyName = cleanParty,
                note = note.trim().ifBlank { "Marked as dual-role party via live trade adjustment." }
            )
        } else {
            current.dualRoleParties
        }
        saveSnapshot(
            current.copy(
                adjustments = listOf(entry) + current.adjustments,
                dualRoleParties = updatedDual
            )
        )
        return entry
    }

    fun deleteAdjustment(id: String) = synchronized(lock) {
        val current = loadSnapshot()
        saveSnapshot(current.copy(adjustments = current.adjustments.filterNot { it.id == id }))
    }

    fun addDualRoleParty(partyName: String, note: String) = synchronized(lock) {
        val clean = partyName.trim()
        require(clean.isNotEmpty()) { "Party name is required" }
        val current = loadSnapshot()
        if (current.dualRoleParties.any { it.partyName.equals(clean, ignoreCase = true) }) return
        saveSnapshot(
            current.copy(
                dualRoleParties = current.dualRoleParties + DualRolePartyLink(
                    partyName = clean,
                    note = note.trim()
                )
            )
        )
    }

    private fun encodeVouchers(list: List<LiveVoucherRecord>): JSONArray = JSONArray().apply {
        list.forEach { v ->
            val linesArr = JSONArray().apply {
                v.lines.forEach { l ->
                    put(
                        JSONObject()
                            .put("id", l.id)
                            .put("ledger_name", l.ledgerName)
                            .put("account_group", l.accountGroup)
                            .put("debit", l.debit)
                            .put("credit", l.credit)
                            .put("note", l.note)
                    )
                }
            }
            put(
                JSONObject()
                    .put("id", v.id)
                    .put("voucher_no", v.voucherNo)
                    .put("voucher_type", v.voucherType.dbValue)
                    .put("voucher_date", v.voucherDate)
                    .put("narration", v.narration)
                    .put("lines", linesArr)
                    .put("created_at", v.createdAt)
                    .put("voided", v.voided)
            )
        }
    }

    private fun decodeVouchers(arr: JSONArray): List<LiveVoucherRecord> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val linesArr = o.optJSONArray("lines") ?: JSONArray()
            val lines = (0 until linesArr.length()).mapNotNull { j ->
                val lo = linesArr.optJSONObject(j) ?: return@mapNotNull null
                LiveVoucherLine(
                    id = lo.optString("id", UUID.randomUUID().toString()),
                    ledgerName = lo.optString("ledger_name"),
                    accountGroup = lo.optString("account_group"),
                    debit = lo.optDouble("debit", 0.0),
                    credit = lo.optDouble("credit", 0.0),
                    note = lo.optString("note")
                )
            }
            LiveVoucherRecord(
                id = o.optString("id"),
                voucherNo = o.optString("voucher_no"),
                voucherType = LiveVoucherType.fromDb(o.optString("voucher_type")),
                voucherDate = o.optString("voucher_date"),
                narration = o.optString("narration"),
                lines = lines,
                createdAt = o.optLong("created_at", 0L),
                voided = o.optBoolean("voided", false)
            )
        }

    private fun encodeAdjustments(list: List<TradeAdjustmentEntry>): JSONArray = JSONArray().apply {
        list.forEach { a ->
            put(
                JSONObject()
                    .put("id", a.id)
                    .put("date", a.date)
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
    }

    private fun decodeAdjustments(arr: JSONArray): List<TradeAdjustmentEntry> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            TradeAdjustmentEntry(
                id = o.optString("id"),
                date = o.optString("date"),
                partyName = o.optString("party_name"),
                invoiceRef = o.optString("invoice_ref"),
                roleType = PartyRoleType.fromDb(o.optString("role_type")),
                bonusQty = o.optInt("bonus_qty", 0),
                otherLessAmount = o.optDouble("other_less_amount", 0.0),
                contraAmount = o.optDouble("contra_amount", 0.0),
                note = o.optString("note"),
                createdAt = o.optLong("created_at", 0L)
            )
        }

    private fun encodeDualRoleParties(list: List<DualRolePartyLink>): JSONArray = JSONArray().apply {
        list.forEach { d ->
            put(
                JSONObject()
                    .put("party_name", d.partyName)
                    .put("note", d.note)
                    .put("sales_count_hint", d.salesCountHint)
                    .put("purchase_count_hint", d.purchaseCountHint)
            )
        }
    }

    private fun decodeDualRoleParties(arr: JSONArray): List<DualRolePartyLink> =
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            DualRolePartyLink(
                partyName = o.optString("party_name"),
                note = o.optString("note"),
                salesCountHint = o.optInt("sales_count_hint", 0),
                purchaseCountHint = o.optInt("purchase_count_hint", 0)
            )
        }
}
