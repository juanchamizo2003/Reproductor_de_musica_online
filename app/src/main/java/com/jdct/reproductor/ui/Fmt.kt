package com.jdct.reproductor.ui

import com.jdct.reproductor.data.Song
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val ES = Locale("es", "CO")

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

fun fmtSize(kb: Double): String =
    if (kb >= 1024) String.format(ES, "%.1f MB", kb / 1024) else "${kb.roundToInt()} KB"

fun fmtDate(sec: Long): String = SimpleDateFormat("d MMM yyyy", ES).format(Date(sec * 1000))

fun fmtDur(ms: Long): String {
    val m = (ms / 60_000).coerceAtLeast(1)
    val h = m / 60
    return if (h > 0) "$h h" + (if (m % 60 > 0) " ${m % 60} min" else "") else "$m min"
}

private val MARKS = Regex("\\p{M}+")
fun norm(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(MARKS, "").lowercase(ES)

fun plural(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

/** clave -> nombre, texto ascendente, texto descendente, descendente por defecto */
val SORTS: LinkedHashMap<String, Triple<String, Pair<String, String>, Boolean>> = linkedMapOf(
    "date" to Triple("Fecha", "Antiguas" to "Recientes", true),
    "name" to Triple("Nombre", "A–Z" to "Z–A", false),
    "artist" to Triple("Artista", "A–Z" to "Z–A", false),
    "dur" to Triple("Duración", "Cortas" to "Largas", true),
    "size" to Triple("Tamaño", "Livianas" to "Pesadas", true),
)

internal val ES_ORDER: Comparator<String> = java.text.Collator.getInstance(java.util.Locale("es")).apply { strength = java.text.Collator.SECONDARY } as Comparator<String>

fun sortSongs(l: List<Song>, key: String, desc: Boolean): List<Song> {
    val c: Comparator<Song> = when (key) {
        // orden del español: «Áurea» va con la A, la Ñ después de la N, sin importar mayúsculas
        "name" -> compareBy(ES_ORDER) { it.title }
        "artist" -> compareBy<Song, String>(ES_ORDER) { it.artist }.thenBy(ES_ORDER) { it.title }
        "dur" -> compareBy { it.durationMs }
        "size" -> compareBy { it.sizeBytes }
        else -> compareBy { it.dateAddedSec }
    }
    return l.sortedWith(if (desc) c.reversed() else c)
}

fun initialOf(s: Song?): String =
    s?.title?.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "♪"

fun hueOf(s: Song): Float {
    var h = 0
    for (ch in s.title + s.artist) h = (h * 31 + ch.code) % 360
    return h.toFloat()
}
