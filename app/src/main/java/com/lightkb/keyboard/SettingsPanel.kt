package com.lightkb.keyboard

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

/**
 * لوحة الإعدادات: تظهر فوق الكيبورد الحقيقي (الكيبورد يبقى ظاهر وينعدل مباشرة = هذي المعاينة).
 * تبويبان: «حجم» (ثلاث أشرطة + رجوع للافتراضي) و«خيارات» (مفاتيح تشغيل وإيقاف).
 * onBack: رجوع للكتابة.
 * onPreview(true): اعرض شبكة الإيموجي، false: اعرض الحروف.
 */
class SettingsPanel(
    ctx: Context,
    onBack: () -> Unit,
    private val onPreview: (emoji: Boolean) -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx.isNight())
    private val sliders = ArrayList<SeekBar>()
    private val sizePage = LinearLayout(ctx).apply { orientation = VERTICAL }
    private val optPage = LinearLayout(ctx).apply { orientation = VERTICAL; visibility = View.GONE }
    private val tabSize = tabBtn("حجم")
    private val tabOpts = tabBtn("خيارات")

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)

        // ---- الشريط العلوي: رجوع للكتابة + التبويبات + تحديث ----
        val bar = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(4))
        }
        bar.addView(TextView(ctx).apply {
            text = "✓ رجوع للكتابة"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(c.text)
            setPadding(ctx.dp(14), 0, ctx.dp(14), 0)
            background = GradientDrawable().apply {
                setColor(c.pressed); cornerRadius = ctx.dp(10).toFloat()
            }
            setOnClickListener { onBack() }
        }, LayoutParams(WRAP, MATCH))
        bar.addView(View(ctx), LayoutParams(0, 1, 1f))
        bar.addView(tabSize, LayoutParams(WRAP, MATCH))
        bar.addView(tabOpts, LayoutParams(WRAP, MATCH).apply { marginStart = ctx.dp(6) })
        bar.addView(TextView(ctx).apply {
            text = "🔄"; textSize = 16f; gravity = Gravity.CENTER; setTextColor(c.text)
            setPadding(ctx.dp(10), 0, ctx.dp(6), 0)
            setOnClickListener {
                ctx.startActivity(
                    Intent(ctx, SettingsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra("check", true)
                )
            }
        }, LayoutParams(WRAP, MATCH))
        addView(bar, LayoutParams(MATCH, ctx.dp(48)))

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

        // ارتفاع ثابت للتبويبين حتى ما تقفز اللوحة وانت تبدّل
        val pages = FrameLayout(ctx).apply {
            addView(sizePage, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(optPage, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        addView(pages, LayoutParams(MATCH, ctx.dp(160)))

        tabSize.setOnClickListener { selectTab(true) }
        tabOpts.setOnClickListener { selectTab(false) }
        selectTab(true)
    }

    private fun tabBtn(t: String) = TextView(context).apply {
        text = t; textSize = 14f; gravity = Gravity.CENTER; setTextColor(c.text)
        setPadding(context.dp(12), 0, context.dp(12), 0)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(10).toFloat() }
    }

    private fun selectTab(size: Boolean) {
        sizePage.visibility = if (size) View.VISIBLE else View.GONE
        optPage.visibility = if (size) View.GONE else View.VISIBLE
        (tabSize.background as GradientDrawable).setColor(if (size) c.pressed else c.key)
        (tabOpts.background as GradientDrawable).setColor(if (size) c.key else c.pressed)
    }

    private fun resetSizes() {
        sliders.forEach { it.progress = 3 }   // 3 = 100%
        Prefs.setFont(context, 1f); Prefs.setEmoji(context, 1f); Prefs.setScale(context, 1f)
        onPreview(false)
    }

    private fun btn(t: String) = TextView(context).apply {
        text = t; textSize = 20f; gravity = Gravity.CENTER; setTextColor(c.text)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(8).toFloat() }
        layoutParams = LayoutParams(context.dp(40), context.dp(34))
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
                onPreview(emoji)
            }
            override fun onStartTrackingTouch(s: SeekBar?) { onPreview(emoji) }
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        minus.setOnClickListener { sb.progress = sb.progress - 1 }
        plus.setOnClickListener { sb.progress = sb.progress + 1 }
        row.addView(label, LayoutParams(context.dp(92), WRAP))
        row.addView(minus)
        row.addView(sb, LayoutParams(0, WRAP, 1f))
        row.addView(plus)
        return row.also { it.layoutParams = LayoutParams(MATCH, context.dp(40)) }
    }

    private fun toggle(title: String, init: Boolean, set: (Boolean) -> Unit): View =
        Switch(context).apply {
            text = title; textSize = 14f; setTextColor(c.text)
            setPadding(context.dp(12), 0, context.dp(12), 0)
            isChecked = init
            setOnCheckedChangeListener { _, v -> set(v); onPreview(false) }
            layoutParams = LayoutParams(MATCH, context.dp(46))
        }
}
