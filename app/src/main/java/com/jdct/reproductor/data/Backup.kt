package com.jdct.reproductor.data

import android.content.Context
import android.net.Uri
import android.util.Base64
import org.json.JSONObject

/** Copia de seguridad en un archivo .jdct (JSON): favoritas, listas, ediciones, letras, portadas y ajustes. */
object Backup {
    fun export(ctx: Context, uri: Uri): String {
        val o = JSONObject()
        o.put("app", "JDCT Reproductor")
        o.put("version", 1)
        o.put("date", System.currentTimeMillis())
        o.put("store", Store.toJson())
        o.put("online", Online.exportJson())
        o.put("gustos", Taste.toJson())
        val lyrics = JSONObject()
        java.io.File(Store.filesDir, "lyrics").listFiles()?.forEach { f -> lyrics.put(f.nameWithoutExtension, f.readText()) }
        o.put("lyrics", lyrics)
        val covers = JSONObject()
        java.io.File(Store.filesDir, "covers").listFiles()?.forEach { f ->
            covers.put(f.nameWithoutExtension, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
        }
        o.put("covers", covers)
        val bgs = JSONObject()
        java.io.File(ctx.filesDir, "bg").listFiles()?.forEach { f -> bgs.put(f.nameWithoutExtension, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)) }
        o.put("backgrounds", bgs)
        ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(o.toString().toByteArray()) }
            ?: error("No se pudo escribir el archivo")
        return summary(o)
    }

    fun import(ctx: Context, uri: Uri): String {
        val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } ?: error("No se pudo leer el archivo")
        val o = JSONObject(text)
        require(o.optString("app") == "JDCT Reproductor") { "Ese archivo no es una copia de JDCT Reproductor" }
        o.optJSONArray("online")?.let { Online.importJson(it) }
        o.optJSONObject("gustos")?.let { Taste.restore(it) }
        Store.fromJson(o.getJSONObject("store"))
        o.optJSONObject("lyrics")?.let { l ->
            l.keys().forEach { k -> k.toLongOrNull()?.let { LyricsRepo.save(it, l.optString(k)) } }
        }
        o.optJSONObject("covers")?.let { c ->
            c.keys().forEach { k ->
                val id = k.toLongOrNull() ?: return@forEach
                val f = Store.coverFile(id)
                f.parentFile?.mkdirs()
                f.writeBytes(Base64.decode(c.optString(k), Base64.NO_WRAP))
            }
            Store.bumpArt()
        }
        o.optJSONObject("backgrounds")?.let { b ->
            val dir = java.io.File(ctx.filesDir, "bg"); dir.mkdirs()
            b.keys().forEach { k -> runCatching { java.io.File(dir, "$k.jpg").writeBytes(Base64.decode(b.optString(k), Base64.NO_WRAP)) } }
        }
        return summary(o)
    }

    private fun summary(o: JSONObject): String {
        val s = o.optJSONObject("store") ?: JSONObject()
        val fav = s.optJSONArray("favorites")?.length() ?: 0
        val pl = s.optJSONArray("playlists")?.length() ?: 0
        val ly = o.optJSONObject("lyrics")?.length() ?: 0
        val cv = o.optJSONObject("covers")?.length() ?: 0
        val ds = s.optJSONObject("settings")?.optJSONArray("designs")?.length() ?: 0
        return "$fav favoritas · $pl listas · $ly letras · $cv portadas · $ds diseños"
    }
}
