package com.scrollivo.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.R
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.ui.theme.usage.UsageThemeProvider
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
    val ctx = LocalContext.current

    val greeting = LocalTime.now().hour.let { if (it < 12) "Good morning" else if (it < 17) "Good afternoon" else "Good evening" }

    ScreenScaffold {
        // ---- Header
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LogoMark(40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Scrollivo", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
                Text("Track. Understand. Take Control.", style = MaterialTheme.typography.labelSmall, color = Sc.TextSecondary)
            }
            IconButton(onClick = onOpenProfile) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Sc.TextSecondary)
            }
        }

        // ---- Greeting
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(3.dp).height(36.dp).background(Sc.Lime, RoundedCornerShape(2.dp)))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
                Secondary("Make today intentional.")
            }
        }

        // ---- Short Videos Today Hero Card
        val totalCount = counts.values.sum()
        val countGoal = if (settings.countGoal > 0) settings.countGoal else 150
        val countProgress = totalCount.toFloat() / countGoal

        val videoUsage = UsageThemeProvider.videoUsageLevel(totalCount, settings.countGoal, settings.countGoalEnabled)

        ScrollivoCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(videoUsage.accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp), tint = videoUsage.accent)
                    }
                    Text("Short videos today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Sc.TextPrimary)
                }
                EstimatedBadge()
            }

            Spacer(Modifier.height(6.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(totalCount.toString(), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = videoUsage.accent)
                        Text("videos\nwatched", style = MaterialTheme.typography.bodyMedium, color = Sc.TextPrimary, lineHeight = 18.sp, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(Sc.Track)) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(countProgress.coerceIn(0f, 1f)).background(videoUsage.accent))
                        }
                        Text("${(countProgress * 100).toInt()}%", color = Sc.TextPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Secondary("$totalCount of $countGoal videos")
                        if (!videoUsage.isNeutral && videoUsage.statusMessage.isNotEmpty()) {
                            Text(videoUsage.statusMessage, style = MaterialTheme.typography.labelSmall, color = videoUsage.accent, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            if (!counterOn) {
                SecondaryButton("Set up counter") { onOpenProfile() }
            }
            if (!hasAccess) {
                SecondaryButton("Enable usage access") {
                    ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }

        // ---- Platform Counters Row (only once counter + usage access are granted)
        if (hasAccess && counterOn) {
            ScrollivoCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Platform counters")
                    EstimatedBadge()
                }
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Platform.entries.forEach { p ->
                        PlatformTile(p, counts[p] ?: 0, Modifier.weight(1f))
                    }
                }
            }
        }

        // ---- Daily Target / Screen Time Card
        val usedMs = summary?.totalMs ?: 0L
        val targetMin = settings.timeLimitMin
        val targetMs = targetMin * 60_000L
        val timeProgress = if (targetMs > 0) usedMs.toFloat() / targetMs else 0f
        val remainingMs = (targetMs - usedMs).coerceAtLeast(0)
        val overMs = (usedMs - targetMs).coerceAtLeast(0)
        val screenTimeUsage = UsageThemeProvider.screenTimeUsageLevel(usedMs, targetMin, settings.timeGoalEnabled)

        ScrollivoCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: screen-time ring with fixed space and centred text
                Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                    ProgressRing(
                        timeProgress,
                        104.dp,
                        stroke = 11.9.dp,
                        color = screenTimeUsage.accent
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                formatDuration(usedMs),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = Sc.TextPrimary
                            )
                            Text(
                                "Screen time",
                                style = MaterialTheme.typography.labelSmall,
                                color = Sc.TextSecondary
                            )
                        }
                    }
                }

                // Right: target details, flexible width
                Column(Modifier.weight(1f)) {
                    Text("Daily target", style = MaterialTheme.typography.labelMedium, color = Sc.TextSecondary)
                    Text(formatLimit(targetMin), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (overMs > 0) "${formatDuration(overMs)} over target" else "${formatDuration(remainingMs)} left",
                            color = screenTimeUsage.accent,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Screen time across tracked apps", style = MaterialTheme.typography.labelSmall, color = Sc.TextSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Platform.entries.forEach { p ->
                            Image(painterResource(platformLogo(p)), contentDescription = p.displayName, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // ---- Today's Insight Card
        insight?.let { text ->
            ScrollivoCard(onClick = onOpenBrain) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Sc.Lime.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Info, null, modifier = Modifier.size(24.dp), tint = Sc.Lime)
                    }
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Today's insight", style = MaterialTheme.typography.labelMedium, color = Sc.TextSecondary)
                        Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Sc.TextPrimary)
                    }
                    Icon(Icons.Default.ArrowForward, null, tint = Sc.TextSecondary)
                }
            }
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 4.dp)) }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun PlatformTile(platform: Platform, count: Int, modifier: Modifier = Modifier) {
    val logo = platformLogo(platform)

    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Sc.SurfaceHigh)
            .border(1.dp, Sc.Outline, RoundedCornerShape(14.dp))
            .padding(horizontal = 2.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Image(painterResource(logo), contentDescription = platform.displayName, modifier = Modifier.size(28.dp))
        Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
        Text(platform.displayName, style = MaterialTheme.typography.labelSmall, color = Sc.TextPrimary, maxLines = 1, softWrap = false, fontSize = 10.sp, modifier = Modifier.padding(bottom = 2.dp))
    }
}

private fun platformLogo(platform: Platform): Int = when (platform) {
    Platform.INSTAGRAM -> R.drawable.ic_instagram
    Platform.YOUTUBE -> R.drawable.ic_youtube
    Platform.TIKTOK -> R.drawable.ic_tiktok
    Platform.SNAPCHAT -> R.drawable.ic_snapchat
    Platform.FACEBOOK -> R.drawable.ic_facebook
}