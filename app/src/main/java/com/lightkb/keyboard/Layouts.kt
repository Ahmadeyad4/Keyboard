package com.lightkb.keyboard

import android.graphics.Paint

object Layouts {
    class Lang(val name: String, val rows: List<List<String>>, val hasCase: Boolean)

    private fun s(x: String) = x.map { it.toString() }

    // لإضافة لغة جديدة: أضف Lang هنا (3 صفوف) وبس.
    val all = listOf(
        Lang("English", listOf(s("qwertyuiop"), s("asdfghjkl"), s("zxcvbnm")), true),
        Lang("العربية", listOf(s("ضصثقفغعهخحجد"), s("شسيبلاتنمكطذ"), s("ئءؤرىةوزظ") + "لا"), false)
    )
}

object Emoji {
    val all: List<String> by lazy {
        val set = LinkedHashSet<String>()
        listOf(
            "❤️", "😂", "👍", "🙏", "🔥", "🎉", "💯", "✨", "🌹", "💪", "☀️", "🌙", "⭐", "🎁", "☕", "⚽",
            "👎", "✌️", "☺️", "✅", "❌", "⚡", "☁️", "🇮🇶"
        ).forEach { set.add(it) }
        fun range(a: Int, b: Int) { for (cp in a..b) set.add(String(Character.toChars(cp))) }
        range(0x1F600, 0x1F64F)
        range(0x1F910, 0x1F92F)
        range(0x1F44A, 0x1F450)
        range(0x1F493, 0x1F49F)
        range(0x1F337, 0x1F33F)
        range(0x1F345, 0x1F37F)
        range(0x1F680, 0x1F6A0)
        // نحذف الإيموجي اللي جهازك ما يدعمه حتى ما تطلع مربعات
        val p = Paint()
        set.filter { p.hasGlyph(it) }
    }
}
