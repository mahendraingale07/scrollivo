package com.scrollivo.app.engine

import java.time.LocalDate

/** Pure count-goal rules shared by the dashboard, goals screen, and insights. */
data class CountWarningThresholds(
    val informationalPercent: Int = 50,
    val approachingPercent: Int = 75,
    val nearLimitPercent: Int = 90
) {
    init {
        require(informationalPercent in 1..99)
        require(approachingPercent in informationalPercent..99)
        require(nearLimitPercent in approachingPercent..100)
    }
}

enum class CountLimitState {
    DISABLED, ON_TRACK, INFORMATIONAL, APPROACHING, NEAR_LIMIT, REACHED, EXCEEDED
}

data class CountLimitProgress(
    val count: Int,
    val limit: Int,
    val percentage: Int,
    val remaining: Int,
    val exceededBy: Int,
    val state: CountLimitState
) {
    val fraction: Float get() = if (limit > 0) count.toFloat() / limit else 0f
}

object CountLimitCalculator {
    fun calculate(
        count: Int,
        limit: Int,
        enabled: Boolean = true,
        thresholds: CountWarningThresholds = CountWarningThresholds()
    ): CountLimitProgress {
        require(count >= 0)
        require(limit > 0)
        if (!enabled) return CountLimitProgress(count, limit, 0, limit, 0, CountLimitState.DISABLED)

        val percentage = (count * 100f / limit).toInt()
        val state = when {
            count > limit -> CountLimitState.EXCEEDED
            count == limit -> CountLimitState.REACHED
            percentage >= thresholds.nearLimitPercent -> CountLimitState.NEAR_LIMIT
            percentage >= thresholds.approachingPercent -> CountLimitState.APPROACHING
            percentage >= thresholds.informationalPercent -> CountLimitState.INFORMATIONAL
            else -> CountLimitState.ON_TRACK
        }
        return CountLimitProgress(
            count = count,
            limit = limit,
            percentage = percentage,
            remaining = (limit - count).coerceAtLeast(0),
            exceededBy = (count - limit).coerceAtLeast(0),
            state = state
        )
    }
}

enum class FocusDayStatus { FOCUSED, OVER_LIMIT, TODAY, UNKNOWN }

data class FocusStreak(
    val completedDays: Int,
    val nextMilestone: Int?,
    val progressToNextMilestone: Float,
    val week: List<Pair<LocalDate, FocusDayStatus>>
)

/**
 * Uses only recorded estimated short-video counts. An unfinished current day is shown as in progress
 * and is never added to or used to reset the finalized streak.
 */
object FocusStreakCalculator {
    val milestones = listOf(3, 7, 14, 30, 60, 100)

    fun calculate(today: LocalDate, countsByDate: Map<LocalDate, Int>, limit: Int): FocusStreak {
        require(limit > 0)
        val successfulDays = generateSequence(today.minusDays(1)) { it.minusDays(1) }
            .takeWhile { date -> countsByDate[date]?.let { it <= limit } == true }
            .count()

        val next = milestones.firstOrNull { it > successfulDays }
        val previous = milestones.lastOrNull { it <= successfulDays } ?: 0
        val progress = if (next == null) 1f else {
            ((successfulDays - previous).toFloat() / (next - previous)).coerceIn(0f, 1f)
        }
        val week = (6L downTo 0L).map { offset ->
            val date = today.minusDays(offset)
            val status = when {
                date == today -> FocusDayStatus.TODAY
                countsByDate[date] == null -> FocusDayStatus.UNKNOWN
                countsByDate.getValue(date) <= limit -> FocusDayStatus.FOCUSED
                else -> FocusDayStatus.OVER_LIMIT
            }
            date to status
        }
        return FocusStreak(successfulDays, next, progress, week)
    }
}
