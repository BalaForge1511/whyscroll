package com.whyscroll.app

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScrollAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var overlayView: TextView? = null

    private var lastEventAt = 0L
    private var lastCountedAt = 0L
    private var lastDiagAt = 0L
    private val lastPage = mutableMapOf<String, Int>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        Alerts.ensureChannel(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (pkg in SUPPORTED_APPS) {
                    showOverlay()
                } else if (pkg != packageName && pkg != "com.android.systemui") {
                    hideOverlay()
                    lastPage.clear()
                }
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (pkg !in SUPPORTED_APPS) return
                showOverlay()
                handleScroll(event, pkg)
            }
        }
    }

    // ---------- Scroll counting ----------

    /**
     * Smart mode: a reel or short fills the whole screen, so the scrolled list reports
     * exactly one item on screen. When that item number changes, you moved to a new reel.
     * A normal feed shows several items at once, so it is ignored.
     * If the app does not report item numbers, or smart mode is off, every new swipe counts
     * (a pause of 700 ms between scroll events means a new swipe).
     */
    private fun handleScroll(event: AccessibilityEvent, pkg: String) {
        val now = SystemClock.elapsedRealtime()
        val from = event.fromIndex
        val to = event.toIndex
        val items = event.itemCount
        val gapSinceLastEvent = now - lastEventAt
        lastEventAt = now

        val counted: Boolean
        val why: String
        if (Prefs.getSmart(this) && from >= 0 && to >= 0) {
            if (to > from) {
                counted = false
                why = "ignored: normal feed or list scrolling"
            } else if (lastPage[pkg] == from) {
                counted = false
                why = "ignored: still on the same page"
            } else if (now - lastCountedAt < MIN_COUNT_GAP_MS) {
                counted = false
                why = "ignored: too fast"
            } else {
                lastPage[pkg] = from
                counted = true
                why = "counted: new reel or short"
            }
        } else {
            counted = gapSinceLastEvent > SWIPE_GAP_MS
            why = if (counted) "counted: new swipe" else "same swipe"
        }

        if (counted || now - lastDiagAt > 1000) {
            lastDiagAt = now
            val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            Prefs.setDiag(this, "$time  $pkg\nitems on screen: $from to $to of $items\n$why")
        }

        if (counted) registerSwipe(now)
    }

    private fun registerSwipe(now: Long) {
        lastCountedAt = now
        val total = Prefs.increment(this)
        val limit = Prefs.getLimit(this)
        updateOverlay()

        val hitLimit = total == limit || (total > limit && (total - limit) % 10 == 0)
        if (hitLimit && Prefs.getNotify(this)) {
            Alerts.sendLimit(this, total, limit)
            Toast.makeText(
                applicationContext, "$total swipes today. Time to study? 📚",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // ---------- Floating counter ----------

    private fun overlayParams(type: Int): WindowManager.LayoutParams {
        val density = resources.displayMetrics.density
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = (16 * density).toInt()
            y = (96 * density).toInt()
        }
    }

    private fun showOverlay() {
        if (!Prefs.getOverlay(this)) {
            hideOverlay()
            return
        }
        val wm = windowManager ?: return
        if (overlayView == null) {
            val density = resources.displayMetrics.density
            val tv = TextView(this).apply {
                textSize = 16f
                setTextColor(Color.WHITE)
                val h = (14 * density).toInt()
                val v = (8 * density).toInt()
                setPadding(h, v, h, v)
            }
            // Use the "display over other apps" permission when granted,
            // otherwise the accessibility overlay window.
            val types = if (Settings.canDrawOverlays(this)) {
                listOf(
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
                )
            } else {
                listOf(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY)
            }
            for (type in types) {
                try {
                    wm.addView(tv, overlayParams(type))
                    overlayView = tv
                    break
                } catch (e: Exception) {
                    // try the next window type
                }
            }
            if (overlayView == null) return
        }
        updateOverlay()
    }

    private fun updateOverlay() {
        val tv = overlayView ?: return
        val total = Prefs.count(this)
        val limit = Prefs.getLimit(this)
        val scheme = Schemes.current(this)
        tv.text = "📱 $total / $limit"
        tv.background = GradientDrawable().apply {
            cornerRadius = 100f
            setColor(if (total >= limit) scheme.alert else scheme.pill)
        }
    }

    private fun hideOverlay() {
        val view = overlayView ?: return
        try {
            windowManager?.removeView(view)
        } catch (e: Exception) {
            // already removed
        }
        overlayView = null
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        hideOverlay()
        super.onDestroy()
    }

    companion object {
        private const val SWIPE_GAP_MS = 700L
        private const val MIN_COUNT_GAP_MS = 250L
        private val SUPPORTED_APPS = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.facebook.katana",
            "com.snapchat.android"
        )
    }
}
