package com.jdct.reproductor.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

fun hasAudioPermission(ctx: Context): Boolean {
    val p = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    return ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
}

/** Todos los audios del teléfono, leídos del índice de música de Android. */
object Library {
    val songs = MutableStateFlow<List<Song>>(emptyList())
    val loaded = MutableStateFlow(false)
    @Volatile private var map: Map<Long, Song> = emptyMap()
    private val mutex = Mutex()

    fun byId(id: Long): Song? = map[id] ?: Online.song(id)

    private fun cacheFile(ctx: Context) = File(ctx.filesDir, "library_cache.json")

    /**
     * La lista de la última vez, guardada en el teléfono: así la música aparece al instante al abrir la app
     * (la búsqueda de verdad sigue por detrás y actualiza lo que haya cambiado).
     */
    suspend fun loadCache(ctx: Context, warm: Boolean = true) = withContext(Dispatchers.IO) {
        if (songs.value.isNotEmpty() || !hasAudioPermission(ctx)) return@withContext
        val list = runCatching {
            val arr = org.json.JSONArray(cacheFile(ctx).readText())
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val id = o.getLong("i")
                Song(id, ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id), o.getString("t"), o.getString("a"), o.getString("b"),
                    o.optLong("ai"), o.optLong("d"), o.optLong("s"), o.optLong("da"), o.optString("f"), o.optString("n"), o.optString("m"))
            }
        }.getOrNull() ?: return@withContext
        if (list.isEmpty() || songs.value.isNotEmpty()) return@withContext
        NameClean.knownArtists = NameClean.knownFrom(list)
        if (warm && Store.settings.value.cleanNames) list.forEach { runCatching { it.cleanDisplay() } }
        if (songs.value.isEmpty()) { map = list.associateBy { it.id }; songs.value = list }
    }

    private fun saveCache(ctx: Context, list: List<Song>) = runCatching {
        val arr = org.json.JSONArray()
        list.forEach { s ->
            arr.put(org.json.JSONObject().put("i", s.id).put("t", s.title).put("a", s.artist).put("b", s.album).put("ai", s.albumId)
                .put("d", s.durationMs).put("s", s.sizeBytes).put("da", s.dateAddedSec).put("f", s.folder).put("n", s.fileName).put("m", s.mime))
        }
        val tmp = File(ctx.filesDir, "library_cache.tmp")
        tmp.writeText(arr.toString()); tmp.renameTo(cacheFile(ctx))
    }

    suspend fun scan(ctx: Context) = mutex.withLock {
        if (!hasAudioPermission(ctx)) return@withLock
        val list = withContext(Dispatchers.IO) {
            query(ctx).also { l ->
                NameClean.knownArtists = NameClean.knownFrom(l)
                if (Store.settings.value.cleanNames) l.forEach { runCatching { it.cleanDisplay() } }
                saveCache(ctx, l)
            }
        }
        // si no cambió nada, no se vuelve a armar la pantalla
        if (list == songs.value) { loaded.value = true; return@withLock }
        map = list.associateBy { it.id }
        songs.value = list
        loaded.value = true
        ArtLoader.clearMissing()
    }

    fun remove(ids: Collection<Long>) {
        val s = ids.toSet()
        val l = songs.value.filter { it.id !in s }
        map = l.associateBy { it.id }
        songs.value = l
    }

    private fun query(ctx: Context): List<Song> {
        val coll = if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cols = mutableListOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE, MediaStore.Audio.Media.DATE_ADDED, MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.MIME_TYPE,
        )
        if (Build.VERSION.SDK_INT >= 29) cols += MediaStore.Audio.Media.RELATIVE_PATH
        val out = ArrayList<Song>()
        val root = Environment.getExternalStorageDirectory().absolutePath
        ctx.contentResolver.query(coll, cols.toTypedArray(), null, null, null)?.use { c ->
            val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val iSize = c.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val iDate = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val iName = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val iData = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val iRel = if (Build.VERSION.SDK_INT >= 29) c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH) else -1
            val iMime = c.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            while (c.moveToNext()) {
                val id = c.getLong(iId)
                val name = c.getString(iName) ?: ""
                val title = c.getString(iTitle)?.takeIf { it.isNotBlank() } ?: name.substringBeforeLast('.')
                val artistRaw = c.getString(iArtist)
                val artist = if (artistRaw.isNullOrBlank() || artistRaw == "<unknown>") "Artista desconocido" else artistRaw
                val album = c.getString(iAlbum)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Sin álbum"
                val folder = when {
                    iRel >= 0 && !c.getString(iRel).isNullOrBlank() -> c.getString(iRel).trimEnd('/')
                    else -> c.getString(iData)?.let { File(it).parent?.removePrefix(root)?.trim('/') } ?: ""
                }.ifEmpty { "Raíz" }
                out += Song(
                    id = id,
                    uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id),
                    title = title,
                    artist = artist,
                    album = album,
                    albumId = c.getLong(iAlbumId),
                    durationMs = c.getLong(iDur),
                    sizeBytes = c.getLong(iSize),
                    dateAddedSec = c.getLong(iDate),
                    folder = folder,
                    fileName = name,
                    mime = if (iMime >= 0) c.getString(iMime).orEmpty() else "",
                )
            }
        }
        return out
    }

    fun passesRaw(s: Song, st: Settings): Boolean =
        (!st.sizeOn || s.kb >= st.minKB) && (!st.durOn || s.sec >= st.minSec) && s.folder !in st.excludedFolders

    fun passes(s: Song, st: Settings, allowed: Set<Long>): Boolean = s.id in allowed || passesRaw(s, st)

    /** Lo que se ve en la biblioteca: pasa los filtros y, si está activado, no es un audio de WhatsApp. */
    fun inLibrary(s: Song, st: Settings, allowed: Set<Long>): Boolean =
        s.id in allowed || (passesRaw(s, st) && !(st.hideWhatsApp && isWhatsApp(s)))
}

private val WA_AUD = Regex("""^AUD-\d{8}-WA\d+""")

/** Audios de WhatsApp (también WhatsApp Business): notas de voz, audios y documentos. */
fun isWhatsApp(s: Song): Boolean {
    val f = s.folder.lowercase()
    return "whatsapp" in f || s.fileName.startsWith("PTT-") || WA_AUD.containsMatchIn(s.fileName)
}

/** "Nota de voz", "Audio" o "Documento", según la carpeta de WhatsApp donde está. */
fun whatsAppKind(s: Song): String {
    val f = s.folder.lowercase()
    return when {
        "voice notes" in f || s.fileName.startsWith("PTT-") -> "voice"
        "documents" in f -> "doc"
        else -> "audio"
    }
}

/** Nombre corto de una carpeta para mostrar: los dos últimos tramos. */
fun shortFolder(f: String): String {
    val p = f.split('/').filter { it.isNotEmpty() }
    return if (p.size <= 2) f else "…/" + p.takeLast(2).joinToString("/")
}
