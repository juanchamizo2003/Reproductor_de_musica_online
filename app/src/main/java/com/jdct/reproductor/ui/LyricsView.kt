package com.jdct.reproductor.ui

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.LrcLine
import com.jdct.reproductor.data.Lyrics
import com.jdct.reproductor.data.Song
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/*
 * Diseño de la letra: la línea que suena en el centro y más grande, las demás se desvanecen y desenfocan según
 * lo lejos que estén, fondo con la portada desenfocada, puntos animados en las partes sin voz, duetos a cada lado,
 * y si deslizas con el dedo deja de seguir la canción (con un botón para volver).
 */

/** Tamaños de letra (⋮ › Tamaño de letra). */
val LYR_SIZES = listOf(17.sp, 20.sp, 24.sp)

/** Fondo de la letra: la portada muy desenfocada y oscurecida, con un brillo de sus colores que se mueve despacio. */
@Composable
fun LyricsBackdrop(s: Song, c1: Color, c2: Color) {
    val blurOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    Cover(s, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.3f; scaleY = 1.3f }
        .then(if (blurOk) Modifier.blur(38.dp, BlurredEdgeTreatment.Unbounded) else Modifier), radius = 0.dp, px = 48)
    val t = rememberInfiniteTransition(label = "fondoLetra")
    val a = t.animateFloat(0f, 1f, infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse), label = "mov")
    // (sin desenfoque, en Android 11 o menos, se oscurece un poco más para que la portada no distraiga)
    val bg = P.bg
    // con el tema claro, la portada se aclara más: si no, la letra gris se confundía con los colores de fondo
    val scrim = when { bg.luminance() > 0.5f -> if (blurOk) 0.74f else 0.84f; blurOk -> 0.6f; else -> 0.74f }
    Box(Modifier.fillMaxSize().drawBehind {
        drawRect(bg.copy(alpha = scrim))
        val w = size.width; val h = size.height; val k = a.value
        val p1 = Offset(w * (0.15f + 0.6f * k), h * (0.18f + 0.1f * k))
        val p2 = Offset(w * (0.85f - 0.6f * k), h * (0.85f - 0.1f * k))
        drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = 0.28f), Color.Transparent), p1, w * 0.75f), w * 0.75f, p1)
        drawCircle(Brush.radialGradient(listOf(c2.copy(alpha = 0.22f), Color.Transparent), p2, w * 0.7f), w * 0.7f, p2)
    })
}

/** Las líneas se desvanecen arriba y abajo en vez de cortarse en seco. */
fun Modifier.fadeEdges(top: Float = 0.12f, bottom: Float = 0.12f): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(0f to Color.Transparent, top to Color.Black, 1f - bottom to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }

/** Pantalla completa: arriba la portada pequeña con el título, para saber qué suena. */
@Composable
fun LyricsFullHeader(s: Song) {
    val tv = com.jdct.reproductor.Tv.isOn
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(s, Modifier.size(if (tv) 56.dp else 44.dp), radius = 10.dp, px = 160)
        Column(Modifier.padding(start = 14.dp).weight(1f)) {
            Text(s.title, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = if (tv) 19.sp else 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(s.artist, color = P.fg.copy(alpha = 0.6f), fontWeight = FontWeight.SemiBold, fontSize = if (tv) 15.sp else 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Pantalla completa: barra fina de tiempo abajo (sin botones: se maneja con el control o tocando afuera) */
@Composable
fun LyricsFullProgress(vm: MainVM) {
    val dur = vm.durMs.coerceAtLeast(1L)
    val pos = vm.posMs.coerceIn(0L, dur)
    fun t(ms: Long) = "${ms / 60000}:${((ms / 1000) % 60).toString().padStart(2, '0')}"
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(t(pos), color = P.fg.copy(alpha = 0.65f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Box(Modifier.padding(horizontal = 12.dp).weight(1f).height(4.dp).clip(RoundedCornerShape(50)).background(P.fg.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(pos.toFloat() / dur).clip(RoundedCornerShape(50)).background(P.fg.copy(alpha = 0.85f)))
        }
        Text(t(vm.durMs.coerceAtLeast(0L)), color = P.fg.copy(alpha = 0.65f), fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

private fun isGap(t: String) = t.isBlank() || t.trim().all { it == '♪' || it == '♫' || it == '…' || it == '.' || it == ' ' }

/** «Volver a la línea actual»: sale cuando deslizas la letra con el dedo. */
@Composable
private fun BackToNow(mod: Modifier, onClick: () -> Unit) {
    Row(mod.clip(RoundedCornerShape(50)).background(P.fg).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.MyLocation, null, tint = P.bg, modifier = Modifier.size(16.dp))
        Text("Volver a la línea actual", color = P.bg, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
    }
}

/** Letra con tiempos. */
@Composable
fun SyncedLyricsView(vm: MainVM, l: Lyrics, kara: Color?, lineColor: Color, center: Boolean, fs: TextUnit) {
    // si la voz tarda en entrar, unos puntos arriba van marcando cuánto falta
    val lines = remember(l) { if (l.lines.isNotEmpty() && l.lines[0].ms > 3500 && !isGap(l.lines[0].text)) listOf(LrcLine(0, "")) + l.lines else l.lines }
    // dueto: con dos voces o más marcadas, cada una va a su lado
    val duet = remember(l) { l.lines.map { it.voice }.filter { it in 1..3 }.distinct().size >= 2 }
    val live = rememberLivePos(vm)
    // solo se vuelve a armar la lista cuando cambia la línea (la posición se lee donde hace falta)
    val active by remember(lines) { derivedStateOf { lines.indexOfLast { it.ms <= live.value + 150 } } }
    val st = rememberLazyListState()
    var follow by remember(l) { mutableStateOf(true) }
    var snapped by remember(l) { mutableStateOf(false) }
    val dragged by st.interactionSource.collectIsDraggedAsState()
    // televisor: con el control se elige una línea (▲▼) y OK salta a esa parte
    val tv = com.jdct.reproductor.Tv.isOn
    var cursor by remember(l) { mutableStateOf<Int?>(null) }
    var focused by remember { mutableStateOf(false) }
    // si la letra tenía el foco y se volvió a armar (al cambiar a pantalla completa), lo recupera
    val lyrFr = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(vm.lyrMenu, vm.lyrFull) {
        if (tv && (vm.lyrFocused || vm.lyrRefocus) && !vm.lyrMenu) for (w in listOf(60L, 200L, 400L, 700L)) { delay(w); if (focused) break; runCatching { lyrFr.requestFocus() } }
        if (focused) vm.lyrRefocus = false
    }
    LaunchedEffect(vm.lyrFull) { if (!vm.lyrFull) cursor = null }
    // sin tocar el control unos segundos, vuelve a seguir la canción
    LaunchedEffect(cursor) { if (cursor != null) { delay(15000); cursor = null } }
    LaunchedEffect(dragged) { if (dragged) follow = false }
    // al soltar, a los 6 segundos vuelve sola a la línea que suena
    LaunchedEffect(follow, dragged) { if (!follow && !dragged) { delay(6000); follow = true } }
    val keys = if (!tv) Modifier else Modifier
        .focusRequester(lyrFr)
        .onFocusChanged { focused = it.isFocused; vm.lyrFocused = it.isFocused || vm.lyrMenu }
        .onPreviewKeyEvent { e ->
            // OK se atiende al soltarlo: al entrar o salir de la pantalla completa la letra se vuelve a armar,
            // y el «soltar» caía en otro botón (cerraba el reproductor y te dejaba en la biblioteca)
            val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
            if (ok && e.type == KeyEventType.KeyDown) return@onPreviewKeyEvent true
            if (e.type != (if (ok) KeyEventType.KeyUp else KeyEventType.KeyDown)) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                    val c = cursor
                    when {
                        !vm.lyrFull -> { vm.lyrRefocus = true; vm.lyrFull = true }
                        c != null -> { vm.seek(lines[c].ms); cursor = null; follow = true }
                        else -> { vm.lyrRefocus = true; vm.lyrFull = false }
                    }
                    true
                }
                Key.DirectionUp -> if (vm.lyrFull) { cursor = ((cursor ?: active) - 1).coerceAtLeast(0); true } else false
                Key.DirectionDown -> if (vm.lyrFull) { cursor = ((cursor ?: active.coerceAtLeast(0)) + 1).coerceAtMost(lines.lastIndex); true } else { vm.lyrMenu = true; true }
                Key.Menu -> { vm.lyrMenu = true; true }
                else -> false
            }
        }
        .focusable()
        .then(if (focused) Modifier.border(2.dp, P.fg.copy(alpha = 0.85f), RoundedCornerShape(20.dp)) else Modifier)
    BoxWithConstraints(Modifier.fillMaxSize().then(keys)) {
        val half = maxHeight / 2
        // la línea que suena (o la elegida con el control) queda en el centro, con un deslizamiento suave
        LaunchedEffect(active, follow, maxHeight, cursor) {
            if (!follow && cursor == null) return@LaunchedEffect
            val target = (cursor ?: active).coerceAtLeast(0)
            fun delta(): Float? {
                val info = st.layoutInfo
                val it = info.visibleItemsInfo.firstOrNull { it.index == target } ?: return null
                val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
                return (it.offset + it.size / 2 - mid).toFloat()
            }
            if (!snapped) {
                runCatching { st.scrollToItem(target) }
                delta()?.let { runCatching { st.scrollBy(it) } }
                snapped = true
                return@LaunchedEffect
            }
            val d = delta()
            if (d == null) { runCatching { st.scrollToItem(target) }; delta()?.let { runCatching { st.scrollBy(it) } } }
            else runCatching { kotlinx.coroutines.withContext(ForcedMotion) { st.animateScrollBy(d, tween(420, easing = FastOutSlowInEasing)) } }
        }
        LazyColumn(state = st,
            modifier = Modifier.fillMaxSize().fadeEdges(0.16f, 0.2f)
                .then(if (tv) Modifier else Modifier.clickable { if (vm.lyrFull) vm.lyrFull = false else vm.lyrMode = false }),
            userScrollEnabled = !tv,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = half)) {
            itemsIndexed(lines) { i, line ->
                val a = active
                val prev = lines.getOrNull(i - 1)
                // más aire entre estrofas: después de una pausa larga o de una parte sin voz
                val stanza = prev != null && (isGap(prev.text) || line.ms - prev.ms > 7000) && !isGap(line.text)
                LyricLine(vm, lines, i, line, i == a, kotlin.math.abs(i - a), i < a, follow && cursor == null, live, kara, lineColor,
                    if (line.text.length > 42) fs * 0.86f else fs, center, duet, stanza, picked = i == cursor)
            }
        }
        if (!follow && !tv) BackToNow(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)) { follow = true }
        // televisor: cómo se usa con el control
        // la ayuda del control sale solo un momento al llegar a la letra (antes se quedaba fija)
        var hint by remember { mutableStateOf(false) }
        LaunchedEffect(focused, vm.lyrFull) { hint = focused; if (focused) { delay(2500); hint = false } }
        if (tv && hint) Text(if (vm.lyrFull) "▲ ▼ elige una línea  ·  OK salta ahí" else "OK pantalla completa  ·  ▼ opciones",
            color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).clip(RoundedCornerShape(50)).background(P.bg.copy(alpha = 0.75f)).padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

@Composable
private fun LyricLine(vm: MainVM, lines: List<LrcLine>, i: Int, line: LrcLine, isActive: Boolean, dist: Int, past: Boolean, follow: Boolean,
                      live: State<Long>, kara: Color?, lineColor: Color, fs: TextUnit, center: Boolean, duet: Boolean, stanza: Boolean, picked: Boolean = false) {
    val vc = VOICE_COLORS[line.voice]
    val lc = readable(vc ?: lineColor, P.bg)
    // la que suena crece un poco; las demás se apagan (las ya cantadas más que las que vienen) y se desenfocan con la distancia
    val sc by animF(if (isActive) 1f else 0.9f, tween(320, easing = FastOutSlowInEasing))
    val targetA = when {
        isActive || picked -> 1f
        !follow -> 0.7f
        else -> ((if (past) 0.4f else 0.62f) - (dist - 1).coerceAtLeast(0) * 0.07f).coerceAtLeast(0.16f)
    }
    val al by animF(targetA, tween(320))
    // el desenfoque por línea traba el movimiento en los TV box (poca potencia): ahí no se usa
    val bl = if (com.jdct.reproductor.Tv.isOn) 0.dp else animF(if (isActive || !follow) 0f else (dist - 1).coerceIn(0, 4) * 0.8f, tween(320)).value.dp
    val side = when {
        duet && line.voice == 2 -> 2
        duet && line.voice == 9 -> 1
        duet -> 0
        center -> 1
        else -> 0
    }
    val hAlign = when (side) { 2 -> Alignment.End; 1 -> Alignment.CenterHorizontally; else -> Alignment.Start }
    val tAlign = when (side) { 2 -> TextAlign.End; 1 -> TextAlign.Center; else -> TextAlign.Start }
    val ox = when (side) { 2 -> 1f; 1 -> 0.5f; else -> 0f }
    Column(Modifier.fillMaxWidth()
        .then(if (vm.lyrFull && !com.jdct.reproductor.Tv.isOn) Modifier.clickable { vm.seek(line.ms) } else Modifier)
        .padding(top = if (stanza) 16.dp else 0.dp)
        // la línea elegida con el control se marca con un fondo suave
        .then(if (picked) Modifier.clip(RoundedCornerShape(12.dp)).background(P.fg.copy(alpha = 0.16f)) else Modifier)
        .padding(top = 8.dp, bottom = 8.dp, start = if (picked) 10.dp else 0.dp, end = if (picked) 10.dp else 0.dp)
        .graphicsLayer { scaleX = sc; scaleY = sc; alpha = al; transformOrigin = TransformOrigin(ox, 0.5f) }
        .then(if (bl > 0.3.dp) Modifier.blur(bl, BlurredEdgeTreatment.Unbounded) else Modifier),
        horizontalAlignment = hAlign) {
        if (isGap(line.text)) {
            val next = lines.getOrNull(i + 1)?.ms ?: (line.ms + 4000)
            GapDots(isActive, lc) {
                when {
                    isActive -> ((live.value - line.ms).toFloat() / (next - line.ms).coerceAtLeast(600)).coerceIn(0f, 1f)
                    past -> 1f
                    else -> 0f
                }
            }
        } else {
            val ann = if (isActive && kara != null) karaText(line.text, karaProgress(lines, i, live.value), readable(vc ?: kara, P.bg), lc.copy(alpha = 0.45f))
                else AnnotatedString(line.text)
            Text(ann, textAlign = tAlign, modifier = Modifier.fillMaxWidth(if (duet && side != 1) 0.86f else 1f),
                style = karaStyle(null, lc, if (isActive) FontWeight.ExtraBold else FontWeight.Bold, fs, fs * 1.22f))
        }
    }
}

/** Parte sin voz: tres puntos que se llenan según lo que falta para que vuelva a cantar. */
@Composable
private fun GapDots(active: Boolean, color: Color, progress: () -> Float) {
    val t = rememberInfiniteTransition(label = "puntos")
    val breath = t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "resp")
    Canvas(Modifier.width(78.dp).height(26.dp)) {
        val p = progress()
        val r = size.height * 0.26f
        val gap = size.width / 3f
        for (k in 0..2) {
            val f = (p * 3f - k).coerceIn(0f, 1f)
            val grow = if (active) 1f + 0.18f * breath.value * (if (f in 0.01f..0.99f) 1f else 0.4f) else 1f
            val c = Offset(gap * k + gap / 2f, size.height / 2f)
            drawCircle(color.copy(alpha = 0.25f + 0.75f * f), r * grow, c)
        }
    }
}

/** Letra sin tiempos: estrofas separadas, el coro marcado y se desplaza sola según avanza la canción. */
@Composable
fun PlainLyricsView(vm: MainVM, l: Lyrics, lineColor: Color, center: Boolean, fs: TextUnit) {
    val paras = remember(l) { l.text.split(Regex("""\n\s*\n""")).map { it.trim() }.filter { it.isNotEmpty() } }
    // coro: la estrofa que se repite
    val chorus = remember(paras) {
        fun key(p: String) = p.lowercase().filter { it.isLetterOrDigit() }
        paras.groupingBy { key(it) }.eachCount().filter { it.value >= 2 && it.key.length > 12 }.keys.let { ks -> paras.map { key(it) in ks } }
    }
    val sc = rememberScrollState()
    var follow by remember(l) { mutableStateOf(true) }
    val dragged by sc.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) follow = false }
    LaunchedEffect(follow, dragged) { if (!follow && !dragged) { delay(8000); follow = true } }
    val live = rememberLivePos(vm)
    val lc = readable(lineColor, P.bg)
    // televisor: OK abre la pantalla completa; ahí ▲▼ mueven la letra
    val tv = com.jdct.reproductor.Tv.isOn
    var focused by remember { mutableStateOf(false) }
    // si la letra tenía el foco y se volvió a armar (al cambiar a pantalla completa), lo recupera
    val lyrFr = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(vm.lyrMenu, vm.lyrFull) {
        if (tv && (vm.lyrFocused || vm.lyrRefocus) && !vm.lyrMenu) for (w in listOf(60L, 200L, 400L, 700L)) { delay(w); if (focused) break; runCatching { lyrFr.requestFocus() } }
        if (focused) vm.lyrRefocus = false
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val keys = if (!tv) Modifier else Modifier
        .focusRequester(lyrFr)
        .onFocusChanged { focused = it.isFocused; vm.lyrFocused = it.isFocused || vm.lyrMenu }
        .onPreviewKeyEvent { e ->
            // OK se atiende al soltarlo: al entrar o salir de la pantalla completa la letra se vuelve a armar,
            // y el «soltar» caía en otro botón (cerraba el reproductor y te dejaba en la biblioteca)
            val ok = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter
            if (ok && e.type == KeyEventType.KeyDown) return@onPreviewKeyEvent true
            if (e.type != (if (ok) KeyEventType.KeyUp else KeyEventType.KeyDown)) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { vm.lyrRefocus = true; vm.lyrFull = !vm.lyrFull; true }
                Key.DirectionUp, Key.DirectionDown -> if (vm.lyrFull) {
                    follow = false
                    val step = if (e.key == Key.DirectionUp) -260 else 260
                    scope.launch { kotlinx.coroutines.withContext(ForcedMotion) { sc.animateScrollTo((sc.value + step).coerceIn(0, sc.maxValue)) } }
                    true
                } else if (e.key == Key.DirectionDown) { vm.lyrMenu = true; true } else false
                Key.Menu -> { vm.lyrMenu = true; true }
                else -> false
            }
        }
        .focusable()
        .then(if (focused) Modifier.border(2.dp, P.fg.copy(alpha = 0.85f), RoundedCornerShape(20.dp)) else Modifier)
    // estrofa que va sonando, calculada por el largo de cada una (la letra suele empezar tras la intro y acabar antes)
    val cum = remember(paras) {
        val w = paras.map { it.length.coerceAtLeast(20).toFloat() }
        val tot = w.sum().coerceAtLeast(1f)
        var acc = 0f
        w.map { acc += it; acc / tot }
    }
    val cur by androidx.compose.runtime.remember(paras, cum) {
        androidx.compose.runtime.derivedStateOf {
            val dur = vm.durMs
            if (dur <= 0 || paras.isEmpty()) 0
            else {
                val f = ((live.value.toFloat() / dur - 0.07f) / 0.86f).coerceIn(0f, 0.9999f)
                cum.indexOfFirst { f < it }.coerceAtLeast(0)
            }
        }
    }
    // dónde queda cada estrofa (para centrar la que suena)
    val tops = remember(l) { androidx.compose.runtime.mutableStateMapOf<Int, Pair<Int, Int>>() }
    BoxWithConstraints(Modifier.fillMaxSize().then(keys)) {
        val hPx = constraints.maxHeight
        val padTop = hPx / 3
        LaunchedEffect(follow, cur, tops.size, sc.maxValue) {
            if (!follow) return@LaunchedEffect
            val (y, h) = tops[cur] ?: return@LaunchedEffect
            val target = (padTop + y + h / 2 - hPx / 2).coerceIn(0, sc.maxValue)
            if (kotlin.math.abs(target - sc.value) > 4) runCatching { kotlinx.coroutines.withContext(ForcedMotion) { sc.animateScrollTo(target, tween(500, easing = androidx.compose.animation.core.FastOutSlowInEasing)) } }
        }
        Column(Modifier.fillMaxSize().fadeEdges(0.14f, 0.2f)
            .then(if (tv) Modifier else Modifier.clickable { if (vm.lyrFull) vm.lyrFull = false else vm.lyrMode = false })
            .verticalScroll(sc).padding(horizontal = 22.dp)
            .padding(top = with(androidx.compose.ui.platform.LocalDensity.current) { padTop.toDp() }, bottom = with(androidx.compose.ui.platform.LocalDensity.current) { (hPx / 2).toDp() }),
            horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(30.dp)) {
            paras.forEachIndexed { k, p ->
                val on = k == cur
                val a by animF(
                    when { on -> 1f; k < cur -> 0.32f; else -> (0.55f - 0.08f * (k - cur - 1)).coerceAtLeast(0.3f) }, tween(350))
                val s by animF(if (on) 1f else 0.94f, tween(350))
                Column(Modifier.fillMaxWidth()
                    .onGloballyPositioned { tops[k] = it.positionInParent().y.toInt() to it.size.height }
                    .graphicsLayer {
                        alpha = a; scaleX = s; scaleY = s
                        transformOrigin = TransformOrigin(if (center) 0.5f else 0f, 0.5f)
                    },
                    horizontalAlignment = if (center) Alignment.CenterHorizontally else Alignment.Start) {
                    if (chorus[k]) Text("CORO", color = lc.copy(alpha = 0.7f), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, letterSpacing = 2.sp,
                        modifier = Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(50)).background(lc.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 3.dp))
                    p.lines().forEach { ln ->
                        Text(ln.trim(), color = lc, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.SemiBold, fontSize = fs, lineHeight = fs * 1.32f,
                            textAlign = if (center) TextAlign.Center else TextAlign.Start, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }
        // aviso: esta letra no tiene tiempos (en el celular, tocarlo la sincroniza con IA)
        val id = vm.curId
        if (!tv) Text("Letra sin tiempos · Sincronizar con IA",
            color = P.fg.copy(alpha = 0.8f), fontWeight = FontWeight.Bold, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp).clip(RoundedCornerShape(50)).background(P.bg.copy(alpha = 0.6f))
                .then(if (!tv && id != null && vm.aiBusy == null) Modifier.clickable { vm.aiRun(id, "sync") } else Modifier)
                .padding(horizontal = 12.dp, vertical = 5.dp))
        if (!follow && !tv) BackToNow(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)) { follow = true }
        // la ayuda del control sale solo un momento al llegar a la letra (antes se quedaba fija)
        var hint by remember { mutableStateOf(false) }
        LaunchedEffect(focused, vm.lyrFull) { hint = focused; if (focused) { delay(2500); hint = false } }
        if (tv && hint) Text(if (vm.lyrFull) "▲ ▼ mueve la letra  ·  OK sale" else "OK pantalla completa  ·  ▼ opciones",
            color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).clip(RoundedCornerShape(50)).background(P.bg.copy(alpha = 0.75f)).padding(horizontal = 14.dp, vertical = 6.dp))
    }
}


/**
 * Las animaciones de la letra se ven aunque el sistema las tenga apagadas (muchos TV box vienen con las
 * escalas de animación en 0 y la letra saltaba de golpe).
 */
private object ForcedMotion : androidx.compose.ui.MotionDurationScale { override val scaleFactor: Float get() = 1f }

@Composable
private fun animF(target: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>): State<Float> {
    val a = remember { androidx.compose.animation.core.Animatable(target) }
    LaunchedEffect(target) { kotlinx.coroutines.withContext(ForcedMotion) { a.animateTo(target, spec) } }
    return a.asState()
}
