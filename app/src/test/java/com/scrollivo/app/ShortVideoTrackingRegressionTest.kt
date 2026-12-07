package com.scrollivo.app

import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.FeedRules
import com.scrollivo.app.engine.ShortVideoSessionDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortVideoTrackingRegressionTest {
    @Test fun advertisementDetectionUsesOnlyStructuralMetadata() {
        assertTrue(
            FeedRules.isAdvertisement(
                viewIds = listOf("com.instagram.android:id/sponsored_label"),
                classNames = emptyList()
            )
        )
        assertTrue(
            FeedRules.isAdvertisement(
                viewIds = emptyList(),
                classNames = listOf("com.example.AdDisclosureView")
            )
        )
        assertFalse(
            FeedRules.isAdvertisement(
                viewIds = listOf("com.instagram.android:id/reel_caption"),
                classNames = listOf("com.example.LoadAdapterView")
            )
        )
    }

    @Test fun fullScreenViewerTransitionUsesDestinationPageIndex() {
        assertEquals(
            1,
            FeedRules.stableViewerPageIndex(
                fromIndex = 0,
                toIndex = 1,
                itemCount = 12,
                fullScreenScrollableSource = true,
                viewerInSourcePath = true
            )
        )
        assertNull(
            FeedRules.stableViewerPageIndex(
                fromIndex = 0,
                toIndex = 1,
                itemCount = 12,
                fullScreenScrollableSource = false,
                viewerInSourcePath = true
            )
        )
        assertNull(
            FeedRules.stableViewerPageIndex(
                fromIndex = 0,
                toIndex = 12,
                itemCount = 12,
                fullScreenScrollableSource = true,
                viewerInSourcePath = true
            )
        )
    }

    @Test fun snapchatSpotlightStrongHierarchyNeedsBothObservedViewerIds() {
        assertTrue(
            FeedRules.hasStrongSnapchatSpotlightEvidence(
                listOf(
                    "com.snapchat.android:id/spotlight_container",
                    "com.snapchat.android:id/opera_viewer"
                )
            )
        )
        assertFalse(
            FeedRules.hasStrongSnapchatSpotlightEvidence(
                listOf("com.snapchat.android:id/spotlight_container")
            )
        )
        assertEquals(
            FeedRules.ViewerEvidence.ACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.SNAPCHAT,
                listOf(
                    "com.snapchat.android:id/spotlight_container",
                    "com.snapchat.android:id/opera_viewer"
                ),
                listOf("android.widget.FrameLayout"),
                emptyList()
            )
        )
    }

    @Test fun youtubePageScrollSourceIsLimitedToObservedShortsViewerNodes() {
        // Previously observed scroll sources
        assertTrue(
            FeedRules.isYouTubePageScrollSource(
                "com.google.android.youtube:id/reel_player_underlay"
            )
        )
        assertTrue(
            FeedRules.isYouTubePageScrollSource(
                "com.google.android.youtube:id/reel_recycler"
            )
        )
        // Newly added viewer container IDs that can emit scroll events
        assertTrue(
            FeedRules.isYouTubePageScrollSource(
                "com.google.android.youtube:id/shorts_player_view"
            )
        )
        assertTrue(
            FeedRules.isYouTubePageScrollSource(
                "com.google.android.youtube:id/reel_watch_fragment_root"
            )
        )
        assertTrue(
            FeedRules.isYouTubePageScrollSource(
                "com.google.android.youtube:id/shorts_player_page_container"
            )
        )
        assertTrue(
            FeedRules.isYouTubePageScrollSource(
                "com.google.android.youtube:id/shorts_player_container"
            )
        )
        // Non-viewer IDs should not be recognized as scroll sources
        assertFalse(
            FeedRules.isYouTubePageScrollSource(
                "com.example:id/player_underlay"
            )
        )
        assertFalse(
            FeedRules.isYouTubePageScrollSource(
                "com.google.android.youtube:id/home_feed"
            )
        )
    }

    @Test fun youtubeViewerEventPathUsesExactPageAndViewerAncestors() {
        // Paths with genuine Shorts viewer roots + page content (no non-viewer markers) should return true
        assertTrue(
            FeedRules.hasYouTubeViewerEventPath(
                listOf(
                    "com.google.android.youtube:id/reel_player_page_container",
                    "com.google.android.youtube:id/reel_recycler",
                    "com.google.android.youtube:id/reel_watch_fragment_root"
                )
            )
        )
        assertTrue(
            FeedRules.hasYouTubeViewerEventPath(
                listOf(
                    "com.google.android.youtube:id/reel_player_footer_container",
                    "com.google.android.youtube:id/reel_player_overlay_container",
                    "com.google.android.youtube:id/reel_player_overlay_root",
                    "com.google.android.youtube:id/reel_player_page_content",
                    "com.google.android.youtube:id/reel_player_page_container",
                    "com.google.android.youtube:id/reel_recycler",
                    "com.google.android.youtube:id/reel_watch_fragment_root"
                )
            )
        )
        // Paths with genuine Shorts viewer roots + page content should return true, even when
        // generic browse/pane containers also appear in the ancestor chain (observed on device).
        assertTrue(
            FeedRules.hasYouTubeViewerEventPath(
                listOf(
                    "com.google.android.youtube:id/reel_player_underlay",
                    "com.google.android.youtube:id/reel_watch_fragment_root",
                    "com.google.android.youtube:id/pane_fragment_contents"
                )
            )
        )
        // A path with only generic containers (underlay + browse coordinator) has no genuine
        // Shorts viewer root and must not confirm a Shorts viewer event.
        assertFalse(
            FeedRules.hasYouTubeViewerEventPath(
                listOf(
                    "com.google.android.youtube:id/reel_player_underlay",
                    "com.google.android.youtube:id/browse_fragment_layout_coordinator_layout"
                )
            )
        )
        // Paths with ONLY generic browse/pane containers and no genuine Shorts viewer root should return false
        assertFalse(
            FeedRules.hasYouTubeViewerEventPath(
                listOf(
                    "com.google.android.youtube:id/pane_fragment_contents",
                    "com.google.android.youtube:id/browse_fragment_layout_coordinator_layout"
                )
            )
        )
        // Observed on device: real Shorts event path with generic pane containers plus the
        // watch-while / next-gen layout roots.
        assertTrue(
            FeedRules.hasYouTubeViewerEventPath(
                listOf(
                    "com.google.android.youtube:id/browse_fragment_layout_coordinator_layout",
                    "com.google.android.youtube:id/pane_fragment_container",
                    "com.google.android.youtube:id/watch_while_layout_coordinator_layout",
                    "com.google.android.youtube:id/next_gen_watch_container_layout"
                )
            )
        )
        // Insufficient path (only fragment root, no page container or player) should return false
        assertFalse(
            FeedRules.hasYouTubeViewerEventPath(
                listOf("com.google.android.youtube:id/reel_watch_fragment_root")
            )
        )
    }

    @Test fun youtubeBottomNavigationPathIsRecognizedWithoutReadingLabels() {
        assertTrue(
            FeedRules.isYouTubeNavigationEventPath(
                listOf(
                    "com.google.android.youtube:id/pivot_bar",
                    "com.google.android.youtube:id/bottom_bar_container"
                )
            )
        )
        assertFalse(
            FeedRules.isYouTubeNavigationEventPath(
                listOf(
                    "com.google.android.youtube:id/reel_player_underlay",
                    "com.google.android.youtube:id/reel_watch_fragment_root"
                )
            )
        )
    }

    @Test fun youtubeDelegatedOverlayIsRecognizedAsStructuralAdMetadata() {
        val observedAdMarker = listOf("com.google.android.youtube:id/reel_player_delegated_overlay")

        assertTrue(FeedRules.isAdvertisement(Platform.YOUTUBE, observedAdMarker, emptyList()))
        assertFalse(FeedRules.isAdvertisement(Platform.INSTAGRAM, observedAdMarker, emptyList()))
        assertFalse(
            FeedRules.isAdvertisement(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/reel_player_footer_container"),
                emptyList()
            )
        )
    }

    @Test fun youtubeDelegatedOverlayMarkerIsScopedToActiveShortsViewer() {
        val marker = "com.google.android.youtube:id/reel_player_delegated_overlay"

        assertTrue(FeedRules.isYouTubeDelegatedOverlayAdMarker(marker, insideShortsViewer = true))
        assertFalse(FeedRules.isYouTubeDelegatedOverlayAdMarker(marker, insideShortsViewer = false))
        assertFalse(
            FeedRules.isYouTubeDelegatedOverlayAdMarker(
                "com.google.android.youtube:id/reel_player_overlay_root",
                insideShortsViewer = true
            )
        )
    }

    @Test fun youtubeAdMarkerScanCanAnchorAtTheObservedShortsViewerRoot() {
        assertTrue(
            FeedRules.isYouTubeAdMarkerScanRoot(
                "com.google.android.youtube:id/reel_watch_fragment_root"
            )
        )
        assertTrue(
            FeedRules.isYouTubeAdMarkerScanRoot(
                "com.google.android.youtube:id/reel_player_page_container"
            )
        )
        assertFalse(
            FeedRules.isYouTubeAdMarkerScanRoot(
                "com.google.android.youtube:id/reel_player_underlay"
            )
        )
        assertFalse(
            FeedRules.isYouTubeAdMarkerScanRoot(
                "com.google.android.youtube:id/bottom_bar_container"
            )
        )
    }

    @Test fun youtubeDelegatedOverlayAdMarkerInEventAncestorIsDetected() {
        val eventAncestorIds =
            listOf("com.google.android.youtube:id/reel_player_delegated_overlay")

        assertTrue(
            FeedRules.isAdvertisementFromEventPath(
                Platform.YOUTUBE,
                emptyList(),
                emptyList(),
                eventAncestorIds,
                emptyList()
            )
        )
        assertFalse(
            FeedRules.isAdvertisementFromEventPath(
                Platform.INSTAGRAM,
                emptyList(),
                emptyList(),
                eventAncestorIds,
                emptyList()
            )
        )
        assertFalse(
            FeedRules.isAdvertisementFromEventPath(
                Platform.YOUTUBE,
                emptyList(),
                emptyList(),
                listOf("com.google.android.youtube:id/reel_player_overlay_root"),
                emptyList()
            )
        )
    }

    @Test fun snapchatCardAdAndAdSlugMarkersAreDetected() {
        // Snapchat's observed ad markers in Spotlight viewer
        assertTrue(
            FeedRules.isAdvertisement(
                Platform.SNAPCHAT,
                listOf("com.snapchat.android:id/sc_composer_cleared_card_ad_slug"),
                emptyList()
            )
        )
        assertTrue(
            FeedRules.isAdvertisement(
                Platform.SNAPCHAT,
                listOf("com.snapchat.android:id/card_ad_container"),
                emptyList()
            )
        )
        assertTrue(
            FeedRules.isAdvertisement(
                Platform.SNAPCHAT,
                listOf("com.snapchat.android:id/ad_slug_marker"),
                emptyList()
            )
        )
        // Non-ad markers should not trigger
        assertFalse(
            FeedRules.isAdvertisement(
                Platform.SNAPCHAT,
                listOf("com.snapchat.android:id/spotlight_container"),
                emptyList()
            )
        )
        assertFalse(
            FeedRules.isAdvertisement(
                Platform.SNAPCHAT,
                listOf("com.snapchat.android:id/opera_viewer"),
                emptyList()
            )
        )
        // Should not detect on other platforms
        assertFalse(
            FeedRules.isAdvertisement(
                Platform.YOUTUBE,
                listOf("com.snapchat.android:id/sc_composer_cleared_card_ad_slug"),
                emptyList()
            )
        )
    }

    @Test fun facebookSponsoredAndAdMarkersAreDetected() {
        // Facebook's observed ad markers in Reels viewer
        assertTrue(
            FeedRules.isAdvertisement(
                Platform.FACEBOOK,
                listOf("com.facebook.katana:id/sponsored_label"),
                emptyList()
            )
        )
        assertTrue(
            FeedRules.isAdvertisement(
                Platform.FACEBOOK,
                listOf("com.facebook.katana:id/ad_container"),
                emptyList()
            )
        )
        assertTrue(
            FeedRules.isAdvertisement(
                Platform.FACEBOOK,
                listOf("com.facebook.katana:id/native_ad_view"),
                emptyList()
            )
        )
        // Non-ad markers should not trigger
        assertFalse(
            FeedRules.isAdvertisement(
                Platform.FACEBOOK,
                listOf("com.facebook.katana:id/reels_view_pager"),
                emptyList()
            )
        )
        assertFalse(
            FeedRules.isAdvertisement(
                Platform.FACEBOOK,
                listOf("com.facebook.katana:id/reels_container"),
                emptyList()
            )
        )
        // Should not detect on other platforms
        assertFalse(
            FeedRules.isAdvertisement(
                Platform.YOUTUBE,
                listOf("com.facebook.katana:id/sponsored_label"),
                emptyList()
            )
        )
    }

    @Test fun candidateKeyPrefersUniqueIdThenFallsBackToVerifiedPageIndex() {
        assertEquals("unique:video-a", FeedRules.stableCandidateKey("video-a", 3))
        assertEquals("page:3", FeedRules.stableCandidateKey(null, 3))
        assertNull(FeedRules.stableCandidateKey(null, -1))
        assertNull(FeedRules.stableCandidateKey(" ", null))
        assertNull(FeedRules.stableCandidateKey("x".repeat(257), null))
    }

    @Test fun pageNodeIdentityIsOrderIndependentOpaqueAndRejectsEmptyIds() {
        val first = FeedRules.uniqueNodeIdentity(listOf("node-a", "node-b", "node-a"))
        val samePage = FeedRules.uniqueNodeIdentity(listOf("node-b", "node-a"))
        val differentPage = FeedRules.uniqueNodeIdentity(listOf("node-c"))

        assertEquals(first, samePage)
        assertNotEquals(first, differentPage)
        assertFalse(first!!.contains("node-a"))
        assertNull(FeedRules.uniqueNodeIdentity(emptyList()))
    }

    @Test fun youtubeItemIdentityIsReadOnlyFromActualPageContainers() {
        assertTrue(
            FeedRules.isYouTubeItemIdentityNode(
                "com.google.android.youtube:id/reel_player_page_container"
            )
        )
        assertTrue(
            FeedRules.isYouTubeItemIdentityNode(
                "com.google.android.youtube:id/shorts_player_page_container"
            )
        )
        assertFalse(
            FeedRules.isYouTubeItemIdentityNode(
                "com.google.android.youtube:id/reel_watch_fragment_root"
            )
        )
        assertTrue(
            FeedRules.isYouTubeStrongFullScreenViewerMarker(
                "com.google.android.youtube:id/reel_watch_fragment_root"
            )
        )
        assertTrue(
            FeedRules.isYouTubeStrongFullScreenViewerMarker(
                "com.google.android.youtube:id/reel_player_page_container"
            )
        )
        assertFalse(
            FeedRules.isYouTubeItemIdentityNode(
                "com.google.android.youtube:id/reel_time_bar"
            )
        )
        assertFalse(
            FeedRules.isYouTubeStrongFullScreenViewerMarker(
                "com.google.android.youtube:id/reel_time_bar"
            )
        )
        assertFalse(
            FeedRules.isYouTubeStrongFullScreenViewerMarker(
                "com.google.android.youtube:id/reel_recycler"
            )
        )
        assertEquals(
            FeedRules.ViewerEvidence.INACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf(
                    "com.google.android.youtube:id/results",
                    "com.google.android.youtube:id/reel_time_bar"
                ),
                listOf("android.view.ViewGroup"),
                emptyList()
            )
        )
    }

    @Test fun youtubePageNodeIdsDeduplicateRepeatedEventsAndBackwardForwardRevisits() {
        val detector = ShortVideoSessionDetector()
        fun observe(vararg pageNodeIds: String, at: Long) = detector.observe(
            Platform.YOUTUBE,
            ShortVideoSessionDetector.Observation(
                feedDetected = true,
                candidateKey = FeedRules.stableCandidateKey(
                    FeedRules.uniqueNodeIdentity(pageNodeIds.toList()),
                    pageIndex = null
                ),
                nowMs = at
            )
        )

        assertEquals(0, observe("node-a", "node-a-2", at = 1_000).increment)
        assertEquals(1, observe("node-a", "node-a-2", at = 1_600).increment)
        assertEquals(0, observe("node-a", "node-a-2", at = 1_700).increment)

        assertEquals(0, observe("node-b", "node-b-2", at = 2_000).increment)
        assertEquals(1, observe("node-b", "node-b-2", at = 2_600).increment)

        assertEquals(0, observe("node-a", "node-a-2", at = 3_000).increment)
        assertEquals(0, observe("node-a", "node-a-2", at = 3_600).increment)
    }

    @Test fun snapchatPageNodeIdsDeduplicateRepeatedEventsAndBackwardForwardRevisits() {
        val detector = ShortVideoSessionDetector()
        fun observe(vararg pageNodeIds: String, at: Long, viewerScrollObserved: Boolean = false) =
            detector.observe(
                Platform.SNAPCHAT,
                ShortVideoSessionDetector.Observation(
                    feedDetected = true,
                    candidateKey = FeedRules.stableCandidateKey(
                        FeedRules.uniqueNodeIdentity(pageNodeIds.toList()),
                        pageIndex = null
                    ),
                    nowMs = at,
                    viewerScrollObserved = viewerScrollObserved
                )
            )

        assertEquals(0, observe("page-a", "view-a", at = 1_000).increment)
        assertEquals(1, observe("page-a", "view-a", at = 1_600).increment)
        assertEquals(0, observe("page-a", "view-a", at = 1_700).increment)

        assertEquals(0, observe("page-b", "view-b", at = 2_000, viewerScrollObserved = true).increment)
        assertEquals(1, observe("page-b", "view-b", at = 2_600, viewerScrollObserved = true).increment)

        assertEquals(0, observe("page-a", "view-a", at = 3_000, viewerScrollObserved = true).increment)
        assertEquals(0, observe("page-a", "view-a", at = 3_600, viewerScrollObserved = true).increment)
    }
}
