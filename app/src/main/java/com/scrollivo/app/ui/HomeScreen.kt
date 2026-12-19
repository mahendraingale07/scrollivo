package com.scrollivo.app.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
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
import com.scrollivo.app.ui.theme.usage.UsageColorScheme
import java.time.LocalTime

/**
 * Scrollivo Home screen — premium dark homepage redesign.
 *
 * Sections (in order):
 *   1. Header — logo, brand name, tagline, settings icon
 *   2. Greeting — time-aware greeting + subtitle with vertical accent line
 *   3. Hero card — circular progress, short video count, daily target, status
 *   4. Platform activity — five platform tiles with real counts
 *   5. Daily target — screen-time target vs consumed with circular progress
 *   6. Today's insight — compact intelligent insight from real data
 *   7. Bottom navigation — preserved from ScrollivoNav (Home, Insights, Brain, Goals, Profile)
 *
 * All statistics are derived from real ViewModel state (Room database flows).
 * No hardcoded dashboard values. Notification icon omitted — no notification functionality exists.
 */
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

    val greeting = when {
        LocalTime.now().hour < 12 -> "Good morning"
        LocalTime.now().hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }

    val totalCount = counts.values.sum()
    val countGoal = if (settings.countGoal > 0) settings.countGoal else 150
    val countProgress = totalCount.toFloat() / countGoal
    val videoUsage = UsageThemeProvider.videoUsageLevel(totalCount, settings.countGoal, settings.countGoalEnabled)

    val usedMs = summary?.totalMs ?: 0L
    val targetMin = settings.timeLimitMin
    val targetMs = targetMin * 60_000L
    val timeProgress = if (targetMs > 0) usedMs.toFloat() / targetMs else 0f
    val remainingMs = (targetMs - usedMs).coerceAtLeast(0)
    val screenTimeUsage = UsageThemeProvider.screenTimeUsageLevel(usedMs, targetMin, settings.timeGoalEnabled)

    ScreenScaffold {
        // ---- Header
        TabHeader("Scrollivo", subtitle = "Track. Understand. Take Control.") {
            IconButton(onClick = onOpenProfile) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = Sc.TextSecondary)
            }
        }

        // ---- Greeting
        GreetingSection(greeting = greeting)

        // ---- Short Videos Today Hero Card
        ShortVideosHeroCard(
            totalCount = totalCount,
            countGoal = countGoal,
            countProgress = countProgress,
            videoUsage = videoUsage,
            counterOn = counterOn,
            hasAccess = hasAccess,
            ctx = ctx
        )

        // ---- Platform Activity (hidden until the counter permission is granted)
        if (counterOn) {
            PlatformActivitySection(
                counts = counts,
                totalCount = totalCount,
                accentColor = videoUsage.accent
            )
        }

        // ---- Daily Target / Screen Time
        DailyTargetCard(
            targetMin = targetMin,
            usedMs = usedMs,
            timeProgress = timeProgress,
            remainingMs = remainingMs,
            screenTimeUsage = screenTimeUsage
        )

        // ---- Today's Insight
        insight?.let { TodayInsightCard(text = it, onOpenBrain = onOpenBrain) }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 4.dp)) }

        Spacer(Modifier.height(16.dp))
    }
}

/** Header: Scrollivo logo + brand name + tagline + settings icon. */
@Composable
private fun HomeHeader(onOpenProfile: () -> Unit) {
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
}

/** Greeting: time-aware greeting + subtitle with vertical accent line. */
@Composable
private fun GreetingSection(greeting: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(36.dp).background(Sc.Lime, RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
            Secondary("Make today intentional.")
        }
    }
}

/**
 * Hero card: circular progress + short video count + daily target + status.
 *
 * Layout mirrors the reference: ring on the left with count + label,
 * target + percentage + status pill on the right. No horizontal progress bar.
 */
@Composable
private fun ShortVideosHeroCard(
    totalCount: Int,
    countGoal: Int,
    countProgress: Float,
    videoUsage: UsageColorScheme,
    counterOn: Boolean,
    hasAccess: Boolean,
    ctx: android.content.Context
) {
    ScrollivoCard {
        Column {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: ring + count + label
                Column(
                    modifier = Modifier.width(120.dp).height(120.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ProgressRing(
                        progress = if (counterOn) countProgress else 0f,
                        size = 120.dp,
                        stroke = 10.2.dp,
                        color = videoUsage.accent
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (counterOn) totalCount.toString() else "—",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                fontSize = 40.sp,
                                color = if (counterOn) videoUsage.accent else Sc.TextSecondary
                            )
                            Text("Short Videos", style = MaterialTheme.typography.labelSmall, color = Sc.TextSecondary)
                            Text("Today", style = MaterialTheme.typography.labelSmall, color = Sc.TextSecondary)
                        }
                    }
                }

                Spacer(Modifier.width(20.dp))

                // Right: target + percentage + status
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Target:", style = MaterialTheme.typography.labelMedium, color = Sc.TextSecondary)
                        Text("$countGoal videos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
                    }
                    if (counterOn) {
                        Text("${(countProgress * 100).toInt()}%", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = videoUsage.accent)
                    } else {
                        Text("Counter unavailable", style = MaterialTheme.typography.bodyMedium, color = Sc.TextSecondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    if (counterOn && !videoUsage.isNeutral && videoUsage.statusMessage.isNotEmpty()) {
                        Box(
                            Modifier.clip(RoundedCornerShape(10.dp)).background(videoUsage.accent.copy(alpha = 0.14f))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, null, Modifier.size(12.dp), tint = videoUsage.accent)
                                Text(videoUsage.statusMessage, style = MaterialTheme.typography.labelSmall, color = videoUsage.accent, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            if (!counterOn) {
                Spacer(Modifier.height(14.dp))
                SecondaryButton("Set up counter") { openSettings(ctx, Settings.ACTION_ACCESSIBILITY_SETTINGS) }
            }
            if (!hasAccess) {
                Spacer(Modifier.height(8.dp))
                SecondaryButton("Enable usage access") {
                    ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
    }
}

/**
 * Platform activity: five platform tiles with real counts from the database.
 * The platform with the highest non-zero count is subtly highlighted using the accent color from UsageThemeProvider.
 */
@Composable
private fun PlatformActivitySection(
    counts: Map<Platform, Int>,
    totalCount: Int,
    accentColor: Color
) {
    ScrollivoCard {
        Column {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("Platform Activity")
                }
                Text("Total: $totalCount videos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = Sc.TextSecondary)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = Sc.TextSecondary)
            }

            Spacer(Modifier.height(16.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val topCount = Platform.entries.mapNotNull { counts[it] }.maxOrNull() ?: 0
                Platform.entries.forEach { p ->
                    val count = counts[p] ?: 0
                    val isActive = count > 0 && count == topCount
                    PlatformTile(
                        platform = p,
                        count = count,
                        isActive = isActive,
                        accentColor = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformTile(
    platform: Platform,
    count: Int,
    isActive: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val logo = platformLogo(platform)

    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isActive) accentColor.copy(alpha = 0.10f) else Sc.SurfaceHigh)
            .border(if (isActive) 1.5.dp else 1.dp, if (isActive) accentColor else Sc.Outline, RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Image(
            painterResource(logo),
            contentDescription = platform.displayName,
            modifier = Modifier.size(28.dp)
        )
        Text(
            count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (isActive) accentColor else Sc.TextPrimary
        )
        Text(
            platform.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = Sc.TextSecondary,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

/**
 * Daily target: screen-time target vs consumed with circular progress ring.
 *
 * Layout mirrors the reference: target details on the left, ring on the right.
 */
@Composable
private fun DailyTargetCard(
    targetMin: Int,
    usedMs: Long,
    timeProgress: Float,
    remainingMs: Long,
    screenTimeUsage: UsageColorScheme
) {
    ScrollivoCard {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: target details - enlarged ~20%
            Column {
                Text("Daily Target", style = MaterialTheme.typography.titleSmall, color = Sc.TextSecondary)
                Text(formatLimit(targetMin), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Sc.TextPrimary)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        if (usedMs > targetMin * 60_000L) "${formatDuration(usedMs - targetMin * 60_000L)} over target" else "${formatDuration(remainingMs)} left",
                        color = screenTimeUsage.accent,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            VerticalDivider(Modifier.fillMaxHeight(), color = Sc.Outline)

            Spacer(Modifier.weight(1f))

            // Right: circular progress ring - enlarged to 120dp to match hero ring
            Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
                ProgressRing(
                    progress = timeProgress,
                    size = 120.dp,
                    stroke = 9.dp,
                    color = screenTimeUsage.accent
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            formatDuration(usedMs),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = Sc.TextPrimary
                        )
                        Text("Screen time", style = MaterialTheme.typography.labelSmall, color = Sc.TextSecondary)
                    }
                }
            }
        }
    }
}

/** Today's insight card: compact intelligent insight derived from real usage data. */
@Composable
private fun TodayInsightCard(text: String, onOpenBrain: () -> Unit) {
    ScrollivoCard(onClick = onOpenBrain) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Sc.Lime.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Info, null, Modifier.size(24.dp), tint = Sc.Lime)
            }
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text("Today's Insight", style = MaterialTheme.typography.labelMedium, color = Sc.Lime, fontWeight = FontWeight.SemiBold)
                Text(text, style = MaterialTheme.typography.bodyMedium, color = Sc.TextPrimary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp), tint = Sc.TextSecondary)
        }
    }
}

private fun platformLogo(platform: Platform): Int = when (platform) {
    Platform.INSTAGRAM -> R.drawable.ic_instagram
    Platform.YOUTUBE -> R.drawable.ic_youtube
    Platform.TIKTOK -> R.drawable.ic_tiktok
    Platform.SNAPCHAT -> R.drawable.ic_snapchat
    Platform.FACEBOOK -> R.drawable.ic_facebook
}