package com.lightkb.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/**
 * أيقونات خطية مرسومة بالكود (بدون صور) على شبكة 24×24، تتلوّن حسب الثيم.
 * الأسماء: settings, voice, voice_on, translate, gif, sticker, clip, edit, emoji, trash, pin, keyboard, close
 */
object Icons {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD
    }
    private val rect = RectF()
    private val path = Path()

    /**
     * يرسم الأيقونة بمركز cx,cy وحجم size.
     * under = لون الخلفية خلف الأيقونة (يُستخدم لإخفاء الخطوط المتداخلة)
     * filled = تعبئة الأيقونة (مثل الدبوس المثبّت)
     */
    fun draw(c: Canvas, id: String, cx: Float, cy: Float, size: Float, color: Int, under: Int = 0, filled: Boolean = false) {
        c.save()
        c.translate(cx - size / 2f, cy - size / 2f)
        val s = size / 24f
        c.scale(s, s)
        stroke.color = color; stroke.strokeWidth = 1.9f; stroke.style = Paint.Style.STROKE
        fill.color = color
        when (id) {
            "settings" -> gear(c)
            "voice" -> mic(c, color, false)
            "voice_on" -> mic(c, 0xFFE53935.toInt(), true)
            "translate" -> translate(c, under)
            "gif" -> gif(c)
            "sticker" -> sticker(c)
            "clip" -> clipboard(c, under)
            "edit" -> edit(c)
            "emoji" -> emoji(c)
            "trash" -> trash(c)
            "pin" -> pin(c, filled)
            "keyboard" -> keyboard(c)
            "more" -> { stroke.strokeWidth = 3f; for (i in 0 until 3) c.drawPoint(5.5f + i * 6.5f, 12f, stroke) }
            "toggle" -> toggle(c)
            "close" -> { c.drawLine(6f, 6f, 18f, 18f, stroke); c.drawLine(18f, 6f, 6f, 18f, stroke) }
        }
        c.restore()
    }

    private fun toggle(c: Canvas) {
        rect.set(2.5f, 2.5f, 21.5f, 21.5f)
        c.drawRoundRect(rect, 4.5f, 4.5f, stroke)
        path.reset()
        path.moveTo(10f, 7.5f); path.lineTo(14.5f, 12f); path.lineTo(10f, 16.5f)
        c.drawPath(path, stroke)
    }

    private fun gear(c: Canvas) {
        path.reset()
        val r1 = 7.4f; val r2 = 10f
        for (i in 0 until 8) {
            val b = Math.toRadians(i * 45.0)
            val a = doubleArrayOf(-14.0, -9.0, 9.0, 14.0).map { Math.toRadians(it) }
            val rs = floatArrayOf(r1, r2, r2, r1)
            for (k in 0 until 4) {
                val x = 12f + rs[k] * cos(b + a[k]).toFloat()
                val y = 12f + rs[k] * sin(b + a[k]).toFloat()
                if (i == 0 && k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
        }
        path.close()
        c.drawPath(path, stroke)
        c.drawCircle(12f, 12f, 3.2f, stroke)
    }

    private fun mic(c: Canvas, col: Int, on: Boolean) {
        stroke.color = col; fill.color = col
        rect.set(9f, 2.5f, 15f, 13.5f)
        if (on) c.drawRoundRect(rect, 3f, 3f, fill) else c.drawRoundRect(rect, 3f, 3f, stroke)
        rect.set(5.8f, 6.5f, 18.2f, 18.5f)
        c.drawArc(rect, 0f, 180f, false, stroke)
        c.drawLine(12f, 18.5f, 12f, 21.5f, stroke)
        c.drawLine(8.8f, 21.5f, 15.2f, 21.5f, stroke)
    }

    private fun translate(c: Canvas, under: Int) {
        // مربع A (خلفي)
        rect.set(2.5f, 3f, 14f, 14.5f)
        c.drawRoundRect(rect, 2.2f, 2.2f, stroke)
        stroke.strokeWidth = 1.7f
        c.drawLine(5.3f, 12f, 8.25f, 5.6f, stroke)
        c.drawLine(8.25f, 5.6f, 11.2f, 12f, stroke)
        c.drawLine(6.4f, 10.1f, 10.1f, 10.1f, stroke)
        // مربع 文 (أمامي)
        stroke.strokeWidth = 1.9f
        rect.set(10f, 9.5f, 21.5f, 21f)
        if (under != 0) { fill.color = under; c.drawRoundRect(rect, 2.2f, 2.2f, fill) }
        c.drawRoundRect(rect, 2.2f, 2.2f, stroke)
        stroke.strokeWidth = 1.6f
        c.drawLine(12.6f, 13.6f, 18.9f, 13.6f, stroke)
        c.drawLine(15.75f, 12f, 15.75f, 13.6f, stroke)
        c.drawLine(15.75f, 13.6f, 13.2f, 18.6f, stroke)
        c.drawLine(14.6f, 15.4f, 18.4f, 18.6f, stroke)
    }

    private fun gif(c: Canvas) {
        rect.set(2.5f, 5.5f, 21.5f, 18.5f)
        c.drawRoundRect(rect, 3.2f, 3.2f, stroke)
        textP.color = stroke.color; textP.textSize = 7.6f
        val m = textP.fontMetrics
        c.drawText("GIF", 12f, 12f - (m.ascent + m.descent) / 2f, textP)
    }

    private fun sticker(c: Canvas) {
        path.reset()
        path.moveTo(6f, 3f); path.lineTo(18f, 3f)
        path.quadTo(21f, 3f, 21f, 6f); path.lineTo(21f, 13.5f)
        path.lineTo(13.5f, 21f); path.lineTo(6f, 21f)
        path.quadTo(3f, 21f, 3f, 18f); path.lineTo(3f, 6f)
        path.quadTo(3f, 3f, 6f, 3f); path.close()
        c.drawPath(path, stroke)
        path.reset()
        path.moveTo(21f, 13.5f); path.quadTo(13.5f, 13.5f, 13.5f, 21f)
        c.drawPath(path, stroke)
        stroke.strokeWidth = 2.6f
        c.drawPoint(8.7f, 9.3f, stroke); c.drawPoint(14.3f, 9.3f, stroke)
        stroke.strokeWidth = 1.7f
        rect.set(7.8f, 8.3f, 15.2f, 15.7f)
        c.drawArc(rect, 30f, 120f, false, stroke)
    }

    private fun clipboard(c: Canvas, under: Int) {
        rect.set(4.8f, 4f, 19.2f, 21.5f)
        c.drawRoundRect(rect, 2.6f, 2.6f, stroke)
        rect.set(8.8f, 2f, 15.2f, 6.4f)
        if (under != 0) { fill.color = under; c.drawRoundRect(rect, 1.8f, 1.8f, fill) }
        c.drawRoundRect(rect, 1.8f, 1.8f, stroke)
        stroke.strokeWidth = 1.6f
        c.drawLine(8.2f, 12f, 15.8f, 12f, stroke)
        c.drawLine(8.2f, 16f, 13.2f, 16f, stroke)
    }

    private fun edit(c: Canvas) {
        c.drawLine(12f, 4.5f, 12f, 19.5f, stroke)
        c.drawLine(8.6f, 4.5f, 15.4f, 4.5f, stroke)
        c.drawLine(8.6f, 19.5f, 15.4f, 19.5f, stroke)
        stroke.strokeWidth = 1.6f
        c.drawLine(3f, 12f, 7.6f, 12f, stroke)
        c.drawLine(16.4f, 12f, 21f, 12f, stroke)
    }

    private fun emoji(c: Canvas) {
        c.drawCircle(12f, 12f, 9.5f, stroke)
        rect.set(7.2f, 7.2f, 16.8f, 16.8f)
        c.drawArc(rect, 25f, 130f, false, stroke)
        stroke.strokeWidth = 2.6f
        c.drawPoint(8.9f, 9.3f, stroke); c.drawPoint(15.1f, 9.3f, stroke)
    }

    private fun trash(c: Canvas) {
        c.drawLine(4.5f, 6.5f, 19.5f, 6.5f, stroke)
        path.reset()
        path.moveTo(9.3f, 6.5f); path.lineTo(9.3f, 4f); path.lineTo(14.7f, 4f); path.lineTo(14.7f, 6.5f)
        c.drawPath(path, stroke)
        path.reset()
        path.moveTo(6.3f, 6.5f); path.lineTo(7.2f, 19.3f)
        path.quadTo(7.3f, 20.5f, 8.5f, 20.5f); path.lineTo(15.5f, 20.5f)
        path.quadTo(16.7f, 20.5f, 16.8f, 19.3f); path.lineTo(17.7f, 6.5f)
        c.drawPath(path, stroke)
        stroke.strokeWidth = 1.6f
        c.drawLine(10.2f, 10.2f, 10.2f, 16.5f, stroke)
        c.drawLine(13.8f, 10.2f, 13.8f, 16.5f, stroke)
    }

    private fun pin(c: Canvas, filled: Boolean) {
        c.save()
        c.rotate(40f, 12f, 12f)
        path.reset()
        path.moveTo(8.8f, 3.5f); path.lineTo(15.2f, 3.5f)
        path.lineTo(14.2f, 10f); path.lineTo(17.2f, 13.6f)
        path.lineTo(6.8f, 13.6f); path.lineTo(9.8f, 10f); path.close()
        if (filled) { fill.style = Paint.Style.FILL; c.drawPath(path, fill) }
        c.drawPath(path, stroke)
        c.drawLine(12f, 13.6f, 12f, 21f, stroke)
        c.restore()
    }

    private fun keyboard(c: Canvas) {
        rect.set(2.5f, 5.5f, 21.5f, 18.5f)
        c.drawRoundRect(rect, 2.6f, 2.6f, stroke)
        stroke.strokeWidth = 2.3f
        for (i in 0 until 4) c.drawPoint(6.3f + i * 3.8f, 9.4f, stroke)
        stroke.strokeWidth = 1.7f
        c.drawLine(8f, 14.6f, 16f, 14.6f, stroke)
    }
}

/** عرض صغير يرسم أيقونة من Icons (لرأس لوحة الحافظة وشارة التثبيت) */
class IconView(ctx: Context, var iconId: String, var color: Int, var filled: Boolean = false, var under: Int = 0) : View(ctx) {
    override fun onDraw(c: Canvas) {
        Icons.draw(c, iconId, width / 2f, height / 2f, minOf(width, height) * 0.62f, color, under, filled)
    }
}
