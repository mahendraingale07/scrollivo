package com.scrollivo.app.engine

/**
 * Deduplicates page-index observations for TikTok's established scroll path.
 * The page index and visited set remain in memory for one app visit only.
 */
class ShortVideoCounter {
    private var activePkg: String? = null
    private val visitedPageIndexes = mutableSetOf<Int>()

    fun onAppChanged(pkg: String?) {
        if (pkg != activePkg) {
            activePkg = pkg
            visitedPageIndexes.clear()
        }
    }

    /** Counts a page position once per app visit; ads are remembered but never counted. */
    fun onUniquePageVisit(pkg: String, pageIndex: Int, isAd: Boolean = false): Int {
        onAppChanged(pkg)
        if (pageIndex < 0) return 0
        if (isAd) {
            visitedPageIndexes += pageIndex
            return 0
        }
        return if (visitedPageIndexes.add(pageIndex)) 1 else 0
    }

    fun reset() {
        activePkg = null
        visitedPageIndexes.clear()
    }
}
