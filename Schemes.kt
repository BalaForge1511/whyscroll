package com.whyscroll.app

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

data class Scheme(val name: String, val accent: Int, val pill: Int, val alert: Int)

object Schemes {
    val all = listOf(
        Scheme("Classic", 0xFF5E35B1.toInt(), 0xE61F1B2E.toInt(), 0xDDD32F2F.toInt()),
        Scheme("Ocean", 0xFF039BE5.toInt(), 0xCC01579B.toInt(), 0xDDFF6F00.toInt()),
        Scheme("Forest", 0xFF43A047.toInt(), 0xCC1B5E20.toInt(), 0xDDD32F2F.toInt()),
        Scheme("Sunset", 0xFFFB8C00.toInt(), 0xCCBF360C.toInt(), 0xDD6A1B9A.toInt()),
        Scheme("Purple", 0xFF8E24AA.toInt(), 0xCC4A148C.toInt(), 0xDDFF6F00.toInt())
    )

    fun current(c: Context): Scheme =
        all[Prefs.getScheme(c).coerceIn(0, all.size - 1)]

    fun applyNightMode(c: Context) {
        val mode = when (Prefs.getDarkMode(c)) {
            1 -> AppCompatDelegate.MODE_NIGHT_NO
            2 -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}
