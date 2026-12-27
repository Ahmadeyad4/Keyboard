package com.lightkb.keyboard

import java.util.Locale

/**
 * بحث الإيموجي بدون أي ملفات إضافية:
 *  - الإنجليزي: من أسماء Unicode الرسمية (Character.getName) مثل "FACE WITH TEARS OF JOY".
 *  - العربي: قاموس صغير يترجم الكلمة العربية لكلمات إنجليزية، + أسماء الدول بالعربي من النظام للأعلام.
 * لإضافة كلمات جديدة: أضف سطر بآخر DICT بصيغة  "كلمات عربية|english words".
 */
object EmojiSearch {
    private class Item(val emoji: String, val words: List<String>, val order: Int)

    private var items: List<Item> = emptyList()
    private var builtFor = -1
    private val dict = HashMap<String, MutableList<String>>()
    private val wordIndex = HashMap<String, MutableList<Pair<Int, String>>>()   // كلمة -> (ترتيب، إيموجي)
    private val stop = setOf("with", "of", "the", "and", "in", "on", "for")

    /** يوحّد الحروف العربية: يشيل التشكيل والتطويل، أ/إ/آ=ا، ى=ي، ة=ه، ويشيل "ال" من البداية */
    fun norm(s: String): String {
        val sb = StringBuilder()
        for (ch in s.lowercase()) {
            val c = ch.code
            if (c in 0x064B..0x065F || c == 0x0670 || c == 0x0640) continue
            sb.append(
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ى' -> 'ي'
                    'ة' -> 'ه'
                    else -> ch
                }
            )
        }
        var r = sb.toString()
        if (r.length > 3 && r.startsWith("ال")) r = r.substring(2)
        return r
    }

    private fun ensure() {
        val all = Emoji.allEmoji()
        if (builtFor == all.size && items.isNotEmpty()) return
        if (dict.isEmpty()) {
            for (line in DICT.lineSequence()) {
                val t = line.trim()
                val bar = t.indexOf('|')
                if (bar < 1) continue
                val en = t.substring(bar + 1).trim().split(' ').filter { it.isNotEmpty() }
                for (w in t.substring(0, bar).trim().split(' ')) {
                    if (w.isNotEmpty()) dict.getOrPut(norm(w)) { ArrayList() }.addAll(en)
                }
            }
        }
        val out = ArrayList<Item>(all.size)
        for ((i, e) in all.withIndex()) {
            val w = wordsOf(e)
            if (w.isNotEmpty()) out.add(Item(e, w, i))
        }
        items = out
        wordIndex.clear()
        for (item in out) for (w in item.words)
            wordIndex.getOrPut(w) { ArrayList() }.add(item.order to item.emoji)
        builtFor = all.size
    }

    private fun splitWords(name: String, into: MutableSet<String>) {
        for (w in name.lowercase().split(' ', '-', '_')) {
            if (w.isNotEmpty() && w !in stop) into.add(w)
        }
    }

    private fun wordsOf(e: String): List<String> {
        val cps = ArrayList<Int>()
        var i = 0
        while (i < e.length) {
            val cp = e.codePointAt(i); cps.add(cp); i += Character.charCount(cp)
        }
        val w = LinkedHashSet<String>()
        try {
            // علم دولة: حرفين Regional Indicator
            if (cps.size == 2 && cps.all { it in 0x1F1E6..0x1F1FF }) {
                val cc = String(CharArray(2) { ('A'.code + (cps[it] - 0x1F1E6)).toChar() })
                w.add("flag")
                val en = Locale("", cc).getDisplayCountry(Locale.ENGLISH)
                val ar = Locale("", cc).getDisplayCountry(Locale("ar"))
                if (en.isNotEmpty() && en != cc) splitWords(en, w)
                if (ar.isNotEmpty() && ar != cc) for (x in ar.split(' ')) if (x.isNotEmpty()) w.add(norm(x))
                w.add(cc.lowercase())
                return w.toList()
            }
            // أعلام انجلترا/اسكتلندا/ويلز (تسلسل Tag)
            if (cps[0] == 0x1F3F4 && cps.size > 2) {
                val tag = cps.filter { it in 0xE0061..0xE007A }.map { (it - 0xE0000).toChar() }.joinToString("")
                w.add("flag")
                when (tag) {
                    "gbeng" -> { w.add("england"); w.add("انجلترا"); w.add("بريطانيا") }
                    "gbsct" -> { w.add("scotland"); w.add("اسكتلندا") }
                    "gbwls" -> { w.add("wales"); w.add("ويلز") }
                    else -> w.add(tag)
                }
                return w.toList()
            }
            for (cp in cps) {
                if (cp == 0xFE0F || cp == 0xFE0E || cp == 0x200D || cp in 0x1F3FB..0x1F3FF || cp in 0xE0020..0xE007F) continue
                val n = Character.getName(cp) ?: continue
                splitWords(n, w)
            }
        } catch (ex: Exception) { }
        return w.toList()
    }

    /** كلمة المستخدم + ترجمتها من القاموس (يطابق البداية: "قل" يلقى "قلب") */
    private fun variants(tok: String): Set<String> {
        val t = norm(tok)
        val s = LinkedHashSet<String>()
        s.add(t)
        for ((k, v) in dict) if (k == t || (t.length >= 2 && k.startsWith(t))) s.addAll(v)
        return s
    }

    /** اقتراح إيموجي لكلمة وحدة مكتوبة: مطابقة تامة فقط (مو بداية الكلمة) حتى ما يكثر الإزعاج */
    fun suggestFor(word: String, limit: Int = 3): List<String> {
        val t = norm(word)
        if (t.length < 2) return emptyList()
        ensure()
        val cand = HashSet<String>()
        cand.add(t)
        dict[t]?.let { cand.addAll(it) }
        // فهرس جاهز بدل مسح كل الإيموجي مع كل حرف
        val hits = ArrayList<Pair<Int, String>>()
        for (w in cand) wordIndex[w]?.let { hits.addAll(it) }
        hits.sortBy { it.first }
        val out = ArrayList<String>()
        for ((_, e) in hits) {
            if (e !in out) { out.add(e); if (out.size >= limit) break }
        }
        return out
    }

    fun search(q: String, limit: Int = 160): List<String> {
        val toks = q.trim().lowercase().split(' ').filter { it.isNotEmpty() }
        if (toks.isEmpty()) return emptyList()
        ensure()
        val vars = toks.map { variants(it) }
        val hits = ArrayList<Pair<Int, Item>>()
        for (item in items) {
            var total = 0
            var ok = true
            for (v in vars) {
                var best = 99
                for (w in item.words) for (x in v) {
                    val s = if (w == x) 0 else if (w.startsWith(x)) 1 else 99
                    if (s < best) best = s
                }
                if (best == 99) { ok = false; break }
                total += best
            }
            if (ok) hits.add(total to item)
        }
        hits.sortWith(compareBy({ it.first }, { it.second.order }))
        return hits.take(limit).map { it.second.emoji }
    }

    private const val DICT = """
ضحك ضحكه يضحك ضحكات هههه|laughing joy grinning rolling
ابتسامه ابتسم يبتسم مبتسم|smiling smile grinning slightly
فرحان فرح سعيد سعاده مبسوط|smiling grinning beaming star partying
حزين حزن زعلان زعل مكتئب|sad crying disappointed pensive worried frowning downcast
بكاء بكي يبكي دمعه دموع|crying sob tear loudly
غضب غاضب عصبي معصب|angry pouting rage enraged
قلب قلوب|heart hearts
حب احبك عشق غرام|heart love kiss
قبله بوسه بوس|kiss kissing
غمزه غمز|winking wink
خجل خجلان|blushing flushed
خايف خوف مرعوب|fearful scared anxious screaming
صدمه مصدوم مستغرب مندهش|astonished shocked surprised flushed hushed exploding
تفكير يفكر|thinking
نعسان نوم نايم ينام|sleeping sleepy zzz
مريض مرض حراره|sick thermometer nauseated vomiting
كمامه|mask
مجنون جنون|crazy zany
شيطان|devil horns imp
ملاك|angel halo
جمجمه موت ميت|skull skeleton coffin
شبح|ghost
روبوت|robot
فضائي|alien
براز|poo pile
مهرج|clown
قط بزون قطه|cat
كلب|dog
فار جرذ|mouse rat
ارنب|rabbit
ثعلب|fox
دب|bear panda
اسد|lion
نمر|tiger leopard
حصان|horse
حمار|donkey
بقره ثور|cow ox bull
خنزير|pig boar
خروف غنم|sheep ram goat
جمل ناقه|camel dromedary
فيل|elephant
قرد|monkey gorilla orangutan
ديك دجاجه فروج|rooster chicken hen chick
بطه|duck
طير طائر عصفور حمامه|bird dove
نسر صقر|eagle owl
سمكه سمك|fish
حوت دلفين|whale dolphin
اخطبوط|octopus
ثعبان افعى حيه|snake
عقرب|scorpion
نحله|honeybee bee
فراشه|butterfly
سلحفاه|turtle
ضفدع|frog
تمساح|crocodile
حيوان حيوانات|dog cat mouse hamster rabbit fox bear panda koala tiger lion cow pig frog monkey
وردة ورد زهره زهور|rose flower blossom tulip hibiscus sunflower bouquet
شجره شجر نبات|tree plant seedling palm evergreen
نخله نخيل|palm
شمس|sun
قمر هلال|moon crescent
نجمه نجوم|star stars sparkles glowing
غيمه غيوم سحاب|cloud
مطر|rain umbrella droplet
ثلج|snow snowflake snowman
برق رعد|lightning thunder zap
نار حريق لهب|fire flame
ماء مي ميه قطره|droplet water wave
ريح هواء|wind dash tornado
قوس|rainbow
جبل|mountain
بحر محيط|ocean wave water
ارض كوكب|earth globe planet
اكل طعام اكله|pizza hamburger fries hot dog taco burrito sandwich meat poultry bread cooking rice
فاكهه فواكه|apple banana grapes watermelon orange lemon pineapple strawberry cherries peach pear mango melon kiwi coconut
خضار خضروات|vegetable carrot corn broccoli cucumber tomato potato eggplant pepper
تفاح|apple
موز|banana
عنب|grapes
بطيخ رقي|watermelon
برتقال|orange tangerine
ليمون|lemon lime
فراوله|strawberry
كرز|cherries
خوخ|peach
مانجو|mango
طماطم بندوره|tomato
بطاطا بطاطس|potato fries
جزر|carrot
ذره|corn
باذنجان|eggplant
ثوم|garlic
بصل|onion
فلفل|pepper chili
خبز صمون|bread baguette flatbread croissant
رز تمن|rice
لحم|meat
دجاج|poultry chicken
بيض|egg cooking
جبن جبنه|cheese
برغر همبرغر|hamburger
بيتزا|pizza
ساندويش|sandwich
سلطه|salad
شوربه|soup
حلويات حلوى حلا|cake cookie chocolate candy lollipop doughnut ice cream pudding honey
كيك كعكه|cake
شوكولاته|chocolate
ايس كريم بوظه|ice cream
عسل|honey
قهوه|coffee hot beverage
شاي جاي|teacup tea
عصير مشروب|beverage juice cup drink
حليب|milk
كاس كاسه|glass cup
سياره سيارات|car automobile taxi police ambulance
تكسي|taxi
باص حافله|bus
قطار|train
طياره طائره|airplane aircraft
سفينه مركب|ship boat
دراجه|bicycle motorcycle
شاحنه|truck
صاروخ|rocket
مروحيه|helicopter
بيت منزل دار|house home
مسجد جامع|mosque
كنيسه|church
كعبه|kaaba
مدرسه|school
مستشفى|hospital
فندق|hotel
مدينه|city
خيمه|tent
جسر|bridge
موبايل هاتف تلفون جوال|mobile phone telephone
كمبيوتر لابتوب حاسوب|computer laptop
كاميرا تصوير|camera
تلفزيون|television
ساعه|watch clock alarm hourglass
مفتاح|key
قفل|lock
مال فلوس نقود دولار|money dollar banknote coin
هديه|gift wrapped present
بالون|balloon
احتفال حفله مبروك تهنئه|party popper confetti tada
كاس كأس جائزه|trophy medal
فوز نصر|trophy victory medal
كره كوره|soccer football basketball volleyball
كتاب|book books
قلم|pen pencil memo
مصحف قران|book
مسبحه سبحه|prayer beads
صلاه دعاء|folded hands
رمضان|crescent moon star mosque lantern
عيد|crescent star gift balloon party
علم اعلام|flag
تاج|crown
ملك|crown prince
ملكه|crown princess
سلام مرحبا هلا|waving hand
تصفيق|clapping
اوكي تمام|ok hand thumbs
اعجاب لايك|thumbs up
عضله قوه|flexed biceps
عين عيون|eye eyes
اذن|ear
انف|nose
فم|mouth lips tongue
يد ايد كف|hand hands palm
اصبع|finger index pointing
قدم رجل|foot leg
شرطي|police officer
جندي|guard soldier
دكتور طبيب|health worker doctor stethoscope
طفل|baby child boy girl
رجل|man
امرأه مره|woman
عائله|family
عروس|bride
بنت|girl
ولد|boy
عجوز|old older
تحذير|warning
ممنوع|prohibited no forbidden
صح|check mark
خطا غلط|cross mark
سؤال|question
تعجب|exclamation
سهم|arrow
موسيقى اغنيه|music musical note guitar
ميكروفون|microphone
سماعه|headphone
لعبه العاب|video game controller joystick
رسم فن|artist palette paint
lol haha hehe|joy laughing
omg wow|astonished shocked
ok|ok hand
چاي جاي استكان|tea teacup
دولمه ورق عنب|stuffed flatbread cooking
باجه|meat bone cooking
كبه|dumpling cooking
كباب مشوي مشويات|kebab barbecue meat
تكه|barbecue meat
تشريب|soup bread cooking
مسكوف سمج|fish cooking fire
قوزي|meat rice cooking
برياني مندي مقلوبه|rice cooking
فلافل|falafel flatbread
شاورما|flatbread stuffed
حمص|cooking bowl
قيمر كاهي|honey pancake butter
تمر رطب|dates palm
لبن روبه شنينه|milk cup
طرشي مخلل|cucumber pickle
اندومي نودلز|noodles bowl ramen
بقلاوه كنافه زنود|honey cake
جكليت حلويات|chocolate candy
عصير ليموناضه شربت|lemon juice cup
ارجيله نركيله شيشه|smoking
قهوه كهوه دله|coffee
مشتاق اشتياق|pleading heart smiling
تعبان تعب ارهاق|tired weary sleepy
زهكان ملل ضجر|yawning bored unamused
جوعان جوع|drooling hungry pizza
عطشان عطش|droplet cup thirsty
بردان برد|cold freezing shivering
حران حر|hot sweating sun
مصدوم انصدمت|exploding shocked astonished
مستحي استحي|blushing smiling hands
معصب عصبيه|angry rage pouting
فرحان كلش مبسوط|partying star beaming
حزين كلش مقهور|crying sob pensive
خايف كلش مرعوب|screaming fearful anxious
نعسان كلش|sleeping yawning zzz
مريض كلش|sick thermometer face
حبيبي حبيبتي عمري كلبي روحي|heart love smiling hearts
عيني عيونك|eye heart
اغاتي تدلل|folded hands smiling
ممنون مشكور تسلم|folded hands heart
مبروك الف مبروك|party confetti tada balloon
عيد ميلاد ميلادك|birthday cake balloon party
زواج عرس خطوبه|ring wedding bride groom heart
نجاح تخرج|graduation cap party trophy
وظيفه شغل دوام|briefcase office
راتب فلوسي|money banknote dollar
سفر مسافر مطار|airplane luggage passport
بغداد العراق عراقي|flag iraq
هور اهوار مشحوف|boat water reed
جاموس جاموسه|water buffalo ox
نخله تمر نخيل|palm dates
دجله فرات نهر|river wave water
صحراء رمل|desert camel sun
مطر مطره غيم|rain cloud umbrella
حر صيف|sun hot thermometer
شتاء برد ثلج|snow cold snowflake
ربيع ورد|flower blossom tulip
خريف ورق|fallen leaf maple
ليل سهر|moon stars night
صبح صباح فجر|sunrise sun morning
مغرب غروب|sunset sun
واتساب رساله|speech balloon mobile
تلغرام|paper plane mobile
فيسبوك منشور|mobile thumbs
انستغرام صوره|camera mobile
تيك توك فيديو|video mobile music
يوتيوب|play button video
لعبه كيم قيمنق|video game controller
كره قدم طوبه|soccer football
ريال مدريد برشلونه|soccer trophy
سياره تكسي ازدحام|car taxi traffic
دراجه بايسكل|bicycle
موتور دراجه ناريه|motorcycle
شرطه مرور|police car officer
جيش عسكر|guard helmet
مستشفى علاج دواء|hospital pill syringe
صيدليه|pill pharmacy
مدرسه امتحان دراسه|school books pencil
جامعه كليه|graduation school books
سوق سوك تسوق|shopping bags cart
مول محلات|department store shopping
مطعم غداء عشاء|restaurant cooking plate
كافيه مقهى|coffee shop
حديقه متنزه|park tree flower
بحر شاطئ سباحه|beach wave swimmer
مسبح|swimmer pool water
جبل سفره|mountain tent camping
خيمه تخييم|camping tent fire
نار شوي|fire barbecue
كهرباء ضوه مولده|bulb zap plug
انترنت واي فاي|globe mobile signal
بطاريه شحن|battery plug
سماعات اغاني|headphone music
كاميرا سيلفي|camera selfie
هديه عيديه|gift money party
ورد احمر|rose bouquet heart
قلب مكسور|broken heart
بوسه قبلات|kiss hearts
حضن احضان|hugging smiling hands
سلام عليكم|waving folded hands
جمعه مباركه|mosque crescent praying
رمضان كريم|mosque crescent lantern dates
عيد مبارك|mosque crescent gift party
محرم عاشوراء|mosque black flag
زياره كربلاء نجف|mosque dome praying
حج عمره|kaaba mosque praying
دعاء ادعيلي|folded hands praying
الحمدلله شكر|folded hands heart
ان شاء الله|folded hands crescent
ما شاء الله|eye sparkles star
الله يرحمه رحمه|folded hands dove
صباح الخير|sun coffee flower
مساء الخير|moon stars flower
تصبح على خير|moon sleeping stars
احلام سعيده|moon sleeping cloud
كل عام وانت بخير|birthday cake party balloon
سنه جديده|fireworks party confetti
"""
}
