package com.jdct.reproductor.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Una línea con su tiempo. [voice]: quién la canta (0 = sin marcar, 1–3 = voz 1–3, 9 = todos juntos). */
data class LrcLine(val ms: Long, val text: String, val voice: Int = 0)

/** «{2} texto» → (2, "texto"). Así se guarda la voz dentro del .lrc sin romper otros reproductores (solo muestran {2}). */
// ojo: en Android la llave de cierre debe ir escapada (\}), si no la app se cierra al leer una letra
private val VOICE_TAG = Regex("""^\{([1-39])\}\s*""")
fun splitVoice(t: String): Pair<Int, String> = VOICE_TAG.find(t)?.let { it.groupValues[1].toInt() to t.substring(it.range.last + 1) } ?: (0 to t)
data class Lyrics(val raw: String, val synced: Boolean, val lines: List<LrcLine>, val text: String)
data class LyricResult(val title: String, val artist: String, val durationSec: Int, val synced: String?, val plain: String?)

/** Letras: archivos .lrc guardados por la app. "Buscar" usa LRCLIB (gratis, sin anuncios). */
object LyricsRepo {
    val version = MutableStateFlow(0)
    private val TAG = Regex("""\[(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)]""")

    fun file(id: Long) = File(Store.filesDir, "lyrics/$id.lrc")

    fun load(id: Long): Lyrics? = file(id).takeIf { it.exists() }?.let { parse(it.readText()) }

    @Volatile private var haveIds: Set<Long>? = null
    /** ¿Esta canción tiene letra guardada? (la lista de archivos se lee una sola vez) */
    fun has(id: Long): Boolean {
        val s = haveIds ?: (File(Store.filesDir, "lyrics").list()?.mapNotNull { it.removeSuffix(".lrc").toLongOrNull() }?.toSet() ?: emptySet()).also { haveIds = it }
        return id in s
    }

    fun rawOf(id: Long): String = file(id).takeIf { it.exists() }?.readText().orEmpty()

    fun save(id: Long, raw: String?) {
        val f = file(id)
        if (raw.isNullOrBlank()) f.delete() else { f.parentFile?.mkdirs(); f.writeText(raw) }
        haveIds = null
        forgetCleanName(id)
        version.update { it + 1 }
    }

    fun parse(raw: String): Lyrics? {
        val clean = raw.replace("\r", "")
        if (clean.isBlank()) return null
        val out = ArrayList<LrcLine>()
        // [offset:+500] (estándar LRC): + hace que la letra salga antes
        val off = Regex("""(?im)^\[offset:\s*([+-]?\d+)\s*]""").find(clean)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        clean.lines().forEach { line ->
            var pos = 0
            val times = ArrayList<Long>()
            while (true) {
                val m = TAG.find(line, pos) ?: break
                if (m.range.first != pos) break
                val min = m.groupValues[1].toLong()
                val sec = m.groupValues[2].replace(':', '.').toDouble()
                times += (min * 60_000 + (sec * 1000).toLong() - off).coerceAtLeast(0)
                pos = m.range.last + 1
            }
            if (times.isNotEmpty()) {
                val (voice, text) = splitVoice(line.substring(pos).trim())
                times.forEach { out += LrcLine(it, text, voice) }
            }
        }
        if (out.isNotEmpty()) return Lyrics(clean, true, out.sortedBy { it.ms }, "")
        val text = clean.lines().filterNot { it.trim().matches(Regex("""^\[[a-zA-Z]+:.*]$""")) }.joinToString("\n").trim()
        return if (text.isEmpty()) null else Lyrics(clean, false, emptyList(), text)
    }

    /** Arma un .lrc con tiempos [mm:ss.xx]. */
    fun build(lines: List<LrcLine>): String = lines.joinToString("\n") { l ->
        val m = l.ms / 60_000; val s = (l.ms % 60_000) / 1000.0
        String.format(java.util.Locale.US, "[%02d:%05.2f] %s%s", m, s, if (l.voice > 0) "{${l.voice}} " else "", l.text)
    }

    /** Mueve toda la letra: + la retrasa (sale después), − la adelanta. */
    fun shift(id: Long, ms: Long): Boolean {
        val l = load(id) ?: return false
        if (!l.synced) return false
        save(id, build(l.lines.map { it.copy(ms = (it.ms + ms).coerceAtLeast(0)) }))
        return true
    }

    /**
     * Ajusta los tiempos a TU versión: si la letra es de la canción original y tu archivo es «Slowed», «Sped up»,
     * «Nightcore»… (más lento o más rápido), estira o encoge los tiempos según la duración. Devuelve (letra, ¿se ajustó?).
     */
    fun fitToSong(raw: String, resultDurSec: Int, songDurMs: Long, songTitle: String): Pair<String, Boolean> {
        val l = parse(raw) ?: return raw to false
        if (!l.synced || resultDurSec <= 0 || songDurMs <= 0) return raw to false
        val ratio = songDurMs / (resultDurSec * 1000.0)
        val off = kotlin.math.abs(ratio - 1)
        if (off < 0.04 || ratio !in 0.55..1.7) return raw to false
        if (!NameClean.altered(songTitle) && off < 0.08) return raw to false
        return build(l.lines.map { it.copy(ms = (it.ms * ratio).toLong()) }) to true
    }

    /**
     * Agente de letras (gratis): busca la letra de una canción y solo la devuelve si está seguro de que es la correcta
     * (mismo nombre y misma duración, o la misma canción en versión más lenta/rápida, ya ajustada).
     */
    suspend fun autoFind(s: Song, canSync: Boolean = false): String? {
        val res = smartSearch(s.title, s.artist, s.durationMs)
        val (t, a) = NameClean.variants(s.title, s.artist).firstOrNull() ?: (s.title to s.artist)
        val feats = NameClean.featured(s.title, s.artist)
        val arts = NameClean.allArtists(s.title, s.artist)
        // vale si coincide con CUALQUIERA de los artistas («Papi Wilo x Ñejo x Don Miguelo» ↔ «Papi Wilo»)
        fun artistOk(r: LyricResult) = a.isBlank() || NameClean.titleSim(r.artist, a) >= 0.5 || arts.any { NameClean.titleSim(r.artist, it) >= 0.6 }
        fun textOnly(r: LyricResult) = r.plain ?: r.synced?.let { parse(it)?.text }
        var fallback: String? = null
        for (r in res.take(6)) {
            val got = r.synced ?: r.plain ?: continue
            val tSim = NameClean.titleSim(r.title, t)
            if (tSim < 0.6 || !artistOk(r)) continue
            // la página solo nombra al artista principal (sin los invitados)
            val solo = feats.isNotEmpty() && NameClean.featHits(r, feats) == 0
            // misma duración y mismo nombre: es la misma canción aunque no nombre a los invitados
            if (NameClean.sameLength(r, s.durationMs) && (!solo || tSim >= 0.8)) return got
            if (tSim < 0.8) continue
            if (solo) { if (fallback == null) fallback = textOnly(r); continue }
            if (r.synced != null && (NameClean.altered(s.title) || !canSync)) {
                // versión más lenta/rápida: se ajustan los tiempos
                val (fit, scaled) = fitToSong(r.synced, r.durationSec, s.durationMs, s.title)
                if (scaled) return fit
            }
            // otra duración (remix, intro más larga…): se guarda solo el texto y la IA ubica cada línea escuchando
            if (fallback == null) fallback = textOnly(r)
        }
        return fallback
    }

    /**
     * Búsqueda inteligente: limpia el nombre (quita «Official Video», «Remix», «Slowed», «feat.», el artista metido en el título…),
     * prueba varias combinaciones y ordena por parecido y por duración. Así aparece la letra aunque el archivo esté mal nombrado.
     */
    suspend fun smartSearch(title: String, artist: String, durationMs: Long): List<LyricResult> = withContext(Dispatchers.IO) {
        val seen = LinkedHashMap<String, LyricResult>()
        val tries = NameClean.variants(title, artist)
        val feats = NameClean.featured(title, artist)
        var failures = 0
        // colaboración: primero buscar con todos los artistas juntos
        if (feats.isNotEmpty()) {
            val (t0, a0) = tries.firstOrNull() ?: (title to artist)
            runCatching { searchFree("$t0 $a0 ${feats.joinToString(" ")}") }.getOrDefault(emptyList())
                .forEach { r -> seen.putIfAbsent("${r.title.lowercase()}|${r.artist.lowercase()}|${r.durationSec}", r) }
        }
        for ((t, a) in tries.take(7)) {
            val got = runCatching { search(t, a) }.onFailure { failures++ }.getOrDefault(emptyList())
            got.forEach { r -> seen.putIfAbsent("${r.title.lowercase()}|${r.artist.lowercase()}|${r.durationSec}", r) }
            // si ya hay una que coincide en duración y nombre, no hace falta seguir buscando
            if (seen.values.any { NameClean.score(it, t, a, durationMs, feats) >= 4.5 + feats.size }) break
        }
        if (seen.isEmpty()) runCatching { searchFree(NameClean.clean(title) + " " + NameClean.clean(artist)) }.getOrDefault(emptyList())
            .forEach { r -> seen.putIfAbsent("${r.title.lowercase()}|${r.artist.lowercase()}|${r.durationSec}", r) }
        if (seen.isEmpty() && failures >= tries.take(7).size) error("sin conexión")
        if (tries.isEmpty()) return@withContext seen.values.take(12)
        seen.values.sortedByDescending { r -> tries.take(4).maxOf { (t, a) -> NameClean.score(r, t, a, durationMs, feats) } }.take(12)
    }

    /** Búsqueda libre (todo junto), para cuando no se sabe qué es título y qué es artista. */
    private fun searchFree(q: String): List<LyricResult> {
        val conn = URL("https://lrclib.net/api/search?q=" + URLEncoder.encode(q.trim(), "UTF-8")).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000; conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "Musica (reproductor local)")
        try {
            if (conn.responseCode != 200) return emptyList()
            val arr = JSONArray(conn.inputStream.bufferedReader().readText())
            return List(minOf(arr.length(), 10)) { i ->
                val o = arr.getJSONObject(i)
                LyricResult(o.optString("trackName"), o.optString("artistName"), o.optDouble("duration", 0.0).toInt(),
                    o.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" }, o.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" })
            }.filter { it.synced != null || it.plain != null }
        } finally { conn.disconnect() }
    }

    suspend fun search(title: String, artist: String): List<LyricResult> = withContext(Dispatchers.IO) {
        fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        val q = if (artist.isBlank() || artist == "Artista desconocido") "track_name=${enc(title)}"
        else "track_name=${enc(title)}&artist_name=${enc(artist)}"
        val conn = URL("https://lrclib.net/api/search?$q").openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("User-Agent", "JDCT Reproductor 1.0")
        try {
            if (conn.responseCode != 200) return@withContext emptyList()
            val arr = JSONArray(conn.inputStream.bufferedReader().readText())
            List(minOf(arr.length(), 10)) { i ->
                val o = arr.getJSONObject(i)
                LyricResult(
                    title = o.optString("trackName"),
                    artist = o.optString("artistName"),
                    durationSec = o.optDouble("duration", 0.0).toInt(),
                    synced = o.optString("syncedLyrics").takeIf { it.isNotBlank() && it != "null" },
                    plain = o.optString("plainLyrics").takeIf { it.isNotBlank() && it != "null" },
                )
            }.filter { it.synced != null || it.plain != null }
        } finally {
            conn.disconnect()
        }
    }
}
