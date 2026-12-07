package com.scrollivo.app.engine

import com.scrollivo.app.domain.Platform

/**
 * Fail-closed visibility gate for the floating counter. A positive, platform-specific viewer signal
 * must be observed twice across a short confirmation interval. Lost context gets a bounded grace
 * period to absorb hierarchy transitions; unavailable evidence hides immediately.
 */
class ShortVideoContextGate(
    private val entryConfirmMs: Long = 220L,
    private val exitGraceMs: Long = 250L
) {
    enum class State {
        NOT_IN_TRACKED_APP,
        TRACKED_APP_FOREGROUND,
        SHORT_VIDEO_CONTEXT_DETECTED,
        SHORT_VIDEO_CONTEXT_LOST,
        DETECTION_UNCERTAIN
    }

    data class Update(
        val state: State,
        val showCounter: Boolean,
        val contextEnded: Boolean = false
    )

    private var platform: Platform? = null
    private var state = State.NOT_IN_TRACKED_APP
    private var entryStartedAt: Long? = null
    private var entryObservations = 0
    private var lossStartedAt: Long? = null
    private var visible = false

    fun foregroundChanged(platform: Platform?): Update {
        this.platform = platform?.takeIf { it == Platform.INSTAGRAM || it == Platform.YOUTUBE || it == Platform.SNAPCHAT || it == Platform.FACEBOOK }
        entryStartedAt = null
        entryObservations = 0
        lossStartedAt = null
        val ended = visible
        visible = false
        state = if (this.platform == null) State.NOT_IN_TRACKED_APP else State.TRACKED_APP_FOREGROUND
        return Update(state, showCounter = false, contextEnded = ended)
    }

    /**
     * @param viewerDetected true for corroborated viewer hierarchy, false for a readable non-viewer
     * hierarchy, and null when the hierarchy could not be read confidently.
     */
    fun observe(viewerDetected: Boolean?, nowMs: Long, immediate: Boolean = false): Update {
        if (platform == null) {
            val ended = visible
            visible = false
            state = State.NOT_IN_TRACKED_APP
            return Update(state, showCounter = false, contextEnded = ended)
        }

        if (viewerDetected == null) {
            visible = false
            entryStartedAt = null
            entryObservations = 0
            lossStartedAt = null
            state = State.DETECTION_UNCERTAIN
            // Uncertainty hides the bubble but does not prove that the user left the viewer.
            return Update(state, showCounter = false, contextEnded = false)
        }

        if (viewerDetected) {
            lossStartedAt = null
            if (immediate) {
                visible = true
                entryStartedAt = null
                entryObservations = 0
                state = State.SHORT_VIDEO_CONTEXT_DETECTED
                return Update(state, showCounter = true)
            }
            if (visible) {
                state = State.SHORT_VIDEO_CONTEXT_DETECTED
                return Update(state, showCounter = true)
            }

            val since = entryStartedAt
            if (since == null) {
                entryStartedAt = nowMs
                entryObservations = 1
                state = State.TRACKED_APP_FOREGROUND
                return Update(state, showCounter = false)
            }
            entryObservations++
            if (entryObservations >= 2 && nowMs - since >= entryConfirmMs) {
                visible = true
                state = State.SHORT_VIDEO_CONTEXT_DETECTED
                entryStartedAt = null
                entryObservations = 0
                return Update(state, showCounter = true)
            }
            state = State.TRACKED_APP_FOREGROUND
            return Update(state, showCounter = false)
        }

        entryStartedAt = null
        entryObservations = 0
        if (!visible) {
            state = State.TRACKED_APP_FOREGROUND
            return Update(state, showCounter = false)
        }

        val lostAt = lossStartedAt
        if (lostAt == null) {
            lossStartedAt = nowMs
            state = State.SHORT_VIDEO_CONTEXT_LOST
            return Update(state, showCounter = true)
        }
        if (nowMs - lostAt < exitGraceMs) {
            state = State.SHORT_VIDEO_CONTEXT_LOST
            return Update(state, showCounter = true)
        }

        visible = false
        lossStartedAt = null
        state = State.TRACKED_APP_FOREGROUND
        return Update(state, showCounter = false, contextEnded = true)
    }

    fun state(): State = state
}
