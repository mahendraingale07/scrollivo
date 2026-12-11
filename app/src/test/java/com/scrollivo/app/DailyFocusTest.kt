package com.scrollivo.app

import com.scrollivo.app.engine.CountLimitCalculator
import com.scrollivo.app.engine.CountLimitState
import com.scrollivo.app.engine.CountWarningThresholds
import com.scrollivo.app.engine.FocusDayStatus
import com.scrollivo.app.engine.FocusStreakCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DailyFocusTest {
    @Test fun limitStatesUseCentralThresholdsAndReportActualOverflow() {
        val thresholds = CountWarningThresholds()
        assertEquals(CountLimitState.ON_TRACK, CountLimitCalculator.calculate(14, 30, thresholds = thresholds).state)
        assertEquals(CountLimitState.INFORMATIONAL, CountLimitCalculator.calculate(15, 30, thresholds = thresholds).state)
        assertEquals(CountLimitState.APPROACHING, CountLimitCalculator.calculate(23, 30, thresholds = thresholds).state)
        assertEquals(CountLimitState.NEAR_LIMIT, CountLimitCalculator.calculate(27, 30, thresholds = thresholds).state)
        assertEquals(CountLimitState.REACHED, CountLimitCalculator.calculate(30, 30, thresholds = thresholds).state)
        val exceeded = CountLimitCalculator.calculate(34, 30, thresholds = thresholds)
        assertEquals(CountLimitState.EXCEEDED, exceeded.state)
        assertEquals(4, exceeded.exceededBy)
        assertEquals(0, exceeded.remaining)
    }

    @Test fun disabledLimitDoesNotShowAnActiveWarning() {
        assertEquals(CountLimitState.DISABLED, CountLimitCalculator.calculate(45, 30, enabled = false).state)
    }

    @Test fun streakCountsOnlyFinalizedConsecutiveDaysAndDoesNotResetForToday() {
        val today = LocalDate.of(2026, 11, 30)
        val counts = mapOf(
            today to 42, // today's incomplete count is deliberately ignored for streak length
            today.minusDays(1) to 20,
            today.minusDays(2) to 0,
            today.minusDays(3) to 29
        )
        val streak = FocusStreakCalculator.calculate(today, counts, limit = 30)
        assertEquals(3, streak.completedDays)
        assertEquals(7, streak.nextMilestone)
        assertEquals(FocusDayStatus.TODAY, streak.week.last().second)
        assertEquals(FocusDayStatus.FOCUSED, streak.week[3].second)
    }

    @Test fun missingHistoricalDayEndsStreakAndLeavesCalendarUnknown() {
        val today = LocalDate.of(2026, 11, 30)
        val counts = mapOf(today.minusDays(1) to 5, today.minusDays(3) to 4)
        val streak = FocusStreakCalculator.calculate(today, counts, limit = 30)
        assertEquals(1, streak.completedDays)
        assertEquals(FocusDayStatus.UNKNOWN, streak.week[2].second)
    }

    @Test fun completedTopMilestoneHasNoLargerMilestone() {
        val today = LocalDate.of(2026, 11, 30)
        val counts = (1L..100L).associate { today.minusDays(it) to 10 }
        val streak = FocusStreakCalculator.calculate(today, counts, limit = 30)
        assertEquals(100, streak.completedDays)
        assertNull(streak.nextMilestone)
        assertTrue(streak.progressToNextMilestone == 1f)
    }
}
