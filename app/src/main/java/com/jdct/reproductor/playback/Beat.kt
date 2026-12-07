package com.jdct.reproductor.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ritmo de la canción para los efectos del reproductor Futurista.
 * El audio se analiza dentro del propio reproductor (sin micrófono ni permisos) y cada cuadro
 * se programa para la hora en que realmente va a sonar.
 */
object Beat {
    const val N = 48
    private const val LATENCY = 180_000_000L
    /** Cuántas pantallas usan el ritmo; si es 0 no se analiza nada (ahorra batería). */
    val users = AtomicInteger(0)
    private class Frame(val at: Long, val bands: FloatArray, val bass: Float)
    private val q = ArrayDeque<Frame>()
    private var lastAt = 0L
    private var cur: Frame? = null
    private val lock = Any()

    fun reset() = synchronized(lock) { q.clear(); lastAt = 0L; cur = null }

    fun push(bands: FloatArray, bass: Float, durNs: Long) = synchronized(lock) {
        val now = System.nanoTime()
        val at = max(now + LATENCY, lastAt + durNs)
        lastAt = at
        if (q.size > 300) q.removeFirst()
        q.addLast(Frame(at, bands, bass))
    }

    /** Copia en [out] lo que suena ahora y devuelve la fuerza del bajo (0..1), o -1 si no hay datos. */
    fun sample(out: FloatArray): Float = synchronized(lock) {
        val now = System.nanoTime()
        while (q.isNotEmpty() && q.first().at <= now) cur = q.removeFirst()
        val c = cur ?: return -1f
        if (now - c.at > 400_000_000L) return -1f
        System.arraycopy(c.bands, 0, out, 0, N)
        c.bass
    }
}

@OptIn(UnstableApi::class)
class BeatSink : TeeAudioProcessor.AudioBufferSink {
    private val size = 1024
    private var rate = 44100
    private var ch = 2
    private var enc = C.ENCODING_PCM_16BIT
    private val win = FloatArray(size)
    private var n = 0
    private val re = FloatArray(size)
    private val im = FloatArray(size)
    private val hann = FloatArray(size) { (0.5 - 0.5 * cos(2 * PI * it / (size - 1))).toFloat() }
    private val edges = IntArray(Beat.N + 1) { i -> 1 + ((i.toDouble() / Beat.N).pow(2) * 260).toInt() }

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        rate = sampleRateHz.coerceAtLeast(8000); ch = channelCount.coerceAtLeast(1); enc = encoding; n = 0
        Beat.reset()
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (Beat.users.get() <= 0) return
        val b = buffer.duplicate().order(ByteOrder.nativeOrder())
        when (enc) {
            C.ENCODING_PCM_16BIT -> while (b.remaining() >= 2 * ch) {
                var s = 0f
                repeat(ch) { s += b.short / 32768f }
                add(s / ch)
            }
            C.ENCODING_PCM_FLOAT -> while (b.remaining() >= 4 * ch) {
                var s = 0f
                repeat(ch) { s += b.float }
                add(s / ch)
            }
            else -> return
        }
    }

    private fun add(v: Float) {
        win[n++] = v
        if (n == size) { analyze(); n = 0 }
    }

    private fun analyze() {
        for (i in 0 until size) { re[i] = win[i] * hann[i]; im[i] = 0f }
        fft(re, im)
        val bands = FloatArray(Beat.N)
        for (i in 0 until Beat.N) {
            val a = edges[i]
            val e = max(a + 1, edges[i + 1])
            var m = 0f
            for (k in a until e) m += sqrt(re[k] * re[k] + im[k] * im[k])
            bands[i] = level(m / (e - a))
        }
        var bass = 0f
        for (k in 1..8) bass += level(sqrt(re[k] * re[k] + im[k] * im[k]))
        Beat.push(bands, bass / 8f, size * 1_000_000_000L / rate)
    }

    /** Magnitud de la FFT -> 0..1 (de -65 dB a -10 dB). */
    private fun level(mag: Float): Float {
        val db = 20 * log10(mag / (size / 4f) + 1e-9f)
        return ((db + 65f) / 55f).coerceIn(0f, 1f)
    }

    private fun fft(x: FloatArray, y: FloatArray) {
        val nn = x.size
        var j = 0
        for (i in 1 until nn) {
            var bit = nn shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) { var t = x[i]; x[i] = x[j]; x[j] = t; t = y[i]; y[i] = y[j]; y[j] = t }
        }
        var len = 2
        while (len <= nn) {
            val ang = -2 * PI / len
            val wr = cos(ang).toFloat(); val wi = sin(ang).toFloat()
            var i = 0
            val h = len / 2
            while (i < nn) {
                var cr = 1f; var ci = 0f
                for (k in 0 until h) {
                    val ur = x[i + k]; val ui = y[i + k]
                    val vr = x[i + k + h] * cr - y[i + k + h] * ci
                    val vi = x[i + k + h] * ci + y[i + k + h] * cr
                    x[i + k] = ur + vr; y[i + k] = ui + vi
                    x[i + k + h] = ur - vr; y[i + k + h] = ui - vi
                    val nr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = nr
                }
                i += len
            }
            len = len shl 1
        }
    }
}
