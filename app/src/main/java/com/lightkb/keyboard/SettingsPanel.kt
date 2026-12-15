package com.lightkb.keyboard

import android.content.Context
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * لوحة الإعدادات داخل الكيبورد (تظهر فوق الكيبورد الحقيقي، وهو المعاينة).
 * المحتوى نفسه الموجود بصفحة التطبيق (SizeSettingsView)، وهنا بس نضيف الشريط العلوي.
 * onBack: رجوع للكتابة.
 * onPreview(true): اعرض شبكة الإيموجي، false: اعرض الحروف.
 */
class SettingsPanel(
    ctx: Context,
    onBack: () -> Unit,
    onPreview: (emoji: Boolean) -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx.isNight())
    private val body = SizeSettingsView(
        ctx, onChange = onPreview, tabsInside = false, pagesHeight = ctx.dp(160), withPreview = false
    )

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
        bar.addView(body.tabSize, LayoutParams(WRAP, MATCH))
        bar.addView(body.tabOpts, LayoutParams(WRAP, MATCH).apply { marginStart = ctx.dp(6) })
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
        addView(body, LayoutParams(MATCH, WRAP))
    }
}
