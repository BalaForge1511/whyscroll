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

class ScrollAccessibilityService : AccessibilityService() {

    private var lastScrollEvent = 0L
    private var windowManager: WindowManager? = null
    private var overlayView: TextView? = null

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
                }
            }
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (pkg !in SUPPORTED_APPS) return
                showOverlay()

                // One swipe fires many scroll events. A pause of 700ms+ means a new swipe.
                val now = SystemClock.elapsedRealtime()
                val isNewSwipe = now - lastScrollEvent > SWIPE_GAP_MS
                lastScrollEvent = now
                if (!isNewSwipe) return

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
            // Prefer the "display over other apps" permission if granted,
            // otherwise use the accessibility overlay window.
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
        private val SUPPORTED_APPS = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.facebook.katana",
            "com.snapchat.android"
        )
    }
}
