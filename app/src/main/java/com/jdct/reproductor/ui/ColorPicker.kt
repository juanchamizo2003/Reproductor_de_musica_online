package com.jdct.reproductor.ui

import com.jdct.reproductor.tvTextInput

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.Pfx

// ======================= Colores: selector libre (tono, brillo, código) y colores que combinan =======================

fun hsv(h: Float, s: Float, v: Float): Color = Color(android.graphics.Color.HSVToColor(floatArrayOf(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))))
fun Color.toHsv(): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV(toArgb(), it) }
fun Color.toHex(): String = String.format("#%06X", toArgb() and 0xFFFFFF)
fun parseHex(t: String): Color? {
    val s = t.trim().removePrefix("#")
    if (s.length != 6 || s.any { it !in "0123456789abcdefABCDEF" }) return null
    return runCatching { Color(android.graphics.Color.parseColor("#$s")) }.getOrNull()
}
/** Color de fondo oscuro a partir de un color (para «Todo de un color»: el texto sigue leyéndose bien). */
fun darkOf(c: Color): String { val h = c.toHsv(); return hsv(h[0], h[1] * 0.75f, 0.17f).toHex() }

/** Las partes que se pueden pintar. */
fun colorSubs(style: String): List<String> = listOfNotNull("Todo", if (style != "simple") "Fondo" else null, "Barra", "Botón play",
    if (style == "futur") "Efectos" else null, "Título", "Letra")

private class Target(val auto: Boolean, val current: Color, val set: (String) -> Unit, val setAuto: () -> Unit)

private fun target(sub: String, p: Pfx, style: String, acc: Color): Target {
    fun hexOr(h: String, d: Color) = if (h.startsWith("#")) parseHex(h) ?: d else d
    return when (sub) {
        "Fondo" -> Target(p.bgKind != "color", PBG_COLORS[p.bgColor] ?: hexOr(p.bgColor, Color(0xFF120D22)),
            { h -> updatePfx { it.copy(bgKind = "color", bgColor = h) } }, { updatePfx { it.copy(bgKind = "cover") } })
        "Barra" -> Target(p.barColor == "auto", hexOr(p.barColor, acc), { h -> updatePfx { it.copy(barColor = h) } }, { updatePfx { it.copy(barColor = "auto") } })
        "Botón play" -> Target(!p.playColor.startsWith("#"), hexOr(p.playColor, acc), { h -> updatePfx { it.copy(playColor = h) } }, { updatePfx { it.copy(playColor = "auto") } })
        "Efectos" -> Target(!p.color.startsWith("#"), hexOr(p.color, acc), { h -> updatePfx { it.copy(color = h) } }, { updatePfx { it.copy(color = "auto") } })
        "Título" -> Target(p.titleColor == "auto", hexOr(p.titleColor, Color.White), { h -> updatePfx { it.copy(titleColor = h) } }, { updatePfx { it.copy(titleColor = "auto") } })
        "Letra" -> Target(p.lyrColor == "auto", hexOr(p.lyrColor, Color.White), { h -> updatePfx { it.copy(lyrColor = h) } }, { updatePfx { it.copy(lyrColor = "auto") } })
        // Todo: un solo color para todo el reproductor (fondo oscuro del mismo tono, barra, play y efectos)
        else -> Target(
            !p.playColor.startsWith("#") && p.barColor == "auto" && !p.color.startsWith("#"),
            hexOr(p.color, hexOr(p.playColor, hexOr(p.barColor, acc))),
            { h ->
                val c = parseHex(h) ?: Color.Gray
                updatePfx {
                    it.copy(color = h, barColor = h, playColor = h,
                        bgKind = if (style == "simple") it.bgKind else "color", bgColor = if (style == "simple") it.bgColor else darkOf(c), bgMix = false)
                }
            },
            { updatePfx { it.copy(color = "auto", barColor = "auto", playColor = "auto", bgKind = "cover") } },
        )
    }
}

private val HARMONIES = listOf("Análogos", "Opuesto", "Tríada", "Tonos")
private fun harmony(kind: String, c: Color): List<Color> {
    val (h, s, v) = c.toHsv().let { Triple(it[0], it[1], it[2]) }
    return when (kind) {
        "Opuesto" -> listOf(c, hsv(h + 180, s, v), hsv(h + 150, s, v), hsv(h + 210, s, v))
        "Tríada" -> listOf(c, hsv(h + 120, s, v), hsv(h + 240, s, v), hsv(h + 60, s, v))
        "Tonos" -> listOf(hsv(h, s, 1f), hsv(h, s, 0.75f), hsv(h, s * 0.6f, 0.95f), hsv(h, s, 0.45f))
        else -> listOf(c, hsv(h + 30, s, v), hsv(h + 60, s, v), hsv(h + 90, s, v))
    }
}

/** Panel de colores dentro de Personalizar: elegir la parte, automático o un color libre. */
@Composable
fun ColorPane(sub: String, p: Pfx, style: String) {
    val tg0 = target(sub, p, style, P.rose)
    // los gestos del cuadro y de la barra viven mientras el panel está abierto: siempre leen la parte y el color de ahora
    // (antes guardaban el color del momento en que se abrió y el reproductor no cambiaba hasta tocar un cuadrito de abajo)
    val tgNow = androidx.compose.runtime.rememberUpdatedState(tg0)
    val tg = tg0
    // el color se mueve aquí mientras arrastras y se guarda al instante (el reproductor de arriba cambia en vivo)
    val start = remember(sub) { tg.current.toHsv() }
    var hue by remember(sub) { mutableFloatStateOf(start[0]) }
    var sat by remember(sub) { mutableFloatStateOf(start[1]) }
    var vv by remember(sub) { mutableFloatStateOf(start[2]) }
    val cur = hsv(hue, sat, vv)
    fun commit() = tgNow.value.set(hsv(hue, sat, vv).toHex())
    fun pick(c: Color) { val h = c.toHsv(); hue = h[0]; sat = h[1]; vv = h[2]; tgNow.value.set(c.toHex()) }
    var harm by remember { mutableStateOf("Análogos") }

    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
        // automático (según la portada) o un color fijo para todas las canciones
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Chip("Automático", tg.auto) { tg.setAuto() }
            Chip("Fijo", !tg.auto) { commit() }
            if (sub == "Fondo" && !tg.auto) Chip("Mezclar con portada", p.bgMix) { updatePfx { it.copy(bgMix = !it.bgMix) } }
        }
        Text(
            when {
                tg.auto && sub == "Fondo" -> "El fondo sale de la portada de cada canción"
                tg.auto -> "Cambia solo, según la portada de cada canción"
                sub == "Fondo" && p.bgMix -> "Tu color, con un toque de la portada de cada canción"
                else -> "El mismo color en todas las canciones"
            },
            color = P.muted, fontSize = 11.5.sp, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
        Row(Modifier.fillMaxWidth().height(132.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // cuadro: a la derecha más vivo, abajo más oscuro
            Canvas(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                .pointerInput(sub) {
                    fun at(o: Offset) { sat = (o.x / size.width).coerceIn(0f, 1f); vv = 1f - (o.y / size.height).coerceIn(0f, 1f) }
                    detectTapGestures { at(it); commit() }
                }
                .pointerInput(sub) {
                    fun at(o: Offset) { sat = (o.x / size.width).coerceIn(0f, 1f); vv = 1f - (o.y / size.height).coerceIn(0f, 1f) }
                    detectDragGestures(onDragStart = { at(it) }, onDragEnd = { commit() }) { c, _ -> c.consume(); at(c.position); commit() }
                }) {
                drawRect(Brush.horizontalGradient(listOf(Color.White, hsv(hue, 1f, 1f))))
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val o = Offset(sat * size.width, (1f - vv) * size.height)
                drawCircle(Color.Black.copy(alpha = 0.5f), 9.dp.toPx(), o, style = Stroke(3.dp.toPx()))
                drawCircle(Color.White, 8.dp.toPx(), o, style = Stroke(2.dp.toPx()))
            }
            // barra con todos los tonos
            val hues = remember { (0..6).map { hsv(it * 60f, 1f, 1f) } }
            Canvas(Modifier.width(24.dp).fillMaxHeight().clip(RoundedCornerShape(8.dp))
                .pointerInput(sub) { detectTapGestures { hue = (it.y / size.height).coerceIn(0f, 1f) * 359.9f; commit() } }
                .pointerInput(sub) {
                    detectDragGestures(onDragEnd = { commit() }) { c, _ -> c.consume(); hue = (c.position.y / size.height).coerceIn(0f, 1f) * 359.9f; commit() }
                }) {
                drawRect(Brush.verticalGradient(hues))
                val y = hue / 360f * size.height
                drawRoundRect(Color.White, Offset(1.dp.toPx(), (y - 3.dp.toPx()).coerceIn(0f, size.height - 6.dp.toPx())), Size(size.width - 2.dp.toPx(), 6.dp.toPx()),
                    CornerRadius(3.dp.toPx()), style = Stroke(2.dp.toPx()))
            }
            // muestra, código y valores
            Column(Modifier.width(112.dp).fillMaxHeight()) {
                Box(Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(10.dp)).background(cur).border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp)))
                HexField(cur.toHex(), Modifier.padding(top = 6.dp)) { c -> pick(c) }
                val a = cur.toArgb()
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("R" to ((a shr 16) and 255), "G" to ((a shr 8) and 255), "B" to (a and 255)).forEach { (k, n) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(k, color = P.muted, fontSize = 10.sp, maxLines = 1)
                            Text("$n", color = P.fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, maxLines = 1)
                        }
                    }
                }
            }
        }
        // colores que combinan con el elegido
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(harm, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(P.surface2).clickable { harm = HARMONIES[(HARMONIES.indexOf(harm) + 1) % HARMONIES.size] }
                    .padding(horizontal = 10.dp, vertical = 6.dp))
            Row(Modifier.weight(1f).padding(start = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                harmony(harm, cur).forEach { c -> Swatch(c) { pick(c) } }
                Box(Modifier.width(1.dp).height(26.dp).background(P.line))
                // colores listos (sin tener que buscar en el cuadro)
                TEXT_PALETTE.forEach { (h, _) -> parseHex(h)?.let { c -> Swatch(c) { pick(c) } } }
            }
        }
    }
}

@Composable
private fun Swatch(c: Color, onClick: () -> Unit) =
    Box(Modifier.size(width = 34.dp, height = 26.dp).clip(RoundedCornerShape(7.dp)).background(c).border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(7.dp)).clickable(onClick = onClick))

@Composable
private fun Chip(t: String, on: Boolean, onClick: () -> Unit) =
    Text(t, color = if (on) P.bg else P.fg, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) P.fg else P.surface2).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp))

/** Código #RRGGBB que se puede escribir a mano. */
@Composable
private fun HexField(hex: String, modifier: Modifier, onColor: (Color) -> Unit) {
    var t by remember(hex) { mutableStateOf(hex) }
    val focus = LocalFocusManager.current
    val ok = parseHex(t) != null
    BasicTextField(t, { v -> t = v.take(7).uppercase().let { if (it.startsWith("#")) it else "#$it" }; parseHex(t)?.let(onColor) },
        singleLine = true,
        textStyle = TextStyle(color = if (ok) P.fg else P.rose, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
        cursorBrush = SolidColor(P.fg),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(P.surface2).tvTextInput().padding(horizontal = 8.dp, vertical = 6.dp))
}

/** Pareja de colores para un color fijo elegido a mano (el segundo es el mismo tono, más claro: sigue siendo un solo color). */
fun hexPair(hex: String): Pair<Color, Color>? = parseHex(hex)?.let { c -> val h = c.toHsv(); c to hsv(h[0], h[1] * 0.65f, (h[2] * 1.15f + 0.12f).coerceAtMost(1f)) }
