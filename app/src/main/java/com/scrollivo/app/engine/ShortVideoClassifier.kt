package com.scrollivo.app.engine

import com.scrollivo.app.domain.*

/**
 * V1 classifier. Honest by construction:
 *  - UsageEvents cannot tell Reels/Shorts from other Instagram/YouTube use, so those are
 *    always GENERAL_APP_USAGE.
 *  - CONFIRMED_SHORT_VIDEO is never produced, because no signal available to V1 supports it.
 *  - TikTok is a short-video-first app, so longer foreground sessions are PROBABLE only.
 */
class ShortVideoClassifier {

    fun classify(session: ReconstructedSession): ClassificationResult {
        val platform = Platform.fromPackage(session.packageName)
            ?: return ClassificationResult(ActivityClass.UNKNOWN, Confidence.NONE, "unknown_package")

        val base = when (platform) {
            Platform.TIKTOK -> when {
                session.durationMs >= TIKTOK_MEDIUM_MS ->
                    ClassificationResult(ActivityClass.PROBABLE_SHORT_VIDEO, Confidence.MEDIUM, "tiktok_foreground_heuristic")
                session.durationMs >= TIKTOK_LOW_MS ->
                    ClassificationResult(ActivityClass.PROBABLE_SHORT_VIDEO, Confidence.LOW, "tiktok_foreground_heuristic")
                else ->
                    ClassificationResult(ActivityClass.GENERAL_APP_USAGE, Confidence.LOW, "tiktok_short_open")
            }
            Platform.INSTAGRAM, Platform.YOUTUBE, Platform.SNAPCHAT, Platform.FACEBOOK ->
                ClassificationResult(ActivityClass.GENERAL_APP_USAGE, Confidence.HIGH, "foreground_only_no_content_signal")
        }
        // Inferred boundaries make any label less trustworthy.
        return if (session.reconstructed) base.copy(confidence = base.confidence.lowered()) else base
    }

    private fun Confidence.lowered() = when (this) {
        Confidence.HIGH -> Confidence.MEDIUM
        Confidence.MEDIUM -> Confidence.LOW
        else -> this
    }

    private companion object {
        const val TIKTOK_LOW_MS = 15_000L
        const val TIKTOK_MEDIUM_MS = 60_000L
    }
}
