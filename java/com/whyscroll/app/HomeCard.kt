package com.whyscroll.app

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.switchmaterial.SwitchMaterial

object HomeCard {
    fun build(a: Activity, refresh: () -> Unit): View {
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        val enabled = Settings.Secure.getString(a.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.contains(a.packageName + "/") == true
        val toggle = SwitchMaterial(a).apply {
            text = "WhyScroll on"
            textSize = 20f
            isChecked = enabled && Prefs.getMaster(a)
        }
        toggle.setOnCheckedChangeListener { _, on ->
            Prefs.setMaster(a, on)
            if (on && !enabled) a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            toggle.postDelayed({ refresh() }, 500)
        }
        box.addView(toggle)
        for ((pkg, name) in ScrollAccessibilityService.APPS) {
            val week = (0..6).sumOf { Prefs.appCount(a, pkg, it) }
            box.addView(TextView(a).apply {
                text = "$name: ${Prefs.appCount(a, pkg)} today, $week this week"
                textSize = 16f
            })
        }
        return box
    }
}
