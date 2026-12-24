package com.jdct.reproductor.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import java.io.File
import java.io.FileOutputStream

/** Carga portadas: la que el usuario eligió o la que trae el archivo. */
object ArtLoader {
    private val cache = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val missing = HashSet<String>()

    private fun key(id: Long, size: Int) = "$id:$size:${Store.artVersion.value}"

    fun load(ctx: Context, id: Long, size: Int): Bitmap? {
        val k = key(id, size)
        cache.get(k)?.let { return it }
        synchronized(missing) { if (k in missing) return null }
        val b = runCatching { loadRaw(ctx, id, size) }.getOrNull()
        // en línea: si falló (sin internet) se vuelve a intentar la próxima vez
        if (b != null) cache.put(k, b) else if (!Online.isOnline(id)) synchronized(missing) { missing.add(k) }
        return b
    }

    fun peek(id: Long, size: Int): Bitmap? = cache.get(key(id, size))

    fun clearMissing() = synchronized(missing) { missing.clear() }

    private fun loadRaw(ctx: Context, id: Long, size: Int): Bitmap? {
        val f = Store.coverFile(id)
        if (f.exists()) {
            // en línea y guardada chica (versiones anteriores): se baja grande antes de mostrarla
            // (solo cuando se muestra grande: en las filas chicas no se nota y haría lenta la lista)
            if (size >= 300 && Online.isOnline(id)) Online.fixSmallCover(ctx, id)
            return decodeFile(f, size)
        }
        if (Online.isOnline(id)) return synchronized(Online) {
            // varias pantallas la piden a la vez: se baja una sola vez
            if (f.exists() || Online.cover(id, f)) decodeFile(f, size) else null
        }
        val song = Library.byId(id) ?: return null
        return if (Build.VERSION.SDK_INT >= 29) {
            runCatching { ctx.contentResolver.loadThumbnail(song.uri, Size(size, size), null) }.getOrNull()
        } else {
            val u = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), song.albumId)
            ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it) }?.let { scale(it, size) }
        }
    }

    private fun decodeFile(f: File, size: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.absolutePath, o)
        var s = 1
        while (o.outWidth / (s * 2) >= size && o.outHeight / (s * 2) >= size) s *= 2
        return BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = s })
    }

    private fun scale(b: Bitmap, size: Int): Bitmap {
        val m = maxOf(b.width, b.height)
        if (m <= size) return b
        val k = size.toFloat() / m
        return Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true)
    }

    /** Guarda una imagen elegida por el usuario como portada (recortada a cuadrado, máx. 600 px). */
    fun saveCustomCover(ctx: Context, id: Long, source: Uri): Boolean = runCatching {
        val raw = ctx.contentResolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it) } ?: return false
        val side = minOf(raw.width, raw.height)
        val sq = Bitmap.createBitmap(raw, (raw.width - side) / 2, (raw.height - side) / 2, side, side)
        val out = if (side > 600) Bitmap.createScaledBitmap(sq, 600, 600, true) else sq
        val f = Store.coverFile(id)
        f.parentFile?.mkdirs()
        FileOutputStream(f).use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        Store.bumpArt()
        true
    }.getOrDefault(false)

    fun removeCustomCover(id: Long) {
        Store.coverFile(id).delete()
        Store.bumpArt()
    }
}
