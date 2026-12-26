package com.lightkb.keyboard

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.View

/** اهتزاز وصوت الضغط حسب إعدادات المستخدم. */
object Feedback {
    private var vib: Vibrator? = null
    private var am: AudioManager? = null

    /** ضغطة مفتاح: اهتزاز و/أو صوت (حسب الإعدادات). code = رمز المفتاح لاختيار نوع الصوت */
    // قيم الإعدادات تنحفظ ثانيتين حتى ما تنقرأ من جديد مع كل ضغطة أثناء الكتابة السريعة
    private var cacheAt = 0L
    private var vibOn = true
    private var vibLevel = 2
    private var soundOn = false

    private var lastBuzzAt = 0L
    private val effects = HashMap<Int, VibrationEffect>()

    fun tap(v: View, code: Int = 0) {
        val c = v.context
        val now = System.currentTimeMillis()
        if (now - cacheAt > 2000) {
            cacheAt = now
            vibOn = Prefs.vibrate(c); vibLevel = Prefs.vibStrength(c); soundOn = Prefs.sound(c)
        }
        if (vibOn) buzz(c, vibLevel)
        if (soundOn) click(c, code)
    }

    @Suppress("DEPRECATION")
    fun buzz(c: Context, level: Int) {
        try {
            val vb = vib ?: (c.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
                ?.also { vib = it } ?: return
            if (!vb.hasVibrator()) return
            // الكتابة السريعة: اهتزاز كل 35ms يكفي، حتى ما نضغط خدمة الاهتزاز بكل حرف
            val now = System.currentTimeMillis()
            if (now - lastBuzzAt < 35) return
            lastBuzzAt = now
            val ms = when (level) { 1 -> 8L; 3 -> 24L; else -> 14L }
            val amp = when (level) { 1 -> 70; 3 -> 255; else -> 150 }
            if (Build.VERSION.SDK_INT >= 26)
                vb.vibrate(effects.getOrPut(level) { VibrationEffect.createOneShot(ms, amp) })
            else vb.vibrate(ms)
        } catch (e: Exception) { }
    }

    /** صوت نقر من أصوات النظام (يحترم إعداد «أصوات اللمس» بالجهاز) */
    fun click(c: Context, code: Int) {
        try {
            val a = am ?: (c.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
                ?.also { am = it } ?: return
            val fx = when (code) {
                KeyboardView.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                KeyboardView.DEL -> AudioManager.FX_KEYPRESS_DELETE
                KeyboardView.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                else -> AudioManager.FX_KEYPRESS_STANDARD
            }
            a.playSoundEffect(fx, Prefs.soundVol(c) / 100f)
        } catch (e: Exception) { }
    }
}
