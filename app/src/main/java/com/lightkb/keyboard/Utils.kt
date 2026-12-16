package com.lightkb.keyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import kotlin.math.roundToInt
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

class Colors(night: Boolean) {
    val bg = if (night) 0xFF1B1B1F.toInt() else 0xFFE8EAED.toInt()
    val key = if (night) 0xFF3A3B40.toInt() else 0xFFFFFFFF.toInt()
    val special = if (night) 0xFF2A2B2F.toInt() else 0xFFCDD1D6.toInt()
    val pressed = if (night) 0xFF5A5C63.toInt() else 0xFFB0B6BE.toInt()
    val text = if (night) 0xFFFFFFFF.toInt() else 0xFF111111.toInt()
    // ألوان شكل القائمة (بطاقات + فواصل) بنفس روح إعدادات سامسونغ
    val page = if (night) 0xFF0F0F12.toInt() else 0xFFF1F1F6.toInt()
    val card = if (night) 0xFF232328.toInt() else 0xFFFCFCFC.toInt()
    val divider = if (night) 0xFF3A3A40.toInt() else 0xFFE2E2E6.toInt()
    val accent = if (night) 0xFFB8A9FF.toInt() else 0xFF5B48C9.toInt()
    val sub = if (night) 0xFFA0A0A8.toInt() else 0xFF6B6B73.toInt()
}

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("kb", Context.MODE_PRIVATE)
    fun scale(c: Context) = sp(c).getFloat("scale", 1f)
    fun setScale(c: Context, v: Float) =
        sp(c).edit().putFloat("scale", v.coerceIn(0.7f, 1.5f)).apply()
    fun font(c: Context) = sp(c).getFloat("font", 1f)
    fun setFont(c: Context, v: Float) =
        sp(c).edit().putFloat("font", v.coerceIn(0.7f, 1.5f)).apply()
    fun emoji(c: Context) = sp(c).getFloat("emoji", 1f)
    fun setEmoji(c: Context, v: Float) =
        sp(c).edit().putFloat("emoji", v.coerceIn(0.7f, 1.5f)).apply()
    /** كل ما كبّرت الإيموجي يقل عدد الأعمدة (8 بالحجم الطبيعي) */
    fun emojiCols(c: Context) = (8f / emoji(c)).roundToInt().coerceIn(5, 11)
    /** صف أرقام فوق الحروف (طافي افتراضياً) */
    fun numRow(c: Context) = sp(c).getBoolean("numrow", false)
    fun setNumRow(c: Context, v: Boolean) = sp(c).edit().putBoolean("numrow", v).apply()
    /** الضغط المطوّل على الحرف لإظهار البدائل (شغّال افتراضياً) */
    fun longPress(c: Context) = sp(c).getBoolean("longpress", true)
    fun setLongPress(c: Context, v: Boolean) = sp(c).edit().putBoolean("longpress", v).apply()
    /** تبديل اللغة: 0 = سحب المسافة + زر 🌐، 1 = سحب المسافة فقط، 2 = زر 🌐 فقط */
    fun langMode(c: Context) = sp(c).getInt("langmode", 0).coerceIn(0, 2)
    fun setLangMode(c: Context, v: Int) = sp(c).edit().putInt("langmode", v.coerceIn(0, 2)).apply()
    /** آخر الإيموجي المستخدمة (الأحدث أولاً، أقصى 32) */
    fun recentEmoji(c: Context): List<String> =
        (sp(c).getString("recent_emoji", "") ?: "").split('\n').filter { it.isNotEmpty() }
    fun pushRecentEmoji(c: Context, e: String) {
        val l = ArrayList(recentEmoji(c))
        l.remove(e); l.add(0, e)
        while (l.size > 32) l.removeAt(l.size - 1)
        sp(c).edit().putString("recent_emoji", l.joinToString("\n")).apply()
    }
    fun lang(c: Context) = sp(c).getInt("lang", 0)
    fun setLang(c: Context, i: Int) = sp(c).edit().putInt("lang", i).apply()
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

class SearchIconView(ctx: Context, private val color: Int) : View(ctx) {
    override fun onDraw(c: Canvas) {
        drawMagnifier(c, width / 2f, height / 2f, minOf(width, height) * 0.5f, color)
    }
}
