package com.scrollivo.app.engine

import com.scrollivo.app.domain.Platform

/**
 * Counts confirmed viewing sessions from stabilized, locally observed item evidence.
 * Candidate identity is ephemeral and must never be persisted as a video id.
 */
class ShortVideoSessionDetector(
    private val stabilizationMs: Long = 600L
) {
    enum class State { OUTSIDE_FEED, FEED_DETECTED, CANDIDATE_STABILIZING, ACTIVE_VIDEO, FEED_UNAVAILABLE, APP_EXITED }

    data class Observation(
        val feedDetected: Boolean,
        val candidateKey: String?,
        val nowMs: Long
    )

    data class Result(val state: State, val increment: Int = 0, val reason: String)

    private var platform: Platform? = null
    private var activeKey: String? = null
    private var candidateKey: String? = null
    private var candidateSince = 0L
    private var candidateSamples = 0
    private var feedSeen = false

    fun observe(platform: Platform, observation: Observation): Result {
        if (platform !in setOf(Platform.INSTAGRAM, Platform.YOUTUBE)) {
            return Result(state(), reason = "unsupported_platform")
        }
        if (this.platform != platform) reset(platform)

        if (!observation.feedDetected) {
            candidateKey = null
            candidateSamples = 0
            if (!feedSeen) return Result(State.OUTSIDE_FEED, reason = "feed_not_detected")
            return Result(State.FEED_UNAVAILABLE, reason = "feed_temporarily_unavailable")
        }

        val enteringFeed = !feedSeen
        feedSeen = true
        val key = observation.candidateKey?.takeIf { it.isNotBlank() }
            ?: run {
                candidateKey = null
                candidateSamples = 0
                return Result(if (enteringFeed) State.FEED_DETECTED else State.FEED_UNAVAILABLE, reason = "no_active_item_evidence")
            }

        if (activeKey == key) {
            candidateKey = null
            candidateSamples = 0
            return Result(State.ACTIVE_VIDEO, reason = "same_active_item")
        }

        if (candidateKey != key) {
            candidateKey = key
            candidateSince = observation.nowMs
            candidateSamples = 1
            return Result(State.CANDIDATE_STABILIZING, reason = "candidate_started")
        }

        candidateSamples++
        if (candidateSamples < 2 || observation.nowMs - candidateSince < stabilizationMs) {
            return Result(State.CANDIDATE_STABILIZING, reason = "candidate_stabilizing")
        }

        activeKey = key
        candidateKey = null
        candidateSamples = 0
        return Result(State.ACTIVE_VIDEO, increment = 1, reason = if (enteringFeed) "initial_item_confirmed" else "new_item_confirmed")
    }

    fun feedExited(): Result {
        feedSeen = false
        activeKey = null
        candidateKey = null
        candidateSamples = 0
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
        candidateKey = null
        candidateSamples = 0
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
