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
    private var page = SettingsPage.MAIN
    private var mainY = 0
    private var imeState = false to false   // (مفعّل، مختار)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        CrashLog.install(this)
        val check = intent.getBooleanExtra("check", false)
        page = b?.getInt("page") ?: if (check) SettingsPage.GENERAL else SettingsPage.MAIN
        buildUi()
        if (check && b == null) onUpdateClick()
        UpdateJob.schedule(this)
        // أندرويد 13+ يحتاج موافقة على الإشعارات، ولقطات الشاشة تحتاج إذن الصور (نطلبهم بنافذة وحدة)
        if (b == null) {
            val need = ArrayList<String>()
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0)
                need += "android.permission.POST_NOTIFICATIONS"
            if (Prefs.clipScreenshots(this) && !ScreenshotWatcher.hasPermission(this)) need += ScreenshotWatcher.permission()
            if (need.isNotEmpty() && Build.VERSION.SDK_INT >= 23) requestPermissions(need.toTypedArray(), 8)
        }
        if (b == null && intent.getBooleanExtra("request_mic", false) &&
            checkSelfPermission("android.permission.RECORD_AUDIO") != 0) {
            requestPermissions(arrayOf("android.permission.RECORD_AUDIO"), 9)
        }
        if (b == null && intent.getBooleanExtra("pick_sticker", false)) pickSticker()
    }

    /** يطلب إذن الصور حتى تنحفظ لقطات الشاشة بالحافظة (يُستدعى من الإعدادات) */
    fun askContactsPermission() {
        if (Build.VERSION.SDK_INT >= 23 &&
            checkSelfPermission("android.permission.READ_CONTACTS") != 0)
            requestPermissions(arrayOf("android.permission.READ_CONTACTS"), 11)
    }

    fun askScreenshotPermission() {
        if (Build.VERSION.SDK_INT >= 23 && !ScreenshotWatcher.hasPermission(this))
            requestPermissions(arrayOf(ScreenshotWatcher.permission()), 10)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("page", page)
    }

    private fun go(target: Int) {
        if (page == SettingsPage.MAIN) mainY = scroll?.scrollY ?: 0
        page = target
        scroll = null
        previewMode = 0
        buildUi()
        if (target == SettingsPage.MAIN) scroll?.let { sv -> sv.post { sv.scrollTo(0, mainY) } }
    }

    private fun back() =
        go(if (page == SettingsPage.LANG_LIST) SettingsPage.LANGS else SettingsPage.MAIN)

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (page != SettingsPage.MAIN) back() else super.onBackPressed()
    }

    private fun isEnabled() = (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
        .enabledInputMethodList.any { it.packageName == packageName }

    private fun isSelected() = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        ?.startsWith("$packageName/") == true

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && page == SettingsPage.MAIN && imeState != (isEnabled() to isSelected())) buildUi()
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

        // التفعيل والاختيار: يظهرون دائماً بالصفحة الرئيسية، وتحت كل واحد حالته
        imeState = isEnabled() to isSelected()
        if (page == SettingsPage.MAIN) {
            content.addView(list.header("التفعيل"))
            val act = list.card()
            list.add(act, list.row("تفعيل الكيبورد", if (imeState.first) "مفعّل ✅" else "افتح إعدادات لوحات المفاتيح وفعّله", list.chevron()) {
                startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
            }.view)
            list.add(act, list.row("اختيار الكيبورد", if (imeState.second) "هو الكيبورد الحالي ✅" else "اجعله لوحة المفاتيح الحالية", list.chevron()) {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
            }.view)
            content.addView(act)
        }

        content.addView(SettingsPage(
            this,
            onChange = { emoji -> kv?.let { it.mode = if (emoji) 2 else previewMode; it.rebuild() } },
            onRebuild = { buildUi() },
            onPickBg = { pickBackground() },
            page = page,
            onOpen = { go(it) }
        ))

        if (page == SettingsPage.GENERAL) {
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
        }

        if (page == SettingsPage.MAIN) {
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
        }

        val sv = ScrollView(this).apply { addView(content) }
        scroll = sv
        sv.post { sv.scrollTo(0, keepY) }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(c.page)
            setPadding(0, pad * 2, 0, 0)
        }
        if (page != SettingsPage.MAIN) {
            root.addView(TextView(this).apply {
                text = "→  " + SettingsPage.titles[page]
                textSize = 20f; setTextColor(c.ui); typeface = Typeface.DEFAULT_BOLD
                setPadding(pad, 0, pad, dp(12))
                setOnClickListener { back() }
            }, LinearLayout.LayoutParams(MATCH, WRAP))
        } else {
            root.addView(TextView(this).apply {
                text = SettingsPage.titles[page]
                textSize = 24f; setTextColor(c.ui); typeface = Typeface.DEFAULT_BOLD
                setPadding(pad, 0, pad, dp(4))
            }, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        if (page == SettingsPage.LOOK || page == SettingsPage.SIZE || page == SettingsPage.KEYS) {
            root.addView(modeBar, LinearLayout.LayoutParams(MATCH, WRAP).apply {
                marginStart = pad; marginEnd = pad; bottomMargin = dp(8)
            })
            root.addView(previewBox, LinearLayout.LayoutParams(MATCH, WRAP).apply {
                marginStart = pad; marginEnd = pad
            })
        } else kv = null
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

    /** تصدير نسخة احتياطية ومشاركتها لأي مكان حفظ (الرسائل المحفوظة بالتلي مثلاً) */
    fun exportBackup() {
        try {
            val dir = java.io.File(cacheDir, "backup").apply { mkdirs() }
            val f = java.io.File(dir, "keyboard-backup.txt")
            f.writeText(Backup.export(this))
            val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.files", f)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "احفظ النسخة الاحتياطية"))
        } catch (e: Exception) {
            Toast.makeText(this, "تعذر تصدير النسخة", Toast.LENGTH_SHORT).show()
        }
    }

    fun importBackup() {
        try {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("*/*"), REQ_BACKUP)
        } catch (e: Exception) {
            Toast.makeText(this, "ما لقيت تطبيق ملفات", Toast.LENGTH_SHORT).show()
        }
    }

    private fun pickSticker() {
        try {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQ_STICKER)
        } catch (e: Exception) {
            Toast.makeText(this, "ما لقيت تطبيق معرض صور", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (res != RESULT_OK) return
        val uri = data?.data ?: return
        if (req == REQ_STICKER) {
            Thread {
                val ok = StickerStore.saveFromUri(this, uri)
                ui.post {
                    Toast.makeText(this,
                        if (ok) "انضاف الملصق ✓ ارجع للكيبورد وافتح الملصقات" else "تعذر استخدام هذه الصورة",
                        Toast.LENGTH_LONG).show()
                }
            }.start()
            return
        }
        if (req == REQ_BACKUP) {
            Thread {
                val n = try {
                    val text = contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
                    Backup.import(this, text)
                } catch (e: Exception) { -1 }
                ui.post {
                    if (n >= 0) {
                        buildUi()
                        Toast.makeText(this, "استرجعت النسخة ✓ ($n كلمة متعلمة)", Toast.LENGTH_LONG).show()
                    } else Toast.makeText(this, "هذا الملف مو نسخة احتياطية للكيبورد", Toast.LENGTH_LONG).show()
                }
            }.start()
            return
        }
        if (req != REQ_BG) return
        Thread {
            val ok = BgImage.save(this, uri)
            ui.post {
                if (ok) buildUi() else Toast.makeText(this, "تعذر استخدام هذه الصورة", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    companion object { private const val REQ_BG = 7; private const val REQ_STICKER = 10; private const val REQ_BACKUP = 12 }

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
