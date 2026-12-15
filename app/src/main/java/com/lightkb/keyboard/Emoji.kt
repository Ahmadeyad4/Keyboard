package com.lightkb.keyboard

import android.content.Context
import android.graphics.Paint

/**
 * قائمة الإيموجي الرسمية (Unicode/CLDR - نفس الترتيب والتصنيف اللي تستخدمه كوكل)
 * مخزنة بملف assets/emoji.txt ومقسمة لتصنيفات. تنحمل مرة وحدة عند فتح لوحة الإيموجي،
 * وأي إيموجي جهازك ما يدعمه ينحذف تلقائياً حتى ما تطلع مربعات.
 */
object Emoji {
    // أيقونات التبويبات بالترتيب: وجوه، أشخاص، حيوانات، أكل، سفر، أنشطة، أشياء، رموز، أعلام
    val tabs = listOf("😀", "👋", "🐶", "🍔", "🚗", "⚽", "💡", "🔣", "🏁")
    const val COLS = 8

    var cells: Array<String?> = emptyArray()
        private set
    var catStart = IntArray(tabs.size)   // رقم أول صف لكل تصنيف
        private set
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        val groups = Array(tabs.size) { ArrayList<String>() }
        var g = 0
        ctx.assets.open("emoji.txt").bufferedReader().useLines { lines ->
            for (line in lines) {
                if (line.startsWith("#")) g = line.substring(1).trim().toInt()
                else if (line.isNotBlank()) groups[g].add(line.trim())
            }
        }
        val p = Paint()
        val list = ArrayList<String?>()
        val starts = IntArray(tabs.size)
        for (gi in groups.indices) {
            starts[gi] = list.size / COLS
            for (e in groups[gi]) if (p.hasGlyph(e)) list.add(e)
            while (list.size % COLS != 0) list.add(null)   // كل تصنيف يبدأ بصف جديد
        }
        cells = list.toTypedArray()
        catStart = starts
        loaded = true
    }
}
