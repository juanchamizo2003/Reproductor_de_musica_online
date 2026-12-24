package com.jdct.reproductor.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.StreamInfo

/**
 * Escuchar antes de descargar: reproduce el audio de YouTube por internet con un reproductor
 * aparte (no toca la cola ni la biblioteca). Solo suena una vista previa a la vez.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
object YtPreview {
    var item by mutableStateOf<YtItem?>(null); private set
    var loading by mutableStateOf(false); private set
    var playing by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var posMs by mutableLongStateOf(0L); private set
    var durMs by mutableLongStateOf(0L); private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: ExoPlayer? = null
    private var job: Job? = null
    /** enlace del video → (dirección del audio, navegador a usar); las direcciones duran unas horas */
    private val resolved = HashMap<String, Pair<String, String>>()

    fun isOn(url: String) = item?.url == url

    /** Toca la misma canción: pausa / sigue. Otra canción: empieza esa. */
    fun toggle(ctx: Context, it: YtItem) {
        val p = player
        if (isOn(it.url) && p != null && error == null) { if (p.isPlaying) p.pause() else { if (p.playbackState == Player.STATE_ENDED) p.seekTo(0); p.play() }; return }
        start(ctx.applicationContext, it)
    }

    private fun start(app: Context, it: YtItem) {
        stop()
        item = it; loading = true; error = null; posMs = 0; durMs = it.durationSec * 1000
        job = scope.launch {
            try {
                val (url, ua) = resolved[it.url] ?: withContext(Dispatchers.IO) {
                    YtDownloader.init()
                    val info = StreamInfo.getInfo(ServiceList.YouTube, it.url)
                    val a = YtDownloader.pickAudio(info.audioStreams) ?: error("Sin audio")
                    val u = a.content
                    u to (if (YoutubeParsingHelper.isVisionOsStreamingUrl(u)) YoutubeParsingHelper.getVisionOsUserAgent(null) else YtDownloader.UA)
                }.also { r -> resolved[it.url] = r }
                if (item?.url != it.url) return@launch
                val http = DefaultHttpDataSource.Factory().setUserAgent(ua).setAllowCrossProtocolRedirects(true)
                val p = ExoPlayer.Builder(app)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(com.jdct.reproductor.playback.OnlineSource.chunked(http)))
                    // con el foco de audio, la música de la app se pausa sola mientras suena la vista previa
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
                    .build()
                p.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
                    override fun onPlaybackStateChanged(state: Int) {
                        if (state == Player.STATE_READY) { loading = false; if (p.duration > 0) durMs = p.duration }
                        if (state == Player.STATE_BUFFERING) loading = true
                        if (state == Player.STATE_ENDED) { loading = false; posMs = durMs }
                    }
                    override fun onPlayerError(e: PlaybackException) {
                        resolved.remove(it.url)   // la dirección pudo vencer: la próxima vez se pide otra
                        loading = false; playing = false; error = "No se pudo reproducir"
                    }
                })
                p.setMediaItem(MediaItem.fromUri(url))
                p.prepare()
                p.playWhenReady = true
                player = p
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                loading = false; error = if (e is java.io.IOException) "Sin conexión" else "No se pudo reproducir"
            }
        }
    }

    /** lo llama la pantalla cada poco para mover la barra */
    fun tick() { player?.let { posMs = it.currentPosition.coerceAtLeast(0) } }

    /** Antes de que suene la vista previa (p. ej. pausar la música de la app) */
    var beforePlay: (() -> Unit)? = null
    /** Mover la barra de la vista previa: si estaba en pausa, sigue sonando desde ahí */
    fun seek(ms: Long) { val p = player ?: return; p.seekTo(ms); posMs = ms; if (!p.isPlaying) { beforePlay?.invoke(); p.play() } }

    fun pause() { player?.pause() }

    fun stop() {
        job?.cancel(); job = null
        player?.release(); player = null
        item = null; playing = false; loading = false; error = null; posMs = 0; durMs = 0
    }
}
