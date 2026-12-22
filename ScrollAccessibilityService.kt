package com.whyscroll.app

import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView

class ScrollAccessibilityService : AccessibilityService() {
    private var pill: TextView? = null
    private var app = ""
    private var lastEvent = 0L
    private val lastPage = mutableMapOf<String, Int>()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "master" && !Prefs.getMaster(this)) shutDown()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Prefs.setMaster(this, true)
        Prefs.sp(this).registerOnSharedPreferenceChangeListener(listener)
        Alerts.ensureChannel(this)
    }

    private fun shutDown() {
        hidePill()
        getSystemService(NotificationManager::class.java).cancelAll()
        disableSelf()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !Prefs.getMaster(this)) return
        val pkg = event.packageName?.toString() ?: return
        val supported = pkg in APPS

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (supported) {
                app = pkg
                showPill()
            } else if (pkg != packageName && pkg != "com.android.systemui") {
                hidePill()
                lastPage.clear()
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && supported) {
            app = pkg
            showPill()
            val now = SystemClock.elapsedRealtime()
            val gap = now - lastEvent
            lastEvent = now
            val from = event.fromIndex
            val to = event.toIndex

            // YouTube Shorts counts every separate swipe instead of page numbers
            val counted = if (Prefs.getSmart(this) && pkg != "com.google.android.youtube" && from >= 0 && to >= 0) {
                val newPage = from == to && lastPage[pkg] != from
                if (newPage) lastPage[pkg] = from
                newPage
            } else {
                gap > 700
            }

            Prefs.setDiag(this, "$pkg items $from to $to, gap $gap ms, counted: $counted")
            if (counted) register(pkg)
        }
    }

    private fun register(pkg: String) {
        val total = Prefs.increment(this, pkg)
        val limit = Prefs.getLimit(this)
        showPill()
        if (Prefs.getNotify(this) && total >= limit && (total - limit) % 10 == 0) {
            Alerts.sendLimit(this, total, limit)
        }
    }

    private fun showPill() {
        if (!Prefs.getOverlay(this)) {
            hidePill()
            return
        }
        val view = pill ?: TextView(this).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(36, 20, 36, 20)
        }
        if (pill == null) {
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            )
            params.gravity = Gravity.TOP or Gravity.END
            params.y = 250
            getSystemService(WindowManager::class.java).addView(view, params)
            pill = view
        }
        val total = Prefs.count(this)
        val limit = Prefs.getLimit(this)
        val scheme = Schemes.current(this)
        view.text = "$total / $limit · ${APPS[app]} ${Prefs.appCount(this, app)}"
        view.background = GradientDrawable().apply {
            cornerRadius = 100f
            setColor(if (total >= limit) scheme.alert else scheme.pill)
        }
    }

    private fun hidePill() {
        pill?.let { getSystemService(WindowManager::class.java).removeView(it) }
        pill = null
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        Prefs.sp(this).unregisterOnSharedPreferenceChangeListener(listener)
        hidePill()
        super.onDestroy()
    }

    companion object {
        val APPS = mapOf(
            "com.instagram.android" to "Instagram",
            "com.google.android.youtube" to "YouTube",
            "com.facebook.katana" to "Facebook",
            "com.snapchat.android" to "Snapchat"
        )
    }
}
