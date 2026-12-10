package com.scrollivo.app.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

@Composable
fun OnboardingScreen(vm: MainViewModel, onFinished: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    val usage by vm.hasUsageAccess.collectAsStateWithLifecycle()
    val counter by vm.counterEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current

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
                3 -> GoalsStep(vm)
                else -> CompletionStep(vm, onFinished)
            }
        }

        Spacer(modifier = Modifier.height(OnboardingSpec.InnerSpacing))

        // Bottom navigation buttons - pinned to bottom, respecting system insets
        if (step != LAST_STEP) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PrimaryButton(
                    text = if (step == 0) "Get started" else "Continue",
                    onClick = { step++ }
                )
                if (step == 2 || step == 3) {
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(onClick = { step++ }) { Text("Skip for now") }
                }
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

/** Step 3: Daily Goals — 4-card selection grids for count and time, summary, Continue button. */
@Composable
private fun GoalsStep(vm: MainViewModel) {
    // Selection state: index into presets (null = no selection yet), defaults to preset indices
    var countSelection by remember { mutableStateOf<Int?>(null) }
    var timeSelection by remember { mutableStateOf<Int?>(null) }

    // Sync initial state from settings on first composition
    // Default: 100 videos (index 1) and 2 hours (index 2)
    if (countSelection == null) {
        countSelection = DEFAULT_COUNT_SELECTION
    }
    if (timeSelection == null) {
        timeSelection = DEFAULT_TIME_SELECTION
    }

    OnboardingHeader(
        title = "Set your daily goals",
        body = "Choose limits that work for you."
    )

    Spacer(modifier = Modifier.height(16.dp))

    Text("Daily short-video count", style = MaterialTheme.typography.titleSmall, color = Sc.TextSecondary)
    // Count presets row - 4 equal-width cards
    WrapRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
        countLimitPresets.forEachIndexed { index, count ->
            SelectionChip(
                label = "${count} videos",
                // Selected if this preset is the current selection
                selected = countSelection == index,
                onClick = {
                    // Select this preset
                    countSelection = index
                    vm.update { it.copy(countGoal = count, countGoalEnabled = true) }
                }
            )
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    Text("Daily app time", style = MaterialTheme.typography.titleSmall, color = Sc.TextSecondary)
    // Time presets row - 4 equal-width cards
    WrapRow(horizontalSpacing = 8.dp, verticalSpacing = 8.dp) {
        timeLimitPresets.forEachIndexed { index, (minutes, label) ->
            SelectionChip(
                label = label,
                selected = timeSelection == index,
                onClick = {
                    timeSelection = index
                    vm.update { it.copy(timeLimitMin = minutes, timeGoalEnabled = true) }
                }
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Summary card with target icon displaying exact selected values
    OnboardingCard {
        val countSel = countSelection
        val timeSel = timeSelection

        val countLabel: String
        val timeLabel: String

        if (countSel != null) {
            countLabel = "${countLimitPresets[countSel]} videos"
        } else {
            countLabel = "0 videos"
        }

        if (timeSel != null) {
            timeLabel = timeLimitPresets[timeSel].second
        } else {
            timeLabel = "0m"
        }

        // Display the selected values
        Text(
            text = "Your daily goals",
            style = MaterialTheme.typography.titleMedium,
            color = Sc.Lime,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "$countLabel · $timeLabel",
            style = MaterialTheme.typography.bodyMedium,
            color = Sc.TextPrimary,
            fontWeight = FontWeight.Normal
        )
        Secondary("We'll show a progress indicator when you reach these limits.")
    }
}

/** Step 4: Completion — header first, then content illustration, bottom action pinned. */
@Composable
private fun CompletionStep(vm: MainViewModel, onFinished: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        OnboardingHeader(
            title = "You're all set!",
            body = "Your Scrollivo is ready. Start your intentional scrolling journey today."
        )
        Spacer(modifier = Modifier.height(12.dp))
        CheckIllustration()
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Thanks for setting up Scrollivo!",
            style = MaterialTheme.typography.titleMedium,
            color = Sc.TextPrimary
        )
        // PrimaryButton pinned at bottom with fillMaxWidth
        PrimaryButton(
            text = "Go to Home",
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                vm.update { it.copy(onboardingDone = true) }
                onFinished()
            }
        )
    }
}