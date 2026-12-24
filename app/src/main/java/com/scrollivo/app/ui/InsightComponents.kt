package com.scrollivo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.DayPart
import com.scrollivo.app.engine.DurationBucket
import com.scrollivo.app.engine.RangeStats
import com.scrollivo.app.engine.UsageAnalytics
import java.util.Locale

/**
 * Shared composable for Short Videos card
 * Shows individual app cards with icons and estimated badge
 */
@Composable
fun ShortVideosCard(counts: Map<Platform, Int>, modifier: Modifier = Modifier) {
    if (counts.isNotEmpty()) {
        ScrollivoCard(modifier = modifier) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionTitle("Short videos")
                Tag("Estimated")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Platform.entries.forEach { p ->
                    counts[p]?.let { count ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Platform icon placeholder
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Sc.Lime.copy(alpha = 0.2f))
                                    .wrapContentSize(Alignment.Center)
                            ) {
                                Text(
                                    p.name.first().toString(),
                                    color = Sc.Lime,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                                Text(p.displayName, color = Sc.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                                EstimatedBadge()
                            }
                            Text(count.toString(), color = Sc.Lime, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
                Text(counts.values.sum().toString(), color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/**
 * Shared composable for Duration Distribution card
 * Refined horizontal progress bars with labels, bars, counts, and percentages
 */
@Composable
fun DurationDistributionCard(stats: RangeStats, modifier: Modifier = Modifier) {
    ScrollivoCard(modifier = modifier) {
        SectionTitle("Duration Distribution")
        val total = stats.durationBuckets.values.sum()
        if (total > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DurationBucket.entries.forEach { bucket ->
                    val count = stats.durationBuckets[bucket] ?: 0
                    val pct = (count.toFloat() / total * 100)
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Bucket label - fixed width for alignment
                        Text(
                            bucket.label,
                            Modifier.width(70.dp),
                            color = Sc.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        // Progress bar
                        Box(
                            Modifier
                                .weight(1f)
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Sc.SurfaceHigh)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Sc.Lime.copy(alpha = 0.85f))
                            )
                        }
                        // Count and percentage - right aligned
                        Text(
                            "$count (${String.format(Locale.US, "%.0f", pct)}%)",
                            color = Sc.TextPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else {
            Secondary("No session duration data")
        }
    }
}

/**
 * Shared composable for Pattern/Behavioural Insight card
 * No green background glow - clean card
 */
@Composable
fun PatternCard(stats: RangeStats, modifier: Modifier = Modifier) {
    val pattern = UsageAnalytics.patternEnhanced(stats) ?: UsageAnalytics.pattern(stats)
    if (pattern != null) {
        ScrollivoCard(modifier = modifier) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Secondary("Pattern (descriptive label, not a diagnosis)")
                    Text(pattern.name, color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Icon(Icons.Default.Star, null, modifier = Modifier.size(28.dp), tint = Sc.Lime)
            }
            Secondary(pattern.rule)
        }
    }
}

/**
 * Shared composable for Peak Scrolling Hours card
 * Uses total period usage (stats.totalMs) as denominator for percentages
 */
@Composable
fun PeakHoursCard(stats: RangeStats, modifier: Modifier = Modifier) {
    if (stats.peakHours.isNotEmpty()) {
        ScrollivoCard(modifier = modifier) {
            SectionTitle("Peak Scrolling Hours")
            // Use total period usage as denominator (not sum of peak hours)
            val totalMs = stats.totalMs
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stats.peakHours.take(3).forEach { (hour, ms) ->
                    val pct = if (totalMs > 0) (ms.toFloat() / totalMs * 100) else 0f
                    val label = when (hour) {
                        0 -> "12 AM"
                        12 -> "12 PM"
                        in 1..11 -> "${hour} AM"
                        else -> "${hour - 12} PM"
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            label,
                            color = Sc.TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.width(56.dp)
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            "${formatDuration(ms)} (${String.format(Locale.US, "%.1f", pct)}%)",
                            color = Sc.TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                        LimeProgressBar(pct / 100f, Modifier.width(80.dp))
                    }
                }
            }
        }
    }
}

/**
 * Shared composable for Hourly Usage chart
 * 24 bars, peak highlighted, no duration distribution duplicate
 */
@Composable
fun HourlyUsageCard(stats: RangeStats, modifier: Modifier = Modifier) {
    ScrollivoCard(modifier = modifier) {
        SectionTitle("Hourly Usage")
        HourlyTrendChart(stats.hourlyMs)
    }
}