package com.lightkb.keyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/**
 * صفحة الإعدادات الكاملة (داخل التطبيق). كل صف يحفظ بـ Prefs مباشرة، والكيبورد الحقيقي يقرأها.
 *
 * onChange(emoji): يُستدعى بعد أي تغيير حتى تتحدّث المعاينة الحية (emoji=true: اعرض شبكة الإيموجي).
 * onRebuild(): تغيير يحتاج إعادة بناء الصفحة كاملة (ألوان الثيم مثلاً).
 * onPickBg(): فتح معرض الصور لاختيار خلفية.
 *
 * لإضافة إعداد جديد: أضف دالتي get/set بـ Prefs.kt، ثم صفاً (switchRow / sliderRow / choiceRow) بالقسم المناسب هنا،
 * وإذا يؤثر على الرسم اقرأه من KeyboardView.applyTheme() أو build().
 */
class SettingsPage(
    private val act: Activity,
    private val onChange: (emoji: Boolean) -> Unit,
    private val onRebuild: () -> Unit,
    private val onPickBg: () -> Unit,
    private val page: Int,
    private val onOpen: (Int) -> Unit
) : LinearLayout(act) {

    private val c = Colors(act)
    private val ui = ListUi(act, c, false)
    private val toolbarCard = ui.card()
    private val pct: (Int) -> String = { "$it%" }

    companion object {
        const val MAIN = 0
        const val LOOK = 1
        const val SIZE = 2
        const val TYPING = 3
        const val LANGS = 4
        const val SOUND = 5
        const val TOOLBAR = 6
        const val GENERAL = 7
        const val LANG_LIST = 8
        const val KEYS = 9
        const val CLIP = 10

        val titles = listOf(
            "الإعدادات", "🎨 المظهر", "📐 القياسات", "⌨️ الكتابة", "🌐 اللغات",
            "🔊 الصوت والاهتزاز", "🧰 شريط الأدوات", "⚙️ عام", "✍️ لغات الكتابة",
            "🔤 الأزرار والحروف البديلة", "📋 الحافظة"
        )
    }

    init {
        orientation = VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_RTL   // العنوان يمين والمفتاح يسار

        when (page) {
            MAIN -> {
                searchBox()
                category(LOOK, "الثيم والخلفية والخط والألوان")
                category(SIZE, "الارتفاع والعرض والمسافة والاستدارة وأحجام الحروف")
                category(KEYS, "صف الأرقام ومفتاح الإيموجي والحروف البديلة")
                category(TYPING, "الاقتراحات والتصحيح والتمرير والاختصارات")
                category(CLIP, "مدة الاحتفاظ والصور وبقاء اللوحة مفتوحة")
                category(LANGS, "لغات الكتابة وطريقة التبديل")
                category(SOUND, "صوت الضغط والاهتزاز")
                category(TOOLBAR, "إظهار الأزرار وترتيبها")
                category(GENERAL, "التحديث وإعادة الضبط")
            }
            LOOK -> {
                section("الثيم والخط") { appearance(it) }
                section("الألوان والشفافية") { colorOptions(it) }
                section("متقدم (ألوان صفحة الإعدادات)") { advanced(it) }
            }
            SIZE -> dimensions()
            KEYS -> { section("الأزرار") { keyRows(it) }; section("الحروف البديلة") { altOptions(it) } }
            CLIP -> section("الحافظة") { clipboard(it) }
            TYPING -> section("الكتابة") { typing(it) }
            LANGS -> section("اللغات") { languages(it) }
            SOUND -> section("الاهتزاز والصوت") { feedback(it) }
            TOOLBAR -> {
                section("شريط الأدوات") {
                    switchRow(it, "إظهار شريط الأدوات", "الصف العلوي فوق الحروف", Prefs.toolbarShow(act)) { v -> Prefs.setToolbarShow(act, v) }
                }
                addView(toolbarCard, LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(10) })
                fillToolbar()
            }
            GENERAL -> { section("السرعة") { speedCheck(it) }; section("إعادة الضبط") { reset(it) } }
            LANG_LIST -> section("فعّل اللغات اللي تكتب بيها") { languageList(it) }
        }
    }

    /** بحث داخل الإعدادات: اكتب اسم الإعداد ويطلع لك القسم مالته */
    private fun searchBox() {
        val index = listOf(
            "الثيم" to LOOK, "صورة الخلفية" to LOOK, "نوع الخط" to LOOK, "لون الاقتراحات" to LOOK, "لون الزر المضغوط" to LOOK, "لون Shift" to LOOK, "لون حدود الأزرار" to LOOK, "ظل الأزرار" to LOOK, "شفافية الأزرار" to LOOK, "شفافية خلفية الكيبورد" to LOOK, "لون التفعيل" to LOOK, "لون الإطفاء" to LOOK, "لون تمييز الإعدادات" to LOOK,
            "ارتفاع الكيبورد" to SIZE, "ارتفاع الكيبورد أفقي" to SIZE, "عرض الكيبورد" to SIZE, "محاذاة الكيبورد" to SIZE, "عرض الأزرار" to SIZE, "المسافة بين الأزرار" to SIZE, "استدارة الأزرار" to SIZE, "سمك حدود الأزرار" to SIZE, "حجم الحروف" to SIZE, "حجم الحروف البديلة" to SIZE, "حجم الإيموجي" to SIZE,
            "صف الأرقام" to KEYS, "شكل الأرقام العربية" to KEYS, "مفتاح الإيموجي" to KEYS, "الحرف البديل الصغير" to KEYS, "لون الحرف البديل" to KEYS, "الحروف البديلة" to KEYS, "الضغط المطوّل ومدته" to KEYS,
            "اقتراح الكلمات" to TYPING, "التصحيح التلقائي" to TYPING, "التصحيح الذكي" to TYPING, "الكتابة بالتمرير" to TYPING, "حرف كبير تلقائياً" to TYPING, "نقطة بمسافتين" to TYPING, "سرعة تكرار الحذف" to TYPING, "معاينة الحرف" to TYPING, "معايرة اللمس" to TYPING, "أزرار كبيرة" to SIZE, "الكتابة الصوتية" to TYPING, "القاموس الشخصي" to TYPING, "الاختصارات" to TYPING,
            "الحافظة" to CLIP, "مدة الاحتفاظ بالحافظة" to CLIP, "حفظ صور الحافظة" to CLIP, "بقاء الحافظة مفتوحة بعد اللصق" to CLIP, "بقاء الكيبورد مفتوحاً بعد الإرسال" to CLIP,
            "لغات الكتابة" to LANGS, "تبديل اللغة" to LANGS,
            "الاهتزاز" to SOUND, "صوت الضغط" to SOUND,
            "شريط الأدوات" to TOOLBAR, "ترتيب الأزرار" to TOOLBAR,
            "إعادة ضبط" to GENERAL, "التحديث" to GENERAL, "وضع يد وحدة" to SIZE, "فحص السرعة" to GENERAL, "معايرة مقترحة" to TYPING, "إكمال العبارات" to TYPING
        )
        val card = ui.card()
        val results = LinearLayout(act).apply { orientation = VERTICAL }
        val input = android.widget.EditText(act).apply {
            hint = "🔍 ابحث بالإعدادات…"
            textSize = 15f
            setTextColor(c.ui); setHintTextColor(c.sub)
            background = null
            setPadding(act.dp(16), act.dp(14), act.dp(16), act.dp(14))
        }
        fun norm(t: String) = t.replace("ة", "ه").replace("إ", "ا").replace("أ", "ا").trim()
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c2: Int) {
                results.removeAllViews()
                val q = norm(s?.toString() ?: "")
                if (q.isEmpty()) return
                for ((name, target) in index.filter { norm(it.first).contains(q) }) {
                    results.addView(ui.row(name, titles[target], ui.chevron()) { onOpen(target) }.view)
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        card.addView(input)
        card.addView(results)
        addView(card, LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(10) })
    }

    /** مستطيل مستقل لكل قسم بالصفحة الرئيسية */
    private fun category(target: Int, sub: String) {
        val card = ui.card()
        ui.add(card, ui.row(titles[target], sub, ui.chevron()) { onOpen(target) }.view)
        addView(card, LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(10) })
    }

    // ------------------------------------------------------------ مساعدات

    private fun section(title: String, fill: (LinearLayout) -> Unit) {
        addView(ui.header(title))
        val card = ui.card()
        fill(card)
        addView(card, LayoutParams(MATCH, WRAP))
    }

    private fun dialogTheme() =
        if (c.night) android.R.style.Theme_DeviceDefault_Dialog_Alert
        else android.R.style.Theme_DeviceDefault_Light_Dialog_Alert

    private fun switchRow(card: LinearLayout, title: String, sub: String?, init: Boolean, rebuild: Boolean = false, set: (Boolean) -> Unit) {
        val sw = ui.switch(init) { set(it); if (rebuild) onRebuild() else onChange(false) }
        ui.add(card, ui.row(title, sub, sw) { sw.toggle() }.view)
    }

    /** صف اختيار من قائمة: يفتح نافذة، والخيار الحالي يظهر تحت العنوان */
    private fun choiceRow(
        card: LinearLayout, title: String, labels: List<String>,
        get: () -> Int, set: (Int) -> Unit, rebuild: Boolean = false, explain: String? = null
    ) {
        lateinit var r: RowViews
        r = ui.row(title, labels[get().coerceIn(0, labels.size - 1)], ui.chevron()) {
            fun showChoices() {
                AlertDialog.Builder(act, dialogTheme()).setTitle(title)
                    .setSingleChoiceItems(labels.toTypedArray(), get()) { d, i ->
                        d.dismiss()
                        set(i)
                        if (rebuild) onRebuild() else { r.sub.text = labels[i]; onChange(false) }
                    }
                    .setNegativeButton("إلغاء", null)
                    .show()
            }
            // الشرح والخيارات ما يجتمعون بنافذة وحدة بأندرويد، فالشرح أولاً وبعده الاختيار
            if (explain != null) {
                AlertDialog.Builder(act, dialogTheme()).setTitle(title)
                    .setMessage(explain)
                    .setPositiveButton("اختيار") { _, _ -> showChoices() }
                    .setNegativeButton("إلغاء", null)
                    .show()
            } else showChoices()
        }
        ui.add(card, r.view)
    }

    /** شريط قيمة بين lo و hi. emoji=true: المعاينة تعرض الإيموجي أثناء السحب */
    private fun sliderRow(
        card: LinearLayout, title: String, lo: Int, hi: Int, cur: Int,
        fmt: (Int) -> String, emoji: Boolean = false, sub: String? = null, set: (Int) -> Unit
    ) {
        val box = LinearLayout(act).apply {
            orientation = VERTICAL
            setPadding(act.dp(16), act.dp(12), act.dp(16), act.dp(6))
        }
        val top = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
        val t = TextView(act).apply {
            text = title; textSize = 16f; setTextColor(c.ui)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val v = TextView(act).apply { text = fmt(cur.coerceIn(lo, hi)); textSize = 13f; setTextColor(c.accent) }
        top.addView(t, LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(v, LinearLayout.LayoutParams(WRAP, WRAP))
        val sb = SeekBar(act).apply {
            layoutDirection = View.LAYOUT_DIRECTION_LTR   // الأصغر يسار دايماً
            setMax(hi - lo)
            progress = cur.coerceIn(lo, hi) - lo
            progressTintList = ColorStateList.valueOf(c.settingsAccent)
            thumbTintList = ColorStateList.valueOf(c.settingsAccent)
        }
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                val x = lo + p
                v.text = fmt(x)
                set(x)
                onChange(emoji)
            }
            override fun onStartTrackingTouch(s: SeekBar?) { onChange(emoji) }
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        box.addView(top, LinearLayout.LayoutParams(MATCH, WRAP))
        if (sub != null) box.addView(TextView(act).apply {
            text = sub; textSize = 13f; setTextColor(c.accent)
            setPadding(0, act.dp(2), 0, 0)
        }, LinearLayout.LayoutParams(MATCH, WRAP))
        box.addView(sb, LinearLayout.LayoutParams(MATCH, WRAP))
        ui.add(card, box)
    }

    // ------------------------------------------------------------ المظهر

    private fun appearance(card: LinearLayout) {
        choiceRow(card, "وضع الثيم", listOf("حسب النظام", "فاتح", "داكن"),
            { Prefs.themeMode(act) }, { Prefs.setThemeMode(act, it) }, rebuild = true,
            explain = "حسب النظام يعني الكيبورد يتبع وضع الهاتف الليلي والنهاري تلقائياً")

        ui.add(card, themePicker())

        if (Prefs.themePreset(act) < 0) {
            colorRow(card, "لون الخلفية", "bg", Prefs.customBg(act))
            colorRow(card, "لون الأزرار", "key", Prefs.customKey(act))
            colorRow(card, "لون الحروف", "text", Prefs.customText(act))
            colorRow(card, "لون التمييز", "accent", Prefs.customAccent(act))
        }

        lateinit var bgRow: RowViews
        bgRow = ui.row("صورة الخلفية", if (BgImage.has(act)) "مفعّلة" else "بدون صورة", ui.chevron()) {
            if (!BgImage.has(act)) onPickBg()
            else AlertDialog.Builder(act, dialogTheme()).setTitle("صورة الخلفية")
                .setItems(arrayOf("اختيار صورة أخرى", "إزالة الصورة")) { _, i ->
                    if (i == 0) onPickBg() else { BgImage.delete(act); onRebuild() }
                }
                .setNegativeButton("إلغاء", null)
                .show()
        }
        ui.add(card, bgRow.view)
        choiceRow(card, "نوع الخط", Fonts.names, { Prefs.fontStyle(act) }, { Prefs.setFontStyle(act, it) }, explain = "خط الحروف على الأزرار. شكل بس، ما يأثر على الكتابة ولا السرعة")
    }

    private fun colorOptions(card: LinearLayout) {
        val sug = Prefs.sugColor(act)
        ui.add(card, ui.row("لون الاقتراحات", if (sug == 0) "الأساسي" else hex(sug), ui.chevron()) {
            AlertDialog.Builder(act, dialogTheme()).setTitle("لون الاقتراحات")
                .setItems(arrayOf("الأساسي (مثل أزرار الشريط)", "اختيار لون")) { _, i ->
                    if (i == 0) { Prefs.setSugColor(act, 0); onRebuild() }
                    else colorDialog("لون الاقتراحات", if (sug == 0) c.special else sug) { col ->
                        Prefs.setSugColor(act, col); onRebuild()
                    }
                }
                .show()
        }.view)
        genericColorRow(card, "لون الزر المضغوط", Prefs.pressedColor(act), c.pressed) { Prefs.setPressedColor(act, it) }
        genericColorRow(card, "لون Shift المفعّل", Prefs.shiftColor(act), c.pressed) { Prefs.setShiftColor(act, it) }
        genericColorRow(card, "لون حدود الأزرار", Prefs.keyBorderColor(act), c.text) { Prefs.setKeyBorderColor(act, it) }
        switchRow(card, "ظل الأزرار", "ظل خفيف تحت كل زر", Prefs.keyShadow(act)) { Prefs.setKeyShadow(act, it) }
        sliderRow(card, "شفافية الأزرار", 30, 100, Prefs.keyAlpha(act), pct, sub = "شكد تبين الخلفية من ورا الأزرار. أقل = أزرار أشف") { Prefs.setKeyAlpha(act, it) }
        sliderRow(card, "شفافية خلفية الكيبورد", 30, 100, Prefs.bgAlpha(act), pct, sub = "شكد يبين التطبيق اللي ورا الكيبورد. أقل = خلفية أشف") { Prefs.setBgAlpha(act, it) }
    }

    private fun advanced(card: LinearLayout) {
        genericColorRow(card, "لون التفعيل (السويتشات)", Prefs.switchOnColor(act), c.settingsAccent) { Prefs.setSwitchOnColor(act, it) }
        genericColorRow(card, "لون الإطفاء (السويتشات)", Prefs.switchOffColor(act), 0xFF9E9EA3.toInt()) { Prefs.setSwitchOffColor(act, it) }
        genericColorRow(card, "لون تمييز الإعدادات", Prefs.settingsAccent(act), c.accent) { Prefs.setSettingsAccent(act, it) }
    }

    /** صف الثيمات الجاهزة + «مخصص» */
    private fun themePicker(): View {
        val row = LinearLayout(act).apply {
            setPadding(act.dp(12), act.dp(12), act.dp(12), act.dp(12))
        }
        val cur = Prefs.themePreset(act)
        for (i in -1 until Themes.presets.size) {
            val pal = if (i < 0) Themes.custom(act)
            else Themes.presets[i].let { if (c.night) it.dark else it.light }
            val name = if (i < 0) "مخصص" else Themes.presets[i].name
            val item = LinearLayout(act).apply {
                orientation = VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(act.dp(4), 0, act.dp(4), 0)
                setOnClickListener { Prefs.setThemePreset(act, i); onRebuild() }
            }
            item.addView(ThemeChip(pal, i == cur), LinearLayout.LayoutParams(act.dp(76), act.dp(54)))
            item.addView(TextView(act).apply {
                text = name; textSize = 11f; gravity = Gravity.CENTER
                setTextColor(if (i == cur) c.accent else c.sub)
                setPadding(0, act.dp(4), 0, 0)
            })
            row.addView(item, LinearLayout.LayoutParams(WRAP, WRAP))
        }
        return HorizontalScrollView(act).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
    }

    /** معاينة صغيرة لثيم: خلفية + أزرار + لون التمييز */
    private inner class ThemeChip(private val pal: Palette, private val selected: Boolean) : View(act) {
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val r = RectF()

        override fun onDraw(cv: Canvas) {
            val w = width.toFloat(); val h = height.toFloat()
            val rad = act.dp(12).toFloat()
            p.style = Paint.Style.FILL
            p.color = pal.bg
            r.set(0f, 0f, w, h)
            cv.drawRoundRect(r, rad, rad, p)
            val m = w * 0.1f; val g = w * 0.05f
            val kw = (w - 2 * m - 2 * g) / 3f
            val kh = h * 0.2f
            var y = h * 0.14f
            p.color = pal.key
            for (row in 0..1) {
                for (i in 0..2) {
                    val l = m + i * (kw + g)
                    r.set(l, y, l + kw, y + kh)
                    cv.drawRoundRect(r, kh * 0.3f, kh * 0.3f, p)
                }
                y += kh + g
            }
            p.color = pal.special
            r.set(m, y, m + kw * 2 + g, y + kh)
            cv.drawRoundRect(r, kh * 0.3f, kh * 0.3f, p)
            p.color = pal.accent
            val l = m + (kw + g) * 2
            r.set(l, y, l + kw, y + kh)
            cv.drawRoundRect(r, kh * 0.3f, kh * 0.3f, p)
            if (selected) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = act.dp(3).toFloat()
                p.color = c.accent
                val s = p.strokeWidth / 2
                r.set(s, s, w - s, h - s)
                cv.drawRoundRect(r, rad, rad, p)
            }
        }
    }

    private fun hex(col: Int) = "#%06X".format(col and 0xFFFFFF)

    private fun colorRow(card: LinearLayout, title: String, which: String, cur: Int) {
        val dot = View(act).apply {
            background = GradientDrawable().apply {
                setColor(cur); cornerRadius = act.dp(8).toFloat(); setStroke(act.dp(1), c.divider)
            }
        }
        val holder = FrameLayout(act).apply { addView(dot, FrameLayout.LayoutParams(act.dp(36), act.dp(36))) }
        ui.add(card, ui.row(title, hex(cur), holder) {
            colorDialog(title, cur) { col -> Prefs.setCustom(act, which, col); onRebuild() }
        }.view)
    }

    /** صف لون عام: افتراضي أو اختيار لون (لألوان التفعيل/المضغوط/الحدود…) */
    private fun genericColorRow(card: LinearLayout, title: String, cur: Int, defaultCol: Int, set: (Int) -> Unit) {
        val dot = View(act).apply {
            background = GradientDrawable().apply {
                setColor(if (cur == 0) defaultCol else cur)
                cornerRadius = act.dp(8).toFloat(); setStroke(act.dp(1), c.divider)
            }
        }
        val holder = FrameLayout(act).apply { addView(dot, FrameLayout.LayoutParams(act.dp(36), act.dp(36))) }
        ui.add(card, ui.row(title, if (cur == 0) "الافتراضي" else hex(cur), holder) {
            AlertDialog.Builder(act, dialogTheme()).setTitle(title)
                .setItems(arrayOf("الافتراضي", "اختيار لون")) { _, i ->
                    if (i == 0) { set(0); onRebuild() }
                    else colorDialog(title, if (cur == 0) defaultCol else cur) { col -> set(col); onRebuild() }
                }
                .show()
        }.view)
    }

    /** منتقي ألوان بسيط: ثلاثة أشرطة R G B مع معاينة */
    private fun colorDialog(title: String, cur: Int, done: (Int) -> Unit) {
        val rgb = intArrayOf((cur shr 16) and 0xFF, (cur shr 8) and 0xFF, cur and 0xFF)
        fun value() = 0xFF000000.toInt() or (rgb[0] shl 16) or (rgb[1] shl 8) or rgb[2]
        val box = LinearLayout(act).apply {
            orientation = VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(act.dp(20), act.dp(12), act.dp(20), 0)
        }
        val prev = View(act).apply { setBackgroundColor(value()) }
        val code = TextView(act).apply {
            text = hex(value()); textSize = 14f; gravity = Gravity.CENTER
            setPadding(0, act.dp(6), 0, act.dp(4))
        }
        box.addView(prev, LinearLayout.LayoutParams(MATCH, act.dp(48)))
        box.addView(code, LinearLayout.LayoutParams(MATCH, WRAP))
        val names = listOf("R", "G", "B")
        for (i in 0..2) {
            val line = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
            line.addView(TextView(act).apply { text = names[i]; textSize = 14f }, LinearLayout.LayoutParams(act.dp(20), WRAP))
            val sb = SeekBar(act).apply { setMax(255); progress = rgb[i] }
            sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                    rgb[i] = p
                    prev.setBackgroundColor(value())
                    code.text = hex(value())
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            line.addView(sb, LinearLayout.LayoutParams(0, WRAP, 1f))
            box.addView(line, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        AlertDialog.Builder(act, dialogTheme()).setTitle(title).setView(box)
            .setPositiveButton("حفظ") { _, _ -> done(value()) }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    /** هل قياسات «أزرار كبيرة» مطبّقة حالياً؟ */
    private fun bigKeysOn(): Boolean =
        kotlin.math.abs(Prefs.scale(act) - 1.2f) < 0.001f &&
            kotlin.math.abs(Prefs.landscapeScale(act) - 1.0f) < 0.001f &&
            Prefs.keyWidthPct(act) == 115 &&
            kotlin.math.abs(Prefs.font(act) - 1.15f) < 0.001f &&
            Prefs.keyGap(act) == 2 && !Prefs.numRow(act) && Prefs.keyPreview(act)

    /**
     * «أزرار كبيرة» ما تتفعّل فوراً: أول شي يطلع شرح شنو راح يتغيّر، والمستخدم يختار.
     * قبل التطبيق تنحفظ قياساته الحالية حتى الإلغاء يرجّعها مثل ما كانت.
     */
    private fun bigKeysDialog() {
        val on = bigKeysOn()
        val msg = buildString {
            if (on) append("هاي القياسات مفعّلة حالياً:\n\n")
            append("• ارتفاع الكيبورد يصير 120% (وبالوضع الأفقي 100%)\n")
            append("• عرض الأزرار 115% وحجم الحروف 115%\n")
            append("• المسافة بين الأزرار تصغر حتى تكبر الأزرار نفسها\n")
            append("• صف الأرقام ينطفي\n")
            append("• معاينة الحرف فوق الإصبع تشتغل\n\n")
            append(if (on) "إذا لغيتها ترجع قياساتك اللي كانت قبل تفعيلها."
                   else "قياساتك الحالية تنحفظ، وتكدر تلغيها بأي وقت وترجع مثل ما كانت.")
        }
        val b = AlertDialog.Builder(act, dialogTheme())
            .setTitle("أزرار كبيرة (للأصابع الكبيرة)")
            .setMessage(msg)
        if (on) {
            b.setPositiveButton("إلغاء الأزرار الكبيرة") { _, _ ->
                val sp = Prefs.sp(act)
                if (sp.getBoolean("big_prev_saved", false)) {
                    Prefs.setScale(act, sp.getFloat("big_prev_scale", 1f))
                    Prefs.setLandscapeScale(act, sp.getFloat("big_prev_landscape", 0.85f))
                    Prefs.setKeyWidthPct(act, sp.getInt("big_prev_width", 100))
                    Prefs.setFont(act, sp.getFloat("big_prev_font", 1f))
                    Prefs.setKeyGap(act, sp.getInt("big_prev_gap", 3))
                    Prefs.setNumRow(act, sp.getBoolean("big_prev_numrow", false))
                    Prefs.setKeyPreview(act, sp.getBoolean("big_prev_preview", true))
                } else {
                    // مفعّلة من نسخة قديمة بدون قياسات محفوظة: نرجع للافتراضي
                    Prefs.setScale(act, 1f); Prefs.setLandscapeScale(act, 0.85f)
                    Prefs.setKeyWidthPct(act, 100); Prefs.setFont(act, 1f)
                    Prefs.setKeyGap(act, 3); Prefs.setNumRow(act, false)
                    Prefs.setKeyPreview(act, true)
                }
                Toast.makeText(act, "انلغت الأزرار الكبيرة ورجعت قياساتك", Toast.LENGTH_SHORT).show()
                onChange(false); onRebuild()
            }
            b.setNegativeButton("إبقائها", null)
        } else {
            b.setPositiveButton("تطبيق") { _, _ ->
                Prefs.sp(act).edit()
                    .putBoolean("big_prev_saved", true)
                    .putFloat("big_prev_scale", Prefs.scale(act))
                    .putFloat("big_prev_landscape", Prefs.landscapeScale(act))
                    .putInt("big_prev_width", Prefs.keyWidthPct(act))
                    .putFloat("big_prev_font", Prefs.font(act))
                    .putInt("big_prev_gap", Prefs.keyGap(act))
                    .putBoolean("big_prev_numrow", Prefs.numRow(act))
                    .putBoolean("big_prev_preview", Prefs.keyPreview(act))
                    .apply()
                Prefs.setScale(act, 1.2f); Prefs.setLandscapeScale(act, 1.0f)
                Prefs.setKeyWidthPct(act, 115); Prefs.setFont(act, 1.15f)
                Prefs.setKeyGap(act, 2); Prefs.setNumRow(act, false)
                Prefs.setKeyPreview(act, true)
                Toast.makeText(act, "تفعّلت الأزرار الكبيرة", Toast.LENGTH_SHORT).show()
                onChange(false); onRebuild()
            }
            b.setNegativeButton("إلغاء", null)
        }
        b.show()
    }

    // ------------------------------------------------------------ الأبعاد

    private fun dimensions() {
        for ((title, list) in Dimens.groups) section(title) { card ->
            for (d in list)
                sliderRow(card, d.title, d.lo, d.hi, d.get(act), d::label, emoji = d.emoji, sub = d.sub.ifEmpty { null }) { d.set(act, it) }
            // المحاذاة تخص الكيبورد كله فمكانها ويه أبعاده
            if (list.any { it.key == "width_pct" }) choiceRow(card, "محاذاة الكيبورد", listOf("وسط", "يسار", "يمين"),
            { Prefs.align(act) }, { Prefs.setAlign(act, it) },
            explain = "مكان الكيبورد إذا عرضه أقل من الشاشة. إذا العرض 100% ما يفرق شي")
        }
        val oneCard = ui.card()
        switchRow(oneCard, "وضع يد وحدة",
            "الكيبورد ينكمش لجهة وحدة حتى توصله بإبهام واحد. بالشريط الفارغ: الزر الفوق يوسّعه، والتحت يبدّل الجهة",
            Prefs.oneHand(act), rebuild = true) { Prefs.setOneHand(act, it) }
        if (Prefs.oneHand(act)) choiceRow(oneCard, "جهة وضع يد وحدة", listOf("يمين", "يسار"),
            { Prefs.oneHandSide(act) }, { Prefs.setOneHandSide(act, it) }, rebuild = true,
            explain = "الجهة اللي ينكمش إلها الكيبورد. اختر جهة إبهامك اللي تكتب بيه")
        addView(oneCard, LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(10) })
        val bigCard = ui.card()
        ui.add(bigCard, ui.row("أزرار كبيرة (للأصابع الكبيرة)",
            if (bigKeysOn()) "مفعّلة حالياً — اضغط للشرح أو الإلغاء"
            else "اضغط حتى تشوف شنو راح يتغيّر قبل التطبيق", ui.chevron()) {
            bigKeysDialog()
        }.view)
        sliderRow(bigCard, "عرض زر الحذف ⌫", 90, 200, Prefs.delWidth(act), pct,
            sub = "شكد أعرض من الحرف الواحد. أكبر = أسهل بالإصابة، بس حروف الصف الثالث تضيق شوية") {
            Prefs.setDelWidth(act, it)
        }
        addView(bigCard, LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(10) })
        val card = ui.card()
        ui.add(card, ui.row("رجّع القياسات للافتراضي", "اضغط حتى تشوف شنو راح يرجع قبل التطبيق", null, c.accent) {
            AlertDialog.Builder(act, dialogTheme()).setTitle("رجّع القياسات للافتراضي؟")
                .setMessage("راح ترجع كل القياسات مثل ما كانت أول ما نصّبت الكيبورد: الارتفاع والعرض وعرض الأزرار والمسافة بينها واستدارتها وسمك حدودها وأحجام الحروف والإيموجي.\n\nالألوان والثيم وباقي الإعدادات ما تتغير.")
                .setPositiveButton("إرجاع") { _, _ -> Dimens.reset(act); onChange(false); onRebuild() }
                .setNegativeButton("إلغاء", null)
                .show()
        }.view)
        addView(card, LayoutParams(MATCH, WRAP).apply { topMargin = act.dp(10) })
    }

    // ------------------------------------------------------------ الأزرار والحروف البديلة

    private fun keyRows(card: LinearLayout) {
        switchRow(card, "صف الأرقام", "يظهر فوق الحروف", Prefs.numRow(act)) { Prefs.setNumRow(act, it) }
        choiceRow(card, "شكل الأرقام", listOf("إنكليزية 123", "عربية ١٢٣"),
            { if (Prefs.arabicDigits(act)) 1 else 0 }, { Prefs.setArabicDigits(act, it == 1) },
            explain = "شكل الأرقام بصف الأرقام ولوحة الرموز. القيمة نفسها، بس الرسم يختلف")
        switchRow(card, "مفتاح الإيموجي", "بالصف السفلي بجنب 🌐", Prefs.emojiKey(act)) { Prefs.setEmojiKey(act, it) }
    }

    private fun altOptions(card: LinearLayout) {
        switchRow(card, "الحرف البديل الصغير", "يظهر فوق الزر (أ إ ة گ چ …)", Prefs.hints(act)) { Prefs.setHints(act, it) }
        genericColorRow(card, "لون الحرف البديل", Prefs.hintColor(act), c.text) { Prefs.setHintColor(act, it) }
        ui.add(card, ui.row("الحروف البديلة", "غيّر ترتيبها أو انقلها لحرف ثاني", ui.chevron()) { pickAltLang() }.view)
        switchRow(card, "الضغط المطوّل على الحرف", "يفتح الحروف البديلة والتشكيل", Prefs.longPress(act), rebuild = true) { Prefs.setLongPress(act, it) }
        if (Prefs.longPress(act)) sliderRow(card, "مدة الضغط المطوّل", 200, 800, Prefs.longPressDelay(act), { "$it ms" }, sub = "شكد تبقى ضاغط على الحرف قبل ما تطلع بدائله. أقل = أسرع، بس ممكن تطلع بالغلط وانت تكتب بسرعة") { Prefs.setLongPressDelay(act, it) }
    }

    // ------------------------------------------------------------ الحافظة

    private fun clipboard(card: LinearLayout) {
        choiceRow(card, "مدة الاحتفاظ بالحافظة", listOf("دائماً", "يوم واحد", "أسبوع", "شهر"),
            { Prefs.clipRetention(act) }, { Prefs.setClipRetention(act, it) },
            explain = "بعد هاي المدة تنحذف المنسوخات القديمة من الحافظة تلقائياً. المثبّتة تبقى")
        switchRow(card, "حفظ لقطات الشاشة بالحافظة", "كل لقطة شاشة تنحفظ تلقائياً بالحافظة حتى تلصقها وترسلها (يطلب إذن الصور؛ اختر «السماح بالكل»)", Prefs.clipScreenshots(act)) {
            Prefs.setClipScreenshots(act, it)
            if (it) (act as? SettingsActivity)?.askScreenshotPermission()
        }
        switchRow(card, "حفظ صور الحافظة", "إذا طفيته ما تنحفظ الصور المنسوخة", Prefs.clipSaveImages(act)) {
            Prefs.setClipSaveImages(act, it)
        }
        switchRow(card, "ترقيم عناصر الحافظة", "يظهر رقم على كل ملاحظة ومنسوخ بالحافظة حسب ترتيبه", Prefs.clipNumbering(act)) {
            Prefs.setClipNumbering(act, it)
        }
        switchRow(card, "صعود المنسوخ ليفوك", "من تنسخ شي موجود أصلاً بالحافظة، يرجع يصعد لأول المنسوخات. إذا طفيته يبقى بمكانه", Prefs.clipBumpTop(act)) {
            Prefs.setClipBumpTop(act, it)
        }
        switchRow(card, "بقاء الحافظة مفتوحة بعد اللصق", "حتى تلصق أكثر من شي بدون ما ترجع تفتحها", Prefs.clipStayOpen(act)) {
            Prefs.setClipStayOpen(act, it)
        }
        switchRow(card, "بقاء الكيبورد مفتوحاً بعد الإرسال", "إذا التطبيق سكّر الكيبورد بعد الإرسال، يرجع يفتح مثل ما كان (حافظة أو حروف)", Prefs.keepOpenAfterSend(act)) {
            Prefs.setKeepOpenAfterSend(act, it)
        }
    }

    // ------------------------------------------------------------ الكتابة

    private fun typing(card: LinearLayout) {
        switchRow(card, "حرف كبير تلقائياً", "بأول الحقل (للإنجليزي)", Prefs.autoCap(act)) { Prefs.setAutoCap(act, it) }
        switchRow(card, "نقطة بمسافتين", "مسافتين ورا حرف = نقطة ومسافة", Prefs.doubleSpace(act)) { Prefs.setDoubleSpace(act, it) }
        switchRow(card, "منع المسافة المزدوجة", "ضغطة مسافة ثانية بالغلط ما تنكتب. مستقل عن التصحيح الذكي، وإذا شغّلت نقطة بمسافتين هي اللي تشتغل بداله", Prefs.preventDoubleSpace(act)) { Prefs.setPreventDoubleSpace(act, it) }
        switchRow(card, "اقتراح الكلمات", "إكمال الكلمة اللي تكتبها واقتراح الكلمة التالية بس. إطفاؤه ما يأثر على اقتراح التصحيح ولا الحاسبة ولا المراجعة", Prefs.suggest(act)) {
            Prefs.setSuggest(act, it)
        }
        switchRow(card, "اقتراح الإيموجي", "يطلع إيموجي مناسب للكلمة اللي تكتبها بشريط الاقتراحات، وتضغطه ينكتب", Prefs.emojiSuggest(act)) {
            Prefs.setEmojiSuggest(act, it)
        }
        switchRow(card, "معاينة الحرف فوق الإصبع", "فقاعة كبيرة تبين الحرف قبل ما ترفع إصبعك، وتقدر تنزلق للصح", Prefs.keyPreview(act)) {
            Prefs.setKeyPreview(act, it)
        }
        sliderRow(card, "معايرة اللمس يمين/يسار", -12, 12, Prefs.touchOffsetX(act), { "$it dp" },
            sub = "يزحّف نقطة اللمس يمين ويسار. إذا دائماً ينضغط الحرف اللي يسار قصدك زوّد بالموجب، والعكس بالسالب. إذا أخطاءك مرة يمين ومرة يسار خلّيه 0") { Prefs.setTouchOffsetX(act, it) }
        sliderRow(card, "معايرة اللمس فوق/تحت", -12, 12, Prefs.touchOffsetY(act), { "$it dp" },
            sub = "يزحّف نقطة اللمس فوق وتحت. إذا دائماً ينضغط حرف الصف اللي فوق قصدك زوّد بالموجب، وإذا اللي تحت بالسالب. إذا ما عندك انحراف ثابت خلّيه 0") { Prefs.setTouchOffsetY(act, it) }
        switchRow(card, "تعلّم المعايرة من أخطائك",
            "يلاحظ اتجاه انحراف ضغطاتك من التصحيحات، ومن يتأكد يقترح عليك قيمة معايرة جاهزة هنا — ما يغيّر شي بدون موافقتك",
            Prefs.calLearn(act)) { Prefs.setCalLearn(act, it) }
        ui.add(card, ui.row("معايرة مقترحة من أخطائك", calLearnStatus(), ui.chevron()) {
            calLearnDialog()
        }.view)
        sliderRow(card, "سرعة تكرار الحذف", 25, 120, Prefs.deleteRepeatMs(act), { "$it ms" }, sub = "من تبقى ضاغط على ⌫، كل شكد ينحذف حرف. أقل = حذف أسرع") { Prefs.setDeleteRepeatMs(act, it) }
        switchRow(card, "الكتابة بالتمرير", "مرّر إصبعك على الحروف بدون ما ترفعه", Prefs.swipeTyping(act)) {
            Prefs.setSwipeTyping(act, it)
        }
        switchRow(card, "التصحيح التلقائي", "يبدّل الكلمة وحده عند المسافة ويظهر زر تراجع. إطفاؤه ما يطفي الاقتراحات ولا التصحيح الذكي — يبقى التصحيح يطلع بالشريط وتضغطه إذا اقتنعت", Prefs.autocorrect(act)) {
            Prefs.setAutocorrect(act, it)
        }
        switchRow(card, "التصحيح الذكي (مثل سامسونغ)", "إذا ضغطت حرفاً جار الحرف المقصود يخمّن الكلمة ويعرض تصحيحها بشريط الاقتراحات فوق — ما يبدّل شي وحده، تضغط التصحيح إذا اقتنعت. يشتغل حتى لو التصحيح التلقائي واقتراح الكلمات مطفيين", Prefs.smartFix(act)) {
            Prefs.setSmartFix(act, it)
        }
        switchRow(card, "إكمال العبارات المتكررة",
            "إذا تكتب نفس العبارة هواي، يقترح تكملتها كلها بشريط الاقتراحات وتكتبها بضغطة وحدة. يتعلم من كتابتك ويبقى بجهازك بس",
            Prefs.phraseSuggest(act)) { Prefs.setPhraseSuggest(act, it) }
        choiceRow(card, "لغة الكتابة الصوتية 🎤", listOf("حسب لغة الكيبورد", "عربي (عراقي)", "English"),
            { Prefs.voiceLang(act) }, { Prefs.setVoiceLang(act, it) },
            explain = "اللغة اللي يفهمها المايك من تحجي. حسب لغة الكيبورد يعني تتبدل ويا تبديلك الحروف")
        choiceRow(card, "محرك المايك", listOf("Google", "TinyASR بدون نت"),
            { Prefs.voiceEngine(act) }, { Prefs.setVoiceEngine(act, it) },
            explain = "Google يحتاج نت غالباً ويحوّل كلامك فصحى. TinyASR يفرّغ صوتك على الجهاز نفسه بدون نت وبدون ما يطلع من تلفونك، بس يحتاج تنزيل نموذج عربي حوالي 33 ميغا مرة وحدة من الصف اللي جوّه. إذا النموذج مو منزّل أو اللغة إنكليزية، المايك يرجع لـ Google وحده")
        run {
            lateinit var modelRow: RowViews
            fun modelSub() = if (TinyAsr.modelReady(act))
                "النموذج منزّل (${TinyAsr.modelSizeMb(act)} ميغا) — اضغط لحذفه"
            else "مو منزّل — اضغط لتنزيل النموذج العربي (حوالي 33 ميغا) مرة وحدة"
            modelRow = ui.row("نموذج الصوت العربي TinyASR", modelSub(), ui.chevron()) {
                if (TinyAsr.modelReady(act)) {
                    AlertDialog.Builder(act, dialogTheme())
                        .setTitle("حذف نموذج الصوت؟")
                        .setMessage("راح ينمسح النموذج من جهازك، والمايك يرجع لمحرك Google لحد ما تنزّله مرة ثانية.")
                        .setPositiveButton("احذف") { _, _ ->
                            TinyAsr.deleteModel(act)
                            modelRow.sub.text = modelSub()
                            Toast.makeText(act, "انحذف النموذج ✓", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("إلغاء", null)
                        .show()
                } else {
                    modelRow.sub.text = "جاري التنزيل… 0%"
                    var lastPct = -1
                    TinyAsr.downloadModel(act,
                        onProgress = { pct ->
                            if (pct != lastPct && pct % 10 == 0) {
                                lastPct = pct
                                act.runOnUiThread { modelRow.sub.text = "جاري التنزيل… $pct%" }
                            }
                        },
                        onDone = { ok, err ->
                            act.runOnUiThread {
                                modelRow.sub.text = modelSub()
                                Toast.makeText(act,
                                    if (ok) "نزل نموذج الصوت ✓ جرّب المايك بدون نت"
                                    else "تعذر تنزيل النموذج: $err",
                                    Toast.LENGTH_LONG).show()
                            }
                        })
                }
            }
            ui.add(card, modelRow.view)
        }
        switchRow(card, "الكتابة الصوتية بالعراقي",
            "محرك التعرف يرجّع كلامك فصحى، فهذا الخيار يحوّل الكلمات الفصيحة لعراقية قبل ما تنكتب: ماذا تصير شنو، كيف تصير شلون، الآن تصير هسه",
            Prefs.voiceIraqi(act)) { Prefs.setVoiceIraqi(act, it) }
        switchRow(card, "المايك بالضغط المطوّل",
            "ابقى ضاغط على زر المايك واحجي، ومن تشيل إصبعك يوقف ويثبت النص. ما يشتغل إلا وانت ضاغط",
            Prefs.voiceHold(act)) { Prefs.setVoiceHold(act, it) }
        switchRow(card, "المايك بجانب المسافة 🎤",
            "يطلع زر مايك بالصف الأسفل بجانب زر المسافة حتى توصله بسرعة، بدل ما تدوّر عليه بشريط الأدوات فوق",
            Prefs.micBottom(act)) { Prefs.setMicBottom(act, it) }
        choiceRow(card, "جهة المايك بجانب المسافة", listOf("يمين المسافة", "يسار المسافة"),
            { Prefs.micSide(act) }, { Prefs.setMicSide(act, it) },
            explain = "مكان زر المايك بالصف الأسفل: على يمين زر المسافة أو على يساره")
        switchRow(card, "اقتراح الإيميل @",
            "من تكتب @ تطلع نطاقات جاهزة مثل gmail.com وhotmail.com، وإيميلات جهات اتصالك إذا سمحت بقراءتها",
            Prefs.emailSuggest(act)) {
            Prefs.setEmailSuggest(act, it)
            if (it) (act as? SettingsActivity)?.askContactsPermission()
        }
        ui.add(card, ui.row("إضافة كلمات للاقتراحات",
            "اكتب كلماتك الخاصة (أسماء، كلمات عراقية) وراح تطلع باقتراحات الكلمات من تبدي تكتبها",
            ui.chevron()) {
            val input = android.widget.EditText(act).apply {
                minLines = 4; gravity = Gravity.TOP
                hint = "كلمة بكل سطر، مثال:\nشلونك\nهسه\nكلش"
            }
            AlertDialog.Builder(act, dialogTheme())
                .setTitle("إضافة كلمات للاقتراحات")
                .setMessage("كلمة بكل سطر. تنضاف لقاموسك الشخصي وتطلع بالاقتراحات.")
                .setView(input)
                .setPositiveButton("إضافة") { _, _ ->
                    val add = input.text.toString().lines().map { it.trim() }.filter { it.isNotEmpty() }
                    if (add.isNotEmpty()) {
                        Words.setPersonal(act, Words.personalWords(act) + add)
                        Toast.makeText(act, "انضافت ${add.size} كلمة للاقتراحات ✓", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("إلغاء", null)
                .show()
        }.view)
        ui.add(card, ui.row("القاموس الشخصي", "الكلمات اللي تعلمها الكيبورد منك — عدّلها أو احذفها", ui.chevron()) {
            val input = android.widget.EditText(act).apply {
                setText(Words.personalWords(act).joinToString("\n")); minLines = 6; gravity = Gravity.TOP
                hint = "كلمة بكل سطر"
            }
            AlertDialog.Builder(act, dialogTheme())
                .setTitle("كلمة بكل سطر")
                .setView(input)
                .setPositiveButton("حفظ") { _, _ ->
                    Words.setPersonal(act, input.text.toString().lines())
                    Toast.makeText(act, "انحفظ القاموس ✓", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("إلغاء", null)
                .show()
        }.view)
        ui.add(card, ui.row("تعديل الاختصارات", "اختصار يتحول إلى نص كامل. اكتب {التاريخ} أو {الوقت} أو {اليوم} بالنص وتتحول لقيمتها الحالية", ui.chevron()) {
            val input = android.widget.EditText(act).apply {
                setText(Words.shortcuts(act)); minLines = 4; gravity = Gravity.TOP
            }
            AlertDialog.Builder(act, dialogTheme())
                .setTitle("سطر لكل اختصار: اختصار=النص")
                .setView(input)
                .setPositiveButton("حفظ") { _, _ ->
                    Prefs.sp(act).edit().putString("shortcuts", input.text.toString()).apply()
                }
                .setNegativeButton("إلغاء", null)
                .show()
        }.view)
    }

    // ------------------------------------------------------------ الحروف البديلة

    private fun pickAltLang() {
        AlertDialog.Builder(act, dialogTheme()).setTitle("اللغة")
            .setItems(Layouts.all.map { it.name }.toTypedArray()) { _, i -> pickAltKey(Layouts.all[i]) }
            .show()
    }

    /** كيبورد مصغر: تدوس الحرف فتظهر بدائله فوگه. كل تغيير ينحفظ فوراً */
    private fun pickAltKey(lang: Layouts.Lang) {
        var key = lang.rows[0][0]
        val box = LinearLayout(act).apply {
            orientation = VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(act.dp(4), act.dp(8), act.dp(4), 0)
        }
        fun cell(t: String, on: Boolean, size: Float, tap: () -> Unit) = TextView(act).apply {
            text = t; textSize = size; gravity = Gravity.CENTER
            setTextColor(if (on) 0xFFFFFFFF.toInt() else c.ui)
            background = GradientDrawable().apply {
                setColor(if (on) c.accent else c.card); cornerRadius = act.dp(6).toFloat()
                setStroke(act.dp(1), c.divider)
            }
            setOnClickListener { tap() }
        }
        // الكيبورد الحقيقي نفسه (الثيم والحجم والخط)، بس الضغطة تختار الحرف
        val preview = KeyboardView(act, object : KeyboardView.Listener {
            override fun onText(s: String) {}
            override fun onDelete() {}
            override fun onEnter() {}
            override fun onGif() {}
            override fun onSettings() {}
            override fun onClipboard() {}
            override fun onPasteSuggestion(item: ClipItem) {}
            override fun onSuggestionClosed() {}
            override fun onPickWord(w: String) {}
            override fun onCursor(dir: Int) {}
            override fun onSearchQuery(q: String) {}
            override fun onSearchSubmit(kind: Int, q: String) {}
            override fun onSearchClosed(kind: Int) {}
        })
        preview.showLang(lang)
        val keys = lang.rows.flatten() + "."
        // رموز صفحتي ?123
        val symbols = "@#$%&-+()/*\"':;!?؟،؛~_=<>[]{}|`•√π÷×¶∆^°\\€£¥©®™℅¢¤±µ¿¡★"

        /** ينقل الحرف للزر المختار ويصير الأول، ويحذفه من أي زر ثاني */
        fun move(ch: Char) {
            for (k in keys) {
                val old = Prefs.alts(act, lang, k)
                if (k != key && ch in old) Prefs.setAlts(act, lang, k, old.filter { it != ch })
            }
            Prefs.setAlts(act, lang, key, ch + Prefs.alts(act, lang, key).filter { it != ch })
            onChange(false)
        }

        fun draw() {
            box.removeAllViews()
            preview.picked = key
            val list = Prefs.alts(act, lang, key)

            fun title(t: String) = box.addView(TextView(act).apply {
                text = t; textSize = 13f; gravity = Gravity.CENTER; setTextColor(c.sub)
                setPadding(0, act.dp(6), 0, act.dp(4))
            })
            /** صفوف من 7 خانات */
            fun grid(items: List<View>) {
                for (part in items.chunked(7)) {
                    val line = LinearLayout(act).apply { weightSum = 7f }
                    for (v in part) line.addView(v, LinearLayout.LayoutParams(0, act.dp(48), 1f))
                    box.addView(line, LinearLayout.LayoutParams(MATCH, WRAP))
                }
            }

            title("بدائل «$key»: دوس حتى يصير الأول، واضغط مطوّل حتى تحذفه")
            if (list.isEmpty()) title("ماكو بدائل، اختار من تحت")
            grid(list.mapIndexed { i, ch ->
                cell(shown(ch), i == 0, 20f) { move(ch); draw() }.apply {
                    setOnLongClickListener {
                        Prefs.setAlts(act, lang, key, list.filter { it != ch }); onChange(false); draw(); true
                    }
                }
            })

            title("كل الأحرف والرموز: دوس حتى تنقله إلى «$key»")
            val owner = HashMap<Char, String>()
            for (k in keys) for (ch in Prefs.alts(act, lang, k)) owner[ch] = k
            val all = (lang.alts.values.joinToString("") + owner.keys.joinToString("") + symbols)
                .toList().distinct().filter { it !in list }
            grid(all.map { ch ->
                val from = owner[ch]
                // السطر الصغير يبين الحرف اللي ماخذه هسه
                cell(if (from == null) shown(ch) else shown(ch) + "\n" + from, false,
                    if (from == null) 20f else 14f) { move(ch); draw() }
            })

            val add = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
            val input = android.widget.EditText(act).apply { hint = "حرف غير موجود بالقائمة"; setSingleLine() }
            add.addView(input, LinearLayout.LayoutParams(0, WRAP, 1f))
            add.addView(cell("＋ إضافة", false, 14f) {
                input.text.toString().filter { !it.isWhitespace() }.reversed().forEach { move(it) }
                draw()
            }, LinearLayout.LayoutParams(act.dp(90), act.dp(40)))
            box.addView(add)

            box.addView(cell("↺ رجّع كل الحروف للافتراضي", false, 14f) {
                keys.forEach { Prefs.resetAlts(act, lang, it) }; onChange(false); draw()
            }, LinearLayout.LayoutParams(MATCH, act.dp(40)).apply { topMargin = act.dp(8) })
        }
        preview.onPick = { key = it; draw() }
        draw()
        val all = LinearLayout(act).apply {
            orientation = VERTICAL
            addView(android.widget.ScrollView(act).apply { addView(box) }, LinearLayout.LayoutParams(MATCH, WRAP, 1f))
            addView(preview, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        val dialog = AlertDialog.Builder(act, dialogTheme()).setTitle("الحروف البديلة")
            .setView(all)
            .setPositiveButton("تم", null)
            .show()
        // بعرض الشاشة كله حتى يطلع الكيبورد بحجمه الحقيقي
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(c.page))
        dialog.window?.setLayout(MATCH, WRAP)
    }

    /** التشكيل والتطويل يُعرضان مع دائرة منقّطة حتى يبينان */
    private fun shown(ch: Char) =
        if (ch.code in 0x064B..0x065F || ch.code == 0x0640) "\u25CC$ch" else ch.toString()

    // ------------------------------------------------------------ الاهتزاز والصوت

    private fun feedback(card: LinearLayout) {
        switchRow(card, "الاهتزاز عند الضغط", "اهتزاز خفيف يأكد إن الضغطة وصلت", Prefs.vibrate(act), rebuild = true) {
            Prefs.setVibrate(act, it)
            if (it) Feedback.buzz(act, Prefs.vibStrength(act))
        }
        if (Prefs.vibrate(act)) choiceRow(card, "قوة الاهتزاز", listOf("خفيف", "متوسط", "قوي"),
            { Prefs.vibStrength(act) - 1 }, { Prefs.setVibStrength(act, it + 1); Feedback.buzz(act, it + 1) },
            explain = "قوة اهتزاز الضغطة. من تختار يهتز الهاتف حتى تحس بيها")
        switchRow(card, "صوت الضغط", "يشتغل إذا «أصوات اللمس» مفعّلة بإعدادات الجهاز", Prefs.sound(act), rebuild = true) {
            Prefs.setSound(act, it)
            if (it) Feedback.click(act, 0)
        }
        if (Prefs.sound(act)) sliderRow(card, "مستوى الصوت", 10, 100, Prefs.soundVol(act), pct, sub = "علو صوت ضغطة الزر") { Prefs.setSoundVol(act, it) }
    }

    // ------------------------------------------------------------ اللغات

    private fun languages(card: LinearLayout) {
        val on = Prefs.enabledLangs(act).joinToString("، ") { Layouts.all[it].name }
        ui.add(card, ui.row("لغات الكتابة", on, ui.chevron()) { onOpen(LANG_LIST) }.view)
        val startLabels = listOf("آخر لغة استخدمتها") + Layouts.all.map { it.name }
        choiceRow(card, "اللغة عند فتح الكيبورد", startLabels,
            { Prefs.startLang(act) + 1 }, { Prefs.setStartLang(act, it - 1) },
            explain = "بأي لغة يفتح الكيبورد كل مرة. آخر لغة يعني يبقى على اللي تركته عليها")
        choiceRow(card, "طريقة تبديل اللغة", listOf("سحب المسافة + زر 🌐", "سحب المسافة فقط", "زر 🌐 فقط"),
            { Prefs.langMode(act) }, { Prefs.setLangMode(act, it) },
            explain = "سحب المسافة يمين ويسار يبدّل اللغة. إذا اخترت السحب فقط يختفي زر 🌐 وتكبر المسافة")
    }

    private fun languageList(card: LinearLayout) {
        Layouts.all.forEachIndexed { i, lang ->
            lateinit var sw: android.widget.Switch
            sw = ui.switch(Prefs.isLangEnabled(act, i)) { on ->
                if (!Prefs.setLangEnabled(act, i, on)) {
                    sw.isChecked = true
                    Toast.makeText(act, "لازم تبقى لغة وحدة مفعّلة على الأقل", Toast.LENGTH_SHORT).show()
                } else onChange(false)
            }
            ui.add(card, ui.row(lang.name, "مدمجة، ما تحتاج تنزيل", sw) { sw.toggle() }.view)
        }
    }

    // ------------------------------------------------------------ شريط الأدوات

    private fun fillToolbar() {
        toolbarCard.removeAllViews()
        ToolbarItems.order(act).forEachIndexed { idx, item ->
            val tools = LinearLayout(act).apply { gravity = Gravity.CENTER_VERTICAL }
            fun arrow(t: String, dir: Int) = TextView(act).apply {
                text = t; textSize = 18f; gravity = Gravity.CENTER; setTextColor(c.accent)
                setPadding(act.dp(10), act.dp(6), act.dp(10), act.dp(6))
                setOnClickListener { ToolbarItems.move(act, item.id, dir); fillToolbar(); onChange(false) }
            }
            tools.addView(arrow("▲", -1))
            tools.addView(arrow("▼", 1))
            tools.addView(ui.switch(ToolbarItems.isOn(act, item.id)) { ToolbarItems.setOn(act, item.id, it); onChange(false) })
            val title = "${item.label}  ${item.name}".let { if (item.label == item.name) item.name else it }
            ui.add(toolbarCard, ui.row(title, "المكان ${idx + 1} من اليسار", tools).view)
        }
    }

    /** حالة تعلّم المعايرة: أكو اقتراح جاهز لو بعده يجمع تصحيحات؟ */
    private fun calCounts(): IntArray {
        val sp = Prefs.sp(act)
        return intArrayOf(
            sp.getInt("cal_need_right", 0), sp.getInt("cal_need_left", 0),
            sp.getInt("cal_need_down", 0), sp.getInt("cal_need_up", 0))
    }

    private fun calSuggestion(): Pair<Int, Int>? {
        val (r, l, d, u) = calCounts()
        var dx = 0; var dy = 0
        if (r + l >= 6 && maxOf(r, l) * 100 >= (r + l) * 65) dx = if (r > l) 4 else -4
        if (d + u >= 6 && maxOf(d, u) * 100 >= (d + u) * 65) dy = if (d > u) 4 else -4
        return if (dx == 0 && dy == 0) null else dx to dy
    }

    private fun calLearnStatus(): String {
        val total = calCounts().sum()
        return if (calSuggestion() != null) "عندنا اقتراح جاهز من أخطائك — اضغط حتى تشوفه"
        else "بعده يتعلم من تصحيحاتك ($total لحد هسه) — الاقتراح يجهز من يتأكد من الاتجاه"
    }

    private fun calLearnDialog() {
        val (r, l, d, u) = calCounts()
        val sug = calSuggestion()
        val msg = buildString {
            append("من التصحيحات اللي سواها الكيبورد لاحظنا اتجاه انحراف إصبعك:\n\n")
            append("• ضغطت يسار الحرف المقصود: $r مرة\n")
            append("• ضغطت يمين الحرف المقصود: $l مرة\n")
            append("• ضغطت فوق الحرف المقصود: $u مرة\n")
            append("• ضغطت تحت الحرف المقصود: $d مرة\n\n")
            if (sug == null) append("بعد ما تأكدنا من اتجاه ثابت، فما عندنا اقتراح هسه. كمّل كتابة عادية وارجع بعد فترة.")
            else {
                append("الاقتراح: ")
                if (sug.first != 0) append("معايرة يمين/يسار تصير ${Prefs.touchOffsetX(act) + sug.first} dp")
                if (sug.first != 0 && sug.second != 0) append("، و")
                if (sug.second != 0) append("معايرة فوق/تحت تصير ${Prefs.touchOffsetY(act) + sug.second} dp")
                append(".\n\nإذا طبّقته يتصفّر العداد ويبدي يتعلم من جديد على المعايرة الجديدة.")
            }
        }
        val b = AlertDialog.Builder(act, dialogTheme())
            .setTitle("معايرة مقترحة من أخطائك")
            .setMessage(msg)
            .setNegativeButton("إغلاق", null)
            .setNeutralButton("تصفير العداد") { _, _ ->
                Prefs.sp(act).edit().remove("cal_need_right").remove("cal_need_left")
                    .remove("cal_need_down").remove("cal_need_up").apply()
                onRebuild()
            }
        if (sug != null) b.setPositiveButton("تطبيق الاقتراح") { _, _ ->
            if (sug.first != 0) Prefs.setTouchOffsetX(act, Prefs.touchOffsetX(act) + sug.first)
            if (sug.second != 0) Prefs.setTouchOffsetY(act, Prefs.touchOffsetY(act) + sug.second)
            Prefs.sp(act).edit().remove("cal_need_right").remove("cal_need_left")
                .remove("cal_need_down").remove("cal_need_up").apply()
            Toast.makeText(act, "انطبّقت المعايرة المقترحة ✓", Toast.LENGTH_SHORT).show()
            onChange(false); onRebuild()
        }
        b.show()
    }

    // ------------------------------------------------------------ فحص السرعة

    private fun speedCheck(card: LinearLayout) {
        ui.add(card, ui.row("تصدير نسخة احتياطية",
            "ملف واحد بيه إعداداتك وكلماتك المتعلمة واختصاراتك وإيميلاتك — دزه للرسائل المحفوظة بالتلي حتى يبقى محفوظ بحسابك",
            ui.chevron()) { (act as? SettingsActivity)?.exportBackup() }.view)
        ui.add(card, ui.row("استرجاع نسخة احتياطية",
            "اختار ملف النسخة اللي حفظته، وترجع إعداداتك وكلماتك مثل ما كانت",
            ui.chevron()) { (act as? SettingsActivity)?.importBackup() }.view)
        ui.add(card, ui.row("فحص سرعة الاستجابة",
            "يقيس زمن الضغطة والرسم والاقتراحات والتصحيح بالأرقام، حتى نعرف إذا أي تحديث بطّأ الكيبورد",
            ui.chevron()) { speedDialog() }.view)
        ui.add(card, ui.row("آخر خطأ مسجل",
            "إذا علّق الكيبورد أو طلع خطأ، آخر خطأ ينحفظ هنا حتى ترسله للمطور",
            ui.chevron()) { crashDialog() }.view)
    }

    private fun crashDialog() {
        val txt = CrashLog.last(act)
        AlertDialog.Builder(act, dialogTheme())
            .setTitle("آخر خطأ مسجل")
            .setMessage(txt ?: "ما مسجل أي خطأ لحد هسه ✓")
            .apply {
                if (txt != null) setPositiveButton("نسخ الخطأ") { _, _ ->
                    val cm = act.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("error", txt))
                    Toast.makeText(act, "اننسخ، الصقه وارسله", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("إغلاق", null)
            .show()
    }

    private fun speedDialog() {
        fun bench(n: Int, f: () -> Unit): Double {
            f()   // تسخين
            val t0 = System.nanoTime()
            repeat(n) { f() }
            return (System.nanoTime() - t0) / 1000.0 / n   // ميكروثانية لكل مرة
        }
        val suggestUs = bench(200) { Words.suggest(act, "نرو") }
        var flip = false
        val smartUs = bench(100) { flip = !flip; Words.smartFix(act, if (flip) "للسوف" else "نرحع") }
        val emojiUs = bench(200) { EmojiSearch.suggestFor("حب", 3) }
        val nextUs = bench(200) { Words.suggestNext(act, "السلام") }
        val sp = Prefs.sp(act)
        val keyUs = if (KeyboardView.speedKeyUs > 0) KeyboardView.speedKeyUs else sp.getLong("speed_key_us", 0)
        val drawUs = if (KeyboardView.speedDrawUs > 0) KeyboardView.speedDrawUs else sp.getLong("speed_draw_us", 0)
        val samples = maxOf(KeyboardView.speedSamples, sp.getInt("speed_samples", 0))
        fun ms(us: Double) = String.format(java.util.Locale.US, "%.3f", us / 1000.0)
        val msg = buildString {
            append("أقل رقم = أسرع. إطار الشاشة الواحد 16.7 مللي ثانية، فكل شي جوّه هذا الرقم ما تحس بيه.\n\n")
            if (keyUs > 0) append("• تثبيت الضغطة فعلياً: ${ms(keyUs.toDouble())} مللي ثانية (متوسط $samples ضغطة)\n")
            else append("• تثبيت الضغطة: بعد ما انقاس، اكتب شوية وارجع\n")
            if (drawUs > 0) append("• رسم الكيبورد: ${ms(drawUs.toDouble())} مللي ثانية\n")
            append("• اقتراحات الكلمات: ${ms(suggestUs)} مللي ثانية\n")
            append("• اقتراح الكلمة التالية: ${ms(nextUs)} مللي ثانية\n")
            append("• اقتراح الإيموجي: ${ms(emojiUs)} مللي ثانية\n")
            append("• اقتراح التصحيح الذكي: ${ms(smartUs)} مللي ثانية")
        }
        AlertDialog.Builder(act, dialogTheme())
            .setTitle("فحص سرعة الاستجابة")
            .setMessage(msg)
            .setPositiveButton("تمام", null)
            .show()
    }

    // ------------------------------------------------------------ إعادة الضبط

    private fun reset(card: LinearLayout) {
        ui.add(card, ui.row("إعادة ضبط كل الإعدادات", "يرجّع المظهر والأبعاد والخيارات للافتراضي", null, c.accent) {
            AlertDialog.Builder(act, dialogTheme()).setTitle("إعادة الضبط؟")
                .setMessage("راح ترجع كل الإعدادات للافتراضي وتنمسح صورة الخلفية. الحافظة والـ GIF المفضلة ما تتأثر.")
                .setPositiveButton("إعادة ضبط") { _, _ -> Prefs.resetAll(act); onRebuild() }
                .setNegativeButton("إلغاء", null)
                .show()
        }.view)
    }
}
