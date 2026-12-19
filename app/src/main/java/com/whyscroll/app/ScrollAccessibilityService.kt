package com.whyscroll.app

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class ScrollAccessibilityService : AccessibilityService() {

    private var lastScrollEvent = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in SUPPORTED_APPS) return

        // One swipe fires many scroll events. A pause of 700ms+ means a new swipe.
        val now = SystemClock.elapsedRealtime()
        val isNewSwipe = now - lastScrollEvent > SWIPE_GAP_MS
        lastScrollEvent = now
        if (!isNewSwipe) return

        val total = Prefs.increment(this)
        val limit = Prefs.getLimit(this)
        if (total == limit) {
            toast("You've scrolled $limit times today. Why not study now? 📚")
        } else if (total > limit && (total - limit) % 10 == 0) {
            toast("$total swipes today. Time to put the phone down?")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
    }

    override fun onInterrupt() {}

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
