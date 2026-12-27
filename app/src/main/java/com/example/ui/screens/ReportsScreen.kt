package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.formatNumber
import com.example.core.formatTaka
import com.example.domain.FinancialSummary
import com.example.domain.PeriodFinancialBreakdown
import com.example.domain.TimePeriodFilter
import com.example.ui.components.ExpenseBreakdownCard
import com.example.ui.components.MonthlyRevenueExpenseChartCard
import com.example.ui.components.PeriodFilterSelector
import com.example.ui.components.ProfitTrendLineChartCard
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertLight
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun ReportsScreen(
    summary: FinancialSummary,
    selectedPeriod: TimePeriodFilter,
    periodBreakdown: PeriodFinancialBreakdown,
    aiReportText: String?,
    aiReportLoading: Boolean,
    language: AppLanguage,
    onSelectPeriod: (TimePeriodFilter) -> Unit,
    onGenerateAiReport: (String?) -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    var advisorQuestion by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(SoftSlate),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Export Buttons Row (PDF + Excel CSV)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onExportPdf,
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("export_pdf_button")
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(bi("PDF ডাউনলোড", "Export PDF", language))
                }
                OutlinedButton(
                    onClick = onExportCsv,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("export_excel_button")
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp), tint = ProfitGreen)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(bi("Excel (CSV)", "Excel (CSV)", language), color = DeepNavy)
                }
            }
        }

        // Completeness warnings if any
        if (summary.completenessWarnings.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AmberAlertLight),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = AmberAlert, modifier = Modifier.size(18.dp))
                            Text(
                                bi("হিসাবের সম্পূর্ণতা নোট", "Data Completeness Notice", language),
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF92400E)
                            )
                        }
                        summary.completenessWarnings.forEach { w ->
                            Text("• $w", style = MaterialTheme.typography.bodySmall, color = Color(0xFF78350F))
                        }
                    }
                }
            }
        }

        // Time Period Selector (Hourly, Daily, Weekly, Monthly, Last 1..11 Months, Yearly)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    bi("সময়কাল নির্বাচন করুন", "Select Time Period", language),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy
                )
                PeriodFilterSelector(
                    selectedPeriod = selectedPeriod,
                    onSelectPeriod = onSelectPeriod,
                    language = language
                )
            }
        }

        // Dynamic Period Profit, Losses & Expenses Statement (P&L)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${periodBreakdown.period.label(language)} — ${bi("লাভ, ক্ষতি ও খরচ বিবরণী (P&L)", "Profit, Losses & Expenses (P&L)", language)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepNavy
                    )
                    ReportLine(bi("মোট বিক্রি ও আয় (Revenue)", "Revenue", language), formatTaka(periodBreakdown.revenue, language), DeepNavy)
                    ReportLine(bi("বিক্রিত পণ্যের ব্যয় (COGS)", "Cost of Goods Sold", language), formatTaka(-periodBreakdown.cogs, language), LossRed)
                    HorizontalDivider()
                    ReportLine(bi("মোট লাভ (Gross Profit)", "Gross Profit", language), formatTaka(periodBreakdown.grossProfit, language), if (periodBreakdown.grossProfit >= 0) ProfitGreen else LossRed, bold = true)
                    ReportLine(bi("পরিচালন খরচ (Expenses)", "Operating Expenses", language), formatTaka(-periodBreakdown.expenses, language), LossRed)
                    HorizontalDivider()
                    ReportLine(
                        bi("নিট লাভ (Profit)", "Net Profit", language),
                        "${formatTaka(periodBreakdown.profitAmount, language)} (${String.format("%.1f%%", periodBreakdown.profitMarginPercent)})",
                        ProfitGreen,
                        bold = true
                    )
                    ReportLine(
                        bi("ক্ষতি / লোকসান (Losses)", "Net Losses", language),
                        formatTaka(periodBreakdown.lossAmount, language),
                        LossRed,
                        bold = periodBreakdown.lossAmount > 0
                    )
                    ReportLine(bi("পণ্য ক্রয় (ইনভেন্টরি)", "Inventory Purchases", language), formatTaka(periodBreakdown.purchases, language), DeepNavy)
                    ReportLine(bi("নগদ আগমন / নির্গমন", "Cash In / Out", language), "${formatTaka(periodBreakdown.cashInflow, language)} / ${formatTaka(periodBreakdown.cashOutflow, language)}", DeepNavy)
                }
            }
        }

        // Cash Flow & Inventory Valuation
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        bi("নগদ প্রবাহ ও মজুদ হিসাব", "Cash Flow & Inventory Valuation", language),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DeepNavy
                    )
                    ReportLine(bi("প্রারম্ভিক নগদ", "Opening Cash", language), formatTaka(summary.openingCash, language))
                    ReportLine(bi("মোট নগদ আগমন", "Total Cash Inflows", language), formatTaka(summary.totalCashInflows, language), ProfitGreen)
                    ReportLine(bi("মোট নগদ নির্গমন", "Total Cash Outflows", language), formatTaka(summary.totalCashOutflows, language), LossRed)
                    ReportLine(bi("বর্তমান নগদ ব্যালেন্স", "Current Cash Balance", language), formatTaka(summary.currentCashBalance, language), DeepNavy, bold = true)
                    HorizontalDivider()
                    ReportLine(bi("প্রারম্ভিক মজুদ মূল্য", "Opening Inventory", language), formatTaka(summary.openingInventoryValue, language))
                    ReportLine(bi("মোট পণ্য ক্রয়", "Inventory Purchases", language), formatTaka(summary.totalInventoryPurchases, language))
                    ReportLine(bi("সমাপনী মজুদ মূল্য", "Closing Inventory", language), formatTaka(summary.closingInventoryValue, language), DeepNavy, bold = true)
                    ReportLine(bi("ক্রেতাদের কাছে পাওনা", "Customer Receivables", language), formatTaka(summary.outstandingCustomerDues, language), ProfitGreen)
                    ReportLine(bi("সাপ্লায়ার দেনা", "Supplier Payables", language), formatTaka(summary.outstandingSupplierDues, language), AmberAlert)
                }
            }
        }

        // Year-End AI Financial Report & Business Advisor (ThinkingLevel.HIGH)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = CrispWhite),
                shape = RoundedCornerShape(18.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ProfitGreen)
                        Text(
                            bi("AI বছর-শেষ আর্থিক বিশ্লেষণ ও পরামর্শ", "Year-End AI Financial Report & Advisor", language),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepNavy
                        )
                    }

                    OutlinedTextField(
                        value = advisorQuestion,
                        onValueChange = { advisorQuestion = it },
                        placeholder = {
                            Text(
                                bi("প্রশ্ন করুন (যেমন: লাভ কীভাবে বাড়াবো?)", "Ask advisor (e.g., How to improve profit margin?)", language)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onGenerateAiReport(advisorQuestion.trim().takeIf { it.isNotBlank() })
                        },
                        enabled = !aiReportLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = ProfitGreen),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("generate_year_end_report_button")
                    ) {
                        if (aiReportLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = CrispWhite, strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(bi("গভীর বিশ্লেষণ চলছে...", "Analyzing accounts...", language))
                        } else {
                            Text(
                                bi("এই বছর আমার ব্যবসার হিসাব বুঝিয়ে বলো", "Generate Year-End AI Analysis", language)
                            )
                        }
                    }

                    if (!aiReportText.isNullOrBlank()) {
                        Surface(
                            color = SoftSlate,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = aiReportText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DeepNavy,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Visual Charts driven by selected period
        item {
            MonthlyRevenueExpenseChartCard(
                title = "${selectedPeriod.label(language)} — ${bi("আয় ও খরচ তুলনা", "Revenue vs Expenses", language)}",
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
            ExpenseBreakdownCard(
                title = "${selectedPeriod.label(language)} — ${bi("খরচের খাতসমূহ", "Expense Categories", language)}",
                items = periodBreakdown.expenseCategories,
                language = language
            )
        }

        // Best Performing & Slow Products
        if (summary.topProducts.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CrispWhite),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            bi("সর্বাধিক লাভজনক পণ্য", "Best-Performing Products", language),
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepNavy
                        )
                        summary.topProducts.forEach { perf ->
                            ReportLine(
                                label = "${perf.product.displayName(language)} (${formatNumber(perf.unitsSold, language)} ${perf.product.unit})",
                                value = formatTaka(perf.estimatedProfit, language),
                                valueColor = ProfitGreen
                            )
                        }
                    }
                }
            }
        }

        // Double-Entry Trial Balance
        if (summary.trialBalanceLines.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CrispWhite),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            bi("ডাবল-এন্ট্রি ট্রায়াল ব্যালেন্স", "Double-Entry Trial Balance", language),
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepNavy
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(bi("হিসাব খাত", "Account", language), style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.weight(1.4f))
                            Text(bi("ডেবিট", "Debit", language), style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.weight(1f))
                            Text(bi("ক্রেডিট", "Credit", language), style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.weight(1f))
                        }
                        HorizontalDivider()
                        summary.trialBalanceLines.forEach { (account, pair) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(bi(account.labelBn, account.labelEn, language), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.4f))
                                Text(formatTaka(pair.first, language), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(formatTaka(pair.second, language), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportLine(
    label: String,
    value: String,
    valueColor: Color = TextSecondary,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium,
            color = if (bold) DeepNavy else TextSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor
        )
    }
}
