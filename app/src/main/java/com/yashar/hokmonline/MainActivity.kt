package com.yashar.hokmonline

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(20, 65, 48))
        }

        val title = TextView(this).apply {
            text = "حکم آنلاین"
            textSize = 32f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val subtitle = TextView(this).apply {
            text = "نسخه آزمایشی"
            textSize = 18f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }

        val playButton = Button(this).apply {
            text = "بازی دوستانه با بلوتوث"
        }

        val lockedButton = Button(this).apply {
            text = "بازی آنلاین - به‌زودی"
            isEnabled = false
        }

        layout.addView(title)
        layout.addView(subtitle)
        layout.addView(playButton)
        layout.addView(lockedButton)

        setContentView(layout)
    }
}
