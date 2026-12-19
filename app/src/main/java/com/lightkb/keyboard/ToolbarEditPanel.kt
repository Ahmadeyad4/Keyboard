package com.lightkb.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * لوحة «أدوات الشريط» (زر ⋯): اضغط أداة لإظهارها أو إخفائها.
 * ترتيب الأدوات يتغيّر مباشرة من الشريط: اضغط مطوّلاً ع أي أداة واسحبها لمكانها.
 */
class ToolbarEditPanel(private val ctx: Context, onBack: () -> Unit) : LinearLayout(ctx) {
    private val c = Colors(ctx)
    private val grid = LinearLayout(ctx).apply {
        orientation = VERTICAL
        setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(8))
    }

    /** دائرة بأيقونة؛ باهتة إذا الأداة مخفية */
    private inner class Bubble(val id: String, val on: Boolean) : View(ctx) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(cv: Canvas) {
            val d = minOf(width, height) * 0.92f
            p.color = c.special; p.alpha = if (on) 255 else 90
            cv.drawCircle(width / 2f, height / 2f, d / 2f, p)
            val col = if (on) c.text else (c.text and 0x00FFFFFF) or 0x66000000
            Icons.draw(cv, id, width / 2f, height / 2f, d * 0.56f, col, c.special)
        }
    }

    init {
        orientation = VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL
        setBackgroundColor(c.bg)
        val bar = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(IconView(ctx, "keyboard", c.text).apply {
            layoutParams = LayoutParams(ctx.dp(48), MATCH)
            setOnClickListener { onBack() }
        })
        bar.addView(View(ctx).apply { setBackgroundColor((c.text and 0x00FFFFFF) or 0x55000000) }, LayoutParams(ctx.dp(1), ctx.dp(18)))
        bar.addView(TextView(ctx).apply {
            text = "أدوات الشريط"; textSize = 17f; setTextColor(c.text)
            typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(10), 0, ctx.dp(6), 0)
        }, LayoutParams(0, MATCH, 1f))
        addView(bar, LayoutParams(MATCH, ctx.dp(46)))
        addView(TextView(ctx).apply {
            text = "اضغط على الأداة لإظهارها أو إخفائها.\nلتغيير مكانها: اضغط مطوّلاً عليها بالشريط واسحبها."
            textSize = 12.5f; setTextColor(c.sub); gravity = Gravity.CENTER
            setPadding(ctx.dp(12), ctx.dp(2), ctx.dp(12), ctx.dp(6))
        }, LayoutParams(MATCH, WRAP))
        addView(ScrollView(ctx).apply { addView(grid) }, LayoutParams(MATCH, 0, 1f))
    }

    fun refresh() {
        grid.removeAllViews()
        for (chunk in ToolbarItems.all.chunked(4)) {
            val row = LinearLayout(ctx)
            for (item in chunk) {
                val on = ToolbarItems.isOn(ctx, item.id)
                val cell = LinearLayout(ctx).apply {
                    orientation = VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, ctx.dp(4), 0, ctx.dp(4))
                    setOnClickListener { ToolbarItems.setOn(ctx, item.id, !on); refresh() }
                }
                cell.addView(Bubble(item.id, on), LayoutParams(ctx.dp(52), ctx.dp(52)))
                cell.addView(TextView(ctx).apply {
                    text = item.name; textSize = 11.5f; gravity = Gravity.CENTER
                    setTextColor(if (on) c.text else c.sub); maxLines = 1
                    setPadding(0, ctx.dp(3), 0, 0)
                }, LayoutParams(MATCH, WRAP))
                row.addView(cell, LayoutParams(0, WRAP, 1f))
            }
            repeat(4 - chunk.size) { row.addView(View(ctx), LayoutParams(0, 1, 1f)) }
            grid.addView(row, LayoutParams(MATCH, WRAP))
        }
    }
}
