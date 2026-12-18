package com.scrollivo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.DayPart
import com.scrollivo.app.engine.UsageAnalytics
import com.scrollivo.app.engine.RangeStats
import java.time.LocalDate
import java.util.Locale

@Composable
fun InsightsScreen(vm: MainViewModel) {
    val days by vm.rangeDays.collectAsStateWithLifecycle()
    val stats by vm.rangeStats.collectAsStateWithLifecycle()
    val hasAccess by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val labels = listOf("Today", "7 Days", "30 Days")
    val values = listOf(1, 7, 30)
    val selectedIndex = values.indexOf(days).coerceAtLeast(0)

    ScreenScaffold {
        // Title and period selector at the top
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

        // Per-tab content using shared components
        when (days) {
            1 -> todayContent(s)
            7 -> weekContent(s)
            30 -> monthContent(s)
        }
    }
}

@Composable
private fun todayContent(s: RangeStats) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TodaySummaryCard(s)
        ShortVideosCard(s)
        SessionsCard(s)
        ByAppCard(s)
        TimeOfDayCard(s)
        TodayInsightCard(s)
    }
}

@Composable
private fun weekContent(s: RangeStats) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        WeeklySummaryCard(s)
        WeeklyUsageChartCard(s)
        ShortVideosCard(s)
        SessionsCard(s)
        ByAppCard(s)
        TimeOfDayCard(s)
        WeeklyInsightCard(s)
    }
}

@Composable
private fun monthContent(s: RangeStats) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        MonthlySummaryCard(s)
        MonthlyUsageChartCard(s)
        ShortVideosCard(s)
        SessionsCard(s)
        ByAppCard(s)
        TimeOfDayCard(s)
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
private fun ShortVideosCard(stats: RangeStats) {
    val totalMs = stats.perPlatformMs.values.sum()
    if (totalMs > 0) {
        ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionTitle("Short videos")
                EstimatedBadge()
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val sortedApps = stats.perPlatformMs.entries.sortedByDescending { it.value }
                sortedApps.forEach { (platform, ms) ->
                    val pct = if (totalMs > 0) ms.toFloat() / totalMs * 100 else 0f
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlatformIndicator(platform)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                            Text(platform.displayName, color = Sc.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                            EstimatedBadge()
                        }
                        Text("${formatDuration(ms)} (${String.format(Locale.US, "%.0f", pct)}%)", color = Sc.TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(formatDuration(totalMs), color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun SessionsCard(stats: RangeStats) {
    ScrollivoCard {
        SectionTitle("Sessions")
        if (stats.sessionCount > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${stats.sessionCount} sessions", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
                    Text(formatDuration(stats.totalMs), color = Sc.TextSecondary)
                }
                Secondary("Session details are available in the Sessions screen.")
            }
        } else {
            Secondary("No sessions recorded today.")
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
                Icon(Icons.Default.Star, null, modifier = Modifier.size(28.dp), tint = Sc.Lime)
            }
            Secondary(pattern.rule)
        }
    }
}

// ==================== 7 DAYS ====================

@Composable
private fun WeeklySummaryCard(s: RangeStats) {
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
private fun WeeklyUsageChartCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("Weekly Usage")
        DailyTrendChart(s.dailyMs, "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }
}

@Composable
private fun WeeklyInsightCard(s: RangeStats) {
    val pattern = UsageAnalytics.patternEnhanced(s) ?: UsageAnalytics.pattern(s)
    if (pattern != null) {
        ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Secondary("Weekly insight (descriptive, not a diagnosis)")
                    Text(pattern.name, color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Icon(Icons.Default.Star, null, modifier = Modifier.size(28.dp), tint = Sc.Lime)
            }
            Secondary(pattern.rule)
        }
    } else {
        ScrollivoCard {
            Secondary("Not enough data for a weekly insight yet.")
        }
    }
}

// ==================== 30 DAYS ====================

@Composable
private fun MonthlySummaryCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("30 Days")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            SummaryStat("Total", formatDuration(s.totalMs), Sc.Lime)
            SummaryStat("Sessions", s.sessionCount.toString())
            SummaryStat("Avg", formatDuration(s.avgSessionMs))
            SummaryStat("Longest", formatDuration(s.longestSessionMs))
        }
    }
}

@Composable
private fun MonthlyUsageChartCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("Monthly Usage")
        DailyTrendChart(
            s.dailyMs,
            *s.days.map { it.dayOfMonth.toString() }.toTypedArray()
        )
    }
}

@Composable
private fun MoreInsightsCard(s: RangeStats) {
    ScrollivoCard {
        SectionTitle("More Insights")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            InsightRow("Days with data", "${s.daysWithData} of ${s.days.size}")
            InsightRow("Days without usage", "${s.days.size - s.daysWithData - (s.days.count { it.isAfter(java.time.LocalDate.now()) })}")
            InsightRow("Avg daily usage", formatDuration(if (s.daysWithData > 0) s.totalMs / s.daysWithData else 0L))
            InsightRow("Avg daily sessions", String.format(Locale.US, "%.1f", s.sessionCount.toFloat() / maxOf(1, s.daysWithData)))
            InsightRow("Most used app", s.perPlatformMs.maxByOrNull { it.value }?.key?.displayName ?: "-")
        }
    }
}

@Composable
private fun InsightRow(label: String, value: String) = Row(
    Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
) {
    Text(label, color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
    Text(value, color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MonthlyInsightCard(s: RangeStats) {
    val pattern = UsageAnalytics.patternEnhanced(s) ?: UsageAnalytics.pattern(s)
    if (pattern != null) {
        ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Secondary("Monthly insight (descriptive, not a diagnosis)")
                    Text(pattern.name, color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Icon(Icons.Default.Star, null, modifier = Modifier.size(28.dp), tint = Sc.Lime)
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
private fun TimeOfDayCard(stats: RangeStats, modifier: Modifier = Modifier) {
    ScrollivoCard(modifier = modifier) {
        SectionTitle("Time of day")
        DayPart.entries.forEach { part ->
            val ms = stats.dayPartMs[part] ?: 0L
            val pct = if (stats.totalMs > 0) ms.toFloat() / stats.totalMs else 0f
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(getDayPartIcon(part), contentDescription = part.label, modifier = Modifier.size(24.dp), tint = Sc.Lime)
                    Text(part.label, color = Sc.TextPrimary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(formatDuration(ms), color = Sc.TextSecondary)
                    Text("${String.format(Locale.US, "%.0f", pct * 100)}%", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
                }
                LimeProgressBar(pct)
            }
        }
    }
}

@Composable
private fun ByAppCard(stats: RangeStats, modifier: Modifier = Modifier) {
    ScrollivoCard(modifier = modifier) {
        SectionTitle("By app")
        val totalMs = stats.perPlatformMs.values.sum()
        if (totalMs > 0) {
            // Sort apps by usage descending
            val sortedApps = stats.perPlatformMs.entries.sortedByDescending { it.value }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // Complete donut chart with all apps
                DonutChartMulti(sortedApps, totalMs, 100.dp)

                // App breakdown list
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    sortedApps.forEach { (platform, ms) ->
                        val pct = ms.toFloat() / totalMs * 100
                        val rank = sortedApps.indexOfFirst { it.key == platform }
                        val rankColor = UsageRankColor(rank)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            // Rank indicator
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(rankColor)
                            )
                            Text(
                                platform.displayName,
                                color = Sc.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${formatDuration(ms)} (${String.format(Locale.US, "%.0f", pct)}%)",
                                color = Sc.TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            // Total in center info
            Text(
                "Total: ${formatDuration(totalMs)}",
                color = Sc.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).align(Alignment.CenterHorizontally)
            )
        } else {
            Secondary("No app data")
        }
    }
}

@Composable
private fun PlatformIndicator(platform: Platform) = Box(
    Modifier
        .size(32.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(Sc.Lime.copy(alpha = 0.2f))
        .wrapContentSize(Alignment.Center)
) {
    Text(
        platform.name.first().toString(),
        color = Sc.Lime,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun DailyTrendChart(dailyMs: List<Long>, vararg labels: String) {
    if (dailyMs.isEmpty()) {
        Text("No daily data yet", color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        return
    }

    val maxMs = dailyMs.maxOrNull() ?: 0L
    val totalMs = dailyMs.sum()

    Column {
        // Chart area with daily bars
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

        // Day labels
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

        // Summary
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Daily usage", style = MaterialTheme.typography.bodyMedium, color = Sc.TextPrimary)
            Text("${formatDuration(totalMs)} total", color = Sc.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DonutChartMulti(sortedApps: List<Map.Entry<Platform, Long>>, totalMs: Long, size: Dp) {
    if (sortedApps.isEmpty()) return

    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 2)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.toPx() / 2f
            val strokeWidth = (size.toPx() * 0.3f).coerceAtMost(24f)
            val inset = strokeWidth / 2f
            val arcSize = Size(size.toPx() - strokeWidth, size.toPx() - strokeWidth)

            var currentAngle = -90f

            sortedApps.forEachIndexed { index, (platform, ms) ->
                val pct = ms.toFloat() / totalMs
                val sweepAngle = pct * 360f
                val color = UsageRankColor(index)

                drawArc(
                    color = color,
                    startAngle = currentAngle,
                    sweepAngle = sweepAngle.coerceIn(0.5f, 360f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(strokeWidth, cap = StrokeCap.Butt)
                )
                currentAngle += sweepAngle
            }
        }
        // Total time in center
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Text(
                text = formatDuration(totalMs),
                color = Sc.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun UsageRankColor(rank: Int): Color = when (rank) {
    0 -> Sc.Lime // Top app - primary accent
    1 -> Color(0xFF7DBE3C) // 2nd - slightly darker
    2 -> Color(0xFF6DA334) // 3rd
    3 -> Color(0xFF5E882C) // 4th
    4 -> Color(0xFF4F6D24) // 5th - darkest
    else -> Color(0xFF40521C) // 6+ - very dark
}

@Composable
private fun getDayPartIcon(part: DayPart) = when (part) {
    DayPart.MORNING -> Icons.Filled.DateRange
    DayPart.AFTERNOON -> Icons.Filled.DateRange
    DayPart.EVENING -> Icons.Filled.DateRange
    DayPart.NIGHT -> Icons.Default.Star
}