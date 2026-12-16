package com.lightkb.keyboard

import android.content.Context
import java.io.File

/** قاموس خفيف: كلمات شائعة + اللي يتعلمها من كتابتك. محفوظ بالجهاز فقط. */
object Words {
    private const val SEED = "أنا أنت أحمد أريد أكو إن أو أي أمس أحد أهلا إذا إلى أكيد شلونك شلون شنو شكو ماكو اكو هسه هواي شوية زين تمام اريد تريد راح رح ليش وين شوكت منو هاي هذا هذي هيج يعني بس لان حتى اذا وياك وياي عليك عليكم السلام الله يسلمك حبيبي اخوي صباح مساء الخير النور شكرا عفوا مشكور ان شاء ماشاء الحمدلله اليوم باجر البارحة بعدين قبل بعد كلش مو لا اي نعم انت انتي احنا هم من الى على في عن مع كان يكون اكدر تكدر ممكن لازم شغل البيت " +
        "شلونكم شخبارك شخباركم اخبارك الاهل صحتك عيني عمري كلبي گلبي حبيبتي اغاتي استاذ دكتور ابو ام اخي اختي خوية يمه يابه ولك ولج هلا هلو اهلا بيك بيج بيكم تدلل تدللين ممنون رحم والديك الله يحفظك يخليك يرحمه يوفقك يعافيك الحمد لله انشالله ماشي صار يصير صارت ديصير دا ده جاي رايح رايحة اروح تروح نروح اجي تجي نجي اجيت رحت كلت گلت كال گال اكول تكول گول سويت اسوي تسوي نسوي شسوي شتسوي شديسوي شفت اشوف تشوف شوف دز دزلي دزيت ارسل ارسلي خابر خابرني اتصل رسالة موبايل تلفون نت انترنت صورة رابط فيديو كروب صفحة حساب برنامج تطبيق كيبورد ننتظر انتظر استنه لحظة دقيقة ساعة يوم اسبوع شهر سنة الصبح الظهر العصر المغرب الليل هنا هناك هنانه منا منين وينك وينه شكد بيش سعر فلوس دينار الف مليون كهرباء مولدة ماي حر برد مطر سيارة شارع سوك مطعم اكل غدا عشا ريوك چاي گهوة خبز تمن مركة دجاج لحم مدرسة جامعة كلية امتحان دوام عطلة شغلة موضوع مشكلة حل سؤال جواب صدك صدگ كذب عادي طبعا اكيد بلكت يمكن هسع هسة لعد يلا يله خوش حلو حلوة زينة كبير صغير جديد قديم قريب بعيد اول اخر كل بعض شي شيء واحد ثنين ثلاثة هذولة ذاك ذيج هيچ چان جان چنت كنت راحت اجه اجت ماكدر ما ماراح ماريد ماادري ادري تدري اعرف تعرف افتهمت فهمت احجي تحچي سولف نايم تعبان فرحان زعلان مشتاق مشتاقين احبك تحياتي مبروك العافية عيد سعيد رمضان كريم تقبل الطاعات جمعة مباركة بغداد الحلة بابل البصرة النجف كربلاء الموصل اربيل العراق " +
        "the to and you that it is in for of on have with this what are not but can will just so me my we they be was at do if your from about good how when there thanks hello please today tomorrow"

    private val map = HashMap<String, Int>()
    private var loaded = false
    private var dirty = 0

    private fun file(c: Context) = File(c.filesDir, "words.txt")

    private fun ensure(c: Context) {
        if (loaded) return
        loaded = true
        SEED.split(' ').forEach { map[it] = 1 }
        try {
            if (file(c).exists()) file(c).forEachLine {
                val p = it.split(' ')
                if (p.size == 2) map[p[0]] = p[1].toIntOrNull() ?: 1
            }
        } catch (e: Exception) { }
    }

    fun isWordChar(ch: Char) = ch.isLetter() || ch.code in 0x064B..0x065F

    /** يوحّد الهمزات حتى "احمد" تطابق "أحمد" */
    private fun norm(s: String) = s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')

    // ---------- الاختصارات: كل سطر "اختصار=النص" ----------
    fun shortcuts(c: Context): String =
        Prefs.sp(c).getString("shortcuts", null) ?: "سع=السلام عليكم ورحمة الله"

    fun shortcut(c: Context, typed: String): String? =
        shortcuts(c).lineSequence().map { it.split('=', limit = 2) }
            .firstOrNull { it.size == 2 && it[0].trim() == typed && it[1].isNotBlank() }?.get(1)?.trim()

    fun learn(c: Context, w: String) {
        ensure(c)
        if (w.length < 2 || w.length > 24) return
        map[w] = (map[w] ?: 0) + 2
        if (++dirty >= 5) save(c)
    }

    fun save(c: Context) {
        if (dirty == 0) return
        dirty = 0
        try {
            file(c).writeText(map.entries.sortedByDescending { it.value }.take(5000)
                .joinToString("\n") { "${it.key} ${it.value}" })
        } catch (e: Exception) { }
    }

    /** تكملة للكلمة، وإذا قليلة نضيف تصحيح (فرق حرف واحد) */
    fun suggest(c: Context, typed: String): List<String> {
        ensure(c)
        if (typed.isEmpty()) return emptyList()
        val sorted = map.entries.sortedByDescending { it.value }.map { it.key }
        val out = sorted.asSequence().filter { it != typed && norm(it).startsWith(norm(typed)) }.take(3).toMutableList()
        if (out.size < 3 && typed.length >= 3 && typed !in map)
            out += sorted.asSequence().filter { it !in out && it != typed && near(norm(typed), norm(it)) }.take(3 - out.size)
        return out
    }

    /** حرف غلط أو ناقص أو زايد أو حرفين متبدلين */
    private fun near(a: String, b: String): Boolean {
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var i = 0
        while (i < a.length && i < b.length && a[i] == b[i]) i++
        if (i == a.length || i == b.length) return true
        return when {
            a.length > b.length -> a.substring(i + 1) == b.substring(i)
            a.length < b.length -> a.substring(i) == b.substring(i + 1)
            else -> a.substring(i + 1) == b.substring(i + 1) ||
                (i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] && a.substring(i + 2) == b.substring(i + 2))
        }
    }
}
