package com.jdct.reproductor.data

import android.net.Uri

data class Song(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val folder: String,
    val fileName: String = "",
    val mime: String = "",
) {
    val kb: Double get() = sizeBytes / 1024.0
    val sec: Long get() = durationMs / 1000
}

data class Playlist(val id: Long, val name: String, val songs: List<Long>)

data class Override(val title: String? = null, val artist: String? = null, val album: String? = null)

fun Song.withOverride(o: Override?): Song =
    if (o != null) copy(title = o.title ?: title, artist = o.artist ?: artist, album = o.album ?: album)
    else if (Store.settings.value.cleanNames) cleanDisplay() else this

/** Se olvida el nombre limpio de una canción (por ejemplo, porque ahora tiene letra para recuperar palabras). */
fun forgetCleanName(id: Long) { cleanCache.remove(id); CleanDisk.forget(id) }
private val cleanCache = java.util.concurrent.ConcurrentHashMap<Long, Pair<String, String>>().also { c -> NameClean.onKnownChange = { c.clear() } }
/** Si el nombre trae basura («(By …)», «www….tk», «Official Video»), se muestra limpio (sin tocar el archivo). */
fun Song.cleanDisplay(): Song {
    val c = cleanCache.getOrPut(id) {
        CleanDisk.get(id, title, artist) ?: run {
            val (t, a) = if (NameClean.looksBad(title, artist)) NameClean.display(title, artist) else title to artist
            // letras perdidas («Pao de Lgrimas»): se recuperan con las palabras de su letra y las más comunes
            val r = if (NameClean.maybeLost(t) || NameClean.maybeLost(a)) {
                val words = (if (LyricsRepo.has(id)) runCatching { LyricsRepo.rawOf(id) }.getOrDefault("") else "").split(Regex("""[^\p{L}]+""")).filter { it.length >= 2 }
                NameClean.fixLost(t, words + NameClean.COMMON_ACCENTED) to NameClean.fixLost(a, words)
            } else t to a
            CleanDisk.put(id, title, artist, r)
            r
        }
    }
    return copy(title = c.first, artist = c.second)
}

/**
 * Los nombres limpios quedan guardados en el teléfono: limpiar más de mil nombres tomaba casi 2 segundos cada vez que
 * se abría la app. Una entrada sirve mientras el nombre original de la canción y tus artistas sigan iguales.
 */
private object CleanDisk {
    private const val RULES = 2 // subir si cambian las reglas de limpieza (2: se conserva «Remix», «En vivo», «Acústico»)
    private val lock = Any()
    private var loaded = false
    private var fileKey = 0
    private val map = HashMap<Long, Array<String>>() // id → [título original, artista original, título limpio, artista limpio]
    private var dirty = false
    private var lastSet: Set<String>? = null
    private var lastKey = 0
    private val writer = java.util.concurrent.Executors.newSingleThreadScheduledExecutor()
    private var pending: java.util.concurrent.ScheduledFuture<*>? = null

    private fun file() = runCatching { java.io.File(Store.filesDir, "nombres_limpios.txt") }.getOrNull()
    /** Cambia si cambian tus artistas (de ellos depende cómo se limpia un nombre) */
    private fun key(): Int {
        val s = NameClean.knownArtists
        if (s !== lastSet) { lastSet = s; lastKey = s.hashCode() * 31 + RULES }
        return lastKey
    }

    private fun load() {
        if (loaded) return
        loaded = true
        val f = file() ?: return
        if (!f.exists()) return
        runCatching {
            f.bufferedReader().useLines { lines ->
                val it = lines.iterator()
                if (!it.hasNext()) return@useLines
                fileKey = it.next().removePrefix("k=").toIntOrNull() ?: return@useLines
                while (it.hasNext()) {
                    val p = it.next().split('\t')
                    if (p.size == 5) p[0].toLongOrNull()?.let { id -> map[id] = arrayOf(p[1], p[2], p[3], p[4]) }
                }
            }
        }
    }

    fun get(id: Long, title: String, artist: String): Pair<String, String>? = synchronized(lock) {
        load()
        if (fileKey != key()) { if (map.isNotEmpty()) { map.clear(); dirty = true }; fileKey = key(); return null }
        val e = map[id] ?: return null
        if (e[0] != title || e[1] != artist) return null
        e[2] to e[3]
    }

    fun put(id: Long, title: String, artist: String, r: Pair<String, String>) {
        // tabuladores o saltos de línea romperían el archivo: esos nombres no se guardan
        if (listOf(title, artist, r.first, r.second).any { it.contains('\t') || it.contains('\n') }) return
        synchronized(lock) {
            load()
            if (fileKey != key()) { map.clear(); fileKey = key() }
            map[id] = arrayOf(title, artist, r.first, r.second); dirty = true
        }
        save()
    }

    fun forget(id: Long) { synchronized(lock) { load(); if (map.remove(id) != null) dirty = true }; save() }

    /** Se escribe en segundo plano, un momento después del último cambio */
    private fun save() {
        synchronized(lock) {
            pending?.cancel(false)
            pending = writer.schedule({ write() }, 3, java.util.concurrent.TimeUnit.SECONDS)
        }
    }

    private fun write() {
        val f = file() ?: return
        val text = synchronized(lock) {
            if (!dirty) return
            dirty = false
            buildString {
                append("k=").append(fileKey).append('\n')
                for ((id, e) in map) append(id).append('\t').append(e[0]).append('\t').append(e[1]).append('\t').append(e[2]).append('\t').append(e[3]).append('\n')
            }
        }
        runCatching {
            val tmp = java.io.File(f.parentFile, f.name + ".tmp")
            tmp.writeText(text)
            tmp.renameTo(f)
        }
    }
}

data class Settings(
    val sizeOn: Boolean = true,
    val minKB: Int = 100,
    val durOn: Boolean = true,
    val minSec: Int = 50,
    val excludedFolders: Set<String> = emptySet(),
    val bgPlay: Boolean = true,
    val resume: Boolean = true,
    val theme: String = "system",   // igual que el teléfono; en Ajustes se puede fijar oscuro o claro
    val eqOn: Boolean = false,
    val eqPreset: String = "Personalizar",
    val eqBands: List<Int> = List(5) { 0 },
    val bass: Int = 0,
    val virt: Int = 0,
    val xfade: Boolean = false,
    val xfadeSec: Int = 5,
    val normVol: Boolean = false,
    /** Pausar al quitar audífonos o Bluetooth: apagado de fábrica (la música sigue sonando por el altavoz) */
    val hpPause: Boolean = false,
    val hpResume: Boolean = false,
    val speed: Float = 1f,
    val sortKey: String = "date",
    val sortDesc: Boolean = true,
    val batteryAsked: Boolean = false,
    /** Veces que rechazaron la ventana de batería (a la 3.ª deja de salir sola) */
    val battDenied: Int = 0,
    val hideWhatsApp: Boolean = true,
    /** "simple", "inter" o "futur" */
    val playerStyle: String = "inter",
    val onboarded: Boolean = false,
    /** Personalización del reproductor Futurista */
    val pfx: Pfx = Pfx(),
    /** Candado del reproductor: la pantalla no se apaga mientras está abierto */
    val keepAwake: Boolean = false,
    /** Seguir sonando aunque haya una llamada u otra app con sonido */
    val mixOthers: Boolean = true,
    val designs: List<Design> = emptyList(),
    /** Consejos de primera vez ya vistos */
    val tipsSeen: Set<String> = emptySet(),
    /** Canciones que el agente de nombres ya no debe sugerir («No volver a sugerir») */
    val nameSkip: Set<Long> = emptySet(),
    /** Protector de pantalla con el candado puesto */
    val saver: Boolean = true,
    /** Reproductor encima de la pantalla de bloqueo */
    val lockPlayer: Boolean = false,
    /** Recordar dónde quedé en audios largos (más de 10 min) */
    val resumeLong: Boolean = true,
    /** Agente de letras: busca solo la letra de lo que suena (si hay internet) y la guarda si está seguro */
    val autoLyrics: Boolean = true,
    /** Mostrar los nombres limpios (sin «(By …)», páginas web, «Official Video»…) sin cambiar los archivos */
    val cleanNames: Boolean = true,
    /** Si el agente encuentra una letra sin tiempos, la sincroniza sola con la IA (si el modelo está descargado) */
    val aiAuto: Boolean = true,
    /** IA elegida para ESCRIBIR letras: "super", "rapido", "preciso" o "auto" (la más precisa que haya) */
    val aiPref: String = "auto",
    /** Tutorial del inicio: false = simple (lo esencial), true = completo (cada parte en detalle) */
    val tourFull: Boolean = false,
    /** Tutorial completo: capítulos que faltan (el primero es el que va o el que quedó pendiente) */
    val tourLeft: List<String> = emptyList(),
    /** Cuántos capítulos tiene el tutorial completo (5, o 6 si no se hizo Personalizar al inicio) */
    val tourTotal: Int = 5,
    /** Narrador: lee en voz alta el tutorial del inicio (lo elige la persona al empezar) */
    val narrate: Boolean = false,
    /** Diseño según la hora: id del diseño de día y de noche (0 = ninguno) */
    val autoTime: Boolean = false,
    val autoDay: Long = 0,
    val autoNight: Long = 0,
    /** Colores del texto solo para algunas canciones: id → (título, letra), "auto" = el general */
    val songColors: Map<Long, Pair<String, String>> = emptyMap(),
    /** Color del karaoke de cada canción ("auto" = el de Personalizar) */
    val songKara: Map<Long, String> = emptyMap(),
)

/** Personalizar reproductor (solo estilo Futurista). */
data class Pfx(
    val shape: String = "square",      // ver COVER_SHAPES
    val glow: Boolean = true,
    val beat: Boolean = false,
    val rings: Boolean = false,
    val radial: Boolean = false,
    val particles: Boolean = false,
    val bgMode: String = "still",      // still, slow, waves
    val bar: String = "wave",          // ver BAR_KINDS
    val bgAmt: Int = 85,
    val color: String = "auto",
    val liveLyr: Boolean = false,
    val info: Boolean = false,
    /** Tamaño de la portada: 40–100 % del ancho */
    val cov: Int = 90,
    /** Fondo: cover (portada), gradient, color o image (foto propia) */
    val bgKind: String = "cover",
    val bgColor: String = "noche",
    /** Cambia cuando se elige otra foto de fondo (para recargarla) */
    val bgVer: Int = 0,
    /** Detalles del fondo (cada uno se enciende y se apaga): bordes oscuros, luz arriba, estrellas, grano de película, brillo que respira */
    val bgVignette: Boolean = false,
    val bgGlow: Boolean = false,
    val bgStars: Boolean = false,
    val bgGrain: Boolean = false,
    val bgPulse: Boolean = false,
    // efectos al ritmo (2.1)
    val aura: Boolean = false,
    val cwave: Boolean = false,
    val orbits: Boolean = false,
    val rays: Boolean = false,
    val burst: Boolean = false,
    val glitch: Boolean = false,
    val reflect: Boolean = false,
    /** Animación al cambiar de canción: none, slide, fade, zoom, spin */
    val anim: String = "slide",
    // controles
    val playShape: String = "circle",   // ver PLAY_SHAPES
    val playColor: String = "auto",     // auto, white, gray
    val hideShuf: Boolean = false,
    val hideRep: Boolean = false,
    /** Reloj grande arriba cuando el candado está puesto */
    val clock: Boolean = true,
    // texto
    val font: String = "moderna",       // moderna, clasica, condensada, manuscrita
    val titleSize: String = "m",        // s, m, l
    val lyrSz: String = "m",
    val karaoke: Boolean = false,
    /** Desenfoque del fondo 0–40 */
    val blur: Int = 22,
    // gestos en la portada
    val gestVol: Boolean = true,
    val gestSwipe: Boolean = true,
    val gestHold: Boolean = true,
    /** Colores del texto: "auto" o "#RRGGBB" */
    val titleColor: String = "auto",
    /** Los efectos se mueven más o menos según el volumen del teléfono */
    val volFx: Boolean = true,
    val lyrColor: String = "auto",
    /** Color con que se pinta lo ya cantado en karaoke ("auto" = color de los efectos/portada) */
    val karaColor: String = "auto",
    /** Letra: "auto" (izquierda en el celular, centrada en el televisor), "start" o "center" */
    val lyrAlign: String = "auto",
    // barra de tiempo (todos los estilos)
    /** Color de lo que ya sonó: "auto" o "#RRGGBB" */
    val barColor: String = "auto",
    val barTimes: Boolean = true,
    /** Marca de dónde vas en la barra: line (rayita), dot (punto), none (nada) */
    val barHead: String = "line",
    // botones con movimiento
    /** Movimiento del play: none, pulse (respira), beat (late con la música), ripple (ondas) */
    val playAnim: String = "none",
    /** Tamaño del play: s, m, l */
    val btnSize: String = "m",
    /** Los botones rebotan al tocarlos */
    val btnBounce: Boolean = true,
    /** Los demás botones (aleatorio, anterior, siguiente, repetir): plain, bg, color, glow. Los íconos no cambian. */
    val btnStyle: String = "plain",
    /** Movimiento de la barra: none, beat (al ritmo), flow (ola que corre), breathe (respira), shine (brillo), dance (baila) */
    val barAnim: String = "none",
    /** Fondo de color: si se mezcla un poco con el color de la portada (false = el mismo color en todas las canciones) */
    val bgMix: Boolean = false,
)

/** Un diseño guardado en «Mis diseños». */
data class Design(val id: Long, val name: String, val pfx: Pfx, val style: String)

val EQ_PRESETS: LinkedHashMap<String, List<Int>?> = linkedMapOf(
    "Personalizar" to null,
    "Normal" to listOf(3, 0, 0, 0, 3),
    "Plano" to listOf(0, 0, 0, 0, 0),
    "Clásica" to listOf(5, 3, -2, 4, 4),
    "Dance" to listOf(6, 0, 2, 4, 1),
    "Folk" to listOf(3, 0, 0, 2, -1),
    "Heavy metal" to listOf(4, 1, 9, 3, 0),
    "Hip-hop" to listOf(5, 3, 0, 1, 3),
    "Jazz" to listOf(4, 2, -2, 2, 5),
    "Pop" to listOf(-1, 2, 5, 1, -2),
    "Rock" to listOf(5, 3, -1, 3, 5),
    "Reggaetón" to listOf(6, 4, 0, 1, 3),
)
val EQ_FREQS = intArrayOf(60, 230, 910, 3600, 14000)
val EQ_LABELS = listOf("60 Hz", "230 Hz", "910 Hz", "3,6 kHz", "14 kHz")

/** Formas del botón de play y sus movimientos. */
val PLAY_SHAPES = setOf("circle", "square", "soft", "leaf", "hexagon", "octagon", "diamond", "flower", "star", "shield")
val PLAY_ANIMS = setOf("none", "pulse", "beat", "ripple", "glow", "spin", "orbit", "heartbeat", "wobble", "float")
/** Tipos de barra de tiempo. */
val BAR_ANIMS = setOf("none", "beat", "flow", "breathe", "shine", "dance")
val BAR_KINDS = setOf("wave", "spec", "line", "mirror", "dots", "blocks", "hill", "thick", "neon")
/** Formas de la portada. */
val COVER_SHAPES = setOf("square", "round", "vinyl", "soft", "leaf", "arch", "hexagon", "octagon", "diamond", "flower")
