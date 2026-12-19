package com.whyscroll.app

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

object Prefs {
    private const val FILE_NAME = "whyscroll_prefs"
    private const val KEY_START_DAY = "start_day_epoch"
    private const val KEY_LIMIT = "daily_limit"
    private const val KEY_SCHEME = "scheme_index"
    private const val KEY_OVERLAY = "overlay_enabled"
    private const val KEY_NOTIFY = "notify_enabled"
    private const val KEY_DARK_MODE = "dark_mode"
    private const val KEY_COUNT_PREFIX = "count_"

    private const val DEFAULT_LIMIT = 100

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    private fun dayIndex(daysAgo: Int = 0): Long {
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return TimeUnit.MILLISECONDS.toDays(cal.timeInMillis)
    }

    fun ensureStartDay(context: Context) {
        val p = prefs(context)
        if (!p.contains(KEY_START_DAY)) {
            p.edit().putLong(KEY_START_DAY, dayIndex(0)).apply()
        }
    }

    fun daysSinceStart(context: Context): Int {
        ensureStartDay(context)
        val start = prefs(context).getLong(KEY_START_DAY, dayIndex(0))
        val diff = dayIndex(0) - start
        return diff.coerceAtLeast(0L).toInt()
    }

    fun daysTracked(context: Context): Int =
        (daysSinceStart(context) + 1).coerceIn(1, 7)

    fun count(context: Context, daysAgo: Int = 0): Int {
        val key = "$KEY_COUNT_PREFIX${dayIndex(daysAgo)}"
        return prefs(context).getInt(key, 0)
    }

    fun incrementCount(context: Context, daysAgo: Int = 0): Int {
        ensureStartDay(context)
        val key = "$KEY_COUNT_PREFIX${dayIndex(daysAgo)}"
        val next = prefs(context).getInt(key, 0) + 1
        prefs(context).edit().putInt(key, next).apply()
        return next
    }

    fun weekTotal(context: Context): Int =
        (0..6).sumOf { count(context, it) }

    fun streak(context: Context): Int {
        val limit = getLimit(context)
        val tracked = daysTracked(context)
        var s = 0
        for (offset in 0 until tracked) {
            if (count(context, offset) <= limit) s++ else break
        }
        return s
    }

    fun dayLabel(daysAgo: Int): String {
        if (daysAgo == 0) return "Today"
        if (daysAgo == 1) return "Yday"
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
        return SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
    }

    fun getLimit(context: Context): Int =
        prefs(context).getInt(KEY_LIMIT, DEFAULT_LIMIT).coerceAtLeast(1)

    fun setLimit(context: Context, limit: Int) {
        prefs(context).edit().putInt(KEY_LIMIT, limit.coerceAtLeast(1)).apply()
    }

    fun getScheme(context: Context): Int =
        prefs(context).getInt(KEY_SCHEME, 0)

    fun setScheme(context: Context, index: Int) {
        prefs(context).edit().putInt(KEY_SCHEME, index).apply()
    }

    fun getOverlay(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OVERLAY, false)

    fun setOverlay(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_OVERLAY, enabled).apply()
    }

    fun getNotify(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIFY, true)

    fun setNotify(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIFY, enabled).apply()
    }

    fun getDarkMode(context: Context): Int =
        prefs(context).getInt(KEY_DARK_MODE, 0)

    fun setDarkMode(context: Context, mode: Int) {
        prefs(context).edit().putInt(KEY_DARK_MODE, mode).apply()
    }
}
