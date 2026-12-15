package com.lightkb.keyboard

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class SettingsActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var updBtn: Button
    private var pending: Updater.Info? = null
    private var busy = false

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val pad = dp(16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }
        fun btn(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }

        root.addView(TextView(this).apply { text = getString(R.string.app_name); textSize = 26f })
        section(root, "التفعيل")
        root.addView(btn("1) تفعيل الكيبورد") {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        })
        root.addView(btn("2) اختيار الكيبورد") {
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
        })
        // نفس لوحة المسنن اللي داخل الكيبورد (كود واحد)
        section(root, "إعدادات الكيبورد")
        root.addView(card(SizeSettingsView(this)))

        // ---- التحديث ----
        section(root, "التحديث")
        root.addView(TextView(this).apply {
            text = "الإصدار الحالي: ${BuildConfig.VERSION_NAME}"; textSize = 16f
            setPadding(0, 0, 0, dp(4))
        })
        updBtn = btn("🔄 التحقق من التحديث") { onUpdateClick() }
        status = TextView(this)
        root.addView(updBtn)
        root.addView(status)

        section(root, "جرّب الكيبورد")
        root.addView(EditText(this).apply { hint = "جرّب الكيبورد هنا" })
        setContentView(ScrollView(this).apply { addView(root) })

        if (intent.getBooleanExtra("check", false)) onUpdateClick()
    }

    private fun section(root: LinearLayout, title: String) {
        root.addView(TextView(this).apply {
            text = title; textSize = 14f; setTextColor(0xFF6B7280.toInt())
            setPadding(0, dp(20), 0, dp(6))
        })
    }

    private fun card(v: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            setColor(Colors(isNight()).bg); cornerRadius = dp(14).toFloat()
        }
        addView(v)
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
