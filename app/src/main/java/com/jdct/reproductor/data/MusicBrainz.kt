package com.jdct.reproductor.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Una grabación de MusicBrainz: nombre oficial, todos los artistas y duración. */
data class MbHit(val title: String, val artist: String, val durationMs: Long, val album: String, val score: Int)

/**
 * MusicBrainz: enciclopedia de música libre y gratuita (sin cuenta). Da el nombre oficial de una canción con sus
 * acentos y todos sus artistas («Papi Wilo, Ñejo & Don Miguelo»). Solo se envía el nombre que se busca.
 * Regla de MusicBrainz: como mucho una consulta por segundo.
 */
object MusicBrainz {
    private val lock = Mutex()
    @Volatile private var last = 0L

    private suspend fun get(query: String, limit: Int): List<MbHit> = lock.withLock {
        val wait = 1100 - (System.currentTimeMillis() - last)
        if (wait > 0) delay(wait)
        last = System.currentTimeMillis()
        withContext(Dispatchers.IO) {
            val url = "https://musicbrainz.org/ws/2/recording?fmt=json&limit=$limit&query=" + URLEncoder.encode(query, "UTF-8")
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000; conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", "MusicaReproductor/6.8 (reproductor local para Android)")
            conn.setRequestProperty("Accept", "application/json")
            try {
                if (conn.responseCode != 200) return@withContext emptyList()
                val arr = JSONObject(conn.inputStream.bufferedReader().readText()).optJSONArray("recordings") ?: return@withContext emptyList()
                List(arr.length()) { i -> arr.getJSONObject(i) }.mapNotNull { o ->
                    val credit = o.optJSONArray("artist-credit") ?: return@mapNotNull null
                    val artist = buildString {
                        for (j in 0 until credit.length()) {
                            val c = credit.getJSONObject(j)
                            append(c.optString("name").ifEmpty { c.optJSONObject("artist")?.optString("name").orEmpty() })
                            append(c.optString("joinphrase"))
                        }
                    }.trim()
                    val album = o.optJSONArray("releases")?.optJSONObject(0)?.optString("title").orEmpty()
                    MbHit(o.optString("title"), artist, o.optLong("length", 0L), album, o.optInt("score", 0))
                }.filter { it.title.isNotBlank() && it.artist.isNotBlank() }
            } finally { conn.disconnect() }
        }
    }

    private fun q(s: String) = "\"" + s.replace("\\", " ").replace("\"", " ").trim() + "\""
    /** Artista por palabras (no exacto): «Zion y Lennox» encuentra «Zion & Lennox». */
    private fun words(s: String) = "(" + s.split(Regex("""[^\p{L}\p{N}]+""")).filter { it.length >= 2 && it.lowercase() !in setOf("y", "and", "feat", "ft", "con", "with") }.joinToString(" ") + ")"

    /** Sugerencias mientras se escribe (nombre y, si hay, artista). */
    suspend fun suggest(title: String, artist: String): List<MbHit> {
        val t = NameClean.clean(title).ifBlank { title.trim() }
        if (t.length < 2) return emptyList()
        val a = NameClean.allArtists("", artist).firstOrNull().orEmpty()
        val withArtist = if (a.length >= 2) runCatching { get("recording:${q(t)} AND artist:${words(a)}", 8) }.getOrDefault(emptyList()) else emptyList()
        val res = withArtist.ifEmpty { runCatching { get("recording:${q(t)}", 8) }.getOrDefault(emptyList()) }
        // sin repetidos (MusicBrainz trae la misma canción de varios discos)
        return res.distinctBy { (it.title + "|" + it.artist).lowercase() }.take(6)
    }

    /**
     * La versión oficial de una canción de tu música, solo si está seguro:
     * mismo nombre, algún artista en común y la misma duración (±15 s).
     */
    suspend fun match(s: Song): MbHit? {
        cached(s.id)?.let { return it.takeIf { h -> h.title.isNotEmpty() } }
        val t = NameClean.clean(s.title)
        if (t.length < 2) return null
        val arts = NameClean.allArtists(s.title, s.artist)
        val main = arts.firstOrNull().orEmpty()
        val tries = buildList {
            if (main.length >= 2) add("recording:${q(t)} AND artist:${words(main)}")
            if (s.durationMs > 0) add("recording:${q(t)} AND dur:[${s.durationMs - 15000} TO ${s.durationMs + 15000}]")
        }
        var best: MbHit? = null; var bestScore = 0.0
        for (query in tries) {
            val hits = runCatching { get(query, 10) }.getOrNull() ?: return null   // sin internet: no se guarda nada
            for (h in hits) {
                val ts = NameClean.titleSim(h.title, t)
                if (ts < 0.75) continue
                val aOk = arts.isEmpty() || arts.any { NameClean.titleSim(h.artist, it) >= 0.5 }
                if (!aOk) continue
                val dOk = s.durationMs <= 0 || h.durationMs <= 0 || kotlin.math.abs(h.durationMs - s.durationMs) <= 15_000
                if (!dOk) continue
                val sc = ts * 2 + h.score / 100.0 + (if (h.durationMs > 0 && kotlin.math.abs(h.durationMs - s.durationMs) <= 4000) 1.0 else 0.0)
                if (sc > bestScore) { bestScore = sc; best = h }
            }
            if (best != null) break
        }
        remember(s.id, best)
        return best
    }

    /** Lo que ya se encontró para esta canción (sin consultar internet). */
    fun peek(id: Long): MbHit? = cached(id)?.takeIf { it.title.isNotEmpty() }

    // ---------- lo ya consultado (para no volver a preguntar) ----------
    private val mem = HashMap<Long, MbHit>()
    private var loaded = false
    private fun file() = File(Store.filesDir, "musicbrainz.json")
    @Synchronized private fun cached(id: Long): MbHit? {
        if (!loaded) {
            loaded = true
            runCatching {
                val o = JSONObject(file().readText())
                o.keys().forEach { k -> val v = o.getJSONObject(k); mem[k.toLong()] = MbHit(v.optString("t"), v.optString("a"), v.optLong("d"), v.optString("b"), 100) }
            }
        }
        return mem[id]
    }
    @Synchronized private fun remember(id: Long, h: MbHit?) {
        mem[id] = h ?: MbHit("", "", 0, "", 0)   // vacío = ya se buscó y no se encontró
        runCatching {
            val o = JSONObject()
            mem.forEach { (k, v) -> o.put(k.toString(), JSONObject().put("t", v.title).put("a", v.artist).put("d", v.durationMs).put("b", v.album)) }
            file().writeText(o.toString())
        }
    }
}
