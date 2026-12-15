package com.lightkb.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/** كيبورد مرسوم بالكامل على Canvas: بدون XML وبدون View لكل زر = خفيف جداً. */
class KeyboardView(ctx: Context, private val l: Listener) : View(ctx) {

    interface Listener {
        fun onText(s: String)
        fun onDelete()
        fun onEnter()
        fun onGif()
    }

    class Key(val label: String, val code: Int = 0, val weight: Float = 1f) { val r = RectF() }
    class Row(val keys: List<Key>, val fill: Boolean, val hf: Float)

    companion object {
        const val SHIFT = -1; const val DEL = -2; const val ENTER = -3; const val SPACE = -4
        const val LANG = -5; const val EMOJI = -6; const val SYM = -7; const val ABC = -8
        const val GIF = -9; const val BIG = -10; const val SMALL = -11
        const val PREV = -12; const val NEXT = -13; const val NOOP = -20
    }

    private val colors = Colors(ctx.isNight())
    private val rows = ArrayList<Row>()
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; color = colors.text
    }
    private val rect = RectF()
    private val hd = Handler(Looper.getMainLooper())
    private val gap = ctx.dp(3).toFloat()
    private val radius = ctx.dp(7).toFloat()
    private val padTop = ctx.dp(4).toFloat()

    var mode = 0          // 0 حروف، 1 رموز، 2 إيموجي
    var shift = 0         // 0 طافي، 1 حرف واحد، 2 caps lock
    private var page = 0
    private var langIdx = Prefs.lang(ctx).coerceIn(0, Layouts.all.size - 1)
    private val lang get() = Layouts.all[langIdx]
    private val pages get() = (Emoji.all.size + 31) / 32

    private var pressed: Key? = null
    private var totalH = 0f
    private var downX = 0f
    private var swiped = false
    private var lastShift = 0L

    private val repeat = object : Runnable {
        override fun run() { l.onDelete(); hd.postDelayed(this, 45) }
    }

    init { build() }

    fun startInput(newMode: Int, capitalize: Boolean) {
        mode = newMode
        shift = if (capitalize && lang.hasCase) 1 else 0
        rebuild()
    }

    fun rebuild() {
        build()
        if (width > 0) layoutKeys(width.toFloat())
        requestLayout()
        invalidate()
    }

    private fun build() {
        rows.clear()
        val max = lang.rows[0].size.toFloat()
        val toolbar = Row(listOf(Key("GIF", GIF), Key("A−", SMALL), Key("A+", BIG)), true, 0.75f)
        when (mode) {
            0 -> {
                rows += toolbar
                rows += Row(lang.rows[0].map { Key(it) }, true, 1f)
                rows += Row(lang.rows[1].map { Key(it) }, false, 1f)
                val r3 = lang.rows[2].map { Key(it) }
                val extra = max - r3.size
                val k3 = ArrayList<Key>()
                if (lang.hasCase) {
                    k3.add(Key("⇧", SHIFT, extra / 2)); k3.addAll(r3); k3.add(Key("⌫", DEL, extra / 2))
                } else {
                    k3.addAll(r3); k3.add(Key("⌫", DEL, extra))
                }
                rows += Row(k3, true, 1f)
                rows += bottom(max, Key("?123", SYM, 1.5f))
            }
            1 -> {
                rows += toolbar
                rows += Row("1234567890".map { Key(it.toString()) }, true, 1f)
                rows += Row("@#$%&-+()/".map { Key(it.toString()) }, true, 1f)
                rows += Row("*\"':;!?،؟".map { Key(it.toString()) } + Key("⌫", DEL), true, 1f)
                rows += bottom(10f, Key("ABC", ABC, 1.5f))
            }
            else -> {
                page = page.coerceIn(0, pages - 1)
                val all = Emoji.all
                for (r in 0 until 4) {
                    val ks = ArrayList<Key>()
                    for (c in 0 until 8) {
                        val i = page * 32 + r * 8 + c
                        ks.add(if (i < all.size) Key(all[i]) else Key("", NOOP))
                    }
                    rows += Row(ks, true, 1f)
                }
                rows += Row(
                    listOf(
                        Key("ABC", ABC, 1.5f), Key("◀", PREV), Key("${page + 1}/$pages", NOOP, 1.5f),
                        Key("▶", NEXT), Key("⌫", DEL, 1.5f)
                    ), true, 1f
                )
            }
        }
    }

    private fun bottom(max: Float, first: Key) = Row(
        listOf(
            first, Key("🌐", LANG), Key("😊", EMOJI),
            Key(lang.name, SPACE, max - 6f),
            Key(if (lang.hasCase) "." else "،"), Key("⏎", ENTER, 1.5f)
        ), true, 1f
    )

    private fun layoutKeys(w: Float) {
        val unit = context.dp(46) * Prefs.scale(context)
        val maxCols = lang.rows[0].size.toFloat()
        var y = padTop
        for (row in rows) {
            val h = unit * row.hf
            val sum = row.keys.sumOf { it.weight.toDouble() }.toFloat()
            val uw = if (row.fill) w / sum else w / maxCols
            var x = if (row.fill) 0f else (w - sum * uw) / 2
            for (k in row.keys) {
                k.r.set(x, y, x + k.weight * uw, y + h)
                x += k.weight * uw
            }
            y += h
        }
        totalH = y + padTop
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        layoutKeys(w.toFloat())
        setMeasuredDimension(w, totalH.toInt())
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(colors.bg)
        for (row in rows) for (k in row.keys) {
            if (k.label.isEmpty()) continue
            rect.set(k.r.left + gap, k.r.top + gap, k.r.right - gap, k.r.bottom - gap)
            keyPaint.color = when {
                k === pressed -> colors.pressed
                k.code == SHIFT && shift > 0 -> colors.pressed
                k.code != 0 && k.code != SPACE -> colors.special
                else -> colors.key
            }
            c.drawRoundRect(rect, radius, radius, keyPaint)

            val label = when {
                k.code == SHIFT -> when (shift) { 0 -> "⇧"; 1 -> "⬆"; else -> "⇪" }
                k.code == 0 && mode == 0 && lang.hasCase && shift > 0 -> k.label.uppercase()
                else -> k.label
            }
            textPaint.textSize = rect.height() * if (k.code != 0 && k.label.length > 1) 0.30f else 0.42f
            val fm = textPaint.fontMetrics
            c.drawText(label, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2, textPaint)
        }
    }

    private fun hit(x: Float, y: Float): Key? {
        for (row in rows) for (k in row.keys)
            if (k.code != NOOP && k.label.isNotEmpty() && k.r.contains(x, y)) return k
        return null
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.x; swiped = false
                pressed = hit(e.x, e.y)
                pressed?.let {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (it.code == DEL) { l.onDelete(); hd.postDelayed(repeat, 400) }
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (mode == 2 && abs(e.x - downX) > context.dp(70)) {
                    hd.removeCallbacks(repeat)
                    pressed = null; swiped = true
                    changePage(if (e.x > downX) -1 else 1)
                    downX = e.x
                } else if (!swiped) {
                    val h = hit(e.x, e.y)
                    if (pressed?.code != DEL && h !== pressed) { pressed = h; invalidate() }
                }
            }
            MotionEvent.ACTION_UP -> {
                hd.removeCallbacks(repeat)
                val k = pressed
                pressed = null
                if (k != null && k.code != DEL) fire(k)
                invalidate()
            }
            MotionEvent.ACTION_CANCEL -> {
                hd.removeCallbacks(repeat); pressed = null; invalidate()
            }
        }
        return true
    }

    private fun changePage(d: Int) {
        page = (page + d + pages) % pages
        rebuild()
    }

    private fun fire(k: Key) {
        when (k.code) {
            0 -> {
                val t = if (mode == 0 && lang.hasCase && shift > 0) k.label.uppercase() else k.label
                l.onText(t)
                if (shift == 1) { shift = 0; invalidate() }
            }
            SPACE -> l.onText(" ")
            ENTER -> l.onEnter()
            SHIFT -> {
                val now = SystemClock.uptimeMillis()
                shift = when (shift) {
                    0 -> 1
                    1 -> if (now - lastShift < 400) 2 else 0
                    else -> 0
                }
                lastShift = now
                invalidate()
            }
            LANG -> {
                langIdx = (langIdx + 1) % Layouts.all.size
                Prefs.setLang(context, langIdx)
                shift = 0; rebuild()
            }
            SYM -> { mode = 1; rebuild() }
            ABC -> { mode = 0; rebuild() }
            EMOJI -> { mode = 2; rebuild() }
            GIF -> l.onGif()
            BIG -> { Prefs.setScale(context, Prefs.scale(context) + 0.1f); rebuild() }
            SMALL -> { Prefs.setScale(context, Prefs.scale(context) - 0.1f); rebuild() }
            PREV -> changePage(-1)
            NEXT -> changePage(1)
        }
    }

    override fun onDetachedFromWindow() {
        hd.removeCallbacks(repeat)
        super.onDetachedFromWindow()
    }
}
