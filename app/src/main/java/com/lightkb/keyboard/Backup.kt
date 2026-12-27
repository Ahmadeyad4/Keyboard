package com.lightkb.keyboard

import android.content.Context
import java.io.File

/**
 * نسخة احتياطية بملف نصي واحد: الإعدادات + الكلمات المتعلمة + العبارات + الإيميلات.
 * المستخدم يدز الملف لأي مكان حفظ (مثل الرسائل المحفوظة بالتليغرام) ويسترجعه منه.
 */
object Backup {
    private const val HEAD = "LIGHTKB-BACKUP-1"
    private val FILES = listOf("words.txt", "bigrams.txt", "phrases.txt", "emails.txt")

    fun export(c: Context): String {
        val sb = StringBuilder(HEAD).append('\n')
        sb.append("[prefs]\n")
        for ((k, v) in Prefs.sp(c).all) {
            val (t, s) = when (v) {
                is Boolean -> "b" to v.toString()
                is Int -> "i" to v.toString()
                is Float -> "f" to v.toString()
                is Long -> "l" to v.toString()
                is String -> "s" to v
                else -> continue
            }
            sb.append(k).append('\t').append(t).append('\t')
                .append(s.replace("\\", "\\\\").replace("\n", "\\n")).append('\n')
        }
        for (name in FILES) {
            val f = File(c.filesDir, name)
            sb.append("[file:").append(name).append("]\n")
            if (f.exists()) sb.append(f.readText())
            if (!sb.endsWith("\n")) sb.append('\n')
            sb.append("[/file]\n")
        }
        return sb.toString()
    }

    /** يرجع عدد الكلمات المسترجعة، أو -1 إذا الملف مو نسخة صحيحة */
    fun import(c: Context, text: String): Int {
        val lines = text.split('\n')
        if (lines.firstOrNull()?.trim() != HEAD) return -1
        var section = ""
        var fileName = ""
        val fileBuf = StringBuilder()
        val ed = Prefs.sp(c).edit()
        var words = 0
        fun flushFile() {
            if (fileName.isNotEmpty()) {
                File(c.filesDir, fileName).writeText(fileBuf.toString())
                if (fileName == "words.txt")
                    words = fileBuf.count { it == '\n' }
                fileName = ""; fileBuf.setLength(0)
            }
        }
        for (line in lines.drop(1)) {
            when {
                line == "[prefs]" -> { flushFile(); section = "prefs" }
                line.startsWith("[file:") && line.endsWith("]") -> {
                    flushFile(); section = "file"
                    fileName = line.substring(6, line.length - 1)
                    if (fileName !in FILES) fileName = ""
                }
                line == "[/file]" -> { flushFile(); section = "" }
                section == "prefs" -> {
                    val p = line.split('\t', limit = 3)
                    if (p.size == 3) {
                        val v = p[2].replace("\\n", "\n").replace("\\\\", "\\")
                        when (p[1]) {
                            "b" -> ed.putBoolean(p[0], v == "true")
                            "i" -> v.toIntOrNull()?.let { ed.putInt(p[0], it) }
                            "f" -> v.toFloatOrNull()?.let { ed.putFloat(p[0], it) }
                            "l" -> v.toLongOrNull()?.let { ed.putLong(p[0], it) }
                            "s" -> ed.putString(p[0], v)
                        }
                    }
                }
                section == "file" && fileName.isNotEmpty() -> fileBuf.append(line).append('\n')
            }
        }
        flushFile()
        ed.apply()
        return words
    }
}
