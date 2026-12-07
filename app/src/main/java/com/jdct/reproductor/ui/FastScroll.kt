package com.jdct.reproductor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Qué sabe hacer una lista con barra rápida (sirve para LazyColumn y para Column con scroll). */
class ScrollCtl(
    val frac: () -> Float,
    val jump: suspend (Float) -> Unit,
    val scrolling: () -> Boolean,
    val canUp: () -> Boolean,
    val canDown: () -> Boolean,
    val toTop: suspend () -> Unit,
    val toEnd: suspend () -> Unit,
    /** posición que solo crece al bajar y solo baja al subir (para saber hacia dónde vas) */
    val pos: () -> Long = { 0L },
)

fun LazyListState.ctl(): ScrollCtl = ScrollCtl(
    frac = {
        val total = layoutInfo.totalItemsCount
        val vis = layoutInfo.visibleItemsInfo.size
        val first = layoutInfo.visibleItemsInfo.firstOrNull()
        val part = if (first != null && first.size > 0) firstVisibleItemScrollOffset.toFloat() / first.size else 0f
        if (total - vis <= 0) 0f else ((firstVisibleItemIndex + part) / (total - vis)).coerceIn(0f, 1f)
    },
    jump = { f -> val total = layoutInfo.totalItemsCount; val vis = layoutInfo.visibleItemsInfo.size; scrollToItem(((total - vis).coerceAtLeast(0) * f).toInt()) },
    scrolling = { isScrollInProgress },
    canUp = { canScrollBackward },
    canDown = { canScrollForward },
    // al instante (sin recorrer la lista)
    toTop = { scrollToItem(0) },
    toEnd = { scrollToItem((layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) },
    pos = { firstVisibleItemIndex * 1_000_000L + firstVisibleItemScrollOffset },
)

fun ScrollState.ctl(): ScrollCtl = ScrollCtl(
    frac = { if (maxValue <= 0) 0f else value.toFloat() / maxValue },
    jump = { f -> scrollTo((maxValue * f).toInt()) },
    scrolling = { isScrollInProgress },
    canUp = { value > 0 },
    canDown = { value < maxValue },
    toTop = { scrollTo(0) },
    toEnd = { scrollTo(maxValue) },
    pos = { value.toLong() },
)

/**
 * Barra para moverse rápido por una lista larga, encima de la lista (dentro de un Box):
 *  · con [letters] (lista ordenada por nombre): las letras A–Z en el mismo orden de la lista; tocas o arrastras sobre una letra y saltas ahí.
 *  · si no: una barrita que se arrastra.
 *  · y dos botones: ir al principio y al final (salen mientras te mueves por la lista).
 */
@Composable
fun BoxScope.FastScroll(ctl: ScrollCtl, top: Dp = 0.dp, bottom: Dp = 0.dp, letters: List<Pair<String, suspend () -> Unit>>? = null, long: Boolean = true) {
    if (!long) return
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var dragging by remember { mutableStateOf(false) }
    var active by remember { mutableStateOf(false) }
    var bubble by remember { mutableStateOf<String?>(null) }
    // se ve mientras te mueves y un ratito después
    LaunchedEffect(ctl) {
        snapshotFlow { ctl.scrolling() || dragging }.collect { on -> if (on) active = true else { delay(2500); active = false } }
    }
    val alpha by animateFloatAsState(if (active || letters != null) 1f else 0f, tween(250), label = "barra")

    if (!letters.isNullOrEmpty()) {
        // ---------- letras A–Z ----------
        var h by remember { mutableIntStateOf(1) }
        var lastK by remember { mutableIntStateOf(-1) }
        fun pick(y: Float) {
            val k = (y / h * letters.size).toInt().coerceIn(0, letters.lastIndex)
            bubble = letters[k].first
            if (k != lastK) { lastK = k; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); scope.launch { letters[k].second() } }
        }
        Column(Modifier.align(Alignment.TopEnd).padding(top = top, bottom = bottom).fillMaxHeight().width(22.dp)
            .clip(RoundedCornerShape(11.dp)).background(P.surface.copy(alpha = if (dragging) 0.9f else 0.55f))
            .onSizeChanged { h = it.height.coerceAtLeast(1) }
            .pointerInput(letters) { detectTapGestures(onPress = { o -> dragging = true; lastK = -1; pick(o.y); tryAwaitRelease(); dragging = false; bubble = null }) }
            .pointerInput(letters) {
                detectVerticalDragGestures(onDragStart = { o -> dragging = true; lastK = -1; pick(o.y) }, onDragEnd = { dragging = false; bubble = null }, onDragCancel = { dragging = false; bubble = null }) { c, _ -> c.consume(); pick(c.position.y) }
            },
            horizontalAlignment = Alignment.CenterHorizontally) {
            // cada letra ocupa su parte exacta de la altura: así caben todas (de # a Z)
            letters.forEach { (l, _) ->
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(l, color = if (bubble == l) P.fg else P.muted, fontSize = if (letters.size > 22) 9.sp else 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        style = androidx.compose.ui.text.TextStyle(platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false)))
                }
            }
        }
    } else {
        // ---------- barrita que se arrastra ----------
        var h by remember { mutableIntStateOf(1) }
        val thumbH = 52.dp
        Box(Modifier.align(Alignment.TopEnd).padding(top = top, bottom = bottom).fillMaxHeight().width(28.dp)
            .graphicsLayer { this.alpha = alpha }
            .onSizeChanged { h = it.height.coerceAtLeast(1) }
            .pointerInput(Unit) {
                detectVerticalDragGestures(onDragStart = { dragging = true }, onDragEnd = { dragging = false; bubble = null }, onDragCancel = { dragging = false; bubble = null }) { c, _ ->
                    c.consume()
                    val f = (c.position.y / h).coerceIn(0f, 1f)
                    // sin burbuja de porcentaje: solo la lista con letras A–Z muestra la letra
                    scope.launch { ctl.jump(f) }
                }
            }) {
            Box(Modifier.align(Alignment.TopEnd).padding(end = 3.dp)
                .offset { IntOffset(0, (ctl.frac() * (h - thumbH.roundToPx())).toInt()) }
                .width(if (dragging) 8.dp else 5.dp).height(thumbH).clip(RoundedCornerShape(4.dp)).background(if (dragging) P.fg else P.fg.copy(alpha = 0.55f)))
        }
    }
    // burbuja con la letra (o el %) mientras arrastras
    bubble?.let { b ->
        Box(Modifier.align(Alignment.Center).size(72.dp).shadow(12.dp, CircleShape).clip(CircleShape).background(P.surface2), contentAlignment = Alignment.Center) {
            Text(b, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = if (b.length <= 2) 34.sp else 18.sp)
        }
    }
    // una flecha según hacia dónde vas (y se esconde sola al parar):
    // si bajas, ⌄ abajo para ir al final; si subes, ⌃ arriba para volver al principio
    val cur = androidx.compose.runtime.rememberUpdatedState(ctl)
    var goingDown by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        var last = cur.value.pos()
        snapshotFlow { cur.value.pos() }.collect { f -> if (f > last) goingDown = true else if (f < last) goingDown = false; last = f }
    }
    val endPad = if (!letters.isNullOrEmpty()) 30.dp else 14.dp
    AnimatedVisibility(active && goingDown == false && ctl.canUp(), Modifier.align(Alignment.TopEnd).padding(end = endPad, top = top + 10.dp), enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
        JumpBtn(Icons.Rounded.KeyboardArrowUp, "Ir al principio") { goingDown = null; scope.launch { cur.value.toTop() } }
    }
    AnimatedVisibility(active && goingDown == true && ctl.canDown(), Modifier.align(Alignment.BottomEnd).padding(end = endPad, bottom = bottom + 12.dp), enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
        JumpBtn(Icons.Rounded.KeyboardArrowDown, "Ir al final") { goingDown = null; scope.launch { cur.value.toEnd() } }
    }
}

@Composable
private fun JumpBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(P.surface2).border(1.dp, P.fg.copy(alpha = 0.18f), CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = P.fg, modifier = Modifier.size(26.dp))
    }
}

/** Primera letra para el índice A–Z («Ángel» → A, «ñ» → Ñ, números y símbolos → #). */
fun indexLetter(s: String): String {
    val c = norm(s.trim()).firstOrNull { it.isLetterOrDigit() } ?: return "#"
    if (s.trim().firstOrNull()?.let { it == 'ñ' || it == 'Ñ' } == true) return "Ñ"
    return if (c.isLetter()) c.uppercase() else "#"
}
