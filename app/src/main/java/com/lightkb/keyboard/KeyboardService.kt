package com.lightkb.keyboard

import android.content.Intent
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
    private val ui = Handler(Looper.getMainLooper())
    private var themeSig = ""
    private var suggestion: ClipItem? = null   // آخر منسوخ لشريط اللصق
    private var suggestionAt = 0L
    private val undoLabel = "↶ تراجع"
    private var delRun = ""          // آخر شي انمسح
    private var delAt = 0L
    private var canUndo = false      // يطلع زر التراجع بعد مسح كلمة

    private val cm by lazy { getSystemService(CLIPBOARD_SERVICE) as ClipboardManager }
    private val clipListener = ClipboardManager.OnPrimaryClipChangedListener { handleClip() }

    override fun onCreate() {
        super.onCreate()
        UpdateJob.schedule(this)
        cm.addPrimaryClipChangedListener(clipListener)
    }

    override fun onDestroy() {
        cm.removePrimaryClipChangedListener(clipListener)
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
        gif.visibility = View.GONE
        settings.visibility = View.GONE
        clip.visibility = View.GONE
        val stack = FrameLayout(this).apply {
            addView(kv, FrameLayout.LayoutParams(MATCH, WRAP))
        }
        // الإعدادات فوق، والكيبورد تحتها يبقى ظاهر ويتغيّر مباشرة
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(settings, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(gif, LinearLayout.LayoutParams(MATCH, WRAP))   // فوق الكيبورد حتى يظهر مع البحث
            addView(clip, LinearLayout.LayoutParams(MATCH, WRAP))  // نفس الشي للحافظة (كتابة اسم قائمة)
            addView(stack, LinearLayout.LayoutParams(MATCH, WRAP))
        }
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!::kv.isInitialized) return
        // تغيّر المظهر من الإعدادات: نعيد بناء كل اللوحات (حافظة، GIF…) بالألوان الجديدة
        if (themeSig != Prefs.themeSig(this)) setInputView(onCreateInputView())
        if (::clip.isInitialized) clip.reset()
        showPanel(null)
        val cls = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        val mode = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) 1 else 0
        val cap = Prefs.autoCap(this) && cls == InputType.TYPE_CLASS_TEXT &&
                currentInputConnection?.getTextBeforeCursor(1, 0).isNullOrEmpty()
        kv.startInput(mode, cap, mode == 1 || cls == InputType.TYPE_CLASS_DATETIME)
        forgetDeleted()
        // المنسوخ يبقى معروض 3 دقايق
        if (System.currentTimeMillis() - suggestionAt > 180_000) suggestion = null
        kv.setSuggestion(suggestion)
    }

    override fun onText(s: String) {
        val ic = currentInputConnection ?: return
        forgetDeleted()
        if (s.length == 1 && !Words.isWordChar(s[0])) learnCurrent()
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

    private fun learnCurrent() {
        val private = (currentInputEditorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        if (!isPassword() && !private) Words.learn(this, currentWord())
    }

    override fun onUpdateSelection(a: Int, b: Int, c: Int, d: Int, e: Int, f: Int) {
        super.onUpdateSelection(a, b, c, d, e, f)
        if (::kv.isInitialized) kv.setWords(wordBar(c != d))
    }

    private fun wordBar(selecting: Boolean): List<String> {
        if (canUndo) return listOf(undoLabel)
        if (selecting || isPassword()) return emptyList()
        val w = currentWord()
        if (w.isEmpty()) return emptyList()
        val list = if (Prefs.sp(this).getBoolean("suggest", true)) Words.suggest(this, w) else emptyList()
        val short = Words.shortcut(this, w) ?: return list
        return (listOf(short) + list).take(3)
    }

    override fun onPickWord(w: String) {
        val ic = currentInputConnection ?: return
        if (w == undoLabel) {
            val back = delRun
            forgetDeleted()
            ic.commitText(back, 1)
            return
        }
        forgetDeleted()
        ic.beginBatchEdit()
        ic.deleteSurroundingText(currentWord().length, 0)
        ic.commitText("$w ", 1)
        ic.endBatchEdit()
        Words.learn(this, w)
    }

    override fun onCursor(dir: Int) =
        sendDownUpKeyEvents(if (dir < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT)

    override fun onFinishInputView(finishingInput: Boolean) {
        Words.save(this)
        super.onFinishInputView(finishingInput)
    }

    private fun forgetDeleted() { delRun = ""; canUndo = false }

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

    override fun onEnter() {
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
        clip.layoutParams = LinearLayout.LayoutParams(MATCH, dp(170))
        clip.visibility = View.VISIBLE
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

    /** يعرض لوحة (GIF / حافظة) مكان الكيبورد، أو يرجّع الكيبورد إذا p == null */
    private fun showPanel(p: View?, minH: Int = dp(260)) {
        if (!::gif.isInitialized) return
        if (kv.searching) kv.endSearch()   // أي تبديل لوحة ينهي البحث
        if (p != null && kv.visibility == View.VISIBLE) {
            val h = maxOf(kv.normalHeight, minH)
            p.layoutParams = LinearLayout.LayoutParams(MATCH, h)
        }
        gif.visibility = if (p === gif) View.VISIBLE else View.GONE
        settings.visibility = View.GONE
        clip.visibility = if (p === clip) View.VISIBLE else View.GONE
        kv.visibility = if (p == null) View.VISIBLE else View.GONE
        if (p === gif) gif.ensureLoaded()
        if (p === clip) clip.refresh()
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    // ---------- الحافظة ----------
    private fun handleClip() {
        try {
            val c = cm.primaryClip ?: return
            if (c.itemCount == 0) return
            val desc = c.description
            // نتجاهل اللي مصنّف حساس (مثل كلمات السر من مدراء كلمات المرور)
            if (Build.VERSION.SDK_INT >= 26 &&
                desc.extras?.getBoolean("android.content.extra.IS_SENSITIVE", false) == true) { suggest(null); return }
            val item = c.getItemAt(0)
            val uri = item.uri
            if (uri != null) {
                if (!desc.hasMimeType("image/*")) return
                val mime = contentResolver.getType(uri) ?: "image/png"
                Thread {
                    val added = ClipStore.addImage(this, uri, mime)
                    if (added != null) ui.post { refreshClip(); suggest(added) }
                }.start()
            } else {
                val t = item.coerceToText(this)?.toString()
                if (!t.isNullOrBlank()) {
                    ClipStore.addText(this, t); refreshClip()
                    suggest(ClipItem(0, ClipStore.TEXT, t, "text/plain", false))
                }
            }
        } catch (e: Exception) { }
    }

    private fun refreshClip() {
        if (::clip.isInitialized && clip.visibility == View.VISIBLE) clip.refresh()
    }

    private fun paste(item: ClipItem) {
        if (item.type == ClipStore.TEXT) {
            onText(item.data)
            suggest(null)
            showPanel(null)
        } else {
            try {
                val f = ClipStore.imageFile(this, item.data)
                val uri = FileProvider.getUriForFile(this, "$packageName.files", f)
                if (commitImage(uri, item.mime)) { suggest(null); showPanel(null) } else toast("هذا التطبيق ما يدعم لصق الصور")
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
}
