package com.jdct.reproductor.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jdct.reproductor.data.Store
import java.io.File
import java.util.Locale

/**
 * Narrador del tutorial del inicio: lee en voz alta frases cortas con la voz que ya trae el teléfono
 * (sin internet ni descargas). Solo habla si la persona lo activó, si el teléfono no está en silencio
 * y si no está sonando música. Cada frase nueva corta la anterior.
 * Botón de pausa: mientras habla, la detiene; luego «repetir» vuelve a leer la frase de esa pantalla.
 *
 * La frase se genera completa en un archivo y luego se reproduce: en celulares lentos (p. ej. Samsung
 * de gama baja) la voz generada en vivo sale entrecortada. Las frases ya generadas se guardan, así que
 * repetir es instantáneo.
 */
object Narrator {
    private var tts: TextToSpeech? = null
    private var ready = false
    /** sin voz en español en este teléfono */
    var noVoice = false; private set
    private var pending: String? = null
    private var last: String? = null
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var appCtx: Context? = null
    /** la frase que se está generando ahora (si llega otra, esta ya no se reproduce) */
    private var want: String? = null

    /** ¿está hablando ahora (o preparando la frase)? (para el botón pausa / repetir) */
    var speaking by mutableStateOf(false); private set
    /** la última frase de la pantalla actual: la que repite el botón */
    var current by mutableStateOf<String?>(null); private set

    val on get() = Store.settings.value.narrate

    private fun init(ctx: Context) {
        if (tts != null) return
        appCtx = ctx.applicationContext
        tts = TextToSpeech(ctx.applicationContext) { st ->
            val t = tts ?: return@TextToSpeech
            if (st != TextToSpeech.SUCCESS) { noVoice = true; return@TextToSpeech }
            val r = t.setLanguage(Locale("es", "CO")).let { if (it < 0) t.setLanguage(Locale("es")) else it }
            if (r < 0) { noVoice = true; return@TextToSpeech }
            pickVoice(t)
            t.setSpeechRate(1.0f)
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { main.post { generated(id) } }
                @Deprecated("Deprecated in Java") override fun onError(id: String?) { main.post { failed(id) } }
                override fun onError(id: String?, errorCode: Int) { main.post { failed(id) } }
            })
            ready = true
            pending?.let { pending = null; speakNow(it) }
        }
    }

    /** Una voz en español instalada en el teléfono (las que necesitan internet se cortan con mala señal) */
    private fun pickVoice(t: TextToSpeech) {
        runCatching {
            val all = t.voices ?: return
            val es = all.filter { it.locale.language == "es" && !it.isNetworkConnectionRequired &&
                !it.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) }
            if (es.isEmpty()) return
            val pref = listOf("CO", "US", "MX", "419", "ES")
            val best = es.sortedWith(compareBy<Voice>({ v -> pref.indexOf(v.locale.country).let { if (it < 0) 99 else it } }, { -it.quality })).first()
            t.voice = best
        }
    }

    private fun dir(): File? = appCtx?.let { File(it.cacheDir, "narrador").apply { mkdirs() } }
    private fun fileFor(text: String): File? = dir()?.let { File(it, "v" + (text.hashCode().toLong() and 0xffffffffL) + ".wav") }

    private fun speakNow(text: String) {
        val t = tts ?: return
        stopPlayer()
        runCatching { t.stop() }   // la frase anterior que se estaba generando ya no hace falta
        want = text
        speaking = true
        val f = fileFor(text) ?: return fallback(text)
        if (f.exists() && f.length() > 1000) { play(f, text); return }
        val tmp = File(f.path + ".tmp")
        val id = text.hashCode().toString()
        val ok = runCatching { t.synthesizeToFile(text, Bundle(), tmp, id) == TextToSpeech.SUCCESS }.getOrDefault(false)
        if (!ok) fallback(text)
    }

    /** el archivo de la frase ya está listo: si sigue siendo la que se quiere, se reproduce */
    private fun generated(id: String?) {
        val text = want ?: return
        if (id != text.hashCode().toString()) return
        val f = fileFor(text) ?: return
        val tmp = File(f.path + ".tmp")
        if (tmp.exists()) tmp.renameTo(f)
        if (f.exists() && f.length() > 1000) play(f, text) else fallback(text)
    }

    private fun failed(id: String?) {
        val text = want ?: return
        if (id == text.hashCode().toString()) fallback(text)
    }

    /** si no se pudo generar el archivo: la voz en vivo de siempre */
    private fun fallback(text: String) {
        val t = tts ?: run { speaking = false; return }
        if (want != text) return
        want = null
        runCatching { t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "live") }
        // sin aviso de fin fiable en este modo: se calcula más o menos lo que dura
        val ms = 900L + text.length * 70L
        main.postDelayed({ if (want == null && player == null) speaking = false }, ms)
    }

    private fun play(f: File, text: String) {
        if (want != text) return
        stopPlayer()
        val mp = MediaPlayer()
        runCatching {
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setDataSource(f.path)
            mp.setOnCompletionListener { if (player === it) { player = null; speaking = false }; it.release() }
            mp.setOnErrorListener { p, _, _ -> if (player === p) { player = null; speaking = false }; p.release(); true }
            mp.prepare()
            player = mp
            speaking = true
            mp.start()
        }.onFailure { runCatching { mp.release() }; f.delete(); fallback(text) }
    }

    private fun stopPlayer() {
        player?.let { p -> player = null; runCatching { p.stop() }; runCatching { p.release() } }
    }

    /** Prepara la voz (así la primera frase no tarda) */
    fun warm(ctx: Context) = init(ctx)

    /** ¿El teléfono está en silencio o vibración? */
    fun silenced(ctx: Context): Boolean =
        (ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode != AudioManager.RINGER_MODE_NORMAL

    /** Lee una frase (si está activado). playing = está sonando música: entonces no habla. */
    fun say(ctx: Context, text: String?, playing: Boolean = false) {
        if (!on || text.isNullOrBlank()) return
        if (text == last) return   // la misma frase no se repite al volver a dibujar la pantalla
        last = text
        current = text
        if (playing || silenced(ctx)) { pause(); return }
        init(ctx)
        if (tts == null || !ready) { pending = text; return }
        speakNow(text)
    }

    /** Pausa: calla la frase actual (el botón pasa a «repetir») */
    fun pause() {
        pending = null; want = null; speaking = false
        stopPlayer(); runCatching { tts?.stop() }
    }

    /** Repetir: vuelve a leer desde el principio la frase de esta pantalla */
    fun replay(ctx: Context) {
        val text = current ?: return
        init(ctx)
        if (tts == null || !ready) { pending = text; return }
        speakNow(text)
    }

    fun stop() { last = null; pause() }

    fun setOn(ctx: Context, v: Boolean) {
        Store.updateSettings { it.copy(narrate = v) }
        if (!v) stop() else init(ctx)
    }
}
