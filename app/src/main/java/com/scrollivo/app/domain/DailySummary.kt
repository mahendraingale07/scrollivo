package com.scrollivo.app.domain

data class SessionSlice(
    val packageName: String,
    val startMs: Long,
    val endMs: Long,
    val activityClass: ActivityClass
)

/** Totals for one day. Confirmed / probable / general are kept separate and never merged. */
data class DailySummary(
    val totalMs: Long,
    val confirmedShortMs: Long,
    val probableShortMs: Long,
    val generalMs: Long,
    val unknownMs: Long,
    val sessionCount: Int,
    val perPlatformMs: Map<Platform, Long>
) {
    companion object {
        fun from(sessions: List<SessionSlice>, dayStartMs: Long, dayEndMs: Long): DailySummary {
            var confirmed = 0L; var probable = 0L; var general = 0L; var unknown = 0L
            var count = 0
            val platforms = mutableMapOf<Platform, Long>()
            for (s in sessions) {
                val start = maxOf(s.startMs, dayStartMs)
                val end = minOf(s.endMs, dayEndMs) // clip sessions that cross midnight
                if (end <= start) continue
                val d = end - start
                count++
                when (s.activityClass) {
                    ActivityClass.CONFIRMED_SHORT_VIDEO -> confirmed += d
                    ActivityClass.PROBABLE_SHORT_VIDEO -> probable += d
                    ActivityClass.GENERAL_APP_USAGE -> general += d
                    else -> unknown += d
                }
                Platform.fromPackage(s.packageName)?.let { platforms.merge(it, d, Long::plus) }
            }
            return DailySummary(confirmed + probable + general + unknown, confirmed, probable, general, unknown, count, platforms)
        }
    }
}
