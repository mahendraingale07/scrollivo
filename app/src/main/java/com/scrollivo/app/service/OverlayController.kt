package com.scrollivo.app.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.scrollivo.app.R
import com.scrollivo.app.domain.Platform
import kotlin.math.abs

/**
 * Floating counter + quick-details panel, drawn as TYPE_ACCESSIBILITY_OVERLAY windows owned by the
 * accessibility service (so no separate "display over other apps" permission is needed).
 * Plain Views, not Compose: smaller memory footprint and no lifecycle plumbing inside a service.
 * Styles from the design board: this implements "Compact Circle (default)" only.
 */
class OverlayController(
    private val context: Context,
    private val stateProvider: () -> State,
    private val onOpenApp: () -> Unit
) {
    data class State(
        val total: Int,
        val perPlatform: Map<Platform, Int>,
        val trackedPlatforms: List<Platform>,
        val sessionMs: Long,
        val goalLabel: String?,
        /** Accent colour from the usage theme (video usage level). Applied to bubble stroke, panel stroke, buttons and titles. */
        val accent: Int = 0xFF8FBF45.toInt(),
        /** Video-usage status line (e.g. "Within your target"); empty when neutral/no-data so the panel hides it. */
        val statusMessage: String = ""
    )

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val density = context.resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private fun dp(v: Int) = (v * density).toInt()

    private var bubble: TextView? = null
    private var bubbleLp: WindowManager.LayoutParams? = null
    private var panel: LinearLayout? = null
    private var dismissedForVisit = false

    val isShowing: Boolean get() = bubble != null

    fun resetDismissal() { dismissedForVisit = false }

    fun show() {
        if (dismissedForVisit || bubble != null) return
        val size = dp(52)
        val dm = context.resources.displayMetrics
        val s = stateProvider()
        val accent = s.accent
        val tv = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            textSize = 15f
            contentDescription = "Scrollivo short-video counter"
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.BLACK)
                setStroke(dp(2), accent)
            }
        }
        val lp = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dm.widthPixels - size - dp(8)
            y = dp(100)  // Moved down by 100dp from top to avoid overlap with navigation bars
        }
        attachDrag(tv, lp)
        try {
            wm.addView(tv, lp)
            bubble = tv
            bubbleLp = lp
            update()
            Log.d(DETECTOR_TAG, "Counter bubble attached")
        } catch (e: Exception) {
            bubble = null
            bubbleLp = null
            Log.e(DETECTOR_TAG, "Counter bubble could not be attached", e)
        }
    }

    fun hide() {
        closePanel()
        bubble?.let { runCatching { wm.removeView(it) } }
        bubble = null
        bubbleLp = null
    }

    /** Refreshes the bubble text, accent colour, and the panel if it is open. */
    fun update() {
        val s = stateProvider()
        bubble?.text = if (s.total > 999) "999+" else s.total.toString()
        bubble?.let { applyAccent(it, s.accent) }
        if (panel != null) { closePanel(); openPanel() }
    }

    /** Re-applies the bubble's stroke colour without touching size/position/visibility. */
    private fun applyAccent(tv: TextView, accent: Int) {
        (tv.background as? GradientDrawable)?.setStroke(dp(2), accent)
    }

    private fun attachDrag(v: View, lp: WindowManager.LayoutParams) {
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0; var moved = false
        v.setOnTouchListener { _, ev ->
            when (ev.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX; downY = ev.rawY; startX = lp.x; startY = lp.y; moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX; val dy = ev.rawY - downY
                    if (!moved && (abs(dx) > slop || abs(dy) > slop)) moved = true
                    if (moved) {
                        val dm = context.resources.displayMetrics
                        lp.x = (startX + dx).toInt().coerceIn(0, dm.widthPixels - lp.width)
                        lp.y = (startY + dy).toInt().coerceIn(0, dm.heightPixels - lp.height)
                        runCatching { wm.updateViewLayout(v, lp) }
                        if (panel != null) closePanel()
                    }
                }
                MotionEvent.ACTION_UP -> if (!moved) { if (panel == null) openPanel() else closePanel() }
            }
            true
        }
    }

    private fun openPanel() {
        val lp0 = bubbleLp ?: return
        val s = stateProvider()
        val dm = context.resources.displayMetrics
        val width = dp(280)
        val p = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(SURFACE)
                setStroke(dp(1), accentWithAlpha(s.accent, 0x66))
            }
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val logo = ImageView(context).apply {
                setImageResource(R.drawable.scrollivo_mark_app)
                contentDescription = "Scrollivo"
            }
            addView(logo, LinearLayout.LayoutParams(dp(30), dp(30)).also { it.marginEnd = dp(10) })
            val titles = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
            titles.addView(label("Scrollivo", Color.WHITE, 16f, bold = true))
            titles.addView(label("Track. Understand. Take Control.", 0xFF9A9A9A.toInt(), 11f))
            addView(titles)
        }
        p.addView(header)
        p.addView(label("Today's scrolling (estimated)", Color.WHITE, 17f, bold = true).also { it.setPadding(0, dp(8), 0, dp(8)) })
        // Only non-zero per-app counts, sorted most-watched first.
        val visible = s.perPlatform.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
        visible.forEach { (pl, cnt) ->
            p.addView(platformRow(pl, cnt, s.accent))
        }
        val divider = View(context).apply { setBackgroundColor(0xFF292929.toInt()) }
        p.addView(
            divider,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1)).also {
                it.topMargin = dp(6); it.bottomMargin = dp(6)
            }
        )
        p.addView(row("Total", s.total.toString(), s.accent, bold = true))
        if (s.statusMessage.isNotBlank()) {
            p.addView(label(s.statusMessage, s.accent, 13f, bold = true).also { it.setPadding(0, dp(2), 0, 0) })
        }

        val buttons = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14), 0, 0)
        }
        buttons.addView(button("Open Scrollivo", filled = true, accent = s.accent) { closePanel(); onOpenApp() }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.4f))
        buttons.addView(View(context), LinearLayout.LayoutParams(dp(8), 1))
        buttons.addView(button("Minimize", filled = false, accent = s.accent) { closePanel() }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        p.addView(buttons)
        p.addView(label("Hide for this visit", 0xFF9A9A9A.toInt(), 12f).also {
            it.gravity = Gravity.CENTER
            it.setPadding(0, dp(12), 0, 0)
            it.setOnClickListener { dismissedForVisit = true; hide() }
        })

        val x = (lp0.x + lp0.width - width).coerceIn(dp(8), dm.widthPixels - width - dp(8))
        val estHeight = dp(360)
        val below = lp0.y + lp0.height + dp(8)
        val y = if (below + estHeight > dm.heightPixels) (lp0.y - estHeight).coerceAtLeast(dp(24)) else below
        val lp = WindowManager.LayoutParams(
            width, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; this.x = x; this.y = y }
        try { wm.addView(p, lp); panel = p } catch (e: Exception) { panel = null }
    }

    private fun closePanel() {
        panel?.let { runCatching { wm.removeView(it) } }
        panel = null
    }

    private fun label(text: String, color: Int, sp: Float, bold: Boolean = false) = TextView(context).apply {
        this.text = text; setTextColor(color); textSize = sp
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun row(left: String, right: String, rightColor: Int, bold: Boolean = false) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        setPadding(0, dp(5), 0, dp(5))
        addView(label(left, Color.WHITE, 14f, bold), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(label(right, rightColor, 15f, bold = true))
    }

    private fun platformRow(platform: Platform, count: Int, accent: Int) = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(0, dp(4), 0, dp(4))
        val icon = ImageView(context).apply {
            setImageDrawable(ContextCompat.getDrawable(context, platformDrawableRes(platform)))
            contentDescription = platform.displayName
        }
        addView(icon, LinearLayout.LayoutParams(dp(22), dp(22)).also { it.marginEnd = dp(10) })
        addView(label(platform.displayName, Color.WHITE, 14f), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(label(count.toString(), accent, 15f, bold = true))
    }

    private fun platformDrawableRes(platform: Platform): Int = when (platform) {
        Platform.INSTAGRAM -> R.drawable.ic_instagram
        Platform.YOUTUBE -> R.drawable.ic_youtube
        Platform.TIKTOK -> R.drawable.ic_tiktok
        Platform.SNAPCHAT -> R.drawable.ic_snapchat
        Platform.FACEBOOK -> R.drawable.ic_facebook
    }

    private fun button(text: String, filled: Boolean, accent: Int, onClick: () -> Unit) = TextView(context).apply {
        this.text = text
        gravity = Gravity.CENTER
        textSize = 13f
        setTypeface(typeface, Typeface.BOLD)
        setPadding(dp(8), dp(12), dp(8), dp(12))
        setTextColor(if (filled) Color.BLACK else accent)
        background = GradientDrawable().apply {
            cornerRadius = dp(24).toFloat()
            if (filled) setColor(accent) else { setColor(Color.TRANSPARENT); setStroke(dp(1), accent) }
        }
        setOnClickListener { onClick() }
    }

    private companion object {
        const val DETECTOR_TAG = "SCROLLIVO_VIDEO_DETECTOR"
        val SURFACE = 0xFF111111.toInt()

        /** Paints the given RGB colour with the desired alpha (AARRGGBB). */
        private fun accentWithAlpha(accent: Int, alpha: Int) = (alpha shl 24) or (accent and 0x00FFFFFF)
    }
}