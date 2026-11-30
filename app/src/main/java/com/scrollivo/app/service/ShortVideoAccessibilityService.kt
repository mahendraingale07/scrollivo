package com.scrollivo.app.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import androidx.core.content.ContextCompat
import com.scrollivo.app.MainActivity
import com.scrollivo.app.ScrollivoApp
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.FeedRules
import com.scrollivo.app.engine.ShortVideoCounter
import com.scrollivo.app.engine.ShortVideoSessionDetector
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.drop
import java.time.LocalDate
import java.util.EnumMap

/**
 * Experimental short-video counter. Purpose: count Reels / Shorts / TikTok swipes and host the floating counter.
 *
 * Inspects bounded accessibility hierarchy metadata only while a tracked platform is foregrounded.
 * Candidate labels are reduced to an in-memory hash; raw labels are never logged or persisted.
 * Other apps are used only to detect foreground changes.
 * Nothing is uploaded. Counts are estimates: see DETECTION_LIMITATIONS.md.
 */
class ShortVideoAccessibilityService : AccessibilityService() {

    private val container get() = (application as ScrollivoApp).container
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO) // outlives the service on purpose
    private val handler = Handler(Looper.getMainLooper())
    private val counter = ShortVideoCounter() // retained for TikTok's existing swipe estimate
    private val sessionDetector = ShortVideoSessionDetector()
    private var pendingStabilizationPlatform: Platform? = null
    private var lastDuplicateLogAt = 0L
    private val loggedFeeds = mutableSetOf<Platform>()
    private val stabilizationRunnable = Runnable {
        pendingStabilizationPlatform?.let { inspectActiveHierarchy(it) }
    }
    private var pendingHierarchyPlatform: Platform? = null
    private val hierarchyRefreshRunnable = Runnable {
        pendingHierarchyPlatform?.let { inspectActiveHierarchy(it) }
    }
    private lateinit var overlay: OverlayController

    private var foregroundPkg: String? = null
    private var visitStartedAt = 0L
    private var ignoredPackages: Set<String> = setOf("com.android.systemui", "android")

    private var today: LocalDate = LocalDate.now()
    private val counts = EnumMap<Platform, Int>(Platform::class.java)
    private val pending = EnumMap<Platform, Int>(Platform::class.java)
    private val flushRunnable = Runnable { flush() }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            flush()
            overlay.hide()
            foregroundPkg = null
            counter.reset()
            sessionDetector.appExited()
            handler.removeCallbacks(stabilizationRunnable)
            handler.removeCallbacks(hierarchyRefreshRunnable)
            pendingStabilizationPlatform = null
            pendingHierarchyPlatform = null
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        overlay = OverlayController(this, ::overlayState, ::openScrollivo)
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        ignoredPackages = ignoredPackages + imm.enabledInputMethodList.map { it.packageName }
        ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)

        scope.launch { loadToday() }
        scope.launch { container.settings.state.collect { if (!it.overlayEnabled) overlay.hide() } }
        scope.launch {
            CounterControl.resetTick.drop(1).collect {
                counts.clear(); pending.clear(); handler.removeCallbacks(flushRunnable)
                if (overlay.isShowing) overlay.update()
            }
        }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindowChanged(pkg, e.className?.toString())
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> onWindowContentChanged(pkg)
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> onScrolled(pkg, e)
        }
    }

    private fun onWindowChanged(pkg: String, className: String?) {
        if (pkg in ignoredPackages) return
        if (pkg == packageName && className != MainActivity::class.java.name) return
        if (pkg != foregroundPkg) enterForeground(pkg)
        Platform.fromPackage(pkg)?.takeIf { container.settings.state.value.isTracked(it) }
            ?.let(::inspectActiveHierarchy)
    }

    private fun onWindowContentChanged(pkg: String) {
        val platform = Platform.fromPackage(pkg) ?: return
        if (!container.settings.state.value.isTracked(platform)) return
        if (pkg != foregroundPkg) enterForeground(pkg)
        pendingHierarchyPlatform = platform
        handler.removeCallbacks(hierarchyRefreshRunnable)
        handler.postDelayed(hierarchyRefreshRunnable, HIERARCHY_REFRESH_MS)
    }

    private fun enterForeground(pkg: String) {
        handler.removeCallbacks(hierarchyRefreshRunnable)
        pendingHierarchyPlatform = null
        foregroundPkg = pkg
        loggedFeeds.clear()
        flush()
        counter.onAppChanged(pkg)
        val platform = Platform.fromPackage(pkg)
        if (platform != null && platform != Platform.TIKTOK) {
            sessionDetector.resetForNewVisit(platform)
            handler.removeCallbacks(stabilizationRunnable)
            handler.removeCallbacks(hierarchyRefreshRunnable)
            pendingStabilizationPlatform = null
            pendingHierarchyPlatform = null
        } else {
            sessionDetector.appExited()
        }
        val settings = container.settings.state.value
        if (platform != null && settings.isTracked(platform)) {
            visitStartedAt = SystemClock.elapsedRealtime()
            overlay.resetDismissal()
            if (settings.overlayEnabled) overlay.show()
        } else {
            overlay.hide()
        }
    }

    private fun onScrolled(pkg: String, e: AccessibilityEvent) {
        val platform = Platform.fromPackage(pkg) ?: return
        val settings = container.settings.state.value
        if (!settings.isTracked(platform)) return
        if (pkg != foregroundPkg) enterForeground(pkg)

        if (platform == Platform.TIKTOK) {
            val (ids, classes) = chainOf(e)
            val matched = FeedRules.isShortFeedScroll(platform, ids, classes)
            val added = if (matched) counter.onFeedScroll(pkg, e.eventTime) else 0
            if (added > 0) addCount(platform, added)
            if (settings.detectionLab) DetectionLab.log("TikTok scroll | feed=$matched | +$added")
            return
        }
        inspectActiveHierarchy(platform, e)
    }

    /** Reads only accessibility structure and generic labels needed to distinguish feed and active item. */
    private fun inspectActiveHierarchy(platform: Platform, event: AccessibilityEvent? = null) {
        if (platform != Platform.INSTAGRAM && platform != Platform.YOUTUBE) return
        if (platform != Platform.fromPackage(foregroundPkg.orEmpty())) return
        val root = try { rootInActiveWindow } catch (e: Exception) {
            Log.w(DETECTOR_TAG, "${platform.displayName} hierarchy unavailable", e)
            return
        } ?: return

        val ids = mutableListOf<String?>()
        val classes = mutableListOf<String?>()
        val labels = mutableListOf<String?>()
        val itemLabels = mutableListOf<String>()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)
        var visited = 0
        try {
            while (queue.isNotEmpty() && visited < 180) {
                val (node, depth) = queue.removeFirst()
                visited++
                node.viewIdResourceName?.let(ids::add)
                node.className?.toString()?.let(classes::add)
                val text = node.text?.toString()?.trim()
                val description = node.contentDescription?.toString()?.trim()
                (text ?: description)?.takeIf { it.isNotEmpty() }?.let(labels::add)
                if (depth in 2..12) {
                    text?.takeIf(::isContentLabel)?.let(itemLabels::add)
                    description?.takeIf(::isContentLabel)?.let(itemLabels::add)
                }
                if (depth < 12) {
                    for (i in 0 until node.childCount) {
                        val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                        queue.add(child to depth + 1)
                    }
                }
                recycle(node)
            }
        } catch (e: Exception) {
            Log.w(DETECTOR_TAG, "${platform.displayName} hierarchy traversal failed", e)
        } finally {
            queue.forEach { recycle(it.first) }
        }

        event?.let {
            val (eventIds, eventClasses) = chainOf(it)
            ids += eventIds
            classes += eventClasses
        }
        val feed = FeedRules.isShortFeedHierarchy(platform, ids, classes, labels)
        val key = if (itemLabels.isNotEmpty()) {
            itemLabels.distinct().sorted().joinToString("|").hashCode().toUInt().toString(16)
        } else null

        if (!feed) {
            loggedFeeds.remove(platform)
            val previous = sessionDetector.feedExited()
            pendingStabilizationPlatform = null
            handler.removeCallbacks(stabilizationRunnable)
            logDetection(platform, "feed_exit", previous.reason)
            return
        }

        if (loggedFeeds.add(platform)) {
            logDetection(platform, "feed_detected", "hierarchy matched; trigger=${if (event == null) "window/content" else "TYPE_VIEW_SCROLLED"}")
        }
        val result = sessionDetector.observe(
            platform,
            ShortVideoSessionDetector.Observation(
                feedDetected = true,
                candidateKey = key,
                nowMs = SystemClock.elapsedRealtime()
            )
        )
        when {
            result.increment > 0 -> {
                addCount(platform, result.increment)
                logDetection(platform, if (platform == Platform.YOUTUBE) "short_confirmed" else "reel_confirmed", result.reason)
                pendingStabilizationPlatform = null
                handler.removeCallbacks(stabilizationRunnable)
            }
            result.state == ShortVideoSessionDetector.State.CANDIDATE_STABILIZING -> {
                if (result.reason == "candidate_started") {
                    logDetection(platform, "candidate_detected", "trigger=${if (event == null) "stabilization" else "TYPE_VIEW_SCROLLED"}")
                }
                pendingStabilizationPlatform = platform
                handler.removeCallbacks(stabilizationRunnable)
                handler.postDelayed(stabilizationRunnable, STABILIZATION_MS)
            }
            result.reason == "same_active_item" -> {
                val now = SystemClock.elapsedRealtime()
                if (now - lastDuplicateLogAt >= DUPLICATE_LOG_INTERVAL_MS) {
                    lastDuplicateLogAt = now
                    logDetection(platform, "duplicate_ignored", result.reason)
                }
            }
            result.reason == "no_active_item_evidence" -> logDetection(platform, "candidate_missing", result.reason)
        }
    }

    private fun isContentLabel(value: String): Boolean {
        if (value.length !in 2..120) return false
        val normalized = value.lowercase()
        return normalized !in GENERIC_ACCESSIBILITY_LABELS &&
            !normalized.startsWith("button ") &&
            !normalized.endsWith(" button") &&
            !normalized.matches(Regex("^[0-9,. ]+[km]?$"))
    }

    private fun logDetection(platform: Platform, event: String, detail: String) {
        val feedName = if (platform == Platform.YOUTUBE) "YouTube Shorts" else "Instagram Reels"
        Log.d(DETECTOR_TAG, "$feedName | $event | $detail")
        if (container.settings.state.value.detectionLab) DetectionLab.log("$feedName | $event | $detail")
    }

    /** View ids and class names only: from the scrolled view up through five parents. */
    private fun chainOf(e: AccessibilityEvent): Pair<List<String?>, List<String?>> {
        val ids = ArrayList<String?>()
        val classes = ArrayList<String?>()
        classes += e.className?.toString()
        var node: AccessibilityNodeInfo? = e.source
        var depth = 0
        while (node != null && depth < 6) {
            ids += node.viewIdResourceName
            classes += node.className?.toString()
            val parent = node.parent
            recycle(node)
            node = parent
            depth++
        }
        recycle(node)
        return ids to classes
    }

    @Suppress("DEPRECATION")
    private fun recycle(n: AccessibilityNodeInfo?) {
        if (Build.VERSION.SDK_INT < 33) n?.recycle()
    }

    private fun addCount(platform: Platform, n: Int) {
        rollDayIfNeeded()
        counts.merge(platform, n, Int::plus)
        pending.merge(platform, n, Int::plus)
        if (overlay.isShowing) overlay.update()
        if (pending.values.sum() >= 10) flush() else {
            handler.removeCallbacks(flushRunnable)
            handler.postDelayed(flushRunnable, 20_000)
        }
    }

    private fun rollDayIfNeeded() {
        val now = LocalDate.now()
        if (now != today) {
            flush()
            counts.clear()
            today = now
        }
    }

    private fun flush() {
        handler.removeCallbacks(flushRunnable)
        if (pending.isEmpty()) return
        val snapshot = pending.toMap()
        pending.clear()
        val key = today.toString()
        val dao = container.db.countDao()
        flushScope.launch { snapshot.forEach { (p, n) -> dao.add(key, p.name, n) } }
    }

    private suspend fun loadToday() {
        val key = today.toString()
        val rows = withContext(Dispatchers.IO) { container.db.countDao().getDay(key) }
        rows.forEach { r -> Platform.entries.firstOrNull { it.name == r.platform }?.let { counts.merge(it, r.count, Int::plus) } }
        if (overlay.isShowing) overlay.update()
    }

    private fun overlayState(): OverlayController.State {
        rollDayIfNeeded()
        val s = container.settings.state.value
        val total = counts.values.sum()
        val elapsed = if (visitStartedAt == 0L) 0L else SystemClock.elapsedRealtime() - visitStartedAt
        return OverlayController.State(
            total = total,
            perPlatform = counts.toMap(),
            trackedPlatforms = s.trackedPlatforms(),
            sessionMs = elapsed,
            goalLabel = if (s.countGoalEnabled) "$total / ${s.countGoal}" else null
        )
    }

    private fun openScrollivo() {
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (_: Exception) { /* background-start restrictions vary by device; needs real-device validation */ }
    }

    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        flush()
        handler.removeCallbacks(stabilizationRunnable)
        handler.removeCallbacks(hierarchyRefreshRunnable)
        handler.removeCallbacks(flushRunnable)
        sessionDetector.appExited()
        if (::overlay.isInitialized) overlay.hide()
        runCatching { unregisterReceiver(screenOff) }
        scope.cancel()
        return super.onUnbind(intent)
    }

    private companion object {
        const val DETECTOR_TAG = "SCROLLIVO_VIDEO_DETECTOR"
        const val STABILIZATION_MS = 600L
        const val HIERARCHY_REFRESH_MS = 180L
        const val DUPLICATE_LOG_INTERVAL_MS = 3_000L
        val GENERIC_ACCESSIBILITY_LABELS = setOf(
            "home", "search", "reels", "shorts", "create", "notifications", "profile",
            "like", "comment", "share", "send", "more", "back", "close", "subscribe"
        )
    }
}
