package com.scrollivo.app.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Rect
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
import com.scrollivo.app.data.SettingsState
import com.scrollivo.app.ScrollivoApp
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.FeedRules
import com.scrollivo.app.engine.ShortVideoContextGate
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
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO) // outlives the service on purpose
    private val handler = Handler(Looper.getMainLooper())
    private val counter = ShortVideoCounter() // retained for TikTok's existing swipe estimate
    private val sessionDetector get() = container.shortVideoSessionDetector
    private val contextGate = ShortVideoContextGate()
    private var pendingContextPlatform: Platform? = null
    private var contextCheckIsUncertaintyRetry = false
    private var uncertainRecheckAttempts = 0
    private var bubbleContextActive = false
    private var lastLoggedContextState: ShortVideoContextGate.State? = null
    private val contextCheckRunnable = Runnable {
        pendingContextPlatform?.let { platform ->
            contextCheckIsUncertaintyRetry =
                contextGate.state() == ShortVideoContextGate.State.DETECTION_UNCERTAIN
            try {
                inspectActiveHierarchy(platform)
            } finally {
                contextCheckIsUncertaintyRetry = false
            }
        }
    }
    private var pendingStabilizationPlatform: Platform? = null
    private var lastDuplicateLogAt = 0L
    private var lastPageScrollLogAt = 0L
    private var lastYouTubeContentEventLogAt = 0L
    private val loggedFeeds = mutableSetOf<Platform>()
    private data class ViewerPageScrollEvidence(
        val fromIndex: Int,
        val toIndex: Int,
        val itemCount: Int,
        val scrollableSource: Boolean,
        val fullScreenScrollableSource: Boolean,
        val viewerInSourcePath: Boolean
    ) {
        val hasUsablePageIndexes: Boolean
            get() = fromIndex >= 0 && toIndex >= 0 && fullScreenScrollableSource && viewerInSourcePath
        val viewerScrollObserved: Boolean
            get() = scrollableSource && viewerInSourcePath
        val stablePageIndex: Int?
            get() = fromIndex.takeIf { hasUsablePageIndexes && it == toIndex }
        val firstVisiblePageIndex: Int?
            get() = fromIndex.takeIf { hasUsablePageIndexes }
    }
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
            applyContextUpdate(null, contextGate.foregroundChanged(null))
            handler.removeCallbacks(contextCheckRunnable)
            pendingContextPlatform = null
            handler.removeCallbacks(stabilizationRunnable)
            handler.removeCallbacks(hierarchyRefreshRunnable)
            pendingStabilizationPlatform = null
            pendingHierarchyPlatform = null
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(DETECTOR_TAG, "service_connected | accessibility service active")
        overlay = OverlayController(this, ::overlayState, ::openScrollivo)
        if (!scope.isActive) scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        ignoredPackages = ignoredPackages + imm.enabledInputMethodList.map { it.packageName }
        ContextCompat.registerReceiver(this, screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)

        scope.launch { loadToday() }
        scope.launch { container.settings.state.collect(::onSettingsChanged) }
        scope.launch {
            CounterControl.resetTick.drop(1).collect {
                counts.clear(); pending.clear(); handler.removeCallbacks(flushRunnable)
                if (overlay.isShowing) overlay.update()
            }
        }
    }

    private fun onSettingsChanged(settings: SettingsState) {
        if (!settings.overlayEnabled) overlay.hide()
        else if (bubbleContextActive) overlay.show()

        val platform = Platform.fromPackage(foregroundPkg.orEmpty()) ?: return
        if (platform != Platform.INSTAGRAM && platform != Platform.YOUTUBE) return
        if (!settings.isTracked(platform)) {
            applyContextUpdate(platform, contextGate.foregroundChanged(null))
            resetContextCallbacks()
            sessionDetector.feedExited()
        } else if (contextGate.state() == ShortVideoContextGate.State.NOT_IN_TRACKED_APP) {
            applyContextUpdate(platform, contextGate.foregroundChanged(platform))
            inspectActiveHierarchy(platform)
        }
    }

    private fun applyContextUpdate(platform: Platform?, update: ShortVideoContextGate.Update) {
        if (platform != null && update.state != lastLoggedContextState) {
            lastLoggedContextState = update.state
            logDetection(platform, "context_state", update.state.name)
        } else if (platform == null) {
            lastLoggedContextState = update.state
        }

        if (update.showCounter && !bubbleContextActive) {
            bubbleContextActive = true
            if (container.settings.state.value.overlayEnabled) {
                overlay.show()
                Log.d(DETECTOR_TAG, "Counter activation requested; attached=${overlay.isShowing}")
            } else {
                Log.d(DETECTOR_TAG, "Counter activation skipped; disabled in settings")
            }
        } else if (!update.showCounter) {
            if (bubbleContextActive || overlay.isShowing) overlay.hide()
            bubbleContextActive = false
        }

        if (update.contextEnded && platform != null) {
            sessionDetector.feedExited()
            handler.removeCallbacks(stabilizationRunnable)
            pendingStabilizationPlatform = null
        }
    }

    private fun scheduleContextCheck(platform: Platform, delayMs: Long) {
        pendingContextPlatform = platform
        handler.removeCallbacks(contextCheckRunnable)
        handler.postDelayed(contextCheckRunnable, delayMs)
    }

    private fun resetContextCallbacks() {
        handler.removeCallbacks(contextCheckRunnable)
        pendingContextPlatform = null
        contextCheckIsUncertaintyRetry = false
        uncertainRecheckAttempts = 0
        handler.removeCallbacks(stabilizationRunnable)
        pendingStabilizationPlatform = null
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindowChanged(pkg, e.className?.toString())
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> onWindowContentChanged(pkg, e)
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

    private fun onWindowContentChanged(pkg: String, event: AccessibilityEvent) {
        val platform = Platform.fromPackage(pkg) ?: return
        if (!container.settings.state.value.isTracked(platform)) return
        if (pkg != foregroundPkg) enterForeground(pkg)
        if (platform == Platform.YOUTUBE) logYouTubeContentEvent(event)
        pendingHierarchyPlatform = platform
        handler.removeCallbacks(hierarchyRefreshRunnable)
        handler.postDelayed(hierarchyRefreshRunnable, HIERARCHY_REFRESH_MS)
    }

    /** Logs viewer event metadata only; no accessible text or descriptions are retained or emitted. */
    private fun logYouTubeContentEvent(event: AccessibilityEvent) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastYouTubeContentEventLogAt < YOUTUBE_CONTENT_EVENT_LOG_INTERVAL_MS) return

        var node: AccessibilityNodeInfo? = event.source
        val source = node
        val sourceId = source?.viewIdResourceName?.substringAfterLast('/')
        val sourceClass = source?.className?.toString()?.substringAfterLast('.')
        val sourceScrollable = source?.isScrollable == true
        val viewerPathIds = mutableListOf<String>()
        var viewerInPath = false
        var depth = 0
        try {
            while (node != null && depth < 8) {
                val name = node.viewIdResourceName?.substringAfterLast('/')?.lowercase()
                if (name != null && (isYouTubeViewerNode(name) || name.contains("reel"))) {
                    viewerPathIds += name
                }
                if (isYouTubeViewerNode(name)) viewerInPath = true
                val parent = node.parent
                recycle(node)
                node = parent
                depth++
            }
        } finally {
            recycle(node)
        }
        if (!viewerInPath && viewerPathIds.isEmpty()) return

        lastYouTubeContentEventLogAt = now
        logDetection(
            Platform.YOUTUBE,
            "content_event",
            "changeTypes=${event.contentChangeTypes} source=${sourceClass ?: "unknown"}/${sourceId ?: "unknown"} " +
                "sourceScrollable=$sourceScrollable viewerPath=$viewerInPath " +
                "path=${viewerPathIds.distinct().joinToString(",")}"
        )
    }

    private fun enterForeground(pkg: String) {
        val previousPackage = foregroundPkg
        Log.d(DETECTOR_TAG, "foreground_change | from=${previousPackage ?: "none"} to=$pkg")
        resetContextCallbacks()
        handler.removeCallbacks(hierarchyRefreshRunnable)
        pendingHierarchyPlatform = null
        foregroundPkg = pkg
        loggedFeeds.clear()
        lastLoggedContextState = null
        flush()
        counter.onAppChanged(pkg)
        val platform = Platform.fromPackage(pkg)
        if (platform != null && platform != Platform.TIKTOK) {
            if (sessionDetector.hasConfirmedActiveSession(platform)) {
                Log.d(DETECTOR_TAG, "session_resume | platform=${platform.name} confirmed item retained across service reconnect")
            } else {
                sessionDetector.resetForNewVisit(platform)
            }
        } else {
            sessionDetector.appExited()
        }

        val settings = container.settings.state.value
        val reelsOrShorts = platform?.takeIf {
            it != Platform.TIKTOK && settings.isTracked(it)
        }
        applyContextUpdate(reelsOrShorts, contextGate.foregroundChanged(reelsOrShorts))

        if (platform != null && settings.isTracked(platform)) {
            visitStartedAt = SystemClock.elapsedRealtime()
            overlay.resetDismissal()
            if (platform == Platform.TIKTOK) {
                bubbleContextActive = true
                if (settings.overlayEnabled) overlay.show()
            }
        } else {
            bubbleContextActive = false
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
            handleUncertainContext(platform, "active hierarchy access failed")
            return
        } ?: run {
            handleUncertainContext(platform, "active hierarchy unavailable")
            return
        }

        val ids = mutableListOf<String?>()
        val structuralNonViewerIds = mutableListOf<String?>()
        val classes = mutableListOf<String?>()
        val labels = mutableListOf<String?>()
        val itemLabels = mutableListOf<String>()
        val youtubeItemLabels = mutableListOf<String>()
        data class AccessibilityVisit(
            val node: AccessibilityNodeInfo,
            val depth: Int,
            val insideShortsViewer: Boolean
        )
        val queue = ArrayDeque<AccessibilityVisit>()
        queue.add(AccessibilityVisit(root, 0, false))
        var visited = 0
        var traversalFailed = false
        var playerSurfaceInShortsViewer = false
        var reelRecyclerOccupiesScreen = false
        val activeWindowBounds = Rect().also(root::getBoundsInScreen)
        try {
            while (queue.isNotEmpty() && visited < 240) {
                val visit = queue.removeFirst()
                val node = visit.node
                val depth = visit.depth
                visited++
                val nodeId = node.viewIdResourceName
                val nodeClass = node.className?.toString()
                val visibleToUser = node.isVisibleToUser
                val insideShortsViewer = visit.insideShortsViewer ||
                    (visibleToUser && isYouTubeViewerNode(nodeId))
                if (visibleToUser) {
                    nodeId?.let(ids::add)
                    nodeClass?.let(classes::add)
                    if (insideShortsViewer && isPlayerSurfaceClass(nodeClass)) {
                        playerSurfaceInShortsViewer = true
                    }
                    if (
                        platform == Platform.YOUTUBE &&
                        isLegacyYouTubeRecycler(nodeId) &&
                        fillsActiveWindow(node, activeWindowBounds)
                    ) {
                        reelRecyclerOccupiesScreen = true
                    }
                    val text = node.text?.toString()?.trim()
                    val description = node.contentDescription?.toString()?.trim()
                    (text ?: description)?.takeIf { it.isNotEmpty() }?.let(labels::add)
                    if (depth in 2..16 && FeedRules.isStableCandidateLabelNode(nodeId)) {
                        val textLabel = text?.takeIf(::isContentLabel)
                        val descriptionLabel = description?.takeIf(::isContentLabel)
                        if (platform == Platform.YOUTUBE && insideShortsViewer) {
                            // Restrict item identity to the active Shorts viewer subtree. Labels are
                            // hashed in memory and never logged or persisted.
                            textLabel?.let(youtubeItemLabels::add)
                            descriptionLabel?.let(youtubeItemLabels::add)
                        } else if (platform != Platform.YOUTUBE) {
                            textLabel?.let(itemLabels::add)
                            descriptionLabel?.let(itemLabels::add)
                        }
                    }
                } else if (FeedRules.isKnownNonViewerHierarchyId(platform, nodeId)) {
                    nodeId?.let(structuralNonViewerIds::add)
                }
                if (depth < 16) {
                    for (i in 0 until node.childCount) {
                        val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                        queue.add(AccessibilityVisit(child, depth + 1, insideShortsViewer))
                    }
                }
                recycle(node)
            }
        } catch (e: Exception) {
            traversalFailed = true
            Log.w(DETECTOR_TAG, "${platform.displayName} hierarchy traversal failed", e)
        } finally {
            queue.forEach { recycle(it.node) }
        }
        if (traversalFailed) {
            handleUncertainContext(platform, "hierarchy traversal failed")
            return
        }

        val pageScrollEvidence = event?.let {
            inspectViewerPageScroll(it, platform, activeWindowBounds)
        }
        event?.let {
            val (eventIds, eventClasses) = chainOf(it, visibleOnly = true)
            ids += eventIds
            classes += eventClasses
        }
        val evidence = FeedRules.classifyShortFeedHierarchy(
            platform,
            ids,
            classes,
            labels,
            playerSurfaceInShortsViewer,
            reelRecyclerOccupiesScreen,
            structuralNonViewerViewIds = structuralNonViewerIds
        )
        if (evidence == FeedRules.ViewerEvidence.UNCERTAIN) {
            val viewerMarker = when (platform) {
                Platform.INSTAGRAM -> ids.any {
                    it?.substringAfterLast('/') in setOf(
                        "clips_viewer_view_pager",
                        "clips_viewer_fragment",
                        "root_clips_layout"
                    )
                }
                Platform.YOUTUBE -> ids.any(::isYouTubeViewerNode)
                else -> false
            }
            val nonViewerMarker = ids.any {
                val name = it?.substringAfterLast('/')
                name in setOf(
                    "reels_tray_container",
                    "main_feed_action_bar",
                    "row_feed_profile_header",
                    "results",
                    "home_feed",
                    "browse_feed",
                    "search_results",
                    "subscriptions_feed",
                    "library_feed"
                )
            }
            handleUncertainContext(
                platform,
                "ambiguous hierarchy (viewerMarker=$viewerMarker, nonViewerMarker=$nonViewerMarker, visibleIds=${ids.size})"
            )
            return
        }
        uncertainRecheckAttempts = 0
        val feed = evidence == FeedRules.ViewerEvidence.ACTIVE
        val now = SystemClock.elapsedRealtime()
        if (feed && event != null && pageScrollEvidence != null &&
            now - lastPageScrollLogAt >= PAGE_SCROLL_LOG_INTERVAL_MS
        ) {
            lastPageScrollLogAt = now
            val scroll = pageScrollEvidence
            logDetection(
                platform,
                if (scroll.hasUsablePageIndexes) "page_scroll_evidence" else "scroll_metadata",
                "from=${scroll.fromIndex} to=${scroll.toIndex} itemCount=${scroll.itemCount} " +
                    "fullScreenSource=${scroll.fullScreenScrollableSource} scrollableSource=${scroll.scrollableSource} " +
                    "viewerSource=${scroll.viewerInSourcePath} viewerTransition=${scroll.viewerScrollObserved}"
            )
        }
        val contextUpdate = contextGate.observe(feed, now)
        applyContextUpdate(platform, contextUpdate)

        if (feed && !contextUpdate.showCounter) {
            scheduleContextCheck(platform, CONTEXT_ENTRY_CONFIRM_MS)
            return
        }
        if (contextUpdate.state == ShortVideoContextGate.State.SHORT_VIDEO_CONTEXT_LOST) {
            scheduleContextCheck(platform, CONTEXT_EXIT_GRACE_MS)
            return
        }
        handler.removeCallbacks(contextCheckRunnable)
        pendingContextPlatform = null

        if (!feed) {
            val wasLogged = loggedFeeds.remove(platform)
            sessionDetector.feedExited()
            handler.removeCallbacks(stabilizationRunnable)
            pendingStabilizationPlatform = null
            if (wasLogged) logDetection(platform, "feed_exit", "viewer-specific hierarchy no longer present")
            return
        }

        if (loggedFeeds.add(platform)) {
            logDetection(platform, "feed_detected", "viewer hierarchy confirmed; trigger=${if (event == null) "window/content" else "TYPE_VIEW_SCROLLED"}")
        }
        val identityLabels = if (platform == Platform.YOUTUBE) youtubeItemLabels else itemLabels
        // Use only the longest label to ensure key stability across scroll positions
        // (caption/username is typically the longest and most persistent label)
        val primaryLabel = identityLabels.maxByOrNull { it.length }
        val key = if (primaryLabel != null) {
            primaryLabel.hashCode().toUInt().toString(16)
        } else if (pageScrollEvidence?.stablePageIndex != null) {
            // Fallback identity for videos with no readable labels: use stable page index.
            // Same page index in the same feed visit is deduplicated by watchedKeys.
            "page:${pageScrollEvidence.stablePageIndex}"
        } else {
            null
        }
        val isAdCandidate = key != null && identityLabels.any { isAdLabel(it) }
        val result = sessionDetector.observe(
            platform,
            ShortVideoSessionDetector.Observation(
                feedDetected = true,
                candidateKey = key,
                nowMs = now,
                stablePageIndex = pageScrollEvidence?.stablePageIndex,
                firstVisiblePageIndex = pageScrollEvidence?.firstVisiblePageIndex,
                viewerScrollObserved = pageScrollEvidence?.viewerScrollObserved == true,
                isAd = isAdCandidate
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
                    logDetection(
                        platform,
                        "candidate_detected",
                        "trigger=${if (event == null) "stabilization" else "TYPE_VIEW_SCROLLED"} identityLabels=${identityLabels.size}"
                    )
                }
                pendingStabilizationPlatform = platform
                handler.removeCallbacks(stabilizationRunnable)
                handler.postDelayed(stabilizationRunnable, STABILIZATION_MS)
            }
            result.reason == "same_active_item" -> {
                val lastLogAt = lastDuplicateLogAt
                if (now - lastLogAt >= DUPLICATE_LOG_INTERVAL_MS) {
                    lastDuplicateLogAt = now
                    logDetection(platform, "duplicate_ignored", result.reason)
                }
            }
            result.reason == "no_active_item_evidence" -> logDetection(
                platform,
                "candidate_missing",
                "${result.reason} identityLabels=${identityLabels.size}"
            )
            result.reason == "content_change_without_page_transition" -> {
                logDetection(platform, "candidate_rejected", "content labels changed without a stable viewer-page transition")
            }
        }
    }

    private fun inspectViewerPageScroll(
        event: AccessibilityEvent,
        platform: Platform,
        windowBounds: Rect
    ): ViewerPageScrollEvidence? {
        if (event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return null

        val source = event.source
        var node: AccessibilityNodeInfo? = source
        var depth = 0
        val scrollableSource = source?.isScrollable == true
        val fullScreenScrollableSource = scrollableSource && source?.let {
            fillsActiveWindow(it, windowBounds)
        } == true
        var viewerInSourcePath = false
        try {
            while (node != null && depth < 8) {
                val name = node.viewIdResourceName?.substringAfterLast('/')?.lowercase()
                if (isPageViewerId(platform, name)) viewerInSourcePath = true
                val parent = node.parent
                recycle(node)
                node = parent
                depth++
            }
        } finally {
            recycle(node)
        }

        return ViewerPageScrollEvidence(
            fromIndex = event.fromIndex,
            toIndex = event.toIndex,
            itemCount = event.itemCount,
            scrollableSource = scrollableSource,
            fullScreenScrollableSource = fullScreenScrollableSource,
            viewerInSourcePath = viewerInSourcePath
        )
    }

    private fun isPageViewerId(platform: Platform, name: String?): Boolean {
        if (name == null) return false
        return when (platform) {
            Platform.INSTAGRAM -> name in setOf(
                "clips_viewer_view_pager",
                "clips_viewer_fragment",
                "root_clips_layout"
            )
            Platform.YOUTUBE -> name in setOf(
                "reel_watch_fragment_root",
                "shorts_player_container",
                "shorts_player_view",
                "shorts_player_page_container",
                "reel_player_page_container",
                "reel_recycler"
            )
            Platform.TIKTOK -> false
        }
    }

    private fun isYouTubeViewerNode(viewId: String?): Boolean {
        val name = viewId?.substringAfter(":id/")?.lowercase() ?: return false
        return name.contains("shorts") ||
            name.contains("reel") ||
            name == "reel_watch_fragment_root" ||
            name == "reel_player_page_container"
    }

    private fun isPlayerSurfaceClass(className: String?): Boolean =
        className?.let {
            it.contains("PlayerView") || it.contains("TextureView") || it.contains("SurfaceView")
        } == true

    private fun isLegacyYouTubeRecycler(viewId: String?): Boolean =
        viewId?.endsWith(":id/reel_recycler") == true ||
            viewId?.endsWith("/reel_recycler") == true

    private fun fillsActiveWindow(node: AccessibilityNodeInfo, windowBounds: Rect): Boolean {
        if (windowBounds.isEmpty) return false
        val nodeBounds = Rect()
        node.getBoundsInScreen(nodeBounds)
        if (!nodeBounds.intersect(windowBounds)) return false
        return nodeBounds.width() >= windowBounds.width() * 0.75f &&
            nodeBounds.height() >= windowBounds.height() * 0.75f
    }

    private fun handleUncertainContext(platform: Platform, reason: String) {
        val wasUncertain = contextGate.state() == ShortVideoContextGate.State.DETECTION_UNCERTAIN
        val update = contextGate.observe(null, SystemClock.elapsedRealtime())
        applyContextUpdate(platform, update)
        handler.removeCallbacks(stabilizationRunnable)
        pendingStabilizationPlatform = null
        sessionDetector.evidenceUnavailable()
        loggedFeeds.remove(platform)
        if (!wasUncertain) {
            uncertainRecheckAttempts = 0
            Log.w(DETECTOR_TAG, "${platform.displayName} context uncertain: $reason")
            scheduleContextCheck(platform, CONTEXT_UNCERTAIN_RECHECK_MS)
        } else if (contextCheckIsUncertaintyRetry && uncertainRecheckAttempts < MAX_UNCERTAIN_FOLLOW_UPS) {
            uncertainRecheckAttempts++
            scheduleContextCheck(platform, CONTEXT_UNCERTAIN_FOLLOW_UP_MS)
        }
    }

    private fun isContentLabel(value: String): Boolean {
        if (value.length !in 3..120) return false
        val normalized = value.lowercase()
        if (normalized in GENERIC_ACCESSIBILITY_LABELS) return false
        if (normalized.startsWith("button ") || normalized.endsWith(" button")) return false
        // Filter out counts, timestamps, and metadata to stabilize candidate identity
        if (normalized.matches(Regex("^[0-9,.\\s]+[kmb]?(\\s*(likes|comments|shares|views|viewers|ago|h|d|m|s))?$"))) return false
        if (normalized.matches(Regex("^[0-9:.]+/[0-9:.]+$"))) return false
        if (normalized.matches(Regex("^[0-9\\s]+%?$"))) return false
        return true
    }

    /** True only when an item's visible label indicates an advertisement rather than creator content. */
    private fun isAdLabel(value: String): Boolean {
        val normalized = value.lowercase()
        return AD_LABELS.any { keyword -> normalized.contains(keyword) }
    }

    private fun logDetection(platform: Platform, event: String, detail: String) {
        val feedName = if (platform == Platform.YOUTUBE) "YouTube Shorts" else "Instagram Reels"
        Log.d(DETECTOR_TAG, "$feedName | $event | $detail")
        if (container.settings.state.value.detectionLab) DetectionLab.log("$feedName | $event | $detail")
    }

    /** View ids and class names only: from the scrolled view up through five parents. */
    private fun chainOf(
        e: AccessibilityEvent,
        visibleOnly: Boolean = false
    ): Pair<List<String?>, List<String?>> {
        val ids = ArrayList<String?>()
        val classes = ArrayList<String?>()
        classes += e.className?.toString()
        var node: AccessibilityNodeInfo? = e.source
        var depth = 0
        while (node != null && depth < 6) {
            if (!visibleOnly || node.isVisibleToUser) {
                ids += node.viewIdResourceName
                classes += node.className?.toString()
            }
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
        Log.d(DETECTOR_TAG, "counter_increment | platform=${platform.name} added=$n total=${counts[platform] ?: 0}")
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

    override fun onInterrupt() {
        contextGate.foregroundChanged(null)
        bubbleContextActive = false
        if (::overlay.isInitialized) overlay.hide()
        resetContextCallbacks()
        sessionDetector.evidenceUnavailable()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        Log.w(DETECTOR_TAG, "service_unbound | accessibility service disconnected")
        flush()
        handler.removeCallbacks(contextCheckRunnable)
        handler.removeCallbacks(stabilizationRunnable)
        handler.removeCallbacks(hierarchyRefreshRunnable)
        handler.removeCallbacks(flushRunnable)
        pendingContextPlatform = null
        pendingStabilizationPlatform = null
        pendingHierarchyPlatform = null
        contextGate.foregroundChanged(null)
        bubbleContextActive = false
        if (::overlay.isInitialized) overlay.hide()
        runCatching { unregisterReceiver(screenOff) }
        scope.cancel()
        return super.onUnbind(intent)
    }

    private companion object {
        const val DETECTOR_TAG = "SCROLLIVO_VIDEO_DETECTOR"
        const val STABILIZATION_MS = 600L
        const val HIERARCHY_REFRESH_MS = 180L
        const val CONTEXT_ENTRY_CONFIRM_MS = 220L
        const val CONTEXT_EXIT_GRACE_MS = 450L
        const val CONTEXT_UNCERTAIN_RECHECK_MS = 250L
        const val CONTEXT_UNCERTAIN_FOLLOW_UP_MS = 500L
        const val MAX_UNCERTAIN_FOLLOW_UPS = 1
        const val DUPLICATE_LOG_INTERVAL_MS = 3_000L
        const val PAGE_SCROLL_LOG_INTERVAL_MS = 1_000L
        const val YOUTUBE_CONTENT_EVENT_LOG_INTERVAL_MS = 750L
        val GENERIC_ACCESSIBILITY_LABELS = setOf(
            "home", "search", "reels", "shorts", "create", "notifications", "profile",
            "like", "comment", "share", "send", "more", "back", "close", "subscribe"
        )
        /** Ad indicator keywords matched against item labels only; never logged or persisted. */
        val AD_LABELS = setOf(
            "sponsored", "ad", "promoted", "paid_partnership", "paidpartnership"
        )
    }
}
