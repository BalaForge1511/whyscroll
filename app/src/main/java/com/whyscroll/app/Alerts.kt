package com.whyscroll.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat

object Alerts {
    // A new channel ID, so the phone applies the sound settings fresh
    private const val CHANNEL_ID = "limit_alerts_sound"
    private const val NOTIFICATION_ID = 1

    fun ensureChannel(c: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID, "Scroll limit alerts", NotificationManager.IMPORTANCE_HIGH
        )
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        channel.setSound(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            attributes
        )
        channel.enableVibration(true)
        c.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(c: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    }

    fun sendLimit(c: Context, total: Int, limit: Int) {
        val text = if (total == limit) {
            "You've hit your limit of $limit swipes. Time to stop."
        } else {
            "$total swipes today (limit $limit). Put the phone down."
        }
        show(c, text)
    }

    /** Returns false if notifications are blocked. */
    fun sendTest(c: Context): Boolean {
        if (!canNotify(c)) return false
        show(c, "Test alert. You should hear a sound.")
        return true
    }

    private fun show(c: Context, text: String) {
        if (!canNotify(c)) return
        ensureChannel(c)
        val intent = Intent(c, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            c, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(c, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setColor(Schemes.current(c).accent)
            .setContentTitle("WhyScroll")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        c.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }
}
