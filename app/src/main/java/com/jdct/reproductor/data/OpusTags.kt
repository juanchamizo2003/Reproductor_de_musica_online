package com.jdct.reproductor.data

import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Escribe nombre, artista, álbum y portada dentro de un .ogg con audio Opus (calidad Alta).
 * La librería de etiquetas solo sabe de Vorbis, así que aquí se reemplaza a mano el paquete
 * «OpusTags» (RFC 7845) y la portada va como METADATA_BLOCK_PICTURE, que Android y los
 * reproductores leen. El audio se copia tal cual: solo se renumeran las páginas.
 */
internal object OpusTags {
    private class Page(val type: Int, val granule: Long, val serial: Int, val lacing: IntArray, val body: ByteArray)

    fun write(f: File, title: String, artist: String, album: String?, cover: File?): Boolean {
        val src = f.readBytes()
        val pages = ArrayList<Page>()
        var p = 0
        while (p + 27 <= src.size) {
            if (src[p] != 'O'.code.toByte() || src[p + 1] != 'g'.code.toByte() || src[p + 2] != 'g'.code.toByte() || src[p + 3] != 'S'.code.toByte()) return false
            val bb = ByteBuffer.wrap(src, p, 27).order(ByteOrder.LITTLE_ENDIAN)
            val type = src[p + 5].toInt() and 0xFF
            val granule = bb.getLong(p + 6)
            val serial = bb.getInt(p + 14)
            val n = src[p + 26].toInt() and 0xFF
            if (p + 27 + n > src.size) return false
            val lacing = IntArray(n) { src[p + 27 + it].toInt() and 0xFF }
            val len = lacing.sum()
            val start = p + 27 + n
            if (start + len > src.size) return false
            pages += Page(type, granule, serial, lacing, src.copyOfRange(start, start + len))
            p = start + len
        }
        if (pages.size < 3) return false

        // los dos primeros paquetes: OpusHead (página 0) y OpusTags (una o más páginas, termina su página)
        val head = pages[0]
        if (!head.body.startsWith("OpusHead")) return false
        val oldTags = ByteArrayOutputStream()
        var tagsEnd = -1
        for (i in 1 until pages.size) {
            val pg = pages[i]
            oldTags.write(pg.body)
            if (pg.lacing.isNotEmpty() && pg.lacing.last() < 255) {
                // el paquete terminó: tiene que terminar justo al final de la página
                var ends = 0
                for (l in pg.lacing) if (l < 255) ends++
                if (ends != 1) return false
                tagsEnd = i; break
            }
        }
        if (tagsEnd < 0) return false
        val old = oldTags.toByteArray()
        if (!old.startsWith("OpusTags")) return false
        val vendor = runCatching {
            val vl = ByteBuffer.wrap(old, 8, 4).order(ByteOrder.LITTLE_ENDIAN).int
            old.copyOfRange(12, 12 + vl)
        }.getOrElse { "DMusica".toByteArray() }

        val comments = ArrayList<ByteArray>()
        comments += "TITLE=$title".toByteArray(Charsets.UTF_8)
        if (artist.isNotBlank()) comments += "ARTIST=$artist".toByteArray(Charsets.UTF_8)
        if (!album.isNullOrBlank()) comments += "ALBUM=$album".toByteArray(Charsets.UTF_8)
        if (cover != null && cover.exists()) comments += ("METADATA_BLOCK_PICTURE=" + Base64.encodeToString(pictureBlock(cover.readBytes()), Base64.NO_WRAP)).toByteArray(Charsets.US_ASCII)

        val tags = ByteArrayOutputStream()
        tags.write("OpusTags".toByteArray())
        tags.write(le32(vendor.size)); tags.write(vendor)
        tags.write(le32(comments.size))
        for (c in comments) { tags.write(le32(c.size)); tags.write(c) }
        val tagBytes = tags.toByteArray()

        // nuevas páginas: OpusHead igual, OpusTags nuevo, y el audio con los números de página corridos
        val out = ByteArrayOutputStream(src.size + tagBytes.size + 4096)
        var seq = 0
        writePage(out, head.type, head.granule, head.serial, seq++, head.lacing, head.body)
        // lacing del paquete nuevo: 255, 255, ..., resto (si el resto es 0, va un 0 para cerrarlo)
        val lac = ArrayList<Int>()
        var left = tagBytes.size
        while (left >= 255) { lac += 255; left -= 255 }
        lac += left
        var off = 0; var li = 0; var first = true
        while (li < lac.size) {
            val chunk = lac.subList(li, minOf(li + 255, lac.size)).toIntArray()
            val len = chunk.sum()
            val last = li + chunk.size >= lac.size
            writePage(out, if (first) 0 else 1, if (last) 0L else -1L, head.serial, seq++, chunk, tagBytes.copyOfRange(off, off + len))
            off += len; li += chunk.size; first = false
        }
        for (i in tagsEnd + 1 until pages.size) {
            val pg = pages[i]
            writePage(out, pg.type, pg.granule, pg.serial, seq++, pg.lacing, pg.body)
        }
        val tmp = File(f.path + ".tags")
        tmp.writeBytes(out.toByteArray())
        if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) { tmp.delete(); return false } }
        return true
    }

    /** Bloque de imagen de FLAC: tipo 3 (portada frontal) */
    private fun pictureBlock(jpg: ByteArray): ByteArray {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(jpg, 0, jpg.size, o)
        val mime = "image/jpeg".toByteArray()
        val b = ByteArrayOutputStream()
        b.write(be32(3))
        b.write(be32(mime.size)); b.write(mime)
        b.write(be32(0))                       // sin descripción
        b.write(be32(maxOf(o.outWidth, 0))); b.write(be32(maxOf(o.outHeight, 0)))
        b.write(be32(24)); b.write(be32(0))    // color de 24 bits, sin paleta
        b.write(be32(jpg.size)); b.write(jpg)
        return b.toByteArray()
    }

    private fun writePage(out: ByteArrayOutputStream, type: Int, granule: Long, serial: Int, seq: Int, lacing: IntArray, body: ByteArray) {
        val h = ByteBuffer.allocate(27 + lacing.size).order(ByteOrder.LITTLE_ENDIAN)
        h.put("OggS".toByteArray()); h.put(0); h.put(type.toByte())
        h.putLong(granule); h.putInt(serial); h.putInt(seq); h.putInt(0)
        h.put(lacing.size.toByte()); lacing.forEach { h.put(it.toByte()) }
        val hdr = h.array()
        var crc = crcOf(0, hdr)
        crc = crcOf(crc, body)
        hdr[22] = crc.toByte(); hdr[23] = (crc ushr 8).toByte(); hdr[24] = (crc ushr 16).toByte(); hdr[25] = (crc ushr 24).toByte()
        out.write(hdr); out.write(body)
    }

    private val TABLE = IntArray(256) { i ->
        var r = i shl 24
        repeat(8) { r = if (r and 0x80000000.toInt() != 0) (r shl 1) xor 0x04C11DB7 else r shl 1 }
        r
    }
    private fun crcOf(start: Int, data: ByteArray): Int {
        var c = start
        for (b in data) c = (c shl 8) xor TABLE[((c ushr 24) xor (b.toInt() and 0xFF)) and 0xFF]
        return c
    }

    private fun le32(v: Int) = byteArrayOf(v.toByte(), (v ushr 8).toByte(), (v ushr 16).toByte(), (v ushr 24).toByte())
    private fun be32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
    private fun ByteArray.startsWith(s: String): Boolean = size >= s.length && s.indices.all { this[it] == s[it].code.toByte() }
}
