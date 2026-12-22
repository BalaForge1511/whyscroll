package com.whyscroll.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.tabs.TabLayout

class MainActivity : AppCompatActivity() {

    private lateinit var scheme: Scheme
    private lateinit var container: FrameLayout
    private var selectedTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        Schemes.applyNightMode(this)
        super.onCreate(savedInstanceState)
        Prefs.ensureStartDay(this)
        scheme = Schemes.current(this)
        selectedTab = savedInstanceState?.getInt(KEY_TAB) ?: 0
        askNotificationPermission()

        val header = TextView(this).apply {
            text = "WhyScroll"
            textSize = 26f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(20), dp(16), dp(20), dp(4))
        }

        val tabLayout = TabLayout(this).apply {
            tabMode = TabLayout.MODE_FIXED
            setSelectedTabIndicatorColor(scheme.accent)
            setTabTextColors(0xFF888888.toInt(), scheme.accent)
        }
        for (name in TAB_NAMES) {
            tabLayout.addTab(tabLayout.newTab().setText(name))
        }
        tabLayout.getTabAt(selectedTab)?.select()
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) {
                selectedTab = tab.position
                showPage()
            }

            override fun onTabUnselected(tab: TabLayout.Tab) {}
            override fun onTabReselected(tab: TabLayout.Tab) {}
        })

        container = FrameLayout(this)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(header, LinearLayout.LayoutParams(MATCH, WRAP))
        root.addView(tabLayout, LinearLayout.LayoutParams(MATCH, WRAP))
        root.addView(container, LinearLayout.LayoutParams(MATCH, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        showPage()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, selectedTab)
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun showPage() {
        container.removeAllViews()
        val content = when (selectedTab) {
            0 -> todayPage()
            1 -> weekPage()
            2 -> tipsPage()
            else -> settingsPage()
        }
        val scroll = ScrollView(this)
        scroll.addView(content)
        container.addView(scroll)
    }

    // =====================================================================
    // TAB 1: TODAY
    // =====================================================================

    private fun todayPage(): View {
        val ctx: Context = this
        val limit = Prefs.getLimit(ctx)
        val today = Prefs.count(ctx)
        val over = today >= limit
        val enabled = isServiceEnabled()
        val streak = Prefs.streak(ctx)
        val week = Prefs.weekTotal(ctx)
        val tone = if (over) scheme.alert else scheme.accent
        val col = column()

        col.card(0) {
            label(
                if (enabled) "✅ Counting is ON" else "⚠️ Counting is OFF",
                16f, bold = true, topDp = 0
            )
            if (!enabled) {
                label("Turn on WhyScroll in Accessibility so it can count your swipes.", 14f)
                button("Turn on counting") {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
        }

        col.label(today.toString(), 72f, bold = true, topDp = 24, color = tone, center = true)
        col.label("swipes today (limit $limit)", 16f, topDp = 0, center = true)

        val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = minOf(100, today * 100 / limit)
            progressTintList = ColorStateList.valueOf(tone)
        }
        col.addView(bar, lp(16))

        col.card(24) {
            label("Streak under limit: $streak days 🔥", 18f, topDp = 0)
            label("Last 7 days: $week swipes", 16f)
        }

        col.label(todayMessage(today, limit), 15f, topDp = 16)
        return col
    }

    private fun todayMessage(today: Int, limit: Int): String = when {
        today == 0 -> "Fresh start. Every swipe you skip is time for something else."
        today < limit / 2 -> "Great pace. You're under half of your limit."
        today < limit -> "${limit - today} swipes left before your limit. Pick a stopping point now."
        else -> "You're over your limit. Put the phone down for 10 minutes, then check the Tips tab."
    }

    // =====================================================================
    // TAB 2: WEEKLY SUMMARY
    // =====================================================================

    private fun weekPage(): View {
        val ctx: Context = this
        val limit = Prefs.getLimit(ctx)
        val days = Prefs.daysTracked(ctx)
        val counts = (0..6).map { Prefs.count(ctx, it) } // index 0 = today
        val total = counts.sum()
        val avg = total / days
        val tracked = counts.take(days)
        val under = tracked.count { it <= limit }
        val best = tracked.withIndex().minByOrNull { it.value }!!
        val worst = tracked.withIndex().maxByOrNull { it.value }!!
        val scale = maxOf(counts.max(), 1)
        val history = Prefs.daysSinceStart(ctx)
        val col = column()

        col.label("Your last 7 days", 20f, bold = true, topDp = 0)

        col.card(12) {
            for (offset in 6 downTo 0) {
                val v = counts[offset]
                barRow(Prefs.dayLabel(offset), v, scale, if (v > limit) scheme.alert else scheme.accent)
            }
        }

        col.card(16) {
            label("Total: $total swipes", 18f, bold = true, topDp = 0)
            label("Daily average: $avg", 16f)
            label("Days under your limit: $under of $days", 16f)
            label("Lightest day: ${Prefs.dayLabel(best.index)} (${best.value})", 16f)
            label("Heaviest day: ${Prefs.dayLabel(worst.index)} (${worst.value})", 16f)
        }

        val comparison = if (history >= 13) {
            val prev = (7..13).sumOf { Prefs.count(ctx, it) }
            when {
                prev == 0 -> "No swipes were counted the week before."
                total < prev -> "⬇️ ${(prev - total) * 100 / prev}% fewer swipes than last week. Nice work!"
                total > prev -> "⬆️ ${(total - prev) * 100 / prev}% more swipes than last week. Check the Tips tab."
                else -> "Same as last week."
            }
        } else {
            "Comparison with last week unlocks after 14 days of use."
        }
        col.label(comparison, 15f, topDp = 16)

        col.button("Share my week", 16) {
            val msg = "My WhyScroll week: $total swipes, about $avg a day, " +
                "under my limit on $under of $days days."
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }
            startActivity(Intent.createChooser(send, "Share"))
        }
        return col
    }

    private fun LinearLayout.barRow(label: String, value: Int, maxValue: Int, color: Int) {
        val row = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(
            TextView(this@MainActivity).apply { text = label; textSize = 14f },
            LinearLayout.LayoutParams(dp(44), WRAP)
        )
        val track = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = maxValue.toFloat()
        }
        val filled = View(this@MainActivity).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(4).toFloat()
                setColor(color)
            }
        }
        track.addView(filled, LinearLayout.LayoutParams(0, dp(16), value.toFloat()))
        track.addView(View(this@MainActivity), LinearLayout.LayoutParams(0, dp(16), (maxValue - value).toFloat()))
        row.addView(track, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(
            TextView(this@MainActivity).apply {
                text = value.toString()
                textSize = 14f
                gravity = Gravity.END
            },
            LinearLayout.LayoutParams(dp(44), WRAP)
        )
        addView(row, lp(6))
    }

    // =====================================================================
    // TAB 3: TIPS
    // =====================================================================

    private fun tipsPage(): View {
        val ctx: Context = this
        val limit = Prefs.getLimit(ctx)
        val today = Prefs.count(ctx)
        val col = column()

        col.label("Tips to scroll less", 20f, bold = true, topDp = 0)

        val personal = when {
            today >= limit ->
                "You're past your limit today. Try the 5-minute pause: put the phone face down and do one small task first."
            today >= limit / 2 ->
                "You're over half of your limit. Decide now what you'll do when you stop, so stopping feels easy."
            else ->
                "You're doing well today. Protect it: mute app notifications so nothing pulls you back in."
        }
        col.card(12) {
            label("For you right now", 16f, bold = true, topDp = 0, color = scheme.accent)
            label(personal, 15f)
        }

        for ((title, body) in TIPS) {
            col.card(12) {
                label(title, 16f, bold = true, topDp = 0)
                label(body, 15f)
            }
        }
        return col
    }

    // =====================================================================
    // TAB 4: SETTINGS
    // =====================================================================

    private fun settingsPage(): View {
        val ctx: Context = this
        val limit = Prefs.getLimit(ctx)
        val selectedScheme = Prefs.getScheme(ctx).coerceIn(0, Schemes.all.size - 1)
        val enabled = isServiceEnabled()
        val canNotify = Alerts.canNotify(ctx)
        val canDraw = Settings.canDrawOverlays(ctx)
        val diag = Prefs.getDiag(ctx)
        val col = column()

        col.card(0) {
            label("Daily limit", 18f, bold = true, topDp = 0)
            label("How many swipes feel okay for one day?", 14f)
            val input = EditText(ctx).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                filters = arrayOf(InputFilter.LengthFilter(4))
                setText(limit.toString())
            }
            addView(input, lp(8))
            button("Save limit") {
                val v = input.text.toString().toIntOrNull()
                if (v == null || v < 1) {
                    Toast.makeText(ctx, "Enter a number above 0", Toast.LENGTH_SHORT).show()
                } else {
                    Prefs.setLimit(ctx, v)
                    Toast.makeText(ctx, "Limit saved: $v", Toast.LENGTH_SHORT).show()
                }
            }
        }

        col.card(16) {
            label("Counting mode", 18f, bold = true, topDp = 0)
            val smartSwitch = SwitchMaterial(ctx).apply {
                text = "Smart mode: count only reels and shorts"
                isChecked = Prefs.getSmart(ctx)
                setOnCheckedChangeListener { _, checked -> Prefs.setSmart(ctx, checked) }
            }
            addView(smartSwitch, lp(8))
            label(
                "Turn this off if the count stays at 0 while you swipe. Then every swipe in these apps counts, including the home feed.",
                13f
            )
        }

        col.card(16) {
            label("Alerts", 18f, bold = true, topDp = 0)
            val overlaySwitch = SwitchMaterial(ctx).apply {
                text = "Floating counter over Instagram, YouTube..."
                isChecked = Prefs.getOverlay(ctx)
                setOnCheckedChangeListener { _, checked -> Prefs.setOverlay(ctx, checked) }
            }
            addView(overlaySwitch, lp(8))
            val notifySwitch = SwitchMaterial(ctx).apply {
                text = "Notification when I reach my limit"
                isChecked = Prefs.getNotify(ctx)
                setOnCheckedChangeListener { _, checked -> Prefs.setNotify(ctx, checked) }
            }
            addView(notifySwitch, lp(8))
        }

        col.card(16) {
            label("Notifications", 18f, bold = true, topDp = 0)
            label(
                if (canNotify) "✅ Notifications are allowed"
                else "⚠️ Notifications are blocked for WhyScroll",
                14f
            )
            button("Send a test notification") {
                if (Alerts.sendTest(ctx)) {
                    Toast.makeText(ctx, "Sent! Pull down your notification bar.", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(
                        ctx, "Blocked. Use 'Open notification settings' below and turn them on.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            button("Open notification settings", 8) {
                val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                i.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                startActivity(i)
            }
        }

        col.card(16) {
            label("Display over other apps", 18f, bold = true, topDp = 0)
            label(
                if (canDraw) "✅ Allowed. The floating counter will use this."
                else "Recommended. Without it the counter only uses the Accessibility permission, which some phones block.",
                14f
            )
            if (!canDraw) {
                button("Allow display over other apps") {
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    )
                }
            }
        }

        col.card(16) {
            label("Color scheme", 18f, bold = true, topDp = 0)
            addView(pill("📱 42 / $limit", scheme.pill), lpWrap(8))
            addView(pill("📱 $limit / $limit", scheme.alert), lpWrap(8))
            Schemes.all.forEachIndexed { index, s ->
                val name = (if (index == selectedScheme) "✓  " else "") + s.name
                button(name, 8, s.accent) {
                    Prefs.setScheme(ctx, index)
                    recreate()
                }
            }
        }

        col.card(16) {
            label("Appearance", 18f, bold = true, topDp = 0)
            val group = RadioGroup(ctx).apply { orientation = RadioGroup.VERTICAL }
            val names = listOf("Follow phone setting", "Light", "Dark")
            val ids = names.map { View.generateViewId() }
            names.forEachIndexed { i, name ->
                group.addView(RadioButton(ctx).apply {
                    id = ids[i]
                    text = name
                    isChecked = Prefs.getDarkMode(ctx) == i
                    buttonTintList = ColorStateList.valueOf(scheme.accent)
                })
            }
            group.setOnCheckedChangeListener { _, checkedId ->
                val mode = ids.indexOf(checkedId)
                if (mode >= 0 && mode != Prefs.getDarkMode(ctx)) {
                    Prefs.setDarkMode(ctx, mode)
                    Schemes.applyNightMode(ctx)
                }
            }
            addView(group, lp(8))
        }

        col.card(16) {
            label("Accessibility", 18f, bold = true, topDp = 0)
            label(if (enabled) "✅ Counting is ON" else "⚠️ Counting is OFF", 15f)
            button("Open accessibility settings") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        col.card(16) {
            label("Diagnostics", 18f, bold = true, topDp = 0)
            label("The last scroll WhyScroll saw (send this to your developer if counting looks wrong):", 13f)
            label(diag, 13f)
        }

        col.label("WhyScroll 1.3. All your data stays on this phone.", 13f, topDp = 20)
        return col
    }

    // =====================================================================
    // Small UI helpers
    // =====================================================================

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun lp(topDp: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(topDp) }

    private fun lpWrap(topDp: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(topDp) }

    private fun column(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(16), dp(20), dp(28))
    }

    private fun LinearLayout.label(
        t: String,
        size: Float = 16f,
        bold: Boolean = false,
        topDp: Int = 8,
        color: Int? = null,
        center: Boolean = false
    ): TextView {
        val tv = TextView(this@MainActivity).apply {
            text = t
            textSize = size
            if (bold) setTypeface(typeface, Typeface.BOLD)
            if (color != null) setTextColor(color)
            if (center) gravity = Gravity.CENTER
        }
        addView(tv, lp(topDp))
        return tv
    }

    private fun LinearLayout.button(
        t: String,
        topDp: Int = 12,
        tint: Int = scheme.accent,
        onClick: () -> Unit
    ): MaterialButton {
        val b = MaterialButton(this@MainActivity).apply {
            text = t
            backgroundTintList = ColorStateList.valueOf(tint)
            setTextColor(Color.WHITE)
            setOnClickListener { onClick() }
        }
        addView(b, lp(topDp))
        return b
    }

    private fun LinearLayout.card(topDp: Int = 12, build: LinearLayout.() -> Unit) {
        val c = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(0x22808080)
            }
        }
        c.build()
        addView(c, lp(topDp))
    }

    private fun pill(text: String, color: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = 16f
        setTextColor(Color.WHITE)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        background = GradientDrawable().apply {
            cornerRadius = 100f
            setColor(color)
        }
    }

    private fun isServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains("$packageName/${ScrollAccessibilityService::class.java.name}")
    }

    companion object {
        private const val KEY_TAB = "tab"
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private val TAB_NAMES = listOf("Today", "Week", "Tips", "Settings")

        private val TIPS = listOf(
            "🔕 Mute the triggers" to
                "Turn off notifications from Instagram, YouTube and Snapchat. You open the app because it pinged you, not because you decided to.",
            "⚫ Try a black-and-white screen" to
                "Bright colours make feeds more tempting. Many phones have a grayscale option in the accessibility or screen settings.",
            "📍 Make the apps harder to reach" to
                "Move them off your home screen, put them in a folder on the last page, or log out after each session.",
            "⏱️ Use the 5-minute pause" to
                "When you want to open reels, wait 5 minutes first. Often the urge passes on its own.",
            "📚 Swap, don't just stop" to
                "Decide what you'll do instead: 10 flashcards, a short walk, or one page of your notes.",
            "🎯 Study in short blocks" to
                "Study for 25 minutes with the phone in another room, then take a 5 minute break. Scroll only during the break, with a timer.",
            "🌙 Charge your phone away from your bed" to
                "No scrolling in bed. It protects your sleep and your morning.",
            "⏹️ Turn off autoplay" to
                "Where the app offers it, stop the next video from starting by itself, so you have to choose to continue.",
            "🤝 Tell a friend" to
                "Share your daily limit with a classmate. It's easier to keep a promise when someone knows about it."
        )
    }
}
