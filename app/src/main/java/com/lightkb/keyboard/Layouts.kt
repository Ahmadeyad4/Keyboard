package com.lightkb.keyboard

object Layouts {
    class Lang(val name: String, val rows: List<List<String>>, val hasCase: Boolean)

    private fun s(x: String) = x.map { it.toString() }

    // لإضافة لغة جديدة: أضف Lang هنا (3 صفوف) وبس.
    val all = listOf(
        Lang("English", listOf(s("qwertyuiop"), s("asdfghjkl"), s("zxcvbnm")), true),
        Lang("العربية", listOf(s("ضصثقفغعهخحج"), s("شسيبلاتنمكط"), s("ذءؤرىةوزظد")), false)
    )
}
