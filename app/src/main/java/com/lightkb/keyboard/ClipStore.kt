package com.lightkb.keyboard

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** group = 0 يعني القائمة الرئيسية (المنسوخات)، وغير ذلك رقم قائمة أنشأها المستخدم */
class ClipItem(
    val id: Long, val type: Int, var data: String, val mime: String,
    var pinned: Boolean, var group: Long = 0L
)

class ClipGroup(val id: Long, var name: String)

/** سجل الحافظة: نصوص وصور + قوائم مخصصة. محفوظ محلياً بالجهاز فقط (ما يطلع منه شي للإنترنت). */
object ClipStore {
    const val TEXT = 0
    const val IMAGE = 1
    private const val MAX = 40                 // أقصى عدد عناصر غير مثبّتة بقائمة المنسوخات (القوائم المخصصة بلا حد)
    private const val MAX_IMG_BYTES = 15L * 1024 * 1024

    private val items = ArrayList<ClipItem>()  // الأحدث أولاً
    private val groups = ArrayList<ClipGroup>()
    private var loaded = false
    private var lastId = 0L

    private fun jsonFile(ctx: Context) = File(ctx.filesDir, "clips.json")
    private fun groupsFile(ctx: Context) = File(ctx.filesDir, "clipgroups.json")
    fun imageFile(ctx: Context, name: String) = File(File(ctx.filesDir, "clips"), name)

    private fun nextId(): Long {
        val n = maxOf(System.currentTimeMillis(), lastId + 1)
        lastId = n
        return n
    }

    @Synchronized private fun ensure(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val f = jsonFile(ctx)
            if (f.exists()) {
                val a = JSONArray(f.readText())
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    items.add(ClipItem(o.getLong("id"), o.getInt("type"), o.getString("data"),
                        o.getString("mime"), o.getBoolean("pinned"), o.optLong("group", 0L)))
                }
            }
        } catch (e: Exception) { }
        try {
            val g = groupsFile(ctx)
            if (g.exists()) {
                val a = JSONArray(g.readText())
                for (i in 0 until a.length()) {
                    val o = a.getJSONObject(i)
                    groups.add(ClipGroup(o.getLong("id"), o.getString("name")))
                }
            }
        } catch (e: Exception) { }
        lastId = maxOf(items.maxOfOrNull { it.id } ?: 0L, groups.maxOfOrNull { it.id } ?: 0L)
    }

    private val saveExec = java.util.concurrent.Executors.newSingleThreadExecutor()

    @Synchronized private fun save(ctx: Context) {
        // الكتابة على القرص بالخلفية حتى ما تعلّق الكتابة/فتح الكيبورد على الأجهزة الضعيفة
        try {
            val a = JSONArray()
            for (c in items) a.put(JSONObject().put("id", c.id).put("type", c.type)
                .put("data", c.data).put("mime", c.mime).put("pinned", c.pinned).put("group", c.group))
            val g = JSONArray()
            for (x in groups) g.put(JSONObject().put("id", x.id).put("name", x.name))
            val itemsTxt = a.toString(); val groupsTxt = g.toString()
            val jf = jsonFile(ctx); val gf = groupsFile(ctx)
            saveExec.execute {
                try { jf.writeText(itemsTxt); gf.writeText(groupsTxt) } catch (e: Exception) { }
            }
        } catch (e: Exception) { }
    }

    private fun drop(ctx: Context, c: ClipItem) {
        items.remove(c)
        if (c.type == IMAGE) imageFile(ctx, c.data).delete()
    }

    /** يحذف المنسوخات القديمة حسب مدة الاحتفاظ (المثبّتة والقوائم المخصصة ما تنحذف) */
    private fun pruneExpired(ctx: Context) {
        val days = when (Prefs.clipRetention(ctx)) { 1 -> 1L; 2 -> 7L; 3 -> 30L; else -> 0L }
        if (days == 0L) return
        val cutoff = System.currentTimeMillis() - days * 24 * 60 * 60 * 1000
        val expired = items.filter { it.group == 0L && !it.pinned && it.id < cutoff }
        if (expired.isNotEmpty()) { expired.forEach { drop(ctx, it) }; save(ctx) }
    }

    private fun trim(ctx: Context) {
        while (items.count { it.group == 0L && !it.pinned } > MAX)
            drop(ctx, items.last { it.group == 0L && !it.pinned })
    }

    /** عناصر قائمة معينة (0 = المنسوخات: المثبّتة أولاً ثم الأحدث) */
    @Synchronized fun all(ctx: Context, group: Long = 0L): List<ClipItem> {
        ensure(ctx); pruneExpired(ctx)
        val l = items.filter { it.group == group }
        return if (group == 0L) l.filter { it.pinned } + l.filter { !it.pinned } else l
    }

    @Synchronized fun groups(ctx: Context): List<ClipGroup> {
        ensure(ctx)
        return groups.toList()
    }

    @Synchronized fun addText(ctx: Context, t: String) {
        ensure(ctx)
        if (t.length > 100_000) return
        val old = items.firstOrNull { it.group == 0L && it.type == TEXT && it.data == t }
        // نسخ شي موجود أصلاً: يصعد ليفوك المنسوخات إذا الخيار مفعّل، وإذا مطفي يبقى بمكانه
        if (old != null && !Prefs.clipBumpTop(ctx)) return
        if (old != null) items.remove(old)
        items.add(0, ClipItem(nextId(), TEXT, t, "text/plain", old?.pinned ?: false))
        trim(ctx); save(ctx)
    }

    /** يضيف ملاحظة/نص لقائمة معينة */
    @Synchronized fun addTextTo(ctx: Context, group: Long, t: String) {
        ensure(ctx)
        val s = t.trim()
        if (s.isEmpty() || s.length > 100_000) return
        items.removeAll { it.group == group && it.type == TEXT && it.data == s }
        items.add(0, ClipItem(nextId(), TEXT, s, "text/plain", false, group))
        if (group == 0L) trim(ctx)
        save(ctx)
    }

    /** يعدّل نص عنصر موجود */
    @Synchronized fun editText(ctx: Context, id: Long, t: String) {
        ensure(ctx)
        val s = t.trim()
        if (s.isEmpty()) return
        items.firstOrNull { it.id == id && it.type == TEXT }?.data = s
        save(ctx)
    }

    /** ينسخ الصورة لمجلد التطبيق (لأن رابط الحافظة مؤقت). يرجع العنصر إذا نجح. */
    fun addImage(ctx: Context, uri: Uri, mime: String): ClipItem? {
        if (!Prefs.clipSaveImages(ctx)) return null
        return try {
            val ext = extFor(mime)
            val dir = File(ctx.filesDir, "clips").apply { mkdirs() }
            val name = "c_${System.currentTimeMillis()}.$ext"
            val f = File(dir, name)
            ctx.contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
                ?: return null
            if (f.length() == 0L || f.length() > MAX_IMG_BYTES) { f.delete(); return null }
            synchronized(this) {
                ensure(ctx)
                val item = ClipItem(nextId(), IMAGE, name, mime, false)
                items.add(0, item)
                trim(ctx); save(ctx)
                item
            }
        } catch (e: Exception) { null }
    }

    private fun extFor(mime: String) = when {
        mime.contains("png") -> "png"
        mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
        mime.contains("gif") -> "gif"
        mime.contains("webp") -> "webp"
        else -> "img"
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

    /** يمسح كل شي ما عدا المثبّت، وما يلمس القوائم المخصصة */
    @Synchronized fun clearUnpinned(ctx: Context) {
        ensure(ctx)
        items.filter { it.group == 0L && !it.pinned }.forEach { drop(ctx, it) }
        save(ctx)
    }

    // ---------- القوائم ----------
    @Synchronized fun addGroup(ctx: Context, name: String): Long {
        ensure(ctx)
        val g = ClipGroup(nextId(), name.trim().take(30))
        groups.add(g)
        save(ctx)
        return g.id
    }

    @Synchronized fun renameGroup(ctx: Context, id: Long, name: String) {
        ensure(ctx)
        groups.firstOrNull { it.id == id }?.name = name.trim().take(30)
        save(ctx)
    }

    /** يحذف القائمة مع كل ما بداخلها */
    @Synchronized fun deleteGroup(ctx: Context, id: Long) {
        ensure(ctx)
        items.filter { it.group == id }.forEach { drop(ctx, it) }
        groups.removeAll { it.id == id }
        save(ctx)
    }

    /** ينسخ العنصر لقائمة ثانية (الأصل يبقى). الصور تنتسخ كملف مستقل. */
    @Synchronized fun copyTo(ctx: Context, id: Long, group: Long) {
        ensure(ctx)
        val src = items.firstOrNull { it.id == id } ?: return
        if (src.group == group) return
        if (src.type == TEXT) {
            items.removeAll { it.group == group && it.type == TEXT && it.data == src.data }
            items.add(0, ClipItem(nextId(), TEXT, src.data, src.mime, false, group))
        } else {
            try {
                val name = "c_${System.currentTimeMillis()}_${items.size}.${extFor(src.mime)}"
                imageFile(ctx, src.data).copyTo(imageFile(ctx, name), true)
                items.add(0, ClipItem(nextId(), IMAGE, name, src.mime, false, group))
            } catch (e: Exception) { return }
        }
        if (group == 0L) trim(ctx)
        save(ctx)
    }

    /** ينقل العنصر لقائمة ثانية (يطلع من الحالية) */
    @Synchronized fun moveTo(ctx: Context, id: Long, group: Long) {
        ensure(ctx)
        val m = items.firstOrNull { x -> x.id == id } ?: return
        if (m.group == group) return
        items.remove(m)
        m.group = group
        m.pinned = false
        items.add(0, m)
        if (group == 0L) trim(ctx)
        save(ctx)
    }
}
