package com.lightkb.keyboard

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.roundToInt

class SettingsActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val pad = dp(16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }

        root.addView(TextView(this).apply { text = getString(R.string.app_name); textSize = 26f })
        root.addView(btn("1) تفعيل الكيبورد") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        root.addView(btn("2) اختيار الكيبورد") {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        })

        val label = TextView(this).apply { setPadding(0, pad, 0, 0) }
        val sb = SeekBar(this).apply { max = 8 }
        fun show(s: Float) { label.text = "حجم الكيبورد: ${(s * 100).roundToInt()}%" }
        sb.progress = ((Prefs.scale(this) - 0.7f) * 10).roundToInt().coerceIn(0, 8)
        show(Prefs.scale(this))
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                val v = 0.7f + p * 0.1f
                Prefs.setScale(this@SettingsActivity, v)
                show(v)
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        root.addView(label)
        root.addView(sb)
        root.addView(EditText(this).apply { hint = "جرّب الكيبورد هنا" })
        setContentView(root)
    }
}
