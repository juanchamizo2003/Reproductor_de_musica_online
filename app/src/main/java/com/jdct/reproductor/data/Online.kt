package com.jdct.reproductor.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * Canciones en línea (de YouTube) que se escuchan sin bajarlas.
 * Cada una recibe un número fijo (negativo y muy grande, nunca choca con las del teléfono) para que la cola,
 * las favoritas, las listas y lo reciente las traten igual que a las canciones guardadas.
 */
object Online {
    /** Las del teléfono tienen números positivos; estas van de -2^41 a -2^40 */
    private const val BASE = 1L shl 40
    fun isOnline(id: Long) = id <= -BASE
    const val SCHEME = "jdctyt"

    private lateinit var prefs: SharedPreferences
    private class Meta(val url: String, val thumb: String?, val song: Song)
    private val meta = HashMap<Long, Meta>()
    /** id → canción (cambia cuando se agrega una) */
    val songs = MutableStateFlow<Map<Long, Song>>(emptyMap())

    // ---------- ajustes (Ajustes › Música en línea) ----------
    /** Solo suena por internet con Wi-Fi (con datos móviles, solo lo que ya está en el espacio temporal) */
    var wifiOnly by mutableStateOf(false); private set
    /** Con datos móviles usa la calidad más baja (gasta mucho menos) */
    var saver by mutableStateOf(true); private set
    /** Al terminar la cola sigue con más canciones del mismo artista */
    var radio by mutableStateOf(true); private set
    /** Tope del espacio temporal, en MB; 0 = «Recientes» (OnlineSource.RECENT_MB: solo las últimas canciones) */
    var cacheMb by mutableIntStateOf(0); private set
    /** Ya vio la guía de Descargar (con la elección del espacio temporal): sale solo la primera vez */
    var dlIntroSeen by mutableStateOf(true); private set
    fun markDlIntro() { dlIntroSeen = true; prefs.edit().putBoolean("dlIntro", true).apply() }
    /** El teléfono no tiene espacio para guardar lo que suena: se avisa que después tendrá que cargar otra vez */
    var lowSpace by mutableStateOf(false)
    /** Lo que se usa si nunca se eligió: 2 GB si sobra espacio, menos si el teléfono tiene poco */
    fun defaultCacheMb(ctx: Context): Int {
        val free = runCatching { ctx.cacheDir.usableSpace }.getOrDefault(0L) / (1024L * 1024L)
        return when { free > 10_000 -> 2000; free > 4_000 -> 1000; free > 1_500 -> 500; else -> 0 }
    }
    fun useWifiOnly(v: Boolean) { wifiOnly = v; prefs.edit().putBoolean("wifiOnly", v).apply(); refreshNet() }
    /** Se puede escuchar en línea ahora (hay internet y no lo impide «Solo con Wi-Fi»): sin esto se ven en gris */
    var reachable by mutableStateOf(true); private set
    private var appCtx: Context? = null
    private val main by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
    fun refreshNet() { val c = appCtx ?: return; main.post { reachable = blocked(c) == null } }
    private fun watchNet(ctx: Context) {
        appCtx = ctx.applicationContext; refreshNet()
        runCatching {
            ctx.getSystemService(ConnectivityManager::class.java)?.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) = refreshNet()
                override fun onCapabilitiesChanged(network: android.net.Network, caps: NetworkCapabilities) = refreshNet()
                // al perderse, Android tarda un poco en soltar la red: se revisa otra vez después
                override fun onLost(network: android.net.Network) { refreshNet(); main.postDelayed({ refreshNet() }, 1200) }
            })
        }
    }
    fun useSaver(v: Boolean) { saver = v; prefs.edit().putBoolean("saver", v).apply() }
    fun useRadio(v: Boolean) { radio = v; prefs.edit().putBoolean("radio", v).apply() }
    fun useCacheMb(v: Int) { cacheMb = v; prefs.edit().putInt("cacheMb2", v).apply() }

    /** "wifi", "mobile" o "none" */
    fun net(ctx: Context): String = runCatching {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return "wifi"
        val c = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "none"
        if (!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) "none"
        else if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) || !cm.isActiveNetworkMetered) "wifi"
        else "mobile"
    }.getOrDefault("wifi")

    /** Por qué no se puede escuchar en línea ahora (null = sí se puede) */
    fun blocked(ctx: Context): String? = when (net(ctx)) {
        "none" -> "Sin internet: solo suena lo que tienes en el teléfono"
        "mobile" -> if (wifiOnly) "Activaste «Solo con Wi-Fi» (Ajustes › Música en línea)" else null
        else -> null
    }
    /** Calidad baja: con datos móviles y el ahorro activado */
    fun lowQuality(ctx: Context) = saver && net(ctx) == "mobile"

    fun init(ctx: Context) {
        if (::prefs.isInitialized) return
        prefs = ctx.applicationContext.getSharedPreferences("en_linea", Context.MODE_PRIVATE)
        wifiOnly = prefs.getBoolean("wifiOnly", false); saver = prefs.getBoolean("saver", true)
        radio = prefs.getBoolean("radio", true); 
        // espacio temporal siempre activo: si nunca se eligió (o era el viejo «Nada»), según el espacio libre
        dlIntroSeen = prefs.getBoolean("dlIntro", false)
        cacheMb = prefs.getInt("cacheMb2", -1).takeIf { it >= 0 } ?: prefs.getInt("cacheMb", 0).takeIf { it > 0 } ?: defaultCacheMb(ctx)
        watchNet(ctx)
        runCatching {
            val a = JSONArray(prefs.getString("songs", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                put(o.getString("u"), o.optString("t"), o.optString("a"), o.optLong("d"), o.optString("th").ifBlank { null }, o.optString("al").ifBlank { null }, save = false)
            }
        }
        publish()
    }

    fun videoId(url: String): String = runCatching {
        val u = Uri.parse(url)
        u.getQueryParameter("v") ?: if (u.host?.contains("youtu.be") == true) u.lastPathSegment else null
    }.getOrNull() ?: url

    fun idFor(url: String): Long {
        // FNV-1a de 64 bits sobre el código del video: siempre el mismo número para la misma canción
        var h = -0x340d631b7bdddcdbL
        for (c in videoId(url)) { h = h xor c.code.toLong(); h *= 0x100000001b3L }
        return -(BASE + (h ushr 24))
    }

    /** La agrega (si no estaba) y devuelve su número para ponerla en la cola */
    fun register(it: YtItem): Long = put(it.url, it.title, it.artist, it.durationSec, it.thumb, it.album, save = true)

    /** Varias de una vez (un artista o un álbum entero): se guarda una sola vez al final */
    fun registerAll(list: List<YtItem>): List<Long> {
        val ids = list.map { put(it.url, it.title, it.artist, it.durationSec, it.thumb, it.album, save = false) }
        publish(); persist()
        return ids
    }

    private fun put(url: String, title: String, artist: String, durSec: Long, thumb: String?, album: String?, save: Boolean): Long {
        val id = idFor(url)
        val known = synchronized(meta) { meta[id] }
        if (known != null && known.song.title == title && known.song.artist == artist) return id
        val s = Song(
            id = id, uri = Uri.parse("$SCHEME://v/${videoId(url)}"),
            title = title.ifBlank { "Sin título" }, artist = artist.ifBlank { "Artista desconocido" }, album = album ?: "En línea",
            albumId = 0, durationMs = durSec * 1000, sizeBytes = 0, dateAddedSec = System.currentTimeMillis() / 1000,
            folder = "En línea", fileName = "", mime = "online",
        )
        synchronized(meta) {
            meta[id] = Meta(url, thumb ?: known?.thumb, s)
            // no crece sin fin: se olvidan las más viejas que no estén en favoritas ni en listas
            if (meta.size > 3000) {
                val keep = Store.favorites.value + Store.playlists.value.flatMap { it.songs } + Store.olib.value
                meta.entries.sortedBy { it.value.song.dateAddedSec }.take(500).forEach { (k, _) -> if (k !in keep) meta.remove(k) }
            }
        }
        if (save) { publish(); persist() }
        return id
    }

    private fun publish() { songs.value = synchronized(meta) { meta.mapValues { it.value.song } } }

    private fun persist() {
        if (!::prefs.isInitialized) return
        val a = JSONArray()
        synchronized(meta) {
            meta.values.forEach { m ->
                a.put(JSONObject().put("u", m.url).put("t", m.song.title).put("a", m.song.artist).put("d", m.song.durationMs / 1000)
                    .put("th", m.thumb ?: "").put("al", if (m.song.album == "En línea") "" else m.song.album))
            }
        }
        prefs.edit().putString("songs", a.toString()).apply()
    }

    /**
     * La canción se bajó al teléfono: en favoritas, listas y recientes la versión en línea se cambia por la del archivo
     * (así no aparece dos veces).
     */
    fun adopt(url: String, localId: Long) {
        val old = idFor(url)
        if (synchronized(meta) { old !in meta }) return
        Store.replaceId(old, localId)
    }

    /** Para la copia de seguridad */
    fun exportJson(): JSONArray = JSONArray(if (::prefs.isInitialized) prefs.getString("songs", "[]") else "[]")
    fun importJson(a: JSONArray) {
        for (i in 0 until a.length()) runCatching {
            val o = a.getJSONObject(i)
            put(o.getString("u"), o.optString("t"), o.optString("a"), o.optLong("d"), o.optString("th").ifBlank { null }, o.optString("al").ifBlank { null }, save = false)
        }
        publish(); persist()
    }

    fun song(id: Long): Song? = if (isOnline(id)) synchronized(meta) { meta[id]?.song } else null
    fun url(id: Long): String? = synchronized(meta) { meta[id]?.url }
    fun urlOfVideo(videoId: String): String = "https://www.youtube.com/watch?v=$videoId"
    fun item(id: Long): YtItem? = synchronized(meta) { meta[id] }?.let { m -> YtItem(m.url, m.song.title, m.song.artist, m.song.durationMs / 1000, m.thumb, album = m.song.album.takeIf { it != "En línea" }) }

    /** Con ahorro de datos: la misma imagen en tamaño chico (unas 10 veces menos peso) */
    private fun lighter(u: String): String = when {
        u.contains("ytimg.com") -> u.replace(Regex("""(maxresdefault|sddefault|hq720|hqdefault)"""), "mqdefault")
        Regex("""=w\d+-h\d+""").containsMatchIn(u) -> u.replace(Regex("""=w\d+-h\d+"""), "=w300-h300")
        else -> u
    }

    /** Portada: la miniatura del video, recortada al centro y guardada (así se ve aunque no haya internet) */
    fun cover(id: Long, out: File): Boolean {
        val u = synchronized(meta) { meta[id]?.thumb }?.let { u -> val c = appCtx; if (c != null && lowQuality(c)) lighter(u) else u } ?: return false
        return runCatching {
            val c = URL(u).openConnection() as HttpURLConnection
            c.connectTimeout = 10_000; c.readTimeout = 15_000
            val raw = c.inputStream.use { BitmapFactory.decodeStream(it) } ?: return false
            c.disconnect()
            val side = minOf(raw.width, raw.height)
            val sq = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
            val b = if (side > 600) Bitmap.createScaledBitmap(sq, 600, 600, true) else sq
            out.parentFile?.mkdirs()
            // se escribe aparte y luego se cambia el nombre: nunca se lee a medio escribir
            val tmp = File(out.parentFile, out.name + ".tmp")
            FileOutputStream(tmp).use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            tmp.renameTo(out)
        }.getOrDefault(false)
    }
}
