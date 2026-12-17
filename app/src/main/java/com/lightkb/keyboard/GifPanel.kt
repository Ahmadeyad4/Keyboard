package com.lightkb.keyboard

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.ByteBuffer

/**
 * لوحة GIF بسيطة من GIPHY: ما تنحمل إلا إذا ضغطت زر GIF.
 * ⭐ المفضلة، 🕘 آخر ما أرسلت. ضغطة مطوّلة ع أي GIF = إضافة/إزالة من المفضلة.
 */
class GifPanel(
    ctx: Context,
    private val onBack: () -> Unit,
    private val onPick: (String) -> Unit,
    private val onSearch: () -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx)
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
    private var curView = 0            // 0 عادي/بحث، 1 مفضلة، 2 الأخيرة
    private var flashId = 0
    private val cache = LruCache<String, ByteArray>(80)
    private val favEmpty = "ما عندك مفضلة بعد\nاضغط مطوّلاً ع أي GIF لإضافته ⭐"
    private val recEmpty = "ما أرسلت GIF بعد"

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)
        val bar = LinearLayout(ctx)
        bar.addView(chip("ABC") { onBack() })
        // أيقونة البحث بالأعلى
        bar.addView(SearchIconView(ctx, c.text).apply { setOnClickListener { onSearch() } },
            LayoutParams(ctx.dp(44), MATCH))
        val chips = LinearLayout(ctx)
        chips.addView(chip("⭐") { showRefs(GifStore.favorites(context), favEmpty, 1) })
        chips.addView(chip("🕘") { showRefs(GifStore.recents(context), recEmpty, 2) })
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

    /** رسالة قصيرة تختفي لحالها */
    private fun flash(t: String) {
        val id = ++flashId
        say(t)
        ui.postDelayed({ if (id == flashId && msg.text.toString() == t) say(null) }, 1500)
    }

    /** يحمل الملف ويرجّع صورة متحركة (أندرويد 9+)، وأقدم من هذا صورة ثابتة */
    private fun thumb(url: String): Drawable? = try {
        val bytes = cache.get(url) ?: openUrl(url).use { it.readBytes() }.also { cache.put(url, it) }
        if (Build.VERSION.SDK_INT >= 28)
            ImageDecoder.decodeDrawable(ImageDecoder.createSource(ByteBuffer.wrap(bytes)))
        else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { BitmapDrawable(resources, it) }
    } catch (e: Exception) { null }

    /** يعرض GIF محفوظة (مفضلة أو أخيرة) */
    private fun showRefs(refs: List<GifRef>, empty: String, v: Int) {
        val my = ++token
        curView = v
        ui.removeCallbacks(debounce)
        grid.removeAllViews()
        scroll.scrollTo(0, 0)
        if (refs.isEmpty()) { say(empty); return }
        say(null)
        Thread {
            for (r in refs) {
                if (my != token) return@Thread
                val img = thumb(r.prev) ?: continue
                ui.post { if (my == token) addThumb(img, r) }
            }
        }.start()
    }

    private fun load(q: String?) {
        val my = ++token
        curView = 0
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
                ui.post { if (my == token) say(if (data.length() == 0) "ما لقيت نتائج" else null) }
                for (i in 0 until data.length()) {
                    if (my != token) return@Thread
                    val im = data.getJSONObject(i).getJSONObject("images")
                    val ref = GifRef(
                        im.getJSONObject("fixed_width_small").getString("url"),
                        im.getJSONObject("fixed_width").getString("url")
                    )
                    val img = thumb(ref.prev) ?: continue
                    ui.post { if (my == token) addThumb(img, ref) }
                }
            } catch (e: Exception) {
                ui.post { if (my == token) say("تعذر التحميل، تأكد من الإنترنت") }
            }
        }.start()
    }

    private fun addThumb(img: Drawable, ref: GifRef) {
        val w = resources.displayMetrics.widthPixels / 3
        val iv = ImageView(context).apply {
            setImageDrawable(img)
            if (Build.VERSION.SDK_INT >= 28) (img as? AnimatedImageDrawable)?.start()
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val star = TextView(context).apply {
            text = "⭐"; textSize = 14f
            visibility = if (GifStore.isFav(context, ref.full)) VISIBLE else GONE
        }
        val cell = FrameLayout(context)
        cell.addView(iv, FrameLayout.LayoutParams(MATCH, MATCH))
        cell.addView(star, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.TOP or Gravity.END).apply {
            setMargins(0, context.dp(2), context.dp(4), 0)
        })
        cell.setOnClickListener {
            GifStore.addRecent(context, ref)   // يدخل سجل 🕘
            onPick(ref.full)
        }
        cell.setOnLongClickListener {
            val now = GifStore.toggleFav(context, ref)
            star.visibility = if (now) VISIBLE else GONE
            if (curView == 1 && !now) showRefs(GifStore.favorites(context), favEmpty, 1)
            else flash(if (now) "⭐ أُضيفت للمفضلة" else "أُزيلت من المفضلة")
            true
        }
        val m = context.dp(2)
        val lp = GridLayout.LayoutParams().apply {
            width = w - 2 * m; height = context.dp(88); setMargins(m, m, m, m)
        }
        grid.addView(cell, lp)
    }
}
