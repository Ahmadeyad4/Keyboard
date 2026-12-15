package com.lightkb.keyboard

object Layouts {
    /** alts: الحرف -> الحروف البديلة اللي تطلع بالضغط المطوّل */
    class Lang(
        val name: String,
        val rows: List<List<String>>,
        val hasCase: Boolean,
        val alts: Map<String, String> = emptyMap()
    )

    private fun s(x: String) = x.map { it.toString() }

    // لإضافة لغة جديدة: أضف Lang هنا (3 صفوف) وبس.
    val all = listOf(
        Lang(
            "English", listOf(s("qwertyuiop"), s("asdfghjkl"), s("zxcvbnm")), true,
            mapOf(
                "a" to "àáâäãåā", "e" to "èéêëēę", "i" to "ìíîïī", "o" to "òóôöõō",
                "u" to "ùúûüū", "y" to "ýÿ", "c" to "çć", "n" to "ñń", "s" to "ßśš",
                "." to ",?!;:'\"…-"
            )
        ),
        Lang(
            "العربية", listOf(s("ضصثقفغعهخحج"), s("شسيبلاتنمكط"), s("ذءؤرىةوزظد")), false,
            mapOf(
                "ا" to "أإآء", "ي" to "ئى", "و" to "ؤ", "ه" to "ة", "ت" to "ة",
                "ك" to "گ", "ج" to "چ", "ب" to "پ", "ف" to "ڤ", "ز" to "ژ",
                "ق" to "ڨ", "ر" to "ڕ",
                // التشكيل: فتحة ضمة كسرة شدة سكون تنوين×3 تطويل (ضغط مطوّل على ء)
                "ء" to "\u064E\u064F\u0650\u0651\u0652\u064B\u064C\u064D\u0640",
                "." to "،؟!؛:'\"…,?"
            )
        )
    )
}
