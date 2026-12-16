package com.lightkb.keyboard

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var updBtn: TextView
    private var statusMsg = ""
    private var pending: Updater.Info? = null
    private var busy = false

    private var kv: KeyboardView? = null
    private var scroll: ScrollView? = null
    private var previewMode = 0          // 0 حروف، 1 رموز، 2 إيموجي (اختيار المستخدم بالمعاينة)
    private var previewShown = true

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        buildUi()
        if (intent.getBooleanExtra("check", false)) onUpdateClick()
    }

    /** يبني الصفحة كاملة (تُعاد عند تغيير الثيم حتى تتغير ألوان الصفحة نفسها). يحافظ على موضع التمرير. */
    private fun buildUi() {
        val keepY = scroll?.scrollY ?: 0
        if (::status.isInitialized) statusMsg = status.text.toString()
        val c = Colors(this)
        val list = ListUi(this, c, false)
        val pad = dp(16)

        // ---- المعاينة الحية: الكيبورد الحقيقي، ثابتة بأعلى الصفحة ----
        val preview = KeyboardView(this, object : KeyboardView.Listener {
            override fun onText(s: String) {}
            override fun onDelete() {}
            override fun onEnter() {}
            override fun onGif() {}
            override fun onSettings() {}
            override fun onClipboard() {}
            override fun onPasteSuggestion(item: ClipItem) {}
            override fun onSuggestionClosed() {}
            override fun onPickWord(w: String) {}
            override fun onCursor(dir: Int) {}
            override fun onSearchQuery(q: String) {}
            override fun onSearchSubmit(kind: Int, q: String) {}
            override fun onSearchClosed(kind: Int) {}
        })
        preview.mode = previewMode
        preview.rebuild()
        kv = preview
        val previewBox = FrameLayout(this).apply {
            background = GradientDrawable().apply { setColor(c.card); cornerRadius = dp(14).toFloat() }
            clipToOutline = true
            addView(preview, FrameLayout.LayoutParams(MATCH, WRAP))
            visibility = if (previewShown) View.VISIBLE else View.GONE
        }

        val modeBar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        fun chip(label: String, m: Int) = TextView(this).apply {
            text = label; textSize = 13f; gravity = Gravity.CENTER
            setTextColor(if (previewMode == m) 0xFFFFFFFF.toInt() else c.ui)
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = GradientDrawable().apply {
                setColor(if (previewMode == m) c.accent else c.card); cornerRadius = dp(14).toFloat()
            }
            setOnClickListener { previewMode = m; buildUi() }
        }
        modeBar.addView(TextView(this).apply {
            text = "المعاينة"; textSize = 20f; setTextColor(c.ui); typeface = Typeface.DEFAULT_BOLD
        }, LinearLayout.LayoutParams(0, WRAP, 1f))
        if (previewShown) {
            modeBar.addView(chip("حروف", 0)); modeBar.addView(space())
            modeBar.addView(chip("رموز", 1)); modeBar.addView(space())
            modeBar.addView(chip("إيموجي", 2)); modeBar.addView(space())
        }
        modeBar.addView(TextView(this).apply {
            text = if (previewShown) "▲" else "▼"; textSize = 16f; setTextColor(c.accent)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener { previewShown = !previewShown; buildUi() }
        })

        // ---- محتوى الصفحة (يتمرّر) ----
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(pad, 0, pad, pad * 2)
        }

        // التفعيل
        content.addView(list.header("التفعيل"))
        val act = list.card()
        list.add(act, list.row("تفعيل الكيبورد", "افتح إعدادات لوحات المفاتيح وفعّله", list.chevron()) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }.view)
        list.add(act, list.row("اختيار الكيبورد", "اجعله لوحة المفاتيح الحالية", list.chevron()) {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }.view)
        content.addView(act)

        // كل الإعدادات
        content.addView(SettingsPage(
            this,
            onChange = { emoji -> kv?.let { it.mode = if (emoji) 2 else previewMode; it.rebuild() } },
            onRebuild = { buildUi() },
            onPickBg = { pickBackground() }
        ))

        // التحديث
        content.addView(list.header("التحديث"))
        val upd = list.card()
        val ur = list.row("التحقق من التحديث", "الإصدار الحالي: ${BuildConfig.VERSION_NAME}", list.chevron()) {
            onUpdateClick()
        }
        updBtn = ur.title
        if (pending != null) updBtn.text = "⬇️ تحميل وتثبيت"
        list.add(upd, ur.view)
        content.addView(upd)
        status = TextView(this).apply {
            textSize = 13f; setTextColor(c.sub); setPadding(dp(8), dp(8), dp(8), 0)
            text = statusMsg
        }
        content.addView(status)

        // تجربة الكيبورد
        content.addView(list.header("جرّب الكيبورد"))
        val test = list.card()
        test.addView(EditText(this).apply {
            hint = "جرّب الكيبورد هنا"
            setTextColor(c.ui); setHintTextColor(c.sub)
            background = null
            setPadding(dp(16), dp(14), dp(16), dp(14))
        })
        content.addView(test)

        val sv = ScrollView(this).apply { addView(content) }
        scroll = sv
        sv.post { sv.scrollTo(0, keepY) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(c.page)
            setPadding(0, pad * 2, 0, 0)
        }
        root.addView(modeBar, LinearLayout.LayoutParams(MATCH, WRAP).apply {
            marginStart = pad; marginEnd = pad; bottomMargin = dp(8)
        })
        root.addView(previewBox, LinearLayout.LayoutParams(MATCH, WRAP).apply {
            marginStart = pad; marginEnd = pad
        })
        root.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f))
        setContentView(root)
    }

    private fun space() = View(this).apply { layoutParams = LinearLayout.LayoutParams(dp(6), 1) }

    // ---- صورة الخلفية ----
    private fun pickBackground() {
        try {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQ_BG)
        } catch (e: Exception) {
            Toast.makeText(this, "ما لقيت تطبيق معرض صور", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (req != REQ_BG || res != RESULT_OK) return
        val uri = data?.data ?: return
        Thread {
            val ok = BgImage.save(this, uri)
            ui.post {
                if (ok) buildUi() else Toast.makeText(this, "تعذر استخدام هذه الصورة", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    companion object { private const val REQ_BG = 7 }

    private fun onUpdateClick() {
        if (busy) return
        val p = pending
        if (p == null) check() else downloadAndInstall(p)
    }

    private fun check() {
        if (BuildConfig.GITHUB_REPO.isEmpty()) {
            status.text = "التحديث يشتغل بس من نسخة مبنية بـ GitHub Actions"
            return
        }
        busy = true
        status.text = "جاري التحقق…"
        Thread {
            try {
                val info = Updater.check()
                ui.post {
                    busy = false
                    if (info == null) status.text = "عندك آخر إصدار ✅"
                    else {
                        pending = info
                        status.text = "يوجد إصدار جديد (${info.tag})\n${info.notes}"
                        updBtn.text = "⬇️ تحميل وتثبيت"
                    }
                }
            } catch (e: Exception) {
                ui.post { busy = false; status.text = "تعذر التحقق: تأكد من الإنترنت وإن المستودع Public" }
            }
        }.start()
    }

    private fun downloadAndInstall(p: Updater.Info) {
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            status.text = "فعّل خيار (السماح من هذا المصدر) ثم ارجع واضغط مرة ثانية"
            startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
            return
        }
        busy = true
        status.text = "جاري التحميل…"
        Thread {
            try {
                val f = Updater.download(this, p.url) { pc -> ui.post { status.text = "جاري التحميل… $pc%" } }
                ui.post {
                    busy = false
                    status.text = "جاري التثبيت…"
                    Updater.install(this, f)
                }
            } catch (e: Exception) {
                ui.post { busy = false; status.text = "فشل التحميل، جرّب مرة ثانية" }
            }
        }.start()
    }
}
