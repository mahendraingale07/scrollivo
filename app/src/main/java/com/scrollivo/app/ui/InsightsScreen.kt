package com.scrollivo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.DayPart
import com.scrollivo.app.engine.UsageAnalytics
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun InsightsScreen(vm: MainViewModel) {
    val days by vm.rangeDays.collectAsStateWithLifecycle()
    val stats by vm.rangeStats.collectAsStateWithLifecycle()
    val counts by vm.rangeCounts.collectAsStateWithLifecycle()
    val hasAccess by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val labels = listOf("Today", "7 Days", "30 Days")
    val values = listOf(1, 7, 30)

    ScreenScaffold {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LogoMark(48.dp)
            Text("Insights", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
        }
        Segmented(labels, values.indexOf(days).coerceAtLeast(0)) { vm.rangeDays.value = values[it] }

        val s = stats
        if (s == null) {
            ScrollivoCard {
                ScrollivoImage("analytics_growth", Modifier.size(96.dp).align(Alignment.CenterHorizontally))
                SectionTitle(if (hasAccess) "No data for this period yet" else "Usage Access is off")
                Secondary(if (hasAccess) "Insights are built from recorded sessions. Scrollivo can only look back a few days at first, so longer ranges fill in over time." else "Turn on Usage Access in Profile to start recording.")
            }
            return@ScreenScaffold
        }

        ScrollivoCard {
            Secondary(if (days == 1) "Total today" else "Total, last $days days")
            Text(formatDuration(s.totalMs), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
            if (days > 1) Secondary("Daily average ${formatDuration(s.totalMs / maxOf(1, s.daysWithData))} across ${s.daysWithData} days with data")
            if (days > 1) BarChart(s.dailyMs, if (days <= 7) s.days.map { it.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()) } else null)
        }

        ScrollivoCard {
            SectionTitle("Sessions")
            StatRow("Sessions", s.sessionCount.toString())
            StatRow("Average length", formatDuration(s.avgSessionMs))
            StatRow("Longest", formatDuration(s.longestSessionMs))
        }

        ScrollivoCard {
            SectionTitle("By app")
            Platform.entries.forEach { p -> s.perPlatformMs[p]?.let { StatRow(p.displayName, formatDuration(it)) } }
        }

        ScrollivoCard {
            SectionTitle("Time of day")
            DayPart.entries.forEach { part ->
                val ms = s.dayPartMs[part] ?: 0L
                StatRow(part.label, formatDuration(ms))
                LimeProgressBar(if (s.totalMs > 0) ms.toFloat() / s.totalMs else 0f)
            }
            Secondary("Morning 5–12 · Afternoon 12–17 · Evening 17–22 · Night 22–5")
        }

        if (counts.isNotEmpty()) ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { SectionTitle("Short videos"); Tag("Estimated") }
            Platform.entries.forEach { p -> counts[p]?.let { StatRow("${p.displayName} ${p.shortLabel}", it.toString(), Sc.Lime) } }
            StatRow("Total", counts.values.sum().toString(), Sc.Lime)
        }

        UsageAnalytics.pattern(s)?.let { p ->
            ScrollivoCard {
                Secondary("Pattern (descriptive label, not a diagnosis)")
                Text(p.name, color = Sc.Lime, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Secondary(p.rule)
            }
        }
    }
}

@Composable
private fun BarChart(values: List<Long>, labels: List<String>?) {
    val max = values.maxOrNull() ?: 0L
    Column {
        Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            values.forEach { v ->
                val frac = if (max == 0L) 0.02f else (v.toFloat() / max).coerceAtLeast(0.02f)
                Box(Modifier.weight(1f).fillMaxHeight(frac).clip(RoundedCornerShape(3.dp)).background(if (v == max && max > 0) Sc.Lime else Sc.Lime.copy(alpha = 0.55f)))
            }
        }
        labels?.let {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                it.forEach { l -> Text(l, Modifier.weight(1f), color = Sc.TextSecondary, style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
            }
        }
    }
}
