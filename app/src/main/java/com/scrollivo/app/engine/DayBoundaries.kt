package com.scrollivo.app.engine

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DaySlice(val date: LocalDate, val startMs: Long, val endMs: Long)

/** Calendar-day logic via java.time, so DST and timezone changes are handled by the platform rules. */
object DayBoundaries {
    fun startOfDayMs(date: LocalDate, zone: ZoneId): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    /** Splits [startMs, endMs) at local midnights. */
    fun splitByDay(startMs: Long, endMs: Long, zone: ZoneId): List<DaySlice> {
        val out = mutableListOf<DaySlice>()
        var cursor = startMs
        while (cursor < endMs) {
            val date = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
            val nextMidnight = startOfDayMs(date.plusDays(1), zone)
            val sliceEnd = minOf(endMs, nextMidnight)
            out += DaySlice(date, cursor, sliceEnd)
            cursor = sliceEnd
        }
        return out
    }
}
