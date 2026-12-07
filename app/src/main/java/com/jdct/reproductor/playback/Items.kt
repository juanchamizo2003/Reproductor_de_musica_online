package com.jdct.reproductor.playback

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSourceBitmapLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.jdct.reproductor.data.ArtLoader
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.Song
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.withOverride
import java.util.concurrent.Callable
import java.util.concurrent.Executors

object Items {
    /** El elemento "liviano" que manda la interfaz; el servicio lo completa con [resolve]. */
    fun stub(id: Long): MediaItem = MediaItem.Builder().setMediaId(id.toString()).build()

    fun build(raw: Song): MediaItem {
        val s = raw.withOverride(Store.overrides.value[raw.id])
        val md = MediaMetadata.Builder()
            .setTitle(s.title)
            .setArtist(s.artist)
            .setSubtitle(s.artist)
            .setArtworkUri(Uri.parse("jdctart://${s.id}?v=${Store.artVersion.value}"))
            .setIsPlayable(true)
            .setIsBrowsable(false)
            .build()
        return MediaItem.Builder().setMediaId(s.id.toString()).setUri(s.uri).setMediaMetadata(md).build()
    }

    fun resolve(mediaId: String): MediaItem? = mediaId.toLongOrNull()?.let { Library.byId(it) }?.let { build(it) }
}

/** Entrega las portadas a la notificación y a la pantalla de bloqueo. */
@OptIn(UnstableApi::class)
class ArtBitmapLoader(private val ctx: Context) : BitmapLoader {
    private val delegate = DataSourceBitmapLoader(ctx)
    private val exec = MoreExecutors.listeningDecorator(Executors.newSingleThreadExecutor())

    override fun supportsMimeType(mimeType: String): Boolean = delegate.supportsMimeType(mimeType)
    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> = delegate.decodeBitmap(data)
    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        if (uri.scheme == "jdctart") exec.submit(Callable {
            val id = uri.host?.toLongOrNull() ?: error("sin id")
            val b = ArtLoader.load(ctx, id, 512) ?: error("sin portada")
            // recorte cuadrado al centro: en la pantalla de bloqueo la portada llena su espacio sin deformarse
            val side = minOf(b.width, b.height)
            if (b.width == b.height) b else runCatching {
                // algunas portadas vienen en memoria de video (HARDWARE) y no se dejan recortar: se copian primero
                val src = if (b.config == Bitmap.Config.HARDWARE) b.copy(Bitmap.Config.ARGB_8888, false) else b
                Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            }.getOrDefault(b)
        }) else delegate.loadBitmap(uri)
}
