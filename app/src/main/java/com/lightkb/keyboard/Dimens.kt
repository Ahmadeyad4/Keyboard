package com.lightkb.keyboard

import android.content.Context
import kotlin.math.roundToInt

/**
 * كل قياسات الكيبورد بمكان واحد. صفحة التطبيق ولوحة المسنن داخل الكيبورد يقرون من هاي القائمة،
 * فإضافة قياس جديد = سطر واحد هنا (بعد إضافة get/set بـ Prefs.kt).
 *
 * key: اسم الإعداد المحفوظ (يُستخدم لإعادة الضبط). step: مقدار القفزة بأزرار − و + داخل الكيبورد.
 */
class Dimen(
    val key: String, val title: String,
    val lo: Int, val hi: Int, val step: Int, val unit: String,
    val get: (Context) -> Int, val set: (Context, Int) -> Unit,
    val emoji: Boolean = false, val sub: String = ""
) {
    fun label(v: Int) = if (unit == "%") "$v%" else "$v $unit"
}

object Dimens {
    private fun pct(v: Float) = (v * 100).roundToInt()

    val groups = listOf(
        "الكيبورد" to listOf(
        Dimen("scale", "ارتفاع الكيبورد", 70, 150, 5, "%",
            { pct(Prefs.scale(it)) }, { c, v -> Prefs.setScale(c, v / 100f) }, sub = "طول أزرار الكيبورد عمودياً. أكبر = أزرار أطول وأخطاء صفوف أقل، بس الصف العلوي يبعد عن إبهامك"),
        Dimen("landscape_scale", "ارتفاع الكيبورد (أفقي)", 70, 150, 5, "%",
            { pct(Prefs.landscapeScale(it)) }, { c, v -> Prefs.setLandscapeScale(c, v / 100f) }, sub = "ارتفاع الكيبورد من تدوّر الهاتف أفقياً. عادة أصغر من العمودي حتى ما يغطي الشاشة"),
        Dimen("width_pct", "عرض الكيبورد", 70, 100, 5, "%", Prefs::widthPct, Prefs::setWidthPct, sub = "شكد من عرض الشاشة ياخذ الكيبورد. أقل من 100% يصغّر الأزرار ويزيد الأخطاء، يفيد بس ليد وحدة"),
        ),
        "الأزرار" to listOf(
        Dimen("key_width_pct", "عرض الأزرار", 80, 120, 5, "%", Prefs::keyWidthPct, Prefs::setKeyWidthPct, sub = "عرض شكل الزر المرئي حول مركزه. أكبر = فراغات أقل بين الأزرار وشكل أعرض، ومكان اللمس يتبع الشكل"),
        Dimen("key_gap", "المسافة بين الأزرار", 0, 8, 1, "dp", Prefs::keyGap, Prefs::setKeyGap, sub = "الفراغ بين الأزرار. أصغر = أزرار أكبر، وأكبر = فصل أوضح بين حرف وحرف"),
        Dimen("key_radius", "استدارة الأزرار", 0, 100, 5, "%", Prefs::keyRadius, Prefs::setKeyRadius, sub = "استدارة زوايا الأزرار. 0 = زوايا حادة، و100% = أزرار دائرية تقريباً. شكل بس، ما يأثر على اللمس"),
        Dimen("key_border_width", "سمك حدود الأزرار", 0, 4, 1, "dp", Prefs::keyBorderWidth, Prefs::setKeyBorderWidth, sub = "سمك الخط حول كل زر. 0 = بدون حدود")
        ),
        "الحروف" to listOf(
        Dimen("font", "حجم الحروف", 70, 150, 5, "%",
            { pct(Prefs.font(it)) }, { c, v -> Prefs.setFont(c, v / 100f) }, sub = "حجم الحرف المرسوم على الزر. ما يغيّر حجم الزر نفسه ولا منطقة لمسه"),
        Dimen("hint_size_pct", "حجم الحروف البديلة", 70, 150, 5, "%", Prefs::hintSizePct, Prefs::setHintSizePct, sub = "حجم الحرف البديل الصغير اللي يظهر فوق الزر (أ إ ة گ چ)"),
        Dimen("emoji", "حجم الإيموجي", 70, 150, 5, "%",
            { pct(Prefs.emoji(it)) }, { c, v -> Prefs.setEmoji(c, v / 100f) }, emoji = true, sub = "حجم الإيموجي بشبكة الإيموجي")
        )
    )

    val all = groups.flatMap { it.second }

    /** يرجّع القياسات فقط للافتراضي (الألوان والباقي ما تتأثر) */
    fun reset(c: Context) {
        val e = Prefs.sp(c).edit()
        all.forEach { e.remove(it.key) }
        e.apply()
    }
}
