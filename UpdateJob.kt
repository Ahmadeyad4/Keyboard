package com.lightkb.keyboard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build

/** يفحص التحديثات بالخلفية كل 6 ساعات تقريباً، ويطلع إشعار مرة وحدة لكل إصدار */
class UpdateJob : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        Thread {
            try {
                Updater.check()?.let { notifyUpdate(it) }
            } catch (e: Exception) {
                // ماكو إنترنت أو GitHub ما رد: نعيد بالموعد الجاي
            }
            jobFinished(params, false)
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters) = false

    private fun notifyUpdate(info: Updater.Info) {
        val nm = getSystemService(NotificationManager::class.java)
        // إذا الإشعارات مقفلة لا نسجله، حتى يطلع بعد ما تنفتح
        if (!nm.areNotificationsEnabled() || Prefs.sp(this).getInt("notified", 0) >= info.code) return
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "التحديثات", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, SettingsActivity::class.java)
                .putExtra("check", true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        @Suppress("DEPRECATION")
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        nm.notify(1, b.setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("اكو تحديث جديد ${info.tag}")
            .setContentText("دوس هنا حتى تحمله وتثبته")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
        Prefs.sp(this).edit().putInt("notified", info.code).apply()
    }

    companion object {
        private const val CHANNEL = "updates"
        private const val JOB_ID = 100

        fun schedule(c: Context) {
            if (BuildConfig.GITHUB_REPO.isEmpty()) return
            // فشل جدولة الفحص لازم ما يوقّع الكيبورد أبداً
            try {
                val js = c.getSystemService(JobScheduler::class.java)
                if (js.getPendingJob(JOB_ID) != null) return
                js.schedule(JobInfo.Builder(JOB_ID, ComponentName(c, UpdateJob::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setPeriodic(6 * 60 * 60 * 1000L)
                    .build())
            } catch (e: Exception) {
                android.util.Log.w("UpdateJob", "schedule failed", e)
            }
        }
    }
}
