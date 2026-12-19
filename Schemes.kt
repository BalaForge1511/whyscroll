package com.whyscroll.app

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

data class Scheme(
    val name: String,
    val accent: Int,
    val pill: Int,
    val alert: Int
)

object Schemes {
    private const val DEFAULT_ALERT = 0xFFD9383A.toInt()

    val all: List<Scheme> = listOf(
        Scheme(
            name = "Ocean",
            accent = 0xFF1E6FE8.toInt(),
            pill = 0xFF1558BD.toInt(),
            alert = DEFAULT_ALERT
        ),
        Scheme(
            name = "Forest",
            accent = 0xFF1E8E5A.toInt(),
            pill = 0xFF156E44.toInt(),
            alert = DEFAULT_ALERT
        ),
        Scheme(
            name = "Berry",
            accent = 0xFF9C27B0.toInt(),
            pill = 0xFF7B1FA2.toInt(),
            alert = DEFAULT_ALERT
        ),
        Scheme(
            name = "Amber",
            accent = 0xFFD97706.toInt(),
            pill = 0xFFB45309.toInt(),
            alert = DEFAULT_ALERT
        )
    )

    fun current(context: Context): Scheme {
        val index = Prefs.getScheme(context).coerceIn(0, all.lastIndex)
        return all[index]
    }

    fun applyNightMode(context: Context) {
        val mode = when (Prefs.getDarkMode(context)) {
            1 -> AppCompatDelegate.MODE_NIGHT_NO
            2 -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}
