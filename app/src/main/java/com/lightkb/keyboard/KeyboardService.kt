package com.lightkb.keyboard

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.content.ClipDescription
import android.content.ClipboardManager
import android.inputmethodservice.InputMethodService
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File
import java.net.URLEncoder
import org.json.JSONArray

class KeyboardService : InputMethodService(), KeyboardView.Listener {

    private lateinit var kv: KeyboardView
    private lateinit var gif: GifPanel
    private lateinit var settings: SettingsPanel
    private lateinit var clip: ClipPanel
    private lateinit var edit: EditPanel
    private lateinit var stickers: StickerPanel
    private lateinit var tbEdit: ToolbarEditPanel
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private var undoDeleteLen = 0      // للتراجع عن التصحيح التلقائي
    private var undoInsert = ""
    private var currentPanel: View? = null   // اللوحة المفتوحة حالياً (حافظة/GIF/…)
    private var panelBeforeHide: View? = null
    private var restorePending = false
    private var panelBeforeHideAt = 0L
    private var reopenedAt = 0L
    private var inputFinishedAt = 0L   // وقت انتهاء الإدخال فعلياً (خروج من التطبيق)
    private var editorPkgBeforeHide: String? = null
    private var userClosingAt = 0L   // ضغطت رجوع بنفسك حتى تسكّر الكيبورد
    private var glideWord = ""         // آخر كلمة انكتبت بالتمرير
    private var glideAlts: List<String> = emptyList()
    private val ui = Handler(Looper.getMainLooper())
    private var themeSig = ""
    private var suggestion: ClipItem? = null   // آخر منسوخ لشريط اللصق
    private var suggestionAt = 0L
    private val undoLabel = "↶ تراجع"
    private var delRun = ""          // آخر شي انمسح
    private var delAt = 0L
    private var canUndo = false      // يطلع زر التراجع بعد مسح كلمة
    private var reviewItems: List<Pair<String, String>> = emptyList()  // مراجعة: كلمة مشبوهة to تصحيحها
    private var calcLabel = ""       // نتيجة الحاسبة المعروضة بالاقتراحات
    private var calcValue = ""

    private val cm by lazy { getSystemService(CLIPBOARD_SERVICE) as ClipboardManager }
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { handleClip(force = true) }
    private val shots by lazy {
        ScreenshotWatcher(this) { item -> refreshClip(); suggest(item) }
    }

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        UpdateJob.schedule(this)
        cm.addPrimaryClipChangedListener(clipListener)
        shots.start()
    }

    override fun onDestroy() {
        cm.removePrimaryClipChangedListener(clipListener)
        shots.stop()
        stopVoice()
        recognizer?.destroy(); recognizer = null
        super.onDestroy()
    }

    override fun onCreateInputView(): View {
        themeSig = Prefs.themeSig(this)
        kv = KeyboardView(this, this)
        gif = GifPanel(this, onBack = { showPanel(null) }, onPick = { sendGif(it) }, onSearch = { startGifSearch() })
        settings = SettingsPanel(this, onBack = { closeSettings() }, onPreview = { emoji ->
            // الكيبورد الحقيقي هو المعاينة: حروف أو شبكة إيموجي حسب الشريط اللي تحركه
            kv.mode = if (emoji) 2 else 0
            kv.rebuild()
        })
        clip = ClipPanel(this, onBack = { showPanel(null) }, onPaste = { paste(it) }, onAskText = { k, init, cb -> askText(k, init, cb) })
        edit = EditPanel(this, onBack = { showPanel(null) }, onAction = { editAction(it) })
        stickers = StickerPanel(this, onBack = { showPanel(null) },
            onPickFile = { sendStickerFile(it) }, onPickText = { sendStickerText(it) },
            onAdd = {
                startActivity(Intent(this, SettingsActivity::class.java)
                    .putExtra("pick_sticker", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            })
        tbEdit = ToolbarEditPanel(this, onBack = { showPanel(null); kv.rebuild() })
        gif.visibility = View.GONE
        settings.visibility = View.GONE
        tbEdit.visibility = View.GONE
        clip.visibility = View.GONE
        edit.visibility = View.GONE
        stickers.visibility = View.GONE
        val stack = FrameLayout(this).apply {
            addView(kv, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        // الإعدادات فوق، والكيبورد تحتها يبقى ظاهر ويتغيّر مباشرة
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(settings, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(gif, LinearLayout.LayoutParams(MATCH, WRAP))   // فوق الكيبورد حتى يظهر مع البحث
            addView(clip, LinearLayout.LayoutParams(MATCH, WRAP))  // نفس الشي للحافظة (كتابة اسم قائمة)
            addView(edit, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(stickers, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(tbEdit, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(stack, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!::kv.isInitialized) return
        // تغيّر المظهر من الإعدادات: نعيد بناء كل اللوحات (حافظة، GIF…) بالألوان الجديدة
        if (themeSig != Prefs.themeSig(this)) setInputView(onCreateInputView())
        // فيسبوك يعيد تشغيل الإدخال بعد الإرسال أكثر من مرة، فما نستهلك
        // طلب الاسترجاع من أول مرة: يبقى صالحاً 4 ثوانٍ حتى تستقر اللوحة
        val nowMs = System.currentTimeMillis()
        val restore = Prefs.keepOpenAfterSend(this) && restorePending && nowMs - panelBeforeHideAt < 4000 &&
            (info?.inputType ?: 0) != 0 &&
            info?.packageName?.contains("launcher", ignoreCase = true) != true
        if (!restore) { restorePending = false; panelBeforeHide = null }
        val restorePanel = panelBeforeHide
        if (::clip.isInitialized && restorePanel !== clip) clip.reset()
        when {
            restore -> showPanel(restorePanel, internal = true)
            restarting && currentPanel != null -> showPanel(currentPanel, internal = true)
            else -> showPanel(null, internal = true)
        }
        val cls = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        val mode = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) 1 else 0
        val cap = Prefs.autoCap(this) && cls == InputType.TYPE_CLASS_TEXT &&
                currentInputConnection?.getTextBeforeCursor(1, 0).isNullOrEmpty()
        kv.startInput(mode, cap, mode == 1 || cls == InputType.TYPE_CLASS_DATETIME)
        forgetDeleted()
        handleClip()
        // المنسوخ يبقى معروض 3 دقايق
        if (System.currentTimeMillis() - suggestionAt > 180_000) suggestion = null
        kv.setSuggestion(suggestion)
    }

    override fun onText(s: String) {
        val ic = currentInputConnection ?: return
        forgetDeleted()
        reviewItems = emptyList()
        glideAlts = emptyList(); glideWord = ""
        if (s.length == 1 && !Words.isWordChar(s[0])) {
            // التصحيح الذكي (مثل سامسونغ) والتصحيح التلقائي: كلمة غير معروفة ومرشح واضح واحد
            val typedWord = currentWord()
            // التصحيح الذكي ما يبدّل وحده: يعرض تصحيحه بشريط الاقتراحات والمستخدم يضغطه إذا اقتنع.
            // التبديل التلقائي بس للتصحيح التلقائي القديم إذا المستخدم مشغّله بنفسه.
            if (Prefs.autocorrect(this) && !isPassword() &&
                Words.shortcut(this, typedWord) == null) {
                val typed = typedWord
                val fixed = if (typed.length >= 3 && (typed.first().isLowerCase() ||
                        typed.any { it.code in 0x0600..0x06FF })) Words.correction(this, typed) else null
                if (fixed != null && fixed != typed) {
                    ic.beginBatchEdit()
                    ic.deleteSurroundingText(typed.length, 0)
                    ic.commitText(fixed + s, 1)
                    ic.endBatchEdit()
                    undoDeleteLen = fixed.length + s.length
                    undoInsert = typed + s
                    canUndo = true
                    Words.learn(this, fixed)
                    recordCalShift(typed, fixed)
                    return
                }
            }
            learnCurrent(typedWord)
        }
        // منع المسافة المزدوجة بعد حرف (ضغطة مسافة زايدة بالغلط) — بزر مستقل
        if (s == " " && Prefs.preventDoubleSpace(this) && !Prefs.doubleSpace(this) && !isPassword()) {
            val b = ic.getTextBeforeCursor(2, 0)
            if (b != null && b.length == 2 && b[1] == ' ' && b[0].isLetterOrDigit()) return
        }
        // مسافتين = نقطة + مسافة (إذا مفعّلة بالإعدادات)
        if (s == " " && Prefs.doubleSpace(this)) {
            val b = ic.getTextBeforeCursor(2, 0)
            if (b != null && b.length == 2 && b[1] == ' ' && b[0].isLetterOrDigit()) {
                ic.deleteSurroundingText(1, 0)
                ic.commitText(". ", 1)
                return
            }
        }
        ic.commitText(s, 1)
    }

    private fun isPassword(): Boolean {
        val t = currentInputEditorInfo?.inputType ?: return false
        val v = t and InputType.TYPE_MASK_VARIATION
        return when (t and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD || v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> v == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    private fun currentWord(): String =
        currentInputConnection?.getTextBeforeCursor(30, 0)?.toString()?.takeLastWhile { Words.isWordChar(it) } ?: ""

    private fun learnCurrent(w: String = currentWord()) {
        val private = (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        if (!isPassword() && !private) {
            Words.learn(this, w)
            val prev = previousWord()
            if (prev.isNotEmpty()) Words.learnPair(this, prev, w)
            Words.learnPhrase(this, previousWords(3, w), w)
        }
    }

    /** يسجّل اتجاه انحراف الإصبع من كل تصحيح، حتى نقترح معايرة جاهزة بالإعدادات */
    private fun recordCalShift(typed: String, fixed: String) {
        if (!Prefs.calLearn(this)) return
        val (dx, dy) = Words.correctionShift(typed, fixed) ?: return
        val sp = Prefs.sp(this)
        val e = sp.edit()
        if (dx > 0) e.putInt("cal_need_right", sp.getInt("cal_need_right", 0) + 1)
        if (dx < 0) e.putInt("cal_need_left", sp.getInt("cal_need_left", 0) + 1)
        if (dy > 0) e.putInt("cal_need_down", sp.getInt("cal_need_down", 0) + 1)
        if (dy < 0) e.putInt("cal_need_up", sp.getInt("cal_need_up", 0) + 1)
        e.apply()
    }

    /** آخر كلمات قبل المؤشر (بدون الكلمة الحالية إذا بعدك تكتبها) */
    private fun previousWords(limit: Int, current: String = ""): List<String> {
        var before = currentInputConnection?.getTextBeforeCursor(160, 0)?.toString() ?: return emptyList()
        if (current.isNotEmpty() && before.endsWith(current)) before = before.dropLast(current.length)
        val words = ArrayList<String>()
        var i = before.length
        while (i > 0 && words.size < limit) {
            while (i > 0 && !Words.isWordChar(before[i - 1])) i--
            var j = i
            while (j > 0 && Words.isWordChar(before[j - 1])) j--
            if (j < i) words.add(0, before.substring(j, i))
            i = j
        }
        return words
    }

    /** الكلمة اللي قبل الكلمة الحالية (أو قبل المؤشر إذا واقف بعد مسافة) */
    private fun previousWord(): String {
        val before = currentInputConnection?.getTextBeforeCursor(80, 0)?.toString() ?: return ""
        // مسح يدوي من النهاية بدون Regex ولا قراءة ثانية للنص
        var i = before.length
        while (i > 0 && Words.isWordChar(before[i - 1])) i--          // الكلمة الحالية
        while (i > 0 && !Words.isWordChar(before[i - 1])) i--         // الفراغ قبلها
        var j = i
        while (j > 0 && Words.isWordChar(before[j - 1])) j--
        return if (j < i) before.substring(j, i) else ""
    }

    private var lastSelSig = ""

    override fun onUpdateSelection(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int) {
        super.onUpdateSelection(a, b, c, d, e, f)
        if (::kv.isInitialized) {
            val cur = if (c == d) currentWord() else ""
            // بعض التطبيقات (وهونر خصوصاً) تكرر نفس التحديث: ما نعيد حساب الشريط إذا ما تغير شي
            val sig = "$c|$d|$cur|${reviewItems.size}|${glideAlts.size}|$canUndo"
            if (sig == lastSelSig) return
            lastSelSig = sig
            kv.setBar(wordBar(c != d, cur), emojiBar(c != d, cur))
        }
    }

    private fun wordBar(selecting: Boolean, cur: String = currentWord()): List<String> {
        if (canUndo) return listOf(undoLabel)
        if (selecting || isPassword()) return emptyList()
        if (reviewItems.isNotEmpty()) return reviewItems.take(3).map { "${it.first}: ${it.second}" }
        if (glideAlts.isNotEmpty()) return glideAlts
        emailSuggestions()?.let { return it }
        varSuggestions()?.let { return it }
        val w = cur
        if (w.isEmpty()) {
            // الحاسبة مستقلة: نتيجتها تطلع حتى لو اقتراح الكلمات مطفي
            calcSuggestion()?.let { return listOf(it) }
            if (!Prefs.suggest(this)) return emptyList()
            // اقتراح الكلمة التالية، وقبلها تكملة عبارة متكررة إذا موجودة
            val prevWords = previousWords(3)
            val prev = prevWords.lastOrNull() ?: return emptyList()
            val next = Words.suggestNext(this, prev)
            if (!Prefs.phraseSuggest(this)) return next
            val phrase = Words.phraseContinuation(this, prevWords) ?: return next
            return (listOf(phrase) + next.filter { it != phrase.substringBefore(' ') }).take(3)
        }
        // ثلاث شغلات مستقلة، كل وحدة بزرها:
        // التصحيح الذكي يعرض تصحيحه دائماً إذا مشغّل، حتى لو اقتراح الكلمات
        // والتصحيح التلقائي مطفيين. واقتراح الكلمات بس للإكمال.
        val fix = if (Prefs.smartFix(this)) Words.smartFix(this, w)?.takeIf { it != w } else null
        val short = Words.shortcut(this, w)
        val list = if (Prefs.suggest(this)) Words.suggest(this, w) else emptyList()
        val out = ArrayList<String>()
        if (fix != null) out += fix
        if (short != null && short !in out) out += short
        for (x in list) if (x !in out) out += x
        return out.take(3)
    }

    // ---------- اقتراح الإيميل: نطاقات جاهزة + إيميلات جهات الاتصال ----------
    private var emailTyped = ""
    private var contactEmails: List<String>? = null

    private fun emailSuggestions(): List<String>? {
        if (!Prefs.emailSuggest(this)) { emailTyped = ""; return null }
        val before = currentInputConnection?.getTextBeforeCursor(60, 0)?.toString() ?: return null
        val token = before.takeLastWhile { it.isLetterOrDigit() || it in "._%+-@" }
        if ('@' !in token) { emailTyped = ""; return null }
        val user = token.substringBefore('@')
        val after = token.substringAfter('@')
        if (user.isEmpty()) { emailTyped = ""; return null }
        if (after.contains('.') && after.substringAfter('.').length >= 2) {
            // إيميل مكتوب كامل: نتعلمه حتى نقترحه مرة الجاية
            learnEmail(token.lowercase())
            emailTyped = ""; return null
        }
        emailTyped = token
        val out = ArrayList<String>()
        // الإيميلات المتعلمة أولاً، بعدها جهات الاتصال، بعدها النطاقات الجاهزة
        for (e in learnedEmails()) {
            if (e.startsWith(token, ignoreCase = true) && e.length > token.length) out += e
            if (out.size >= 3) break
        }
        for (e in loadContactEmails()) {
            if (e.startsWith(token, ignoreCase = true) && e.length > token.length) out += e
            if (out.size >= 3) break
        }
        if (out.size < 3) {
            val domains = listOf("gmail.com", "hotmail.com", "yahoo.com", "outlook.com",
                "icloud.com", "live.com", "msn.com", "proton.me", "aol.com", "mail.com")
            for (d in domains) {
                if (d.startsWith(after, ignoreCase = true)) {
                    val full = "$user@$d"
                    if (full !in out) out += full
                }
                if (out.size >= 3) break
            }
        }
        return out.take(3).ifEmpty { null }
    }

    // كتابة {اليوم} أو {التاريخ} أو {الوقت} مباشرة: نقترح قيمتها الحالية
    private var varTyped = ""

    private fun varSuggestions(): List<String>? {
        val before = currentInputConnection?.getTextBeforeCursor(30, 0)?.toString() ?: return null
        val vars = listOf("{اليوم}", "{التاريخ}", "{الوقت}", "{التاريخ والوقت}", "{day}", "{date}", "{time}")
        val v = vars.firstOrNull { before.endsWith(it) } ?: run { varTyped = ""; return null }
        varTyped = v
        return listOf(Words.expandVars(v))
    }

    private var learnedEmailCache: MutableList<String>? = null

    /** الإيميلات المتعلمة محفوظة بملف على الجهاز فقط، الأحدث أولاً */
    private var learnedEmailsAt = 0L

    private fun learnedEmails(): MutableList<String> {
        // إذا انمسحت من الإعدادات نعيد القراءة حتى ما ترجع من الذاكرة
        val f0 = java.io.File(filesDir, "emails.txt")
        val stamp = if (f0.exists()) f0.lastModified() else 0L
        if (learnedEmailCache != null && stamp == learnedEmailsAt) return learnedEmailCache!!
        learnedEmailsAt = stamp
        val list = ArrayList<String>()
        try {
            val f = java.io.File(filesDir, "emails.txt")
            if (f.exists()) f.forEachLine { val e = it.trim(); if (e.isNotEmpty() && e !in list) list += e }
        } catch (e: Exception) { }
        learnedEmailCache = list
        return list
    }

    private fun learnEmail(email: String) {
        val e = email.trim().lowercase()
        if ('@' !in e || '.' !in e.substringAfter('@')) return
        val list = learnedEmails()
        if (list.firstOrNull() == e) return
        list.remove(e); list.add(0, e)
        while (list.size > 50) list.removeAt(list.lastIndex)
        val txt = list.joinToString("\n")
        Thread { try { java.io.File(filesDir, "emails.txt").writeText(txt) } catch (_: Exception) { } }.start()
    }

    private fun loadContactEmails(): List<String> {
        contactEmails?.let { return it }
        if (checkSelfPermission("android.permission.READ_CONTACTS") != PackageManager.PERMISSION_GRANTED)
            return emptyList()
        val list = ArrayList<String>()
        try {
            val uri = android.provider.ContactsContract.CommonDataKinds.Email.CONTENT_URI
            contentResolver.query(uri, arrayOf(
                android.provider.ContactsContract.CommonDataKinds.Email.ADDRESS), null, null, null)?.use { cur ->
                val idx = cur.getColumnIndex(
                    android.provider.ContactsContract.CommonDataKinds.Email.ADDRESS)
                while (cur.moveToNext() && list.size < 500) {
                    val e = cur.getString(idx)?.trim()?.lowercase()
                    if (!e.isNullOrEmpty() && '@' in e && e !in list) list += e
                }
            }
        } catch (e: Exception) { }
        contactEmails = list
        return list
    }

    // ---------- الحاسبة: اكتب 5+3= والنتيجة تطلع بالاقتراحات، اضغطها تنضاف ----------

    private fun calcSuggestion(): String? {
        val before = currentInputConnection?.getTextBeforeCursor(60, 0)?.toString() ?: return null
        if (!before.endsWith("=")) { calcLabel = ""; return null }
        val expr = before.dropLast(1).takeLastWhile { it.isDigit() || it in "+-×÷*/.() " || it in '٠'..'٩' }.trim()
        if (expr.length < 3 || expr.none { it in "+-×÷*/" }) { calcLabel = ""; return null }
        val v = evalExpr(expr) ?: run { calcLabel = ""; return null }
        calcValue = if (v == v.toLong().toDouble() && kotlin.math.abs(v) < 1e15) v.toLong().toString()
            else String.format(java.util.Locale.US, "%.6f", v).trimEnd('0').trimEnd('.')
        calcLabel = "=$calcValue"
        return calcLabel
    }

    private fun evalExpr(src: String): Double? {
        val t = src.map { ch ->
            when (ch) {
                in '٠'..'٩' -> ('0' + (ch - '٠'))
                '×' -> '*'; '÷' -> '/'; else -> ch
            }
        }.joinToString("").replace(" ", "")
        // تحويل لصيغة لاحقة (shunting-yard) ثم حسابها
        val out = ArrayList<Any>(); val ops = ArrayList<Char>()
        fun prec(c: Char) = if (c == '+' || c == '-') 1 else 2
        var i = 0; var expectNum = true
        while (i < t.length) {
            val ch = t[i]
            when {
                ch.isDigit() || ch == '.' -> {
                    if (!expectNum) return null
                    var j = i
                    while (j < t.length && (t[j].isDigit() || t[j] == '.')) j++
                    out += t.substring(i, j).toDoubleOrNull() ?: return null
                    i = j; expectNum = false
                }
                ch == '(' -> { if (!expectNum) return null; ops += ch; i++ }
                ch == ')' -> {
                    if (expectNum) return null
                    while (ops.isNotEmpty() && ops.last() != '(') out += ops.removeAt(ops.lastIndex)
                    if (ops.isEmpty()) return null
                    ops.removeAt(ops.lastIndex); i++; expectNum = false
                }
                ch in "+-*/" -> {
                    if (expectNum) {   // إشارة سالبة/موجبة بأول العدد
                        if (ch == '-') out += 0.0 else if (ch != '+') return null
                        if (ch == '-') { ops += '-'; }
                        i++; continue
                    }
                    while (ops.isNotEmpty() && ops.last() != '(' && prec(ops.last()) >= prec(ch))
                        out += ops.removeAt(ops.lastIndex)
                    ops += ch; i++; expectNum = true
                }
                else -> return null
            }
        }
        if (expectNum) return null
        while (ops.isNotEmpty()) {
            val op = ops.removeAt(ops.lastIndex)
            if (op == '(') return null
            out += op
        }
        val stack = ArrayList<Double>()
        for (tok in out) {
            if (tok is Double) stack += tok
            else {
                if (stack.size < 2) return null
                val b = stack.removeAt(stack.lastIndex); val a = stack.removeAt(stack.lastIndex)
                stack += when (tok) {
                    '+' -> a + b; '-' -> a - b; '*' -> a * b
                    else -> { if (b == 0.0) return null; a / b }
                }
            }
        }
        val v = stack.singleOrNull() ?: return null
        return if (v.isFinite()) v else null
    }

    // ---------- مراجعة قبل الإرسال: تفحص آخر جملة وتعرض المشبوه وتصحيحه بالشريط ----------

    override fun onReview() {
        reviewItems = scanReview()
        if (reviewItems.isEmpty()) toast("راجعت آخر جملة: ما لقيت أخطاء واضحة ✓")
        else toast("لقيت ${reviewItems.size} كلمة مشبوهة — اضغط التصحيح بالشريط إذا اقتنعت")
        kv.setBar(wordBar(false), emojiBar(false))
    }

    private fun scanReview(): List<Pair<String, String>> {
        if (isPassword()) return emptyList()
        val before = currentInputConnection?.getTextBeforeCursor(300, 0)?.toString() ?: return emptyList()
        val sentence = before.takeLastWhile { it !in ".؟!\n" }
        val out = ArrayList<Pair<String, String>>()
        var i = 0
        while (i < sentence.length) {
            if (!Words.isWordChar(sentence[i])) { i++; continue }
            var j = i
            while (j < sentence.length && Words.isWordChar(sentence[j])) j++
            val word = sentence.substring(i, j)
            if (word.length >= 3 && Words.shortcut(this, word) == null) {
                val fix = Words.smartFix(this, word)
                if (fix != null && fix != word && out.none { it.first == word }) out += word to fix
            }
            i = j
        }
        return out
    }

    private fun applyReview(label: String): Boolean {
        val item = reviewItems.firstOrNull { "${it.first}: ${it.second}" == label } ?: return false
        val ic = currentInputConnection ?: return true
        val before = ic.getTextBeforeCursor(300, 0)?.toString() ?: return true
        // آخر ظهور للكلمة المشبوهة ككلمة كاملة قبل المؤشر
        var idx = before.lastIndexOf(item.first)
        while (idx >= 0) {
            val leftOk = idx == 0 || !Words.isWordChar(before[idx - 1])
            val right = idx + item.first.length
            val rightOk = right >= before.length || !Words.isWordChar(before[right])
            if (leftOk && rightOk) break
            idx = if (idx == 0) -1 else before.lastIndexOf(item.first, idx - 1)
        }
        if (idx >= 0) {
            val segment = before.substring(idx)
            val suffix = segment.substring(item.first.length)
            ic.beginBatchEdit()
            ic.deleteSurroundingText(segment.length, 0)
            ic.commitText(item.second + suffix, 1)
            ic.endBatchEdit()
            Words.learn(this, item.second.substringBefore(' '))
            recordCalShift(item.first, item.second)
        }
        reviewItems = scanReview()
        kv.setBar(wordBar(false), emojiBar(false))
        return true
    }

    /** اقتراح إيموجي للكلمة اللي تكتبها (أو اللي كتبتها توّ وبعدها مسافة) */
    private fun emojiBar(selecting: Boolean, cur: String = currentWord()): List<String> {
        if (canUndo || selecting || isPassword() || glideAlts.isNotEmpty()) return emptyList()
        if (!Prefs.emojiSuggest(this)) return emptyList()
        val w = if (cur.isNotEmpty()) cur else {
            val b = currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: ""
            if (b.length >= 2 && b.last() == ' ' && Words.isWordChar(b[b.length - 2]))
                b.trimEnd().takeLastWhile { Words.isWordChar(it) } else ""
        }
        return if (w.length < 2) emptyList() else EmojiSearch.suggestFor(w, 3)
    }

    override fun onPickEmoji(e: String) {
        val ic = currentInputConnection ?: return
        forgetDeleted()
        // الكلمة تبقى، والإيموجي ينكتب بعدها
        ic.commitText((if (currentWord().isNotEmpty()) " " else "") + e + " ", 1)
        Prefs.pushRecentEmoji(this, e)
    }

    override fun onPickWord(w: String) {
        val ic = currentInputConnection ?: return
        if (w == undoLabel) {
            val back = delRun
            val delLen = undoDeleteLen
            val insert = undoInsert
            forgetDeleted()
            ic.beginBatchEdit()
            if (delLen > 0) ic.deleteSurroundingText(delLen, 0)
            ic.commitText(if (delLen > 0) insert else back, 1)
            ic.endBatchEdit()
            // تراجع عن تصحيح = الكلمة الأصلية مقصودة: نتعلّمها حتى ما تنصحّح مرة ثانية
            if (delLen > 0) {
                val original = insert.trim()
                if (original.length >= 2 && original.all { Words.isWordChar(it) } && !isPassword())
                    Words.learn(this, original, force = true)
            }
            return
        }
        forgetDeleted()
        if (w == calcLabel && calcValue.isNotEmpty()) {
            ic.commitText(calcValue, 1)
            calcLabel = ""; calcValue = ""
            return
        }
        if (reviewItems.isNotEmpty() && applyReview(w)) return
        // بديل من بدائل التمرير: نستبدل الكلمة اللي انكتبت بالتمرير
        if (glideWord.isNotEmpty() && w in glideAlts) {
            ic.beginBatchEdit()
            ic.deleteSurroundingText(glideWord.length + 1, 0)
            ic.commitText("$w ", 1)
            ic.endBatchEdit()
            glideWord = w
            Words.learn(this, w)
            kv.setBar(wordBar(false), emojiBar(false))
            return
        }
        if (varTyped.isNotEmpty()) {
            val typed = varTyped; varTyped = ""
            ic.beginBatchEdit()
            ic.deleteSurroundingText(typed.length, 0)
            ic.commitText(w, 1)
            ic.endBatchEdit()
            return
        }
        if (emailTyped.isNotEmpty() && '@' in w) {
            val typed = emailTyped; emailTyped = ""
            learnEmail(w)
            ic.beginBatchEdit()
            ic.deleteSurroundingText(typed.length, 0)
            ic.commitText(w, 1)
            ic.endBatchEdit()
            return
        }
        glideAlts = emptyList(); glideWord = ""
        val prev = previousWord()
        val typedNow = currentWord()
        // ضغط اقتراح التصحيح = اقتنع بيه: نسجّل اتجاه انحرافه لمعايرة مقترحة أدق
        if (typedNow.isNotEmpty() && w == Words.smartFix(this, typedNow)) recordCalShift(typedNow, w)
        val prevWords = previousWords(3, typedNow)
        ic.beginBatchEdit()
        ic.deleteSurroundingText(typedNow.length, 0)
        ic.commitText("$w ", 1)
        ic.endBatchEdit()
        if (' ' in w) {
            // تكملة عبارة: نتعلّم تسلسلها حتى تنقترح مرة ثانية
            var ctx = prevWords
            for (word in w.split(' ')) {
                Words.learnPhrase(this, ctx, word)
                ctx = (ctx + word).takeLast(3)
            }
        } else {
            Words.learn(this, w)
            if (prev.isNotEmpty()) Words.learnPair(this, prev, w)
            Words.learnPhrase(this, prevWords, w)
        }
    }

    /** الكتابة بالتمرير: نفك المسار لأفضل كلمة ونعرض بدائلها بالشريط */
    override fun onGlide(path: List<String>) {
        val ic = currentInputConnection ?: return
        forgetDeleted()
        val candidates = Words.glide(this, path)
        val word = candidates.firstOrNull() ?: path.joinToString("")
        val prev = previousWord()
        ic.commitText("$word ", 1)
        glideWord = word
        glideAlts = candidates.ifEmpty { listOf(word) }
        Words.learn(this, word)
        if (prev.isNotEmpty()) Words.learnPair(this, prev, word)
        kv.setBar(wordBar(false), emojiBar(false))
    }

    override fun onCursor(dir: Int) =
        sendDownUpKeyEvents(if (dir < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)

    /**
     * بعض التطبيقات (فيسبوك مثلاً) تسكّر الكيبورد بعد ضغط إرسال.
     * إذا الخيار مفعّل والحافظة كانت مفتوحة، نطلب إعادة فتح الكيبورد
     * ويرجع على الحافظة نفسها. إذا سكّرته أنت مرة ثانية بسرعة ما نعيد فتحه.
     */
    /** زر الرجوع: أنت تسكّر الكيبورد بنفسك، فما نعيد فتحه */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && (event?.repeatCount ?: 0) == 0) {
            userClosingAt = System.currentTimeMillis()
            restorePending = false; panelBeforeHide = null
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        if (!Prefs.keepOpenAfterSend(this)) return
        if (!::kv.isInitialized) return
        val now = System.currentTimeMillis()
        if (now - userClosingAt < 1500) { restorePending = false; panelBeforeHide = null; return }   // ضغطت رجوع
        if (now - reopenedAt < 2500) { restorePending = false; panelBeforeHide = null; return }   // سكّرته بعد إعادة الفتح
        if (now - lastEnterAt > 2000) { restorePending = false; panelBeforeHide = null; return }   // إخفاء مو بسبب إرسال (تمرير مثلاً): ما نعيد الفتح
        restorePending = true
        editorPkgBeforeHide = currentInputEditorInfo?.packageName
        panelBeforeHide = currentPanel
        panelBeforeHideAt = now
        ui.postDelayed({
            // إذا الإدخال انتهى فعلياً (طلعت من التطبيق للرئيسية مثلاً) ما نعيد الفتح
            val ei = currentInputEditorInfo
            val leftApp = ei == null || ei.inputType == 0 ||
                ei.packageName?.contains("launcher", ignoreCase = true) == true ||
                (inputFinishedAt >= panelBeforeHideAt - 500 && ei.packageName != editorPkgBeforeHide)
            if (leftApp || System.currentTimeMillis() - userClosingAt < 1500) {
                restorePending = false; panelBeforeHide = null
            }
            if (Prefs.keepOpenAfterSend(this) && restorePending) {
                reopenedAt = System.currentTimeMillis()
                if (Build.VERSION.SDK_INT >= 28) {
                    requestShowSelf(0)
                } else if (::kv.isInitialized) {
                    try {
                        val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                        imm.showSoftInput(kv, 0)
                    } catch (e: Exception) { }
                }
            }
        }, 350)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (finishingInput) inputFinishedAt = System.currentTimeMillis()
        stopVoice()
        Words.save(this)
        super.onFinishInputView(finishingInput)
    }

    private fun forgetDeleted() { delRun = ""; canUndo = false; undoDeleteLen = 0; undoInsert = "" }

    private fun remember(removed: String) {
        val now = System.currentTimeMillis()
        if (now - delAt > 1500) forgetDeleted()   // مسحة جديدة
        delAt = now
        if (!isPassword()) delRun = removed + delRun
    }

    override fun onDelete() {
        val ic = currentInputConnection
        if (ic != null && ic.getSelectedText(0).isNullOrEmpty()) {
            val b = ic.getTextBeforeCursor(2, 0)?.toString() ?: ""
            if (b.isNotEmpty()) remember(b.substring(b.offsetByCodePoints(b.length, -1)))
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
    }

    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(60, 0) ?: return
        if (before.isEmpty() || !ic.getSelectedText(0).isNullOrEmpty()) { onDelete(); return }
        val t = before.toString().trimEnd()
        var keep = t.dropLastWhile { Words.isWordChar(it) }.length
        if (keep == t.length && keep > 0) keep--   // رمز أو رقم: نمسحه وحده
        remember(before.substring(keep).toString())
        canUndo = delRun.isNotEmpty()
        ic.deleteSurroundingText(before.length - keep, 0)
    }

    private var lastEnterAt = 0L

    override fun onEnter() {
        lastEnterAt = System.currentTimeMillis()
        learnCurrent()
        val ei = currentInputEditorInfo
        val ic = currentInputConnection ?: return
        val action = ei.imeOptions and EditorInfo.IME_MASK_ACTION
        if (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 &&
            action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED
        ) ic.performEditorAction(action)
        else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }

    override fun onGif() = showPanel(gif)
    override fun onSettings() = openSettings()
    override fun onSettingsLong() {
        startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    override fun onClipboard() = showPanel(clip)
    override fun onEdit() = showPanel(edit)
    override fun onStickers() = showPanel(stickers)
    override fun onToolbarEdit() = showPanel(tbEdit)
    override fun onVoice() = toggleVoice()

    override fun onVoiceHold(start: Boolean) {
        if (start) { if (!listening) toggleVoice() }
        else if (listening) stopVoice()
    }
    override fun onPasteSuggestion(item: ClipItem) = paste(item)
    override fun onSuggestionClosed() { suggestion = null }

    private fun suggest(item: ClipItem?) {
        suggestion = item
        suggestionAt = System.currentTimeMillis()
        if (::kv.isInitialized) kv.setSuggestion(item)
    }

    // ---------- بحث GIF: لوحة الـ GIF فوق + الكيبورد بوضع البحث تحتها ----------
    private fun startGifSearch() {
        gif.layoutParams = LinearLayout.LayoutParams(MATCH, dp(150))
        gif.visibility = View.VISIBLE
        kv.visibility = View.VISIBLE
        kv.beginSearch(2)
    }

    override fun onSearchQuery(q: String) { gif.search(q) }
    override fun onSearchSubmit(kind: Int, q: String) {
        if (kind == 2) { gif.search(q, now = true); return }
        if (kind == 5) { translate(q); return }
        if (kind == 3 || kind == 4) {
            val name = q.trim()
            if (name.isEmpty()) return
            val cb = nameCb; nameCb = null
            clip.banner(null)
            cb?.invoke(name)
            showPanel(clip)
        }
    }

    // ---------- الترجمة: النص يروح لخدمة ترجمة Google والنتيجة تنكتب بالتطبيق ----------
    private var translating = false

    private fun translate(q: String) {
        val text = q.trim()
        if (text.isEmpty() || translating) return
        val to = kv.targetLang
        val target = currentInputConnection ?: return
        translating = true
        toast("جاري الترجمة…")
        Thread {
            val result = try {
                val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&dt=t" +
                        "&tl=" + to + "&q=" + URLEncoder.encode(text, "UTF-8")
                val parts = JSONArray(openUrl(url).bufferedReader().use { it.readText() }).getJSONArray(0)
                (0 until parts.length()).joinToString("") { parts.getJSONArray(it).getString(0) }
            } catch (e: Exception) { null }
            ui.post {
                translating = false
                if (result.isNullOrEmpty()) toast("تعذرت الترجمة، تأكد من الإنترنت")
                else if (currentInputConnection === target && kv.searching) {   // إذا ما طلع من الترجمة أو الحقل
                    target.commitText(result, 1)
                    kv.clearQuery(q)
                }
            }
        }.start()
    }

    override fun onSearchClosed(kind: Int) {
        if (kind == 2) showPanel(gif)
        else if (kind == 3 || kind == 4) { nameCb = null; clip.banner(null); showPanel(clip) }
    }

    // ---------- كتابة اسم قائمة أو ملاحظة بالحافظة: لوحة الحافظة فوق + الكيبورد بوضع كتابة تحتها ----------
    private var nameCb: ((String) -> Unit)? = null

    private fun askText(kind: Int, initial: String, cb: (String) -> Unit) {
        nameCb = cb
        // لوحة الحافظة فوق الكيبورد تنضغط ويصغر الكيبورد، فتختفي أثناء كتابة الاسم وترجع بعدها
        clip.visibility = View.GONE
        kv.visibility = View.VISIBLE
        kv.beginSearch(kind, initial)
    }

    private var modeBeforeSettings = 0

    private fun openSettings() {
        modeBeforeSettings = kv.mode
        showPanel(null)
        settings.visibility = View.VISIBLE
    }

    /** رجوع للكتابة: يخفي الإعدادات ويرجّع الكيبورد لوضعه السابق بالأحجام الجديدة */
    private fun closeSettings() {
        kv.mode = modeBeforeSettings
        kv.rebuild()
        showPanel(null)
    }

    /** يعرض لوحة (GIF / حافظة / تحرير / ملصقات) مكان الكيبورد، أو يرجّع الكيبورد إذا p == null */
    private fun showPanel(p: View?, minH: Int = dp(260), internal: Boolean = false) {
        if (!::gif.isInitialized) return
        if (!internal) { restorePending = false; panelBeforeHide = null }   // تبديل يدوي يلغي الاسترجاع
        currentPanel = p
        if (kv.searching) kv.endSearch()   // أي تبديل لوحة ينهي البحث
        if (p != null && kv.visibility == View.VISIBLE) {
            val h = if (kv.normalHeight > 0) kv.normalHeight else minH  // نفس ارتفاع الكيبورد بالضبط بكل الأوضاع
            p.layoutParams = LinearLayout.LayoutParams(MATCH, h)
        }
        gif.visibility = if (p === gif) View.VISIBLE else View.GONE
        settings.visibility = View.GONE
        clip.visibility = if (p === clip) View.VISIBLE else View.GONE
        edit.visibility = if (p === edit) View.VISIBLE else View.GONE
        stickers.visibility = if (p === stickers) View.VISIBLE else View.GONE
        tbEdit.visibility = if (p === tbEdit) View.VISIBLE else View.GONE
        kv.visibility = if (p == null) View.VISIBLE else View.GONE
        if (p === gif) gif.ensureLoaded()
        if (p === clip) { handleClip(); clip.refresh() }
        if (p === stickers) stickers.refresh()
        if (p === tbEdit) tbEdit.refresh()
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    // ---------- الحافظة ----------
    private var lastSeenClip = ""

    private fun handleClip(force: Boolean = false) {
        try {
            val c = cm.primaryClip ?: return
            if (c.itemCount == 0) return
            val desc = c.description
            // نتجاهل اللي مصنّف حساس (مثل كلمات السر من مدراء كلمات المرور)
            if (Build.VERSION.SDK_INT >= 26 &&
                desc.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true) { suggest(null); return }
            // النص أولاً حتى لو النسخ بيه رابط هم (فيسبوك ينسخ التعليق ويا بيانات إضافية)
            var text: String? = null
            for (i in 0 until c.itemCount) {
                val it = c.getItemAt(i)
                val t = it.text?.toString()
                if (!t.isNullOrBlank()) { text = t; break }
            }
            if (text == null && (desc.hasMimeType("text/plain") || desc.hasMimeType("text/html"))) {
                text = c.getItemAt(0).coerceToText(this)?.toString()
            }
            if (!text.isNullOrBlank()) {
                if (!force && text == lastSeenClip) return
                lastSeenClip = text
                ClipStore.addText(this, text); refreshClip()
                suggest(ClipItem(0, ClipStore.TEXT, text, "text/plain", false))
                return
            }
            val item = c.getItemAt(0)
            val uri = item.uri ?: return
            if (!desc.hasMimeType("image/*")) return
            if (!force && uri.toString() == lastSeenClip) return
            lastSeenClip = uri.toString()
            val mime = contentResolver.getType(uri) ?: "image/png"
            Thread {
                val added = ClipStore.addImage(this, uri, mime)
                if (added != null) ui.post { refreshClip(); suggest(added) }
            }.start()
        } catch (e: Exception) { }
    }

    private fun refreshClip() {
        if (::clip.isInitialized && clip.visibility == View.VISIBLE) clip.refresh()
    }

    private fun paste(item: ClipItem) {
        // إذا الخيار مفعّل، تبقى الحافظة مفتوحة بعد اللصق حتى تلصق أكثر من شي
        val stay = Prefs.clipStayOpen(this) && ::clip.isInitialized && clip.visibility == View.VISIBLE
        if (item.type == ClipStore.TEXT) {
            val ic = currentInputConnection
            if (ic != null) ic.commitText(item.data, 1) else onText(item.data)
            suggest(null)
            if (stay) { clip.banner("انلصق ✓ — الحافظة باقية مفتوحة", true); clip.refresh() }
            else showPanel(null)
        } else {
            try {
                val f = ClipStore.imageFile(this, item.data)
                val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
                if (commitImage(uri, item.mime)) {
                    suggest(null)
                    if (stay) { clip.banner("انلصقت الصورة ✓ — الحافظة باقية مفتوحة", true); clip.refresh() }
                    else showPanel(null)
                } else toast("هذا التطبيق ما يدعم لصق الصور")
            } catch (e: Exception) { toast("تعذر لصق الصورة") }
        }
    }

    // ---------- إرسال صور/GIF ----------
    private fun commitImage(uri: Uri, mime: String): Boolean {
        val ic = currentInputConnection ?: return false
        val info = InputContentInfoCompat(uri, ClipDescription("image", arrayOf(mime)), null)
        return InputConnectionCompat.commitContent(
            ic, currentInputEditorInfo, info,
            InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null
        )
    }

    private fun sendGif(url: String) {
        Thread {
            try {
                val dir = File(cacheDir, "gifs").apply { mkdirs() }
                val now = System.currentTimeMillis()
                dir.listFiles()?.forEach { if (now - it.lastModified() > 600_000) it.delete() }
                val f = File(dir, "g_$now.gif")
                openUrl(url).use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
                ui.post {
                    if (commitImage(uri, "image/gif")) showPanel(null) else toast("هذا التطبيق ما يدعم GIF")
                }
            } catch (e: Exception) {
                ui.post { toast("تعذر إرسال الـ GIF") }
            }
        }.start()
    }

    // ---------- تحرير النص ----------
    private fun editAction(action: String) {
        val ic = currentInputConnection ?: return
        when (action) {
            "select_all" -> ic.performContextMenuAction(android.R.id.selectAll)
            "copy" -> ic.performContextMenuAction(android.R.id.copy)
            "cut" -> ic.performContextMenuAction(android.R.id.cut)
            "paste" -> ic.performContextMenuAction(android.R.id.paste)
            "undo" -> ic.performContextMenuAction(android.R.id.undo)
            "redo" -> ic.performContextMenuAction(android.R.id.redo)
            "delete_word" -> onDeleteWord()
            "select_word" -> {
                // نحدد الكلمة اللي المؤشر بيها أو قبلها
                val before = ic.getTextBeforeCursor(60, 0)?.toString() ?: ""
                val after = ic.getTextAfterCursor(60, 0)?.toString() ?: ""
                val left = before.takeLastWhile { Words.isWordChar(it) }.length
                val right = after.takeWhile { Words.isWordChar(it) }.length
                if (left + right > 0) {
                    repeat(left) { sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT) }
                    repeat(left + right) {
                        ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, 0, KeyEvent.META_SHIFT_ON))
                        ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_RIGHT, 0, KeyEvent.META_SHIFT_ON))
                    }
                }
            }
            "left" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_LEFT)
            "right" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_RIGHT)
            "up" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
            "down" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
            "home" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_HOME)
            "end" -> sendDownUpKeyEvents(KeyEvent.KEYCODE_MOVE_END)
            "sel_left", "sel_right" -> {
                val code = if (action == "sel_left") KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
                ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, code, 0, KeyEvent.META_SHIFT_ON))
                ic.sendKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_UP, code, 0, KeyEvent.META_SHIFT_ON))
            }
        }
    }

    // ---------- الملصقات ----------
    private fun sendStickerFile(f: File) {
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
            if (commitImage(uri, "image/png")) showPanel(null)
            else toast("هذا التطبيق ما يدعم إرسال الملصقات كصور")
        } catch (e: Exception) { toast("تعذر إرسال الملصق") }
    }

    private fun sendStickerText(text: String) {
        Thread {
            val f = try { StickerStore.renderText(this, text) } catch (e: Exception) { null }
            ui.post {
                if (f == null) { onText(text); showPanel(null); return@post }
                val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
                if (commitImage(uri, "image/png")) showPanel(null)
                else { onText(text); showPanel(null) }   // تطبيق ما يدعم صور: نرسلها نصاً
            }
        }.start()
    }

    // ---------- الكتابة الصوتية ----------
    private fun toggleVoice() {
        if (listening) { stopVoice(); return }
        if (checkSelfPermission("android.permission.RECORD_AUDIO") != PackageManager.PERMISSION_GRANTED) {
            toast("اسمح للمايك أولاً، وبعدها ارجع واضغط 🎤")
            startActivity(Intent(this, SettingsActivity::class.java)
                .putExtra("request_mic", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        if (Prefs.voiceEngine(this) == 1) {
            val lang = when (Prefs.voiceLang(this)) {
                2 -> "en"
                1 -> "ar"
                else -> if (kv.voiceLocale.startsWith("ar")) "ar" else "en"
            }
            if (lang != "ar") {
                toast("نموذج TinyASR المنزّل عربي بس، راح أستخدم Google")
            } else if (!TinyAsr.nativeAvailable) {
                toast("TinyASR مو موجود بهذا البناء، راح أستخدم Google")
            } else if (!TinyAsr.modelReady(this)) {
                toast("نزّل نموذج الصوت من الإعدادات ← الكتابة أولاً، راح أستخدم Google هسه")
            } else {
                startTinyVoice()
                return
            }
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("التعرف على الصوت غير متوفر على هذا الجهاز")
            return
        }
        val locale = when (Prefs.voiceLang(this)) {
            1 -> "ar-IQ"
            2 -> "en-US"
            else -> kv.voiceLocale
        }
        val rec = recognizer ?: SpeechRecognizer.createSpeechRecognizer(this).also {
            recognizer = it
            it.setRecognitionListener(voiceListener)
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, locale)
            putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
        }
        try {
            listening = true
            kv.listening = true
            rec.startListening(intent)
            toast(if (locale.startsWith("ar")) "احجي هسه… 🎤" else "Speak now… 🎤")
        } catch (e: Exception) {
            stopVoice()
            toast("تعذر تشغيل المايك")
        }
    }

    private fun stopVoice() {
        if (listening) try { recognizer?.stopListening() } catch (e: Exception) { }
        if (TinyAsr.isRunning) TinyAsr.stop()
        listening = false
        if (::kv.isInitialized) kv.listening = false
    }

    /** مايك TinyASR الأوفلاين: نفس النص المؤقت والتحويل العراقي مال محرك Google */
    private fun startTinyVoice() {
        val main = Handler(Looper.getMainLooper())
        listening = true
        kv.listening = true
        toast("احجي هسه… 🎤")
        TinyAsr.start(this, "ar",
            onPartial = { text ->
                main.post {
                    val shown = if (Prefs.voiceIraqi(this)) toIraqi(text) else text
                    if (shown.isNotEmpty()) currentInputConnection?.setComposingText(shown, 1)
                }
            },
            onFinal = { raw ->
                main.post {
                    listening = false
                    if (::kv.isInitialized) kv.listening = false
                    val text = voiceText(raw)
                    val ic = currentInputConnection
                    if (ic != null) {
                        if (text.isNotEmpty())
                            ic.commitText(if (text.endsWith("\n")) text else "$text ", 1)
                        else { ic.setComposingText("", 1); ic.finishComposingText() }
                    }
                    if (text.isEmpty()) toast("ما سمعت شي، جرّب مرة ثانية")
                }
            },
            onError = { msg ->
                main.post {
                    listening = false
                    if (::kv.isInitialized) kv.listening = false
                    currentInputConnection?.let { it.setComposingText("", 1); it.finishComposingText() }
                    toast("TinyASR: $msg")
                }
            })
    }

    private fun voiceText(raw: String): String {
        var t = raw.trim()
        if (Prefs.voiceIraqi(this)) t = toIraqi(t)
        // علامات ترقيم منطوقة بالعربي
        val punct = listOf(
            " علامة استفهام" to "؟", " علامة تعجب" to "!", " فاصلة" to "،",
            " نقطة" to ".", " سطر جديد" to "\n"
        )
        for ((spoken, mark) in punct) if (t.endsWith(spoken)) t = t.dropLast(spoken.length).trim() + mark
        return t
    }

    /** المحرك يرجّع فصحى حتى بالعراقي، فنحوّل الكلمات الشائعة للهجة العراقية */
    private fun toIraqi(t: String): String {
        if (t.none { it.code in 0x0600..0x06FF }) return t
        return t.split(' ').joinToString(" ") { w ->
            val core = w.trim('.', '،', '؟', '!', ':', '؛')
            val rep = IRAQI[core] ?: return@joinToString w
            if (core == w) rep else w.replace(core, rep)
        }
    }

    private val IRAQI = mapOf(
        "ماذا" to "شنو", "كيف" to "شلون", "لماذا" to "ليش",
        "أين" to "وين", "اين" to "وين", "متى" to "شوكت", "الآن" to "هسه", "الان" to "هسه",
        "سوف" to "راح", "ليس" to "مو", "ليست" to "مو", "هذا" to "هذا", "هذه" to "هاي",
        "ذلك" to "ذاك", "تلك" to "ذيك", "الذي" to "اللي", "التي" to "اللي", "الذين" to "اللي",
        "عندما" to "من", "لكن" to "بس", "أيضا" to "هم", "ايضا" to "هم", "جدا" to "كلش",
        "كثيرا" to "هواية", "كثير" to "هواية", "قليلا" to "شوية", "قليل" to "شوية",
        "يجب" to "لازم", "يستطيع" to "يكدر", "أستطيع" to "أكدر", "تستطيع" to "تكدر",
        "يريد" to "يريد", "أريد" to "أريد", "ذهب" to "راح", "يذهب" to "يروح", "أذهب" to "أروح",
        "جاء" to "اجه", "يأتي" to "يجي", "قال" to "كال", "يقول" to "يكول", "قلت" to "كلت",
        "رأى" to "شاف", "يرى" to "يشوف", "أعطى" to "انطى", "يعطي" to "ينطي",
        "شيء" to "شي", "هكذا" to "هيج", "كذلك" to "هم", "فقط" to "بس",
        "أيضا" to "هم", "ربما" to "يمكن", "طبعا" to "طبعاً", "أمس" to "البارحة",
        "غدا" to "باجر", "اليوم" to "اليوم", "صباحا" to "الصبح", "مساء" to "بالليل",
        "رجلا" to "رجال", "امرأة" to "مرة", "أطفال" to "جهال",
        "بيت" to "بيت", "منزل" to "بيت", "سيارة" to "سيارة", "طعام" to "أكل",
        "ماء" to "مي", "خبز" to "خبز", "نقود" to "فلوس", "مال" to "فلوس",
        "عمل" to "شغل", "يعمل" to "يشتغل", "أعمل" to "أشتغل", "انظر" to "شوف",
        "اسمع" to "اسمع", "تعال" to "تعال", "اذهب" to "روح", "اجلس" to "اكعد",
        "قف" to "وكف", "نام" to "نام", "استيقظ" to "كعد", "أكل" to "أكل", "شرب" to "شرب",
        "أحب" to "أحب", "أكره" to "أكره", "أعرف" to "أعرف", "نعم" to "إي", "كلا" to "لا", "حسنا" to "زين", "جيد" to "زين", "سيء" to "مو زين",
        "كبير" to "جبير", "صغير" to "زغير", "جميل" to "حلو", "سريع" to "سريع", "بطيء" to "بطيء",
        "قريب" to "قريب", "بعيد" to "بعيد", "هنا" to "هنا", "هناك" to "هناك",
        "مع" to "ويا", "بدون" to "بدون", "قبل" to "قبل", "بعد" to "بعد",
        "لأن" to "لأن", "إذا" to "إذا", "لو" to "لو",
        "كل" to "كل", "بعض" to "بعض", "أي" to "أي", "غير" to "غير",
        "أول" to "أول", "آخر" to "آخر", "نفس" to "نفس", "ذات" to "ذات"
    )

    private val voiceListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onError(error: Int) {
            stopVoice()
            currentInputConnection?.let { it.setComposingText("", 1); it.finishComposingText() }
            toast(when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ما سمعت شي، جرّب مرة ثانية"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ماكو إذن للمايك"
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "الكتابة الصوتية تحتاج إنترنت على هذا الجهاز"
                else -> "تعذرت الكتابة الصوتية"
            })
        }
        override fun onResults(results: Bundle?) {
            stopVoice()
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.let { voiceText(it) }.orEmpty()
            val ic = currentInputConnection ?: return
            // commitText يستبدل النص المؤقت (partial) بالنتيجة النهائية
            if (text.isNotEmpty()) ic.commitText(if (text.endsWith("\n")) text else "$text ", 1)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.let { if (Prefs.voiceIraqi(this@KeyboardService)) toIraqi(it) else it }.orEmpty()
            if (text.isNotEmpty()) currentInputConnection?.setComposingText(text, 1)
        }
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
