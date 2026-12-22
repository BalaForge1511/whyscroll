package com.whyscroll.app

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/** All data is stored locally on the phone. Nothing is ever uploaded. */
object Prefs {
    private const val FILE = "whyscroll"
    private const val KEY_LIMIT = "limit"
    private const val KEY_FIRST_DAY = "first_day"
    private const val KEY_SCHEME = "scheme"
    private const val KEY_DARK = "dark_mode"
    private const val KEY_OVERLAY = "overlay_on"
    private const val KEY_NOTIFY = "notify_on"
    private const val KEY_SMART = "smart_mode"
    private const val KEY_DIAG = "diagnostics"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun fmt() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun dayKey(offset: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        return fmt().format(cal.time)
    }

    /** Short day name such as Mon, for [offset] days ago. */
    fun dayLabel(offset: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        return SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
    }

    fun ensureStartDay(c: Context) {
        if (!sp(c).contains(KEY_FIRST_DAY)) {
            sp(c).edit().putString(KEY_FIRST_DAY, dayKey()).apply()
        }
    }

    fun daysSinceStart(c: Context): Int {
        val key = sp(c).getString(KEY_FIRST_DAY, null) ?: return 0
        val f = fmt()
        val first = f.parse(key) ?: return 0
        val today = f.parse(f.format(Date())) ?: return 0
        return ((today.time - first.time) / 86_400_000.0).roundToInt().coerceAtLeast(0)
    }

    /** How many of the last 7 days the app has existed (1 to 7). */
    fun daysTracked(c: Context): Int = minOf(7, daysSinceStart(c) + 1)

    fun count(c: Context, offset: Int = 0): Int = sp(c).getInt("count_" + dayKey(offset), 0)

    fun increment(c: Context): Int {
        ensureStartDay(c)
        val key = "count_" + dayKey()
        val n = sp(c).getInt(key, 0) + 1
        sp(c).edit().putInt(key, n).apply()
        return n
    }

    fun getLimit(c: Context): Int = sp(c).getInt(KEY_LIMIT, 100)

    fun setLimit(c: Context, value: Int) {
        sp(c).edit().putInt(KEY_LIMIT, value).apply()
    }

    fun getScheme(c: Context): Int = sp(c).getInt(KEY_SCHEME, 0)

    fun setScheme(c: Context, index: Int) {
        sp(c).edit().putInt(KEY_SCHEME, index).apply()
    }

    /** 0 = follow phone, 1 = light, 2 = dark */
    fun getDarkMode(c: Context): Int = sp(c).getInt(KEY_DARK, 0)

    fun setDarkMode(c: Context, mode: Int) {
        sp(c).edit().putInt(KEY_DARK, mode).apply()
    }

    fun getOverlay(c: Context): Boolean = sp(c).getBoolean(KEY_OVERLAY, true)

    fun setOverlay(c: Context, on: Boolean) {
        sp(c).edit().putBoolean(KEY_OVERLAY, on).apply()
    }

    fun getNotify(c: Context): Boolean = sp(c).getBoolean(KEY_NOTIFY, true)

    fun setNotify(c: Context, on: Boolean) {
        sp(c).edit().putBoolean(KEY_NOTIFY, on).apply()
    }

    /** Smart mode: count only full-screen reels/shorts, ignore normal feed scrolling. */
    fun getSmart(c: Context): Boolean = sp(c).getBoolean(KEY_SMART, true)

    fun setSmart(c: Context, on: Boolean) {
        sp(c).edit().putBoolean(KEY_SMART, on).apply()
    }

    fun getDiag(c: Context): String =
        sp(c).getString(KEY_DIAG, null) ?: "No scroll seen yet. Open Instagram or YouTube Shorts and swipe."

    fun setDiag(c: Context, text: String) {
        sp(c).edit().putString(KEY_DIAG, text).apply()
    }

    fun weekTotal(c: Context): Int = (0..6).sumOf { count(c, it) }

    /** Number of days in a row (up to today) with swipes at or under the limit. */
    fun streak(c: Context): Int {
        val limit = getLimit(c)
        var streak = 0
        for (offset in 0..daysSinceStart(c)) {
            if (count(c, offset) <= limit) streak++ else break
        }
        return streak
    }
}
