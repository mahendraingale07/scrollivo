package com.scrollivo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scrollivo.app.engine.DurationBucket
import java.util.Locale


@Composable
fun HourlyTrendChart(hourlyMs: Map<Int, Long>, modifier: Modifier = Modifier) {
    if (hourlyMs.isEmpty()) {
        Text("No hourly data yet", color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        return
    }

    val maxMs = hourlyMs.values.maxOrNull() ?: 0L
    val totalMs = hourlyMs.values.sum()

    Column(modifier = modifier) {
        // Chart area with 24 vertical bars - fixed height for consistent visualization
        Row(
            Modifier
                .fillMaxWidth()
                .height(120.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            (0..23).forEach { hour ->
                val value = hourlyMs[hour] ?: 0L
                val heightFraction = if (maxMs == 0L) 0.02f else (value.toFloat() / maxMs).coerceIn(0.02f, 1f)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(heightFraction)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (value == maxMs && maxMs > 0) Sc.Lime else Sc.Lime.copy(alpha = 0.55f))
                )
            }
        }

        // Hour labels - show every 4 hours (0, 4, 8, 12, 16, 20) for cleaner look
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf(0, 4, 8, 12, 16, 20).forEach { hour ->
                Text(
                    text = "${hour}h",
                    modifier = Modifier.weight(1f),
                    color = Sc.TextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // Summary
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Hourly usage", style = MaterialTheme.typography.bodyMedium, color = Sc.TextPrimary)
            Text("${formatDuration(totalMs)} total", color = Sc.TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun SessionDurationDistribution(distribution: Map<DurationBucket, Int>, modifier: Modifier = Modifier) {
    val total = distribution.values.sum()
    if (total == 0) {
        Text("No session data yet", color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        return
    }

    Column(modifier = modifier) {
        // Bars for each duration bucket
        DurationBucket.entries.forEach { bucket ->
            val count = distribution[bucket] ?: 0
            val pct = (count.toFloat() / total * 100)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    bucket.label,
                    Modifier.weight(1f),
                    color = Sc.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Box(
                    Modifier
                        .weight(4f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(Sc.SurfaceHigh)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(5.dp))
                            .background(Sc.Lime.copy(alpha = 0.8f))
                    )
                }
                Text(
                    "$count (${String.format(Locale.US, "%.0f", pct)}%)",
                    color = Sc.TextPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun PeakHoursCard(peakHours: List<Pair<Int, Long>>, totalMs: Long, modifier: Modifier = Modifier) {
    if (peakHours.isEmpty()) {
        Text("No peak hours identified", color = Sc.TextSecondary, style = MaterialTheme.typography.bodyMedium)
        return
    }

    Column(modifier = modifier) {
        val labels = listOf("12 AM", "1 AM", "2 AM", "3 AM", "4 AM", "5 AM", "6 AM", "7 AM", "8 AM", "9 AM", "10 AM", "11 AM",
            "12 PM", "1 PM", "2 PM", "3 PM", "4 PM", "5 PM", "6 PM", "7 PM", "8 PM", "9 PM", "10 PM", "11 PM")

        peakHours.forEach { (hour, ms) ->
            val pct = if (totalMs > 0) (ms.toFloat() / totalMs * 100) else 0f
            StatRow("${labels[hour]}", "${formatDuration(ms)} (${String.format(Locale.US, "%.1f", pct)}%)")
        }
    }
}