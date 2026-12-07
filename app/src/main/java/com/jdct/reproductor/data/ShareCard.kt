package com.jdct.reproductor.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File

/** Imagen para compartir la canción (estados de WhatsApp, historias): portada, título, artista y una línea de la letra. */
object ShareCard {
    fun share(ctx: Context, s: Song, lyric: String?) {
        val w = 1080; val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val art = ArtLoader.load(ctx, s.id, 720)?.let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
        val cols = art?.let { CoverColors.fromBitmap(it) }
        val c1 = cols?.get(0) ?: 0xFFFF5C8A.toInt()
        val c2 = cols?.get(1) ?: 0xFFFFB15C.toInt()
        // fondo: degradado con los colores de la portada
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), CoverColors.dark(c1), 0xFF0B0A0F.toInt(), Shader.TileMode.CLAMP) })
        c.drawCircle(w * 0.85f, h * 0.12f, 420f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c2; alpha = 40 })
        // portada redondeada
        val side = 760f; val left = (w - side) / 2f; val top = 300f
        val rect = RectF(left, top, left + side, top + side)
        val clip = Path().apply { addRoundRect(rect, 48f, 48f, Path.Direction.CW) }
        c.drawRoundRect(RectF(rect.left, rect.top + 30f, rect.right, rect.bottom + 30f), 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x66000000 })
        c.save(); c.clipPath(clip)
        if (art != null) {
            val sq = minOf(art.width, art.height)
            c.drawBitmap(art, android.graphics.Rect((art.width - sq) / 2, (art.height - sq) / 2, (art.width + sq) / 2, (art.height + sq) / 2), rect, Paint(Paint.FILTER_BITMAP_FLAG))
        } else {
            c.drawRect(rect, Paint().apply { shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, c1, c2, Shader.TileMode.CLAMP) })
            c.drawText(s.title.take(1).uppercase(), w / 2f, rect.centerY() + 90f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 260f; textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT_BOLD })
        }
        c.restore()
        // textos
        fun block(text: String, y: Float, size: Float, color: Int, bold: Boolean, maxLines: Int): Float {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; textSize = size; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }
            val lay = StaticLayout.Builder.obtain(text, 0, text.length, tp, w - 160).setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END).setLineSpacing(0f, 1.1f).build()
            c.save(); c.translate(80f, y); lay.draw(c); c.restore()
            return y + lay.height
        }
        var y = rect.bottom + 90f
        y = block(s.title, y, 68f, 0xFFFFFFFF.toInt(), true, 2) + 16f
        y = block(s.artist, y, 44f, 0xB3FFFFFF.toInt(), false, 1) + 70f
        if (!lyric.isNullOrBlank()) block("“$lyric”", y, 48f, c2, true, 3)
        block("Escuchando en Música", h - 150f, 34f, 0x80FFFFFF.toInt(), false, 1)
        // guardar y compartir
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "cancion.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, "${s.title} · ${s.artist}").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, "Compartir canción").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
