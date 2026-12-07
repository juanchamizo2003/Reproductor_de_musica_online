package com.jdct.reproductor.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import com.jdct.reproductor.data.EQ_FREQS
import com.jdct.reproductor.data.Settings
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max

/** Ecualizador, refuerzo de graves, audio envolvente y volumen igualado, usando los efectos de Android. */
class AudioFx {
    private var session = 0
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var virt: Virtualizer? = null
    private var dyn: Any? = null

    fun attach(sessionId: Int, st: Settings) {
        if (sessionId == session && eq != null) { apply(st); return }
        release()
        session = sessionId
        if (sessionId == 0) return
        eq = runCatching { Equalizer(0, sessionId) }.getOrNull()
        bass = runCatching { BassBoost(0, sessionId) }.getOrNull()
        virt = runCatching { Virtualizer(0, sessionId) }.getOrNull()
        if (Build.VERSION.SDK_INT >= 28) dyn = runCatching { makeDyn(sessionId) }.getOrNull()
        apply(st)
    }

    private fun makeDyn(sessionId: Int): DynamicsProcessing {
        val cfg = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2,
            false, 0, false, 0, false, 0, true,
        ).build()
        val d = DynamicsProcessing(0, sessionId, cfg)
        // Limita las canciones muy fuertes y sube las suaves: volumen más parejo.
        d.setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -24f, 8f))
        return d
    }

    fun apply(st: Settings) {
        eq?.let { e ->
            runCatching {
                e.enabled = st.eqOn
                val n = e.numberOfBands.toInt()
                val range = e.bandLevelRange
                for (b in 0 until n) {
                    val f = max(e.getCenterFreq(b.toShort()) / 1000, 1)
                    val i = EQ_FREQS.indices.minByOrNull { abs(ln(EQ_FREQS[it].toDouble()) - ln(f.toDouble())) } ?: 0
                    val lvl = (st.eqBands.getOrElse(i) { 0 } * 100).coerceIn(range[0].toInt(), range[1].toInt())
                    e.setBandLevel(b.toShort(), lvl.toShort())
                }
            }
        }
        bass?.let { b -> runCatching { b.enabled = st.eqOn && st.bass > 0; if (b.strengthSupported) b.setStrength((st.bass * 10).toShort()) } }
        virt?.let { v -> runCatching { v.enabled = st.eqOn && st.virt > 0; if (v.strengthSupported) v.setStrength((st.virt * 10).toShort()) } }
        if (Build.VERSION.SDK_INT >= 28) (dyn as? DynamicsProcessing)?.let { d -> runCatching { d.enabled = st.normVol } }
    }

    fun release() {
        runCatching { eq?.release() }; eq = null
        runCatching { bass?.release() }; bass = null
        runCatching { virt?.release() }; virt = null
        if (Build.VERSION.SDK_INT >= 28) runCatching { (dyn as? DynamicsProcessing)?.release() }
        dyn = null
    }
}
