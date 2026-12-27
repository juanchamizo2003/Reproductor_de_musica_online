package com.jdct.reproductor.data

import java.text.Normalizer

/** Limpia nombres de canciones mal escritos para encontrar su letra (sin internet ni IA: reglas). */
object NameClean {
    // las expresiones se arman una sola vez (armarlas en cada canción hacía lenta la lista)
    private val RX = java.util.concurrent.ConcurrentHashMap<String, Regex>()
    private fun rx(p: String, vararg o: RegexOption): Regex = RX.getOrPut(p + o.joinToString()) { Regex(p, o.toSet()) }
    private val EXT = Regex("""(?i)\.(mp3|m4a|flac|wav|ogg|opus|aac|wma)$""")
    // etiquetas entre paréntesis o corchetes que no son parte del nombre
    private val TAG_WORDS = "official|oficial|video|vídeo|audio|lyric|lyrics|letra|visualizer|visualiser|hd|hq|4k|mv|m/v|remaster|remastered|live|en vivo|" +
        "slowed|reverb|sped|speed|nightcore|8d|bass|boost|boosted|remix|rmx|version|versión|edit|extended|cover|instrumental|karaoke|explicit|clean|prod|" +
        "feat|ft|featuring|con|with|x|tiktok|vevo|topic|music|clip|completa|original|by|prod|producido|produced|dj|beat|beats"
    /** Direcciones de páginas de descargas metidas en el nombre («FLOWHOT.NET», «www.xyz.com») */
    private val DOMAIN = Regex("""(?i)\b(?:www\.)?[a-z0-9][a-z0-9-]*\.(?:com|net|org|co|me|info|biz|tv|xyz|io|es|mx|pe|cl|ar|la|us|fm|cc|club|site|online|top|tk|ml|ga|cf|gq|ws|pw|link|live|store|vip|app|page|ve|ec|do|pr|uy|py|bo|gt|hn|sv|ni|cr|pa|cu)\b""")
    private val BRACKETS = Regex("""(?i)[\(\[\{【][^)\]\}】]*\b($TAG_WORDS)\b[^)\]\}】]*[\)\]\}】]""")
    // «، prod.yvngchim», «- prod. X», «produced by X» al final
    private val PROD_TAIL = Regex("""(?i)[\s,،|-]+(prod\.\s*|prod\s+|produced by\s+|producido por\s+)\S.*$""")
    private val FEAT_TAIL = Regex("""(?i)\s+(feat\.?|ft\.?|featuring)\s+.*$""")
    // «Ultra Slowed», «Super Slowed», «Slowed + Reverb», «Perfectly Slowed»…
    private const val MOD = """(?:(?:ultra|super|extra|mega|very|muy|perfectly|perfect)\s+)?"""
    private val TAIL = Regex("""(?i)\s*[-–—|]\s*$MOD(slowed|sped up|speed up|nightcore|remix|8d|bass boosted|lyrics?|letra|official|oficial|audio|video|en vivo|live)\b.*$""")
    private val WORD_TAIL = Regex("""(?i)\s+$MOD(slowed|sped up|reverb|nightcore|8d audio|official video|official audio|video oficial|audio oficial|lyric video|lyrics)(\s.*)?$""")
    private val UNKNOWN = setOf("artista desconocido", "<unknown>", "unknown", "unknown artist", "desconocido", "")

    /** Letras «de adorno» (𝙋𝙖𝙥𝙞, ｆｕｌｌ ｗｉｄｔｈ) a normales, sin emojis ni símbolos raros. */
    fun plainChars(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFKC)
        .replace(rx("""[\p{So}\p{Cs}\p{Co}\u200B-\u200F\u2060\uFE0F]"""), " ")
        .replace('’', '\'').replace('´', '\'').replace('`', '\'')

    /** Sin tildes ni «ñ» (para una búsqueda más: «Ñejo» → «Nejo»). */
    fun ascii(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(rx("""\p{M}+"""), "")

    fun clean(s: String): String = plainChars(s).replace('_', ' ').replace(EXT, "").replace(DOMAIN, " ").replace(BRACKETS, " ").replace(TAIL, " ")
        .replace(FEAT_TAIL, " ").replace(WORD_TAIL, " ").replace(PROD_TAIL, " ")
        // paréntesis que quedaron vacíos
        .replace(rx("""[(\[{]\s*[)\]}]"""), " ")
        .replace(rx("""\s+"""), " ").trim().trim('-', '–', '—', '|', '.', ' ')

    private fun cleanArtist(a: String): String {
        val x = clean(a)
        return if (x.lowercase() in UNKNOWN || isUploader(x)) "" else x.split(ARTIST_SPLIT).first().trim()
    }

    // ---------- nombres para MOSTRAR (no para buscar): se conservan todos los artistas ----------

    /** Artistas que ya hay en la música del teléfono (para saber qué lado de «A - B» es el artista). */
    @Volatile var knownArtists: Set<String> = emptySet()
        set(v) { if (v != field) { field = v; onKnownChange?.invoke() } }
    var onKnownChange: (() -> Unit)? = null
    private val ARTIST_SPLIT = Regex("""\s*(?:,|;|&|×|\s\+\s|\s/\s|\by\b|\bx\b|\band\b|\bvs\.?(?=\s)|\bwith\b|\bfeat\.?|\bft\.?|\bfeaturing\b)\s*""", RegexOption.IGNORE_CASE)
    // («y» no cuenta: muchas canciones lo tienen, como «Tú y yo»)
    private val ARTIST_HINT = Regex("""(?i)(\s(x|×|&|\+|/|vs\.?|feat\.?|ft\.?)\s|,|;)""")
    fun artistPieces(a: String) = a.split(ARTIST_SPLIT).map { norm(it).joinToString(" ") }.filter { it.length >= 2 }

    /** ¿Parece un artista? (está en tu música, o tiene «x», «&», «ft.», comas…) */
    fun looksArtist(x: String): Boolean {
        val ps = artistPieces(x)
        if (ps.isNotEmpty() && ps.any { it in knownArtists }) return true
        return ARTIST_HINT.containsMatchIn(x) && x.length <= 60
    }

    /** ¿Algún pedazo es un artista que ya está en tu música? */
    private fun isKnown(x: String) = artistPieces(x).any { it in knownArtists }

    /** El artista limpio sin cortarlo: «Zion y Lennox», «Feid x Bad Bunny» se quedan completos. */
    /** «Pina Records», «XYZ VEVO», «And0o music», «Canal oficial»: es quien subió el video, no el artista. */
    private val UPLOADER = Regex("""(?i)\b(records|recordings|vevo|topic|official|oficial|entertainment|music|musica|música|tv|studios?|channel|canal)\b""")
    fun isUploader(a: String) = UPLOADER.containsMatchIn(a)

    fun cleanArtistFull(a: String): String {
        val x = plainChars(a).replace('_', ' ').replace(DOMAIN, " ").replace(BRACKETS, " ").replace(rx("""[(\[{]\s*[)\]}]"""), " ")
            .replace(rx("""\s+"""), " ").trim().trim('-', '–', '—', '|', '.', ' ')
        return if (x.lowercase() in UNKNOWN || isUploader(x)) "" else x
    }

    /** Nombre y artista para mostrar (quita basura sin comerse palabras ni artistas). */
    fun display(title: String, artist: String): Pair<String, String> {
        var a = cleanArtistFull(artist)
        var t = clean(title)
        // el título era solo basura («(By …)», «www….tk»): el nombre de la canción está en el campo del artista
        if (t.length < 2) return (clean(artist).takeIf { it.length >= 2 } ?: title) to "Artista desconocido"
        val parts = t.split(rx("""\s+[-–—|]\s+"""), limit = 2).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size == 2) {
            val (p0, p1) = parts
            val main = a.split(ARTIST_SPLIT).firstOrNull()?.trim().orEmpty()
            when {
                main.length >= 2 && p0.contains(main, true) -> { t = p1; if (a.length < p0.length) a = p0 }
                main.length >= 2 && p1.contains(main, true) -> { t = p0; if (a.length < p1.length) a = p1 }
                // el archivo no trae artista: se adivina qué lado es (por defecto «Artista - Canción»)
                a.isEmpty() -> if (looksArtist(p1) && !looksArtist(p0)) { t = p0; a = p1 } else { t = p1; a = p0 }
                // el «artista» del archivo es quien lo subió: solo se separa si un lado es un artista de tu música
                isKnown(p0) && !isKnown(p1) -> { t = p1; a = p0 }
                isKnown(p1) && !isKnown(p0) -> { t = p0; a = p1 }
                // no se sabe: se deja el nombre completo (sin comerse palabras)
                else -> Unit
            }
        } else if (a.length >= 3 && t.startsWith(a, true) && t.length > a.length + 2) {
            t = t.substring(a.length).trim().trim('-', '–', '|', ' ')
        }
        // los invitados («feat. X», «(con X)») se pasan al artista para no perderlos
        featured(title, artist).filter { f -> !a.contains(f, true) && !t.contains(f, true) }.takeIf { it.isNotEmpty() }?.let { fs ->
            a = (if (a.isEmpty()) "" else "$a ft. ") + fs.joinToString(", ")
        }
        // «Remix», «En vivo», «Acústico» son otra versión de la canción: se muestran (la limpieza los quitaba)
        versionTag(title)?.let { v -> if (!t.contains(v, true)) t = "$t ($v)" }
        return t to a.ifEmpty { "Artista desconocido" }
    }

    /** Qué versión es, si no es la original: «Remix», «En vivo», «Acústico» (null si es la normal) */
    fun versionTag(title: String): String? {
        val x = plainChars(title)
        return when {
            rx("""(?i)\b(remix|rmx)\b""").containsMatchIn(x) -> "Remix"
            rx("""(?i)\b(en vivo|live)\b""").containsMatchIn(x) && !rx("""(?i)\blive\s+(it|my|your|for|in|on|to|the)\b""").containsMatchIn(x) -> "En vivo"
            rx("""(?i)\b(ac[uú]stic[oa]|acoustic|unplugged)\b""").containsMatchIn(x) -> "Acústico"
            else -> null
        }
    }

    /**
     * Todos los artistas de la canción, cada uno por separado: «Papi Wilo x Ñejo x Don Miguelo» → [Papi Wilo, Ñejo, Don Miguelo]
     * (también los del «feat.» del título). Sirve para buscar la letra con cada uno.
     */
    fun allArtists(title: String, artist: String): List<String> {
        val out = LinkedHashMap<String, String>()
        cleanArtistFull(artist).split(ARTIST_SPLIT).map { it.trim().trim('(', ')', '[', ']', '-', '.') }
            .filter { it.length >= 2 && it.lowercase() !in UNKNOWN }.forEach { out.putIfAbsent(it.lowercase(), it) }
        featured(title, artist).forEach { out.putIfAbsent(it.lowercase(), it) }
        return out.values.toList()
    }

    // ---------- letras perdidas: «Pao de Lgrimas» → «Paño de Lágrimas» ----------
    /** Palabras con tilde o «ñ» muy usadas en canciones (para nombres que no tienen letra guardada). */
    val COMMON_ACCENTED: Set<String> = setOf("acércate", "además", "adiós", "ahí", "alegría", "allá", "allí", "amé", "aquí", "araña", "así", "avión", "año", "añoranza", "añorar", "años", "bailé", "baño", "bebé", "besé", "bilingüe", "busqué", "bésame", "café", "camión", "canciones", "canción", "canté", "cariñito", "cariño", "cigüeña", "compañera", "compañero", "compañía", "conocí", "corazones", "corazón", "cuándo", "cuánto", "cárcel", "cómo", "daño", "decía", "dejé", "después", "difícil", "dirás", "dueña", "dueño", "dámelo", "déjame", "día", "días", "dímelo", "dónde", "emoción", "encontré", "energía", "engaño", "enseña", "envidié", "escápate", "español", "esperé", "estarás", "estrella", "está", "están", "estás", "extraña", "extraño", "fantasía", "frío", "fácil", "fútbol", "harás", "háblame", "ilusión", "jamás", "jardín", "leña", "lingüística", "llegué", "lloré", "llámame", "lágrima", "lágrimas", "lápiz", "mamá", "mañana", "mañanas", "melodía", "miércoles", "montaña", "morí", "mágica", "mágico", "más", "mía", "mías", "mío", "míos", "mírame", "música", "nación", "niña", "niñez", "niño", "niños", "número", "obsesión", "olvidé", "olvídame", "otoño", "papá", "pasión", "paño", "película", "pensé", "pequeña", "pequeño", "perdí", "perdón", "perdóname", "pingüino", "piña", "podrás", "poesía", "policía", "princesa", "príncipe", "pájaro", "pájaros", "pétalo", "pétalos", "querrás", "quería", "quizás", "qué", "quédate", "química", "razón", "rápido", "río", "sabrás", "sabía", "sentí", "será", "serás", "señal", "señales", "señor", "señora", "señorita", "situación", "sofá", "soñar", "soñé", "sueña", "sueñito", "sueño", "sueños", "sábado", "sálvame", "súper", "también", "teléfono", "tendrás", "tentación", "tenía", "traición", "tía", "tío", "tómame", "tú", "uña", "vacío", "vendrás", "vergüenza", "verás", "vivirás", "viví", "volverás", "volví", "ámame", "ángel", "ángeles", "árbol", "él", "época", "éxito", "íntima", "íntimo", "ñejo", "ñengo", "última", "último", "única", "único")

    /** ¿El nombre perdió sus letras especiales? (solo tiene letras normales) */
    fun maybeLost(s: String) = s.any { it.isLetter() } && s.all { it.code < 128 }

    /**
     * Devuelve las letras que se perdieron (ñ, tildes, ü) comparando cada palabra con [vocab]:
     * «pao» es «paño» sin la ñ, «Lgrimas» es «Lágrimas» sin la á. Solo cambia si encaja exacto.
     */
    fun fixLost(s: String, vocab: Collection<String>): String {
        if (!maybeLost(s)) return s
        val map = HashMap<String, String>()
        vocab.forEach { v0 ->
            val v = v0.lowercase()
            if (v.all { it.code < 128 } || !v.all { it.isLetter() }) return@forEach
            val k = v.filter { it.code < 128 }
            if (k.length >= 3) map.putIfAbsent(k, v)   // («as», «ma», «ah» no: son palabras de verdad)
        }
        if (map.isEmpty()) return s
        val known = vocab.mapTo(HashSet()) { it.lowercase() }
        return rx("""[A-Za-z]{2,}""").replace(s) { m ->
            val w = m.value
            if (w.lowercase() in known) return@replace w
            val fix = map[w.lowercase()] ?: return@replace w
            when {
                w.length > 1 && w.all { it.isUpperCase() } -> fix.uppercase()
                w[0].isUpperCase() -> fix.replaceFirstChar { it.uppercase() }
                else -> fix
            }
        }
    }

    /** Artistas que hay en la música del teléfono (cada uno por separado). */
    fun knownFrom(songs: List<Song>): Set<String> = songs.asSequence().map { it.artist }.distinct()
        .filter { !looksBad("x", it) }.flatMap { artistPieces(it) }.toSet()

    /** Combinaciones (título, artista) a probar, de la más probable a la menos. */
    fun variants(title: String, artist: String): List<Pair<String, String>> {
        var t = clean(title)
        var a = cleanArtist(artist)
        // el título era solo basura («(By …)», «www….tk»): el nombre de la canción está en el campo del artista
        if (t.length < 2 && a.length >= 2) { t = clean(artist); a = "" }
        val out = LinkedHashSet<Pair<String, String>>()
        // «Artista - Canción» dentro del título
        val parts = t.split(rx("""\s+[-–—|]\s+|\s*[–—|]\s*"""), limit = 2).map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size == 2) {
            val (p0, p1) = parts
            if (a.isNotEmpty() && p0.contains(a, true)) out += p1 to a
            else if (a.isNotEmpty() && p1.contains(a, true)) out += p0 to a
            // «Canción - Artista» (al revés): el lado que parece artista va como artista
            if (looksArtist(p1) && !looksArtist(p0)) { out += p0 to cleanArtist(p1); out += p1 to cleanArtist(p0) }
            else { out += p1 to cleanArtist(p0); out += p0 to cleanArtist(p1) }
        }
        // el artista repetido dentro del título
        if (a.isNotEmpty() && t.contains(a, true) && parts.size < 2) {
            val rest = t.replace(a, "", true).trim().trim('-', '–', '|', ' ')
            if (rest.length >= 2) out += rest to a
        }
        out += t to a
        // cada uno de los otros artistas (a veces la página de letras solo nombra a uno de ellos)
        val main = out.firstOrNull()?.first ?: t
        allArtists(title, artist).drop(1).take(3).forEach { out += main to it }
        if (a.isNotEmpty()) out += t to ""
        // sin tildes ni «ñ», por si la página lo escribió así
        out.firstOrNull()?.let { (t0, a0) -> (ascii(t0) to ascii(a0)).takeIf { it != t0 to a0 }?.let { out += it } }
        return out.filter { it.first.length >= 2 }
    }

    private fun norm(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(rx("""\p{M}+"""), "")
        .replace(rx("""[^a-z0-9ñ ]"""), " ").split(' ').filter { it.isNotBlank() }.toSet()

    private fun sim(a: String, b: String): Double {
        val x = norm(clean(a)); val y = norm(clean(b))
        if (x.isEmpty() || y.isEmpty()) return 0.0
        return (x intersect y).size.toDouble() / minOf(x.size, y.size)
    }

    // «feat. X», «ft. X» en cualquier parte; «con X», «with X», «x X» solo entre paréntesis (para no confundir «Bailando con lobos»)
    private val FEAT_IN = Regex("""(?i)\b(?:feat\.?|ft\.?|featuring)\s+([^()\[\]\-–|]+)""")
    private val FEAT_PAREN = Regex("""(?i)[\(\[]\s*(?:con|with|x)\s+([^)\]]+)[\)\]]""")
    private val SPLIT get() = ARTIST_SPLIT

    /** Todos los artistas de una canción con colaboración (los del «feat.» del título y los separados por coma o «&»), menos el principal. */
    fun featured(title: String, artist: String): List<String> {
        val out = LinkedHashSet<String>()
        val main = cleanArtist(artist).lowercase()
        cleanArtistFull(artist).split(SPLIT).map { it.trim() }.filter { it.length >= 2 }.drop(1).forEach { out += it }
        (FEAT_IN.findAll(plainChars(title).replace('_', ' ')) + FEAT_PAREN.findAll(plainChars(title).replace('_', ' '))).forEach { m -> m.groupValues[1].split(SPLIT).map { it.trim().trim('(', ')', '[', ']') }.filter { it.length >= 2 }.forEach { out += it } }
        return out.filter { it.lowercase() != main && it.lowercase() !in UNKNOWN }.take(4)
    }

    /** ¿Cuántos de los artistas invitados aparecen en el resultado? */
    fun featHits(r: LyricResult, feats: List<String>): Int {
        if (feats.isEmpty()) return 0
        val hay = norm(r.artist + " " + r.title)
        return feats.count { f -> val w = norm(f); w.isNotEmpty() && (w intersect hay).size.toDouble() / w.size >= 0.6 }
    }

    /** Puntaje con colaboraciones: premia si están todos los artistas y baja la versión «solo» de uno de ellos. */
    fun score(r: LyricResult, t: String, a: String, durationMs: Long, feats: List<String>): Double {
        var s = score(r, t, a, durationMs)
        if (feats.isNotEmpty()) {
            val hits = featHits(r, feats)
            s += if (hits == 0) -2.0 else 1.0 * hits
        }
        return s
    }

    /** Puntaje de un resultado: parecido del título y artista, y si la duración coincide. */
    fun score(r: LyricResult, t: String, a: String, durationMs: Long): Double {
        var s = sim(r.title, t) * 3
        if (a.isNotEmpty()) s += sim(r.artist, a) * 1.5
        val d = kotlin.math.abs(r.durationSec - durationMs / 1000)
        if (durationMs > 0 && r.durationSec > 0) s += when { d <= 2 -> 2.0; d <= 6 -> 1.2; d <= 15 -> 0.4; else -> -0.6 }
        if (r.synced != null) s += 0.5
        return s
    }

    /** ¿El nombre parece mal escrito? (artista desconocido, «Artista - Canción», etiquetas, guiones bajos, artista repetido) */
    fun looksBad(title: String, artist: String): Boolean {
        val a = artist.trim().lowercase()
        if (a in UNKNOWN) return true
        if (title.contains('_') || EXT.containsMatchIn(title) || DOMAIN.containsMatchIn(title) || DOMAIN.containsMatchIn(artist)) return true
        if (rx("""\s[-–—|]\s""").containsMatchIn(title)) return true
        // el «feat.» no es un error: se ignora al revisar
        val noFeat = title.replace(rx("""(?i)\s*[\(\[]\s*(feat\.?|ft\.?|featuring|con|with)\s+[^)\]]*[\)\]]"""), "").replace(FEAT_TAIL, "").trim()
        if (clean(noFeat) != noFeat) return true
        return a.length >= 3 && title.contains(artist.trim(), true)
    }

    /** ¿Es una versión más lenta o más rápida? */
    fun altered(s: String) = rx("""(?i)slowed|sped|speed ?up|nightcore|reverb|daycore|chopped|screwed|ralentizad|acelerad""").containsMatchIn(s)

    /** Qué tan parecidos son dos nombres (0 a 1). */
    fun titleSim(a: String, b: String) = sim(a, b)

    /** ¿Coincide en duración? (para marcarlo en la lista) */
    fun sameLength(r: LyricResult, durationMs: Long) = durationMs > 0 && r.durationSec > 0 && kotlin.math.abs(r.durationSec - durationMs / 1000) <= 3
}
