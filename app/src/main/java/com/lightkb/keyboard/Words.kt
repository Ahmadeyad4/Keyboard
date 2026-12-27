package com.lightkb.keyboard

import android.content.Context
import java.io.File
import java.util.concurrent.Executors

/** قاموس خفيف: كلمات شائعة + اللي يتعلمها من كتابتك. محفوظ بالجهاز فقط. */
object Words {
    private const val SEED = "أنا أنت أحمد أريد أكو إن أو أي أمس أحد أهلا إذا إلى أكيد شلونك شلون شنو شكو ماكو اكو هسه هواي شوية زين تمام اريد تريد راح رح ليش وين شوكت منو هاي هذا هذي هيج يعني بس لان حتى اذا وياك وياي عليك عليكم السلام الله يسلمك حبيبي اخوي صباح مساء الخير النور شكرا عفوا مشكور ان شاء ماشاء الحمدلله اليوم باجر البارحة بعدين قبل بعد كلش مو لا اي نعم انت انتي احنا هم من الى على في عن مع كان يكون اكدر تكدر ممكن لازم شغل البيت " +
        "شلونكم شخبارك شخباركم اخبارك الاهل صحتك عيني عمري كلبي گلبي حبيبتي اغاتي استاذ دكتور ابو ام اخي اختي خوية يمه يابه ولك ولج هلا هلو اهلا بيك بيج بيكم تدلل تدللين ممنون رحم والديك الله يحفظك يخليك يرحمه يوفقك يعافيك الحمد لله انشالله ماشي صار يصير صارت ديصير دا ده جاي رايح رايحة اروح تروح نروح اجي تجي نجي اجيت رحت كلت گلت كال گال اكول تكول گول سويت اسوي تسوي نسوي شسوي شتسوي شديسوي شفت اشوف تشوف شوف دز دزلي دزيت ارسل ارسلي خابر خابرني اتصل رسالة موبايل تلفون نت انترنت صورة رابط فيديو كروب صفحة حساب برنامج تطبيق كيبورد ننتظر انتظر استنه لحظة دقيقة ساعة يوم اسبوع شهر سنة الصبح الظهر العصر المغرب الليل هنا هناك هنانه منا منين وينك وينه شكد بيش سعر فلوس دينار الف مليون كهرباء مولدة ماي حر برد مطر سيارة شارع سوك مطعم اكل غدا عشا ريوك چاي گهوة خبز تمن مركة دجاج لحم مدرسة جامعة كلية امتحان دوام عطلة شغلة موضوع مشكلة حل سؤال جواب صدك صدگ كذب عادي طبعا اكيد بلكت يمكن هسع هسة لعد يلا يله خوش حلو حلوة زينة كبير صغير جديد قديم قريب بعيد اول اخر كل بعض شي شيء واحد ثنين ثلاثة هذولة ذاك ذيج هيچ چان جان چنت كنت راحت اجه اجت ماكدر ما ماراح ماريد ماادري ادري تدري اعرف تعرف افتهمت فهمت احجي تحچي سولف نايم تعبان فرحان زعلان مشتاق مشتاقين احبك تحياتي مبروك العافية عيد سعيد رمضان كريم تقبل الطاعات جمعة مباركة بغداد الحلة بابل البصرة النجف كربلاء الموصل اربيل العراق " +
        "the to and you that it is in for of on have with this what are not but can will just so me my we they be was at do if your from about good how when there thanks hello please today tomorrow" +
        "مرحبا شكرا جزيلا بارك فيك يعطيك العافية تسلم ايدك ما قصرت على راسي تدلل اغاتي عيني قلبي روحي حياتي عمري صديقي اختي اخويه اهلي ناسي حبايبي الغالي الغالية العزيز العزيزة المحترم استاذنا دكتورنا مهندس مدير موظف طالب معلم مدرسة جامعة مستشفى صيدلية سوق محل مطعم كافيه حديقة شارع جسر مدينة قرية محافظة منطقة حي بيت شقة غرفة مطبخ حمام باب شباك سيارة دراجة طيارة قطار باص تكسي طريق سفر رحلة اجازة عطلة دوام شغل وظيفة راتب فلوس سعر غالي رخيص جديد قديم كبير صغير طويل قصير سريع بطيء قوي ضعيف حار بارد حلو مر حامض مالح لذيذ طيب جميل قبيح نظيف وسخ سهل صعب مهم ضروري ممكن مستحيل صحيح غلط حق باطل خير شر حب كره فرح حزن خوف امل حلم ذكرى صورة فيديو اغنية كتاب قصة خبر معلومة سؤال جواب مشكلة حل فكرة رأي كلام حديث صوت لغة كلمة حرف جملة نص رسالة مكالمة اجتماع موعد وقت ساعة دقيقة ثانية يوم اسبوع شهر سنة صباح مساء ليل نهار اليوم غدا امس الان بعدين قبل شوية هواية كلش زين خوش تمام عادي طبيعي اكيد طبعا يمكن يجوز لازم المفروض يصير ما يصير اريد تريد يريد نريد احب تحب يحب اعرف تعرف يعرف اشوف تشوف يشوف اسمع تسمع اسوي تسوي يسوي اروح تروح يروح اجي تجي يجي اكل تشرب انام اصحى اشتغل ادرس العب اضحك ابكي افكر اتذكر انسى انتظر اوصل ارجع ابقى اطلع ادخل افتح اغلق اشتري ابيع ادفع اخذ انطي اجيب اودي اساعد اشكر اعتذر اسامح ازور اقابل اتكلم اكتب اقرا اتعلم اعلم " +
        "hello hi hey thanks thank please sorry welcome goodbye morning evening night today tomorrow yesterday now later soon always never sometimes maybe really very much many few more less better best good bad great nice happy sad angry tired hungry thirsty busy free ready sure okay yes no maybe right wrong true false important easy hard difficult possible impossible new old big small long short fast slow hot cold beautiful ugly clean dirty strong weak young old first last next other same different another every each all some any none someone something everyone everything nothing people person man woman friend family brother sister mother father son daughter teacher student doctor work job school university hospital market shop restaurant house home room kitchen door window car road city country world time day week month year hour minute second money price food water coffee tea bread rice chicken meat fruit phone computer internet message photo video music book story question answer problem idea word language english arabic iraq baghdad love life happy birthday congratulations good luck take care see you call me send me wait a moment i am you are he is she is we are they are i want i need i know i think i feel i hope i wish can could will would should must have has had do does did go goes went come came see saw say said get got make made take took give gave find found tell told become became leave left put mean meant keep kept let begin began seem seemed help helped talk talked turn turned start started show showed hear heard play played run ran move moved live lived bring brought happen happened write wrote sit sat stand stood lose lost pay paid meet met continue continued set learn learned change changed lead led understand understood watch watched follow followed stop stopped create created speak spoke read allow allowed add added spend spent grow grew open opened walk walked win won offer offered remember remembered consider considered appear appeared buy bought wait waited serve served die died send sent build built stay stayed fall fell cut reach reached kill killed remain remained"


    /** كلمات يومية إضافية (أكل وبيت وأفعال بصيغها العراقية وأسماء شائعة) حتى التصحيح الذكي
     *  يعرف الكلمة المقصودة من سياقها. وزنها أعلى من القاموس الأساسي. */
    private const val SEED2 =
        "جبن طماطة طماطم خيار بصل ثوم بطاطا بيض حليب لبن زبدة سكر ملح فلفل صمون رقي عنب تفاح برتقال موز ليمون تمر قهوة شاي عصير ماء اهل أهل مغرب صبح ظهر عصر فجر ويا وياي وياك وياه وياها سوك سوق محل دكان فرن صيدلية مستشفى عيادة مطعم كافيه حديقة جسر نهر بحر جبل صحرا قرية مدينة محافظة منطقة شارع زقاق دربونة بيت دار شقة غرفة مطبخ حمام سطح حوش باب شباك درج مصعد سيارة دراجة باص قطار طيارة سفينة مشحوف زورق " +
        "نرجع ترجع يرجع رجع رجعت رجعنا نروح تروح يروح رحت رحنا نجي تجي يجي اجيت اجينا نشتري تشتري يشتري اشتريت اشترينا نبيع تبيع يبيع بعت ناكل تاكل ياكل اكلت اكلنا نشرب تشرب يشرب شربت نتعشى تتعشى يتعشى تعشى نتريك نتغدى نتغدا ننام تنام ينام نمت نكعد تكعد يكعد كعدت كعدنا نطلع تطلع يطلع طلعت ندخل تدخل يدخل دخلت نوصل توصل يوصل وصلت ننتظر تنتظر ينتظر انتظرت نشوف تشوف يشوف شفت نسمع تسمع يسمع سمعت نحجي تحجي يحجي حجيت نكول تكول يكول كلت نكتب تكتب يكتب كتبت نقرا تقرا يقرا قريت نشتغل تشتغل يشتغل اشتغلت ندرس تدرس يدرس درست نلعب تلعب يلعب لعبت نضحك تضحك يضحك ضحكت نبجي تبجي يبجي بجيت نفكر تفكر يفكر فكرت نتذكر تتذكر يتذكر تذكرت ننسى تنسى ينسى نسيت نعرف تعرف يعرف عرفت نفهم تفهم يفهم فهمت نساعد تساعد يساعد ساعدت نشكر تشكر يشكر شكرت نعتذر تعتذر يعتذر اعتذرت نزور تزور يزور زرت نقابل تقابل يقابل قابلت نسافر تسافر يسافر سافرت نمشي تمشي يمشي مشيت نركض تركض يركض ركضت نوكف توكف يوكف وكفت نكمل تكمل يكمل كملت نبدي تبدي يبدي بديت نخلص تخلص يخلص خلصت نسوي تسوي يسوي سويت نكدر تكدر يكدر كدرت نريد تريد يريد ردت نحب تحب يحب حبيت نكره تكره يكره نتمنى تتمنى يتمنى تمنيت ندعي تدعي يدعي دعيت نصلي تصلي يصلي صليت نصوم تصوم يصوم صمت نفطر تفطر يفطر فطرت " +
        "مشينا وصلنا تعبنا كعدنا اكلنا شربنا نمنا طلعنا دخلنا اشترينا بعنا شفنا سمعنا حجينا كتبنا قرينا اشتغلنا درسنا لعبنا ضحكنا فكرنا تذكرنا نسينا عرفنا فهمنا ساعدنا شكرنا زرنا قابلنا سافرنا ركضنا وكفنا كملنا بدينا خلصنا سوينا كدرنا ردنا حبينا جوعان عطشان بردان زهكان " +
        "محمد احمد علي حسين حسن عمر خالد سارة فاطمة مريم زينب نور هدى رنا دينا ليلى سلمى هبة ريم شهد مصطفى مرتضى منتظر كرار حيدر عباس جعفر صادق كاظم جواد مهدي رضا سجاد امير يوسف ابراهيم اسماعيل زهراء رقية سكينة حوراء بنين تبارك " +
        "اليوم باجر امس هسه بعدين قبل شوية هواية كلش زين خوش تمام عادي اكيد طبعا يمكن لازم يجوز صدك كذب غلط صحيح سهل صعب مهم ضروري ممكن مستحيل غالي رخيص حار بارد حلو مر حامض مالح لذيذ طيب جميل نظيف وسخ قوي ضعيف سريع بطيء طويل قصير كبير صغير جديد قديم قريب بعيد اول اخر ثاني ثالث رابع خامس واحد اثنين ثلاثة اربعة خمسة ستة سبعة ثمانية تسعة عشرة عشرين ثلاثين اربعين خمسين مية الف مليون دينار دولار سعر فلوس راتب شغل دوام عطلة اجازة امتحان مدرسة جامعة كلية استاذ طالب دكتور مهندس مدير موظف معلم صديق اخ اخت اب ام ابن بنت زوج زوجة عائلة ناس عالم دنيا حياة موت حب فرح حزن خوف امل حلم ذكرى صورة فيديو اغنية كتاب قصة خبر معلومة سؤال جواب مشكلة حل فكرة رأي كلام حديث صوت لغة كلمة حرف جملة رسالة مكالمة اجتماع موعد وقت ساعة دقيقة ثانية يوم اسبوع شهر سنة"

    /** كلمات عراقية إضافية: لهجة ومدن وأكل وتقنية وحياة يومية */
    private const val SEED3 = "شنو شلون شخبارك شكو ماكو اكو هسه هسة بعدين گبل كبل چا جا لعد يعني بس هيج هيچ خوش كلش هواية شوية زين مو زين عدل غلط صدك صدگ چذب كذب بلكت بلكي يمكن يجوز لازم المفروض يصير مايصير اكدر تكدر يكدر نكدر اريد تريد يريد نريد احب تحب يحب نحب اعرف تعرف يعرف نعرف افتهم تفتهم يفتهم نفتهم احجي تحجي يحجي نحجي اكول تكول يكول نكول اشوف تشوف يشوف نشوف اسمع تسمع يسمع نسمع اسوي تسوي يسوي نسوي اروح تروح يروح نروح اجي تجي يجي نجي اكل تاكل ياكل ناكل اشرب تشرب يشرب نشرب انام تنام ينام ننام اكعد تكعد يكعد نكعد اطلع تطلع يطلع نطلع ادخل تدخل يدخل ندخل اوصل توصل يوصل نوصل ارجع ترجع يرجع نرجع ابقى تبقى يبقى نبقى اشتغل تشتغل يشتغل نشتغل ادرس تدرس يدرس ندرس العب تلعب يلعب نلعب اضحك تضحك يضحك نضحك ابجي تبجي يبجي نبجي افكر تفكر يفكر نفكر اتذكر تتذكر يتذكر نتذكر انسى تنسى ينسى ننسى انتظر تنتظر ينتظر ننتظر اشتري تشتري يشتري نشتري ابيع تبيع يبيع نبيع ادفع تدفع يدفع ندفع اخذ تاخذ ياخذ ناخذ انطي تنطي ينطي ننطي اجيب تجيب يجيب نجيب اودي تودي يودي نودي اساعد تساعد يساعد نساعد اشكر تشكر يشكر نشكر اعتذر تعتذر يعتذر نعتذر ازور تزور يزور نزور اقابل تقابل يقابل نقابل اتكلم تتكلم يتكلم نتكلم اكتب تكتب يكتب نكتب اقرا تقرا يقرا نقرا اتعلم تتعلم يتعلم نتعلم اعلم تعلم يعلم نعلم بغداد البصرة الموصل اربيل السليمانية دهوك كركوك النجف كربلاء الحلة بابل الديوانية السماوة الناصرية العمارة الكوت بعقوبة ديالى الرمادي الانبار الفلوجة تكريت صلاح الدين سامراء بيجي حديثة هيت عانة راوة القائم سنجار تلعفر زاخو عقرة شقلاوة رانية حلبجة خانقين مندلي المقدادية الخالص بلدروز الكاظمية الاعظمية الكرادة المنصور الجادرية الدورة البياع السيدية الحرية الشعلة الصدر الحبيبية الزعفرانية ابوغريب المحمودية اللطيفية اليوسفية المدائن سلمان باك دولمة باجة كبة كباب تكه تشريب مسكوف قوزي برياني مندي مقلوبة فاصوليا بامية تبسي مركة تمن رز خبز صمون كاهي قيمر جبن لبن روبة شنينة تمر رطب عنب رقي بطيخ شمام تفاح برتقال ليمون موز اناناس مانجو خوخ مشمش كرز فراولة توت زيتون مخلل طرشي سلطة فتوش تبولة حمص متبل بابا غنوج فلافل شاورما همبركر بيتزا باستا سوشي نودلز اندومي شاي چاي قهوة كهوة نسكافيه عصير ليموناضة شربت جلاب تمر هند تلفون موبايل ايفون سامسونك شاومي هواوي هونر اوبو فيفو ريلمي انفنكس تكنو لابتوب كمبيوتر حاسبة تابلت ايباد سماعات شاحن بطارية شاشة كاميرا انترنت واي فاي راوتر شبكة اتصال رسالة واتساب تلغرام فيسبوك انستغرام تيك توك يوتيوب سناب تويتر قروب كروب صفحة حساب منشور تعليق لايك مشاركة متابعة بلوك حظر ستوري ريلز فيديو صورة رابط تطبيق برنامج لعبة تحديث تنزيل تحميل سيارة تكسي باص قطار طيارة دراجة بايسكل موتور سفينة زورق مشحوف شارع جسر نفق تقاطع ازدحام اشارة مرور شرطة جيش عسكر حكومة دولة وزارة محافظة بلدية مستشفى صيدلية عيادة طبيب دكتور ممرض مريض دواء علاج عملية تحليل اشعة سونار مدرسة جامعة كلية معهد استاذ معلم طالب امتحان واجب درس محاضرة شهادة تخرج وظيفة شغل دوام راتب اجازة عطلة تقاعد حب حبيبي حبيبتي عيني عمري كلبي قلبي روحي حياتي اغاتي تدلل تدللين ممنون مشكور تسلم يسلمك يخليك يحفظك يوفقك يعافيك يرحمه يرحمها مبروك العافية بالعافية هنيئا مريئا صحة وسلامة كل عام وانت بخير عيد مبارك رمضان كريم جمعة مباركة صباح الخير مساء الخير تصبح على خير احلام سعيدة اليوم باجر البارحة امس هسه بعدين قبل شوية الصبح الظهر العصر المغرب الليل الفجر نص الليل ساعة دقيقة ثانية اسبوع شهر سنة عمر وقت موعد تاريخ يوم الجمعة السبت الاحد الاثنين الثلاثاء الاربعاء الخميس كانون شباط اذار نيسان ايار حزيران تموز اب ايلول تشرين فلوس دينار دولار يورو سعر بيش شكد غالي رخيص مجاني بلاش تخفيض عرض خصم سوق سوك محل دكان مول مطعم كافيه مقهى حديقة متنزه نادي ملعب صالة سينما مسرح مكتبة متحف جامع كنيسة حسينية مقام ضريح ام اب اخ اخت ابن بنت زوج زوجة عائلة اهل ناس عالم صديق صديقة جار جيران ضيف ضيوف طفل جهال رجال مرة نسوان شباب بنات ولد بنية شاب شابة عجوز شيخ حجي حجية سيد علوية زين خوش حلو حلوة جميل جميلة قبيح نظيف وسخ سهل صعب مهم ضروري ممكن مستحيل صحيح غلط حق باطل خير شر فرح حزن خوف امل حلم ذكرى تعبان فرحان زعلان مشتاق جوعان عطشان بردان زهكان نعسان مريض صحيح سليم قوي ضعيف سريع بطيء طويل قصير كبير صغير جبير زغير جديد قديم قريب بعيد حار بارد دافي مثلج"

    private val map = HashMap<String, Int>()
    private val normMap = HashMap<String, Int>()   // كلمة موحّدة الهمزات -> أعلى وزن
    private val bigrams = HashMap<String, HashMap<String, Int>>()
    private val phrases = HashMap<String, HashMap<String, Int>>()   // آخر كلمتين/ثلاث -> الكلمة التالية
    private var dirtyPhrases = 0
    private var loaded = false
    private var dirty = 0
    private var dirtyPairs = 0

    // كاشات سرعة: القاموس مرتّباً مع صورته الموحّدة، حتى الاقتراحات ما ترتّب القاموس كله مع كل حرف
    private var sortedCache: List<Triple<String, String, Int>> = emptyList()   // كلمة، موحّدة، وزن
    private var byLength: Map<Int, List<Triple<String, String, Int>>> = emptyMap()
    private var sortedDirty = true
    private var lastSmartTyped: String? = null
    private var lastSmartResult: String? = null
    private val bigramNorm = HashMap<String, String>()   // سابقة موحّدة -> السابقة الأصلية
    private val saveExecutor = Executors.newSingleThreadExecutor()

    private fun sortedWords(): List<Triple<String, String, Int>> {
        if (sortedDirty) {
            sortedCache = map.entries.sortedByDescending { it.value }.map { Triple(it.key, norm(it.key), it.value) }
            byLength = sortedCache.groupBy { it.second.length }
            sortedDirty = false
        }
        return sortedCache
    }

    private fun mapChanged() {
        sortedDirty = true
        lastSmartTyped = null; lastSmartResult = null
    }

    /** عبارات شائعة لاقتراح الكلمة التالية قبل ما يتعلم منك: "سابقة>تالية" */
    private const val SEED_PAIRS =
        "السلام>عليكم صباح>الخير مساء>الخير شلونك>اليوم شخبارك>اليوم ان>شاء شاء>الله ما>شاء الحمد>لله بارك>الله جزاك>الله يعطيك>العافية كل>عام عام>وانت عيد>سعيد رمضان>كريم جمعة>مباركة اهلا>وسهلا مرحبا>بيك شكرا>جزيلا على>راسي ما>قصرت الله>يخليك الله>يحفظك الله>يسلمك تصبح>على على>خير احبك>هواية مشتاق>الك اريد>اروح اريد>اجي اريد>اشوف ما>اكدر ما>اريد ما>ادري راح>اروح راح>اجي لازم>اروح ممكن>تساعدني وين>رايح شوكت>تجي شكد>السعر بيش>هذا اليوم>الجو باجر>ان شاء>الله " +
        "thank>you good>morning good>night good>luck see>you how>are are>you i>am i>want i>need i>know i>think i>love i>miss call>me send>me wait>a happy>birthday take>care of>course as>soon let>me do>you can>you will>you"

    private fun file(c: Context) = File(c.filesDir, "words.txt")
    private fun pairFile(c: Context) = File(c.filesDir, "bigrams.txt")
    private fun phraseFile(c: Context) = File(c.filesDir, "phrases.txt")

    private fun ensure(c: Context) {
        if (loaded) return
        loaded = true
        SEED.split(' ').forEach { map[it] = 1 }
        SEED2.split(' ').forEach { if ((map[it] ?: 0) < 2) map[it] = 2 }
        SEED3.split(' ').forEach { if ((map[it] ?: 0) < 2) map[it] = 2 }
        try {
            if (file(c).exists()) file(c).forEachLine {
                val p = it.split(' ')
                if (p.size == 2) map[p[0]] = p[1].toIntOrNull() ?: 1
            }
        } catch (e: Exception) { }
        SEED_PAIRS.split(' ').forEach {
            val p = it.split('>')
            if (p.size == 2) bigrams.getOrPut(p[0]) { HashMap() }[p[1]] = 3
        }
        try {
            if (pairFile(c).exists()) pairFile(c).forEachLine {
                val p = it.split('\t')
                if (p.size == 3) bigrams.getOrPut(p[0]) { HashMap() }[p[1]] = p[2].toIntOrNull() ?: 1
            }
        } catch (e: Exception) { }
        // عبارات جاهزة حتى إكمال العبارة يشتغل من أول يوم
        for (phrase in listOf("السلام عليكم ورحمة الله وبركاته", "صباح الخير شلونك اليوم",
            "ان شاء الله باجر", "الحمد لله على السلامة", "كل عام وانت بخير",
            "thank you very much", "see you tomorrow")) {
            val ws = phrase.split(' ')
            for (i in 2 until ws.size) {
                val ctx = ws.subList(maxOf(0, i - 2), i).joinToString(" ")
                phrases.getOrPut(ctx) { HashMap() }[ws[i]] = 3
            }
        }
        try {
            if (phraseFile(c).exists()) phraseFile(c).forEachLine {
                val p = it.split('\t')
                if (p.size == 3) phrases.getOrPut(p[0]) { HashMap() }[p[1]] = p[2].toIntOrNull() ?: 1
            }
        } catch (e: Exception) { }
        rebuildNorm()
        bigramNorm.clear()
        for (k in bigrams.keys) bigramNorm.putIfAbsent(norm(k), k)
        mapChanged()
    }

    private fun rebuildNorm() {
        normMap.clear()
        for ((w, f) in map) {
            val n = norm(w)
            if ((normMap[n] ?: 0) < f) normMap[n] = f
        }
    }

    fun isWordChar(ch: Char) = ch.isLetter() || ch.code in 0x064B..0x065F

    /** يوحّد الهمزات حتى "احمد" تطابق "أحمد" */
    private fun norm(s: String): String {
        // أغلب الكلمات ما تحتاج توحيداً: نرجعها كما هي بدل 8 نسخ نصية مع كل فحص
        var need = false
        for (ch in s) if (ch.isUpperCase() || ch in "أإآةىؤئ") { need = true; break }
        if (!need) return s
        return s.lowercase()
            .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
            .replace('ة', 'ه').replace('ى', 'ي').replace('ؤ', 'و').replace('ئ', 'ي')
    }

    // ---------- الاختصارات: كل سطر "اختصار=النص" ----------
    fun shortcuts(c: Context): String =
        Prefs.sp(c).getString("shortcuts", null)
            ?: "سع=السلام عليكم ورحمة الله\nتاريخ={التاريخ}\nوقت={الوقت}\nاليوم={اليوم}"

    private var shortcutsRaw: String? = null
    private var shortcutsParsed: List<Pair<String, String>> = emptyList()

    fun shortcut(c: Context, typed: String): String? {
        val raw = shortcuts(c)
        if (raw != shortcutsRaw) {
            shortcutsRaw = raw
            shortcutsParsed = raw.lineSequence().mapNotNull {
                val parts = it.split('=', limit = 2)
                if (parts.size == 2 && parts[1].isNotBlank()) parts[0].trim() to parts[1].trim() else null
            }.toList()
        }
        val rawText = shortcutsParsed.firstOrNull { it.first == typed }?.second ?: return null
        return expandShortcutVars(rawText)
    }

    /** متغيرات الاختصارات: {التاريخ} {الوقت} {اليوم} تتحول لقيمتها الحالية وقت الكتابة */
    fun expandVars(text: String): String = expandShortcutVars(text)

    private fun expandShortcutVars(text: String): String {
        if ('{' !in text) return text
        val now = java.util.Date()
        val ar = java.util.Locale("ar")
        fun fmt(pat: String) = java.text.SimpleDateFormat(pat, ar).format(now)
        return text
            .replace("{التاريخ}", fmt("yyyy/MM/dd"))
            .replace("{date}", fmt("yyyy/MM/dd"))
            .replace("{الوقت}", fmt("hh:mm a"))
            .replace("{time}", fmt("hh:mm a"))
            .replace("{اليوم}", fmt("EEEE"))
            .replace("{day}", fmt("EEEE"))
            .replace("{التاريخ والوقت}", fmt("EEEE yyyy/MM/dd hh:mm a"))
    }

    fun learn(c: Context, w: String, force: Boolean = false) {
        ensure(c)
        if (w.length < 2 || w.length > 24) return
        // لا نتعلّم كلمة تبدو غلطة ضغط جار (حتى ما تصير "معروفة" وتمنع تصحيحها بعدين).
        // force = المستخدم تراجع عن التصحيح، يعني كلمته مقصودة فعلاً.
        if (!force && smartFix(c, w) != null) return
        map[w] = (map[w] ?: 0) + 2
        mapChanged()
        val n = norm(w)
        if ((normMap[n] ?: 0) < (map[w] ?: 0)) normMap[n] = map[w] ?: 0
        if (++dirty >= 25) save(c)   // الحفظ أيضاً عند إخفاء الكيبورد، فما نكتب ملفات كل 5 كلمات
    }

    fun save(c: Context, force: Boolean = false) {
        if (dirty == 0 && dirtyPairs == 0 && dirtyPhrases == 0 && !force) return
        dirty = 0; dirtyPairs = 0; dirtyPhrases = 0
        // نسخة سريعة من البيانات، والترتيب وكتابة الملفات بالخلفية حتى ما تعلّق الكتابة
        val mapCopy = HashMap(map)
        val pairsCopy = bigrams.mapValues { HashMap(it.value) }
        val phrasesCopy = phrases.mapValues { HashMap(it.value) }
        val wordsFile = file(c)
        val pairsFile = pairFile(c)
        val phrasesFile = phraseFile(c)
        saveExecutor.execute {
            try {
                wordsFile.writeText(mapCopy.entries.sortedByDescending { it.value }.take(5000)
                    .joinToString("\n") { "${it.key} ${it.value}" })
                val pairs = ArrayList<String>()
                for ((prev, nexts) in pairsCopy) for ((next, n) in nexts) pairs += "$prev\t$next\t$n"
                pairsFile.writeText(pairs.take(5000).joinToString("\n"))
                val ph = ArrayList<String>()
                for ((ctx, nexts) in phrasesCopy) for ((next, n) in nexts) ph += "$ctx\t$next\t$n"
                phrasesFile.writeText(ph.take(5000).joinToString("\n"))
            } catch (e: Exception) { }
        }
    }

    fun isKnown(c: Context, w: String): Boolean { ensure(c); return norm(w) in normMap }

    /** يتعلم أن next تجي بعد prev، حتى يقترحها بالمرة الجاية */
    fun learnPair(c: Context, prev: String, next: String) {
        ensure(c)
        if (prev.length < 2 || next.length < 2 || prev == next) return
        bigramNorm.putIfAbsent(norm(prev), prev)
        val m = bigrams.getOrPut(prev) { HashMap() }
        m[next] = (m[next] ?: 0) + 2
        if (++dirtyPairs >= 25) save(c)   // الحفظ أيضاً عند إخفاء الكيبورد، فما نكتب ملفات كل 5 كلمات
    }

    /** اقتراحات الكلمة التالية بعد prev */
    fun suggestNext(c: Context, prev: String): List<String> {
        ensure(c)
        if (prev.isEmpty()) return emptyList()
        val direct = bigrams[prev] ?: bigramNorm[norm(prev)]?.let { bigrams[it] }
        return direct?.entries?.sortedByDescending { it.value }?.map { it.key }?.take(3) ?: emptyList()
    }


    /** يتعلم أن next تجي بعد آخر كلمتين/ثلاث، حتى يكمل عباراتك المتكررة */
    fun learnPhrase(c: Context, prevWords: List<String>, next: String) {
        ensure(c)
        if (next.length < 2 || prevWords.size < 2) return
        for (n in 2..3) {
            if (prevWords.size < n) break
            val ctx = prevWords.takeLast(n).joinToString(" ")
            val m = phrases.getOrPut(ctx) { HashMap() }
            m[next] = (m[next] ?: 0) + 1
        }
        if (++dirtyPhrases >= 25) save(c)   // الحفظ أيضاً عند إخفاء الكيبورد، فما نكتب ملفات كل 5 كلمات
    }

    /**
     * تكملة عبارة متكررة (كلمتين أو ثلاث) بعد آخر كلمات كتبتها، أو null.
     * ما نقترح إلا إذا شفنا العبارة مرتين على الأقل، حتى ما نخمّن من مرة وحدة.
     */
    fun phraseContinuation(c: Context, prevWords: List<String>): String? {
        ensure(c)
        if (prevWords.size < 2) return null
        val out = ArrayList<String>()
        var ctx = prevWords.takeLast(3)
        while (out.size < 3) {
            var best: Pair<String, Int>? = null
            for (n in 3 downTo 2) {
                if (ctx.size < n) continue
                val m = phrases[ctx.takeLast(n).joinToString(" ")] ?: continue
                val top = m.entries.maxByOrNull { it.value } ?: continue
                if (top.value >= 2) { best = top.key to top.value; break }
            }
            val next = best?.first ?: break
            out += next
            ctx = (ctx + next).takeLast(3)
        }
        return if (out.size >= 2) out.joinToString(" ") else null
    }

    // ---------- التصحيح الذكي (مثل سامسونغ/Gboard) ----------
    // صفوف الحروف حتى نعرف جيران كل حرف على الكيبورد
    private val keyRows = listOf(
        "ضصثقفغعهخحج", "شسيبلاتنمكط", "ذءؤرىةوزظد",
        "qwertyuiop", "asdfghjkl", "zxcvbnm"
    )
    private val keyPos: Map<Char, Triple<Int, Int, Int>> by lazy {
        val m = HashMap<Char, Triple<Int, Int, Int>>()
        keyRows.forEachIndexed { r, row -> row.forEachIndexed { col, ch -> m[ch] = Triple(r, col, row.length) } }
        m
    }

    private val neighborCache: Map<Char, List<Char>> by lazy {
        keyPos.keys.associateWith { ch ->
            val (r, col, len) = keyPos.getValue(ch)
            val x = if (len > 1) col.toFloat() / (len - 1) else 0f
            keyPos.entries.filter { (other, p) ->
                other != ch && (r < 3) == (p.first < 3) &&
                    kotlin.math.abs(r - p.first) <= 1 &&
                    kotlin.math.abs(x - if (p.third > 1) p.second.toFloat() / (p.third - 1) else 0f) <= 0.13f
            }.map { it.key }
        }
    }

    private fun neighbors(ch: Char): List<Char> = neighborCache[ch.lowercaseChar()] ?: emptyList()

    /**
     * اتجاه انحراف الإصبع من تصحيح واحد: (يمين/يسار، فوق/تحت) بقيم -1/0/1.
     * إذا انضغط حرف يسار المقصود فالإصبع ينزل يساراً، والمعايرة الموجبة تزحّف اللمس يميناً.
     */
    fun correctionShift(typed: String, fixed: String): Pair<Int, Int>? {
        if (typed.length != fixed.length) return null
        val i = typed.indices.firstOrNull { typed[it] != fixed[it] } ?: return null
        val a = keyPos[typed[i].lowercaseChar()] ?: return null
        val b = keyPos[fixed[i].lowercaseChar()] ?: return null
        if ((a.first < 3) != (b.first < 3)) return null
        val ax = if (a.third > 1) a.second.toFloat() / (a.third - 1) else 0f
        val bx = if (b.third > 1) b.second.toFloat() / (b.third - 1) else 0f
        val dx = when { bx - ax > 0.03f -> 1; ax - bx > 0.03f -> -1; else -> 0 }
        val dy = (b.first - a.first).coerceIn(-1, 1)
        return if (dx == 0 && dy == 0) null else dx to dy
    }

    /**
     * قوة معرفتنا بالكلمة: تطابق كامل أقوى، وبعده حذف سوابق شائعة (و، ال، لل، بال...)
     * ولواحق ضمير (ها، هم، نا...) بغرامة حسب طول المحذوف. هيج "للسوق" معروفة لأن "سوق" معروفة،
     * و"وجبن" معروفة لأن "جبن" معروفة.
     */
    private val PREFIXES = listOf("وال", "فال", "بال", "كال", "لل", "ال", "و", "ف", "ب", "ل", "ك")
    private val SUFFIXES = listOf("ها", "هم", "هن", "كم", "كن", "نا", "ني", "ي", "ه", "ك")

    private fun knownScore(word: String): Int {
        // نفس النتيجة بدون HashMap ونسخ مع كل مرشح: أعلى نتيجة بين الصور
        // (الأصلية، وبدون سابقة، وبدون لاحقة، وبدونهما) مع غرامة طول المحذوف.
        // التصحيح الذكي ينادي هاي الدالة عشرات المرات مع كل حرف.
        val w = norm(word)
        var best = -99
        fun consider(base: String, pen: Int) {
            val f = normMap[base]
            if (f != null) { val sc = f * 10 - pen * 5; if (sc > best) best = sc }
            for (suf in SUFFIXES) {
                if (base.endsWith(suf) && base.length - suf.length >= 3) {
                    val f2 = normMap[base.substring(0, base.length - suf.length)] ?: continue
                    val sc = f2 * 10 - (pen + suf.length) * 5
                    if (sc > best) best = sc
                }
            }
        }
        consider(w, 0)
        for (p in PREFIXES) {
            if (w.startsWith(p) && w.length - p.length >= 2) consider(w.substring(p.length), p.length)
        }
        return best
    }
    /**
     * يخمّن الكلمة المقصودة إذا نزل الإصبع على حرف جار الحرف الصح (أو حرف زايد/ناقص/متبدّل)،
     * مثل ما يسوي سامسونغ وGboard. متحفّظ عمداً: الكلمة المعروفة ما تتغيّر، والمرشح لازم يكون
     * واضحاً وحده بدون منافس قريب، حتى ما يخرب أسماء وكلمات مقصودة.
     */
    fun smartFix(c: Context, typed: String): String? {
        ensure(c)
        // نفس الكلمة تنفحص مرتين عند المسافة (تصحيح ثم تعلّم): النتيجة الثانية من الكاش
        if (typed == lastSmartTyped) return lastSmartResult
        val result = smartFixInner(typed)
        lastSmartTyped = typed; lastSmartResult = result
        return result
    }

    private fun smartFixInner(typed: String): String? {
        if (typed.length < 3) return null
        if (typed.drop(1).any { it.isUpperCase() }) return null   // اسم/اختصار إنجليزي: لا تلمسه
        if (knownScore(typed) >= 10) return null                  // كلمة معروفة: مقصودة
        val cands = HashMap<String, Int>()
        fun add(cand: String, need: Int) {
            if (cand == typed) return
            val score = knownScore(cand)
            if (score >= need && score > (cands[cand] ?: -99)) cands[cand] = score
        }
        for (i in typed.indices) {
            // حرف جار بدل الحرف المضغوط (الغلطة الأشيع عندك)
            for (nb in neighbors(typed[i])) {
                val repl = if (typed[i].isUpperCase()) nb.uppercaseChar() else nb
                add(typed.substring(0, i) + repl + typed.substring(i + 1), when (typed.length) { 3 -> 20; 4 -> 15; else -> 10 })
            }
            // حرف زايد انضغط بالغلط
            if (typed.length >= 5) add(typed.substring(0, i) + typed.substring(i + 1), 10)
            // حرفان متبدّلان
            if (typed.length >= 4 && i + 1 < typed.length)
                add(typed.substring(0, i) + typed[i + 1] + typed[i] + typed.substring(i + 2), 15)
        }
        // حرف ناقص: نجرب حروف جيران الحرفين اللي حول الفراغ فقط
        for (i in if (typed.length >= 4) 0..typed.length else IntRange.EMPTY) {
            val adj = HashSet<Char>()
            if (i > 0) { adj += neighbors(typed[i - 1]); adj += typed[i - 1].lowercaseChar() }
            if (i < typed.length) { adj += neighbors(typed[i]); adj += typed[i].lowercaseChar() }
            for (ch in adj) add(typed.substring(0, i) + ch + typed.substring(i), 15)
        }
        val ranked = cands.entries.sortedByDescending { it.value }
        val top = ranked.firstOrNull()
        val second = ranked.getOrNull(1)
        if (top != null && (second == null || top.value - second.value >= 5)) {
            val fixed = top.key
            return if (typed[0].isUpperCase()) fixed.replaceFirstChar { it.uppercaseChar() } else fixed
        }
        // خطآن جاران بنفس الكلمة (إصبعان انحرفا): نمسح القاموس عن كلمة بنفس الطول
        // تختلف بحرفين، وكل حرف مضغوط جار الحرف الصح
        if (typed.length >= 5) {
            val two = HashMap<String, Int>()
            val bases = ArrayList<Pair<String, String>>()   // سابقة to أصل الكلمة
            bases += "" to typed
            for (pre in PREFIXES) if (typed.startsWith(pre) && typed.length - pre.length >= 4)
                bases += pre to typed.substring(pre.length)
            for ((pre, baseWord) in bases) {
                val nb = norm(baseWord)
                sortedWords()   // يبني فهرس الطول إذا تغيّر القاموس
                for ((word, nw, freq) in byLength[nb.length].orEmpty()) {
                    if (freq < 2) continue
                    var diffs = 0; var ok = true
                    for (i in nb.indices) if (nb[i] != nw[i]) {
                        diffs++
                        if (diffs > 2 || nw[i] !in neighbors(baseWord[i])) { ok = false; break }
                    }
                    if (ok && diffs == 2) {
                        val cand = pre + word
                        val score = freq * 10 - pre.length * 5
                        if (score > (two[cand] ?: -99)) two[cand] = score
                    }
                }
            }
            val tr = two.entries.sortedByDescending { it.value }
            val tTop = tr.firstOrNull()
            if (tTop != null && (tr.getOrNull(1) == null || tTop.value - tr[1].value >= 10))
                return if (typed[0].isUpperCase()) tTop.key.replaceFirstChar { it.uppercaseChar() } else tTop.key
        }
        // كلمتان ملزوقات بدون مسافة: نفصلها إذا الجزأين كلمات معروفة بوضوح
        if (typed.length >= 6) {
            var bestSplit: String? = null; var bestScore = -99; var secondScore = -99
            for (i in 2..typed.length - 2) {
                val a = typed.substring(0, i); val b = typed.substring(i)
                val sa = knownScore(a); val sb = knownScore(b)
                if (sa < 15 || sb < 15) continue
                val score = minOf(sa, sb) * 2 + sa + sb
                if (score > bestScore) { secondScore = bestScore; bestScore = score; bestSplit = "$a $b" }
                else if (score > secondScore) secondScore = score
            }
            if (bestSplit != null && bestScore - secondScore >= 10) return bestSplit
        }
        return null
    }

    /** أفضل تصحيح لكلمة غير معروفة (فرق حرف واحد)، أو null إذا ماكو مرشح واضح */
    fun correction(c: Context, typed: String): String? {
        ensure(c)
        if (typed.length < 3 || typed in map) return null
        val nt = norm(typed)
        val cands = sortedWords().filter { near(nt, it.second) }
            .map { it.first to it.third }
        val top = cands.firstOrNull() ?: return null
        // إذا اكو مرشح ثاني بنفس القوة تقريباً ما نصحح حتى ما نخرب المعنى
        val second = cands.getOrNull(1)
        if (second != null && second.second >= top.second && top.second < 5) return null
        return top.first
    }

    /** الكلمات اللي تعلمها منك (مو كلمات القاموس الأساسي) */
    fun personalWords(c: Context): List<String> {
        ensure(c)
        return map.entries.filter { it.value > 1 }.sortedByDescending { it.value }.map { it.key }.take(300)
    }

    /** يستبدل القاموس الشخصي بقائمة جديدة (من شاشة الإعدادات) */
    fun setPersonal(c: Context, words: List<String>) {
        ensure(c)
        val keep = words.map { it.trim() }.filter { it.length in 2..24 }.toSet()
        val remove = map.entries.filter { it.value > 1 && it.key !in keep }.map { it.key }
        remove.forEach { map.remove(it) }
        keep.forEach { if ((map[it] ?: 0) <= 1) map[it] = 3 }
        mapChanged()
        rebuildNorm()
        save(c, force = true)
    }

    /**
     * فك الكتابة بالتمرير: path = الحروف اللي مر عليها الإصبع بالترتيب.
     * نرشح كلمات تبدأ وتنتهي بنفس الحرفين وحروفها تظهر بالمسار بالترتيب.
     */
    fun glide(c: Context, path: List<String>): List<String> {
        ensure(c)
        if (path.size < 2) return emptyList()
        val seq = path.map { norm(it) }
        val arabic = (seq.first().firstOrNull()?.code ?: 0) in 0x0600..0x06FF
        val scored = ArrayList<Pair<String, Double>>()
        for ((word, w, freq) in sortedWords()) {
            if (w.length < 2 || w.length > 14) continue
            val wArabic = w.first().code in 0x0600..0x06FF
            if (wArabic != arabic) continue
            if (w.first().toString() != seq.first()) continue
            if (w.last().toString() != seq.last() && (seq.size < 2 || w.last().toString() != seq[seq.size - 2])) continue
            var i = 0; var matched = 0
            for (ch in w) {
                var found = false
                while (i < seq.size) {
                    if (seq[i] == ch.toString()) { found = true; i++; break }
                    i++
                }
                if (found) matched++ else break
            }
            val missing = w.length - matched
            if (missing > 2) continue
            val score = matched * 10.0 - missing * 16.0 - kotlin.math.abs(seq.size - w.length) * 1.5 +
                minOf(freq, 30) * 0.4
            scored += word to score
        }
        return scored.sortedByDescending { it.second }.map { it.first }.distinct().take(3)
    }

    /** تكملة للكلمة، وإذا قليلة نضيف تصحيح (فرق حرف واحد) */
    fun suggest(c: Context, typed: String): List<String> {
        ensure(c)
        if (typed.isEmpty()) return emptyList()
        val nt = norm(typed)
        val sorted = sortedWords()
        val out = sorted.asSequence().filter { it.first != typed && it.second.startsWith(nt) }
            .take(3).map { it.first }.toMutableList()
        if (out.size < 3 && typed.length >= 3 && typed !in map)
            out += sorted.asSequence().filter { it.first !in out && it.first != typed && near(nt, it.second) }
                .take(3 - out.size).map { it.first }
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
