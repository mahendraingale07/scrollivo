package com.scrollivo.app.engine

import com.scrollivo.app.domain.Platform

/**
 * Platform-specific feed evidence. Resource ids are best-effort: app releases and experiments change them.
 * Visible labels may contribute to ephemeral candidate identity and comments-panel detection; content is not logged or saved.
 */
object FeedRules {
    enum class ViewerEvidence { ACTIVE, INACTIVE, UNCERTAIN }

    private val instagramViewerIds = setOf(
        "clips_viewer_view_pager",
        "clips_viewer_fragment",
        "root_clips_layout"
    )
    private val instagramNonViewerIds = setOf(
        "reels_tray_container",
        "main_feed_action_bar",
        "row_feed_profile_header",
        "feed_list",
        "explore_grid",
        "search_results",
        "direct_inbox",
        "thread_list",
        "profile_header",
        "story_viewer",
        "stories_viewer",
        "live_viewer",
        "settings_container"
    )
    private val youtubeExplicitShortsViewerIds = setOf(
        "shorts_player_container",
        "shorts_player_view",
        "shorts_player_page_container",
        "reel_player_page_container",
        "reel_watch_fragment_root"
    )
    private val youtubeNonViewerIds = setOf(
        "home_feed",
        "browse_feed",
        "search_results",
        "subscriptions_feed",
        "library_feed",
        "results",
        "player_view",
        "watch_next",
        "comments_panel",
        "comment_thread",
        "channel_header"
    )
    private val idNames: Map<Platform, Set<String>> = mapOf(
        Platform.INSTAGRAM to instagramViewerIds,
        Platform.YOUTUBE to (youtubeExplicitShortsViewerIds + "reel_recycler")
    )
    private val transientCandidateNodeTokens = setOf(
        "subtitle", "time_bar", "seek_bar", "progress", "duration",
        "like_count", "comment_count", "view_count", "play_pause", "time_remaining"
    )

    /** Excludes changing playback controls and engagement counts from ephemeral item identity. */
    fun isStableCandidateLabelNode(viewId: String?): Boolean {
        val name = viewId?.substringAfterLast('/')?.lowercase() ?: return true
        return transientCandidateNodeTokens.none(name::contains)
    }

    /** True only for known navigation/content roots that indicate a non-viewer screen. */
    fun isKnownNonViewerHierarchyId(platform: Platform, viewId: String?): Boolean {
        val name = viewId?.substringAfterLast('/')?.lowercase() ?: return false
        return when (platform) {
            Platform.INSTAGRAM -> name in instagramNonViewerIds
            Platform.YOUTUBE -> name in youtubeNonViewerIds
            Platform.TIKTOK -> false
        }
    }

    fun isShortFeedScroll(platform: Platform, viewIds: List<String?>, classNames: List<String?>): Boolean =
        when (platform) {
            // TikTok's main screen is the video feed, so any pager/list scroll is treated as a probable swipe.
            Platform.TIKTOK -> classNames.any {
                it != null && (it.contains("ViewPager") || it.contains("RecyclerView"))
            }
            Platform.YOUTUBE -> false // A scroll event alone cannot distinguish Shorts from a home shelf.
            Platform.INSTAGRAM -> matchesKnownFeedId(platform, viewIds)
        }

    fun isShortFeedHierarchy(
        platform: Platform,
        viewIds: List<String?>,
        classNames: List<String?>,
        visibleLabels: List<String?>,
        playerSurfaceInShortsViewer: Boolean = false,
        viewerOccupiesScreen: Boolean = false
    ): Boolean = classifyShortFeedHierarchy(
        platform,
        viewIds,
        classNames,
        visibleLabels,
        playerSurfaceInShortsViewer,
        viewerOccupiesScreen
    ) == ViewerEvidence.ACTIVE

    fun classifyShortFeedHierarchy(
        platform: Platform,
        viewIds: List<String?>,
        classNames: List<String?>,
        visibleLabels: List<String?>,
        playerSurfaceInShortsViewer: Boolean = false,
        viewerOccupiesScreen: Boolean = false,
        structuralNonViewerViewIds: List<String?> = emptyList()
    ): ViewerEvidence {
        if (hasCommentsOverlay(viewIds, classNames, visibleLabels)) return ViewerEvidence.UNCERTAIN
        val ids = viewIds.mapNotNull { it?.substringAfterLast('/')?.lowercase() }.toSet()
        val structuralNonViewerIds = structuralNonViewerViewIds
            .mapNotNull { it?.substringAfterLast('/')?.lowercase() }
            .toSet()
        return when (platform) {
            Platform.INSTAGRAM -> when {
                ids.any(instagramNonViewerIds::contains) -> ViewerEvidence.INACTIVE
                ids.any(instagramViewerIds::contains) -> ViewerEvidence.ACTIVE
                structuralNonViewerIds.any(instagramNonViewerIds::contains) -> ViewerEvidence.INACTIVE
                else -> ViewerEvidence.UNCERTAIN
            }
            Platform.YOUTUBE -> when {
                ids.any(youtubeExplicitShortsViewerIds::contains) -> ViewerEvidence.ACTIVE
                ids.any { it in youtubeNonViewerIds && it != "player_view" } -> ViewerEvidence.INACTIVE
                structuralNonViewerIds.any { it in youtubeNonViewerIds && it != "player_view" } ->
                    ViewerEvidence.INACTIVE
                "reel_recycler" in ids &&
                    (playerSurfaceInShortsViewer || viewerOccupiesScreen) -> ViewerEvidence.ACTIVE
                "reel_recycler" in ids || "player_view" in ids -> ViewerEvidence.INACTIVE
                else -> ViewerEvidence.UNCERTAIN
            }
            Platform.TIKTOK -> if (classNames.any {
                    it?.contains("ViewPager") == true || it?.contains("RecyclerView") == true
                }) ViewerEvidence.ACTIVE else ViewerEvidence.UNCERTAIN
        }
    }

    private fun hasCommentsOverlay(
        viewIds: List<String?>,
        classNames: List<String?>,
        visibleLabels: List<String?>
    ): Boolean {
        val commentPanelId = viewIds.any { raw ->
            val id = raw?.lowercase() ?: return@any false
            id.contains("comment") &&
                listOf("sheet", "thread", "list", "panel", "container", "composer").any(id::contains)
        }
        val scrollableList = classNames.any {
            it?.let { name -> name.contains("RecyclerView") || name.contains("ListView") } == true
        }
        val textEditor = classNames.any { it?.contains("EditText") == true }
        val bottomSheet = classNames.any { it?.contains("BottomSheet") == true }
        val commentsHeader = visibleLabels.any {
            it.equals("Comments", ignoreCase = true) ||
                it.equals("Comments and replies", ignoreCase = true)
        }
        return commentPanelId && (scrollableList || textEditor || bottomSheet) ||
            commentsHeader && scrollableList && textEditor
    }

    private fun matchesKnownFeedId(platform: Platform, viewIds: List<String?>): Boolean {
        val wanted = idNames[platform].orEmpty()
        return viewIds.any { id ->
            id != null && wanted.any { id.endsWith(":id/$it") || id.endsWith("/$it") }
        }
    }
}
