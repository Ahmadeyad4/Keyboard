package com.lightkb.keyboard

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** لوحة الإعدادات داخل الكيبورد (تظهر مكان الكيبورد لما تضغط ⚙). */
class SettingsPanel(ctx: Context, onBack: () -> Unit) : LinearLayout(ctx) {
    init {
        val c = Colors(ctx.isNight())
        orientation = VERTICAL
        setBackgroundColor(c.bg)
        val bar = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(TextView(ctx).apply {
            text = "ABC"; textSize = 16f; gravity = Gravity.CENTER; setTextColor(c.text)
            setPadding(ctx.dp(16), 0, ctx.dp(16), 0)
            setOnClickListener { onBack() }
        }, LayoutParams(WRAP, MATCH))
        bar.addView(TextView(ctx).apply {
            text = "⚙ الإعدادات"; textSize = 16f; setTextColor(c.text)
        }, LayoutParams(0, WRAP, 1f))
        bar.addView(TextView(ctx).apply {
            text = "🔄 تحديث"; textSize = 14f; gravity = Gravity.CENTER; setTextColor(c.text)
            setPadding(ctx.dp(16), 0, ctx.dp(16), 0)
            setOnClickListener {
                ctx.startActivity(
                    Intent(ctx, SettingsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra("check", true)
                )
            }
        }, LayoutParams(WRAP, MATCH))
        addView(bar, LayoutParams(MATCH, ctx.dp(44)))
        addView(ScrollView(ctx).apply { addView(SizeSettingsView(ctx)) }, LayoutParams(MATCH, 0, 1f))
    }
}
