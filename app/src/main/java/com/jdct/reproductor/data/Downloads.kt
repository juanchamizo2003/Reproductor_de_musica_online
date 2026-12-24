package com.jdct.reproductor.data

import android.app.Service
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.jdct.reproductor.App
import com.jdct.reproductor.Notify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

/** Preferencias y memoria del módulo Descargar (se guardan en el teléfono) */
object DlStore {
    private lateinit var prefs: SharedPreferences
    /** calidad alta (Opus ~160 kbps) en vez de normal (M4A ~128 kbps) */
    var high by mutableStateOf(false); private set
    /** buscar la letra al terminar cada descarga */
    var lyrics by mutableStateOf(true); private set
    /** al bajar un álbum o playlist, crear una lista con su nombre */
    var makeList by mutableStateOf(true); private set
    val history = mutableStateListOf<String>()
    /** enlace de YouTube → canción de la biblioteca que salió de él */
    private val owned = HashMap<String, Long>()

    fun init(ctx: Context) {
        if (::prefs.isInitialized) return
        prefs = ctx.getSharedPreferences("descargas", Context.MODE_PRIVATE)
        high = prefs.getBoolean("high", false)
        lyrics = prefs.getBoolean("lyrics", true)
        makeList = prefs.getBoolean("makeList", true)
        history.addAll(prefs.getString("history", "").orEmpty().split('\n').filter { it.isNotBlank() })
        artists.addAll(prefs.getString("artists", "").orEmpty().split('\n').filter { it.isNotBlank() }
            .map { l -> l.substringBefore('\t') to l.substringAfter('\t', "").ifBlank { null } })
        runCatching {
            val o = JSONObject(prefs.getString("owned", "{}").orEmpty())
            o.keys().forEach { k -> owned[k] = o.getLong(k) }
        }
    }

    fun useHigh(v: Boolean) { high = v; prefs.edit().putBoolean("high", v).apply() }
    fun useLyrics(v: Boolean) { lyrics = v; prefs.edit().putBoolean("lyrics", v).apply() }
    fun useMakeList(v: Boolean) { makeList = v; prefs.edit().putBoolean("makeList", v).apply() }

    fun addHistory(q: String) {
        val t = q.trim(); if (t.isEmpty()) return
        history.removeAll { it.equals(t, true) }; history.add(0, t)
        while (history.size > 15) history.removeAt(history.lastIndex)
        saveHistory()
    }
    /** Artistas que abriste en Descargar (nombre y foto), el más reciente primero: salen en la pestaña «Artistas» */
    val artists = mutableStateListOf<Pair<String, String?>>()
    fun addArtist(name: String, photo: String?) {
        val n = name.trim(); if (n.isEmpty() || !::prefs.isInitialized) return
        val old = artists.firstOrNull { it.first.equals(n, true) }
        val p = photo ?: old?.second
        if (artists.firstOrNull() == n to p) return
        artists.removeAll { it.first.equals(n, true) }; artists.add(0, n to p)
        while (artists.size > 12) artists.removeAt(artists.lastIndex)
        saveArtists()
    }
    fun removeArtist(name: String) { artists.removeAll { it.first == name }; saveArtists() }
    private fun saveArtists() = prefs.edit().putString("artists", artists.joinToString("\n") { "${it.first}\t${it.second.orEmpty()}" }).apply()

    fun removeHistory(q: String) { history.remove(q); saveHistory() }
    fun clearHistory() { history.clear(); saveHistory() }
    private fun saveHistory() = prefs.edit().putString("history", history.joinToString("\n")).apply()

    fun ownedId(url: String): Long? = synchronized(owned) { owned[url] }
    /** El enlace de YouTube del que salió una canción descargada (si se sabe) */
    fun urlOf(id: Long): String? = synchronized(owned) { owned.entries.firstOrNull { it.value == id }?.key }
    fun setOwned(url: String, id: Long) {
        val json = synchronized(owned) { owned[url] = id; JSONObject(owned as Map<*, *>).toString() }
        prefs.edit().putString("owned", json).apply()
    }
}

/** Una descarga en la lista (estado visible en la pantalla Descargar) */
class Dl(val item: YtItem, val batch: Int? = null, val itag: Int? = null) {
    var state by mutableStateOf("wait")   // wait · run · done · error
    var progress by mutableFloatStateOf(0f)
    var error by mutableStateOf<String?>(null)
    var songId by mutableStateOf<Long?>(null)
    internal var job: Job? = null
}

/** Un álbum o playlist que se baja entero: al terminar se puede crear una lista con su nombre */
private class Batch(val id: Int, val name: String?, val urls: List<String>, var finished: Boolean = false)

object Downloads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val gate = Semaphore(3)   // de 3 en 3, para no saturar la conexión
    private val lyricLock = Mutex()
    val list = mutableStateListOf<Dl>()
    private val batches = HashMap<Int, Batch>()
    /** aviso para la pantalla (lo muestra y lo borra) */
    var message by mutableStateOf<String?>(null)
    private const val CHUNK = 1L shl 20   // pedazos de 1 MB: YouTube no frena las descargas por partes
    private lateinit var app: Context

    fun find(url: String) = list.firstOrNull { it.item.url == url }
    fun busy() = list.any { it.state == "wait" || it.state == "run" }

    // ---------- guardar la lista para que no se pierda al cerrar la app ----------
    fun load(ctx: Context) {
        app = ctx.applicationContext
        DlStore.init(app)
        val resume = ArrayList<Dl>()
        runCatching {
            val o = JSONObject(File(app.filesDir, "downloads.json").readText())
            val arr = o.getJSONArray("items")
            for (i in 0 until arr.length()) {
                val j = arr.getJSONObject(i)
                val it = YtItem(j.getString("url"), j.getString("title"), j.optString("artist"), j.optLong("dur"),
                    j.optString("thumb").ifBlank { null }, album = j.optString("album").ifBlank { null })
                val d = Dl(it, if (j.has("batch")) j.getInt("batch") else null)
                val was = j.optString("state", "error")
                d.state = if (was == "done") "done" else "error"
                // se cerró la app a mitad: se retoma sola
                if (was == "run" || was == "wait") resume += d
                if (d.state == "error") d.error = j.optString("error").ifBlank { null } ?: "Se interrumpió. Toca reintentar"
                if (j.has("song")) d.songId = j.getLong("song")
                d.progress = if (d.state == "done") 1f else 0f
                list += d
            }
            val bs = o.optJSONArray("batches") ?: JSONArray()
            for (i in 0 until bs.length()) {
                val b = bs.getJSONObject(i)
                val urls = b.getJSONArray("urls").let { a -> List(a.length()) { k -> a.getString(k) } }
                batches[b.getInt("id")] = Batch(b.getInt("id"), b.optString("name").ifBlank { null }, urls, b.optBoolean("finished"))
            }
        }
        if (resume.isNotEmpty()) scope.launch {
            delay(1500)
            resume.forEach { d -> if (d in list && d.state == "error") { d.error = null; d.state = "wait"; run(app, d) } }
            save()
        }
    }

    private fun save() {
        if (!::app.isInitialized) return
        val o = JSONObject()
        o.put("items", JSONArray().apply {
            list.forEach { d ->
                put(JSONObject().apply {
                    put("url", d.item.url); put("title", d.item.title); put("artist", d.item.artist)
                    put("dur", d.item.durationSec); put("thumb", d.item.thumb ?: ""); put("album", d.item.album ?: "")
                    put("state", d.state); d.error?.let { put("error", it) }; d.songId?.let { put("song", it) }
                    d.batch?.let { put("batch", it) }
                })
            }
        })
        o.put("batches", JSONArray().apply {
            batches.values.forEach { b -> put(JSONObject().put("id", b.id).put("name", b.name ?: "").put("finished", b.finished).put("urls", JSONArray(b.urls))) }
        })
        val txt = o.toString()
        scope.launch(Dispatchers.IO) {
            runCatching { val f = File(app.filesDir, "downloads.json.tmp"); f.writeText(txt); f.renameTo(File(app.filesDir, "downloads.json")) }
        }
    }

    // ---------- acciones ----------
    /** [itag]: un formato de audio elegido a mano (si no, el de la calidad de Ajustes) */
    fun start(ctx: Context, item: YtItem, itag: Int? = null) {
        var batch: Int? = null
        find(item.url)?.let { if (it.state != "error") return; list.remove(it); batch = it.batch }
        val d = Dl(item, batch, itag)   // si era de un álbum, sigue siéndolo (para entrar en su lista)
        list.add(0, d)
        run(ctx.applicationContext, d)
        save()
    }

    /** Baja un álbum o playlist entero. Lo que ya tienes no se vuelve a bajar. */
    fun startBatch(ctx: Context, name: String, items: List<YtItem>, songs: List<Song>, byId: Map<Long, Song>): Int {
        val id = (batches.keys.maxOrNull() ?: 0) + 1
        batches[id] = Batch(id, if (DlStore.makeList) name else null, items.map { it.url })
        var n = 0
        items.forEach { it ->
            val have = YtDownloader.owned(it, songs, byId)
            if (have != null) { DlStore.setOwned(it.url, have.id); return@forEach }
            val old = find(it.url)
            if (old != null && old.state != "error") return@forEach
            if (old != null) list.remove(old)
            val d = Dl(it, id)
            list.add(0, d)
            run(ctx.applicationContext, d)
            n++
        }
        save()
        checkBatch(id)
        return n
    }

    fun retry(ctx: Context, d: Dl) {
        if (d.itag != null) { list.remove(d); val n = Dl(d.item, d.batch, d.itag); list.add(0, n); run(ctx.applicationContext, n); save(); return }
        d.error = null; d.progress = 0f; d.state = "wait"; run(ctx.applicationContext, d); save()
    }

    fun cancel(d: Dl) { d.job?.cancel(); list.remove(d); save(); d.batch?.let(::checkBatch); refresh() }

    fun clearFinished() { list.removeAll { it.state == "done" || it.state == "error" }; save() }

    private fun run(app: Context, d: Dl) {
        DownloadService.kick(app)
        d.job = scope.launch {
            gate.withPermit {
                d.state = "run"
                refresh()
                try {
                    val id = withContext(Dispatchers.IO) { fetch(app, d) }
                    d.songId = id; d.progress = 1f; d.state = "done"
                    if (id != null) { DlStore.setOwned(d.item.url, id); Online.adopt(d.item.url, id) }
                    (app as? App)?.scheduleScan(300)
                    if (id != null && DlStore.lyrics) findLyrics(id)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    d.state = "error"
                    d.error = friendly(e)
                }
                save()
                d.batch?.let(::checkBatch)
                refresh()
            }
        }
    }

    /** Si ya terminó todo un álbum: crea la lista con su nombre, en el orden del álbum */
    private fun checkBatch(id: Int) {
        val b = batches[id] ?: return
        if (list.any { it.batch == id && (it.state == "wait" || it.state == "run") }) return
        // «tarde»: el lote ya había terminado y ahora acabó una que se reintentó
        val late = b.finished
        b.finished = true
        save()
        val name = b.name ?: run { if (!late) message = "Álbum descargado"; return }
        val ids = b.urls.mapNotNull { u -> list.firstOrNull { it.item.url == u && it.state == "done" }?.songId ?: DlStore.ownedId(u) }.distinct()
        if (ids.isEmpty()) return
        val exists = Store.playlists.value.firstOrNull { it.name.equals(name, true) }
        if (late) { exists?.let { Store.mergePlaylist(it.id, ids) }; return }   // si borraste la lista, no se vuelve a crear
        if (exists != null) Store.addToPlaylist(exists.id, ids) else Store.newPlaylist(name, ids)
        message = "La lista «$name» ya está en Biblioteca › Listas (${ids.size} canciones)"
    }

    /** Busca la letra de la canción recién bajada (cuando ya está en la biblioteca) */
    private fun findLyrics(id: Long) = scope.launch {
        lyricLock.withLock {
            var waited = 0
            while (Library.byId(id) == null && waited++ < 40) delay(500)
            val s = Library.byId(id) ?: return@withLock
            if (LyricsRepo.rawOf(id).isNotBlank()) return@withLock
            val raw = runCatching { LyricsRepo.autoFind(s) }.getOrNull() ?: return@withLock
            if (LyricsRepo.rawOf(id).isBlank()) LyricsRepo.save(id, raw)
            delay(1000)   // con calma, para no saturar la página de letras
        }
    }

    private fun friendly(e: Throwable): String = when {
        e is ReCaptchaException -> "YouTube pidió verificar. Inténtalo más tarde."
        e is java.net.UnknownHostException || e is java.net.SocketTimeoutException -> "Sin conexión. Revisa tu internet."
        e.javaClass.simpleName.contains("AgeRestricted") -> "Video con restricción de edad"
        e.javaClass.simpleName.contains("Unavailable") || e.javaClass.simpleName.contains("Private") -> "No disponible en YouTube"
        e.javaClass.simpleName.contains("Geographic") -> "No disponible en tu país"
        else -> e.message?.take(90) ?: "No se pudo descargar"
    }

    /** Actualiza el aviso del sistema (mientras baja: progreso fijo; al terminar: resumen) */
    private fun refresh() {
        if (!::app.isInitialized) return
        val active = list.filter { it.state == "wait" || it.state == "run" }
        if (active.isNotEmpty()) {
            val running = active.filter { it.state == "run" }
            val total = active.size
            val p = if (running.isEmpty()) 0f else running.map { it.progress }.average().toFloat()
            Notify.downloading(app, if (total == 1) "Descargando «${active[0].item.title}»" else "Descargando $total canciones",
                if (running.isEmpty()) "En espera…" else "${(p * 100).toInt()} % · " + running.joinToString(" · ") { it.item.title }, (p * 100).toInt())
        } else {
            if (VideoDownloads.busy()) VideoDownloads.poke() else DownloadService.stop(app)
            val ok = list.count { it.state == "done" }; val bad = list.count { it.state == "error" }
            if (ok + bad > 0) Notify.done(app, Notify.DOWNLOADS_DONE, "Descargas terminadas",
                "$ok lista${if (ok == 1) "" else "s"}" + (if (bad > 0) " · $bad con error" else ""), "download")
        }
    }

    private var lastTick = 0L
    private fun tick() {
        val now = System.currentTimeMillis()
        if (now - lastTick < 1000) return
        lastTick = now
        scope.launch { refresh() }
    }

    /** Baja el audio, le pone nombre/artista/portada adentro y lo guarda en Música/Descargas. Devuelve el id de MediaStore. */
    private suspend fun fetch(ctx: Context, d: Dl): Long? {
        val it0 = d.item
        YtDownloader.init()   // si se reintenta recién abierta la app, sin haber buscado nada
        var info = StreamInfo.getInfo(ServiceList.YouTube, it0.url)
        fun chosen(i: StreamInfo) = d.itag?.let { t -> i.audioStreams.firstOrNull { it.itag == t && it.isUrl } }
        var a = chosen(info) ?: YtDownloader.pickAudio(info.audioStreams, DlStore.high) ?: error("Este video no tiene audio para descargar")
        val m4a = a.format == MediaFormat.M4A
        var ext = if (m4a) "m4a" else "webm"
        var mime = if (m4a) "audio/mp4" else "audio/webm"

        val artist = it0.artist.ifBlank { YtDownloader.cleanArtist(info.uploaderName) }
        val title = it0.title.ifBlank { info.name }
        // si el título ya trae «Artista - Canción» (videos), se deja tal cual
        val base = if (title.contains(" - ") || artist.isBlank()) title else "$artist - $title"
        val clean = base.replace(Regex("""[\\/:*?"<>|\n\r\t]"""), "_").trim().take(120).ifEmpty { "Cancion" }

        // 1) a un archivo temporal (para poder escribirle las etiquetas)
        val tmp = File(ctx.cacheDir, "dl_${System.nanoTime()}.$ext")
        val cover = File(ctx.cacheDir, "dl_cover_${System.nanoTime()}.jpg")
        val ogg = File(ctx.cacheDir, "dl_${System.nanoTime()}.ogg")
        try {
            // a veces YouTube niega (403) la dirección que dio: se pide una nueva, hasta 3 veces
            var tries = 0
            while (true) {
                val url = a.content
                val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) YoutubeParsingHelper.getVisionOsUserAgent(null) else YtDownloader.UA
                try { FileOutputStream(tmp).use { stream(url, ua, it) { p -> d.progress = p; tick() } }; break }
                catch (e: Forbidden) {
                    if (++tries >= 3) throw IOException("YouTube no dejó bajarla. Toca reintentar en un rato")
                    d.progress = 0f
                    delay(1500L * tries)
                    info = StreamInfo.getInfo(ServiceList.YouTube, it0.url)
                    // mismo formato que el primero (la extensión ya está decidida)
                    a = chosen(info) ?: info.audioStreams.filter { s -> (s.format == MediaFormat.M4A) == m4a }
                        .let { l -> YtDownloader.pickAudio(l, DlStore.high) } ?: a
                }
            }
            // calidad Alta: Android no deja guardar .webm en Música; se pasa el mismo Opus a .ogg (sin recodificar)
            var file = tmp
            if (!m4a && Build.VERSION.SDK_INT >= 29) {
                if (!runCatching { webmToOgg(tmp, ogg) }.getOrDefault(false)) throw IOException("No se pudo guardar en calidad Alta. Prueba con Normal")
                file = ogg; ext = "ogg"; mime = "audio/ogg"
            }
            val thumbUrl = it0.thumb ?: YtDownloader.bestThumb(info.thumbnails)
            val hasCover = thumbUrl != null && runCatching { squareCover(thumbUrl, cover) }.getOrDefault(false)
            // 2) nombre, artista, álbum y portada dentro del archivo (se ven en cualquier reproductor)
            //    Normal (M4A) con la librería de etiquetas; Alta (.ogg con Opus) con OpusTags
            val tagged = runCatching {
                when {
                    m4a -> Tagger.write(tmp, title, artist, it0.album, if (hasCover) cover else null)
                    ext == "ogg" -> OpusTags.write(ogg, title, artist, it0.album, if (hasCover) cover else null)
                    else -> false
                }
            }.onFailure { android.util.Log.w("JdctDl", "no se pudieron escribir las etiquetas", it) }.getOrDefault(false)

            // 3) a Música/Descargas
            val id: Long? = publish(ctx, file, clean, ext, mime, title, artist, it0.album)
            if (id != null) {
                if (!tagged) Store.setOverride(id, Override(title = title, artist = artist.ifBlank { null }, album = it0.album))
                // la app guarda también su copia (se ve al instante aunque Android tarde en leer la del archivo)
                if (hasCover) ArtLoader.saveCustomCover(ctx, id, Uri.fromFile(cover))
            }
            return id
        } finally {
            tmp.delete(); cover.delete(); ogg.delete()
        }
    }

    /** Copia la pista Opus de un WebM a un contenedor Ogg (mismo audio, sin pérdida). Android 10+. */
    @androidx.annotation.RequiresApi(29)
    private fun webmToOgg(src: File, dst: File): Boolean {
        val ex = android.media.MediaExtractor()
        var mux: android.media.MediaMuxer? = null
        try {
            ex.setDataSource(src.path)
            val t = (0 until ex.trackCount).firstOrNull { i ->
                ex.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME) == android.media.MediaFormat.MIMETYPE_AUDIO_OPUS
            } ?: return false
            ex.selectTrack(t)
            val m = android.media.MediaMuxer(dst.path, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG)
            mux = m
            val ti = m.addTrack(ex.getTrackFormat(t))
            m.start()
            val buf = java.nio.ByteBuffer.allocate(512 * 1024)
            val info = android.media.MediaCodec.BufferInfo()
            var samples = 0
            while (true) {
                val n = ex.readSampleData(buf, 0)
                if (n < 0) break
                info.set(0, n, ex.sampleTime, 0)
                m.writeSampleData(ti, buf, info)
                samples++
                ex.advance()
            }
            m.stop()
            return samples > 0 && dst.length() > 0
        } finally {
            runCatching { mux?.release() }
            ex.release()
        }
    }

    private suspend fun publish(ctx: Context, src: File, clean: String, ext: String, mime: String, title: String, artist: String, album: String?): Long? {
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$clean.$ext")
                put(MediaStore.Audio.Media.MIME_TYPE, mime)
                put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Descargas")
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.ARTIST, artist)
                album?.let { put(MediaStore.Audio.Media.ALBUM, it) }
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val coll = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val dest = ctx.contentResolver.insert(coll, values) ?: error("Android no dejó crear el archivo")
            try {
                ctx.contentResolver.openOutputStream(dest)?.use { out -> src.inputStream().use { it.copyTo(out) } } ?: error("Sin acceso a Música")
                values.clear(); values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                ctx.contentResolver.update(dest, values, null, null)
            } catch (e: Throwable) {
                runCatching { ctx.contentResolver.delete(dest, null, null) }
                throw e
            }
            return ContentUris.parseId(dest)
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Descargas").apply { mkdirs() }
        var f = File(dir, "$clean.$ext"); var n = 1
        while (f.exists()) { f = File(dir, "$clean ($n).$ext"); n++ }
        try { src.copyTo(f) } catch (e: Throwable) { f.delete(); throw e }
        return suspendCancellableCoroutine { k ->
            MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), arrayOf(mime)) { _, uri ->
                k.resume(uri?.let { u -> runCatching { ContentUris.parseId(u) }.getOrNull() })
            }
        }
    }

    /** Portada cuadrada (los videos son 16:9: se recorta el centro) */
    internal fun squareCover(url: String, out: File): Boolean {
        // YouTube Music da la portada en 120 px («=w120-h120…»): se pide la misma en 720 px; si falla, la chica
        val big = url.replace(Regex("""=w\d+-h\d+"""), "=w720-h720").replace(Regex("""=s\d+(-|$)"""), "=s720$1")
        if (big != url && runCatching { squareFrom(big, out) }.getOrDefault(false)) return true
        return squareFrom(url, out)
    }

    private fun squareFrom(url: String, out: File): Boolean {
        val c = URL(url).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", YtDownloader.UA); c.connectTimeout = 10_000; c.readTimeout = 20_000
        val raw = c.inputStream.use { BitmapFactory.decodeStream(it) } ?: return false
        c.disconnect()
        val side = minOf(raw.width, raw.height)
        val sq = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
        val fin = if (side > 720) Bitmap.createScaledBitmap(sq, 720, 720, true) else sq
        FileOutputStream(out).use { fin.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return true
    }

    /** Copia el audio en pedazos con «Range» y va marcando el progreso */
    /** YouTube negó la dirección del audio: se pide otra */
    internal class Forbidden : IOException("YouTube no dejó bajarla")

    internal suspend fun stream(url: String, ua: String, out: OutputStream, onProgress: (Float) -> Unit) {
        var pos = 0L
        var total = -1L
        val buf = ByteArray(64 * 1024)
        while (total < 0 || pos < total) {
            kotlin.coroutines.coroutineContext.ensureActive()
            val c = URL(url).openConnection() as HttpURLConnection
            c.setRequestProperty("User-Agent", ua)
            c.setRequestProperty("Range", "bytes=$pos-${pos + CHUNK - 1}")
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            try {
                val code = c.responseCode
                if (code == 403) throw Forbidden()
                if (code !in 200..299) throw IOException("YouTube respondió $code")
                total = if (code == 200) c.contentLengthLong
                    else c.getHeaderField("Content-Range")?.substringAfter('/')?.toLongOrNull() ?: total
                val before = pos
                c.inputStream.use { inp ->
                    while (true) {
                        kotlin.coroutines.coroutineContext.ensureActive()
                        val r = inp.read(buf)
                        if (r < 0) break
                        out.write(buf, 0, r)
                        pos += r
                        if (total > 0) onProgress((pos.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
                if (code == 200) break
                if (pos == before) throw IOException("La descarga se cortó")
                if (total < 0) break   // sin tamaño conocido: lo que llegó es todo
            } finally { c.disconnect() }
        }
        if (pos == 0L) throw IOException("La descarga llegó vacía")
    }
}

/** Escribe nombre, artista, álbum y portada dentro de un M4A */
internal object Tagger {
    fun write(f: File, title: String, artist: String, album: String?, cover: File?): Boolean {
        org.jaudiotagger.tag.TagOptionSingleton.getInstance().isAndroid = true
        java.util.logging.Logger.getLogger("org.jaudiotagger").level = java.util.logging.Level.OFF
        val af = org.jaudiotagger.audio.AudioFileIO.read(f)
        val tag = af.tagOrCreateAndSetDefault
        tag.setField(org.jaudiotagger.tag.FieldKey.TITLE, title)
        if (artist.isNotBlank()) tag.setField(org.jaudiotagger.tag.FieldKey.ARTIST, artist)
        if (!album.isNullOrBlank()) tag.setField(org.jaudiotagger.tag.FieldKey.ALBUM, album)
        if (cover != null && cover.exists()) {
            val bytes = cover.readBytes()
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)

            val artwork = org.jaudiotagger.tag.images.StandardArtwork().apply {
                binaryData = bytes
                mimeType = "image/jpeg"
                pictureType = 3
                description = ""
                width = opts.outWidth
                height = opts.outHeight
            }
            tag.deleteArtworkField()
            tag.setField(artwork)
        }
        try { af.commit() } catch (e: org.jaudiotagger.audio.exceptions.CannotWriteException) {
            // los M4A de YouTube son «fragmentados»: la librería escribe bien, pero su revisión final se confunde
            // y avisa «incorrect offsets». Se vuelve a leer el archivo y, si quedó todo, vale.
            if (e.message?.contains("incorrect offsets") != true) throw e
            val back = org.jaudiotagger.audio.AudioFileIO.read(f).tag ?: throw e
            if (back.getFirst(org.jaudiotagger.tag.FieldKey.TITLE) != title || (cover != null && back.firstArtwork == null)) throw e
        }
        return true
    }
}

/**
 * Mantiene viva la app mientras hay descargas (aunque la cierres o apagues la pantalla),
 * con el progreso en la notificación.
 */
class DownloadService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val n = Notify.downloadingNotif(this, "Descargando música", "Preparando…", 0)
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) startForeground(Notify.DOWNLOADS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(Notify.DOWNLOADS, n)
        }
        if (!Downloads.busy() && !VideoDownloads.busy()) stopNow()
        return START_NOT_STICKY
    }

    private fun stopNow() {
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE) else stopForeground(true)
        stopSelf()
    }

    companion object {
        @Volatile private var on = false
        fun kick(ctx: Context) {
            if (on) return
            on = true
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, DownloadService::class.java)) }.onFailure { on = false }
        }
        fun stop(ctx: Context) {
            if (!on) return
            on = false
            ctx.stopService(Intent(ctx, DownloadService::class.java))
            Notify.cancel(ctx, Notify.DOWNLOADS)
        }
    }
}
