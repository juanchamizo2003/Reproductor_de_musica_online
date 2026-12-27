package com.jdct.reproductor.ui

import com.jdct.reproductor.tvSeek

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.Song
import com.jdct.reproductor.data.Waveform
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

/** Dibuja la onda: lo que ya sonó con color, lo que falta en gris, y una rayita donde vas. */
/** Indicador de dónde vas: «line» = rayita, «dot» = punto, «none» = nada. */
fun DrawScope.drawHead(head: String, px: Float, fg: Color) {
    val w = size.width; val h = size.height
    when (head) {
        "none" -> Unit
        "dot" -> drawCircle(fg, 6.dp.toPx(), Offset(px.coerceIn(6.dp.toPx(), w - 6.dp.toPx()), h / 2))
        else -> drawRoundRect(fg, Offset((px - 1.dp.toPx()).coerceIn(0f, w - 2.dp.toPx()), 3.dp.toPx()), Size(2.dp.toPx(), h - 6.dp.toPx()), CornerRadius(1.dp.toPx()))
    }
}

fun DrawScope.drawWave(peaks: FloatArray, frac: Float, style: String, c1: Color, c2: Color, line: Color, fg: Color, phase: Float, playing: Boolean, head: String = "line") {
    val w = size.width
    val h = size.height
    val px = frac.coerceIn(0f, 1f) * w
    val mid = h / 2
    val brush = Brush.horizontalGradient(listOf(c1, c2), 0f, w)
    if (style == "simple") {
        drawRoundRect(line, Offset(0f, mid - 2.dp.toPx()), Size(w, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
        drawRoundRect(c1, Offset(0f, mid - 2.dp.toPx()), Size(max(4.dp.toPx(), px), 4.dp.toPx()), CornerRadius(2.dp.toPx()))
        drawCircle(fg, 7.dp.toPx(), Offset(px.coerceIn(7.dp.toPx(), w - 7.dp.toPx()), mid))
        return
    }
    val n = peaks.size
    val gap = w / n
    val bw = max(2.dp.toPx(), gap * 0.56f)
    for (i in 0 until n) {
        val x = i * gap + (gap - bw) / 2
        var p = peaks[i]
        if (style == "futur" && playing) {
            val d = abs(x - px) / w
            p *= 1f + 0.45f * max(0f, 1f - d * 7f) * abs(sin(phase + i * 0.9f))
        }
        val bh = (p * (h - 6.dp.toPx())).coerceIn(3.dp.toPx(), h - 4.dp.toPx())
        // el color corre de forma continua (también dentro de cada barra), no barra por barra
        if (x >= px) { drawRoundRect(line, Offset(x, mid - bh / 2), Size(bw, bh), CornerRadius(bw / 2)); continue }
        if (x + bw > px) drawRoundRect(line, Offset(x, mid - bh / 2), Size(bw, bh), CornerRadius(bw / 2))
        clipRect(right = px) {
            if (style == "futur") drawRoundRect(brush, Offset(x - 2.dp.toPx(), mid - bh / 2 - 2.dp.toPx()), Size(bw + 4.dp.toPx(), bh + 4.dp.toPx()), CornerRadius(bw), alpha = 0.3f)
            drawRoundRect(brush, Offset(x, mid - bh / 2), Size(bw, bh), CornerRadius(bw / 2))
        }
    }
    drawHead(head, px, fg)
}

/**
 * Tipos nuevos de barra. Todo se dibuja dos veces: en gris y, recortado hasta donde vas, con color;
 * así el color corre de forma continua.
 */
fun DrawScope.drawBarKind(kind: String, peaks: FloatArray, frac: Float, c1: Color, c2: Color, line: Color, fg: Color, head: String) {
    val w = size.width; val h = size.height; val mid = h / 2
    val px = frac.coerceIn(0f, 1f) * w
    val brush = Brush.horizontalGradient(listOf(c1, c2), 0f, w)
    val gray = androidx.compose.ui.graphics.SolidColor(line)
    val n = peaks.size
    val gap = w / n
    fun shape(b: Brush, glow: Boolean) {
        when (kind) {
            "mirror" -> {
                val base = h * 0.64f
                val bw = max(2.dp.toPx(), gap * 0.56f)
                for (i in 0 until n) {
                    val x = i * gap + (gap - bw) / 2
                    val bh = (peaks[i] * (base - 3.dp.toPx())).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(b, Offset(x, base - bh), Size(bw, bh), CornerRadius(bw / 2))
                    drawRoundRect(b, Offset(x, base + 2.dp.toPx()), Size(bw, bh * 0.45f), CornerRadius(bw / 2), alpha = 0.35f)
                }
            }
            "dots" -> {
                val r = 1.8.dp.toPx(); val step = 5.dp.toPx()
                for (i in 0 until n) {
                    val x = i * gap + gap / 2
                    val k = (peaks[i] * (h / step / 2 - 1)).toInt().coerceAtLeast(0)
                    for (j in -k..k) drawCircle(b, r, Offset(x, mid + j * step))
                }
            }
            "blocks" -> {
                val bw = max(3.dp.toPx(), gap * 0.7f); val seg = 4.dp.toPx(); val sg = 2.dp.toPx()
                val bottom = h - 4.dp.toPx()
                for (i in 0 until n) {
                    val x = i * gap + (gap - bw) / 2
                    val k = (peaks[i] * ((h - 8.dp.toPx()) / (seg + sg))).toInt().coerceAtLeast(1)
                    for (j in 0 until k) drawRect(b, Offset(x, bottom - (j + 1) * (seg + sg) + sg), Size(bw, seg))
                }
            }
            "hill" -> {
                val path = androidx.compose.ui.graphics.Path()
                val amp = h / 2 - 3.dp.toPx()
                path.moveTo(0f, mid)
                for (i in 0 until n) { val x = i * gap + gap / 2; path.lineTo(x, mid - peaks[i] * amp) }
                path.lineTo(w, mid)
                for (i in n - 1 downTo 0) { val x = i * gap + gap / 2; path.lineTo(x, mid + peaks[i] * amp * 0.75f) }
                path.close()
                drawPath(path, b, alpha = if (glow) 1f else 0.9f)
            }
            "thick" -> {
                val th = 12.dp.toPx()
                drawRoundRect(b, Offset(0f, mid - th / 2), Size(w, th), CornerRadius(th / 2))
            }
            "neon" -> {
                if (glow) drawRoundRect(b, Offset(0f, mid - 5.dp.toPx()), Size(w, 10.dp.toPx()), CornerRadius(5.dp.toPx()), alpha = 0.22f)
                drawRoundRect(b, Offset(0f, mid - 1.5.dp.toPx()), Size(w, 3.dp.toPx()), CornerRadius(1.5.dp.toPx()))
            }
        }
    }
    shape(gray, false)
    clipRect(right = px) { shape(brush, true) }
    when (kind) {
        "thick" -> if (head != "none") drawCircle(fg, 9.dp.toPx(), Offset(px.coerceIn(9.dp.toPx(), w - 9.dp.toPx()), mid))
        "neon" -> if (head != "none") { drawCircle(c2, 9.dp.toPx(), Offset(px.coerceIn(9.dp.toPx(), w - 9.dp.toPx()), mid), alpha = 0.35f)
            drawCircle(fg, 5.dp.toPx(), Offset(px.coerceIn(9.dp.toPx(), w - 9.dp.toPx()), mid)) }
        else -> drawHead(head, px, fg)
    }
}

/** Barra de tiempo con las ondas de la canción. Tocar o arrastrar salta a esa parte. */
@Composable
fun WaveSeek(vm: MainVM, s: Song, style: String, c1: Color, c2: Color, modifier: Modifier = Modifier, bar: String = "wave", fx: FxEngine? = null, times: Boolean = true, head: String = "line", anim: String = "none") {
    val ctx = LocalContext.current
    val peaks by produceState(Waveform.pseudo(s.id), s.id) { Waveform.load(ctx, s)?.let { value = it } }
    var drag by remember { mutableStateOf<Float?>(null) }
    // la onda y la posición se leen al dibujar (no se rearma la pantalla en cada cuadro)
    val phase = if (style == "futur") {
        val t = rememberInfiniteTransition(label = "onda")
        t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "fase")
    } else null
    // movimiento propio de la barra: solo corre mientras suena (en pausa queda quieta y no gasta batería)
    val moving = anim != "none" && vm.isPlaying
    val mov = if (moving) {
        val t = rememberInfiniteTransition(label = "barra")
        t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(when (anim) { "breathe" -> 2600; "shine" -> 1900; "flow" -> 1600; else -> 1200 }, easing = LinearEasing), RepeatMode.Restart), label = "mov")
    } else null
    val live = rememberLivePos(vm)
    val dur = vm.durMs.coerceAtLeast(1)
    val line = P.line
    val fg = P.fg
    val online = com.jdct.reproductor.data.Online.isOnline(s.id)
    // televisor: el control llega a la barra y ◀ ▶ mueven 10 segundos
    Column(modifier.padding(top = 14.dp).tvSeek { d -> vm.seek((vm.posMs + d * 10_000L).coerceIn(0L, vm.durMs.coerceAtLeast(0L))) }) {
        Canvas(
            Modifier.fillMaxWidth().height(56.dp)
                .pointerInput(dur) { detectTapGestures { o -> vm.seek(((o.x / size.width).coerceIn(0f, 1f) * dur).toLong()) } }
                .pointerInput(dur) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                        onHorizontalDrag = { c, _ -> c.consume(); drag = (c.position.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { drag?.let { vm.seek((it * dur).toLong()) }; drag = null },
                        onDragCancel = { drag = null },
                    )
                },
        ) {
            val frac = drag ?: (live.value.toFloat() / dur)
            val phase = phase?.value ?: 0f
            val t = mov?.value ?: 0f
            // al ritmo: con el analizador de Futurista usa el golpe real; en los otros estilos, un pulso suave
            val hit = if (anim == "beat" && moving) (fx?.let { it.tick; it.beat } ?: (0.5f + 0.5f * sin(t * 2f))) else 0f
            val n = peaks.size
            val pk = if (!moving) peaks else when (anim) {
                "flow" -> FloatArray(n) { i -> peaks[i] * (0.62f + 0.38f * sin(t * 2f - i * 0.42f)) }
                "dance" -> FloatArray(n) { i -> peaks[i] * (0.4f + 0.6f * abs(sin(t * 1.5f + i * 1.7f))) }
                "beat" -> FloatArray(n) { i -> (peaks[i] * (0.72f + 0.5f * hit)).coerceAtMost(1f) }
                else -> peaks
            }
            val sy = when { !moving -> 1f; anim == "breathe" -> 0.8f + 0.2f * (0.5f + 0.5f * sin(t)); anim == "beat" -> 0.9f + 0.18f * hit; else -> 1f }
            val shine = moving && anim == "shine"
            if (shine) drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height), androidx.compose.ui.graphics.Paint())
            fun DrawScope.paint(f: Float, a: Color, b: Color, hd: String) = when (bar) {
                "line" -> { fx?.tick; drawSpecOrLine(bar, fx, f, a, b, line, fg, hd) }
                "spec" -> if (style == "futur") { fx?.tick; drawSpecOrLine(bar, fx, f, a, b, line, fg, hd) } else drawWave(pk, f, style, a, b, line, fg, phase, vm.isPlaying, hd)
                "wave" -> drawWave(pk, f, style, a, b, line, fg, phase, vm.isPlaying, hd)
                else -> drawBarKind(bar, pk, f, a, b, line, fg, hd)
            }
            scale(1f, sy) {
                // en línea: lo que ya está cargado se ve más claro por delante (como en los videos)
                val buf = if (online && drag == null) (vm.bufMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
                paint(frac, c1, c2, head)
                // encima de la parte gris, sin tapar el indicador de dónde va
                val from = frac.coerceIn(0f, 1f) * size.width + (if (head == "none") 0f else 3.dp.toPx())
                if (buf * size.width > from) clipRect(left = from, right = buf * size.width) { paint(1f, fg.copy(alpha = 0.38f), fg.copy(alpha = 0.38f), "none") }
            }
            if (shine) {
                // una luz que recorre lo que ya sonó (solo se pinta encima de la barra, no en el espacio vacío)
                val w = size.width
                val x0 = (t / 6.2832f) * (w + 160.dp.toPx()) - 80.dp.toPx()
                clipRect(right = frac.coerceIn(0f, 1f) * w) {
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent), x0 - 50.dp.toPx(), x0 + 50.dp.toPx()),
                        blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop)
                }
                drawContext.canvas.restore()
            }
        }
        if (times) Row(Modifier.fillMaxWidth()) {
            Text(fmtTime(drag?.let { (it * dur).toLong() } ?: vm.posMs), color = P.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(fmtTime(vm.durMs), color = P.muted, fontSize = 12.sp)
        }
    }
}
