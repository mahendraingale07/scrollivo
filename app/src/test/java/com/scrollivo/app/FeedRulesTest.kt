package com.scrollivo.app

import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.FeedRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedRulesTest {
    @Test fun youtubeShortsPlayerIdsAreRecognized() {
        assertTrue(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/shorts_player_container"),
                listOf("android.view.SurfaceView"),
                emptyList(),
                playerSurfaceInShortsViewer = true
            )
        )
    }

    @Test fun ambiguousReelRecyclerRequiresVideoPlayerEvidence() {
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/reel_recycler"),
                listOf("androidx.recyclerview.widget.RecyclerView"),
                listOf("Shorts")
            )
        )
        assertTrue(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/reel_recycler"),
                listOf("androidx.recyclerview.widget.RecyclerView", "android.view.SurfaceView"),
                listOf("Shorts"),
                playerSurfaceInShortsViewer = true
            )
        )
    }

    @Test fun explicitYoutubeShortsPlayerIdDoesNotRequireSurfaceClass() {
        assertTrue(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf(
                    "com.google.android.youtube:id/shorts_player_container",
                    "com.google.android.youtube:id/player_view"
                ),
                listOf("android.view.ViewGroup"),
                emptyList(),
                playerSurfaceInShortsViewer = false
            )
        )
    }

    @Test fun youtubeShortsLabelAloneDoesNotMatchHomeOrSearch() {
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/home_feed"),
                listOf("androidx.recyclerview.widget.RecyclerView"),
                listOf("Shorts", "Home", "Search")
            )
        )
    }

    @Test fun regularYoutubeVideoPlayerIsNotShortsFeed() {
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/player_view"),
                listOf("android.view.SurfaceView"),
                listOf("Video title", "Subscribe")
            )
        )
    }

    @Test fun genericShortsNavLabelAndRegularPlayerDoNotMatch() {
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/player_view", "com.google.android.youtube:id/home_feed"),
                listOf("android.view.SurfaceView", "androidx.recyclerview.widget.RecyclerView"),
                listOf("Shorts", "Home")
            )
        )
    }

    @Test fun commentsPanelSuppressesViewerContext() {
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf(
                    "com.google.android.youtube:id/shorts_player_container",
                    "com.google.android.youtube:id/shorts_comments_list",
                    "com.google.android.youtube:id/comment_composer"
                ),
                listOf("android.view.SurfaceView", "androidx.recyclerview.widget.RecyclerView", "android.widget.EditText"),
                listOf("Comments"),
                playerSurfaceInShortsViewer = true
            )
        )
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.INSTAGRAM,
                listOf("com.instagram.android:id/clips_viewer_view_pager", "com.instagram.android:id/comment_thread_list"),
                listOf("androidx.viewpager.widget.ViewPager", "androidx.recyclerview.widget.RecyclerView"),
                listOf("Comments")
            )
        )
        assertTrue(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf(
                    "com.google.android.youtube:id/reel_watch_fragment_root",
                    "com.google.android.youtube:id/shorts_comments_list"
                ),
                listOf("android.support.v7.widget.RecyclerView", "android.view.SurfaceView"),
                emptyList(),
                playerSurfaceInShortsViewer = true
            )
        )
    }

    @Test fun instagramFeedRequiresReelsSpecificHierarchy() {
        assertTrue(
            FeedRules.isShortFeedHierarchy(
                Platform.INSTAGRAM,
                listOf("com.instagram.android:id/clips_viewer_view_pager"),
                listOf("androidx.viewpager.widget.ViewPager"),
                emptyList()
            )
        )
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.INSTAGRAM,
                listOf("com.instagram.android:id/feed_list"),
                listOf("androidx.recyclerview.widget.RecyclerView"),
                listOf("Like", "Comment")
            )
        )
    }

    @Test fun instagramHomeClipFragmentsAndReelsTrayDoNotActivateViewer() {
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.INSTAGRAM,
                listOf(
                    "com.instagram.android:id/root_clips_layout",
                    "com.instagram.android:id/clips_viewer_fragment",
                    "com.instagram.android:id/reels_tray_container"
                ),
                listOf("androidx.viewpager.widget.ViewPager", "androidx.recyclerview.widget.RecyclerView"),
                listOf("Reels", "Like", "Comment")
            )
        )
    }



    @Test fun ambiguousYoutubeReelRecyclerStillRequiresPlayerEvidence() {
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/reel_recycler"),
                listOf("androidx.recyclerview.widget.RecyclerView"),
                listOf("Shorts"),
                playerSurfaceInShortsViewer = false
            )
        )
    }

    @Test fun fullScreenYoutubeReelRecyclerCanIdentifyShortsWithoutSurfaceClass() {
        assertTrue(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/reel_recycler"),
                listOf("androidx.recyclerview.widget.RecyclerView"),
                listOf("Shorts"),
                playerSurfaceInShortsViewer = false,
                viewerOccupiesScreen = true
            )
        )
    }

    @Test fun transientVideoSubtitleAndPlaybackNodesAreExcludedFromCandidateIdentity() {
        assertFalse(FeedRules.isStableCandidateLabelNode("com.google.android.youtube:id/subtitle"))
        assertFalse(FeedRules.isStableCandidateLabelNode("com.google.android.youtube:id/reel_time_bar"))
        assertFalse(FeedRules.isStableCandidateLabelNode("com.instagram.android:id/like_count"))
        assertTrue(FeedRules.isStableCandidateLabelNode("com.instagram.android:id/reel_caption"))
        assertTrue(FeedRules.isStableCandidateLabelNode(null))
    }

    @Test fun explicitShortsViewerOutranksSharedYouTubePlayerNode() {
        assertTrue(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf(
                    "com.google.android.youtube:id/reel_player_page_container",
                    "com.google.android.youtube:id/player_view"
                ),
                listOf("android.view.ViewGroup", "android.view.SurfaceView"),
                emptyList()
            )
        )
    }

    @Test fun youtubeHomeSignalStillOverridesShortsShelfNodes() {
        assertFalse(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf(
                    "com.google.android.youtube:id/home_feed",
                    "com.google.android.youtube:id/reel_recycler"
                ),
                listOf("androidx.recyclerview.widget.RecyclerView"),
                listOf("Shorts"),
                viewerOccupiesScreen = true
            )
        )
    }

    @Test fun knownInstagramHomeIsInactiveButMissingHierarchyIsUncertain() {
        assertEquals(
            FeedRules.ViewerEvidence.INACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.INSTAGRAM,
                listOf(
                    "com.instagram.android:id/reels_tray_container",
                    "com.instagram.android:id/main_feed_action_bar",
                    "com.instagram.android:id/row_feed_profile_header"
                ),
                listOf("androidx.recyclerview.widget.RecyclerView"),
                listOf("Reels")
            )
        )
        assertEquals(
            FeedRules.ViewerEvidence.UNCERTAIN,
            FeedRules.classifyShortFeedHierarchy(
                Platform.INSTAGRAM,
                listOf("com.instagram.android:id/main_tab_container"),
                listOf("android.view.ViewGroup"),
                emptyList()
            )
        )
    }

    @Test fun actualYoutubeHomeResultsHierarchyIsInactive() {
        assertEquals(
            FeedRules.ViewerEvidence.INACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf(
                    "com.google.android.youtube:id/results",
                    "com.google.android.youtube:id/player_view"
                ),
                listOf("android.support.v7.widget.RecyclerView", "android.view.SurfaceView"),
                listOf("Home", "Shorts")
            )
        )
    }

    @Test fun actualYoutubeShortsRootOverridesHiddenHomeResults() {
        assertEquals(
            FeedRules.ViewerEvidence.ACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/reel_watch_fragment_root"),
                listOf("android.view.ViewGroup"),
                emptyList(),
                structuralNonViewerViewIds = listOf("com.google.android.youtube:id/results")
            )
        )
    }

    @Test fun structuralInstagramHomeMarkerClassifiesHomeAsInactive() {
        assertEquals(
            FeedRules.ViewerEvidence.INACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.INSTAGRAM,
                emptyList(),
                emptyList(),
                emptyList(),
                structuralNonViewerViewIds = listOf("com.instagram.android:id/reels_tray_container")
            )
        )
    }

    @Test fun visibleInstagramViewerOutranksHiddenHomeMarker() {
        assertEquals(
            FeedRules.ViewerEvidence.ACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.INSTAGRAM,
                listOf("com.instagram.android:id/clips_viewer_view_pager"),
                listOf("androidx.viewpager.widget.ViewPager"),
                emptyList(),
                structuralNonViewerViewIds = listOf("com.instagram.android:id/main_feed_action_bar")
            )
        )
    }

    @Test fun commentsOverlayIsUncertainSoItDoesNotEndTheVideoSession() {
        assertEquals(
            FeedRules.ViewerEvidence.UNCERTAIN,
            FeedRules.classifyShortFeedHierarchy(
                Platform.INSTAGRAM,
                listOf(
                    "com.instagram.android:id/clips_viewer_view_pager",
                    "com.instagram.android:id/comment_thread_list"
                ),
                listOf("androidx.viewpager.widget.ViewPager", "androidx.recyclerview.widget.RecyclerView"),
                listOf("Comments")
            )
        )
    }

    @Test fun snapchatSpotlightViewerIdsObservedOnDeviceAreRecognized() {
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

    @Test fun onlyObservedSnapchatSpotlightIdsQualifyAsStructuralMarkers() {
        assertTrue(FeedRules.isSnapchatStrongSpotlightMarker("com.snapchat.android:id/spotlight_container"))
        assertTrue(FeedRules.isSnapchatStrongSpotlightMarker("com.snapchat.android:id/opera_viewer"))
        assertFalse(FeedRules.isSnapchatStrongSpotlightMarker("com.snapchat.android:id/sc_composer_cleared_card_ad_slug"))
        assertFalse(FeedRules.isSnapchatStrongSpotlightMarker("com.snapchat.android:id/camera_capture_button"))
        assertTrue(FeedRules.isSnapchatItemIdentityNode("com.snapchat.android:id/opera_viewer"))
        assertFalse(FeedRules.isSnapchatItemIdentityNode("com.snapchat.android:id/spotlight_container"))
        assertFalse(FeedRules.isSnapchatItemIdentityNode("com.snapchat.android:id/favorite"))
    }

    @Test fun snapchatAndFacebookAcceptFullscreenPagingEvidenceWithoutKnownIds() {
        listOf(Platform.SNAPCHAT, Platform.FACEBOOK).forEach { platform ->
            assertEquals(
                platform.name,
                FeedRules.ViewerEvidence.ACTIVE,
                FeedRules.classifyShortFeedHierarchy(
                    platform,
                    listOf("com.example:id/0_resource_name_obfuscated"),
                    listOf("androidx.viewpager2.widget.ViewPager2"),
                    emptyList(),
                    fullScreenPagingVideoViewer = true
                )
            )
            assertEquals(
                platform.name,
                FeedRules.ViewerEvidence.ACTIVE,
                FeedRules.classifyShortFeedHierarchy(
                    platform,
                    emptyList(),
                    emptyList(),
                    emptyList(),
                    fullScreenPagingVideoViewer = true,
                    structuralNonViewerViewIds = listOf("com.example:id/chat_list")
                )
            )
        }
    }

    @Test fun knownSnapchatAndFacebookNonViewerScreensOverridePagingFallback() {
        assertEquals(
            FeedRules.ViewerEvidence.INACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.SNAPCHAT,
                listOf("com.snapchat.android:id/chat_list"),
                listOf("androidx.viewpager2.widget.ViewPager2"),
                emptyList(),
                fullScreenPagingVideoViewer = true
            )
        )
        assertEquals(
            FeedRules.ViewerEvidence.INACTIVE,
            FeedRules.classifyShortFeedHierarchy(
                Platform.FACEBOOK,
                listOf("com.facebook.katana:id/news_feed"),
                listOf("androidx.viewpager.widget.ViewPager"),
                emptyList(),
                fullScreenPagingVideoViewer = true
            )
        )
    }
}
