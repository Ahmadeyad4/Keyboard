package com.lightkb.keyboard

object Layouts {
    /** alts: الحرف -> الحروف البديلة اللي تطلع بالضغط المطوّل */
    class Lang(
        val name: String,
        val rows: List<List<String>>,
        val hasCase: Boolean,
        val alts: Map<String, String> = emptyMap(),
        /** لغة الكتابة الصوتية لهذا التخطيط */
        val locale: String = "en-US"
    )

    const val EN_DIGITS = "1234567890"
    const val AR_DIGITS = "١٢٣٤٥٦٧٨٩٠"

    /** نفس الرقم باللغة الثانية (1 ↔ ١)، أو null إذا النص مو رقم */
    fun otherDigit(x: String): String? {
        if (x.length != 1) return null
        val en = EN_DIGITS.indexOf(x[0])
        if (en >= 0) return AR_DIGITS[en].toString()
        val ar = AR_DIGITS.indexOf(x[0])
        return if (ar >= 0) EN_DIGITS[ar].toString() else null
    }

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
                "ا" to "أإآء", "ى" to "ئ", "و" to "ؤ", "ه" to "ة", "ت" to "ة",
                "ك" to "گ", "ج" to "چ", "ب" to "پ", "ف" to "ڤ", "ز" to "ژ",
                "ق" to "ڨ", "ر" to "ڕ",
                // التشكيل: فتحة ضمة كسرة شدة سكون تنوين×3 تطويل (ضغط مطوّل على ء)
                "ء" to "\u064E\u064F\u0650\u0651\u0652\u064B\u064C\u064D\u0640",
                "." to "،؟!؛:'\"…,?"
            ),
            locale = "ar-IQ"
        )
    )
}
