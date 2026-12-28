package com.jdct.reproductor.ui

import kotlinx.coroutines.launch
import androidx.compose.ui.focus.focusRequester
import com.jdct.reproductor.noFocusInside
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material.icons.rounded.FormatColorReset
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.key
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.SlowMotionVideo
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ScatterPlot
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.clipRect
import com.jdct.reproductor.data.Design
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.blur
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.mutableFloatStateOf
import com.jdct.reproductor.data.BgImages
import androidx.compose.foundation.layout.fillMaxHeight
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.CoverColors
import com.jdct.reproductor.data.LyricsRepo
import com.jdct.reproductor.data.Pfx
import com.jdct.reproductor.data.Song
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.Waveform
import com.jdct.reproductor.playback.Beat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

// ======================= estilos listos y colores =======================

data class PfxPreset(val key: String, val name: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val apply: (Pfx) -> Pfx)

/** Apaga todos los efectos al ritmo (los estilos listos parten de aquí). */
private fun Pfx.noFx() = copy(beat = false, rings = false, radial = false, particles = false, aura = false, cwave = false, burst = false, rays = false, orbits = false, glitch = false, reflect = false)

val PFX_PRESETS = listOf(
    PfxPreset("clasico", "Clásico", Icons.Rounded.MusicNote) { it.noFx().copy(shape = "square", glow = true, bgMode = "still", bar = "wave") },
    PfxPreset("vinilo", "Vinilo", Icons.Rounded.Album) { it.noFx().copy(shape = "vinyl", glow = true, beat = true, aura = true, bgMode = "slow", bar = "wave") },
    PfxPreset("fiesta", "Fiesta", Icons.Rounded.AutoAwesome) { it.noFx().copy(shape = "square", glow = true, beat = true, rings = true, radial = true, particles = true, burst = true, rays = true, glitch = true, bgMode = "still", bar = "spec") },
    PfxPreset("relajado", "Relajado", Icons.Rounded.Waves) { it.noFx().copy(shape = "round", glow = false, aura = true, orbits = true, cwave = true, bgMode = "waves", bar = "line") },
)
fun presetOf(p: Pfx) = PFX_PRESETS.firstOrNull { it.apply(p) == p }

val PFX_COLORS = linkedMapOf(
    "rosa" to (Color(0xFFFF5C8A) to Color(0xFFFFB15C)),
    "morado" to (Color(0xFFA66BFF) to Color(0xFFFF5CE1)),
    "azul" to (Color(0xFF3D9BFF) to Color(0xFF5CF2FF)),
    "verde" to (Color(0xFF2FD98B) to Color(0xFFC6F25C)),
    "fuego" to (Color(0xFFFF5A36) to Color(0xFFFFD23D)),
)

fun updatePfx(f: (Pfx) -> Pfx) = Store.updateSettings { it.copy(pfx = f(it.pfx)) }

fun Pfx.animated() = beat || rings || radial || particles || aura || cwave || orbits || rays || burst || glitch || shape == "vinyl" || bgMode != "still" || bar == "spec"

// ---------- texto del reproductor ----------
fun pfxFont(p: Pfx): androidx.compose.ui.text.font.FontFamily = when (p.font) {
    "clasica" -> androidx.compose.ui.text.font.FontFamily.Serif
    "condensada" -> androidx.compose.ui.text.font.FontFamily(androidx.compose.ui.text.font.Typeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)))
    "manuscrita" -> androidx.compose.ui.text.font.FontFamily.Cursive
    else -> androidx.compose.ui.text.font.FontFamily.Default
}
fun pfxTitleSp(p: Pfx) = when (p.titleSize) { "s" -> 18f; "l" -> 27f; else -> 22f }
fun pfxLyrSp(p: Pfx) = (when (p.lyrSz) { "s" -> 13f; "l" -> 18f; else -> 15.5f }) * (if (com.jdct.reproductor.Tv.isOn) 1.45f else 1f)   // en el televisor se lee de lejos

/** Estilo de texto con pincel (karaoke) o con color normal. */
fun karaStyle(brush: Brush?, color: Color, weight: FontWeight, size: androidx.compose.ui.unit.TextUnit,
              line: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
              family: androidx.compose.ui.text.font.FontFamily? = null, shadow: Boolean = false): androidx.compose.ui.text.TextStyle {
    val sh = if (shadow) androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 2f), 8f) else null
    return if (brush != null) androidx.compose.ui.text.TextStyle(brush = brush, fontWeight = weight, fontSize = size, lineHeight = line, fontFamily = family, shadow = sh)
    else androidx.compose.ui.text.TextStyle(color = color, fontWeight = weight, fontSize = size, lineHeight = line, fontFamily = family, shadow = sh)
}

/**
 * Karaoke por letras: se pinta en el orden en que se lee. Si la línea no cabe y pasa al renglón de abajo,
 * primero se llena el de arriba y después el de abajo (antes se pintaban los dos a la vez).
 */
fun karaText(text: String, f: Float, on: Color, off: Color): androidx.compose.ui.text.AnnotatedString {
    val n = (text.length * f.coerceIn(0f, 1f)).toInt().coerceIn(0, text.length)
    return androidx.compose.ui.text.buildAnnotatedString {
        pushStyle(androidx.compose.ui.text.SpanStyle(color = on)); append(text.substring(0, n)); pop()
        pushStyle(androidx.compose.ui.text.SpanStyle(color = off)); append(text.substring(n)); pop()
    }
}

/** Karaoke: la línea se pinta de izquierda a derecha según avanza. */
fun karaBrush(f: Float, on: Color, off: Color): Brush {
    val k = f.coerceIn(0f, 1f)
    return Brush.horizontalGradient(0f to on, k to on, k to off, 1f to off)
}
fun karaProgress(lines: List<com.jdct.reproductor.data.LrcLine>, i: Int, pos: Long): Float {
    val a = lines.getOrNull(i)?.ms ?: return 0f
    val b = lines.getOrNull(i + 1)?.ms ?: (a + 4000)
    return ((pos - a).toFloat() / max(600L, b - a)).coerceIn(0f, 1f)
}

/**
 * Posición «en vivo»: avanza en cada cuadro de la pantalla (la del reproductor llega cada 250 ms y por eso
 * la barra iba a saltos). Se lee solo al dibujar, así no se vuelve a armar la pantalla en cada cuadro.
 */
@Composable
fun rememberLivePos(vm: MainVM): androidx.compose.runtime.State<Long> {
    val st = remember { mutableLongStateOf(vm.posMs) }
    LaunchedEffect(vm) {
        var base = Long.MIN_VALUE; var at = 0L
        while (true) {
            if (!vm.isPlaying) { st.longValue = vm.posMs; base = Long.MIN_VALUE; kotlinx.coroutines.delay(50); continue }
            withFrameNanos { t ->
                val p = vm.posMs
                if (p != base) { base = p; at = t }
                val est = base + ((t - at) / 1_000_000.0 * vm.liveSpeed()).toLong().coerceIn(0L, 800L)
                val cur = st.longValue
                // pequeños desfases no la hacen retroceder (un salto de verdad sí)
                st.longValue = if (est < cur && cur - est < 350) cur else est
            }
        }
    }
    return st
}

/** Posición que avanza cada cuadro (la del reproductor llega cada 250 ms): para el karaoke fluido. */
@Composable
fun smoothPos(vm: MainVM, on: Boolean): Long {
    val base = vm.posMs
    val at = remember(base) { System.nanoTime() }
    var now by remember { mutableLongStateOf(System.nanoTime()) }
    val run = on && vm.isPlaying
    LaunchedEffect(run) { if (run) while (true) withFrameNanos { now = System.nanoTime() } }
    return if (run) base + ((now - at) / 1_000_000L).coerceIn(0L, 400L) else base
}

/** Reflejo de la portada debajo, que se desvanece. */
fun Modifier.reflection(on: Boolean): Modifier = if (!on) this else this.drawWithContent {
    drawContent()
    val h = size.height
    val gap = 6.dp.toPx()
    val rh = min(h * 0.3f, 60.dp.toPx())
    val top = h + gap
    val rect = androidx.compose.ui.geometry.Rect(0f, top, size.width, top + rh)
    drawContext.canvas.saveLayer(rect, androidx.compose.ui.graphics.Paint())
    // el recorte termina un poco antes del borde de la capa (si no, la última fila quedaba como una raya)
    clipRect(rect.left, rect.top, rect.right, rect.bottom - 3.dp.toPx()) {
        scale(1f, -1f, pivot = Offset(size.width / 2, h + gap / 2)) { this@drawWithContent.drawContent() }
    }
    // se desvanece del todo antes del final (antes quedaba una raya dura abajo)
    drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.32f), 0.7f to Color.Transparent, 1f to Color.Transparent, startY = top, endY = top + rh),
        rect.topLeft, rect.size, blendMode = androidx.compose.ui.graphics.BlendMode.DstIn)
    drawContext.canvas.restore()
}

/** Colores del reproductor: los de la portada o uno fijo elegido por el usuario. */
@Composable
fun rememberPfxColors(s: Song, p: Pfx): Pair<Color, Color> {
    val ctx = LocalContext.current
    val artVer by Store.artVersion.collectAsState()
    val dyn by produceState<IntArray?>(null, s.id, artVer, p.color) {
        value = if (p.color == "auto") withContext(Dispatchers.IO) { CoverColors.of(ctx, s.id) } else null
    }
    val pair = PFX_COLORS[p.color] ?: (if (p.color.startsWith("#")) hexPair(p.color) else null)
        ?: ((dyn?.let { Color(it[0]) } ?: P.rose) to (dyn?.let { Color(it[1]) } ?: P.amber))
    // tema claro: los colores vivos de la portada (celeste, amarillo…) se pierden sobre el fondo claro; se oscurecen lo justo
    val bg = P.bg
    return if (bg.luminance() > 0.5f) readable(pair.first, bg) to readable(pair.second, bg) else pair
}

/** ¿La forma no tiene entrantes? (solo esas pueden llevar la sombra de Android) */
fun playShapeConvex(k: String) = k != "flower" && k != "star"
private val PLAY_SHAPE_CACHE = java.util.concurrent.ConcurrentHashMap<String, Shape>()
/** Forma del botón de play (se crea una sola vez). */
fun playShape(k: String): Shape = PLAY_SHAPE_CACHE.getOrPut(k) { makePlayShape(k) }
private fun makePlayShape(k: String): Shape = when (k) {
    "square" -> RoundedCornerShape(30)
    "soft" -> RoundedCornerShape(44)
    "leaf" -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 14, bottomEndPercent = 50, bottomStartPercent = 14)
    "shield" -> RoundedCornerShape(topStartPercent = 24, topEndPercent = 24, bottomEndPercent = 50, bottomStartPercent = 50)
    "hexagon" -> polyShape(6, 30f)
    "octagon" -> polyShape(8, 22.5f)
    "diamond" -> polyShape(4, 0f, 0.62f)
    "flower" -> curveShape { a -> 0.88f + 0.12f * kotlin.math.cos(8 * a) }
    "star" -> curveShape { a -> 0.8f + 0.2f * kotlin.math.cos(5 * (a + 1.5708f)) }
    else -> CircleShape
}
/** Polígono de [n] lados con las puntas un poco redondeadas. */
private fun polyShape(n: Int, rotDeg: Float, round: Float = 0.5f): Shape = androidx.compose.foundation.shape.GenericShape { sz, _ ->
    val r = minOf(sz.width, sz.height) / 2; val cx = sz.width / 2; val cy = sz.height / 2
    val pts = List(n) { i -> val a = Math.toRadians((rotDeg + i * 360.0 / n) - 90.0); Offset(cx + r * kotlin.math.cos(a).toFloat(), cy + r * kotlin.math.sin(a).toFloat()) }
    fun mid(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    val k = round * 0.5f
    moveTo(mid(pts[0], pts[1], k).x, mid(pts[0], pts[1], k).y)
    for (i in 0 until n) {
        val p1 = pts[(i + 1) % n]; val p2 = pts[(i + 2) % n]
        val a = mid(pts[i], p1, 1f - k); val b = mid(p1, p2, k)
        lineTo(a.x, a.y); quadraticBezierTo(p1.x, p1.y, b.x, b.y)
    }
    close()
}
/** Forma con borde ondulado: [r] da el radio (0–1) según el ángulo. */
private fun curveShape(r: (Float) -> Float): Shape = androidx.compose.foundation.shape.GenericShape { sz, _ ->
    val R = minOf(sz.width, sz.height) / 2; val cx = sz.width / 2; val cy = sz.height / 2
    for (i in 0..96) {
        val a = i / 96f * 6.2832f
        val x = cx + R * r(a) * kotlin.math.cos(a); val y = cy + R * r(a) * kotlin.math.sin(a)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

fun coverShape(p: Pfx, radius: Dp = 22.dp): Shape = when (p.shape) {
    "square" -> RoundedCornerShape(radius)
    "round", "vinyl" -> CircleShape
    "arch" -> RoundedCornerShape(topStartPercent = 50, topEndPercent = 50, bottomEndPercent = 8, bottomStartPercent = 8)
    else -> playShape(p.shape)   // suave, hoja, hexágono, octágono, rombo, flor
}
/** ¿La portada es redonda? (para que los efectos la rodeen bien) */
fun Pfx.roundCover() = shape == "round" || shape == "vinyl" || shape == "flower"
/** La sombra de Android se congela con figuras con entrantes (la flor): ahí va un brillo */
fun Pfx.coverShadowOk() = shape != "flower"

// ======================= motor de efectos =======================

class Particle(var x: Float, var y: Float, val vy: Float, val r: Float, val c2: Boolean, val ph: Float)
/** Chispa de «Explosión»: sale del borde de la portada en la dirección [a]; [d] y [sp] en dp. */
class Spark(val a: Float, var d: Float, var sp: Float, var age: Float, val c2: Boolean, val r: Float)

/** Estado de los efectos. Solo cambia [tick] cada cuadro: así se redibuja sin recomponer la pantalla. */
class FxEngine {
    var tick by mutableLongStateOf(0L)
    val bands = FloatArray(Beat.N)
    var beat = 0f
    private var avg = 0f
    private var lastHit = 0L
    var ang = 0f
    var tMs = 0L
    val rings = ArrayList<Long>()
    val parts = ArrayList<Particle>()
    val sparks = ArrayList<Spark>()
    var orb = 0f
    var glitchUntil = 0L
    /** Intensidad según el volumen (0,15 a 1) y su objetivo */
    var volK = 1f
    var volT = 1f
    private var raw = 0f
    /** Bandas que se dibujan (ya con el volumen aplicado) */
    val lv = FloatArray(Beat.N)
    var w = 0f
    var h = 0f
    /** Ahorro de batería: menos chispas */
    var lite = false
    /** Nada se mueve (en pausa y todo ya se apagó): no hace falta dibujar cada cuadro */
    fun idle(playing: Boolean, sim: Boolean): Boolean =
        !playing && !sim && parts.isEmpty() && sparks.isEmpty() && rings.isEmpty() && raw < 0.01f && bands.all { it < 0.01f }

    fun step(nanos: Long, dt: Float, playing: Boolean, sim: Boolean, p: Pfx) {
        tMs = nanos / 1_000_000
        val live = playing || sim
        var e = if (playing) Beat.sample(bands) else -1f
        if (e < 0f) {
            if (live) {
                // sin datos (o vista previa en pausa): ritmo de muestra a 118 BPM
                val ph = ((tMs / 1000.0 * 118 / 60) % 1).toFloat()
                val kick = (1 - ph).pow(5)
                e = kick * 0.85f + 0.1f
                for (i in bands.indices) {
                    val tg = min(1f, kick * (1 - i / 48f) * 0.85f + 0.3f * abs(sin(tMs / (230f + i * 17) + i * 1.7f)) * (1 - i / 96f))
                    bands[i] += (tg - bands[i]) * 0.3f
                }
            } else {
                for (i in bands.indices) bands[i] *= 0.9f
                e = 0f
            }
        }
        avg = avg * 0.96f + e * 0.04f
        val tg = ((e - avg * 0.92f) / (avg * 0.5f + 0.04f)).coerceIn(0f, 1f)
        // según el volumen: más volumen, más movimiento (se acerca suave al valor nuevo)
        volK += (volT - volK) * 0.08f
        raw = if (tg > raw) raw + (tg - raw) * 0.55f else raw * 0.9f
        beat = raw * volK
        val hit = live && tg > 0.6f && tMs - lastHit > 260 && volK > 0.2f
        if (hit) lastHit = tMs
        if (hit && p.rings) rings.add(tMs)
        if (hit && p.glitch) glitchUntil = tMs + 150
        if (p.orbits) orb += dt * ((if (live) 0.7f else 0.25f) + beat * 3f)
        if (p.burst) {
            if (hit) repeat(18) { sparks.add(Spark(Random.nextFloat() * 6.2832f, 0f, 140f + Random.nextFloat() * 180f, 0f, Random.nextBoolean(), 1.5f + Random.nextFloat() * 2f)) }
            val damp = 0.97f.pow(dt * 60f)
            for (q in sparks) { q.age += dt; q.d += q.sp * dt; q.sp *= damp }
            sparks.removeAll { it.age >= 0.9f }
        } else sparks.clear()
        rings.removeAll { tMs - it > 1150 }
        if (p.shape == "vinyl" && live) ang = (ang + dt * 120f) % 360f
        if (p.particles && w > 0) {
            if (live && parts.size < (if (lite) 35 else 80) && Random.nextFloat() < (if (lite) 0.18f else 0.35f) + beat * 1.2f)
                parts.add(Particle(Random.nextFloat() * w, h + 8, (18 + Random.nextFloat() * 36) * (h / 700f + 0.3f), 0.8f + Random.nextFloat() * 2.2f, Random.nextBoolean(), Random.nextFloat() * 6.3f))
            for (q in parts) { q.y -= q.vy * (1 + beat * 3.5f) * dt; q.x += sin(tMs / 900f + q.ph) * 0.35f }
            parts.removeAll { it.y < -10 }
        } else parts.clear()
        for (i in bands.indices) lv[i] = bands[i] * volK
        tick++
    }
}

/** Corre el motor cada cuadro mientras [active]; [sim] = mostrar ritmo aunque no suene nada (vista previa). */
@Composable
fun rememberFx(active: Boolean, playing: Boolean, sim: Boolean, p: Pfx): FxEngine {
    val fx = remember { FxEngine() }
    val pl by rememberUpdatedState(playing)
    val pp by rememberUpdatedState(p)
    val sm by rememberUpdatedState(sim)
    DisposableEffect(active) {
        if (active) Beat.users.incrementAndGet()
        onDispose { if (active) Beat.users.decrementAndGet() }
    }
    val am = LocalContext.current.getSystemService(android.media.AudioManager::class.java)
    val pm = LocalContext.current.getSystemService(android.os.PowerManager::class.java)
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        var last = 0L
        var lastVol = 0L
        var odd = false
        while (true) {
            // en pausa, cuando ya se apagó todo: se revisa 4 veces por segundo en vez de 60 (antes dibujaba sin parar)
            if (fx.idle(pl, sm)) { kotlinx.coroutines.delay(250); last = 0L; continue }
            withFrameNanos { n ->
                if (n - lastVol > 400_000_000L) {
                    lastVol = n
                    fx.lite = pm?.isPowerSaveMode == true
                    fx.volT = if (pp.volFx && !sm && am != null) {
                        val mx = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        0.15f + 0.85f * am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) / mx.toFloat()
                    } else 1f
                }
                // ahorro de batería: la mitad de los cuadros (30 por segundo)
                odd = !odd
                if (fx.lite && odd && last != 0L) return@withFrameNanos
                val dt = if (last == 0L) 0f else ((n - last) / 1e9f).coerceAtMost(0.08f)
                last = n
                fx.step(n, dt, pl, sm, pp)
            }
        }
    }
    return fx
}

/** Anillos, barras alrededor de la portada y chispas. [center]/[cover] en coordenadas de este lienzo. */
/** Forma con la que se dibujan los efectos (la misma de la portada). */
private fun fxShape(p: Pfx, cornerPx: Float): Shape = if (p.shape == "square") RoundedCornerShape(cornerPx) else coverShape(p)

/**
 * Puntos del borde de la portada y su dirección hacia afuera (para una portada de 1000 px, centrada en 0,0).
 * Se calcula una vez por forma: los efectos siguen el contorno real (hoja, hexágono, flor…), no un círculo.
 */
private val PERIM = java.util.concurrent.ConcurrentHashMap<String, Pair<FloatArray, FloatArray>>()
private fun DrawScope.perimeter(p: Pfx, m: Int): Pair<FloatArray, FloatArray> = PERIM.getOrPut("${p.shape}:$m") {
    val sz = 1000f
    val shape = if (p.shape == "square") RoundedCornerShape(8) else coverShape(p)
    val path = androidx.compose.ui.graphics.Path().apply { addOutline(shape.createOutline(Size(sz, sz), layoutDirection, this@perimeter)) }
    val pm = android.graphics.PathMeasure(path.asAndroidPath(), true)
    val len = pm.length.coerceAtLeast(1f)
    val pos = FloatArray(m * 2); val nor = FloatArray(m * 2)
    val pp = FloatArray(2); val tg = FloatArray(2)
    // se empieza arriba al centro (como antes) para que el espectro quede simétrico
    var start = 0f; var best = Float.MAX_VALUE
    for (i in 0 until 200) { val d = len * i / 200f; pm.getPosTan(d, pp, tg); val dd = kotlin.math.abs(pp[0] - sz / 2) + pp[1]; if (dd < best) { best = dd; start = d } }
    for (i in 0 until m) {
        pm.getPosTan((start + len * i / m) % len, pp, tg)
        val x = pp[0] - sz / 2; val y = pp[1] - sz / 2
        var nx = tg[1]; var ny = -tg[0]
        if (nx * x + ny * y < 0) { nx = -nx; ny = -ny }
        pos[i * 2] = x; pos[i * 2 + 1] = y; nor[i * 2] = nx; nor[i * 2 + 1] = ny
    }
    pos to nor
}

fun DrawScope.drawFxLayer(fx: FxEngine, p: Pfx, c1: Color, c2: Color, center: Offset?, cover: Float, corner: Float) {
    fx.w = size.width; fx.h = size.height
    for (q in fx.parts) {
        val a = (q.y / size.height).coerceIn(0f, 1f) * 0.85f
        val col = if (q.c2) c2 else c1
        val r = q.r.dp.toPx() * 0.7f * (1 + fx.beat * 0.8f)
        drawCircle(col.copy(alpha = a * 0.3f), r * 2.4f, Offset(q.x, q.y))
        drawCircle(col.copy(alpha = a), r, Offset(q.x, q.y))
    }
    if (center == null || cover <= 0f) return
    val size0 = cover * (if (p.beat) 1 + fx.beat * 0.06f else 1f)
    val k = min(1f, size0 / 300.dp.toPx())
    val kk = max(0.6f, k)
    val tt = (fx.tMs % 1_000_000L).toFloat()
    // aura de luz detrás de la portada
    if (p.aura) {
        val rr = size0 * (0.66f + fx.beat * 0.24f)
        drawCircle(Brush.radialGradient(0f to c1, 0.38f to c1, 0.7f to c2, 1f to Color.Transparent, center = center, radius = rr), rr, center, alpha = min(1f, 0.32f + fx.beat * 0.45f))
    }
    // rayos de luz que giran despacio
    if (p.rays) {
        val n = 12
        val ll = max(size.width, size.height) * 0.75f
        val ray = androidx.compose.ui.graphics.Path().apply { moveTo(0f, 0f); lineTo(ll, -ll * 0.06f); lineTo(ll, ll * 0.06f); close() }
        val base = tt / 6000f * 57.29578f
        for (i in 0 until n) {
            rotate(base + i * 360f / n, center) {
                translate(center.x, center.y) {
                    drawPath(ray, Brush.linearGradient(listOf(if (i % 2 == 1) c1 else c2, Color.Transparent), Offset.Zero, Offset(ll, 0f)), alpha = min(1f, 0.06f + fx.beat * 0.3f))
                }
            }
        }
    }
    // glitch: copias de color corridas detrás de la portada en cada golpe
    if (p.glitch && fx.tMs < fx.glitchUntil) {
        val o = 5.dp.toPx()
        val ol = fxShape(p, corner).createOutline(Size(size0, size0), layoutDirection, this)
        for ((dx, col) in listOf(o to Color(0xD9FF005A), -o to Color(0xD900E1FF))) {
            translate(center.x - size0 / 2 + dx, center.y - size0 / 2) { drawOutline(ol, col) }
        }
    }
    // onda circular que se deforma con el sonido
    if (p.cwave) {
        val m = 140
        val (pos, nor) = perimeter(p, m)
        val sc = size0 / 1000f
        val gap = 10.dp.toPx() * kk
        val path = androidx.compose.ui.graphics.Path()
        for (i in 0..m) {
            val ii = i % m
            val j = if (i < m / 2) i else m - i
            val v = fx.lv[((j / (m / 2f)) * fx.lv.size * 0.8f).toInt().coerceIn(0, fx.lv.size - 1)]
            val r = gap + v * 30.dp.toPx() * kk * (1 + 0.25f * sin(tt / 260f + i * 0.45f))
            val x = center.x + pos[ii * 2] * sc + nor[ii * 2] * r; val y = center.y + pos[ii * 2 + 1] * sc + nor[ii * 2 + 1] * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, c1.copy(alpha = 0.22f), style = Stroke(8.dp.toPx() * kk))
        drawPath(path, c1.copy(alpha = 0.9f), style = Stroke(2.5.dp.toPx() * kk))
    }
    // órbitas: puntos que giran alrededor
    if (p.orbits) for (i in 0 until 3) {
        val rr = (if (!p.roundCover()) size0 / 2 * 1.5f else size0 / 2 * 1.2f) + i * 14.dp.toPx() * kk
        val a = fx.orb * (1 - i * 0.22f) + i * 2.1f
        for (j in 0 until 2) {
            val aa = a + j * PI.toFloat()
            val o = Offset(center.x + cos(aa) * rr, center.y + sin(aa) * rr * 0.9f)
            val col = if ((i + j) % 2 == 1) c2 else c1
            val dr = (2.6f + fx.beat * 2.2f).dp.toPx() * kk
            drawCircle(col.copy(alpha = 0.25f), dr * 2.6f, o); drawCircle(col, dr, o)
        }
    }
    // explosión: chispas disparadas desde el borde en cada golpe
    for (q in fx.sparks) {
        val a = max(0f, 1 - q.age / 0.9f)
        val dist = size0 / 2 + q.d.dp.toPx() * kk
        val o = Offset(center.x + cos(q.a) * dist, center.y + sin(q.a) * dist)
        val col = if (q.c2) c2 else c1
        val dr = q.r.dp.toPx() * kk
        drawCircle(col.copy(alpha = a * 0.3f), dr * 2.4f, o); drawCircle(col.copy(alpha = a), dr, o)
    }
    if (p.radial) {
        val m = 96
        val (pos, nor) = perimeter(p, m)
        val sc = size0 / 1000f
        val off = 7.dp.toPx() * k
        val sw = max(1.5f, 3.dp.toPx() * k)
        for (i in 0 until m) {
            val j = if (i < m / 2) i else m - 1 - i
            val v = fx.lv[(j / (m / 2f) * fx.lv.size * 0.85f).toInt().coerceIn(0, fx.lv.size - 1)]
            val len = (3 + v * 46).dp.toPx() * max(0.5f, k)
            val nx = nor[i * 2]; val ny = nor[i * 2 + 1]
            val x = center.x + pos[i * 2] * sc + nx * off; val y = center.y + pos[i * 2 + 1] * sc + ny * off
            val col = (if (i % 2 == 0) c2 else c1).copy(alpha = 0.55f + v * 0.45f)
            drawLine(col, Offset(x, y), Offset(x + nx * len, y + ny * len), sw, androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
    for (t0 in fx.rings) {
        val q = (fx.tMs - t0) / 1150f
        val sc = 1 + q * 0.45f
        val col = (if (q < 0.45f) c1 else c2)
        val half = size0 / 2 * sc
        val sw = (1 + 3.5f * (1 - q)).dp.toPx() * max(0.6f, k)
        for ((wMul, aMul) in listOf(3.2f to 0.18f, 1f to 0.9f)) {
            val st = Stroke(sw * wMul)
            val ol = fxShape(p, corner * sc).createOutline(Size(half * 2, half * 2), layoutDirection, this)
            translate(center.x - half, center.y - half) { drawOutline(ol, col.copy(alpha = (1 - q) * aMul), style = st) }
        }
    }
}

/** Surcos, brillo y agujero del disco de vinilo (se dibuja encima de la portada redonda). */
@Composable
fun VinylOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = center
        drawCircle(Color(0xE60E0C12), r * 0.67f, c, style = Stroke(r * 0.66f))
        var g = r * 0.36f
        val step = max(2f, 3.dp.toPx() * 0.8f)
        while (g < r) { drawCircle(Color.White.copy(alpha = 0.06f), g, c, style = Stroke(1f)); g += step }
        drawCircle(
            Brush.sweepGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.13f), Color.Transparent, Color.Transparent, Color.White.copy(alpha = 0.1f), Color.Transparent), c),
            r * 0.67f, c, style = Stroke(r * 0.66f),
        )
        drawCircle(Color.White.copy(alpha = 0.22f), r * 0.34f, c, style = Stroke(1.5.dp.toPx()))
        drawCircle(Color(0xFF0D0B10), r * 0.035f, c)
        drawCircle(Color.White.copy(alpha = 0.35f), r * 0.038f, c, style = Stroke(1.dp.toPx()))
    }
}

// ---------- fondo: difuminado, movimiento lento y ondas como agua ----------

private const val WAVE_SRC = """
uniform shader content;
uniform float2 size;
uniform float t;
uniform float amp;
half4 main(float2 p) {
    float2 q = p / size;
    float dx = sin(q.y * 11.0 + t * 1.3) * amp + sin(q.y * 4.0 - t * 0.7) * amp * 0.6;
    float dy = cos(q.x * 9.0 + t * 1.1) * amp * 0.8;
    return content.eval(p + float2(dx, dy));
}
"""

class BgFx { val shader: Any? = if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(WAVE_SRC) }.getOrNull() else null }

/** Aplica el movimiento del fondo (se llama dentro de graphicsLayer y lee el tick del motor). */
fun GraphicsLayerScope.bgFx(fx: FxEngine?, p: Pfx, blurPx: Float, bg: BgFx) {
    val beat = fx?.beat ?: 0f
    fx?.tick
    val t = (fx?.tMs ?: 0L) / 1000f
    val sc = 1.12f + if (p.beat || p.bgMode == "waves") beat * 0.07f else 0f
    scaleX = sc; scaleY = sc
    if (p.bgMode != "still") {
        val a = (t / 22f * 2 * PI).toFloat()
        translationX = sin(a) * size.width * 0.05f
        translationY = cos(a * 0.8f) * size.height * 0.04f
        rotationZ = sin(a * 0.6f) * 3f
    }
    if (Build.VERSION.SDK_INT >= 31) {
        val bp = blurPx.coerceAtLeast(0.5f)
        val blur = RenderEffect.createBlurEffect(bp, bp, Shader.TileMode.CLAMP)
        val sh = bg.shader
        renderEffect = if (p.bgMode == "waves" && Build.VERSION.SDK_INT >= 33 && sh is RuntimeShader && size.width > 0) {
            sh.setFloatUniform("size", size.width, size.height)
            sh.setFloatUniform("t", t)
            sh.setFloatUniform("amp", (14f + beat * 40f) * density)
            RenderEffect.createChainEffect(blur, RenderEffect.createRuntimeShaderEffect(sh, "content")).asComposeRenderEffect()
        } else blur.asComposeRenderEffect()
    }
}

// ---------- barras de tiempo alternativas ----------

/** Hasta dónde llegan los efectos puestos (veces el radio de la portada): la portada se achica lo justo para que todo quepa. */
fun fxExtent(p: Pfx): Float {
    var e = if (p.glow || p.beat) 1.08f else 1f
    if (p.rings) e = maxOf(e, 1.38f)
    if (p.orbits) e = maxOf(e, 1.5f)
    if (p.aura) e = maxOf(e, 1.5f)
    if (p.radial) e = maxOf(e, 1.52f)
    if (p.rays) e = maxOf(e, 1.52f)
    if (p.burst) e = maxOf(e, 1.5f)
    if (p.cwave) e = maxOf(e, 1.62f)
    if (p.particles) e = maxOf(e, 1.6f)
    return e
}

fun DrawScope.drawSpecOrLine(kind: String, fx: FxEngine?, frac: Float, c1: Color, c2: Color, line: Color, fg: Color, head: String = "line") {
    val w = size.width; val h = size.height; val mid = h / 2
    val px = frac.coerceIn(0f, 1f) * w
    val brush = Brush.horizontalGradient(listOf(c1, c2), 0f, w)
    val beat = fx?.beat ?: 0f
    if (kind == "line") {
        val th = 3.dp.toPx()
        drawRoundRect(line, Offset(0f, mid - th / 2), Size(w, th), CornerRadius(th / 2))
        drawRoundRect(brush, Offset(0f, mid - th), Size(max(th, px), th * 2), CornerRadius(th), alpha = 0.25f)
        drawRoundRect(brush, Offset(0f, mid - th / 2), Size(max(th, px), th), CornerRadius(th / 2))
        if (head != "none") drawCircle(fg, min(h / 2 - 1, (6 + beat * 3).dp.toPx()), Offset(px.coerceIn(7.dp.toPx(), w - 7.dp.toPx()), mid))
        return
    }
    val b = fx?.lv ?: FloatArray(Beat.N)
    val n = b.size
    val gap = w / n
    val bw = max(2.dp.toPx(), gap * 0.6f)
    for (i in 0 until n) {
        val x = i * gap + (gap - bw) / 2
        val v = b[((if (i < n / 2) n / 2 - 1 - i else i - n / 2) * 1.6f).toInt() % n]
        val bh = ((0.08f + v) * (h - 6.dp.toPx())).coerceIn(3.dp.toPx(), h - 4.dp.toPx())
        // el color corre de forma continua (también dentro de cada barra)
        if (x >= px) { drawRoundRect(line, Offset(x, mid - bh / 2), Size(bw, bh), CornerRadius(bw / 2)); continue }
        if (x + bw > px) drawRoundRect(line, Offset(x, mid - bh / 2), Size(bw, bh), CornerRadius(bw / 2))
        clipRect(right = px) {
            drawRoundRect(brush, Offset(x - 2.dp.toPx(), mid - bh / 2 - 2.dp.toPx()), Size(bw + 4.dp.toPx(), bh + 4.dp.toPx()), CornerRadius(bw), alpha = 0.3f)
            drawRoundRect(brush, Offset(x, mid - bh / 2), Size(bw, bh), CornerRadius(bw / 2))
        }
    }
    drawHead(head, px, fg)
}

// ---------- letra en vivo y datos del archivo ----------

@Composable
fun LiveLyricLine(vm: MainVM, s: Song, color: Color, p: Pfx = Pfx(), kara: Color = pfxColor(p.karaColor, color)) {
    val ver by LyricsRepo.version.collectAsState()
    val lyr by produceState<com.jdct.reproductor.data.Lyrics?>(null, s.id, ver) { value = withContext(Dispatchers.IO) { LyricsRepo.load(s.id) } }
    val l = lyr
    val synced = l != null && l.synced
    val pos = smoothPos(vm, synced && p.karaoke)
    val idx = if (synced) l!!.lines.indexOfLast { it.ms <= pos + 150 } else -1
    val base = pfxLyrSp(p)
    // alto fijo (dos líneas del tamaño normal): antes cambiaba con cada línea y movía la barra y los botones de abajo
    val boxH = with(androidx.compose.ui.platform.LocalDensity.current) { (base * 1.25f * 2).sp.toDp() } + 2.dp
    // al cambiar de línea, la nueva entra con un fundido suave (antes saltaba de golpe)
    androidx.compose.animation.Crossfade(idx, animationSpec = androidx.compose.animation.core.tween(220),
        modifier = Modifier.padding(top = 6.dp).fillMaxWidth().height(boxH), label = "linea") { i ->
        val ll = if (synced) l!!.lines.getOrNull(i) else null
        val line = if (synced) ll?.text?.ifBlank { "♪" } ?: "♪" else null
        val vcol = ll?.voice?.let { VOICE_COLORS[it] }
        val darkBg = P.bg.luminance() < 0.5f
        val col0 = readable(vcol ?: color, P.bg)
        val fs = if (line != null) (if (line.length > 48) base * 0.87f else base) else 13f
        val txt = line ?: "♪ Esta canción no tiene letra sincronizada"
        val ann = if (line != null && p.karaoke && i >= 0) karaText(txt, if (i == idx) karaProgress(l!!.lines, i, pos) else 1f, readable(vcol ?: kara, P.bg), col0.copy(alpha = 0.5f))
            else androidx.compose.ui.text.AnnotatedString(txt)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterStart) {
            Text(
                ann,
                style = karaStyle(null, if (line != null) col0 else P.muted, if (line != null) FontWeight.Bold else FontWeight.SemiBold, fs.sp, (fs * 1.25f).sp, pfxFont(p), shadow = darkBg),
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

fun fileInfo(s: Song): String {
    if (s.mime == "online") return "EN LÍNEA  ·  POR INTERNET"
    val sub = s.mime.substringAfter('/', "").lowercase()
    val fmt = when {
        sub == "mpeg" || sub == "mp3" -> "MP3"
        sub.contains("flac") -> "FLAC"
        sub.contains("wav") -> "WAV"
        sub.contains("ogg") -> "OGG"
        sub.contains("opus") -> "OPUS"
        sub.contains("amr") -> "AMR"
        sub.contains("aac") -> "AAC"
        sub.contains("mp4") || sub.contains("m4a") -> "M4A"
        else -> s.fileName.substringAfterLast('.', "").uppercase().ifEmpty { "AUDIO" }
    }
    val kbps = if (s.durationMs > 0) (s.sizeBytes * 8 / s.durationMs).toInt() else 0
    val std = listOf(96, 128, 160, 192, 256, 320).firstOrNull { abs(it - kbps) < 12 } ?: kbps
    val mb = String.format(java.util.Locale("es", "CO"), "%.1f MB", s.sizeBytes / 1048576.0)
    return listOfNotNull(fmt, if (kbps > 0) "$std kbps" else null, mb).joinToString("  ·  ")
}

// ======================= fondo del reproductor =======================

val PBG_COLORS = linkedMapOf(
    "noche" to Color(0xFF120D22), "vino" to Color(0xFF2A0B18), "oceano" to Color(0xFF06202E),
    "bosque" to Color(0xFF0B2116), "carbon" to Color(0xFF151515), "negro" to Color(0xFF000000),
    "morado" to Color(0xFF241047), "azul" to Color(0xFF0B1E4A), "turquesa" to Color(0xFF053A3A),
    "verde" to Color(0xFF0E3B1C), "oliva" to Color(0xFF2C3010), "cafe" to Color(0xFF33200F),
    "rojo" to Color(0xFF4A0D12), "rosa" to Color(0xFF4A0F33), "naranja" to Color(0xFF4A2408), "pizarra" to Color(0xFF232B36),
)

/** Fondo: foto de la canción > foto propia > degradado > color > portada difuminada. Simple no tiene fondo. */
@Composable
fun PfxBackground(vm: MainVM, s: Song, style: String, p: Pfx, fx: FxEngine?, bg: BgFx, c1: Color, c2: Color, blurDp: Float = 22f) {
    if (style == "simple") return
    val futur = style == "futur"
    val ctx = LocalContext.current
    val songBg by produceState<ImageBitmap?>(null, s.id, vm.bgVersion) { value = withContext(Dispatchers.IO) { BgImages.load(ctx, s.id)?.asImageBitmap() } }
    val ownBg by produceState<ImageBitmap?>(null, p.bgKind, p.bgVer) { value = if (p.bgKind == "image") withContext(Dispatchers.IO) { BgImages.load(ctx, null)?.asImageBitmap() } else null }
    val img = songBg ?: ownBg
    val vivid = futur && Build.VERSION.SDK_INT >= 31
    val amt = if (futur) (if (vivid) p.bgAmt / 100f else 0.6f) else 0.5f
    val fxOn = if (futur) fx else null
    when {
        img != null -> Image(img, null, Modifier.fillMaxSize().alpha(if (futur) p.bgAmt / 100f else 0.8f).graphicsLayer { bgFx(fxOn, p, (blurDp / 4).dp.toPx(), bg) }, contentScale = ContentScale.Crop)
        p.bgKind == "gradient" -> {
            val t = rememberInfiniteTransition(label = "degradado")
            val sh by t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000), RepeatMode.Reverse), label = "mov")
            val bgc = P.bg
            Box(Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.linearGradient(listOf(c1, bgc, c2, c1), start = Offset(-size.width * sh, 0f), end = Offset(size.width * (2 - sh), size.height)), alpha = 0.55f + 0.4f * amt)
            })
        }
        p.bgKind == "color" -> {
            val base = PBG_COLORS[p.bgColor] ?: parseHex(p.bgColor) ?: PBG_COLORS.getValue("noche")
            // sin mezclar: el mismo color en todas las canciones (antes se teñía con la portada y cambiaba en cada una)
            val glowC = if (p.bgMix) androidx.compose.ui.graphics.lerp(base, c1, 0.35f) else androidx.compose.ui.graphics.lerp(base, Color.White, 0.08f)
            Box(Modifier.fillMaxSize().drawBehind {
                drawRect(base)
                drawRect(Brush.radialGradient(listOf(glowC, base), center = Offset(size.width / 2, 0f), radius = size.height * 0.9f))
            })
        }
        futur -> Cover(s, Modifier.fillMaxSize().alpha(amt).graphicsLayer { bgFx(fxOn, p, blurDp.dp.toPx(), bg) }, radius = 0.dp, px = if (vivid) 480 else 300)
        else -> Cover(s, Modifier.fillMaxSize().alpha(0.45f).then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur((blurDp * 2.7f).dp) else Modifier), radius = 0.dp, px = 300)
    }
    if (vivid) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.30f), 0.45f to Color.Black.copy(alpha = 0.38f), 1f to P.bg.copy(alpha = 0.92f))))
    else Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(P.bg.copy(alpha = 0.35f), P.bg), endY = 1600f)))
    // portada o foto clara (o muy oscura con el tema claro): se tapa un poco más, según su brillo,
    // para que el título, los tiempos y los botones se lean con cualquier fondo
    val showsImg = img != null || (p.bgKind != "gradient" && p.bgKind != "color")
    if (showsImg) {
        val lum by produceState<Float?>(null, s.id, img) {
            value = withContext(Dispatchers.IO) { img?.let { CoverColors.lumOf(it.asAndroidBitmap()) } ?: CoverColors.lum(ctx, s.id) }
        }
        val l = lum
        if (l != null) {
            val shown = (if (img != null) (if (futur) p.bgAmt / 100f else 0.8f) else amt).coerceIn(0f, 1f)
            val darkTheme = P.bg.luminance() < 0.5f
            val need = if (darkTheme) (l - 0.28f) else (0.62f - l)
            // siempre un mínimo (la parte detrás del texto puede ser más clara u oscura que el promedio de la portada)
            val k = (need * 1.1f * (0.4f + 0.6f * shown)).coerceIn(if (darkTheme) 0.12f else 0.4f, 0.6f)
            if (k > 0.02f) Box(Modifier.fillMaxSize().background(if (darkTheme) Color.Black.copy(alpha = k) else P.bg.copy(alpha = k)))
        }
    }
    BgDetails(p, c1)
}

/** Detalles encima del fondo; cada uno se puede quitar en Personalizar › Fondo › Detalles. */
@Composable
private fun BgDetails(p: Pfx, c1: Color) {
    if (!(p.bgVignette || p.bgGlow || p.bgStars || p.bgGrain || p.bgPulse)) return
    val t = rememberInfiniteTransition(label = "detalles")
    val tw by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3200), RepeatMode.Reverse), label = "tw")
    // posiciones fijas (no cambian en cada cuadro)
    val stars = remember { val r = java.util.Random(7); List(70) { Triple(r.nextFloat(), r.nextFloat() * 0.75f, r.nextFloat()) } }
    val grain = remember { val r = java.util.Random(11); List(1400) { Offset(r.nextFloat(), r.nextFloat()) } }
    Canvas(Modifier.fillMaxSize()) {
        if (p.bgPulse) drawRect(Brush.radialGradient(listOf(c1.copy(alpha = 0.10f + 0.16f * tw), Color.Transparent), center = Offset(size.width / 2, size.height * 0.32f), radius = size.width * (0.7f + 0.15f * tw)))
        if (p.bgGlow) drawRect(Brush.radialGradient(listOf(c1.copy(alpha = 0.38f), Color.Transparent), center = Offset(size.width / 2, -size.height * 0.05f), radius = size.height * 0.55f))
        if (p.bgStars) stars.forEach { (x, y, ph) ->
            val a = 0.25f + 0.6f * kotlin.math.abs(kotlin.math.sin((tw + ph) * Math.PI.toFloat()))
            drawCircle(Color.White.copy(alpha = a), radius = (0.8f + ph * 1.6f).dp.toPx(), center = Offset(x * size.width, y * size.height))
        }
        if (p.bgGrain) grain.forEachIndexed { i, o ->
            drawRect(if (i % 2 == 0) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.10f), topLeft = Offset(o.x * size.width, o.y * size.height), size = androidx.compose.ui.geometry.Size(1.6.dp.toPx(), 1.6.dp.toPx()))
        }
        if (p.bgVignette) drawRect(Brush.radialGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f), center = Offset(size.width / 2, size.height / 2), radius = size.height * 0.62f))
    }
}

// ======================= página Personalizar reproductor =======================

/** Reproductor de muestra (sin sonido) para el inicio guiado: la forma, el botón, los efectos y la letra se ven al instante. */
@Composable
fun PfxSample(p: Pfx, style: String, lyrics: Boolean = false, compact: Boolean = false) {
    val futur = style == "futur"
    val cols = PFX_COLORS[p.color] ?: hexPair(p.color) ?: (P.rose to P.amber)
    val c1 = cols.first; val c2 = cols.second
    val fx = rememberFx(active = futur, playing = false, sim = true, p = p)
    var host by remember { mutableStateOf(Offset.Zero) }
    var cov by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val shape = coverShape(p, 18.dp)
    val tr = rememberInfiniteTransition(label = "muestra")
    val kf by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2600)), label = "karaoke")
    val tc = if (style == "simple") P.fg else Color.White
    Box(
        Modifier.fillMaxWidth().padding(bottom = 14.dp).clip(RoundedCornerShape(20.dp))
            .background(if (style == "simple") Brush.verticalGradient(listOf(P.surface2, P.surface))
                else Brush.verticalGradient(listOf(c1.copy(alpha = 0.45f).compositeOver(Color(0xFF0B0A0F)), Color(0xFF0B0A0F))))
            .onGloballyPositioned { host = it.positionInRoot() },
    ) {
        if (futur) Canvas(Modifier.matchParentSize()) {
            fx.tick
            val r = cov
            drawFxLayer(fx, p, c1, c2, r?.let { it.center - host }, r?.width ?: 0f, 18.dp.toPx())
        }
        Column(Modifier.fillMaxWidth().padding(vertical = if (compact) 12.dp else 20.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(if (compact) 76.dp else 100.dp).onGloballyPositioned { cov = it.boundsInRoot() }
                    .graphicsLayer {
                        fx.tick
                        val sc = if (futur && p.beat) 1 + fx.beat * 0.06f else 1f
                        scaleX = sc; scaleY = sc
                        rotationZ = if (futur && p.shape == "vinyl") fx.ang else 0f
                    }
                    .then(if (futur && p.glow) Modifier.border(2.dp, Brush.linearGradient(listOf(c1, c2)), shape) else Modifier)
                    .clip(shape).background(Brush.linearGradient(listOf(c1, c2))),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MusicNote, null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(40.dp))
                if (futur && p.shape == "vinyl") VinylOverlay(Modifier.fillMaxSize())
            }
            Text("Tu canción favorita", color = pfxColor(p.titleColor, tc), fontWeight = FontWeight.ExtraBold, fontFamily = pfxFont(p),
                fontSize = (pfxTitleSp(p) * 0.75f).sp, maxLines = 1, modifier = Modifier.padding(top = 12.dp))
            Text("Artista", color = tc.copy(alpha = 0.6f), fontSize = 12.sp)
            if (lyrics && futur && p.liveLyr) {
                val lc = pfxColor(p.lyrColor, c1)
                val demo = "♪ Así se ve la letra mientras suena"
                Text(if (p.karaoke) karaText(demo, kf, pfxColor(p.karaColor, c1), lc.copy(alpha = 0.5f)) else androidx.compose.ui.text.AnnotatedString(demo),
                    style = karaStyle(null, lc, FontWeight.Bold, (pfxLyrSp(p) * 0.85f).sp),
                    maxLines = 1, modifier = Modifier.padding(top = 6.dp))
            }
            if (lyrics && futur && p.info) Text("MP3  ·  320 kbps  ·  7,4 MB", color = tc.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp))
            if (!compact) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!p.hideShuf) Icon(Icons.Rounded.Shuffle, null, tint = tc.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
                Icon(Icons.Rounded.SkipPrevious, null, tint = tc, modifier = Modifier.size(24.dp))
                val pShape = playShape(p.playShape)
                val pBg: Brush = when {
                    p.playColor == "white" -> androidx.compose.ui.graphics.SolidColor(Color.White)
                    p.playColor == "gray" -> androidx.compose.ui.graphics.SolidColor(P.surface2)
                    p.playColor.startsWith("#") -> androidx.compose.ui.graphics.SolidColor(pfxColor(p.playColor, P.rose))
                    else -> Brush.linearGradient(listOf(c1, c2))
                }
                val pTint = when {
                    p.playColor == "white" -> Color.Black; p.playColor == "gray" -> P.fg
                    p.playColor.startsWith("#") -> if (pfxColor(p.playColor, Color.White).luminance() > 0.5f) Color.Black else Color.White
                    else -> P.ink
                }
                Box(Modifier.size(52.dp).clip(pShape).background(pBg), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = pTint, modifier = Modifier.size(26.dp))
                }
                Icon(Icons.Rounded.SkipNext, null, tint = tc, modifier = Modifier.size(24.dp))
                if (!p.hideRep) Icon(Icons.Rounded.Repeat, null, tint = tc.copy(alpha = 0.6f), modifier = Modifier.size(18.dp))
            }
        }
        Text("MUESTRA", color = tc.copy(alpha = 0.7f), fontWeight = FontWeight.Bold, fontSize = 9.5.sp, letterSpacing = 1.sp,
            modifier = Modifier.padding(10.dp).clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = 0.3f)).padding(horizontal = 6.dp, vertical = 2.dp))
    }
}

/** Colores de cada voz (quién canta la línea). */
val VOICE_COLORS = mapOf(1 to Color(0xFFFF5C8A), 2 to Color(0xFF5CE1FF), 3 to Color(0xFFFFC93D), 9 to Color(0xFFFFFFFF))
val VOICE_NAMES = mapOf(1 to "Voz 1", 2 to "Voz 2", 3 to "Voz 3", 9 to "Todos")

/**
 * Que el texto siempre se vea: si el color elegido se confunde con el fondo (poco contraste), se aclara u oscurece
 * lo justo para leerse. (El fondo del reproductor es oscuro en tema oscuro y claro en tema claro.)
 */
fun readable(c: Color, bg: Color): Color {
    fun lum(x: Color) = 0.2126f * x.red + 0.7152f * x.green + 0.0722f * x.blue
    val lb = lum(bg); var out = c
    repeat(6) {
        val lc = lum(out)
        val ratio = (maxOf(lc, lb) + 0.05f) / (minOf(lc, lb) + 0.05f)
        if (ratio >= 3.2f) return out
        out = androidx.compose.ui.graphics.lerp(out, if (lb < 0.5f) Color.White else Color.Black, 0.35f)
    }
    return out
}

/** Paleta para el color del texto (título y letra). */
val TEXT_PALETTE = listOf(
    "#FFFFFF" to "Blanco", "#D9D6DE" to "Perla", "#9A96A3" to "Gris", "#FF5C8A" to "Rosa", "#FF3B3B" to "Rojo",
    "#FF8A3D" to "Naranja", "#FFC93D" to "Ámbar", "#FFF06B" to "Amarillo", "#B6F25C" to "Lima", "#2FD98B" to "Verde",
    "#2FD9C9" to "Turquesa", "#5CE1FF" to "Cian", "#3D9BFF" to "Azul", "#6B6BFF" to "Índigo", "#A66BFF" to "Morado",
    "#FF5CE1" to "Magenta", "#FFB3C7" to "Rosado", "#C8A97E" to "Arena",
)
/** Color del título / de la letra de una canción: el suyo propio si tiene, si no el general de Personalizar. */
fun songTitleColor(st: com.jdct.reproductor.data.Settings, id: Long) = st.songColors[id]?.first?.takeIf { it != "auto" } ?: st.pfx.titleColor
fun songLyrColor(st: com.jdct.reproductor.data.Settings, id: Long) = st.songColors[id]?.second?.takeIf { it != "auto" } ?: st.pfx.lyrColor
fun songKaraColor(st: com.jdct.reproductor.data.Settings, id: Long) = st.songKara[id]?.takeIf { it != "auto" } ?: st.pfx.karaColor

fun pfxColor(hex: String, default: Color): Color =
    if (hex == "auto" || hex.isBlank()) default else runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(default)

/** Qué tiene cada estilo, en una línea. */
fun styleShort(style: String) = when (style) {
    "simple" -> "Lo básico: portada, barra y botones. Sin efectos ni fondo."
    "inter" -> "Ondas de la canción y fondo con tu portada."
    else -> "Todo: efectos al ritmo, colores de la portada y letra en vivo."
}

/** ¿Este diseño guardado es el que está puesto ahora? */
fun Design.isCurrent(p: Pfx, style: String) = this.style == style && this.pfx.copy(bgVer = 0) == p.copy(bgVer = 0)

// ======================= Personalizar: el reproductor real arriba y un panel abajo =======================

private val PED_CATS = listOf(
    Triple("estilos", "Estilos", Icons.Rounded.AutoAwesome), Triple("portada", "Portada", Icons.Rounded.Image),
    Triple("efectos", "Fondo y efectos", Icons.Rounded.MonitorHeart), Triple("fondo", "Fondo", Icons.Rounded.Layers),
    Triple("barra", "Barra", Icons.Rounded.HorizontalRule), Triple("botones", "Botones", Icons.Rounded.PlayCircle), Triple("texto", "Texto", Icons.Rounded.TextFields),
    Triple("colores", "Colores", Icons.Rounded.Palette),
)

/** Qué se puede cambiar en cada estilo: Simple lo justo, Intermedio un poco más, Futurista todo. */
fun pedCats(style: String) = PED_CATS.filter { (k) -> when (k) { "efectos" -> style == "futur"; "fondo" -> style != "simple" && style != "futur"; else -> true } }
/** Sub-temas del fondo (en Futurista van dentro de «Fondo y efectos»). */
val FONDO_SUBS = setOf("Qué se ve", "Detalles", "Movimiento", "Intensidad", "Desenfoque")
fun pedSubs(cat: String, style: String): List<String> {
    val f = style == "futur"
    return when (cat) {
        "estilos" -> listOfNotNull(if (f) "Listos" else null, "Personalizados")
        // (latido, aura y glitch están en Efectos; reflejo en Borde: no se repiten aquí)
        "portada" -> listOfNotNull("Forma", "Tamaño", if (f) "Borde" else null, "Al cambiar de canción", "Gestos")
        "efectos" -> listOf("Qué se ve", "Detalles", "Desenfoque", "Alrededor", "En la portada", "Por la pantalla", "Color", "Movimiento", "Intensidad", "Volumen")
        "fondo" -> listOfNotNull("Qué se ve", "Detalles", if (f) "Movimiento" else null, if (f) "Intensidad" else null, "Desenfoque")
        "barra" -> listOfNotNull(if (style != "simple") "Tipo" else null, if (style != "simple") "Movimiento" else null, "Color", "Indicador", "Tiempos")
        "colores" -> colorSubs(style)
        "botones" -> listOf("Botón de play", "Tamaño", "Color del play", "Los demás", "Mostrar", "Movimiento")
        else -> listOfNotNull("Tipo de letra", "Título", "Color del título", if (f) "Debajo del título" else null, if (f) "Letra en vivo" else null, "Color de la letra", if (!f) "Karaoke" else null, "Color del karaoke")
    }
}

@Composable
fun PfxEditor(vm: MainVM, d: Data) {
    LaunchedEffect(Unit) { if (vm.curId == null && d.lib.isNotEmpty()) vm.shuffleQuiet(d.lib.map { it.id }) }
    val style = d.st.playerStyle
    // si cambias a un estilo con menos opciones, vuelve a una que exista
    val cats = pedCats(style)
    if (cats.none { it.first == vm.pedCat }) { vm.pedCat = "estilos"; vm.pedSub = 0 }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { vm.pedOpen = false } }
    var host by remember { mutableStateOf(Offset.Zero) }
    var hostH by remember { mutableFloatStateOf(0f) }
    // qué parte del reproductor se está editando (para marcarla y para saber dónde poner el panel)
    val partKey = when (vm.pedCat) {
        "portada" -> "cover"
        "efectos" -> if (pedSubs("efectos", style).getOrNull(vm.pedSub) in FONDO_SUBS) null else "cover"
        "botones" -> "controls"
        "texto" -> "ptitle"
        "barra" -> "seek"
        else -> null
    }
    val partRect = if (vm.pedOpen) partKey?.let { vm.tourRects[it] } else null
    // si la parte está en la mitad de abajo, el panel sale arriba para no taparla
    val panelTop = partRect != null && hostH > 0f && partRect.center.y - host.y > hostH * 0.5f
    Box(Modifier.fillMaxSize().background(P.bg).onGloballyPositioned { host = it.positionInRoot(); hostH = it.size.height.toFloat() }) {
        // la vista previa no recibe el foco del control (en el televisor pasaba por sus botones y OK pausaba la música)
        Box(Modifier.fillMaxSize().noFocusInside()) {
            PlayerScreen(vm, d, edit = if (vm.pedOpen) vm.pedCat else "texto")
        }
        // capa que recibe los toques: tocas una parte del reproductor y se abren sus opciones
        Box(Modifier.fillMaxSize().pointerInput(style) {
            detectTapGestures { pos ->
                if (vm.guiding) return@detectTapGestures   // en el paso a paso se avanza con «Siguiente»
                // con una parte abierta no se cambia a otra sin tocar «Listo» (así un toque fallido no te saca)
                if (vm.pedOpen) { vm.pedNudge++; return@detectTapGestures }
                val at = pos + host
                fun hit(k: String, grow: Float = 0f) = vm.tourRects[k]?.let { r -> r.inflate(r.width * grow).contains(at) } == true
                val futur = style == "futur"
                val (cat, subName) = when {
                    hit("controls") || hit("play") -> "botones" to null
                    hit("seek") -> "barra" to null
                    hit("ptitle") -> "texto" to "Título"
                    // lo que va debajo del título (letra en vivo, karaoke, datos de la canción)
                    vm.tourRects["ptitle"]?.let { t -> vm.tourRects["seek"]?.let { k -> at.y > t.bottom && at.y < k.top && at.x > t.left && at.x < t.right } } == true ->
                        "texto" to (if (futur) "Debajo del título" else "Color de la letra")
                    hit("cover") -> "portada" to null
                    futur && hit("cover", 0.18f) -> "efectos" to "Alrededor"
                    futur -> "efectos" to "Qué se ve"
                    style != "simple" -> "fondo" to null
                    else -> "estilos" to null
                }
                vm.pedCat = cat
                vm.pedSub = subName?.let { pedSubs(cat, style).indexOf(it).coerceAtLeast(0) } ?: 0
                vm.pedOpen = true
            }
        })
        // la parte elegida se marca con un borde que late y la etiqueta «Aquí cambia»: así se sabe dónde mirar
        if (partRect != null) {
            val beat = androidx.compose.animation.core.rememberInfiniteTransition(label = "parte").animateFloat(0f, 1f,
                androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1300), androidx.compose.animation.core.RepeatMode.Restart), label = "b")
            Canvas(Modifier.fillMaxSize()) {
                val r = partRect.translate(-host)
                val pad = 6.dp.toPx()
                val tl = Offset(r.left - pad, r.top - pad)
                val sz = androidx.compose.ui.geometry.Size(r.width + pad * 2, r.height + pad * 2)
                drawRoundRect(Color.White.copy(alpha = 0.95f), topLeft = tl, size = sz,
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx()),
                    style = Stroke(2.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(14f, 10f))))
                val e = beat.value * 10.dp.toPx()
                drawRoundRect(Color.White.copy(alpha = (1 - beat.value) * 0.7f), topLeft = Offset(tl.x - e, tl.y - e),
                    size = androidx.compose.ui.geometry.Size(sz.width + 2 * e, sz.height + 2 * e),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(18.dp.toPx() + e), style = Stroke(2.dp.toPx()))
            }
            val dens = androidx.compose.ui.platform.LocalDensity.current
            val r0 = partRect.translate(-host)
            Text("Aquí cambia", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, maxLines = 1,
                modifier = Modifier.offset { androidx.compose.ui.unit.IntOffset((r0.left + with(dens) { 14.dp.toPx() }).toInt(), (r0.top - with(dens) { 17.dp.toPx() }).toInt().coerceAtLeast(0)) }
                    .clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 9.dp, vertical = 3.dp))
        }
        // barra de arriba (flotante y translúcida)
        Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp)).background(P.surface.copy(alpha = 0.82f)).padding(start = 2.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.IconButton(onClick = { vm.back() }, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.ArrowBack, "Volver", tint = P.fg) }
            Text("Personalizar", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = capSp(15f), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            // ayuda: paso a paso, todas las opciones o estilos (antes era una tarjeta grande encima del reproductor)
            // probar con la música en cualquier momento
            androidx.compose.material3.IconButton(onClick = { vm.toggle { emptyList() } }, modifier = Modifier.size(40.dp)) {
                Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (vm.isPlaying) "Pausar" else "Reproducir", tint = P.fg)
                if (vm.loading) androidx.compose.material3.CircularProgressIndicator(color = P.fg, strokeWidth = 2.dp, modifier = Modifier.size(34.dp))
            }
            if (!vm.guiding) Box {
                var menu by remember { mutableStateOf(false) }
                androidx.compose.material3.IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp).tourTarget(vm, "pedguide")) {
                    Icon(Icons.Rounded.AutoAwesome, "Guía para personalizar", tint = P.fg)
                }
                androidx.compose.material3.DropdownMenu(menu, { menu = false }, Modifier.background(P.surface)) {
                    @Composable fun Item(t: String, sub: String, go: () -> Unit) = androidx.compose.material3.DropdownMenuItem(
                        text = { Column { Text(t, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp); Text(sub, color = P.muted, fontSize = 11.5.sp) } },
                        onClick = { menu = false; go() })
                    Item("Paso a paso", "Todas las opciones, una por una") { vm.startGuide(basic = false) }
                    Item("Lo esencial", "Solo lo más importante, más rápido") { vm.startGuide(basic = true) }
                    Item("Estilos y diseños", "Simple, Intermedio, Futurista y diseños listos") { vm.pedCat = "estilos"; vm.pedSub = 0; vm.pedOpen = true }
                }
            }
            androidx.compose.material3.IconButton(onClick = { vm.sheet = Sheet.DesignAll }, modifier = Modifier.size(40.dp).tourTarget(vm, "pedmore")) { Icon(Icons.Rounded.MoreVert, "Mis diseños y más", tint = P.fg) }
            // mismos colores que «Listo», con esquinas redondeadas como antes
            Text(if (vm.guiding) "Terminar" else "Guardar", color = P.bg, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1,
                modifier = Modifier.padding(start = 4.dp).tourTarget(vm, "pfxsave").clip(RoundedCornerShape(14.dp)).background(P.fg)
                    .clickable { if (vm.guiding) vm.guideEnd(true) else vm.pfxSave() }.padding(horizontal = 16.dp, vertical = 9.dp))
        }
        val tv = com.jdct.reproductor.Tv.isOn
        if (vm.pedOpen && tv) {
            // televisor: el panel va a un lado, el contrario a la parte que se cambia (portada a la izquierda, lo demás a la derecha)
            val rightPart = partKey == "seek" || partKey == "controls" || partKey == "ptitle"
            Box(Modifier.align(if (rightPart) Alignment.CenterStart else Alignment.CenterEnd).fillMaxWidth(if (rightPart) 0.41f else 0.56f)
                .padding(start = 12.dp, end = 12.dp, top = 64.dp, bottom = 12.dp)) {
                PfxPanel(vm, d, where = if (partRect == null) "detrás del panel" else if (rightPart) "a la derecha →" else "a la izquierda ←")
            }
        } else if (vm.pedOpen) {
            Box(Modifier.align(if (panelTop) Alignment.TopCenter else Alignment.BottomCenter)
                .then(if (panelTop) Modifier.statusBarsPadding().padding(top = 68.dp) else Modifier.navigationBarsPadding())
                .padding(horizontal = 8.dp, vertical = 6.dp)) { PfxPanel(vm, d, where = when { partRect == null -> "detrás del panel"; panelTop -> "abajo ↓"; else -> "arriba ↑" }) }
        } else if (tv) {
            // televisor: no se puede tocar la pantalla; abajo una fila con cada parte, que se elige con el control
            if (!vm.guiding) {
                val frs = remember(cats) { cats.associate { it.first to androidx.compose.ui.focus.FocusRequester() } }
                // (se pide varias veces: al abrir el editor la pantalla todavía se está armando y el primer pedido se perdía)
                LaunchedEffect(Unit) { for (w in listOf(300L, 500L, 800L)) { kotlinx.coroutines.delay(w); runCatching { (frs[vm.pedCat] ?: frs.values.first()).requestFocus() } } }
                Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Elige qué quieres cambiar", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(50)).background(P.surface.copy(alpha = 0.85f)).padding(horizontal = 12.dp, vertical = 4.dp))
                    Row(Modifier.clip(RoundedCornerShape(50)).background(P.surface.copy(alpha = 0.92f)).padding(6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cats.forEach { (k, label, icon) ->
                            Row(Modifier.focusRequester(frs.getValue(k)).clip(RoundedCornerShape(50)).background(P.surface2)
                                .clickable { vm.pedNudge = 0; vm.pedCat = k; vm.pedSub = 0; vm.pedOpen = true }
                                .padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, tint = P.fg, modifier = Modifier.size(18.dp))
                                Text(label, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
            }
        } else {
            // aún no eligió nada: un lápiz en cada parte que se puede cambiar, y el fondo con su propio botón
            if (!vm.guiding) {
                val dens = androidx.compose.ui.platform.LocalDensity.current
                fun open(cat: String, sub: String? = null) {
                    vm.pedNudge = 0
                    vm.pedCat = cat; vm.pedSub = sub?.let { pedSubs(cat, style).indexOf(it).coerceAtLeast(0) } ?: 0; vm.pedOpen = true
                }
                // al entrar, cada parte que se puede cambiar se marca un momento con un borde suave
                val glow = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) { glow.animateTo(1f, androidx.compose.animation.core.tween(400)); kotlinx.coroutines.delay(2200); glow.animateTo(0f, androidx.compose.animation.core.tween(700)) }
                Canvas(Modifier.fillMaxSize()) {
                    if (glow.value > 0f) listOf("cover", "ptitle", "seek", "controls").forEach { k ->
                        val rr = vm.tourRects[k]?.translate(-host) ?: return@forEach
                        val pad = 6.dp.toPx()
                        drawRoundRect(Color.White.copy(alpha = 0.75f * glow.value), topLeft = Offset(rr.left - pad, rr.top - pad),
                            size = androidx.compose.ui.geometry.Size(rr.width + pad * 2, rr.height + pad * 2),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()),
                            style = Stroke(1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 9f))))
                    }
                }
                // el fondo no es un botón: se marca con su propio botón en el espacio libre entre la portada y el título
                val t = vm.tourRects["ptitle"]?.translate(-host)
                if (t != null) {
                    Row(Modifier.align(Alignment.TopStart).padding(start = 14.dp).offset { androidx.compose.ui.unit.IntOffset(0, (t.top - with(dens) { 46.dp.toPx() }).toInt()) }
                        .clip(RoundedCornerShape(50)).background(P.surface.copy(alpha = 0.8f)).border(1.dp, P.fg.copy(alpha = 0.18f), RoundedCornerShape(50))
                        .clickable { open("colores") }
                        .padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, null, tint = P.fg, modifier = Modifier.size(15.dp))
                        Text("Colores", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.padding(start = 6.dp, end = 2.dp))
                    }
                }
                if (style != "simple" && t != null) {
                    Row(Modifier.align(Alignment.TopEnd).padding(end = 14.dp).offset { androidx.compose.ui.unit.IntOffset(0, (t.top - with(dens) { 46.dp.toPx() }).toInt()) }.tourTarget(vm, "pedbg")
                        .clip(RoundedCornerShape(50)).background(P.surface.copy(alpha = 0.8f)).border(1.dp, P.fg.copy(alpha = 0.18f), RoundedCornerShape(50))
                        .clickable { if (style == "futur") open("efectos", "Qué se ve") else open("fondo") }
                        .padding(start = 10.dp, end = 8.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Wallpaper, null, tint = P.fg, modifier = Modifier.size(15.dp))
                        Text("Cambiar fondo", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.padding(start = 6.dp, end = 2.dp))
                    }
                }
            }
            // aún no eligió nada: una pista corta que se va sola
            var hint by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(4500); hint = false }
            // durante un tutorial no sale: el globo ya lo dice y la pista tapaba el borde de la portada
            androidx.compose.animation.AnimatedVisibility(hint && vm.tourStep < 0 && !vm.guiding, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 66.dp),
                enter = androidx.compose.animation.fadeIn(), exit = androidx.compose.animation.fadeOut()) {
                Text("Toca la parte que quieras cambiar", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                    modifier = Modifier.tourTarget(vm, "pedhint").clip(RoundedCornerShape(50)).background(P.surface.copy(alpha = 0.8f))
                        .padding(horizontal = 14.dp, vertical = 7.dp))
            }
        }
    }
}

/** Panel flotante y un poco transparente: deja ver el reproductor mientras cambias las opciones. */
@Composable
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
private fun PfxPanel(vm: MainVM, d: Data, where: String = "") {
    val p = d.st.pfx
    val style = d.st.playerStyle
    val cats = pedCats(style)
    val subs = pedSubs(vm.pedCat, style)
    val si = vm.pedSub.coerceIn(0, (subs.size - 1).coerceAtLeast(0))
    val sub = subs.getOrNull(si) ?: ""
    val shape = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(P.surface.copy(alpha = 0.985f)).border(1.dp, P.line.copy(alpha = 0.6f), shape)) {
        // paso a paso: qué parte va, cuántos pasos faltan y una frase de ayuda
        if (vm.guiding) {
            val part = cats.firstOrNull { it.first == vm.pedCat }?.second ?: ""
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$part · $sub", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(guideHint(vm.pedCat, sub), color = P.muted, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2)
                }
                Text("${vm.guideIx + 1}/${vm.guide.size}", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(start = 8.dp))
            }
            Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(P.line)) {
                Box(Modifier.fillMaxWidth((vm.guideIx + 1f) / vm.guide.size.coerceAtLeast(1)).height(3.dp).background(P.fg))
            }
        }
        // encabezado: SOLO la parte que tocaste (sus opciones) y «Listo» para terminarla
        if (!vm.guiding) {
            val cat = cats.firstOrNull { it.first == vm.pedCat }
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (cat != null) Icon(cat.third, null, tint = P.fg, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(cat?.second ?: "", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                    if (vm.pedNudge > 0) Text("Toca «Listo» para cambiar otra parte", color = P.fg, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // si tocan fuera sin «Listo», el botón salta dos veces para que lo vean
                val jump = remember { androidx.compose.animation.core.Animatable(1f) }
                val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                LaunchedEffect(vm.pedNudge) {
                    if (vm.pedNudge > 0) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        repeat(2) { jump.animateTo(1.18f, androidx.compose.animation.core.tween(110)); jump.animateTo(1f, androidx.compose.animation.core.tween(150)) }
                    }
                }
                // televisor: al abrir el panel, el control queda en «Listo» (si no, se quedaba en la fila de abajo, ya oculta)
                val listoFr = remember { androidx.compose.ui.focus.FocusRequester() }
                if (com.jdct.reproductor.Tv.isOn) LaunchedEffect(vm.pedCat) { kotlinx.coroutines.delay(200); runCatching { listoFr.requestFocus() } }
                Text("Listo", color = P.bg, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp,
                    modifier = Modifier.focusRequester(listoFr).tourTarget(vm, "pedcats").graphicsLayer { scaleX = jump.value; scaleY = jump.value }.clip(RoundedCornerShape(50)).background(P.fg)
                        .clickable { vm.pedOpen = false; vm.pedNudge = 0 }
                        .padding(horizontal = 18.dp, vertical = 9.dp))
            }
        }
        // estilo del reproductor: dentro de «Estilos»
        if (vm.pedCat == "estilos") Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp).tourTarget(vm, "pedstyle").clip(RoundedCornerShape(12.dp)).background(P.surface2).padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            STYLE_NAMES.forEach { (k, v) ->
                val on = style == k
                Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) P.fg else Color.Transparent)
                    .clickable { Store.updateSettings { it.copy(playerStyle = k) } }.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                    Text(v.first, color = if (on) P.bg else P.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                }
            }
        }
        // sub-temas de la categoría
        if (!vm.guiding && subs.size > 1)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            subs.forEachIndexed { k, l ->
                val on = k == si
                Text(l, color = if (on) P.bg else P.fg.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) P.fg else P.surface2.copy(alpha = 0.7f))
                        .clickable { vm.pedSub = k }.padding(horizontal = 14.dp, vertical = 7.dp))
            }
        }
        // pasos que se mueven con la música: botón para probar con la canción de verdad
        val reacts = vm.pedCat == "efectos" || (vm.pedCat == "portada" && sub in setOf("Con la música", "Borde", "Tamaño")) ||
            (vm.pedCat == "botones" && sub == "Movimiento") || (vm.pedCat == "barra" && sub == "Movimiento") || (vm.pedCat == "fondo" && sub in setOf("Movimiento", "Intensidad"))
        // con muchos efectos a la vez se ve recargado: un aviso suave
        val nFx = listOf(p.aura, p.cwave, p.rings, p.radial, p.orbits, p.rays, p.particles, p.burst, p.glitch).count { it }
        if (!vm.guiding && vm.pedCat == "efectos" && nFx >= 5) Text("Tienes $nFx efectos a la vez. Si se ve recargado, prueba un estilo listo en Estilos › Listos.",
            color = P.muted, fontSize = 11.5.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp))
        // opciones (una sola fila)
        val slider = sub in setOf("Tamaño", "Intensidad", "Desenfoque")
        // qué hacer y dónde mirar (antes solo se decía qué era la opción)
        if (vm.pedCat != "estilos" && vm.pedCat != "colores") {
            val what = when (vm.pedCat) { "portada" -> "la portada"; "efectos" -> if (sub in FONDO_SUBS) "el fondo" else "las luces"; "texto" -> "el texto"; "barra" -> "la barra"; "botones" -> "los botones"; "fondo" -> "el fondo"; "colores" -> "los colores"; else -> "el reproductor" }
            val look = when { where.startsWith("arriba") -> "mira arriba ↑"; where.startsWith("abajo") -> "mira abajo ↓"; else -> "mira $what" }
            Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text((if (slider) "Desliza y " else "Elige una y ") + look, color = P.muted, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
        if (vm.pedCat == "colores") key(sub) { ColorPane(sub, p, style); Box(Modifier.height(8.dp)) }
        else key(vm.pedCat, sub) {
            val hs = rememberScrollState()
            Box(Modifier.fillMaxWidth().height(100.dp)) {
                Row(
                    Modifier.fillMaxSize().tourTarget(vm, "pedopts")
                        .then(if (slider) Modifier else Modifier.horizontalScroll(hs))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = if (slider) Alignment.CenterVertically else Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) { PedOptions(vm, d, vm.pedCat, sub) }
                // hay más opciones a los lados: se nota con un degradado y una flecha (antes no se veía que había más)
                val scope = rememberCoroutineScope()
                val bg = P.surface
                if (!slider && hs.canScrollForward) Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(44.dp)
                    .background(Brush.horizontalGradient(listOf(bg.copy(alpha = 0f), bg)))
                    .clickable { scope.launch { hs.animateScrollTo((hs.value + 600).coerceAtMost(hs.maxValue)) } },
                    contentAlignment = Alignment.CenterEnd) {
                    Icon(Icons.Rounded.ChevronRight, "Más opciones", tint = P.fg, modifier = Modifier.padding(end = 2.dp).size(24.dp))
                }
                if (!slider && hs.canScrollBackward) Box(Modifier.align(Alignment.CenterStart).fillMaxHeight().width(36.dp)
                    .background(Brush.horizontalGradient(listOf(bg, bg.copy(alpha = 0f))))
                    .clickable { scope.launch { hs.animateScrollTo((hs.value - 600).coerceAtLeast(0)) } },
                    contentAlignment = Alignment.CenterStart) {
                    Icon(Icons.Rounded.ChevronLeft, "Opciones anteriores", tint = P.fg, modifier = Modifier.padding(start = 2.dp).size(24.dp))
                }
            }
        }
        if (vm.guiding) {
            val last = vm.guideIx >= vm.guide.size - 1
            val nextPart = vm.guide.drop(vm.guideIx + 1).firstOrNull { it.first != vm.pedCat } != null
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Btn("Atrás", "sec", modifier = Modifier.weight(1f)) { vm.guidePrev() }
                Btn(if (last) "Terminar" else "Siguiente", "pri", modifier = Modifier.weight(1.4f)) { vm.guideNext() }
            }
            if (!last && nextPart) Text("Saltar esta parte", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp).clip(RoundedCornerShape(50)).clickable { vm.guideSkipPart() }.padding(horizontal = 12.dp, vertical = 4.dp))
        }
    }
}

/** Frase corta de ayuda para cada paso del paso a paso. */
private fun guideHint(cat: String, sub: String): String = when (if (cat == "efectos" && sub in FONDO_SUBS) "fondo/$sub" else "$cat/$sub") {
    "portada/Forma" -> "Cuadrada, redonda o un disco que gira"
    "portada/Tamaño" -> "Con los efectos ya puestos, ajusta qué tan grande se ve la portada"
    "portada/Con la música" -> "Que lata, brille o tenga reflejo con el ritmo"
    "portada/Borde" -> "Un aro de luz alrededor de la portada"
    "portada/Al cambiar de canción" -> "Cómo entra la portada de la siguiente canción"
    "portada/Gestos" -> "Controlar el volumen y las canciones deslizando la portada"
    "efectos/Alrededor" -> "Luces y ondas que se mueven alrededor de la portada"
    "efectos/En la portada" -> "Movimientos de la portada con el ritmo"
    "efectos/Por la pantalla" -> "Chispas y explosiones por toda la pantalla"
    "efectos/Color" -> "De qué color son las luces"
    "efectos/Volumen" -> "Que los efectos crezcan cuando subes el volumen"
    "texto/Tipo de letra" -> "La forma de las letras del título"
    "texto/Título" -> "El tamaño del nombre de la canción"
    "texto/Color del título" -> "El color del nombre de la canción"
    "texto/Color de la letra" -> "El color de la letra de la canción"
    "texto/Color del karaoke" -> "El color con que se pinta lo que ya se cantó"
    "texto/Debajo del título" -> "Letra en vivo, karaoke y datos de la canción"
    "texto/Letra en vivo" -> "El tamaño de la letra debajo del título"
    "texto/Karaoke" -> "La letra se pinta mientras se canta"
    "barra/Tipo" -> "Cómo se ve la línea del tiempo de la canción"
    "barra/Movimiento" -> "Cómo se mueve la barra mientras suena la música"
    "barra/Color" -> "El color de lo que ya sonó"
    "barra/Tiempos" -> "Ver los minutos debajo de la barra"
    "barra/Indicador" -> "La marca de por dónde va la canción: raya, punto o nada"
    "botones/Movimiento" -> "Que el play respire, lata o suelte ondas; y que los botones reboten"
    "botones/Botón de play" -> "Redondo o cuadrado"
    "botones/Tamaño" -> "El tamaño del botón de play"
    "botones/Color del play" -> "El color del botón de play"
    "botones/Mostrar" -> "Qué botones se ven a los lados"
    "fondo/Qué se ve" -> "La portada, un degradado, un color o tu foto"
    "fondo/Detalles" -> "Toques encima del fondo: enciende los que quieras y apágalos cuando quieras"
    "fondo/Movimiento" -> "Quieto o moviéndose con la música"
    "fondo/Intensidad" -> "Qué tanto se nota el fondo"
    "fondo/Desenfoque" -> "Fondo nítido o borroso"
    else -> "Toca una opción y mira cómo queda"
}

/** Cuadrito de opción: dibujo arriba, nombre abajo; la elegida con borde y ✓. */
@Composable
private fun PTile(label: String, on: Boolean, onClick: () -> Unit, pv: @Composable () -> Unit) {
    Column(Modifier.width(68.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(top = 6.dp, bottom = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(54.dp)) {
            Box(Modifier.size(50.dp).align(Alignment.Center).clip(RoundedCornerShape(16.dp)).background(if (on) P.bg else P.surface2)
                .border(2.dp, if (on) P.fg else Color.Transparent, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) { pv() }
            if (on) Box(Modifier.align(Alignment.TopEnd).size(16.dp).clip(CircleShape).background(P.fg), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, tint = P.bg, modifier = Modifier.size(11.dp))
            }
        }
        Text(label, color = if (on) P.fg else P.muted, fontWeight = FontWeight.Bold, fontSize = capSp(11f), lineHeight = capSp(13f), maxLines = 2, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
fun IcTile(label: String, on: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) =
    PTile(label, on, onClick) { Icon(icon, null, tint = P.fg, modifier = Modifier.size(24.dp)) }

@Composable
private fun SwTile(label: String, on: Boolean, brush: Brush, onClick: () -> Unit) =
    PTile(label, on, onClick) { Box(Modifier.size(28.dp).clip(CircleShape).background(brush).border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)) }

@Composable
private fun Note(t: String) = Text(t, color = P.muted, fontSize = 11.5.sp, lineHeight = 15.sp, modifier = Modifier.width(140.dp).padding(start = 6.dp, top = 18.dp))

@Composable
private fun PedSlider(lo: String, hi: String, value: Int, range: ClosedFloatingPointRange<Float>, steps: Int, unit: String, set: (Int) -> Unit) {
    var v by remember(value) { mutableFloatStateOf(value.toFloat()) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(lo, color = P.muted, fontSize = 12.sp)
        Slider(v, { v = it; set(it.toInt()) }, valueRange = range, steps = steps,
            colors = SliderDefaults.colors(thumbColor = P.fg, activeTrackColor = P.fg, inactiveTrackColor = P.line),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        Text(hi, color = P.muted, fontSize = 12.sp)
        Text("${v.toInt()}$unit", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
    }
}

private fun tog(f: (Pfx) -> Pfx) = updatePfx(f)

@Composable
private fun PedOptions(vm: MainVM, d: Data, cat0: String, sub: String) {
    // en Futurista el fondo está dentro de «Fondo y efectos»: sus opciones son las de siempre
    val cat = if (cat0 == "efectos" && sub in FONDO_SUBS) "fondo" else cat0
    val p = d.st.pfx
    val style = d.st.playerStyle
    val ctx = LocalContext.current
    val grad = Brush.linearGradient(listOf(P.rose, P.amber))
    when (cat) {
        "estilos" -> when (sub) {
            "Listos" -> { val pk = presetOf(p)?.key; PFX_PRESETS.forEach { pr -> IcTile(pr.name, pk == pr.key, pr.icon) { updatePfx(pr.apply) } } }
            "Personalizados" -> {
                d.st.designs.forEach { dz ->
                    val on = dz.isCurrent(p, style)
                    IcTile(dz.name, on, Icons.Rounded.Palette) { if (on) vm.sheet = Sheet.DesignMenu(dz.id) else vm.useDesign(dz) }
                }
                IcTile("Guardar este", false, Icons.Rounded.AddCircleOutline) { vm.sheet = Sheet.DesignSave }
                IcTile("Recibir", false, Icons.Rounded.QrCodeScanner) { vm.scanParts.clear(); vm.scanTotal = 0; vm.scanRequest = true }
                if (d.st.designs.isNotEmpty()) IcTile("Según la hora", d.st.autoTime, Icons.Rounded.Schedule) { vm.sheet = Sheet.AutoDesign }
                if (d.st.designs.isNotEmpty()) Note("Toca el que está puesto para compartirlo o borrarlo")
            }
            else -> STYLE_NAMES.forEach { (k, v) ->
                IcTile(v.first, style == k, when (k) { "simple" -> Icons.Rounded.GraphicEq; "inter" -> Icons.Rounded.Waves; else -> Icons.Rounded.AutoAwesome }) {
                    Store.updateSettings { it.copy(playerStyle = k) }
                }
            }
        }
        "portada" -> when (sub) {
            "Con la música" -> {
                IcTile("Latido", p.beat, Icons.Rounded.MonitorHeart) { tog { it.copy(beat = !it.beat) } }
                IcTile("Aura", p.aura, Icons.Rounded.BlurCircular) { tog { it.copy(aura = !it.aura) } }
                IcTile("Glitch", p.glitch, Icons.Rounded.Splitscreen) { tog { it.copy(glitch = !it.glitch) } }
                IcTile("Reflejo", p.reflect, Icons.Rounded.Flip) { tog { it.copy(reflect = !it.reflect) } }
            }
            "Forma" -> {
                PTile("Cuadrada", p.shape == "square", { tog { it.copy(shape = "square") } }) { Box(Modifier.size(26.dp).clip(RoundedCornerShape(6.dp)).background(grad)) }
                PTile("Redonda", p.shape == "round", { tog { it.copy(shape = "round") } }) { Box(Modifier.size(28.dp).clip(CircleShape).background(grad)) }
                listOf("soft" to "Suave", "leaf" to "Hoja", "arch" to "Arco", "hexagon" to "Hexágono", "octagon" to "Octágono", "diamond" to "Rombo", "flower" to "Flor").forEach { (k, l) ->
                    PTile(l, p.shape == k, { tog { it.copy(shape = k) } }) { Box(Modifier.size(28.dp).clip(coverShape(p.copy(shape = k))).background(grad)) }
                }
                PTile("Vinilo", p.shape == "vinyl", { tog { it.copy(shape = "vinyl") } }) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xFF111111)), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(grad), contentAlignment = Alignment.Center) { Box(Modifier.size(4.dp).clip(CircleShape).background(Color(0xFF111111))) }
                    }
                }
            }
            "Tamaño" -> PedSlider("Pequeña", "Grande", p.cov, 40f..100f, 11, " %") { v -> updatePfx { it.copy(cov = v) } }
            "Gestos" -> {
                IcTile("Volumen", p.gestVol, Icons.Rounded.VolumeUp) { tog { it.copy(gestVol = !it.gestVol) } }
                IcTile("Cambiar", p.gestSwipe, Icons.Rounded.SwapHoriz) { tog { it.copy(gestSwipe = !it.gestSwipe) } }
                IcTile("Adelantar", p.gestHold, Icons.Rounded.FastForward) { tog { it.copy(gestHold = !it.gestHold) } }
                Note("Desliza la portada ↕ volumen, ↔ canción. Mantén presionada: x2")
            }
            "Borde" -> {
                IcTile("Aro de luz", p.glow, Icons.Rounded.RadioButtonUnchecked) { tog { it.copy(glow = !it.glow) } }
                IcTile("Reflejo", p.reflect, Icons.Rounded.Flip) { tog { it.copy(reflect = !it.reflect) } }
            }
            else -> listOf(
                Triple("none", "Nada", Icons.Rounded.Close), Triple("slide", "Deslizar", Icons.Rounded.ArrowForward),
                Triple("fade", "Desvanecer", Icons.Rounded.Gradient), Triple("zoom", "Zoom", Icons.Rounded.ZoomIn), Triple("spin", "Girar", Icons.Rounded.Refresh),
            ).forEach { (k, l, ic) -> IcTile(l, p.anim == k, ic) { updatePfx { it.copy(anim = k) }; vm.animDemo++ } }
        }
        "efectos" -> when (sub) {
            "Alrededor" -> {
                IcTile("Aura", p.aura, Icons.Rounded.BlurCircular) { tog { it.copy(aura = !it.aura) } }
                IcTile("Onda", p.cwave, Icons.Rounded.Waves) { tog { it.copy(cwave = !it.cwave) } }
                IcTile("Anillos", p.rings, Icons.Rounded.Adjust) { tog { it.copy(rings = !it.rings) } }
                IcTile("Barras", p.radial, Icons.Rounded.GraphicEq) { tog { it.copy(radial = !it.radial) } }
                IcTile("Órbitas", p.orbits, Icons.Rounded.ScatterPlot) { tog { it.copy(orbits = !it.orbits) } }
                IcTile("Rayos", p.rays, Icons.Rounded.Flare) { tog { it.copy(rays = !it.rays) } }
            }
            "En la portada" -> {
                IcTile("Latido", p.beat, Icons.Rounded.MonitorHeart) { tog { it.copy(beat = !it.beat) } }
                IcTile("Glitch", p.glitch, Icons.Rounded.Splitscreen) { tog { it.copy(glitch = !it.glitch) } }
            }
            "Por la pantalla" -> {
                IcTile("Chispas", p.particles, Icons.Rounded.Grain) { tog { it.copy(particles = !it.particles) } }
                IcTile("Explosión", p.burst, Icons.Rounded.Celebration) { tog { it.copy(burst = !it.burst) } }
            }
            "Volumen" -> {
                IcTile("Según el volumen", p.volFx, Icons.Rounded.VolumeUp) { tog { it.copy(volFx = !it.volFx) } }
                Note("Más volumen, más movimiento. Apágalo para que siempre se muevan igual")
            }
            else -> {
                IcTile("Portada", p.color == "auto", Icons.Rounded.Image) { tog { it.copy(color = "auto") } }
                PFX_COLORS.forEach { (k, c) -> SwTile(k.replaceFirstChar { it.uppercase() }, p.color == k, Brush.linearGradient(listOf(c.first, c.second))) { tog { it.copy(color = k) } } }
            }
        }
        "fondo" -> when (sub) {
            "Qué se ve" -> {
                IcTile("Portada", p.bgKind == "cover", Icons.Rounded.Image) { tog { it.copy(bgKind = "cover") } }
                SwTile("Degradado", p.bgKind == "gradient", Brush.linearGradient(listOf(P.rose, Color(0xFF3D2A6B)))) { tog { it.copy(bgKind = "gradient") } }
                SwTile("Color", p.bgKind == "color", androidx.compose.ui.graphics.SolidColor(PBG_COLORS[p.bgColor] ?: Color(0xFF120D22))) { tog { it.copy(bgKind = "color") } }
                IcTile("Mi foto", p.bgKind == "image", Icons.Rounded.AddPhotoAlternate) { if (BgImages.has(ctx, null)) tog { it.copy(bgKind = "image") } else vm.bgRequest = 0L }
                if (p.bgKind == "color") PBG_COLORS.forEach { (k, c) -> SwTile(k.replaceFirstChar { it.uppercase() }, p.bgColor == k, androidx.compose.ui.graphics.SolidColor(c)) { tog { it.copy(bgColor = k) } } }
                if (p.bgKind == "image") IcTile("Cambiar foto", false, Icons.Rounded.Image) { vm.bgRequest = 0L }
            }
            "Detalles" -> {
                // cada detalle se enciende o se apaga con un toque; «Ninguno» los quita todos
                IcTile("Ninguno", !(p.bgVignette || p.bgGlow || p.bgStars || p.bgGrain || p.bgPulse), Icons.Rounded.Block) {
                    tog { it.copy(bgVignette = false, bgGlow = false, bgStars = false, bgGrain = false, bgPulse = false) } }
                IcTile("Bordes oscuros", p.bgVignette, Icons.Rounded.Vignette) { tog { it.copy(bgVignette = !it.bgVignette) } }
                IcTile("Luz arriba", p.bgGlow, Icons.Rounded.WbSunny) { tog { it.copy(bgGlow = !it.bgGlow) } }
                IcTile("Estrellas", p.bgStars, Icons.Rounded.AutoAwesome) { tog { it.copy(bgStars = !it.bgStars) } }
                IcTile("Grano", p.bgGrain, Icons.Rounded.Grain) { tog { it.copy(bgGrain = !it.bgGrain) } }
                IcTile("Respira", p.bgPulse, Icons.Rounded.Air) { tog { it.copy(bgPulse = !it.bgPulse) } }
            }
            "Movimiento" -> {
                IcTile("Quieto", p.bgMode == "still", Icons.Rounded.Pause) { tog { it.copy(bgMode = "still") } }
                IcTile("Lento", p.bgMode == "slow", Icons.Rounded.SlowMotionVideo) { tog { it.copy(bgMode = "slow") } }
                IcTile("Ondas", p.bgMode == "waves", Icons.Rounded.Waves) { tog { it.copy(bgMode = "waves") } }
            }
            "Intensidad" -> PedSlider("Suave", "Fuerte", p.bgAmt, 20f..100f, 15, " %") { v -> updatePfx { it.copy(bgAmt = v) } }
            else -> PedSlider("Nítido", "Borroso", p.blur, 0f..40f, 19, "") { v -> updatePfx { it.copy(blur = v) } }
        }
        "barra" -> when (sub) {
            "Tipo" -> {
                IcTile("Ondas", p.bar == "wave", Icons.Rounded.Waves) { tog { it.copy(bar = "wave") } }
                if (style == "futur") IcTile("Espectro", p.bar == "spec", Icons.Rounded.Equalizer) { tog { it.copy(bar = "spec") } }
                IcTile("Línea", p.bar == "line", Icons.Rounded.HorizontalRule) { tog { it.copy(bar = "line") } }
                IcTile("Espejo", p.bar == "mirror", Icons.Rounded.Flip) { tog { it.copy(bar = "mirror") } }
                IcTile("Puntos", p.bar == "dots", Icons.Rounded.MoreHoriz) { tog { it.copy(bar = "dots") } }
                IcTile("Bloques", p.bar == "blocks", Icons.Rounded.ViewWeek) { tog { it.copy(bar = "blocks") } }
                IcTile("Montaña", p.bar == "hill", Icons.Rounded.Landscape) { tog { it.copy(bar = "hill") } }
                IcTile("Gruesa", p.bar == "thick", Icons.Rounded.LinearScale) { tog { it.copy(bar = "thick") } }
                IcTile("Neón", p.bar == "neon", Icons.Rounded.Bolt) { tog { it.copy(bar = "neon") } }
            }
            "Movimiento" -> {
                IcTile("Quieta", p.barAnim == "none", Icons.Rounded.Pause) { tog { it.copy(barAnim = "none") } }
                IcTile("Al ritmo", p.barAnim == "beat", Icons.Rounded.MonitorHeart) { tog { it.copy(barAnim = "beat") } }
                IcTile("Ola", p.barAnim == "flow", Icons.Rounded.Waves) { tog { it.copy(barAnim = "flow") } }
                IcTile("Baila", p.barAnim == "dance", Icons.Rounded.GraphicEq) { tog { it.copy(barAnim = "dance") } }
                IcTile("Respira", p.barAnim == "breathe", Icons.Rounded.Air) { tog { it.copy(barAnim = "breathe") } }
                IcTile("Brillo", p.barAnim == "shine", Icons.Rounded.Flare) { tog { it.copy(barAnim = "shine") } }
                Note(if (p.bar in setOf("line", "thick", "neon") && p.barAnim in setOf("flow", "dance")) "Ola y Baila se notan en las barras con ondas (Ondas, Espejo, Puntos, Bloques, Montaña)" else "Se mueve mientras suena la música; en pausa queda quieta")
            }
            "Indicador" -> {
                if (style != "simple") IcTile("Raya", p.barHead == "line", Icons.Rounded.HorizontalRule) { tog { it.copy(barHead = "line") } }
                IcTile("Punto", p.barHead == "dot" || (style == "simple" && p.barHead == "line"), Icons.Rounded.RadioButtonUnchecked) { tog { it.copy(barHead = "dot") } }
                IcTile("Nada", p.barHead == "none", Icons.Rounded.Close) { tog { it.copy(barHead = "none") } }
            }
            "Color" -> {
                SwTile(if (style == "futur") "Portada" else "Del tema", p.barColor == "auto", grad) { tog { it.copy(barColor = "auto") } }
                TEXT_PALETTE.forEach { (hex, name) -> SwTile(name, p.barColor.equals(hex, true), androidx.compose.ui.graphics.SolidColor(pfxColor(hex, Color.White))) { tog { it.copy(barColor = hex) } } }
            }
            else -> {
                IcTile("Ver tiempos", p.barTimes, Icons.Rounded.Schedule) { tog { it.copy(barTimes = !it.barTimes) } }
                Note("Lo que va y lo que dura la canción, debajo de la barra")
            }
        }
        "botones" -> when (sub) {
            "Movimiento" -> {
                IcTile("Quieto", p.playAnim == "none", Icons.Rounded.Pause) { tog { it.copy(playAnim = "none") } }
                IcTile("Respira", p.playAnim == "pulse", Icons.Rounded.BlurCircular) { tog { it.copy(playAnim = "pulse") } }
                IcTile("Al ritmo", p.playAnim == "beat", Icons.Rounded.MonitorHeart) { tog { it.copy(playAnim = "beat") } }
                IcTile("Ondas", p.playAnim == "ripple", Icons.Rounded.Adjust) { tog { it.copy(playAnim = "ripple") } }
                IcTile("Brillo", p.playAnim == "glow", Icons.Rounded.Flare) { tog { it.copy(playAnim = "glow") } }
                IcTile("Gira", p.playAnim == "spin", Icons.Rounded.Autorenew) { tog { it.copy(playAnim = "spin") } }
                IcTile("Órbita", p.playAnim == "orbit", Icons.Rounded.TrackChanges) { tog { it.copy(playAnim = "orbit") } }
                IcTile("Latido", p.playAnim == "heartbeat", Icons.Rounded.Favorite) { tog { it.copy(playAnim = "heartbeat") } }
                IcTile("Balanceo", p.playAnim == "wobble", Icons.Rounded.Vibration) { tog { it.copy(playAnim = "wobble") } }
                IcTile("Flota", p.playAnim == "float", Icons.Rounded.Air) { tog { it.copy(playAnim = "float") } }
                IcTile("Rebote", p.btnBounce, Icons.Rounded.TouchApp) { tog { it.copy(btnBounce = !it.btnBounce) } }
            }
            "Tamaño" -> listOf(Triple("s", "Chico", 22), Triple("m", "Normal", 30), Triple("l", "Grande", 38)).forEach { (k, l, z) ->
                PTile(l, p.btnSize == k, { tog { it.copy(btnSize = k) } }) {
                    Box(Modifier.size(z.dp).clip(playShape(p.playShape)).background(grad), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayArrow, null, tint = P.ink, modifier = Modifier.size(z.dp * 0.6f))
                    }
                }
            }
            "Botón de play" -> {
                listOf("circle" to "Círculo", "square" to "Cuadrado", "soft" to "Suave", "leaf" to "Hoja", "shield" to "Escudo",
                    "hexagon" to "Hexágono", "octagon" to "Octágono", "diamond" to "Rombo", "flower" to "Flor", "star" to "Estrella").forEach { (k, l) ->
                    PTile(l, p.playShape == k, { tog { it.copy(playShape = k) } }) {
                        Box(Modifier.size(32.dp).clip(playShape(k)).background(grad), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, tint = P.ink, modifier = Modifier.size(17.dp)) }
                    }
                }
            }
            "Color del play" -> {
                SwTile(if (style == "futur") "Portada" else "Del tema", p.playColor == "auto", grad) { tog { it.copy(playColor = "auto") } }
                SwTile("Blanco", p.playColor == "white", androidx.compose.ui.graphics.SolidColor(Color.White)) { tog { it.copy(playColor = "white") } }
                SwTile("Gris", p.playColor == "gray", androidx.compose.ui.graphics.SolidColor(Color(0xFF55525C))) { tog { it.copy(playColor = "gray") } }
                TEXT_PALETTE.filter { it.first != "#FFFFFF" && it.first != "#9A96A3" }.forEach { (hex, name) ->
                    SwTile(name, p.playColor.equals(hex, true), androidx.compose.ui.graphics.SolidColor(pfxColor(hex, Color.White))) { tog { it.copy(playColor = hex) } }
                }
            }
            "Los demás" -> {
                listOf(Triple("plain", "Solo íconos", Icons.Rounded.SkipNext), Triple("bg", "Con fondo", Icons.Rounded.RadioButtonUnchecked),
                    Triple("color", "Color del play", Icons.Rounded.Palette), Triple("glow", "Con brillo", Icons.Rounded.Flare)).forEach { (k, l, ic) ->
                    IcTile(l, p.btnStyle == k, ic) { tog { it.copy(btnStyle = k) } }
                }
                Note("Aleatorio, anterior, siguiente y repetir: los íconos no cambian, solo el color y el efecto")
            }
            "Mostrar" -> {
                IcTile("Aleatorio", !p.hideShuf, Icons.Rounded.Shuffle) { tog { it.copy(hideShuf = !it.hideShuf) } }
                IcTile("Repetir", !p.hideRep, Icons.Rounded.Repeat) { tog { it.copy(hideRep = !it.hideRep) } }
            }
            else -> {
                IcTile("Reloj grande", p.clock, Icons.Rounded.Schedule) { tog { it.copy(clock = !it.clock) } }
                Note("Se ve arriba cuando el candado está puesto")
            }
        }
        else -> when (sub) {
            "Tipo de letra" -> listOf("moderna" to "Moderna", "clasica" to "Clásica", "condensada" to "Condensada", "manuscrita" to "Manuscrita").forEach { (k, l) ->
                PTile(l, p.font == k, { tog { it.copy(font = k) } }) { Text("Aa", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, fontFamily = pfxFont(Pfx(font = k))) }
            }
            "Título" -> listOf(Triple("s", "Chico", 13), Triple("m", "Normal", 18), Triple("l", "Grande", 25)).forEach { (k, l, z) ->
                PTile(l, p.titleSize == k, { tog { it.copy(titleSize = k) } }) { Text("A", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = z.sp) }
            }
            "Color del título", "Color de la letra", "Color del karaoke" -> {
                val cur = when (sub) { "Color del título" -> p.titleColor; "Color de la letra" -> p.lyrColor; else -> p.karaColor }
                val set: (String) -> Unit = { c -> tog { when (sub) { "Color del título" -> it.copy(titleColor = c); "Color de la letra" -> it.copy(lyrColor = c); else -> it.copy(karaColor = c) } } }
                IcTile("Normal", cur == "auto", Icons.Rounded.FormatColorReset) { set("auto") }
                TEXT_PALETTE.forEach { (hex, name) -> SwTile(name, cur.equals(hex, true), androidx.compose.ui.graphics.SolidColor(pfxColor(hex, Color.White))) { set(hex) } }
            }
            "Debajo del título" -> {
                IcTile("Letra en vivo", p.liveLyr, Icons.Rounded.Subject) { tog { it.copy(liveLyr = !it.liveLyr) } }
                IcTile("Karaoke", p.karaoke, Icons.Rounded.Mic) { tog { it.copy(karaoke = !it.karaoke) } }
                IcTile("Datos", p.info, Icons.Rounded.InsertDriveFile) { tog { it.copy(info = !it.info) } }
            }
            "Karaoke" -> {
                IcTile("Karaoke", p.karaoke, Icons.Rounded.Mic) { tog { it.copy(karaoke = !it.karaoke) } }
                Note("La letra se va pintando de color mientras se canta")
            }
            "Letra en vivo" -> listOf(Triple("s", "Chica", 13), Triple("m", "Normal", 16), Triple("l", "Grande", 19)).forEach { (k, l, z) ->
                PTile(l, p.lyrSz == k, { tog { it.copy(lyrSz = k) } }) { Text("A", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = z.sp) }
            }
            else -> {
                IcTile("Ondas", p.bar == "wave", Icons.Rounded.Waves) { tog { it.copy(bar = "wave") } }
                IcTile("Espectro", p.bar == "spec", Icons.Rounded.Equalizer) { tog { it.copy(bar = "spec") } }
                IcTile("Línea", p.bar == "line", Icons.Rounded.HorizontalRule) { tog { it.copy(bar = "line") } }
                IcTile("Espejo", p.bar == "mirror", Icons.Rounded.Flip) { tog { it.copy(bar = "mirror") } }
                IcTile("Puntos", p.bar == "dots", Icons.Rounded.MoreHoriz) { tog { it.copy(bar = "dots") } }
                IcTile("Bloques", p.bar == "blocks", Icons.Rounded.ViewWeek) { tog { it.copy(bar = "blocks") } }
                IcTile("Montaña", p.bar == "hill", Icons.Rounded.Landscape) { tog { it.copy(bar = "hill") } }
                IcTile("Gruesa", p.bar == "thick", Icons.Rounded.LinearScale) { tog { it.copy(bar = "thick") } }
                IcTile("Neón", p.bar == "neon", Icons.Rounded.Bolt) { tog { it.copy(bar = "neon") } }
            }
        }
    }
}
