package com.lightkb.keyboard

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class SettingsActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var updBtn: TextView
    private var pending: Updater.Info? = null
    private var busy = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val c = Colors(isNight())
        val list = ListUi(this, c, false)
        val pad = dp(16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(pad, pad * 2, pad, pad * 2)
            setBackgroundColor(c.page)
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.app_name); textSize = 26f; setTextColor(c.text)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(8), 0, dp(8), 0)
        })

        // ---- التفعيل ----
        root.addView(list.header("التفعيل"))
        val act = list.card()
        list.add(act, list.row("تفعيل الكيبورد", "افتح إعدادات لوحات المفاتيح وفعّله", list.chevron()) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }.view)
        list.add(act, list.row("اختيار الكيبورد", "اجعله لوحة المفاتيح الحالية", list.chevron()) {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        }.view)
        root.addView(act)

        // ---- الإعدادات: نفس الكود اللي بلوحة المسنن داخل الكيبورد ----
        root.addView(SizeSettingsView(this))

        // ---- التحديث ----
        root.addView(list.header("التحديث"))
        val upd = list.card()
        val ur = list.row("التحقق من التحديث", "الإصدار الحالي: ${BuildConfig.VERSION_NAME}", list.chevron()) {
            onUpdateClick()
        }
        updBtn = ur.title
        list.add(upd, ur.view)
        root.addView(upd)
        status = TextView(this).apply {
            textSize = 13f; setTextColor(c.sub); setPadding(dp(8), dp(8), dp(8), 0)
        }
        root.addView(status)

        // ---- تجربة الكيبورد ----
        root.addView(list.header("جرّب الكيبورد"))
        val test = list.card()
        test.addView(EditText(this).apply {
            hint = "جرّب الكيبورد هنا"
            setTextColor(c.text); setHintTextColor(c.sub)
            background = null
            setPadding(dp(16), dp(14), dp(16), dp(14))
        })
        root.addView(test)

        setContentView(ScrollView(this).apply {
            setBackgroundColor(c.page)
            addView(root)
        })

        if (intent.getBooleanExtra("check", false)) onUpdateClick()
    }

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
