package com.whyscroll.app

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

object Prefs {
    fun sp(c: Context) = c.getSharedPreferences("whyscroll", Context.MODE_PRIVATE)
    private fun fmt() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun ago(offset: Int) = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }.time
    private fun day(offset: Int = 0) = fmt().format(ago(offset))
    fun dayLabel(offset: Int): String = SimpleDateFormat("EEE", Locale.getDefault()).format(ago(offset))

    fun ensureStartDay(c: Context) {
        if (!sp(c).contains("first_day")) sp(c).edit().putString("first_day", day()).apply()
    }
    fun daysSinceStart(c: Context): Int {
        val f = fmt()
        val first = f.parse(sp(c).getString("first_day", null) ?: return 0) ?: return 0
        val today = f.parse(day()) ?: return 0
        return ((today.time - first.time) / 86_400_000.0).roundToInt().coerceAtLeast(0)
    }
    fun daysTracked(c: Context): Int = minOf(7, daysSinceStart(c) + 1)

    fun count(c: Context, offset: Int = 0): Int = sp(c).getInt("count_" + day(offset), 0)
    fun appCount(c: Context, pkg: String, offset: Int = 0): Int =
        sp(c).getInt("app_" + pkg + "_" + day(offset), 0)

    fun increment(c: Context, pkg: String): Int {
        ensureStartDay(c)
        val total = count(c) + 1
        sp(c).edit()
            .putInt("count_" + day(), total)
            .putInt("app_" + pkg + "_" + day(), appCount(c, pkg) + 1)
            .apply()
        return total
    }

    fun getLimit(c: Context) = sp(c).getInt("limit", 100)
    fun setLimit(c: Context, v: Int) = sp(c).edit().putInt("limit", v).apply()
    fun getScheme(c: Context) = sp(c).getInt("scheme", 0)
    fun setScheme(c: Context, v: Int) = sp(c).edit().putInt("scheme", v).apply()
    fun getDarkMode(c: Context) = sp(c).getInt("dark_mode", 0)
    fun setDarkMode(c: Context, v: Int) = sp(c).edit().putInt("dark_mode", v).apply()
    fun getOverlay(c: Context) = sp(c).getBoolean("overlay_on", true)
    fun setOverlay(c: Context, v: Boolean) = sp(c).edit().putBoolean("overlay_on", v).apply()
    fun getNotify(c: Context) = sp(c).getBoolean("notify_on", true)
    fun setNotify(c: Context, v: Boolean) = sp(c).edit().putBoolean("notify_on", v).apply()
    fun getSmart(c: Context) = sp(c).getBoolean("smart_mode", true)
    fun setSmart(c: Context, v: Boolean) = sp(c).edit().putBoolean("smart_mode", v).apply()
    fun getMaster(c: Context) = sp(c).getBoolean("master", true)
    fun setMaster(c: Context, v: Boolean) = sp(c).edit().putBoolean("master", v).apply()
    fun getDiag(c: Context): String = sp(c).getString("diagnostics", null) ?: "No scroll seen yet."
    fun setDiag(c: Context, v: String) = sp(c).edit().putString("diagnostics", v).apply()

    fun weekTotal(c: Context) = (0..6).sumOf { count(c, it) }
    fun streak(c: Context): Int =
        (0..daysSinceStart(c)).takeWhile { count(c, it) <= getLimit(c) }.size
}
