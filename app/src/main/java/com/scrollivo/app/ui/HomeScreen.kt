package com.scrollivo.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.domain.Platform
import java.time.LocalTime

@Composable
fun HomeScreen(vm: MainViewModel, onOpenGoals: () -> Unit, onOpenBrain: () -> Unit, onOpenProfile: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val hasAccess by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val counterOn by vm.counterEnabled.collectAsStateWithLifecycle()
    val summary by vm.todaySummary.collectAsStateWithLifecycle()
    val counts by vm.todayCounts.collectAsStateWithLifecycle()
    val insight by vm.insight.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()

    val greeting = LocalTime.now().hour.let { if (it < 12) "Good morning" else if (it < 17) "Good afternoon" else "Good evening" }

    ScreenScaffold {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LogoMark(48.dp)
            Column {
                Text(greeting, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
                Secondary("Let's make today intentional.")
            }
        }

        // ---- time today
        val used = summary?.totalMs ?: 0L
        val limitMs = settings.timeLimitMin * 60_000L
        ScrollivoCard {
            when {
                !hasAccess -> {
                    SectionTitle("Usage tracking is off")
                    Secondary("Scrollivo needs Usage Access to measure app time. It won't show made-up numbers without it.")
                    PrimaryButton("Set up in Profile", onClick = onOpenProfile)
                }
                summary == null -> {
                    SectionTitle("Nothing recorded yet today")
                    Secondary("Use Instagram, YouTube or TikTok, then come back. Time appears here when you reopen Scrollivo.")
                }
                else -> {
                    val goal = settings.timeGoalEnabled
                    val progress = if (goal && limitMs > 0) used.toFloat() / limitMs else 0f
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ProgressRing(progress, 190.dp) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Secondary("Today's usage")
                                Text(formatDuration(used), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
                                if (goal) Secondary("of ${formatLimit(settings.timeLimitMin)} goal")
                            }
                        }
                    }
                    if (goal) {
                        val left = limitMs - used
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${(progress * 100).toInt()}% used", color = Sc.Lime, fontWeight = FontWeight.SemiBold)
                            Secondary(if (left > 0) "${formatDuration(left)} left" else "You've reached today's goal")
                        }
                    }
                }
            }
        }

        // ---- short-video counter
        ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Short videos today")
                Tag("Estimated")
            }
            if (!counterOn) {
                Secondary("Count Reels, Shorts and TikTok videos as you scroll, with a small floating counter. This is optional and uses an Accessibility service (experimental).")
                SecondaryButton("Set up counter", onClick = onOpenProfile)
            } else {
                val total = counts.values.sum()
                Text(total.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = Sc.Lime)
                settings.trackedPlatforms().forEach { p -> StatRow("${p.displayName} ${p.shortLabel}", (counts[p] ?: 0).toString(), Sc.Lime) }
                if (total == 0) Secondary("Counting starts when you swipe through Reels, Shorts or TikTok.")
                else Secondary("Counts are estimates and can be off by a few.")
            }
        }

        // ---- app breakdown
        summary?.let { s ->
            if (s.perPlatformMs.isNotEmpty()) ScrollivoCard {
                SectionTitle("By app")
                Platform.entries.forEach { p ->
                    s.perPlatformMs[p]?.let { ms ->
                        val share = if (s.totalMs > 0) (ms * 100 / s.totalMs).toInt() else 0
                        StatRow(p.displayName, "${formatDuration(ms)} · $share%")
                    }
                }
                Secondary("Time is everything in the app, not only Reels or Shorts.")
            }
        }

        // ---- goals
        ScrollivoCard(onClick = onOpenGoals) {
            SectionTitle("Goals")
            if (!settings.timeGoalEnabled && !settings.countGoalEnabled) Secondary("No goals set. Tap to add one.")
            if (settings.timeGoalEnabled) {
                StatRow("Daily time", "${formatDuration(used)} / ${formatLimit(settings.timeLimitMin)}")
                LimeProgressBar(if (limitMs > 0) used.toFloat() / limitMs else 0f)
            }
            if (settings.countGoalEnabled) {
                val total = counts.values.sum()
                StatRow("Short videos", "$total / ${settings.countGoal}")
                LimeProgressBar(if (settings.countGoal > 0) total.toFloat() / settings.countGoal else 0f)
            }
        }

        // ---- brain
        ScrollivoCard(onClick = onOpenBrain) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ScrollivoImage("brain_sleeping", Modifier.size(64.dp), "Scrollivo Brain")
                Column {
                    Text("Level 1 · Awareness", color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
                    Secondary("XP and rewards are coming in a later update.")
                }
            }
        }

        insight?.let { ScrollivoCard { Secondary("Today's insight"); Text(it, color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold) } }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}
