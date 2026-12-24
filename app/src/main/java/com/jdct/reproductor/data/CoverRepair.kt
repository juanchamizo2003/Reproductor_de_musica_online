package com.jdct.reproductor.data

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer

/**
 * «Guardar las portadas dentro de las descargas»: a las canciones de Música/Descargas que no llevan
 * la portada adentro (bajadas antes de la 9.4, o en calidad Alta) se la busca y se escribe en el archivo,
 * junto con el nombre y el artista. Así se ve al compartirlas y no se pierde al reinstalar la app.
 */
object CoverRepair {
    var running by mutableStateOf(false); private set
    var done by mutableIntStateOf(0); private set
    var total by mutableIntStateOf(0); private set
    var result by mutableStateOf<String?>(null); private set
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private const val TAG = "JdctPortadas"

    private fun kind(s: Song): String? = when {
        s.fileName.endsWith(".m4a", true) || s.mime.contains("mp4", true) -> "m4a"
        s.fileName.endsWith(".ogg", true) || s.mime.contains("ogg", true) -> "ogg"
        else -> null
    }

    /** Lado más chico de la portada que lleva adentro (0 = no tiene) */
    fun embeddedSide(ctx: Context, uri: Uri): Int = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            val b = r.embeddedPicture ?: return@runCatching 0
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(b, 0, b.size, o)
            minOf(o.outWidth, o.outHeight).coerceAtLeast(1)
        } finally { r.release() }
    }.getOrDefault(0)

    private fun fileSide(f: File): Int {
        if (!f.exists()) return 0
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, o)
        return minOf(o.outWidth, o.outHeight).coerceAtLeast(0)
    }

    /** Las que se pueden arreglar: M4A u OGG sin portada adentro o con una muy chica (las de antes eran de 120 px).
     *  Leer cada archivo tarda: llamar fuera del hilo principal. */
    fun needing(ctx: Context, songs: List<Song>): List<Song> = songs.filter { kind(it) != null && embeddedSide(ctx, it.uri) < GOOD }
    private const val GOOD = 300

    fun start(ctx: Context, songs: List<Song>) {
        if (running || songs.isEmpty()) return
        running = true; done = 0; total = songs.size; result = null
        val app = ctx.applicationContext
        scope.launch {
            var ok = 0; var noCover = 0; var fail = 0
            for (s in songs) {
                when (fixOne(app, s)) { 0 -> ok++; 1 -> noCover++; else -> fail++ }
                done++
            }
            Store.bumpArt()
            result = buildString {
                append(if (ok == 1) "1 canción arreglada" else "$ok canciones arregladas")
                if (noCover > 0) append(" · $noCover sin portada encontrada")
                if (fail > 0) append(" · $fail no se pudieron cambiar")
            }
            running = false
        }
    }

    /** 0 = lista · 1 = no se encontró la portada · 2 = no se pudo escribir */
    private suspend fun fixOne(ctx: Context, s: Song): Int {
        val k = kind(s) ?: return 2
        val n = System.nanoTime()
        val cover = File(ctx.cacheDir, "fix_cover_$n.jpg")
        val tmp = File(ctx.cacheDir, "fix_$n.$k")
        try {
            val (title, artist) = names(s)
            if (!findCover(ctx, s, title, artist, cover)) return 1
            ctx.contentResolver.openInputStream(s.uri)?.use { inp -> FileOutputStream(tmp).use { inp.copyTo(it) } } ?: return 2
            if (tmp.length() == 0L) return 2
            val album = s.album.takeIf { it.isNotBlank() && !it.equals("Descargas", true) && !it.startsWith("<") }
            val ok = if (k == "m4a") Tagger.write(tmp, title, artist, album, cover) else OpusTags.write(tmp, title, artist, album, cover)
            if (!ok || tmp.length() == 0L) return 2
            // antes de escribir encima del original: misma duración y con portada
            val check = runCatching {
                val r = MediaMetadataRetriever()
                try {
                    r.setDataSource(tmp.path)
                    val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    r.embeddedPicture != null && (s.durationMs <= 0 || kotlin.math.abs(dur - s.durationMs) < 2000)
                } finally { r.release() }
            }.getOrDefault(false)
            if (!check) { Log.w(TAG, "el archivo nuevo no pasó la revisión: ${s.fileName}"); return 2 }
            // se escribe encima del original (el archivo nuevo ya está completo y revisado)
            ctx.contentResolver.openFileDescriptor(s.uri, "rw")?.use { pfd ->
                FileOutputStream(pfd.fileDescriptor).use { out ->
                    val ch = out.channel
                    ch.truncate(0); ch.position(0)
                    tmp.inputStream().use { it.copyTo(out) }
                    ch.truncate(tmp.length())
                    runCatching { out.fd.sync() }
                }
            } ?: return 2
            // la app también la muestra al instante
            if (fileSide(Store.coverFile(s.id)) < GOOD) ArtLoader.saveCustomCover(ctx, s.id, Uri.fromFile(cover))
            rescan(ctx, s.uri)
            return 0
        } catch (e: Throwable) {
            Log.w(TAG, "no se pudo arreglar ${s.fileName}", e)
            return 2
        } finally {
            tmp.delete(); cover.delete()
        }
    }

    /** Nombre y artista: lo que la app sabe; si no, «Artista - Canción» del nombre del archivo */
    private fun names(s: Song): Pair<String, String> {
        Store.overrides.value[s.id]?.let { o -> if (!o.title.isNullOrBlank()) return o.title to (o.artist ?: s.artist.takeIf { real(it) }.orEmpty()) }
        if (real(s.artist)) return s.title to s.artist
        val base = s.fileName.substringBeforeLast('.').ifBlank { s.title }
        val parts = base.split(" - ", limit = 2)
        return if (parts.size == 2) parts[1].trim() to parts[0].trim() else s.title to ""
    }
    private fun real(a: String) = a.isNotBlank() && !a.startsWith("<") && !a.equals("unknown", true)

    /** 1) la copia de la app · 2) el video del que salió · 3) buscarla en YouTube Music por nombre y artista */
    private suspend fun findCover(ctx: Context, s: Song, title: String, artist: String, out: File): Boolean {
        val mine = Store.coverFile(s.id)
        if (fileSide(mine) >= GOOD) { mine.copyTo(out, overwrite = true); return true }
        DlStore.urlOf(s.id)?.let { url ->
            val thumb = runCatching { YtDownloader.init(); YtDownloader.bestThumb(StreamInfo.getInfo(ServiceList.YouTube, url).thumbnails) }.getOrNull()
            if (thumb != null && runCatching { Downloads.squareCover(thumb, out) }.getOrDefault(false)) return true
        }
        if (title.isBlank()) return false
        val items = runCatching { YtDownloader.search(listOf(artist, title).filter { it.isNotBlank() }.joinToString(" "), "songs").items }.getOrNull() ?: return false
        val want = norm(title)
        val hit = items.firstOrNull { it.kind == "song" && norm(it.title).let { t -> t.isNotEmpty() && (t.contains(want) || want.contains(t)) } } ?: return false
        val thumb = hit.thumb ?: return false
        return runCatching { Downloads.squareCover(thumb, out) }.getOrDefault(false)
    }

    private fun norm(t: String) = Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").replace(Regex("\\(.*?\\)|\\[.*?]"), "").replace(Regex("[^a-z0-9]"), "")

    /** Que Android vuelva a leer el archivo (portada, nombre y artista nuevos) */
    private fun rescan(ctx: Context, uri: Uri) {
        @Suppress("DEPRECATION")
        val path = runCatching {
            ctx.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: return
        MediaScannerConnection.scanFile(ctx, arrayOf(path), null, null)
    }
}
