package com.lightkb.keyboard

import android.content.Context
import android.content.SharedPreferences
import kotlin.math.roundToInt

/**
 * كل إعدادات الكيبورد في مكان واحد (SharedPreferences باسم "kb").
 * كل إعداد له: قراءة، وكتابة مع تقييد القيمة بالمدى المسموح.
 * لإضافة إعداد جديد: أضف دالتين هنا، ثم صفاً في SettingsPage.kt.
 */
object Prefs {
    // نسخة وحدة محفوظة: getSharedPreferences مع كل قراءة إعداد كانت تكلّف وقتاً مع كل ضغطة
    private var cachedSp: SharedPreferences? = null
    fun sp(c: Context): SharedPreferences =
        cachedSp ?: c.applicationContext.getSharedPreferences("kb", Context.MODE_PRIVATE).also { cachedSp = it }

    private fun getI(c: Context, k: String, d: Int, lo: Int, hi: Int) = sp(c).getInt(k, d).coerceIn(lo, hi)
    private fun putI(c: Context, k: String, v: Int, lo: Int, hi: Int) = sp(c).edit().putInt(k, v.coerceIn(lo, hi)).apply()
    private fun getB(c: Context, k: String, d: Boolean) = sp(c).getBoolean(k, d)
    private fun putB(c: Context, k: String, v: Boolean) = sp(c).edit().putBoolean(k, v).apply()

    // ======================= الأحجام (نسب 0.7 – 1.5) =======================
    /** ارتفاع الكيبورد */
    fun scale(c: Context) = sp(c).getFloat("scale", 1f)
    fun setScale(c: Context, v: Float) = sp(c).edit().putFloat("scale", v.coerceIn(0.7f, 1.5f)).apply()
    /** حجم الحروف */
    fun font(c: Context) = sp(c).getFloat("font", 1f)
    fun setFont(c: Context, v: Float) = sp(c).edit().putFloat("font", v.coerceIn(0.7f, 1.5f)).apply()
    /** حجم الإيموجي */
    fun emoji(c: Context) = sp(c).getFloat("emoji", 1f)
    fun setEmoji(c: Context, v: Float) = sp(c).edit().putFloat("emoji", v.coerceIn(0.7f, 1.5f)).apply()
    /** كل ما كبّرت الإيموجي يقل عدد الأعمدة (8 بالحجم الطبيعي) */
    fun emojiCols(c: Context) = (8f / emoji(c)).roundToInt().coerceIn(5, 11)

    /** عرض الكيبورد كنسبة من عرض الشاشة (70 – 100) */
    fun widthPct(c: Context) = getI(c, "width_pct", 100, 70, 100)
    fun setWidthPct(c: Context, v: Int) = putI(c, "width_pct", v, 70, 100)
    /** محاذاة الكيبورد إذا كان أضيق من الشاشة: 0 وسط، 1 يسار، 2 يمين */
    fun align(c: Context) = getI(c, "align", 0, 0, 2)
    fun setAlign(c: Context, v: Int) = putI(c, "align", v, 0, 2)

    /** وضع يد وحدة: الكيبورد ينكمش لجهة حتى يوصله إبهام واحد */
    fun oneHand(c: Context) = getB(c, "one_hand", false)
    fun setOneHand(c: Context, v: Boolean) = putB(c, "one_hand", v)
    fun oneHandSide(c: Context) = getI(c, "one_hand_side", 0, 0, 1)   // 0 يمين، 1 يسار
    fun setOneHandSide(c: Context, v: Int) = putI(c, "one_hand_side", v, 0, 1)

    /** إكمال العبارات المتكررة بضغطة وحدة */
    /** اقتراح إكمال الكلمات والكلمة التالية بس — مستقل عن التصحيح والحاسبة والمراجعة */
    fun suggest(c: Context) = getB(c, "suggest", true)
    fun setSuggest(c: Context, v: Boolean) = putB(c, "suggest", v)
    fun phraseSuggest(c: Context) = getB(c, "phrase_suggest", true)
    fun setPhraseSuggest(c: Context, v: Boolean) = putB(c, "phrase_suggest", v)

    /** تعلّم اتجاه انحراف اللمس من التصحيحات واقتراح معايرة */
    fun calLearn(c: Context) = getB(c, "cal_learn", true)
    fun setCalLearn(c: Context, v: Boolean) = putB(c, "cal_learn", v)

    // ======================= المظهر =======================
    /** 0 حسب النظام، 1 فاتح، 2 داكن */
    fun themeMode(c: Context) = getI(c, "theme_mode", 0, 0, 2)
    fun setThemeMode(c: Context, v: Int) = putI(c, "theme_mode", v, 0, 2)
    /** رقم الثيم الجاهز، أو -1 = ثيم مخصص */
    fun themePreset(c: Context) = getI(c, "theme_preset", 0, -1, Themes.presets.size - 1)
    fun setThemePreset(c: Context, v: Int) = putI(c, "theme_preset", v, -1, Themes.presets.size - 1)

    /** ألوان الثيم المخصص (ARGB) */
    fun customBg(c: Context) = sp(c).getInt("c_bg", 0xFF12202F.toInt())
    fun customKey(c: Context) = sp(c).getInt("c_key", 0xFF22384F.toInt())
    fun customText(c: Context) = sp(c).getInt("c_text", 0xFFFFFFFF.toInt())
    fun customAccent(c: Context) = sp(c).getInt("c_accent", 0xFF4FC3F7.toInt())
    fun setCustom(c: Context, which: String, v: Int) = sp(c).edit().putInt("c_$which", v or 0xFF000000.toInt()).apply()

    /** استدارة الأزرار 0 – 100 (35 = الشكل الافتراضي) */
    fun keyRadius(c: Context) = getI(c, "key_radius", 35, 0, 100)
    fun setKeyRadius(c: Context, v: Int) = putI(c, "key_radius", v, 0, 100)
    /** المسافة بين الأزرار بالـ dp */
    fun keyGap(c: Context) = getI(c, "key_gap", 3, 0, 8)
    fun setKeyGap(c: Context, v: Int) = putI(c, "key_gap", v, 0, 8)
    /** شفافية الأزرار 30 – 100 % */
    fun keyAlpha(c: Context) = getI(c, "key_alpha", 100, 30, 100)
    fun setKeyAlpha(c: Context, v: Int) = putI(c, "key_alpha", v, 30, 100)
    /** نوع الخط: انظر Fonts.names */
    fun fontStyle(c: Context) = getI(c, "font_style", 0, 0, Fonts.names.size - 1)
    fun setFontStyle(c: Context, v: Int) = putI(c, "font_style", v, 0, Fonts.names.size - 1)
    /** إظهار الحرف البديل الصغير فوق الزر */
    fun hints(c: Context) = getB(c, "hints", true)
    fun setHints(c: Context, v: Boolean) = putB(c, "hints", v)

    /** بصمة المظهر: تتغير كلما تغيّر أي شي يؤثر على ألوان لوحات الكيبورد، حتى تُعاد بناؤها */
    fun themeSig(c: Context) =
        "${themeMode(c)}|${themePreset(c)}|${customBg(c)}|${customKey(c)}|${customText(c)}|${customAccent(c)}|${BgImage.stamp(c)}|${switchOnColor(c)}|${switchOffColor(c)}|${settingsAccent(c)}|${pressedColor(c)}|${shiftColor(c)}|${keyBorderColor(c)}|${hintColor(c)}"

    // ======================= الكتابة =======================
    /** صف أرقام فوق الحروف (طافي افتراضياً) */
    fun numRow(c: Context) = getB(c, "numrow", false)
    fun setNumRow(c: Context, v: Boolean) = putB(c, "numrow", v)
    /** شكل الأرقام على الأزرار: false = إنكليزية 123 (الافتراضي)، true = عربية ١٢٣ */
    fun arabicDigits(c: Context) = getB(c, "ar_digits", false)
    fun setArabicDigits(c: Context, v: Boolean) = putB(c, "ar_digits", v)
    /** الضغط المطوّل على الحرف لإظهار البدائل (شغّال افتراضياً) */
    fun longPress(c: Context) = getB(c, "longpress", true)
    fun setLongPress(c: Context, v: Boolean) = putB(c, "longpress", v)
    private var altsMigrated = false

    /** الحروف البديلة لمفتاح (بعد تعديل المستخدم)، أولها هو اللي ينكتب بالضغط المطوّل */
    fun alts(c: Context, lang: Layouts.Lang, key: String): String {
        // التشكيل والتطويل انتقلا من ء إلى د: نمسح تعديلات البدائل العربية
        // المحفوظة مرة وحدة حتى ما تغطي على الترتيب الجديد (الإنكليزية تبقى)
        if (!altsMigrated) {
            altsMigrated = true
            val p = sp(c)
            if (p.getInt("alts_defaults_v", 0) < 4) {
                val e = p.edit()
                for (k in p.all.keys) {
                    if (k.startsWith("alts_العربية_")) e.remove(k)
                }
                e.putInt("alts_defaults_v", 4).apply()
            }
        }
        return sp(c).getString("alts_${lang.name}_$key", null) ?: lang.alts[key] ?: ""
    }
    fun setAlts(c: Context, lang: Layouts.Lang, key: String, v: String) =
        sp(c).edit().putString("alts_${lang.name}_$key", v).apply()
    fun resetAlts(c: Context, lang: Layouts.Lang, key: String) =
        sp(c).edit().remove("alts_${lang.name}_$key").apply()
    /** 0 = اللون الأساسي (نفس أزرار الشريط) */
    fun sugColor(c: Context) = sp(c).getInt("sug_color", 0)
    fun setSugColor(c: Context, v: Int) = sp(c).edit().putInt("sug_color", v).apply()
    /** مدة الضغط المطوّل بالميلي ثانية */
    fun longPressDelay(c: Context) = getI(c, "lp_delay", 400, 200, 800)
    fun setLongPressDelay(c: Context, v: Int) = putI(c, "lp_delay", v, 200, 800)
    /** حرف كبير تلقائياً بأول الحقل */
    fun autoCap(c: Context) = getB(c, "autocap", true)
    fun setAutoCap(c: Context, v: Boolean) = putB(c, "autocap", v)
    /** مسافتين = نقطة + مسافة */
    fun doubleSpace(c: Context) = getB(c, "dspace", false)
    fun setDoubleSpace(c: Context, v: Boolean) = putB(c, "dspace", v)
    /** منع المسافة المزدوجة بالغلط — مستقل عن التصحيح الذكي */
    fun preventDoubleSpace(c: Context) = getB(c, "prevent_dspace", true)
    fun setPreventDoubleSpace(c: Context, v: Boolean) = putB(c, "prevent_dspace", v)
    /** عرض زر الحذف كنسبة من عرض حرف (140 = أكبر من الحرف بـ40%) */
    fun delWidth(c: Context) = getI(c, "del_width", 140, 90, 200)
    fun setDelWidth(c: Context, v: Int) = putI(c, "del_width", v, 90, 200)
    /** مفتاح الإيموجي بالصف السفلي */
    fun emojiKey(c: Context) = getB(c, "emoji_key", true)
    fun setEmojiKey(c: Context, v: Boolean) = putB(c, "emoji_key", v)
    /** بقاء لوحة الحافظة مفتوحة بعد اللصق منها (شغّال افتراضياً) */
    fun clipNumbering(c: Context) = getB(c, "clip_numbering", true)
    fun setClipNumbering(c: Context, v: Boolean) = putB(c, "clip_numbering", v)
    fun clipBumpTop(c: Context) = getB(c, "clip_bump_top", true)
    fun setClipBumpTop(c: Context, v: Boolean) = putB(c, "clip_bump_top", v)
    fun clipStayOpen(c: Context) = getB(c, "clip_stay_open", true)
    fun setClipStayOpen(c: Context, v: Boolean) = putB(c, "clip_stay_open", v)
    /** إعادة فتح الكيبورد على الحافظة إذا التطبيق سكّره بعد الإرسال (شغّال افتراضياً) */
    fun keepOpenAfterSend(c: Context) = getB(c, "keep_open_after_send", true)
    fun setKeepOpenAfterSend(c: Context, v: Boolean) = putB(c, "keep_open_after_send", v)
    /** الكتابة بالتمرير على الحروف (طافية افتراضياً) */
    fun swipeTyping(c: Context) = getB(c, "swipe_typing_v2", false)
    fun setSwipeTyping(c: Context, v: Boolean) = putB(c, "swipe_typing_v2", v)
    /** التصحيح التلقائي عند المسافة/الترقيم (طافي افتراضياً حتى ما يغيّر كلماتك بدون ما تنتبه) */
    fun autocorrect(c: Context) = getB(c, "autocorrect_v2", false)
    fun setAutocorrect(c: Context, v: Boolean) = putB(c, "autocorrect_v2", v)
    /** التصحيح الذكي مثل سامسونغ/Gboard: يخمّن الحرف المقصود من الكلمة إذا نزل الإصبع على جاره،
     *  ويمنع المسافة المزدوجة. شغّال افتراضياً، ويظهر زر تراجع إذا غيّر شيئاً. */
    fun smartFix(c: Context) = getB(c, "smart_fix_v1", true)
    fun setSmartFix(c: Context, v: Boolean) = putB(c, "smart_fix_v1", v)
    /** عرض الأزرار كنسبة: 80 أضيق – 120 أعرض (100 = الطبيعي) */
    fun keyWidthPct(c: Context) = getI(c, "key_width_pct", 100, 80, 120)
    fun setKeyWidthPct(c: Context, v: Int) = putI(c, "key_width_pct", v, 80, 120)
    // ألوان مخصصة (0 = الافتراضي من الثيم)
    fun switchOnColor(c: Context) = sp(c).getInt("switch_on_color", 0)
    fun setSwitchOnColor(c: Context, v: Int) = sp(c).edit().putInt("switch_on_color", v).apply()
    fun switchOffColor(c: Context) = sp(c).getInt("switch_off_color", 0)
    fun setSwitchOffColor(c: Context, v: Int) = sp(c).edit().putInt("switch_off_color", v).apply()
    fun settingsAccent(c: Context) = sp(c).getInt("settings_accent", 0)
    fun setSettingsAccent(c: Context, v: Int) = sp(c).edit().putInt("settings_accent", v).apply()
    fun pressedColor(c: Context) = sp(c).getInt("pressed_color", 0)
    fun setPressedColor(c: Context, v: Int) = sp(c).edit().putInt("pressed_color", v).apply()
    fun shiftColor(c: Context) = sp(c).getInt("shift_color", 0)
    fun setShiftColor(c: Context, v: Int) = sp(c).edit().putInt("shift_color", v).apply()
    fun keyBorderColor(c: Context) = sp(c).getInt("key_border_color", 0)
    fun setKeyBorderColor(c: Context, v: Int) = sp(c).edit().putInt("key_border_color", v).apply()
    fun hintColor(c: Context) = sp(c).getInt("hint_color", 0)
    fun setHintColor(c: Context, v: Int) = sp(c).edit().putInt("hint_color", v).apply()
    /** سمك حدود الأزرار بالـ dp (0 = بدون حدود) */
    fun keyBorderWidth(c: Context) = getI(c, "key_border_width", 0, 0, 4)
    fun setKeyBorderWidth(c: Context, v: Int) = putI(c, "key_border_width", v, 0, 4)
    fun keyShadow(c: Context) = getB(c, "key_shadow", false)
    fun setKeyShadow(c: Context, v: Boolean) = putB(c, "key_shadow", v)
    /** حجم الحرف البديل الصغير كنسبة */
    fun hintSizePct(c: Context) = getI(c, "hint_size_pct", 100, 70, 150)
    fun setHintSizePct(c: Context, v: Int) = putI(c, "hint_size_pct", v, 70, 150)
    /** شفافية خلفية الكيبورد 30 – 100 % */
    fun bgAlpha(c: Context) = getI(c, "bg_alpha", 100, 30, 100)
    fun setBgAlpha(c: Context, v: Int) = putI(c, "bg_alpha", v, 30, 100)
    /** ارتفاع الكيبورد بالوضع الأفقي (نسبة مستقلة) */
    fun landscapeScale(c: Context) = sp(c).getFloat("landscape_scale", 0.85f)
    fun setLandscapeScale(c: Context, v: Float) = sp(c).edit().putFloat("landscape_scale", v.coerceIn(0.7f, 1.5f)).apply()
    /** تكرار الحذف عند الضغط المطوّل: كل كم ميلي ثانية (الأقل = أسرع) */
    fun deleteRepeatMs(c: Context) = getI(c, "delete_repeat_ms", 45, 25, 120)
    fun setDeleteRepeatMs(c: Context, v: Int) = putI(c, "delete_repeat_ms", v, 25, 120)
    /** مدة الاحتفاظ بالحافظة: 0 دائماً، 1 يوم، 2 أسبوع، 3 شهر */
    fun clipRetention(c: Context) = getI(c, "clip_retention", 0, 0, 3)
    fun setClipRetention(c: Context, v: Int) = putI(c, "clip_retention", v, 0, 3)
    /** حفظ لقطات الشاشة الجديدة تلقائياً بالحافظة (يحتاج إذن الصور) */
    fun clipScreenshots(c: Context) = getB(c, "clip_screenshots", true)
    fun setClipScreenshots(c: Context, v: Boolean) = putB(c, "clip_screenshots", v)
    /** اقتراح إيموجي بشريط الكلمات أثناء الكتابة */
    fun emojiSuggest(c: Context) = getB(c, "emoji_suggest", true)
    fun setEmojiSuggest(c: Context, v: Boolean) = putB(c, "emoji_suggest", v)
    fun clipSaveImages(c: Context) = getB(c, "clip_save_images", true)
    fun setClipSaveImages(c: Context, v: Boolean) = putB(c, "clip_save_images", v)
    /** فقاعة معاينة الحرف فوق الإصبع (تفيد الأصابع الكبيرة) */
    fun keyPreview(c: Context) = getB(c, "key_preview", true)
    fun setKeyPreview(c: Context, v: Boolean) = putB(c, "key_preview", v)
    /** معايرة إزاحة اللمس بالـ dp: إذا لمستك تنزاح دائماً لجهة، عوّضها من هنا */
    fun touchOffsetX(c: Context) = getI(c, "touch_offset_x", 0, -12, 12)
    fun setTouchOffsetX(c: Context, v: Int) = putI(c, "touch_offset_x", v, -12, 12)
    fun touchOffsetY(c: Context) = getI(c, "touch_offset_y", 0, -12, 12)
    fun setTouchOffsetY(c: Context, v: Int) = putI(c, "touch_offset_y", v, -12, 12)
    /** لغة الكتابة الصوتية: 0 حسب لغة الكيبورد، 1 عربي عراقي، 2 English */
    fun voiceLang(c: Context) = getI(c, "voice_lang", 0, 0, 2)
    fun setVoiceLang(c: Context, v: Int) = putI(c, "voice_lang", v, 0, 2)
    fun voiceIraqi(c: Context) = getB(c, "voice_iraqi", true)
    fun setVoiceIraqi(c: Context, v: Boolean) = putB(c, "voice_iraqi", v)
    fun voiceEngine(c: Context) = getI(c, "voice_engine", 0, 0, 1)
    fun setVoiceEngine(c: Context, v: Int) = putI(c, "voice_engine", v, 0, 1)
    fun micBottom(c: Context) = getB(c, "mic_bottom", true)
    fun setMicBottom(c: Context, v: Boolean) = putB(c, "mic_bottom", v)
    fun voiceHold(c: Context) = getB(c, "voice_hold", true)
    fun setVoiceHold(c: Context, v: Boolean) = putB(c, "voice_hold", v)
    fun micSide(c: Context) = getI(c, "mic_side", 0, 0, 1)
    fun setMicSide(c: Context, v: Int) = putI(c, "mic_side", v, 0, 1)
    fun emailSuggest(c: Context) = getB(c, "email_suggest", true)
    fun setEmailSuggest(c: Context, v: Boolean) = putB(c, "email_suggest", v)

    // ======================= اللغات =======================
    /** تبديل اللغة: 0 = سحب المسافة + زر 🌐، 1 = سحب المسافة فقط، 2 = زر 🌐 فقط */
    fun langMode(c: Context) = getI(c, "langmode", 0, 0, 2)
    fun setLangMode(c: Context, v: Int) = putI(c, "langmode", v, 0, 2)
    fun lang(c: Context) = sp(c).getInt("lang", 0)
    fun setLang(c: Context, i: Int) = sp(c).edit().putInt("lang", i).apply()
    /** اللغة اللي يفتح بها الكيبورد: -1 = آخر لغة استخدمتها */
    fun startLang(c: Context) = getI(c, "start_lang", -1, -1, Layouts.all.size - 1)
    fun setStartLang(c: Context, v: Int) = putI(c, "start_lang", v, -1, Layouts.all.size - 1)

    private fun langMask(c: Context) = sp(c).getInt("lang_mask", -1)
    /** أرقام اللغات المفعّلة (دايماً فيها لغة وحدة على الأقل) */
    fun enabledLangs(c: Context): List<Int> {
        val m = langMask(c)
        val l = Layouts.all.indices.filter { ((m shr it) and 1) == 1 }
        return if (l.isEmpty()) listOf(0) else l
    }
    fun isLangEnabled(c: Context, i: Int) = i in enabledLangs(c)
    /** يرجع false إذا الطلب يترك الكيبورد بدون أي لغة (ما يُنفَّذ) */
    fun setLangEnabled(c: Context, i: Int, on: Boolean): Boolean {
        var m = Layouts.all.indices.filter { isLangEnabled(c, it) }.fold(0) { a, x -> a or (1 shl x) }
        m = if (on) m or (1 shl i) else m and (1 shl i).inv()
        if (m == 0) return false
        sp(c).edit().putInt("lang_mask", m).apply()
        return true
    }

    // ======================= الاهتزاز والصوت =======================
    fun vibrate(c: Context) = getB(c, "vibrate", true)
    fun setVibrate(c: Context, v: Boolean) = putB(c, "vibrate", v)
    /** قوة الاهتزاز 1 خفيف، 2 متوسط، 3 قوي */
    fun vibStrength(c: Context) = getI(c, "vib_strength", 2, 1, 3)
    fun setVibStrength(c: Context, v: Int) = putI(c, "vib_strength", v, 1, 3)
    fun sound(c: Context) = getB(c, "sound", false)
    fun setSound(c: Context, v: Boolean) = putB(c, "sound", v)
    /** مستوى صوت الضغط 10 – 100 */
    fun soundVol(c: Context) = getI(c, "sound_vol", 50, 10, 100)
    fun setSoundVol(c: Context, v: Int) = putI(c, "sound_vol", v, 10, 100)

    // ======================= شريط الأدوات =======================
    fun toolbarShow(c: Context) = getB(c, "toolbar_show", true)
    fun setToolbarShow(c: Context, v: Boolean) = putB(c, "toolbar_show", v)

    // ======================= الإيموجي الأخيرة =======================
    /** آخر الإيموجي المستخدمة (الأحدث أولاً، أقصى 32) */
    fun recentEmoji(c: Context): List<String> =
        (sp(c).getString("recent_emoji", "") ?: "").split('\n').filter { it.isNotEmpty() }
    fun pushRecentEmoji(c: Context, e: String) {
        val l = ArrayList(recentEmoji(c))
        l.remove(e); l.add(0, e)
        while (l.size > 32) l.removeAt(l.size - 1)
        sp(c).edit().putString("recent_emoji", l.joinToString("\n")).apply()
    }

    /** يرجّع كل الإعدادات للافتراضي (يبقي الإيموجي الأخيرة واللغة الحالية) ويمسح صورة الخلفية */
    fun resetAll(c: Context) {
        val keep = setOf("recent_emoji", "lang")
        val e = sp(c).edit()
        for (k in sp(c).all.keys) if (k !in keep) e.remove(k)
        e.apply()
        BgImage.delete(c)
    }
}
