package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.example.core.AppLanguage
import com.example.core.bi
import com.example.core.formatTaka
import com.example.core.toBanglaDigits
import com.example.domain.ChartPoint
import com.example.domain.ExpenseBreakdown
import com.example.domain.PeriodFinancialBreakdown
import com.example.domain.TimePeriodFilter
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.LossRed
import com.example.ui.theme.LossRedLight
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenLight
import com.example.ui.theme.SoftSlate
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import kotlin.math.max

@Composable
fun PeriodFilterSelector(
    selectedPeriod: TimePeriodFilter,
    onSelectPeriod: (TimePeriodFilter) -> Unit,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(TimePeriodFilter.allPresets) { preset ->
            val selected = preset == selectedPeriod
            FilterChip(
                selected = selected,
                onClick = { onSelectPeriod(preset) },
                label = {
                    Text(
                        text = preset.shortLabel(language),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = DeepNavy,
                    selectedLabelColor = CrispWhite,
                    containerColor = CrispWhite,
                    labelColor = DeepNavy
                ),
                modifier = Modifier.testTag("period_chip_${preset.shortLabel(AppLanguage.EN)}")
            )
        }
    }
}

@Composable
fun PeriodProfitLossSummaryCard(
    breakdown: PeriodFinancialBreakdown,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CrispWhite),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${breakdown.period.label(language)} — ${bi("লাভ, ক্ষতি ও খরচ", "Profit, Losses & Expenses", language)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${if (language == AppLanguage.BN) breakdown.transactionCount.toString().toBanglaDigits() else breakdown.transactionCount} ${bi("টি এন্ট্রি", "tx", language)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniBox(
                    label = bi("মোট লাভ (Profit)", "Net Profit", language),
                    value = formatTaka(breakdown.profitAmount, language),
                    bgColor = ProfitGreenLight,
                    valueColor = ProfitGreen,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBox(
                    label = bi("ক্ষতি / লোকসান (Losses)", "Losses", language),
                    value = formatTaka(breakdown.lossAmount, language),
                    bgColor = LossRedLight,
                    valueColor = LossRed,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricMiniBox(
                    label = bi("পরিচালন খরচ (Expenses)", "Expenses", language),
                    value = formatTaka(breakdown.expenses, language),
                    bgColor = SoftSlate,
                    valueColor = LossRed,
                    modifier = Modifier.weight(1f)
                )
                MetricMiniBox(
                    label = bi("মোট বিক্রি / আয়", "Total Revenue", language),
                    value = formatTaka(breakdown.revenue, language),
                    bgColor = SoftSlate,
                    valueColor = DeepNavy,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricMiniBox(
    label: String,
    value: String,
    bgColor: Color,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun DailySalesBarChartCard(
    title: String,
    points: List<ChartPoint>,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CrispWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(color = ProfitGreen, label = bi("বিক্রি", "Sales", language))
                    LegendDot(color = LossRed, label = bi("খরচ", "Expense", language))
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            val maxVal = max(
                100.0,
                points.maxOfOrNull { max(it.primaryValue, it.secondaryValue) } ?: 100.0
            )
            if (points.all { it.primaryValue == 0.0 && it.secondaryValue == 0.0 }) {
                EmptyChartNotice(bi("এই সপ্তাহে এখনো কোনো লেনদেন নেই", "No transactions recorded this week", language))
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val count = points.size.coerceAtLeast(1)
                    val groupWidth = size.width / count
                    val barWidth = (groupWidth * 0.28f).coerceIn(8f, 28f)
                    val gap = 4f
                    val baseY = size.height - 8f

                    for (i in points.indices) {
                        val pt = points[i]
                        val centerX = i * groupWidth + groupWidth / 2f
                        val h1 = ((pt.primaryValue / maxVal) * (baseY - 12f)).toFloat().coerceAtLeast(if (pt.primaryValue > 0) 6f else 0f)
                        val h2 = ((pt.secondaryValue / maxVal) * (baseY - 12f)).toFloat().coerceAtLeast(if (pt.secondaryValue > 0) 6f else 0f)

                        if (h1 > 0f) {
                            drawRoundRect(
                                color = ProfitGreen,
                                topLeft = Offset(centerX - barWidth - gap / 2f, baseY - h1),
                                size = Size(barWidth, h1),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                        if (h2 > 0f) {
                            drawRoundRect(
                                color = LossRed.copy(alpha = 0.85f),
                                topLeft = Offset(centerX + gap / 2f, baseY - h2),
                                size = Size(barWidth, h2),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                    }
                    drawLine(
                        color = Color(0xFFE2E8F0),
                        start = Offset(0f, baseY),
                        end = Offset(size.width, baseY),
                        strokeWidth = 2f
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    points.forEach { pt ->
                        val lbl = if (language == AppLanguage.BN) pt.label.toBanglaDigits() else pt.label
                        Text(
                            lbl,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyRevenueExpenseChartCard(
    title: String,
    points: List<ChartPoint>,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CrispWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LegendDot(color = DeepNavy, label = bi("আয়", "Revenue", language))
                    LegendDot(color = LossRed, label = bi("খরচ", "Expense", language))
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            val maxVal = max(100.0, points.maxOfOrNull { max(it.primaryValue, it.secondaryValue) } ?: 100.0)
            if (points.all { it.primaryValue == 0.0 && it.secondaryValue == 0.0 }) {
                EmptyChartNotice(bi("মাসিক তুলনার জন্য পর্যাপ্ত তথ্য নেই", "No monthly data available yet", language))
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val count = points.size.coerceAtLeast(1)
                    val groupWidth = size.width / count
                    val barWidth = (groupWidth * 0.28f).coerceIn(10f, 30f)
                    val baseY = size.height - 8f

                    points.forEachIndexed { idx, pt ->
                        val cx = idx * groupWidth + groupWidth / 2f
                        val hRev = ((pt.primaryValue / maxVal) * (baseY - 12f)).toFloat().coerceAtLeast(if (pt.primaryValue > 0) 6f else 0f)
                        val hExp = ((pt.secondaryValue / maxVal) * (baseY - 12f)).toFloat().coerceAtLeast(if (pt.secondaryValue > 0) 6f else 0f)
                        if (hRev > 0f) {
                            drawRoundRect(
                                color = DeepNavy,
                                topLeft = Offset(cx - barWidth - 2f, baseY - hRev),
                                size = Size(barWidth, hRev),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                        if (hExp > 0f) {
                            drawRoundRect(
                                color = LossRed.copy(alpha = 0.85f),
                                topLeft = Offset(cx + 2f, baseY - hExp),
                                size = Size(barWidth, hExp),
                                cornerRadius = CornerRadius(6f, 6f)
                            )
                        }
                    }
                    drawLine(
                        color = Color(0xFFE2E8F0),
                        start = Offset(0f, baseY),
                        end = Offset(size.width, baseY),
                        strokeWidth = 2f
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                ChartLabelsRow(points = points, language = language)
            }
        }
    }
}

@Composable
fun ProfitTrendLineChartCard(
    title: String,
    points: List<ChartPoint>,
    language: AppLanguage,
    useTertiaryValue: Boolean = false,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CrispWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = DeepNavy, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LegendDot(color = ProfitGreen, label = bi("লাভ", "Profit", language))
                    LegendDot(color = LossRed, label = bi("ক্ষতি", "Loss", language))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            val values = points.map { if (useTertiaryValue) it.tertiaryValue else it.primaryValue }
            if (points.size < 2 || values.all { it == 0.0 }) {
                EmptyChartNotice(bi("লাভ-ক্ষতির ধারা দেখাতে আরও লেনদেন প্রয়োজন", "More transactions needed for profit/loss trend", language))
            } else {
                val minVal = values.min().coerceAtMost(0.0)
                val maxVal = values.max().coerceAtLeast(100.0)
                val range = (maxVal - minVal).coerceAtLeast(1.0)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                    val topPad = 14f
                    val usableH = size.height - 28f

                    if (minVal < 0.0) {
                        val zeroNorm = ((0.0 - minVal) / range).toFloat()
                        val zeroY = topPad + usableH * (1f - zeroNorm)
                        drawLine(
                            color = Color(0xFFCBD5E1),
                            start = Offset(0f, zeroY),
                            end = Offset(size.width, zeroY),
                            strokeWidth = 2f
                        )
                    }

                    val coords = values.mapIndexed { idx, v ->
                        val norm = ((v - minVal) / range).toFloat()
                        Offset(idx * stepX, topPad + usableH * (1f - norm))
                    }

                    val fillPath = Path().apply {
                        moveTo(coords.first().x, size.height)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, size.height)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(ProfitGreen.copy(alpha = 0.22f), Color.Transparent)
                        )
                    )

                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        coords.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path = linePath,
                        color = ProfitGreen,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )

                    coords.forEachIndexed { idx, pt ->
                        val dotColor = if (values[idx] >= 0.0) ProfitGreen else LossRed
                        drawCircle(color = CrispWhite, radius = 7f, center = pt)
                        drawCircle(color = dotColor, radius = 4.5f, center = pt)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                ChartLabelsRow(points = points, language = language)
            }
        }
    }
}

@Composable
private fun ChartLabelsRow(
    points: List<ChartPoint>,
    language: AppLanguage
) {
    val step = when {
        points.size > 16 -> 4
        points.size > 8 -> 2
        else -> 1
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        points.forEachIndexed { idx, pt ->
            val show = idx % step == 0 || idx == points.lastIndex
            if (show) {
                val lbl = if (language == AppLanguage.BN) pt.label.toBanglaDigits() else pt.label
                Text(lbl, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
            } else if (step == 1) {
                Text("", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun ExpenseBreakdownCard(
    title: String,
    items: List<ExpenseBreakdown>,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val palette = listOf(DeepNavy, AccentTeal, ProfitGreen, Color(0xFFD97706), LossRed)
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CrispWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = DeepNavy)
            Spacer(modifier = Modifier.height(12.dp))
            if (items.isEmpty()) {
                EmptyChartNotice(bi("কোনো খরচের খাত নেই", "No operating expenses recorded", language))
            } else {
                items.take(5).forEachIndexed { index, item ->
                    val color = palette[index % palette.size]
                    Column(modifier = Modifier.padding(vertical = 5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                item.category,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${formatTaka(item.amount, language)} (${String.format("%.0f%%", item.sharePercent)})",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = DeepNavy
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(Color(0xFFE2E8F0), RoundedCornerShape(4.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((item.sharePercent / 100.0).toFloat().coerceIn(0.03f, 1f))
                                    .height(8.dp)
                                    .background(color, RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

@Composable
private fun EmptyChartNotice(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .background(Color(0xFFF8FAFC), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = TextMuted)
    }
}
