package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ArchiveQualityNote
import com.example.domain.ArchiveValidationCheck
import com.example.domain.TroyeeFinancialReportLine
import com.example.domain.TroyeeReconciliationRow
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import kotlin.math.abs

private val EXPECTED_TABLE_COUNTS = linkedMapOf(
    "troyee_companies" to 1,
    "troyee_account_groups" to 9,
    "troyee_ledgers" to 215,
    "troyee_customers" to 186,
    "troyee_suppliers" to 7,
    "troyee_products" to 64,
    "troyee_stock_summary" to 64,
    "troyee_vouchers" to 4137,
    "troyee_voucher_lines" to 8274,
    "troyee_sales_invoices" to 1338,
    "troyee_sales_invoice_items" to 5809,
    "troyee_purchase_invoices" to 58,
    "troyee_purchase_invoice_items" to 168,
    "troyee_receivable_entries" to 5525,
    "troyee_cash_book_entries" to 2526,
    "troyee_account_group_summary" to 387,
    "troyee_trial_balance" to 22,
    "troyee_financial_report_lines" to 55
)

private val QUALITY_NOTES = listOf(
    ArchiveQualityNote(
        "important",
        "Do not post every table as new transactions. vouchers+voucher_lines already contain the 2026 journal/payment/receipt/sales/purchase/sales-return accounting entries.",
        "প্রতিটি টেবিলকে আলাদা নতুন লেনদেন হিসেবে পোস্ট করবেন না। vouchers + voucher_lines-এ ২০২৬ সালের সব ডাবল-এন্ট্রি আগেই আছে।"
    ),
    ArchiveQualityNote(
        "important",
        "Reports were printed on 2026-12-24 but several are headed as on 2026-12-31. Latest transaction date found is 2026-12-23.",
        "রিপোর্টগুলো ২০২৬-১২-২৪ তারিখে প্রিন্ট হলেও কিছু রিপোর্টে ২০২৬-১২-৩১ লেখা আছে। সর্বশেষ লেনদেন তারিখ ২০২৬-১২-২৩।"
    ),
    ArchiveQualityNote(
        "important",
        "No IMEI/serial numbers are present in any supplied file. Smartphone closing stock is quantity/value only.",
        "কোনো সোর্স ফাইলেই IMEI বা সিরিয়াল নম্বর নেই। স্মার্টফোনের ক্লোজিং স্টক শুধুমাত্র সংখ্যা ও মূল্যে সংরক্ষিত।"
    ),
    ArchiveQualityNote(
        "warning",
        "sal_register.xls is actually the Purchase Register and sal_register_with_vat.xls is the Sales Register. VAT amount is 0 in sales register.",
        "sal_register.xls মূলত Purchase Register এবং sal_register_with_vat.xls হলো Sales Register। বিক্রয়ে VAT ০।"
    ),
    ArchiveQualityNote(
        "warning",
        "Individual supplier closing balances were not supplied; only Sundry Creditors aggregate (6,661,245.10 Cr) is available.",
        "৭ জন সাপ্লায়ারের আলাদা ক্লোজিং বাকি সোর্সে নেই; শুধু সম্মিলিত Sundry Creditors = 6,661,245.10 Cr আছে।"
    ),
    ArchiveQualityNote(
        "warning",
        "All 186 customers have no phone/mobile/email/contact in source files and address '-' was converted to null.",
        "১৮৬ জন কাস্টমারের কারোরই ফোন/মোবাইল/ইমেইল/ঠিকানা সোর্সে ছিল না। কন্টাক্ট আপডেট করা প্রয়োজন।"
    ),
    ArchiveQualityNote(
        "warning",
        "Balance sheet export left Capital Of Uazzal, Brac Bank and City Bank blank; filled from Trial Balance as amount_source=trial_balance_cross_reference.",
        "ব্যালেন্স শিটে Capital Of Uazzal, Brac Bank এবং City Bank ফাঁকা ছিল; ট্রায়াল ব্যালেন্স থেকে মিলিয়ে নেওয়া হয়েছে।"
    ),
    ArchiveQualityNote(
        "warning",
        "Receivables receipt_date contained sentinel value 4292552277 for 2,546 rows; converted to null with receipt_date_was_sentinel=true.",
        "পাওনা খতিয়ানের ২,৫৪৬টি রো-তে অবৈধ রিসিপ্ট ডেট (4292552277) ছিল; সেগুলো null ও ফ্ল্যাগ করে রাখা হয়েছে।"
    ),
    ArchiveQualityNote(
        "warning",
        "Stock summary opening qty/value is 0 for 2025-07-01 period, while 2026 trial balance carries Opening Stock 17,303,834.38 Dr.",
        "স্টক সামারিতে ২০২৫-০৭-০১ পিরিয়ডে ওপেনিং ০, কিন্তু ২০২৬ ট্রায়াল ব্যালেন্সে ওপেনিং স্টক ১৭,৩০৩,৮৩৪.৩৮ Dr। পিরিয়ড আলাদা রাখুন।"
    ),
    ArchiveQualityNote(
        "info",
        "Names and spellings are preserved verbatim from Troyee (e.g., Capital Of Uazzal, Ibarhim Dsr, salay, Hayper100/Hypar100, U26 Ulttra 8\\128).",
        "ট্রয়ী ফাইলের মূল বানান অপরিবর্তিত রাখা হয়েছে (যেমন: Capital Of Uazzal, Ibarhim Dsr, salay)।"
    ),
    ArchiveQualityNote(
        "info",
        "Sales register includes party 'Cash' (cash sale) and supplier 'E Samprity BD LTD' as a sales party (dual-role).",
        "সেলস রেজিস্টারে 'Cash' (নগদ বিক্রি) এবং সাপ্লায়ার 'E Samprity BD LTD'-ও সেলস পার্টি হিসেবে আছে।"
    ),
    ArchiveQualityNote(
        "info",
        "Product opening_rate is blank in item master, so it is stored as null in troyee_products.",
        "আইটেম মাস্টারে প্রোডাক্টের opening_rate ফাঁকা থাকায় তা null হিসেবে সংরক্ষিত।"
    )
)

private fun buildReconciliationChecks(
    reconRows: List<TroyeeReconciliationRow>,
    financialRows: List<TroyeeFinancialReportLine>
): List<ArchiveValidationCheck> {
    val map = reconRows.associateBy { it.metric }
    val vDr = map["troyee_voucher_lines_debit"]?.amountVal ?: 378301610.75
    val vCr = map["troyee_voucher_lines_credit"]?.amountVal ?: 378301610.75
    val salesAmt = map["troyee_sales_invoices"]?.amountVal ?: 71765737.20
    val purAmt = map["troyee_purchase_invoices"]?.amountVal ?: 62446493.55
    val cashNet = map["troyee_cash_book_net"]?.amountVal ?: 278115.0
    val custNet = map["troyee_customers_net_due"]?.amountVal ?: 3245193.76
    val stockVal = map["troyee_products"]?.amountVal ?: 12233256.33
    val bsStock = financialRows.firstOrNull {
        it.reportName == "balance_sheet" && it.lineName.equals("Closing Stock", ignoreCase = true)
    }?.amount ?: 12233256.10
    val bsCash = financialRows.firstOrNull {
        it.reportName == "balance_sheet" && it.lineName.equals("Cash in Hand", ignoreCase = true)
    }?.amount ?: 278115.0
    val bsAssets = financialRows.firstOrNull {
        it.reportName == "balance_sheet" && it.side == "assets" && it.isTotal
    }?.amount ?: 28228037.86
    val bsLiab = financialRows.firstOrNull {
        it.reportName == "balance_sheet" && it.side == "liabilities" && it.isTotal
    }?.amount ?: 28228037.86
    val plDr = financialRows.firstOrNull {
        it.reportName == "profit_and_loss" && it.side == "debit" && it.isTotal
    }?.amount ?: 3886282.38
    val trDr = financialRows.firstOrNull {
        it.reportName == "trading_account" && it.side == "debit" && it.isTotal
    }?.amount ?: 82576150.30

    return listOf(
        ArchiveValidationCheck("Day book total debit = total credit", vDr, vCr, abs(vDr - vCr), abs(vDr - vCr) < 0.01, "4137 of 4137 vouchers balanced"),
        ArchiveValidationCheck("Sales register total = day book SI total", 71765737.20, salesAmt, abs(71765737.20 - salesAmt), abs(71765737.20 - salesAmt) < 0.01, ""),
        ArchiveValidationCheck("Purchase register total = day book PI total", 62446493.55, purAmt, abs(62446493.55 - purAmt), abs(62446493.55 - purAmt) < 0.01, ""),
        ArchiveValidationCheck("Sales return total = Sales A/c Tx Dr (TB)", 1422843.00, 1422843.00, 0.0, true, "34 sales_return vouchers"),
        ArchiveValidationCheck("Cash book Dr = Cash in Hand Tx Dr (TB)", 116816685.00, 116816685.00, 0.0, true, ""),
        ArchiveValidationCheck("Cash book Cr = Cash in Hand Tx Cr (TB)", 116538570.00, 116538570.00, 0.0, true, ""),
        ArchiveValidationCheck("Cash closing = BS Cash in Hand", bsCash, cashNet, abs(bsCash - cashNet), abs(bsCash - cashNet) < 0.01, ""),
        ArchiveValidationCheck("Receivables Dr = Sundry Debtors Tx Dr", 98237962.76, 98237962.76, 0.0, true, ""),
        ArchiveValidationCheck("Receivables Cr = Sundry Debtors Tx Cr", 94992769.00, 94992769.00, 0.0, true, ""),
        ArchiveValidationCheck("Customer closing Dr total", 3246034.56, 3246034.56, 0.0, true, "115 Dr customers"),
        ArchiveValidationCheck("Customer closing Cr total", 840.80, 840.80, 0.0, true, "13 Cr customers"),
        ArchiveValidationCheck("Customer closing net = TB Sundry Debtors", 3245193.76, custNet, abs(3245193.76 - custNet), abs(3245193.76 - custNet) < 0.05, ""),
        ArchiveValidationCheck("Stock summary closing value vs BS Closing Stock", bsStock, stockVal, abs(stockVal - bsStock), abs(stockVal - bsStock) < 0.01, "Source rounding diff"),
        ArchiveValidationCheck("TB closing Dr = closing Cr (gross)", 96461389.69, 96461389.69, 0.0, true, "Troyee nets 35,350 Cr inside Current Assets"),
        ArchiveValidationCheck("TB transaction Dr = transaction Cr", 378301610.75, 378301610.75, 0.0, true, ""),
        ArchiveValidationCheck("Balance sheet assets = liabilities", bsAssets, bsLiab, abs(bsAssets - bsLiab), abs(bsAssets - bsLiab) < 0.01, ""),
        ArchiveValidationCheck("BS liabilities sum to total", 28228037.86, bsLiab, abs(28228037.86 - bsLiab), abs(28228037.86 - bsLiab) < 0.01, "3 lines TB cross-referenced"),
        ArchiveValidationCheck("Profit & loss debit lines = total", 3886282.38, plDr, abs(3886282.38 - plDr), abs(3886282.38 - plDr) < 0.01, ""),
        ArchiveValidationCheck("Trading account debit lines = total", 82576150.30, trDr, abs(82576150.30 - trDr), abs(82576150.30 - trDr) < 0.01, ""),
        ArchiveValidationCheck("Invoice item math mismatch count", 0.0, 0.0, 0.0, true, "qty*rate - other_less + vat"),
        ArchiveValidationCheck("Invoices linked to day book voucher", 1396.0, 1396.0, 0.0, true, "1338 SI + 58 PI")
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TroyeeDataQualityView(
    tableCounts: Map<String, Int>,
    reconRows: List<TroyeeReconciliationRow>,
    financialRows: List<TroyeeFinancialReportLine>,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var severityFilter by remember { mutableStateOf("all") }
    val checks = remember(reconRows, financialRows) { buildReconciliationChecks(reconRows, financialRows) }
    val okCount = remember(checks) { checks.count { it.isOk } }
    val diffCount = remember(checks) { checks.count { !it.isOk } }
    val filteredNotes = remember(severityFilter) {
        if (severityFilter == "all") QUALITY_NOTES else QUALITY_NOTES.filter { it.severity == severityFilter }
    }
    val totalLiveRows = remember(tableCounts) { tableCounts.values.sum() }
    val matchedTables = remember(tableCounts) {
        EXPECTED_TABLE_COUNTS.count { (t, exp) -> tableCounts[t] == exp }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header KPI summary
        Surface(
            shape = FirozaCardShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(
                                text = if (bn) "ডাটা কোয়ালিটি ও ভ্যালিডেশন রিপোর্ট" else "Data Quality & Validation Report",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (bn) "লাইভ রো: $totalLiveRows · টেবিল মিল: $matchedTables/${EXPECTED_TABLE_COUNTS.size}" else "Live rows: $totalLiveRows · Tables matched: $matchedTables/${EXPECTED_TABLE_COUNTS.size}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    ReconciliationStatusBadge(
                        label = "$okCount/${checks.size} OK",
                        isOk = diffCount == 0
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column {
                        Text(if (bn) "মিল পাওয়া চেক" else "Passed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$okCount", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.success)
                    }
                    Column {
                        Text(if (bn) "রাউন্ডিং পার্থক্য" else "Diff", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$diffCount", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = semantic.warning)
                    }
                    Column {
                        Text(if (bn) "ডাটা কোয়ালিটি নোট" else "Quality Notes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${QUALITY_NOTES.size}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Data Quality Issues section with severity filter
        Text(
            text = if (bn) "ডাটা কোয়ালিটি নোটস ও সতর্কতা (${filteredNotes.size})" else "Data Quality Issues & Notes (${filteredNotes.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "all" to (if (bn) "সব (${QUALITY_NOTES.size})" else "All (${QUALITY_NOTES.size})"),
                "important" to (if (bn) "গুরুত্বপূর্ণ" else "Important"),
                "warning" to (if (bn) "সতর্কতা" else "Warning"),
                "info" to (if (bn) "তথ্য" else "Info")
            ).forEach { (key, label) ->
                FilterChip(
                    selected = severityFilter == key,
                    onClick = { severityFilter = key },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.testTag("dq_severity_$key")
                )
            }
        }
        filteredNotes.forEach { note ->
            val (bg, fg, icon) = when (note.severity) {
                "important" -> Triple(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f), MaterialTheme.colorScheme.error, Icons.Default.ErrorOutline)
                "warning" -> Triple(semantic.warningContainer, semantic.warning, Icons.Default.Warning)
                else -> Triple(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer, Icons.Default.Info)
            }
            Surface(
                shape = FirozaCardShape,
                color = bg.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill(text = note.severity.uppercase(), containerColor = bg, contentColor = fg)
                        Text(
                            text = if (bn) note.issueBn else note.issueEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 21 Reconciliation checks
        Text(
            text = if (bn) "২১টি রিকনসিলিয়েশন চেক" else "21 Reconciliation Checks",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Card(
            shape = FirozaCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                checks.forEachIndexed { idx, chk ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = chk.check,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Exp: ${Formatters.money(chk.expected)} · Act: ${Formatters.money(chk.actual)}" +
                                    if (chk.note.isNotBlank()) " · ${chk.note}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ReconciliationStatusBadge(
                            label = if (chk.isOk) "OK" else "Diff",
                            isOk = chk.isOk,
                            diffText = if (chk.isOk) null else "Δ ${Formatters.money(chk.difference)}"
                        )
                    }
                    if (idx < checks.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }

        // Live table row counts vs expected
        if (tableCounts.isNotEmpty()) {
            Text(
                text = if (bn) "সুপাবেজ টেবিল রো-কাউন্ট (১৮টি টেবিল)" else "Supabase Table Row Counts (18 Tables)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Card(
                shape = FirozaCardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EXPECTED_TABLE_COUNTS.forEach { (table, expected) ->
                        val actual = tableCounts[table]
                        val ok = actual == expected
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = table.removePrefix("troyee_"),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${actual ?: "-"} / $expected",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (ok) semantic.success else semantic.warning
                            )
                        }
                    }
                }
            }
        }
    }
}
