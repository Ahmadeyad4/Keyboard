package com.lightkb.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** ملصقات المستخدم: صور محفوظة بالتطبيق، تنرسل كصورة لأي تطبيق يدعم لصق الصور. */
object StickerStore {
    fun dir(c: Context) = File(c.filesDir, "stickers").apply { mkdirs() }

    fun all(c: Context): List<File> =
        dir(c).listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() } ?: emptyList()

    /** يحوّل صورة من المعرض إلى ملصق (PNG بحد أقصى 512px) */
    fun saveFromUri(c: Context, uri: Uri): Boolean = try {
        val bmp = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
        if (bmp == null) false else {
            val scale = minOf(1f, 512f / maxOf(bmp.width, bmp.height))
            val out = if (scale < 1f)
                Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
            else bmp
            val f = File(dir(c), "sticker_${System.currentTimeMillis()}.png")
            f.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
            true
        }
    } catch (e: Exception) { false }

    /** يرسم ملصقاً جاهزاً (إيموجي/عبارة) كصورة PNG شفافة */
    fun renderText(c: Context, text: String): File {
        val dir = File(c.cacheDir, "stickers_out").apply { mkdirs() }
        val f = File(dir, "s_${text.hashCode()}.png")
        if (f.exists()) return f
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            color = 0xFFFFFFFF.toInt()
            setShadowLayer(12f, 0f, 4f, 0x66000000)
        }
        val lines = text.split(' ').let { words ->
            if (words.size <= 2) listOf(text) else listOf(
                words.take((words.size + 1) / 2).joinToString(" "),
                words.drop((words.size + 1) / 2).joinToString(" ")
            )
        }
        paint.textSize = if (text.length <= 2) 340f else 92f
        val fm = paint.fontMetrics
        val lineH = fm.descent - fm.ascent
        var y = size / 2f - lineH * lines.size / 2 - fm.ascent
        for (line in lines) {
            // نص داكن بحد أبيض حتى ينقرأ على أي خلفية
            paint.color = 0xFF222222.toInt()
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 14f
            canvas.drawText(line, size / 2f, y, paint)
            paint.style = Paint.Style.FILL; paint.color = 0xFFFFFFFF.toInt()
            canvas.drawText(line, size / 2f, y, paint)
            y += lineH
        }
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f
    }
}

/**
 * لوحة الملصقات: ملصقاتك من صورك أولاً (ضغطة مطوّلة = حذف)،
 * وبعدها ملصقات جاهزة عراقية. ＋ من صورة يفتح المعرض من شاشة الإعدادات.
 */
class StickerPanel(
    ctx: Context,
    private val onBack: () -> Unit,
    private val onPickFile: (File) -> Unit,
    private val onPickText: (String) -> Unit,
    private val onAdd: () -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx)
    private val grid = GridLayout(ctx).apply {
        columnCount = 4
        setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(8))
    }
    private val note = TextView(ctx).apply {
        textSize = 13f; setTextColor(c.accent); gravity = Gravity.CENTER; visibility = GONE
        setPadding(0, ctx.dp(4), 0, ctx.dp(4))
    }

    companion object {
        val BUILT_IN = listOf(
            "😂", "❤️", "👍", "🎉", "🙏", "😍", "😢", "🔥",
            "شلونك؟", "تمام 👍", "ههههه 😂", "مبروك 🎉", "شكراً 🙏", "صباح الخير ☀️",
            "مساء الخير 🌙", "أحبك ❤️", "زين كلش", "يلا بينا", "وينك؟", "مشتاقلك",
            "عيد سعيد", "رمضان كريم", "جمعة مباركة", "الله يحفظك", "تدلل", "على راسي",
            "ما قصرت", "خوش حجي", "أكو شي؟", "ماكو شي", "هسه أجي", "باجر إن شاء الله"
        )
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)
        val bar = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(chip("ABC") { onBack() }, LayoutParams(WRAP, MATCH))
        bar.addView(TextView(ctx).apply {
            text = "🏷️ الملصقات"; textSize = 16f; setTextColor(c.text)
        }, LayoutParams(0, WRAP, 1f))
        bar.addView(chip("＋ من صورة") { onAdd() }, LayoutParams(WRAP, MATCH))
        addView(bar, LayoutParams(MATCH, ctx.dp(44)))
        addView(note, LayoutParams(MATCH, WRAP))
        addView(ScrollView(ctx).apply { addView(grid) }, LayoutParams(MATCH, 0, 1f))
    }

    private fun chip(t: String, f: () -> Unit) = TextView(context).apply {
        text = t; textSize = 15f; gravity = Gravity.CENTER; setTextColor(c.text)
        setPadding(context.dp(14), 0, context.dp(14), 0)
        setOnClickListener { f() }
    }

    private fun cellParams(): GridLayout.LayoutParams {
        val m = context.dp(4)
        return GridLayout.LayoutParams().apply {
            width = 0; height = context.dp(84)
            columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            setMargins(m, m, m, m)
        }
    }

    fun refresh() {
        grid.removeAllViews()
        note.visibility = GONE
        for (f in StickerStore.all(context)) {
            val iv = ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply {
                    setColor(c.key); cornerRadius = context.dp(10).toFloat()
                }
                clipToOutline = true
                layoutParams = cellParams()
                try {
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.path, o)
                    o.inSampleSize = maxOf(1, maxOf(o.outWidth, o.outHeight) / context.dp(160))
                    o.inJustDecodeBounds = false
                    setImageBitmap(BitmapFactory.decodeFile(f.path, o))
                } catch (e: Exception) { }
                setOnClickListener { onPickFile(f) }
                setOnLongClickListener {
                    f.delete()
                    refresh()
                    note.text = "انحذف الملصق"
                    note.visibility = VISIBLE
                    true
                }
            }
            grid.addView(iv)
        }
        for (t in BUILT_IN) {
            grid.addView(TextView(context).apply {
                text = t
                textSize = if (t.length <= 2) 40f else 15f
                gravity = Gravity.CENTER; setTextColor(c.text)
                background = GradientDrawable().apply {
                    setColor(c.key); cornerRadius = context.dp(10).toFloat()
                }
                layoutParams = cellParams()
                setOnClickListener { onPickText(t) }
            })
        }
    }
}
