package com.scrollivo.app

import com.scrollivo.app.ui.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatDurationTest {

    @Test
    fun zeroMsReturnsLessThanOneMin() {
        assertEquals("< 1 min", formatDuration(0))
    }

    @Test
    fun negativeMsReturnsLessThanOneMin() {
        assertEquals("< 1 min", formatDuration(-1))
        assertEquals("< 1 min", formatDuration(-1000))
    }

    @Test
    fun underOneMinuteReturnsLessThanOneMin() {
        assertEquals("< 1 min", formatDuration(1))
        assertEquals("< 1 min", formatDuration(1000))
        assertEquals("< 1 min", formatDuration(29_999))
        assertEquals("< 1 min", formatDuration(59_999))
    }

    @Test
    fun oneMinuteReturns1Min() {
        assertEquals("1 min", formatDuration(60_000))
    }

    @Test
    fun underOneHourReturnsNMin() {
        assertEquals("2 min", formatDuration(2 * 60_000))
        assertEquals("5 min", formatDuration(5 * 60_000))
        assertEquals("30 min", formatDuration(30 * 60_000))
        assertEquals("45 min", formatDuration(45 * 60_000))
        assertEquals("59 min", formatDuration(59 * 60_000))
    }

    @Test
    fun oneHourReturns1h0m() {
        assertEquals("1h 0m", formatDuration(60 * 60_000))
    }

    @Test
    fun overOneHourReturnsNhNm() {
        assertEquals("1h 32m", formatDuration(92 * 60_000))
        assertEquals("2h 15m", formatDuration(135 * 60_000))
        assertEquals("5h 45m", formatDuration(345 * 60_000))
    }

    @Test
    fun exactHourReturnsNh0m() {
        assertEquals("1h 0m", formatDuration(60 * 60_000))
        assertEquals("2h 0m", formatDuration(120 * 60_000))
        assertEquals("12h 0m", formatDuration(720 * 60_000))
    }

    @Test
    fun neverReturnsSeconds() {
        // Ensure format never includes seconds like "2m 25s" or "0s"
        val result1 = formatDuration(2 * 60_000 + 25 * 1000) // 2 min 25 sec should be "2 min"
        assertEquals("2 min", result1)

        val result2 = formatDuration(125 * 1000) // 2 min 5 sec should be "2 min"
        assertEquals("2 min", result2)
    }
}