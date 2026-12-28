package com.jdct.reproductor

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import com.jdct.reproductor.data.Online
import com.jdct.reproductor.data.VideoOpt
import com.jdct.reproductor.data.YtDownloader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.StreamInfo

/**
 * Ver un video en pantalla completa: uno descargado (intent.data) o uno de YouTube en línea (extra «yt»).
 * Gira con el teléfono; la música que sonaba se pausa sola (el video pide el sonido).
 * En línea: elige sola la mejor calidad que el teléfono puede reproducir (480p con «Ahorro de datos» en datos móviles),
 * y arriba se puede cambiar la calidad o bajarlo.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class VideoActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    /** El reproductor con ⏮ ⏭ que pasan entre los videos de la lista (el que usan los botones y las teclas del control) */
    private var ctl: Player? = null
    private lateinit var view: PlayerView
    private lateinit var bar: LinearLayout
    private lateinit var loading: View
    private lateinit var qualityBtn: TextView
    private var opts: List<VideoOpt> = emptyList()
    private var info: StreamInfo? = null
    private var cur: VideoOpt? = null
    @Volatile private var ytUrl: String? = null
    /** La lista de videos (los resultados de la búsqueda): [url] conocido o [q] para buscar */
    /** [song]: el enlace de la canción en YouTube Music (solo audio con su portada): plan B si el video tiene restricción */
    private class QItem(val url: String?, val q: String?, val title: String, val song: String? = null, val id: Long? = null, val durMs: Long = 0L)
    /** cuánto se atrasa la letra en este video (la intro del videoclip): automático o el que elegiste */
    private var lyrShift = 0L
    private var autoShift = 0L
    private fun shiftKey() = queue.getOrNull(idx)?.id?.let { "corrimiento_$it" }
    /** El videoclip suele traer una intro que la canción no tiene: la diferencia de duración (hasta 30 s) atrasa la letra */
    private fun guessShift() {
        val item = queue.getOrNull(idx) ?: return
        val vd = player?.duration ?: return
        if (vd <= 0) return
        val d = vd - item.durMs
        autoShift = if (item.durMs > 30_000 && d in 1_500L..30_000L) d else 0L
        val k = shiftKey()
        lyrShift = if (k != null && prefs.contains(k)) prefs.getLong(k, 0L) else autoShift
        android.util.Log.i("JdctVideo", "letra: video=${vd} cancion=${item.durMs} corrimiento=${lyrShift}")
    }
    private fun lyrMenu() {
        val opts = arrayOf(
            if (lyrOn) "Quitar la letra" else "Mostrar la letra",
            "La letra va antes que la voz: atrasarla 1 s",
            "La letra va después de la voz: adelantarla 1 s",
            "Volver al ajuste automático",
        )
        val now = if (lyrShift == 0L) "sin corrimiento" else "corrida ${"%.1f".format(lyrShift / 1000.0)} s"
        AlertDialog.Builder(this).setTitle("Letra en el video ($now)").setItems(opts) { _, w ->
            val k = shiftKey()
            when (w) {
                0 -> { lyrOn = !lyrOn; lyrChip.text = if (lyrOn) "Letra: sí" else "Letra: no" }
                1, 2 -> { lyrShift += if (w == 1) 1000 else -1000; k?.let { prefs.edit().putLong(it, lyrShift).apply() }
                    updateOverlay(); lyrView.post { lyrMenu() } }
                3 -> { k?.let { prefs.edit().remove(it).apply() }; lyrShift = autoShift }
            }
            updateOverlay()
        }.show()
    }
    /** letra sobre el video (la de la canción en la app, con karaoke) y la barra fina de tiempo */
    private lateinit var lyrView: TextView
    private lateinit var lyrChip: TextView
    private lateinit var thinBar: View
    private var lyr: com.jdct.reproductor.data.Lyrics? = null
    private val prefs by lazy { getSharedPreferences("video", MODE_PRIVATE) }
    private var lyrOn: Boolean
        get() = prefs.getBoolean("letra", true)
        set(v) { prefs.edit().putBoolean("letra", v).apply() }
    private val ticker = android.os.Handler(android.os.Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() { updateOverlay(); ticker.postDelayed(this, 80) }
    }

    /** Pinta la línea que se canta (lo ya cantado en blanco, lo que falta tenue) y la siguiente más pequeña */
    private fun updateOverlay() {
        if (!::lyrView.isInitialized || !::thinBar.isInitialized || !::loading.isInitialized) return
        val c = ctl ?: return
        val dur = c.duration
        val shown = ::view.isInitialized && view.isControllerFullyVisible
        // barra fina: solo con los controles escondidos (con ellos ya está la barra grande)
        if (dur > 0 && !shown) { thinBar.visibility = View.VISIBLE; thinBar.scaleX = (c.currentPosition.toFloat() / dur).coerceIn(0f, 1f) }
        else thinBar.visibility = View.GONE
        val l = lyr
        // (sin video cargado, p. ej. si YouTube lo bloqueó, tampoco se muestra)
        if (l == null || !lyrOn || loading.visibility == View.VISIBLE || c.playbackState == Player.STATE_IDLE || c.mediaItemCount == 0) { lyrView.visibility = View.GONE; return }
        val pos = c.currentPosition - lyrShift
        val i = l.lines.indexOfLast { it.ms <= pos + 150 }
        val cur = l.lines.getOrNull(i)?.text?.trim().orEmpty()
        val nxt = l.lines.getOrNull(i + 1)?.text?.trim().orEmpty()
        if (cur.isEmpty() && nxt.isEmpty()) { lyrView.visibility = View.GONE; return }
        val f = com.jdct.reproductor.ui.karaProgress(l.lines, i, pos)
        val sb = android.text.SpannableStringBuilder()
        if (cur.isNotEmpty()) {
            val k = (cur.length * f).toInt().coerceIn(0, cur.length)
            sb.append(cur)
            sb.setSpan(android.text.style.ForegroundColorSpan(Color.WHITE), 0, k, 0)
            sb.setSpan(android.text.style.ForegroundColorSpan(0x99FFFFFF.toInt()), k, cur.length, 0)
        }
        if (nxt.isNotEmpty()) {
            if (sb.isNotEmpty()) sb.append("\n")
            val a = sb.length
            sb.append(nxt)
            sb.setSpan(android.text.style.ForegroundColorSpan(0x77FFFFFF), a, sb.length, 0)
            sb.setSpan(android.text.style.RelativeSizeSpan(0.78f), a, sb.length, 0)
        }
        lyrView.text = sb
        lyrView.visibility = View.VISIBLE
        // con los controles a la vista sube un poco para no taparlos
        (lyrView.layoutParams as FrameLayout.LayoutParams).let { lp ->
            val want = dp(if (shown) 120 else 36)
            if (lp.bottomMargin != want) { lp.bottomMargin = want; lyrView.layoutParams = lp }
        }
    }
    /** aviso sobre el video (p. ej. «tiene restricción de edad: se escucha con su portada») */
    private lateinit var notice: TextView
    /** aviso a mostrar con este video (nulo = ninguno) */
    @Volatile private var noticeMsg: String? = null
    private var queue: List<QItem> = emptyList()
    private var idx = 0
    private var job: kotlinx.coroutines.Job? = null
    /** calidad que elegiste a mano: se mantiene al pasar al siguiente */
    private var prefMax: Int? = null
    private lateinit var titleView: TextView
    /** reintentos seguidos tras un corte de lectura */
    companion object {
        /** Hasta cuándo YouTube tiene bloqueados los videos (vale para todas las veces que se abre el video) */
        @Volatile var botUntil = 0L
    }
    private var retries = 0
    /** veces que se pidieron direcciones nuevas porque YouTube negó las anteriores */
    private var renews = 0

    /** YouTube negó la dirección: se piden nuevas y sigue en [at] (con [lower], una calidad menor que la actual) */
    private fun renew(at: Long, lower: Boolean) {
        val u = ytUrl ?: return
        val i = idx
        loading.visibility = View.VISIBLE
        job?.cancel()
        job = lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching { YtDownloader.videoOptions(u) to YtDownloader.lastInfo } }
            if (i != idx) return@launch
            if (isBot(res.exceptionOrNull())) { showBot(); return@launch }
            val got = res.getOrNull()
            val list = got?.first?.filter { !it.audioOnly }.orEmpty()
            val inf = got?.second
            if (list.isEmpty() || inf == null) {
                loading.visibility = View.GONE
                Toast.makeText(this@VideoActivity, "YouTube no dejó ver este video ahora. Prueba otra vez en un momento.", Toast.LENGTH_LONG).show()
                if (queue.size <= 1) finish() else if (idx < queue.size - 1) load(idx + 1)
                return@launch
            }
            opts = list; info = inf
            val h = cur?.let { height(it) } ?: 1080
            val pick = if (lower) list.firstOrNull { height(it) in 1 until h } ?: list.last() else list.firstOrNull { height(it) <= h } ?: list.last()
            if (lower && height(pick) < h) prefMax = height(pick)
            play(pick, at)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val local = intent?.data
        val qs = intent?.getStringArrayListExtra("ytqs")
        queue = when {
            !qs.isNullOrEmpty() -> {
                val ts = intent.getStringArrayListExtra("titles"); val ss = intent.getStringArrayListExtra("songs")
                val ids = intent.getLongArrayExtra("ids"); val ds = intent.getLongArrayExtra("durs")
                qs.mapIndexed { i, q -> QItem(null, q, ts?.getOrNull(i) ?: q, ss?.getOrNull(i)?.ifBlank { null }, ids?.getOrNull(i), ds?.getOrNull(i) ?: 0L) }
            }
            intent?.getStringExtra("yt") != null || intent?.getStringExtra("ytq") != null ->
                listOf(QItem(intent.getStringExtra("yt"), intent.getStringExtra("ytq"), intent.getStringExtra("title").orEmpty(), intent.getStringExtra("song"),
                    intent.getLongExtra("id", -1L).takeIf { it != -1L }, intent.getLongExtra("dur", 0L)))
            else -> emptyList()
        }
        val yt = if (queue.isNotEmpty()) "" else null   // no nulo = en línea
        if (local == null && yt == null) { finish(); return }
        if (local == null) Online.blocked(this)?.let { why -> Toast.makeText(this, why, Toast.LENGTH_LONG).show(); finish(); return }
        idx = intent.getIntExtra("index", 0).coerceIn(0, maxOf(0, queue.size - 1))
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        val p = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        p.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val decoder = error.errorCode in 4000..4999
                val net = error.errorCode in 2000..2999
                // YouTube negó la dirección (403/410): reintentar con la misma no sirve nunca
                val denied = generateSequence<Throwable>(error) { it.cause }
                    .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
                    .any { it.responseCode == 403 || it.responseCode == 410 }
                if (yt != null && !decoder) {
                    val pos = p.currentPosition; val dur = p.duration
                    // a punto de terminar: no vale la pena reintentar, sigue el próximo
                    if (dur > 0 && pos > dur - 5000) {
                        if (idx < queue.size - 1) { load(idx + 1); return }
                        p.seekTo(dur); p.pause(); loading.visibility = View.GONE; return
                    }
                    // se piden direcciones nuevas y sigue desde donde iba (como al descargar); a la segunda, una calidad menor
                    if (denied) { if (renews++ < 3) { renew(pos, lower = renews >= 2); return } }
                    // se cortó la lectura: se retoma sola desde donde iba (hasta 4 veces seguidas)
                    else if (retries++ < 4) { loading.visibility = View.VISIBLE; p.prepare(); p.play(); return }
                }
                loading.visibility = View.GONE
                Toast.makeText(this@VideoActivity, when {
                    decoder -> "Este teléfono no puede reproducir este video (la calidad es muy alta para él)." + if (yt != null) " Elige otra calidad." else " Bórralo y bájalo en una calidad menor."
                    denied -> "YouTube no dejó ver este video ahora. Prueba otra vez en un momento."
                    net -> "Se cortó la conexión. Revisa tu internet."
                    yt != null -> "No se pudo reproducir el video."
                    else -> "No se pudo reproducir: el archivo parece dañado. Bórralo y bájalo de nuevo."
                }, Toast.LENGTH_LONG).show()
                if (yt == null || (!decoder && queue.size <= 1)) finish()
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) { loading.visibility = View.GONE; retries = 0; renews = 0; guessShift() }
                // terminó: sigue el próximo de la lista
                if (state == Player.STATE_ENDED && idx < queue.size - 1) load(idx + 1)
            }
        })
        // video vertical (p. ej. un short): la pantalla se pone vertical; si no, horizontal
        p.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (videoSize.width <= 0 || videoSize.height <= 0) return
                val tall = videoSize.height * videoSize.pixelWidthHeightRatio > videoSize.width * 1.1f
                requestedOrientation = if (tall) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                    else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        })
        player = p
        // botones ⏮ ⏭ del reproductor: pasan entre los videos de la lista
        val many = queue.size > 1
        val fp = object : androidx.media3.common.ForwardingPlayer(p) {
            override fun getAvailableCommands(): Player.Commands = super.getAvailableCommands().buildUpon().apply {
                if (many) { add(Player.COMMAND_SEEK_TO_NEXT); add(Player.COMMAND_SEEK_TO_PREVIOUS); add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM); add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM) }
            }.build()
            override fun isCommandAvailable(command: Int) = availableCommands.contains(command)
            override fun hasNextMediaItem() = idx < queue.size - 1
            override fun hasPreviousMediaItem() = idx > 0
            override fun seekToNext() { if (idx < queue.size - 1) load(idx + 1) }
            override fun seekToNextMediaItem() = seekToNext()
            // en videos: un toque = video anterior (para volver al inicio está la barra y -5 s); en el primero, al inicio
            override fun seekToPrevious() { if (idx == 0) seekTo(0) else load(idx - 1) }
            override fun seekToPreviousMediaItem() { if (idx > 0) load(idx - 1) }
        }

        ctl = fp

        // ---------- pantalla: video, barra de arriba y «cargando» ----------
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        view = PlayerView(this).apply {
            setShowNextButton(many); setShowPreviousButton(many)
            setShowRewindButton(true); setShowFastForwardButton(true)
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            keepScreenOn = true
            player = fp
        }
        root.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(28), dp(12), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xB0000000.toInt(), 0x00000000))
        }
        val backChip = chip("←  Volver", true, strong = true) { finish() }.apply { id = View.generateViewId() }
        bar.addView(backChip)
        titleView = TextView(this)
        bar.addView(titleView.apply {
            text = intent.getStringExtra("title") ?: local?.lastPathSegment.orEmpty()
            setTextColor(Color.WHITE); textSize = 16f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(8), 0, dp(8), 0)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        qualityBtn = chip("Calidad", true) { pickQuality() }
        // letra sobre el video: se prende y se apaga (se recuerda)
        lyrChip = chip(if (lyrOn) "Letra: sí" else "Letra: no", true) { lyrMenu() }.apply { visibility = View.GONE }
        if (yt != null) {
            bar.addView(lyrChip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8) })
            bar.addView(qualityBtn)
            bar.addView(chip("Descargar", true) {
                val u = ytUrl ?: return@chip
                startActivity(Intent(this, ShareActivity::class.java).putExtra(Intent.EXTRA_TEXT, u).putExtra("formats", true))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
        }
        root.addView(bar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        loading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            addView(ProgressBar(this@VideoActivity))
            addView(TextView(this@VideoActivity).apply { text = "Cargando el video…"; setTextColor(0xCCFFFFFF.toInt()); textSize = 14f; setPadding(0, dp(10), 0, 0) })
        }
        root.addView(loading, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        notice = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 14f; gravity = Gravity.CENTER
            setPadding(dp(16), dp(10), dp(16), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(0xCC000000.toInt()); setStroke(dp(1), 0x66FFFFFF) }
            visibility = View.GONE
        }
        root.addView(notice, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL or Gravity.TOP)
            .apply { topMargin = dp(96); leftMargin = dp(24); rightMargin = dp(24) })
        // letra: abajo, centrada, sobre un fondo oscuro suave
        lyrView = TextView(this).apply {
            textSize = if (Tv.on(this@VideoActivity)) 26f else 20f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER; setLineSpacing(0f, 1.1f)
            setShadowLayer(dp(4).toFloat(), 0f, dp(1).toFloat(), 0xCC000000.toInt())
            setPadding(dp(18), dp(8), dp(18), dp(10))
            background = GradientDrawable().apply { cornerRadius = dp(14).toFloat(); setColor(0x73000000) }
            visibility = View.GONE
        }
        root.addView(lyrView, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM)
            .apply { bottomMargin = dp(36); leftMargin = dp(32); rightMargin = dp(32) })
        // barra fina de tiempo, siempre a la vista abajo cuando los controles se esconden
        thinBar = View(this).apply { setBackgroundColor(0xE6FFFFFF.toInt()); pivotX = 0f; visibility = View.GONE }
        root.addView(thinBar, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3), Gravity.BOTTOM))
        // la barra de arriba aparece y se esconde junto con los controles
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v -> bar.visibility = v })
        setContentView(root)
        // barra de tiempo con el control: cada ◀ ▶ mueve 10 segundos (antes saltaba en pedazos grandes)
        view.findViewById<androidx.media3.ui.DefaultTimeBar>(androidx.media3.ui.R.id.exo_progress)?.setKeyTimeIncrement(10_000)
        // televisor: desde los controles del centro, la flecha arriba llega a la barra de arriba (Volver, calidad, Descargar)
        // y la flecha abajo vuelve a los controles (antes no se llegaba a esos botones con el control remoto)
        if (Tv.on(this)) {
            val up = backChip.id
            // todos los botones de los controles (centro, barra de tiempo, engranaje…): arriba = «Volver»
            fun link(v: View) {
                if (v !== view && v.isFocusable) v.nextFocusUpId = up
                if (v is ViewGroup) for (k in 0 until v.childCount) link(v.getChildAt(k))
            }
            view.post { link(view) }
            for (k in 0 until bar.childCount) bar.getChildAt(k).nextFocusDownId = androidx.media3.ui.R.id.exo_play_pause
        }
        WindowInsetsControllerCompat(window, root).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        if (local != null) { p.setMediaItem(MediaItem.fromUri(local)); p.prepare(); p.playWhenReady = true; return }
        // ---------- en línea ----------
        load(idx)
    }

    /** ¿YouTube bloqueó por un rato las consultas desde esta conexión? («confirma que no eres un robot») */
    private fun isBot(e: Throwable?): Boolean = generateSequence(e) { it.cause }.any {
        it.javaClass.simpleName.contains("NotBot") || it is org.schabi.newpipe.extractor.exceptions.ReCaptchaException ||
            it.message.orEmpty().contains("not a bot", true)
    }

    /** Bloqueo: se avisa en la pantalla y no se sigue preguntando (cada intento lo alargaba) */
    private fun showBot() {
        botUntil = System.currentTimeMillis() + 5 * 60_000
        loading.visibility = View.GONE
        notice.text = "YouTube está bloqueando los videos por un rato desde tu internet\n(pide confirmar que no eres un robot).\nLa música sigue funcionando. Prueba los videos en unos minutos."
        notice.visibility = View.VISIBLE
    }

    /** Abre el video [i] de la lista: busca su enlace (si hace falta), sus calidades, y lo pone */
    private fun load(i: Int) {
        val p = player ?: return
        val item = queue.getOrNull(i) ?: return
        idx = i
        retries = 0; renews = 0
        job?.cancel()
        p.stop(); p.clearMediaItems()
        opts = emptyList(); info = null; cur = null; ytUrl = item.url
        titleView.text = item.title + if (queue.size > 1) "  ·  ${i + 1} de ${queue.size}" else ""
        // la letra de esta canción (solo la que tiene tiempos), si la app la tiene guardada
        lyr = item.id?.let { runCatching { com.jdct.reproductor.data.LyricsRepo.load(it) }.getOrNull() }?.takeIf { it.synced && it.lines.isNotEmpty() }
        lyrShift = 0L; autoShift = 0L
        lyrChip.visibility = if (lyr != null) View.VISIBLE else View.GONE
        notice.visibility = View.GONE
        qualityBtn.text = "Calidad"
        loading.visibility = View.VISIBLE
        // bloqueado hace poco: ni se pregunta (solo lo alargaría)
        if (System.currentTimeMillis() < botUntil) { showBot(); return }
        job = lifecycleScope.launch {
            suspend fun fetch() = withContext(Dispatchers.IO) {
                noticeMsg = null
                fun isRestricted(e: Throwable) = !isBot(e) && e.javaClass.simpleName.contains("AgeRestricted") ||
                    e.message.orEmpty().let { m -> m.contains("confirm your age", true) || m.contains("LOGIN_REQUIRED") || m.contains("age-restricted", true) }
                // sin enlace: el primer video que da YouTube para «artista título»
                val found = if (item.url != null) emptyList() else YtDownloader.search(item.q!!, "videos").items.filter { it.kind == "song" }.take(3).map { it.url }
                val first = item.url ?: found.firstOrNull()
                if (first == null && item.song == null) throw IllegalStateException("No se encontró el video en YouTube")
                var last: Throwable? = null
                if (first != null) {
                    try { val o = YtDownloader.videoOptions(first); ytUrl = first; return@withContext o to YtDownloader.lastInfo }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Throwable) { last = e; android.util.Log.w("JdctVideo", "no se pudo abrir $first", e); if (isBot(e)) throw e }
                }
                // tiene restricción de edad (o no está): la canción con su portada (la versión de YouTube Music)
                val plan = listOfNotNull(item.song) + if (last != null && isRestricted(last) && item.song != null) emptyList() else found.drop(1)
                for (u in plan.distinct()) {
                    try {
                        val o = YtDownloader.videoOptions(u); ytUrl = u
                        if (u == item.song) noticeMsg = if (last != null && isRestricted(last))
                            "Este video tiene restricción de edad en YouTube y no se puede ver aquí.\nSe escucha la canción con su portada."
                            else "El video no está disponible.\nSe escucha la canción con su portada."
                        return@withContext o to YtDownloader.lastInfo
                    }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Throwable) { last = e; android.util.Log.w("JdctVideo", "no se pudo abrir $u", e); if (isBot(e)) throw e }
                }
                throw last ?: IllegalStateException("No se encontró el video en YouTube")
            }
            // un intento más si YouTube falla de pasada
            var r = runCatching { fetch() }
            if (r.isFailure && r.exceptionOrNull() !is kotlinx.coroutines.CancellationException && !isBot(r.exceptionOrNull()) && i == idx) {
                kotlinx.coroutines.delay(1500); r = runCatching { fetch() }
            }
            if (i != idx) return@launch
            val (list, inf) = r.getOrNull() ?: run {
                val e = r.exceptionOrNull()
                if (e is kotlinx.coroutines.CancellationException) return@launch
                android.util.Log.w("JdctVideo", "falló el video ${i + 1}: ${item.title}", e)
                // bloqueo: no pasa solo al siguiente (antes recorría toda la cola sin mostrar ningún video)
                if (isBot(e)) { showBot(); return@launch }
                val name = e?.javaClass?.simpleName.orEmpty()
                val why = when {
                    e is org.schabi.newpipe.extractor.exceptions.ReCaptchaException -> "YouTube pidió verificar que no eres un robot"
                    name.contains("AgeRestricted") -> "tiene restricción de edad"
                    name.contains("Geographic") -> "no está disponible en tu país"
                    name.contains("Unavailable") || name.contains("Private") || name.contains("Removed") -> "ya no está disponible en YouTube"
                    e is java.io.IOException -> "se cortó la conexión"
                    e is IllegalStateException -> "no se encontró en YouTube"
                    else -> "YouTube no lo dejó abrir"
                }
                loading.visibility = View.GONE
                if (queue.size <= 1) { Toast.makeText(this@VideoActivity, "No se pudo abrir el video: $why.", Toast.LENGTH_LONG).show(); finish(); return@launch }
                // con lista: avisa y pasa solo al siguiente
                val next = i + 1 < queue.size
                Toast.makeText(this@VideoActivity, "«${item.title}» $why." + if (next) " Pasando al siguiente…" else "", Toast.LENGTH_LONG).show()
                if (next) { kotlinx.coroutines.delay(1800); if (idx == i) load(i + 1) }
                return@launch
            }
            opts = list.filter { !it.audioOnly }; info = inf
            noticeMsg?.let { m ->
                notice.text = m
                notice.visibility = View.VISIBLE
                // el aviso se va solo a los 8 segundos (la canción sigue)
                notice.postDelayed({ if (idx == i) notice.visibility = View.GONE }, 8000)
            }
            if (opts.isEmpty() || inf == null) {
                loading.visibility = View.GONE
                if (queue.size <= 1) { Toast.makeText(this@VideoActivity, "Este video no se puede ver en este teléfono", Toast.LENGTH_LONG).show(); finish(); return@launch }
                val next = i + 1 < queue.size
                Toast.makeText(this@VideoActivity, "«${item.title}» no se puede ver en este teléfono." + if (next) " Pasando al siguiente…" else "", Toast.LENGTH_LONG).show()
                if (next) { kotlinx.coroutines.delay(1800); if (idx == i) load(i + 1) }
                return@launch
            }
            // la mejor que el teléfono puede ver, sin pasar de 1080p (480p ahorrando datos), o la que elegiste
            val max = prefMax ?: if (Online.lowQuality(this@VideoActivity)) 480 else 1080
            play(opts.firstOrNull { height(it) <= max } ?: opts.last(), 0)
        }
    }

    private fun height(o: VideoOpt) = Regex("""(\d+)p""").find(o.title)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    /** Un botón de la barra de arriba: fondo oscuro con borde (más claro si [strong]) y efecto al tocar */
    private fun chip(t: String, boxed: Boolean, strong: Boolean = false, onClick: () -> Unit) = TextView(this).apply {
        text = t; setTextColor(Color.WHITE); textSize = 15f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minHeight = dp(42); minWidth = dp(48)
        setPadding(dp(16), dp(9), dp(16), dp(9))
        if (boxed) {
            val shape = GradientDrawable().apply {
                cornerRadius = dp(21).toFloat()
                setColor(if (strong) 0x40FFFFFF else 0x66000000)
                setStroke(dp(1), if (strong) 0xCCFFFFFF.toInt() else 0x99FFFFFF.toInt())
            }
            // con el foco del control remoto: fondo claro y borde grueso (antes no se veía cuál estaba elegido)
            val focus = GradientDrawable().apply {
                cornerRadius = dp(21).toFloat(); setColor(0x88FFFFFF.toInt()); setStroke(dp(3), Color.WHITE)
            }
            val states = android.graphics.drawable.StateListDrawable().apply {
                addState(intArrayOf(android.R.attr.state_focused), focus)
                addState(intArrayOf(), shape)
            }
            background = android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x55FFFFFF), states, null)
        }
        isClickable = true; isFocusable = true
        setOnClickListener { onClick() }
    }

    private fun pickQuality() {
        if (opts.isEmpty()) return
        val labels = opts.map { o -> (if (o === cur) "• " else "") + "${o.title}  ·  ${o.sub}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("Calidad del video").setItems(labels) { _, i ->
            val p = player ?: return@setItems
            prefMax = height(opts[i])
            if (opts[i] !== cur) play(opts[i], p.currentPosition)
        }.show()
    }

    /** Pone a sonar una calidad (imagen y sonido van por separado en HD: se juntan al reproducir) */
    private fun play(o: VideoOpt, at: Long) {
        val inf = info ?: return
        val p = player ?: return
        val (v, a) = YtDownloader.streamsOf(inf, o)
        if (v == null) { Toast.makeText(this, "Esa calidad ya no está disponible", Toast.LENGTH_SHORT).show(); return }
        cur = o
        qualityBtn.text = o.title
        loading.visibility = View.VISIBLE
        fun src(url: String): MediaSource {
            val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) YoutubeParsingHelper.getVisionOsUserAgent(null) else YtDownloader.UA
            val http = DefaultHttpDataSource.Factory().setUserAgent(ua).setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15_000).setReadTimeoutMs(20_000)
            return ProgressiveMediaSource.Factory(DataSource.Factory { Chunked(http.createDataSource()) }).createMediaSource(MediaItem.fromUri(Uri.parse(url)))
        }
        val media = if (a == null) src(v.content) else MergingMediaSource(true, src(v.content), src(a.content))
        p.setMediaSource(media, at)
        p.prepare()
        p.playWhenReady = true
    }

    /** Televisor: mientras se usa el control, los controles y la barra de arriba no se esconden */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        // las teclas multimedia (control remoto, audífonos) son del video: antes, si el foco no estaba en el video,
        // le llegaban a la música de fondo (cambiaba de canción sin verse) y el video no pasaba al siguiente
        val c = ctl
        val k = event.keyCode
        val media = k == android.view.KeyEvent.KEYCODE_MEDIA_NEXT || k == android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS ||
            k == android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || k == android.view.KeyEvent.KEYCODE_HEADSETHOOK ||
            k == android.view.KeyEvent.KEYCODE_MEDIA_PLAY || k == android.view.KeyEvent.KEYCODE_MEDIA_PAUSE ||
            k == android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD || k == android.view.KeyEvent.KEYCODE_MEDIA_REWIND
        if (media && c != null) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN && event.repeatCount == 0) when (k) {
                android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> c.seekToNext()
                android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> c.seekToPrevious()
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> c.play()
                android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> c.pause()
                android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> c.seekTo(c.currentPosition + 15_000)
                android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> c.seekTo((c.currentPosition - 5_000).coerceAtLeast(0))
                else -> if (c.isPlaying) c.pause() else c.play()
            }
            return true
        }
        if (c != null && ::view.isInitialized && Tv.on(this) && !view.isControllerFullyVisible &&
            (k == android.view.KeyEvent.KEYCODE_DPAD_LEFT || k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT)) {
            if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                val d = if (k == android.view.KeyEvent.KEYCODE_DPAD_RIGHT) 10_000L else -10_000L
                c.seekTo((c.currentPosition + d).coerceIn(0L, maxOf(0L, c.duration)))
                view.showController()
            }
            return true
        }
        if (event.action == android.view.KeyEvent.ACTION_DOWN && ::view.isInitialized && Tv.on(this) &&
            event.keyCode != android.view.KeyEvent.KEYCODE_BACK && (bar.hasFocus() || view.isControllerFullyVisible)) view.showController()
        return super.dispatchKeyEvent(event)
    }

    override fun onStart() { super.onStart(); ticker.removeCallbacks(tick); ticker.post(tick) }
    override fun onStop() { super.onStop(); ticker.removeCallbacks(tick); player?.pause() }

    override fun onDestroy() { player?.release(); player = null; super.onDestroy() }
}

/**
 * Lee por partes de 4 MB (como el descargador): YouTube corta o frena las lecturas largas de una sola vez.
 */
@UnstableApi
private class Chunked(private val up: DataSource, private val chunk: Long = 4L shl 20) : DataSource {
    private var spec: DataSpec? = null
    private var pos = 0L
    private var end = -1L   // fin (exclusivo); -1 = aún no se sabe
    private var left = 0L

    override fun addTransferListener(transferListener: TransferListener) = up.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        spec = dataSpec
        pos = dataSpec.position
        end = if (dataSpec.length != C.LENGTH_UNSET.toLong()) pos + dataSpec.length else -1
        openPart()
        return if (end >= 0) end - pos else C.LENGTH_UNSET.toLong()
    }

    /** false = ya no hay más (YouTube respondió 416: se pidió desde el final del archivo) */
    private fun openPart(): Boolean {
        val len = if (end >= 0) minOf(chunk, end - pos) else chunk
        if (len <= 0) return false
        val got = try {
            up.open(spec!!.buildUpon().setPosition(pos).setLength(len).build())
        } catch (e: androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
            if (e.responseCode == 416 && pos > (spec?.position ?: 0)) { end = pos; return false }
            throw e
        }
        left = if (got != C.LENGTH_UNSET.toLong()) minOf(got, len) else len
        // el tamaño total, por si no se sabía
        if (end < 0) up.responseHeaders.entries.firstOrNull { it.key.equals("Content-Range", true) }?.value?.firstOrNull()
            ?.substringAfter('/')?.toLongOrNull()?.let { end = it }
        return true
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (end in 0..pos) return C.RESULT_END_OF_INPUT
        if (left <= 0) { up.close(); if (!openPart()) return C.RESULT_END_OF_INPUT }
        var r = up.read(buffer, offset, minOf(length.toLong(), left).toInt())
        if (r == C.RESULT_END_OF_INPUT) {
            // terminó esta parte antes de lo pedido: sin final conocido es el final del archivo
            if (end < 0 || pos >= end) return C.RESULT_END_OF_INPUT
            up.close(); if (!openPart()) return C.RESULT_END_OF_INPUT
            r = up.read(buffer, offset, minOf(length.toLong(), left).toInt())
            if (r == C.RESULT_END_OF_INPUT) return r
        }
        pos += r; left -= r
        return r
    }

    override fun getUri(): Uri? = up.uri
    override fun getResponseHeaders(): Map<String, List<String>> = up.responseHeaders
    override fun close() = up.close()
}
