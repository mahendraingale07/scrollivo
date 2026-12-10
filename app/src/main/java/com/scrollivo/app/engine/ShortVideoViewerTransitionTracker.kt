package com.scrollivo.app.engine

/**
 * Produces an ephemeral key for each debounced scroll event from a confirmed short-video viewer.
 * It does not inspect content or treat event bursts as multiple items.
 */
class ShortVideoViewerTransitionTracker(
    private val minimumTransitionGapMs: Long = 450L
) {
    private var sequence = 0
    private var lastTransitionAtMs: Long? = null
    private var currentCandidateKey: String? = null

    fun ensureCurrentKey(eventTimeMs: Long): String {
        if (currentCandidateKey == null) {
            sequence += 1
            currentCandidateKey = "viewer-item:$sequence"
            lastTransitionAtMs = eventTimeMs
        }
        return currentCandidateKey!!
    }

    fun onViewerScroll(eventTimeMs: Long): String {
        val previous = lastTransitionAtMs
        if (previous == null || eventTimeMs < previous || eventTimeMs - previous >= minimumTransitionGapMs) {
            sequence += 1
            currentCandidateKey = "viewer-scroll:$sequence"
            lastTransitionAtMs = eventTimeMs
        }
        return currentCandidateKey ?: ensureCurrentKey(eventTimeMs)
    }

    fun currentKey(): String? = currentCandidateKey

    fun reset() {
        sequence = 0
        lastTransitionAtMs = null
        currentCandidateKey = null
    }
}
