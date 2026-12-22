package com.lightkb.keyboard

import android.content.Context

/**
 * أزرار شريط الأدوات العلوي. المستخدم يرتّبها ويخفيها ويظهرها من الإعدادات.
 * لإضافة أداة جديدة مستقبلاً (AI، ترجمة، صوت…): أضف Item هنا + ثابت كود بـ KeyboardView + معالجته بـ fire().
 */
object ToolbarItems {
    class Item(val id: String, val label: String, val name: String, val code: Int, val weight: Float, val defaultOn: Boolean)

    val all = listOf(
        Item("voice", "🎤", "الكتابة الصوتية", KeyboardView.VOICE, 1f, true),
        Item("translate", "ترجمة", "الترجمة", KeyboardView.TRANSLATE, 1.4f, true),
        Item("gif", "GIF", "GIF", KeyboardView.GIF, 1.2f, true),
        Item("sticker", "ملصقات", "الملصقات", KeyboardView.STICKER, 1.4f, true),
        Item("clip", "📋", "الحافظة", KeyboardView.CLIP, 1f, true),
        Item("edit", "تحرير", "تحرير النص", KeyboardView.EDIT, 1.2f, true),
        Item("emoji", "😊", "الإيموجي", KeyboardView.EMOJI, 1f, false),
        Item("review", "✓", "مراجعة قبل الإرسال", KeyboardView.REVIEW, 1f, true),
        Item("settings", "⚙", "الإعدادات", KeyboardView.SETTINGS, 1f, true)
    )

    private fun saved(c: Context, k: String): List<String>? =
        Prefs.sp(c).getString(k, null)?.split(',')?.filter { it.isNotEmpty() }

    /** كل الأدوات بالترتيب المحفوظ (الأدوات الجديدة تنضاف بالآخر) */
    fun order(c: Context): List<Item> {
        val ids = saved(c, "tb_order") ?: emptyList()
        val byId = all.associateBy { it.id }
        val out = ArrayList<Item>()
        for (id in ids) byId[id]?.let { if (it !in out) out += it }
        for (it in all) if (it !in out) out += it
        return out
    }

    private fun hidden(c: Context): Set<String> =
        saved(c, "tb_hidden")?.toSet() ?: all.filter { !it.defaultOn }.map { it.id }.toSet()

    fun isOn(c: Context, id: String) = id !in hidden(c)

    fun setOn(c: Context, id: String, on: Boolean) {
        val h = hidden(c).toMutableSet()
        if (on) h.remove(id) else h.add(id)
        Prefs.sp(c).edit().putString("tb_hidden", h.joinToString(",")).apply()
    }

    /** يحرّك أداة خطوة وحدة: dir = -1 للأعلى (يمين) أو +1 للأسفل (يسار) */
    fun move(c: Context, id: String, dir: Int) {
        val l = order(c).map { it.id }.toMutableList()
        val i = l.indexOf(id)
        val j = i + dir
        if (i < 0 || j < 0 || j >= l.size) return
        l[i] = l[j].also { l[j] = l[i] }
        Prefs.sp(c).edit().putString("tb_order", l.joinToString(",")).apply()
    }

    /** يسحب أداة لمكان أداة ثانية (للسحب المباشر بالشريط): الأداة تاخذ مكان الهدف والباقي يتزحزح */
    fun moveTo(c: Context, id: String, targetId: String) {
        val l = order(c).map { it.id }.toMutableList()
        val i = l.indexOf(id); val j = l.indexOf(targetId)
        if (i < 0 || j < 0 || i == j) return
        l.removeAt(i)
        l.add(j, id)
        Prefs.sp(c).edit().putString("tb_order", l.joinToString(",")).apply()
    }

    /** الأدوات الظاهرة فعلاً بالشريط */
    fun visible(c: Context): List<Item> = order(c).filter { isOn(c, it.id) }
}
