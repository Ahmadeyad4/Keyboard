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

    @Suppress("UNUSED_PARAMETER")
    fun load(ctx: Context) {
        if (loaded) return
        val raw = Array(tabs.size) { ArrayList<String>() }
        try {
            var g = 0
            for (line in EmojiData.text().lineSequence()) {
                if (line.startsWith("#")) g = line.substring(1).trim().toInt()
                else if (line.isNotBlank()) raw[g].add(line.trim())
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
