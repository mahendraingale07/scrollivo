package com.scrollivo.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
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
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import com.scrollivo.app.MainActivity
import com.scrollivo.app.data.SettingsState
import com.scrollivo.app.ScrollivoApp
import com.scrollivo.app.domain.Platform
import com.scrollivo.app.engine.FeedRules
import com.scrollivo.app.engine.ShortVideoContextGate
import com.scrollivo.app.engine.ShortVideoCounter
import com.scrollivo.app.engine.ShortVideoSessionDetector
import com.scrollivo.app.engine.ViewerScrollPageTracker
import com.scrollivo.app.ui.theme.usage.UsageThemeProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.drop
import java.time.LocalDate
import java.util.EnumMap

/**
 * Experimental short-video counter. Purpose: count Reels / Shorts / TikTok swipes and host the floating counter.
 *
 * Inspects bounded accessibility view ids and class names while a tracked platform is foregrounded.
 * On API 33+, YouTube and Snapchat page-node unique ids may be used as in-memory item keys.
 * No accessibility text, descriptions, or raw events are retained, logged, or persisted.
 * Other apps are used only to detect foreground changes.
 * Nothing is uploaded. Counts are estimates: see DETECTION_LIMITATIONS.md.
 */
class ShortVideoAccessibilityService : AccessibilityService() {

    private val container get() = (application as ScrollivoApp).container
    private var scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO) // outlives the service on purpose
    private val handler = Handler(Looper.getMainLooper())
    private val counter = ShortVideoCounter() // TikTok and viewer-scroll fallback counting
    private val sessionDetector get() = container.shortVideoSessionDetector
    private val contextGate = ShortVideoContextGate()
    private var pendingContextPlatform: Platform? = null
    private var contextCheckIsUncertaintyRetry = false
    private var uncertainRecheckAttempts = 0
    private var bubbleContextActive = false
    private var lastLoggedContextState: ShortVideoContextGate.State? = null
    private var youtubeViewerPathConfirmed = false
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
    private var lastHierarchyProbeAt = 0L
    private var lastSnapchatMarkerProbeAt = 0L
    private var lastYouTubeContentEventLogAt = 0L
    private var lastSnapchatEventLogAt = 0L
    private var lastSnapchatScrollEventLogAt = 0L
    private var lastYouTubeScrollEventLogAt = 0L
    private var lastYouTubePageScrollEventLogAt = 0L
    private val loggedFeeds = mutableSetOf<Platform>()
    private val tiktokPageAdStatus = mutableMapOf<Int, Boolean>()
    private var currentViewerPageIndex: Int? = null
    private val snapchatScrollPageTracker = ViewerScrollPageTracker(
        minimumTransitionFraction = SNAPCHAT_SCROLL_TRANSITION_FRACTION,
        restingTolerancePx = SNAPCHAT_SCROLL_RESTING_TOLERANCE_PX,
        maximumReversalRecoilFraction = SNAPCHAT_SCROLL_RECOIL_FRACTION
    )
    private val youtubeScrollPageTracker = ViewerScrollPageTracker(
        minimumTransitionFraction = YOUTUBE_SCROLL_TRANSITION_FRACTION,
        restingTolerancePx = YOUTUBE_SCROLL_RESTING_TOLERANCE_PX,
        maximumReversalRecoilFraction = YOUTUBE_SCROLL_RECOIL_FRACTION
    )
    private data class ViewerPageScrollEvidence(
        val fromIndex: Int,
        val toIndex: Int,
        val itemCount: Int,
        val scrollableSource: Boolean,
        val fullScreenScrollableSource: Boolean,
        val viewerInSourcePath: Boolean,
        val youtubePageScrollSource: Boolean
    ) {
        val stablePageIndex: Int?
            get() = FeedRules.stableViewerPageIndex(
                fromIndex,
                toIndex,
                itemCount,
                fullScreenScrollableSource,
                viewerInSourcePath
            )
        val hasUsablePageIndexes: Boolean
            get() = stablePageIndex != null
        val viewerScrollObserved: Boolean
            get() = viewerInSourcePath
        val firstVisiblePageIndex: Int?
            get() = stablePageIndex
    }
    private val stabilizationRunnable = Runnable {
        pendingStabilizationPlatform?.let { inspectActiveHierarchy(it) }
    }
    private var pendingHierarchyPlatform: Platform? = null
    private val hierarchyRefreshRunnable = Runnable {
        pendingHierarchyPlatform?.let { inspectActiveHierarchy(it) }

    }
    /**
     * While the bubble is visible, ``packageNames`` filtering means the service receives no
     * ``TYPE_WINDOW_STATE_CHANGED`` for non-tracked packages (launcher, GPay, etc.), so it cannot
     * learn that the user left a tracked app. Poll the active window cheaply and hide the overlay
     * when it no longer belongs to a tracked feed package. This also prevents the bubble from
     * overlaying GPay's own UI, which would trip its "Payment blocked for safety" guard.
     */
    private val foregroundWatchdogRunnable = object : Runnable {
        override fun run() {
            if (!bubbleContextActive && !(::overlay.isInitialized && overlay.isShowing)) return
            val stillTracked = isTrackedFeedForegrounded()
            handler.postDelayed(this, FOREGROUND_POLL_MS)
            if (!stillTracked) {
                Log.d(DETECTOR_TAG, "foreground_watchdog | left tracked feed; hiding overlay")
                foregroundPkg = null
                youtubeViewerPathConfirmed = false
                currentViewerPageIndex = null
                counter.reset()
                sessionDetector.appExited()
                applyContextUpdate(null, contextGate.foregroundChanged(null))
                handler.removeCallbacks(contextCheckRunnable)
                pendingContextPlatform = null
                handler.removeCallbacks(stabilizationRunnable)
                handler.removeCallbacks(hierarchyRefreshRunnable)
                pendingStabilizationPlatform = null
                pendingHierarchyPlatform = null
                bubbleContextActive = false
                if (::overlay.isInitialized) overlay.hide()
                resetContextCallbacks()
            }
        }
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
            tiktokPageAdStatus.clear()
            currentViewerPageIndex = null
            snapchatScrollPageTracker.reset()
            youtubeScrollPageTracker.reset()
            youtubeViewerPathConfirmed = false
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
        handler.post { restoreTrackedForegroundFromActiveWindow() }
    }

    private fun restoreTrackedForegroundFromActiveWindow() {
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return
        val pkg = root.packageName?.toString()
        recycle(root)
        val platform = Platform.fromPackage(pkg.orEmpty()) ?: return
        if (!container.settings.state.value.isTracked(platform)) return
        if (pkg != foregroundPkg) enterForeground(pkg.orEmpty())
        else applyContextUpdate(platform, contextGate.foregroundChanged(platform))
        inspectActiveHierarchy(platform)
    }

    /** True only when a tracked feed package is currently the active window's package. */
    private fun isTrackedFeedForegrounded(): Boolean {
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return false
        val pkg = root.packageName?.toString() ?: run {
            recycle(root)
            return false
        }
        val windowBounds = Rect().also(root::getBoundsInScreen)
        recycle(root)
        val displayMetrics = resources.displayMetrics
        if (windowBounds.width() < displayMetrics.widthPixels * 0.85f || 
            windowBounds.height() < displayMetrics.heightPixels * 0.85f) {
            return false 
        }
        val platform = Platform.fromPackage(pkg) ?: return false
        return platform != Platform.TIKTOK && container.settings.state.value.isTracked(platform)
    }

    private fun onSettingsChanged(settings: SettingsState) {
        if (!settings.overlayEnabled) overlay.hide()
        else if (bubbleContextActive) overlay.show()

        val platform = Platform.fromPackage(foregroundPkg.orEmpty()) ?: return
        if (platform != Platform.INSTAGRAM && platform != Platform.YOUTUBE && platform != Platform.SNAPCHAT && platform != Platform.FACEBOOK) return
        updateAccessibilityTreeScope(
            includeNotImportantViews =
                platform in setOf(Platform.YOUTUBE, Platform.SNAPCHAT) &&
                    settings.isTracked(platform)
        )
        if (!settings.isTracked(platform)) {
            applyContextUpdate(platform, contextGate.foregroundChanged(null))
            resetContextCallbacks()
            sessionDetector.feedExited()
            currentViewerPageIndex = null
            snapchatScrollPageTracker.reset()
            youtubeScrollPageTracker.reset()
            youtubeViewerPathConfirmed = false
            counter.reset()
        } else if (contextGate.state() == ShortVideoContextGate.State.NOT_IN_TRACKED_APP) {
            applyContextUpdate(platform, contextGate.foregroundChanged(platform))
            inspectActiveHierarchy(platform)
        }
    }

    private fun updateAccessibilityTreeScope(includeNotImportantViews: Boolean) {
        val info = serviceInfo ?: return
        val flag = AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
        val currentFlags = info.flags
        val currentlyIncluded = currentFlags.and(flag) != 0
        if (currentlyIncluded == includeNotImportantViews) return
        info.flags = if (includeNotImportantViews) currentFlags.or(flag) else currentFlags.and(flag.inv())
        setServiceInfo(info)
        Log.d(DETECTOR_TAG, "accessibility_tree_scope | includeNotImportantViews=$includeNotImportantViews")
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
        }

        if (overlay.isShowing) {
            handler.removeCallbacks(foregroundWatchdogRunnable)
            handler.postDelayed(foregroundWatchdogRunnable, FOREGROUND_POLL_MS)
        }

        if (!update.showCounter) {
            if (bubbleContextActive || overlay.isShowing) overlay.hide()
            bubbleContextActive = false
            handler.removeCallbacks(foregroundWatchdogRunnable)
        }

        if (update.contextEnded && platform != null) {
            sessionDetector.feedExited()
            currentViewerPageIndex = null
            counter.reset()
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
        logSnapchatEventIfNeeded(pkg, e)
        logYouTubeEventIfNeeded(pkg, e)
        when (e.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindowChanged(pkg, e.className?.toString())
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> onWindowContentChanged(pkg, e)
            AccessibilityEvent.TYPE_VIEW_CLICKED,
            AccessibilityEvent.TYPE_VIEW_SELECTED -> onViewClicked(pkg)
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> onScrolled(pkg, e)
        }
    }

    private fun logSnapchatEventIfNeeded(pkg: String, event: AccessibilityEvent) {
        if (pkg != Platform.SNAPCHAT.packages.first()) return
        val now = SystemClock.elapsedRealtime()
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if (now - lastSnapchatScrollEventLogAt < PAGER_SCROLL_EVENT_LOG_INTERVAL_MS) return
            lastSnapchatScrollEventLogAt = now
        } else {
            if (now - lastSnapchatEventLogAt < PAGE_SCROLL_LOG_INTERVAL_MS) return
            lastSnapchatEventLogAt = now
        }
        val eventKind = when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "window_state"
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "window_content"
            AccessibilityEvent.TYPE_VIEW_CLICKED -> "view_clicked"
            AccessibilityEvent.TYPE_VIEW_SELECTED -> "view_selected"
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> "view_scrolled"
            else -> "other"
        }
        val platform = Platform.fromPackage(pkg)
        Log.d(
            DETECTOR_TAG,
            "Snapchat Spotlight | accessibility_event | type=$eventKind eventClass=${event.className?.toString()?.substringAfterLast('.') ?: "unknown"} " +
                "recognized=${platform == Platform.SNAPCHAT} tracked=${platform?.let(container.settings.state.value::isTracked) == true} " +
                "from=${event.fromIndex} to=${event.toIndex} itemCount=${event.itemCount} " +
                "scrollX=${event.scrollX} scrollY=${event.scrollY} deltaY=${event.scrollDeltaYCompat()} " +
                "maxScrollY=${event.maxScrollY}"
        )
    }

    /** Logs only event and view-structure metadata for YouTube; never reads accessible text or descriptions. */
    private fun logYouTubeEventIfNeeded(pkg: String, event: AccessibilityEvent) {
        if (
            pkg != Platform.YOUTUBE.packages.first() ||
            !container.settings.state.value.isTracked(Platform.YOUTUBE)
        ) return
        val now = SystemClock.elapsedRealtime()
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if (now - lastYouTubePageScrollEventLogAt < PAGER_SCROLL_EVENT_LOG_INTERVAL_MS) return
            lastYouTubePageScrollEventLogAt = now
        } else {
            if (now - lastYouTubeScrollEventLogAt < 250L) return
            lastYouTubeScrollEventLogAt = now
        }
        val eventKind = when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "window_state"
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "window_content"
            AccessibilityEvent.TYPE_VIEW_CLICKED -> "view_clicked"
            AccessibilityEvent.TYPE_VIEW_SELECTED -> "view_selected"
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> "view_scrolled"
            else -> "other"
        }
        var node: AccessibilityNodeInfo? = event.source
        val source = node
        val sourceId = source?.viewIdResourceName?.substringAfterLast('/')
        val sourceClass = source?.className?.toString()?.substringAfterLast('.')
        val path = mutableListOf<String>()
        var depth = 0
        try {
            while (node != null && depth < 8) {
                val id = node.viewIdResourceName?.substringAfterLast('/')
                val cls = node.className?.toString()?.substringAfterLast('.')
                if (id != null || cls != null) path += "${id ?: "unknown"}:${cls ?: "unknown"}:${node.isScrollable}"
                val parent = node.parent
                recycle(node)
                node = parent
                depth++
            }
        } finally {
            recycle(node)
        }
        Log.d(
            DETECTOR_TAG,
            "YouTube Shorts | accessibility_event | type=$eventKind eventClass=${event.className?.toString()?.substringAfterLast('.') ?: "unknown"} " +
                "from=${event.fromIndex} to=${event.toIndex} itemCount=${event.itemCount} " +
                "scrollX=${event.scrollX} scrollY=${event.scrollY} maxScrollX=${event.maxScrollX} maxScrollY=${event.maxScrollY} " +
                "deltaX=${event.scrollDeltaXCompat()} deltaY=${event.scrollDeltaYCompat()} " +
                "source=${sourceClass ?: "unknown"}/${sourceId ?: "unknown"} path=$path"
        )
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
        scheduleHierarchyRefresh(platform)
    }

    private fun onViewClicked(pkg: String) {
        val platform = Platform.fromPackage(pkg) ?: return
        if (!container.settings.state.value.isTracked(platform)) return
        if (pkg != foregroundPkg) enterForeground(pkg)
        scheduleHierarchyRefresh(platform)
    }

    private fun scheduleHierarchyRefresh(platform: Platform) {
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
        val platform = Platform.fromPackage(pkg)
        val resumesConfirmedSession =
            platform != null && platform != Platform.TIKTOK &&
                sessionDetector.hasConfirmedActiveSession(platform)
        val resumedPageIndex = platform
            ?.takeIf { resumesConfirmedSession }
            ?.let { sessionDetector.currentViewerPosition(it) }
        resetContextCallbacks()
        handler.removeCallbacks(hierarchyRefreshRunnable)
        pendingHierarchyPlatform = null
        foregroundPkg = pkg
        youtubeViewerPathConfirmed = false
        if (previousPackage != pkg) tiktokPageAdStatus.clear()
        loggedFeeds.clear()
        lastLoggedContextState = null
        flush()
        counter.onAppChanged(pkg)
        currentViewerPageIndex = resumedPageIndex
        snapchatScrollPageTracker.reset()
        youtubeScrollPageTracker.reset()
        if (resumesConfirmedSession) {
            when (platform) {
                Platform.SNAPCHAT -> resumedPageIndex?.let { snapchatScrollPageTracker.beginVisit(it) }
                Platform.YOUTUBE -> resumedPageIndex?.let { youtubeScrollPageTracker.beginVisit(it) }
                else -> Unit
            }
            Log.d(DETECTOR_TAG, "session_resume | platform=${platform.name} confirmed item retained across service reconnect")
        } else if (platform != null && platform != Platform.TIKTOK) {
            sessionDetector.resetForNewVisit(platform)
        } else {
            sessionDetector.appExited()
        }

        val settings = container.settings.state.value
        updateAccessibilityTreeScope(
            includeNotImportantViews =
                platform != null &&
                    platform in setOf(Platform.YOUTUBE, Platform.SNAPCHAT) &&
                    settings.isTracked(platform)
        )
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
            val pageIndex = e.toIndex.takeIf {
                matched && it >= 0 && (e.itemCount <= 0 || it < e.itemCount)
            }
            val pathHasAdMarker = FeedRules.isAdvertisement(ids, classes)
            val isAd = if (pathHasAdMarker) {
                pageIndex?.let { tiktokPageAdStatus[it] = true }
                true
            } else if (pageIndex != null) {
                tiktokPageAdStatus.getOrPut(pageIndex) { activeHierarchyHasAdMarker() }
            } else {
                false
            }
            val added = if (matched && pageIndex != null) {
                counter.onUniquePageVisit(pkg, pageIndex, isAd)
            } else 0
            if (added > 0) addCount(platform, added)
            if (isAd) logDetection(platform, "ad_skipped", "TikTok structural marker; pageIndexAvailable=${pageIndex != null}")
            else if (matched && pageIndex == null) {
                logDetection(platform, "candidate_missing", "TikTok scroll had no stable page index")
            }
            if (settings.detectionLab) {
                DetectionLab.log("TikTok scroll | feed=$matched | pageIndex=$pageIndex | ad=$isAd | +$added")
            }
            return
        }
        inspectActiveHierarchy(platform, e)
    }

    /** Reads view IDs/classes and YouTube page-node unique IDs only; never reads labels or descriptions. */
    private fun inspectActiveHierarchy(platform: Platform, event: AccessibilityEvent? = null) {
        if (platform != Platform.INSTAGRAM && platform != Platform.YOUTUBE && platform != Platform.SNAPCHAT && platform != Platform.FACEBOOK) return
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
        val snapchatStructuralViewerIds = mutableListOf<String?>()
        val classes = mutableListOf<String?>()
        var youtubeEventAncestorAdMetadata: Pair<List<String?>, List<String?>>? = null
        data class AccessibilityVisit(
            val node: AccessibilityNodeInfo,
            val depth: Int,
            val insideShortsViewer: Boolean,
            val insideYouTubePage: Boolean,
            val insideSnapchatPage: Boolean
        )
        val queue = ArrayDeque<AccessibilityVisit>()
        queue.add(AccessibilityVisit(root, 0, false, false, false))
        var visited = 0
        var traversalFailed = false
        var playerSurfaceInShortsViewer = false
        var reelRecyclerOccupiesScreen = false
        var fullScreenPager = false
        var fullScreenScrollableRecycler = false
        var fullScreenVideoSurface = false
        val youtubePageUniqueIds = linkedSetOf<String>()
        val snapchatPageUniqueIds = linkedSetOf<String>()
        val youtubeStructuralViewerIds = mutableListOf<String?>()
        val youtubeStructuralAdMarkerIds = mutableListOf<String?>()
        val youtubeMarkerDiagnostics = mutableListOf<String>()
        val snapchatMarkerDiagnostics = mutableListOf<String>()
        val activeWindowBounds = Rect().also(root::getBoundsInScreen)
        val displayMetrics = resources.displayMetrics
        val isPipOrFloating = activeWindowBounds.width() < displayMetrics.widthPixels * 0.85f ||
            activeWindowBounds.height() < displayMetrics.heightPixels * 0.85f
        if (isPipOrFloating) {
            Log.d(DETECTOR_TAG, "${platform.displayName} active window is in PiP / floating mode; hiding counter")
            handleUncertainContext(platform, "active window in PiP/floating mode")
            return
        }
        try {
            while (queue.isNotEmpty() && visited < 240) {
                val visit = queue.removeFirst()
                val node = visit.node
                val depth = visit.depth
                visited++
                val nodeId = node.viewIdResourceName
                val nodeClass = node.className?.toString()
                val visibleToUser = node.isVisibleToUser
                val nodeFillsActiveWindow = fillsActiveWindow(node, activeWindowBounds)
                val fillsWindow = visibleToUser && nodeFillsActiveWindow
                val isYouTubeViewerMarker = platform == Platform.YOUTUBE &&
                    FeedRules.isYouTubeStrongFullScreenViewerMarker(nodeId)
                val youtubeMarkerFillsWindow = isYouTubeViewerMarker && nodeFillsActiveWindow
                if (isYouTubeViewerMarker) {
                    val markerBounds = Rect().also(node::getBoundsInScreen)
                    youtubeMarkerDiagnostics +=
                        "${nodeId?.substringAfterLast('/')}:visible=$visibleToUser:" +
                            "bounds=${markerBounds.toShortString()}:fills=$youtubeMarkerFillsWindow"
                }
                val isYouTubeStructuralViewer = youtubeMarkerFillsWindow
                if (isYouTubeStructuralViewer) {
                    nodeId?.let(youtubeStructuralViewerIds::add)
                }
                val isYouTubePageRoot = platform == Platform.YOUTUBE &&
                    nodeFillsActiveWindow &&
                    FeedRules.isYouTubeItemIdentityNode(nodeId)
                val insideYouTubePage = visit.insideYouTubePage || isYouTubePageRoot
                val insideShortsViewer = visit.insideShortsViewer ||
                    (visibleToUser && isYouTubeViewerNode(nodeId)) ||
                    isYouTubeStructuralViewer
                if (FeedRules.isYouTubeDelegatedOverlayAdMarker(nodeId, insideShortsViewer)) {
                    nodeId?.let(youtubeStructuralAdMarkerIds::add)
                }
                val isSnapchatPageRoot = platform == Platform.SNAPCHAT &&
                    FeedRules.isSnapchatItemIdentityNode(nodeId) && fillsWindow
                val insideSnapchatPage = visit.insideSnapchatPage || isSnapchatPageRoot
                if (platform == Platform.YOUTUBE && insideYouTubePage) {
                    // Search all descendants of the visible page root; unique IDs stay in memory only.
                    readAccessibilityUniqueId(node)?.let(youtubePageUniqueIds::add)
                }
                if (platform == Platform.SNAPCHAT && insideSnapchatPage) {
                    // Search only beneath the observed full-screen Spotlight viewer; IDs stay in memory only.
                    readAccessibilityUniqueId(node)?.let(snapchatPageUniqueIds::add)
                }
                if (
                    platform == Platform.SNAPCHAT &&
                    FeedRules.isSnapchatStrongSpotlightMarker(nodeId)
                ) {
                    val markerBounds = Rect().also(node::getBoundsInScreen)
                    val markerFillsWindow = fillsActiveWindow(node, activeWindowBounds)
                    snapchatMarkerDiagnostics +=
                        "${nodeId?.substringAfterLast('/')}:visible=$visibleToUser:bounds=${markerBounds.toShortString()}:fills=$markerFillsWindow"
                    if (markerFillsWindow) {
                        // Snapchat exposes these full-screen Spotlight containers with visibleToUser=false.
                        // Admit only the two observed structural IDs when their bounds fill the active app window.
                        nodeId?.let(snapchatStructuralViewerIds::add)
                    }
                }
                if (visibleToUser) {
                    val boundsGatedYouTubeMarker =
                        platform == Platform.YOUTUBE &&
                            FeedRules.isYouTubeStrongFullScreenViewerMarker(nodeId)
                    if (!boundsGatedYouTubeMarker) nodeId?.let(ids::add)
                    nodeClass?.let(classes::add)
                    if (isPlayerSurfaceClass(nodeClass)) {
                        if (fillsWindow) fullScreenVideoSurface = true
                        if (insideShortsViewer) playerSurfaceInShortsViewer = true
                    }
                    if (fillsWindow) {
                        if (node.isScrollable && isPagerClass(nodeClass)) fullScreenPager = true
                        if (node.isScrollable && nodeClass?.contains("RecyclerView") == true) {
                            fullScreenScrollableRecycler = true
                        }
                    }
                    if (
                        platform == Platform.YOUTUBE &&
                        isLegacyYouTubeRecycler(nodeId) &&
                        fillsActiveWindow(node, activeWindowBounds)
                    ) {
                        reelRecyclerOccupiesScreen = true
                    }
                } else if (FeedRules.isKnownNonViewerHierarchyId(platform, nodeId)) {
                    nodeId?.let(structuralNonViewerIds::add)
                }
                if (depth < 16) {
                    for (i in 0 until node.childCount) {
                        val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                        queue.add(
                            AccessibilityVisit(
                                child,
                                depth + 1,
                                insideShortsViewer,
                                insideYouTubePage,
                                insideSnapchatPage
                            )
                        )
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

        if (
            platform == Platform.SNAPCHAT &&
            SystemClock.elapsedRealtime() - lastSnapchatMarkerProbeAt >= PAGE_SCROLL_LOG_INTERVAL_MS
        ) {
            lastSnapchatMarkerProbeAt = SystemClock.elapsedRealtime()
            logDetection(
                platform,
                "spotlight_marker_scan",
                "visited=$visited rootBounds=${activeWindowBounds.toShortString()} " +
                    "matched=${snapchatMarkerDiagnostics.size} fullScreen=${snapchatStructuralViewerIds.size} " +
                    "markers=$snapchatMarkerDiagnostics"
            )
        }
        val pageScrollEvidence = event?.let {
            inspectViewerPageScroll(it, platform, activeWindowBounds)
        }?.let { scroll ->
            val structuralViewer = platform in setOf(Platform.SNAPCHAT, Platform.FACEBOOK) &&
                (fullScreenPager || (fullScreenScrollableRecycler && fullScreenVideoSurface))
            if (structuralViewer && scroll.fullScreenScrollableSource) {
                scroll.copy(viewerInSourcePath = true)
            } else {
                scroll
            }
        }
        pageScrollEvidence?.stablePageIndex?.let {
            currentViewerPageIndex = it
            if (platform == Platform.SNAPCHAT) snapchatScrollPageTracker.setCurrentPage(it)
            if (platform == Platform.YOUTUBE) youtubeScrollPageTracker.setCurrentPage(it)
        }
        var youtubeEventViewerPath = false
        var youtubeEventPageAdMarker = false
        event?.let {
            val (eventIds, eventClasses) = chainOf(it, visibleOnly = true)
            ids += eventIds
            classes += eventClasses
            if (platform == Platform.YOUTUBE) {
                // The delegated ad overlay and viewer root can be non-visible event ancestors.
                val eventAncestorMetadata = chainOf(it, maxDepth = 12)
                youtubeEventAncestorAdMetadata = eventAncestorMetadata
                youtubeEventViewerPath =
                    FeedRules.hasYouTubeViewerEventPath(eventAncestorMetadata.first)
                if (
                    youtubeEventViewerPath &&
                    it.eventType in setOf(
                        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                        AccessibilityEvent.TYPE_VIEW_SCROLLED
                    )
                ) {
                    youtubeEventPageAdMarker = containsYouTubeDelegatedOverlayAdMarkerInEventPage(it)
                    if (youtubeEventPageAdMarker) {
                        youtubeStructuralAdMarkerIds +=
                            "com.google.android.youtube:id/reel_player_delegated_overlay"
                    }
                }
            }
        }
        val feedIds = ids + snapchatStructuralViewerIds + youtubeStructuralViewerIds
        val evidence = FeedRules.classifyShortFeedHierarchy(
            platform,
            feedIds,
            classes,
            emptyList(),
            playerSurfaceInShortsViewer,
            reelRecyclerOccupiesScreen,
            fullScreenPagingVideoViewer = platform in setOf(Platform.SNAPCHAT, Platform.FACEBOOK) &&
                (fullScreenPager || (fullScreenScrollableRecycler && fullScreenVideoSurface)),
            structuralNonViewerViewIds = structuralNonViewerIds
        )
        val youtubeNavigationClick = platform == Platform.YOUTUBE &&
            event?.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED &&
            !youtubeEventViewerPath &&
            FeedRules.isYouTubeNavigationEventPath(
                youtubeEventAncestorAdMetadata?.first.orEmpty()
            )
        if (platform == Platform.YOUTUBE) {
            when {
                evidence == FeedRules.ViewerEvidence.INACTIVE || youtubeNavigationClick ->
                    youtubeViewerPathConfirmed = false
                evidence == FeedRules.ViewerEvidence.ACTIVE || youtubeEventViewerPath ->
                    youtubeViewerPathConfirmed = true
            }
        }
        val effectiveEvidence = if (
            platform == Platform.YOUTUBE &&
            evidence == FeedRules.ViewerEvidence.UNCERTAIN &&
            youtubeViewerPathConfirmed
        ) {
            FeedRules.ViewerEvidence.ACTIVE
        } else {
            evidence
        }
        val feed = effectiveEvidence == FeedRules.ViewerEvidence.ACTIVE ||
            (effectiveEvidence == FeedRules.ViewerEvidence.UNCERTAIN &&
                pageScrollEvidence?.viewerScrollObserved == true)
        if (effectiveEvidence == FeedRules.ViewerEvidence.UNCERTAIN) {
            val probeNow = SystemClock.elapsedRealtime()
            if (
                platform in setOf(Platform.SNAPCHAT, Platform.FACEBOOK, Platform.YOUTUBE) &&
                probeNow - lastHierarchyProbeAt >= PAGE_SCROLL_LOG_INTERVAL_MS
            ) {
                lastHierarchyProbeAt = probeNow
                val idNames = feedIds.mapNotNull { it?.substringAfterLast('/') }.distinct().take(40)
                val classNames = classes.mapNotNull { it?.substringAfterLast('.') }.distinct().take(20)
                val identityDetail = if (platform == Platform.YOUTUBE) {
                    " uniqueIdNodeCount=${youtubePageUniqueIds.size} youtubeMarkers=$youtubeMarkerDiagnostics"
                } else {
                    ""
                }
                logDetection(
                    platform,
                    "hierarchy_probe",
                    "ids=$idNames classes=$classNames$identityDetail"
                )
            }
            val viewerMarker = when (platform) {
                Platform.INSTAGRAM -> ids.any {
                    it?.substringAfterLast('/') in setOf(
                        "clips_viewer_view_pager",
                        "clips_viewer_fragment",
                        "root_clips_layout"
                    )
                }
                Platform.YOUTUBE -> feedIds.any(::isYouTubeViewerNode)
                Platform.SNAPCHAT -> feedIds.any {
                    val name = it?.substringAfterLast('/')?.lowercase()
                    name in setOf(
                        "spotlight_feed_view_pager",
                        "spotlight_feed_rv",
                        "spotlight_feed_vp",
                        "opera_viewer",
                        "spotlight_container"
                    )
                }
                Platform.FACEBOOK -> ids.any {
                    val name = it?.substringAfterLast('/')?.lowercase()
                    name in setOf(
                        "reels_view_pager",
                        "reels_rv",
                        "reels_vtl",
                        "reels_container"
                    )
                }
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
            if (platform != Platform.INSTAGRAM && platform != Platform.YOUTUBE) {
                Log.d(DETECTOR_TAG, "${platform.displayName} hierarchy uncertain; proceeding for stabilization")
            } else {
                handleUncertainContext(
                    platform,
                    "ambiguous hierarchy (viewerMarker=$viewerMarker, nonViewerMarker=$nonViewerMarker, visibleIds=${ids.size})"
                )
                return
            }
        }
        uncertainRecheckAttempts = 0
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
                    "viewerSource=${scroll.viewerInSourcePath} youtubePageScrollSource=${scroll.youtubePageScrollSource} " +
                    "viewerTransition=${scroll.viewerScrollObserved} eventType=${event.eventType} " +
                    "scrollX=${event.scrollX} scrollY=${event.scrollY} maxScrollX=${event.maxScrollX} maxScrollY=${event.maxScrollY} " +
                    "deltaY=${event.scrollDeltaYCompat()}"
            )
        }
        val strongSnapchatEvidence =
            platform == Platform.SNAPCHAT && FeedRules.hasStrongSnapchatSpotlightEvidence(feedIds)
        val strongYouTubeEventEvidence = platform == Platform.YOUTUBE && youtubeEventViewerPath
        val contextUpdate = contextGate.observe(
            feed,
            now,
            immediate = strongSnapchatEvidence || strongYouTubeEventEvidence
        )
        if (platform == Platform.SNAPCHAT) {
            logDetection(
                platform,
                "spotlight_hierarchy",
                "evidence=${evidence.name} strong=$strongSnapchatEvidence feed=$feed " +
                    "gate=${contextUpdate.state.name} overlayEnabled=${container.settings.state.value.overlayEnabled}"
            )
        }
        applyContextUpdate(platform, contextUpdate)

        if (feed && !contextUpdate.showCounter) {
            if (
                platform == Platform.YOUTUBE &&
                event?.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
                pageScrollEvidence?.youtubePageScrollSource == true
            ) {
                logDetection(
                    platform,
                    "page_scroll_deferred",
                    "reason=context_gate state=${contextUpdate.state.name} scrollY=${event.scrollY} " +
                        "deltaY=${event.scrollDeltaYCompat()} rootHeight=${activeWindowBounds.height()}"
                )
            }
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
            currentViewerPageIndex = null
            counter.reset()
            handler.removeCallbacks(stabilizationRunnable)
            pendingStabilizationPlatform = null
            if (wasLogged) logDetection(platform, "feed_exit", "viewer-specific hierarchy no longer present")
            return
        }

        if (platform == Platform.SNAPCHAT) {
            if (snapchatScrollPageTracker.currentPageIndex() == null) {
                currentViewerPageIndex = currentViewerPageIndex?.let(snapchatScrollPageTracker::beginVisit)
                    ?: snapchatScrollPageTracker.beginVisit()
            } else if (currentViewerPageIndex == null) {
                currentViewerPageIndex = snapchatScrollPageTracker.currentPageIndex()
            }
            if (
                pageScrollEvidence?.stablePageIndex == null &&
                event?.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
                pageScrollEvidence?.viewerInSourcePath == true
            ) {
                snapchatScrollPageTracker.observe(event.scrollY, activeWindowBounds.height())?.let { page ->
                    currentViewerPageIndex = page
                    logDetection(platform, "page_position_transition", "source=full_screen_scroll_offset")
                }
            }
        }
        if (platform == Platform.YOUTUBE) {
            if (youtubeScrollPageTracker.currentPageIndex() == null) {
                currentViewerPageIndex = currentViewerPageIndex?.let(youtubeScrollPageTracker::beginVisit)
                    ?: youtubeScrollPageTracker.beginVisit()
            } else if (currentViewerPageIndex == null) {
                currentViewerPageIndex = youtubeScrollPageTracker.currentPageIndex()
            }
            if (
                pageScrollEvidence?.stablePageIndex == null &&
                event?.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
                pageScrollEvidence?.youtubePageScrollSource == true
            ) {
                val scrollDeltaY = event.scrollDeltaYCompat()
                val viewportHeight = activeWindowBounds.height()
                val pageBefore = youtubeScrollPageTracker.currentPageIndex()
                val newPage = youtubeScrollPageTracker.observe(
                    scrollY = event.scrollY,
                    viewportHeight = viewportHeight,
                    scrollDeltaY = scrollDeltaY
                )
                logDetection(
                    platform,
                    "page_scroll_tracker",
                    "scrollY=${event.scrollY} deltaY=$scrollDeltaY viewportHeight=$viewportHeight " +
                        "pageBefore=$pageBefore pageAfter=${newPage ?: pageBefore} transitioned=${newPage != null}"
                )
                newPage?.let { page ->
                    currentViewerPageIndex = page
                    val transitionSource = if (
                        event.scrollY in -YOUTUBE_SCROLL_RESTING_TOLERANCE_PX..YOUTUBE_SCROLL_RESTING_TOLERANCE_PX
                    ) "viewer_rest_event" else "full_screen_scroll_offset"
                    logDetection(
                        platform,
                        "page_position_transition",
                        "source=$transitionSource page=$page deltaY=$scrollDeltaY"
                    )
                }
            }
        }
        if (loggedFeeds.add(platform)) {
            logDetection(platform, "feed_detected", "viewer hierarchy confirmed; trigger=${if (event == null) "window/content" else "TYPE_VIEW_SCROLLED"}")
        }
        val isViewerScrollEvent = event?.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            pageScrollEvidence?.viewerScrollObserved == true
        // Keep the last stable page index through delayed hierarchy and stabilization checks.
        val stablePageIndex = pageScrollEvidence?.stablePageIndex ?: currentViewerPageIndex
        val pageNodeUniqueIds = when (platform) {
            Platform.YOUTUBE -> youtubePageUniqueIds
            Platform.SNAPCHAT -> snapchatPageUniqueIds
            else -> emptySet()
        }
        val pageNodeIdentity = pageNodeUniqueIds
            .takeIf { platform == Platform.YOUTUBE || platform == Platform.SNAPCHAT }
            ?.let(FeedRules::uniqueNodeIdentity)
        val key = FeedRules.stableCandidateKey(
            uniqueItemId = pageNodeIdentity,
            pageIndex = stablePageIndex
        ) ?: if (platform in setOf(Platform.YOUTUBE, Platform.SNAPCHAT) && stablePageIndex != null) {
            FeedRules.relativeViewerPageKey(stablePageIndex)
        } else {
            null
        }
        val identitySource = when {
            pageNodeIdentity != null -> "page_node_unique_ids"
            pageScrollEvidence?.stablePageIndex != null -> "viewer_page_index"
            platform in setOf(Platform.YOUTUBE, Platform.SNAPCHAT) && stablePageIndex != null ->
                "relative_viewer_position"
            stablePageIndex != null && stablePageIndex >= 0 -> "viewer_page_index"
            else -> "none"
        }
        val eventAdMetadata = youtubeEventAncestorAdMetadata
        val eventPathHasAdMarker = eventAdMetadata?.let { (eventIds, eventClasses) ->
            FeedRules.isAdvertisement(platform, eventIds, eventClasses)
        } == true
        val adMetadataIds = ids + youtubeStructuralAdMarkerIds
        val visibleHierarchyHasAdMarker = FeedRules.isAdvertisement(platform, adMetadataIds, classes)
        val isAd = FeedRules.isAdvertisementFromEventPath(
            platform,
            adMetadataIds,
            classes,
            eventAdMetadata?.first.orEmpty(),
            eventAdMetadata?.second.orEmpty()
        )
        val candidateStabilizationMs =
            if (isAd && platform == Platform.YOUTUBE) YOUTUBE_AD_MARKER_STABILIZATION_MS else null
        if (isAd) {
            val markerSource = when {
                eventPathHasAdMarker -> "event_ancestor"
                youtubeEventPageAdMarker -> "event_page_subtree"
                youtubeStructuralAdMarkerIds.isNotEmpty() -> "viewer_structure"
                visibleHierarchyHasAdMarker -> "visible_hierarchy"
                else -> "metadata_path"
            }
            logDetection(
                platform,
                "ad_marker_detected",
                "metadata-only marker source=$markerSource; itemIdentityAvailable=${key != null}"
            )
        }
        val result = sessionDetector.observe(
            platform,
            ShortVideoSessionDetector.Observation(
                feedDetected = true,
                candidateKey = key,
                nowMs = now,
                stablePageIndex = stablePageIndex,
                firstVisiblePageIndex = pageScrollEvidence?.firstVisiblePageIndex ?: stablePageIndex,
                viewerScrollObserved = isViewerScrollEvent,
                isAd = isAd,
                minimumStabilizationMs = candidateStabilizationMs
            )
        )
        when {
            result.reason == "ad_skipped" ->
                logDetection(platform, "ad_skipped", "structural ad marker; itemIdentityAvailable=${key != null}")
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
                        "trigger=${if (event == null) "stabilization" else "TYPE_VIEW_SCROLLED"} " +
                            "identitySource=$identitySource minimumStabilizationMs=" +
                            "${candidateStabilizationMs ?: STABILIZATION_MS}"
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
                    val detail = if (platform == Platform.YOUTUBE) {
                        "${result.reason} identitySource=$identitySource pageIndex=${stablePageIndex ?: -1} " +
                            "uniqueIdNodeCount=${pageNodeUniqueIds.size} " +
                            "trackerPage=${youtubeScrollPageTracker.currentPageIndex()}"
                    } else {
                        result.reason
                    }
                    logDetection(platform, "duplicate_ignored", detail)
                }
            }
            result.reason == "no_active_item_evidence" -> logDetection(
                platform,
                "candidate_missing",
                "${result.reason} pageIndexAvailable=${stablePageIndex?.let { it >= 0 } == true} " +
                    "relativePagePositionAvailable=${platform in setOf(Platform.YOUTUBE, Platform.SNAPCHAT) && stablePageIndex != null} " +
                    "uniqueIdAvailable=${pageNodeUniqueIds.isNotEmpty()} uniqueIdNodeCount=${pageNodeUniqueIds.size}"
            )
            result.reason == "content_change_without_page_transition" -> {
                if (pageScrollEvidence?.stablePageIndex == null) {
                    logDetection(platform, "candidate_rejected", "content changed without a stable viewer-page transition")
                }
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
        val sourceId = source?.viewIdResourceName
        var node: AccessibilityNodeInfo? = source
        var depth = 0
        var scrollableSource = false
        var fullScreenScrollableSource = false
        var viewerInSourcePath = false
        try {
            while (node != null && depth < 8) {
                val name = node.viewIdResourceName?.substringAfterLast('/')?.lowercase()
                if (isPageViewerId(platform, name)) viewerInSourcePath = true
                if (node.isScrollable) {
                    scrollableSource = true
                    if (fillsActiveWindow(node, windowBounds)) fullScreenScrollableSource = true
                }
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
            viewerInSourcePath = viewerInSourcePath,
            youtubePageScrollSource = platform == Platform.YOUTUBE &&
                viewerInSourcePath &&
                FeedRules.isYouTubePageScrollSource(sourceId)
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
                "reel_recycler",
                "next_gen_watch_container_layout",
                "watch_while_layout_coordinator_layout",
                "pane_fragment_container",
                "pane_fragment_contents",
                "browse_fragment_layout_coordinator_layout",
                "view_pager"
            )
            Platform.TIKTOK -> false
            Platform.SNAPCHAT -> name in setOf(
                "spotlight_feed_view_pager",
                "spotlight_feed_rv",
                "spotlight_feed_vp",
                "opera_viewer",
                "spotlight_container"
            )
            Platform.FACEBOOK -> name in setOf(
                "reels_view_pager",
                "reels_rv",
                "reels_vtl",
                "reels_container"
            )
        }
    }

    private fun isYouTubeViewerNode(viewId: String?): Boolean {
        val name = viewId?.substringAfter(":id/")?.lowercase() ?: return false
        return name in setOf(
            "shorts_player_container",
            "shorts_player_view",
            "shorts_player_page_container",
            "reel_watch_fragment_root",
            "reel_player_page_container",
            "reel_recycler",
            "reel_player_underlay",
            "next_gen_watch_container_layout",
            "watch_while_layout_coordinator_layout",
            "pane_fragment_container",
            "pane_fragment_contents",
            "browse_fragment_layout_coordinator_layout",
            "view_pager"
        )
    }

    private fun isPlayerSurfaceClass(className: String?): Boolean =
        className?.let {
            it.contains("PlayerView") ||
                it.contains("TextureView") ||
                it.contains("SurfaceView") ||
                it.contains("VideoView")
        } == true

    private fun isPagerClass(className: String?): Boolean =
        className?.contains("Pager", ignoreCase = true) == true

    private fun isLegacyYouTubeRecycler(viewId: String?): Boolean =
        viewId?.endsWith(":id/reel_recycler") == true ||
            viewId?.endsWith("/reel_recycler") == true

    private fun AccessibilityEvent.scrollDeltaXCompat(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) scrollDeltaX else 0

    private fun AccessibilityEvent.scrollDeltaYCompat(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) scrollDeltaY else 0

    /** Reads a stable page node key only in memory; it is never logged or persisted. */
    private fun readAccessibilityUniqueId(node: AccessibilityNodeInfo): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return runCatching { node.uniqueId }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it.length <= 256 }
    }

    /**
     * Scans the bounded page subtree from a viewer content event for YouTube's observed sponsored
     * overlay marker. The caller has already verified the event's exact Shorts ancestor path.
     */
    private fun containsYouTubeDelegatedOverlayAdMarkerInEventPage(
        event: AccessibilityEvent
    ): Boolean {
        var ancestor: AccessibilityNodeInfo? = event.source ?: return false
        var pageRoot: AccessibilityNodeInfo? = null
        var ancestorDepth = 0
        while (ancestor != null && ancestorDepth < 8) {
            if (FeedRules.isYouTubeAdMarkerScanRoot(ancestor.viewIdResourceName)) {
                pageRoot = ancestor
                ancestor = null
                break
            }
            val parent = runCatching { ancestor.parent }.getOrNull()
            recycle(ancestor)
            ancestor = parent
            ancestorDepth++
        }
        recycle(ancestor)
        val root = pageRoot ?: return false

        data class Visit(val node: AccessibilityNodeInfo, val depth: Int)
        val queue = ArrayDeque<Visit>()
        queue.add(Visit(root, 0))
        var visited = 0
        var found = false
        try {
            while (queue.isNotEmpty() && visited < YOUTUBE_PAGE_AD_SCAN_NODE_LIMIT) {
                val visit = queue.removeFirst()
                visited++
                try {
                    if (FeedRules.isYouTubeDelegatedOverlayAdMarker(
                            visit.node.viewIdResourceName,
                            insideShortsViewer = true
                        )
                    ) {
                        found = true
                    }
                    if (!found && visit.depth < YOUTUBE_PAGE_AD_SCAN_MAX_DEPTH) {
                        for (index in 0 until visit.node.childCount) {
                            val child = runCatching { visit.node.getChild(index) }.getOrNull() ?: continue
                            queue.add(Visit(child, visit.depth + 1))
                        }
                    }
                } finally {
                    recycle(visit.node)
                }
            }
        } catch (_: Exception) {
            found = false
        } finally {
            queue.forEach { recycle(it.node) }
        }
        return found
    }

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

    private fun logDetection(platform: Platform, event: String, detail: String) {
        Log.d(DETECTOR_TAG, "${platform.displayName} | $event | $detail")
        if (container.settings.state.value.detectionLab) DetectionLab.log("${platform.displayName} | $event | $detail")
    }

    /** Scans bounded visible IDs/classes only; accessibility text and descriptions are never read. */
    private fun activeHierarchyHasAdMarker(): Boolean {
        val root = runCatching { rootInActiveWindow }.getOrNull() ?: return false
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.add(root to 0)
        var visited = 0
        var found = false
        try {
            while (queue.isNotEmpty() && visited < 240 && !found) {
                val (node, depth) = queue.removeFirst()
                visited++
                if (
                    node.isVisibleToUser &&
                    FeedRules.isAdvertisement(
                        listOf(node.viewIdResourceName),
                        listOf(node.className?.toString())
                    )
                ) {
                    found = true
                }
                if (!found && depth < 16) {
                    for (i in 0 until node.childCount) {
                        runCatching { node.getChild(i) }.getOrNull()?.let { queue.add(it to depth + 1) }
                    }
                }
                recycle(node)
            }
        } catch (e: Exception) {
            Log.w(DETECTOR_TAG, "TikTok ad metadata scan failed", e)
        } finally {
            queue.forEach { recycle(it.first) }
        }
        return found
    }

    /** Reads only view IDs and classes from a bounded event-source ancestor path. */
    private fun chainOf(
        e: AccessibilityEvent,
        visibleOnly: Boolean = false,
        maxDepth: Int = 6
    ): Pair<List<String?>, List<String?>> {
        val ids = ArrayList<String?>()
        val classes = ArrayList<String?>()
        classes += e.className?.toString()
        var node: AccessibilityNodeInfo? = e.source
        var depth = 0
        while (node != null && depth < maxDepth) {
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
        // Video usage accent (same value as the Home "Short Videos Today" counter accent).
        val videoUsage = UsageThemeProvider.videoUsageLevel(total, s.countGoal, s.countGoalEnabled)
        return OverlayController.State(
            total = total,
            perPlatform = counts.toMap(),
            trackedPlatforms = s.trackedPlatforms(),
            sessionMs = elapsed,
            goalLabel = if (s.countGoalEnabled) "$total / ${s.countGoal}" else null,
            accent = videoUsage.accent.toArgb(),
            statusMessage = if (videoUsage.isNeutral) "" else videoUsage.statusMessage
        )
    }

    private fun openScrollivo() {
        try {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (_: Exception) { /* background-start restrictions vary by device; needs real-device validation */ }
    }

    override fun onInterrupt() {
        contextGate.foregroundChanged(null)
        foregroundPkg = null
        youtubeViewerPathConfirmed = false
        currentViewerPageIndex = null
        counter.reset()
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
        foregroundPkg = null
        youtubeViewerPathConfirmed = false
        currentViewerPageIndex = null
        counter.reset()
        contextGate.foregroundChanged(null)
        bubbleContextActive = false
        if (::overlay.isInitialized) overlay.hide()
        runCatching { unregisterReceiver(screenOff) }
        scope.cancel()
        return super.onUnbind(intent)
    }

    private companion object {
        const val DETECTOR_TAG = "SCROLLIVO_VIDEO_DETECTOR"
        const val STABILIZATION_MS = 1000L
        const val HIERARCHY_REFRESH_MS = 180L
        const val CONTEXT_ENTRY_CONFIRM_MS = 220L
        const val CONTEXT_EXIT_GRACE_MS = 450L
        const val CONTEXT_UNCERTAIN_RECHECK_MS = 250L
        const val CONTEXT_UNCERTAIN_FOLLOW_UP_MS = 500L
        const val MAX_UNCERTAIN_FOLLOW_UPS = 1
        const val DUPLICATE_LOG_INTERVAL_MS = 3_000L
        const val PAGE_SCROLL_LOG_INTERVAL_MS = 1_000L
        const val YOUTUBE_CONTENT_EVENT_LOG_INTERVAL_MS = 750L
        const val YOUTUBE_SCROLL_TRANSITION_FRACTION = 0.15f
        const val YOUTUBE_SCROLL_RESTING_TOLERANCE_PX = 32
        const val YOUTUBE_SCROLL_RECOIL_FRACTION = 0.3f
        const val YOUTUBE_AD_MARKER_STABILIZATION_MS = 7_000L
        const val YOUTUBE_PAGE_AD_SCAN_NODE_LIMIT = 160
        const val YOUTUBE_PAGE_AD_SCAN_MAX_DEPTH = 10
        const val PAGER_SCROLL_EVENT_LOG_INTERVAL_MS = 100L

        // Snapchat Spotlight scroll tracking parameters (relaxed like YouTube)
        const val SNAPCHAT_SCROLL_TRANSITION_FRACTION = 0.2f
        const val SNAPCHAT_SCROLL_RESTING_TOLERANCE_PX = 24
        const val SNAPCHAT_SCROLL_RECOIL_FRACTION = 0.3f
        /** Polls the active window while the bubble is visible so the overlay hides itself when the
         * user leaves a tracked app, even though {@code packageNames} filtering delivers no
         * accessibility event for non-tracked packages (launcher, GPay, etc.). */
        const val FOREGROUND_POLL_MS = 100L
    }
}