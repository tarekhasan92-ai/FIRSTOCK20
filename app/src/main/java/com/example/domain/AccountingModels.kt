package com.example.domain

enum class LiveVoucherType(
    val dbValue: String,
    val bnLabel: String,
    val enLabel: String,
    val prefix: String
) {
    JOURNAL("journal", "জার্নাল", "Journal", "JV"),
    CONTRA("contra", "কন্ট্রা", "Contra", "CV"),
    RECEIPT("receipt", "রিসিপ্ট", "Receipt", "RV"),
    PAYMENT("payment", "পেমেন্ট", "Payment", "PV");

    companion object {
        fun fromDb(value: String): LiveVoucherType =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: JOURNAL
    }
}

data class LiveVoucherLine(
    val id: String,
    val ledgerName: String,
    val accountGroup: String = "",
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val note: String = ""
)

data class LiveVoucherRecord(
    val id: String,
    val voucherNo: String,
    val voucherType: LiveVoucherType,
    val voucherDate: String,
    val narration: String,
    val lines: List<LiveVoucherLine>,
    val createdAt: Long,
    val voided: Boolean = false
) {
    val totalDebit: Double get() = lines.sumOf { it.debit }
    val totalCredit: Double get() = lines.sumOf { it.credit }
}

enum class PartyRoleType(
    val dbValue: String,
    val bnLabel: String,
    val enLabel: String
) {
    DUAL_ROLE("dual_role", "ডুয়াল-রোল (ক্রেতা+সাপ্লায়ার)", "Dual-Role"),
    CUSTOMER("customer", "ক্রেতা", "Customer"),
    SUPPLIER("supplier", "সাপ্লায়ার", "Supplier");

    companion object {
        fun fromDb(value: String): PartyRoleType =
            entries.firstOrNull { it.dbValue.equals(value, ignoreCase = true) } ?: DUAL_ROLE
    }
}

data class TradeAdjustmentEntry(
    val id: String,
    val date: String,
    val partyName: String,
    val invoiceRef: String,
    val roleType: PartyRoleType,
    val bonusQty: Int = 0,
    val otherLessAmount: Double = 0.0,
    val contraAmount: Double = 0.0,
    val note: String = "",
    val createdAt: Long
)

data class DualRolePartyLink(
    val partyName: String,
    val note: String,
    val salesCountHint: Int = 0,
    val purchaseCountHint: Int = 0
)
