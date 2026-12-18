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

