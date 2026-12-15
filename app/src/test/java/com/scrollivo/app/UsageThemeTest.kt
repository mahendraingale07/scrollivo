package com.scrollivo.app

import com.scrollivo.app.ui.theme.usage.UsageLevel
import com.scrollivo.app.ui.theme.usage.UsageThemeProvider
import com.scrollivo.app.ui.theme.usage.UsageThemeResolver
import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageThemeTest {
    @Test fun boundaryPercentagesMapToFiveLevels() {
        val b = mapOf(
            79f to UsageLevel.NORMAL,
            80f to UsageLevel.APPROACHING,
            99f to UsageLevel.APPROACHING,
            100f to UsageLevel.TARGET_REACHED,
            124f to UsageLevel.TARGET_REACHED,
            125f to UsageLevel.OVERUSE,
            199f to UsageLevel.OVERUSE,
            200f to UsageLevel.HEAVY_OVERUSE,
            500f to UsageLevel.HEAVY_OVERUSE
        )
        b.forEach { (p, level) ->
            assertEquals("at ${p}%", level, UsageThemeResolver.fromPercentage(p).level)
        }
    }

    @Test fun percentageUsesActualOverTargetTimesHundred() {
        assertEquals(50f, UsageThemeResolver.percentage(50f, 100f), 0.0001f)
        assertEquals(200f, UsageThemeResolver.percentage(200f, 100f), 0.0001f)
        assertEquals(0f, UsageThemeResolver.percentage(0f, 100f), 0.0001f)
    }

    @Test fun zeroTargetReturnsZeroPercentNeutral() {
        assertEquals(0f, UsageThemeResolver.percentage(10f, 0f), 0.0001f)
        assertEquals(0f, UsageThemeResolver.percentage(10f, -5f), 0.0001f)
    }

    @Test fun videoUsageLevelIsIndependentOfScreenTimeState() {
        // count goal 100: 150 videos -> 150% -> overuse (150-199%)
        val video = UsageThemeProvider.videoUsageLevel(150, 100, true)
        assertEquals(UsageLevel.OVERUSE, video.level)
        // zero count, same goal -> normal
        val videoZero = UsageThemeProvider.videoUsageLevel(0, 100, true)
        assertEquals(UsageLevel.NORMAL, videoZero.level)
        // disabled goal -> neutral
        assertTrue(UsageThemeProvider.videoUsageLevel(50, 100, false).isNeutral)
        // zero count goal -> neutral
        assertTrue(UsageThemeProvider.videoUsageLevel(5, 0, true).isNeutral)
    }

    @Test fun screenTimeUsageLevelUsesScreenTimeAgainstTargetMinutes() {
        // target 100 min, used 120 min -> 120% target reached (overuse starts at 125%)
        val screen = UsageThemeProvider.screenTimeUsageLevel(120L * 60_000L, 100, true)
        assertEquals(UsageLevel.TARGET_REACHED, screen.level)
        // target 10 min, used 9 min -> 90% approaching
        val screenLow = UsageThemeProvider.screenTimeUsageLevel(9L * 60_000L, 10, true)
        assertEquals(UsageLevel.APPROACHING, screenLow.level)
        // disabled time goal -> neutral
        assertTrue(UsageThemeProvider.screenTimeUsageLevel(5L * 60_000L, 10, false).isNeutral)
    }

    @Test fun usageAccentColorsMatchSpecHexes() {
        // AccentNormal is Lime (0xFF8FBF45), other accents unchanged per design spec
        assertEquals(0xFF8FBF45.toInt(), UsageThemeResolver.fromPercentage(0f).accent.toArgb())
        assertEquals(0xFFE6B83F.toInt(), UsageThemeResolver.fromPercentage(90f).accent.toArgb())
        assertEquals(0xFFF59B36.toInt(), UsageThemeResolver.fromPercentage(120f).accent.toArgb())
        assertEquals(0xFFFF777D.toInt(), UsageThemeResolver.fromPercentage(180f).accent.toArgb())
        assertEquals(0xFFFF4658.toInt(), UsageThemeResolver.fromPercentage(250f).accent.toArgb())
    }
}