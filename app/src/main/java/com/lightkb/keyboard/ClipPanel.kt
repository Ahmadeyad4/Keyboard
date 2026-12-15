package com.lightkb.keyboard

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** لوحة الحافظة: اضغط ع أي عنصر ينلصق. 📌 تثبيت، ✕ حذف، 🗑 مسح الكل (ما عدا المثبّت). */
class ClipPanel(
    ctx: Context,
    onBack: () -> Unit,
    private val onPaste: (ClipItem) -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx.isNight())
    private val list = LinearLayout(ctx).apply {
        orientation = VERTICAL
        setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(8))
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)
        val bar = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(chip("ABC", 16f) { onBack() }, LayoutParams(WRAP, MATCH))
        bar.addView(TextView(ctx).apply {
            text = "📋 الحافظة"; textSize = 16f; setTextColor(c.text)
        }, LayoutParams(0, WRAP, 1f))
        bar.addView(chip("🗑", 18f) { ClipStore.clearUnpinned(ctx); refresh() }, LayoutParams(WRAP, MATCH))
        addView(bar, LayoutParams(MATCH, ctx.dp(44)))
        addView(ScrollView(ctx).apply { addView(list) }, LayoutParams(0 + MATCH, 0, 1f))
    }

    private fun chip(t: String, size: Float, f: () -> Unit) = TextView(context).apply {
        text = t; textSize = size; gravity = Gravity.CENTER; setTextColor(c.text)
        setPadding(context.dp(16), 0, context.dp(16), 0)
        setOnClickListener { f() }
    }

    fun refresh() {
        list.removeAllViews()
        val items = ClipStore.all(context)
        if (items.isEmpty()) {
            list.addView(TextView(context).apply {
                text = "الحافظة فاضية\nانسخ أي نص أو صورة وراح تظهر هنا"
                setTextColor(c.text); gravity = Gravity.CENTER; textSize = 14f
                setPadding(0, context.dp(40), 0, 0)
            })
            return
        }
        for (item in items) list.addView(row(item))
    }

    private fun small(t: String, alpha: Float, f: () -> Unit) = TextView(context).apply {
        text = t; textSize = 18f; gravity = Gravity.CENTER; this.alpha = alpha
        setTextColor(c.text)
        layoutParams = LayoutParams(context.dp(40), context.dp(40))
        setOnClickListener { f() }
    }

    private fun row(item: ClipItem): View {
        val ctx = context
        val r = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { setColor(c.key); cornerRadius = ctx.dp(8).toFloat() }
            setPadding(ctx.dp(10), ctx.dp(6), ctx.dp(2), ctx.dp(6))
            layoutParams = LayoutParams(MATCH, WRAP).apply { bottomMargin = ctx.dp(6) }
            setOnClickListener { onPaste(item) }
        }
        if (item.type == ClipStore.IMAGE) {
            val iv = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_START }
            try {
                val f = ClipStore.imageFile(ctx, item.data)
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.path, o)
                o.inSampleSize = maxOf(1, o.outWidth / ctx.dp(160))
                o.inJustDecodeBounds = false
                iv.setImageBitmap(BitmapFactory.decodeFile(f.path, o))
            } catch (e: Exception) { }
            r.addView(iv, LayoutParams(0, ctx.dp(80), 1f))
        } else {
            r.addView(TextView(ctx).apply {
                text = item.data; maxLines = 3; ellipsize = TextUtils.TruncateAt.END
                setTextColor(c.text); textSize = 14f
            }, LayoutParams(0, WRAP, 1f))
        }
        r.addView(small("📌", if (item.pinned) 1f else 0.3f) {
            ClipStore.togglePin(ctx, item.id); refresh()
        })
        r.addView(small("✕", 0.8f) { ClipStore.delete(ctx, item.id); refresh() })
        return r
    }
}
