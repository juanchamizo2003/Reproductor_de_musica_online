package com.jdct.reproductor.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Copia un audio (por ejemplo de WhatsApp) a Música/Música, para que no se pierda si WhatsApp lo borra. */
object SaveToMusic {
    suspend fun copy(ctx: Context, s: Song, title: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val ext = s.fileName.substringAfterLast('.', "").ifEmpty { "mp3" }
            val clean = title.replace(Regex("""[\\/:*?"<>|\n\r\t]"""), "_").trim().take(100).ifEmpty { "Cancion" }
            val name = "$clean.$ext"
            val mime = s.mime.ifEmpty { "audio/*" }
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Audio.Media.DISPLAY_NAME, name)
                    put(MediaStore.Audio.Media.MIME_TYPE, mime)
                    put(MediaStore.Audio.Media.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/Música")
                    put(MediaStore.Audio.Media.TITLE, clean)
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
                val coll = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val dest = ctx.contentResolver.insert(coll, values) ?: return@runCatching false
                ctx.contentResolver.openInputStream(s.uri).use { input ->
                    ctx.contentResolver.openOutputStream(dest).use { out ->
                        if (input == null || out == null) error("sin acceso")
                        input.copyTo(out)
                    }
                }
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                ctx.contentResolver.update(dest, values, null, null)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Música").apply { mkdirs() }
                var f = File(dir, name)
                var i = 1
                while (f.exists()) { f = File(dir, "$clean ($i).$ext"); i++ }
                ctx.contentResolver.openInputStream(s.uri).use { input ->
                    if (input == null) error("sin acceso")
                    f.outputStream().use { input.copyTo(it) }
                }
                MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), null, null)
            }
            true
        }.getOrDefault(false)
    }
}
