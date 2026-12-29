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
        for (i in 0 until arr.length()) {
            val r = arr.optJSONObject(i) ?: continue
            if (r.optBoolean("draft") || r.optBoolean("prerelease")) continue
            val rc = r.optString("tag_name").filter { it.isDigit() }.toIntOrNull() ?: continue
            val cc = if (rc in 1..99) rc + 200 else rc
            if (cc > best) { best = cc; j = r }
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
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "LightKeyboard")
        c.connectTimeout = 10000
        c.readTimeout = 15000
        val total = c.contentLengthLong
        c.inputStream.use { i ->
            f.outputStream().use { o ->
                val buf = ByteArray(32768)
                var done = 0L
                var last = -1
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
        return f
    }

    fun install(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    }
}
