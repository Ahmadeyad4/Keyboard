package com.lightkb.keyboard

import android.content.ClipDescription
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File

class KeyboardService : InputMethodService(), KeyboardView.Listener {

    private lateinit var kv: KeyboardView
    private lateinit var gif: GifPanel
    private lateinit var settings: SettingsPanel
    private val ui = Handler(Looper.getMainLooper())

    override fun onCreateInputView(): View {
        kv = KeyboardView(this, this)
        gif = GifPanel(this, onBack = { showPanel(null) }, onPick = { sendGif(it) })
        settings = SettingsPanel(this, onBack = { kv.rebuild(); showPanel(null) })
        gif.visibility = View.GONE
        settings.visibility = View.GONE
        return FrameLayout(this).apply { addView(kv); addView(gif); addView(settings) }
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!::kv.isInitialized) return
        showPanel(null)
        val cls = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
        val mode = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE) 1 else 0
        val cap = cls == InputType.TYPE_CLASS_TEXT &&
                currentInputConnection?.getTextBeforeCursor(1, 0).isNullOrEmpty()
        kv.startInput(mode, cap)
    }

    override fun onText(s: String) { currentInputConnection?.commitText(s, 1) }

    override fun onDelete() { sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL) }

    override fun onEnter() {
        val ei = currentInputEditorInfo
        val ic = currentInputConnection ?: return
        val action = ei.imeOptions and EditorInfo.IME_MASK_ACTION
        if (ei.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION == 0 &&
            action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED
        ) ic.performEditorAction(action)
        else sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
    }

    override fun onGif() = showPanel(gif)

    override fun onSettings() = showPanel(settings, dp(300))

    /** يعرض لوحة (GIF أو إعدادات) مكان الكيبورد، أو يرجّع الكيبورد إذا p == null */
    private fun showPanel(p: View?, minH: Int = dp(260)) {
        if (!::gif.isInitialized) return
        if (p != null && kv.visibility == View.VISIBLE) {
            p.layoutParams = FrameLayout.LayoutParams(MATCH, maxOf(kv.height, minH))
        }
        gif.visibility = if (p === gif) View.VISIBLE else View.GONE
        settings.visibility = if (p === settings) View.VISIBLE else View.GONE
        kv.visibility = if (p == null) View.VISIBLE else View.GONE
        if (p === gif) gif.ensureLoaded()
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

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
                    val ic = currentInputConnection
                    val info = InputContentInfoCompat(uri, ClipDescription("GIF", arrayOf("image/gif")), null)
                    val ok = ic != null && InputConnectionCompat.commitContent(
                        ic, currentInputEditorInfo, info,
                        InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null
                    )
                    if (ok) showPanel(null) else toast("هذا التطبيق ما يدعم GIF")
                }
            } catch (e: Exception) {
                ui.post { toast("تعذر إرسال الـ GIF") }
            }
        }.start()
    }
}
