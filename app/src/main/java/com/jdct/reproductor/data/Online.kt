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

    /** Una canción que el celular le pasa al televisor por el Wi-Fi (no es de YouTube) */
    fun isLan(url: String) = url.startsWith("http://") && !url.contains("youtu")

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
            // las que el celular le pasa al televisor por el Wi-Fi se leen directo de esa dirección
            id = id, uri = if (isLan(url)) Uri.parse(url) else Uri.parse("$SCHEME://v/${videoId(url)}"),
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

    /**
     * La misma portada en grande, de mejor a peor; la original va al final por si las grandes no existen.
     * YouTube Music: la del álbum en 720 px. Video: maxresdefault (1280×720) o hq720, sin franjas negras.
     * Va siempre en buena calidad (también con ahorro de datos): es una sola imagen de unos 60 KB por canción.
     */
    private fun bigger(u: String, url: String): List<String> {
        val l = ArrayList<String>()
        val sized = Regex("""=w\d+-h\d+"""); val side = Regex("""=s\d+(-|$)""")
        if (sized.containsMatchIn(u) || side.containsMatchIn(u)) l += u.replace(sized, "=w720-h720").replace(side, "=s720$1")
        if (u.contains("ytimg.com")) {
            val vid = Regex("""/vi(?:_webp)?/([\w-]{11})/""").find(u)?.groupValues?.get(1) ?: videoId(url).takeIf { it.length == 11 }
            if (vid != null) { l += "https://i.ytimg.com/vi/$vid/maxresdefault.jpg"; l += "https://i.ytimg.com/vi/$vid/hq720.jpg" }
        }
        l += u
        return l.distinct()
    }

    private fun fetch(u: String): Bitmap? = runCatching {
        val c = URL(u).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        try { if (c.responseCode != 200) null else c.inputStream.use { BitmapFactory.decodeStream(it) } } finally { c.disconnect() }
    }.getOrNull()

    /** Quita las franjas negras de arriba y abajo (miniaturas 4:3 de videos anchos) */
    private fun trimBars(b: Bitmap): Bitmap {
        fun dark(y: Int): Boolean {
            var sum = 0L; val step = maxOf(1, b.width / 40); var n = 0
            var x = 0
            while (x < b.width) { val p = b.getPixel(x, y); sum += ((p shr 16) and 255) + ((p shr 8) and 255) + (p and 255); n++; x += step }
            return sum / (3L * n) < 18
        }
        var top = 0; while (top < b.height / 3 && dark(top)) top++
        var bot = b.height - 1; while (bot > b.height * 2 / 3 && dark(bot)) bot--
        val h = bot - top + 1
        return if ((top > 2 || bot < b.height - 3) && h >= b.height / 2) Bitmap.createBitmap(b, 0, top, b.width, h) else b
    }

    /** Portada: la imagen más grande que haya, recortada al centro y guardada (así se ve aunque no haya internet) */
    fun cover(id: Long, out: File): Boolean {
        val m = synchronized(meta) { meta[id] } ?: return false
        val thumb = m.thumb ?: return false
        return runCatching {
            val raw = bigger(thumb, m.url).firstNotNullOfOrNull { u -> fetch(u)?.takeIf { it.width >= 200 || u == thumb } }?.let { trimBars(it) } ?: return false
            val side = minOf(raw.width, raw.height)
            val sq = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
            val b = if (side > 720) Bitmap.createScaledBitmap(sq, 720, 720, true) else sq
            out.parentFile?.mkdirs()
            // se escribe aparte y luego se cambia el nombre: nunca se lee a medio escribir
            val tmp = File(out.parentFile, out.name + ".tmp")
            FileOutputStream(tmp).use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            tmp.renameTo(out)
        }.getOrDefault(false)
    }

    /**
     * Las portadas guardadas en tamaño chico (antes, con ahorro de datos o de miniaturas pequeñas) se vuelven a bajar grandes.
     * Solo con Wi-Fi; queda hecho para siempre cuando termina. Las que eligió el usuario miden 600 px y no se tocan.
     */
    fun upgradeCovers(ctx: Context): Int {
        if (!::prefs.isInitialized || prefs.getBoolean("coversUp1", false) || net(ctx) != "wifi") return 0
        val ids = synchronized(meta) { meta.keys.toList() }
        var n = 0
        for (id in ids) {
            if (net(ctx) != "wifi") return n
            if (upgradeOne(id)) n++
        }
        prefs.edit().putBoolean("coversUp1", true).apply()
        return n
    }

    private fun side(f: File): Int {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        return o.outWidth
    }

    /** Si la portada guardada mide menos de 400 px, la baja otra vez en grande. true = se cambió */
    private fun upgradeOne(id: Long): Boolean = synchronized(this) {
        val f = Store.coverFile(id)
        if (!f.exists()) return false
        val old = side(f)
        if (old !in 1 until 400) return false
        val nf = File(f.parentFile, "$id.up.jpg")
        val ok = cover(id, nf) && side(nf) > old && nf.renameTo(f)
        if (!ok) nf.delete()
        ok
    }

    private val retried = java.util.Collections.synchronizedSet(HashSet<Long>())
    /** La portada que se va a mostrar ahora: si quedó chica, se arregla en el momento sin esperar a las demás (con Wi-Fi, una vez por sesión) */
    fun fixSmallCover(ctx: Context, id: Long) {
        if (!isOnline(id) || net(ctx) != "wifi" || !retried.add(id)) return
        runCatching { upgradeOne(id) }
    }
}
