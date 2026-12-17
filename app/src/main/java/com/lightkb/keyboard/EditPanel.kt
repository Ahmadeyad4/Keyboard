package com.lightkb.keyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * لوحة تحرير النص: تحديد/نسخ/قص/لصق، أسهم، تراجع/إعادة، بداية/نهاية.
 * الأسهم: ضغطة مطوّلة تكرر الحركة.
 */
class EditPanel(
    ctx: Context,
    private val onBack: () -> Unit,
    private val onAction: (String) -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx)
    private val ui = Handler(Looper.getMainLooper())

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)
        val bar = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(chip("ABC") { onBack() }, LayoutParams(WRAP, MATCH))
        bar.addView(TextView(ctx).apply {
            text = "✏️ تحرير النص"; textSize = 16f; setTextColor(c.text)
        }, LayoutParams(0, WRAP, 1f))
        addView(bar, LayoutParams(MATCH, ctx.dp(44)))

        val grid = GridLayout(ctx).apply {
            columnCount = 4
            setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(8))
        }
        val items = listOf(
            "تحديد الكل" to "select_all", "نسخ" to "copy", "قص" to "cut", "لصق" to "paste",
            "↶ تراجع" to "undo", "↷ إعادة" to "redo", "تحديد كلمة" to "select_word", "مسح كلمة" to "delete_word",
            "⬆" to "up", "⬇" to "down", "⬅" to "left", "➡" to "right",
            "تحديد ⬅" to "sel_left", "تحديد ➡" to "sel_right", "البداية" to "home", "النهاية" to "end"
        )
        for ((label, action) in items) grid.addView(btn(label, action))
        addView(ScrollView(ctx).apply { addView(grid) }, LayoutParams(MATCH, 0, 1f))
    }

    private fun chip(t: String, f: () -> Unit) = TextView(context).apply {
        text = t; textSize = 16f; gravity = Gravity.CENTER; setTextColor(c.text)
        setPadding(context.dp(16), 0, context.dp(16), 0)
        setOnClickListener { f() }
    }

    private fun btn(label: String, action: String): TextView {
        val repeatable = action in setOf("up", "down", "left", "right", "sel_left", "sel_right")
        return TextView(context).apply {
            text = label; textSize = 15f; gravity = Gravity.CENTER; setTextColor(c.text)
            background = GradientDrawable().apply {
                setColor(c.key); cornerRadius = context.dp(10).toFloat()
            }
            val m = context.dp(4)
            layoutParams = GridLayout.LayoutParams().apply {
                width = 0; height = context.dp(56)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(m, m, m, m)
            }
            setOnClickListener { Feedback.tap(this); onAction(action) }
            if (repeatable) setOnLongClickListener {
                // ضغطة مطوّلة على السهم = 10 خطوات
                repeat(10) { onAction(action) }
                true
            }
        }
    }
}
