package com.lightkb.keyboard

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import kotlin.math.roundToInt

/**
 * لوحة الإعدادات: تظهر فوق الكيبورد الحقيقي (الكيبورد يبقى ظاهر وينعدل مباشرة = هذي المعاينة).
 * onBack: رجوع للكتابة.
 * onPreview(true): اعرض شبكة الإيموجي (لأن المستخدم يعدّل حجم الإيموجي)، false: اعرض الحروف.
 */
class SettingsPanel(
    ctx: Context,
    onBack: () -> Unit,
    private val onPreview: (emoji: Boolean) -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx.isNight())

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)

        // ---- الشريط العلوي: زر رجوع واضح + عنوان + تحديث ----
        val bar = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(4))
        }
        bar.addView(TextView(ctx).apply {
            text = "✓ تم، رجوع للكتابة"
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
        bar.addView(TextView(ctx).apply {
            text = "🔄 تحديث"; textSize = 13f; gravity = Gravity.CENTER; setTextColor(c.text)
            setPadding(ctx.dp(12), 0, ctx.dp(12), 0)
            setOnClickListener {
                ctx.startActivity(
                    Intent(ctx, SettingsActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        .putExtra("check", true)
                )
            }
        }, LayoutParams(WRAP, MATCH))
        addView(bar, LayoutParams(MATCH, ctx.dp(48)))

        // ---- ثلاث أشرطة مضغوطة (الكيبورد تحت = المعاينة الحقيقية) ----
        addView(control("حجم الحروف", Prefs.font(ctx), false) { Prefs.setFont(ctx, it) })
        addView(control("حجم الإيموجي", Prefs.emoji(ctx), true) { Prefs.setEmoji(ctx, it) })
        addView(control("حجم الكيبورد", Prefs.scale(ctx), false) { Prefs.setScale(ctx, it) })
    }

    private fun btn(t: String) = TextView(context).apply {
        text = t; textSize = 20f; gravity = Gravity.CENTER; setTextColor(c.text)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(8).toFloat() }
        layoutParams = LayoutParams(context.dp(40), context.dp(36))
    }

    private fun control(title: String, init: Float, emoji: Boolean, set: (Float) -> Unit): View {
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(context.dp(10), 0, context.dp(10), 0)
        }
        val label = TextView(context).apply { setTextColor(c.text); textSize = 12f }
        val sb = SeekBar(context).apply { max = 8 }
        val minus = btn("−"); val plus = btn("+")
        fun setLabel(v: Float) { label.text = "$title\n${(v * 100).roundToInt()}%" }
        sb.progress = ((init - 0.7f) * 10).roundToInt().coerceIn(0, 8)
        setLabel(init)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                val v = 0.7f + 0.1f * p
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
        return row.also { it.layoutParams = LayoutParams(MATCH, context.dp(42)) }
    }
}
