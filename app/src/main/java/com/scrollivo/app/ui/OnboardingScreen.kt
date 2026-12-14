package com.scrollivo.app.ui

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    // Daily-goal selections (step 1): seeded from saved settings so reopening onboarding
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

    // Scroll state for all steps - content area is independently scrollable
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Sc.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = OnboardingSpec.Margin, vertical = 12.dp)
    ) {
        // Step content area: scrollable with proper content padding so bottom Row doesn't clip
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(vertical = 12.dp)
        ) {
            when (step) {
                0 -> WelcomeStep()
                1 -> DailyGoalsStep(countSelection, timeSelection, onCountSelect, onTimeSelect)
                2 -> UsageAccessStep(usage)
                3 -> ShortVideoCounterStep(counter)
                else -> CompletionStep()
            }
        }

        Spacer(modifier = Modifier.height(OnboardingSpec.InnerSpacing))

        // Bottom navigation buttons - pinned to bottom, respecting system insets.
        // Steps 0-1 keep their original layout; steps 2-4 use full-width pinned actions
        // with Skip below Continue (never beside it, so Continue stays full width).
        when (step) {
            0 -> Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PrimaryButton(
                    text = "Get started",
                    onClick = { step++ }
                )
            }
            1 -> Column(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PrimaryButton(text = "Continue", onClick = { step++ })
            }
            2 -> {
                PrimaryButton(
                    text = if (usage) "Continue" else "Allow Usage Access",
                    onClick = {
                        if (usage) {
                            step++
                        } else {
                            vm.refresh()
                            openSettings(context, Settings.ACTION_USAGE_ACCESS_SETTINGS)
                        }
                    }
                )
            }
            3 -> {
                PrimaryButton(
                    text = if (counter) "Continue" else "Open Accessibility Settings",
                    onClick = {
                        if (counter) {
                            step++
                        } else {
                            vm.refresh()
                            openSettings(context, Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        }
                    }
                )
            }
            LAST_STEP -> PrimaryButton(
                text = "Go to Home",
                onClick = {
                    vm.update {
                        it.copy(
                            onboardingDone = true,
                            countGoalEnabled = true,
                            countGoal = countLimitPresets.getOrElse(countSelection) { 100 },
                            timeGoalEnabled = true,
                            timeLimitMin = timeLimitPresets.getOrElse(timeSelection) { 120 to "" }.first
                        )
                    }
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
    Spacer(modifier = Modifier.height(8.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        WelcomeIllustration()
    }
}

/** Step 1: Daily Goals — four-option selection grids for count and time with a live summary. Count goal is enabled by default. */
@Composable
private fun DailyGoalsStep(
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
    // Count goal is always enabled by default during onboarding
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
        val summaryParts = mutableListOf<String>()
        summaryParts.add("${countLimitPresets[countSelection]} videos")
        summaryParts.add("${timeLimitPresets[timeSelection].second}")
        Text(
            text = summaryParts.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = Sc.TextPrimary
        )
        Secondary("You can change these anytime in Settings.")
    }
}

/** Step 2: Usage Access — dedicated screen with pill label, status, and settings button. */
@Composable
private fun UsageAccessStep(usage: Boolean) {
    OnboardingHeader(
        title = "PERMISSION 1 OF 2",
        body = "Allow Usage Access"
    )

    Spacer(modifier = Modifier.height(8.dp))

    OnboardingCard {
        StatusIndicator("Usage Access (required)", usage)
        Secondary("Scrollivo needs Usage Access to understand how much time you spend across supported social apps.")
        Secondary("What this enables: detects which supported app is in use; measures usage duration; calculates daily app-time statistics")
        Secondary("Your privacy: does not collect messages/passwords; does not record screen; does not upload activity to servers")
    }
}

/** Step 3: Short-video Counter — dedicated screen with status and settings button. */
@Composable
private fun ShortVideoCounterStep(counter: Boolean) {
    OnboardingHeader(
        title = "PERMISSION 2 OF 2",
        body = "Enable Short-video Counter"
    )

    Spacer(modifier = Modifier.height(8.dp))

    OnboardingCard {
        StatusIndicator("Short-video counter (optional)", counter)
        Secondary("Scrollivo needs Accessibility Service to detect supported short-video feeds and estimate how many videos you watch.")
        Secondary("What this enables: detects supported short-video feeds; shows small floating counter while you scroll; optional")
        Secondary("Important to know: video counts are estimates; detection is experimental; no screen recording; no video content intentionally collected/stored")
    }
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

/**
 * Dedicated Welcome illustration: slightly angled phone playing a short-video
 * feed, layered video cards behind it, a subtle green orbit arc behind them
 * and a compact analytics card below the phone. Sized from the window configuration so the whole Welcome
 * screen (header + illustration + pinned button) fits one viewport without
 * scrolling on any screen height.
 */
@Composable
private fun WelcomeIllustration() {
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val screenWidth = configuration.screenWidthDp.dp
    // Reserve space for status/nav insets, outer + content padding, header,
    // spacer and the pinned Get started button so nothing scrolls or clips.
    val availableHeight = (screenHeight - 452.dp).coerceIn(170.dp, 432.dp)
    val availableWidth = (screenWidth - 48.dp).coerceAtMost(348.dp)
    val widthByHeight = availableHeight * 0.80f
    val stageWidth = if (availableWidth < widthByHeight) availableWidth else widthByHeight
    val stageHeight = minOf(availableHeight, stageWidth * 1.28f)

    val numberFont = 22.sp

    Box(Modifier.size(stageWidth, stageHeight)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val phoneW = w * 0.46f
            val phoneH = phoneW * 2.04f
            val phoneCenter = Offset(w * 0.52f, h * 0.44f)
            val phoneTopLeft = Offset(phoneCenter.x - phoneW / 2f, phoneCenter.y - phoneH / 2f)
            val phoneCorner = CornerRadius(phoneW * 0.11f, phoneW * 0.11f)
            val phoneSize = Size(phoneW, phoneH)

            // Soft lime ground glow beneath the phone.
            val glowCenter = Offset(phoneCenter.x, phoneTopLeft.y + phoneH * 0.99f)
            val glowRadius = phoneW * 0.88f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Sc.Lime.copy(alpha = 0.30f),
                        Sc.Lime.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = glowCenter,
                    radius = glowRadius
                ),
                topLeft = Offset(glowCenter.x - glowRadius, glowCenter.y - glowRadius * 0.30f),
                size = Size(glowRadius * 2f, glowRadius * 0.60f)
            )
            // Soft contact shadow under the phone.
            val shadowRadius = phoneW * 0.66f
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent),
                    center = glowCenter,
                    radius = shadowRadius
                ),
                topLeft = Offset(glowCenter.x - shadowRadius, glowCenter.y - shadowRadius * 0.22f),
                size = Size(shadowRadius * 2f, shadowRadius * 0.44f)
            )

            // Green orbit accent — behind phone and cards, subtle partial arc, not crossing phone screen.
            val orbitCenter = Offset(phoneCenter.x, phoneCenter.y + phoneH * 0.12f)
            val orbitRx = phoneW * 0.72f
            val orbitRy = phoneH * 0.18f
            val orbitTopLeft = Offset(orbitCenter.x - orbitRx, orbitCenter.y - orbitRy)
            val orbitSize = Size(orbitRx * 2f, orbitRy * 2f)
            val orbitStroke = 2.4.dp.toPx()
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Sc.Lime.copy(alpha = 0.30f), Color.Transparent),
                    start = Offset(orbitCenter.x - orbitRx, orbitCenter.y),
                    end = Offset(orbitCenter.x + orbitRx, orbitCenter.y)
                ),
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = orbitTopLeft,
                size = orbitSize,
                style = Stroke(width = orbitStroke, cap = StrokeCap.Round)
            )

            // Layered short-video cards peeking out behind the phone.
            drawVideoCard(
                center = Offset(phoneCenter.x - phoneW * 0.68f, phoneCenter.y - phoneH * 0.20f),
                cardSize = Size(phoneW * 0.82f, phoneH * 0.62f),
                rotation = -5f,
                fill = Color(0xFF1F2C11),
                border = Color(0xFF4E6525),
                playColor = Color.White.copy(alpha = 0.45f)
            )
            drawVideoCard(
                center = Offset(phoneCenter.x - phoneW * 0.60f, phoneCenter.y - phoneH * 0.10f),
                cardSize = Size(phoneW * 0.82f, phoneH * 0.62f),
                rotation = -2f,
                fill = Color(0xFF283A19),
                border = Color(0xFF5F7A2E),
                playColor = Color.White.copy(alpha = 0.70f)
            )
            val rightCardW = phoneW * 0.72f
            val rightCardCenterX = minOf(
                phoneCenter.x + phoneW * 0.68f,
                w - rightCardW / 2f - 6.dp.toPx()
            )
            drawVideoCard(
                center = Offset(rightCardCenterX, phoneCenter.y - phoneH * 0.20f),
                cardSize = Size(rightCardW, phoneH * 0.55f),
                rotation = 3f,
                fill = Sc.SurfaceHigh,
                border = Sc.Track,
                playColor = Color.White.copy(alpha = 0.55f)
            )

            // Phone body, slightly angled.
            rotate(-3f, phoneCenter) {
                // Side buttons on the right edge.
                drawRoundRect(
                    color = Color(0xFF2E2E2E),
                    topLeft = Offset(phoneTopLeft.x + phoneW - 1.dp.toPx(), phoneTopLeft.y + phoneH * 0.20f),
                    size = Size(3.dp.toPx(), phoneH * 0.08f),
                    cornerRadius = CornerRadius(1.5.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF2E2E2E),
                    topLeft = Offset(phoneTopLeft.x + phoneW - 1.dp.toPx(), phoneTopLeft.y + phoneH * 0.31f),
                    size = Size(3.dp.toPx(), phoneH * 0.05f),
                    cornerRadius = CornerRadius(1.5.dp.toPx())
                )

                // Body with a subtle dark gradient, then a fine outline.
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color(0xFF3B3B3B), Color(0xFF171717), Color(0xFF060606)),
                        start = phoneTopLeft,
                        end = Offset(phoneTopLeft.x + phoneW, phoneTopLeft.y + phoneH)
                    ),
                    topLeft = phoneTopLeft,
                    size = phoneSize,
                    cornerRadius = phoneCorner
                )
                drawRoundRect(
                    color = Sc.Track,
                    topLeft = phoneTopLeft,
                    size = phoneSize,
                    cornerRadius = phoneCorner,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Screen with the short-video feed.
                val inset = phoneW * 0.045f
                val screenTopLeft = Offset(phoneTopLeft.x + inset, phoneTopLeft.y + inset)
                val screenSize = Size(phoneW - inset * 2f, phoneH - inset * 2f)
                val screenPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            rect = androidx.compose.ui.geometry.Rect(screenTopLeft, screenSize),
                            cornerRadius = CornerRadius(phoneW * 0.085f, phoneW * 0.085f)
                        )
                    )
                }
                clipPath(screenPath) {
                    val sx = screenTopLeft.x
                    val sy = screenTopLeft.y
                    val sw = screenSize.width
                    val sh = screenSize.height

                    // Dusk mountain wallpaper.
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF8AA0A3), Color(0xFF46626A), Color(0xFF16262F)),
                            startY = sy,
                            endY = sy + sh
                        ),
                        topLeft = screenTopLeft,
                        size = screenSize
                    )
                    val sunCenter = Offset(sx + sw * 0.70f, sy + sh * 0.20f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFE9DDB4).copy(alpha = 0.50f),
                                Color.Transparent
                            ),
                            center = sunCenter,
                            radius = sw * 0.24f
                        ),
                        radius = sw * 0.24f,
                        center = sunCenter
                    )
                    drawCircle(
                        color = Color(0xFFEFE3BE).copy(alpha = 0.90f),
                        radius = sw * 0.055f,
                        center = sunCenter
                    )

                    val backRange = Path().apply {
                        moveTo(sx, sy + sh * 0.42f)
                        lineTo(sx + sw * 0.16f, sy + sh * 0.24f)
                        lineTo(sx + sw * 0.29f, sy + sh * 0.32f)
                        lineTo(sx + sw * 0.47f, sy + sh * 0.17f)
                        lineTo(sx + sw * 0.61f, sy + sh * 0.29f)
                        lineTo(sx + sw * 0.77f, sy + sh * 0.21f)
                        lineTo(sx + sw, sy + sh * 0.36f)
                        lineTo(sx + sw, sy + sh * 0.62f)
                        lineTo(sx, sy + sh * 0.62f)
                        close()
                    }
                    drawPath(backRange, Color(0xFF82999C).copy(alpha = 0.95f))

                    val snowA = Path().apply {
                        moveTo(sx + sw * 0.415f, sy + sh * 0.208f)
                        lineTo(sx + sw * 0.47f, sy + sh * 0.17f)
                        lineTo(sx + sw * 0.525f, sy + sh * 0.208f)
                        lineTo(sx + sw * 0.492f, sy + sh * 0.22f)
                        lineTo(sx + sw * 0.47f, sy + sh * 0.202f)
                        lineTo(sx + sw * 0.448f, sy + sh * 0.22f)
                        close()
                    }
                    drawPath(snowA, Color.White.copy(alpha = 0.85f))
                    val snowB = Path().apply {
                        moveTo(sx + sw * 0.725f, sy + sh * 0.242f)
                        lineTo(sx + sw * 0.77f, sy + sh * 0.21f)
                        lineTo(sx + sw * 0.815f, sy + sh * 0.242f)
                        lineTo(sx + sw * 0.788f, sy + sh * 0.254f)
                        lineTo(sx + sw * 0.77f, sy + sh * 0.238f)
                        lineTo(sx + sw * 0.752f, sy + sh * 0.254f)
                        close()
                    }
                    drawPath(snowB, Color.White.copy(alpha = 0.80f))

                    val midRange = Path().apply {
                        moveTo(sx, sy + sh * 0.60f)
                        lineTo(sx + sw * 0.22f, sy + sh * 0.42f)
                        lineTo(sx + sw * 0.38f, sy + sh * 0.52f)
                        lineTo(sx + sw * 0.58f, sy + sh * 0.38f)
                        lineTo(sx + sw * 0.74f, sy + sh * 0.50f)
                        lineTo(sx + sw, sy + sh * 0.44f)
                        lineTo(sx + sw, sy + sh * 0.78f)
                        lineTo(sx, sy + sh * 0.78f)
                        close()
                    }
                    drawPath(midRange, Color(0xFF36545C))

                    val frontRange = Path().apply {
                        moveTo(sx, sy + sh * 0.80f)
                        lineTo(sx + sw * 0.14f, sy + sh * 0.63f)
                        lineTo(sx + sw * 0.26f, sy + sh * 0.71f)
                        lineTo(sx + sw * 0.40f, sy + sh * 0.59f)
                        lineTo(sx + sw * 0.55f, sy + sh * 0.69f)
                        lineTo(sx + sw * 0.70f, sy + sh * 0.61f)
                        lineTo(sx + sw * 0.84f, sy + sh * 0.71f)
                        lineTo(sx + sw, sy + sh * 0.65f)
                        lineTo(sx + sw, sy + sh)
                        lineTo(sx, sy + sh)
                        close()
                    }
                    drawPath(frontRange, Color(0xFF0D1C26))

                    // Darken the lower feed so the caption area stays readable.
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.50f)),
                            startY = sy + sh * 0.60f,
                            endY = sy + sh
                        ),
                        topLeft = Offset(sx, sy + sh * 0.60f),
                        size = Size(sw, sh * 0.40f)
                    )

                    // Centre camera dot.
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.65f),
                        radius = sw * 0.022f,
                        center = Offset(sx + sw * 0.50f, sy + sh * 0.035f)
                    )

                    // Floating muted-green counter badge inside the screen.
                    val badgeW = sw * 0.32f
                    val badgeH = sw * 0.155f
                    val badgeTopLeft = Offset(sx + sw - badgeW - sw * 0.06f, sy + sh * 0.045f)
                    drawRoundRect(
                        color = Sc.Lime,
                        topLeft = badgeTopLeft,
                        size = Size(badgeW, badgeH),
                        cornerRadius = CornerRadius(badgeH * 0.35f, badgeH * 0.35f)
                    )
                    with(drawContext.canvas.nativeCanvas) {
                        val textPaint = Paint().apply {
                            color = android.graphics.Color.BLACK
                            textSize = badgeH * 0.58f
                            typeface = Typeface.DEFAULT_BOLD
                            textAlign = Paint.Align.CENTER
                            isAntiAlias = true
                        }
                        val baseline = badgeTopLeft.y + badgeH / 2f -
                            (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2f
                        drawText("127", badgeTopLeft.x + badgeW / 2f, baseline, textPaint)
                    }

                    // Right-edge action icons: like, comment, share, more.
                    val iconSizePx = sw * 0.145f
                    val iconsX = sx + sw - sw * 0.115f
                    drawHeartIcon(Offset(iconsX, sy + sh * 0.40f), iconSizePx)
                    drawCommentIcon(Offset(iconsX, sy + sh * 0.515f), iconSizePx)
                    drawShareIcon(Offset(iconsX, sy + sh * 0.63f), iconSizePx)
                    val dotsCenter = Offset(iconsX, sy + sh * 0.745f)
                    listOf(-1f, 0f, 1f).forEach { step ->
                        drawCircle(
                            color = Color.White.copy(alpha = 0.90f),
                            radius = iconSizePx * 0.07f,
                            center = Offset(dotsCenter.x, dotsCenter.y + step * iconSizePx * 0.24f)
                        )
                    }

                    // Creator row: avatar ring, handle and caption bars (no fake text).
                    val avatarCenter = Offset(sx + sw * 0.115f, sy + sh * 0.855f)
                    val avatarR = sw * 0.085f
                    drawCircle(Color(0xFF1B2A33).copy(alpha = 0.90f), avatarR, avatarCenter)
                    drawCircle(
                        color = Sc.TextPrimary.copy(alpha = 0.85f),
                        radius = avatarR,
                        center = avatarCenter,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.75f),
                        radius = avatarR * 0.32f,
                        center = Offset(avatarCenter.x, avatarCenter.y - avatarR * 0.28f)
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.75f),
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(avatarCenter.x - avatarR * 0.50f, avatarCenter.y + avatarR * 0.02f),
                        size = Size(avatarR, avatarR)
                    )
                    val textX = avatarCenter.x + avatarR + sw * 0.045f
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        topLeft = Offset(textX, avatarCenter.y - avatarR * 0.55f),
                        size = Size(sw * 0.28f, sw * 0.045f),
                        cornerRadius = CornerRadius(sw * 0.022f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.45f),
                        topLeft = Offset(textX, avatarCenter.y + avatarR * 0.18f),
                        size = Size(sw * 0.38f, sw * 0.045f),
                        cornerRadius = CornerRadius(sw * 0.022f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.50f),
                        topLeft = Offset(sx + sw * 0.06f, sy + sh * 0.925f),
                        size = Size(sw * 0.55f, sw * 0.05f),
                        cornerRadius = CornerRadius(sw * 0.025f)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.30f),
                        topLeft = Offset(sx + sw * 0.06f, sy + sh * 0.955f),
                        size = Size(sw * 0.42f, sw * 0.05f),
                        cornerRadius = CornerRadius(sw * 0.025f)
                    )
                }

                // Lime rim light along the top-left body edge.
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Sc.Lime.copy(alpha = 0.75f),
                            Sc.Lime.copy(alpha = 0.18f),
                            Color.Transparent
                        ),
                        start = phoneTopLeft,
                        end = Offset(phoneTopLeft.x + phoneW * 0.70f, phoneTopLeft.y + phoneH * 0.45f)
                    ),
                    topLeft = phoneTopLeft,
                    size = phoneSize,
                    cornerRadius = phoneCorner,
                    style = Stroke(width = 1.6.dp.toPx())
                )

                // Home indicator.
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(
                        phoneCenter.x - phoneW * 0.16f,
                        phoneTopLeft.y + phoneH - phoneW * 0.045f - 7.dp.toPx()
                    ),
                    size = Size(phoneW * 0.32f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(1.5.dp.toPx())
                )
            }

            // Faint reflection streak on the ground.
            drawRoundRect(
                color = Sc.Lime.copy(alpha = 0.20f),
                topLeft = Offset(phoneCenter.x - phoneW * 0.28f, glowCenter.y + phoneH * 0.045f),
                size = Size(phoneW * 0.56f, 3.dp.toPx()),
                cornerRadius = CornerRadius(1.5.dp.toPx())
            )
        }

        // Compact analytics card close to the lower phone with a small intentional gap.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Row(
                modifier = Modifier
                    .offset(x = stageWidth * 0.14f)
                    .padding(bottom = 10.dp)
                    .width(stageWidth * 0.72f)
                    .shadow(16.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF141712))
                    .border(1.dp, Sc.Lime.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF0E120C)).border(1.5.dp, Sc.Lime.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(Modifier.size(22.dp)) {
                        val barW = size.width / 4f
                        val gap = size.width * 0.10f
                        val baseline = size.height * 0.72f
                        var x = (size.width - (barW * 3f + gap * 2f)) / 2f
                        listOf(0.45f, 0.70f, 1f).forEach { fraction ->
                            drawRoundRect(
                                color = Sc.Lime.copy(alpha = 0.90f),
                                topLeft = Offset(x, baseline - size.height * 0.60f * fraction),
                                size = Size(barW, size.height * 0.60f * fraction),
                                cornerRadius = CornerRadius(barW / 2f)
                            )
                            x += barW + gap
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(text = "Short videos today", color = Sc.TextSecondary, fontSize = 11.sp)
                    Text(text = "127", color = Sc.TextPrimary, fontSize = numberFont, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(10.dp))
                Row(
                    modifier = Modifier.height(30.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0.25f, 0.42f, 0.62f, 0.80f, 1f).forEachIndexed { index, fraction ->
                        Box(
                            Modifier.width(7.dp).height(34.dp * fraction).clip(RoundedCornerShape(4.dp)).background(
                                if (index == 4) Sc.Lime else Color(0xFF3F4A22).copy(alpha = 0.55f)
                            )
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawVideoCard(
    center: Offset,
    cardSize: Size,
    rotation: Float,
    fill: Color,
    border: Color,
    playColor: Color
) {
    rotate(rotation, center) {
        val topLeft = Offset(center.x - cardSize.width / 2f, center.y - cardSize.height / 2f)
        val radius = cardSize.width * 0.09f
        drawRoundRect(fill, topLeft, cardSize, CornerRadius(radius, radius))
        drawRoundRect(
            border,
            topLeft,
            cardSize,
            CornerRadius(radius, radius),
            style = Stroke(width = 1.2.dp.toPx())
        )
        val s = cardSize.width * 0.16f
        val play = Path().apply {
            moveTo(center.x - s * 0.32f, center.y - s * 0.52f)
            lineTo(center.x - s * 0.32f, center.y + s * 0.52f)
            lineTo(center.x + s * 0.62f, center.y)
            close()
        }
        drawPath(play, playColor)
    }
}

private fun DrawScope.drawHeartIcon(center: Offset, iconSize: Float) {
    val s = iconSize
    val heart = Path().apply {
        moveTo(center.x, center.y - s * 0.05f)
        cubicTo(
            center.x - s * 0.12f, center.y - s * 0.38f,
            center.x - s * 0.55f, center.y - s * 0.32f,
            center.x - s * 0.52f, center.y + s * 0.03f
        )
        cubicTo(
            center.x - s * 0.50f, center.y + s * 0.28f,
            center.x - s * 0.22f, center.y + s * 0.38f,
            center.x, center.y + s * 0.48f
        )
        cubicTo(
            center.x + s * 0.22f, center.y + s * 0.38f,
            center.x + s * 0.50f, center.y + s * 0.28f,
            center.x + s * 0.52f, center.y + s * 0.03f
        )
        cubicTo(
            center.x + s * 0.55f, center.y - s * 0.32f,
            center.x + s * 0.12f, center.y - s * 0.38f,
            center.x, center.y - s * 0.05f
        )
        close()
    }
    drawPath(heart, Color.White.copy(alpha = 0.12f))
    drawPath(
        heart,
        Color.White,
        style = Stroke(width = s * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawCommentIcon(center: Offset, iconSize: Float) {
    val s = iconSize
    val bubbleW = s
    val bubbleH = s * 0.78f
    val topLeft = Offset(center.x - bubbleW / 2f, center.y - bubbleH / 2f - s * 0.08f)
    drawRoundRect(
        color = Color.White,
        topLeft = topLeft,
        size = Size(bubbleW, bubbleH),
        cornerRadius = CornerRadius(s * 0.18f, s * 0.18f),
        style = Stroke(width = s * 0.08f, cap = StrokeCap.Round)
    )
    val tail = Path().apply {
        moveTo(center.x - s * 0.20f, topLeft.y + bubbleH - s * 0.02f)
        lineTo(center.x - s * 0.30f, topLeft.y + bubbleH + s * 0.24f)
        lineTo(center.x + s * 0.04f, topLeft.y + bubbleH - s * 0.02f)
    }
    drawPath(
        tail,
        Color.White,
        style = Stroke(width = s * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawLine(
        color = Color.White.copy(alpha = 0.85f),
        start = Offset(center.x - s * 0.25f, center.y - s * 0.20f),
        end = Offset(center.x + s * 0.25f, center.y - s * 0.20f),
        strokeWidth = s * 0.07f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White.copy(alpha = 0.85f),
        start = Offset(center.x - s * 0.25f, center.y - s * 0.02f),
        end = Offset(center.x + s * 0.12f, center.y - s * 0.02f),
        strokeWidth = s * 0.07f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawShareIcon(center: Offset, iconSize: Float) {
    val s = iconSize
    val left = Offset(center.x - s * 0.32f, center.y)
    val topRight = Offset(center.x + s * 0.32f, center.y - s * 0.34f)
    val bottomRight = Offset(center.x + s * 0.32f, center.y + s * 0.34f)
    val lineColor = Color.White.copy(alpha = 0.90f)
    drawLine(lineColor, left, topRight, strokeWidth = s * 0.08f, cap = StrokeCap.Round)
    drawLine(lineColor, left, bottomRight, strokeWidth = s * 0.08f, cap = StrokeCap.Round)
    listOf(left, topRight, bottomRight).forEach { node ->
        drawCircle(Color.Black.copy(alpha = 0.35f), radius = s * 0.16f, center = node)
        drawCircle(
            color = Color.White,
            radius = s * 0.16f,
            center = node,
            style = Stroke(width = s * 0.07f)
        )
    }
}