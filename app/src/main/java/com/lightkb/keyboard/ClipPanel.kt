package com.lightkb.keyboard

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * لوحة الحافظة. شريط تبويبات: 📋 المنسوخات + قوائمك + ＋ قائمة جديدة.
 * اضغط ع أي عنصر ينلصق. ضغطة مطوّلة ع عنصر = نسخ/نقل لقائمة أو مسح.
 * ضغطة مطوّلة ع اسم قائمة = إعادة تسمية أو حذف.
 * 📌 تثبيت، ✕ حذف، 🗑 مسح الكل (بالمنسوخات فقط وما عدا المثبّت).
 */
class ClipPanel(
    ctx: Context,
    onBack: () -> Unit,
    private val onPaste: (ClipItem) -> Unit,
    /** يطلب من الخدمة تفتح كتابة نص (kind: 3 اسم قائمة، 4 ملاحظة) بقيمة أولية، وترجّع النص بالـ callback */
    private val onAskText: (Int, String, (String) -> Unit) -> Unit
) : LinearLayout(ctx) {

    private val c = Colors(ctx.isNight())
    private val ui = Handler(Looper.getMainLooper())
    private val list = LinearLayout(ctx).apply {
        orientation = VERTICAL
        setPadding(ctx.dp(8), ctx.dp(4), ctx.dp(8), ctx.dp(8))
    }
    private val tabs = LinearLayout(ctx).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(ctx.dp(6), 0, ctx.dp(6), 0)
    }
    private val title = TextView(ctx).apply { textSize = 16f; setTextColor(c.text); maxLines = 1; ellipsize = TextUtils.TruncateAt.END }
    private val clearBtn = chip("🗑", 18f) { ClipStore.clearUnpinned(context); refresh() }
    private val bannerTv = TextView(ctx).apply {
        setTextColor(c.accent); textSize = 13f; gravity = Gravity.CENTER; visibility = GONE
        setPadding(0, ctx.dp(3), 0, ctx.dp(3))
    }
    private val hideBanner = Runnable { bannerTv.visibility = GONE }

    private var cur = 0L              // القائمة المعروضة (0 = المنسوخات)
    private var stage = 0             // 0 عرض، 1 خيارات عنصر، 2 نسخ إلى، 3 نقل إلى، 4 خيارات قائمة، 5 تأكيد حذف قائمة
    private var mItem: ClipItem? = null
    private var mGroup: ClipGroup? = null

    init {
        orientation = VERTICAL
        setBackgroundColor(c.bg)
        val bar = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
        bar.addView(chip("ABC", 16f) { reset(); onBack() }, LayoutParams(WRAP, MATCH))
        bar.addView(title, LayoutParams(0, WRAP, 1f))
        bar.addView(clearBtn, LayoutParams(WRAP, MATCH))
        addView(bar, LayoutParams(MATCH, ctx.dp(44)))
        addView(HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabs)
        }, LayoutParams(MATCH, ctx.dp(38)))
        addView(bannerTv, LayoutParams(MATCH, WRAP))
        addView(ScrollView(ctx).apply { addView(list) }, LayoutParams(MATCH, 0, 1f))
    }

    private fun chip(t: String, size: Float, f: () -> Unit) = TextView(context).apply {
        text = t; textSize = size; gravity = Gravity.CENTER; setTextColor(c.text)
        setPadding(context.dp(16), 0, context.dp(16), 0)
        setOnClickListener { f() }
    }

    /** يرجّع اللوحة للعرض العادي (عند الخروج منها) */
    fun reset() { stage = 0; mItem = null; mGroup = null; banner(null) }

    /** رسالة صغيرة تحت التبويبات. auto = تختفي لحالها بعد ثانيتين تقريباً */
    fun banner(t: String?, auto: Boolean = false) {
        ui.removeCallbacks(hideBanner)
        if (t == null) { bannerTv.visibility = GONE; return }
        bannerTv.text = t; bannerTv.visibility = VISIBLE
        if (auto) ui.postDelayed(hideBanner, 2000)
    }

    fun refresh() {
        val groups = ClipStore.groups(context)
        if (cur != 0L && groups.none { it.id == cur }) cur = 0L
        title.text = if (cur == 0L) "📋 الحافظة" else "📁 " + groups.first { it.id == cur }.name
        clearBtn.visibility = if (cur == 0L && stage == 0) VISIBLE else GONE
        buildTabs(groups)
        list.removeAllViews()
        when (stage) {
            1 -> itemMenu()
            2, 3 -> destMenu(groups)
            4 -> groupMenu()
            5 -> groupDeleteConfirm()
            else -> showItems()
        }
    }

    // ---------- التبويبات ----------
    private fun tab(label: String, selected: Boolean, accent: Boolean, onClick: () -> Unit, onLong: (() -> Unit)?) =
        TextView(context).apply {
            text = label; textSize = 13f; gravity = Gravity.CENTER
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END; maxWidth = context.dp(150)
            setTextColor(if (accent) c.accent else c.text)
            setPadding(context.dp(12), 0, context.dp(12), 0)
            background = GradientDrawable().apply {
                setColor(if (selected) c.pressed else c.key); cornerRadius = context.dp(15).toFloat()
            }
            layoutParams = LayoutParams(WRAP, context.dp(30)).apply { marginEnd = context.dp(6) }
            setOnClickListener { onClick() }
            if (onLong != null) setOnLongClickListener { onLong(); true }
        }

    private fun buildTabs(groups: List<ClipGroup>) {
        tabs.removeAllViews()
        tabs.addView(tab("📋 المنسوخات", cur == 0L, false, { select(0L) }, null))
        for (g in groups) {
            tabs.addView(tab("📁 " + g.name, cur == g.id, false, { select(g.id) }, {
                mGroup = g; stage = 4; refresh()
            }))
        }
        tabs.addView(tab("＋ قائمة جديدة", false, true, { newGroup() }, null))
    }

    private fun select(id: Long) { cur = id; stage = 0; mItem = null; refresh() }

    private fun newGroup() {
        banner("اكتب اسم القائمة بالأسفل ثم اضغط ⏎")
        onAskText(3, "") { name ->
            cur = ClipStore.addGroup(context, name)
            stage = 0
            banner("تم إنشاء «$name»", true)
        }
    }

    // ---------- عرض العناصر ----------
    private fun showItems() {
        if (cur != 0L) {
            val gid = cur
            list.addView(btn("＋  ملاحظة جديدة", accent = true) {
                banner("اكتب الملاحظة بالأسفل ثم اضغط ⏎")
                onAskText(4, "") { text ->
                    ClipStore.addTextTo(context, gid, text)
                    banner("تمت إضافة الملاحظة", true)
                }
            })
        }
        val items = ClipStore.all(context, cur)
        if (items.isEmpty()) {
            list.addView(TextView(context).apply {
                text = if (cur == 0L) "الحافظة فاضية\nانسخ أي نص أو صورة وراح تظهر هنا"
                else "القائمة فاضية\nأضف ملاحظة، أو اضغط مطوّلاً ع أي منسوخ ← نسخ أو نقل إلى هذي القائمة"
                setTextColor(c.text); gravity = Gravity.CENTER; textSize = 14f
                setPadding(0, context.dp(30), 0, 0)
            })
            return
        }
        for (item in items) list.addView(row(item))
    }

    private fun small(t: String, alpha: Float, f: () -> Unit) = TextView(context).apply {
        text = t; textSize = 18f; gravity = Gravity.CENTER; this.alpha = alpha
        setTextColor(c.text)
        layoutParams = LayoutParams(context.dp(40), context.dp(40))
        setOnClickListener { f() }
    }

    private fun row(item: ClipItem): View {
        val ctx = context
        val r = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply { setColor(c.key); cornerRadius = ctx.dp(8).toFloat() }
            setPadding(ctx.dp(10), ctx.dp(6), ctx.dp(2), ctx.dp(6))
            layoutParams = LayoutParams(MATCH, WRAP).apply { bottomMargin = ctx.dp(6) }
            setOnClickListener { onPaste(item) }
            setOnLongClickListener { mItem = item; stage = 1; refresh(); true }   // خيارات العنصر
        }
        if (item.type == ClipStore.IMAGE) {
            val iv = ImageView(ctx).apply { scaleType = ImageView.ScaleType.FIT_START }
            try {
                val f = ClipStore.imageFile(ctx, item.data)
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.path, o)
                o.inSampleSize = maxOf(1, o.outWidth / ctx.dp(160))
                o.inJustDecodeBounds = false
                iv.setImageBitmap(BitmapFactory.decodeFile(f.path, o))
            } catch (e: Exception) { }
            r.addView(iv, LayoutParams(0, ctx.dp(80), 1f))
        } else {
            r.addView(TextView(ctx).apply {
                text = item.data; maxLines = 3; ellipsize = TextUtils.TruncateAt.END
                setTextColor(c.text); textSize = 14f
            }, LayoutParams(0, WRAP, 1f))
        }
        if (cur == 0L) r.addView(small("📌", if (item.pinned) 1f else 0.3f) {
            ClipStore.togglePin(ctx, item.id); refresh()
        })
        r.addView(small("✕", 0.8f) { ClipStore.delete(ctx, item.id); refresh() })
        return r
    }

    // ---------- القوائم المنبثقة (داخل اللوحة نفسها) ----------
    private fun header(t: String) = TextView(context).apply {
        text = t; textSize = 13f; setTextColor(c.sub); gravity = Gravity.CENTER
        maxLines = 3; ellipsize = TextUtils.TruncateAt.END
        setPadding(0, context.dp(4), 0, context.dp(8))
    }

    private fun btn(t: String, subtle: Boolean = false, accent: Boolean = false, f: () -> Unit) = TextView(context).apply {
        text = t; textSize = 15f; gravity = Gravity.CENTER
        setTextColor(if (accent) c.accent else if (subtle) c.sub else c.text)
        background = GradientDrawable().apply { setColor(c.key); cornerRadius = context.dp(8).toFloat() }
        layoutParams = LayoutParams(MATCH, context.dp(44)).apply { bottomMargin = context.dp(6) }
        setOnClickListener { f() }
    }

    private fun itemMenu() {
        val item = mItem ?: run { stage = 0; showItems(); return }
        val prev = if (item.type == ClipStore.IMAGE) "🖼 صورة" else item.data.replace('\n', ' ').take(70)
        list.addView(header(prev))
        if (item.type == ClipStore.TEXT) list.addView(btn("✏️  تعديل النص") {
            banner("عدّل النص بالأسفل ثم اضغط ⏎")
            onAskText(4, item.data) { text ->
                ClipStore.editText(context, item.id, text)
                stage = 0; mItem = null
                banner("تم الحفظ", true)
            }
        })
        list.addView(btn("📑  نسخ إلى قائمة") { stage = 2; refresh() })
        list.addView(btn("📂  نقل إلى قائمة") { stage = 3; refresh() })
        list.addView(btn("🗑  مسح") { ClipStore.delete(context, item.id); stage = 0; mItem = null; refresh() })
        list.addView(btn("رجوع", true) { stage = 0; mItem = null; refresh() })
    }

    private fun destMenu(groups: List<ClipGroup>) {
        val item = mItem ?: run { stage = 0; showItems(); return }
        val copy = stage == 2
        list.addView(header(if (copy) "نسخ إلى:" else "نقل إلى:"))
        if (item.group != 0L) list.addView(btn("📋  المنسوخات") { transfer(item, 0L, "المنسوخات", copy) })
        for (g in groups) if (g.id != item.group)
            list.addView(btn("📁  " + g.name) { transfer(item, g.id, g.name, copy) })
        list.addView(btn("＋  قائمة جديدة…") {
            banner("اكتب اسم القائمة بالأسفل ثم اضغط ⏎")
            onAskText(3, "") { name -> transfer(item, ClipStore.addGroup(context, name), name, copy) }
        })
        list.addView(btn("رجوع", true) { stage = 1; refresh() })
    }

    private fun transfer(item: ClipItem, gid: Long, gname: String, copy: Boolean) {
        if (copy) ClipStore.copyTo(context, item.id, gid) else ClipStore.moveTo(context, item.id, gid)
        stage = 0; mItem = null
        banner((if (copy) "تم النسخ إلى «" else "تم النقل إلى «") + gname + "»", true)
        refresh()
    }

    private fun groupMenu() {
        val g = mGroup ?: run { stage = 0; showItems(); return }
        list.addView(header("📁 " + g.name))
        list.addView(btn("✏️  إعادة تسمية") {
            banner("اكتب الاسم الجديد بالأسفل ثم اضغط ⏎")
            onAskText(3, g.name) { name ->
                ClipStore.renameGroup(context, g.id, name)
                stage = 0; mGroup = null
                banner("تمت إعادة التسمية", true)
            }
        })
        list.addView(btn("🗑  حذف القائمة") { stage = 5; refresh() })
        list.addView(btn("رجوع", true) { stage = 0; mGroup = null; refresh() })
    }

    private fun groupDeleteConfirm() {
        val g = mGroup ?: run { stage = 0; showItems(); return }
        val n = ClipStore.all(context, g.id).size
        list.addView(header("تحذف «${g.name}» مع كل ما بداخلها ($n عنصر)؟"))
        list.addView(btn("نعم، احذف") {
            ClipStore.deleteGroup(context, g.id)
            if (cur == g.id) cur = 0L
            stage = 0; mGroup = null; refresh()
        })
        list.addView(btn("إلغاء", true) { stage = 4; refresh() })
    }
}
