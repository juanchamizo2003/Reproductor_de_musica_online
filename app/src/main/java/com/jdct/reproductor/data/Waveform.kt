package com.jdct.reproductor.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Ondas de la canción para la barra de tiempo.
 * Lee solo un pedacito en 64 puntos de la canción (no la decodifica completa), así va rápido
 * hasta en celulares antiguos. Se guarda en caché para no volver a calcularla.
 */
object Waveform {
    const val N = 64
    private val mem = LruCache<Long, FloatArray>(80)
    private val lock = Mutex()

    /** Onda aproximada mientras se calcula la real. */
    fun pseudo(id: Long): FloatArray {
        val r = Random(id * 104729 + 7919)
        var v = 0.55f
        val out = FloatArray(N) { i ->
            v = (v + (r.nextFloat() - 0.5f) * 0.38f).coerceIn(0.18f, 1f)
            val env = minOf(1f, (i + 1) / 7f, (N - i) / 6f) * 0.8f + 0.2f
            max(0.08f, v * env * (0.72f + r.nextFloat() * 0.28f))
        }
        val m = out.max()
        return FloatArray(N) { max(0.14f, (out[it] / m).pow(0.8f)) }
    }

    private fun cacheFile(id: Long) = File(Store.filesDir, "waves/$id.w")

    suspend fun load(ctx: Context, s: Song): FloatArray? = if (Online.isOnline(s.id)) null else withContext(Dispatchers.IO) {
        mem.get(s.id)?.let { return@withContext it }
        lock.withLock {
            mem.get(s.id)?.let { return@withLock it }
            val f = cacheFile(s.id)
            val cached = runCatching { f.readText().split(',').map { it.toFloat() }.toFloatArray() }.getOrNull()
            val w = if (cached != null && cached.size == N) cached else runCatching { decode(ctx, s) }.getOrNull()?.also { arr ->
                runCatching { f.parentFile?.mkdirs(); f.writeText(arr.joinToString(",")) }
            }
            if (w != null) mem.put(s.id, w)
            w
        }
    }

    private fun decode(ctx: Context, s: Song): FloatArray? {
        val ex = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            ex.setDataSource(ctx, s.uri, null)
            val ti = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            ex.selectTrack(ti)
            val fmt = ex.getTrackFormat(ti)
            val mime = fmt.getString(MediaFormat.KEY_MIME) ?: return null
            val durUs = if (fmt.containsKey(MediaFormat.KEY_DURATION)) fmt.getLong(MediaFormat.KEY_DURATION) else s.durationMs * 1000
            if (durUs <= 0) return null
            val c = MediaCodec.createDecoderByType(mime)
            codec = c
            c.configure(fmt, null, null, 0)
            c.start()
            val info = MediaCodec.BufferInfo()
            val rms = DoubleArray(N)
            for (b in 0 until N) {
                ex.seekTo(durUs * b / N + durUs / (2 * N), MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                c.flush()
                var got = 0
                var sum = 0.0
                var guard = 0
                var ended = false
                while (got < 4096 && guard < 80 && !ended) {
                    guard++
                    val i = c.dequeueInputBuffer(2000)
                    if (i >= 0) {
                        val buf = c.getInputBuffer(i)
                        val n = if (buf != null) ex.readSampleData(buf, 0) else -1
                        if (n < 0) c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        else { c.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                    val o = c.dequeueOutputBuffer(info, 2000)
                    if (o >= 0) {
                        val ob = c.getOutputBuffer(o)
                        if (ob != null && info.size > 0) {
                            ob.position(info.offset); ob.limit(info.offset + info.size)
                            val sb = ob.slice().order(ByteOrder.nativeOrder()).asShortBuffer()
                            while (sb.hasRemaining() && got < 8192) { val v = sb.get().toDouble(); sum += v * v; got++ }
                        }
                        c.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) ended = true
                    }
                }
                rms[b] = if (got > 0) sqrt(sum / got) else 0.0
            }
            val m = rms.max().takeIf { it > 0 } ?: return null
            return FloatArray(N) { max(0.1f, (rms[it] / m).toFloat().pow(0.8f)) }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { ex.release() }
        }
    }
}
