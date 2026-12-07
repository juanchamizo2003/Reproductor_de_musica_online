package com.jdct.reproductor.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.Normalizer
import java.util.zip.Deflater
import java.util.zip.Inflater
import kotlin.math.abs

/**
 * Compartir letras entre celulares con Música:
 * archivo .lrc con etiquetas [ti:] [ar:] [length:] (Quick Share, WhatsApp, Bluetooth…) o código QR.
 */
object LyricShare {
    private const val CHUNK = 900

    /** Texto del archivo: etiquetas con nombre, artista y duración + la letra. */
    fun fileText(s: Song, raw: String): String {
        val body = raw.replace("\r", "").lines().filterNot { Regex("""^\s*\[(ti|ar|al|length|re|by):.*]\s*$""", RegexOption.IGNORE_CASE).matches(it) }.joinToString("\n").trim()
        val sec = s.durationMs / 1000
        val head = listOfNotNull(
            "[ti:${s.title}]", "[ar:${s.artist}]", s.album.takeIf { it.isNotBlank() && it != s.artist }?.let { "[al:$it]" },
            "[length:${sec / 60}:${(sec % 60).toString().padStart(2, '0')}]", "[re:Música]",
        )
        return head.joinToString("\n") + "\n" + body + "\n"
    }

    fun fileName(s: Song) = (s.title + " - " + s.artist).replace(Regex("""[\\/:*?"<>|]+"""), " ").trim().take(80) + ".lrc"

    fun parseTags(raw: String): Map<String, String> {
        val out = HashMap<String, String>()
        raw.replace("\r", "").lines().forEach { l ->
            Regex("""^\s*\[(ti|ar|al|length):(.*)]\s*$""", RegexOption.IGNORE_CASE).find(l)?.let { out[it.groupValues[1].lowercase()] = it.groupValues[2].trim() }
        }
        return out
    }

    private fun clean(v: String?): String {
        val n = Normalizer.normalize(v.orEmpty(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
        return n.replace(Regex("""\(.*?\)|\[.*?]|official|audio|video|lyrics?|letra"""), " ")
            .replace(Regex("[^a-z0-9ñ ]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    /** Busca la canción de una letra recibida. Devuelve las candidatas, la más probable primero. */
    fun match(raw: String, fileName: String, songs: List<Song>): List<Pair<Song, Int>> {
        val tags = parseTags(raw)
        var ti = clean(tags["ti"]); var ar = clean(tags["ar"])
        if (ti.isEmpty()) {
            val b = clean(fileName.substringBeforeLast('.'))
            val parts = b.split(" - ")
            ti = b
            if (parts.size > 1) { ti = parts[0]; if (ar.isEmpty()) ar = parts[1] }
        }
        val len = tags["length"]?.split(":")?.fold(0) { a, v -> a * 60 + (v.trim().toIntOrNull() ?: 0) } ?: 0
        return songs.map { s ->
            val t = clean(s.title); val a = clean(s.artist)
            var p = 0
            if (ti.isNotEmpty() && t == ti) p += 6 else if (ti.isNotEmpty() && t.isNotEmpty() && (t.contains(ti) || ti.contains(t))) p += 4
            if (ar.isNotEmpty() && a.isNotEmpty() && (a.contains(ar) || ar.contains(a))) p += 3
            if (len > 0 && s.durationMs > 0 && abs(s.durationMs / 1000 - len) <= 4) p += 2
            s to p
        }.filter { it.second >= 4 }.sortedByDescending { it.second }
    }

    // ---------- Quick Share / otras apps ----------

    private fun shareFile(ctx: Context, s: Song, raw: String): Uri {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, fileName(s))
        f.writeText(fileText(s, raw))
        return FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    }

    /** Abre Quick Share directo si el celular lo tiene; si no, el menú de compartir. */
    fun send(ctx: Context, s: Song, raw: String, quickShare: Boolean) {
        val uri = shareFile(ctx, s, raw)
        val base = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "Letra de ${s.title}").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (quickShare) {
            val targets = listOf(
                ComponentName("com.google.android.gms", "com.google.android.gms.nearby.sharing.ShareSheetActivity"),
                ComponentName("com.samsung.android.app.sharelive", "com.samsung.android.app.sharelive.presentation.main.MainActivity"),
            )
            for (c in targets) {
                val i = Intent(base).setComponent(c)
                if (runCatching { ctx.startActivity(i) }.isSuccess) return
            }
        }
        ctx.startActivity(Intent.createChooser(base, "Enviar letra").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ---------- código QR ----------

    /** Letra comprimida y partida en códigos "ML1:i/n:datos" (casi siempre cabe en uno). */
    fun qrChunks(s: Song, raw: String): List<String> {
        val bytes = fileText(s, raw).toByteArray()
        val d = Deflater(9, true).apply { setInput(bytes); finish() }
        val out = ByteArrayOutputStream(); val buf = ByteArray(4096)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        val data = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        val n = (data.length + CHUNK - 1) / CHUNK
        return List(n) { i -> "ML1:${i + 1}/$n:" + data.substring(i * CHUNK, minOf(data.length, (i + 1) * CHUNK)) }
    }

    /** "ML1:2/3:..." → (2, 3, datos) */
    fun parseChunk(t: String): Triple<Int, Int, String>? {
        val m = Regex("""^ML1:(\d+)/(\d+):(.*)$""", RegexOption.DOT_MATCHES_ALL).find(t.trim()) ?: return null
        return Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3])
    }

    fun qrDecode(parts: Map<Int, String>): String? = runCatching {
        val data = Base64.decode(parts.toSortedMap().values.joinToString(""), Base64.NO_WRAP)
        val inf = Inflater(true).apply { setInput(data) }
        val out = ByteArrayOutputStream(); val buf = ByteArray(4096)
        while (!inf.finished()) { val k = inf.inflate(buf); if (k == 0 && (inf.needsInput() || inf.needsDictionary())) break; out.write(buf, 0, k) }
        inf.end()
        out.toByteArray().decodeToString()
    }.getOrNull()

    /** Comprime un texto a Base64 (para códigos QR) y lo recupera. */
    fun pack(text: String): String {
        val d = Deflater(9, true).apply { setInput(text.toByteArray()); finish() }
        val out = ByteArrayOutputStream(); val buf = ByteArray(4096)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
    fun unpack(b64: String): String? = qrDecode(mapOf(1 to b64))

    fun qrBitmap(content: String, size: Int = 720): Bitmap {
        val m = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L, EncodeHintType.MARGIN to 1))
        val px = IntArray(size * size) { if (m[it % size, it / size]) Color.BLACK else Color.WHITE }
        return Bitmap.createBitmap(px, size, size, Bitmap.Config.RGB_565)
    }
}

/** Fondos propios: uno general y uno por canción (filesDir/bg). */
object BgImages {
    fun file(ctx: Context, id: Long?) = File(ctx.filesDir, "bg/" + (id?.toString() ?: "global") + ".jpg")
    fun has(ctx: Context, id: Long?) = file(ctx, id).exists()

    fun save(ctx: Context, id: Long?, uri: Uri): Boolean = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > 1400) sample *= 2
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return false
        val f = file(ctx, id); f.parentFile?.mkdirs()
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 86, it) }
        true
    }.getOrDefault(false)

    fun load(ctx: Context, id: Long?): Bitmap? = file(ctx, id).takeIf { it.exists() }?.let { runCatching { BitmapFactory.decodeFile(it.path) }.getOrNull() }
    fun remove(ctx: Context, id: Long?) { file(ctx, id).delete() }
}
