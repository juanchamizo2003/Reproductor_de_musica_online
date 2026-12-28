package com.jdct.reproductor.ui

import androidx.compose.material.icons.rounded.Cast
import androidx.compose.ui.focus.onFocusChanged
import com.jdct.reproductor.tvKeepFocus
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.zIndex
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.rounded.Close
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.rounded.Palette
import android.os.Build
import android.media.AudioManager
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.jdct.reproductor.data.LyricsRepo
import com.jdct.reproductor.playback.Sleep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun PlayerScreen(vm: MainVM, d: Data, edit: String? = null) {
    // mientras se edita en Personalizar, el reproductor de arriba es el del editor
    if (edit == null && vm.pages.lastOrNull() == "pfx") { Box(Modifier.fillMaxSize().background(P.bg)); return }
    // en Personalizar la vista previa muestra siempre la portada (aunque vengas de la letra)
    val showLyr = vm.lyrMode && edit == null
    val s = vm.curId?.let { d.byId[it] }
    if (s == null) { if (edit == null) LaunchedEffect(Unit) { vm.playerOpen = false }; return }
    val fav = s.id in d.favs
    val view = androidx.compose.ui.platform.LocalView.current
    // televisor: al abrir el reproductor, el control remoto queda sobre el botón de reproducir
    val tvCtx = androidx.compose.ui.platform.LocalContext.current
    val tvPlayFr = remember { if (edit == null && com.jdct.reproductor.Tv.on(tvCtx)) androidx.compose.ui.focus.FocusRequester() else null }
    // (también al volver de una página como la Cola: si no, el foco se perdía detrás del reproductor)
    val noPages = vm.pages.isEmpty()
    if (tvPlayFr != null) LaunchedEffect(noPages) { if (noPages) { kotlinx.coroutines.delay(400); runCatching { tvPlayFr.requestFocus() } } }
    // (la pantalla encendida con el candado se maneja en MainActivity)
    val style = d.st.playerStyle
    val futur = style == "futur"
    // Futurista: colores de la portada (o el color fijo elegido) y efectos de "Personalizar reproductor"
    val pfx = d.st.pfx
    val cols = rememberPfxColors(s, pfx)
    val c1 = if (futur) cols.first else P.rose
    val c2 = if (futur) cols.second else P.amber
    // en Personalizar, si la música está en pausa, los efectos se mueven con un ritmo de muestra (sin sonido)
    val demoBeat = edit != null && !vm.isPlaying
    // (los efectos se detienen mientras la letra tapa toda la pantalla ancha)
    val confFx = androidx.compose.ui.platform.LocalConfiguration.current
    val fxHidden = edit == null && showLyr && vm.lyrFull && confFx.screenWidthDp > confFx.screenHeightDp * 1.25f
    val fx = rememberFx(active = futur && pfx.animated() && !fxHidden, playing = vm.isPlaying || demoBeat, sim = demoBeat, p = pfx)
    val bgfx = remember { BgFx() }
    val shape = coverShape(pfx)
    var hostPos by remember { mutableStateOf(Offset.Zero) }
    var coverRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val glow = if (futur && pfx.glow) {
        val t = rememberInfiniteTransition(label = "aro")
        t.animateFloat(0.35f, 0.8f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "brillo").value
    } else 0f
    // deslizar hacia abajo (desde arriba o el título) cierra el reproductor
    val dragY = remember { Animatable(0f) }
    val dragScope = rememberCoroutineScope()
    val closeDrag = if (edit != null) Modifier else Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onVerticalDrag = { c, d -> c.consume(); dragScope.launch { dragY.snapTo((dragY.value + d).coerceAtLeast(0f)) } },
            onDragEnd = { dragScope.launch { if (dragY.value > size.height * 0.16f) vm.closePlayer() else dragY.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 420f)) } },
            onDragCancel = { dragScope.launch { dragY.animateTo(0f) } },
        )
    }
    // cola deslizable desde abajo: su alto sigue al dedo; al soltar queda cerrada, a media pantalla o completa
    val qH = remember { Animatable(0f) }
    val qScope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    val topInset = androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(density).toFloat()
    val screenH = with(density) { conf.screenHeightDp.dp.toPx() } + topInset
    val fullH = screenH - topInset
    val halfH = screenH * 0.55f
    // se escucha antes que los botones (pasada «Initial»): así también funciona empezando encima de Letra/Cola/…;
    // un toque normal sigue siendo un toque, solo cuenta como arrastre si el dedo sube
    val qPull = Modifier.pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            val slop = viewConfiguration.touchSlop
            var dragging = false
            var acc = Offset.Zero
            var h = qH.value   // la altura se lleva aquí: al soltar rápido, las animaciones todavía no se han aplicado
            val vt = androidx.compose.ui.input.pointer.util.VelocityTracker()
            vt.addPosition(down.uptimeMillis, down.position)
            while (true) {
                val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                val d = ch.position - ch.previousPosition
                vt.addPosition(ch.uptimeMillis, ch.position)
                // el último tramo puede llegar junto con levantar el dedo: también cuenta
                if (!ch.pressed) { if (dragging) { h = (h - d.y).coerceIn(0f, fullH); val t = h; qScope.launch { qH.snapTo(t) } }; break }
                if (!dragging) {
                    acc += d
                    if (acc.y < -slop && kotlin.math.abs(acc.y) > kotlin.math.abs(acc.x)) dragging = true
                    else if (acc.getDistance() > slop * 2) break   // fue hacia un lado o hacia abajo: no es para la cola
                }
                if (dragging) { ch.consume(); h = (h - d.y).coerceIn(0f, fullH); val t = h; qScope.launch { qH.snapTo(t) } }
            }
            if (dragging) {
                // un golpe rápido hacia arriba también la abre (aunque el dedo haya subido poco)
                val fast = vt.calculateVelocity().y < -1800f
                val k = qSnap(h, halfH, fullH).let { if (fast) maxOf(it, if (h > halfH * 0.9f) 2 else 1) else it }
                vm.qPanel = k; qScope.launch { qH.animateTo(qTarget(k, halfH, fullH), QSPRING) } }
        }
    }
    // letra en pantalla completa con la pantalla ancha (televisor): ocupa toda la pantalla, sin la barra de arriba
    val landFull = edit == null && showLyr && vm.lyrFull && conf.screenWidthDp > conf.screenHeightDp * 1.25f
    Box(Modifier.fillMaxSize().graphicsLayer {
        translationY = dragY.value
        val k = (dragY.value / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
        scaleX = 1f - k * 0.08f; scaleY = 1f - k * 0.08f
        this.shape = RoundedCornerShape((k * 120).dp); clip = k > 0f
    }.background(P.bg).clickable(enabled = false) {}) {
        // Fondo: portada, degradado, color o foto propia (también una foto solo para esta canción)
        // (con la letra tapando toda la pantalla no se dibuja: en el TV box le quitaba fluidez a la letra)
        if (!landFull) PfxBackground(vm, s, style, pfx, fx, bgfx, c1, c2, blurDp = pfx.blur.toFloat())
        // Anillos, barras alrededor de la portada y chispas (detrás de la portada y los controles)
        if (futur && pfx.animated() && !landFull) Canvas(Modifier.fillMaxSize().onGloballyPositioned { hostPos = it.positionInRoot() }) {
            fx.tick
            val r = coverRect
            drawFxLayer(fx, pfx, c1, c2, if (r != null && !showLyr) r.center - hostPos else null, r?.width ?: 0f, 22.dp.toPx())
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // en Personalizar arriba va la barra flotante del editor
            if (edit != null) Box(Modifier.height(56.dp))
            else if (!landFull) Row(Modifier.fillMaxWidth().then(closeDrag).padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                // bajar el reproductor: un botón redondo bien visible
                Box(Modifier.tourTarget(vm, "playerclose").size(44.dp).clip(CircleShape).background(P.fg.copy(alpha = 0.14f))
                    .border(1.dp, P.fg.copy(alpha = 0.18f), CircleShape).bounceClick(true) { vm.closePlayer() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Bajar el reproductor", tint = P.fg, modifier = Modifier.size(30.dp))
                }
                Box(Modifier.weight(1f))
                // reproducir en el televisor (el TV box en el mismo Wi-Fi); en el televisor no hace falta
                if (!com.jdct.reproductor.Tv.isOn) IconButton(onClick = { vm.sheet = Sheet.Cast }) {
                    Icon(androidx.compose.material.icons.Icons.Rounded.Cast, if (vm.castTarget != null) "Sonando en ${vm.castTarget?.name}" else "Reproducir en el televisor",
                        tint = if (vm.castTarget != null) P.rose else P.fg)
                }
                IconButton(onClick = { vm.openPfx() }, modifier = Modifier.tourTarget(vm, "pfxbtn")) { Icon(Icons.Rounded.Palette, "Personalizar reproductor", tint = P.fg) }
                IconButton(onClick = { vm.sheet = Sheet.SongMenu(s.id, true) }) { Icon(Icons.Rounded.MoreVert, "Más opciones", tint = P.fg) }
            }
            // Sin desplazamiento: la portada usa el espacio que sobra y los controles siempre se ven completos
            val refl = futur && pfx.reflect && !showLyr
            // pantalla ancha (televisor, celular acostado): portada a la izquierda y lo demás a la derecha;
            // si no, la portada quedaba diminuta arriba porque casi no le sobraba alto
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // (en el televisor también al personalizar: si no, el editor mostraba el reproductor del celular)
            val wide = (edit == null || com.jdct.reproductor.Tv.isOn) && maxWidth > maxHeight * 1.25f
            val coverPart: @Composable (Modifier) -> Unit = { cm ->
                Box(cm, contentAlignment = Alignment.Center) {
                    Box(
                        (if (showLyr) Modifier.fillMaxWidth() else Modifier.fillMaxWidth(minOf(pfx.cov / 100f, if (futur && pfx.animated()) 1f / fxExtent(pfx) else 1f)).widthIn(max = if (pfx.cov >= 100) 2000.dp else (4 * pfx.cov).dp))
                            // letra en pantalla completa: usa todo el alto, no solo el cuadrado de la portada
                            // (pantalla ancha: la letra también usa todo su espacio, no un cuadrado)
                            .then(if (showLyr && (vm.lyrFull || wide)) Modifier.fillMaxSize() else Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true))
                            .tourTarget(vm, "cover")
                            .onGloballyPositioned { coverRect = it.boundsInRoot() }
                            .reflection(refl)
                            .then(
                                if (futur && !showLyr) Modifier
                                    .graphicsLayer {
                                        fx.tick; val sc = if (pfx.beat) 1 + fx.beat * 0.06f else 1f; scaleX = sc; scaleY = sc
                                        val gl = pfx.glitch && fx.tMs < fx.glitchUntil
                                        translationX = if (gl) 3.dp.toPx() else 0f; translationY = if (gl) -2.dp.toPx() else 0f
                                    }
                                    .then(when {
                                        !pfx.coverShadowOk() -> Modifier.drawBehind {
                                            drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = if (pfx.glow) 0.5f else 0.25f), Color.Transparent), center, size.minDimension * 0.62f), size.minDimension * 0.62f)
                                        }.then(if (pfx.glow) Modifier.border(2.dp, Brush.linearGradient(listOf(c1.copy(alpha = glow), c2.copy(alpha = glow))), shape) else Modifier)
                                        pfx.glow -> Modifier.shadow(28.dp, shape, ambientColor = c1, spotColor = c1)
                                            .border(2.dp, Brush.linearGradient(listOf(c1.copy(alpha = glow), c2.copy(alpha = glow))), shape)
                                        else -> Modifier.shadow(18.dp, shape)
                                    })
                                else Modifier,
                            ),
                    ) {
                        // portada y letra con un fundido suave
                        androidx.compose.animation.Crossfade(showLyr, animationSpec = androidx.compose.animation.core.tween(260), label = "letra") { sl ->
                        if (sl) LyricsBox(vm, s, if (pfx.karaoke) pfxColor(songKaraColor(d.st, s.id), pfxColor(songLyrColor(d.st, s.id), c1)) else null, pfxColor(songLyrColor(d.st, s.id), P.fg), c1, c2, pfx.lyrAlign, wideFull = wide && vm.lyrFull)
                        else GestureCover(
                            vm, s, shape = shape,
                            spin = if (futur && pfx.shape == "vinyl") fx else null,
                            anim = pfx.anim,
                            demo = vm.animDemo,
                            gest = pfx,
                            tapLyrics = edit == null,
                        )
                        }
                    }
                }
            }
            val restPart: @Composable () -> Unit = {
                // canción en línea: álbum, género y todos los cantantes (se buscan una vez y quedan guardados)
                val online = s.mime == "online"
                val infoV by com.jdct.reproductor.data.SongInfo.version.collectAsState()
                LaunchedEffect(s.id) { if (online) com.jdct.reproductor.data.SongInfo.fetch(s.id, s.title, s.artist) }
                val onInfo = remember(s.id, infoV) { if (online) com.jdct.reproductor.data.SongInfo.get(s.id) else null }
                val onArtists = remember(s.id, onInfo) {
                    val mine = s.artist
                    val theirs = onInfo?.artists.orEmpty()
                    if (theirs.isNotBlank() && com.jdct.reproductor.data.NameClean.artistPieces(theirs).size > com.jdct.reproductor.data.NameClean.artistPieces(mine).size) theirs else mine
                }
                // sombra suave detrás del texto (tema oscuro): se lee aunque el fondo sea claro
                val tSh = if (P.bg.luminance() < 0.5f) androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.6f), Offset(0f, 2f), 8f)) else androidx.compose.material3.LocalTextStyle.current
                if (!(showLyr && vm.lyrFull)) Row(Modifier.tourTarget(vm, "ptitle").then(closeDrag), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        val ts = pfxTitleSp(pfx) * (if (s.title.length > 40) 0.86f else 1f)
                        Text(s.title, color = pfxColor(songTitleColor(d.st, s.id), P.fg), fontWeight = FontWeight.ExtraBold, fontFamily = pfxFont(pfx), fontSize = ts.sp, lineHeight = (ts * 1.2f).sp, maxLines = 2, overflow = TextOverflow.Ellipsis, style = tSh)
                        // en línea: todos los cantantes (el álbum y el género van en la línea de abajo)
                        val sub = if (online) onArtists else s.artist + if (s.album != s.artist) " · ${s.album}" else ""
                        Text(sub, color =if (songTitleColor(d.st, s.id) == "auto") P.muted else pfxColor(songTitleColor(d.st, s.id), P.muted).copy(alpha = 0.75f), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = tSh)
                    }
                    // «No me gusta» al lado de la estrella: enseña a la radio y a «Para ti» (y pasa a la siguiente)
                    if (edit == null) {
                        val T = com.jdct.reproductor.data.Taste
                        val tv by T.version.collectAsState()
                        val no = remember(tv, s.id) { T.isNo(s.title, s.artist) }
                        IconButton(onClick = {
                            if (no) { T.undoNotInterested(s.title, s.artist); vm.toast("Listo: puede volver a salir en la radio") }
                            else {
                                T.rememberName(s.artist); T.notInterested(s.title, s.artist)
                                vm.next()
                                vm.toast("No te la pondremos en la radio ni en «Para ti»", "Deshacer") { T.undoNotInterested(s.title, s.artist) }
                            }
                        }) {
                            Icon(if (no) Icons.Rounded.ThumbDown else Icons.Rounded.ThumbDownOffAlt, if (no) "Quitar «No me gusta»" else "No me gusta", tint = if (no) c1 else P.fg)
                        }
                    }
                    IconButton(onClick = { com.jdct.reproductor.data.Store.toggleFav(s.id); vm.toast(if (fav) "Quitada de favoritas" else "Agregada a favoritas") }) {
                        Icon(if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favorita", tint = if (fav) c1 else P.fg)
                    }
                }
                val showExtra = edit == null || edit == "texto"
                // con la letra abierta no se repite el karaoke debajo del título (solo queda uno: el del cuadro de la letra)
                if (showExtra && futur && pfx.liveLyr && !showLyr) LiveLyricLine(vm, s, pfxColor(songLyrColor(d.st, s.id), c1), pfx, pfxColor(songKaraColor(d.st, s.id), pfxColor(songLyrColor(d.st, s.id), c1)))
                // en línea: género y álbum (antes decía «En línea · Por internet», repetido)
                val infoTxt = if (online) listOfNotNull(onInfo?.genre?.takeIf { it.isNotBlank() }, onInfo?.album?.takeIf { it.isNotBlank() && !it.equals(s.title, true) }
                    ?: s.album.takeIf { it.isNotBlank() && it != "En línea" }).joinToString("  ·  ").uppercase() else fileInfo(s)
                if (showExtra && futur && pfx.info && !(showLyr && vm.lyrFull) && infoTxt.isNotBlank()) Text(infoTxt, color =P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.5.sp, modifier = Modifier.padding(top = 4.dp), style = tSh)
                // barra de tiempo: color propio y tiempos visibles (se elige tocándola en Personalizar)
                val barC = if (pfx.barColor == "auto") null else pfxColor(pfx.barColor, c1)
                if (edit == "portada" || edit == "efectos") Unit
                else if (style == "simple") Box(Modifier.tourTarget(vm, "seek")) { SeekBar(vm, barC ?: P.rose, pfx.barTimes, pfx.barHead != "none") }
                else WaveSeek(vm, s, style, barC ?: c1, barC ?: c2, Modifier.tourTarget(vm, "seek"),
                    bar = if (futur || pfx.bar != "spec") pfx.bar else "wave", fx = if (futur) fx else null, times = pfx.barTimes, head = pfx.barHead, anim = pfx.barAnim)
                Row(Modifier.fillMaxWidth().tourTarget(vm, "controls").padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    val bnc = pfx.btnBounce
                    // los demás botones siguen al de play: mismos íconos, cambia el color y el efecto
                    val acc = if (pfx.playColor == "auto" || pfx.playColor == "gray" || pfx.playColor == "white") c1 else pfxColor(pfx.playColor, c1)
                    val bs = pfx.btnStyle
                    val sideTint = if (bs == "color" || bs == "glow") acc else P.fg
                    val offTint = if (bs == "color" || bs == "glow") acc.copy(alpha = 0.5f) else P.muted
                    val side: Modifier = when (bs) {
                        "bg" -> Modifier.clip(CircleShape).background(P.fg.copy(alpha = 0.1f))
                        "color" -> Modifier.clip(CircleShape).background(acc.copy(alpha = 0.16f))
                        "glow" -> Modifier.drawBehind { drawCircle(Brush.radialGradient(listOf(acc.copy(alpha = 0.35f), Color.Transparent), center, size.minDimension * 0.6f), size.minDimension * 0.6f) }
                        else -> Modifier
                    }
                    // aleatorio y repetir: encendido = círculo relleno con el color del play (se nota de lejos);
                    // apagado = ícono gris y tenue, con el mismo fondo que los demás botones
                    val onBg = if (bs == "plain" || bs == "bg") c1 else acc
                    val onIc = if (onBg.luminance() > 0.5f) Color(0xFF111015) else Color.White
                    val offIc = P.muted.copy(alpha = 0.55f)
                    @Composable fun Toggle(on: Boolean, icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, click: () -> Unit) {
                        val bgA by androidx.compose.animation.core.animateFloatAsState(if (on) 1f else 0f, label = "t")
                        Box(Modifier.size(48.dp).then(if (on) Modifier else side).clip(CircleShape).background(onBg.copy(alpha = bgA))
                            .semantics { stateDescription = if (on) "Activado" else "Desactivado" }
                            .bounceClick(bnc, click), contentAlignment = Alignment.Center) {
                            Icon(icon, desc, tint = androidx.compose.ui.graphics.lerp(offIc, onIc, bgA), modifier = Modifier.size(24.dp))
                        }
                    }
                    if (pfx.hideShuf) Box(Modifier.size(48.dp))
                    else Toggle(vm.shuffle, Icons.Rounded.Shuffle, "Aleatorio") { vm.toggleShuffle() }
                    Box(Modifier.size(52.dp).then(side).bounceClick(bnc) { vm.prev() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = sideTint, modifier = Modifier.size(34.dp)) }
                    val pShape = playShape(pfx.playShape)
                    val pBg: Brush = when (pfx.playColor) {
                        "white" -> androidx.compose.ui.graphics.SolidColor(Color.White)
                        "gray" -> androidx.compose.ui.graphics.SolidColor(P.surface2)
                        in setOf("auto") -> if (futur) Brush.linearGradient(listOf(c1, c2)) else P.grad
                        else -> androidx.compose.ui.graphics.SolidColor(pfxColor(pfx.playColor, P.rose))
                    }
                    val pSize = when (pfx.btnSize) { "s" -> 64.dp; "l" -> 88.dp; else -> 76.dp }
                    val ringC = if (pfx.playColor == "auto" || pfx.playColor == "gray" || pfx.playColor == "white") c1 else pfxColor(pfx.playColor, c1)
                    PlayButton(pfx.playAnim, vm.isPlaying || demoBeat, if (futur && pfx.animated()) fx else null, ringC, pShape,
                        Modifier.tourTarget(vm, "play").size(pSize)) {
                        Box(
                            Modifier.fillMaxSize()
                                .then(when {
                                    !(futur && pfx.playColor == "auto") -> Modifier
                                    // la sombra de Android se congela con figuras con entrantes (flor, estrella): ahí va un brillo
                                    playShapeConvex(pfx.playShape) -> Modifier.shadow(20.dp, pShape, ambientColor = c1, spotColor = c1)
                                    else -> Modifier.drawBehind { drawCircle(Brush.radialGradient(listOf(c1.copy(alpha = 0.45f), Color.Transparent), center, size.minDimension * 0.75f), size.minDimension * 0.75f) }
                                })
                                .clip(pShape).background(pBg)
                                .then(if (tvPlayFr != null) Modifier.focusRequester(tvPlayFr) else Modifier)
                                .bounceClick(bnc) { vm.toggle { emptyList() } },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (vm.isPlaying) "Pausar" else "Reproducir",
                                tint = when {
                                    pfx.playColor == "white" -> Color.Black; pfx.playColor == "gray" -> P.fg
                                    pfx.playColor.startsWith("#") -> if (pfxColor(pfx.playColor, Color.White).luminance() > 0.5f) Color.Black else Color.White
                                    else -> P.ink
                                }, modifier = Modifier.size(pSize * 0.47f))
                            // canción en línea que todavía no empieza: un aro que gira
                            if (vm.loading) CircularProgressIndicator(color = (if (pfx.playColor == "white") Color.Black else Color.White).copy(alpha = 0.8f),
                                strokeWidth = 3.dp, modifier = Modifier.size(pSize * 0.78f))
                        }
                    }
                    Box(Modifier.tourTarget(vm, "next").size(52.dp).then(side).bounceClick(bnc) { vm.next() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SkipNext, "Siguiente", tint = sideTint, modifier = Modifier.size(34.dp)) }
                    if (pfx.hideRep) Box(Modifier.size(48.dp))
                    else Toggle(vm.repeat != Player.REPEAT_MODE_OFF, if (vm.repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        if (vm.repeat == Player.REPEAT_MODE_ONE) "Repetir esta canción" else "Repetir") { vm.cycleRepeat() }
                }
                if (edit == null) {
                    // deslizar hacia arriba desde los botones de abajo (o la rayita) abre la cola; el botón «Cola» sigue igual
                    Column(Modifier.fillMaxWidth().then(qPull)) {
                        Box(Modifier.fillMaxWidth().tourTarget(vm, "chips")) { Chips(vm, d) }
                        Box(Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(50)).background(P.fg.copy(alpha = 0.28f)))
                        }
                    }
                }
                else Box(Modifier.height(6.dp))
            }
            // pantalla ancha con la letra en pantalla completa: la letra ocupa todo (la canción y el tiempo van dentro)
            if (wide && showLyr && vm.lyrFull) Box(Modifier.fillMaxSize()) { coverPart(Modifier.fillMaxSize()) }
            else if (wide) Row(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                // con la letra abierta, la letra ocupa más ancho (y casi todo en pantalla completa)
                val lw = if (showLyr) (if (vm.lyrFull) 0.66f else 0.54f) else 0.42f
                coverPart(Modifier.weight(lw).fillMaxHeight().padding(top = 4.dp, bottom = if (refl) 60.dp else 16.dp, end = 32.dp))
                Column(Modifier.weight(1f - lw).fillMaxHeight(), verticalArrangement = Arrangement.Center) { restPart() }
            }
            else Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                coverPart(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp, bottom = if (refl) 70.dp else 18.dp))
                restPart()
            }
            }
        }
        if (edit == null) QueuePanel(vm, d, qH, qScope, fullH, halfH)
        if (vm.fromPfx && edit == null) Row(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 58.dp)
                .clip(RoundedCornerShape(50)).background(Color(0xC7141219)).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(50))
                .clickable { vm.closePlayer() }.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.ChevronLeft, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Text("Volver a Personalizar", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
        }
    }
}

/**
 * Portada con gestos: ↕ volumen · ↔ (deslizar decidido) siguiente/anterior ·
 * mantener a la derecha ⏩ x2 · mantener a la izquierda ⏪ x2. Tocarla ya no abre la letra.
 */
@Composable
private fun GestureCover(vm: MainVM, s: com.jdct.reproductor.data.Song, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(22.dp), spin: FxEngine? = null, anim: String = "none", demo: Int = 0, gest: com.jdct.reproductor.data.Pfx = com.jdct.reproductor.data.Pfx(), tapLyrics: Boolean = true) {
    val g by androidx.compose.runtime.rememberUpdatedState(gest)
    val enter = remember { Animatable(1f) }
    val seenDemo = remember { mutableIntStateOf(demo) }
    LaunchedEffect(demo) {
        if (demo == seenDemo.intValue) return@LaunchedEffect
        seenDemo.intValue = demo
        if (anim == "none") return@LaunchedEffect
        enter.snapTo(0f)
        enter.animateTo(1f, tween(if (anim == "spin") 600 else 460, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    var lastId by remember { mutableStateOf(s.id) }
    var swiped by remember { mutableStateOf(false) }
    LaunchedEffect(s.id) {
        if (s.id == lastId) return@LaunchedEffect
        lastId = s.id
        // al deslizar ya hay animación propia
        if (swiped) { swiped = false; return@LaunchedEffect }
        if (anim == "none") return@LaunchedEffect
        enter.snapTo(0f)
        enter.animateTo(1f, tween(if (anim == "spin") 600 else 460, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val ctx = LocalContext.current
    val am = remember { ctx.getSystemService(AudioManager::class.java) }
    val max = remember { am?.getStreamMaxVolume(AudioManager.STREAM_MUSIC)?.coerceAtLeast(1) ?: 15 }
    var vol by remember { mutableIntStateOf(am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0) }
    var show by remember { mutableStateOf(false) }
    var released by remember { mutableLongStateOf(0L) }
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offX = remember { Animatable(0f) }
    val density = LocalDensity.current
    LaunchedEffect(released) { if (released > 0) { delay(900); show = false } }
    Box(
        Modifier.fillMaxSize().pointerInput(s.id) {
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var mode = ""
                val timedOut = withTimeoutOrNull(450L) {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        val dd = c.position - down.position
                        if (dd.getDistance() > slop) { mode = if (kotlin.math.abs(dd.y) > kotlin.math.abs(dd.x)) "vol" else "swipe"; break }
                    }
                    false
                } == null
                if (timedOut && !g.gestHold) {
                    do { val ev = awaitPointerEvent() } while (ev.changes.any { it.pressed })
                    return@awaitEachGesture
                }
                if (timedOut) {
                    // mantener presionado: derecha ⏩ x2, izquierda ⏪ x2
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    vm.holdStart(fast = down.position.x >= size.width / 2f)
                    do { val ev = awaitPointerEvent(); ev.changes.forEach { it.consume() } } while (ev.changes.any { it.pressed })
                    vm.holdEnd()
                    return@awaitEachGesture
                }
                // un toque (sin mover el dedo): abre la letra
                if (mode.isEmpty()) { if (tapLyrics) { vm.lyrMode = true; vm.tipOnce("lyrics") }; return@awaitEachGesture }
                if ((mode == "vol" && !g.gestVol) || (mode == "swipe" && !g.gestSwipe)) return@awaitEachGesture
                var acc = 0f
                var dx = 0f
                var last = down.position
                if (mode == "vol") { vol = am?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: vol; show = true }
                val t0 = down.uptimeMillis
                var tEnd = t0
                while (true) {
                    val ev = awaitPointerEvent()
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) { tEnd = c.uptimeMillis; break }
                    val delta = c.position - last; last = c.position; c.consume()
                    if (mode == "vol") {
                        acc -= delta.y
                        // todo el volumen en una vez y media la altura de la portada: se controla con calma (antes un
                        // deslizamiento corto lo llevaba de 1 a 15)
                        val step = size.height * 1.5f / max
                        val n = (acc / step).toInt()
                        if (n != 0) {
                            val nv = (vol + n).coerceIn(0, max)
                            if (nv != vol) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vol = nv; acc -= n * step; runCatching { am?.setStreamVolume(AudioManager.STREAM_MUSIC, vol, 0) }
                        }
                    } else { dx += delta.x; scope.launch { offX.snapTo(dx) } }
                }
                if (mode == "vol") { released = System.currentTimeMillis(); return@awaitEachGesture }
                val fast = kotlin.math.abs(dx) / (tEnd - t0).coerceAtLeast(1) > 0.6f
                val far = with(density) { kotlin.math.abs(dx) > 90.dp.toPx() } || (fast && with(density) { kotlin.math.abs(dx) > 40.dp.toPx() })
                scope.launch {
                    if (far) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val w = size.width.toFloat()
                        val dir = if (dx < 0) 1 else -1
                        offX.animateTo(-dir * w * 1.1f, tween(180))
                        swiped = true
                        if (dir > 0) vm.next() else vm.prev()
                        offX.snapTo(dir * w * 0.6f)
                        offX.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 420f))
                    } else offX.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 420f))
                }
            }
        },
    ) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    val e = enter.value
                    translationX = offX.value + if (anim == "slide") (1 - e) * 0.45f * size.width else 0f
                    alpha = (1f - (kotlin.math.abs(offX.value) / (size.width.coerceAtLeast(1f) * 1.6f)).coerceIn(0f, 0.6f)) * e
                    val sc = when (anim) { "zoom" -> 0.7f + 0.3f * e; "spin" -> 0.75f + 0.25f * e; else -> 1f }
                    scaleX = sc; scaleY = sc
                    rotationZ = (if (spin != null) { spin.tick; spin.ang } else 0f) + (if (anim == "spin") -220f * (1 - e) else 0f) +
                        offX.value / size.width.coerceAtLeast(1f) * 7f   // se inclina un poco al arrastrar
                }
                .clip(shape),
        ) {
            Cover(s, Modifier.fillMaxSize(), radius = 0.dp, px = 700, textSize = 64.sp)
            if (spin != null) VinylOverlay(Modifier.fillMaxSize())
        }
        val hold = vm.holdMode
        AnimatedVisibility(show || hold != null, Modifier.align(Alignment.Center), enter = fadeIn(), exit = fadeOut()) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(Color(0xB3141219)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // íconos blancos (el emoji ⏩ salía como un cuadro amarillo en Xiaomi)
                if (hold != null) {
                    Icon(if (hold == "ff") Icons.Rounded.FastForward else Icons.Rounded.FastRewind, null, tint = Color.White, modifier = Modifier.size(24.dp))
                    Text("x2", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 6.dp))
                }
                else {
                    Icon(if (vol == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp, "Volumen", tint = Color.White)
                    Box(Modifier.padding(horizontal = 10.dp).width(96.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.25f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(vol / max.toFloat()).background(P.grad))
                    }
                    Text("${vol * 100 / max}%", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, softWrap = false,
                        modifier = Modifier.widthIn(min = 40.dp))
                }
            }
        }
    }
}

@Composable
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
private fun SeekBar(vm: MainVM, color: Color = P.rose, times: Boolean = true, thumb: Boolean = true) {
    var dragging by remember { mutableStateOf(false) }
    var dragVal by remember { mutableFloatStateOf(0f) }
    val dur = vm.durMs.coerceAtLeast(1)
    val live = rememberLivePos(vm)
    val online = vm.curId?.let { com.jdct.reproductor.data.Online.isOnline(it) } == true
    Column(Modifier.padding(top = 18.dp)) {
        Slider(
            value = if (dragging) dragVal else live.value.coerceAtMost(dur).toFloat(),
            onValueChange = { dragging = true; dragVal = it },
            onValueChangeFinished = { vm.seek(dragVal.toLong()); dragging = false },
            colors = SliderDefaults.colors(thumbColor = if (thumb) P.fg else Color.Transparent, activeTrackColor = color, inactiveTrackColor = P.line),
            // en línea: detrás, más claro, lo que ya está cargado (como en los videos)
            track = { st ->
                val span = (st.valueRange.endInclusive - st.valueRange.start).coerceAtLeast(1f)
                val frac = ((st.value - st.valueRange.start) / span).coerceIn(0f, 1f)
                val buf = if (online) (vm.bufMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
                val lineC = P.line
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                    val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                    drawRoundRect(lineC, cornerRadius = r)
                    if (buf > frac) drawRoundRect(color.copy(alpha = 0.35f), size = size.copy(width = size.width * buf), cornerRadius = r)
                    drawRoundRect(color, size = size.copy(width = size.width * frac), cornerRadius = r)
                }
            },
            valueRange = 0f..dur.toFloat(),
        )
        if (times) Row(Modifier.fillMaxWidth()) {
            Text(fmtTime(if (dragging) dragVal.toLong() else vm.posMs), color = P.muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(fmtTime(vm.durMs), color = P.muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Chips(vm: MainVM, d: Data) {
    val sleep by Sleep.state.collectAsState()
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(sleep) { while (sleep.atMs > 0) { tick = System.currentTimeMillis(); delay(1000) } }
    // minutos que faltan del temporizador (corto: «25m»)
    val left = if (sleep.atMs > 0) ((sleep.atMs - tick) / 60_000L + 1).coerceAtLeast(1) else 0L
    val speed = d.st.speed
    val awake = d.st.keepAwake
    var more by remember { mutableStateOf(false) }
    // cuatro botones con su nombre corto debajo: Letra · Cola · Temporizador · Más (lo demás va dentro de «Más»)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Top) {
        CaptionPill(if (vm.lyrMode) Icons.Rounded.Album else Icons.Rounded.Lyrics, if (vm.lyrMode) "Portada" else "Letra", vm.lyrMode, Modifier.tourTarget(vm, "chipLyr")) {
            vm.lyrMode = !vm.lyrMode; if (!vm.lyrMode) vm.lyrFull = false else vm.tipOnce("lyrics")
        }
        CaptionPill(Icons.Rounded.QueueMusic, "Cola", false, Modifier.tourTarget(vm, "queue")) { vm.openPage("queue") }
        CaptionPill(Icons.Rounded.Timer, if (left > 0) "$left min" else if (sleep.endOfSong) "Al terminar" else "Temporizador", sleep.active, Modifier.tourTarget(vm, "chipTimer")) { vm.sheet = Sheet.Timer }
        Box {
            CaptionPill(Icons.Rounded.MoreHoriz, "Más", speed != 1f || awake, Modifier.tourTarget(vm, "chipMore")) { more = true }
            androidx.compose.material3.DropdownMenu(more, { more = false }, Modifier.background(P.surface)) {
                MoreItem(Icons.Rounded.Speed, "Velocidad: " + speed.toString().removeSuffix(".0").replace('.', ',') + "x") { more = false; vm.sheet = Sheet.Speed }
                MoreItem(Icons.Rounded.Equalizer, "Ecualizador") { more = false; vm.openPage("eq") }
                MoreItem(if (awake) Icons.Rounded.Lock else Icons.Rounded.LockOpen, if (awake) "Pantalla siempre encendida ✓" else "Mantener la pantalla encendida") {
                    more = false
                    com.jdct.reproductor.data.Store.updateSettings { it.copy(keepAwake = !awake) }
                    vm.toast(if (!awake) "Pantalla siempre encendida" else "La pantalla se apagará normal")
                }
                MoreItem(Icons.Rounded.DirectionsCar, "Modo carro") { more = false; vm.carMode = true }
            }
        }
    }
}

@Composable
private fun MoreItem(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    androidx.compose.material3.DropdownMenuItem(
        text = { Text(text, color = P.fg, fontSize = 14.5.sp) },
        leadingIcon = { Icon(icon, null, tint = P.fg) },
        onClick = onClick,
    )
}

/** Ícono en una cápsula con su nombre corto debajo (como en las apps de música profesionales). */
@Composable
private fun CaptionPill(icon: androidx.compose.ui.graphics.vector.ImageVector, caption: String, on: Boolean, mod: Modifier = Modifier, onClick: () -> Unit) {
    // activo = cápsula clara (como los demás botones), no amarilla
    Column(mod.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.height(42.dp).width(56.dp).clip(RoundedCornerShape(50)).background(if (on) P.fg else P.overlay).bounceClick(true, onClick),
            contentAlignment = Alignment.Center) { Icon(icon, caption, tint = if (on) P.bg else P.fg, modifier = Modifier.size(22.dp)) }
        Text(caption, color = P.fg, fontSize = capSp(11f), fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun IconPill(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, on: Boolean, mod: Modifier = Modifier, text: String? = null, solid: Boolean = false, onClick: () -> Unit) {
    val bg = if (on && solid) P.fg else P.overlay
    val tint = when { on && solid -> P.bg; on -> P.rose; else -> P.fg }
    Row(mod.height(44.dp).widthIn(min = 52.dp).clip(RoundedCornerShape(50)).background(bg).bounceClick(true, onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(icon, desc, tint = tint, modifier = Modifier.size(21.dp))
        if (text != null) Text(text, color = tint, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp), maxLines = 1)
    }
}

@Composable
private fun PChip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, on: Boolean, mod: Modifier = Modifier, onClick: () -> Unit) {
    Row(mod.clip(RoundedCornerShape(50)).background(P.overlay).clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = if (on) P.rose else P.fg, modifier = Modifier.size(16.dp))
        Text(text, color = if (on) P.rose else P.fg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp), maxLines = 1)
    }
}

@Composable
private fun LyricsBox(vm: MainVM, s: com.jdct.reproductor.data.Song, kara: Color? = null, lineColor: Color = P.fg, c1: Color = P.rose, c2: Color = P.amber, align: String = "auto", wideFull: Boolean = false) {
    val id = s.id
    val ver by LyricsRepo.version.collectAsState()
    val lyrics by produceState<com.jdct.reproductor.data.Lyrics?>(null, id, ver) { value = withContext(Dispatchers.IO) { LyricsRepo.load(id) } }
    // en el televisor se lee de lejos: la letra va más grande
    // (en pantalla completa, un poco más grande todavía)
    val sizes = (if (com.jdct.reproductor.Tv.isOn) LYR_SIZES.map { it * 1.25f } else LYR_SIZES).map { if (vm.lyrFull) it * (if (com.jdct.reproductor.Tv.isOn) 1.3f else 1.15f) else it }
    // centrada o a la izquierda (en el televisor, centrada si no se eligió)
    val center = align == "center" || (align == "auto" && com.jdct.reproductor.Tv.isOn)
    // fondo: la portada desenfocada y oscurecida, así se lee aunque la portada o el fondo sean claros
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(if (wideFull) 0.dp else 22.dp))) {
        val l = lyrics
        // televisor (pantalla ancha) en pantalla completa, como Spotify: fondo muy oscuro del color de la portada,
        // a la izquierda la portada grande con el título; a la derecha una columna de letra (lo que suena en blanco, lo demás en un tono claro)
        val side = wideFull && l != null
        LyricsBackdrop(s, c1, c2, deep = side)
        val onC = if (side || lineColor == P.fg) Color.White else lineColor
        androidx.compose.runtime.CompositionLocalProvider(LocalLyrBg provides (if (side) LyrCol.deep(c1) else LyrCol.bg(c1)), LocalLyrDim provides (if (side) LyrCol.tint(c1) else null)) {
        Row(Modifier.fillMaxSize()) {
        if (side) LyricsSidePanel(vm, s, Modifier.weight(0.42f).fillMaxHeight())
        Column(Modifier.weight(if (side) 0.58f else 1f).fillMaxHeight()) {
        if (vm.lyrFull && l != null && !side) LyricsFullHeader(s)
        Box(Modifier.weight(1f).fillMaxWidth().then(if (side) Modifier.padding(top = 24.dp, bottom = 84.dp, end = 48.dp).widthIn(max = 540.dp) else Modifier)) {
        when {
            l == null -> Column(Modifier.fillMaxSize().clickable { vm.lyrMode = false }, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Sin letra", color = Color.White.copy(alpha = 0.8f), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, modifier = Modifier.padding(bottom = 18.dp))
                // la primera vez: cómo conseguir la letra (y elegir la IA)
                if ("guide_ia" !in com.jdct.reproductor.data.Store.settings.collectAsState().value.tipsSeen) Text("¿Cómo consigo la letra? Ver la guía", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 14.dp).clip(RoundedCornerShape(50)).background(P.fg.copy(alpha = 0.12f))
                        .clickable { vm.sheet = Sheet.Guide("ia") }.padding(horizontal = 14.dp, vertical = 7.dp))
                Btn("Buscar", "pri", Icons.Rounded.Search, Modifier.widthIn(min = 200.dp)) { vm.sheet = Sheet.LyrSearch(id) }
                Box(Modifier.height(12.dp))
                Btn("Agregar", "out", Icons.Rounded.Add, Modifier.widthIn(min = 200.dp).tourTarget(vm, "lyradd")) { vm.openLyrEditor(id, "text") }
                Box(Modifier.height(12.dp))
                Btn("Escribir con IA", "out", Icons.Rounded.AutoAwesome, Modifier.widthIn(min = 200.dp)) { vm.aiRun(id, "write") }
            }
            // normal: tocar vuelve a la portada. Pantalla completa: tocar una línea salta a esa parte.
            // en los dos se puede deslizar; al soltar vuelve sola a la línea que suena
            // estilo Spotify: lo que suena en blanco (o en el color que se eligió para la letra)
            l.synced -> SyncedLyricsView(vm, l, if (side) (if (kara != null) onC else null) else kara?.let { if (it == c1 || it == lineColor) onC else it }, onC, center && !side, if (side) LYR_SIZES[vm.lyrSize] * 1.2f else sizes[vm.lyrSize])
            else -> PlainLyricsView(vm, l, onC, center && !side, if (side) LYR_SIZES[vm.lyrSize] * 1.2f else sizes[vm.lyrSize])
        }
        }
        }
        }
        }
        // la IA trabajando: progreso y botón para detener
        vm.aiBusy?.let { msg ->
            // pequeño: solo el porcentaje, para que la letra y el karaoke se sigan viendo
            val pct = Regex("""(\d+)%""").find(msg)?.groupValues?.get(1)
            Row(Modifier.align(Alignment.TopEnd).padding(8.dp).clip(RoundedCornerShape(50)).background(P.surface.copy(alpha = 0.85f))
                .clickable { vm.toast(msg) }.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = P.fg, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                Text("IA ${pct ?: "…"}${if (pct != null) " %" else ""}", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
                Box(Modifier.size(30.dp).clip(CircleShape).clickable { vm.aiStop() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Detener la IA", tint = P.fg, modifier = Modifier.size(16.dp))
                }
            }
        }
        // ajuste rápido: mover toda la letra medio segundo
        if (l != null && l.synced && vm.lyrAdjust) Column(
            Modifier.align(Alignment.TopCenter).padding(10.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.surface).padding(12.dp),
        ) {
            Text("¿La letra no va con la voz?", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Text("Si sale antes que la voz, toca «Retrasar». Si sale después, «Adelantar»." +
                if (vm.lyrMoved != 0L) "  Movida: ${if (vm.lyrMoved > 0) "+" else "−"}${kotlin.math.abs(vm.lyrMoved) / 1000.0} s" else "",
                color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Btn("Adelantar ½ s", "sec", modifier = Modifier.weight(1f)) { vm.lyrNudgeAll(-500) }
                Btn("Retrasar ½ s", "sec", modifier = Modifier.weight(1f)) { vm.lyrNudgeAll(500) }
            }
            Btn("Listo", "pri", modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) { vm.lyrAdjust = false; vm.lyrMoved = 0 }
        }
        if (l != null) {
            val opts = buildList<Triple<androidx.compose.ui.graphics.vector.ImageVector, String, () -> Unit>> {
                add(Triple(if (vm.lyrFull) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, if (vm.lyrFull) "Salir de pantalla completa" else "Pantalla completa") { vm.lyrFull = !vm.lyrFull })
                if (l.synced) add(Triple(Icons.Rounded.Tune, "Ajustar tiempo (va adelantada o atrasada)") { vm.lyrAdjust = true })
                add(Triple(Icons.Rounded.Palette, "Colores y alineación de la letra") { vm.sheet = Sheet.LyrColors })
                // si la letra no es la correcta (otra versión, sin tiempos…), se puede buscar otra
                add(Triple(Icons.Rounded.Search, "Buscar otra letra") { vm.sheet = Sheet.LyrSearch(id) })
                add(Triple(Icons.Rounded.AutoAwesome, "Sincronizar con IA") { vm.aiRun(id, "sync") })
                add(Triple(Icons.Rounded.AutoAwesome, "Escribir de nuevo con IA (desde esta canción)") { vm.aiRun(id, "write") })
                add(Triple(Icons.Rounded.Timer, "Sincronizar") { vm.openLyrEditor(id, "sync") })
                add(Triple(Icons.Rounded.FormatSize, "Tamaño de letra") { vm.lyrSize = (vm.lyrSize + 1) % 3 })
                add(Triple(Icons.Rounded.Edit, "Editar letra") { vm.openLyrEditor(id, "text") })
            }
            Box(Modifier.align(Alignment.BottomEnd).padding(10.dp).tourTarget(vm, "lyrmenu")) {
                // (en el televisor a pantalla completa no se muestra, como en Spotify: ▼ abre las opciones igual)
                if (!(wideFull && com.jdct.reproductor.Tv.isOn)) SmallRound(Icons.Rounded.MoreVert, "Opciones de la letra") { vm.lyrMenu = true }
                if (!com.jdct.reproductor.Tv.isOn) DropdownMenu(vm.lyrMenu, { vm.lyrMenu = false }, containerColor = P.surface2) {
                    opts.forEach { (icon, t, on) ->
                        DropdownMenuItem(text = { Text(t, color = P.fg, fontWeight = FontWeight.SemiBold) }, leadingIcon = { Icon(icon, null, tint = P.fg) }, onClick = { vm.lyrMenu = false; on() })
                    }
                }
            }
            // televisor: un panel dentro de la letra (el menú flotante no recibía «Atrás» y el sistema sacaba la app)
            if (com.jdct.reproductor.Tv.isOn && vm.lyrMenu) {
                val first = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(Unit) { delay(80); runCatching { first.requestFocus() } }
                Box(Modifier.fillMaxSize().background(P.bg.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                    Column(Modifier.padding(16.dp).widthIn(max = 460.dp).clip(RoundedCornerShape(18.dp)).background(P.surface2).tvKeepFocus()
                        .verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
                        Text("Opciones de la letra", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
                        opts.forEachIndexed { k, (icon, t, on) ->
                            var f by remember { mutableStateOf(false) }
                            Row(Modifier.fillMaxWidth()
                                .then(if (k == 0) Modifier.focusRequester(first) else Modifier)
                                .onFocusChanged { f = it.isFocused }
                                .background(if (f) P.fg.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { vm.lyrMenu = false; vm.lyrFocused = true; on() }
                                .padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(icon, null, tint = P.fg, modifier = Modifier.size(22.dp))
                                Text(t, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.padding(start = 14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Reloj grande arriba (con el candado puesto): ideal para la mesa de noche o el carro. */
@Composable
private fun BigClock(font: androidx.compose.ui.text.font.FontFamily) {
    var now by remember { mutableStateOf(java.util.Calendar.getInstance()) }
    LaunchedEffect(Unit) { while (true) { now = java.util.Calendar.getInstance(); delay(5000) } }
    val h = now.get(java.util.Calendar.HOUR_OF_DAY)
    val m = now.get(java.util.Calendar.MINUTE)
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.Bottom) {
        Text("${if (h % 12 == 0) 12 else h % 12}:${m.toString().padStart(2, '0')}", color = P.fg, fontWeight = FontWeight.ExtraBold, fontFamily = font, fontSize = 46.sp, lineHeight = 48.sp, maxLines = 1)
        Text(if (h < 12) " a. m." else " p. m.", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 9.dp, start = 4.dp), maxLines = 1)
    }
}

/**
 * Protector de pantalla: con el candado puesto y tras un rato sin tocar, el reproductor a pantalla completa
 * con el fondo, las luces y los efectos que eligió el usuario. Se mueve despacio para no marcar la pantalla.
 * Un toque lo cierra.
 */
@Composable
fun Screensaver(vm: MainVM, d: Data) {
    val ctx = LocalContext.current
    val act = ctx as? android.app.Activity
    // un toque fuera de los botones: si el teléfono está bloqueado pide desbloquear; si no, vuelve a la app
    val close: () -> Unit = {
        vm.lastTouch = System.currentTimeMillis()
        val km = ctx.getSystemService(android.app.KeyguardManager::class.java)
        if (vm.saverLock && km?.isKeyguardLocked == true && act != null)
            km.requestDismissKeyguard(act, object : android.app.KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { vm.saverLock = false; vm.saver = false }
            })
        else { vm.saverLock = false; vm.saver = false }
    }
    val s = vm.curId?.let { d.byId[it] }
    if (s == null) {
        Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) { detectTapGestures { close() } }, contentAlignment = Alignment.Center) {
            Text("Toca para desbloquear", color = Color.White.copy(alpha = 0.5f), fontSize = 14.sp)
        }
        return
    }
    val pfx = d.st.pfx
    val style = d.st.playerStyle
    val futur = style == "futur"
    val cols = rememberPfxColors(s, pfx)
    val c1 = if (futur) cols.first else P.rose
    val c2 = if (futur) cols.second else P.amber
    val fx = rememberFx(active = futur && pfx.animated(), playing = vm.isPlaying, sim = false, p = pfx)
    val bgfx = remember { BgFx() }
    var host by remember { mutableStateOf(Offset.Zero) }
    var coverRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val t = rememberInfiniteTransition(label = "protector")
    val drift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(40000), RepeatMode.Reverse), label = "mov")
    val breath by t.animateFloat(0.985f, 1.02f, infiniteRepeatable(tween(3200), RepeatMode.Reverse), label = "respira")
    val shape = coverShape(pfx)
    Box(
        Modifier.fillMaxSize().background(Color.Black).onGloballyPositioned { host = it.positionInRoot() }
            .pointerInput(Unit) { detectTapGestures { close() } },
    ) {
        PfxBackground(vm, s, if (style == "simple") "inter" else style, pfx, fx, bgfx, c1, c2, blurDp = pfx.blur.toFloat())
        if (futur && pfx.animated()) Canvas(Modifier.fillMaxSize()) {
            fx.tick
            val r = coverRect
            drawFxLayer(fx, pfx, c1, c2, r?.let { it.center - host }, r?.width ?: 0f, 22.dp.toPx())
        }
        Column(
            Modifier.align(Alignment.Center).graphicsLayer {
                translationX = (drift - 0.5f) * 24.dp.toPx(); translationY = (drift - 0.5f) * 36.dp.toPx()
            }.padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.fillMaxWidth(0.78f).aspectRatio(1f).onGloballyPositioned { coverRect = it.boundsInRoot() }
                    .graphicsLayer {
                        fx.tick
                        val sc = if (futur && pfx.beat) 1 + fx.beat * 0.06f else if (futur) 1f else breath
                        scaleX = sc; scaleY = sc
                        rotationZ = if (futur && pfx.shape == "vinyl") fx.ang else 0f
                    }
                    .then(if (futur && pfx.glow) Modifier.border(2.dp, Brush.linearGradient(listOf(c1, c2)), shape) else Modifier)
                    .clip(shape),
            ) {
                Cover(s, Modifier.fillMaxSize(), radius = 0.dp, px = 700, textSize = 64.sp)
                if (futur && pfx.shape == "vinyl") VinylOverlay(Modifier.fillMaxSize())
            }
            Text(s.title, color = pfxColor(songTitleColor(d.st, s.id), Color.White), fontWeight = FontWeight.ExtraBold, fontFamily = pfxFont(pfx), fontSize = 22.sp, maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 26.dp))
            Text(s.artist, color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
            if (futur && pfx.liveLyr) LiveLyricLine(vm, s, pfxColor(songLyrColor(d.st, s.id), c1), pfx, pfxColor(songKaraColor(d.st, s.id), pfxColor(songLyrColor(d.st, s.id), c1)))
            // controles: anterior, pausa y siguiente (no cierran el protector)
            Row(Modifier.padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                IconButton(onClick = { vm.lastTouch = System.currentTimeMillis(); vm.prev() }) { Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = Color.White, modifier = Modifier.size(36.dp)) }
                Box(Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)).clickable { vm.lastTouch = System.currentTimeMillis(); vm.toggle { emptyList() } },
                    contentAlignment = Alignment.Center) {
                    Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (vm.isPlaying) "Pausar" else "Reproducir", tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { vm.lastTouch = System.currentTimeMillis(); vm.next() }) { Icon(Icons.Rounded.SkipNext, "Siguiente", tint = Color.White, modifier = Modifier.size(36.dp)) }
            }
        }
        Text(if (vm.saverLock) "Toca fuera de los botones para desbloquear" else "Toca para volver", color = Color.White.copy(alpha = 0.35f), fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 18.dp))
    }
}


/** Modo carro: botones gigantes y letra grande para usar sin mirar. La pantalla no se apaga. */
@Composable
fun CarScreen(vm: MainVM, d: Data) {
    val s = vm.curId?.let { d.byId[it] }
    Column(Modifier.fillMaxSize().background(Color.Black).clickable(enabled = false) {}.statusBarsPadding().navigationBarsPadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("MODO CARRO", color = Color.White.copy(alpha = 0.5f), fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.14f)).clickable { vm.carMode = false }.padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text("Salir", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center) {
            Text(s?.title ?: "Nada sonando", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 34.sp, lineHeight = 40.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(s?.artist ?: "", color = Color.White.copy(alpha = 0.6f), fontWeight = FontWeight.SemiBold, fontSize = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            @Composable fun Big(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, size: androidx.compose.ui.unit.Dp, filled: Boolean, onClick: () -> Unit) =
                Box(Modifier.size(size).clip(CircleShape).background(if (filled) Color.White else Color.White.copy(alpha = 0.12f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
                    Icon(icon, desc, tint = if (filled) Color.Black else Color.White, modifier = Modifier.size(size * 0.5f))
                }
            Big(Icons.Rounded.SkipPrevious, "Anterior", 96.dp, false) { vm.prev() }
            Big(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (vm.isPlaying) "Pausar" else "Reproducir", 132.dp, true) { vm.toggle { d.lib.map { it.id } } }
            Big(Icons.Rounded.SkipNext, "Siguiente", 96.dp, false) { vm.next() }
        }
    }
}

@Composable
private fun SmallRound(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(38.dp).clip(CircleShape).background(P.surface2).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = P.fg, modifier = Modifier.size(18.dp))
    }
}

@Suppress("unused")
private val Unused = Color.Transparent

/** Rebote al tocar: el botón se encoge y vuelve con un pequeño salto. */
@Composable
fun Modifier.bounceClick(on: Boolean, onClick: () -> Unit): Modifier {
    val src = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (on && pressed) 0.8f else 1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 700f), label = "rebote")
    return this.graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape)
        .clickable(interactionSource = src, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
}

/**
 * Botón de play con movimiento: «pulse» respira, «beat» late con la música (en Futurista con efectos;
 * si no, respira), «ripple» suelta ondas. Solo se mueve mientras suena.
 */
@Composable
fun PlayButton(anim: String, playing: Boolean, fx: FxEngine?, ring: Color, shape: androidx.compose.ui.graphics.Shape, modifier: Modifier, content: @Composable () -> Unit) {
    val t = rememberInfiniteTransition(label = "play")
    val restart = anim in setOf("ripple", "spin", "orbit", "heartbeat")
    val ms = when (anim) { "ripple" -> 1600; "spin", "orbit" -> 2200; "heartbeat" -> 1100; "float" -> 1700; "wobble" -> 650; "glow" -> 1300; else -> 900 }
    // se lee solo al dibujar (antes rearmaba los botones en cada cuadro)
    val ph = t.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = if (restart) androidx.compose.animation.core.LinearEasing else androidx.compose.animation.core.FastOutSlowInEasing),
        if (restart) RepeatMode.Restart else RepeatMode.Reverse), label = "mov")
    val on = playing && anim != "none"
    Box(modifier
        .drawBehind {
            if (!on) return@drawBehind
            val b = ph.value
            val st = 2.dp.toPx()
            when (anim) {
                "ripple" -> for (k in 0..1) {
                    val f = (b + k * 0.5f) % 1f
                    val sc = 1f + f * 0.55f
                    scale(sc) {
                        drawOutline(shape.createOutline(size, layoutDirection, this), ring.copy(alpha = (1f - f) * 0.45f), style = androidx.compose.ui.graphics.drawscope.Stroke(st / sc))
                    }
                }
                "glow" -> {
                    val r = size.minDimension / 2
                    drawCircle(Brush.radialGradient(listOf(ring.copy(alpha = 0.2f + 0.3f * b), Color.Transparent), center, r * 1.7f), r * 1.7f)
                }
                "spin" -> {
                    val pad = 7.dp.toPx()
                    rotate(b * 360f) {
                        drawArc(Brush.sweepGradient(listOf(Color.Transparent, ring, Color.Transparent, ring.copy(alpha = 0.6f), Color.Transparent), center), 0f, 360f, false,
                            topLeft = androidx.compose.ui.geometry.Offset(-pad, -pad), size = androidx.compose.ui.geometry.Size(size.width + pad * 2, size.height + pad * 2),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    }
                }
                "orbit" -> {
                    val r = size.minDimension / 2 + 10.dp.toPx()
                    for (k in 0..2) {
                        val ang = (b - k * 0.06f) * 6.2832f
                        drawCircle(ring.copy(alpha = 1f - k * 0.3f), (4.5f - k).dp.toPx(), center + androidx.compose.ui.geometry.Offset(kotlin.math.cos(ang) * r, kotlin.math.sin(ang) * r))
                    }
                }
            }
        }
        .graphicsLayer {
            if (!on) return@graphicsLayer
            val b = ph.value
            var sc = 1f
            when (anim) {
                "pulse" -> sc = 1f + b * 0.07f
                "beat" -> if (fx == null) sc = 1f + b * 0.07f else { fx.tick; sc = 1f + fx.beat * 0.14f }
                "heartbeat" -> {
                    val b1 = (1f - kotlin.math.abs(b - 0.12f) / 0.09f).coerceAtLeast(0f)
                    val b2 = (1f - kotlin.math.abs(b - 0.34f) / 0.09f).coerceAtLeast(0f)
                    sc = 1f + 0.1f * (b1 + 0.7f * b2)
                }
                "wobble" -> rotationZ = (b - 0.5f) * 14f
                "float" -> translationY = (0.5f - b) * 9.dp.toPx()
                "glow" -> sc = 1f + b * 0.03f
            }
            scaleX = sc; scaleY = sc
        }) { content() }
}

// ---------- cola que sube desde abajo ----------
private val QSPRING = androidx.compose.animation.core.spring<Float>(dampingRatio = 0.86f, stiffness = 520f)
/** Al soltar: poco → se cierra; hasta la mitad → media pantalla; casi arriba → completa */
private fun qSnap(h: Float, half: Float, full: Float): Int = when {
    h < half * 0.4f -> 0
    h < (half + full) / 2f -> 1
    else -> 2
}
private fun qTarget(k: Int, half: Float, full: Float) = when (k) { 1 -> half; 2 -> full; else -> 0f }

@Composable
private fun androidx.compose.foundation.layout.BoxScope.QueuePanel(
    vm: MainVM, d: Data, qH: Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    scope: kotlinx.coroutines.CoroutineScope, fullH: Float, halfH: Float,
) {
    // cambios que no vienen del dedo (atrás, los botones de arriba del panel)
    LaunchedEffect(vm.qPanel) {
        val t = qTarget(vm.qPanel, halfH, fullH)
        if (qH.value != t) qH.animateTo(t, QSPRING)
    }
    val h = qH.value
    if (h <= 1f) return
    val k = (h / fullH).coerceIn(0f, 1f)
    // fondo oscurecido: tocarlo cierra la cola
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f * k)).pointerInput(Unit) { detectTapGestures { vm.qPanel = 0 } })
    val dens = androidx.compose.ui.platform.LocalDensity.current
    var hd by remember { mutableStateOf(0f) }
    val headDrag = Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragStart = { hd = qH.value },
            onVerticalDrag = { c, dy -> c.consume(); hd = (hd - dy).coerceIn(0f, fullH); val t = hd; scope.launch { qH.snapTo(t) } },
            onDragEnd = { val n = qSnap(hd, halfH, fullH); vm.qPanel = n; scope.launch { qH.animateTo(qTarget(n, halfH, fullH), QSPRING) } },
            onDragCancel = { scope.launch { qH.animateTo(qTarget(vm.qPanel, halfH, fullH), QSPRING) } },
        )
    }
    Column(
        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(with(dens) { h.toDp() })
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(P.bg)
            .border(1.dp, P.fg.copy(alpha = 0.08f), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .clickable(enabled = false) {},
    ) {
        Column(Modifier.fillMaxWidth().then(headDrag).padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(40.dp, 4.dp).clip(RoundedCornerShape(50)).background(P.fg.copy(alpha = 0.3f)))
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Cola de reproducción", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.qPanel = if (vm.qPanel == 2) 1 else 2 }) {
                    Icon(if (vm.qPanel == 2) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                        if (vm.qPanel == 2) "Achicar la cola" else "Ver la cola completa", tint = P.fg)
                }
                IconButton(onClick = { vm.qPanel = 0 }) { Icon(Icons.Rounded.Close, "Cerrar la cola", tint = P.fg) }
            }
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            QueuePage(vm, d)
        }
    }
}
