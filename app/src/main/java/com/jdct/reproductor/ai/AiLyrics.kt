package com.jdct.reproductor.ai

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.jdct.reproductor.data.LrcLine
import com.jdct.reproductor.data.LyricsRepo
import com.jdct.reproductor.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import java.nio.ByteOrder

/** Modelos de Whisper que se pueden descargar (gratis, desde el repositorio oficial de whisper.cpp). */
enum class AiModel(val key: String, val label: String, val desc: String, val file: String, val mb: Int) {
    TINY("super", "Súper rápido", "El más liviano (3 a 4 veces más rápido). Ideal para sincronizar una letra que ya tienes.", "ggml-tiny-q5_1.bin", 31),
    FAST("rapido", "Rápido", "Más liviano y veloz. Bien para letras claras.", "ggml-base-q5_1.bin", 57),
    GOOD("preciso", "Preciso", "Entiende mejor el español y las voces con música.", "ggml-small-q5_1.bin", 181);
    val url get() = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/$file"
}

data class Seg(val t0: Long, val t1: Long, val text: String)

/**
 * Letras con IA sin internet (Whisper en el teléfono):
 *  · escribir la letra escuchando la canción (sirve para mezclas, remixes y versiones modificadas)
 *  · sincronizar una letra que ya existe pero no tiene tiempos (lo más preciso)
 */
object AiLyrics {
    private fun dir(ctx: Context) = File(ctx.filesDir, "whisper").apply { mkdirs() }
    fun file(ctx: Context, m: AiModel) = File(dir(ctx), m.file)
    /** El modelo instalado (si hay dos, el preciso). */
    fun installed(ctx: Context): AiModel? = AiModel.entries.reversed().firstOrNull { has(ctx, it) }
    /** El más rápido que haya (para sincronizar: ahí basta con reconocer algunas palabras). */
    fun fastest(ctx: Context): AiModel? = AiModel.entries.firstOrNull { has(ctx, it) }
    private fun has(ctx: Context, m: AiModel) = file(ctx, m).let { f -> f.exists() && f.length() > 1_000_000 }
    fun remove(ctx: Context, m: AiModel) { file(ctx, m).delete(); if (loadedPath == file(ctx, m).path) unload() }

    /** Descarga el modelo una sola vez. onProgress recibe 0–100. */
    suspend fun download(ctx: Context, m: AiModel, onProgress: (Int) -> Unit) = withContext(Dispatchers.IO) {
        val part = File(dir(ctx), m.file + ".part")
        val conn = URL(m.url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 15_000; conn.readTimeout = 30_000
        conn.setRequestProperty("User-Agent", "Musica (reproductor local)")
        try {
            if (conn.responseCode !in 200..299) error("El servidor respondió ${conn.responseCode}")
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: (m.mb * 1_048_576L)
            var got = 0L; var last = -1
            conn.inputStream.use { inp -> part.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = inp.read(buf); if (n < 0) break
                    out.write(buf, 0, n); got += n
                    val p = (got * 100 / total).toInt().coerceIn(0, 100)
                    if (p != last) { last = p; onProgress(p) }
                }
            } }
            if (got < 1_000_000) error("Descarga incompleta")
            part.renameTo(file(ctx, m))
        } finally { conn.disconnect(); part.delete() }
    }

    // ---------- motor ----------
    private var ctxPtr = 0L
    private var loadedPath: String? = null
    private fun unload() { if (ctxPtr != 0L) WhisperNative.freeContext(ctxPtr); ctxPtr = 0L; loadedPath = null }
    private fun ensure(ctx: Context, quick: Boolean): Boolean {
        // para escribir se usa la IA que la persona eligió (si está descargada); para sincronizar, la más rápida
        val pref = AiModel.entries.firstOrNull { it.key == com.jdct.reproductor.data.Store.settings.value.aiPref }?.takeIf { has(ctx, it) }
        val m = (if (quick) fastest(ctx) else pref ?: installed(ctx)) ?: return false
        if (!WhisperNative.load()) return false
        val path = file(ctx, m).path
        if (ctxPtr != 0L && loadedPath == path) return true
        unload()
        ctxPtr = WhisperNative.initContext(path)
        loadedPath = path
        return ctxPtr != 0L
    }
    fun progress(): Int = runCatching { WhisperNative.progress() }.getOrDefault(0)
    /** Cada «Detener» sube este número: los trabajos que empezaron antes se cancelan. */
    @Volatile private var gen = 0
    fun stop() { gen++; runCatching { WhisperNative.abort() } }

    /** Escucha la canción y devuelve fragmentos con tiempos (en ms). */
    /**
     * quick = modo rápido (para sincronizar): el modelo más liviano, «oído» más corto y el idioma ya dicho.
     * lang = idioma («es», «en») o «auto» (la IA lo adivina, tarda un poco más).
     */
    suspend fun transcribe(ctx: Context, s: Song, quick: Boolean = false, lang: String = "auto", careful: Boolean = false): List<Seg> = withContext(Dispatchers.Default) {
        val my = gen
        fun alive() = gen == my
        synchronized(this@AiLyrics) {
            if (!alive()) throw kotlinx.coroutines.CancellationException("detenido")
            if (!ensure(ctx, quick)) error("sin modelo")
            runCatching { WhisperNative.resetAbort() }
            // si tocan «Detener» desde aquí, el motor ya lo ve (aunque todavía esté leyendo el audio)
            if (!alive()) throw kotlinx.coroutines.CancellationException("detenido")
            val pcm = decode16k(ctx, s, alive = ::alive) ?: error("No se pudo leer el audio")
            if (!alive()) throw kotlinx.coroutines.CancellationException("detenido")
            // 4 hilos: en la mayoría de celulares son los núcleos rápidos; usar también los lentos frena todo
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
            val raw = WhisperNative.transcribe(ctxPtr, pcm, lang, threads, 48, if (careful) -1 else if (quick) 768 else 0).decodeToString()
            if (!alive()) throw kotlinx.coroutines.CancellationException("detenido")
            val arr = if (raw.isBlank()) JSONArray() else JSONArray(raw)
            val all = List(arr.length()) { i -> arr.getJSONObject(i) }.map { Seg(it.optLong("t0"), it.optLong("t1"), it.optString("x").trim()) }
            val kept = all.filter { it.text.isNotBlank() && !isNoise(it.text) }
            android.util.Log.i("JDCT-IA", "segmentos=${all.size} letra=${kept.size} ejemplo=${all.take(4).joinToString(" | ") { it.text }}")
            kept
        }
    }

    // «[Música]», «(aplausos)», «♪», «Subtítulos por…»: no son letra
    private fun isNoise(t: String): Boolean {
        val x = t.trim()
        if (x.matches(Regex("""^[\[(（].*[\])）]$"""))) return true
        if (x.replace(Regex("""[♪♫\s.…-]"""), "").isEmpty()) return true
        return Regex("""(?i)subt[ií]tul|suscr[ií]b|amara\.org|gracias por ver""").containsMatchIn(x)
    }

    /** Escribe la letra desde el audio: cada fragmento es una línea con su tiempo. */
    suspend fun writeFromAudio(ctx: Context, s: Song): String? {
        // el idioma sale del nombre de la canción (así no pierde tiempo adivinándolo)
        var segs = transcribe(ctx, s, lang = nameLang(s.title + " " + s.artist))
        // entendió muy poco a la primera: un segundo intento con más cuidado (más lento, pero solo cuando hace falta)
        if (segs.size < 6) transcribe(ctx, s, lang = "auto", careful = true).let { if (it.size > segs.size) segs = it }
        if (segs.isEmpty()) return null
        return LyricsRepo.build(segs.map { LrcLine(it.t0, it.text.replace(Regex("""\s+"""), " ")) })
    }

    /**
     * Sincroniza una letra que ya existe (sin tiempos): la IA escucha la canción y ubica cada línea
     * donde se canta. Las líneas que no reconoce quedan en medio de sus vecinas.
     */
    /** precise = con la IA elegida para escribir (más lenta y más exacta), en vez de la más rápida. */
    suspend fun syncExisting(ctx: Context, s: Song, lines: List<String>, precise: Boolean = false): String? {
        val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return null
        // sincronizar es mucho más fácil que escribir: modo rápido y con el idioma de la letra
        var segs = transcribe(ctx, s, quick = !precise, lang = guessLang(clean))
        if (segs.size < 3) segs = transcribe(ctx, s, lang = guessLang(clean), careful = true)
        if (segs.isEmpty()) return null
        // palabras escuchadas con su tiempo aproximado
        val words = ArrayList<Pair<String, Long>>()
        segs.forEach { sg ->
            val ws = sg.text.split(Regex("""\s+""")).filter { it.isNotBlank() }
            val total = ws.sumOf { it.length }.coerceAtLeast(1)
            var acc = 0
            ws.forEach { w -> words += norm(w) to (sg.t0 + (sg.t1 - sg.t0) * acc / total); acc += w.length }
        }
        val times = arrayOfNulls<Long>(clean.size)
        var p = 0
        clean.forEachIndexed { i, line ->
            val lw = line.split(Regex("""\s+""")).map(::norm).filter { it.isNotEmpty() }.take(5)
            if (lw.isEmpty()) return@forEachIndexed
            var best = -1; var bestScore = 0
            val end = minOf(words.size, p + 400)
            for (j in p until end) {
                var sc = 0
                for (k in lw.indices) { val w = words.getOrNull(j + k)?.first ?: break; if (close(w, lw[k])) sc++ }
                if (sc > bestScore) { bestScore = sc; best = j }
                if (sc == lw.size) break
            }
            val need = if (lw.size <= 2) 1 else 2
            if (best >= 0 && bestScore >= need) { times[i] = words[best].second; p = best + 1 }
        }
        // rellenar las que no se reconocieron entre sus vecinas (y que nunca vayan hacia atrás)
        val known = times.indices.filter { times[it] != null }
        if (known.size < maxOf(2, clean.size / 4)) return null
        val out = LongArray(clean.size)
        for (i in clean.indices) {
            out[i] = times[i] ?: run {
                val a = known.lastOrNull { it < i }; val b = known.firstOrNull { it > i }
                when {
                    a != null && b != null -> times[a]!! + (times[b]!! - times[a]!!) * (i - a) / (b - a)
                    a != null -> times[a]!! + (i - a) * 3000L
                    b != null -> (times[b]!! - (b - i) * 3000L).coerceAtLeast(0)
                    else -> i * 3000L
                }
            }
            if (i > 0 && out[i] < out[i - 1]) out[i] = out[i - 1] + 300
        }
        return LyricsRepo.build(clean.mapIndexed { i, t -> LrcLine(out[i], t) })
    }

    /** Idioma por el nombre de la canción («Sufriendo de Amor» → español). Si no está claro, la IA lo adivina. */
    fun nameLang(name: String): String {
        val t = " " + name.lowercase().replace(Regex("""[^\p{L}' ]"""), " ") + " "
        val es = listOf(" de ", " la ", " el ", " que ", " me ", " te ", " mi ", " tu ", " amor ", " no ", " y ", " en ", " los ", " las ", " por ", " sin ", " con ", " una ").count { t.contains(it) } +
            (if (Regex("[áéíóúñ]").containsMatchIn(t)) 1 else 0)
        val en = listOf(" the ", " you ", " love ", " my ", " me ", " i ", " your ", " and ", " of ", " in ", " it ", " baby ", " don't ").count { t.contains(it) }
        return when { es >= 1 && en == 0 -> "es"; en >= 1 && es == 0 -> "en"; else -> "auto" }
    }

    /** Idioma de la letra (así la IA no pierde tiempo adivinándolo). */
    fun guessLang(lines: List<String>): String {
        val t = " " + lines.joinToString(" ").lowercase() + " "
        val es = listOf(" que ", " de ", " la ", " el ", " y ", " no ", " me ", " te ", " mi ", " tu ", " con ", " por ", " para ", " amor ").count { t.contains(it) } +
            (if (Regex("[áéíóúñ¿¡]").containsMatchIn(t)) 3 else 0)
        val en = listOf(" the ", " and ", " you ", " i ", " my ", " me ", " to ", " is ", " it ", " love ", " baby ").count { t.contains(it) }
        return when { es >= en + 2 -> "es"; en >= es + 2 -> "en"; else -> "auto" }
    }

    private fun norm(w: String) = Normalizer.normalize(w.lowercase(), Normalizer.Form.NFD).replace(Regex("""\p{M}+"""), "").replace(Regex("""[^a-z0-9ñ]"""), "")
    private fun close(a: String, b: String): Boolean {
        if (a == b) return a.isNotEmpty()
        if (a.length < 4 || b.length < 4) return false
        if (kotlin.math.abs(a.length - b.length) > 1) return false
        var diff = 0; var i = 0; var j = 0
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) { i++; j++ } else { diff++; if (diff > 1) return false; if (a.length > b.length) i++ else if (b.length > a.length) j++ else { i++; j++ } }
        }
        return diff + (a.length - i) + (b.length - j) <= 1
    }

    // ---------- audio: cualquier formato → 16 kHz mono ----------
    private fun decode16k(ctx: Context, s: Song, maxSec: Int = 900, alive: () -> Boolean = { true }): FloatArray? {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(ctx, s.uri, null)
            val track = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            ex.selectTrack(track)
            val fmt = ex.getTrackFormat(track)
            val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0); codec.start()
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val mono = FloatArrayBuilder()
            val info = MediaCodec.BufferInfo()
            var inDone = false; var outDone = false
            val maxSamples = maxSec.toLong() * 48_000
            while (!outDone) {
                if (!alive()) { codec.stop(); codec.release(); return null }
                if (!inDone) {
                    val ii = codec.dequeueInputBuffer(10_000)
                    if (ii >= 0) {
                        val buf = codec.getInputBuffer(ii)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) { codec.queueInputBuffer(ii, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                        else { codec.queueInputBuffer(ii, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val oi = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    oi == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val of = codec.outputFormat
                        rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    oi >= 0 -> {
                        val ob = codec.getOutputBuffer(oi)!!.order(ByteOrder.LITTLE_ENDIAN)
                        val sb = ob.asShortBuffer()
                        val frames = (info.size / 2) / ch.coerceAtLeast(1)
                        for (f in 0 until frames) {
                            var sum = 0f
                            for (c in 0 until ch) sum += sb.get(f * ch + c) / 32768f
                            mono.add(sum / ch)
                        }
                        codec.releaseOutputBuffer(oi, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                        if (mono.size > maxSamples) outDone = true
                    }
                }
            }
            codec.stop(); codec.release()
            return resample(mono.toArray(), rate, 16_000)
        } catch (e: Exception) {
            return null
        } finally { ex.release() }
    }

    private fun resample(src: FloatArray, from: Int, to: Int): FloatArray {
        if (from == to || src.isEmpty()) return src
        val n = (src.size.toLong() * to / from).toInt()
        val out = FloatArray(n)
        val k = from.toDouble() / to
        for (i in 0 until n) {
            val x = i * k; val a = x.toInt(); val f = (x - a).toFloat()
            val s0 = src[a.coerceAtMost(src.size - 1)]; val s1 = src[(a + 1).coerceAtMost(src.size - 1)]
            out[i] = s0 + (s1 - s0) * f
        }
        return out
    }

    private class FloatArrayBuilder {
        private var a = FloatArray(1 shl 20); var size = 0; private set
        fun add(v: Float) { if (size == a.size) a = a.copyOf(a.size * 2); a[size++] = v }
        fun toArray() = a.copyOf(size)
    }
}
