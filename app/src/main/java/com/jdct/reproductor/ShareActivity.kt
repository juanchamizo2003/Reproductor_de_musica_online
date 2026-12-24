package com.jdct.reproductor

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.Downloads
import com.jdct.reproductor.data.Online
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.YtDownloader
import com.jdct.reproductor.data.YtItem
import com.jdct.reproductor.data.VideoOpt
import com.jdct.reproductor.data.VideoDownloads
import com.jdct.reproductor.ui.Btn
import com.jdct.reproductor.ui.JdctTheme
import com.jdct.reproductor.ui.P

/**
 * Compartir desde YouTube: una ventana pequeña encima de YouTube para bajar la canción,
 * guardarla en la biblioteca o escucharla, sin salir de lo que estabas viendo.
 */
class ShareActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = intent?.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val links = Regex("""https?://\S+""").findAll(text).map { it.value.trimEnd('.', ',', ')') }.toList()
        // una lista o álbum de Spotify: se abre la app y se pasa entera a Música
        links.firstOrNull { com.jdct.reproductor.data.Extras.isSpotify(it) }?.let { openApp(it, play = false); return }
        val url0 = links.firstOrNull { YtDownloader.isLink(it) }
        // enlace de búsqueda (una canción que alguien compartió desde Música): se busca por su nombre
        val searchQ = url0?.takeIf { it.contains("/search") }?.let { runCatching { android.net.Uri.parse(it).getQueryParameter("q") }.getOrNull() }
        val url = url0?.takeIf { searchQ == null }
        // desde el menú de una canción sin enlace: se busca su video por nombre
        val q = intent?.getStringExtra("ytq") ?: searchQ
        if (url == null && q != null) {
            setContent {
                val st by Store.settings.collectAsState()
                JdctTheme(st.theme) { ShareSheet(q, query = true) }
            }
            return
        }
        if (url == null) {
            Toast.makeText(this, "Comparte un enlace de YouTube para escucharlo o descargarlo", Toast.LENGTH_LONG).show()
            finish(); return
        }
        // una playlist o un álbum se abre en la app (son muchas canciones para esta ventana)
        if (YtDownloader.isPlaylistLink(url)) { openApp(url, play = false); return }
        setContent {
            val st by Store.settings.collectAsState()
            JdctTheme(st.theme) { ShareSheet(url) }
        }
    }

    private fun openApp(url: String, play: Boolean) {
        startActivity(Intent(this, MainActivity::class.java).putExtra("ytlink", url).putExtra("ytplay", play)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }

    /** Se abrió desde la app (menú de una canción), no desde YouTube */
    private val fromApp get() = intent.getBooleanExtra("formats", false)

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    @Composable
    private fun ShareSheet(url: String, query: Boolean = false) {
        var item by remember { mutableStateOf<YtItem?>(null) }
        var err by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(url) {
            runCatching { YtDownloader.search(url, if (query) "videos" else "songs").items.firstOrNull { it.kind == "song" } }
                .onSuccess { if (it == null) err = if (query) "No se encontró el video en YouTube" else "No se encontró la canción" else item = it }
                .onFailure { err = if (it is java.io.IOException) "Sin conexión. Revisa tu internet." else "No se pudo abrir este enlace" }
        }
        // fondo oscuro: tocar fuera cierra sin hacer nada
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(remember { MutableInteractionSource() }, null) { finish() }, contentAlignment = Alignment.BottomCenter) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(P.surface)
                .clickable(remember { MutableInteractionSource() }, null) { }   // tocar la ventana no la cierra
                .navigationBarsPadding().padding(20.dp)) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(P.line))
                Text("Música", color = P.muted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp, bottom = 10.dp))
                val it = item
                when {
                    err != null -> {
                        Text(err!!, color = P.fg, fontSize = 15.sp, modifier = Modifier.padding(vertical = 12.dp))
                        Btn("Cerrar", "sec", modifier = Modifier.fillMaxWidth()) { finish() }
                    }
                    it == null -> Row(Modifier.fillMaxWidth().height(96.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = P.fg, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                        Text("Buscando la canción…", color = P.muted, fontSize = 15.sp, modifier = Modifier.padding(start = 14.dp))
                    }
                    else -> Loaded(it)
                }
            }
        }
    }

    @Composable
    private fun Loaded(it: YtItem) {
        var fmt by remember { mutableStateOf(intent.getBooleanExtra("formats", false)) }
        if (fmt) { Formats(it) { fmt = false }; return }
        val olib by Store.olib.collectAsState()
        val id = Online.idFor(it.url)
        val inLib = id in olib
        val dl = Downloads.find(it.url)
        val have = dl?.state == "done"
        Row(verticalAlignment = Alignment.CenterVertically) {
            val bmp by produceState(it.thumb?.let { u -> YtDownloader.peekThumb(u, 300) }, it.thumb) { if (value == null && it.thumb != null) value = YtDownloader.thumb(it.thumb, 300) }
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).background(P.surface2), contentAlignment = Alignment.Center) {
                val b = bmp
                if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Rounded.MusicNote, null, tint = P.muted)
            }
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text(it.title, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val d = it.durationSec
                Text(it.artist + if (d > 0) " · %d:%02d".format(d / 60, d % 60) else "", color = P.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (have) Text("Ya está en tu teléfono", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
                else if (dl != null && dl.state != "error") Text("Se está descargando", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Column(Modifier.padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!have && (dl == null || dl.state == "error")) Btn("Descargar", "pri", Icons.Rounded.Download, Modifier.fillMaxWidth()) {
                Online.blocked(this@ShareActivity)?.let { why -> toast(why); return@Btn }
                Downloads.start(this@ShareActivity, it)
                toast("Descargando «${it.title}»: sigue en YouTube, te avisa al terminar")
                finish()
            }
            if (!have) Btn(if (inLib) "Ya está en tu biblioteca" else "Agregar a mi biblioteca", "sec",
                if (inLib) Icons.Rounded.LibraryAddCheck else Icons.Rounded.LibraryAdd, Modifier.fillMaxWidth()) {
                if (!inLib) { Store.addToLib(listOf(Online.register(it))); toast("Agregada a tu biblioteca: está en Canciones") }
                finish()
            }
            Btn("Descargar video o elegir formato", "sec", Icons.Rounded.Movie, Modifier.fillMaxWidth()) { fmt = true }
            Btn("Escuchar ahora", "out", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth()) { openApp(it.url, play = true) }
        }
    }

    private fun mb(b: Long) = when {
        b <= 0 -> ""
        b >= 1_000_000_000 -> "%.1f GB".format(b / 1e9)
        b >= 10_000_000 -> "%.0f MB".format(b / 1e6)
        else -> "%.1f MB".format(b / 1e6)
    }

    /** Todas las calidades y formatos del video, y solo el sonido */
    @Composable
    private fun Formats(it: YtItem, onBack: () -> Unit) {
        var opts by remember { mutableStateOf<List<VideoOpt>?>(null) }
        var err by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(it.url) {
            runCatching { YtDownloader.videoOptions(it.url) }
                .onSuccess { l -> if (l.isEmpty()) err = "Este video no tiene formatos para descargar" else opts = l }
                .onFailure { e -> err = if (e is java.io.IOException) "Sin conexión. Revisa tu internet." else "No se pudieron leer los formatos" }
        }
        val dl = Downloads.find(it.url)
        val songBusy = dl != null && dl.state != "error"
        // nombre del archivo de video: como en YouTube («Artista - Título»)
        val name = if (it.title.contains(" - ") || it.artist.isBlank()) it.title else "${it.artist} - ${it.title}"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver", tint = P.fg, modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onBack).padding(6.dp).size(24.dp))
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text("Elige calidad y formato", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(it.title, color = P.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        val l = opts
        when {
            err != null -> {
                Text(err!!, color = P.fg, fontSize = 15.sp, modifier = Modifier.padding(vertical = 14.dp))
                Btn("Volver", "sec", modifier = Modifier.fillMaxWidth()) { onBack() }
            }
            l == null -> Row(Modifier.fillMaxWidth().height(96.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = P.fg, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
                Text("Buscando formatos…", color = P.muted, fontSize = 15.sp, modifier = Modifier.padding(start = 14.dp))
            }
            else -> LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp).padding(top = 8.dp)) {
                val vids = l.filter { o -> !o.audioOnly }; val auds = l.filter { o -> o.audioOnly }
                if (vids.isNotEmpty()) {
                    item { Section("Video", "Se guarda en Descargar › Descargas › Videos y en la Galería" +
                        (YtDownloader.hiddenLast.let { h -> if (h > 0) ". Se ocultaron $h calidades que este teléfono no puede reproducir" else "" })) }
                    items(vids) { o -> OptRow(o) { getVideo(it, name, o) } }
                }
                if (auds.isNotEmpty()) {
                    item { Section("Solo audio", if (songBusy) (if (dl?.state == "done") "Ya está en tu teléfono" else "Se está descargando") else "Va a tu música, con nombre y portada") }
                    if (!songBusy) items(auds) { o -> OptRow(o) { getAudio(it, o) } }
                }
            }
        }
    }

    @Composable
    private fun Section(t: String, sub: String) = Column(Modifier.padding(top = 14.dp, bottom = 4.dp)) {
        Text(t, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(sub, color = P.muted, fontSize = 12.5.sp)
    }

    @Composable
    private fun OptRow(o: VideoOpt, onClick: () -> Unit) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(if (o.audioOnly) Icons.Rounded.MusicNote else Icons.Rounded.Movie, null, tint = P.muted, modifier = Modifier.size(22.dp))
            Text(o.title, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp).width(86.dp))
            Text(o.sub, color = P.muted, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(mb(o.bytes), color = P.muted, fontSize = 13.5.sp, modifier = Modifier.padding(start = 8.dp))
            Icon(Icons.Rounded.Download, "Descargar", tint = P.fg, modifier = Modifier.padding(start = 10.dp).size(22.dp))
        }
    }

    private fun getVideo(it: YtItem, name: String, o: VideoOpt) {
        Online.blocked(this)?.let { why -> toast(why); return }
        // la imagen y el sonido se bajan aparte y luego se unen: hace falta el doble de espacio un momento
        if (o.bytes > 0 && cacheDir.usableSpace < o.bytes * 2 + 50_000_000L) { toast("No hay espacio suficiente en el teléfono para este video (${mb(o.bytes)})"); return }
        VideoDownloads.start(this, it.url, name, o)
        toast("Descargando el video en ${o.title}" + (if (fromApp) "" else ": sigue en YouTube") + ". Lo verás en Descargar › Descargas › Videos")
        finish()
    }

    private fun getAudio(it: YtItem, o: VideoOpt) {
        Online.blocked(this)?.let { why -> toast(why); return }
        Downloads.start(this, it, o.aItag)
        toast("Descargando «${it.title}» en ${o.title} ${o.sub}" + if (fromApp) "" else ": sigue en YouTube, te avisa al terminar")
        finish()
    }
}
