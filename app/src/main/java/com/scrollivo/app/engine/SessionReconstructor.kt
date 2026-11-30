package com.scrollivo.app.engine

import com.scrollivo.app.domain.EventType
import com.scrollivo.app.domain.RawUsageEvent
import com.scrollivo.app.domain.ReconstructedSession

data class SessionRules(
    /** Sessions shorter than this are discarded as accidental opens. */
    val minSessionMs: Long = 3_000,
    /** Same-app segments separated by less than this (and not by a lock/shutdown) are merged. */
    val mergeGapMs: Long = 30_000,
    /** Sessions longer than this are truncated and flagged; almost always a missing end event. */
    val maxSessionMs: Long = 4 * 60 * 60 * 1000L
)

/**
 * Turns a raw event stream into foreground sessions. Pure Kotlin, no Android dependencies.
 * See DETECTION_LIMITATIONS.md for the rules and their rationale.
 */
class SessionReconstructor(private val rules: SessionRules = SessionRules()) {

    private class OpenSession(val pkg: String, val start: Long) {
        val classes = linkedSetOf<String>()
    }

    fun reconstruct(
        events: List<RawUsageEvent>,
        trackedPackages: Set<String>,
        windowEndMs: Long
    ): List<ReconstructedSession> {
        val segments = mutableListOf<ReconstructedSession>()
        var current: OpenSession? = null

        fun close(end: Long, interrupted: Boolean, reconstructed: Boolean, complete: Boolean) {
            val o = current ?: return
            segments += ReconstructedSession(
                packageName = o.pkg,
                startMs = o.start,
                endMs = maxOf(end, o.start), // never a negative duration
                complete = complete,
                interrupted = interrupted,
                reconstructed = reconstructed,
                activityClasses = o.classes.toSet()
            )
            current = null
        }

        for (e in events.sortedBy { it.timestampMs }) {
            when (e.type) {
                EventType.ACTIVITY_RESUMED -> {
                    val cur = current
                    if (cur != null && cur.pkg == e.packageName) {
                        e.className?.let { cur.classes += it } // duplicate/in-app activity change
                    } else {
                        // Another app took the foreground without us seeing a pause: infer the end.
                        close(e.timestampMs, interrupted = true, reconstructed = true, complete = false)
                        if (e.packageName in trackedPackages) {
                            val o = OpenSession(e.packageName, e.timestampMs)
                            e.className?.let { o.classes += it }
                            current = o
                        }
                    }
                }
                EventType.ACTIVITY_PAUSED, EventType.ACTIVITY_STOPPED -> {
                    if (current?.pkg == e.packageName) {
                        close(e.timestampMs, interrupted = false, reconstructed = false, complete = true)
                    } // else: stray or duplicate end event, ignore
                }
                EventType.SCREEN_OFF, EventType.KEYGUARD_SHOWN ->
                    close(e.timestampMs, interrupted = true, reconstructed = false, complete = true)
                EventType.DEVICE_SHUTDOWN, EventType.DEVICE_STARTUP ->
                    close(e.timestampMs, interrupted = true, reconstructed = true, complete = false)
            }
        }
        // Still open at the end of the query window: provisional end, will be corrected on next sync.
        close(windowEndMs, interrupted = false, reconstructed = true, complete = false)

        return merge(segments)
            .map { capDuration(it) }
            .filter { it.durationMs >= rules.minSessionMs }
    }

    private fun merge(segments: List<ReconstructedSession>): List<ReconstructedSession> {
        val out = mutableListOf<ReconstructedSession>()
        for (s in segments.sortedBy { it.startMs }) {
            val prev = out.lastOrNull()
            if (prev != null &&
                prev.packageName == s.packageName &&
                !prev.interrupted &&
                s.startMs - prev.endMs <= rules.mergeGapMs
            ) {
                out[out.lastIndex] = prev.copy(
                    endMs = maxOf(prev.endMs, s.endMs),
                    complete = s.complete,
                    interrupted = s.interrupted,
                    reconstructed = prev.reconstructed || s.reconstructed,
                    activityClasses = prev.activityClasses + s.activityClasses
                )
            } else {
                out += s
            }
        }
        return out
    }

    private fun capDuration(s: ReconstructedSession): ReconstructedSession =
        if (s.durationMs > rules.maxSessionMs)
            s.copy(endMs = s.startMs + rules.maxSessionMs, complete = false, reconstructed = true)
        else s
}
