package com.scrollivo.app.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollivo.app.data.SettingsState

private const val LAST_STEP = 4

// Short-video count presets (first group) - no Custom in onboarding
private val countLimitPresets = listOf(50, 100, 200, 300)
// App time presets (second group) - no Custom in onboarding
private val timeLimitPresets = listOf(30 to "30 min", 60 to "1 hour", 120 to "2 hours", 180 to "3 hours")

// Default selection: 100 videos (index 1) and 2 hours (index 2)
private const val DEFAULT_COUNT_SELECTION = 1
private const val DEFAULT_TIME_SELECTION = 2

/** Seeds the count selection from saved settings; the 100-video default applies only when no valid saved selection exists. */
private fun seedCountSelection(s: SettingsState): Int {
    if (!s.countGoalEnabled) return DEFAULT_COUNT_SELECTION
    val idx = countLimitPresets.indexOf(s.countGoal)
    return if (idx >= 0) idx else DEFAULT_COUNT_SELECTION
}

/** Seeds the time selection from saved settings; the 2-hour default applies only when no valid saved selection exists. */
private fun seedTimeSelection(s: SettingsState): Int {
    if (!s.timeGoalEnabled) return DEFAULT_TIME_SELECTION
    val idx = timeLimitPresets.indexOfFirst { it.first == s.timeLimitMin }
    return if (idx >= 0) idx else DEFAULT_TIME_SELECTION
}

@Composable
fun OnboardingScreen(vm: MainViewModel, onFinished: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val usage by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val counter by vm.counterEnabled.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Daily-goal selections (step 3): seeded from saved settings so reopening onboarding
    // never overwrites a valid saved choice; defaults apply only when no valid selection exists.
    var countSelection by remember { mutableIntStateOf(seedCountSelection(settings)) }
    var timeSelection by remember { mutableIntStateOf(seedTimeSelection(settings)) }

    val onCountSelect: (Int) -> Unit = { idx ->
        countSelection = idx
        vm.update { it.copy(countGoal = countLimitPresets[idx], countGoalEnabled = true) }
    }
    val onTimeSelect: (Int) -> Unit = { idx ->
        timeSelection = idx
        vm.update { it.copy(timeLimitMin = timeLimitPresets[idx].first, timeGoalEnabled = true) }
    }
    val onGoalsContinue: () -> Unit = {
        // Persist the displayed selections (covers the untouched-defaults case) then advance.
        vm.update {
            it.copy(
                countGoal = countLimitPresets[countSelection],
                countGoalEnabled = true,
                timeLimitMin = timeLimitPresets[timeSelection].first,
                timeGoalEnabled = true
            )
        }
        step++
    }

    // Scroll state for all steps - content area is independently scrollable
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Sc.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = OnboardingSpec.Margin, vertical = OnboardingSpec.Margin)
    ) {
        // Step content area: scrollable with proper content padding so bottom Row doesn't clip
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(vertical = 24.dp)
        ) {
            when (step) {
                0 -> WelcomeStep()
                1 -> PrivacyStep()
                2 -> PermissionsStep(usage, counter, context)
                3 -> GoalsStep(countSelection, timeSelection, onCountSelect, onTimeSelect)
                else -> CompletionStep()
            }
        }

        Spacer(modifier = Modifier.height(OnboardingSpec.InnerSpacing))

        // Bottom navigation buttons - pinned to bottom, respecting system insets.
        // Steps 0-1 keep their original layout; steps 2-4 use full-width pinned actions
        // with Skip below Continue (never beside it, so Continue stays full width).
        when (step) {
            2 -> Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrimaryButton(text = "Continue", onClick = { step++ })
                TextButton(onClick = { step++ }) { Text("Skip for now") }
            }
            3 -> Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrimaryButton(text = "Continue", onClick = onGoalsContinue)
                TextButton(onClick = { step++ }) { Text("Skip for now") }
            }
            LAST_STEP -> PrimaryButton(
                text = "Go to Home",
                onClick = {
                    vm.update { it.copy(onboardingDone = true) }
                    onFinished()
                }
            )
            else -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PrimaryButton(
                    text = if (step == 0) "Get started" else "Continue",
                    onClick = { step++ }
                )
            }
        }
    }
}

/** Step 0: Welcome — premium phone illustration with abstract video feed. */
@Composable
private fun WelcomeStep() {
    OnboardingHeader(
        title = "Understand your scroll.",
        body = "A smarter way to track and improve your scrolling habits. Private and on your device."
    )
    Spacer(modifier = Modifier.height(32.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        PhoneIllustration()
    }
}

/** Step 1: Privacy — accurate privacy statements. */
@Composable
private fun PrivacyStep() {
    OnboardingHeader(
        title = "Your privacy matters",
        body = "Scrollivo is built with privacy as a core principle. All data stays on your device."
    )

    Spacer(modifier = Modifier.height(8.dp))

    OnboardingCard {
        OnboardingSectionHeading("What we track")
        Secondary("App open times when Instagram, YouTube, TikTok, Snapchat and Facebook are open, plus optional estimated short-video counts.")
    }

    OnboardingCard {
        OnboardingSectionHeading("What we don't track")
        Secondary("No messages, comments, videos, screen recordings, passwords or location.")
    }

    OnboardingCard {
        OnboardingSectionHeading("Your data")
        Secondary("Stored locally. Optional Premium Gmail backup available. Scrollivo has free advertisements to support development.")
    }
}

/** Step 2: Permissions — Usage Access required, Short-video counter optional. */
@Composable
private fun PermissionsStep(usage: Boolean, counter: Boolean, context: Context) {
    OnboardingHeader(
        title = "Enable permissions",
        body = "Scrollivo needs these to accurately measure your time spent on social feeds."
    )

    Spacer(modifier = Modifier.height(8.dp))

    // Card 1: Usage Access (required)
    OnboardingCard {
        StatusIndicator("Usage Access (required)", usage)
        Secondary("Lets Scrollivo see which app is open and for how long, so it can measure your time.")
        if (!usage) {
            SecondaryButton("Open Usage Access settings", onClick = {
                openSettings(context, Settings.ACTION_USAGE_ACCESS_SETTINGS)
            })
        } else {
            // When enabled, show green indicator text instead of button
            Text(
                text = "Enabled",
                color = Sc.Lime,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }

    // Card 2: Short-video counter (optional)
    OnboardingCard {
        StatusIndicator("Short-video counter (optional)", counter)
        Secondary("Detects supported short-video feeds to show a floating counter. Counts are estimates; the feature is experimental.")
        if (!counter) {
            SecondaryButton("Open Accessibility settings", onClick = {
                openSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
            })
        } else {
            // When enabled, show green indicator text instead of button
            Text(
                text = "Enabled",
                color = Sc.Lime,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

/** Step 3: Daily Goals — four-option selection grids for count and time with a live summary. */
@Composable
private fun GoalsStep(
    countSelection: Int,
    timeSelection: Int,
    onCountSelect: (Int) -> Unit,
    onTimeSelect: (Int) -> Unit
) {
    OnboardingHeader(
        title = "Set your daily goals",
        body = "Choose limits that work for you."
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text("Daily short-video count", style = MaterialTheme.typography.titleSmall, color = Sc.TextSecondary)
    Spacer(modifier = Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            countLimitPresets.take(2).forEachIndexed { index, count ->
                GoalOptionCard(
                    label = "${count} videos",
                    selected = countSelection == index,
                    modifier = Modifier.weight(1f),
                    onClick = { onCountSelect(index) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            countLimitPresets.drop(2).forEachIndexed { offset, count ->
                val index = offset + 2
                GoalOptionCard(
                    label = "${count} videos",
                    selected = countSelection == index,
                    modifier = Modifier.weight(1f),
                    onClick = { onCountSelect(index) }
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    Text("Daily app time", style = MaterialTheme.typography.titleSmall, color = Sc.TextSecondary)
    Spacer(modifier = Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            timeLimitPresets.take(2).forEachIndexed { index, (_, label) ->
                GoalOptionCard(
                    label = label,
                    selected = timeSelection == index,
                    modifier = Modifier.weight(1f),
                    onClick = { onTimeSelect(index) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            timeLimitPresets.drop(2).forEachIndexed { offset, (_, label) ->
                val index = offset + 2
                GoalOptionCard(
                    label = label,
                    selected = timeSelection == index,
                    modifier = Modifier.weight(1f),
                    onClick = { onTimeSelect(index) }
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Summary card showing the exact selected values; updates live as selections change.
    OnboardingCard {
        Text(
            text = "Your daily goals",
            style = MaterialTheme.typography.titleMedium,
            color = Sc.Lime,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${countLimitPresets[countSelection]} videos · ${timeLimitPresets[timeSelection].second}",
            style = MaterialTheme.typography.bodyMedium,
            color = Sc.TextPrimary
        )
        Secondary("We'll show a progress indicator when you reach these limits.")
    }
}

/** One selectable option card in a daily-goals grid. Selected: lime fill, black text. */
@Composable
private fun GoalOptionCard(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier = modifier
        .height(56.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(if (selected) Sc.Lime else Color(0xFF1B1B1B))
        .border(BorderStroke(1.dp, if (selected) Sc.Lime else Sc.Track), RoundedCornerShape(16.dp))
        .clickable(onClick = onClick),
    contentAlignment = Alignment.Center
) {
    Text(
        text = label,
        color = if (selected) Sc.Black else Sc.TextPrimary,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
    )
}

/** Step 4: Completion — header, illustration and thanks; the single "Go to Home" button lives in the pinned bottom action container. */
@Composable
private fun CompletionStep() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        OnboardingHeader(
            title = "You're all set!",
            body = "Your Scrollivo is ready. Start your intentional scrolling journey today."
        )
        Spacer(modifier = Modifier.height(12.dp))
        CheckIllustration()
        Text(
            text = "Thanks for setting up Scrollivo!",
            style = MaterialTheme.typography.titleMedium,
            color = Sc.TextPrimary
        )
    }
}