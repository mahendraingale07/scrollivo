package com.scrollivo.app.engine

import com.scrollivo.app.domain.Platform

/**
 * Platform-specific feed evidence. Resource ids are best-effort: app releases and experiments change them.
 * Text matching is limited to the generic "Shorts" navigation/feed label; no user content is logged or saved.
 */
object FeedRules {
    private val idNames: Map<Platform, Set<String>> = mapOf(
        Platform.INSTAGRAM to setOf("clips_viewer_view_pager", "clips_viewer_fragment", "root_clips_layout"),
        Platform.YOUTUBE to setOf("reel_recycler", "reel_player_page_container", "shorts_player_container", "shorts_player_view", "shorts_player_page_container")
    )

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
        visibleLabels: List<String?>
    ): Boolean {
        if (platform == Platform.INSTAGRAM && matchesKnownFeedId(platform, viewIds)) return true
        return when (platform) {
            Platform.INSTAGRAM -> viewIds.any { id ->
                id?.contains("clips_viewer", ignoreCase = true) == true ||
                    id?.contains("root_clips", ignoreCase = true) == true
            }
            Platform.YOUTUBE -> {
                val shortsPlayer = viewIds.any { id ->
                    id?.contains("shorts", ignoreCase = true) == true &&
                        (id.contains("player", ignoreCase = true) || id.contains("reel", ignoreCase = true))
                } || viewIds.any { it?.endsWith(":id/reel_player_page_container") == true }
                val playerSurface = classNames.any {
                    it?.let { name ->
                        name.contains("PlayerView") || name.contains("TextureView") ||
                            name.contains("SurfaceView")
                    } == true
                }
                val reelRecycler = viewIds.any { it?.endsWith(":id/reel_recycler") == true }
                val shortsLabel = visibleLabels.any { it.equals("Shorts", ignoreCase = true) }
                shortsPlayer || ((reelRecycler || shortsLabel) && playerSurface)
            }
            Platform.TIKTOK -> classNames.any {
                it?.contains("ViewPager") == true || it?.contains("RecyclerView") == true
            }
        }
    }

    private fun matchesKnownFeedId(platform: Platform, viewIds: List<String?>): Boolean {
        val wanted = idNames[platform].orEmpty()
        return viewIds.any { id ->
            id != null && wanted.any { id.endsWith(":id/$it") || id.endsWith("/$it") }
        }
    }
}
