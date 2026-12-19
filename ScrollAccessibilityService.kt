package com.whyscroll.app

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat

class ScrollAccessibilityService : AccessibilityService() {

    private var lastScrollEvent = 0L
    private var windowManager: WindowManager? = null
    private var overlayView: TextView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val channel = NotificationChannel(
            CHANNEL_ID, "Scroll limit alerts", NotificationManager.IMPORTANCE_HIGH
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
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
                    sendLimitNotification(total, limit)
                    Toast.makeText(
                        applicationContext, "$total swipes today. Time to study? 📚",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    // ---------- Floating counter ----------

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
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = (16 * density).toInt()
                y = (96 * density).toInt()
            }
            try {
                wm.addView(tv, params)
                overlayView = tv
            } catch (e: Exception) {
                return
            }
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

    // ---------- Notification ----------

    private fun sendLimitNotification(total: Int, limit: Int) {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = if (total == limit) {
            "You've hit your limit of $limit swipes. Why not study now? 📚"
        } else {
            "$total swipes today (limit $limit). Time to put the phone down?"
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setColor(Schemes.current(this).accent)
            .setContentTitle("WhyScroll")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        hideOverlay()
        super.onDestroy()
    }

    companion object {
        private const val SWIPE_GAP_MS = 700L
        private const val CHANNEL_ID = "limit_alerts"
        private const val NOTIFICATION_ID = 1
        private val SUPPORTED_APPS = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.facebook.katana",
            "com.snapchat.android"
        )
    }
}
