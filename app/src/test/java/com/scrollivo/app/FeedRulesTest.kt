package com.scrollivo.app

import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.FeedRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedRulesTest {
    @Test fun youtubeShortsPlayerIdsAreRecognized() {
        assertTrue(
            FeedRules.isShortFeedHierarchy(
                Platform.YOUTUBE,
                listOf("com.google.android.youtube:id/shorts_player_container"),
                listOf("android.view.View"),
                emptyList()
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
                listOf("Shorts")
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
}
