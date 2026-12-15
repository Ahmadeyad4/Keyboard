package com.lightkb.keyboard

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ClipItem(val id: Long, val type: Int, val data: String, val mime: String, var pinned: Boolean)

/** سجل الحافظة: نصوص وصور، محفوظ محلياً بالجهاز فقط (ما يطلع منه شي للإنترنت). */
object ClipStore {
    const val TEXT = 0
    const val IMAGE = 1
    private const val MAX = 40                 // أقصى عدد عناصر غير مثبّتة
    private const val MAX_IMG_BYTES = 15L * 1024 * 1024

    private val items = ArrayList<ClipItem>()  // الأحدث أولاً
    private var loaded = false

    private fun jsonFile(ctx: Context) = File(ctx.filesDir, "clips.json")
    fun imageFile(ctx: Context, name: String) = File(File(ctx.filesDir, "clips"), name)

    @Synchronized private fun ensure(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val f = jsonFile(ctx)
            if (!f.exists()) return
            val a = JSONArray(f.readText())
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                items.add(ClipItem(o.getLong("id"), o.getInt("type"), o.getString("data"),
                    o.getString("mime"), o.getBoolean("pinned")))
            }
        } catch (e: Exception) { }
    }

    @Synchronized private fun save(ctx: Context) {
        try {
            val a = JSONArray()
            for (c in items) a.put(JSONObject().put("id", c.id).put("type", c.type)
                .put("data", c.data).put("mime", c.mime).put("pinned", c.pinned))
            jsonFile(ctx).writeText(a.toString())
        } catch (e: Exception) { }
    }

    private fun drop(ctx: Context, c: ClipItem) {
        items.remove(c)
        if (c.type == IMAGE) imageFile(ctx, c.data).delete()
    }

    private fun trim(ctx: Context) {
        while (items.count { !it.pinned } > MAX) drop(ctx, items.last { !it.pinned })
    }

    /** المثبّتة أولاً ثم الأحدث */
    @Synchronized fun all(ctx: Context): List<ClipItem> {
        ensure(ctx)
        return items.filter { it.pinned } + items.filter { !it.pinned }
    }

    @Synchronized fun addText(ctx: Context, t: String) {
        ensure(ctx)
        if (t.length > 100_000) return
        val old = items.firstOrNull { it.type == TEXT && it.data == t }
        if (old != null) items.remove(old)
        items.add(0, ClipItem(System.currentTimeMillis(), TEXT, t, "text/plain", old?.pinned ?: false))
        trim(ctx); save(ctx)
    }

    /** ينسخ الصورة لمجلد التطبيق (لأن رابط الحافظة مؤقت). يرجع true إذا نجح. */
    fun addImage(ctx: Context, uri: Uri, mime: String): Boolean {
        return try {
            val ext = when {
                mime.contains("png") -> "png"
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                mime.contains("gif") -> "gif"
                mime.contains("webp") -> "webp"
                else -> "img"
            }
            val dir = File(ctx.filesDir, "clips").apply { mkdirs() }
            val name = "c_${System.currentTimeMillis()}.$ext"
            val f = File(dir, name)
            ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                ?: return false
            if (f.length() == 0L || f.length() > MAX_IMG_BYTES) { f.delete(); return false }
            synchronized(this) {
                ensure(ctx)
                items.add(0, ClipItem(System.currentTimeMillis(), IMAGE, name, mime, false))
                trim(ctx); save(ctx)
            }
            true
        } catch (e: Exception) { false }
    }

    @Synchronized fun delete(ctx: Context, id: Long) {
        ensure(ctx)
        items.firstOrNull { it.id == id }?.let { drop(ctx, it) }
        save(ctx)
    }

    @Synchronized fun togglePin(ctx: Context, id: Long) {
        ensure(ctx)
        items.firstOrNull { it.id == id }?.let { it.pinned = !it.pinned }
        save(ctx)
    }

    /** يمسح كل شي ما عدا المثبّت */
    @Synchronized fun clearUnpinned(ctx: Context) {
        ensure(ctx)
        items.filter { !it.pinned }.forEach { drop(ctx, it) }
        save(ctx)
    }
}
