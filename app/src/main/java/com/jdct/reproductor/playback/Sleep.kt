package com.jdct.reproductor.playback

import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Temporizador de suspensión: por minutos, a una hora exacta o al terminar la canción. */
object Sleep {
    data class State(val atMs: Long = 0, val clock: Boolean = false, val endOfSong: Boolean = false) {
        val active get() = atMs > 0 || endOfSong
    }

    val state = MutableStateFlow(State())

    fun minutes(m: Int) { state.value = State(atMs = System.currentTimeMillis() + m * 60_000L) }
    fun at(ms: Long) { state.value = State(atMs = ms, clock = true) }
    fun endOfSong() { state.value = State(endOfSong = true) }
    fun off() { state.value = State() }

    fun label(now: Long = System.currentTimeMillis()): String? {
        val s = state.value
        return when {
            s.atMs > 0 && s.clock -> "Hasta " + clock(s.atMs)
            s.atMs > 0 -> {
                val left = ((s.atMs - now) / 1000).coerceAtLeast(0)
                "%d:%02d".format(left / 60, left % 60)
            }
            s.endOfSong -> "Al terminar"
            else -> null
        }
    }

    fun clock(ms: Long): String = SimpleDateFormat("h:mm a", Locale("es", "CO")).format(Date(ms))
}
