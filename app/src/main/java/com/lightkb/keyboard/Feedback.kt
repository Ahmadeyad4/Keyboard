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
    fun tap(v: View, code: Int = 0) {
        val c = v.context
        if (Prefs.vibrate(c)) buzz(c, Prefs.vibStrength(c))
        if (Prefs.sound(c)) click(c, code)
    }

    @Suppress("DEPRECATION")
    fun buzz(c: Context, level: Int) {
        try {
            val vb = vib ?: (c.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)
                ?.also { vib = it } ?: return
            if (!vb.hasVibrator()) return
            val ms = when (level) { 1 -> 8L; 3 -> 24L; else -> 14L }
            val amp = when (level) { 1 -> 70; 3 -> 255; else -> 150 }
            if (Build.VERSION.SDK_INT >= 26) vb.vibrate(VibrationEffect.createOneShot(ms, amp))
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
