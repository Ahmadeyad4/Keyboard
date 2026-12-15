package com.lightkb.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/** معاينة مرسومة (تُستخدم بصفحة التطبيق): صف أرقام اختياري + صف حروف + الصف السفلي + صف إيموجي، بنفس الأحجام الحقيقية. */
class PreviewView(ctx: Context) : View(ctx) {
    private class K(val label: String, val w: Float = 1f, val special: Boolean = false, val hint: String? = null)

    private val c = Colors(ctx.isNight())
    private val keyP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.key }
    private val specP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.special }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; color = c.text
    }
    private val hintP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        color = (c.text and 0x00FFFFFF) or (0x99 shl 24)
    }
    private val rect = RectF()
    // حروف اختيرت لأن لكل واحد منها حرف بديل يظهر تحته
    private val letters = "اويهكجبفقر".map { it.toString() }
    private val sample = listOf("😀", "🐶", "🍔", "🚗", "⚽", "🏁", "🇮🇶", "❤️", "👍", "🔥", "🎉")

    fun refresh() { requestLayout(); invalidate() }
    private fun unit() = context.dp(46) * Prefs.scale(context)
    private fun emojiH() = unit() * Prefs.emoji(context)
    private fun numH() = if (Prefs.numRow(context)) unit() * 0.85f else 0f

    override fun onMeasure(w: Int, h: Int) {
        val total = context.dp(4) + numH() + unit() * 2 + emojiH() + context.dp(8)
        setMeasuredDimension(MeasureSpec.getSize(w), total.toInt())
    }

    private fun drawRow(cv: Canvas, y: Float, h: Float, keys: List<K>, gap: Float) {
        val fs = Prefs.font(context)
        val sum = keys.sumOf { it.w.toDouble() }.toFloat()
        val uw = width / sum
        var x = 0f
        for (k in keys) {
            rect.set(x + gap, y + gap, x + k.w * uw - gap, y + h - gap)
            cv.drawRoundRect(rect, gap * 2.3f, gap * 2.3f, if (k.special) specP else keyP)
            val small = k.special || k.label.length > 1
            textP.textSize = minOf(rect.height() * (if (small) 0.30f else 0.42f) * fs, rect.height() * 0.8f)
            val fm = textP.fontMetrics
            val dy = if (k.hint != null) rect.height() * 0.09f else 0f
            cv.drawText(k.label, rect.centerX(), rect.centerY() - dy - (fm.ascent + fm.descent) / 2, textP)
            if (k.hint != null) {
                hintP.textSize = minOf(rect.height() * 0.23f * fs, rect.height() * 0.3f)
                val hm = hintP.fontMetrics
                cv.drawText(k.hint, rect.centerX(), rect.bottom - rect.height() * 0.07f - hm.descent, hintP)
            }
            x += k.w * uw
        }
    }

    override fun onDraw(cv: Canvas) {
        cv.drawColor(c.bg)
        val gap = context.dp(3).toFloat()
        val u = unit()
        var y = context.dp(4).toFloat()

        if (Prefs.numRow(context)) {
            drawRow(cv, y, u * 0.85f, "1234567890".map { K(it.toString()) }, gap)
            y += u * 0.85f
        }

        val showHints = Prefs.longPress(context)
        val alts = Layouts.all.getOrNull(1)?.alts ?: emptyMap()
        drawRow(cv, y, u, letters.map { l -> K(l, hint = if (showHints) alts[l]?.take(1) else null) }, gap)
        y += u

        // الصف السفلي يتبع خيار تبديل اللغة (زر 🌐 يختفي إذا سحب المسافة فقط)
        val mode = Prefs.langMode(context)
        val name = Layouts.all[Prefs.lang(context).coerceIn(0, Layouts.all.size - 1)].name
        val label = if (mode != 2) "‹  $name  ›" else name
        val keys = ArrayList<K>()
        keys += K("?123", 1.5f, true)
        if (mode != 1) keys += K("🌐", 1f, true)
        keys += K("😊", 1f, true)
        keys += K(label, if (mode != 1) 4f else 5f)
        keys += K(".")
        keys += K("⏎", 1.5f, true)
        drawRow(cv, y, u, keys, gap)
        y += u + gap

        // صف إيموجي
        val cols = Prefs.emojiCols(context)
        val cw = width / cols.toFloat(); val ch = emojiH()
        textP.textSize = minOf(cw, ch) * 0.62f
        val fm = textP.fontMetrics
        for (i in 0 until minOf(cols, sample.size)) {
            cv.drawText(sample[i], i * cw + cw / 2, y + ch / 2 - (fm.ascent + fm.descent) / 2, textP)
        }
    }
}

/**
 * الإعدادات المشتركة: تُستخدم داخل الكيبورد (لوحة المسنن) وداخل صفحة التطبيق بنفس الكود.
 * تبويبان: «حجم» و«خيارات». (الاسم قديم، صار يشمل كل الإعدادات.)
 *
 * tabsInside: التبويبات داخل الواجهة (التطبيق) أو يضعها المستدعي بمكان ثاني (لوحة الكيبورد: بالشريط العلوي).
 * pagesHeight: ارتفاع ثابت للتبويبين حتى ما تقفز اللوحة (WRAP = حسب المحتوى).
 * withPreview: معاينة مرسومة (بالكيبورد ما نحتاجها لأن الكيبورد الحقيقي تحت اللوحة هو المعاينة).
 * onChange(emoji): يُستدعى عند كل تغيير؛ emoji=true إذا المستخدم يعدّل حجم الإيموجي.
 */
class SizeSettingsView(
    ctx: Context,
    private val onChange: (emoji: Boolean) -> Unit = {},
    tabsInside: Boolean = true,
    pagesHeight: Int = WRAP,
    withPreview: Boolean = true
) : LinearLayout(ctx) {

    private val c = Colors(ctx.isNight())
    private val rowH = if (tabsInside) ctx.dp(48) else ctx.dp(40)
    private val sliders = ArrayList<SeekBar>()
    private val langBtns = ArrayList<Pair<TextView, Int>>()
    private val preview = if (withPreview) PreviewView(ctx) else null
    private val sizePage = LinearLayout(ctx).apply { orientation = VERTICAL }
    private val optPage = LinearLayout(ctx).apply { orientation = VERTICAL; visibility = View.GONE }
    val tabSize = tabBtn("حجم")
    val tabOpts = tabBtn("خيارات")

    init {
        orientation = VERTICAL

        if (tabsInside) {
            val row = LinearLayout(ctx).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(ctx.dp(8), ctx.dp(8), ctx.dp(8), ctx.dp(4))
            }
            row.addView(tabSize, LayoutParams(WRAP, ctx.dp(38)))
            row.addView(tabOpts, LayoutParams(WRAP, ctx.dp(38)).apply { marginStart = ctx.dp(6) })
            addView(row)
        }

        if (preview != null) {
            addView(TextView(ctx).apply {
                text = "المعاينة"; textSize = 12f; setTextColor(c.text)
                setPadding(ctx.dp(12), ctx.dp(4), ctx.dp(12), ctx.dp(2))
            })
            addView(preview, LayoutParams(MATCH, WRAP))
        }

        // ---- تبويب «حجم» ----
        sizePage.addView(control("حجم الحروف", Prefs.font(ctx), false) { Prefs.setFont(ctx, it) })
        sizePage.addView(control("حجم الإيموجي", Prefs.emoji(ctx), true) { Prefs.setEmoji(ctx, it) })
        sizePage.addView(control("حجم الكيبورد", Prefs.scale(ctx), false) { Prefs.setScale(ctx, it) })
        sizePage.addView(TextView(ctx).apply {
            text = "↺ رجوع للافتراضي (100%)"
            textSize = 13f; gravity = Gravity.CENTER; setTextColor(c.text)
            setPadding(ctx.dp(16), 0, ctx.dp(16), 0)
            background = GradientDrawable().apply { setColor(c.key); cornerRadius = ctx.dp(8).toFloat() }
            setOnClickListener { resetSizes() }
        }, LayoutParams(WRAP, ctx.dp(34)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = ctx.dp(2) })

        // ---- تبويب «خيارات» ----
        optPage.addView(toggle("صف الأرقام فوق الحروف", Prefs.numRow(ctx)) { Prefs.setNumRow(ctx, it) })
        optPage.addView(toggle("الضغط المطوّل على الحرف (أ إ ة گ چ …)", Prefs.longPress(ctx)) { Prefs.setLongPress(ctx, it) })
        optPage.addView(langRow())

        val pages = FrameLayout(ctx).apply {
            val h = if (pagesHeight == WRAP) WRAP else MATCH
            addView(sizePage, FrameLayout.LayoutParams(MATCH, h))
            addView(optPage, FrameLayout.LayoutParams(MATCH, h))
        }
        addView(pages, LayoutParams(MATCH, pagesHeight))

        tabSize.setOnClickListener { selectTab(true) }
        tabOpts.setOnClickListener { selectTab(false) }
        selectTab(true)
    }

    private fun notifyChange(emoji: Boolean) { preview?.refresh(); onChange(emoji) }

    private fun tabBtn(t: String) = TextView(context).apply {
        text = t; textSize = 14f; gravity = Gravity.CENTER; setTextColor(c.text)
        setPadding(context.dp(14), 0, context.dp(14), 0)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(10).toFloat() }
    }

    fun selectTab(size: Boolean) {
        sizePage.visibility = if (size) View.VISIBLE else View.GONE
        optPage.visibility = if (size) View.GONE else View.VISIBLE
        (tabSize.background as GradientDrawable).setColor(if (size) c.pressed else c.key)
        (tabOpts.background as GradientDrawable).setColor(if (size) c.key else c.pressed)
    }

    private fun resetSizes() {
        sliders.forEach { it.progress = 3 }   // 3 = 100%
        Prefs.setFont(context, 1f); Prefs.setEmoji(context, 1f); Prefs.setScale(context, 1f)
        notifyChange(false)
    }

    private fun btn(t: String) = TextView(context).apply {
        text = t; textSize = 20f; gravity = Gravity.CENTER; setTextColor(c.text)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(8).toFloat() }
        layoutParams = LinearLayout.LayoutParams(context.dp(40), context.dp(34))
    }

    private fun control(title: String, init: Float, emoji: Boolean, set: (Float) -> Unit): View {
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(10), 0, context.dp(10), 0)
        }
        val label = TextView(context).apply { setTextColor(c.text); textSize = 12f }
        val sb = SeekBar(context).apply { max = 8 }
        sliders.add(sb)
        val minus = btn("−"); val plus = btn("+")
        fun setLabel(v: Float) { label.text = "$title\n${Math.round(v * 100)}%" }
        sb.progress = Math.round((init - 0.7f) * 10).coerceIn(0, 8)
        setLabel(init)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                val v = (70 + 10 * p) / 100f
                set(v); setLabel(v)
                notifyChange(emoji)
            }
            override fun onStartTrackingTouch(s: SeekBar?) { notifyChange(emoji) }
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        minus.setOnClickListener { sb.progress = sb.progress - 1 }
        plus.setOnClickListener { sb.progress = sb.progress + 1 }
        row.addView(label, LayoutParams(context.dp(92), WRAP))
        row.addView(minus)
        row.addView(sb, LayoutParams(0, WRAP, 1f))
        row.addView(plus)
        return row.also { it.layoutParams = LinearLayout.LayoutParams(MATCH, rowH) }
    }

    private fun toggle(title: String, init: Boolean, set: (Boolean) -> Unit): View =
        Switch(context).apply {
            text = title; textSize = 14f; setTextColor(c.text)
            setPadding(context.dp(12), 0, context.dp(12), 0)
            isChecked = init
            setOnCheckedChangeListener { _, v -> set(v); notifyChange(false) }
            layoutParams = LinearLayout.LayoutParams(MATCH, rowH + context.dp(6))
        }

    /** تبديل اللغة: سحب المسافة / زر 🌐 / الاثنين */
    private fun langRow(): View {
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(12), 0, context.dp(12), 0)
            layoutParams = LinearLayout.LayoutParams(MATCH, rowH)
        }
        row.addView(TextView(context).apply {
            text = "تبديل اللغة"; textSize = 14f; setTextColor(c.text)
        }, LayoutParams(WRAP, WRAP).apply { marginEnd = context.dp(6) })
        for ((label, mode) in listOf("سحب المسافة" to 1, "زر 🌐" to 2, "الاثنين" to 0)) {
            val b = TextView(context).apply {
                text = label; textSize = 12f; gravity = Gravity.CENTER; maxLines = 1; setTextColor(c.text)
                setPadding(context.dp(4), 0, context.dp(4), 0)
                background = GradientDrawable().apply { cornerRadius = context.dp(8).toFloat() }
                setOnClickListener { Prefs.setLangMode(context, mode); paintLang(); notifyChange(false) }
            }
            langBtns.add(b to mode)
            row.addView(b, LayoutParams(0, context.dp(34), 1f).apply { marginStart = context.dp(3) })
        }
        paintLang()
        return row
    }

    private fun paintLang() {
        val cur = Prefs.langMode(context)
        for ((b, m) in langBtns) (b.background as GradientDrawable).setColor(if (m == cur) c.pressed else c.key)
    }
}
