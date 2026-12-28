/* جسر JNI بين Kotlin ومكتبة TinyASR (C API).
 * المؤشرات تمر كـ jlong، والنصوص JSON ترجع كـ String.
 * كل دالة تتحمل 0/NULL حتى ما يطيح التطبيق إذا فشل التحميل. */
#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include "tinyasr.h"

static char last_err[512] = "";

static jstring to_jstring(JNIEnv *env, const char *s) {
    return (*env)->NewStringUTF(env, s ? s : "");
}

JNIEXPORT jlong JNICALL
Java_com_lightkb_keyboard_TinyAsr_nativeLoad(JNIEnv *env, jobject thiz,
                                             jstring asr_path, jstring vad_path) {
    (void) thiz;
    const char *asr = (*env)->GetStringUTFChars(env, asr_path, NULL);
    const char *vad = (*env)->GetStringUTFChars(env, vad_path, NULL);
    last_err[0] = '\0';
    tinyasr_models *m = tinyasr_load_file(asr, vad, last_err, sizeof last_err);
    (*env)->ReleaseStringUTFChars(env, asr_path, asr);
    (*env)->ReleaseStringUTFChars(env, vad_path, vad);
    if (m) tinyasr_set_threads(m, 2);
    return (jlong) (intptr_t) m;
}

JNIEXPORT jstring JNICALL
Java_com_lightkb_keyboard_TinyAsr_nativeLastError(JNIEnv *env, jobject thiz) {
    (void) thiz;
    return to_jstring(env, last_err);
}

JNIEXPORT jlong JNICALL
Java_com_lightkb_keyboard_TinyAsr_nativeSessionNew(JNIEnv *env, jobject thiz,
                                                   jlong models, jstring lang) {
    (void) thiz;
    if (!models) return 0;
    const char *l = (*env)->GetStringUTFChars(env, lang, NULL);
    last_err[0] = '\0';
    /* clock=NULL, beam=0 (الافتراضي 4), low_cpu=0 */
    tinyasr_session *s = tinyasr_session_new(
        (const tinyasr_models *) (intptr_t) models, l, NULL, 0, 0,
        last_err, sizeof last_err);
    (*env)->ReleaseStringUTFChars(env, lang, l);
    return (jlong) (intptr_t) s;
}

JNIEXPORT jstring JNICALL
Java_com_lightkb_keyboard_TinyAsr_nativePush(JNIEnv *env, jobject thiz,
                                             jlong session, jfloatArray pcm) {
    (void) thiz;
    if (!session) return to_jstring(env, "[]");
    jsize n = (*env)->GetArrayLength(env, pcm);
    jfloat *buf = (*env)->GetFloatArrayElements(env, pcm, NULL);
    const char *json = tinyasr_session_push(
        (tinyasr_session *) (intptr_t) session, buf, (size_t) n);
    jstring out = to_jstring(env, json);
    (*env)->ReleaseFloatArrayElements(env, pcm, buf, JNI_ABORT);
    return out;
}

JNIEXPORT jstring JNICALL
Java_com_lightkb_keyboard_TinyAsr_nativeFinish(JNIEnv *env, jobject thiz, jlong session) {
    (void) thiz;
    if (!session) return to_jstring(env, "[]");
    return to_jstring(env, tinyasr_session_finish((tinyasr_session *) (intptr_t) session));
}

JNIEXPORT void JNICALL
Java_com_lightkb_keyboard_TinyAsr_nativeSessionFree(JNIEnv *env, jobject thiz, jlong session) {
    (void) env; (void) thiz;
    if (session) tinyasr_session_free((tinyasr_session *) (intptr_t) session);
}

JNIEXPORT void JNICALL
Java_com_lightkb_keyboard_TinyAsr_nativeFree(JNIEnv *env, jobject thiz, jlong models) {
    (void) env; (void) thiz;
    if (models) tinyasr_free((tinyasr_models *) (intptr_t) models);
}
