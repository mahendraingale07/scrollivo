package com.scrollivo.app.engine

import com.scrollivo.app.domain.Platform
import java.security.MessageDigest

/**
 * Platform-specific feed evidence based on resource IDs and class names.
 * Resource IDs are best-effort because app releases and experiments can change them.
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
        // Only genuine Shorts-viewer roots trigger ACTIVE. Generic containers such as
        // pane_fragment_container / pane_fragment_contents /
        // browse_fragment_layout_coordinator_layout also appear on YouTube's home / browse
        // page and must not activate the counter there; they remain available to
        // hasYouTubeViewerEventPath / isYouTubePageScrollSource /
        // isYouTubeStrongFullScreenViewerMarker for event-path and structural evidence.
        "shorts_player_container",
        "shorts_player_view",
        "shorts_player_page_container",
        "reel_player_page_container",
        "reel_watch_fragment_root"
    )
    private val youtubeItemIdentityViewIds = setOf(
        "shorts_player_page_container",
        "reel_player_page_container"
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
    /** Best-effort resource ids — app releases and experiments change them; real-device validation needed. */
    private val snapchatViewerIds = setOf(
        "spotlight_feed_view_pager",
        "spotlight_feed_rv",
        "spotlight_feed_vp",
        "opera_viewer",
        "spotlight_container"
    )
    private val snapchatNonViewerIds = setOf(
        "friends_feed",
        "chat_list",
        "profile_header",
        "stories_viewer",
        "map_view",
        "settings_container",
        "search_results"
    )
    /** Best-effort resource ids — app releases and experiments change them; real-device validation needed. */
    private val facebookViewerIds = setOf(
        "reels_view_pager",
        "reels_rv",
        "reels_vtl",
        "reels_container"
    )
    private val facebookNonViewerIds = setOf(
        "news_feed",
        "friends_list",
        "groups_feed",
        "marketplace",
        "profile_header",
        "search_results",
        "notifications"
    )
    private val idNames: Map<Platform, Set<String>> = mapOf(
        Platform.INSTAGRAM to instagramViewerIds,
        Platform.YOUTUBE to (youtubeExplicitShortsViewerIds + "reel_recycler"),
        Platform.SNAPCHAT to snapchatViewerIds,
        Platform.FACEBOOK to facebookViewerIds
    )
    private val transientCandidateNodeTokens = setOf(
        "subtitle", "time_bar", "seek_bar", "progress", "duration",
        "like_count", "comment_count", "view_count", "play_pause", "time_remaining"
    )
    private val explicitAdNameTokens = setOf(
        "ad", "ads", "advert", "advertisement", "sponsored", "promoted",
        "paidpartnership", "brandedcontentad"
    )

    /**
     * Detects only explicit advertisement metadata exposed through resource IDs or class names.
     * The accessibility service must never inspect visible labels or descriptions.
     * This generic check uses only high-specificity tokens to avoid false positives.
     */
    fun isAdvertisement(viewIds: List<String?>, classNames: List<String?>): Boolean =
        (viewIds + classNames).any { raw -> raw?.let(::hasExplicitAdMarker) == true }

    /** True only for YouTube's observed delegated-overlay marker inside an active Shorts viewer. */
    fun isYouTubeDelegatedOverlayAdMarker(viewId: String?, insideShortsViewer: Boolean): Boolean =
        insideShortsViewer &&
            viewId?.substringAfterLast('/')?.lowercase() == "reel_player_delegated_overlay"

    /**
     * Platform-specific ad detection. For platforms with known structural ad markers (YouTube,
     * Snapchat, Facebook), only the platform-specific check is used. For other platforms
     * (Instagram, TikTok), the generic high-specificity token check applies.
     */
    fun isAdvertisement(
        platform: Platform,
        viewIds: List<String?>,
        classNames: List<String?>
    ): Boolean = when (platform) {
        Platform.YOUTUBE -> viewIds.any { raw ->
            raw?.substringAfterLast('/')?.lowercase() == "reel_player_delegated_overlay"
        }
        Platform.SNAPCHAT -> viewIds.any { raw ->
            raw?.substringAfterLast('/')?.lowercase()?.let { it.contains("card_ad") || it.contains("ad_slug") } == true
        }
        Platform.FACEBOOK -> viewIds.any { raw ->
            raw?.substringAfterLast('/')?.lowercase()?.let { it.contains("sponsored") || it.contains("ad_") || it.contains("_ad") } == true
        }
        else -> isAdvertisement(viewIds, classNames) // Instagram, TikTok: generic check only
    }

    /**
     * Also checks the bounded event-source ancestor path. Some viewer ad markers are exposed there
     * even when those ancestor nodes are not marked visible to accessibility.
     */
    fun isAdvertisementFromEventPath(
        platform: Platform,
        viewIds: List<String?>,
        classNames: List<String?>,
        eventAncestorViewIds: List<String?>,
        eventAncestorClassNames: List<String?>
    ): Boolean =
        isAdvertisement(platform, viewIds, classNames) ||
            isAdvertisement(platform, eventAncestorViewIds, eventAncestorClassNames)

    private fun hasExplicitAdMarker(rawName: String): Boolean {
        val leafName = rawName.substringAfterLast('/').substringAfterLast('.')
        val tokens = leafName
            .replace(Regex("([a-z0-9])([A-Z])"), "$1_$2")
            .lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter(String::isNotBlank)
        val compact = tokens.joinToString("")
        return tokens.any(explicitAdNameTokens::contains) ||
            compact in explicitAdNameTokens ||
            compact.contains("paidpartnership") ||
            compact.contains("brandedcontentad")
    }

    /** Structural IDs that identify the observed full-screen Spotlight container and viewer. */
    fun isSnapchatStrongSpotlightMarker(viewId: String?): Boolean =
        viewId?.substringAfterLast('/')?.lowercase() in setOf("spotlight_container", "opera_viewer")

    /** Only the observed full-screen Opera viewer is used as a Snapchat page identity root. */
    fun isSnapchatItemIdentityNode(viewId: String?): Boolean =
        viewId?.substringAfterLast('/')?.lowercase() == "opera_viewer"

    /** Two resource IDs observed together on the Spotlight viewer are strong Snapchat evidence. */
    fun hasStrongSnapchatSpotlightEvidence(viewIds: List<String?>): Boolean {
        val ids = viewIds.mapNotNull { it?.substringAfterLast('/')?.lowercase() }.toSet()
        return "spotlight_container" in ids && "opera_viewer" in ids
    }

    /**
     * Resolves the destination page of a scroll event only when it comes from the identified,
     * full-screen viewer. In a one-page viewer, toIndex is the page reached after the transition.
     */
    fun stableViewerPageIndex(
        fromIndex: Int,
        toIndex: Int,
        itemCount: Int,
        fullScreenScrollableSource: Boolean,
        viewerInSourcePath: Boolean
    ): Int? {
        if (
            fromIndex < 0 || toIndex < 0 ||
            !fullScreenScrollableSource || !viewerInSourcePath
        ) return null
        if (itemCount > 0 && (fromIndex >= itemCount || toIndex >= itemCount)) return null
        return toIndex
    }

    /** True only for full-screen YouTube viewer markers observed in the device hierarchy. */
    fun isYouTubeStrongFullScreenViewerMarker(viewId: String?): Boolean =
        viewId?.substringAfterLast('/')?.lowercase() in setOf(
            "reel_watch_fragment_root",
            "reel_player_page_container",
            "next_gen_watch_container_layout",
            "watch_while_layout_coordinator_layout",
            "view_pager"
        )

    /** Scroll-transition sources observed inside YouTube's full-screen Shorts viewer. */
    fun isYouTubePageScrollSource(viewId: String?): Boolean =
        viewId?.substringAfterLast('/')?.lowercase() in setOf(
            "reel_player_underlay",
            "reel_recycler",
            "shorts_player_page_container",
            "shorts_player_container",
            "shorts_player_view",
            "reel_watch_fragment_root",
            "view_pager"
        )

    /**
     * Confirms a YouTube Shorts event from its bounded ancestor IDs, even when YouTube marks those
     * structural nodes as not visible to accessibility.
     * Rejects paths that contain home/browse/search result markers.
     */
    fun hasYouTubeViewerEventPath(eventAncestorViewIds: Collection<String?>): Boolean {
        val ids = eventAncestorViewIds.mapNotNull { it?.substringAfterLast('/')?.lowercase() }.toSet()
        // Exclude any path that contains a known home/non-viewer marker.
        // player_view appears in both Shorts and regular watch pages, so we exclude it from the negative check.
        if (ids.any { it in youtubeNonViewerIds && it != "player_view" }) return false
        val hasViewerRoot = ids.any {
            it in setOf(
                "reel_watch_fragment_root",
                "shorts_player_container",
                "shorts_player_view",
                "shorts_player_page_container",
                "reel_player_page_container",
                "watch_while_layout_coordinator_layout",
                "next_gen_watch_container_layout"
            )
        }
        val hasViewerContent = ids.any {
            it in setOf(
                "reel_player_underlay",
                "reel_recycler",
                "reel_player_page_container",
                "shorts_player_page_container",
                "view_pager",
                "watch_while_layout_coordinator_layout",
                "next_gen_watch_container_layout"
            )
        }
        return hasViewerRoot && hasViewerContent
    }

    /** True for a click event originating from YouTube's observed bottom navigation hierarchy. */
    fun isYouTubeNavigationEventPath(eventAncestorViewIds: Collection<String?>): Boolean =
        eventAncestorViewIds.any {
            it?.substringAfterLast('/')?.lowercase() in setOf("pivot_bar", "bottom_bar_container")
        }

    /** True for a page container that can expose app-provided accessibility unique ids. */
    fun isYouTubeItemIdentityNode(viewId: String?): Boolean =
        viewId?.substringAfterLast('/')?.lowercase() in youtubeItemIdentityViewIds

    /** A bounded ad-marker scan may anchor at a page container or its observed Shorts viewer root. */
    fun isYouTubeAdMarkerScanRoot(viewId: String?): Boolean =
        isYouTubeItemIdentityNode(viewId) || isYouTubeStrongFullScreenViewerMarker(viewId)

    /**
     * Produces an opaque, order-independent identity from app-provided node ids in one viewer page.
     * Raw ids are only inputs to this in-memory digest; callers must not log or persist them.
     */
    fun uniqueNodeIdentity(uniqueNodeIds: Collection<String>): String? {
        val values = uniqueNodeIds
            .asSequence()
            .map(String::trim)
            .filter { it.isNotEmpty() && it.length <= 256 }
            .distinct()
            .sorted()
            .toList()
        if (values.isEmpty()) return null

        val digest = MessageDigest.getInstance("SHA-256")
        values.forEach { value ->
            val bytes = value.toByteArray(Charsets.UTF_8)
            digest.update((bytes.size ushr 24).toByte())
            digest.update((bytes.size ushr 16).toByte())
            digest.update((bytes.size ushr 8).toByte())
            digest.update(bytes.size.toByte())
            digest.update(bytes)
        }
        val digestBytes = digest.digest()
        val hex = "0123456789abcdef"
        val fingerprint = buildString(digestBytes.size * 2) {
            digestBytes.forEach { byte ->
                val unsigned = byte.toInt() and 0xff
                append(hex[unsigned ushr 4])
                append(hex[unsigned and 0x0f])
            }
        }
        return "sha256:$fingerprint"
    }

    /** Uses an app-provided item identity when available, otherwise a verified viewer page index. */
    fun stableCandidateKey(uniqueItemId: String?, pageIndex: Int?): String? {
        val boundedUniqueId = uniqueItemId
            ?.takeIf { it.isNotBlank() && it.length <= 256 }
        if (boundedUniqueId != null) return "unique:$boundedUniqueId"
        return pageIndex?.takeIf { it >= 0 }?.let { "page:$it" }
    }

    /** Key for a session-relative viewer page when the platform exposes no non-negative page index. */
    fun relativeViewerPageKey(relativePageIndex: Int): String = "relative-page:$relativePageIndex"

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
            Platform.SNAPCHAT -> name in snapchatNonViewerIds
            Platform.FACEBOOK -> name in facebookNonViewerIds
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
            Platform.SNAPCHAT -> matchesKnownFeedId(platform, viewIds)
            Platform.FACEBOOK -> matchesKnownFeedId(platform, viewIds)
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
        fullScreenPagingVideoViewer: Boolean = false,
        structuralNonViewerViewIds: List<String?> = emptyList()
    ): ViewerEvidence {
        if (hasCommentsOverlay(platform, viewIds, classNames)) return ViewerEvidence.UNCERTAIN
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
            Platform.SNAPCHAT -> when {
                ids.any(snapchatViewerIds::contains) -> ViewerEvidence.ACTIVE
                ids.any(snapchatNonViewerIds::contains) -> ViewerEvidence.INACTIVE
                fullScreenPagingVideoViewer -> ViewerEvidence.ACTIVE
                structuralNonViewerIds.any(snapchatNonViewerIds::contains) -> ViewerEvidence.INACTIVE
                else -> ViewerEvidence.UNCERTAIN
            }
            Platform.FACEBOOK -> when {
                ids.any(facebookViewerIds::contains) -> ViewerEvidence.ACTIVE
                ids.any(facebookNonViewerIds::contains) -> ViewerEvidence.INACTIVE
                fullScreenPagingVideoViewer -> ViewerEvidence.ACTIVE
                structuralNonViewerIds.any(facebookNonViewerIds::contains) -> ViewerEvidence.INACTIVE
                else -> ViewerEvidence.UNCERTAIN
            }
        }
    }

    private fun hasCommentsOverlay(
        platform: Platform,
        viewIds: List<String?>,
        classNames: List<String?>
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
        val hasPlatformPanelStructure = when (platform) {
            // A Shorts page itself contains a RecyclerView; do not pair it with an unrelated comment ID.
            Platform.YOUTUBE -> textEditor || bottomSheet
            else -> scrollableList || textEditor || bottomSheet
        }
        return commentPanelId && hasPlatformPanelStructure
    }

    private fun matchesKnownFeedId(platform: Platform, viewIds: List<String?>): Boolean {
        val wanted = idNames[platform].orEmpty()
        return viewIds.any { id ->
            id != null && wanted.any { id.endsWith(":id/$it") || id.endsWith("/$it") }
        }
    }
}