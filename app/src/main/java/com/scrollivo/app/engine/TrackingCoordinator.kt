package com.scrollivo.app.engine

import android.content.SharedPreferences
import com.scrollivo.app.data.SessionDao
import com.scrollivo.app.data.SessionEntity
import com.scrollivo.app.domain.Platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pull-based sync: runs when the app opens/resumes. No background service, no polling.
 * Each sync re-reads [rules.maxSessionMs] before the last sync so sessions that were still
 * open last time get finalized; deterministic ids make that idempotent.
 */
class TrackingCoordinator(
    private val source: UsageEventSource,
    private val reconstructor: SessionReconstructor,
    private val classifier: ShortVideoClassifier,
    private val dao: SessionDao,
    private val prefs: SharedPreferences,
    private val rules: SessionRules = SessionRules()
) {
    suspend fun sync(nowMs: Long): Int = withContext(Dispatchers.IO) {
        val last = prefs.getLong(KEY_LAST_SYNC, 0L)
        val startMs = if (last == 0L) nowMs - FIRST_SYNC_LOOKBACK_MS else last - rules.maxSessionMs
        val events = source.queryEvents(startMs, nowMs)
        val sessions = reconstructor.reconstruct(events, Platform.allPackages, nowMs)
        val rows = sessions.map {
            val r = classifier.classify(it)
            SessionEntity(
                id = "${it.packageName}@${it.startMs}",
                packageName = it.packageName,
                startMs = it.startMs,
                endMs = it.endMs,
                activityClass = r.activityClass.name,
                confidence = r.confidence.name,
                detectionSource = r.source,
                complete = it.complete,
                interrupted = it.interrupted,
                reconstructed = it.reconstructed
            )
        }
        dao.upsertAll(rows)
        prefs.edit().putLong(KEY_LAST_SYNC, nowMs).apply()
        rows.size
    }

    companion object {
        const val KEY_LAST_SYNC = "last_sync_ms"
        private const val FIRST_SYNC_LOOKBACK_MS = 7L * 24 * 60 * 60 * 1000
    }
}
