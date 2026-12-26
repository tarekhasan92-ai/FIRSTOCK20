package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.BankLoanCapitalItem
import com.example.domain.TroyeeAnalyticsBundle
import com.example.domain.TroyeeFinancialReportLine
import com.example.domain.TroyeeMonthlyTrendPoint
import com.example.domain.TroyeeTopRankItem
import com.example.domain.TroyeeTrialBalanceRow
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import kotlin.math.max

@Composable
fun TroyeeTreasuryCard(
    trialBalance: List<TroyeeTrialBalanceRow>,
    financialRows: List<TroyeeFinancialReportLine>,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val items = remember(trialBalance, financialRows) {
        val out = mutableListOf<BankLoanCapitalItem>()
        // Cash in Hand
        val cashAmt = financialRows.firstOrNull {
            it.reportName == "balance_sheet" && it.lineName.equals("Cash in Hand", ignoreCase = true)
        }?.amount ?: trialBalance.firstOrNull {
            it.ledgerName.equals("Cash in Hand", ignoreCase = true)
        }?.closingDebit
        if (cashAmt != null) {
            out.add(BankLoanCapitalItem("Cash in Hand", "Cash", cashAmt, isDebit = true, isCrossRef = false))
        }
        // Paid up Capital & Loan Accounts from BS + TB
        val bsCrossRefs = financialRows
            .filter { it.reportName == "balance_sheet" && it.amountSource == "trial_balance_cross_reference" }
            .map { it.lineName.lowercase() }
            .toSet()
        financialRows.filter {
            it.reportName == "balance_sheet" &&
                (it.section == "Paid up Capital" || it.section == "Loan Accounts")
        }.forEach { f ->
            out.add(
                BankLoanCapitalItem(
                    name = f.lineName,
                    group = f.section ?: "Treasury",
                    amount = f.amount ?: 0.0,
                    isDebit = false,
                    isCrossRef = f.lineName.lowercase() in bsCrossRefs
                )
            )
        }
        if (out.size <= 1) {
            trialBalance.filter {
                it.accountGroup == "Paid up Capital" || it.accountGroup == "Loan Accounts"
            }.forEach { tb ->
                val isDr = tb.closingDebit > tb.closingCredit
                out.add(
                    BankLoanCapitalItem(
                        name = tb.ledgerName,
                        group = tb.accountGroup,
                        amount = if (isDr) tb.closingDebit else tb.closingCredit,
                        isDebit = isDr,
                        isCrossRef = tb.ledgerName.lowercase() in setOf("capital of uazzal", "brac bank", "city bank")
                    )
                )
            }
        }
        out
    }

    val totalLoans = remember(items) { items.filter { it.group == "Loan Accounts" }.sumOf { it.amount } }
    val totalCapital = remember(items) { items.filter { it.group == "Paid up Capital" }.sumOf { it.amount } }
    val cashBal = remember(items) { items.firstOrNull { it.group == "Cash" }?.amount ?: 0.0 }

    if (items.isEmpty()) return

    Card(
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = if (bn) "ব্যাংক, লোন ও ক্যাপিটাল সারাংশ" else "Bank, Loan & Capital Summary",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (bn) "ব্যালেন্স শিট ও ট্রায়াল ব্যালেন্স ভিত্তিক" else "Derived from Balance Sheet & Trial Balance",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TreasuryPillMetric(if (bn) "ক্যাশ" else "Cash", Formatters.money(cashBal), semantic.success, Modifier.weight(1f))
                TreasuryPillMetric(if (bn) "ক্যাপিটাল" else "Capital", Formatters.money(totalCapital), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                TreasuryPillMetric(if (bn) "মোট লোন" else "Loans", Formatters.money(totalLoans), semantic.warning, Modifier.weight(1f))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            items.forEach { it ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(it.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            if (it.isCrossRef) {
                                StatusPill(
                                    text = if (bn) "TB রেফ" else "TB Ref",
                                    containerColor = semantic.warningContainer,
                                    contentColor = semantic.warning
                                )
                            }
                        }
                        Text(it.group, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = "${Formatters.money(it.amount)} ${if (it.isDebit) "Dr" else "Cr"}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (it.group == "Loan Accounts") semantic.warning else if (it.isDebit) semantic.success else MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun TreasuryPillMetric(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = FirozaFieldShape,
        color = color.copy(alpha = 0.08f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TroyeeAnalyticsView(
    analytics: TroyeeAnalyticsBundle,
    trialBalance: List<TroyeeTrialBalanceRow>,
    financialRows: List<TroyeeFinancialReportLine>,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var topMode by remember { mutableIntStateOf(0) } // 0 = Due, 1 = Sales, 2 = Products

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Bank, Loan & Capital Card
        TroyeeTreasuryCard(trialBalance = trialBalance, financialRows = financialRows, bn = bn)

        // Headline Totals
        ArchiveSummaryTotalsCard(
            title = if (bn) "মোট লেনদেন সারসংক্ষেপ (২০২৬)" else "Total Activity Summary (2026)",
            subtitle = if (bn) "ওভারডিউ রো: ${analytics.overdueRowCount} · রিসিপ্ট ডেট নেই: ${analytics.sentinelDateCount}" else "Overdue rows: ${analytics.overdueRowCount} · Missing receipt date: ${analytics.sentinelDateCount}",
            metrics = listOf(
                ArchiveSummaryMetric(if (bn) "মোট বিক্রয়" else "Total Sales", Formatters.money(analytics.totalSales), MaterialTheme.colorScheme.primary),
                ArchiveSummaryMetric(if (bn) "মোট ক্রয়" else "Purchases", Formatters.money(analytics.totalPurchases), semantic.warning),
                ArchiveSummaryMetric(if (bn) "মোট কালেকশন" else "Collections", Formatters.money(analytics.totalCollections), semantic.success)
            )
        )

        // Monthly Sales / Purchase / Collection Grouped Bar Chart
        MonthlyTrendChartCard(trends = analytics.monthlyTrends, bn = bn)

        // Receivable Ageing Bar Chart
        Card(
            shape = FirozaCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = semantic.warning)
                    Text(
                        text = if (bn) "পাওনা এজিং বিশ্লেষণ (Overdue Ageing)" else "Receivable Overdue Ageing",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                val maxBucketAmt = remember(analytics.ageingBuckets) {
                    max(1.0, analytics.ageingBuckets.maxOfOrNull { it.amount } ?: 1.0)
                }
                val totalBucketAmt = remember(analytics.ageingBuckets) {
                    analytics.ageingBuckets.sumOf { it.amount }.coerceAtLeast(1.0)
                }
                analytics.ageingBuckets.forEachIndexed { idx, bucket ->
                    val frac = (bucket.amount / maxBucketAmt).toFloat().coerceIn(0f, 1f)
                    val pct = (bucket.amount * 100.0 / totalBucketAmt)
                    val barColor = when (idx) {
                        0 -> semantic.success
                        1 -> MaterialTheme.colorScheme.primary
                        2 -> semantic.warning
                        else -> MaterialTheme.colorScheme.error
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "${bucket.label} (${bucket.count} ${if (bn) "টি" else "rows"})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${Formatters.money(bucket.amount)} (${Formatters.percent(pct)}%)",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = barColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { frac },
                            color = barColor,
                            trackColor = barColor.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                    }
                }
            }
        }

        // Top 10 Customers / Products Leaderboard
        Card(
            shape = FirozaCardShape,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Leaderboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (bn) "টপ ১০ গ্রাহক ও পণ্য" else "Top 10 Customers & Products",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = topMode == 0,
                        onClick = { topMode = 0 },
                        label = { Text(if (bn) "বাকি (Due)" else "Top Due") }
                    )
                    FilterChip(
                        selected = topMode == 1,
                        onClick = { topMode = 1 },
                        label = { Text(if (bn) "বিক্রয় (Sales)" else "Top Sales") }
                    )
                    FilterChip(
                        selected = topMode == 2,
                        onClick = { topMode = 2 },
                        label = { Text(if (bn) "পণ্য (Products)" else "Top Products") }
                    )
                }
                val list: List<TroyeeTopRankItem> = when (topMode) {
                    0 -> analytics.topCustomersByDue
                    1 -> analytics.topCustomersBySales
                    else -> analytics.topProductsByOutward
                }
                val barColor = when (topMode) {
                    0 -> MaterialTheme.colorScheme.error
                    1 -> MaterialTheme.colorScheme.primary
                    else -> semantic.success
                }
                val maxAmt = remember(list) { max(1.0, list.maxOfOrNull { it.amount } ?: 1.0) }
                if (list.isEmpty()) {
                    EmptyStateBanner(message = if (bn) "ডাটা নেই" else "No data")
                } else {
                    list.forEachIndexed { idx, item ->
                        val frac = (item.amount / maxAmt).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${item.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                Text(
                                    text = Formatters.money(item.amount) +
                                        (if (item.qty > 0 && topMode == 2) " (${item.qty} pcs)" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = barColor
                                )
                            }
                            LinearProgressIndicator(
                                progress = { frac },
                                color = barColor,
                                trackColor = barColor.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyTrendChartCard(
    trends: List<TroyeeMonthlyTrendPoint>,
    bn: Boolean
) {
    val semantic = LocalSemanticColors.current
    val salesColor = MaterialTheme.colorScheme.primary
    val purchaseColor = semantic.warning
    val collectionColor = semantic.success

    Card(
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.BarChart, contentDescription = null, tint = salesColor)
                Text(
                    text = if (bn) "মাসভিত্তিক Sales বনাম Purchase বনাম Collection" else "Monthly Sales vs Purchase vs Collection",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(if (bn) "বিক্রয়" else "Sales", salesColor)
                LegendDot(if (bn) "ক্রয়" else "Purchase", purchaseColor)
                LegendDot(if (bn) "কালেকশন" else "Collection", collectionColor)
            }

            if (trends.isEmpty()) {
                EmptyStateBanner(message = if (bn) "মাসিক ট্রেন্ড ডাটা নেই" else "No monthly data available")
                return@Column
            }

            val maxVal = remember(trends) {
                max(1.0, trends.maxOf { max(it.sales, max(it.purchases, it.collections)) })
            }
            val groupWidthDp = 64.dp
            val chartHeightDp = 160.dp

            Column(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    trends.forEach { pt ->
                        Column(
                            modifier = Modifier.width(groupWidthDp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(chartHeightDp)
                            ) {
                                val barW = (size.width - 12f) / 3f
                                val hSales = ((pt.sales / maxVal) * (size.height - 8f)).toFloat().coerceAtLeast(if (pt.sales > 0) 4f else 0f)
                                val hPur = ((pt.purchases / maxVal) * (size.height - 8f)).toFloat().coerceAtLeast(if (pt.purchases > 0) 4f else 0f)
                                val hCol = ((pt.collections / maxVal) * (size.height - 8f)).toFloat().coerceAtLeast(if (pt.collections > 0) 4f else 0f)
                                drawRoundRect(
                                    color = salesColor,
                                    topLeft = Offset(0f, size.height - hSales),
                                    size = Size(barW, hSales),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                drawRoundRect(
                                    color = purchaseColor,
                                    topLeft = Offset(barW + 6f, size.height - hPur),
                                    size = Size(barW, hPur),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                drawRoundRect(
                                    color = collectionColor,
                                    topLeft = Offset((barW + 6f) * 2f, size.height - hCol),
                                    size = Size(barW, hCol),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = pt.monthKey.takeLast(5),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            Text(
                text = if (bn) "সর্বোচ্চ মাসিক মান: ${Formatters.money(maxVal)}" else "Peak monthly amount: ${Formatters.money(maxVal)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
