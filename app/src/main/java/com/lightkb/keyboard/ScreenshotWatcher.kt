package com.lightkb.keyboard

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore

/**
 * يراقب لقطات الشاشة الجديدة ويحفظها تلقائياً بالحافظة (حتى تلصقها/ترسلها من الحافظة).
 * يحتاج إذن الصور (يُطلب من صفحة إعدادات التطبيق). يشتغل بس إذا الخيار مفعّل.
 * ما يلمس الصور القديمة: يبدأ من آخر صورة موجودة وقت التشغيل.
 */
class ScreenshotWatcher(
    private val ctx: Context,
    private val onAdded: (ClipItem) -> Unit
) {
    private val ui = Handler(Looper.getMainLooper())
    private var lastId = -1L
    private var retries = 0
    private var registered = false
    private val uriBase = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    private val check = Runnable { scan() }
    private val obs = object : ContentObserver(ui) {
        override fun onChange(selfChange: Boolean) {
            ui.removeCallbacks(check)
            ui.postDelayed(check, 700)      // ننتظر السيستم يخلّص كتابة الملف
        }
    }

    companion object {
        fun permission() =
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES
            else Manifest.permission.READ_EXTERNAL_STORAGE

        fun hasPermission(c: Context) =
            c.checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED
    }

    fun start() {
        if (registered) return
        try {
            ctx.contentResolver.registerContentObserver(uriBase, true, obs)
            registered = true
        } catch (e: Throwable) { return }
        Thread { lastId = newestId() }.start()
    }

    fun stop() {
        ui.removeCallbacks(check)
        if (registered) try { ctx.contentResolver.unregisterContentObserver(obs) } catch (e: Throwable) { }
        registered = false
    }

    private fun enabled() = Prefs.clipScreenshots(ctx) && Prefs.clipSaveImages(ctx) && hasPermission(ctx)

    private fun newestId(): Long = try {
        ctx.contentResolver.query(uriBase, arrayOf(MediaStore.Images.Media._ID), null, null,
            MediaStore.Images.Media._ID + " DESC")?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L
    } catch (e: Throwable) { 0L }

    private fun scan() {
        if (!enabled()) return
        Thread {
            try {
                val cols = ArrayList<String>().apply {
                    add(MediaStore.Images.Media._ID); add(MediaStore.Images.Media.DISPLAY_NAME)
                    add(MediaStore.Images.Media.MIME_TYPE); add(MediaStore.Images.Media.DATE_ADDED)
                    add(MediaStore.Images.Media.DATA)
                    if (Build.VERSION.SDK_INT >= 29) add(MediaStore.Images.Media.RELATIVE_PATH)
                }
                val now = System.currentTimeMillis() / 1000
                var failed = false
                var maxSeen = lastId
                val found = ArrayList<Triple<Long, String, Long>>()   // id, mime, dateAdded
                ctx.contentResolver.query(uriBase, cols.toTypedArray(), null, null,
                    MediaStore.Images.Media._ID + " DESC")?.use { cur ->
                    var n = 0
                    while (cur.moveToNext() && n < 5) {
                        n++
                        val id = cur.getLong(0)
                        if (id <= lastId) break
                        maxSeen = maxOf(maxSeen, id)
                        val hay = (0 until cur.columnCount).filter { it == 1 || it >= 4 }
                            .joinToString("|") { cur.getString(it) ?: "" }.lowercase()
                        val isShot = hay.contains("screenshot") || hay.contains("screen_shot") ||
                                hay.contains("screen shot") || hay.contains("لقطة") || hay.contains("لقطات")
                        val fresh = now - cur.getLong(3) < 90
                        if (isShot && fresh) found += Triple(id, cur.getString(2) ?: "image/png", 0L)
                    }
                }
                for ((id, mime, _) in found.reversed()) {
                    val item = ClipStore.addImage(ctx, ContentUris.withAppendedId(uriBase, id), mime)
                    if (item != null) ui.post { onAdded(item) } else failed = true
                }
                if (failed && retries < 3) {
                    // الملف يمكن لسا قيد الكتابة: نعيد المحاولة بعد شوي بدون ما نعتبره منتهي
                    retries++
                    ui.postDelayed(check, 1500)
                } else {
                    retries = 0
                    lastId = maxSeen
                }
            } catch (e: Throwable) { }
        }.start()
    }
}
