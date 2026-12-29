package com.lightkb.keyboard

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** يفحص آخر Release بالمستودع، ينزّل الـ APK ويفتح شاشة التثبيت. */
object Updater {
    class Info(val tag: String, val code: Int, val url: String, val notes: String)

    /** (يُستدعى بخيط جانبي) يرجع null إذا عندك آخر إصدار */
    fun check(): Info? {
        // ما نعتمد على علامة "latest" عند GitHub (مرات تتأخر)، ناخذ أعلى رقم إصدار من القائمة
        val api = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases?per_page=100"
        val arr = org.json.JSONArray(openUrl(api).bufferedReader().use { it.readText() })
        var j: JSONObject? = null
        var best = -1
        var bestDate = ""
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            if (r.optBoolean("draft") || r.optBoolean("prerelease")) continue
            val rc = r.optString("tag_name").filter { it.isDigit() }.toIntOrNull() ?: continue
            // الترقيم القديم v82..v105 والجديد v1.. يتداخلون بالأرقام، فالأحدث بتاريخ النشر هو الصح
            val cc = if (rc in 1..60) rc + 200 else rc
            val date = r.optString("published_at")
            if (date > bestDate) { bestDate = date; best = cc; j = r }
        }
        val rel = j ?: return null
        val tag = rel.getString("tag_name")
        val code = best
        val assets = rel.getJSONArray("assets")
        var url: String? = null
        for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            if (a.getString("name").endsWith(".apk")) url = a.getString("browser_download_url")
        }
        if (url == null || code <= BuildConfig.VERSION_CODE) return null
        return Info(tag, code, url, rel.optString("body"))
    }

    fun download(ctx: Context, url: String, onProgress: (Int) -> Unit): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "update.apk")
        var lastErr: Exception? = null
        repeat(2) {
            try {
                downloadOnce(url, f, onProgress)
                // ملف ناقص أو مو APK: ما نسلّمه للمثبّت حتى ما يطلع "التطبيق ليس مثبتاً"
                val head = ByteArray(2)
                f.inputStream().use { it.read(head) }
                if (f.length() < 100_000 || head[0] != 'P'.code.toByte() || head[1] != 'K'.code.toByte())
                    throw Exception("incomplete apk")
                return f
            } catch (e: Exception) { lastErr = e }
        }
        throw lastErr ?: Exception("download failed")
    }

    private fun downloadOnce(url: String, f: File, onProgress: (Int) -> Unit) {
        var u = url
        var hops = 0
        while (true) {
            val c = URL(u).openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.setRequestProperty("User-Agent", "LightKeyboard")
            c.connectTimeout = 15000
            c.readTimeout = 30000
            val code = c.responseCode
            if (code in 300..399 && hops < 5) {
                u = c.getHeaderField("Location") ?: throw Exception("redirect without location")
                c.disconnect(); hops++; continue
            }
            if (code != 200) throw Exception("HTTP $code")
            val total = c.contentLengthLong
            var done = 0L
            var last = -1
            c.inputStream.use { i ->
                f.outputStream().use { o ->
                    val buf = ByteArray(32768)
                    var n = i.read(buf)
                    while (n > 0) {
                        o.write(buf, 0, n)
                        done += n
                        if (total > 0) {
                            val pc = (done * 100 / total).toInt()
                            if (pc != last) { last = pc; onProgress(pc) }
                        }
                        n = i.read(buf)
                    }
                }
            }
            if (total > 0 && done != total) throw Exception("incomplete: $done/$total")
            return
        }
    }

    fun install(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    }
}
