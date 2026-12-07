package com.jdct.reproductor.ai

import android.os.Build
import java.io.File

/** Puente con el motor de Whisper (whisper.cpp, licencia MIT). */
object WhisperNative {
    @Volatile private var loaded: Boolean? = null

    /** Carga el motor: la versión rápida si el procesador la soporta (fp16), si no la compatible. */
    fun load(): Boolean {
        loaded?.let { return it }
        val ok = runCatching {
            val fp16 = Build.SUPPORTED_ABIS.firstOrNull() == "arm64-v8a" &&
                runCatching { File("/proc/cpuinfo").readText() }.getOrDefault("").contains("fphp")
            if (fp16) runCatching { System.loadLibrary("whisper_v8fp16_va") }.getOrElse { System.loadLibrary("whisper") }
            else System.loadLibrary("whisper")
        }.isSuccess
        loaded = ok
        return ok
    }

    external fun initContext(path: String): Long
    external fun freeContext(ptr: Long)
    external fun transcribe(ptr: Long, audio: FloatArray, lang: String, threads: Int, maxLen: Int, audioCtx: Int): ByteArray
    external fun progress(): Int
    external fun abort()
    external fun resetAbort()
}
