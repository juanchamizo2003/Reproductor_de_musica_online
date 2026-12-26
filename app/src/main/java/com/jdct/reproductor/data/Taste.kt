package com.jdct.reproductor.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.pow

/**
 * Tus gustos, aprendidos de lo que escuchas (todo queda en el teléfono, sin cuentas ni internet):
 * - escuchar una canción completa suma; saltarla en los primeros segundos resta; «No me interesa» la veta;
 * - cada canción y cada artista tienen una nota que se va gastando con el tiempo (a la mitad cada 30 días),
 *   así manda lo que escuchas ahora y no lo de hace un año;
 * - la radio y «Para ti» ordenan con esas notas: primero lo que te gusta, nunca lo vetado y de vez en cuando algo nuevo.
 * Se guarda en gustos.json (entra en la copia de seguridad de la app y en la de Android).
 */
object Taste {
    private const val HALF_LIFE_MS = 30L * 24 * 3600_000L

    private class Score(var v: Double, var at: Long)

    private lateinit var file: File
    private val songs = HashMap<String, Score>()
    private val artists = HashMap<String, Score>()
    private val noSongs = HashSet<String>()
    private val noArtists = HashSet<String>()
    // ---- géneros ----
    /** los que elegiste en «Tus géneros» (en orden) */
    private val chosen = LinkedHashSet<String>()
    /** cuánto te gusta cada género, aprendido de lo que escuchas (se gasta igual que lo demás) */
    private val genreScores = HashMap<String, Score>()
    /** de qué género es cada canción y cada artista que sonó en una mezcla de género (lo que la app fue aprendiendo) */
    private val songGenre = LinkedHashMap<String, String>()
    private val artistGenre = LinkedHashMap<String, String>()
    /** cambia cada vez que se aprende algo (para que la pantalla se actualice) */
    val version = MutableStateFlow(0)

    fun init(ctx: Context) {
        if (::file.isInitialized) return
        file = File(ctx.filesDir, "gustos.json")
        runCatching { fromJson(JSONObject(file.readText())) }
    }

    // ---------- identidad: la misma canción en el teléfono, en línea o en otro teléfono ----------
    private val PAREN = Regex("""[(\[].*?[)\]]""")
    private val FEAT = Regex("""\s+(feat\.?|ft\.?|featuring|con|with|x)\s+.*$""", RegexOption.IGNORE_CASE)
    private val NOISE = Regex("""(?i)\b(official|oficial|video|audio|lyrics?|letra|visualizer|music|hd|4k|remaster(ed)?)\b""")
    private fun norm(s: String) = NameClean.ascii(s.lowercase()).replace(PAREN, " ").replace(NOISE, " ")
        .replace(Regex("""[^a-z0-9ñ ]"""), " ").replace(Regex("""\s+"""), " ").trim()

    /** El artista principal: «Bad Bunny, Jhay Cortez» → «bad bunny»; «X - Topic» → «x». Vacío si no se sabe. */
    fun artistKey(artist: String): String {
        val a = artist.substringBefore(" - Topic").substringBefore(",").substringBefore(" & ").substringBefore(" y ").replace(FEAT, "")
        return norm(a).takeIf { it !in UNKNOWN } ?: ""
    }
    private val UNKNOWN = setOf("", "artista desconocido", "desconocido", "unknown", "unknown artist", "various artists", "varios artistas", "va")
    /** ¿Esta canción es de ese artista? (para no mezclar versiones de otros al buscar por nombre) */
    fun sameArtist(a: String, b: String): Boolean { val x = artistKey(a); val y = artistKey(b); return x.isNotEmpty() && y.isNotEmpty() && (x.contains(y) || y.contains(x)) }
    fun songKey(title: String, artist: String): String {
        var t = title
        // «Artista - Canción»
        if (t.contains(" - ") && artist.isNotBlank() && t.startsWith(artist, true)) t = t.substringAfter(" - ")
        return norm(t.replace(FEAT, "")) + "|" + artistKey(artist)
    }

    private fun eff(s: Score?, now: Long): Double = s?.let { it.v * 0.5.pow((now - it.at).toDouble() / HALF_LIFE_MS) } ?: 0.0
    private fun bump(m: HashMap<String, Score>, k: String, d: Double, at: Long = System.currentTimeMillis()) {
        if (k.isBlank() || k == "|") return
        val now = System.currentTimeMillis()
        val cur = m[k]
        // un evento viejo (del historial importado) llega ya gastado
        val dd = d * 0.5.pow((now - at).coerceAtLeast(0).toDouble() / HALF_LIFE_MS)
        m[k] = Score((eff(cur, now) + dd).coerceIn(-20.0, 200.0), now)
    }

    // ---------- lo que aprende ----------
    /** Escuchaste [heardMs] de una canción de [durMs]. [auto] = terminó sola (no la pasaste tú). */
    fun heard(title: String, artist: String, heardMs: Long, durMs: Long, auto: Boolean) {
        if (!::file.isInitialized || title.isBlank()) return
        val frac = if (durMs > 0) heardMs.toDouble() / durMs else 0.0
        val (s, a) = when {
            auto || frac >= 0.8 -> 1.0 to 0.5            // completa
            heardMs < 30_000 && frac < 0.5 -> -1.0 to -0.4  // la saltaste al principio
            frac >= 0.4 -> 0.3 to 0.15                   // buena parte
            else -> return
        }
        synchronized(this) { bump(songs, songKey(title, artist), s); bump(artists, artistKey(artist), a); bumpGenre(title, artist, s * 0.5) }
        changed()
    }

    fun liked(title: String, artist: String) {
        synchronized(this) { bump(songs, songKey(title, artist), 3.0); bump(artists, artistKey(artist), 1.0); bumpGenre(title, artist, 1.5) }
        changed()
    }

    /** «No me interesa»: no vuelve a salir en la radio ni en «Para ti» */
    fun notInterested(title: String, artist: String) {
        // solo cuenta una vez (tocarlo dos veces no castiga doble al artista)
        synchronized(this) { if (noSongs.add(songKey(title, artist))) { bump(artists, artistKey(artist), -1.5); bumpGenre(title, artist, -0.75) } }
        changed()
    }
    fun undoNotInterested(title: String, artist: String) {
        // y deshacer solo devuelve lo que se quitó (el «Deshacer» del aviso tras tocarlo otra vez no suma de más)
        synchronized(this) { if (noSongs.remove(songKey(title, artist))) { bump(artists, artistKey(artist), 1.5); bumpGenre(title, artist, 0.75) } }
        changed()
    }

    // ---------- géneros ----------
    /** El género de una canción: el que aprendió (sonó en una mezcla de ese género), el de su artista o el de los ejemplos */
    fun genreOf(title: String, artist: String): String? = synchronized(this) {
        songGenre[songKey(title, artist)] ?: artistGenre[artistKey(artist)] ?: Genres.ofArtist(artist)
    }
    fun genreOfArtist(artist: String): String? = synchronized(this) { artistGenre[artistKey(artist)] ?: Genres.ofArtist(artist) }
    private fun bumpGenre(title: String, artist: String, d: Double) {
        val g = songGenre[songKey(title, artist)] ?: artistGenre[artistKey(artist)] ?: Genres.ofArtist(artist) ?: return
        bump(genreScores, g, d)
    }
    /** Las canciones de una mezcla de género quedan marcadas con ese género (y sus artistas, si aún no tenían uno) */
    fun tagGenre(g: String, items: List<Pair<String, String>>) {
        synchronized(this) {
            items.forEach { (t, a) ->
                val k = songKey(t, a); songGenre.remove(k); songGenre[k] = g
                val ak = artistKey(a); if (ak.isNotEmpty() && ak !in artistGenre && Genres.ofArtist(a) == null) artistGenre[ak] = g
            }
            // que no crezca sin fin: se olvidan las más viejas
            while (songGenre.size > 3000) songGenre.remove(songGenre.keys.first())
            while (artistGenre.size > 1500) artistGenre.remove(artistGenre.keys.first())
        }
        changed()
    }
    fun chosenGenres(): List<String> = synchronized(this) { chosen.toList() }
    fun setGenres(ids: List<String>) { synchronized(this) { chosen.clear(); chosen.addAll(ids) }; changed() }
    fun genreScore(g: String) = synchronized(this) { eff(genreScores[g], System.currentTimeMillis()) + libG(g) }
    /**
     * Tus géneros en orden: los que elegiste pesan como un buen empujón y lo que escuchas hace el resto
     * (un género que no elegiste pero escuchas mucho también aparece). Los que siempre saltas quedan fuera.
     */
    fun genreRanking(): List<String> = synchronized(this) {
        val now = System.currentTimeMillis()
        val ids = (chosen + genreScores.keys + libGenres.keys).distinct()
        ids.map { it to eff(genreScores[it], now) + libG(it) + if (it in chosen) 4.0 else 0.0 }
            .filter { it.second > 1.0 && Genres.byId(it.first) != null }
            .sortedByDescending { it.second }.map { it.first }
    }

    /**
     * Artistas para «Mezcla para ti», repartidos entre tus géneros (si no, el género que más escuchas se lo come todo):
     * por turnos, uno de cada género en el orden de tus gustos. Si un género que elegiste aún no tiene artistas tuyos,
     * entra uno de sus ejemplos para que empiece a aprender.
     */
    fun mixArtists(n: Int): List<String> {
        val top = topArtists(40)
        val order = genreRanking()
        val groups = LinkedHashMap<String, ArrayDeque<String>>()
        order.forEach { groups[it] = ArrayDeque() }
        val other = ArrayDeque<String>()
        top.forEach { a -> val g = genreOfArtist(a); if (g != null && g in groups) groups.getValue(g).addLast(a) else other.addLast(a) }
        // géneros elegidos sin artistas tuyos todavía: un ejemplo al azar
        groups.forEach { (g, q) -> if (q.isEmpty()) Genres.byId(g)?.artists?.shuffled()?.take(2)?.forEach { q.addLast(it) } }
        val out = ArrayList<String>()
        while (out.size < n && (groups.values.any { it.isNotEmpty() } || other.isNotEmpty())) {
            groups.values.forEach { q -> if (out.size < n) q.removeFirstOrNull()?.let { if (out.none { o -> sameArtist(o, it) }) out += it } }
            if (out.size < n) other.removeFirstOrNull()?.let { if (out.none { o -> sameArtist(o, it) }) out += it }
        }
        return out
    }
    fun blockArtist(artist: String) { synchronized(this) { noArtists += artistKey(artist) }; changed() }
    fun unblockArtist(key: String) { synchronized(this) { noArtists -= key }; changed() }

    fun isNo(title: String, artist: String): Boolean = synchronized(this) {
        songKey(title, artist) in noSongs || artistKey(artist) in noArtists
    }

    // ---------- tu biblioteca: lo que guardaste también dice qué te gusta ----------
    // (no se guarda en gustos.json: se vuelve a contar cada vez que cambia la biblioteca, así nunca suma doble)
    private var libArtists: Map<String, Int> = emptyMap()
    private var libGenres: Map<String, Int> = emptyMap()
    /** Canciones de tu biblioteca (del teléfono y en línea guardadas): cuántas tienes de cada artista y de cada género */
    fun setLibrary(items: List<Pair<String, String>>) {
        val a = HashMap<String, Int>(); val g = HashMap<String, Int>()
        items.forEach { (t, ar) ->
            val k = artistKey(ar); if (k.isNotEmpty()) a.merge(k, 1, Int::plus)
            genreOf(t, ar)?.let { g.merge(it, 1, Int::plus) }
            rememberName(ar)
        }
        synchronized(this) { libArtists = a; libGenres = g }
        changed(save = false)
    }
    // un empujón suave: 10 canciones de un artista pesan como un par de escuchas completas, nunca más que lo que escuchas
    private fun libA(k: String) = ((libArtists[k] ?: 0) * 0.12).coerceAtMost(1.5)
    private fun libG(g: String) = ((libGenres[g] ?: 0) * 0.08).coerceAtMost(3.0)

    // ---------- lo que usa ----------
    fun songScore(title: String, artist: String) = synchronized(this) { eff(songs[songKey(title, artist)], System.currentTimeMillis()) }
    fun artistScore(artist: String) = synchronized(this) { val k = artistKey(artist); eff(artists[k], System.currentTimeMillis()) + libA(k) }

    /** Tus artistas con mejor nota (nombre como lo guardó la primera vez que sonó) */
    fun topArtists(n: Int): List<String> = synchronized(this) {
        val now = System.currentTimeMillis()
        (artists.keys + libArtists.keys).map { it to eff(artists[it], now) + libA(it) }.filter { it.second > 0.8 && it.first !in noArtists && it.first !in UNKNOWN }
            .sortedByDescending { it.second }.take(n).map { names[it.first] ?: it.first }
    }
    private val names = HashMap<String, String>()
    fun rememberName(artist: String) { val k = artistKey(artist); if (k.isNotBlank()) synchronized(this) { names.putIfAbsent(k, artist.substringBefore(" - Topic").substringBefore(",").trim()) } }

    /**
     * Ordena canciones para la radio: quita las vetadas y las que siempre saltas, pone primero las de artistas que te
     * gustan y cada 5 mete una de un artista que no conoces (para descubrir). [title]/[artist] dicen cómo leerlas.
     */
    fun <T> rank(list: List<T>, title: (T) -> String, artist: (T) -> String): List<T> {
        if (!::file.isInitialized) return list
        val ok = list.filter { !isNo(title(it), artist(it)) && songScore(title(it), artist(it)) > -1.5 }
        // el género también cuenta: entre dos parecidas va primero la de un género que te gusta (y lo elegido suma)
        val chosenNow = chosenGenres().toSet()
        fun gBoost(t: String, a: String): Double { val g = genreOf(t, a) ?: return 0.0; return genreScore(g).coerceIn(-5.0, 10.0) * 0.3 + if (g in chosenNow) 0.8 else 0.0 }
        val known = ok.filter { artistScore(artist(it)) > 0.3 }.sortedByDescending { artistScore(artist(it)) + songScore(title(it), artist(it)) * 0.5 + gBoost(title(it), artist(it)) }
        // las nuevas: primero las de tus géneros (sin perder el orden de la búsqueda entre iguales)
        val fresh = ok.filter { artistScore(artist(it)) <= 0.3 }.sortedByDescending { gBoost(title(it), artist(it)) }
        if (known.isEmpty() || fresh.isEmpty()) return known + fresh
        val out = ArrayList<T>(ok.size)
        var k = 0; var f = 0
        while (k < known.size || f < fresh.size) {
            repeat(4) { if (k < known.size) out += known[k++] }
            if (f < fresh.size) out += fresh[f++]
            if (k >= known.size) while (f < fresh.size) out += fresh[f++]
        }
        return out
    }

    /**
     * La primera vez no empieza vacío: usa lo que la app ya sabía (cuántas veces escuchaste cada canción y tus favoritas).
     */
    private var seeded = false
    fun seed(plays: Map<Long, Int>, favs: Set<Long>, song: (Long) -> Song?) {
        if (!::file.isInitialized || seeded) return
        synchronized(this) {
            seeded = true
            if (songs.isNotEmpty()) return@synchronized
            plays.forEach { (id, n) ->
                val s = song(id) ?: return@forEach
                rememberName(s.artist)
                bump(songs, songKey(s.title, s.artist), 0.6 * n.coerceAtMost(10)); bump(artists, artistKey(s.artist), 0.3 * n.coerceAtMost(10))
                Genres.ofArtist(s.artist)?.let { bump(genreScores, it, 0.2 * n.coerceAtMost(10)) }
            }
            favs.forEach { id -> val s = song(id) ?: return@forEach; rememberName(s.artist); bump(songs, songKey(s.title, s.artist), 3.0); bump(artists, artistKey(s.artist), 1.0) }
        }
        changed()
    }

    fun summary(): Triple<Int, Int, Int> = synchronized(this) { Triple(songs.size, artists.size, noSongs.size + noArtists.size) }
    fun vetoed(): List<String> = synchronized(this) { noSongs.map { it.substringBefore('|') } }
    // «Empezar de cero» borra lo aprendido, pero no los géneros que elegiste (esos los cambias en «Tus géneros»)
    fun clear() { synchronized(this) { songs.clear(); artists.clear(); noSongs.clear(); noArtists.clear(); names.clear(); genreScores.clear(); songGenre.clear(); artistGenre.clear() }; changed() }

    // ---------- traer lo que escuchaste en YouTube o Spotify ----------
    /**
     * Lee el historial que descargas de Google Takeout (YouTube / YouTube Music, en JSON o HTML) o de Spotify
     * («Descargar tus datos»: StreamingHistory*.json o Streaming_History_Audio_*.json). Acepta el .zip entero.
     * Devuelve cuántas reproducciones de música se aprendieron.
     */
    fun importHistory(ctx: Context, uri: android.net.Uri): Int {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("No se pudo leer el archivo")
        var n = 0
        if (bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            java.util.zip.ZipInputStream(bytes.inputStream()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val name = e.name.lowercase()
                    if (!e.isDirectory && (name.contains("watch-history") || name.contains("historial de reproducciones") || name.contains("streaminghistory") || name.contains("streaming_history_audio") || name.contains("endsong")))
                        n += parse(z.readBytes().decodeToString())
                }
            }
        } else n = parse(bytes.decodeToString())
        if (n == 0) error("No encontré música en ese archivo. Usa el historial de YouTube (Google Takeout) o el de Spotify.")
        changed()
        return n
    }

    private val ISO = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
    private val SPOT = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
    private fun time(s: String?, f: java.text.SimpleDateFormat): Long = s?.let { runCatching { f.parse(it.take(19))?.time }.getOrNull() } ?: System.currentTimeMillis()

    private fun learn(title: String, artist: String, weight: Double, at: Long) {
        if (title.isBlank() || artist.isBlank()) return
        rememberName(artist)
        synchronized(this) {
            bump(songs, songKey(title, artist), weight, at); bump(artists, artistKey(artist), weight * 0.5, at)
            Genres.ofArtist(artist)?.let { bump(genreScores, it, weight * 0.3, at) }   // el historial también dice qué géneros escuchas
        }
    }

    private fun parse(text: String): Int {
        val t = text.trimStart()
        var n = 0
        if (t.startsWith("[")) {
            val a = JSONArray(t)
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                when {
                    // Spotify (cuenta): {artistName, trackName, msPlayed, endTime}
                    o.has("trackName") -> {
                        val ms = o.optLong("msPlayed")
                        val w = if (ms >= 60_000) 0.6 else if (ms < 15_000) -0.2 else 0.2
                        learn(o.optString("trackName"), o.optString("artistName"), w, time(o.optString("endTime"), SPOT)); n++
                    }
                    // Spotify (ampliado): master_metadata_*
                    o.has("master_metadata_track_name") -> {
                        val tn = o.optString("master_metadata_track_name"); if (tn.isBlank() || tn == "null") continue
                        val ms = o.optLong("ms_played")
                        val w = if (o.optBoolean("skipped") || ms < 15_000) -0.2 else if (ms >= 60_000) 0.6 else 0.2
                        learn(tn, o.optString("master_metadata_album_artist_name"), w, time(o.optString("ts"), ISO)); n++
                    }
                    // YouTube (Takeout JSON): solo lo de YouTube Music, o videos de canales «- Topic» / de música
                    o.has("titleUrl") || o.has("title") -> {
                        val header = o.optString("header")
                        val ch = o.optJSONArray("subtitles")?.optJSONObject(0)?.optString("name").orEmpty()
                        val music = header == "YouTube Music" || ch.endsWith(" - Topic")
                        if (!music) continue
                        val title = o.optString("title").removePrefix("Watched ").removePrefix("Has visto ").removePrefix("Viste ").trim()
                        learn(title, ch, 0.5, time(o.optString("time"), ISO)); n++
                    }
                }
            }
        } else if (t.contains("<html", true) || t.contains("outer-cell", true)) {
            // Takeout en HTML: cada entrada trae «YouTube Music» arriba, el título y el canal en enlaces
            val cell = Regex("""(?s)<div class="outer-cell.*?</div>\s*</div>\s*</div>""")
            val link = Regex("""<a href="[^"]*">([^<]*)</a>""")
            for (m in cell.findAll(t)) {
                val c = m.value
                val ls = link.findAll(c).map { android.text.Html.fromHtml(it.groupValues[1], 0).toString() }.toList()
                if (ls.size < 2) continue
                val music = c.contains("YouTube Music") || ls[1].endsWith(" - Topic")
                if (music) { learn(ls[0], ls[1], 0.5, System.currentTimeMillis() - 90L * 24 * 3600_000L); n++ }
            }
        }
        return n
    }

    // ---------- guardar ----------
    private var saving = false
    private fun changed(save: Boolean = true) {
        version.value++
        if (!save || !::file.isInitialized) return
        synchronized(this) { if (saving) return; saving = true }
        // se guarda un momento después (si aprendió varias cosas seguidas, una sola vez)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            Thread { runCatching { val j = toJson().toString(); file.writeText(j) }; synchronized(this) { saving = false } }.start()
        }, 1500)
    }

    fun toJson(): JSONObject = synchronized(this) {
        fun m(map: HashMap<String, Score>) = JSONObject().also { o -> map.forEach { (k, s) -> o.put(k, JSONArray().put(s.v).put(s.at)) } }
        JSONObject().put("v", 1).put("seeded", seeded).put("songs", m(songs)).put("artists", m(artists))
            .put("noSongs", JSONArray(noSongs.toList())).put("noArtists", JSONArray(noArtists.toList()))
            .put("names", JSONObject(names as Map<*, *>))
            .put("genres", JSONArray(chosen.toList())).put("gscores", m(genreScores))
            .put("songGenre", JSONObject(songGenre as Map<*, *>)).put("artistGenre", JSONObject(artistGenre as Map<*, *>))
    }

    fun fromJson(o: JSONObject, merge: Boolean = false) = synchronized(this) {
        if (!merge) { songs.clear(); artists.clear(); noSongs.clear(); noArtists.clear(); names.clear(); chosen.clear(); genreScores.clear(); songGenre.clear(); artistGenre.clear() }
        if (o.optBoolean("seeded")) seeded = true
        fun read(src: JSONObject?, into: HashMap<String, Score>) = src?.keys()?.forEach { k ->
            val a = src.optJSONArray(k) ?: return@forEach
            val s = Score(a.optDouble(0), a.optLong(1))
            val cur = into[k]
            if (cur == null || cur.at < s.at) into[k] = s
        }
        read(o.optJSONObject("songs"), songs); read(o.optJSONObject("artists"), artists)
        o.optJSONArray("noSongs")?.let { a -> for (i in 0 until a.length()) noSongs += a.optString(i) }
        o.optJSONArray("noArtists")?.let { a -> for (i in 0 until a.length()) noArtists += a.optString(i) }
        o.optJSONObject("names")?.let { n -> n.keys().forEach { k -> names[k] = n.optString(k) } }
        // géneros: al cargar una copia, si aquí no habías elegido ninguno, se traen los de la copia
        o.optJSONArray("genres")?.let { a -> if (chosen.isEmpty()) for (i in 0 until a.length()) chosen += a.optString(i) }
        read(o.optJSONObject("gscores"), genreScores)
        o.optJSONObject("songGenre")?.let { n -> n.keys().forEach { k -> songGenre.putIfAbsent(k, n.optString(k)) } }
        o.optJSONObject("artistGenre")?.let { n -> n.keys().forEach { k -> artistGenre.putIfAbsent(k, n.optString(k)) } }
    }

    /** Al cargar una copia de seguridad */
    fun restore(o: JSONObject) { fromJson(o, merge = true); changed() }
}
