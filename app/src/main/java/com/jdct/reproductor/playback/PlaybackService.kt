package com.jdct.reproductor.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.LibraryResult
import androidx.media3.common.MediaMetadata
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.jdct.reproductor.MainActivity
import com.jdct.reproductor.R
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.withOverride
import com.jdct.reproductor.widget.Widgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaLibraryService() {

    companion object {
        const val ACT_FAV = "jdct.FAV"
        const val ACT_REPEAT = "jdct.REPEAT"
        private val CMD_FAV = SessionCommand(ACT_FAV, Bundle.EMPTY)
        private val CMD_REPEAT = SessionCommand(ACT_REPEAT, Bundle.EMPTY)
        private val HEADSETS = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_USB_HEADSET, 26, /* TYPE_BLE_HEADSET */
        )
    }

    private var session: MediaLibrarySession? = null
    private lateinit var exo: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val fx = AudioFx()
    private var screenRcv: BroadcastReceiver? = null
    private var devCb: AudioDeviceCallback? = null
    private var lastSave = 0L
    private var lastPos = 0L
    /** Segundo reproductor para mezclar: la siguiente canción empieza mientras la otra termina */
    private var aux: ExoPlayer? = null
    private fun stopAux() { aux?.let { runCatching { it.release() } }; aux = null }
    private var lastPfx: com.jdct.reproductor.data.Pfx? = null

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        val st = Store.settings.value
        // El analizador de ritmo escucha el audio que ya decodifica el reproductor (no usa el micrófono).
        val renderers = object : androidx.media3.exoplayer.DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): androidx.media3.exoplayer.audio.AudioSink =
                androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf<androidx.media3.common.audio.AudioProcessor>(androidx.media3.exoplayer.audio.TeeAudioProcessor(BeatSink())))
                    .build()
        }
        val attrs = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()
        var mix = st.mixOthers
        exo = ExoPlayer.Builder(this, renderers)
            // Con «seguir sonando» la app no cede el audio: sigue en llamadas y con otras apps abiertas
            .setAudioAttributes(attrs, !st.mixOthers)
            .setHandleAudioBecomingNoisy(st.hpPause)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            // revisa cada 64 KB si debe seguir cargando (con 1 MB, en calidad baja se bajaban minutos de más)
            .setMediaSourceFactory(androidx.media3.exoplayer.source.ProgressiveMediaSource.Factory(OnlineSource.factory(this)).setContinueLoadingCheckIntervalBytes(64 * 1024))
            // empieza a sonar con 1 s de audio listo (antes esperaba 2,5 s): las canciones en línea arrancan antes
            .setLoadControl(SaverLoadControl(this))
            .build()
        exo.repeatMode = Store.loadRepeat().takeIf { it in 0..2 } ?: Player.REPEAT_MODE_ALL
        exo.setPlaybackSpeed(st.speed)

        // "Anterior" siempre va a la canción anterior (no reinicia la actual).
        val player = object : ForwardingPlayer(exo) {
            private val always = intArrayOf(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            override fun getAvailableCommands(): Player.Commands = super.getAvailableCommands().buildUpon().addAll(*always).build()
            override fun isCommandAvailable(command: Int) = command in always || super.isCommandAvailable(command)
            override fun seekToPrevious() = seekToPreviousMediaItem()
            override fun seekToPreviousMediaItem() {
                goingBack = true   // si la anterior es en línea y no hay internet, se sigue hacia atrás
                if (hasPreviousMediaItem()) super.seekToPreviousMediaItem()
                else if (mediaItemCount > 0) seekTo(currentTimeline.getLastWindowIndex(shuffleModeEnabled).coerceAtLeast(0), 0)
            }
            override fun seekToNext() = seekToNextMediaItem()
            override fun seekToNextMediaItem() {
                goingBack = false
                if (hasNextMediaItem()) super.seekToNextMediaItem()
                else if (mediaItemCount > 0) seekTo(currentTimeline.getFirstWindowIndex(shuffleModeEnabled).coerceAtLeast(0), 0)
            }
        }

        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).putExtra("open", "player").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibrarySession.Builder(this, player, Callback())
            .setSessionActivity(open)
            .setBitmapLoader(ArtBitmapLoader(this))
            .build()
        setMediaNotificationProvider(NotifProvider(this).also { it.setSmallIcon(R.drawable.ic_notif) })

        exo.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                playCounted = false
                // hacia dónde se movió el usuario: lo usa el salto de las canciones en línea sin internet
                val ix = exo.currentMediaItemIndex; val tl = exo.currentTimeline
                val wasPrev = lastIx >= 0 && !tl.isEmpty && lastIx < tl.windowCount && ix == tl.getPreviousWindowIndex(lastIx, Player.REPEAT_MODE_ALL, exo.shuffleModeEnabled)
                skipBack = reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK && (goingBack || wasPrev); goingBack = false; lastIx = ix
                val a = aux
                if (a != null) {
                    // la mezcla terminó: el reproductor principal sigue desde donde iba el segundo
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) runCatching { exo.seekTo(a.currentPosition) }
                    stopAux()
                } else if (Store.settings.value.resumeLong) {
                    val id = mediaItem?.mediaId?.toLongOrNull()
                    val dur = id?.let { com.jdct.reproductor.data.Library.byId(it)?.durationMs } ?: 0L
                    if (id != null && dur >= 10 * 60_000L) {
                        val saved = com.jdct.reproductor.data.Positions.get(this@PlaybackService, id)
                        if (saved in 30_000..(dur - 30_000)) runCatching { exo.seekTo(saved) }
                    }
                }
                // sin internet (y sin espacio temporal) una en línea no puede sonar: se pasa a la siguiente del teléfono
                val mid = mediaItem?.mediaId?.toLongOrNull()
                if (mid != null && exo.playWhenReady && com.jdct.reproductor.data.Online.isOnline(mid) && !OnlineSource.isComplete(this@PlaybackService, mediaItem?.localConfiguration?.uri)) {
                    com.jdct.reproductor.data.Online.blocked(this@PlaybackService)?.let { why -> skipOnline(why); return }
                }
                mediaItem?.mediaId?.toLongOrNull()?.let { Store.addRecent(it) }
                val sl = Sleep.state.value
                if (sl.endOfSong && (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)) {
                    exo.pause(); Sleep.off()
                }
                saveState(); refreshLayout(); pushWidget()
                prefetchAhead()
            }
            // tus gustos: al terminar o pasar una canción se anota hasta dónde la escuchaste
            override fun onPositionDiscontinuity(old: Player.PositionInfo, new: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_REMOVE || reason == Player.DISCONTINUITY_REASON_SKIP) return
                val item = old.mediaItem ?: return
                val auto = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                val other = old.mediaItemIndex != new.mediaItemIndex || item.mediaId != new.mediaItem?.mediaId
                if (!auto && !other) return
                val song = item.mediaId.toLongOrNull()?.let { com.jdct.reproductor.data.Library.byId(it) }?.let { it.withOverride(Store.overrides.value[it.id]) } ?: return
                com.jdct.reproductor.data.Taste.rememberName(song.artist)
                com.jdct.reproductor.data.Taste.heard(song.title, song.artist, old.positionMs, song.durationMs.takeIf { it > 0 } ?: exo.duration, auto)
            }
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) prefetchAhead()
            }
            // al empezar a sonar (también al reanudar tras abrir la app) se deja lista la siguiente
            override fun onIsPlayingChanged(isPlaying: Boolean) { if (!isPlaying) { stopAux(); if (alarmAt > 0 && !exo.playWhenReady) alarmAt = 0 } else prefetchAhead(); saveState(); pushWidget() }
            override fun onRepeatModeChanged(repeatMode: Int) { Store.saveRepeat(repeatMode); refreshLayout() }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                com.jdct.reproductor.data.Extras.log("Error al reproducir (${error.errorCodeName})", error)
                onlineError()
            }
            override fun onAudioSessionIdChanged(audioSessionId: Int) = fx.attach(audioSessionId, Store.settings.value)
        })
        fx.attach(exo.audioSessionId, st)

        scope.launch {
            Store.settings.collect { s ->
                fx.apply(s)
                exo.setHandleAudioBecomingNoisy(s.hpPause)
                if (s.mixOthers != mix) { mix = s.mixOthers; exo.setAudioAttributes(attrs, !mix); if (mix && exo.isPlaying) takeFocus() else if (!mix) dropFocus() }
                if (exo.playbackParameters.speed != s.speed) exo.setPlaybackSpeed(s.speed)
                // el widget usa los colores del diseño
                if (s.pfx != lastPfx) { val first = lastPfx == null; lastPfx = s.pfx; if (!first) pushWidget() }
            }
        }
        scope.launch { Store.favorites.drop(1).collect { refreshLayout(); pushWidget() } }
        scope.launch { while (isActive) { tick(); delay(120) } }
        registerScreenOff()
        registerHeadphones()
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying && Store.settings.value.mixOthers) takeFocus() }
        })
    }

    /** Sin internet: salta a la siguiente canción del teléfono de la cola (da la vuelta si se repite toda).
     *  Si no hay ninguna, pausa y avisa. Devuelve true si encontró una. */
    private var skipToastAt = 0L
    /** el usuario tocó «anterior» (se marca antes de moverse) */
    @Volatile private var goingBack = false
    /** la canción actual se alcanzó yendo hacia atrás */
    private var skipBack = false
    /** índice de la canción anterior (para saber si se fue hacia atrás) */
    private var lastIx = -1
    private fun skipOnline(why: String): Boolean {
        // sigue el orden real (aleatorio si está activado), no el de la lista.
        // Si se llegó con «anterior», sigue hacia atrás: si no, «anterior» rebotaría a la misma canción.
        val tl = exo.currentTimeline; val cur = exo.currentMediaItemIndex
        val rep = if (exo.repeatMode == Player.REPEAT_MODE_ALL) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        fun walk(back: Boolean): List<Int> {
            val out = mutableListOf<Int>()
            if (tl.isEmpty) return out
            fun step(i: Int) = if (back) tl.getPreviousWindowIndex(i, rep, exo.shuffleModeEnabled) else tl.getNextWindowIndex(i, rep, exo.shuffleModeEnabled)
            var i = step(cur)
            while (i != androidx.media3.common.C.INDEX_UNSET && i != cur && out.size < tl.windowCount) { out.add(i); i = step(i) }
            return out
        }
        val back = skipBack
        val order = if (back) walk(true) + walk(false) else walk(false)
        val next = order.firstOrNull { i -> exo.getMediaItemAt(i).mediaId.toLongOrNull()?.let { !com.jdct.reproductor.data.Online.isOnline(it) } == true }
        val now = System.currentTimeMillis()
        if (next == null) {
            exo.pause()
            android.widget.Toast.makeText(this, why, android.widget.Toast.LENGTH_LONG).show()
            return false
        }
        if (now - skipToastAt > 8000) {
            skipToastAt = now
            android.widget.Toast.makeText(this, "Sin internet: se saltan las canciones en línea", android.widget.Toast.LENGTH_SHORT).show()
        }
        exo.seekTo(next, 0); exo.prepare(); exo.play()
        return true
    }

    /** Deja lista la dirección de la que suena y de las dos que siguen (si son en línea): al pasar de canción no se espera */
    private fun prefetchAhead() {
        val tl = exo.currentTimeline
        if (tl.isEmpty) return
        var i = exo.currentMediaItemIndex
        OnlineSource.prefetch(this, exo.currentMediaItem?.localConfiguration?.uri)
        // la siguiente: dirección y su comienzo ya guardado (arranca al instante); las otras 3, solo la dirección
        // (un pedido chico). Con ahorro de datos solo la dirección de la siguiente.
        val saving = com.jdct.reproductor.data.Online.lowQuality(this)
        // el comienzo de la siguiente se baja solo cuando la actual ya suena: si no, le quita velocidad al arranque
        val ready = exo.isPlaying && exo.playbackState == Player.STATE_READY
        repeat(if (saving) 1 else if (com.jdct.reproductor.data.Extras.lowRam) 2 else 4) { n ->
            i = tl.getNextWindowIndex(i, if (exo.repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_ALL else exo.repeatMode, exo.shuffleModeEnabled)
            if (i == C.INDEX_UNSET) return
            OnlineSource.prefetch(this, exo.getMediaItemAt(i).localConfiguration?.uri, warm = n == 0 && ready)
        }
    }

    /** Una canción en línea falló: se pide otra dirección una vez; si vuelve a fallar se salta a la siguiente */
    private var retriedId: String? = null
    private fun onlineError() {
        val item = exo.currentMediaItem ?: return
        val id = item.mediaId.toLongOrNull() ?: return
        if (!com.jdct.reproductor.data.Online.isOnline(id)) return
        val vid = item.localConfiguration?.uri?.lastPathSegment ?: return
        OnlineSource.forget(vid)
        val pos = exo.currentPosition
        // sin internet o «solo con Wi-Fi»: no tiene caso seguir intentando
        com.jdct.reproductor.data.Online.blocked(this)?.let { why ->
            retriedId = null
            if (!skipOnline(why)) { exo.prepare(); exo.seekTo(pos); exo.pause() }
            return
        }
        if (retriedId != item.mediaId) {
            retriedId = item.mediaId
            exo.prepare(); exo.seekTo(pos); exo.play()
        } else {
            retriedId = null
            android.widget.Toast.makeText(this, "No se pudo escuchar en línea. Revisa tu conexión.", android.widget.Toast.LENGTH_SHORT).show()
            if (exo.hasNextMediaItem()) { exo.seekToNextMediaItem(); exo.prepare(); exo.play() }
        }
    }

    // «Seguir sonando»: la app maneja el audio ella misma; si entra una llamada u otro audio, la música baja el volumen
    private var duck = 1f
    private val focusListener = android.media.AudioManager.OnAudioFocusChangeListener { ch ->
        duck = if (ch == android.media.AudioManager.AUDIOFOCUS_GAIN) 1f else 0.2f
    }
    private val focusReq by lazy {
        android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setWillPauseWhenDucked(false).setAcceptsDelayedFocusGain(false)
            .setOnAudioFocusChangeListener(focusListener).build()
    }
    private fun takeFocus() {
        val am = getSystemService(android.media.AudioManager::class.java) ?: return
        if (am.requestAudioFocus(focusReq) == android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED) duck = 1f
    }
    private fun dropFocus() {
        getSystemService(android.media.AudioManager::class.java)?.abandonAudioFocusRequest(focusReq); duck = 1f
    }

    /** Transición suave, temporizador y guardado periódico de la posición. */
    private var playCounted = false
    private fun tick() {
        val s = Store.settings.value
        if (!playCounted && exo.isPlaying) {
            val dur = exo.duration
            if (dur > 0 && exo.currentPosition >= minOf(30_000L, dur / 2)) {
                playCounted = true
                // cuenta como escuchada: va a «Más escuchadas» y al historial del día
                exo.currentMediaItem?.mediaId?.toLongOrNull()?.let { Store.addPlay(it); com.jdct.reproductor.data.Extras.addHistory(it) }
            }
        }
        // temporizador: en los últimos 30 s la música baja poco a poco
        val sl0 = Sleep.state.value
        val sleepK = if (sl0.atMs > 0) ((sl0.atMs - System.currentTimeMillis()) / 30000f).coerceIn(0.05f, 1f) else 1f
        // despertador: empieza bajito y sube hasta el volumen normal en un minuto
        val alarmK = if (alarmAt > 0) ((System.currentTimeMillis() - alarmAt) / 60_000f).coerceIn(0.06f, 1f).also { if (it >= 1f) alarmAt = 0 } else 1f
        val k = duck * sleepK * alarmK
        if (s.xfade && exo.isPlaying) {
            val d = exo.duration
            val p = exo.currentPosition
            val xs = s.xfadeSec * 1000L
            val nextIdx = exo.nextMediaItemIndex
            if (aux == null && d > 0 && d - p in 200..xs && nextIdx != C.INDEX_UNSET && exo.repeatMode != Player.REPEAT_MODE_ONE)
                aux = runCatching {
                    ExoPlayer.Builder(this).setMediaSourceFactory(androidx.media3.exoplayer.source.DefaultMediaSourceFactory(OnlineSource.factory(this@PlaybackService))).build().apply {
                        setMediaItem(exo.getMediaItemAt(nextIdx)); volume = 0f; setPlaybackSpeed(s.speed); prepare(); play()
                    }
                }.getOrNull()
            val f = if (d > 0) ((d - p).toFloat() / xs).coerceIn(0f, 1f) else 1f
            val a = aux
            if (a != null) { exo.volume = f * k; a.volume = (1 - f) * k }
            else exo.volume = (if (nextIdx == C.INDEX_UNSET) f else 1f) * k
        } else {
            if (aux != null) stopAux()
            if (exo.volume != k) exo.volume = k
        }
        // audios largos: recordar dónde quedó
        val now = System.currentTimeMillis()
        if (s.resumeLong && exo.isPlaying && now - lastPos > 5000) {
            lastPos = now
            val id = exo.currentMediaItem?.mediaId?.toLongOrNull()
            val d = exo.duration
            if (id != null && d >= 10 * 60_000L) {
                val p = exo.currentPosition
                if (p > 30_000 && d - p > 30_000) com.jdct.reproductor.data.Positions.put(this, id, p) else com.jdct.reproductor.data.Positions.remove(this, id)
            }
        }

        val sl = Sleep.state.value
        if (sl.atMs > 0 && System.currentTimeMillis() >= sl.atMs) { exo.pause(); Sleep.off() }

        if (exo.isPlaying && System.currentTimeMillis() - lastSave > 5000) saveState()
        widgetLine()
    }

    // widget con letra: la línea que suena (solo si ese widget está puesto y la letra tiene tiempos)
    private var wlId = -1L
    private var wlVer = -1
    private var wlLyr: com.jdct.reproductor.data.Lyrics? = null
    private var wlAt = 0L
    private fun widgetLine() {
        val now = System.currentTimeMillis()
        if (now - wlAt < 400) return
        wlAt = now
        if (!Widgets.hasLyricsWidget(this)) return
        val id = exo.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val ver = com.jdct.reproductor.data.LyricsRepo.version.value
        if (id != wlId || ver != wlVer) { wlId = id; wlVer = ver; wlLyr = runCatching { com.jdct.reproductor.data.LyricsRepo.load(id) }.getOrNull() }
        val l = wlLyr
        val line = if (l == null || !l.synced) null else {
            val p = exo.currentPosition
            l.lines.lastOrNull { it.ms <= p }?.text?.let { com.jdct.reproductor.data.splitVoice(it).second }?.takeIf { it.isNotBlank() }
        }
        Widgets.pushLine(this, line)
    }

    private fun saveState() {
        lastSave = System.currentTimeMillis()
        val ids = List(exo.mediaItemCount) { exo.getMediaItemAt(it).mediaId.toLongOrNull() ?: -1L }
        Store.savePlayer(ids, exo.currentMediaItemIndex, exo.currentPosition)
    }

    private fun pushWidget() {
        val id = exo.currentMediaItem?.mediaId?.toLongOrNull()
        val song = id?.let { Library.byId(it) }?.let { it.withOverride(Store.overrides.value[it.id]) }
        Widgets.push(applicationContext, Widgets.Snap(id, song?.title, song?.artist, exo.isPlaying))
    }

    private fun layout(): ImmutableList<CommandButton> {
        val id = exo.currentMediaItem?.mediaId?.toLongOrNull()
        val fav = id != null && id in Store.favorites.value
        val rep = when (exo.repeatMode) {
            Player.REPEAT_MODE_ONE -> R.drawable.ic_repeat_one
            Player.REPEAT_MODE_ALL -> R.drawable.ic_repeat
            else -> R.drawable.ic_repeat_off
        }
        return ImmutableList.of(
            CommandButton.Builder().setDisplayName("Repetir").setIconResId(rep).setSessionCommand(CMD_REPEAT).build(),
            CommandButton.Builder().setDisplayName(if (fav) "Quitar de favoritas" else "Favorita")
                .setIconResId(if (fav) R.drawable.ic_heart else R.drawable.ic_heart_border).setSessionCommand(CMD_FAV).build(),
        )
    }

    private fun refreshLayout() { session?.setCustomLayout(layout()) }

    private fun registerScreenOff() {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                val s = Store.settings.value
                if (!s.bgPlay) { exo.pause(); return }
                // reproductor encima de la pantalla de bloqueo (necesita «mostrar sobre otras apps» si la app está cerrada)
                if (s.lockPlayer && exo.isPlaying && android.provider.Settings.canDrawOverlays(c)) runCatching {
                    startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("lock", true))
                }
            }
        }
        ContextCompat.registerReceiver(this, r, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED)
        screenRcv = r
    }

    /**
     * Al conectar o quitar audífonos / Bluetooth algunos equipos mandan «pausa» solos. Si la música venía sonando,
     * esa pausa se ignora unos segundos (a menos que «Pausar al desconectar» esté encendido o la pida la app).
     */
    private var devAt = 0L
    private var playingAtDev = false
    /** cuándo llegó la última pausa de fuera de la app (audífono, carro, reloj…) */
    private var extPauseAt = 0L
    private fun markDevice() {
        val now = android.os.SystemClock.elapsedRealtime()
        // a veces la pausa del equipo llega justo ANTES de que Android avise del cambio: se deshace
        val justPaused = now - extPauseAt < 2500
        devAt = now; playingAtDev = exo.playWhenReady || justPaused
        if (justPaused && !exo.playWhenReady && !Store.settings.value.hpPause && exo.mediaItemCount > 0) {
            android.util.Log.i("JdctAudio", "pausa del equipo deshecha: sigue sonando")
            extPauseAt = 0L; exo.play()
        }
    }
    private fun devicePause(): Boolean =
        !Store.settings.value.hpPause && playingAtDev && android.os.SystemClock.elapsedRealtime() - devAt < 4000

    private fun registerHeadphones() {
        val am = getSystemService(AudioManager::class.java) ?: return
        var ready = false
        val cb = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                if (!ready) { ready = true; return } // la primera llamada trae los que ya estaban conectados
                if (addedDevices.any { it.isSink && it.type in HEADSETS }) markDevice()
                if (Store.settings.value.hpResume && addedDevices.any { it.isSink && it.type in HEADSETS } &&
                    exo.mediaItemCount > 0 && !exo.isPlaying
                ) exo.play()
            }
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                if (removedDevices.any { it.isSink && it.type in HEADSETS }) markDevice()
            }
        }
        am.registerAudioDeviceCallback(cb, Handler(Looper.getMainLooper()))
        devCb = cb
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    // ================= despertador con música =================
    /** Momento en que empezó a sonar la alarma (el volumen sube poco a poco); 0 = no hay alarma sonando */
    private var alarmAt = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == com.jdct.reproductor.data.Extras.ALARM_ACTION) {
            // Android exige mostrar el aviso enseguida: luego la notificación de la música lo reemplaza
            runCatching { startForeground(1001, alarmNotif()) }
            com.jdct.reproductor.data.Extras.schedule(this)   // la de mañana
            scope.launch { wakeUp() }
            return START_NOT_STICKY
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun alarmNotif(): android.app.Notification {
        val nm = getSystemService(android.app.NotificationManager::class.java)
        nm.createNotificationChannel(android.app.NotificationChannel("alarma", "Despertador", android.app.NotificationManager.IMPORTANCE_LOW))
        return androidx.core.app.NotificationCompat.Builder(this, "alarma").setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Despertador").setContentText("Buenos días: tu música empieza bajito").build()
    }

    private suspend fun wakeUp() {
        try {
            if (!Library.loaded.value) Library.scan(this)
            if (exo.mediaItemCount == 0) {
                // lo último que escuchabas; si no hay, tus favoritas revueltas
                val (ids, idx, _) = Store.loadPlayer()
                var items = ids.mapNotNull { Items.resolve(it.toString()) }
                var start = idx
                if (items.isEmpty()) { items = Store.favorites.value.shuffled().mapNotNull { Items.resolve(it.toString()) }; start = 0 }
                if (items.isEmpty()) { items = Library.songs.value.shuffled().take(100).map { Items.build(it) }; start = 0 }
                if (items.isEmpty()) { stopSelf(); return }
                exo.setMediaItems(items, start.coerceIn(0, items.size - 1), 0)
                exo.prepare()
            }
            // si el volumen del teléfono está casi en cero no despertaría: se sube a un poco menos de la mitad
            runCatching {
                val am = getSystemService(AudioManager::class.java)
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                if (am.getStreamVolume(AudioManager.STREAM_MUSIC) < max * 2 / 5) am.setStreamVolume(AudioManager.STREAM_MUSIC, max * 2 / 5, 0)
            }
            alarmAt = System.currentTimeMillis()
            exo.volume = 0.06f
            // la cola puede estar cargada pero sin preparar (se restauró al abrir la app): así no sonaría
            if (exo.playbackState == Player.STATE_IDLE || exo.playbackState == Player.STATE_ENDED) exo.prepare()
            exo.play()
        } catch (e: Throwable) {
            com.jdct.reproductor.data.Extras.log("Despertador", e)
        }
    }

    // ================= Android Auto: tu música para elegir desde la pantalla del carro =================
    private val rootId = "raiz"
    private fun folder(id: String, title: String) = MediaItem.Builder().setMediaId(id).setMediaMetadata(
        MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false)
            .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED).build()).build()

    /** Las canciones de una carpeta del carro */
    private fun songsOf(parent: String): List<com.jdct.reproductor.data.Song> {
        val lib = Library.songs.value
        fun ids(l: Collection<Long>) = l.mapNotNull { Library.byId(it) }
        return when {
            parent == "fav" -> ids(Store.favorites.value)
            parent == "rec" -> ids(Store.recent.value)
            parent == "top" -> ids(Store.plays.value.entries.sortedByDescending { it.value }.take(50).map { it.key })
            parent == "all" -> lib.sortedBy { it.title.lowercase() }.take(500)
            parent.startsWith("pl") -> Store.playlists.value.firstOrNull { "pl${it.id}" == parent }?.let { ids(it.songs) }.orEmpty()
            else -> emptyList()
        }
    }

    private fun childrenOf(parent: String): List<MediaItem> = if (parent == rootId) {
        listOf(folder("fav", "Favoritas"), folder("rec", "Recientes"), folder("top", "Más escuchadas"), folder("all", "Todas")) +
            Store.playlists.value.map { folder("pl${it.id}", it.name) }
    } else songsOf(parent).map { s ->
        // «carpeta/canción»: al tocarla suena toda la carpeta desde ahí
        Items.build(s).buildUpon().setMediaId("$parent/${s.id}").build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        runCatching { dropFocus() }; stopAux()
        // sin canciones cargadas (se cerró antes de recuperar la última cola): no se borra lo guardado
        if (exo.mediaItemCount > 0) saveState()
        scope.cancel()
        screenRcv?.let { runCatching { unregisterReceiver(it) } }
        devCb?.let { cb -> runCatching { getSystemService(AudioManager::class.java)?.unregisterAudioDeviceCallback(cb) } }
        fx.release()
        session?.run { player.release(); release() }
        session = null
        Widgets.push(applicationContext, Widgets.last.copy(playing = false))
        super.onDestroy()
    }

    private inner class Callback : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> =
            Futures.immediateFuture(LibraryResult.ofItem(folder(rootId, "Música"), params))

        override fun onGetChildren(
            session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val all = childrenOf(parentId)
            val from = (page * pageSize).coerceAtMost(all.size)
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(all.subList(from, (from + pageSize).coerceAtMost(all.size))), params))
        }

        override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> {
            val it = Items.resolve(mediaId.substringAfterLast('/')) ?: return Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            return Futures.immediateFuture(LibraryResult.ofItem(it, null))
        }

        /** Desde el carro se toca una canción de una carpeta: suena esa carpeta entera, empezando por ella */
        override fun onSetMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val one = mediaItems.singleOrNull()?.mediaId
            if (one != null && '/' in one) {
                val parent = one.substringBeforeLast('/'); val id = one.substringAfterLast('/').toLongOrNull()
                val list = songsOf(parent)
                val ix = list.indexOfFirst { it.id == id }
                if (ix >= 0) return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(list.map { Items.build(it) }, ix, 0))
            }
            return super.onSetMediaItems(mediaSession, controller, mediaItems, startIndex, startPositionMs)
        }

        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val cmds = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(CMD_FAV).add(CMD_REPEAT).build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(cmds)
                .setCustomLayout(layout())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle,
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                ACT_FAV -> exo.currentMediaItem?.mediaId?.toLongOrNull()?.let { Store.toggleFav(it) }
                ACT_REPEAT -> exo.repeatMode = when (exo.repeatMode) {
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
                    else -> Player.REPEAT_MODE_ALL
                }
            }
            refreshLayout()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        /** Pausa que manda un audífono o carro justo al conectarse o desconectarse: se ignora (sigue sonando) */
        override fun onPlayerCommandRequest(session: MediaSession, controller: MediaSession.ControllerInfo, playerCommand: Int): Int {
            if (playerCommand == Player.COMMAND_PLAY_PAUSE && controller.packageName != packageName && exo.playWhenReady && devicePause()) {
                android.util.Log.i("JdctAudio", "pausa de ${controller.packageName} ignorada: se acaba de conectar/desconectar un equipo")
                return SessionResult.RESULT_ERROR_PERMISSION_DENIED
            }
            if (playerCommand == Player.COMMAND_PLAY_PAUSE && controller.packageName != packageName && exo.playWhenReady)
                extPauseAt = android.os.SystemClock.elapsedRealtime()
            return super.onPlayerCommandRequest(session, controller, playerCommand)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(mediaItems.mapNotNull { Items.resolve(it.mediaId.substringAfterLast('/')) }.toMutableList())

        /** Al tocar play en el widget o en los audífonos con la app cerrada, sigue donde quedó. */
        override fun onPlaybackResumption(
            mediaSession: MediaSession, controller: MediaSession.ControllerInfo,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val f = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            scope.launch {
                if (!Library.loaded.value) Library.scan(this@PlaybackService)
                val (ids, idx, pos) = Store.loadPlayer()
                val items = ids.mapNotNull { Items.resolve(it.toString()) }
                if (items.isEmpty()) f.setException(IllegalStateException("No hay nada para reanudar"))
                else f.set(MediaSession.MediaItemsWithStartPosition(items, idx.coerceIn(0, items.size - 1), pos))
            }
            return f
        }
    }
}

/**
 * Botones de la notificación y del control flotante: ♡ · ⏮ · ⏯ · ⏭ · 🔁. Anterior, pausa y siguiente van
 * siempre al centro y en la vista compacta (HyperOS y otros muestran esos tres en su reproductor flotante).
 */
private class NotifProvider(ctx: android.content.Context) : DefaultMediaNotificationProvider(ctx) {
    override fun getMediaButtons(
        session: androidx.media3.session.MediaSession, playerCommands: Player.Commands,
        customLayout: com.google.common.collect.ImmutableList<CommandButton>, showPauseButton: Boolean,
    ): com.google.common.collect.ImmutableList<CommandButton> {
        fun std(cmd: Int, icon: Int, name: String, slot: Int) = CommandButton.Builder().setPlayerCommand(cmd).setIconResId(icon).setDisplayName(name)
            .setEnabled(true).setExtras(Bundle().apply { putInt(COMMAND_KEY_COMPACT_VIEW_INDEX, slot) }).build()
        val b = com.google.common.collect.ImmutableList.builder<CommandButton>()
        customLayout.getOrNull(1)?.let { b.add(it) }   // favorita
        b.add(std(Player.COMMAND_SEEK_TO_PREVIOUS, androidx.media3.session.R.drawable.media3_icon_previous, "Anterior", 0))
        b.add(std(Player.COMMAND_PLAY_PAUSE, if (showPauseButton) androidx.media3.session.R.drawable.media3_icon_pause else androidx.media3.session.R.drawable.media3_icon_play,
            if (showPauseButton) "Pausar" else "Reproducir", 1))
        b.add(std(Player.COMMAND_SEEK_TO_NEXT, androidx.media3.session.R.drawable.media3_icon_next, "Siguiente", 2))
        customLayout.getOrNull(0)?.let { b.add(it) }   // repetir
        return b.build()
    }
}


/**
 * Cuánto se carga por delante: con Wi-Fi hasta 50 s; con datos móviles y «Ahorro de datos», solo 25 s
 * (si pasas de canción no se gastó lo que no ibas a escuchar).
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
private class SaverLoadControl(private val ctx: android.content.Context) :
    androidx.media3.exoplayer.DefaultLoadControl(
        androidx.media3.exoplayer.upstream.DefaultAllocator(true, androidx.media3.common.C.DEFAULT_BUFFER_SEGMENT_SIZE),
        15_000, 50_000, 1_000, 2_000, androidx.media3.common.C.LENGTH_UNSET, false,
        // guarda los últimos 3 minutos ya escuchados: al retroceder suena sin volver a bajarlos (~3 MB de memoria)
        180_000, true,
    ) {
    private var checkedAt = 0L
    private var saving = false
    override fun shouldContinueLoading(parameters: androidx.media3.exoplayer.LoadControl.Parameters): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - checkedAt > 3000) { checkedAt = now; saving = com.jdct.reproductor.data.Online.lowQuality(ctx) }
        if (saving && parameters.bufferedDurationUs >= 25_000_000L) return false
        return super.shouldContinueLoading(parameters)
    }
}
