package com.lightkb.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import java.io.File

/** ألوان لوحة المفاتيح لثيم واحد بوضع واحد (فاتح أو داكن). */
class Palette(
    val bg: Int, val key: Int, val special: Int, val pressed: Int, val text: Int, val accent: Int
)

class ThemePreset(val name: String, val light: Palette, val dark: Palette)

object Themes {
    private fun p(bg: Long, key: Long, special: Long, pressed: Long, text: Long, accent: Long) = Palette(
        (0xFF000000 or bg).toInt(), (0xFF000000 or key).toInt(), (0xFF000000 or special).toInt(),
        (0xFF000000 or pressed).toInt(), (0xFF000000 or text).toInt(), (0xFF000000 or accent).toInt()
    )

    // لإضافة ثيم جاهز: أضف ThemePreset هنا (فاتح + داكن) وبس.
    val presets = listOf(
        ThemePreset(
            "الافتراضي",
            p(0xE8EAED, 0xFFFFFF, 0xCDD1D6, 0xB0B6BE, 0x111111, 0x5B48C9),
            p(0x1B1B1F, 0x3A3B40, 0x2A2B2F, 0x5A5C63, 0xFFFFFF, 0xB8A9FF)
        ),
        ThemePreset(
            "محيط",
            p(0xDCE8F5, 0xFFFFFF, 0xBCD3EA, 0x9DBEDF, 0x0D2238, 0x1565C0),
            p(0x0E1A28, 0x1F3550, 0x162840, 0x355B86, 0xF2F7FF, 0x7CB8FF)
        ),
        ThemePreset(
            "زمرد",
            p(0xDDEEE3, 0xFFFFFF, 0xBDDCC8, 0x9CCAAE, 0x0F2A1B, 0x1B8A55),
            p(0x0F1C15, 0x214332, 0x172F23, 0x36684E, 0xF1FFF6, 0x6FE0A5)
        ),
        ThemePreset(
            "وردي",
            p(0xF7E4EA, 0xFFFFFF, 0xEBC4D2, 0xDDA3B8, 0x33121D, 0xC2185B),
            p(0x21121A, 0x4A2535, 0x351A26, 0x6F3A53, 0xFFF1F5, 0xFF8FB6)
        ),
        ThemePreset(
            "غروب",
            p(0xF8EBDD, 0xFFFFFF, 0xEDD0B1, 0xE0B58A, 0x33200D, 0xD9640F),
            p(0x211710, 0x4A3320, 0x332316, 0x6E4D2F, 0xFFF5EA, 0xFFAA5C)
        ),
        ThemePreset(
            "أسود وأبيض",
            p(0xFFFFFF, 0xF2F2F4, 0xE3E3E7, 0xCFCFD6, 0x000000, 0x5B48C9),
            p(0x000000, 0x1C1C1E, 0x121214, 0x3A3A3C, 0xFFFFFF, 0xB8A9FF)
        )
    )

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(s: Int) = (((a shr s) and 0xFF) * (1 - t) + ((b shr s) and 0xFF) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    fun custom(c: Context): Palette {
        val bg = Prefs.customBg(c); val key = Prefs.customKey(c); val text = Prefs.customText(c)
        return Palette(bg, key, mix(bg, key, 0.5f), mix(key, text, 0.25f), text, Prefs.customAccent(c))
    }

    fun palette(c: Context, night: Boolean): Palette {
        val i = Prefs.themePreset(c)
        if (i < 0) return custom(c)
        val t = presets[i]
        return if (night) t.dark else t.light
    }

    /** الثيم الحالي ليلي؟ (حسب وضع الثيم المختار، أو النظام) */
    fun isNight(c: Context) = when (Prefs.themeMode(c)) {
        1 -> false
        2 -> true
        else -> c.isNight()
    }
}

/** ألوان الكيبورد وصفحات الإعدادات. تقرأ الثيم المختار من Prefs. */
class Colors(ctx: Context) {
    val night = Themes.isNight(ctx)
    private val p = Themes.palette(ctx, night)

    val bg = p.bg
    val key = p.key
    val special = p.special
    val pressed = p.pressed
    val text = p.text
    val accent = p.accent
    /** لون تمييز صفحات الإعدادات (مستقل عن ثيم الكيبورد إذا اختاره المستخدم) */
    val settingsAccent = Prefs.settingsAccent(ctx).let { if (it == 0) p.accent else it }

    // ألوان شكل القائمة (بطاقات + فواصل) بنفس روح إعدادات سامسونغ
    val page = if (night) 0xFF0F0F12.toInt() else 0xFFF1F1F6.toInt()
    val card = if (night) 0xFF232328.toInt() else 0xFFFCFCFC.toInt()
    val divider = if (night) 0xFF3A3A40.toInt() else 0xFFE2E2E6.toInt()
    val sub = if (night) 0xFFA0A0A8.toInt() else 0xFF6B6B73.toInt()
    /** نص صفحات الإعدادات (مستقل عن لون حروف الثيم المخصص حتى يبقى مقروءاً دايماً) */
    val ui = if (night) 0xFFFFFFFF.toInt() else 0xFF111111.toInt()
}

/** أنواع الخط لحروف الكيبورد. */
object Fonts {
    val names = listOf("افتراضي", "عريض", "Serif", "Monospace", "ضيّق")

    fun typeface(style: Int): Typeface = when (style) {
        1 -> Typeface.DEFAULT_BOLD
        2 -> Typeface.SERIF
        3 -> Typeface.MONOSPACE
        4 -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        else -> Typeface.DEFAULT
    }
}

/** صورة خلفية الكيبورد: تُنسخ مصغّرة لملفات التطبيق (ما نحتفظ بالأصل). */
object BgImage {
    private fun file(c: Context) = File(c.filesDir, "kb_bg.jpg")
    private var cache: Bitmap? = null
    private var cacheStamp = -1L

    fun has(c: Context) = file(c).exists()
    fun stamp(c: Context): Long = file(c).let { if (it.exists()) it.lastModified() else 0L }

    fun get(c: Context): Bitmap? {
        val f = file(c)
        if (!f.exists()) { cache = null; cacheStamp = -1L; return null }
        val st = f.lastModified()
        if (st != cacheStamp) {
            cache = try { BitmapFactory.decodeFile(f.path) } catch (e: Throwable) { null }
            cacheStamp = st
        }
        return cache
    }

    /** (يُستدعى بخيط جانبي) يرجع true إذا نجح الحفظ */
    fun save(c: Context, uri: Uri): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0) return false
            var s = 1
            while (bounds.outWidth / s > 2000) s *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = s }
            val raw = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return false
            val bmp = if (raw.width > 1080) {
                val h = (raw.height * 1080f / raw.width).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(raw, 1080, h, true).also { if (it !== raw) raw.recycle() }
            } else raw
            file(c).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            bmp.recycle()
            cache = null; cacheStamp = -1L
            true
        } catch (e: Throwable) { false }
    }

    fun delete(c: Context) { file(c).delete(); cache = null; cacheStamp = -1L }
}
