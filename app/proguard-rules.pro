# JNI: أسماء TinyAsr ودوالها الأصلية لازم تبقى مثل ما هي حتى يلقاها الجسر الأصلي
-keep class com.lightkb.keyboard.TinyAsr { *; }
-keepclassmembers class com.lightkb.keyboard.TinyAsr {
    native <methods>;
}
