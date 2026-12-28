package com.lightkb.keyboard

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.graphics.BitmapFactory
import android.text.TextPaint
import android.text.TextUtils
import android.widget.OverScroller
import kotlin.math.abs

/** كيبورد مرسوم بالكامل على Canvas: بدون XML وبدون View لكل زر = خفيف جداً. */
class KeyboardView(ctx: Context, private val l: Listener) : View(ctx) {

    interface Listener {
        fun onText(s: String)
        fun onDelete()
        fun onDeleteWord() {}          // سحب من ⌫ لليسار
        fun onEnter()
        fun onGif()
        fun onSettings()
        fun onSettingsLong() {}
        fun onClipboard()
        fun onPasteSuggestion(item: ClipItem)   // ضغط على شريط المنسوخ
        fun onSuggestionClosed()
        fun onPickWord(w: String)
        fun onCursor(dir: Int)          // -1 يسار، 1 يمين
        fun onSearchQuery(q: String)      // GIF: كل تغيير بنص البحث
        fun onSearchSubmit(kind: Int, q: String)   // زر ⏎ (2 GIF، 3 اسم قائمة، 4 ملاحظة)
        fun onSearchClosed(kind: Int)     // ضغط ✕ (1 إيموجي، 2 GIF، 3 اسم قائمة)
        fun onVoice() {}                  // زر المايك
        fun onVoiceHold(start: Boolean) {} // ضغط مطوّل على المايك: بدء/إيقاف التسجيل
        fun onEdit() {}                   // لوحة تحرير النص
        fun onStickers() {}               // لوحة الملصقات
        fun onGlide(path: List<String>) {} // كتابة بالتمرير: الحروف اللي مر عليها الإصبع
        fun onReview() {}              // مراجعة آخر جملة قبل الإرسال
        fun onToolbarEdit() {}            // زر ⋯ بشريط الأدوات: إضافة/إخفاء الأدوات
        fun onPickEmoji(e: String) { onText(e) }   // اقتراح إيموجي من شريط الكلمات
    }

    class Key(var label: String, val code: Int = 0, val weight: Float = 1f, val icon: String? = null) { val r = RectF() }
    class Row(var keys: List<Key>, val fill: Boolean, val hf: Float)

    companion object {
        const val SHIFT = -1; const val DEL = -2; const val ENTER = -3; const val SPACE = -4
        const val LANG = -5; const val EMOJI = -6; const val SYM = -7; const val ABC = -8
        const val GIF = -9; const val SETTINGS = -10; const val CLIP = -11
        const val SEARCH = -12; const val SBAR = -13; const val SCLOSE = -14
        const val SUGGEST = -15; const val SUGCLOSE = -16
        const val SYM2 = -17
        const val WORD = -20   // اقتراحات الكلمات: -20، -21، -22
        const val TRANSLATE = -18; const val TPICK = -19
        const val VOICE = -23; const val EDIT = -24; const val STICKER = -25
        const val MORE = -26; const val TOGGLE = -27; const val REVIEW = -28
        const val EMO = -30    // اقتراحات الإيموجي: -30، -31، -32
        const val TLANG = -50   // أزرار لغات الترجمة: TLANG - رقم اللغة
        val TR_LANGS = listOf(
            "ar" to "العربية", "en" to "English", "fa" to "فارسی", "tr" to "Türkçe", "ckb" to "کوردی",
            "fr" to "Français", "de" to "Deutsch", "es" to "Español", "ru" to "Русский", "hi" to "हिन्दी"
        )
        const val CAT = -100   // أزرار تبويبات الإيموجي: CAT - رقم التصنيف

        // قياس سرعة حقيقي: متوسط زمن تثبيت الضغطة ورسم الكيبورد (ميكروثانية)
        var speedKeyUs = 0L
        var speedDrawUs = 0L
        var speedSamples = 0
    }

    private var colors = Colors(ctx)
    private val rows = ArrayList<Row>()
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; color = colors.text
    }
    // الحرف البديل الصغير بالزاوية العليا اليسرى (شفافية خفيفة حتى ما يزاحم الحرف الأساسي)
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        color = (colors.text and 0x00FFFFFF) or (0x99 shl 24)
    }
    private val rect = RectF()
    private val gridRect = RectF()
    private val hd = Handler(Looper.getMainLooper())
    private var gap = ctx.dp(3).toFloat()
    private var radius = ctx.dp(7).toFloat()
    private val padTop = ctx.dp(4).toFloat()
    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private val scroller = OverScroller(ctx)

    // آخر شي منسوخ: يظهر بشريط فوق الأرقام
    private var suggestion: ClipItem? = null
    private var thumb: Bitmap? = null
    private val sugPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)

    private var picking = false   // قائمة لغات الترجمة مفتوحة
    val targetLang: String get() = Prefs.sp(context).getString("tr_to", "en") ?: "en"

    private var words: List<String> = emptyList()
    private var emojis: List<String> = emptyList()
    private var forceTools = false      // المستخدم ضغط ›: يرجع شريط الأدوات لين يكتب شي جديد
    private var dragId: String? = null  // أداة قيد السحب لتغيير مكانها
    private var dragX = 0f
    private val dragStart = Runnable {
        val k = pressed
        if (k != null && isTool(k) && !searching) {
            dragId = toolId(k); dragX = touchX
            pointers[primaryId] = null; committedIds += primaryId; refreshPressed()
            hd.removeCallbacks(longPress)
            Feedback.tap(this); invalidateTouch()
        }
    }
    private fun isTool(k: Key) = k.icon != null && k.code != MORE && k.code != TOGGLE && k.code != SETTINGS
    private fun toolId(k: Key) = if (k.icon == "voice_on") "voice" else k.icon
    private fun isSug(k: Key) = (k.code <= WORD && k.code >= WORD - 2) || (k.code <= EMO && k.code >= EMO - 2)
    /** الصوت شغّال: زر المايك يتحول لنقطة حمراء */
    var listening = false
    private var voiceHoldId = -1
    private var voiceDownAt = 0L
    private var voiceWasListening = false
        set(v) { if (field != v) { field = v; rebuild() } }
    /** لغة الكتابة الصوتية حسب التخطيط الحالي */
    val voiceLocale: String get() = lang.locale
    private var cursorMode = false
    private var cursorX = 0f
    private var delX = 0f   // بداية سحبة مسح الكلمة
    private val cursorStart = Runnable {
        if (spaceTrack && !spaceSwiped && !searching) { cursorMode = true; Feedback.tap(this) }
    }

    fun setWords(w: List<String>) = setBar(w, emojis)

    /** شريط الاقتراحات: كلمات + إيموجي */
    fun setBar(w: List<String>, e: List<String>) {
        if (w == words && e == emojis) return
        words = w; emojis = e; forceTools = false
        if (!searching && mode == 0 && updateBarInPlace()) { invalidateBar(); return }
        if (!searching && mode == 0) {
            val oldH = totalH
            build(); if (width > 0) layoutKeys(width.toFloat())
            // الارتفاع نفسه أغلب الوقت: بدون requestLayout حتى ما يعيد قياس النافذة مع كل حرف
            if (abs(totalH - oldH) > 1f) requestLayout()
            invalidate()
        }
    }

    var mode = 0          // 0 حروف، 1 رموز، 2 إيموجي، 3 رموز إضافية
    var shift = 0         // 0 طافي، 1 حرف واحد، 2 caps lock

    // وضع البحث: حروف الكيبورد تنكتب داخل شريط البحث بدل التطبيق
    var searching = false
        private set
    private var searchKind = 0           // 1 إيموجي، 2 GIF
    private val query = StringBuilder()
    private var savedMode = 0
    private var savedScroll = 0f
    private var resCells: Array<String?> = emptyArray()
    /** ارتفاع الكيبورد خارج البحث (تستخدمه لوحة GIF/الحافظة لتأخذ نفس الحجم) */
    var normalHeight = 0
        private set
    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.LEFT }
    private var langIdx = Prefs.lang(ctx).coerceIn(0, Layouts.all.size - 1)
    private val lang get() = Layouts.all[langIdx]

    private var pressed: Key? = null

    // الكتابة السريعة بإصبعين: كل إصبع له زره، ونزول إصبع جديد يثبّت حرف الإصبع اللي قبله فوراً
    // (مثل سامسونغ/Gboard) حتى ما تضيع ضغطة ولا يتبدّل ترتيب الحروف من تكتب بسرعة بإبهامين.
    private val pointers = LinkedHashMap<Int, Key?>()
    private val committedIds = HashSet<Int>()   // أصابع ثبّتنا حرفها وبعدها على الشاشة: رفعها ما يكتب شي
    private var primaryId = -1                   // الإصبع الأول: صاحب المسافة/التمرير/الضغط المطوّل
    private var delId = -1                       // الإصبع اللي ماسك ⌫ ويكرّر الحذف
    private var lpArmed = false
    private var armX = 0f
    private var armY = 0f

    // قيم إعدادات تنقرأ مرة وحدة وتنحفظ، بدل قراءتها من SharedPreferences بكل رسمة وكل حركة إصبع
    private var fontScale = 1f
    private var previewOn = true
    private var touchOffX = 0f
    private var touchOffY = 0f
    private var swipeOn = false
    private var lpDelayMs = 400L
    private var delRepeatMs = 45L
    private var sugCol = 0
    private val hintCache = HashMap<String, String?>()
    private val bgPaint = Paint()

    private fun refreshTouchPrefs() {
        fontScale = Prefs.font(context)
        previewOn = Prefs.keyPreview(context)
        touchOffX = context.dp(Prefs.touchOffsetX(context)).toFloat()
        touchOffY = context.dp(Prefs.touchOffsetY(context)).toFloat()
        swipeOn = Prefs.swipeTyping(context)
        lpDelayMs = Prefs.longPressDelay(context).toLong()
        delRepeatMs = Prefs.deleteRepeatMs(context).toLong()
        sugCol = Prefs.sugColor(context)
        oneHandOn = Prefs.oneHand(context)
        oneHandSide = Prefs.oneHandSide(context)
    }

    /** الزر المضغوط المعروض = زر آخر إصبع نزل وبعده ما تثبّت */
    private fun refreshPressed() {
        pressed = pointers.values.lastOrNull { it != null }
    }

    // إعادة رسم جزئية: بس منطقة الزر المضغوط وفقاعة المعاينة فوقه، بدل رسم
    // الكيبورد كله مع كل نزول/رفع إصبع — الرسم الكامل المتكرر أثناء الكتابة
    // يستهلك معالجاً وبطارية ويسخّن الجهاز بدون داعٍ.
    private var drawnPressed: Key? = null
    private fun invalidateKeyArea(k: Key?) {
        if (k == null || width == 0) return
        val padX = maxOf(k.r.width() * 0.4f, context.dp(14).toFloat())
        val top = if (k.code == 0 && k.label.length == 1) k.r.top - context.dp(70) else k.r.top
        invalidate(
            (k.r.left - padX).toInt().coerceAtLeast(0),
            top.toInt().coerceAtLeast(0),
            (k.r.right + padX).toInt().coerceAtMost(width),
            (k.r.bottom + gap).toInt().coerceAtMost(height)
        )
    }
    /** يناديها مسار اللمس بدل invalidate() الكاملة: يرسم الزر القديم والجديد بس */
    private fun invalidateTouch() {
        if (popupKey != null || gliding || dragId != null) { invalidate(); drawnPressed = pressed; return }
        invalidateKeyArea(drawnPressed)
        if (pressed !== drawnPressed) invalidateKeyArea(pressed)
        drawnPressed = pressed
    }
    /** شريط الاقتراحات تغيّر: نرسم صف الشريط بس، مو الكيبورد كله */
    private fun invalidateBar() {
        val row = rows.firstOrNull { r -> r.keys.any { isSug(it) } }
        if (row == null || width == 0) { invalidate(); return }
        val bottom = row.keys.maxOf { it.r.bottom }
        invalidate(0, 0, width, (bottom + gap).toInt().coerceAtMost(height))
    }

    // الضغط المطوّل: نافذة البدائل تُرسم فوق الحرف
    private var popupKey: Key? = null
    private var popupAlts: List<String> = emptyList()
    private var popupSel = -1
    private var popupCellW = 0f
    private var popupFlip = false      // البدائل تمتد لليسار (الزر قريب من الحافة اليمنى)
    private var popupMoved = false
    private var touchX = 0f
    private var touchY = 0f
    private var popupX = 0f
    private var popupY = 0f
    private val popupRect = RectF()
    private val longPress = Runnable { startPopup() }
    private val settingsHold = Runnable {
        if (pressed?.code == SETTINGS) {
            pointers[primaryId] = null; committedIds += primaryId; refreshPressed()   // حتى رفع الإصبع ما يفتح اللوحة الصغيرة
            Feedback.tap(this)
            invalidateTouch()
            l.onSettingsLong()
        }
    }
    private var lpEnabled = true
    private var langMode = 0   // 0 الاثنين، 1 سحب المسافة فقط، 2 زر 🌐 فقط
    private var hintsOn = true
    private var keyAlpha = 255
    private var keyWidthPct = 100
    private var pressedCol = 0
    private var shiftCol = 0
    private var borderW = 0f
    private var borderCol = 0
    private var shadowOn = false
    private var hintSizePct = 100
    private var bgAlpha = 255
    private var bgBmp: Bitmap? = null
    private val bgSrc = Rect()
    private val bgDst = Rect()
    // مساحة الكيبورد الفعلية (تصغر إذا اختار المستخدم عرضاً أقل من الشاشة)
    private var x0 = 0f
    private var contentW = 0f
    // وضع يد وحدة: الكيبورد منكمش لجهة، والشريط الفارغ بيه زر توسيع وزر تبديل جهة
    private var oneHandOn = false
    private var oneHandSide = 0   // 0 يمين، 1 يسار
    private var stripTouch = false

    // السحب على المسافة لتبديل اللغة
    private var spaceTrack = false
    private var spaceSwiped = false
    private var swipeX = 0f
    private var totalH = 0f
    private var lastShift = 0L

    // إيموجي: سكرول عمودي
    private var scrollY = 0f
    private var emojiCat = 0   // مجموعة الإيموجي الحالية: التمرير يبقى داخلها وما يعبر للي بعدها
    private var cellW = 1f
    private var cellH = 1f
    private var gridDrag = false
    private var gridId = -1
    private var moved = false
    private var downY = 0f
    private var lastY = 0f
    private var pressedCell = -1
    private var hSwipe = false
    private var downX = 0f
    private var vt: VelocityTracker? = null

    // الكتابة بالتمرير على الحروف
    private var gliding = false
    private var glideStartX = 0f
    private var glideStartY = 0f
    private var glideLastX = 0f
    private var glideLastY = 0f
    private val glideKeys = ArrayList<String>()
    private val glidePts = ArrayList<Float>()   // x,y,x,y… لرسم أثر الإصبع
    private val glidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    private val repeat = object : Runnable {
        override fun run() { doDelete(); hd.postDelayed(this, delRepeatMs) }
    }

    init { applyTheme(); build() }

    // حقول الأرقام/الهاتف تقبل الأرقام الإنكليزية بس، فنعرضها حتى لو المختار عربية
    private var latinOnly = false

    private fun digitKeys(): List<Key> {
        val d = if (Prefs.arabicDigits(context) && !latinOnly) Layouts.AR_DIGITS else Layouts.EN_DIGITS
        return d.map { Key(it.toString()) }
    }

    fun startInput(newMode: Int, capitalize: Boolean, numericField: Boolean = false) {
        latinOnly = numericField
        searching = false; searchKind = 0; words = emptyList(); emojis = emptyList(); forceTools = false
        mode = newMode
        val en = Prefs.enabledLangs(context)
        val sl = Prefs.startLang(context)
        if (sl in en) langIdx = sl else if (langIdx !in en) langIdx = en[0]
        shift = if (capitalize && lang.hasCase) 1 else 0
        rebuild()
    }

    /** يقرأ المظهر من الإعدادات (ألوان، استدارة، مسافات، خط، خلفية) */
    private fun applyTheme() {
        refreshTouchPrefs()
        val c = context
        colors = Colors(c)
        gap = c.dp(Prefs.keyGap(c)).toFloat()
        radius = c.dp(20) * Prefs.keyRadius(c) / 100f
        keyAlpha = Prefs.keyAlpha(c) * 255 / 100
        keyWidthPct = Prefs.keyWidthPct(c)
        pressedCol = Prefs.pressedColor(c)
        shiftCol = Prefs.shiftColor(c)
        borderW = c.dp(Prefs.keyBorderWidth(c)).toFloat()
        borderCol = Prefs.keyBorderColor(c)
        shadowOn = Prefs.keyShadow(c)
        hintSizePct = Prefs.hintSizePct(c)
        bgAlpha = Prefs.bgAlpha(c) * 255 / 100
        // لون الحرف البديل يُطبّق بعد اللون الافتراضي تحت
        val tf = Fonts.typeface(Prefs.fontStyle(c))
        textPaint.color = colors.text
        textPaint.typeface = tf
        hintPaint.color = (colors.text and 0x00FFFFFF) or (0x99 shl 24)
        hintPaint.typeface = tf
        val hc = Prefs.hintColor(c)
        if (hc != 0) hintPaint.color = hc
        bgBmp = BgImage.get(c)
    }

    private fun drawBg(c: Canvas, b: Bitmap) {
        val vw = width; val vh = height
        if (vw == 0 || vh == 0) return
        val s = maxOf(vw / b.width.toFloat(), vh / b.height.toFloat())
        val sw = (vw / s).toInt().coerceAtMost(b.width)
        val sh = (vh / s).toInt().coerceAtMost(b.height)
        val sx = (b.width - sw) / 2
        val sy = (b.height - sh) / 2
        bgSrc.set(sx, sy, sx + sw, sy + sh)
        bgDst.set(0, 0, vw, vh)
        bgPaint.alpha = bgAlpha
        c.drawBitmap(b, bgSrc, bgDst, bgPaint)
    }

    fun setSuggestion(item: ClipItem?) {
        if (item === suggestion) return
        suggestion = item
        thumb = null
        if (item != null && item.type == ClipStore.IMAGE) {
            val path = ClipStore.imageFile(context, item.data).path
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, o)
            o.inSampleSize = maxOf(1, o.outHeight / context.dp(48))
            o.inJustDecodeBounds = false
            thumb = BitmapFactory.decodeFile(path, o)
        }
        if (!searching) rebuild()   // بوضع البحث يظهر بعد ما يخلص
    }

    private fun dismissSuggestion() {
        if (suggestion == null || searching) return
        l.onSuggestionClosed()
        setSuggestion(null)
    }

    /** وضع الاختيار (لمحرر الحروف البديلة): الضغطة تختار الحرف وما تكتبه */
    var onPick: ((String) -> Unit)? = null
    var picked: String? = null
        set(v) { field = v; invalidate() }

    /** يعرض لغة معينة بدون ما يغيّر اللغة المحفوظة */
    fun showLang(x: Layouts.Lang) {
        langIdx = Layouts.all.indexOf(x)
        mode = 0
        rebuild()
    }

    fun rebuild() {
        hd.removeCallbacks(longPress); clearPopup()
        applyTheme()
        build()
        if (width > 0) layoutKeys(width.toFloat())
        requestLayout()
        invalidate()
    }

    /** شريط الاقتراحات: نص عادي بدون مستطيلات، يفصل بينه خط رفيع (مثل كيبورد سامسونغ) */
    /**
     * إذا شريط الاقتراحات موجود وبنفس عدد الخانات، نبدّل كلماته بمكانها بدل إعادة بناء
     * الكيبورد كله وتخطيطه مع كل حرف — هذا كان أثقل شي أثناء الكتابة السريعة.
     */
    private fun updateBarInPlace(): Boolean {
        if (suggestion != null || width == 0) return false
        val row = rows.firstOrNull { r -> r.keys.any { isSug(it) } } ?: return false
        if (words.isEmpty() && emojis.isEmpty()) return false   // الرجوع لشريط الأدوات يحتاج بناءً
        val withToggle = row.keys.any { it.code == TOGGLE }
        val fresh = sugRow(withToggle).keys
        // نفس العدد: نبدّل التسميات بمكانها. عدد مختلف: نبدّل مفاتيح صف الشريط
        // ونعيد تخطيط هذا الصف وحده — بدل build() كاملة (قراءات إعدادات ومسح
        // كاش التلميحات وإعادة إنشاء كل الأزرار) مع كل حرف يتغيّر بيه عدد الاقتراحات.
        if (fresh.size == row.keys.size && fresh.indices.all {
                fresh[it].code == row.keys[it].code && fresh[it].weight == row.keys[it].weight }) {
            for (i in fresh.indices) row.keys[i].label = fresh[i].label
            return true
        }
        val top = row.keys.minOf { it.r.top }
        val bottom = row.keys.maxOf { it.r.bottom }
        if (bottom <= top) return false
        row.keys = fresh
        val sum = fresh.sumOf { it.weight.toDouble() }.toFloat()
        val uw = contentW / sum
        var x = x0
        for (k in fresh) { k.r.set(x, top, x + k.weight * uw, bottom); x += k.weight * uw }
        return true
    }

    private fun sugRow(withToggle: Boolean): Row {
        val ks = ArrayList<Key>()
        if (withToggle) ks += Key(" ", TOGGLE, 1f, "toggle")
        words.take(3).forEachIndexed { i, w ->
            ks += Key(w, WORD - i, if ('@' in w) (1.6f + w.length * 0.16f).coerceAtMost(4.2f) else 2.6f)
        }
        emojis.take(3).forEachIndexed { i, e -> ks += Key(e, EMO - i, 1.3f) }
        if (lang.locale.startsWith("ar")) ks.reverse()   // العربي: أول اقتراح عند اليمين
        return Row(ks, true, 0.8f)
    }

    private fun build() {
        refreshTouchPrefs()
        hintCache.clear()
        lpEnabled = Prefs.longPress(context)
        hintsOn = Prefs.hints(context)
        langMode = Prefs.langMode(context)
        rows.clear()
        val max = lang.rows[0].size.toFloat()
        val tbItems = if (Prefs.toolbarShow(context)) ToolbarItems.visible(context) else emptyList()
        // المنسوخ الجديد ياخذ مكان شريط الأدوات مؤقتاً (✕ يرجّعه)
        val toolbar: Row? =
            if (suggestion != null) Row(listOf(Key(" ", SUGGEST, 8.6f), Key("✕", SUGCLOSE, 1.4f)), true, 0.75f)
            else if (mode == 0 && !forceTools && (words.isNotEmpty() || emojis.isNotEmpty())) sugRow(tbItems.isNotEmpty())
            else if (tbItems.isEmpty()) null
            else Row(tbItems.map { Key(it.label, it.code, 1f, if (it.code == VOICE && listening) "voice_on" else it.id) } +
                Key("⋯", MORE, 1f, "more"), true, 0.8f)
        if (searching) {
            // شريط البحث + ✕، وبعده شبكة النتائج (للإيموجي فقط؛ نتائج الـ GIF تظهر بلوحة الـ GIF فوق)
            rows += Row(listOf(Key(" ", SBAR, 8f), Key("✕", SCLOSE, 1.4f)), true, 0.9f)
            if (searchKind == 1) rows += Row(emptyList(), true, 1.8f)
            if (searchKind == 5) {
                val name = TR_LANGS.firstOrNull { it.first == targetLang }?.second ?: targetLang
                rows += Row(listOf(Key("الترجمة إلى: $name ▾", TPICK)), true, 0.75f)
                if (picking) TR_LANGS.indices.chunked(5).forEach { line ->
                    rows += Row(line.map { Key(TR_LANGS[it].second, TLANG - it) }, true, 0.75f)
                }
            }
        }
        // إذا صف الأرقام مفعّل، صفحات الرموز تاخذ صف زيادة حتى يبقى نفس الارتفاع
        val tall = Prefs.numRow(context) && !searching
        when (mode) {
            0 -> {
                if (!searching && toolbar != null) rows += toolbar
                if (Prefs.numRow(context) && !searching) rows += Row(digitKeys(), true, 0.85f)
                rows += Row(lang.rows[0].map { Key(it) }, true, 1f)
                rows += Row(lang.rows[1].map { Key(it) }, false, 1f)
                val extra = max - lang.rows[2].size
                val k3 = ArrayList<Key>()
                if (lang.hasCase) {
                    k3.add(Key("⇧", SHIFT, extra / 2))
                    k3.addAll(lang.rows[2].map { Key(it) })
                    k3.add(Key("⌫", DEL, extra / 2))
                } else {
                    // العربي 11 حرف بالصف الثالث فالحذف كان ينضغط لصفر تقريباً:
                    // نعطيه عرضاً حقيقياً والحروف تتقاسم الباقي
                    val delW = Prefs.delWidth(context) / 100f
                    val letterW = (max - delW) / lang.rows[2].size
                    k3.addAll(lang.rows[2].map { Key(it, 0, letterW) })
                    k3.add(Key("⌫", DEL, delW))
                }
                rows += Row(k3, true, 1f)
                rows += bottom(max, Key("?123", SYM, 1.5f))
            }
            1 -> {
                if (!searching && toolbar != null) rows += toolbar
                rows += Row(digitKeys(), true, if (tall) 0.85f else 1f)
                if (tall) rows += Row("~_=<>[]{}|".map { Key(it.toString()) }, true, 1f)
                rows += Row("@#$%&-+()/".map { Key(it.toString()) }, true, 1f)
                rows += Row("*\"':;!?،؟".map { Key(it.toString()) }.let { listOf(Key("=\\<", SYM2, 1.5f)) + it } + Key("⌫", DEL, 1.5f), true, 1f)
                rows += bottom(10f, Key("ABC", ABC, 1.5f))
            }
            3 -> {
                if (!searching && toolbar != null) rows += toolbar
                if (tall) rows += Row("√π∆¢¤±µ¿¡★".map { Key(it.toString()) }, true, 0.85f)
                rows += Row("=×÷<>^[]{}".map { Key(it.toString()) }, true, 1f)
                rows += Row("_\\|~`€£¥°•".map { Key(it.toString()) }, true, 1f)
                rows += Row(listOf(Key("?123", SYM, 1.5f)) + "©®™…؛.,§¶".map { Key(it.toString()) } + Key("⌫", DEL, 1.5f), true, 1f)
                rows += bottom(10f, Key("ABC", ABC, 1.5f))
            }
            else -> {
                try { Emoji.load(context) } catch (e: Exception) { }
                rows += Row((listOf(Key("🔍", SEARCH, 1.2f)) + Emoji.tabs.mapIndexed { i, t -> Key(t, CAT - i) }).reversed(), true, 0.75f)
                rows += Row(emptyList(), true, if (tall) 4.05f else 3.2f)   // مكان الشبكة (تُرسم يدوياً)
                rows += Row(
                    listOf(Key("ABC", ABC, 2f), Key(spaceLabel(), SPACE, 5f), Key("⌫", DEL, 2f)),
                    true, 0.8f
                )
            }
        }
    }

    /** اسم اللغة على المسافة، مع أسهم تدل على إمكانية السحب */
    private fun spaceLabel() =
        if (Prefs.enabledLangs(context).size > 1 && langMode != 2) "‹  ${lang.name}  ›" else lang.name

    private fun switchLang(step: Int) {
        val en = Prefs.enabledLangs(context)
        if (en.size <= 1) return
        val n = Layouts.all.size
        var i = langIdx
        do { i = (i + step + n) % n } while (i !in en)
        langIdx = i
        Prefs.setLang(context, langIdx)
        shift = 0
        rebuild()
    }

    private fun bottom(max: Float, first: Key): Row {
        // زر 🌐 يختفي إذا التبديل بالسحب فقط أو إذا لغة وحدة مفعّلة، والمسافة تتوسّع
        val globe = langMode != 1 && Prefs.enabledLangs(context).size > 1
        val emo = !searching && Prefs.emojiKey(context)
        val mic = !searching && Prefs.micBottom(context)
        val keys = ArrayList<Key>()
        keys += first
        if (globe) keys += Key("🌐", LANG)
        if (emo) keys += Key("😊", EMOJI)
        val used = first.weight + 1.5f + 1f + (if (globe) 1f else 0f) + (if (emo) 1f else 0f) +
            (if (mic) 1f else 0f)
        if (mic && Prefs.micSide(context) == 1) keys += Key("🎤", VOICE)
        keys += Key(spaceLabel(), SPACE, max - used)
        if (mic && Prefs.micSide(context) == 0) keys += Key("🎤", VOICE)
        keys += Key(".")
        keys += Key("⏎", ENTER, 1.5f)
        return Row(keys, true, 1f)
    }

    private fun layoutKeys(fullW: Float) {
        val w = if (oneHandOn && !searching) fullW * 0.78f
                else fullW * Prefs.widthPct(context) / 100f
        contentW = w
        x0 = if (oneHandOn && !searching) {
            if (oneHandSide == 0) fullW - w else 0f
        } else when (Prefs.align(context)) { 1 -> 0f; 2 -> fullW - w; else -> (fullW - w) / 2 }
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val scaleF = if (landscape) Prefs.landscapeScale(context) else Prefs.scale(context)
        val unit = context.dp(46) * scaleF * (if (searching) 0.9f else 1f)
        val maxCols = lang.rows[0].size.toFloat()
        var y = padTop
        for (row in rows) {
            val h = unit * row.hf
            if (row.keys.isEmpty()) {
                gridRect.set(x0, y, x0 + w, y + h)
                y += h
                continue
            }
            val sum = row.keys.sumOf { it.weight.toDouble() }.toFloat()
            val uw = if (row.fill) w / sum else w / maxCols
            var x = x0 + (if (row.fill) 0f else (w - sum * uw) / 2)
            for (k in row.keys) {
                k.r.set(x, y, x + k.weight * uw, y + h)
                x += k.weight * uw
            }
            y += h
        }
        totalH = y + padTop
        val cols = Prefs.emojiCols(context)
        if (gridOn()) Emoji.layout(cols)
        cellW = w / cols
        cellH = unit * Prefs.emoji(context)
        scrollY = scrollY.coerceIn(minScroll(), maxScroll())
    }

    private fun catEndRow(): Int =
        if (emojiCat + 1 < Emoji.catStart.size) Emoji.catStart[emojiCat + 1]
        else (gCells().size + Emoji.cols - 1) / Emoji.cols

    private fun minScroll(): Float = if (searching) 0f else Emoji.catStart.getOrElse(emojiCat) { 0 } * cellH

    private fun maxScroll(): Float {
        if (searching) {
            val totalRows = (gCells().size + Emoji.cols - 1) / Emoji.cols
            return maxOf(0f, totalRows * cellH - gridRect.height())
        }
        return maxOf(minScroll(), catEndRow() * cellH - gridRect.height())
    }

    private fun curCat(): Int = emojiCat

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        layoutKeys(w.toFloat())
        if (!searching) normalHeight = totalH.toInt()
        setMeasuredDimension(w, totalH.toInt())
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollY = scroller.currY.toFloat().coerceIn(minScroll(), maxScroll())
            postInvalidateOnAnimation()
        }
    }

    override fun onDraw(c: Canvas) {
        val t0 = System.nanoTime()
        onDrawInner(c)
        val us = (System.nanoTime() - t0) / 1000
        speedDrawUs = if (speedDrawUs == 0L) us else (speedDrawUs * 15 + us) / 16
    }

    private fun drawOneHandStrip(c: Canvas) {
        if (!oneHandOn || searching || width == 0) return
        val stripW = width - contentW
        if (stripW < context.dp(24)) return
        val cx = if (oneHandSide == 0) stripW / 2 else width - stripW / 2
        val r = minOf(stripW * 0.38f, context.dp(26).toFloat())
        for ((cy, glyph) in listOf(totalH * 0.30f to "⤢", totalH * 0.70f to "⇄")) {
            keyPaint.color = colors.special; keyPaint.alpha = 255
            c.drawCircle(cx, cy, r, keyPaint)
            textPaint.color = colors.text
            textPaint.textSize = r * 1.1f
            val fm = textPaint.fontMetrics
            c.drawText(glyph, cx, cy - (fm.ascent + fm.descent) / 2, textPaint)
        }
    }

    private fun onDrawInner(c: Canvas) {
        c.drawColor((bgAlpha shl 24) or (colors.bg and 0x00FFFFFF))
        bgBmp?.let { drawBg(c, it) }
        val fs = fontScale
        val cat = if (mode == 2) curCat() else -1
        for (row in rows) for (k in row.keys) {
            if (k.label.isEmpty()) continue
            // عرض الأزرار: نوسّع/نضيّق الزر أفقياً حول مركزه (منطقة اللمس تبقى نفسها)
            val expand = k.r.width() * (keyWidthPct - 100) / 200f
            rect.set(
                maxOf(x0, k.r.left + gap - expand), k.r.top + gap,
                minOf(x0 + contentW, k.r.right - gap + expand), k.r.bottom - gap
            )
            if (k.code == SBAR) { drawSearchBar(c); continue }
            if (k.code == SUGGEST) { drawSuggestion(c, k === pressed); continue }
            if (k.code == TOGGLE) {
                Icons.draw(c, "toggle", rect.centerX(), rect.centerY(), minOf(rect.height(), rect.width()) * 0.6f, colors.text)
                continue
            }
            if (isSug(k)) { drawSug(c, k); continue }
            if (k.icon != null) { drawToolbarIcon(c, k); continue }
            keyPaint.color = when {
                k === pressed -> if (pressedCol != 0) pressedCol else colors.pressed
                k.code == 0 && k.label == picked -> colors.pressed
                k.code <= TLANG && k.code > TLANG - TR_LANGS.size && TR_LANGS[TLANG - k.code].first == targetLang -> colors.pressed
                k.code == SHIFT && shift > 0 -> when {
                    shiftCol != 0 -> shiftCol
                    pressedCol != 0 -> pressedCol
                    else -> colors.pressed
                }
                k.code <= CAT && CAT - k.code == cat -> colors.pressed
                k.code <= WORD && k.code >= WORD - 2 -> sugBg()
                k.code != 0 && k.code != SPACE && k.code > CAT -> colors.special
                k.code <= CAT -> colors.bg
                else -> colors.key
            }
            if (keyAlpha < 255) keyPaint.alpha = keyAlpha
            if (shadowOn) {
                val fillCol = keyPaint.color
                keyPaint.color = 0x33000000
                val off = context.dp(2).toFloat()
                rect.offset(0f, off)
                c.drawRoundRect(rect, radius, radius, keyPaint)
                rect.offset(0f, -off)
                keyPaint.color = fillCol
            }
            c.drawRoundRect(rect, radius, radius, keyPaint)
            if (borderW > 0f) {
                keyPaint.style = Paint.Style.STROKE
                keyPaint.strokeWidth = borderW
                keyPaint.color = if (borderCol != 0) borderCol else colors.text
                keyPaint.alpha = 160
                c.drawRoundRect(rect, radius, radius, keyPaint)
                keyPaint.style = Paint.Style.FILL
                keyPaint.alpha = 255
            }
            if (k.code == SEARCH) {
                drawMagnifier(c, rect.centerX(), rect.centerY(), rect.height() * 0.6f, colors.text)
                continue
            }
            if (k.code == EMOJI) {
                drawSmiley(c, rect.centerX(), rect.centerY(), minOf(rect.height() * 0.5f, rect.width() * 0.62f), colors.text)
                continue
            }
            if (k.code == VOICE) {
                drawMic(c, rect.centerX(), rect.centerY(), minOf(rect.height() * 0.46f, rect.width() * 0.6f),
                    if (listening) colors.accent else colors.text)
                continue
            }

            val label = when {
                k.code == SHIFT -> when (shift) { 0 -> "⇧"; 1 -> "⬆"; else -> "⇪" }
                k.code == 0 && mode == 0 && lang.hasCase && shift > 0 -> k.label.uppercase()
                else -> k.label
            }
            if (k.code <= WORD && k.code >= WORD - 2) {   // الاختصار الطويل ينقص بثلاث نقاط
                sugPaint.color = sugText(); sugPaint.typeface = textPaint.typeface
                sugPaint.textSize = rect.height() * 0.42f
                val t = TextUtils.ellipsize(label, sugPaint, rect.width() * 0.92f, TextUtils.TruncateAt.END).toString()
                val m = sugPaint.fontMetrics
                c.drawText(t, rect.centerX() - sugPaint.measureText(t) / 2, rect.centerY() - (m.ascent + m.descent) / 2, sugPaint)
                continue
            }
            val small = k.code == SPACE || (k.code != 0 && k.label.length > 1 && k.label[0].code < 0x2000)
            val base = if (small) 0.30f else 0.42f
            textPaint.textSize = minOf(rect.height() * base * fs, rect.height() * 0.8f)
            val fm = textPaint.fontMetrics
            val hint = hintFor(k)
            // الحرف الأساسي ينزل شوي إذا اكو تلميح حتى ما يلتصق بيه
            val dy = if (hint != null) rect.height() * 0.05f else 0f
            c.drawText(label, rect.centerX(), rect.centerY() + dy - (fm.ascent + fm.descent) / 2, textPaint)
            if (hint != null) {
                hintPaint.textSize = minOf(rect.height() * 0.25f * fs * hintSizePct / 100f, rect.height() * 0.45f)
                val hm = hintPaint.fontMetrics
                c.drawText(hint, rect.left + rect.width() * 0.10f, rect.top + rect.height() * 0.07f - hm.ascent, hintPaint)
            }
        }
        if (gridOn()) drawGrid(c)
        if (gliding && glidePts.size >= 4) {
            glidePaint.color = colors.accent
            glidePaint.strokeWidth = context.dp(4).toFloat()
            glidePaint.alpha = 180
            for (i in 2 until glidePts.size step 2)
                c.drawLine(glidePts[i - 2], glidePts[i - 1], glidePts[i], glidePts[i + 1], glidePaint)
            glidePaint.alpha = 255
        }
        drawDragging(c)
        drawOneHandStrip(c)
        if (popupKey != null) drawPopup(c) else drawKeyPreview(c)
    }

    private var boldTf: Typeface? = null
    private var boldTfBase: Typeface? = null
    private fun boldTypeface(): Typeface {
        if (boldTf == null || boldTfBase !== textPaint.typeface) {
            boldTfBase = textPaint.typeface
            boldTf = Typeface.create(textPaint.typeface, Typeface.BOLD)
        }
        return boldTf!!
    }

    /** اقتراح كلمة/إيموجي: نص بدون خلفية، وفاصل رفيع بينه وبين اللي قبله */
    private fun drawSug(c: Canvas, k: Key) {
        val h = rect.height()
        val emoji = k.code <= EMO && k.code >= EMO - 2
        if (k === pressed) {
            keyPaint.color = colors.pressed; keyPaint.alpha = 140
            c.drawRoundRect(rect, h / 2, h / 2, keyPaint); keyPaint.alpha = 255
        }
        sugPaint.style = Paint.Style.FILL
        sugPaint.color = colors.text
        sugPaint.typeface = if (emoji) Typeface.DEFAULT else boldTypeface()
        sugPaint.textSize = h * when { emoji -> 0.55f; '@' in k.label -> 0.34f; ' ' in k.label -> 0.36f; else -> 0.46f }
        val availW = rect.width() * 0.94f
        val measured = sugPaint.measureText(k.label)
        if (measured > availW && measured > 0f)
            sugPaint.textSize = (sugPaint.textSize * availW / measured).coerceAtLeast(h * 0.20f)
        val t = TextUtils.ellipsize(k.label, sugPaint, availW, TextUtils.TruncateAt.END).toString()
        val m = sugPaint.fontMetrics
        c.drawText(t, rect.centerX() - sugPaint.measureText(t) / 2, rect.centerY() - (m.ascent + m.descent) / 2, sugPaint)
        val hasLeft = rows.any { r -> r.keys.any { o -> o !== k && isSug(o) && o.r.right <= k.r.left + 1f } }
        if (hasLeft) {
            keyPaint.color = colors.text; keyPaint.alpha = 50
            val lw = context.dp(1).toFloat()
            c.drawRect(k.r.left - lw / 2, rect.centerY() - h * 0.22f, k.r.left + lw / 2, rect.centerY() + h * 0.22f, keyPaint)
            keyPaint.alpha = 255
        }
    }

    /** الأداة المسحوبة تتبع الإصبع فوق الشريط */
    private fun drawDragging(c: Canvas) {
        val id = dragId ?: return
        val k = rows.flatMap { it.keys }.firstOrNull { isTool(it) && toolId(it) == id } ?: return
        val d = minOf(k.r.width(), k.r.height()) * 0.94f * 1.18f
        val cx = dragX.coerceIn(x0 + d / 2, x0 + contentW - d / 2)
        val cy = k.r.centerY()
        keyPaint.color = 0x40000000; c.drawCircle(cx, cy + context.dp(2), d / 2f, keyPaint)
        keyPaint.color = colors.pressed; c.drawCircle(cx, cy, d / 2f, keyPaint)
        Icons.draw(c, id, cx, cy, d * 0.5f, colors.text, colors.pressed)
    }

    private fun dragMove(x: Float) {
        dragX = x
        val id = dragId ?: return
        val over = rows.flatMap { it.keys }.firstOrNull { isTool(it) && toolId(it) != id && x >= it.r.left && x <= it.r.right }
        if (over != null && abs(x - over.r.centerX()) < over.r.width() * 0.3f) {
            ToolbarItems.moveTo(context, id, toolId(over) ?: return)
            Feedback.tap(this)
            build(); if (width > 0) layoutKeys(width.toFloat())
        }
        invalidate()
    }

    /** زر شريط الأدوات: دائرة ناعمة بلون الأزرار الخاصة + أيقونة خطية (مثل كيبورد سامسونغ) */
    private fun drawToolbarIcon(c: Canvas, k: Key) {
        val d = minOf(rect.width(), rect.height()) * 0.94f
        val cx = rect.centerX(); val cy = rect.centerY()
        val bubble = if (k === pressed) (if (pressedCol != 0) pressedCol else colors.pressed) else colors.special
        keyPaint.color = bubble
        keyPaint.alpha = if (dragId != null && toolId(k) == dragId) 70 else keyAlpha
        c.drawCircle(cx, cy, d / 2f, keyPaint)
        keyPaint.alpha = 255
        if (dragId != null && toolId(k) == dragId) return    // مكانها الفارغ أثناء السحب
        Icons.draw(c, k.icon ?: return, cx, cy, d * 0.56f, colors.text, bubble)
    }

    // ---------- الضغط المطوّل ----------
    private fun altsFor(k: Key): List<String> {
        if (k.code != 0) return emptyList()
        // الأرقام: الضغط المطوّل يعطي اللغة الثانية أولاً، وبعدها عمليات الحاسبة و =
        Layouts.otherDigit(k.label)?.let { return listOf(it, "+", "-", "×", "÷", "=") }
        if (mode != 0 || !lpEnabled) return emptyList()
        val s = Prefs.alts(context, lang, k.label)
        val up = lang.hasCase && shift > 0
        return s.map { if (up) it.toString().uppercase() else it.toString() }
    }

    /** أول حرف بديل يظهر صغير تحت الحرف (يتبع حالة Shift بالإنجليزي) */
    private val hintCount = 1

    private fun hintFor(k: Key): String? {
        if (!hintsOn || k.code != 0) return null
        val cacheKey = k.label + if (shift > 0) "1" else "0"
        if (hintCache.containsKey(cacheKey)) return hintCache[cacheKey]
        val result = computeHint(k)
        hintCache[cacheKey] = result
        return result
    }

    private fun computeHint(k: Key): String? {
        Layouts.otherDigit(k.label)?.let { return it }
        if (!lpEnabled || mode != 0) return null
        val a = Prefs.alts(context, lang, k.label)
        if (a.isEmpty()) return null
        val up = lang.hasCase && shift > 0
        val sb = StringBuilder()
        for (i in 0 until minOf(hintCount, a.length)) {
            val t = a.substring(i, i + 1)
            sb.append(altDisplay(if (up) t.uppercase() else t))
        }
        return sb.toString()
    }

    private fun armLongPress(k: Key?) {
        hd.removeCallbacks(longPress); hd.removeCallbacks(settingsHold)
        hd.removeCallbacks(dragStart)
        lpArmed = false
        armX = touchX; armY = touchY
        if (k != null && isTool(k) && !searching) hd.postDelayed(dragStart, 450)
        if (k?.code == SETTINGS) hd.postDelayed(settingsHold, 500)
        if (k != null && altsFor(k).isNotEmpty()) {
            lpArmed = true
            hd.postDelayed(longPress, lpDelayMs)
        }
    }

    private fun startPopup() {
        lpArmed = false
        val k = pressed ?: return
        val a = altsFor(k)
        if (a.isEmpty()) return
        val unit = context.dp(46) * Prefs.scale(context)
        // الرقم عنده خيار واحد: يكون محدد جاهز، فيكفي ترفع إصبعك
        popupKey = k; popupAlts = a; popupSel = 0   // البديل الأول محدد جاهز: يكفي ترفع إصبعك
        popupMoved = false; popupX = touchX; popupY = touchY
        popupCellW = minOf(maxOf(k.r.width(), context.dp(40).toFloat()), contentW / a.size.toFloat())
        val w = popupCellW * a.size
        // الخلية الأولى فوق الزر نفسه، والباقي يمتد لليمين أو لليسار حسب المكان
        val start = k.r.centerX() - popupCellW / 2
        popupFlip = start + w > x0 + contentW
        val left = (if (popupFlip) start + popupCellW - w else start).coerceIn(x0, maxOf(x0, x0 + contentW - w))
        val top = maxOf(0f, k.r.top - unit - gap)
        popupRect.set(left, top, left + w, top + unit)
        Feedback.tap(this)
        invalidate()
    }

    private fun popupSelect(x: Float, y: Float) {
        val k = popupKey ?: return
        // رجفة الإصبع الخفيفة ما تغيّر الاختيار
        if (!popupMoved && abs(x - popupX) < context.dp(10) && abs(y - popupY) < context.dp(10)) return
        popupMoved = true
        val cell = ((x - popupRect.left) / popupCellW).toInt().coerceIn(0, popupAlts.size - 1)
        val sel = if (y > k.r.bottom) -1   // سحب للأسفل = الحرف الأصلي
        else if (popupFlip) popupAlts.size - 1 - cell else cell
        if (sel != popupSel) { popupSel = sel; invalidate() }
    }

    /** التشكيل والتطويل يُعرضان مع دائرة منقّطة حتى يبينان، والمكتوب فعلياً العلامة فقط */
    private fun altDisplay(t: String): String {
        val ch = t.firstOrNull() ?: return t
        return if (ch.code in 0x064B..0x065F || ch.code == 0x0670 || ch.code == 0x0640) "\u25CC$t" else t
    }

    private fun clearPopup() { popupKey = null; popupAlts = emptyList(); popupSel = -1 }

    private fun drawPopup(c: Canvas) {
        rect.set(popupRect)
        keyPaint.color = colors.key
        c.drawRoundRect(rect, radius, radius, keyPaint)
        keyPaint.style = Paint.Style.STROKE
        keyPaint.strokeWidth = context.dp(1).toFloat()
        keyPaint.color = colors.pressed
        c.drawRoundRect(rect, radius, radius, keyPaint)
        keyPaint.style = Paint.Style.FILL
        val fs = fontScale
        textPaint.textSize = minOf(popupRect.height() * 0.45f * fs, popupRect.height() * 0.8f)
        val fm = textPaint.fontMetrics
        for ((i, t) in popupAlts.withIndex()) {
            val l0 = popupRect.left + (if (popupFlip) popupAlts.size - 1 - i else i) * popupCellW
            if (i == popupSel) {
                rect.set(l0 + gap, popupRect.top + gap, l0 + popupCellW - gap, popupRect.bottom - gap)
                keyPaint.color = colors.pressed
                c.drawRoundRect(rect, radius, radius, keyPaint)
            }
            c.drawText(altDisplay(t), l0 + popupCellW / 2, popupRect.centerY() - (fm.ascent + fm.descent) / 2, textPaint)
        }
    }

    private fun drawGrid(c: Canvas) {
        val cells = gCells()
        c.save()
        c.clipRect(gridRect)
        if (searching && cells.isEmpty()) {
            // رسالة داخل منطقة النتائج
            textPaint.textSize = minOf(gridRect.height() * 0.2f, context.dp(16).toFloat())
            val m = textPaint.fontMetrics
            val msg = if (query.isEmpty()) "اكتب كلمة للبحث (عربي أو English)" else "ما لقيت نتائج"
            c.drawText(msg, gridRect.centerX(), gridRect.centerY() - (m.ascent + m.descent) / 2, textPaint)
            c.restore()
            return
        }
        textPaint.textSize = minOf(cellW, cellH) * 0.62f
        val fm = textPaint.fontMetrics
        var first = (scrollY / cellH).toInt()
        var last = ((scrollY + gridRect.height()) / cellH).toInt()
        if (!searching) {
            first = maxOf(first, Emoji.catStart.getOrElse(emojiCat) { 0 })
            last = minOf(last, catEndRow() - 1)
        }
        for (r in first..last) for (col in 0 until Emoji.cols) {
            val i = r * Emoji.cols + col
            if (i >= cells.size) break
            val e = cells[i] ?: continue
            val top = gridRect.top + r * cellH - scrollY
            if (i == pressedCell) {
                rect.set(gridRect.right - (col + 1) * cellW + gap, top + gap, gridRect.right - col * cellW - gap, top + cellH - gap)
                keyPaint.color = colors.pressed
                c.drawRoundRect(rect, radius, radius, keyPaint)
            }
            c.drawText(e, gridRect.right - col * cellW - cellW / 2, top + cellH / 2 - (fm.ascent + fm.descent) / 2, textPaint)
        }
        c.restore()
    }

    /** فقاعة كبيرة فوق الإصبع تبين الحرف اللي راح ينكتب، وتقدر تنزلق للحرف الصح قبل ما ترفع إصبعك */
    private fun drawKeyPreview(c: Canvas) {
        val k = pressed ?: return
        if (!previewOn || k.code != 0 || k.label.length != 1) return
        val w = maxOf(k.r.width() * 1.5f, context.dp(54).toFloat())
        val h = context.dp(58).toFloat()
        var left = k.r.centerX() - w / 2
        left = left.coerceIn(2f, maxOf(2f, width - w - 2f))
        val top = maxOf(2f, k.r.top - h - context.dp(6))
        rect.set(left, top, left + w, top + h)
        keyPaint.color = if (pressedCol != 0) pressedCol else colors.pressed
        keyPaint.alpha = 255
        c.drawRoundRect(rect, context.dp(14).toFloat(), context.dp(14).toFloat(), keyPaint)
        val label = if (mode == 0 && lang.hasCase && shift > 0) k.label.uppercase() else k.label
        textPaint.textSize = h * 0.55f
        textPaint.color = colors.text
        val fm = textPaint.fontMetrics
        c.drawText(label, rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2, textPaint)
    }

    /**
     * أي زر قصدته اللمسة؟
     * 1) إذا اللمسة داخل الشكل المرئي للزر (مع عرض الأزرار المعدّل) فهو المقصود،
     *    وإذا تداخل شكلان نختار الأقرب لمركزه — حتى اللي تشوفه هو اللي تضغطه.
     * 2) وإلا منطقة اللمس الكاملة (تشمل الفراغات بين الأزرار).
     * 3) وإلا أقرب زر إذا اللمسة بمنطقة ميتة قريبة (جنب صف الحروف الثاني، أو فوق/تحت الكيبورد بشوي)
     *    حتى ما يضيع الحرف.
     */
    private fun hit(x: Float, y: Float): Key? {
        val ox = x + touchOffX
        val oy = y + touchOffY
        var visual: Key? = null
        var visualDist = Float.MAX_VALUE
        var exact: Key? = null
        var near: Key? = null
        var nearDist = context.dp(20).toFloat()
        for (row in rows) for (k in row.keys) {
            if (k.label.isEmpty()) continue
            val expand = k.r.width() * (keyWidthPct - 100) / 200f
            val vl = maxOf(x0, k.r.left + gap - expand)
            val vr = minOf(x0 + contentW, k.r.right - gap + expand)
            if (ox >= vl && ox <= vr && oy >= k.r.top + gap && oy <= k.r.bottom - gap) {
                val d = abs(ox - k.r.centerX()) + abs(oy - k.r.centerY())
                if (d < visualDist) { visualDist = d; visual = k }
            }
            if (k.r.contains(ox, oy)) exact = k
            val dx = maxOf(k.r.left - ox, 0f, ox - k.r.right)
            val dy = maxOf(k.r.top - oy, 0f, oy - k.r.bottom)
            val d = kotlin.math.hypot(dx, dy)
            if (d < nearDist) { nearDist = d; near = k }
        }
        return visual ?: exact ?: near
    }

    /**
     * الانزلاق للتصحيح قبل رفع الإصبع: الزر الحالي يبقى لين تعبر حدوده بمسافة واضحة (3dp)،
     * حتى الإصبع الكبير ما يقفز بين حرفين على الحد، وبنفس الوقت التصحيح يصير بسرعة.
     * إذا طلع إصبعك لمنطقة ميتة يبقى الحرف، وما يلغي إلا إذا بعدت هواي (سحب للإلغاء).
     */
    private fun slideKey(current: Key?, x: Float, y: Float): Key? {
        val h = hit(x, y)
        if (current == null || h === current) return h ?: current
        val ox = x + touchOffX
        val oy = y + touchOffY
        val m = context.dp(3).toFloat()
        if (ox >= current.r.left - m && ox <= current.r.right + m &&
            oy >= current.r.top - m && oy <= current.r.bottom + m) return current
        if (h != null) return h
        val dx = maxOf(current.r.left - ox, 0f, ox - current.r.right)
        val dy = maxOf(current.r.top - oy, 0f, oy - current.r.bottom)
        return if (kotlin.math.hypot(dx, dy) > context.dp(30)) null else current
    }

    /** من يدخل الإصبع على ⌫ بالانزلاق يبدأ الحذف وتكراره، مثل النزول عليه مباشرة */
    private fun onKeyEntered(id: Int, k: Key, x: Float) {
        if (k.code == DEL) {
            doDelete(); delId = id
            if (id == primaryId) delX = x
            hd.removeCallbacks(repeat); hd.postDelayed(repeat, 400)
        }
    }

    /**
     * يثبّت زر إصبع معيّن الآن: عند رفعه، أو عند نزول إصبع ثاني قبله (rollover).
     * هاي هي حركة الكيبوردات السريعة: ما تنتظر رفع الإصبع الأول حتى تسجّل الثاني.
     */
    private fun commitPointer(id: Int) {
        val t0 = System.nanoTime()
        commitPointerInner(id)
        val us = (System.nanoTime() - t0) / 1000
        speedKeyUs = if (speedKeyUs == 0L) us else (speedKeyUs * 15 + us) / 16
        if (++speedSamples % 50 == 0) {
            Prefs.sp(context).edit()
                .putLong("speed_key_us", speedKeyUs)
                .putLong("speed_draw_us", speedDrawUs)
                .putInt("speed_samples", speedSamples)
                .apply()
        }
    }

    private fun commitPointerInner(id: Int) {
        if (id == primaryId && gliding) {
            pointers[id] = null; committedIds += id
            val path = ArrayList(glideKeys)
            gliding = false; glideKeys.clear(); glidePts.clear()
            Feedback.tap(this)
            if (path.size >= 2) l.onGlide(path)
            refreshPressed(); invalidateTouch(); return
        }
        val k = pointers[id] ?: return
        pointers[id] = null
        committedIds += id
        if (id == delId) { hd.removeCallbacks(repeat); delId = -1 }
        if (id == primaryId) {
            hd.removeCallbacks(longPress); hd.removeCallbacks(settingsHold); hd.removeCallbacks(dragStart)
            lpArmed = false
            val pk = popupKey
            if (pk != null) {
                val sel = popupSel
                val alts = popupAlts
                clearPopup()
                if (sel >= 0 && sel < alts.size) {
                    emit(alts[sel])
                    if (shift == 1) shift = 0
                } else fire(pk)
                refreshPressed(); invalidateTouch(); return
            }
            glideKeys.clear(); glidePts.clear()
            if (spaceTrack) {
                val swiped = spaceSwiped || cursorMode
                spaceTrack = false; spaceSwiped = false; cursorMode = false
                hd.removeCallbacks(cursorStart)
                if (!swiped) fire(k)
                refreshPressed(); invalidateTouch(); return
            }
        }
        if (k.code == VOICE && id == voiceHoldId) {
            voiceHoldId = -1
            val held = SystemClock.uptimeMillis() - voiceDownAt
            // ضغطة سريعة: تشغيل/إيقاف مثل قبل. ضغط مطوّل: رفع الإصبع يوقف التسجيل
            if (voiceWasListening) l.onVoiceHold(false)
            else if (held >= 400) l.onVoiceHold(false)
            refreshPressed(); invalidateTouch(); return
        }
        if (k.code != DEL) fire(k)   // الحذف صار وقت النزول/الدخول على ⌫
        refreshPressed()
        invalidateTouch()
    }

    /** نزول إصبع جديد يثبّت أزرار الأصابع اللي قبله فوراً حتى يبقى ترتيب الحروف صحيح */
    private fun rolloverCommit() {
        if (!gliding && pointers.values.all { it == null }) return
        for (id in ArrayList(pointers.keys)) commitPointer(id)
        refreshPressed()
    }

    private fun pointerDown(id: Int, x: Float, y: Float) {
        rolloverCommit()
        val isPrimary = primaryId == -1
        if (isPrimary) {
            primaryId = id
            touchX = x; touchY = y
            spaceTrack = false; spaceSwiped = false; cursorMode = false
            gliding = false; glideKeys.clear(); glidePts.clear()
            glideStartX = x; glideStartY = y; glideLastX = x; glideLastY = y
            delX = x
        }
        if (dragId != null && !isPrimary) { pointers[id] = null; committedIds += id; return }
        val k = hit(x, y)
        pointers[id] = k
        committedIds.remove(id)
        if (k != null) {
            Feedback.tap(this, k.code)
            onKeyEntered(id, k, x)
            if (k.code == VOICE && Prefs.voiceHold(context)) {
                voiceHoldId = id
                voiceDownAt = SystemClock.uptimeMillis()
                voiceWasListening = listening
                if (!listening) l.onVoiceHold(true)
            }
        }
        if (isPrimary) {
            armLongPress(k)
            spaceTrack = k?.code == SPACE; spaceSwiped = false; swipeX = x
            if (mode == 0 && !searching && swipeOn && k != null && k.code == 0 &&
                k.label.length == 1 && k.label[0].isLetter())
                glideKeys += k.label.lowercase()
            hd.removeCallbacks(cursorStart)
            if (spaceTrack) hd.postDelayed(cursorStart, 350)
        }
        refreshPressed()
        invalidateTouch()
    }

    private fun pointerUp(id: Int) {
        val wasPrimary = id == primaryId
        if (wasPrimary && dragId != null) {
            dragId = null
            pointers.remove(id); committedIds.remove(id)
            primaryId = pointers.keys.firstOrNull() ?: -1
            build(); if (width > 0) layoutKeys(width.toFloat())
            refreshPressed(); invalidateTouch(); return
        }
        commitPointer(id)
        pointers.remove(id); committedIds.remove(id)
        if (wasPrimary) {
            primaryId = pointers.keys.firstOrNull() ?: -1
            spaceTrack = false; spaceSwiped = false; cursorMode = false
            hd.removeCallbacks(cursorStart)
            glideKeys.clear(); glidePts.clear(); gliding = false
        }
        if (pointers.isEmpty()) { primaryId = -1; delId = -1 }
        refreshPressed()
        invalidateTouch()
    }

    /** حركة إصبع عادية: انزلاق للتصحيح مع اهتزاز خفيف عند تبدّل الحرف حتى تحس بيه */
    private fun pointerMove(id: Int, x: Float, y: Float) {
        if (id in committedIds) return
        val current = pointers[id]
        if (current == null) {
            val h = hit(x, y)   // نزل بمنطقة ميتة وانزلق لزر
            if (h != null) {
                pointers[id] = h
                Feedback.tap(this, h.code); onKeyEntered(id, h, x)
                if (id == primaryId) armLongPress(h)
                refreshPressed(); invalidateTouch()
            }
            return
        }
        val h = slideKey(current, x, y)
        if (h !== current) {
            pointers[id] = h
            if (current.code == VOICE && id == voiceHoldId) { voiceHoldId = -1; if (!voiceWasListening) l.onVoiceHold(false) }
            if (current.code == DEL && delId == id) { hd.removeCallbacks(repeat); delId = -1 }
            if (h != null) { Feedback.tap(this, h.code); onKeyEntered(id, h, x) }
            if (id == primaryId) armLongPress(h)
            refreshPressed(); invalidateTouch()
        } else if (id == primaryId && lpArmed &&
            (abs(x - armX) > context.dp(10) || abs(y - armY) > context.dp(10))) {
            // إصبع يتحرك: نأجّل الضغط المطوّل لين يثبت، حتى ما تفتح البدائل وانت تنزلق للتصحيح
            armX = x; armY = y
            hd.removeCallbacks(longPress); hd.postDelayed(longPress, lpDelayMs)
        }
        // سحب أداة/فتح إعدادات مطوّلاً: إذا تحرك الإصبع هواي قبل ما يبدأ، نلغيه
        if (id == primaryId &&
            (abs(x - glideStartX) > context.dp(14) || abs(y - glideStartY) > context.dp(14))) {
            hd.removeCallbacks(dragStart); hd.removeCallbacks(settingsHold)
        }
    }

    /**
     * حركات الإصبع الأول الخاصة (تمرير، مؤشر، سحب مسافة، مسح كلمة).
     * يرجع true إذا استهلك الحركة، وfalse إذا لازم تمر للانزلاق العادي.
     */
    private fun primaryMoveSpecial(x: Float, y: Float): Boolean {
        if (primaryId in committedIds) return false
        if (glideKeys.isNotEmpty() && !spaceTrack) {
            val dist = kotlin.math.hypot(x - glideStartX, y - glideStartY)
            if (!gliding && dist > context.dp(26)) {
                gliding = true
                hd.removeCallbacks(longPress); lpArmed = false
                pointers[primaryId] = null; refreshPressed()
            }
            if (gliding) {
                // نأخذ عينات على الخط بين النقطة السابقة والحالية حتى ما تفوتنا حروف
                val steps = maxOf(1, (kotlin.math.hypot(x - glideLastX, y - glideLastY) / context.dp(10)).toInt())
                for (i in 1..steps) {
                    val sx = glideLastX + (x - glideLastX) * i / steps
                    val sy = glideLastY + (y - glideLastY) * i / steps
                    glidePts += sx; glidePts += sy
                    val k = hit(sx, sy)
                    if (k != null && k.code == 0 && k.label.length == 1 && k.label[0].isLetter()) {
                        val letter = k.label.lowercase()
                        if (glideKeys.lastOrNull() != letter) glideKeys += letter
                    }
                }
                glideLastX = x; glideLastY = y
                invalidate()
                return true
            }
        }
        if (cursorMode) {
            val step = context.dp(12)
            while (abs(x - cursorX) >= step) {
                val d = if (x > cursorX) 1 else -1
                l.onCursor(d); cursorX += d * step
            }
            return true
        }
        cursorX = x
        if (spaceTrack) {
            val dx = x - swipeX
            val dy = y - glideStartY
            // سحب أفقي واضح = تبديل لغة (مرة وحدة لكل سحبة)
            if (langMode != 2 && !spaceSwiped && abs(dx) > context.dp(40) && abs(dx) > abs(dy)) {
                spaceSwiped = true
                pointers[primaryId] = null; committedIds += primaryId; refreshPressed()
                Feedback.tap(this)
                switchLang(if (dx > 0) 1 else -1)
                return true
            }
            // انزلاق عمودي من المسافة لحرف: يلغي المسافة ويصحّح للحرف
            val h = hit(x, y)
            if (!spaceSwiped && h != null && h.code != SPACE && abs(dy) > abs(dx)) {
                spaceTrack = false
                hd.removeCallbacks(cursorStart)
                return false
            }
            return true
        }
        // سحب من ⌫ لليسار = مسح كلمة؛ الحركة اليسرى تبقى على ⌫ وما تنزلق لحرف
        if (pointers[primaryId]?.code == DEL && !searching && x < delX - context.dp(12)) {
            if (delX - x > context.dp(36)) {
                hd.removeCallbacks(repeat)
                delX = x
                Feedback.tap(this, DEL)
                l.onDeleteWord()
            }
            return true
        }
        return false
    }

    private fun cellAt(x: Float, y: Float): Int {
        val col = ((gridRect.right - x) / cellW).toInt().coerceIn(0, Emoji.cols - 1)
        val row = ((y - gridRect.top + scrollY) / cellH).toInt()
        if (!searching && (row < Emoji.catStart.getOrElse(emojiCat) { 0 } || row >= catEndRow())) return -1
        val i = row * Emoji.cols + col
        val cs = gCells()
        return if (i in cs.indices && cs[i] != null) i else -1
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        touchX = e.x; touchY = e.y
        // شريط وضع يد وحدة الفارغ: فوق = توسيع لكيبورد كامل، تحت = تبديل الجهة
        if (oneHandOn && !searching && width > 0) {
            val inStrip = if (oneHandSide == 0) e.x < x0 else e.x > x0 + contentW
            if (e.actionMasked == MotionEvent.ACTION_DOWN && inStrip) {
                stripTouch = true
                Feedback.tap(this)
                if (e.y < totalH / 2) Prefs.setOneHand(context, false)
                else Prefs.setOneHandSide(context, 1 - oneHandSide)
                rebuild()
                return true
            }
            if (stripTouch) {
                if (e.actionMasked == MotionEvent.ACTION_UP ||
                    e.actionMasked == MotionEvent.ACTION_CANCEL) stripTouch = false
                return true
            }
        }
        val pick = onPick
        if (pick != null) {
            if (e.actionMasked == MotionEvent.ACTION_UP) {
                val k = hit(e.x, e.y)
                if (k != null && k.code == 0 && Layouts.otherDigit(k.label) == null) pick(k.label)
            }
            return true
        }
        // ---- شبكة الإيموجي: سحب عمودي، سحب أفقي لتبديل المجموعة، أو ضغط ----
        if (gridOn() && (gridDrag || (e.actionMasked == MotionEvent.ACTION_DOWN && gridRect.contains(e.x, e.y)))) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    gridDrag = true; gridId = e.getPointerId(0); moved = false; hSwipe = false
                    downY = e.y; lastY = e.y; downX = e.x
                    scroller.forceFinished(true)
                    vt?.recycle(); vt = VelocityTracker.obtain(); vt?.addMovement(e)
                    pressedCell = cellAt(e.x, e.y)
                    invalidate()
                }
                MotionEvent.ACTION_MOVE -> {
                    vt?.addMovement(e)
                    if (!moved && !hSwipe) {
                        val dx = e.x - downX
                        val dy = e.y - downY
                        if (!searching && abs(dx) > slop && abs(dx) > abs(dy)) {
                            hSwipe = true; pressedCell = -1        // سحب أفقي = تبديل المجموعة
                        } else if (abs(dy) > slop) {
                            moved = true; pressedCell = -1
                        }
                    }
                    if (moved) {
                        scrollY = (scrollY + (lastY - e.y)).coerceIn(minScroll(), maxScroll())
                        lastY = e.y
                    }
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    if (e.getPointerId(e.actionIndex) != gridId) return true
                    vt?.addMovement(e)
                    val ux = e.getX(e.actionIndex); val uy = e.getY(e.actionIndex)
                    if (hSwipe) {
                        vt?.computeCurrentVelocity(1000)
                        val dx = ux - downX
                        val vx = vt?.xVelocity ?: 0f
                        if (abs(dx) > context.dp(48) || abs(vx) > 900f) swipeCat(if (dx > 0) 1 else -1)
                    } else if (!moved) {
                        val i = cellAt(ux, uy)
                        if (i >= 0) {
                            Feedback.tap(this)
                            gCells()[i]?.let { l.onText(it); Prefs.pushRecentEmoji(context, it) }
                        }
                    } else {
                        vt?.computeCurrentVelocity(1000)
                        scroller.fling(0, scrollY.toInt(), 0, -(vt?.yVelocity ?: 0f).toInt(), 0, 0, minScroll().toInt(), maxScroll().toInt())
                        postInvalidateOnAnimation()
                    }
                    endGridDrag()
                }
                MotionEvent.ACTION_CANCEL -> endGridDrag()
            }
            return true
        }

        // ---- الأزرار العادية (إصبع أو إصبعين: كتابة سريعة بدون ضياع ضغطات) ----
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                hd.removeCallbacks(repeat); hd.removeCallbacks(longPress)
                hd.removeCallbacks(settingsHold); hd.removeCallbacks(dragStart); hd.removeCallbacks(cursorStart)
                pointers.clear(); committedIds.clear(); primaryId = -1; delId = -1
                pointerDown(e.getPointerId(0), e.x, e.y)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = e.actionIndex
                pointerDown(e.getPointerId(idx), e.getX(idx), e.getY(idx))
            }
            MotionEvent.ACTION_MOVE -> {
                val pIdx = if (primaryId != -1) e.findPointerIndex(primaryId) else -1
                if (pIdx >= 0) { touchX = e.getX(pIdx); touchY = e.getY(pIdx) }
                if (dragId != null) {
                    if (pIdx >= 0) dragMove(e.getX(pIdx))
                    return true
                }
                if (popupKey != null) {
                    if (pIdx >= 0) popupSelect(e.getX(pIdx), e.getY(pIdx))
                    return true
                }
                if (pIdx >= 0 && primaryMoveSpecial(e.getX(pIdx), e.getY(pIdx))) return true
                for (id in ArrayList(pointers.keys)) {
                    val idx = e.findPointerIndex(id)
                    if (idx >= 0) pointerMove(id, e.getX(idx), e.getY(idx))
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                pointerUp(e.getPointerId(e.actionIndex))
            }
            MotionEvent.ACTION_CANCEL -> {
                hd.removeCallbacks(repeat); hd.removeCallbacks(longPress); hd.removeCallbacks(settingsHold); hd.removeCallbacks(dragStart)
                hd.removeCallbacks(cursorStart)
                dragId = null
                clearPopup()
                pointers.clear(); committedIds.clear(); primaryId = -1; delId = -1; pressed = null
                gliding = false; glideKeys.clear(); glidePts.clear()
                spaceTrack = false; spaceSwiped = false
                cursorMode = false
                invalidate()
            }
        }
        return true
    }

    private fun endGridDrag() {
        gridDrag = false; gridId = -1; hSwipe = false; pressedCell = -1
        vt?.recycle(); vt = null
        invalidate()
    }

    private fun jumpTo(cat: Int) {
        emojiCat = cat
        val target = Emoji.catStart[cat] * cellH
        scroller.forceFinished(true)
        scroller.startScroll(0, scrollY.toInt(), 0, (target - scrollY).toInt(), 250)
        postInvalidateOnAnimation()
    }

    // ---------- البحث ----------
    private fun gridOn() = mode == 2 || (searching && searchKind == 1)

    private fun gCells(): Array<String?> = if (searching) resCells else Emoji.cells

    /** يكتب بالتطبيق، أو بشريط البحث إذا كنا بوضع البحث */
    private fun emit(s: String) {
        if (!searching) { l.onText(s); dismissSuggestion(); return }   // بدأ يكتب: يختفي الشريط
        if (s.isBlank() && (query.isEmpty() || query.endsWith(' '))) return
        if (searchKind == 3 && query.length >= 30) return
        if ((searchKind == 4 || searchKind == 5) && query.length >= 500) return
        query.append(s)
        onQuery()
    }

    private fun doDelete() {
        if (!searching) { l.onDelete(); return }
        if (query.isNotEmpty()) {
            query.delete(query.offsetByCodePoints(query.length, -1), query.length)
            onQuery()
        }
    }

    private fun onQuery() {
        val q = query.toString()
        if (searchKind == 1) {
            val r = EmojiSearch.search(q)
            resCells = Array(r.size) { r[it] }
            scroller.forceFinished(true)
            scrollY = 0f
        } else if (searchKind == 2) {
            l.onSearchQuery(q)
        }
        invalidate()
    }

    /** يفرّغ شريط الكتابة بعد نجاح الترجمة */
    fun clearQuery(sent: String) {
        if (searching && searchKind == 5 && query.toString() == sent) { query.setLength(0); invalidate() }
    }

    private fun searchSubmit() {
        if (searchKind >= 2) l.onSearchSubmit(searchKind, query.toString())
    }

    /** kind: 1 = بحث إيموجي، 2 = بحث GIF (النتائج تظهر بلوحة الـ GIF)، 3 = كتابة اسم قائمة، 4 = كتابة ملاحظة (بالحافظة) */
    fun beginSearch(kind: Int, initial: String = "") {
        if (!searching) { savedMode = mode; savedScroll = scrollY }
        searching = true; searchKind = kind; picking = false
        query.setLength(0); resCells = emptyArray(); scrollY = 0f
        if (initial.isNotEmpty()) query.append(initial)
        scroller.forceFinished(true)
        if (kind == 1) try { Emoji.load(context) } catch (e: Exception) { }
        mode = 0; shift = 0
        rebuild()
    }

    fun endSearch() {
        if (!searching) return
        searching = false; searchKind = 0
        query.setLength(0); resCells = emptyArray()
        mode = savedMode
        scrollY = savedScroll
        rebuild()
    }

    private fun closeSearch() {
        val k = searchKind
        endSearch()
        l.onSearchClosed(k)
    }

    /** تبديل المجموعة بالسحب الأفقي: يمين = التالية، يسار = السابقة (نفس ترتيب التبويبات) */
    private fun swipeCat(dir: Int) {
        val t = curCat() + dir
        if (t in 0 until Emoji.tabs.size) {
            Feedback.tap(this)
            jumpTo(t)
        }
    }

    private fun drawSearchBar(c: Canvas) {
        keyPaint.color = colors.key
        c.drawRoundRect(rect, radius * 1.6f, radius * 1.6f, keyPaint)
        val h = rect.height()
        drawMagnifier(c, rect.left + h * 0.6f, rect.centerY(), h * 0.5f, colors.text)
        val left = rect.left + h * 1.05f
        val avail = rect.right - h * 0.4f - left
        barPaint.textSize = h * 0.42f
        var s = query.toString()
        if (s.isEmpty()) {
            barPaint.color = (colors.text and 0x00FFFFFF) or (0x80 shl 24)
            s = when (searchKind) { 2 -> "ابحث عن GIF…"; 3 -> "اسم القائمة…"; 4 -> "اكتب الملاحظة…"; 5 -> "اكتب هنا واضغط ⏎ للترجمة"; else -> "ابحث عن إيموجي…" }
        } else {
            barPaint.color = colors.text
            while (s.length > 1 && barPaint.measureText(s) > avail) s = s.substring(1)
        }
        val fm = barPaint.fontMetrics
        c.drawText(s, left, rect.centerY() - (fm.ascent + fm.descent) / 2, barPaint)
    }

    /** لون الاقتراحات: الأساسي نفس لون أزرار الشريط العلوي، إلا إذا المستخدم اختار لون */
    private fun sugBg(): Int = if (sugCol == 0) colors.special else sugCol

    private fun sugText(): Int {
        val col = sugCol
        if (col == 0) return colors.text
        val light = ((col shr 16 and 0xFF) * 299 + (col shr 8 and 0xFF) * 587 + (col and 0xFF) * 114) / 1000
        return if (light > 140) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
    }

    private fun drawSuggestion(c: Canvas, down: Boolean) {
        val item = suggestion ?: return
        val h = rect.height()
        keyPaint.color = if (down) colors.pressed else sugBg()
        c.drawRoundRect(rect, h / 2, h / 2, keyPaint)

        sugPaint.color = sugText()
        sugPaint.typeface = textPaint.typeface
        sugPaint.textSize = h * 0.40f
        val img = thumb
        val icon = h * 0.42f
        val space = h * 0.25f
        val imgW = if (img != null) minOf(h * 0.75f * img.width / img.height, h * 1.8f) else 0f
        val imgSpace = if (img != null) imgW + space else 0f
        val raw = if (item.type == ClipStore.IMAGE) "صورة"
                  else item.data.take(200).replace('\n', ' ').trim()
        val avail = maxOf(0f, rect.width() - h - icon - space - imgSpace)
        val s = TextUtils.ellipsize(raw, sugPaint, avail, TextUtils.TruncateAt.END).toString()
        val tw = sugPaint.measureText(s)
        var x = rect.centerX() - (imgSpace + tw + space + icon) / 2

        if (img != null) {
            val dst = RectF(x, rect.centerY() - h * 0.375f, x + imgW, rect.centerY() + h * 0.375f)
            c.drawBitmap(img, null, dst, keyPaint.apply { alpha = 255 })
            x += imgSpace
        }
        val fm = sugPaint.fontMetrics
        c.drawText(s, x, rect.centerY() - (fm.ascent + fm.descent) / 2, sugPaint)
        x += tw + space

        // أيقونة الحافظة
        sugPaint.style = Paint.Style.STROKE
        sugPaint.strokeWidth = icon * 0.11f
        val top = rect.centerY() - icon / 2
        val r = icon * 0.14f
        c.drawRoundRect(RectF(x + icon * 0.12f, top + icon * 0.1f, x + icon * 0.88f, top + icon), r, r, sugPaint)
        c.drawRoundRect(RectF(x + icon * 0.32f, top, x + icon * 0.68f, top + icon * 0.22f), r / 2, r / 2, sugPaint)
        sugPaint.style = Paint.Style.FILL
    }

    private fun fire(k: Key) {
        when (k.code) {
            0 -> {
                val t = if (mode == 0 && lang.hasCase && shift > 0) k.label.uppercase() else k.label
                emit(t)
                if (shift == 1) { shift = 0; invalidate() }
            }
            SPACE -> emit(" ")
            ENTER -> if (searching) searchSubmit() else l.onEnter()
            SEARCH -> beginSearch(1)
            SCLOSE -> closeSearch()
            SBAR -> { }
            SUGGEST -> suggestion?.let { l.onPasteSuggestion(it) }
            SUGCLOSE -> dismissSuggestion()
            TRANSLATE -> beginSearch(5)
            WORD, WORD - 1, WORD - 2 -> words.getOrNull(WORD - k.code)?.let { l.onPickWord(it) }
            EMO, EMO - 1, EMO - 2 -> emojis.getOrNull(EMO - k.code)?.let { l.onPickEmoji(it) }
            MORE -> l.onToolbarEdit()
            TOGGLE -> { forceTools = true; build(); if (width > 0) layoutKeys(width.toFloat()); requestLayout(); invalidate() }
            TPICK -> { picking = !picking; rebuild() }
            SHIFT -> {
                val now = SystemClock.uptimeMillis()
                shift = when (shift) {
                    0 -> 1
                    1 -> if (now - lastShift < 400) 2 else 0
                    else -> 0
                }
                lastShift = now
                invalidate()
            }
            LANG -> switchLang(1)
            SYM -> { mode = 1; rebuild() }
            SYM2 -> { mode = 3; rebuild() }
            ABC -> { mode = 0; rebuild() }
            EMOJI -> { Emoji.refreshRecent(context); mode = 2; rebuild() }
            GIF -> l.onGif()
            VOICE -> l.onVoice()
            EDIT -> l.onEdit()
            STICKER -> l.onStickers()
            SETTINGS -> l.onSettings()
            CLIP -> l.onClipboard()
            REVIEW -> l.onReview()
            else -> if (k.code <= CAT) jumpTo(CAT - k.code)
                    else if (k.code <= TLANG && k.code > TLANG - TR_LANGS.size) {
                        Prefs.sp(context).edit().putString("tr_to", TR_LANGS[TLANG - k.code].first).apply()
                        picking = false
                        rebuild()
                    }
        }
    }

    override fun onDetachedFromWindow() {
        hd.removeCallbacks(repeat); hd.removeCallbacks(longPress); hd.removeCallbacks(settingsHold); hd.removeCallbacks(dragStart)
        pointers.clear(); committedIds.clear(); primaryId = -1; delId = -1; pressed = null
        super.onDetachedFromWindow()
    }
}
