package com.lightkb.keyboard

import android.content.Context
import android.graphics.Paint

/**
 * قائمة الإيموجي الرسمية (Unicode/CLDR) مقسمة لتصنيفات. تنحمل مرة وحدة عند فتح لوحة الإيموجي.
 * الإيموجي اللي جهازك ما يدعمه ينحذف تلقائياً (ما عدا الأعلام) حتى ما تطلع مربعات.
 */
object Emoji {
    // وجوه، أشخاص، حيوانات، أكل، سفر، أنشطة، أشياء، رموز، أعلام
    val tabs = listOf("😀", "👋", "🐶", "🍔", "🚗", "⚽", "💡", "🔣", "🏁")
    private const val FLAGS = 8

    var cols = 8                      // عدد الأعمدة الحالي (يتغير مع حجم الإيموجي)
        private set
    var cells: Array<String?> = emptyArray()
        private set
    var catStart = IntArray(tabs.size)   // رقم أول صف لكل تصنيف
        private set

    private var groups: List<List<String>> = emptyList()
    private var loaded = false

    /** كل الإيموجي المحمّل (للبحث) */
    fun allEmoji(): List<String> = groups.flatten()

    @Suppress("UNUSED_PARAMETER")
    fun load(ctx: Context) {
        if (loaded) return
        val raw = Array(tabs.size) { ArrayList<String>() }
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
        loaded = true
        cols = 0   // نجبر layout يشتغل أول مرة
        layout(8)
    }

    /** يرتب الإيموجي بشبكة فيها c عمود. كل تصنيف يبدأ بصف جديد. */
    fun layout(c: Int) {
        if (c == cols && cells.isNotEmpty()) return
        cols = c
        val list = ArrayList<String?>()
        val starts = IntArray(tabs.size)
        for (gi in groups.indices) {
            starts[gi] = list.size / c
            list.addAll(groups[gi])
            while (list.size % c != 0) list.add(null)
        }
        cells = list.toTypedArray()
        catStart = starts
    }
}
