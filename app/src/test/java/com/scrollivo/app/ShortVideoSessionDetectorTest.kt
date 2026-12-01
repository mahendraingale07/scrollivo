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
        feed: Boolean = true,
        stablePageIndex: Int? = null,
        firstVisiblePageIndex: Int? = null,
        viewerScrollObserved: Boolean = false
    ) = detector.observe(
        platform,
        ShortVideoSessionDetector.Observation(
            feedDetected = feed,
            candidateKey = key,
            nowMs = at,
            stablePageIndex = stablePageIndex,
            firstVisiblePageIndex = firstVisiblePageIndex,
            viewerScrollObserved = viewerScrollObserved,
            isAd = false
        )
    )

    private fun observeWithAd(
        detector: ShortVideoSessionDetector,
        platform: Platform = Platform.INSTAGRAM,
        key: String?,
        at: Long,
        feed: Boolean = true,
        stablePageIndex: Int? = null,
        firstVisiblePageIndex: Int? = null,
        viewerScrollObserved: Boolean = false
    ) = detector.observe(
        platform,
        ShortVideoSessionDetector.Observation(
            feedDetected = feed,
            candidateKey = key,
            nowMs = at,
            stablePageIndex = stablePageIndex,
            firstVisiblePageIndex = firstVisiblePageIndex,
            viewerScrollObserved = viewerScrollObserved,
            isAd = true
        )
    )

    private fun confirmFirst(
        detector: ShortVideoSessionDetector,
        platform: Platform = Platform.INSTAGRAM,
        key: String = "item-a",
        pageIndex: Int = 0
    ) {
        assertEquals(0, observe(detector, platform, key, 1_000, stablePageIndex = pageIndex).increment)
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
            assertEquals(
                0,
                observe(detector, key = "item-a", at = 2_000L + index * 100, stablePageIndex = 0).increment
            )
        }
        assertEquals(
            0,
            observe(detector, key = "item-a-updated-label", at = 3_000, stablePageIndex = 0).increment
        )
    }

    @Test fun confirmedPageTransitionCountsExactlyOneAndDuplicateEvidenceIsIgnored() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "item-b", at = 2_000, stablePageIndex = 1).increment)
        assertEquals(1, observe(detector, key = "item-b", at = 2_600).increment)
        assertEquals(0, observe(detector, key = "item-b", at = 2_800, stablePageIndex = 1).increment)
        assertEquals(
            0,
            observe(detector, key = "item-b-updated-label", at = 3_000, stablePageIndex = 1).increment
        )
    }

    @Test fun changedContentWithoutAChangedViewerPageNeverCounts() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "item-b", at = 2_000, stablePageIndex = 0).increment)
        val result = observe(detector, key = "item-b", at = 2_700, stablePageIndex = 0)
        assertEquals(0, result.increment)
        assertEquals("content_change_without_page_transition", result.reason)
    }

    @Test fun expiredPageTransitionEvidenceCannotConfirmANewItem() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "item-b", at = 2_000, stablePageIndex = 1).increment)
        val result = observe(detector, key = "item-b", at = 3_801)
        assertEquals(0, result.increment)
        assertEquals("content_change_without_page_transition", result.reason)
    }

    @Test fun unstableIntermediatePageItemsAreNotCounted() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "loading-frame", at = 2_000, stablePageIndex = 1).increment)
        assertEquals(0, observe(detector, key = "item-b", at = 2_200).increment)
        assertEquals(0, observe(detector, key = "item-c", at = 2_400, stablePageIndex = 2).increment)
        assertEquals(0, observe(detector, key = "item-d", at = 2_500, stablePageIndex = 3).increment)
        assertEquals(0, observe(detector, key = "item-d", at = 2_800).increment)
        assertEquals(1, observe(detector, key = "item-d", at = 3_100).increment)
    }

    @Test fun returningToPreviouslySeenItemIsNotRecountedInSameSession() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "item-b", at = 2_000, stablePageIndex = 1).increment)
        assertEquals(1, observe(detector, key = "item-b", at = 2_600).increment)
        assertEquals(0, observe(detector, key = "item-a", at = 3_000, stablePageIndex = 0).increment)
        assertEquals(0, observe(detector, key = "item-a", at = 3_600).increment)
    }

    @Test fun adItemsAreNotCounted() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observeWithAd(detector, key = "sponsored-item", at = 2_000, stablePageIndex = 1).increment)
        assertEquals(0, observeWithAd(detector, key = "sponsored-item", at = 2_600, stablePageIndex = 1).increment)
        assertEquals(0, observe(detector, key = "item-b", at = 3_000, stablePageIndex = 1).increment)
        assertEquals(1, observe(detector, key = "item-b", at = 3_700, stablePageIndex = 1).increment)
    }

    @Test fun realItemAfterAdIsStillCounted() {
        val detector = ShortVideoSessionDetector()
        assertEquals(0, observeWithAd(detector, key = "ad-item", at = 1_000, stablePageIndex = 0).increment)
        assertEquals(0, observe(detector, key = "item-a", at = 2_000, stablePageIndex = 0).increment)
        assertEquals(1, observe(detector, key = "item-a", at = 2_600, stablePageIndex = 0).increment)
    }

    @Test fun feedExitResetsWatchedKeys() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        detector.feedExited()
        assertEquals(0, observe(detector, key = "item-a", at = 3_000, stablePageIndex = 0).increment)
        assertEquals(1, observe(detector, key = "item-a", at = 3_600, stablePageIndex = 0).increment)
    }

    @Test fun youtubeChangedViewerItemCountsAfterCandidateStabilizesWithoutScrollIndexes() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector, Platform.YOUTUBE, "short-a", pageIndex = -1)

        assertEquals(0, observe(detector, Platform.YOUTUBE, "short-b", 2_000).increment)
        assertEquals(0, observe(detector, Platform.YOUTUBE, "short-c", 2_200).increment)
        assertEquals(0, observe(detector, Platform.YOUTUBE, "short-c", 2_500).increment)
        assertEquals(1, observe(detector, Platform.YOUTUBE, "short-c", 2_800).increment)
        assertEquals(0, observe(detector, Platform.YOUTUBE, "short-c", 3_000).increment)
    }

    @Test fun youtubeViewerScrollPlusChangedStableCandidateConfirmsOneNewShortWithoutPageIndexes() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector, Platform.YOUTUBE, "short-a", pageIndex = -1)

        assertEquals(
            0,
            observe(detector, Platform.YOUTUBE, "short-b", 2_000, viewerScrollObserved = true).increment
        )
        assertEquals(1, observe(detector, Platform.YOUTUBE, "short-b", 2_600).increment)
        assertEquals(
            0,
            observe(detector, Platform.YOUTUBE, "short-b-refresh", 2_800, viewerScrollObserved = true).increment
        )
    }

    @Test fun youtubeViewerScrollWithSameCandidateDoesNotCount() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector, Platform.YOUTUBE, "short-a", pageIndex = -1)

        assertEquals(
            0,
            observe(detector, Platform.YOUTUBE, "short-a", 2_000, viewerScrollObserved = true).increment
        )
        assertEquals(0, observe(detector, Platform.YOUTUBE, "short-a", 2_600).increment)
    }

    @Test fun youtubeCandidateAfterExpiredViewerScrollStillNeedsFullStabilization() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector, Platform.YOUTUBE, "short-a", pageIndex = -1)
        assertEquals(
            0,
            observe(detector, Platform.YOUTUBE, "short-b", 2_000, viewerScrollObserved = true).increment
        )
        assertEquals(0, observe(detector, Platform.YOUTUBE, "short-b", 3_801).increment)
        assertEquals(1, observe(detector, Platform.YOUTUBE, "short-b", 4_401).increment)
    }

    @Test fun confirmedSessionSurvivesEvidenceGapUntilFeedExit() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector, Platform.YOUTUBE, "short-a", pageIndex = -1)
        assertEquals(true, detector.hasConfirmedActiveSession(Platform.YOUTUBE))
        detector.evidenceUnavailable()
        assertEquals(true, detector.hasConfirmedActiveSession(Platform.YOUTUBE))
        detector.feedExited()
        assertEquals(false, detector.hasConfirmedActiveSession(Platform.YOUTUBE))
    }

    @Test fun noCandidateAndFeedExitNeverCountAndReentryCountsInitialItem() {
        val detector = ShortVideoSessionDetector()
        assertEquals(0, observe(detector, key = null, at = 100).increment)
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = null, at = 2_000, feed = false).increment)
        detector.feedExited()
        confirmFirst(detector, key = "item-c")
    }

    @Test fun blankOrUnavailableHierarchyBreaksCandidateStabilityWithoutLosingRecentPageEvidence() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        assertEquals(0, observe(detector, key = "item-b", at = 2_000, stablePageIndex = 1).increment)
        assertEquals(0, observe(detector, key = null, at = 2_500).increment)
        assertEquals(0, observe(detector, key = "item-b", at = 2_600).increment)
        assertEquals(1, observe(detector, key = "item-b", at = 3_200).increment)
    }

    @Test fun uncertainHierarchyCancelsCandidateWithoutForgettingConfirmedActiveItem() {
        val detector = ShortVideoSessionDetector()
        confirmFirst(detector)
        detector.evidenceUnavailable()
        val resumed = observe(detector, key = "item-a", at = 2_000)
        assertEquals(0, resumed.increment)
        assertEquals("same_active_item", resumed.reason)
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

    @Test fun initialCandidateRetainsItsPageIndexWhenStabilizationRunsWithoutAnEvent() {
        val detector = ShortVideoSessionDetector()
        assertEquals(0, observe(detector, key = "item-a", at = 1_000, stablePageIndex = 0).increment)
        assertEquals(1, observe(detector, key = "item-a", at = 1_600).increment)
    }

    @Test fun pageIndexFallbackCountsUnlabeledItemOncePerSession() {
        val detector = ShortVideoSessionDetector()
        // Same unlabeled page index (stablePageIndex=5), service generates "page:5" fallback key
        assertEquals(0, observe(detector, key = "page:5", at = 1_000, stablePageIndex = 5).increment)
        assertEquals(1, observe(detector, key = "page:5", at = 1_600, stablePageIndex = 5).increment)
        // Repeated evidence for same page index is not recounted
        assertEquals(0, observe(detector, key = "page:5", at = 2_000, stablePageIndex = 5).increment)
        assertEquals(0, observe(detector, key = "page:5", at = 2_500, stablePageIndex = 5).increment)
    }

    @Test fun pageIndexFallbackCountsDifferentPagesSeparately() {
        val detector = ShortVideoSessionDetector()
        assertEquals(0, observe(detector, key = "page:0", at = 1_000, stablePageIndex = 0).increment)
        assertEquals(1, observe(detector, key = "page:0", at = 1_600, stablePageIndex = 0).increment)
        // Different unlabeled page index is a new item
        assertEquals(0, observe(detector, key = "page:1", at = 2_000, stablePageIndex = 1).increment)
        assertEquals(1, observe(detector, key = "page:1", at = 2_600, stablePageIndex = 1).increment)
    }

    @Test fun pageIndexFallbackDedupSurvivesLabelChange() {
        val detector = ShortVideoSessionDetector()
        // First with a label-based key on page 3
        assertEquals(0, observe(detector, key = "labeled-item", at = 1_000, stablePageIndex = 3).increment)
        assertEquals(1, observe(detector, key = "labeled-item", at = 1_600, stablePageIndex = 3).increment)
        // Same page index but now unlabeled → service generates "page:3" fallback key
        // Same page/video → no page transition → not recounted
        assertEquals(0, observe(detector, key = "page:3", at = 2_000, stablePageIndex = 3).increment)
        assertEquals("content_change_without_page_transition", observe(detector, key = "page:3", at = 2_600, stablePageIndex = 3).reason)
        // New page index with a label → new item counted
        assertEquals(0, observe(detector, key = "other-item", at = 3_000, stablePageIndex = 4).increment)
        assertEquals(1, observe(detector, key = "other-item", at = 3_600, stablePageIndex = 4).increment)
    }

    @Test fun pageIndexFallbackIsClearedOnFeedExit() {
        val detector = ShortVideoSessionDetector()
        assertEquals(0, observe(detector, key = "page:7", at = 1_000, stablePageIndex = 7).increment)
        assertEquals(1, observe(detector, key = "page:7", at = 1_600, stablePageIndex = 7).increment)
        detector.feedExited()
        // New feed visit: same unlabeled page index counts again
        assertEquals(0, observe(detector, key = "page:7", at = 3_000, stablePageIndex = 7).increment)
        assertEquals(1, observe(detector, key = "page:7", at = 3_600, stablePageIndex = 7).increment)
    }

    @Test fun nullKeyWithoutStablePageIndexIsNeverCounted() {
        val detector = ShortVideoSessionDetector()
        assertEquals(0, observe(detector, key = null, at = 1_000).increment)
        assertEquals(0, observe(detector, key = null, at = 1_600).increment)
        assertEquals(0, observe(detector, key = null, at = 2_200).increment)
    }

    @Test fun youtubeUnlabeledShortsCountedViaPageIndexFallback() {
        val detector = ShortVideoSessionDetector()
        // YouTube shorts with no readable labels, identified only by stable page index
        // Service generates "page:0" / "page:1" fallback keys
        assertEquals(0, observe(detector, Platform.YOUTUBE, key = "page:0", at = 1_000, stablePageIndex = 0).increment)
        assertEquals(1, observe(detector, Platform.YOUTUBE, key = "page:0", at = 1_600, stablePageIndex = 0).increment)
        // Same page index again → not recounted
        assertEquals(0, observe(detector, Platform.YOUTUBE, key = "page:0", at = 2_000, stablePageIndex = 0).increment)
        // New unlabeled page index → counted once
        assertEquals(0, observe(detector, Platform.YOUTUBE, key = "page:1", at = 2_600, stablePageIndex = 1).increment)
        assertEquals(1, observe(detector, Platform.YOUTUBE, key = "page:1", at = 3_200, stablePageIndex = 1).increment)
    }
}
