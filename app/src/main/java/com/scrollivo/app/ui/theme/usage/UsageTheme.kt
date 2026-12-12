package com.scrollivo.app.ui.theme.usage

import androidx.compose.ui.graphics.Color
import com.scrollivo.app.ui.Sc

/** The five usage states derived from actual / target * 100.
 * Boundaries: 0-79% Normal, 80-99% Approaching, 100-124% Target Reached,
 * 125-199% Overuse, 200%+ Heavy overuse.
 */
enum class UsageLevel {
    NORMAL, APPROACHING, TARGET_REACHED, OVERUSE, HEAVY_OVERUSE
}

/** Resolved accent colour for one usage state. Accent elements only; cards stay black. */
data class UsageColorScheme(
    val level: UsageLevel,
    val accent: Color,
    val isNeutral: Boolean = false,
    val statusMessage: String = ""
)

/** Human-readable status line for each usage state. */
object UsageStatusMessage {
    val normal = "Within your target"
    val approaching = "Almost at your target"
    val targetReached = "Daily target reached"
    val overuse = "You're exceeding your target"
    val heavyOveruse = "Heavy overuse"
}

/** Pure, Android-free resolver: percentage = actual / target * 100. Unit-testable. */
object UsageThemeResolver {
    fun percentage(actual: Float, target: Float): Float =
        if (target > 0f) (actual / target) * 100f else 0f

    fun fromPercentage(percentage: Float): UsageColorScheme =
        when {
            percentage < 80f -> UsageColorScheme(UsageLevel.NORMAL, Sc.AccentNormal, statusMessage = UsageStatusMessage.normal)
            percentage < 100f -> UsageColorScheme(UsageLevel.APPROACHING, Sc.AccentApproaching, statusMessage = UsageStatusMessage.approaching)
            percentage < 125f -> UsageColorScheme(UsageLevel.TARGET_REACHED, Sc.AccentTargetReached, statusMessage = UsageStatusMessage.targetReached)
            percentage < 200f -> UsageColorScheme(UsageLevel.OVERUSE, Sc.AccentOveruse, statusMessage = UsageStatusMessage.overuse)
            else -> UsageColorScheme(UsageLevel.HEAVY_OVERUSE, Sc.AccentHeavyOveruse, statusMessage = UsageStatusMessage.heavyOveruse)
        }

    /** No target, disabled target, or no data: neutral presentation. */
    val noData = UsageColorScheme(UsageLevel.NORMAL, Sc.TextSecondary, isNeutral = true)
}

/** UI-side providers. Derive the two independent usage states from plain values — never mixed.
 *
 * videoUsageLevel  -> Short Videos Today card (video count vs count goal)
 * screenTimeUsageLevel -> Daily Target card (screen time vs time limit)
 */
object UsageThemeProvider {
    fun videoUsageLevel(totalCount: Int, countGoal: Int, goalEnabled: Boolean): UsageColorScheme {
        if (!goalEnabled || countGoal <= 0) return UsageThemeResolver.noData
        return UsageThemeResolver.fromPercentage(
            UsageThemeResolver.percentage(totalCount.toFloat(), countGoal.toFloat())
        )
    }

    fun screenTimeUsageLevel(usedMs: Long, targetMin: Int, timeGoalEnabled: Boolean): UsageColorScheme {
        if (!timeGoalEnabled || targetMin <= 0) return UsageThemeResolver.noData
        val targetMs = targetMin * 60_000L
        return UsageThemeResolver.fromPercentage(
            UsageThemeResolver.percentage(usedMs.toFloat(), targetMs.toFloat())
        )
    }
}
