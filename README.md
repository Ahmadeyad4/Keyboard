# كيبورد خفيف (Light Keyboard)

كيبورد أندرويد خفيف مكتوب بـ Kotlin، يُرسم بالكامل على Canvas (بدون مكتبات ثقيلة) حتى ما يعلّق.

## المميزات
- العربية + الإنجليزية (بزر 🌐)، وتقدر تضيف لغات من ملف `Layouts.kt`
- إيموجي: سحب يمين/يسار لتبديل المجموعة، وسحب عمودي للتصفح
- بحث بالإيموجي (عربي + English) وبالـ GIF: أيقونة 🔍 بأعلى اللوحة
- GIF من GIPHY
- تكبير/تصغير الحروف: Shift (ضغطتين = Caps Lock)
- تكبير/تصغير الكيبورد: أزرار A+ / A− أو من شاشة الإعدادات
- وضع ليلي تلقائي، اهتزاز خفيف، أرقام ورموز

## البناء
- ارفع المشروع ع GitHub، وبعدها Actions → Build APK → حمّل الـ APK من Artifacts.
- أو افتحه بـ Android Studio وشغّله.

## تفعيل الـ GIF
1. سوّي مفتاح مجاني من https://developers.giphy.com
2. بـ GitHub: Settings → Secrets and variables → Actions → New secret باسم `GIPHY_KEY`
3. محلياً: ضع `GIPHY_KEY=مفتاحك` بملف `gradle.properties`

## التوقيع
الـ release موقّع بمفتاح debug للتجربة. للنشر الحقيقي استخدم مفتاحك.
