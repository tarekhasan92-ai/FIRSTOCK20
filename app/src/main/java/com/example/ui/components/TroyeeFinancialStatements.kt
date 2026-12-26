package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.FinancialStatementType
import com.example.domain.TroyeeFinancialReportLine
import com.example.ui.theme.LocalSemanticColors
import com.example.util.Formatters
import kotlin.math.abs

@Composable
fun FinancialStatementSelectorRow(
    selected: FinancialStatementType,
    onSelect: (FinancialStatementType) -> Unit,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FinancialStatementType.entries.forEach { st ->
            FilterChip(
                selected = selected == st,
                onClick = { onSelect(st) },
                label = { Text(if (bn) st.bnLabel else st.enLabel, maxLines = 1) },
                modifier = Modifier.testTag("fin_stmt_chip_${st.name.lowercase()}")
            )
        }
    }
}

@Composable
fun FormattedFinancialStatementCard(
    statementType: FinancialStatementType,
    allLines: List<TroyeeFinancialReportLine>,
    bn: Boolean,
    modifier: Modifier = Modifier
) {
    val lines = remember(allLines, statementType) {
        allLines.filter { it.reportName == statementType.dbName }.sortedBy { it.sortOrder }
    }

    if (lines.isEmpty()) {
        EmptyStateBanner(
            message = if (bn) "এই রিপোর্টের কোনো লাইন পাওয়া যায়নি।" else "No lines found for this statement."
        )
        return
    }

    val periodText = remember(lines, bn) {
        val sample = lines.firstOrNull { !it.periodTo.isNullOrBlank() }
        val from = sample?.periodFrom
        val to = sample?.periodTo
        when {
            !from.isNullOrBlank() && !to.isNullOrBlank() -> "$from – $to"
            !to.isNullOrBlank() -> if (bn) "তারিখ পর্যন্ত: $to" else "As of $to"
            else -> if (bn) "ট্রয়ী ২.৪ পিরিয়ড" else "Troyee 2.4 Period"
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (statementType) {
            FinancialStatementType.BALANCE_SHEET -> BalanceSheetStatement(lines, periodText, bn)
            FinancialStatementType.PROFIT_AND_LOSS -> ProfitAndLossStatement(lines, periodText, bn)
            FinancialStatementType.TRADING_ACCOUNT -> TradingAccountStatement(lines, periodText, bn)
            FinancialStatementType.CASH_FLOW -> CashFlowStatement(lines, periodText, bn)
        }
    }
}

@Composable
private fun StatementHeaderCard(
    title: String,
    subtitle: String,
    periodText: String,
    reconcileLabel: String,
    isBalanced: Boolean,
    diffAmount: Double? = null
) {
    val semantic = LocalSemanticColors.current
    Surface(
        shape = FirozaCardShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                ReconciliationStatusBadge(
                    label = reconcileLabel,
                    isOk = isBalanced,
                    diffText = diffAmount?.takeIf { abs(it) >= 0.005 }?.let { "Δ ${Formatters.money(abs(it))}" }
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = periodText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isBalanced && diffAmount != null) {
                Text(
                    text = "Diff: ${Formatters.money(diffAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.warning,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun BalanceSheetStatement(
    lines: List<TroyeeFinancialReportLine>,
    periodText: String,
    bn: Boolean
) {
    val liabilities = remember(lines) { lines.filter { it.side == "liabilities" && !it.isTotal } }
    val assets = remember(lines) { lines.filter { it.side == "assets" && !it.isTotal } }
    val totalLiab = lines.firstOrNull { it.side == "liabilities" && it.isTotal }?.amount
        ?: liabilities.sumOf { it.amount ?: 0.0 }
    val totalAssets = lines.firstOrNull { it.side == "assets" && it.isTotal }?.amount
        ?: assets.sumOf { it.amount ?: 0.0 }
    val diff = totalLiab - totalAssets
    val balanced = abs(diff) < 0.05

    StatementHeaderCard(
        title = if (bn) "ব্যালেন্স শিট (Balance Sheet)" else "Balance Sheet",
        subtitle = if (bn) "দায় ও মূলধন বনাম সম্পদ" else "Liabilities & Equity vs Assets",
        periodText = periodText,
        reconcileLabel = if (balanced) (if (bn) "মিলেছে" else "Balanced") else (if (bn) "পার্থক্য" else "Diff"),
        isBalanced = balanced,
        diffAmount = diff
    )

    TwoSidedStatementGrid(
        leftContent = {
            StatementSideCard(
                title = if (bn) "দায় ও মূলধন (Liabilities)" else "Liabilities & Capital",
                lines = liabilities,
                totalLabel = if (bn) "মোট দায় ও মূলধন" else "Total Liabilities",
                totalAmount = totalLiab,
                accentColor = MaterialTheme.colorScheme.primary,
                bn = bn
            )
        },
        rightContent = {
            StatementSideCard(
                title = if (bn) "সম্পদসমূহ (Assets)" else "Assets",
                lines = assets,
                totalLabel = if (bn) "মোট সম্পদ" else "Total Assets",
                totalAmount = totalAssets,
                accentColor = LocalSemanticColors.current.success,
                bn = bn
            )
        }
    )

    val hasCrossRef = remember(lines) { lines.any { it.amountSource == "trial_balance_cross_reference" } }
    if (hasCrossRef) {
        Surface(
            shape = FirozaCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = LocalSemanticColors.current.warning
                )
                Text(
                    text = if (bn) {
                        "\"TB ক্রস-রেফ\" ব্যাজযুক্ত ৩টি লাইন (Capital Of Uazzal, Brac Bank, City Bank) ট্রায়াল ব্যালেন্স থেকে মিলিয়ে নেওয়া হয়েছে।"
                    } else {
                        "Lines tagged \"TB Ref\" (Capital Of Uazzal, Brac Bank, City Bank) were cross-referenced from the Trial Balance."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ProfitAndLossStatement(
    lines: List<TroyeeFinancialReportLine>,
    periodText: String,
    bn: Boolean
) {
    val semantic = LocalSemanticColors.current
    val debits = remember(lines) { lines.filter { it.side == "debit" && !it.isTotal } }
    val credits = remember(lines) { lines.filter { it.side == "credit" && !it.isTotal } }
    val totalDr = lines.firstOrNull { it.side == "debit" && it.isTotal }?.amount
        ?: debits.sumOf { it.amount ?: 0.0 }
    val totalCr = lines.firstOrNull { it.side == "credit" && it.isTotal }?.amount
        ?: credits.sumOf { it.amount ?: 0.0 }
    val diff = totalDr - totalCr
    val balanced = abs(diff) < 0.05
    val netProfit = lines.firstOrNull { it.lineName.contains("Net Profit", ignoreCase = true) }?.amount ?: 0.0
    val totalExpenses = remember(debits) {
        debits.filter { it.section?.contains("Expense", ignoreCase = true) == true }.sumOf { it.amount ?: 0.0 }
    }

    StatementHeaderCard(
        title = if (bn) "লাভ-ক্ষতি হিসাব (Profit & Loss)" else "Profit & Loss Statement",
        subtitle = if (bn) "পরোক্ষ ব্যয় ও নিট লাভ বনাম আয়" else "Indirect Expenses & Net Profit vs Income",
        periodText = periodText,
        reconcileLabel = if (balanced) (if (bn) "মিলেছে" else "Balanced") else (if (bn) "পার্থক্য" else "Diff"),
        isBalanced = balanced,
        diffAmount = diff
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniHighlightMetric(
            label = if (bn) "মোট পরোক্ষ ব্যয়" else "Indirect Expenses",
            value = Formatters.money(totalExpenses),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
        MiniHighlightMetric(
            label = if (bn) "নিট লাভ (Net Profit)" else "Net Profit",
            value = Formatters.money(netProfit),
            color = semantic.success,
            modifier = Modifier.weight(1f)
        )
    }

    TwoSidedStatementGrid(
        leftContent = {
            StatementSideCard(
                title = if (bn) "ডেবিট (ব্যয় ও নিট লাভ)" else "Debit (Expenses & Net Profit)",
                lines = debits,
                totalLabel = if (bn) "মোট ডেবিট" else "Total Debit",
                totalAmount = totalDr,
                accentColor = MaterialTheme.colorScheme.error,
                bn = bn
            )
        },
        rightContent = {
            StatementSideCard(
                title = if (bn) "ক্রেডিট (আয়সমূহ)" else "Credit (Income)",
                lines = credits,
                totalLabel = if (bn) "মোট ক্রেডিট" else "Total Credit",
                totalAmount = totalCr,
                accentColor = semantic.success,
                bn = bn
            )
        }
    )
}

@Composable
private fun TradingAccountStatement(
    lines: List<TroyeeFinancialReportLine>,
    periodText: String,
    bn: Boolean
) {
    val semantic = LocalSemanticColors.current
    val debits = remember(lines) { lines.filter { it.side == "debit" && !it.isTotal } }
    val credits = remember(lines) { lines.filter { it.side == "credit" && !it.isTotal } }
    val totalDr = lines.firstOrNull { it.side == "debit" && it.isTotal }?.amount
        ?: debits.sumOf { it.amount ?: 0.0 }
    val totalCr = lines.firstOrNull { it.side == "credit" && it.isTotal }?.amount
        ?: credits.sumOf { it.amount ?: 0.0 }
    val diff = totalDr - totalCr
    val balanced = abs(diff) < 0.05
    val grossProfit = lines.firstOrNull { it.lineName.contains("Gross Profit", ignoreCase = true) }?.amount ?: 0.0
    val closingStock = lines.firstOrNull { it.lineName.contains("Closing Stock", ignoreCase = true) }?.amount ?: 0.0

    StatementHeaderCard(
        title = if (bn) "ট্রেডিং একাউন্ট (Trading A/c)" else "Trading Account",
        subtitle = if (bn) "ওপেনিং স্টক ও ক্রয় বনাম বিক্রয় ও ক্লোজিং স্টক" else "Opening Stock & Purchases vs Sales & Closing Stock",
        periodText = periodText,
        reconcileLabel = if (balanced) (if (bn) "মিলেছে" else "Balanced") else (if (bn) "পার্থক্য" else "Diff"),
        isBalanced = balanced,
        diffAmount = diff
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniHighlightMetric(
            label = if (bn) "মোট মুনাফা (Gross Profit)" else "Gross Profit c/d",
            value = Formatters.money(grossProfit),
            color = semantic.success,
            modifier = Modifier.weight(1f)
        )
        MiniHighlightMetric(
            label = if (bn) "ক্লোজিং স্টক (BS)" else "Closing Stock (BS)",
            value = Formatters.money(closingStock),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
    }

    TwoSidedStatementGrid(
        leftContent = {
            StatementSideCard(
                title = if (bn) "ডেবিট (ক্রয় ও ব্যয়)" else "Debit (Cost & Gross Profit)",
                lines = debits,
                totalLabel = if (bn) "মোট ডেবিট" else "Total Debit",
                totalAmount = totalDr,
                accentColor = MaterialTheme.colorScheme.primary,
                bn = bn
            )
        },
        rightContent = {
            StatementSideCard(
                title = if (bn) "ক্রেডিট (বিক্রয় ও স্টক)" else "Credit (Sales & Closing Stock)",
                lines = credits,
                totalLabel = if (bn) "মোট ক্রেডিট" else "Total Credit",
                totalAmount = totalCr,
                accentColor = semantic.success,
                bn = bn
            )
        }
    )
}

@Composable
private fun CashFlowStatement(
    lines: List<TroyeeFinancialReportLine>,
    periodText: String,
    bn: Boolean
) {
    val semantic = LocalSemanticColors.current
    val receipts = remember(lines) { lines.filter { it.side == "receipt" && !it.isTotal } }
    val payments = remember(lines) { lines.filter { it.side == "payment" && !it.isTotal } }
    val summary = remember(lines) { lines.filter { it.side == "total" || it.isTotal } }
    val receiptSum = remember(receipts) { receipts.sumOf { it.amount ?: 0.0 } }
    val paymentSum = remember(payments) { payments.sumOf { it.amount ?: 0.0 } }
    val closingCash = summary.firstOrNull {
        it.lineName.contains("Closing Balance", ignoreCase = true)
    }?.amount ?: (receiptSum + paymentSum)

    StatementHeaderCard(
        title = if (bn) "নগদ প্রবাহ (Cash Flow)" else "Cash Flow Statement",
        subtitle = if (bn) "নগদ প্রাপ্তি, পরিশোধ ও সমাপনী ব্যালেন্স" else "Receipts, Payments & Closing Cash",
        periodText = periodText,
        reconcileLabel = if (bn) "সমাপনী ক্যাশ" else "Closing Cash",
        isBalanced = true
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniHighlightMetric(
            label = if (bn) "মোট প্রাপ্তি (Receipts)" else "Total Receipts",
            value = Formatters.money(receiptSum),
            color = semantic.success,
            modifier = Modifier.weight(1f)
        )
        MiniHighlightMetric(
            label = if (bn) "মোট পরিশোধ (Payments)" else "Total Payments",
            value = Formatters.money(abs(paymentSum)),
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
    }

    TwoSidedStatementGrid(
        leftContent = {
            StatementSideCard(
                title = if (bn) "নগদ প্রাপ্তি (Receipts)" else "Cash Receipts (Inflow)",
                lines = receipts,
                totalLabel = if (bn) "মোট প্রাপ্তি" else "Total Receipts",
                totalAmount = receiptSum,
                accentColor = semantic.success,
                bn = bn
            )
        },
        rightContent = {
            StatementSideCard(
                title = if (bn) "নগদ পরিশোধ (Payments)" else "Cash Payments (Outflow)",
                lines = payments,
                totalLabel = if (bn) "মোট পরিশোধ" else "Total Payments",
                totalAmount = paymentSum,
                accentColor = MaterialTheme.colorScheme.error,
                bn = bn
            )
        }
    )

    Card(
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (bn) "ক্যাশ ফ্লো সারসংক্ষেপ (Summary)" else "Cash Flow Summary",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            summary.forEach { line ->
                val isClosing = line.lineName.contains("Closing Balance", ignoreCase = true)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isClosing) {
                                Modifier
                                    .background(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                        FirozaFieldShape
                                    )
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            } else Modifier.padding(vertical = 2.dp)
                        ),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = line.lineName,
                        style = if (isClosing) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isClosing) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = Formatters.money(line.amount ?: closingCash),
                        style = if (isClosing) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isClosing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun TwoSidedStatementGrid(
    leftContent: @Composable () -> Unit,
    rightContent: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= 680.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) { leftContent() }
                Column(modifier = Modifier.weight(1f)) { rightContent() }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                leftContent()
                rightContent()
            }
        }
    }
}

@Composable
private fun StatementSideCard(
    title: String,
    lines: List<TroyeeFinancialReportLine>,
    totalLabel: String,
    totalAmount: Double,
    accentColor: Color,
    bn: Boolean
) {
    val semantic = LocalSemanticColors.current
    val grouped = remember(lines) {
        lines.groupBy { it.section?.ifBlank { "General" } ?: "General" }
    }

    Card(
        shape = FirozaCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = "${lines.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            grouped.forEach { (sectionName, sectionLines) ->
                val sectionTotal = sectionLines.sumOf { it.amount ?: 0.0 }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = sectionName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    if (sectionLines.size > 1) {
                        Text(
                            text = Formatters.money(sectionTotal),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                sectionLines.forEach { line ->
                    val amt = line.amount ?: 0.0
                    val isCrossRef = line.amountSource == "trial_balance_cross_reference"
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = line.lineName,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isCrossRef) {
                                StatusPill(
                                    text = if (bn) "TB ক্রস-রেফ" else "TB Ref",
                                    containerColor = semantic.warningContainer,
                                    contentColor = semantic.warning
                                )
                            }
                        }
                        Text(
                            text = Formatters.money(amt),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (amt < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
            }

            HorizontalDivider(thickness = 1.5.dp, color = accentColor.copy(alpha = 0.45f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentColor.copy(alpha = 0.09f), FirozaFieldShape)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = totalLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = Formatters.money(totalAmount),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun MiniHighlightMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = FirozaCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ReconciliationStatusBadge(
    label: String,
    isOk: Boolean,
    diffText: String? = null
) {
    val semantic = LocalSemanticColors.current
    val bg = if (isOk) semantic.successContainer else semantic.warningContainer
    val fg = if (isOk) semantic.success else semantic.warning
    Surface(
        shape = FirozaButtonShape,
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isOk) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = listOfNotNull(label, diffText).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1
            )
        }
    }
}
