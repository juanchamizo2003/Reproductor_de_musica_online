package com.jdct.reproductor.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri

/** Enviar el archivo de música (una o varias canciones) a otras apps: WhatsApp, Bluetooth, Quick Share, Drive… */
object ShareSong {
    fun send(ctx: Context, songs: List<Song>): Boolean {
        if (songs.isEmpty()) return false
        val uris = ArrayList<Uri>(songs.map { it.uri })
        val types = uris.mapNotNull { runCatching { ctx.contentResolver.getType(it) }.getOrNull() }.distinct()
        val type = types.singleOrNull() ?: "audio/*"
        val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
            else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        intent.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // permiso de lectura para la app que lo recibe (con varias canciones Android no lo pone solo)
        intent.clipData = ClipData.newRawUri("", uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        val title = if (songs.size == 1) "Compartir «${songs[0].title}»" else "Compartir ${songs.size} canciones"
        return runCatching {
            ctx.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }.isSuccess
    }
}
