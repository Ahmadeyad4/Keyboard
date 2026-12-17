package com.lightkb.keyboard

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class RowViews(val view: LinearLayout, val title: TextView, val sub: TextView)

/**
 * أدوات شكل القائمة (بطاقات مدوّرة + صفوف: العنوان يمين والعنوان الفرعي صغير بلون مميز تحته،
 * والمفتاح/السهم يسار + فواصل رفيعة). مشتركة بين لوحة الكيبورد وصفحة التطبيق.
 * compact: نسخة أصغر للوحة اللي داخل الكيبورد.
 */
class ListUi(private val ctx: Context, val c: Colors, private val compact: Boolean) {

    fun card() = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(c.card); cornerRadius = ctx.dp(if (compact) 14 else 20).toFloat()
        }
    }

    fun header(t: String) = TextView(ctx).apply {
        text = t; textSize = 13f; setTextColor(c.sub)
        setPadding(ctx.dp(8), ctx.dp(18), ctx.dp(8), ctx.dp(6))
    }

    private fun divider() = View(ctx).apply {
        setBackgroundColor(c.divider)
        layoutParams = LinearLayout.LayoutParams(MATCH, 1).apply {
            marginStart = ctx.dp(16); marginEnd = ctx.dp(16)
        }
    }

    /** يضيف صف للبطاقة (مع فاصل قبله)، و extra يجي مباشرة بعد الصف (مثل شريط الحجم المنسدل). */
    fun add(card: LinearLayout, row: View, extra: View? = null) {
        if (card.childCount > 0) card.addView(divider())
        card.addView(row)
        if (extra != null) card.addView(extra)
    }

    fun chevron() = TextView(ctx).apply { text = "‹"; textSize = 22f; setTextColor(c.sub) }

    fun switch(init: Boolean, set: (Boolean) -> Unit): Switch = Switch(ctx).apply {
        isChecked = init
        val st = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(st, intArrayOf(0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt()))
        val onCol = Prefs.switchOnColor(ctx).let { if (it == 0) c.settingsAccent else it }
        val offCol = Prefs.switchOffColor(ctx).let { if (it == 0) 0xFF9E9EA3.toInt() else it }
        trackTintList = ColorStateList(st, intArrayOf(onCol, offCol))
        setOnCheckedChangeListener { _, v -> set(v) }
    }

    fun row(
        title: String, sub: String?, trailing: View? = null,
        titleColor: Int = c.ui, onClick: (() -> Unit)? = null
    ): RowViews {
        val v = ctx.dp(if (compact) 6 else 10)
        val row = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = ctx.dp(if (compact) 48 else 64)
            setPadding(ctx.dp(16), v, ctx.dp(16), v)
            if (onClick != null) setOnClickListener { onClick() }
        }
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val t = TextView(ctx).apply {
            text = title; textSize = if (compact) 14f else 16f; setTextColor(titleColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val s = TextView(ctx).apply {
            text = sub ?: ""; textSize = if (compact) 11f else 12f; setTextColor(c.settingsAccent)
            visibility = if (sub == null) View.GONE else View.VISIBLE
        }
        col.addView(t); col.addView(s)
        row.addView(col, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (trailing != null) row.addView(trailing, LinearLayout.LayoutParams(WRAP, WRAP))
        return RowViews(row, t, s)
    }
}

/**
 * الإعدادات المشتركة: تُستخدم داخل الكيبورد (لوحة المسنن) وداخل صفحة التطبيق بنفس الكود.
 *
 * keyboardMode = true  (لوحة الكيبورد): نسخة مضغوطة بتبويبين «حجم» و«خيارات» (التبويبات tabSize/tabOpts
 *                        يضعها المستدعي بشريطه العلوي)، والمحتوى يتمرّر بارتفاع ثابت، وبدون معاينة لأن الكيبورد الحقيقي تحتها.
 * keyboardMode = false (صفحة التطبيق): معاينة ثم بطاقتين: «اللغة والكتابة» و«الحجم».
 * onChange(emoji): يُستدعى عند كل تغيير؛ emoji=true إذا المستخدم يعدّل حجم الإيموجي.
 */
class SettingsBody(
    ctx: Context,
    private val onChange: (emoji: Boolean) -> Unit = {},
    private val keyboardMode: Boolean = false
) : LinearLayout(ctx) {

    private val c = Colors(ctx)
    private val ui = ListUi(ctx, c, keyboardMode)
    private val sliders = ArrayList<SeekBar>()
    private val subs = ArrayList<TextView>()
    private val boxes = ArrayList<Pair<View, TextView>>()
    private val cardOpts = ui.card()
    private val cardSize = ui.card()
    private var scroll: ScrollView? = null
    private lateinit var langSub: TextView
    val tabSize = tabBtn("حجم")
    val tabOpts = tabBtn("خيارات")

    init {
        orientation = VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL   // الواجهة عربية: العنوان يمين والمفتاح يسار

        // ---- بطاقة «اللغة والكتابة» ----
        val lr = ui.row("تبديل اللغة", langText(), ui.chevron()) { cycleLang() }
        langSub = lr.sub
        ui.add(cardOpts, lr.view)

        val swNum = ui.switch(Prefs.numRow(ctx)) { Prefs.setNumRow(ctx, it); notifyChange(false) }
        ui.add(cardOpts, ui.row("صف الأرقام", "يظهر فوق الحروف", swNum) { swNum.toggle() }.view)

        val swDig = ui.switch(Prefs.arabicDigits(ctx)) { Prefs.setArabicDigits(ctx, it); notifyChange(false) }
        ui.add(cardOpts, ui.row("الأرقام العربية ١٢٣", "الضغط المطوّل على الرقم يعطي اللغة الثانية", swDig) { swDig.toggle() }.view)

        val swLp = ui.switch(Prefs.longPress(ctx)) { Prefs.setLongPress(ctx, it); notifyChange(false) }
        ui.add(cardOpts, ui.row("الضغط المطوّل على الحرف", "أ إ ة گ چ …", swLp) { swLp.toggle() }.view)

        if (keyboardMode) {
            val swVib = ui.switch(Prefs.vibrate(ctx)) { Prefs.setVibrate(ctx, it) }
            ui.add(cardOpts, ui.row("الاهتزاز", null, swVib) { swVib.toggle() }.view)
            val swSnd = ui.switch(Prefs.sound(ctx)) { Prefs.setSound(ctx, it) }
            ui.add(cardOpts, ui.row("صوت الضغط", null, swSnd) { swSnd.toggle() }.view)
            ui.add(cardOpts, ui.row("كل الإعدادات", "الثيمات والألوان وشريط الأدوات واللغات…", ui.chevron()) {
                ctx.startActivity(Intent(ctx, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.view)
        }

        // ---- بطاقة «الحجم» (اضغط الصف ينفتح شريطه) ----
        sizeRow("حجم الحروف", Prefs.font(ctx), false) { Prefs.setFont(ctx, it) }
        sizeRow("حجم الإيموجي", Prefs.emoji(ctx), true) { Prefs.setEmoji(ctx, it) }
        sizeRow("حجم الكيبورد", Prefs.scale(ctx), false) { Prefs.setScale(ctx, it) }
        ui.add(cardSize, ui.row("رجوع للافتراضي (100%)", null, null, c.accent) { resetSizes() }.view)

        if (keyboardMode) {
            val content = LinearLayout(ctx).apply {
                orientation = VERTICAL
                setPadding(ctx.dp(8), ctx.dp(2), ctx.dp(8), ctx.dp(8))
            }
            content.addView(cardOpts, LayoutParams(MATCH, WRAP))
            content.addView(cardSize, LayoutParams(MATCH, WRAP))
            val sv = ScrollView(ctx).apply { addView(content) }
            scroll = sv
            addView(sv, LayoutParams(MATCH, ctx.dp(168)))
            tabSize.setOnClickListener { selectTab(true) }
            tabOpts.setOnClickListener { selectTab(false) }
            selectTab(true)
        }
    }

    private fun notifyChange(emoji: Boolean) { onChange(emoji) }

    private fun langText() = when (Prefs.langMode(context)) {
        1 -> "سحب المسافة فقط"
        2 -> "زر 🌐 فقط"
        else -> "سحب المسافة + زر 🌐"
    }

    /** كل ضغطة تنتقل للخيار اللي بعده: الاثنين ← سحب المسافة فقط ← زر 🌐 فقط */
    private fun cycleLang() {
        Prefs.setLangMode(context, (Prefs.langMode(context) + 1) % 3)
        langSub.text = langText()
        notifyChange(false)
    }

    private fun tabBtn(t: String) = TextView(context).apply {
        text = t; textSize = 14f; gravity = Gravity.CENTER; setTextColor(c.text)
        setPadding(context.dp(14), 0, context.dp(14), 0)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(10).toFloat() }
    }

    fun selectTab(size: Boolean) {
        cardSize.visibility = if (size) View.VISIBLE else View.GONE
        cardOpts.visibility = if (size) View.GONE else View.VISIBLE
        (tabSize.background as GradientDrawable).setColor(if (size) c.pressed else c.key)
        (tabOpts.background as GradientDrawable).setColor(if (size) c.key else c.pressed)
        scroll?.scrollTo(0, 0)
    }

    private fun pct(v: Float) = "${Math.round(v * 100)}%"

    private fun sizeRow(title: String, init: Float, emoji: Boolean, set: (Float) -> Unit) {
        val chev = ui.chevron()
        lateinit var box: LinearLayout
        val r = ui.row(title, pct(init), chev) { toggleBox(box, chev, emoji) }
        subs.add(r.sub)
        box = sliderBox(init, emoji) { v -> set(v); r.sub.text = pct(v) }
        boxes.add(box to chev)
        ui.add(cardSize, r.view, box)
    }

    private fun toggleBox(box: View, chev: TextView, emoji: Boolean) {
        val show = box.visibility != View.VISIBLE
        boxes.forEach { it.first.visibility = View.GONE; it.second.text = "‹" }
        if (!show) return
        box.visibility = View.VISIBLE
        chev.text = "▾"
        notifyChange(emoji)   // يعرض حروف أو إيموجي حسب الشريط
        scroll?.postDelayed({
            val s = scroll ?: return@postDelayed
            s.smoothScrollTo(0, maxOf(0, cardSize.top + box.bottom - s.height + context.dp(8)))
        }, 60)
    }

    private fun resetSizes() {
        sliders.forEach { it.progress = 3 }   // 3 = 100%
        Prefs.setFont(context, 1f); Prefs.setEmoji(context, 1f); Prefs.setScale(context, 1f)
        subs.forEach { it.text = "100%" }
        notifyChange(false)
    }

    private fun btn(t: String) = TextView(context).apply {
        text = t; textSize = 20f; gravity = Gravity.CENTER; setTextColor(c.text)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(8).toFloat() }
        layoutParams = LinearLayout.LayoutParams(context.dp(40), context.dp(34))
    }

    private fun sliderBox(init: Float, emoji: Boolean, set: (Float) -> Unit): LinearLayout {
        val box = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR   // − يسار و + يمين دايماً
            setPadding(context.dp(16), 0, context.dp(16), context.dp(8))
            visibility = View.GONE
        }
        val sb = SeekBar(context).apply {
            max = 8
            progress = Math.round((init - 0.7f) * 10).coerceIn(0, 8)
        }
        sliders.add(sb)
        val minus = btn("−"); val plus = btn("+")
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                set((70 + 10 * p) / 100f)
                notifyChange(emoji)
            }
            override fun onStartTrackingTouch(s: SeekBar?) { notifyChange(emoji) }
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        minus.setOnClickListener { sb.progress = sb.progress - 1 }
        plus.setOnClickListener { sb.progress = sb.progress + 1 }
        box.addView(minus)
        box.addView(sb, LinearLayout.LayoutParams(0, WRAP, 1f))
        box.addView(plus)
        return box
    }
}
