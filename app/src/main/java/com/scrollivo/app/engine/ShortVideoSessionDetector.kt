package com.scrollivo.app.engine

import com.scrollivo.app.domain.Platform

/**
 * Counts confirmed viewing sessions from stabilized, locally observed item evidence.
 * Candidate identity is ephemeral and must never be persisted as a video id.
 */
class ShortVideoSessionDetector(
    private val stabilizationMs: Long = 600L,
    private val transitionEvidenceWindowMs: Long = 1_800L
) {
    enum class State { OUTSIDE_FEED, FEED_DETECTED, CANDIDATE_STABILIZING, ACTIVE_VIDEO, FEED_UNAVAILABLE, APP_EXITED }

    data class Observation(
        val feedDetected: Boolean,
        val candidateKey: String?,
        val nowMs: Long,
        /** Stable adapter/page index reported by the full-screen viewer's scroll event. */
        val stablePageIndex: Int? = null,
        /** First visible index, used only to establish the current page when no baseline exists. */
        val firstVisiblePageIndex: Int? = null,
        /** Scroll event originated in the identified full-screen viewer's scrollable page list. */
        val viewerScrollObserved: Boolean = false,
        /** True when the observed candidate is an advertisement and must not be counted. */
        val isAd: Boolean = false,
        /** Optional longer wait when a platform's structural ad marker arrives late. */
        val minimumStabilizationMs: Long? = null
    )

    data class Result(val state: State, val increment: Int = 0, val reason: String)

    private var platform: Platform? = null
    private var activeKey: String? = null
    private var candidateKey: String? = null
    private var candidateSince = 0L
    private var candidateSamples = 0
    private var candidateMinimumStabilizationMs = stabilizationMs
    private var candidatePosition: Int? = null
    private var activePosition: Int? = null
    private var transitionPosition: Int? = null
    private var transitionPositionAt = 0L
    private var viewerScrollTransitionAt: Long? = null
    private var candidateHasViewerScrollEvidence = false
    /** Counted or excluded item keys retained until the platform app visit ends. */
    private val watchedKeys = mutableSetOf<String>()
    private var feedSeen = false

    fun observe(platform: Platform, observation: Observation): Result {
        if (platform !in setOf(Platform.INSTAGRAM, Platform.YOUTUBE, Platform.SNAPCHAT, Platform.FACEBOOK)) {
            return Result(state(), reason = "unsupported_platform")
        }
        if (this.platform != platform) reset(platform)

        if (!observation.feedDetected) {
            clearCandidate()
            clearTransitionEvidence()
            if (!feedSeen) return Result(State.OUTSIDE_FEED, reason = "feed_not_detected")
            return Result(State.FEED_UNAVAILABLE, reason = "feed_temporarily_unavailable")
        }

        val enteringFeed = !feedSeen
        feedSeen = true

        val stablePosition = observation.stablePageIndex?.takeIf { it >= 0 }
        val firstVisiblePosition = observation.firstVisiblePageIndex?.takeIf { it >= 0 }
        val key = observation.candidateKey?.takeIf { it.isNotBlank() }
        val requiredStabilizationMs = maxOf(
            stabilizationMs,
            observation.minimumStabilizationMs ?: stabilizationMs
        )
        if (observation.isAd) {
            if (key != null) {
                watchedKeys += key
                activeKey = key
                activePosition = stablePosition ?: firstVisiblePosition
            }
            clearCandidate()
            clearTransitionEvidence()
            return Result(state(), increment = 0, reason = "ad_skipped")
        }
        if (activeKey != null && observation.viewerScrollObserved) {
            viewerScrollTransitionAt = observation.nowMs
        }
        if (activeKey != null && activePosition == null) {
            activePosition = firstVisiblePosition ?: stablePosition
        }
        if (activeKey != null && stablePosition != null) {
            if (stablePosition == activePosition) {
                clearTransitionEvidence()
            } else {
                transitionPosition = stablePosition
                transitionPositionAt = observation.nowMs
                viewerScrollTransitionAt = null
            }
        }
        val confirmedTransitionPosition = transitionPosition
            ?.takeIf {
                activePosition != null &&
                    it != activePosition &&
                    observation.nowMs >= transitionPositionAt &&
                    observation.nowMs - transitionPositionAt <= transitionEvidenceWindowMs
            }
        if (transitionPosition != null && confirmedTransitionPosition == null) {
            clearTransitionEvidence()
        }
        val confirmedViewerScrollTransitionAt = viewerScrollTransitionAt
            ?.takeIf {
                activeKey != null &&
                    observation.nowMs >= it &&
                    observation.nowMs - it <= transitionEvidenceWindowMs
            }
        if (viewerScrollTransitionAt != null && confirmedViewerScrollTransitionAt == null) {
            viewerScrollTransitionAt = null
        }

        if (key == null) {
            clearCandidate()
            return Result(if (enteringFeed) State.FEED_DETECTED else State.FEED_UNAVAILABLE, reason = "no_active_item_evidence")
        }

        if (activeKey == key) {
            clearCandidate()
            return Result(State.ACTIVE_VIDEO, reason = "same_active_item")
        }

        val candidatePosition = if (activeKey == null) {
            stablePosition ?: firstVisiblePosition
                ?: this.candidatePosition.takeIf { this.candidateKey == key }
        } else {
            confirmedTransitionPosition ?: activePosition.takeIf { confirmedViewerScrollTransitionAt != null }
        }
        val candidateHasViewerScrollEvidence =
            activeKey != null && confirmedTransitionPosition == null && confirmedViewerScrollTransitionAt != null
        if (
            platform != Platform.YOUTUBE && platform != Platform.SNAPCHAT &&
            activeKey != null &&
            confirmedTransitionPosition == null &&
            confirmedViewerScrollTransitionAt == null
        ) {
            clearCandidate()
            return Result(State.ACTIVE_VIDEO, reason = "content_change_without_page_transition")
        }

        if (
            candidateKey != key ||
            this.candidatePosition != candidatePosition ||
            this.candidateHasViewerScrollEvidence != candidateHasViewerScrollEvidence
        ) {
            candidateKey = key
            this.candidatePosition = candidatePosition
            this.candidateHasViewerScrollEvidence = candidateHasViewerScrollEvidence
            candidateSince = observation.nowMs
            candidateSamples = 1
            candidateMinimumStabilizationMs = requiredStabilizationMs
            return Result(State.CANDIDATE_STABILIZING, reason = "candidate_started")
        }

        candidateMinimumStabilizationMs =
            maxOf(candidateMinimumStabilizationMs, requiredStabilizationMs)
        candidateSamples++
        if (
            candidateSamples < 2 ||
            observation.nowMs - candidateSince < candidateMinimumStabilizationMs
        ) {
            return Result(State.CANDIDATE_STABILIZING, reason = "candidate_stabilizing")
        }

        if (key in watchedKeys) {
            activeKey = key
            activePosition = candidatePosition ?: activePosition
            clearCandidate()
            clearTransitionEvidence()
            return Result(State.ACTIVE_VIDEO, increment = 0, reason = "already_watched")
        }
        watchedKeys += key
        activeKey = key
        activePosition = candidatePosition ?: activePosition
        clearCandidate()
        clearTransitionEvidence()
        return Result(State.ACTIVE_VIDEO, increment = 1, reason = if (enteringFeed) "initial_item_confirmed" else "new_item_confirmed")
    }

    private fun clearCandidate() {
        candidateKey = null
        candidatePosition = null
        candidateHasViewerScrollEvidence = false
        candidateSamples = 0
        candidateMinimumStabilizationMs = stabilizationMs
    }

    private fun clearTransitionEvidence() {
        transitionPosition = null
        transitionPositionAt = 0L
        viewerScrollTransitionAt = null
    }

    /** True while this platform still has a confirmed item in the current viewing session. */
    fun hasConfirmedActiveSession(platform: Platform): Boolean =
        this.platform == platform && ((feedSeen && activeKey != null) || watchedKeys.isNotEmpty())

    /** Returns the current relative page for restoring viewer tracking after a service reconnect. */
    fun currentViewerPosition(platform: Platform): Int? =
        if (this.platform == platform && feedSeen) candidatePosition ?: activePosition else null

    /** Drops an unconfirmed transition while preserving the last confirmed active item. */
    fun evidenceUnavailable(): Result {
        clearCandidate()
        clearTransitionEvidence()
        return Result(State.FEED_UNAVAILABLE, reason = "evidence_unavailable")
    }

    fun feedExited(): Result {
        feedSeen = false
        activeKey = null
        activePosition = null
        clearCandidate()
        clearTransitionEvidence()
        return Result(State.OUTSIDE_FEED, reason = "feed_exited")
    }

    fun appExited(): Result {
        reset(null)
        return Result(State.APP_EXITED, reason = "app_exited")
    }

    fun resetForNewVisit(platform: Platform? = this.platform) {
        reset(platform)
    }

    private fun reset(platform: Platform?) {
        this.platform = platform
        activeKey = null
        activePosition = null
        watchedKeys.clear()
        clearCandidate()
        clearTransitionEvidence()
        candidateSince = 0L
        feedSeen = false
    }

    private fun state(): State = when {
        !feedSeen -> State.OUTSIDE_FEED
        candidateKey != null -> State.CANDIDATE_STABILIZING
        activeKey != null -> State.ACTIVE_VIDEO
        else -> State.FEED_DETECTED
    }
}