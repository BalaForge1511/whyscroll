package com.whyscroll.app

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** All data is stored locally on the phone. Nothing is ever uploaded. */
object Prefs {
    private const val FILE = "whyscroll"
    private const val KEY_LIMIT = "limit"
    private const val KEY_FIRST_USE = "first_use"

    private fun sp(c: Context) = c.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun dayKey(offset: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -offset)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun count(c: Context, offset: Int = 0): Int = sp(c).getInt("count_" + dayKey(offset), 0)

    fun increment(c: Context): Int {
        if (!sp(c).contains(KEY_FIRST_USE)) {
            sp(c).edit().putLong(KEY_FIRST_USE, System.currentTimeMillis()).apply()
        }
        val key = "count_" + dayKey()
        val n = sp(c).getInt(key, 0) + 1
        sp(c).edit().putInt(key, n).apply()
        return n
    }

    fun getLimit(c: Context): Int = sp(c).getInt(KEY_LIMIT, 100)

    fun setLimit(c: Context, value: Int) {
        sp(c).edit().putInt(KEY_LIMIT, value).apply()
    }

    fun weekTotal(c: Context): Int = (0..6).sumOf { count(c, it) }

    /** Number of days in a row (up to today) with swipes at or under the limit. */
    fun streak(c: Context): Int {
        val first = sp(c).getLong(KEY_FIRST_USE, System.currentTimeMillis())
        val daysSinceStart = ((System.currentTimeMillis() - first) / 86_400_000L).toInt()
        val limit = getLimit(c)
        var streak = 0
        for (offset in 0..daysSinceStart) {
            if (count(c, offset) <= limit) streak++ else break
        }
        return streak
    }
}
