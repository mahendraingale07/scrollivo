package com.scrollivo.app

import com.scrollivo.app.engine.ShortVideoViewerTransitionTracker
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortVideoViewerTransitionTrackerTest {
    @Test fun confirmedViewerSeedsAnInitialCandidate() {
        val tracker = ShortVideoViewerTransitionTracker()

        assertEquals("viewer-item:1", tracker.ensureCurrentKey(1_000L))
        assertEquals("viewer-item:1", tracker.ensureCurrentKey(1_100L))
    }

    @Test fun scrollBurstsShareOneCandidateUntilDebounceWindowPasses() {
        val tracker = ShortVideoViewerTransitionTracker()

        val first = tracker.ensureCurrentKey(1_000L)
        assertEquals(first, tracker.onViewerScroll(1_200L))
        assertEquals(first, tracker.onViewerScroll(1_449L))
        assertEquals("viewer-scroll:2", tracker.onViewerScroll(1_450L))
    }

    @Test fun scrollWithoutAnInitialCandidateCreatesOne() {
        val tracker = ShortVideoViewerTransitionTracker()

        assertEquals("viewer-scroll:1", tracker.onViewerScroll(100L))
        assertEquals("viewer-scroll:1", tracker.onViewerScroll(300L))
        assertEquals("viewer-scroll:2", tracker.onViewerScroll(550L))
    }

    @Test fun resetStartsAFreshViewerSession() {
        val tracker = ShortVideoViewerTransitionTracker()
        tracker.ensureCurrentKey(1_000L)

        tracker.reset()

        assertEquals("viewer-item:1", tracker.ensureCurrentKey(2_000L))
    }
}
