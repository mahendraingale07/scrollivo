package com.scrollivo.app

import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.ShortVideoSessionDetector
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortVideoSessionDetectorTest {
    private fun observe(
        detector: ShortVideoSessionDetector,
        platform: Platform = Platform.INSTAGRAM,
        key: String?,
        at: Long,
        feed: Boolean = true
    ) = detector.observe(platform, ShortVideoSessionDetector.Observation(feed, key, at))

    private fun confirmFirst(detector: ShortVideoSessionDetector, platform: Platform = Platform.INSTAGRAM, key: String = "item-a") {
        assertEquals(0, observe(detector, platform, key, 1_000).increment)
        assertEquals(1, observe(detector, platform, key, 1_600).increment)
    }

    @Test fun initialConfirmedReelCountsOnce() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
    }

    @Test fun repeatedEventsSmallScrollAndUiRefreshForSameItemDoNotCountAgain() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        repeat(8) { index ->
            assertEquals(0, observe(detector, key = "item-a", at = 2_000L + index * 100).increment)
        }
    }

    @Test fun confirmedTransitionCountsExactlyOneAndDuplicateEvidenceIsIgnored() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "item-b", at = 2_000).increment)
        assertEquals(1, observe(detector, key = "item-b", at = 2_600).increment)
        assertEquals(0, observe(detector, key = "item-b", at = 2_800).increment)
    }

    @Test fun unstableIntermediateItemsAreNotCounted() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "loading-frame", at = 2_000).increment)
        assertEquals(0, observe(detector, key = "item-b", at = 2_200).increment)
        assertEquals(0, observe(detector, key = "item-c", at = 2_400).increment)
        assertEquals(0, observe(detector, key = "item-c", at = 2_700).increment)
        assertEquals(1, observe(detector, key = "item-c", at = 3_000).increment)
    }

    @Test fun returningToPreviouslySeenItemCountsAsAnotherViewingSession() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "item-b", at = 2_000).increment)
        assertEquals(1, observe(detector, key = "item-b", at = 2_600).increment)
        assertEquals(0, observe(detector, key = "item-a", at = 3_000).increment)
        assertEquals(1, observe(detector, key = "item-a", at = 3_600).increment)
    }

    @Test fun noCandidateAndFeedExitNeverCountAndReentryCountsInitialItem() {
        val detector = ShortVideoSessionDetector()
        assertEquals(0, observe(detector, key = null, at = 100).increment)
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = null, at = 2_000, feed = false).increment)
        confirmFirst(detector, key = "item-c")
    }

    @Test fun blankOrUnavailableHierarchyBreaksCandidateStability() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "item-b", at = 2_000).increment)
        assertEquals(0, observe(detector, key = null, at = 2_700).increment)
        assertEquals(0, observe(detector, key = "item-b", at = 2_800).increment)
        assertEquals(1, observe(detector, key = "item-b", at = 3_400).increment)
    }

    @Test fun youtubeNeedsShortsFeedEvidenceBeforeSessionCanCount() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector, Platform.YOUTUBE, "short-a")
        assertEquals(0, observe(detector, Platform.YOUTUBE, "short-a", 2_000, feed = false).increment)
    }

    @Test fun switchingPlatformStartsASeparateViewingSession() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, Platform.YOUTUBE, "short-a", 2_000).increment)
        assertEquals(1, observe(detector, Platform.YOUTUBE, "short-a", 2_600).increment)
    }
}
