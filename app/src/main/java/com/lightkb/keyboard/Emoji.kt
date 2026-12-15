package com.lightkb.keyboard

import android.content.Context
import android.graphics.Paint

/**
 * قائمة الإيموجي الرسمية (Unicode/CLDR) مقسمة لتصنيفات. تنحمل مرة وحدة عند فتح لوحة الإيموجي.
 * الإيموجي اللي جهازك ما يدعمه ينحذف تلقائياً حتى ما تطلع مربعات.
 */
object Emoji {
    // وجوه، أشخاص، حيوانات، أكل، سفر، أنشطة، أشياء، رموز، أعلام
    val tabs = listOf("😀", "👋", "🐶", "🍔", "🚗", "⚽", "💡", "🔣", "🏁")
    const val COLS = 8

    var cells: Array<String?> = emptyArray()
        private set
    var catStart = IntArray(tabs.size)   // رقم أول صف لكل تصنيف
        private set
    private var loaded = false

    @Suppress("UNUSED_PARAMETER")
    fun load(ctx: Context) {
        if (loaded) return
        val groups = Array(tabs.size) { ArrayList<String>() }
        try {
            var g = 0
            for (line in EmojiData.text().lineSequence()) {
                if (line.startsWith("#")) g = line.substring(1).trim().toInt()
                else if (line.isNotBlank()) groups[g].add(line.trim())
            }
        } catch (e: Exception) { }

        // احتياط: إذا فشلت القراءة لأي سبب نحط وجوه أساسية بدل ما يطلع فراغ
        if (groups.all { it.isEmpty() }) {
            for (cp in 0x1F600..0x1F64F) groups[0].add(String(Character.toChars(cp)))
        }

        val p = Paint()
        val total = groups.sumOf { it.size }
        val ok = groups.map { gr -> gr.filter { p.hasGlyph(it) } }
        val passed = ok.sumOf { it.size }
        // إذا الفلتر رجّع قليل جداً معناته hasGlyph ما يشتغل صح بهالجهاز، فنعرض الكل
        val use = if (passed * 3 < total) groups.map { it as List<String> } else ok

        val list = ArrayList<String?>()
        val starts = IntArray(tabs.size)
        for (gi in use.indices) {
            starts[gi] = list.size / COLS
            list.addAll(use[gi])
            while (list.size % COLS != 0) list.add(null)   // كل تصنيف يبدأ بصف جديد
        }
        cells = list.toTypedArray()
        catStart = starts
        loaded = true
    }
}
