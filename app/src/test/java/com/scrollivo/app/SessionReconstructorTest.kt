package com.scrollivo.app

import com.scrollivo.app.domain.EventType.*
import com.scrollivo.app.domain.EventType
import com.scrollivo.app.domain.RawUsageEvent
import com.scrollivo.app.engine.SessionReconstructor
import org.junit.Assert.*
import org.junit.Test

class SessionReconstructorTest {
    private val ig = "com.instagram.android"
    private val tt = "com.zhiliaoapp.musically"
    private val tracked = setOf(ig, tt)
    private val sec = 1000L
    private val r = SessionReconstructor()

    private fun ev(t: Long, type: EventType, pkg: String = ig, cls: String? = null) =
        RawUsageEvent(pkg, cls, t * sec, type)

    @Test fun simpleSession() {
        val s = r.reconstruct(listOf(ev(0, ACTIVITY_RESUMED), ev(60, ACTIVITY_PAUSED)), tracked, 1000 * sec)
        assertEquals(1, s.size)
        assertEquals(60 * sec, s[0].durationMs)
        assertTrue(s[0].complete); assertFalse(s[0].reconstructed)
    }

    @Test fun unsortedInputIsSorted() {
        val s = r.reconstruct(listOf(ev(60, ACTIVITY_PAUSED), ev(0, ACTIVITY_RESUMED)), tracked, 1000 * sec)
        assertEquals(1, s.size); assertEquals(60 * sec, s[0].durationMs)
    }

    @Test fun activitySwitchInsideSameAppMerges() {
        val s = r.reconstruct(
            listOf(ev(0, ACTIVITY_RESUMED, cls = "A"), ev(60, ACTIVITY_PAUSED),
                   ev(65, ACTIVITY_RESUMED, cls = "B"), ev(120, ACTIVITY_PAUSED)),
            tracked, 1000 * sec)
        assertEquals(1, s.size)
        assertEquals(120 * sec, s[0].durationMs)
        assertEquals(setOf("A", "B"), s[0].activityClasses)
    }

    @Test fun largeGapDoesNotMerge() {
        val s = r.reconstruct(
            listOf(ev(0, ACTIVITY_RESUMED), ev(60, ACTIVITY_PAUSED),
                   ev(200, ACTIVITY_RESUMED), ev(260, ACTIVITY_PAUSED)), tracked, 1000 * sec)
        assertEquals(2, s.size)
    }

    @Test fun differentAppsDoNotMerge() {
        val s = r.reconstruct(
            listOf(ev(0, ACTIVITY_RESUMED), ev(60, ACTIVITY_PAUSED),
                   ev(62, ACTIVITY_RESUMED, tt), ev(100, ACTIVITY_PAUSED, tt)), tracked, 1000 * sec)
        assertEquals(2, s.size)
        assertEquals(ig, s[0].packageName); assertEquals(tt, s[1].packageName)
    }

    @Test fun missingPauseIsInferredAndFlagged() {
        val s = r.reconstruct(
            listOf(ev(0, ACTIVITY_RESUMED), ev(100, ACTIVITY_RESUMED, tt), ev(160, ACTIVITY_PAUSED, tt)),
            tracked, 1000 * sec)
        assertEquals(2, s.size)
        assertEquals(100 * sec, s[0].durationMs)
        assertTrue(s[0].reconstructed); assertFalse(s[0].complete)
        assertEquals(60 * sec, s[1].durationMs)
    }

    @Test fun screenOffThenQuickReturnStaysTwoSessions() {
        val s = r.reconstruct(
            listOf(ev(0, ACTIVITY_RESUMED), ev(50, SCREEN_OFF, "android"),
                   ev(60, ACTIVITY_RESUMED), ev(100, ACTIVITY_PAUSED)), tracked, 1000 * sec)
        assertEquals(2, s.size)
        assertTrue(s[0].interrupted)
        assertEquals(50 * sec, s[0].durationMs)
    }

    @Test fun openSessionEndsAtWindowEnd() {
        val s = r.reconstruct(listOf(ev(0, ACTIVITY_RESUMED)), tracked, 90 * sec)
        assertEquals(1, s.size)
        assertEquals(90 * sec, s[0].durationMs)
        assertFalse(s[0].complete); assertTrue(s[0].reconstructed)
    }

    @Test fun veryShortSessionsAreDropped() {
        assertTrue(r.reconstruct(listOf(ev(0, ACTIVITY_RESUMED), ev(1, ACTIVITY_PAUSED)), tracked, 1000 * sec).isEmpty())
    }

    @Test fun untrackedAppsAreIgnored() {
        val s = r.reconstruct(listOf(ev(0, ACTIVITY_RESUMED, "com.other"), ev(60, ACTIVITY_PAUSED, "com.other")), tracked, 1000 * sec)
        assertTrue(s.isEmpty())
    }

    @Test fun duplicateAndStrayEndEventsIgnored() {
        val s = r.reconstruct(
            listOf(ev(0, ACTIVITY_RESUMED), ev(60, ACTIVITY_PAUSED), ev(61, ACTIVITY_STOPPED), ev(62, ACTIVITY_PAUSED)),
            tracked, 1000 * sec)
        assertEquals(1, s.size); assertEquals(60 * sec, s[0].durationMs)
    }

    @Test fun shutdownEndsSessionAsReconstructed() {
        val s = r.reconstruct(listOf(ev(0, ACTIVITY_RESUMED), ev(30, DEVICE_SHUTDOWN, "android")), tracked, 1000 * sec)
        assertEquals(1, s.size)
        assertEquals(30 * sec, s[0].durationMs)
        assertTrue(s[0].reconstructed); assertFalse(s[0].complete)
    }

    @Test fun absurdlyLongSessionIsCappedAndFlagged() {
        val s = r.reconstruct(listOf(ev(0, ACTIVITY_RESUMED), ev(5 * 3600, ACTIVITY_PAUSED)), tracked, 100_000 * sec)
        assertEquals(4 * 3600 * sec, s[0].durationMs)
        assertTrue(s[0].reconstructed); assertFalse(s[0].complete)
    }
}
