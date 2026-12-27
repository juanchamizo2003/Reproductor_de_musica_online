package com.jdct.reproductor.data

import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Datos de una canción en línea que YouTube no da: el álbum, el género y todos los cantantes.
 * Se buscan en el catálogo público de iTunes (gratis, sin cuenta: solo se manda el nombre y el artista)
 * y se guardan en el teléfono para no volver a buscarlos.
 */
object SongInfo {
    data class Info(val album: String, val genre: String, val artists: String)

    /** Sube cuando llega un dato nuevo (para que la pantalla se actualice) */
    val version = MutableStateFlow(0)

    private val mem = HashMap<Long, Info>()
    private val asked = HashSet<Long>()
    private var loaded = false
    private val lock = Any()

    private fun file() = runCatching { File(Store.filesDir, "info_canciones2.json") }.getOrNull()

    private fun load() {
        if (loaded) return
        loaded = true
        val f = file() ?: return
        if (!f.exists()) return
        runCatching {
            val o = JSONObject(f.readText())
            o.keys().forEach { k ->
                val x = o.getJSONObject(k)
                k.toLongOrNull()?.let { mem[it] = Info(x.optString("al"), x.optString("ge"), x.optString("ar")) }
            }
        }
    }

    private fun save() {
        val f = file() ?: return
        val o = JSONObject()
        synchronized(lock) { mem.forEach { (id, i) -> o.put(id.toString(), JSONObject().put("al", i.album).put("ge", i.genre).put("ar", i.artists)) } }
        runCatching { val tmp = File(f.path + ".tmp"); tmp.writeText(o.toString()); tmp.renameTo(f) }
    }

    /** Lo que ya se sabe (null si todavía no) */
    fun get(id: Long): Info? = synchronized(lock) { load(); mem[id] }

    /** Busca los datos si faltan (en un hilo de fondo). Una sola vez por canción en cada sesión. */
    fun fetch(id: Long, title: String, artist: String) {
        synchronized(lock) { load(); if (id in mem || !asked.add(id)) return }
        Thread({
            val info = runCatching { lookup(title, artist) }.getOrNull() ?: return@Thread
            synchronized(lock) { mem[id] = info }
            save()
            version.value++
        }, "song-info").apply { isDaemon = true }.start()
    }

    private fun lookup(title: String, artist: String): Info? {
        val t = NameClean.clean(title)
        val main = NameClean.allArtists(title, artist).firstOrNull() ?: artist
        val q = URLEncoder.encode("$main $t", "UTF-8")
        val c = URL("https://itunes.apple.com/search?term=$q&entity=song&limit=8&country=CO&lang=es_mx").openConnection() as HttpURLConnection
        c.connectTimeout = 6000; c.readTimeout = 8000
        val body = try { c.inputStream.bufferedReader().readText() } finally { c.disconnect() }
        val arr = JSONObject(body).optJSONArray("results") ?: return null
        val remix = Regex("""(?i)\bremix\b""").containsMatchIn(title)
        var best: JSONObject? = null; var bestS = 0.0
        for (i in 0 until arr.length()) {
            val r = arr.getJSONObject(i)
            val rt = r.optString("trackName"); val ra = r.optString("artistName")
            var s = NameClean.titleSim(rt, t) * 2 + NameClean.titleSim(ra, main)
            // si es remix, se prefiere la versión remix (y al revés)
            if (Regex("""(?i)\bremix\b""").containsMatchIn(rt) != remix) s -= 0.6
            if (s > bestS) { bestS = s; best = r }
        }
        val r = best ?: return null
        if (bestS < 2.2) return null   // no se parece lo suficiente: mejor no mostrar datos equivocados
        val album = r.optString("collectionName").replace(Regex("""\s*-\s*(Single|EP)$"""), "").trim()
        // los invitados vienen en el nombre de la canción: «La Modelo (feat. Cardi B)»
        val main0 = r.optString("artistName")
        val feats = NameClean.featured(r.optString("trackName"), main0).filter { f -> !main0.contains(f, true) }
        val artists = if (feats.isEmpty()) main0 else "$main0 ft. ${feats.joinToString(", ")}"
        // del álbum también se quita el «(feat. …)»
        val alb = album.replace(Regex("""\s*[\(\[]\s*(feat\.?|ft\.?|con|with)\s[^)\]]*[\)\]]""", RegexOption.IGNORE_CASE), "").trim()
        return Info(alb, r.optString("primaryGenreName"), artists)
    }
}
