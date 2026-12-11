package com.scrollivo.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scrollivo.app.engine.CountLimitProgress
import com.scrollivo.app.engine.CountLimitState
import com.scrollivo.app.engine.FocusDayStatus
import com.scrollivo.app.engine.FocusStreak
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun DailyConsumptionCard(
    progress: CountLimitProgress,
    counterEnabled: Boolean,
    onSetupCounter: () -> Unit,
    onSetDailyLimit: () -> Unit = onSetupCounter
) {
    val color = when (progress.state) {
        CountLimitState.ON_TRACK, CountLimitState.INFORMATIONAL, CountLimitState.DISABLED -> Sc.Lime
        CountLimitState.APPROACHING, CountLimitState.NEAR_LIMIT -> Sc.Warning
        CountLimitState.REACHED, CountLimitState.EXCEEDED -> Sc.Critical
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress.fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "daily count goal progress"
    )

    ScrollivoCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            SectionTitle("Short videos today")
            Tag("Estimated")
        }
        when {
            !counterEnabled -> {
                Secondary("Turn on the optional counter to see today's estimated count and goal progress.")
                SecondaryButton("Set up counter", onClick = onSetupCounter)
            }
            progress.state == CountLimitState.DISABLED -> {
                Secondary("Your estimated count is ${progress.count}. Set a daily limit to see your progress.")
                SecondaryButton("Set a daily limit", onClick = onSetDailyLimit)
            }
            else -> {
                Box(
                    Modifier.fillMaxWidth().semantics {
                        contentDescription = "Estimated short-video count ${progress.count} of daily limit ${progress.limit}, ${progress.percentage} percent."
                    },
                    contentAlignment = Alignment.Center
                ) {
                    ProgressRing(animatedProgress, 190.dp, color = color) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Secondary("Estimated")
                            Text(
                                "${progress.count} / ${progress.limit}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Sc.TextPrimary
                            )
                            Secondary("daily limit")
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${progress.percentage}% used", color = color, fontWeight = FontWeight.SemiBold)
                    Secondary("${progress.remaining} videos remaining")
                }
                Text(
                    when (progress.state) {
                        CountLimitState.ON_TRACK -> "You're on track."
                        CountLimitState.INFORMATIONAL -> "You're making steady progress."
                        CountLimitState.APPROACHING -> "You're approaching your daily limit."
                        CountLimitState.NEAR_LIMIT -> "You're close to your daily limit."
                        CountLimitState.REACHED -> "You've reached your daily limit."
                        CountLimitState.EXCEEDED -> "You're over today's limit by ${progress.exceededBy}."
                        CountLimitState.DISABLED -> ""
                    },
                    color = color,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (progress.state == CountLimitState.REACHED || progress.state == CountLimitState.EXCEEDED) {
                    Secondary("Take a moment to review today's progress. Blocking is not enabled in this version.")
                }
            }
        }
    }
}

@Composable
fun FocusStreakCard(
    streak: FocusStreak?,
    todayProgress: CountLimitProgress,
    modifier: Modifier = Modifier
) {
    ScrollivoCard(modifier = modifier) {
        SectionTitle("Focus streak")
        if (streak == null) {
            Secondary("Set a daily estimated short-video limit to calculate your focus streak.")
        } else {
            if (streak.completedDays == 0) {
                val message = when (todayProgress.state) {
                    CountLimitState.REACHED -> "You've reached today's limit. Tomorrow is a fresh start."
                    CountLimitState.EXCEEDED -> "Today didn't go as planned. Tomorrow is a fresh start."
                    else -> "Your first completed focus day starts today."
                }
                Text(message, color = Sc.TextPrimary, fontWeight = FontWeight.SemiBold)
            } else {
                Text(
                    "${streak.completedDays}-day estimated streak",
                    color = Sc.Lime,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            streak.nextMilestone?.let { milestone ->
                val days = milestone - streak.completedDays
                Secondary("${days} ${if (days == 1) "day" else "days"} to reach the ${milestone}-day milestone.")
                LimeProgressBar(streak.progressToNextMilestone)
            } ?: Secondary("You've reached the 100-day milestone.")

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                streak.week.forEach { (date, status) ->
                    val dayColor = when (status) {
                        FocusDayStatus.FOCUSED -> Sc.Lime
                        FocusDayStatus.OVER_LIMIT -> Sc.Critical
                        FocusDayStatus.TODAY -> Sc.Warning
                        FocusDayStatus.UNKNOWN -> Sc.Track
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                            color = Sc.TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Box(
                            Modifier.size(28.dp)
                                .clip(CircleShape)
                                .background(if (status == FocusDayStatus.TODAY || status == FocusDayStatus.UNKNOWN) Sc.SurfaceHigh else dayColor)
                                .then(if (status == FocusDayStatus.TODAY) Modifier.border(1.dp, Sc.Warning, CircleShape) else Modifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                date.dayOfMonth.toString(),
                                color = if (status == FocusDayStatus.FOCUSED) Sc.Black else Sc.TextPrimary,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(Sc.Lime, "Within limit")
                LegendDot(Sc.Critical, "Over limit")
                LegendDot(Sc.Track, "No recorded count")
            }
            Secondary(
                when (todayProgress.state) {
                    CountLimitState.REACHED -> "Today's estimate has reached the limit. The previous streak uses completed days; today is finalized after it ends."
                    CountLimitState.EXCEEDED -> "Today's estimate is over the limit. The previous streak uses completed days; today is finalized after it ends."
                    else -> "Today is still in progress; its result is not added to the streak until the day is complete."
                }
            )
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Text(label, color = Sc.TextSecondary, style = MaterialTheme.typography.labelSmall)
    }
}
