package com.lightkb.keyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** GIF محفوظ: رابط المعاينة الصغيرة + رابط الأصلي اللي ينرسل. */
class GifRef(val prev: String, val full: String)

/** مفضلة وآخر GIF أرسلتها. روابط فقط (بدون تنزيل)، محفوظة محلياً بالجهاز. */
object GifStore {
    private const val MAX_RECENT = 30
    private val fav = ArrayList<GifRef>()
    private val rec = ArrayList<GifRef>()
    private var loaded = false

    private fun file(ctx: Context) = File(ctx.filesDir, "gifs.json")

    @Synchronized private fun ensure(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val f = file(ctx)
            if (!f.exists()) return
            val o = JSONObject(f.readText())
            read(o.optJSONArray("fav"), fav)
            read(o.optJSONArray("rec"), rec)
        } catch (e: Exception) { }
    }

    private fun read(a: JSONArray?, into: MutableList<GifRef>) {
        if (a == null) return
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            into.add(GifRef(o.getString("p"), o.getString("f")))
        }
    }

    private fun arr(l: List<GifRef>): JSONArray {
        val a = JSONArray()
        for (g in l) a.put(JSONObject().put("p", g.prev).put("f", g.full))
        return a
    }

    @Synchronized private fun save(ctx: Context) {
        try {
            file(ctx).writeText(JSONObject().put("fav", arr(fav)).put("rec", arr(rec)).toString())
        } catch (e: Exception) { }
    }

    @Synchronized fun favorites(ctx: Context): List<GifRef> { ensure(ctx); return fav.toList() }
    @Synchronized fun recents(ctx: Context): List<GifRef> { ensure(ctx); return rec.toList() }

    @Synchronized fun isFav(ctx: Context, full: String): Boolean {
        ensure(ctx)
        return fav.any { it.full == full }
    }

    /** يضيف/يشيل من المفضلة. يرجع true إذا صارت مفضلة. */
    @Synchronized fun toggleFav(ctx: Context, g: GifRef): Boolean {
        ensure(ctx)
        val old = fav.firstOrNull { it.full == g.full }
        if (old != null) fav.remove(old) else fav.add(0, g)
        save(ctx)
        return old == null
    }

    @Synchronized fun addRecent(ctx: Context, g: GifRef) {
        ensure(ctx)
        rec.removeAll { it.full == g.full }
        rec.add(0, g)
        while (rec.size > MAX_RECENT) rec.removeAt(rec.size - 1)
        save(ctx)
    }
}
