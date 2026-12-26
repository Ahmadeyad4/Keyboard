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
                // الصف الأول: رموز مثل الصورة، والحروف المزيّنة القديمة بعد الرمز
                "q" to "+", "w" to "×", "e" to "÷èéêëēę", "r" to "=", "t" to "/",
                "y" to "-ýÿ", "u" to "<ùúûüū", "i" to ">ìíîïī", "o" to "[òóôöõō", "p" to "]",
                // الصف الثاني
                "a" to "!àáâäãåā", "s" to "@ßśš", "d" to "#", "f" to "\$", "g" to "%",
                "h" to "&", "j" to "*", "k" to "(", "l" to ")",
                // الصف الثالث
                "z" to "-", "x" to "'", "c" to "\"çć", "v" to ":", "b" to ";",
                "n" to ",ñń", "m" to "?",
                "." to ",?!;:'\"…-"
            )
        ),
        Lang(
            "العربية", listOf(s("ضصثقفغعهخحج"), s("شسيبلاتنمكط"), s("ذءؤرىةوزظد")), false,
            mapOf(
                // الصف الأول: رموز وحروف بديلة مثل كيبوردات سامسونغ
                "ض" to "+", "ص" to "×", "ث" to "÷", "ق" to "=ڨ", "ف" to "/ڤ",
                "غ" to "-", "ع" to "<", "ه" to ">ة", "خ" to "[", "ح" to "]", "ج" to "چ",
                // الصف الثاني
                "ش" to "!", "س" to "@", "ي" to "#", "ب" to "\$پ", "ل" to "%",
                "ا" to "أإآء", "ت" to "^ة", "ن" to "&", "م" to "*", "ك" to "گ", "ط" to ")",
                // الصف الثالث
                "ذ" to "-", "ء" to "'",
                "ؤ" to "\"", "ر" to ":ڕ", "ى" to "ئ", "ة" to "؛",
                "و" to "،ؤ", "ز" to "؟ژ", "ظ" to "\\",
                // التشكيل والتطويل على د (بديلها كان "-" مكرراً مع ذ)
                "د" to "\u064E\u064F\u0650\u0651\u0652\u064B\u064C\u064D\u0640",
                "." to "،؟!؛:'\"…,?"
            ),
            locale = "ar-IQ"
        )
    )
}
