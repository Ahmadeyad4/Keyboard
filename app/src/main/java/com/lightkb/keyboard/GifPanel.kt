package com.lightkb.keyboard

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.URLEncoder

/** لوحة GIF بسيطة من GIPHY: ما تنحمل إلا إذا ضغطت زر GIF. */
class GifPanel(
    ctx: Context,
    private val onBack: () -> Unit,
    private val onPick: (String) -> Unit,
    private val onSearch: () -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx.isNight())
    private val grid = GridLayout(ctx).apply { columnCount = 3 }
    private val msg = TextView(ctx).apply {
        setTextColor(c.text); gravity = Gravity.CENTER; visibility = GONE; setPadding(24, 24, 24, 24)
    }
    private val ui = Handler(Looper.getMainLooper())
    private var token = 0
    private var loaded = false
    private val scroll = ScrollView(ctx)
    private var pending: String? = null
    private val debounce = Runnable { load(pending) }

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)
        val bar = LinearLayout(ctx)
        bar.addView(chip("ABC") { onBack() })
        // أيقونة البحث بالأعلى
        bar.addView(SearchIconView(ctx, c.text).apply { setOnClickListener { onSearch() } },
            LayoutParams(ctx.dp(44), MATCH))
        val chips = LinearLayout(ctx)
        val cats = listOf<Pair<String, String?>>(
            "🔥" to null, "❤️" to "love", "😂" to "funny", "😢" to "sad",
            "😮" to "wow", "😡" to "angry", "👍" to "ok", "🎉" to "party"
        )
        for ((label, q) in cats) chips.addView(chip(label) { load(q) })
        bar.addView(HorizontalScrollView(ctx).apply { addView(chips) }, LayoutParams(0, MATCH, 1f))
        bar.addView(TextView(ctx).apply {
            text = "GIPHY"; textSize = 10f; setTextColor(c.text); gravity = Gravity.CENTER
            setPadding(ctx.dp(8), 0, ctx.dp(8), 0)
        })
        addView(bar, LayoutParams(MATCH, ctx.dp(44)))
        addView(msg, LayoutParams(MATCH, WRAP))
        scroll.addView(grid)
        addView(scroll, LayoutParams(MATCH, 0, 1f))
    }

    private fun chip(t: String, f: () -> Unit) = TextView(context).apply {
        text = t; textSize = 18f; gravity = Gravity.CENTER; setTextColor(c.text)
        setPadding(context.dp(14), 0, context.dp(14), 0)
        setOnClickListener { f() }
    }

    fun ensureLoaded() { if (!loaded) { loaded = true; load(null) } }

    /** بحث GIF: مع تأخير بسيط حتى ما نرسل طلب لكل حرف. now=true عند ضغط ⏎ */
    fun search(q: String, now: Boolean = false) {
        pending = q.trim().ifEmpty { null }
        ui.removeCallbacks(debounce)
        if (now) debounce.run() else ui.postDelayed(debounce, 450)
    }

    private fun say(t: String?) {
        msg.text = t ?: ""
        msg.visibility = if (t == null) GONE else VISIBLE
    }

    private fun load(q: String?) {
        val my = ++token
        grid.removeAllViews()
        scroll.scrollTo(0, 0)
        if (BuildConfig.GIPHY_KEY.isEmpty()) {
            say("ضع مفتاح GIPHY_KEY بالمشروع حتى تشتغل الـ GIF (انظر README)")
            return
        }
        say("جاري التحميل…")
        Thread {
            try {
                val ar = q != null && q.any { it.code in 0x0600..0x06FF }
                val path = if (q == null) "trending?" else "search?q=${URLEncoder.encode(q, "UTF-8")}&${if (ar) "lang=ar&" else ""}"
                val url = "https://api.giphy.com/v1/gifs/${path}api_key=${BuildConfig.GIPHY_KEY}&limit=18&rating=g"
                val data = JSONObject(openUrl(url).bufferedReader().use { it.readText() }).getJSONArray("data")
                ui.post { if (my == token) say(null) }
                for (i in 0 until data.length()) {
                    if (my != token) return@Thread
                    val im = data.getJSONObject(i).getJSONObject("images")
                    val prev = im.getJSONObject("fixed_width_small").getString("url")
                    val full = im.getJSONObject("fixed_width").getString("url")
                    val bmp = openUrl(prev).use { BitmapFactory.decodeStream(it) } ?: continue
                    ui.post { if (my == token) addThumb(bmp, full) }
                }
            } catch (e: Exception) {
                ui.post { if (my == token) say("تعذر التحميل، تأكد من الإنترنت") }
            }
        }.start()
    }

    private fun addThumb(bmp: Bitmap, full: String) {
        val w = resources.displayMetrics.widthPixels / 3
        val iv = ImageView(context).apply {
            setImageBitmap(bmp)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setOnClickListener { onPick(full) }
        }
        val m = context.dp(2)
        val lp = GridLayout.LayoutParams().apply {
            width = w - 2 * m; height = context.dp(88); setMargins(m, m, m, m)
        }
        grid.addView(iv, lp)
    }
}
