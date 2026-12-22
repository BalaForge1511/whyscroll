package com.whyscroll.app

import android.graphics.Typeface
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

object Style {
    fun apply(root: View) {
        fonts(root)
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val child = root.getChildAt(i)
                child.alpha = 0f
                child.translationY = 40f
                child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(i * 60L).setDuration(350L).start()
            }
        }
    }

    private fun fonts(v: View) {
        if (v is TextView) {
            val bold = v.typeface?.isBold == true
            v.typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        }
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) fonts(v.getChildAt(i))
        }
    }
}
