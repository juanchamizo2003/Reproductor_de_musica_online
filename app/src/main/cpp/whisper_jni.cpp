// Puente entre la app (Kotlin) y Whisper: carga el modelo, escucha el audio y devuelve
// los fragmentos con sus tiempos como JSON: [{"t0":ms,"t1":ms,"x":"texto"}, ...]
#include <jni.h>
#include <atomic>
#include <string>
#include "whisper.h"
#include <android/log.h>
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, "JDCT-IA", __VA_ARGS__)

static std::atomic<int> g_progress{0};
static std::atomic<bool> g_abort{false};

static std::string json_escape(const char *s) {
    std::string o;
    for (const char *p = s; *p; ++p) {
        unsigned char c = (unsigned char) *p;
        switch (c) {
            case '"': o += "\\\""; break;
            case '\\': o += "\\\\"; break;
            case '\n': o += "\\n"; break;
            case '\r': break;
            case '\t': o += ' '; break;
            default:
                if (c < 0x20) o += ' '; else o += (char) c;
        }
    }
    return o;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_jdct_reproductor_ai_WhisperNative_initContext(JNIEnv *env, jobject, jstring path) {
    const char *p = env->GetStringUTFChars(path, nullptr);
    whisper_context_params cp = whisper_context_default_params();
    cp.use_gpu = false;
    whisper_context *ctx = whisper_init_from_file_with_params(p, cp);
    env->ReleaseStringUTFChars(path, p);
    return (jlong) ctx;
}

extern "C" JNIEXPORT void JNICALL
Java_com_jdct_reproductor_ai_WhisperNative_freeContext(JNIEnv *, jobject, jlong ptr) {
    if (ptr != 0) whisper_free((whisper_context *) ptr);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_jdct_reproductor_ai_WhisperNative_progress(JNIEnv *, jobject) { return g_progress.load(); }

extern "C" JNIEXPORT void JNICALL
Java_com_jdct_reproductor_ai_WhisperNative_abort(JNIEnv *, jobject) { g_abort.store(true); }

// se llama al empezar un trabajo (antes de leer el audio), para que «Detener» funcione en todo momento
extern "C" JNIEXPORT void JNICALL
Java_com_jdct_reproductor_ai_WhisperNative_resetAbort(JNIEnv *, jobject) { g_abort.store(false); g_progress.store(0); }

extern "C" JNIEXPORT jbyteArray JNICALL
Java_com_jdct_reproductor_ai_WhisperNative_transcribe(JNIEnv *env, jobject, jlong ptr, jfloatArray audio,
                                                      jstring lang, jint threads, jint maxLen, jint audioCtx) {
    whisper_context *ctx = (whisper_context *) ptr;
    if (ctx == nullptr) return env->NewByteArray(0);
    const char *lp = env->GetStringUTFChars(lang, nullptr);
    std::string language(lp);
    env->ReleaseStringUTFChars(lang, lp);

    whisper_full_params wp = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    wp.print_realtime = false;
    wp.print_progress = false;
    wp.print_timestamps = false;
    wp.print_special = false;
    wp.translate = false;
    wp.language = language.c_str();
    wp.n_threads = threads;
    wp.no_context = true;
    wp.single_segment = false;
    wp.suppress_blank = true;
    // con música la IA tendía a escribir «[Música]» en vez de lo que se canta: esas marcas quedan prohibidas
    wp.suppress_nst = true;
    // fragmentos cortos (más o menos una línea de canción) con tiempos por palabra
    wp.token_timestamps = maxLen > 0;
    wp.max_len = maxLen;
    wp.split_on_word = true;
    // contexto de audio más corto = el «oído» de la IA trabaja con menos datos: mucho más rápido
    if (audioCtx > 0) wp.audio_ctx = audioCtx;
    // con música la IA a veces «duda» y reescribe el mismo pedazo hasta 6 veces probando 5 versiones cada vez:
    // eso era lo que más tardaba. Ahora una sola versión y como mucho 3 intentos (sincronizar: 1).
    // audioCtx = -1: modo cuidadoso (los valores de siempre, para un segundo intento)
    if (audioCtx >= 0) {
        wp.greedy.best_of = 1;
        wp.temperature_inc = audioCtx > 0 ? 0.0f : 0.4f;
    }
    wp.progress_callback = [](whisper_context *, whisper_state *, int p, void *) { g_progress.store(p); };
    wp.abort_callback = [](void *) -> bool { return g_abort.load(); };
    g_progress.store(0);
    if (g_abort.load()) return env->NewByteArray(0);

    jsize n = env->GetArrayLength(audio);
    jfloat *data = env->GetFloatArrayElements(audio, nullptr);
    int rc = whisper_full(ctx, wp, data, n);
    env->ReleaseFloatArrayElements(audio, data, JNI_ABORT);
    LOGI("whisper_full rc=%d segs=%d audio=%d lang=%s ctx=%d", rc, rc == 0 ? whisper_full_n_segments(ctx) : -1, (int) n, language.c_str(), (int) audioCtx);
    if (rc != 0) return env->NewByteArray(0);

    std::string out = "[";
    const int segs = whisper_full_n_segments(ctx);
    for (int i = 0; i < segs; ++i) {
        const char *text = whisper_full_get_segment_text(ctx, i);
        int64_t t0 = whisper_full_get_segment_t0(ctx, i) * 10;
        int64_t t1 = whisper_full_get_segment_t1(ctx, i) * 10;
        if (i > 0) out += ",";
        out += "{\"t0\":" + std::to_string(t0) + ",\"t1\":" + std::to_string(t1) + ",\"x\":\"" + json_escape(text) + "\"}";
    }
    out += "]";
    g_progress.store(100);
    jbyteArray arr = env->NewByteArray((jsize) out.size());
    env->SetByteArrayRegion(arr, 0, (jsize) out.size(), (const jbyte *) out.data());
    return arr;
}
