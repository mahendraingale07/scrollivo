package com.scrollivo.app.domain

enum class Platform(val displayName: String, val shortLabel: String, val packages: Set<String>) {
    INSTAGRAM("Instagram", "Reels", setOf("com.instagram.android")),
    YOUTUBE("YouTube", "Shorts", setOf("com.google.android.youtube")),
    TIKTOK("TikTok", "Videos", setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill")),
    SNAPCHAT("Snapchat", "Spotlight", setOf("com.snapchat.android")),
    FACEBOOK("Facebook", "Reels", setOf("com.facebook.katana"));

    val feedName: String get() = "$displayName $shortLabel"

    companion object {
        val allPackages: Set<String> = entries.flatMap { it.packages }.toSet()
        fun fromPackage(pkg: String): Platform? = entries.firstOrNull { pkg in it.packages }
        fun installedPackages(installed: Set<String>): Map<Platform, Set<String>> =
            entries.associate { p -> p to (p.packages.intersect(installed)) }.filterValues { it.isNotEmpty() }
    }
}

/** Android-independent view of the UsageEvents we care about. */
enum class EventType {
    ACTIVITY_RESUMED, ACTIVITY_PAUSED, ACTIVITY_STOPPED,
    SCREEN_OFF, KEYGUARD_SHOWN, DEVICE_SHUTDOWN, DEVICE_STARTUP
}

data class RawUsageEvent(
    val packageName: String,
    val className: String?,
    val timestampMs: Long,
    val type: EventType
)

data class ReconstructedSession(
    val packageName: String,
    val startMs: Long,
    val endMs: Long,
    /** True when we saw a real end event (pause/stop/screen off). */
    val complete: Boolean,
    /** True when the session ended because of lock, shutdown, or another app taking over without a pause event. */
    val interrupted: Boolean,
    /** True when start or end had to be inferred rather than observed. */
    val reconstructed: Boolean,
    val activityClasses: Set<String>
) {
    val durationMs: Long get() = endMs - startMs
}

enum class ActivityClass {
    CONFIRMED_SHORT_VIDEO, PROBABLE_SHORT_VIDEO, GENERAL_APP_USAGE, UNKNOWN, DETECTION_UNAVAILABLE
}

enum class Confidence { NONE, LOW, MEDIUM, HIGH }

data class ClassificationResult(
    val activityClass: ActivityClass,
    val confidence: Confidence,
    /** Identifies which rule produced the label, so results are explainable. */
    val source: String
)

data class ClassifiedSession(val session: ReconstructedSession, val result: ClassificationResult)
