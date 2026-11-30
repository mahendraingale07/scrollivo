package com.scrollivo.app

import com.scrollivo.app.domain.*
import com.scrollivo.app.engine.DayBoundaries
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DayAndSummaryTest {
    private val min = 60_000L

    @Test fun splitAcrossMidnightUtc() {
        val utc = ZoneId.of("UTC")
        val start = Instant.parse("2026-06-10T23:30:00Z").toEpochMilli()
        val end = Instant.parse("2026-06-11T00:30:00Z").toEpochMilli()
        val slices = DayBoundaries.splitByDay(start, end, utc)
        assertEquals(2, slices.size)
        assertEquals(LocalDate.of(2026, 6, 10), slices[0].date)
        assertEquals(30 * min, slices[0].endMs - slices[0].startMs)
        assertEquals(LocalDate.of(2026, 6, 11), slices[1].date)
        assertEquals(30 * min, slices[1].endMs - slices[1].startMs)
    }

    @Test fun dstSpringForwardDayIs23Hours() {
        val ny = ZoneId.of("America/New_York")
        val d = DayBoundaries.startOfDayMs(LocalDate.of(2026, 3, 9), ny) -
            DayBoundaries.startOfDayMs(LocalDate.of(2026, 3, 8), ny)
        assertEquals(23 * 60 * min, d)
    }

    @Test fun summaryClipsSessionsAtDayBoundaryAndKeepsClassesSeparate() {
        val dayStart = 0L
        val dayEnd = 24 * 60 * min
        val sessions = listOf(
            SessionSlice("com.instagram.android", -60 * min, 60 * min, ActivityClass.GENERAL_APP_USAGE), // 1h in-day
            SessionSlice("com.zhiliaoapp.musically", 120 * min, 150 * min, ActivityClass.PROBABLE_SHORT_VIDEO),
            SessionSlice("com.instagram.android", -300 * min, -200 * min, ActivityClass.GENERAL_APP_USAGE) // previous day
        )
        val s = DailySummary.from(sessions, dayStart, dayEnd)
        assertEquals(2, s.sessionCount)
        assertEquals(60 * min, s.generalMs)
        assertEquals(30 * min, s.probableShortMs)
        assertEquals(0L, s.confirmedShortMs)
        assertEquals(90 * min, s.totalMs)
        assertEquals(60 * min, s.perPlatformMs[Platform.INSTAGRAM])
        assertEquals(30 * min, s.perPlatformMs[Platform.TIKTOK])
    }
}
