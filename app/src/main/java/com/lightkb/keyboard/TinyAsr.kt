package com.lightkb.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/**
 * محرك صوت أوفلاين TinyASR (تليغرام، GPL-3.0): النموذج العربي ينزّل مرة وحدة
 * من الإعدادات وينحفظ بملفات التطبيق، والتفريغ يصير على الجهاز بدون نت.
 * إذا المكتبة الأصلية مو موجودة بالبناء، nativeAvailable=false والكيبورد
 * يرجع لمحرك Google بدون ما يطيح.
 */
object TinyAsr {
    private const val ASR_URL =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/ar.tzf.gz"
    private const val VAD_URL =
        "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models/silero_vad.onnx.gz"

    val nativeAvailable: Boolean = try {
        System.loadLibrary("lightkb_asr")
        true
    } catch (e: Throwable) {
        false
    }

    private external fun nativeLoad(asrPath: String, vadPath: String): Long
    private external fun nativeLastError(): String
    private external fun nativeSessionNew(models: Long, lang: String): Long
    private external fun nativePush(session: Long, pcm: FloatArray): String
    private external fun nativeFinish(session: Long): String
    private external fun nativeSessionFree(session: Long)
    private external fun nativeFree(models: Long)

    private fun dir(c: Context) = File(c.filesDir, "tinyasr")
    private fun asrFile(c: Context) = File(dir(c), "ar.tzf")
    private fun vadFile(c: Context) = File(dir(c), "silero_vad.onnx")

    fun modelReady(c: Context): Boolean =
        asrFile(c).length() > 1_000_000 && vadFile(c).length() > 100_000

    fun modelSizeMb(c: Context): Long =
        (asrFile(c).length() + vadFile(c).length()) / (1024 * 1024)

    fun deleteModel(c: Context) {
        stop()
        asrFile(c).delete(); vadFile(c).delete()
        synchronized(lock) {
            if (models != 0L && nativeAvailable) nativeFree(models)
            models = 0
        }
    }

    /** تنزيل النموذج وفك ضغطه. onProgress(0..100)، يشتغل بخيط خلفي. */
    fun downloadModel(c: Context, onProgress: (Int) -> Unit, onDone: (Boolean, String) -> Unit) {
        Thread {
            try {
                dir(c).mkdirs()
                downloadGz(ASR_URL, asrFile(c)) { onProgress(it * 95 / 100) }
                downloadGz(VAD_URL, vadFile(c)) { onProgress(95 + it * 5 / 100) }
                onDone(modelReady(c), if (modelReady(c)) "" else "النموذج ناقص")
            } catch (e: Exception) {
                onDone(false, e.message ?: "فشل التنزيل")
            }
        }.start()
    }

    private fun downloadGz(url: String, out: File, onProgress: (Int) -> Unit) {
        val tmp = File(out.parentFile, out.name + ".part")
        var conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 20000
        conn.readTimeout = 60000
        // HuggingFace يحوّل لخادم ملفات؛ نتابع التحويل يدوياً إذا لزم
        var hops = 0
        while (conn.responseCode in 300..399 && hops < 5) {
            val loc = conn.getHeaderField("Location") ?: break
            conn.disconnect()
            conn = URL(loc).openConnection() as HttpURLConnection
            conn.connectTimeout = 20000
            conn.readTimeout = 60000
            hops++
        }
        if (conn.responseCode != 200) throw Exception("HTTP ${conn.responseCode}")
        val total = conn.contentLengthLong
        var read = 0L
        conn.inputStream.use { input ->
            val counting = object : java.io.FilterInputStream(input) {
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    val n = super.read(b, off, len)
                    if (n > 0) {
                        read += n
                        if (total > 0) onProgress((read * 100 / total).toInt())
                    }
                    return n
                }
            }
            GZIPInputStream(counting).use { gz ->
                tmp.outputStream().use { gz.copyTo(it, 64 * 1024) }
            }
        }
        if (!tmp.renameTo(out)) {
            tmp.copyTo(out, overwrite = true); tmp.delete()
        }
    }

    // ---------- جلسة التفريغ ----------
    private val lock = Any()
    private var models = 0L
    @Volatile private var running = false
    private var worker: Thread? = null

    val isRunning: Boolean get() = running

    private fun ensureModels(c: Context): Long {
        synchronized(lock) {
            if (models != 0L) return models
            if (!nativeAvailable || !modelReady(c)) return 0
            models = nativeLoad(asrFile(c).absolutePath, vadFile(c).absolutePath)
            return models
        }
    }

    /**
     * يبدأ التسجيل والتفريغ. onPartial للنص المؤقت (المثبّت + المفتوح)،
     * onFinal للنص النهائي من يوقف، onError عند الفشل. الكل ينادى من خيط خلفي.
     */
    @SuppressLint("MissingPermission")
    fun start(
        c: Context, lang: String,
        onPartial: (String) -> Unit, onFinal: (String) -> Unit, onError: (String) -> Unit
    ) {
        if (running) return
        running = true
        worker = Thread {
            var session = 0L
            var recorder: AudioRecord? = null
            val committed = StringBuilder()
            var partial = ""
            try {
                val m = ensureModels(c)
                if (m == 0L) {
                    onError(if (nativeAvailable) nativeLastError().ifEmpty { "النموذج ما انفتح" }
                            else "المكتبة الأصلية مو موجودة بهذا البناء")
                    return@Thread
                }
                session = nativeSessionNew(m, lang)
                if (session == 0L) {
                    onError(nativeLastError().ifEmpty { "تعذر بدء جلسة الصوت" })
                    return@Thread
                }
                val minBuf = AudioRecord.getMinBufferSize(
                    16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf, 16000))
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    onError("تعذر فتح المايك")
                    return@Thread
                }
                recorder.startRecording()
                val buf = ShortArray(1600) // 100ms
                var peak = 0
                var samples = 0L
                while (running) {
                    val n = recorder.read(buf, 0, buf.size)
                    if (n <= 0) continue
                    samples += n
                    for (i in 0 until n) {
                        val a = kotlin.math.abs(buf[i].toInt())
                        if (a > peak) peak = a
                    }
                    val pcm = FloatArray(n) { buf[it] / 32768f }
                    val (add, part) = parseEvents(nativePush(session, pcm))
                    if (add.isNotEmpty()) {
                        if (committed.isNotEmpty() && !committed.endsWith(" ")) committed.append(' ')
                        committed.append(add)
                    }
                    if (part != null) partial = part
                    val shown = listOf(committed.toString(), partial)
                        .filter { it.isNotBlank() }.joinToString(" ")
                    if (shown.isNotBlank()) onPartial(shown)
                }
                val (add, part) = parseEvents(nativeFinish(session))
                if (add.isNotEmpty()) {
                    if (committed.isNotEmpty() && !committed.endsWith(" ")) committed.append(' ')
                    committed.append(add)
                }
                val finalText = listOf(committed.toString(), part ?: "")
                    .filter { it.isNotBlank() }.joinToString(" ").trim()
                if (finalText.isEmpty())
                    onError("ما طلع نص (أعلى صوت ${peak * 100 / 32768}%، ${samples / 16000} ثانية)")
                else onFinal(finalText)
            } catch (e: Exception) {
                onError(e.message ?: "تعذر التفريغ")
            } finally {
                running = false
                try { recorder?.stop() } catch (_: Exception) { }
                recorder?.release()
                if (session != 0L && nativeAvailable) nativeSessionFree(session)
            }
        }.apply { start() }
    }

    fun stop() {
        running = false
    }

    /** أحداث JSON: commit يضيف كلمات نهائية، partial يستبدل النص المفتوح */
    private fun parseEvents(json: String): Pair<String, String?> {
        var add = ""
        var part: String? = null
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val ev = arr.optJSONObject(i) ?: continue
                when (ev.optString("type")) {
                    "commit", "replace" -> {
                        val t = wordsText(ev.optJSONArray("words"))
                        if (t.isNotEmpty()) add = if (add.isEmpty()) t else "$add $t"
                        part = ""
                    }
                    "partial" -> {
                        val open = wordsText(ev.optJSONArray("open"))
                        val tail = wordsText(ev.optJSONArray("tail"))
                        part = listOf(open, tail).filter { it.isNotBlank() }.joinToString(" ")
                    }
                }
            }
        } catch (_: Exception) { }
        return add to part
    }

    private fun wordsText(words: JSONArray?): String {
        if (words == null) return ""
        val sb = StringBuilder()
        for (i in 0 until words.length()) {
            val w: JSONObject = words.optJSONObject(i) ?: continue
            val t = w.optString("text")
            if (t.isEmpty()) continue
            if (sb.isNotEmpty() && !sb.endsWith(" ") && t.firstOrNull()?.isLetterOrDigit() == true)
                sb.append(' ')
            sb.append(t)
        }
        return sb.toString().trim()
    }
}
