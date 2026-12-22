package com.whyscroll.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
        selectedTab = savedInstanceState?.getInt("tab") ?: 0

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val header = TextView(this).apply {
            text = "WhyScroll"
            textSize = 26f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(20), dp(16), dp(20), dp(8))
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_logo, 0, 0, 0)
            compoundDrawablePadding = dp(10)
            gravity = Gravity.CENTER_VERTICAL
        }

        val tabs = TabLayout(this).apply {
            setSelectedTabIndicatorColor(scheme.accent)
            setTabTextColors(0xFF888888.toInt(), scheme.accent)
        }
        for (name in listOf("Today", "Week", "Puzzle", "Settings")) {
            tabs.addTab(tabs.newTab().setText(name))
        }
        tabs.getTabAt(selectedTab)?.select()
        tabs.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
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
        root.addView(tabs, LinearLayout.LayoutParams(MATCH, WRAP))
        root.addView(container, LinearLayout.LayoutParams(MATCH, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        showPage()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("tab", selectedTab)
    }

    private fun showPage() {
        container.removeAllViews()
        val content = when (selectedTab) {
            0 -> todayPage()
            1 -> weekPage()
            2 -> Puzzle.page(this)
            else -> settingsPage()
        }
        val scroll = ScrollView(this)
        scroll.addView(content)
        container.addView(scroll)
        Style.apply(content)
    }

    private fun todayPage(): View {
        val limit = Prefs.getLimit(this)
        val today = Prefs.count(this)
        val tone = if (today >= limit) scheme.alert else scheme.accent
        val col = column()

        col.addView(HomeCard.build(this) { showPage() })
        col.label(today.toString(), 72f, bold = true, topDp = 24, color = tone, center = true)
        col.label("swipes today (limit $limit)", 16f, topDp = 0, center = true)

        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = minOf(100, today * 100 / limit)
            progressTintList = ColorStateList.valueOf(tone)
        }
        col.addView(bar, lp(16))

        col.card(24) {
            label("Streak under limit: ${Prefs.streak(this@MainActivity)} days 🔥", 18f, topDp = 0)
            label("Last 7 days: ${Prefs.weekTotal(this@MainActivity)} swipes", 16f)
        }

        val message = when {
            today >= limit -> "Limit reached. Solve a puzzle before you scroll again."
            today >= limit / 2 -> "${limit - today} swipes left. Choose your stopping point."
            else -> "You're doing well today."
        }
        col.label(message, 15f, topDp = 16)
        return col
    }

    private fun weekPage(): View {
        val limit = Prefs.getLimit(this)
        val days = Prefs.daysTracked(this)
        val counts = (0..6).map { Prefs.count(this, it) }
        val total = counts.sum()
        val under = counts.take(days).count { it <= limit }
        val scale = maxOf(counts.maxOrNull() ?: 0, 1)
        val col = column()

        col.label("Your last 7 days", 20f, bold = true, topDp = 0)
        col.card(12) {
            for (offset in 6 downTo 0) {
                val value = counts[offset]
                label("${Prefs.dayLabel(offset)}   $value", 14f, topDp = 8)
                val bar = ProgressBar(this@MainActivity, null, android.R.attr.progressBarStyleHorizontal)
                bar.max = scale
                bar.progress = value
                bar.progressTintList = ColorStateList.valueOf(
                    if (value > limit) scheme.alert else scheme.accent
                )
                addView(bar, lp(2))
            }
        }
        col.card(16) {
            label("Total: $total swipes", 18f, bold = true, topDp = 0)
            label("Daily average: ${total / days}", 16f)
            label("Days under your limit: $under of $days", 16f)
        }
        col.button("Share my week", 16) {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(
                    Intent.EXTRA_TEXT,
                    "My WhyScroll week: $total swipes, under my limit on $under of $days days."
                )
            }
            startActivity(Intent.createChooser(send, "Share"))
        }
        return col
    }

    private fun settingsPage(): View {
        val ctx: Context = this
        val limit = Prefs.getLimit(ctx)
        val selected = Prefs.getScheme(ctx)
        val col = column()

        col.card(0) {
            label("Daily limit", 18f, bold = true, topDp = 0)
            val input = EditText(ctx).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                filters = arrayOf(InputFilter.LengthFilter(4))
                setText(limit.toString())
            }
            addView(input, lp(8))
            button("Save limit") {
                val value = input.text.toString().toIntOrNull()
                if (value == null || value < 1) {
                    Toast.makeText(ctx, "Enter a number above 0", Toast.LENGTH_SHORT).show()
                } else {
                    Prefs.setLimit(ctx, value)
                    Toast.makeText(ctx, "Limit saved: $value", Toast.LENGTH_SHORT).show()
                }
            }
        }

        col.card(16) {
            label("Counting and alerts", 18f, bold = true, topDp = 0)
            toggle("Smart mode (count full-screen reels)", Prefs.getSmart(ctx)) { Prefs.setSmart(ctx, it) }
            toggle("Floating counter", Prefs.getOverlay(ctx)) { Prefs.setOverlay(ctx, it) }
            toggle("Limit notifications", Prefs.getNotify(ctx)) { Prefs.setNotify(ctx, it) }
            button("Send a test notification") {
                if (!Alerts.sendTest(ctx)) {
                    Toast.makeText(ctx, "Notifications are blocked", Toast.LENGTH_LONG).show()
                }
            }
            button("Open notification settings", 8) {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                intent.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                startActivity(intent)
            }
        }

        col.card(16) {
            label("Color scheme", 18f, bold = true, topDp = 0)
            Schemes.all.forEachIndexed { index, s ->
                val name = (if (index == selected) "✓  " else "") + s.name
                button(name, 8, s.accent) {
                    Prefs.setScheme(ctx, index)
                    recreate()
                }
            }
        }

        col.card(16) {
            label("Appearance", 18f, bold = true, topDp = 0)
            val group = RadioGroup(ctx)
            val ids = List(3) { View.generateViewId() }
            listOf("Follow phone setting", "Light", "Dark").forEachIndexed { i, name ->
                group.addView(RadioButton(ctx).apply {
                    id = ids[i]
                    text = name
                    isChecked = Prefs.getDarkMode(ctx) == i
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
            label("Diagnostics", 18f, bold = true, topDp = 0)
            label(Prefs.getDiag(ctx), 13f)
        }
        return col
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun lp(topDp: Int) =
        LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(topDp) }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(20), dp(16), dp(20), dp(28))
    }

    private fun LinearLayout.label(
        t: String,
        size: Float,
        bold: Boolean = false,
        topDp: Int = 8,
        color: Int? = null,
        center: Boolean = false
    ) {
        val tv = TextView(this@MainActivity)
        tv.text = t
        tv.textSize = size
        if (bold) tv.setTypeface(tv.typeface, Typeface.BOLD)
        if (color != null) tv.setTextColor(color)
        if (center) tv.gravity = Gravity.CENTER
        addView(tv, lp(topDp))
    }

    private fun LinearLayout.button(
        t: String,
        topDp: Int = 12,
        tint: Int = scheme.accent,
        onClick: () -> Unit
    ) {
        val b = MaterialButton(this@MainActivity)
        b.text = t
        b.cornerRadius = dp(14)
        b.backgroundTintList = ColorStateList.valueOf(tint)
        b.setTextColor(Color.WHITE)
        b.setOnClickListener { onClick() }
        addView(b, lp(topDp))
    }

    private fun LinearLayout.toggle(t: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        val s = SwitchMaterial(this@MainActivity)
        s.text = t
        s.isChecked = checked
        s.setOnCheckedChangeListener { _, value -> onChange(value) }
        addView(s, lp(8))
    }

    private fun LinearLayout.card(topDp: Int = 12, build: LinearLayout.() -> Unit) {
        val c = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(0x18808080)
            }
        }
        c.build()
        addView(c, lp(topDp))
    }

    companion object {
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
