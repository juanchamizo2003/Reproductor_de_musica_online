package com.jdct.reproductor.ui

import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.R
import com.jdct.reproductor.data.ArtLoader
import com.jdct.reproductor.data.Song
import com.jdct.reproductor.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Cover(song: Song?, modifier: Modifier = Modifier, radius: Dp = 11.dp, px: Int = 160, textSize: TextUnit = 15.sp) {
    val ctx = LocalContext.current
    val ver by Store.artVersion.collectAsState()
    var bmp by remember(song?.id, ver) { mutableStateOf(song?.let { ArtLoader.peek(it.id, px)?.asImageBitmap() }) }
    LaunchedEffect(song?.id, ver) {
        if (bmp == null) bmp = song?.let { s -> withContext(Dispatchers.IO) { ArtLoader.load(ctx, s.id, px)?.asImageBitmap() } }
    }
    val h = song?.let { hueOf(it) } ?: 330f
    Box(
        modifier
            .clip(RoundedCornerShape(radius))
            .background(Brush.linearGradient(listOf(Color.hsv(h, 0.62f, 0.86f), Color.hsv((h + 55f) % 360f, 0.7f, 0.24f)))),
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(initialOf(song), color = Color.White.copy(alpha = 0.88f), fontWeight = FontWeight.Bold, fontSize = textSize)
    }
}

@Composable
fun Logo(size: Dp) {
    // Logo «Neón»: con el tema oscuro, negro con la D brillando; con el tema claro, fondo claro
    val dark = P.bg.luminance() < 0.5f
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 4))
            .background(if (dark) Color(0xFF120D18) else Color(0xFFFFF7F9))
            .then(if (dark) Modifier else Modifier.border(1.dp, Color(0x1A000000), RoundedCornerShape(size / 4))),
        contentAlignment = Alignment.Center,
    ) {
        Image(painterResource(R.drawable.ic_launcher_foreground), "Logo Música", Modifier.requiredSize(size))
    }
}

@Composable
fun EqBars(playing: Boolean) {
    val t = rememberInfiniteTransition(label = "eq")
    val hs = listOf(0, 280, 520).map { d ->
        t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(420, delayMillis = d), RepeatMode.Reverse), label = "b$d")
    }
    Row(Modifier.height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        hs.forEachIndexed { i, a ->
            val f = if (playing) a.value else listOf(0.5f, 0.8f, 0.4f)[i]
            Box(Modifier.width(3.dp).fillMaxHeight(f).clip(RoundedCornerShape(1.dp)).background(P.rose))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    s: Song, now: Boolean, playing: Boolean, selMode: Boolean, selected: Boolean,
    onClick: () -> Unit, onLong: () -> Unit, onMenu: () -> Unit, menuMod: Modifier = Modifier, note: String? = null, dim: Boolean = false,
) {
    // En el televisor la fila y el ⋮ son dos lugares separados: si el ⋮ queda dentro de la fila tocable,
    // con las flechas del control no se puede llegar a él
    if (com.jdct.reproductor.Tv.isOn) {
        Row(
            Modifier.fillMaxWidth().alpha(if (dim) 0.4f else 1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (selected) P.overlay else Color.Transparent)
                    .combinedClickable(onClick = onClick, onLongClick = onLong)
                    .padding(vertical = 7.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) { SongRowBody(s, now, playing, selMode, selected, note) }
            if (!selMode) IconButton(onClick = onMenu, modifier = menuMod) { Icon(Icons.Rounded.MoreVert, "Opciones", tint = P.muted) }
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().alpha(if (dim) 0.4f else 1f).clip(RoundedCornerShape(12.dp))
            .background(if (selected) P.overlay else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(vertical = 7.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SongRowBody(s, now, playing, selMode, selected, note)
        if (!selMode) IconButton(onClick = onMenu, modifier = menuMod) { Icon(Icons.Rounded.MoreVert, "Opciones", tint = P.muted) }
    }
}

@Composable
private fun RowScope.SongRowBody(s: Song, now: Boolean, playing: Boolean, selMode: Boolean, selected: Boolean, note: String?) {
    run {
        if (selMode) Icon(
            if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null,
            tint = P.rose, modifier = Modifier.size(24.dp),
        )
        Cover(s, Modifier.size(52.dp))
        Column(Modifier.weight(1f)) {
            Text(s.title, color = if (now) P.rose else P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                // las que suenan por internet (no están en el teléfono)
                if (s.mime == "online") Text("En línea", color = P.fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    modifier = Modifier.padding(end = 6.dp).border(1.dp, P.line, RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
                Text("${s.artist} · ${note ?: fmtTime(s.durationMs)}", color = P.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (now && !selMode) EqBars(playing)
    }
}

@Composable
fun SectionTitle(t: String) {
    Text(t.uppercase(), color = P.muted, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
        modifier = Modifier.padding(start = 4.dp, top = 22.dp, bottom = 8.dp))
}

@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(P.surface).padding(horizontal = 14.dp), content = content)
}

@Composable
fun GroupDivider() = HorizontalDivider(color = P.line, thickness = 1.dp)

@Composable
fun SetRow(
    icon: ImageVector?, title: String, desc: String? = null, value: String? = null, chevron: Boolean = false,
    enabled: Boolean = true, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f)
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = P.fg, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            if (desc != null) Text(desc, color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
        }
        if (value != null) Text(value, color = P.muted, fontSize = 13.sp)
        trailing?.invoke()
        if (chevron) Icon(Icons.Rounded.ChevronRight, null, tint = P.muted)
    }
}

@Composable
fun Toggle(checked: Boolean, onChange: (Boolean) -> Unit) {
    Switch(
        checked, onChange,
        colors = SwitchDefaults.colors(
            checkedTrackColor = P.rose, checkedThumbColor = Color.White, checkedBorderColor = Color.Transparent,
            uncheckedTrackColor = P.line, uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
fun SwitchRow(icon: ImageVector?, title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) =
    SetRow(icon, title, desc, trailing = { Toggle(checked, onChange) }) { onChange(!checked) }

@Composable
fun SliderBlock(
    label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, steps: Int,
    enabled: Boolean, start: String, end: String, onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f).padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, color = P.muted, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            Text(valueText, color = P.fg, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value, onChange, enabled = enabled, valueRange = range, steps = steps,
            colors = SliderDefaults.colors(thumbColor = P.rose, activeTrackColor = P.rose, inactiveTrackColor = P.line,
                activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(start, color = P.muted, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
            Text(end, color = P.muted, fontSize = 11.5.sp)
        }
    }
}

@Composable
fun Chip(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp))
            .background(if (on) P.rose.copy(alpha = 0.1f) else P.surface2)
            .border(1.dp, if (on) P.rose else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = if (on) P.rose else P.fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1) }
}

@Composable
fun TabChip(text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(50))
            .background(if (on) P.fg else Color.Transparent)
            .border(1.dp, if (on) P.fg else P.line, RoundedCornerShape(50))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    ) { Text(text, color = if (on) P.bg else P.muted, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}

/** kind: "pri" (degradado), "sec", "dan", "out" */
@Composable
fun Btn(text: String, kind: String = "pri", icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    val base = modifier.height(48.dp).clip(shape)
    val m = when (kind) {
        "pri" -> base.background(P.grad)
        "dan" -> base.background(P.danger)
        "out" -> base.border(1.5.dp, P.line, shape)
        else -> base.background(P.surface2)
    }
    val fg = when (kind) { "pri" -> P.ink; "dan" -> Color.White; else -> P.fg }
    Row(m.clickable(onClick = onClick).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp)); Box(Modifier.width(8.dp)) }
        Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
    }
}

@Composable
fun BtnRow(content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)

@Composable
fun MenuItem(icon: ImageVector?, text: String, hint: String? = null, danger: Boolean = false, selected: Boolean = false, value: String? = null, onClick: () -> Unit) {
    val c = when { danger -> P.danger; selected -> P.rose; else -> P.fg }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 13.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c, modifier = Modifier.size(22.dp)) else Box(Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(text, color = c, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (hint != null) Text(hint, color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (value != null) Text(value, color = P.muted, fontSize = 13.sp)
    }
}

@Composable
fun SheetTitle(t: String) = Text(t, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(bottom = 12.dp))

@Composable
fun Hint(t: String, modifier: Modifier = Modifier) = Text(t, color = P.muted, fontSize = 13.sp, lineHeight = 18.sp, modifier = modifier)

@Composable
fun Empty(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(text, color = P.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

/**
 * Tamaño de letra para etiquetas cortas en espacios fijos (botones de abajo, pestañas, nombres bajo un ícono):
 * crece con la letra grande del teléfono, pero solo hasta un 15 % más, para que no se corte.
 * Los textos normales (listas, ajustes) siguen creciendo libres.
 */
@androidx.compose.runtime.Composable
fun capSp(base: Float, max: Float = 1.15f): androidx.compose.ui.unit.TextUnit {
    val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
    return androidx.compose.ui.unit.TextUnit(base * minOf(fs, max) / fs, androidx.compose.ui.unit.TextUnitType.Sp)
}