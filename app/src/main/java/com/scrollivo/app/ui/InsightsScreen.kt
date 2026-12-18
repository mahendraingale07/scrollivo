package com.scrollivo.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.DayPart
import com.scrollivo.app.engine.RangeStats
import com.scrollivo.app.engine.UsageAnalytics
import java.time.LocalDate
import java.util.Locale

@Composable
fun InsightsScreen(vm: MainViewModel) {
    val days by vm.rangeDays.collectAsStateWithLifecycle()
    val stats by vm.rangeStats.collectAsStateWithLifecycle()
    val hasAccess by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val rangeCounts by vm.rangeCounts.collectAsStateWithLifecycle()
    val labels = listOf("Today", "7 Days", "30 Days")
    val values = listOf(1, 7, 30)
    val selectedIndex = values.indexOf(days).coerceAtLeast(0)

    ScreenScaffold {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LogoMark(48.dp)
                Text("Insights", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
            }
            Segmented(labels, selectedIndex) { vm.rangeDays.value = values[it] }
        }

        val s = stats
        if (s == null) {
            ScrollivoCard {
                ScrollivoImage("analytics_growth", Modifier.size(96.dp).align(Alignment.CenterHorizontally))
                SectionTitle(if (hasAccess) "No data for this period yet" else "Usage Access is off")
                Secondary(if (hasAccess) "Insights are built from recorded sessions. Scrollivo can only look back a few days at first, so longer ranges fill in over time." else "Turn on Usage Access in Profile to start recording.")
            }
            return@ScreenScaffold
        }

        when (days) {
            1 -> todayContent(s, rangeCounts)
            7 -> weekContent(s, rangeCounts)
            30 -> monthContent(s, rangeCounts)
        }
    }
}

@Composable
private fun todayContent(s: RangeStats, rangeCounts: Map<Platform, Int>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TodaySummaryCard(s)
        ShortVideosCard(rangeCounts)
        ByAppCard(s)
        SessionsCard(s) // MOVED ABOVE TimeOfDayCard
        TimeOfDayCard(s)
        TodayInsightCard(s)
    }
}

@Composable
private fun weekContent(s: RangeStats, rangeCounts: Map<Platform, Int>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        WeeklySummaryCard(s)
        WeeklyUsageChartCard(s)
        ShortVideosCard(rangeCounts)
        ByAppCard(s)
        SessionsCard(s)
        TimeOfDayCard(s)
        WeeklyInsightCard(s)
    }
}

@Composable
fun MonthlySummaryCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("Monthly")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            SummaryStat("Total", formatDuration(s.totalMs), Sc.Lime)
            SummaryStat("Sessions", s.sessionCount.toString())
            SummaryStat("Avg", formatDuration(s.avgSessionMs))
            SummaryStat("Longest", formatDuration(s.longestSessionMs))
        }
    }
}

@Composable
private fun monthContent(s: RangeStats, rangeCounts: Map<Platform, Int>) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MonthlySummaryCard(s)
        ShortVideosCard(rangeCounts)
        ByAppCard(s)
        TimeOfDayCard(s)
        MonthlyUsageChartCard(s) // MOVED BELOW TimeOfDayCard
        SessionsCard(s)
        MoreInsightsCard(s)
        MonthlyInsightCard(s)
    }
}

// ==================== TODAY ====================

@Composable
private fun TodaySummaryCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("Today")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            SummaryStat("Total", formatDuration(s.totalMs), Sc.Lime)
            SummaryStat("Sessions", s.sessionCount.toString())
            SummaryStat("Avg", formatDuration(s.avgSessionMs))
            SummaryStat("Longest", formatDuration(s.longestSessionMs))
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String, valueColor: Color = Sc.TextPrimary, modifier: Modifier = Modifier) = Column(modifier = modifier) {
    Text(label, color = Sc.TextSecondary, style = MaterialTheme.typography.bodySmall)
    Text(value, color = valueColor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun ShortVideosCard(counts: Map<Platform, Int>) {
    // Only show platforms with count > 0, sorted highest count first
    val activeCounts = counts.entries.filter { it.value > 0 }
        .sortedByDescending { it.value }
    val totalCount = activeCounts.sumOf { it.value }

    ScrollivoCard {
        SectionTitle("Short videos")
        if (activeCounts.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                activeCounts.forEach { (platform, count) ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 32dp icon tile, 8dp corner radius
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(PlatformBrandColor(platform))
                        )
                        Text(
                            platform.displayName,
                            Modifier.weight(1f),
                            color = Sc.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            count.toString(),
                            color = Sc.Lime,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Total", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(totalCount.toString(), color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        } else {
            Secondary("No short video data recorded yet.")
        }
    }
}

@Composable
private fun SessionsCard(stats: RangeStats) {
    ScrollivoCard {
        SectionTitle("Sessions")
        if (stats.sessionCount > 0) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${stats.sessionCount} sessions", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(formatDuration(stats.totalMs), color = Sc.TextSecondary)
            }
            Secondary("Session details are available in the Sessions screen.")
        } else {
            Secondary("No sessions recorded in this period.")
        }
    }
}

@Composable
private fun TodayInsightCard(s: RangeStats) {
    val pattern = UsageAnalytics.patternEnhanced(s) ?: UsageAnalytics.pattern(s)
    if (pattern != null) {
        ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Secondary("Today's insight (descriptive, not a diagnosis)")
                    Text(pattern.name, color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Icon(Icons.Filled.Star, null, modifier = Modifier.size(28.dp), tint = Sc.Lime)
            }
            Secondary(pattern.rule)
        }
    }
}

// ==================== 7 DAYS ====================

@Composable
fun WeeklySummaryCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("7 Days")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            SummaryStat("Total", formatDuration(s.totalMs), Sc.Lime)
            SummaryStat("Sessions", s.sessionCount.toString())
            SummaryStat("Avg", formatDuration(s.avgSessionMs))
            SummaryStat("Longest", formatDuration(s.longestSessionMs))
        }
    }
}

@Composable
fun WeeklyInsightCard(s: RangeStats) {
    val pattern = UsageAnalytics.patternEnhanced(s) ?: UsageAnalytics.pattern(s)
    if (pattern != null) {
        ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Secondary("Weekly insight (descriptive, not a diagnosis)")
                    Text(pattern.name, color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Icon(Icons.Filled.Star, null, modifier = Modifier.size(28.dp), tint = Sc.Lime)
            }
            Secondary(pattern.rule)
        }
    } else {
        ScrollivoCard {
            Secondary("Not enough data for a weekly insight yet.")
        }
    }
}

@Composable
private fun DailyTrendChart(dailyMs: List<Long>, vararg labels: String) {
    if (dailyMs.isEmpty()) {
        Text("No daily data yet", color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        return
    }

    val maxMs = dailyMs.maxOrNull() ?: 0L

    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(100.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            dailyMs.forEachIndexed { index, value ->
                val heightFraction = if (maxMs == 0L) 0.02f else (value.toFloat() / maxMs).coerceIn(0.02f, 1f)
                val isPeak = value == maxMs && maxMs > 0
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(heightFraction)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isPeak) Sc.Lime else Sc.Lime.copy(alpha = 0.55f))
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            labels.forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    color = Sc.TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Daily usage", style = MaterialTheme.typography.bodyMedium, color = Sc.TextPrimary)
            Text("${dailyMs.size} days shown", color = Sc.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun MonthlyUsageChart(stats: RangeStats) {
    val dailyMs = stats.dailyMs
    val days = stats.days
    val totalMs = dailyMs.sum()
    val maxMs = dailyMs.maxOrNull() ?: 0L

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val labelIndices = listOf(0, 4, 9, 14, 19, 24, 29).filter { it < dailyMs.size && it < days.size }

    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .height(140.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            dailyMs.forEachIndexed { index, value ->
                val heightFraction = if (maxMs == 0L) 0.02f else (value.toFloat() / maxMs).coerceIn(0.02f, 1f)
                val isSelected = selectedIndex == index
                val isPeak = value == maxMs && maxMs > 0 && !isSelected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(heightFraction)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            when {
                                isSelected -> Sc.Lime2
                                isPeak -> Sc.Lime
                                else -> Sc.Lime.copy(alpha = 0.55f)
                            }
                        )
                        .clickable { selectedIndex = if (isSelected) null else index }
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            dailyMs.forEachIndexed { index, _ ->
                if (index in labelIndices) {
                    Text(
                        text = days[index].dayOfMonth.toString(),
                        modifier = Modifier.weight(1f),
                        color = Sc.TextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        selectedIndex?.let { idx ->
            if (idx < days.size && idx < dailyMs.size) {
                val day = days[idx]
                Text(
                    "${day.dayOfMonth} ${day.month.name.substring(0, 3)}: ${formatDuration(dailyMs[idx])}",
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    color = Sc.TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Daily usage", style = MaterialTheme.typography.bodyMedium, color = Sc.TextPrimary)
            Text("${formatDuration(totalMs)} total", color = Sc.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun WeeklyUsageChartCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("Weekly Usage")
        DailyTrendChart(s.dailyMs, "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }
}

@Composable
fun MonthlyUsageChartCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("Monthly Usage")
        MonthlyUsageChart(s)
    }
}

@Composable
fun MoreInsightsCard(s: RangeStats) {
    val totalDays = s.days.size
    val daysWithData = s.daysWithData
    val futureDays = s.days.count { it.isAfter(LocalDate.now()) }
    val daysWithoutUsage = maxOf(0, totalDays - daysWithData - futureDays)

    val avgDailyUsageAllDays = if (totalDays > 0) s.totalMs / totalDays else 0L
    val avgDailyUsageActiveDays = if (daysWithData > 0) s.totalMs / daysWithData else 0L
    val avgDailySessionsActiveDays = if (daysWithData > 0) s.sessionCount.toFloat() / daysWithData else 0f
    val mostUsedApp = s.perPlatformMs.maxByOrNull { it.value }?.key?.displayName ?: "-"

    ScrollivoCard {
        SectionTitle("More Insights")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InsightRow("Days with data", "$daysWithData of $totalDays")
            InsightRow("Days without usage", daysWithoutUsage.toString())
            InsightRow("Avg daily usage (all days)", formatDuration(avgDailyUsageAllDays))
            InsightRow("Avg daily usage (active days)", formatDuration(avgDailyUsageActiveDays))
            InsightRow("Avg daily sessions (active days)", String.format(Locale.US, "%.1f", avgDailySessionsActiveDays))
            InsightRow("Most used app", mostUsedApp)
        }
    }
}

@Composable
fun InsightRow(label: String, value: String) = Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
) {
    Text(label, color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
    Text(value, color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun MonthlyInsightCard(s: RangeStats) {
    val pattern = UsageAnalytics.patternEnhanced(s) ?: UsageAnalytics.pattern(s)
    if (pattern != null) {
        ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Secondary("Monthly insight (descriptive, not a diagnosis)")
                    Text(pattern.name, color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Icon(Icons.Filled.Star, null, modifier = Modifier.size(28.dp), tint = Sc.Lime)
            }
            Secondary(pattern.rule)
        }
    } else {
        ScrollivoCard {
            Secondary("Not enough data for a monthly insight yet.")
        }
    }
}

// ==================== SHARED COMPONENTS ====================

@Composable
fun TimeOfDayCard(stats: RangeStats) {
    ScrollivoCard {
        SectionTitle("Time of day")
        // Tooltip area showing time ranges for all day parts
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // Tooltip header with time range info
            Box(Modifier
                .fillMaxWidth()
                .height(24.dp)
                .background(Sc.Lime.copy(alpha = 0.15f))
                .padding(vertical = 4.dp, horizontal = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Time ranges", color = Sc.Lime, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    Text("Tap for details", color = Sc.TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }

            DayPart.entries.forEach { part ->
                val ms = stats.dayPartMs[part] ?: 0L
                val pct = if (stats.totalMs > 0) ms.toFloat() / stats.totalMs else 0f
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(getDayPartIcon(part), contentDescription = part.label, modifier = Modifier.size(20.dp), tint = Sc.Lime)
                    Text(part.label, color = Sc.TextPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(formatDuration(ms), color = Sc.TextSecondary)
                    // Tooltip: show time range for this part
                    Text(
                        part.timeRangeTooltip,
                        color = Sc.TextPrimary,
                        fontSize = 10.sp,
                        fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Text("${String.format(Locale.US, "%.0f", pct * 100)}%", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
                }
                LimeProgressBar(pct)
            }
        }
    }
}

// Helper property for time range tooltip text on DayPart
private val DayPart.timeRangeTooltip get() = when (this) {
    DayPart.MORNING -> "6am - 12pm"
    DayPart.AFTERNOON -> "12pm - 6pm"
    DayPart.EVENING -> "6pm - 10pm"
    DayPart.NIGHT -> "10pm - 6am"
}

@Composable
fun ByAppCard(stats: RangeStats) {
    ScrollivoCard {
        SectionTitle("By app")
        val totalMs = stats.perPlatformMs.values.sum()
        if (totalMs > 0) {
            val sortedApps = stats.perPlatformMs.entries.sortedByDescending { it.value }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                    DonutChartMultiBranded(sortedApps, totalMs, 120.dp)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sortedApps.forEach { (platform, ms) ->
                        val pct = ms.toFloat() / totalMs * 100
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(PlatformBrandColor(platform))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                platform.displayName,
                                Modifier.weight(1f),
                                color = Sc.TextPrimary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${formatDuration(ms)} (${String.format(Locale.US, "%.0f", pct)}%)",
                                color = Sc.TextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
            Text(
                "Total: ${formatDuration(totalMs)}",
                color = Sc.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
            )
        } else {
            Secondary("No app data")
        }
    }
}

// Donut chart with 20% ring width
@Composable
fun DonutChartMultiBranded(sortedApps: List<Map.Entry<Platform, Long>>, totalMs: Long, size: Dp) {
    if (sortedApps.isEmpty()) return

    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            // Draw in pixels from the actual canvas size so density is handled correctly
            val stroke = this.size.minDimension * 0.20f // 20% ring width
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            var currentAngle = -90f

            sortedApps.forEach { (platform, ms) ->
                val sweepAngle = (ms.toFloat() / totalMs) * 360f
                drawArc(
                    color = PlatformBrandColor(platform),
                    startAngle = currentAngle,
                    sweepAngle = sweepAngle.coerceIn(0.5f, 360f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Butt)
                )
                currentAngle += sweepAngle
            }
        }
        Text(
            text = formatDuration(totalMs),
            color = Sc.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun PlatformBrandColor(platform: Platform): Color = when (platform) {
    Platform.INSTAGRAM -> Color(0xFFC45A91) // Muted berry pink
    Platform.YOUTUBE -> Color(0xFFD65D70) // Soft coral red
    Platform.FACEBOOK -> Color(0xFF6298D1) // Muted medium blue
    Platform.SNAPCHAT -> Color(0xFFD0C65A) // Soft mustard yellow
    Platform.TIKTOK -> Color(0xFF399E9A) // Muted teal
}

@Composable
fun getDayPartIcon(part: DayPart) = when (part) {
    DayPart.MORNING -> Icons.Filled.DateRange
    DayPart.AFTERNOON -> Icons.Filled.DateRange
    DayPart.EVENING -> Icons.Filled.DateRange
    DayPart.NIGHT -> Icons.Filled.Star
}