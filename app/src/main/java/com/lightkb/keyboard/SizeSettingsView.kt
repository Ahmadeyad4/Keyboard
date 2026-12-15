package com.lightkb.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.roundToInt

/** معاينة حية: صفين من الأزرار بنفس الحجم الحقيقي ونفس حجم الخط. */
class PreviewView(ctx: Context) : View(ctx) {
    private val c = Colors(ctx.isNight())
    private val keyP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.key }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; color = c.text
    }
    private val rect = RectF()
    private val rows = listOf("qwertyuiop".map { it.toString() }, "ضصثقفغعهخح".map { it.toString() })

    fun refresh() { requestLayout(); invalidate() }
    private fun keyH() = context.dp(46) * Prefs.scale(context)

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w), (keyH() * rows.size + context.dp(8)).toInt())
    }

    override fun onDraw(cv: Canvas) {
        cv.drawColor(c.bg)
        val kh = keyH(); val gap = context.dp(3).toFloat(); val top = context.dp(4).toFloat()
        val kw = width / 10f; val fs = Prefs.font(context)
        for ((r, row) in rows.withIndex()) for ((i, s) in row.withIndex()) {
            rect.set(i * kw + gap, top + r * kh + gap, (i + 1) * kw - gap, top + (r + 1) * kh - gap)
            cv.drawRoundRect(rect, gap * 2.3f, gap * 2.3f, keyP)
            textP.textSize = minOf(rect.height() * 0.42f * fs, rect.height() * 0.8f)
            val fm = textP.fontMetrics
            cv.drawText(s, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2, textP)
        }
    }
}

/** شريطين (حجم الحروف + حجم الكيبورد) بأزرار − و + ومعاينة تتحدث مباشرة. */
class SizeSettingsView(ctx: Context, private val onChange: () -> Unit = {}) : LinearLayout(ctx) {
    private val c = Colors(ctx.isNight())
    private val preview = PreviewView(ctx)

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)
        setPadding(ctx.dp(12), ctx.dp(8), ctx.dp(12), ctx.dp(8))
        addView(control("حجم الحروف", Prefs.font(ctx)) { Prefs.setFont(ctx, it) })
        addView(control("حجم الكيبورد", Prefs.scale(ctx)) { Prefs.setScale(ctx, it) })
        addView(TextView(ctx).apply {
            text = "المعاينة"; setTextColor(c.text); textSize = 12f
            setPadding(0, ctx.dp(8), 0, ctx.dp(4))
        })
        addView(preview, LayoutParams(MATCH, WRAP))
    }

    private fun btn(t: String) = TextView(context).apply {
        text = t; textSize = 22f; gravity = Gravity.CENTER; setTextColor(c.text)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(8).toFloat() }
        layoutParams = LinearLayout.LayoutParams(context.dp(44), context.dp(40))
    }

    private fun control(title: String, init: Float, set: (Float) -> Unit): View {
        val box = LinearLayout(context).apply { orientation = VERTICAL; setPadding(0, 0, 0, context.dp(6)) }
        val label = TextView(context).apply { setTextColor(c.text); textSize = 14f }
        val sb = SeekBar(context).apply { max = 8 }
        val minus = btn("−"); val plus = btn("+")
        fun setLabel(v: Float) { label.text = "$title: ${(v * 100).roundToInt()}%" }
        sb.progress = ((init - 0.7f) * 10).roundToInt().coerceIn(0, 8)
        setLabel(init)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                val v = 0.7f + 0.1f * p
                set(v); setLabel(v); preview.refresh(); onChange()
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        minus.setOnClickListener { sb.progress = sb.progress - 1 }
        plus.setOnClickListener { sb.progress = sb.progress + 1 }
        val row = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(minus)
        row.addView(sb, LinearLayout.LayoutParams(0, WRAP, 1f))
        row.addView(plus)
        box.addView(label)
        box.addView(row)
        return box
    }
}
