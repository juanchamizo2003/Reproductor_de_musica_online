package com.jdct.reproductor.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.util.LruCache

/** Saca dos colores vivos de la portada (para el estilo Futurista y el widget). */
object CoverColors {
    private val cache = LruCache<String, IntArray>(120)

    /** Devuelve [color principal, color secundario] o null si la portada no tiene color (blanco y negro, o sin portada). */
    fun of(ctx: Context, id: Long): IntArray? {
        val key = "$id:${Store.artVersion.value}"
        cache.get(key)?.let { return if (it.isEmpty()) null else it }
        val bmp = ArtLoader.load(ctx, id, 160)
        val res = bmp?.let { fromBitmap(it) }
        cache.put(key, res ?: IntArray(0))
        return res
    }

    private val lumCache = LruCache<String, Float>(120)

    /** Brillo medio de la portada (0 = negra, 1 = blanca); null si no tiene portada. */
    fun lum(ctx: Context, id: Long): Float? {
        val key = "$id:${Store.artVersion.value}"
        lumCache.get(key)?.let { return if (it < 0f) null else it }
        val r = ArtLoader.load(ctx, id, 96)?.let { lumOf(it) }
        lumCache.put(key, r ?: -1f)
        return r
    }

    /** Brillo medio de una imagen (0..1). */
    fun lumOf(src: Bitmap): Float {
        val b = Bitmap.createScaledBitmap(src, 16, 16, true)
        var t = 0f
        for (y in 0 until 16) for (x in 0 until 16) {
            val c = b.getPixel(x, y)
            t += (0.2126f * Color.red(c) + 0.7152f * Color.green(c) + 0.0722f * Color.blue(c)) / 255f
        }
        return t / 256f
    }

    fun fromBitmap(src: Bitmap): IntArray? {
        val b = Bitmap.createScaledBitmap(src, 24, 24, true)
        var best = 0
        var bestScore = -1f
        var sr = 0L; var sg = 0L; var sb = 0L; var n = 0
        val hsv = FloatArray(3)
        for (y in 0 until 24) for (x in 0 until 24) {
            val c = b.getPixel(x, y)
            Color.colorToHSV(c, hsv)
            val score = hsv[1] * hsv[2]
            if (score > bestScore) { bestScore = score; best = c }
            if (hsv[1] > 0.35f && hsv[2] > 0.25f) { sr += Color.red(c); sg += Color.green(c); sb += Color.blue(c); n++ }
        }
        if (bestScore < 0.12f) return null
        val avg = if (n > 0) Color.rgb((sr / n).toInt(), (sg / n).toInt(), (sb / n).toInt()) else best
        return intArrayOf(brighten(best), brighten(avg))
    }

    /** Asegura que el color se vea bien sobre fondo oscuro. */
    private fun brighten(c: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(c, hsv)
        hsv[1] = hsv[1].coerceAtLeast(0.45f)
        hsv[2] = hsv[2].coerceAtLeast(0.78f)
        return Color.HSVToColor(hsv)
    }

    /** Versión oscura del color para fondos (widget). */
    fun dark(c: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(c, hsv)
        hsv[1] = (hsv[1] * 0.7f).coerceAtMost(0.75f)
        hsv[2] = 0.2f
        return Color.HSVToColor(235, hsv)
    }
}
