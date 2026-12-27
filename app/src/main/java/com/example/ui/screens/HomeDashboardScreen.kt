package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.formatDate
import com.example.core.formatNumber
import com.example.core.formatTaka
import com.example.domain.AccountingTransaction
import com.example.domain.FinancialSummary
import com.example.domain.PeriodFinancialBreakdown
import com.example.domain.TimePeriodFilter
import com.example.domain.TransactionType
import com.example.ui.components.DailySalesBarChartCard
import com.example.ui.components.MonthlyRevenueExpenseChartCard
import com.example.ui.components.PeriodFilterSelector
import com.example.ui.components.PeriodProfitLossSummaryCard
import com.example.ui.components.ProfitTrendLineChartCard
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertLight
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedLight
import com.example.ui.theme.NavyLight
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenLight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun HomeDashboardScreen(
    summary: FinancialSummary,
    selectedPeriod: TimePeriodFilter,
    periodBreakdown: PeriodFinancialBreakdown,
    recentTransactions: List<AccountingTransaction>,
    language: AppLanguage,
    onSelectPeriod: (TimePeriodFilter) -> Unit,
    onOpenAiVoice: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenReports: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Cash & Voice Assistant CTA Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(DeepNavy, NavyLight))
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bi("বর্তমান নগদ ব্যালেন্স", "Current Cash Balance", language),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CrispWhite.copy(alpha = 0.8f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = formatTaka(summary.currentCashBalance, language),
                                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                    color = CrispWhite,
                                    modifier = Modifier.testTag("dashboard_cash_balance")
                                )
                            }
                            Surface(
                                color = if (summary.todayNetCashMovement >= 0) ProfitGreen.copy(alpha = 0.22f) else LossRed.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "${bi("আজ নিট:", "Today:", language)} ${formatTaka(summary.todayNetCashMovement, language, includeSign = true)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (summary.todayNetCashMovement >= 0) Color(0xFF6EE7B7) else Color(0xFFFCA5A5),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = onOpenAiVoice,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ProfitGreen,
                                contentColor = CrispWhite
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_voice_cta")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = "Voice Mic",
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = bi("বাংলায় কথা বলে হিসাব লিখুন", "Tap & Speak Bangla to Record", language),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Low stock alert banner if any
        if (summary.lowStockProducts.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AmberAlertLight),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenInventory() }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = AmberAlert)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                bi(
                                    "${formatNumber(summary.lowStockProducts.size.toDouble(), language)}টি পণ্যের স্টক কম!",
                                    "${summary.lowStockProducts.size} product(s) running low on stock!",
                                    language
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF92400E)
                            )
                            Text(
                                summary.lowStockProducts.take(3).joinToString(", ") {
                                    "${it.displayName(language)} (${formatNumber(it.stockQuantity, language)} ${it.unit})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Today & Monthly KPIs (all 9 required indicators)
        item {
            Text(
                bi("ব্যবসার সারসংক্ষেপ", "Business Overview", language),
                style = MaterialTheme.typography.titleLarge,
                color = DeepNavy
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = bi("আজকের বিক্রি", "Today's Sales", language),
                        value = formatTaka(summary.todaySales, language),
                        icon = Icons.Rounded.ArrowUpward,
                        accent = ProfitGreen,
                        badgeBg = ProfitGreenLight,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = bi("আজকের খরচ", "Today's Expenses", language),
                        value = formatTaka(summary.todayExpenses, language),
                        icon = Icons.Rounded.ArrowDownward,
                        accent = LossRed,
                        badgeBg = LossRedLight,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = bi("মাসিক বিক্রি", "Monthly Sales", language),
                        value = formatTaka(summary.monthlySales, language),
                        icon = Icons.Rounded.ShoppingBag,
                        accent = DeepNavy,
                        badgeBg = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = bi("মাসিক খরচ", "Monthly Expenses", language),
                        value = formatTaka(summary.monthlyExpenses, language),
                        icon = Icons.Rounded.Store,
                        accent = LossRed,
                        badgeBg = LossRedLight,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val isProfit = summary.monthlyNetProfit >= 0
                    KpiCard(
                        title = bi("আনুমানিক নিট লাভ", "Estimated Net Profit", language),
                        value = formatTaka(summary.monthlyNetProfit, language),
                        icon = Icons.Rounded.TrendingUp,
                        accent = if (isProfit) ProfitGreen else LossRed,
                        badgeBg = if (isProfit) ProfitGreenLight else LossRedLight,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = bi("আজ নিট নগদ প্রবাহ", "Today's Net Cash", language),
                        value = formatTaka(summary.todayNetCashMovement, language, includeSign = true),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accent = if (summary.todayNetCashMovement >= 0) ProfitGreen else LossRed,
                        badgeBg = if (summary.todayNetCashMovement >= 0) ProfitGreenLight else LossRedLight,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        title = bi("ক্রেতাদের বাকি পাওনা", "Customer Receivables", language),
                        value = formatTaka(summary.outstandingCustomerDues, language),
                        icon = Icons.Rounded.People,
                        accent = ProfitGreen,
                        badgeBg = ProfitGreenLight,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = bi("সাপ্লায়ার দেনা", "Supplier Payables", language),
                        value = formatTaka(summary.outstandingSupplierDues, language),
                        icon = Icons.Rounded.Inventory2,
                        accent = AmberAlert,
                        badgeBg = AmberAlertLight,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Period Filter Selector (Hourly, Daily, Weekly, Monthly, Last 1-11 Months, Yearly)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    bi("সময়ভিত্তিক লাভ, ক্ষতি ও খরচ", "Profit, Losses & Expenses by Period", language),
                    style = MaterialTheme.typography.titleMedium,
                    color = DeepNavy
                )
                PeriodFilterSelector(
                    selectedPeriod = selectedPeriod,
                    onSelectPeriod = onSelectPeriod,
                    language = language
                )
            }
        }

        item {
            PeriodProfitLossSummaryCard(
                breakdown = periodBreakdown,
                language = language
            )
        }

        // Charts driven by selected period + daily 7-day snapshot
        item {
            MonthlyRevenueExpenseChartCard(
                title = "${selectedPeriod.label(language)} — ${bi("আয় বনাম খরচ", "Revenue vs Expenses", language)}",
                points = periodBreakdown.series,
                language = language
            )
        }

        item {
            ProfitTrendLineChartCard(
                title = "${selectedPeriod.label(language)} — ${bi("লাভ-ক্ষতির ধারা", "Profit & Loss Trend", language)}",
                points = periodBreakdown.series,
                language = language,
                useTertiaryValue = true
            )
        }

        item {
            DailySalesBarChartCard(
                title = bi("দৈনিক বিক্রি ও খরচ (৭ দিন)", "Daily Sales & Expenses (7 Days)", language),
                points = summary.dailySalesSeries,
                language = language
            )
        }

        // Quick Action Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenReports,
                    color = CrispWhite,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = 1.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Assessment, contentDescription = null, tint = DeepNavy)
                        Text(bi("AI রিপোর্ট", "AI Report", language), style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                    }
                }
                Surface(
                    onClick = onOpenTransactions,
                    color = CrispWhite,
                    shape = RoundedCornerShape(14.dp),
                    shadowElevation = 1.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = ProfitGreen)
                        Text(bi("সব লেনদেন", "All Ledger", language), style = MaterialTheme.typography.titleSmall, color = DeepNavy)
                    }
                }
            }
        }

        // Recent Transactions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    bi("সাম্প্রতিক লেনদেন", "Recent Transactions", language),
                    style = MaterialTheme.typography.titleMedium,
                    color = DeepNavy
                )
                Text(
                    bi("সব দেখুন", "View all", language),
                    style = MaterialTheme.typography.labelLarge,
                    color = ProfitGreen,
                    modifier = Modifier.clickable { onOpenTransactions() }.padding(4.dp)
                )
            }
        }

        if (recentTransactions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CrispWhite),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            bi("এখনো কোনো লেনদেন নেই", "No transactions recorded yet", language),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            bi("উপরের মাইক্রোফোন বাটনে চাপ দিয়ে কথা বলে প্রথম হিসাব যোগ করুন।", "Tap the microphone above to speak your first transaction.", language),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
            }
        } else {
            itemsIndexed(
                recentTransactions.take(5),
                key = { idx, tx -> "${idx}_${tx.id.ifBlank { tx.clientTxId }}" }
            ) { _, tx ->
                TransactionRowCard(tx = tx, language = language, onClick = onOpenTransactions)
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    badgeBg: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = CrispWhite),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(badgeBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: AccountingTransaction,
    language: AppLanguage,
    onClick: () -> Unit = {}
) {
    val isInflow = tx.typeEnum in setOf(
        TransactionType.SALE, TransactionType.INCOME,
        TransactionType.CUSTOMER_PAYMENT, TransactionType.LOAN_TAKEN, TransactionType.OWNER_DEPOSIT
    )
    val accent = if (isInflow) ProfitGreen else LossRed
    Card(
        colors = CardDefaults.cardColors(containerColor = CrispWhite),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.productName ?: tx.category ?: tx.note ?: tx.typeEnum.label(language),
                    style = MaterialTheme.typography.titleSmall,
                    color = DeepNavy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(tx.typeEnum.label(language))
                        if (!tx.partyName.isNullOrBlank()) append(" • ${tx.partyName}")
                        append(" • ${formatDate(tx.txDateMillis, language)}")
                        if (tx.pendingSync) append(" • ⏳")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatTaka(if (isInflow) tx.amount else -tx.amount, language, includeSign = true),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
                if (tx.dueAmount > 0) {
                    Text(
                        text = "${bi("বাকি:", "Due:", language)} ${formatTaka(tx.dueAmount, language)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberAlert
                    )
                }
            }
        }
    }
}
