package com.scrollivo.app.engine

data class CounterRules(
    /** Swipes closer together than this are treated as one swipe (one swipe emits a burst of scroll events). */
    val minGapMs: Long = 450
)

/**
 * Converts "a scroll happened inside a short-video feed" signals into a video count.
 * Pure Kotlin so it can be unit tested. The rules are heuristics and have NOT been validated on devices.
 *
 *  - The first feed scroll we see in an app visit returns 2: the video that was on screen before the swipe
 *    (we never saw it start) plus the one swiped to.
 *  - Later scrolls return 1, unless they arrive within [CounterRules.minGapMs] of the last counted one.
 *  - Switching apps resets the visit.
 * Backward swipes cannot be told apart from forward ones with the signals we use, so they count too.
 */
class ShortVideoCounter(private val rules: CounterRules = CounterRules()) {
    private var activePkg: String? = null
    private var inFeed = false
    private var lastCountAtMs = 0L

    fun onAppChanged(pkg: String?) {
        if (pkg != activePkg) {
            activePkg = pkg
            inFeed = false
        }
    }

    fun onFeedScroll(pkg: String, nowMs: Long): Int {
        onAppChanged(pkg)
        if (!inFeed) {
            inFeed = true
            lastCountAtMs = nowMs
            return 2
        }
        if (nowMs - lastCountAtMs < rules.minGapMs) return 0
        lastCountAtMs = nowMs
        return 1
    }

    fun reset() {
        activePkg = null
        inFeed = false
    }
}
