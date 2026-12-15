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
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.widget.OverScroller
import kotlin.math.abs

/** كيبورد مرسوم بالكامل على Canvas: بدون XML وبدون View لكل زر = خفيف جداً. */
class KeyboardView(ctx: Context, private val l: Listener) : View(ctx) {

    interface Listener {
        fun onText(s: String)
        fun onDelete()
        fun onEnter()
        fun onGif()
        fun onSettings()
        fun onClipboard()
    }

    class Key(val label: String, val code: Int = 0, val weight: Float = 1f) { val r = RectF() }
    class Row(val keys: List<Key>, val fill: Boolean, val hf: Float)

    companion object {
        const val SHIFT = -1; const val DEL = -2; const val ENTER = -3; const val SPACE = -4
        const val LANG = -5; const val EMOJI = -6; const val SYM = -7; const val ABC = -8
        const val GIF = -9; const val SETTINGS = -10; const val CLIP = -11
        const val CAT = -100   // أزرار تبويبات الإيموجي: CAT - رقم التصنيف
    }

    private val colors = Colors(ctx.isNight())
    private val rows = ArrayList<Row>()
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; color = colors.text
    }
    private val rect = RectF()
    private val gridRect = RectF()
    private val hd = Handler(Looper.getMainLooper())
    private val gap = ctx.dp(3).toFloat()
    private val radius = ctx.dp(7).toFloat()
    private val padTop = ctx.dp(4).toFloat()
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val scroller = OverScroller(ctx)

    var mode = 0          // 0 حروف، 1 رموز، 2 إيموجي
    var shift = 0         // 0 طافي، 1 حرف واحد، 2 caps lock
    private var langIdx = Prefs.lang(ctx).coerceIn(0, Layouts.all.size - 1)
    private val lang get() = Layouts.all[langIdx]

    private var pressed: Key? = null
    private var totalH = 0f
    private var lastShift = 0L

    // إيموجي: سكرول عمودي
    private var scrollY = 0f
    private var cellW = 1f
    private var cellH = 1f
    private var gridDrag = false
    private var moved = false
    private var downY = 0f
    private var lastY = 0f
    private var pressedCell = -1
    private var vt: VelocityTracker? = null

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
        val toolbar = Row(listOf(Key("GIF", GIF, 2f), Key("📋", CLIP, 1f), Key("⚙", SETTINGS, 1f)), true, 0.75f)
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
                try { Emoji.load(context) } catch (e: Exception) { }
                rows += Row(Emoji.tabs.mapIndexed { i, t -> Key(t, CAT - i) }, true, 0.75f)
                rows += Row(emptyList(), true, 3.2f)   // مكان الشبكة (تُرسم يدوياً)
                rows += Row(
                    listOf(Key("ABC", ABC, 2f), Key(lang.name, SPACE, 5f), Key("⌫", DEL, 2f)),
                    true, 0.8f
                )
            }
        }
    }

    private fun bottom(max: Float, first: Key) = Row(
        listOf(
            first, Key("🌐", LANG), Key("😊", EMOJI),
            Key(lang.name, SPACE, max - 6f),
            Key("."), Key("⏎", ENTER, 1.5f)
        ), true, 1f
    )

    private fun layoutKeys(w: Float) {
        val unit = context.dp(46) * Prefs.scale(context)
        val maxCols = lang.rows[0].size.toFloat()
        var y = padTop
        for (row in rows) {
            val h = unit * row.hf
            if (row.keys.isEmpty()) {
                gridRect.set(0f, y, w, y + h)
                y += h
                continue
            }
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
        val cols = Prefs.emojiCols(context)
        if (mode == 2) Emoji.layout(cols)
        cellW = w / cols
        cellH = unit * Prefs.emoji(context)
        scrollY = scrollY.coerceIn(0f, maxScroll())
    }

    private fun maxScroll(): Float {
        val totalRows = Emoji.cells.size / Emoji.cols
        return maxOf(0f, totalRows * cellH - gridRect.height())
    }

    private fun curCat(): Int {
        val y = scrollY + cellH * 0.5f
        var cur = 0
        for (i in Emoji.catStart.indices) if (Emoji.catStart[i] * cellH <= y) cur = i
        return cur
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        layoutKeys(w.toFloat())
        setMeasuredDimension(w, totalH.toInt())
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollY = scroller.currY.toFloat().coerceIn(0f, maxScroll())
            postInvalidateOnAnimation()
        }
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(colors.bg)
        val fs = Prefs.font(context)
        val cat = if (mode == 2) curCat() else -1
        for (row in rows) for (k in row.keys) {
            if (k.label.isEmpty()) continue
            rect.set(k.r.left + gap, k.r.top + gap, k.r.right - gap, k.r.bottom - gap)
            keyPaint.color = when {
                k === pressed -> colors.pressed
                k.code == SHIFT && shift > 0 -> colors.pressed
                k.code <= CAT && CAT - k.code == cat -> colors.pressed
                k.code != 0 && k.code != SPACE && k.code > CAT -> colors.special
                k.code <= CAT -> colors.bg
                else -> colors.key
            }
            c.drawRoundRect(rect, radius, radius, keyPaint)

            val label = when {
                k.code == SHIFT -> when (shift) { 0 -> "⇧"; 1 -> "⬆"; else -> "⇪" }
                k.code == 0 && mode == 0 && lang.hasCase && shift > 0 -> k.label.uppercase()
                else -> k.label
            }
            val small = k.code != 0 && k.label.length > 1 && k.label[0].code < 0x2000
            val base = if (small) 0.30f else 0.42f
            textPaint.textSize = minOf(rect.height() * base * fs, rect.height() * 0.8f)
            val fm = textPaint.fontMetrics
            c.drawText(label, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2, textPaint)
        }
        if (mode == 2) drawGrid(c)
    }

    private fun drawGrid(c: Canvas) {
        val cells = Emoji.cells
        c.save()
        c.clipRect(gridRect)
        textPaint.textSize = minOf(cellW, cellH) * 0.62f
        val fm = textPaint.fontMetrics
        val first = (scrollY / cellH).toInt()
        val last = ((scrollY + gridRect.height()) / cellH).toInt()
        for (r in first..last) for (col in 0 until Emoji.cols) {
            val i = r * Emoji.cols + col
            if (i >= cells.size) break
            val e = cells[i] ?: continue
            val top = gridRect.top + r * cellH - scrollY
            if (i == pressedCell) {
                rect.set(col * cellW + gap, top + gap, (col + 1) * cellW - gap, top + cellH - gap)
                keyPaint.color = colors.pressed
                c.drawRoundRect(rect, radius, radius, keyPaint)
            }
            c.drawText(e, col * cellW + cellW / 2, top + cellH / 2 - (fm.ascent + fm.descent) / 2, textPaint)
        }
        c.restore()
    }

    private fun hit(x: Float, y: Float): Key? {
        for (row in rows) for (k in row.keys)
            if (k.label.isNotEmpty() && k.r.contains(x, y)) return k
        return null
    }

    private fun cellAt(x: Float, y: Float): Int {
        val col = (x / cellW).toInt().coerceIn(0, Emoji.cols - 1)
        val row = ((y - gridRect.top + scrollY) / cellH).toInt()
        val i = row * Emoji.cols + col
        return if (i in Emoji.cells.indices && Emoji.cells[i] != null) i else -1
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        // ---- شبكة الإيموجي: سحب عمودي أو ضغط ----
        if (mode == 2 && (gridDrag || (e.actionMasked == MotionEvent.ACTION_DOWN && gridRect.contains(e.x, e.y)))) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    gridDrag = true; moved = false
                    downY = e.y; lastY = e.y
                    scroller.forceFinished(true)
                    vt?.recycle(); vt = VelocityTracker.obtain(); vt?.addMovement(e)
                    pressedCell = cellAt(e.x, e.y)
                    invalidate()
                }
                MotionEvent.ACTION_MOVE -> {
                    vt?.addMovement(e)
                    if (!moved && abs(e.y - downY) > slop) { moved = true; pressedCell = -1 }
                    if (moved) {
                        scrollY = (scrollY + (lastY - e.y)).coerceIn(0f, maxScroll())
                        lastY = e.y
                    }
                    invalidate()
                }
                MotionEvent.ACTION_UP -> {
                    vt?.addMovement(e)
                    if (!moved) {
                        val i = cellAt(e.x, e.y)
                        if (i >= 0) {
                            performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            Emoji.cells[i]?.let { l.onText(it) }
                        }
                    } else {
                        vt?.computeCurrentVelocity(1000)
                        scroller.fling(0, scrollY.toInt(), 0, -(vt?.yVelocity ?: 0f).toInt(), 0, 0, 0, maxScroll().toInt())
                        postInvalidateOnAnimation()
                    }
                    endGridDrag()
                }
                MotionEvent.ACTION_CANCEL -> endGridDrag()
            }
            return true
        }

        // ---- الأزرار العادية ----
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = hit(e.x, e.y)
                pressed?.let {
                    performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    if (it.code == DEL) { l.onDelete(); hd.postDelayed(repeat, 400) }
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val h = hit(e.x, e.y)
                if (pressed?.code != DEL && h !== pressed) { pressed = h; invalidate() }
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

    private fun endGridDrag() {
        gridDrag = false; pressedCell = -1
        vt?.recycle(); vt = null
        invalidate()
    }

    private fun jumpTo(cat: Int) {
        val target = (Emoji.catStart[cat] * cellH).coerceIn(0f, maxScroll())
        scroller.forceFinished(true)
        scroller.startScroll(0, scrollY.toInt(), 0, (target - scrollY).toInt(), 250)
        postInvalidateOnAnimation()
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
            SETTINGS -> l.onSettings()
            CLIP -> l.onClipboard()
            else -> if (k.code <= CAT) jumpTo(CAT - k.code)
        }
    }

    override fun onDetachedFromWindow() {
        hd.removeCallbacks(repeat)
        super.onDetachedFromWindow()
    }
}
