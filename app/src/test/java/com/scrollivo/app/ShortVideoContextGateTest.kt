package com.scrollivo.app

import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.ShortVideoContextGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortVideoContextGateTest {
    @Test fun foregroundLaunchDoesNotShowCounterUntilViewerIsConfirmed() {
        val gate = ShortVideoContextGate()
        assertFalse(gate.foregroundChanged(Platform.INSTAGRAM).showCounter)
        assertFalse(gate.observe(true, 1_000).showCounter)
        val confirmed = gate.observe(true, 1_220)
        assertTrue(confirmed.showCounter)
        assertEquals(ShortVideoContextGate.State.SHORT_VIDEO_CONTEXT_DETECTED, confirmed.state)
    }

    @Test fun normalTrackedAppHierarchyStaysHidden() {
        val gate = ShortVideoContextGate()
        gate.foregroundChanged(Platform.YOUTUBE)
        repeat(5) { index ->
            val update = gate.observe(false, 1_000L + index * 500)
            assertFalse(update.showCounter)
            assertEquals(ShortVideoContextGate.State.TRACKED_APP_FOREGROUND, update.state)
        }
    }

    @Test fun viewerExitHasBoundedGraceThenHides() {
        val gate = activeGate()
        assertTrue(gate.observe(false, 2_000).showCounter)
        assertEquals(ShortVideoContextGate.State.SHORT_VIDEO_CONTEXT_LOST, gate.state())
        assertTrue(gate.observe(false, 2_249).showCounter)
        val hidden = gate.observe(false, 2_250)
        assertFalse(hidden.showCounter)
        assertTrue(hidden.contextEnded)
    }

    @Test fun recoveredViewerSignalDuringGraceAvoidsFlicker() {
        val gate = activeGate()
        assertTrue(gate.observe(false, 2_000).showCounter)
        assertTrue(gate.observe(true, 2_100).showCounter)
        assertEquals(ShortVideoContextGate.State.SHORT_VIDEO_CONTEXT_DETECTED, gate.state())
    }

    @Test fun uncertainHierarchyHidesImmediately() {
        val gate = activeGate()
        val update = gate.observe(null, 2_000)
        assertFalse(update.showCounter)
        assertFalse(update.contextEnded)
        assertEquals(ShortVideoContextGate.State.DETECTION_UNCERTAIN, update.state)
    }

    @Test fun foregroundChangeHidesCounterAndRequiresFreshConfirmation() {
        val gate = activeGate()
        assertFalse(gate.foregroundChanged(null).showCounter)
        assertEquals(ShortVideoContextGate.State.NOT_IN_TRACKED_APP, gate.state())
        assertFalse(gate.observe(true, 2_000).showCounter)
        assertFalse(gate.observe(true, 2_300).showCounter)
    }

    @Test fun strongSnapchatSpotlightHierarchyShowsCounterImmediately() {
        val gate = ShortVideoContextGate()
        gate.foregroundChanged(Platform.SNAPCHAT)
        val update = gate.observe(true, 1_000, immediate = true)
        assertTrue(update.showCounter)
        assertEquals(ShortVideoContextGate.State.SHORT_VIDEO_CONTEXT_DETECTED, update.state)
    }

    @Test fun exactYouTubeViewerEventCanConfirmContextImmediately() {
        val gate = ShortVideoContextGate()
        gate.foregroundChanged(Platform.YOUTUBE)
        val update = gate.observe(true, 1_000, immediate = true)
        assertTrue(update.showCounter)
        assertEquals(ShortVideoContextGate.State.SHORT_VIDEO_CONTEXT_DETECTED, update.state)
    }

    private fun activeGate(): ShortVideoContextGate {
        val gate = ShortVideoContextGate()
        gate.foregroundChanged(Platform.INSTAGRAM)
        gate.observe(true, 1_000)
        assertTrue(gate.observe(true, 1_220).showCounter)
        return gate
    }
}
