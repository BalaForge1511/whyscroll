package com.whyscroll.app

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.enableButton).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.saveLimit).setOnClickListener {
            val value = findViewById<EditText>(R.id.limitInput).text.toString().toIntOrNull()
            if (value == null || value < 1) {
                Toast.makeText(this, "Enter a number above 0", Toast.LENGTH_SHORT).show()
            } else {
                Prefs.setLimit(this, value)
                Toast.makeText(this, "Limit saved: $value", Toast.LENGTH_SHORT).show()
                refresh()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val limit = Prefs.getLimit(this)
        val today = Prefs.count(this)

        findViewById<TextView>(R.id.todayCount).text = today.toString()
        findViewById<TextView>(R.id.todayLabel).text = "swipes today (limit $limit)"
        findViewById<TextView>(R.id.weekText).text = "Last 7 days: ${Prefs.weekTotal(this)} swipes"
        findViewById<TextView>(R.id.streakText).text = "Streak under limit: ${Prefs.streak(this)} days"

        val limitInput = findViewById<EditText>(R.id.limitInput)
        if (limitInput.text.isNullOrEmpty()) limitInput.setText(limit.toString())

        val enabled = isServiceEnabled()
        findViewById<TextView>(R.id.statusText).text =
            if (enabled) "✅ Counting is ON" else "⚠️ Counting is OFF"
        findViewById<Button>(R.id.enableButton).text =
            if (enabled) "Open accessibility settings" else "Turn on counting"
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains("$packageName/${ScrollAccessibilityService::class.java.name}")
    }
}
