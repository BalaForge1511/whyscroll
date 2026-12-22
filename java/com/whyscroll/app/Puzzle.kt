package com.whyscroll.app

import android.app.Activity
import android.media.AudioManager
import android.media.ToneGenerator
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton

object Puzzle {
    private val tone by lazy { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90) }

    fun page(a: Activity): View {
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        val question = TextView(a).apply { textSize = 30f }
        val result = TextView(a).apply { textSize = 18f }
        val input = EditText(a).apply { inputType = InputType.TYPE_CLASS_NUMBER }
        var answer = 0
        fun next() {
            val x = (12..29).random()
            val y = (3..9).random()
            val z = (10..50).random()
            answer = x * y + z
            question.text = "$x × $y + $z = ?"
            input.setText("")
        }
        val check = MaterialButton(a).apply { text = "Check answer" }
        check.setOnClickListener {
            if (input.text.toString().toIntOrNull() == answer) {
                tone.startTone(ToneGenerator.TONE_PROP_ACK, 200)
                result.text = "Correct! Now close the reels."
                next()
            } else {
                tone.startTone(ToneGenerator.TONE_PROP_NACK, 300)
                result.text = "Not yet. Try again."
            }
        }
        box.addView(TextView(a).apply {
            text = "Solve this before you scroll"
            textSize = 18f
        })
        box.addView(question)
        box.addView(input)
        box.addView(check)
        box.addView(result)
        next()
        return box
    }
}
