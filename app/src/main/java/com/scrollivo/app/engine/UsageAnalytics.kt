package com.scrollivo.app.engine

import com.scrollivo.app.domain.DailySummary
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.domain.SessionSlice
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

enum class DayPart(val label: String) {
    MORNING("Morning"), AFTERNOON("Afternoon"), EVENING("Evening"), NIGHT("Night");

    companion object {
        /** Fixed boundaries: morning 05-12, afternoon 12-17, evening 17-22, night 22-05. */
        fun ofHour(h: Int) = when (h) {
            in 5..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..21 -> EVENING
            else -> NIGHT
        }
    }
}

data class RangeStats(
    val days: List<LocalDate>,
    val dailyMs: List<Long>,
    val totalMs: Long,
    val sessionCount: Int,
    val avgSessionMs: Long,
    val longestSessionMs: Long,
    val perPlatformMs: Map<Platform, Long>,
    val dayPartMs: Map<DayPart, Long>,
    val daysWithData: Int
)

/** Descriptive, rule-based label. Not a psychological or medical assessment. */
data class Pattern(val name: String, val rule: String)

object UsageAnalytics {
    fun compute(sessions: List<SessionSlice>, endDate: LocalDate, dayCount: Int, zone: ZoneId): RangeStats {
        val days = (dayCount - 1 downTo 0).map { endDate.minusDays(it.toLong()) }
        val rangeStart = DayBoundaries.startOfDayMs(days.first(), zone)
        val rangeEnd = DayBoundaries.startOfDayMs(endDate.plusDays(1), zone)
        val dailyMs = days.map { d ->
            DailySummary.from(sessions, DayBoundaries.startOfDayMs(d, zone), DayBoundaries.startOfDayMs(d.plusDays(1), zone)).totalMs
        }
        var count = 0; var longest = 0L; var total = 0L
        val perPlatform = mutableMapOf<Platform, Long>()
        val parts = mutableMapOf<DayPart, Long>()
        for (s in sessions) {
            val st = maxOf(s.startMs, rangeStart)
            val en = minOf(s.endMs, rangeEnd)
            if (en <= st) continue
            val d = en - st
            count++; total += d; longest = maxOf(longest, d)
            Platform.fromPackage(s.packageName)?.let { perPlatform.merge(it, d, Long::plus) }
            addDayParts(st, en, zone, parts)
        }
        return RangeStats(
            days, dailyMs, total, count,
            if (count == 0) 0L else total / count,
            longest, perPlatform, parts, dailyMs.count { it > 0 }
        )
    }

    private fun addDayParts(startMs: Long, endMs: Long, zone: ZoneId, out: MutableMap<DayPart, Long>) {
        var cursor = startMs
        while (cursor < endMs) {
            val z = Instant.ofEpochMilli(cursor).atZone(zone)
            val nextHour = z.truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli()
            val sliceEnd = minOf(endMs, nextHour)
            out.merge(DayPart.ofHour(z.hour), sliceEnd - cursor, Long::plus)
            cursor = sliceEnd
        }
    }

    /** Returns the first matching descriptive pattern, or null when the data doesn't support one. */
    fun pattern(s: RangeStats): Pattern? {
        if (s.totalMs < 10 * 60_000L) return null
        val nightShare = (s.dayPartMs[DayPart.NIGHT] ?: 0L).toDouble() / s.totalMs
        if (nightShare >= 0.30) return Pattern("Night Drifter", "30% or more of tracked time was between 10 PM and 5 AM.")
        if (s.longestSessionMs >= 30 * 60_000L) return Pattern("Rabbit Hole", "At least one session lasted 30 minutes or more.")
        val perDay = s.sessionCount.toDouble() / maxOf(1, s.daysWithData)
        if (perDay >= 10 && s.avgSessionMs < 3 * 60_000L) return Pattern("Quick Checker", "10 or more sessions a day, averaging under 3 minutes.")
        return null
    }
}
