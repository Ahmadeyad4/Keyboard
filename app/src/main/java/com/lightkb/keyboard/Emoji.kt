package com.lightkb.keyboard

import android.content.Context
import android.graphics.Paint

/**
 * قائمة الإيموجي الرسمية (Unicode/CLDR) مقسمة لتصنيفات. تنحمل مرة وحدة عند فتح لوحة الإيموجي.
 * الإيموجي اللي جهازك ما يدعمه ينحذف تلقائياً (ما عدا الأعلام) حتى ما تطلع مربعات.
 * أول تبويب (🕘) = آخر ما استخدمت.
 */
object Emoji {
    // مؤخراً، وجوه، أشخاص، حيوانات، أكل، سفر، أنشطة، أشياء، رموز، أعلام
    val tabs = listOf("🕘", "😀", "👋", "🐶", "🍔", "🚗", "⚽", "💡", "🔣", "🏁")
    private const val FLAGS = 8   // رقم الأعلام ضمن ملف البيانات (بدون تبويب مؤخراً)

    // تظهر بتبويب مؤخراً إذا ما استخدمت إيموجي بعد
    private val DEFAULT_RECENT = listOf(
        "😂", "❤️", "👍", "🙏", "😍", "😭", "🔥", "😊", "🥰", "😘", "🤣", "👌",
        "😁", "💔", "🌹", "🎉", "😅", "🤝", "✨", "💪", "🤲", "🌷", "😢", "😎"
    )

    var cols = 8                      // عدد الأعمدة الحالي (يتغير مع حجم الإيموجي)
        private set
    var cells: Array<String?> = emptyArray()
        private set
    var catStart = IntArray(tabs.size)   // رقم أول صف لكل تصنيف
        private set

    private var groups: List<List<String>> = emptyList()
    private var recent: List<String> = DEFAULT_RECENT
    private var loaded = false

    /** كل الإيموجي المحمّل (للبحث) */
    fun allEmoji(): List<String> = groups.flatten()

    private fun readRecent(ctx: Context): List<String> =
        Prefs.recentEmoji(ctx).ifEmpty { DEFAULT_RECENT }

    fun load(ctx: Context) {
        if (loaded) return
        val raw = Array(tabs.size - 1) { ArrayList<String>() }
        try {
            var g = 0
            for (line in EmojiData.text().lineSequence()) {
                val t = line.trim()
                if (t.isEmpty()) continue
                // سطر تصنيف مثل "#8" فقط. أما إيموجي الأزرار "#️⃣" فيبدأ بـ # لكنه مو تصنيف
                if (t.length in 2..3 && t[0] == '#' && t.substring(1).all { it.isDigit() })
                    g = t.substring(1).toInt().coerceIn(0, raw.size - 1)
                else raw[g].add(t)
            }
        } catch (e: Exception) { }

        if (raw.all { it.isEmpty() }) {
            for (cp in 0x1F600..0x1F64F) raw[0].add(String(Character.toChars(cp)))
        }

        val p = Paint()
        groups = raw.mapIndexed { gi, gr ->
            val ok = gr.filter { p.hasGlyph(it) }
            // الأعلام ما نفلترها (hasGlyph ما يتعرف عليها بكل الأجهزة)،
            // وأي تصنيف الفلتر يحذف أغلبه نعرضه كامل
            if (gi == FLAGS || ok.size * 3 < gr.size) gr else ok
        }
        recent = readRecent(ctx)
        loaded = true
        cols = 0   // نجبر layout يشتغل أول مرة
        layout(8)
    }

    /** يحدّث تبويب مؤخراً. نستدعيه عند فتح لوحة الإيموجي فقط (مو بكل ضغطة) حتى ما تنزاح الشبكة وانت تتصفح. */
    fun refreshRecent(ctx: Context) {
        if (!loaded) return
        val r = readRecent(ctx)
        if (r == recent) return
        recent = r
        val c = cols
        cols = 0
        layout(c)
    }

    /** يرتب الإيموجي بشبكة فيها c عمود. كل تصنيف يبدأ بصف جديد. */
    fun layout(c: Int) {
        if (c == cols && cells.isNotEmpty()) return
        cols = c
        val list = ArrayList<String?>()
        val starts = IntArray(tabs.size)
        val all = ArrayList<List<String>>()
        all.add(recent)
        all.addAll(groups)
        for (gi in all.indices) {
            if (gi < starts.size) starts[gi] = list.size / c
            list.addAll(all[gi])
            while (list.size % c != 0) list.add(null)
        }
        cells = list.toTypedArray()
        catStart = starts
    }
}
