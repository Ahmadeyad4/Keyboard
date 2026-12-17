package com.lightkb.keyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.view.ViewGroup
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.isNight(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

fun openUrl(u: String): InputStream {
    val c = URL(u).openConnection() as HttpURLConnection
    c.setRequestProperty("User-Agent", "LightKeyboard")
    c.connectTimeout = 8000
    c.readTimeout = 8000
    return c.inputStream
}

private val magPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
}

/** أيقونة عدسة البحث مرسومة بالكود (بدون صور) بمركز cx,cy وحجم size */
fun drawMagnifier(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    magPaint.color = color
    magPaint.strokeWidth = size * 0.11f
    val r = size * 0.30f
    val ox = cx - size * 0.08f
    val oy = cy - size * 0.08f
    c.drawCircle(ox, oy, r, magPaint)
    val d = r * 0.7071f
    c.drawLine(ox + d, oy + d, cx + size * 0.38f, cy + size * 0.38f, magPaint)
}

/** وجه مبتسم بخطوط فقط (زر الإيموجي)، يتلوّن حسب المظهر */
fun drawSmiley(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
    magPaint.color = color
    magPaint.strokeWidth = size * 0.09f
    c.drawCircle(cx, cy, size * 0.45f, magPaint)
    val r = size * 0.23f
    c.drawArc(cx - r, cy - r, cx + r, cy + r, 25f, 130f, false, magPaint)
    magPaint.strokeWidth = size * 0.13f
    c.drawPoint(cx - size * 0.15f, cy - size * 0.11f, magPaint)
    c.drawPoint(cx + size * 0.15f, cy - size * 0.11f, magPaint)
}

class SearchIconView(ctx: Context, private val color: Int) : View(ctx) {
    override fun onDraw(c: Canvas) {
        drawMagnifier(c, width / 2f, height / 2f, minOf(width, height) * 0.5f, color)
    }
}
