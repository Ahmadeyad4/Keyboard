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
    private val ui = Handler(Looper.getMainLooper())

    override fun onCreateInputView(): View {
        kv = KeyboardView(this, this)
        gif = GifPanel(this, onBack = { showGif(false) }, onPick = { sendGif(it) })
        gif.visibility = View.GONE
        return FrameLayout(this).apply { addView(kv); addView(gif) }
    }

    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (!::kv.isInitialized) return
        showGif(false)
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

    override fun onGif() = showGif(true)

    private fun showGif(show: Boolean) {
        if (!::gif.isInitialized) return
        if (show) {
            val h = kv.height
            gif.layoutParams = FrameLayout.LayoutParams(MATCH, if (h > 0) h else dp(260))
            kv.visibility = View.GONE
            gif.visibility = View.VISIBLE
            gif.ensureLoaded()
        } else {
            gif.visibility = View.GONE
            kv.visibility = View.VISIBLE
        }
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
                    if (ok) showGif(false) else toast("هذا التطبيق ما يدعم GIF")
                }
            } catch (e: Exception) {
                ui.post { toast("تعذر إرسال الـ GIF") }
            }
        }.start()
    }
}
