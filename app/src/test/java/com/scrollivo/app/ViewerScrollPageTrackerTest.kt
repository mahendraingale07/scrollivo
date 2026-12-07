package com.scrollivo.app

import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.FeedRules
import com.scrollivo.app.engine.ShortVideoSessionDetector
import com.scrollivo.app.engine.ViewerScrollPageTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ViewerScrollPageTrackerTest {
    @Test fun commitsOnlyAfterNearFullViewerOffsetReturnsToRest() {
        val tracker = ViewerScrollPageTracker()
        assertEquals(0, tracker.beginVisit())

        listOf(377, 688, 1_000, 1_312, 2_117).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertEquals(1, tracker.observe(0, VIEWPORT_HEIGHT))
        assertNull(tracker.observe(0, VIEWPORT_HEIGHT))
        assertEquals(1, tracker.currentPageIndex())
    }

    @Test fun ignoresPartialSwipesAndCommitsBackwardTransitions() {
        val tracker = ViewerScrollPageTracker()
        tracker.beginVisit()

        listOf(348, 660, 971, 1_283, 1_900).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertNull(tracker.observe(0, VIEWPORT_HEIGHT))
        assertEquals(0, tracker.currentPageIndex())

        listOf(-348, -660, -971, -1_283, -2_107).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertEquals(-1, tracker.observe(0, VIEWPORT_HEIGHT))
        assertNull(tracker.observe(0, VIEWPORT_HEIGHT))
    }

    @Test fun forwardBackwardForwardRevisitsCountEachRelativePageOnce() {
        val tracker = ViewerScrollPageTracker()
        val detector = ShortVideoSessionDetector()
        var now = 1_000L

        fun observePage(pageIndex: Int, viewerScrollObserved: Boolean): Int {
            val pageKey = FeedRules.stableCandidateKey(null, pageIndex)
                ?: FeedRules.relativeViewerPageKey(pageIndex)
            val result = detector.observe(
                Platform.SNAPCHAT,
                ShortVideoSessionDetector.Observation(
                    feedDetected = true,
                    candidateKey = pageKey,
                    nowMs = now,
                    stablePageIndex = pageIndex.takeIf { it >= 0 },
                    viewerScrollObserved = viewerScrollObserved
                )
            )
            now += 600
            return result.increment
        }

        var page = tracker.beginVisit()
        assertEquals(0, observePage(page, viewerScrollObserved = false))
        assertEquals(1, observePage(page, viewerScrollObserved = false))

        listOf(377, 688, 1_000, 1_312, 2_117).forEach { tracker.observe(it, VIEWPORT_HEIGHT) }
        page = tracker.observe(0, VIEWPORT_HEIGHT)!!
        assertEquals(0, observePage(page, viewerScrollObserved = true))
        assertEquals(1, observePage(page, viewerScrollObserved = true))

        listOf(-348, -660, -971, -1_283, -2_107).forEach { tracker.observe(it, VIEWPORT_HEIGHT) }
        page = tracker.observe(0, VIEWPORT_HEIGHT)!!
        assertEquals(0, observePage(page, viewerScrollObserved = true))
        assertEquals(0, observePage(page, viewerScrollObserved = true))

        listOf(377, 688, 1_000, 1_312, 2_117).forEach { tracker.observe(it, VIEWPORT_HEIGHT) }
        page = tracker.observe(0, VIEWPORT_HEIGHT)!!
        assertEquals(0, observePage(page, viewerScrollObserved = true))
        assertEquals(0, observePage(page, viewerScrollObserved = true))
    }

    @Test fun youtubeOffsetsFromObservedPlayerCommitForwardAndReversePages() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.45f,
            restingTolerancePx = 24
        )
        assertEquals(0, tracker.beginVisit())

        listOf(311, 592, 935, 1_246).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertEquals(1, tracker.observe(0, VIEWPORT_HEIGHT))
        assertEquals(1, tracker.currentPageIndex())

        listOf(-343, -623, -966, -1_278).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertEquals(0, tracker.observe(0, VIEWPORT_HEIGHT))
        assertEquals(0, tracker.currentPageIndex())
    }

    @Test fun youtubeUnderlayCanReturnWithinConfiguredRestTolerance() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.45f,
            restingTolerancePx = 24
        )
        tracker.beginVisit()

        listOf(311, 592, 935, 1_246).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertEquals(1, tracker.observe(12, VIEWPORT_HEIGHT))
        listOf(-343, -623, -966, -1_278).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertEquals(0, tracker.observe(-7, VIEWPORT_HEIGHT))
    }

    @Test fun youtubePartialOffsetDoesNotCreateAPageTransition() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.45f,
            restingTolerancePx = 24
        )
        tracker.beginVisit()

        listOf(160, 430, 720, 900).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertNull(tracker.observe(0, VIEWPORT_HEIGHT))
        assertEquals(0, tracker.currentPageIndex())
    }

    @Test fun youtubeForwardBackwardForwardRevisitsAreDeduplicated() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.45f,
            restingTolerancePx = 24
        )
        val detector = ShortVideoSessionDetector()
        var now = 1_000L

        fun observePage(pageIndex: Int, viewerScrollObserved: Boolean): Int {
            val key = FeedRules.stableCandidateKey(null, pageIndex)
                ?: FeedRules.relativeViewerPageKey(pageIndex)
            val result = detector.observe(
                Platform.YOUTUBE,
                ShortVideoSessionDetector.Observation(
                    feedDetected = true,
                    candidateKey = key,
                    nowMs = now,
                    stablePageIndex = pageIndex.takeIf { it >= 0 },
                    viewerScrollObserved = viewerScrollObserved
                )
            )
            now += 600
            return result.increment
        }

        var page = tracker.beginVisit()
        assertEquals(0, observePage(page, viewerScrollObserved = false))
        assertEquals(1, observePage(page, viewerScrollObserved = false))

        listOf(311, 592, 935, 1_246).forEach { tracker.observe(it, VIEWPORT_HEIGHT) }
        page = tracker.observe(0, VIEWPORT_HEIGHT)!!
        assertEquals(0, observePage(page, viewerScrollObserved = true))
        assertEquals(1, observePage(page, viewerScrollObserved = true))

        listOf(-343, -623, -966, -1_278).forEach { tracker.observe(it, VIEWPORT_HEIGHT) }
        page = tracker.observe(0, VIEWPORT_HEIGHT)!!
        assertEquals(0, observePage(page, viewerScrollObserved = true))
        assertEquals(0, observePage(page, viewerScrollObserved = true))

        listOf(311, 592, 935, 1_246).forEach { tracker.observe(it, VIEWPORT_HEIGHT) }
        page = tracker.observe(0, VIEWPORT_HEIGHT)!!
        assertEquals(0, observePage(page, viewerScrollObserved = true))
        assertEquals(0, observePage(page, viewerScrollObserved = true))
    }

    @Test fun youtubeQualifiedForwardSwipeSurvivesSmallOppositeDirectionRecoil() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.4f,
            restingTolerancePx = 24,
            maximumReversalRecoilFraction = 0.12f
        )
        tracker.beginVisit()

        listOf(276, 525, 828, 1_105).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertNull(
            tracker.observe(
                scrollY = -104,
                viewportHeight = VIEWPORT_HEIGHT,
                scrollDeltaY = -1_209
            )
        )
        assertEquals(
            1,
            tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = 104)
        )
        assertEquals(1, tracker.currentPageIndex())
    }

    @Test fun youtubeLargeOppositeMovementStartsANewExcursion() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.4f,
            restingTolerancePx = 24,
            maximumReversalRecoilFraction = 0.12f
        )
        tracker.beginVisit()

        listOf(276, 525, 828, 1_105).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertNull(
            tracker.observe(
                scrollY = -400,
                viewportHeight = VIEWPORT_HEIGHT,
                scrollDeltaY = -1_209
            )
        )
        assertNull(tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = -104))
        assertEquals(0, tracker.currentPageIndex())
    }

    @Test fun resetStartsANewVisitAtTheInitialRelativePosition() {
        val tracker = ViewerScrollPageTracker()
        tracker.beginVisit()
        listOf(377, 688, 1_000, 1_312, 2_117).forEach { tracker.observe(it, VIEWPORT_HEIGHT) }
        assertEquals(1, tracker.observe(0, VIEWPORT_HEIGHT))

        tracker.reset()
        assertNull(tracker.currentPageIndex())
        assertEquals(0, tracker.beginVisit())
    }

    @Test fun youtubeRecyclerRestDeltaConfirmsObservedForwardAndReversePageTransitions() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.4f,
            restingTolerancePx = 24
        )
        tracker.beginVisit()

        listOf(175, 350, 524, 699, 874).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertEquals(
            1,
            tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = 1_048)
        )

        listOf(-175, -350, -524, -699, -874).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertEquals(
            0,
            tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = -1_048)
        )
    }

    @Test fun youtubePartialSwipeStillNeedsAQualifyingRestingDelta() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.4f,
            restingTolerancePx = 24
        )
        tracker.beginVisit()

        listOf(160, 430, 720, 874).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertNull(tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT))
        assertEquals(0, tracker.currentPageIndex())

        listOf(160, 430, 720, 874).forEach { offset ->
            assertNull(tracker.observe(offset, VIEWPORT_HEIGHT))
        }
        assertNull(
            tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = -1_048)
        )
        assertEquals(0, tracker.currentPageIndex())
    }

    @Test fun youtubeObservedOffsetBounceCommitsSettledForwardAndReversePages() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.3f,
            restingTolerancePx = 24,
            maximumReversalRecoilFraction = 0.3f
        )
        tracker.beginVisit()

        assertNull(tracker.observe(scrollY = 766, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = 766))
        assertNull(tracker.observe(scrollY = -717, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = -1_483))
        assertEquals(1, tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = 717))

        assertNull(tracker.observe(scrollY = -766, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = -766))
        assertNull(tracker.observe(scrollY = 717, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = 1_483))
        assertEquals(0, tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = -717))
        assertEquals(0, tracker.currentPageIndex())
    }

    @Test fun youtubeObservedShorterOffsetCommitsSettledPage() {
        val tracker = ViewerScrollPageTracker(
            minimumTransitionFraction = 0.2f,
            restingTolerancePx = 24,
            maximumReversalRecoilFraction = 0.3f
        )
        tracker.beginVisit()

        assertNull(tracker.observe(scrollY = 280, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = 280))
        assertNull(tracker.observe(scrollY = 572, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = 292))
        assertNull(tracker.observe(scrollY = -145, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = -717))
        assertEquals(1, tracker.observe(scrollY = 0, viewportHeight = VIEWPORT_HEIGHT, scrollDeltaY = 145))
        assertEquals(1, tracker.currentPageIndex())
    }

    private companion object {
        const val VIEWPORT_HEIGHT = 2_412
    }
}
