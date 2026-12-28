package com.jdct.reproductor.ui

import com.jdct.reproductor.tvTextInput

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.luminance
import androidx.compose.material.icons.rounded.FormatColorReset
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.HideImage
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.mutableIntStateOf
import com.jdct.reproductor.data.BgImages
import com.jdct.reproductor.data.LyricShare
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.ArtLoader
import com.jdct.reproductor.data.LyricResult
import com.jdct.reproductor.data.LyricsRepo
import com.jdct.reproductor.data.Override
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.playback.Sleep
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetHost(vm: MainVM, d: Data, sheet: Sheet) {
    val tvCtx = androidx.compose.ui.platform.LocalContext.current
    val tv = remember { com.jdct.reproductor.Tv.on(tvCtx) }
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 20.dp, top = if (tv) 16.dp else 0.dp).navigationBarsPadding()) {
            TourSheetHint(vm)
            when (sheet) {
                is Sheet.SongMenu -> SongMenu(vm, d, sheet.id, sheet.fromPlayer)
                is Sheet.Remove -> RemoveSheet(vm, d, sheet.id)
                is Sheet.ConfirmHide -> ConfirmHide(vm, d, sheet.ids)
                is Sheet.ConfirmDelete -> ConfirmDelete(vm, d, sheet.ids)
                is Sheet.Edit -> EditSheet(vm, d, sheet.id)
                is Sheet.NameEdit -> NameEditSheet(vm, d, sheet.id)
                Sheet.Sort -> SortSheet(vm, d)
                Sheet.Speed -> SpeedSheet(vm, d)
                Sheet.Timer -> TimerSheet(vm)
                Sheet.TimerClock -> TimerClockSheet(vm)
                Sheet.Theme -> ThemeSheet(vm, d)
                is Sheet.AddToList -> AddToListSheet(vm, d, sheet.ids)
                is Sheet.NewList -> NewListSheet(vm, sheet.ids)
                is Sheet.PlMenu -> PlMenuSheet(vm, d, sheet.id)
                is Sheet.PlOrder -> PlOrderSheet(vm, d, sheet.id)
                is Sheet.PlRename -> PlRenameSheet(vm, d, sheet.id)
                is Sheet.PlDelete -> PlDeleteSheet(vm, d, sheet.id)
                is Sheet.PlDeleteMany -> PlDeleteManySheet(vm, d, sheet.ids)
                is Sheet.LyrAdd -> LyrAddSheet(vm, sheet.id)
                is Sheet.LyrEdit -> LyrEditSheet(vm, sheet.id)
                is Sheet.LyrSearch -> LyrSearchSheet(vm, d, sheet.id)
                Sheet.Battery -> BatterySheet(vm)
                is Sheet.LyrSend -> LyrSendSheet(vm, d, sheet.id)
                is Sheet.LyrQR -> LyrQRSheet(vm, d, sheet.id)
                Sheet.DesignSave -> DesignSaveSheet(vm, d)
                Sheet.DesignAll -> DesignAllSheet(vm, d)
                Sheet.Learn -> LearnSheet(vm)
                Sheet.Cast -> CastSheet(vm)
                Sheet.FocusMode -> FocusModeSheet(vm, d)
                Sheet.AutoDesign -> AutoDesignSheet(vm, d)
                Sheet.AiModel -> AiModelSheet(vm)
                is Sheet.Guide -> GuideSheet(vm, sheet.topic, sheet.full)
                Sheet.LyrColors -> LyrColorsSheet(vm, d)
                Sheet.CoverQuick -> CoverQuickSheet(vm, d)
                is Sheet.SongColors -> SongColorsSheet(vm, d, sheet.id)
                is Sheet.DesignMenu -> DesignMenuSheet(vm, d, sheet.id)
                is Sheet.DesignQR -> DesignQRSheet(vm, d, sheet.id)
                is Sheet.SongShare -> SongShareSheet(vm, d, sheet.id)
                Sheet.Alarm -> AlarmSheet(vm)
                Sheet.Year -> YearSheet(vm, d)
                Sheet.Update -> UpdateSheet(vm)
                is Sheet.WhatsNew -> WhatsNewSheet(vm, sheet.version)
                Sheet.GenrePick -> GenrePickSheet(vm)
                Sheet.LyrShareList -> LyrShareListSheet(vm, d)
                Sheet.LyrRecv -> LyrRecvSheet(vm)
                is Sheet.LyrAssign -> LyrAssignSheet(vm, d, sheet.raw, sheet.ids)
                Sheet.PfxUnsaved -> {
                    SheetTitle("¿Guardar los cambios?")
                    Hint("Cambiaste cómo se ve el reproductor.", Modifier.padding(bottom = 14.dp))
                    BtnRow {
                        Btn("Descartar", "sec", modifier = Modifier.weight(1f)) { vm.pfxDiscard() }
                        Btn("Guardar", "pri", modifier = Modifier.weight(1f)) { vm.sheet = null; vm.pfxSave() }
                    }
                }
                Sheet.Style -> {
                    SheetTitle("Estilo del reproductor")
                    StyleCards(d.st.playerStyle) { k ->
                        Store.updateSettings { it.copy(playerStyle = k) }
                        vm.sheet = null
                        vm.toast("Estilo: " + styleName(k))
                    }
                    Hint("«Simple» gasta menos batería y va mejor en celulares antiguos.", Modifier.padding(top = 12.dp))
                }
            }
        }
    }
    AppSheet(onDismiss = { vm.sheet = null }) { body() }
}

/** Hoja que sube desde abajo; en el televisor, ventana centrada */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    if (com.jdct.reproductor.Tv.isOn) {
        // televisor: ventana centrada. La hoja de abajo se arrastraba sola al mover el foco con las flechas
        // (quedaba escondida sin cerrarse) y el control no entraba bien en ella. «Atrás» la cierra.
        androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss,
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxWidth(0.72f).fillMaxHeight(0.92f), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(P.surface)) { content() }
            }
        }
    } else ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = P.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = P.line) },
    ) { content() }
}

@Composable
private fun SongHead(vm: MainVM, d: Data, id: Long, sub: String? = null) {
    val s = d.byId[id] ?: return
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Cover(s, Modifier.size(52.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(s.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub ?: "${fmtSize(s.kb)} · ${fmtTime(s.durationMs)} · ${fmtDate(s.dateAddedSec)}", color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    GroupDivider()
}

@Composable
private fun SongMenu(vm: MainVM, d: Data, id: Long, fromPlayer: Boolean) {
    val s = d.byId[id] ?: return
    val fav = id in d.favs
    val online = com.jdct.reproductor.data.Online.isOnline(id)
    SongHead(vm, d, id, if (online) "${s.artist} · En línea" else null)
    if (!fromPlayer) MenuItem(Icons.Rounded.QueueMusic, "Reproducir a continuación") { vm.sheet = null; vm.playNext(id, s.title) }
    MenuItem(Icons.Rounded.PlaylistAdd, "Agregar a una lista") { vm.sheet = Sheet.AddToList(listOf(id)) }
    val g = vm.group
    if (!fromPlayer && g?.first == "list") MenuItem(Icons.Rounded.Delete, "Quitar de esta lista") {
        val pid = g.second.toLong()
        Store.removeFromPlaylist(pid, id); vm.sheet = null
        vm.toast("Quitada de la lista", "Deshacer") { Store.addToPlaylist(pid, listOf(id)) }
    }
    MenuItem(if (fav) Icons.Rounded.Star else Icons.Rounded.StarBorder, if (fav) "Quitar de favoritas" else "Agregar a favoritas") {
        Store.toggleFav(id); vm.sheet = null; vm.toast(if (fav) "Quitada de favoritas" else "Agregada a favoritas")
    }
    // tus gustos: no vuelve a salir en la radio ni en «Para ti» (y si está sonando, pasa a la siguiente)
    val T = com.jdct.reproductor.data.Taste
    val no = T.isNo(s.title, s.artist)
    MenuItem(if (no) Icons.Rounded.ThumbDown else Icons.Rounded.ThumbDownOffAlt, if (no) "Quitar «No me interesa»" else "No me interesa",
        if (no) "Puede volver a salir en la radio" else "No te la pondremos en la radio ni en «Para ti»") {
        vm.sheet = null
        if (no) { T.undoNotInterested(s.title, s.artist); vm.toast("Listo: puede volver a salir en la radio") }
        else {
            T.rememberName(s.artist); T.notInterested(s.title, s.artist)
            if (vm.curId == id) vm.next()
            vm.toast("No te la pondremos en la radio", "Deshacer") { T.undoNotInterested(s.title, s.artist) }
        }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // el videoclip de esta canción: se busca en YouTube por artista y título (el enlace de la canción
    // suele ser la versión de solo audio de YouTube Music, que muestra únicamente la portada)
    val q = videoQuery(s.title, s.artist)
    MenuItem(Icons.Rounded.SmartDisplay, "Ver el video", "Busca el videoclip en YouTube y lo ves en línea") {
        vm.sheet = null
        val why = com.jdct.reproductor.data.Online.blocked(ctx)
        if (why != null) vm.toast(why)
        else {
            // si está en la cola, se abren los videos de toda la cola: «siguiente» y «anterior» pasan a la otra canción
            // (antes era un video suelto: «siguiente» no hacía nada y «anterior» volvía a empezar el mismo)
            val qIds = vm.queue.takeIf { id in it }.orEmpty().mapNotNull { qid -> d.byId[qid]?.let { qid to it } }
            fun urlOf(x: Long) = if (com.jdct.reproductor.data.Online.isOnline(x)) com.jdct.reproductor.data.Online.url(x) else com.jdct.reproductor.data.DlStore.urlOf(x)
            val i = android.content.Intent(ctx, com.jdct.reproductor.VideoActivity::class.java).putExtra("title", s.title)
            if (qIds.size > 1) {
                i.putStringArrayListExtra("ytqs", ArrayList(qIds.map { (_, x) -> videoQuery(x.title, x.artist) }))
                    .putStringArrayListExtra("titles", ArrayList(qIds.map { (_, x) -> x.title }))
                    .putStringArrayListExtra("songs", ArrayList(qIds.map { (qid, _) -> urlOf(qid).orEmpty() }))
                    .putExtra("index", qIds.indexOfFirst { it.first == id }.coerceAtLeast(0))
                    .putExtra("ids", qIds.map { it.first }.toLongArray())
                    .putExtra("durs", qIds.map { it.second.durationMs }.toLongArray())
            } else i.putExtra("ytq", q).putExtra("id", id).putExtra("dur", s.durationMs).apply { urlOf(id)?.let { putExtra("song", it) } }
            ctx.startActivity(i)
        }
    }
    MenuItem(Icons.Rounded.Movie, "Descargar video", "Elige calidad y formato") {
        vm.sheet = null
        ctx.startActivity(android.content.Intent(ctx, com.jdct.reproductor.ShareActivity::class.java)
            .putExtra("ytq", q).putExtra("formats", true))
    }
    if (online) {
        val inLib = id in d.olib
        MenuItem(if (inLib) Icons.Rounded.Delete else Icons.Rounded.LibraryAdd, if (inLib) "Quitar de mi biblioteca" else "Agregar a mi biblioteca",
            if (inLib) "Deja de verse en Canciones" else "Aparece en Canciones sin descargarla") {
            vm.sheet = null
            if (inLib) { Store.removeFromLib(listOf(id)); vm.toast("Quitada de tu biblioteca", "Deshacer") { Store.addToLib(listOf(id)) } }
            else { Store.addToLib(listOf(id)); vm.toast("Agregada a tu biblioteca: está en Canciones") }
        }
        val dl = com.jdct.reproductor.data.Downloads.find(com.jdct.reproductor.data.Online.url(id) ?: "")
        MenuItem(Icons.Rounded.Download, if (dl?.state == "done") "Ya está guardada en el teléfono" else "Guardar en el teléfono",
            "Para escucharla sin internet") {
            vm.sheet = null
            val it = com.jdct.reproductor.data.Online.item(id)
            if (it != null && (dl == null || dl.state == "error")) { com.jdct.reproductor.data.Downloads.start(ctx, it); vm.toast("Descargando «${s.title}»") }
            else if (dl?.state == "done") vm.toast("Ya la tienes en Descargar › Descargas")
            else vm.toast("Ya se está descargando")
        }
    } else MenuItem(Icons.Rounded.Edit, "Editar nombre, artista y portada") { vm.sheet = Sheet.Edit(id) }
    // el video de YouTube de esta canción: verlo en línea o bajarlo en el formato que quieras
    val hasBg = remember(id, vm.bgVersion) { BgImages.has(ctx, id) }
    MenuItem(Icons.Rounded.Wallpaper, if (hasBg) "Cambiar el fondo de esta canción" else "Poner un fondo a esta canción") { vm.sheet = null; vm.bgRequest = id }
    if (hasBg) MenuItem(Icons.Rounded.HideImage, "Quitar el fondo de esta canción") { BgImages.remove(ctx, id); vm.bgVersion++; vm.sheet = null; vm.toast("Fondo quitado") }
    val hasLyr = remember(id) { LyricsRepo.rawOf(id).isNotBlank() }
    if (hasLyr) MenuItem(Icons.Rounded.Upload, "Enviar la letra") { vm.sheet = Sheet.LyrSend(id) }
    if (fromPlayer) {
        MenuItem(Icons.Rounded.DirectionsCar, "Modo carro", "Botones gigantes para usar sin mirar") { vm.sheet = null; vm.carMode = true }
        MenuItem(Icons.Rounded.Speed, "Velocidad", value = "${d.st.speed}x") { vm.sheet = Sheet.Speed }
        MenuItem(Icons.Rounded.Timer, "Temporizador de suspensión") { vm.sheet = Sheet.Timer }
    }
    MenuItem(Icons.Rounded.Palette, "Colores del texto y karaoke", if (d.st.songColors.containsKey(id) || d.st.songKara.containsKey(id)) "Esta canción tiene sus propios colores" else "Título, letra y karaoke solo para esta canción") { vm.sheet = Sheet.SongColors(id) }
    if (!online) MenuItem(Icons.Rounded.Share, "Compartir la canción", "Envía el archivo de música por WhatsApp, Bluetooth u otra app") {
        vm.sheet = null
        if (!com.jdct.reproductor.data.ShareSong.send(ctx, listOf(s))) vm.toast("No se pudo abrir para compartir")
    }
    MenuItem(Icons.Rounded.Image, "Compartir como imagen", "Para estados de WhatsApp o historias") { vm.sheet = null; vm.shareImage(id) }
    MenuItem(Icons.Rounded.QrCode2, "Compartir enlace o código QR", "La otra persona la escucha al instante, sin descargarla") { vm.sheet = Sheet.SongShare(id) }
    if (!online) {
        MenuItem(Icons.Rounded.VisibilityOff, "Quitar del reproductor") { vm.sheet = Sheet.ConfirmHide(listOf(id)) }
        MenuItem(Icons.Rounded.Delete, "Eliminar del teléfono", danger = true) { vm.sheet = Sheet.ConfirmDelete(listOf(id)) }
    }
}

@Composable
private fun RemoveSheet(vm: MainVM, d: Data, id: Long) {
    val s = d.byId[id] ?: return
    SongHead(vm, d, id, "${s.artist} · ${fmtSize(s.kb)} · ${fmtTime(s.durationMs)}")
    MenuItem(Icons.Rounded.VisibilityOff, "Quitar del reproductor", "El archivo sigue en el teléfono. Puedes recuperarlo en Ajustes.") { vm.sheet = Sheet.ConfirmHide(listOf(id)) }
    MenuItem(Icons.Rounded.Delete, "Eliminar del teléfono", "Borra el archivo para siempre.", danger = true) { vm.sheet = Sheet.ConfirmDelete(listOf(id)) }
    MenuItem(Icons.Rounded.DoneAll, "Seleccionar varias", "Para quitar, eliminar o agregar a una lista varias a la vez.") { vm.startSel(id) }
    BtnRow { Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null } }
}

@Composable
private fun ConfirmHide(vm: MainVM, d: Data, ids: List<Long>) {
    val one = ids.size == 1
    SheetTitle(if (one) "¿Quitar del reproductor?" else "¿Quitar ${ids.size} canciones del reproductor?")
    Hint(
        (if (one) "«${d.byId[ids[0]]?.title}» dejará de aparecer en la app." else "Dejarán de aparecer en la app.") +
            " Los archivos no se borran y puedes recuperarlos en Ajustes › Quitadas del reproductor.",
    )
    BtnRow {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Quitar", "pri", Icons.Rounded.VisibilityOff, Modifier.weight(1f)) { vm.sheet = null; vm.hide(ids) }
    }
}

@Composable
private fun ConfirmDelete(vm: MainVM, d: Data, ids: List<Long>) {
    val songs = ids.mapNotNull { d.byId[it] }
    if (songs.isEmpty()) return
    val kb = songs.sumOf { it.kb }
    val one = songs.size == 1
    SheetTitle(if (one) "¿Eliminar del teléfono?" else "¿Eliminar ${songs.size} canciones del teléfono?")
    Hint(
        if (one) "Se borrará «${songs[0].title}» (${fmtSize(kb)}). No se puede deshacer."
        else "Se borrarán ${fmtSize(kb)} de archivos para siempre. No se puede deshacer.",
    )
    BtnRow {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Eliminar", "dan", Icons.Rounded.Delete, Modifier.weight(1f)) { vm.sheet = null; vm.deleteRequest = ids }
    }
}

@Composable
private fun field(): androidx.compose.material3.TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = P.rose, unfocusedBorderColor = P.line, focusedTextColor = P.fg, unfocusedTextColor = P.fg,
    cursorColor = P.rose, focusedLabelColor = P.rose, unfocusedLabelColor = P.muted,
    focusedContainerColor = P.surface2, unfocusedContainerColor = P.surface2,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameEditSheet(vm: MainVM, d: Data, id: Long) {
    val f = vm.nameFixes.firstOrNull { it.id == id } ?: return
    var t by remember(id) { mutableStateOf(f.newTitle) }
    var a by remember(id) { mutableStateOf(f.newArtist) }
    SheetTitle("Corregir a mano")
    d.byId[id]?.let { s ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
            Cover(s, Modifier.size(48.dp), radius = 10.dp, textSize = 15.sp)
            Text("Antes: ${f.oldTitle}" + (if (f.oldArtist.isNotBlank()) " · ${f.oldArtist}" else ""), color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 3,
                modifier = Modifier.padding(start = 12.dp).weight(1f))
        }
    }
    OutlinedTextField(t, { t = it }, label = { Text("Nombre") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    Box(Modifier.height(10.dp))
    OutlinedTextField(a, { a = it }, label = { Text("Artista") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("Usar lo de antes", false) { t = f.oldTitle; a = f.oldArtist }
        Chip("Usar la sugerencia", false) { t = f.newTitle; a = f.newArtist }
    }
    BtnRow {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Guardar", "pri", modifier = Modifier.weight(1f)) { if (t.isNotBlank()) vm.editNameFix(id, t, a) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditSheet(vm: MainVM, d: Data, id: Long) {
    val s = d.byId[id] ?: return
    var t by remember(id) { mutableStateOf(s.title) }
    var a by remember(id) { mutableStateOf(s.artist) }
    var al by remember(id) { mutableStateOf(s.album) }
    val hasCustom = Store.coverFile(id).exists()
    SheetTitle("Editar información")
    OnceTip("tip_edit", "Sugerencias mientras escribes", "Escribe el nombre o el artista y toca una sugerencia: se llenan el nombre, todos los artistas y el álbum oficiales. «✓ misma duración» = es tu versión. «+ ft.» agrega invitados.") { vm.sheet = Sheet.Guide("nombres") }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 14.dp)) {
        Cover(s, Modifier.size(96.dp), radius = 16.dp, px = 300, textSize = 28.sp)
        Column(Modifier.padding(start = 14.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Cambiar portada", "sec", Icons.Rounded.Image, Modifier.fillMaxWidth()) { vm.coverRequest = id }
            if (hasCustom) Btn("Quitar portada", "sec", modifier = Modifier.fillMaxWidth()) { ArtLoader.removeCustomCover(id) }
        }
    }
    OutlinedTextField(t, { t = it }, label = { Text("Nombre") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    Box(Modifier.height(10.dp))
    OutlinedTextField(a, { a = it }, label = { Text("Artista") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    // artistas que ya tienes en tu música (lo que vas escribiendo, después de la última coma, «x», «&» o «ft.»)
    val piece = a.split(Regex("""\s*(?:,|&|\bx\b|\bft\.?|\bfeat\.?)\s*""", RegexOption.IGNORE_CASE)).lastOrNull()?.trim().orEmpty()
    val mine = remember(piece, d.all) {
        if (piece.length < 2) emptyList() else d.all.asSequence().flatMap { com.jdct.reproductor.data.NameClean.allArtists("", it.artist).asSequence() }
            .distinct().filter { norm(it).contains(norm(piece)) && !it.equals(piece, true) }.take(6).toList()
    }
    FlowRow(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        mine.forEach { m -> Chip(m, false) { a = a.substring(0, a.length - piece.length) + m } }
        // agregar invitados con el separador correcto
        listOf("+ ft." to " ft. ", "+ x" to " x ", "+ &" to " & ").forEach { (l, sep) -> Chip(l, false) { a = a.trimEnd() + sep } }
    }
    // sugerencias de internet (MusicBrainz) mientras escribes: tocas una y se llenan nombre y artista
    var picked by remember(id) { mutableStateOf("") }
    var sugg by remember(id) { mutableStateOf<List<com.jdct.reproductor.data.MbHit>>(emptyList()) }
    var busy by remember(id) { mutableStateOf(false) }
    LaunchedEffect(t, a) {
        if ("$t|$a" == picked || t.trim().length < 2) return@LaunchedEffect
        kotlinx.coroutines.delay(700)
        busy = true
        sugg = runCatching { com.jdct.reproductor.data.MusicBrainz.suggest(t, a) }.getOrDefault(emptyList())
        busy = false
    }
    if (busy || sugg.isNotEmpty()) {
        Text(if (busy) "BUSCANDO EL NOMBRE OFICIAL…" else "SUGERENCIAS · TOCA UNA", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.7.sp,
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
        sugg.forEach { h ->
            val same = h.durationMs > 0 && kotlin.math.abs(h.durationMs - s.durationMs) <= 4000
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                picked = "${h.title}|${h.artist}"; t = h.title; a = h.artist
                if ((al.isBlank() || al == "Sin álbum" || com.jdct.reproductor.data.NameClean.isUploader(al)) && h.album.isNotBlank()) al = h.album
                sugg = emptyList()
            }.padding(vertical = 7.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (same) Icons.Rounded.CheckCircle else Icons.Rounded.MusicNote, null, tint = if (same) P.fg else P.muted, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(h.title, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(h.artist + (if (h.durationMs > 0) " · " + fmtTime(h.durationMs) else "") + (if (same) " · ✓ misma duración" else ""),
                        color = P.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    Box(Modifier.height(10.dp))
    OutlinedTextField(al, { al = it }, label = { Text("Álbum") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    Hint("Los cambios se ven en toda la app, en la notificación y en el widget.", Modifier.padding(top = 10.dp))
    BtnRow {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Guardar", "pri", modifier = Modifier.weight(1f)) {
            if (t.isBlank()) { vm.toast("El nombre no puede quedar vacío"); return@Btn }
            Store.setOverride(id, Override(t.trim(), a.trim().ifEmpty { "Artista desconocido" }, al.trim()))
            vm.sheet = null; vm.toast("Información guardada")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SortSheet(vm: MainVM, d: Data) {
    SheetTitle("Ordenar por")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        SORTS.forEach { (k, v) ->
            Chip(v.first, d.st.sortKey == k) { Store.updateSettings { it.copy(sortKey = k, sortDesc = v.third) }; vm.sheet = null }
        }
    }
}

@Composable
private fun SpeedSheet(vm: MainVM, d: Data) {
    SheetTitle("Velocidad de reproducción")
    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f).forEach { v ->
        val on = d.st.speed == v
        MenuItem(if (on) Icons.Rounded.Check else null, v.toString().removeSuffix(".0").replace('.', ',') + "x" + if (v == 1f) " · normal" else "", selected = on) {
            Store.updateSettings { it.copy(speed = v) }; vm.sheet = null
        }
    }
}

@Composable
private fun TimerSheet(vm: MainVM) {
    SheetTitle("Temporizador de suspensión")
    Sleep.label()?.let { Hint("Activo: $it", Modifier.padding(bottom = 6.dp)) }
    MenuItem(Icons.Rounded.Schedule, "A una hora exacta", "Por ejemplo, escuchar hasta la 1:30 a. m.") { vm.sheet = Sheet.TimerClock }
    listOf(15 to "15 minutos", 30 to "30 minutos", 45 to "45 minutos", 60 to "1 hora").forEach { (m, l) ->
        MenuItem(Icons.Rounded.Timer, l) { Sleep.minutes(m); vm.sheet = null; vm.toast("Se detiene en $l") }
    }
    MenuItem(Icons.Rounded.PlaylistPlay, "Al terminar la canción") { Sleep.endOfSong(); vm.sheet = null; vm.toast("Se detiene al terminar la canción") }
    MenuItem(Icons.Rounded.TimerOff, "Apagar temporizador") { Sleep.off(); vm.sheet = null; vm.toast("Temporizador apagado") }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimerClockSheet(vm: MainVM) {
    val now = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 1) }
    val st = rememberTimePickerState(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), is24Hour = false)
    val target = remember(st.hour, st.minute) {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, st.hour); set(Calendar.MINUTE, st.minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis
    }
    val tomorrow = Calendar.getInstance().get(Calendar.DAY_OF_YEAR) != Calendar.getInstance().apply { timeInMillis = target }.get(Calendar.DAY_OF_YEAR)
    SheetTitle("Detener a una hora exacta")
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TimePicker(st, colors = TimePickerDefaults.colors(
            clockDialColor = P.surface2, selectorColor = P.rose, timeSelectorSelectedContainerColor = P.rose.copy(alpha = 0.2f),
            timeSelectorSelectedContentColor = P.rose, timeSelectorUnselectedContainerColor = P.surface2, timeSelectorUnselectedContentColor = P.fg,
            periodSelectorSelectedContainerColor = P.rose.copy(alpha = 0.2f), periodSelectorSelectedContentColor = P.rose,
            periodSelectorUnselectedContentColor = P.fg, clockDialUnselectedContentColor = P.fg, clockDialSelectedContentColor = P.ink,
        ))
    }
    Hint("La música se detendrá a las ${Sleep.clock(target)}${if (tomorrow) " de mañana" else ""}, dentro de ${fmtDur(target - System.currentTimeMillis())}.")
    BtnRow {
        Btn("Atrás", "sec", modifier = Modifier.weight(1f)) { vm.sheet = Sheet.Timer }
        Btn("Activar", "pri", modifier = Modifier.weight(1f)) {
            Sleep.at(target); vm.sheet = null
            vm.toast("Se detiene a las ${Sleep.clock(target)} (en ${fmtDur(target - System.currentTimeMillis())})")
        }
    }
}

@Composable
private fun ThemeSheet(vm: MainVM, d: Data) {
    SheetTitle("Tema")
    THEME_KEYS.forEach { k ->
        val on = d.st.theme == k
        MenuItem(if (on) Icons.Rounded.Check else null, themeName(k), selected = on) { Store.updateSettings { it.copy(theme = k) }; vm.sheet = null }
    }
}

@Composable
private fun AddToListSheet(vm: MainVM, d: Data, ids: List<Long>) {
    SheetTitle(if (ids.size == 1) "Agregar a una lista" else "Agregar ${ids.size} canciones a una lista")
    MenuItem(Icons.Rounded.PlaylistAdd, "Nueva lista") { vm.sheet = Sheet.NewList(ids) }
    d.playlists.forEach { p ->
        MenuItem(Icons.Rounded.QueueMusic, p.name, plural(p.songs.size, "canción", "canciones")) {
            val n = Store.addToPlaylist(p.id, ids)
            vm.sheet = null; vm.endSel()
            vm.toast(if (n == 0) "Ya estaba en «${p.name}»" else "${plural(n, "canción agregada", "canciones agregadas")} a «${p.name}»")
        }
    }
}

@Composable
private fun NewListSheet(vm: MainVM, ids: List<Long>) {
    var name by remember { mutableStateOf("") }
    SheetTitle("Nueva lista")
    OutlinedTextField(name, { if (it.length <= 40) name = it }, label = { Text("Nombre") }, placeholder = { Text("Por ejemplo: Para el carro") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    if (ids.isNotEmpty()) Hint("Se agregarán ${if (ids.size == 1) "la canción elegida" else "${ids.size} canciones"}.", Modifier.padding(top = 8.dp))
    BtnRow {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Crear", "pri", modifier = Modifier.weight(1f)) {
            if (name.isBlank()) { vm.toast("Escribe un nombre para la lista"); return@Btn }
            Store.newPlaylist(name.trim(), ids)
            vm.sheet = null; vm.endSel()
            vm.toast("Lista «${name.trim()}» creada" + if (ids.isNotEmpty()) " con ${plural(ids.size, "canción", "canciones")}" else "")
        }
    }
}

/** Ordenar una lista: se arrastran las tres líneas de cada canción */
@Composable
private fun PlOrderSheet(vm: MainVM, d: Data, id: Long) {
    val p = d.playlists.find { it.id == id } ?: return
    SheetTitle("Ordenar «${p.name}»")
    Hint("Mantén y arrastra las tres líneas para mover una canción.")
    val rows = p.songs.withIndex().mapNotNull { (i, sid) -> d.byId[sid]?.let { i to it } }
    val list by androidx.compose.runtime.rememberUpdatedState(rows)
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    var dragK by remember { mutableIntStateOf(-1) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var rowH by remember { mutableFloatStateOf(1f) }
    val target = if (dragK >= 0) (dragK + kotlin.math.round(dragDy / rowH).toInt()).coerceIn(0, rows.lastIndex) else -1
    fun finish() {
        val k = dragK
        if (k >= 0) {
            val to = (k + kotlin.math.round(dragDy / rowH).toInt()).coerceIn(0, list.lastIndex)
            if (to != k) Store.movePlaylistSong(id, list[k].first, list[to].first)
        }
        dragK = -1; dragDy = 0f
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        rows.forEachIndexed { k, (_, s) ->
            val shift = when {
                dragK < 0 || k == dragK -> 0f
                k in (dragK + 1)..target -> -rowH
                k in target until dragK -> rowH
                else -> 0f
            }
            val anim by androidx.compose.animation.core.animateFloatAsState(shift, label = "o$k")
            val dragging = k == dragK
            Row(
                Modifier.fillMaxWidth()
                    .onGloballyPositioned { rowH = it.size.height.toFloat().coerceAtLeast(1f) }
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer { translationY = if (dragging) dragDy else anim; shadowElevation = if (dragging) 16f else 0f }
                    .clip(RoundedCornerShape(12.dp)).background(if (dragging) P.surface2 else P.surface)
                    .padding(start = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Cover(s, Modifier.size(42.dp), radius = 9.dp, textSize = 13.sp)
                Column(Modifier.weight(1f)) {
                    Text(s.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text((if (s.mime == "online") "En línea · " else "") + s.artist, color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier.size(48.dp).pointerInput(k) {
                        detectDragGestures(
                            onDragStart = { dragK = k; dragDy = 0f; haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress) },
                            onDrag = { c, o -> c.consume(); if (dragK >= 0) dragDy = (dragDy + o.y).coerceIn(-dragK * rowH, (list.lastIndex - dragK) * rowH) },
                            onDragEnd = { finish() },
                            onDragCancel = { finish() },
                        )
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.DragHandle, "Arrastra para mover", tint = if (dragging) P.rose else P.muted) }
            }
        }
    }
    BtnRow { Btn("Listo", "pri", modifier = Modifier.weight(1f)) { vm.sheet = null } }
}

@Composable
private fun PlMenuSheet(vm: MainVM, d: Data, id: Long) {
    val p = d.playlists.find { it.id == id } ?: return
    SheetTitle(p.name)
    MenuItem(Icons.Rounded.PlayArrow, "Reproducir") {
        vm.sheet = null
        val ids = p.songs.filter { d.byId[it] != null && it !in d.hidden }
        if (ids.isEmpty()) vm.toast("La lista está vacía") else { vm.playIds(ids, ids.first()); vm.playerOpen = true }
    }
    if (p.songs.size > 1) MenuItem(Icons.Rounded.DragHandle, "Ordenar canciones", "Arrástralas para cambiar el orden") { vm.sheet = Sheet.PlOrder(id) }
    MenuItem(Icons.Rounded.Edit, "Cambiar nombre") { vm.sheet = Sheet.PlRename(id) }
    MenuItem(Icons.Rounded.Delete, "Borrar lista", danger = true) { vm.sheet = Sheet.PlDelete(id) }
}

@Composable
private fun PlRenameSheet(vm: MainVM, d: Data, id: Long) {
    val p = d.playlists.find { it.id == id } ?: return
    var name by remember(id) { mutableStateOf(p.name) }
    SheetTitle("Cambiar nombre")
    OutlinedTextField(name, { if (it.length <= 40) name = it }, label = { Text("Nombre") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    BtnRow {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Guardar", "pri", modifier = Modifier.weight(1f)) {
            if (name.isBlank()) { vm.toast("El nombre no puede quedar vacío"); return@Btn }
            Store.renamePlaylist(id, name.trim()); vm.sheet = null
        }
    }
}

@Composable
private fun PlDeleteSheet(vm: MainVM, d: Data, id: Long) {
    val idx = d.playlists.indexOfFirst { it.id == id }
    val p = d.playlists.getOrNull(idx) ?: return
    val onl = remember(id) { Store.onlineOnlyIn(listOf(id)) }
    var alsoSongs by remember(id) { mutableStateOf(true) }
    SheetTitle("¿Borrar la lista «${p.name}»?")
    if (onl.isEmpty()) Hint("Solo se borra la lista. Las canciones siguen en tu biblioteca.")
    else {
        SwitchRow(null, "Quitar también ${songsWord(onl.size)} en línea",
            "Están solo en esta lista. Las descargadas, las de tu teléfono y tus favoritas se quedan.", alsoSongs) { alsoSongs = it }
    }
    BtnRow {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Borrar lista", "dan", modifier = Modifier.weight(1f)) {
            val gone = if (alsoSongs) onl else emptyList()
            Store.deletePlaylist(id); Store.removeFromLib(gone); vm.group = null; vm.sheet = null
            vm.toast(if (gone.isEmpty()) "Lista borrada" else "Lista y ${songsWord(gone.size)} borradas", "Deshacer") {
                Store.restorePlaylist(p, idx); Store.addToLib(gone)
            }
        }
    }
}

private fun songsWord(n: Int) = if (n == 1) "1 canción" else "$n canciones"

@Composable
private fun PlDeleteManySheet(vm: MainVM, d: Data, ids: List<Long>) {
    // con su posición, para poder deshacer en el mismo orden
    val gone = d.playlists.withIndex().filter { it.value.id in ids }
    if (gone.isEmpty()) return
    val onl = remember(ids) { Store.onlineOnlyIn(ids) }
    var alsoSongs by remember(ids) { mutableStateOf(true) }
    SheetTitle(if (gone.size == 1) "¿Borrar la lista «${gone[0].value.name}»?" else "¿Borrar ${gone.size} listas?")
    if (onl.isEmpty()) Hint("Solo se borran las listas. Las canciones siguen en tu biblioteca.")
    else {
        SwitchRow(null, "Quitar también ${songsWord(onl.size)} en línea",
            "Están solo en ${if (gone.size == 1) "esta lista" else "estas listas"}. Las descargadas, las de tu teléfono y tus favoritas se quedan.", alsoSongs) { alsoSongs = it }
    }
    BtnRow {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Borrar", "dan", modifier = Modifier.weight(1f)) {
            val songs = if (alsoSongs) onl else emptyList()
            gone.forEach { Store.deletePlaylist(it.value.id) }
            Store.removeFromLib(songs)
            vm.selLists.clear(); vm.sheet = null
            val what = if (gone.size == 1) "Lista" else "${gone.size} listas"
            vm.toast(if (songs.isEmpty()) (if (gone.size == 1) "Lista borrada" else "${gone.size} listas borradas") else "$what y ${songsWord(songs.size)} borradas", "Deshacer") {
                gone.sortedBy { it.index }.forEach { Store.restorePlaylist(it.value, it.index) }
                Store.addToLib(songs)
            }
        }
    }
}

@Composable
private fun LyrAddSheet(vm: MainVM, id: Long) {
    SheetTitle("Agregar letra")
    MenuItem(Icons.Rounded.InsertDriveFile, "Elegir archivo del teléfono", ".lrc (avanza con la canción) o .txt (texto normal)") { vm.sheet = null; vm.lrcFileRequest = id }
    MenuItem(Icons.Rounded.Edit, "Escribir o pegar la letra", "Cópiala de donde quieras y pégala aquí") { vm.openLyrEditor(id, "text") }
}

@Composable
private fun LyrEditSheet(vm: MainVM, id: Long) {
    var raw by remember(id) { mutableStateOf(LyricsRepo.rawOf(id)) }
    val had = remember(id) { raw.isNotBlank() }
    SheetTitle("Letra")
    OutlinedTextField(raw, { raw = it }, label = { Text("Pega o escribe la letra") },
        placeholder = { Text("[00:12.50]Primera línea\n[00:16.80]Segunda línea\n\n…o solo el texto, sin tiempos") },
        colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput().heightIn(min = 220.dp))
    Hint("¿No tiene tiempos? Toca «Sincronizar»: suena la canción y tú marcas cada línea cuando empieza.", Modifier.padding(top = 8.dp))
    Btn("Sincronizar con la canción", "out", Icons.Rounded.Timer, Modifier.fillMaxWidth().padding(top = 10.dp)) {
        val l = LyricsRepo.parse(raw)
        if (l == null) vm.toast("Primero pega la letra") else vm.openLyrEditor(id, "sync", raw)
    }
    BtnRow {
        if (had) Btn("Quitar letra", "sec", modifier = Modifier.weight(1f)) { LyricsRepo.save(id, null); vm.sheet = null; vm.toast("Letra quitada") }
        else Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Guardar", "pri", modifier = Modifier.weight(1f)) {
            val l = LyricsRepo.parse(raw)
            LyricsRepo.save(id, if (l == null) null else raw)
            vm.sheet = null; vm.lyrMode = true
            vm.toast(when { l == null -> "Letra quitada"; l.synced -> "Letra sincronizada guardada"; else -> "Letra guardada" })
        }
    }
}

@Composable
private fun LyrSearchSheet(vm: MainVM, d: Data, id: Long) {
    val s = d.byId[id] ?: return
    var results by remember(id) { mutableStateOf<List<LyricResult>?>(null) }
    var error by remember(id) { mutableStateOf<String?>(null) }
    // lo que se busca: el nombre y TODOS los artistas ya identificados (con «remix» si lo tiene); se puede corregir a mano
    var qt by remember(id) { mutableStateOf(s.title) }
    var qa by remember(id) { mutableStateOf(if (s.artist == "Artista desconocido") "" else s.artist) }
    var round by remember(id) { mutableIntStateOf(0) }
    LaunchedEffect(id, round) {
        results = null; error = null
        runCatching { if (round == 0) LyricsRepo.smartSearch(s.title, s.artist, s.durationMs) else LyricsRepo.smartSearch(qt, qa, s.durationMs) }
            .onSuccess { results = it }
            .onFailure { error = "No se pudo conectar. Revisa tu internet e inténtalo de nuevo." }
    }
    SheetTitle("Buscar letra")
    OnceTip("tip_lyrsearch", "¿Cuál elijo?", "La que diga «✓ Tu versión» dura lo mismo que tu canción: esa es. Si ninguna lo dice, toca «Usar esta y que la IA la ubique» y la IA la acomoda a tu canción.") { vm.sheet = Sheet.Guide("ia") }
    // uno debajo del otro: así los nombres largos («Papi Wilo x Ñejo x Don Miguelo») se leen completos
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(qt, { qt = it }, label = { Text("Canción") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
        OutlinedTextField(qa, { qa = it }, label = { Text("Artista") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    }
    // sugerencias del nombre oficial mientras escribes (MusicBrainz): tocas una y busca con esos datos
    var picked by remember(id) { mutableStateOf("${s.title}|${if (s.artist == "Artista desconocido") "" else s.artist}") }
    var sugg by remember(id) { mutableStateOf<List<com.jdct.reproductor.data.MbHit>>(emptyList()) }
    LaunchedEffect(qt, qa) {
        if ("$qt|$qa" == picked || qt.trim().length < 2) { sugg = emptyList(); return@LaunchedEffect }
        kotlinx.coroutines.delay(700)
        sugg = runCatching { com.jdct.reproductor.data.MusicBrainz.suggest(qt, qa) }.getOrDefault(emptyList())
    }
    sugg.forEach { h ->
        val sameL = h.durationMs > 0 && kotlin.math.abs(h.durationMs - s.durationMs) <= 4000
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { picked = "${h.title}|${h.artist}"; qt = h.title; qa = h.artist; sugg = emptyList(); round++ }
            .padding(vertical = 6.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (sameL) Icons.Rounded.CheckCircle else Icons.Rounded.MusicNote, null, tint = if (sameL) P.fg else P.muted, modifier = Modifier.size(18.dp))
            Text(h.title + " · " + h.artist + (if (h.durationMs > 0) " · " + fmtTime(h.durationMs) else "") + (if (sameL) " · ✓ tu versión" else ""),
                color = P.fg, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
        }
    }
    Btn("Buscar con estos datos", "sec", Icons.Rounded.Search, Modifier.fillMaxWidth().padding(bottom = 8.dp, top = 4.dp)) { picked = "$qt|$qa"; sugg = emptyList(); round++ }
    val r = results
    val remix = remember(id) { Regex("""(?i)\bremix\b""").containsMatchIn(s.title) }
    // tu versión no está en internet: se ofrece la más parecida para que la IA la ubique en tu canción
    if (!r.isNullOrEmpty() && r.none { com.jdct.reproductor.data.NameClean.sameLength(it, s.durationMs) }) {
        val near = r.first()
        Column(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(P.surface2).padding(12.dp)) {
            Text("No está la letra de tu versión (${fmtTime(s.durationMs)})", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("La más parecida es «${near.title}» de ${near.artist} (${fmtTime(near.durationSec * 1000L)}). Puedes usarla y la IA ubica cada línea escuchando tu canción.",
                color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
            Btn("Usar esta y que la IA la ubique", "pri", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth()) {
                val text = near.plain ?: near.synced?.let { LyricsRepo.parse(it)?.text }
                if (text.isNullOrBlank()) { vm.toast("Esa letra está vacía"); return@Btn }
                LyricsRepo.save(id, text); vm.sheet = null; vm.lyrMode = true
                vm.aiRun(id, "sync")
            }
        }
    }
    when {
        error != null -> Hint(error!!)
        r == null -> Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(color = P.rose, modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
            Text("  Buscando «${s.title}»…", color = P.muted)
        }
        r.isEmpty() -> Hint("No se encontró. Corrige el nombre de la canción o el artista arriba y toca «Buscar con estos datos», o agrégala tú con «Agregar».")
        else -> r.forEach { x ->
            val same = com.jdct.reproductor.data.NameClean.sameLength(x, s.durationMs)
            val feats = remember(id) { com.jdct.reproductor.data.NameClean.featured(s.title, s.artist) }
            val collab = feats.isNotEmpty() && com.jdct.reproductor.data.NameClean.featHits(x, feats) > 0
            val noRemix = remix && !Regex("""(?i)\bremix\b""").containsMatchIn(x.title)
            val other = !same && x.durationSec > 0 && s.durationMs > 0
            MenuItem(Icons.Rounded.Subject, x.title, (if (same) "✓ Tu versión · " else "") + (if (collab) "✓ Con todos los artistas · " else "") +
                (if (noRemix) "Sin remix · " else "") + "${x.artist} · ${fmtTime(x.durationSec * 1000L)}" +
                (if (other) " (la tuya dura ${fmtTime(s.durationMs)})" else "") + " · " + if (x.synced != null) "Sincronizada" else "Solo texto") {
                val got0 = x.synced ?: x.plain
                val fitted = if (x.synced != null) LyricsRepo.fitToSong(x.synced, x.durationSec, s.durationMs, s.title) else (got0 to false)
                val got = fitted.first
                if (fitted.second) vm.toast("Ajusté los tiempos a tu versión (más lenta o más rápida)")
                // si el nombre del archivo estaba mal, ofrece dejar el nombre correcto
                val fix = same && (!x.title.equals(s.title, true) || !x.artist.equals(s.artist, true))
                if (fix) vm.toast("¿Corregir el nombre?", "Corregir") {
                    Store.setOverride(id, com.jdct.reproductor.data.Override(title = x.title, artist = x.artist, album = Store.overrides.value[id]?.album))
                    vm.toast("Nombre corregido: ${x.title} · ${x.artist}")
                }
                if (vm.pages.lastOrNull() == "lyr" && got != null) { vm.openLyrEditor(id, if (x.synced != null) "sync" else "text", got); vm.toast("Letra cargada: revísala y toca «Guardar letra»") }
                else { LyricsRepo.save(id, got); vm.sheet = null; vm.lyrMode = true; vm.toast("Letra guardada") }
            }
        }
    }
    Hint("Busca aunque el nombre esté mal escrito o tenga «Remix», «Slowed», «Official Video» o el artista en el título. Las letras vienen de LRCLIB (gratis) y se guardan para verlas sin internet.", Modifier.padding(top = 10.dp))
}

/**
 * Marcas con capas propias de ahorro de batería / permisos encima de Android.
 * Cada una tiene sus pantallas; si una no existe en ese modelo se prueba la siguiente y, al final, la info de la app.
 */
enum class Oem(val label: String) {
    XIAOMI("Xiaomi"), SAMSUNG("Samsung"), HUAWEI("Huawei"), HONOR("Honor"), OPPO("OPPO"), REALME("realme"),
    ONEPLUS("OnePlus"), VIVO("vivo"), ASUS("ASUS"), MOTOROLA("Motorola"), OTRO("")
}

fun oem(): Oem {
    val s = (android.os.Build.MANUFACTURER + " " + android.os.Build.BRAND).lowercase()
    return when {
        "xiaomi" in s || "redmi" in s || "poco" in s -> Oem.XIAOMI
        "samsung" in s -> Oem.SAMSUNG
        "honor" in s -> Oem.HONOR
        "huawei" in s -> Oem.HUAWEI
        "oneplus" in s -> Oem.ONEPLUS
        "realme" in s -> Oem.REALME
        "oppo" in s -> Oem.OPPO
        "vivo" in s || "iqoo" in s -> Oem.VIVO
        "asus" in s -> Oem.ASUS
        "motorola" in s || "lenovo" in s -> Oem.MOTOROLA
        else -> Oem.OTRO
    }
}

/** Un consejo con su acceso directo: título, explicación y qué pantallas abrir (en orden) */
class OemTip(val title: String, val sub: String, val open: (android.content.Context) -> Unit)

private fun cmp(pkg: String, cls: String) = Intent().setClassName(pkg, cls)
private fun appDetails(ctx: android.content.Context) = Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
/** Abre la primera pantalla que exista; la última siempre es la info de la app */
private fun openFirst(ctx: android.content.Context, tries: List<Intent>) {
    (tries + appDetails(ctx)).firstOrNull { runCatching { ctx.startActivity(Intent(it).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess }
}

/** El ahorro de batería propio de la marca (aparte del de Android). null = la marca no tiene uno aparte. */
fun oemBatteryTip(): OemTip? = when (val o = oem()) {
    Oem.XIAOMI -> OemTip("Ahorro de batería de Xiaomi", "Toca «Ahorro de batería» y elige «Sin restricciones». Xiaomi tiene su propio ahorro aparte del de Android") { ctx ->
        val pkg = ctx.packageName
        openFirst(ctx, listOf(
            cmp("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity").putExtra("package_name", pkg).putExtra("package_label", "Música"),
            Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY").putExtra("package_name", pkg).putExtra("package_label", "Música"),
        ))
    }
    Oem.SAMSUNG -> OemTip("Batería de Samsung", "Toca «Batería» y elige «Sin restricciones». Así Samsung no pone a Música en suspensión") { ctx -> openFirst(ctx, emptyList()) }
    Oem.OPPO, Oem.REALME, Oem.ONEPLUS -> OemTip("Batería de ${o.label}", "Toca «Uso de batería» y activa «Permitir actividad en segundo plano»") { ctx -> openFirst(ctx, emptyList()) }
    Oem.VIVO -> OemTip("Batería de vivo", "Toca «Batería» y permite el consumo alto en segundo plano para Música") { ctx ->
        openFirst(ctx, listOf(
            cmp("com.iqoo.powersaving", "com.iqoo.powersaving.PowerSavingManagerActivity"),
            cmp("com.vivo.abe", "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity"),
        ))
    }
    else -> null
}

/** Inicio automático / inicio de apps de la marca. null = la marca no lo tiene. */
fun oemAutostartTip(): OemTip? = when (oem()) {
    Oem.XIAOMI -> OemTip("Inicio automático", "Actívalo para Música") { ctx ->
        openFirst(ctx, listOf(
            cmp("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            Intent("miui.intent.action.OP_AUTO_START"),
        ))
    }
    Oem.HUAWEI, Oem.HONOR -> OemTip("Inicio de apps", "Busca Música, desactiva «Gestionar automáticamente» y deja encendidas las tres opciones") { ctx ->
        openFirst(ctx, listOf(
            cmp("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            cmp("com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            cmp("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            cmp("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"),
        ))
    }
    Oem.OPPO, Oem.REALME, Oem.ONEPLUS -> OemTip("Inicio automático", "Actívalo para Música") { ctx ->
        openFirst(ctx, listOf(
            cmp("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            cmp("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            cmp("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            cmp("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
        ))
    }
    Oem.VIVO -> OemTip("Inicio automático", "Permite que Música se inicie en segundo plano") { ctx ->
        openFirst(ctx, listOf(
            cmp("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            cmp("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
            cmp("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
        ))
    }
    Oem.ASUS -> OemTip("Inicio automático", "Permite que Música se inicie sola") { ctx ->
        openFirst(ctx, listOf(
            cmp("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
            Intent().setClassName("com.asus.mobilemanager", "com.asus.mobilemanager.entry.FunctionActivity").setData(Uri.parse("mobilemanager://function/entry/AutoStart")),
        ))
    }
    else -> null
}

/** Permisos extra de la marca para que el reproductor salga sobre la pantalla de bloqueo. null = no hacen falta. */
fun oemLockTip(): OemTip? = when (oem()) {
    Oem.XIAOMI -> OemTip("Permisos de Xiaomi", "En «Otros permisos» pon en «Aceptar»: «Mostrar en pantalla de bloqueo» y «Abrir nuevas ventanas mientras se ejecuta en segundo plano»") { ctx ->
        openFirst(ctx, listOf(Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", ctx.packageName)))
    }
    Oem.VIVO -> OemTip("Permisos de vivo", "Activa «Mostrar en pantalla de bloqueo» y las ventanas en segundo plano si aparecen") { ctx ->
        openFirst(ctx, listOf(
            cmp("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity").putExtra("packagename", ctx.packageName),
        ))
    }
    else -> null
}

@Composable
private fun BatterySheet(vm: MainVM) {
    val ctx = LocalContext.current
    val pm = ctx.getSystemService(PowerManager::class.java)
    val ok = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
    SheetTitle("Que la música no se corte")
    Hint(
        if (ok) "Listo: Música ya puede sonar con la pantalla apagada sin que el ahorro de batería lo cierre."
        else "Muchos teléfonos (Xiaomi, Samsung, Huawei, OPPO, vivo…) cierran las apps en segundo plano para ahorrar batería. Para que la música siga sonando con la pantalla apagada, permite que Música funcione sin restricciones.",
    )
    // la marca tiene su propio ahorro de batería / inicio automático, que también corta la música: accesos directos
    val batt = oemBatteryTip(); val auto = oemAutostartTip()
    if (batt != null || auto != null) {
        Text("En tu ${android.os.Build.BRAND.replaceFirstChar { it.uppercase() }} también:", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
        batt?.let { t -> MenuItem(Icons.Rounded.BatteryAlert, t.title, t.sub) { t.open(ctx) } }
        auto?.let { t -> MenuItem(Icons.Rounded.PlayArrow, t.title, t.sub) { t.open(ctx) } }
    }
    BtnRow {
        Btn(if (ok) "Cerrar" else "Ahora no", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        if (!ok) Btn("Permitir", "pri", modifier = Modifier.weight(1f)) {
            vm.sheet = null
            runCatching {
                ctx.startActivity(Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
            }.onFailure { runCatching { ctx.startActivity(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
        }
    }
}


// ======================= compartir letras =======================

@Composable
private fun LyrShareListSheet(vm: MainVM, d: Data) {
    val withLyr = remember(d.lib) { d.lib.filter { LyricsRepo.rawOf(it.id).isNotBlank() } }
    SheetTitle("Enviar letra")
    if (withLyr.isEmpty()) { Hint("Todavía no tienes letras guardadas. Agrega una desde el botón «Letra» del reproductor."); return }
    Hint("Elige la canción.", Modifier.padding(bottom = 6.dp))
    withLyr.forEach { s ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { vm.sheet = Sheet.LyrSend(s.id) }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(s, Modifier.size(40.dp), radius = 9.dp, textSize = 13.sp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(s.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun LyrSendSheet(vm: MainVM, d: Data, id: Long) {
    val s = d.byId[id] ?: return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    SheetTitle("Enviar letra")
    Hint("«${s.title}» · ${s.artist}", Modifier.padding(bottom = 6.dp))
    fun send(qs: Boolean) {
        vm.sheet = null
        runCatching { LyricShare.send(ctx, s, LyricsRepo.rawOf(id), qs) }.onFailure { vm.toast("No se pudo abrir para compartir") }
    }
    MenuItem(Icons.Rounded.Bolt, "Quick Share", "Al celular que está al lado. Sin internet y en un segundo") { send(true) }
    MenuItem(Icons.Rounded.QrCode2, "Código QR", "El otro celular lo escanea con Música. No necesita nada más") { vm.sheet = Sheet.LyrQR(id) }
    MenuItem(Icons.Rounded.Share, "Otras apps", "WhatsApp, Bluetooth, Telegram, correo…") { send(false) }
}

@Composable
private fun LyrQRSheet(vm: MainVM, d: Data, id: Long) {
    val s = d.byId[id] ?: return
    val chunks = remember(id) { LyricShare.qrChunks(s, LyricsRepo.rawOf(id)) }
    var i by remember(id) { mutableIntStateOf(0) }
    LaunchedEffect(chunks) { if (chunks.size > 1) while (true) { kotlinx.coroutines.delay(1600); i = (i + 1) % chunks.size } }
    val bmp = remember(chunks, i) { LyricShare.qrBitmap(chunks[i]).asImageBitmap() }
    SheetTitle("Código QR")
    Hint("«${s.title}» · " + (if (chunks.size > 1) "son ${chunks.size} códigos: cambian solos, deja la cámara quieta." else "un solo código.") + " En el otro celular: Ajustes › Recibir letra › Escanear.", Modifier.padding(bottom = 10.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Image(bmp, "Código QR de la letra", Modifier.fillMaxWidth(0.82f).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp))
    }
    if (chunks.size > 1) Text("${i + 1} de ${chunks.size}", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), textAlign = TextAlign.Center)
    Btn("Listo", "pri", modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) { vm.sheet = null }
}

@Composable
private fun DesignSaveSheet(vm: MainVM, d: Data) {
    var n by remember { mutableStateOf("Mi diseño ${d.st.designs.size + 1}") }
    SheetTitle("Guardar este diseño")
    OutlinedTextField(n, { n = it.take(24) }, label = { Text("Nombre") }, placeholder = { Text("Por ejemplo: Noche, Para el carro…") }, singleLine = true, colors = field(), modifier = Modifier.fillMaxWidth().tvTextInput())
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Btn("Cancelar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Guardar", "pri", modifier = Modifier.weight(1f)) {
            val name = n.trim().ifEmpty { "Mi diseño" }
            Store.updateSettings { it.copy(designs = it.designs + com.jdct.reproductor.data.Design(System.currentTimeMillis(), name, it.pfx, it.playerStyle)) }
            vm.pedCat = "estilos"; vm.pedSub = pedSubs("estilos", d.st.playerStyle).indexOf("Personalizados").coerceAtLeast(0); vm.pedOpen = true
            vm.sheet = null; vm.toast("Diseño «$name» guardado")
        }
    }
}

@Composable
private fun DesignMenuSheet(vm: MainVM, d: Data, id: Long) {
    val dz = d.st.designs.firstOrNull { it.id == id } ?: return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    SheetTitle(dz.name)
    Hint("Estilo " + styleName(dz.style), Modifier.padding(bottom = 8.dp))
    MenuItem(Icons.Rounded.Check, "Usar este diseño") { vm.useDesign(dz); vm.sheet = null }
    MenuItem(Icons.Rounded.QrCode2, "Compartir por código QR", "Otra persona con Música lo escanea y lo usa tal cual") { vm.sheet = Sheet.DesignQR(id) }
    MenuItem(Icons.Rounded.Delete, "Borrar", danger = true) {
        Store.updateSettings { it.copy(designs = it.designs.filterNot { x -> x.id == id }) }
        vm.sheet = null; vm.toast("Diseño borrado")
    }
}

@Composable
private fun DesignQRSheet(vm: MainVM, d: Data, id: Long) {
    val dz = d.st.designs.firstOrNull { it.id == id } ?: return
    val bmp = remember(id) {
        val o = org.json.JSONObject().apply { put("n", dz.name); put("st", dz.style); put("p", Store.pfxToJson(dz.pfx)) }
        LyricShare.qrBitmap("MD1:" + LyricShare.pack(o.toString())).asImageBitmap()
    }
    SheetTitle("Diseño «${dz.name}»")
    Hint("En el otro celular: Personalizar › Mis diseños › Recibir.", Modifier.padding(bottom = 10.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Image(bmp, "Código QR del diseño", Modifier.fillMaxWidth(0.82f).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp))
    }
    Btn("Listo", "pri", modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) { vm.sheet = null }
}

/** Menú ⋮ de Personalizar: tus diseños, guardar, recibir y restablecer. */
@Composable
private fun DesignAllSheet(vm: MainVM, d: Data) {
    SheetTitle("Mis diseños")
    if (d.st.designs.isEmpty()) Hint("Todavía no tienes diseños guardados.", Modifier.padding(bottom = 8.dp))
    d.st.designs.forEach { dz -> MenuItem(Icons.Rounded.Palette, dz.name, "Estilo " + styleName(dz.style)) { vm.sheet = Sheet.DesignMenu(dz.id) } }
    MenuItem(Icons.Rounded.Add, "Guardar este diseño", "Con un nombre, para usarlo cuando quieras") { vm.sheet = Sheet.DesignSave }
    MenuItem(Icons.Rounded.QrCodeScanner, "Recibir un diseño", "Escanea el código QR de otra persona") { vm.sheet = null; vm.scanParts.clear(); vm.scanTotal = 0; vm.scanRequest = true }
    MenuItem(Icons.Rounded.Restore, "Restablecer todo") { updatePfx { com.jdct.reproductor.data.Pfx() }; vm.sheet = null; vm.toast("Diseño restablecido") }
}

/** Colores del título y la letra solo para una canción (las demás siguen con los de Personalizar). */
@Composable
private fun SongColorsSheet(vm: MainVM, d: Data, id: Long) {
    val s = d.byId[id] ?: return
    val cur = d.st.songColors[id] ?: ("auto" to "auto")
    fun set(t: String?, l: String?) = Store.updateSettings { st ->
        val c = st.songColors[id] ?: ("auto" to "auto")
        val n = (t ?: c.first) to (l ?: c.second)
        st.copy(songColors = if (n.first == "auto" && n.second == "auto") st.songColors - id else st.songColors + (id to n))
    }
    var target by remember { mutableIntStateOf(0) }   // 0 título · 1 letra · 2 karaoke
    val kara = d.st.songKara[id] ?: "auto"
    fun setKara(c: String) = Store.updateSettings { st -> st.copy(songKara = if (c == "auto") st.songKara - id else st.songKara + (id to c)) }
    SheetTitle("Colores del texto y karaoke")
    Hint("Solo para «${s.title}». Las demás canciones siguen con los colores de Personalizar.", Modifier.padding(bottom = 8.dp))
    // muestra en vivo
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF0B0A0F)).padding(14.dp)) {
        Text(s.title, color = readable(pfxColor(cur.first, Color.White), Color(0xFF0B0A0F)), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("Así se ve la letra mientras suena", color = readable(pfxColor(cur.second, P.rose), Color(0xFF0B0A0F)), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        // karaoke: lo ya cantado con su color
        Text(karaText("Y así el karaoke mientras se canta", 0.55f, readable(pfxColor(kara, pfxColor(d.st.pfx.karaColor, P.amber)), Color(0xFF0B0A0F)),
            readable(pfxColor(cur.second, P.rose), Color(0xFF0B0A0F)).copy(alpha = 0.5f)), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
    }
    // qué se pinta
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(12.dp)).background(P.surface2).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf("Título", "Letra", "Karaoke").forEachIndexed { k, l ->
            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (target == k) P.fg else Color.Transparent).clickable { target = k }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center) { Text(l, color = if (target == k) P.bg else P.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
    }
    Hint("Toca un color para «${listOf("Título", "Letra", "Karaoke")[target]}», o «Usar» para pintar los tres con esa paleta (salen de los colores de la portada).", Modifier.padding(bottom = 8.dp))
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val cc by androidx.compose.runtime.produceState<Pair<Color, Color>?>(null, s.id) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.data.CoverColors.of(ctx, s.id) }?.let { Color(it[0]) to Color(it[1]) }
    }
    ColorPalette(when (target) { 0 -> cur.first; 1 -> cur.second; else -> kara }, cover = cc, onScheme = { cols ->
        Store.updateSettings { st -> st.copy(songColors = st.songColors + (id to (cols[0] to cols[1])), songKara = st.songKara + (id to cols[2])) }
    }) { when (target) { 0 -> set(it, null); 1 -> set(null, it); else -> setKara(it) } }
    if (d.st.songColors.containsKey(id) || d.st.songKara.containsKey(id)) Box(Modifier.padding(top = 10.dp)) {
        MenuItem(Icons.Rounded.FormatColorReset, "Usar los colores generales") { Store.updateSettings { it.copy(songColors = it.songColors - id, songKara = it.songKara - id) } }
    }
    Btn("Listo", "pri", modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { vm.sheet = null }
}

/** Fila de colores: «Normal» (el general) y la paleta. */
@Composable
private fun ColorRow(sel: String, onPick: (String) -> Unit) = ColorPalette(sel, onPick = onPick)

/** Todos los colores de la paleta: 12 tonos en 4 intensidades y 6 grises. */
val PALETTE_GRID: List<String> = buildList {
    fun hex(c: Color) = String.format("#%02X%02X%02X", (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())
    val hues = (0 until 12).map { it * 30f }
    listOf(0.30f to 1f, 0.60f to 1f, 0.92f to 0.98f, 0.85f to 0.62f).forEach { (sat, v) -> hues.forEach { h -> add(hex(Color.hsv(h, sat, v))) } }
    listOf(1f, 0.86f, 0.72f, 0.58f, 0.44f, 0.3f).forEach { v -> add(hex(Color(v, v, v))) }
}

/**
 * Pocas paletas sacadas de los colores de la portada [a] y [b]. En cada una el 1.º color es para el título,
 * el 2.º para la letra y el 3.º para el karaoke; «Usar» los pone los tres de una vez.
 */
fun coverPalettes(a: Color, b: Color): List<Pair<String, List<String>>> {
    fun hue(c: Color): Float { val h = FloatArray(3); android.graphics.Color.colorToHSV(c.toArgb(), h); return h[0] }
    fun hex(h: Float, s: Float, v: Float): String { val c = Color.hsv(((h % 360f) + 360f) % 360f, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
        return String.format("#%02X%02X%02X", (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()) }
    val ha = hue(a); val hb = if (kotlin.math.abs(hue(b) - ha) < 18f) ha + 40f else hue(b)
    // punto medio entre dos tonos por el camino corto (rosado + naranja = coral, no celeste)
    fun mid(h1: Float, h2: Float): Float { val d = ((h2 - h1 + 540f) % 360f) - 180f; return h1 + d / 2f }
    fun row(h1: Float, h2: Float, s: Float) = listOf(hex(h1, s * 0.22f, 1f), hex(h1, s, 1f), hex(h2, s, 1f), hex(h1, s * 0.6f, 0.92f),
        hex(h2, s * 0.55f, 1f), hex(mid(h1, h2), s, 0.95f), hex(h2, s * 0.3f, 1f))
    return listOf(
        "De la portada" to row(ha, hb, 0.72f),
        "Al revés" to row(hb, ha, 0.72f),
        "Intensa" to row(ha, hb, 1f),
        "Pastel" to row(ha, hb, 0.38f),
        "Contraste" to row(ha, ha + 180f, 0.8f),
    )
}

/**
 * Paleta de colores: «Normal» (el automático), las paletas con nombre (toca un color para elegirlo
 * o «Usar» para la combinación completa) y «Más colores» con todos los tonos.
 */
@Composable
fun ColorPalette(sel: String, cover: Pair<Color, Color>? = null, onScheme: ((List<String>) -> Unit)? = null, onPick: (String) -> Unit) {
    var more by remember { mutableStateOf(false) }
    val fa = cover?.first ?: P.rose; val fb = cover?.second ?: P.amber
    val pals = remember(fa, fb) { coverPalettes(fa, fb) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(50)).background(if (sel == "auto") P.fg else P.surface2).clickable { onPick("auto") }
            .padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.FormatColorReset, null, tint = if (sel == "auto") P.bg else P.fg, modifier = Modifier.size(16.dp))
            Text("Normal (según el diseño)", color = if (sel == "auto") P.bg else P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp))
        }
        Text(if (cover != null) "SEGÚN LA PORTADA" else "SEGÚN EL DISEÑO (la portada no tiene color)", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.7.sp, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        pals.forEach { (name, cols) ->
            val hasSel = cols.any { it.equals(sel, true) }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (hasSel) P.surface2 else Color.Transparent)
                .padding(horizontal = 6.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                // la tira de colores (cada cuadro se puede tocar)
                Row(Modifier.width(182.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))) {
                    cols.forEach { hex ->
                        val c = pfxColor(hex, Color.White)
                        val on = sel.equals(hex, true)
                        Box(Modifier.weight(1f).height(28.dp).background(c).clickable { onPick(hex) }
                            .then(if (on) Modifier.border(2.5.dp, if (c.luminance() > 0.5f) Color.Black else Color.White) else Modifier),
                            contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Rounded.Check, null, tint = if (c.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                Text(name, color = P.fg, fontSize = 13.5.sp, fontWeight = if (hasSel) FontWeight.Bold else FontWeight.Medium, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 10.dp))
                if (onScheme != null) Box(Modifier.clip(RoundedCornerShape(50)).background(P.fg.copy(alpha = 0.1f)).clickable { onScheme(cols) }
                    .padding(horizontal = 11.dp, vertical = 6.dp)) {
                    Text("Usar", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                }
            }
        }
        // todos los tonos (como «Más colores» de Office)
        Row(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(50)).clickable { more = !more }.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(if (more) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = P.fg, modifier = Modifier.size(20.dp))
            Text(if (more) "Menos colores" else "Más colores", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.padding(start = 4.dp))
        }
        if (more) Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(top = 2.dp)) {
            PALETTE_GRID.chunked(12).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { hex ->
                        val c = pfxColor(hex, Color.White)
                        val on = sel.equals(hex, true)
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(c)
                            .border(if (on) 3.dp else 1.dp, if (on) P.fg else Color.White.copy(alpha = 0.12f), CircleShape)
                            .clickable { onPick(hex) }, contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Rounded.Check, null, tint = if (c.luminance() > 0.5f) Color.Black else Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                    repeat(12 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Panel de la portada (desde la argolla): los cambios se ven en la portada de arriba. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CoverQuickSheet(vm: MainVM, d: Data) {
    val p = d.st.pfx
    val futur = d.st.playerStyle == "futur"
    @Composable fun Lbl(t: String) = Text(t, color = P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.7.sp, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
    @Composable fun Chips(content: @Composable () -> Unit) = androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    SheetTitle("Portada")
    Lbl("TAMAÑO")
    var cov by remember(p.cov) { mutableFloatStateOf(p.cov.toFloat()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Pequeña", color = P.muted, fontSize = 12.sp)
        androidx.compose.material3.Slider(cov, { cov = it; updatePfx { x -> x.copy(cov = it.toInt()) } }, valueRange = 40f..100f, steps = 11,
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = P.fg, activeTrackColor = P.fg, inactiveTrackColor = P.line), modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
        Text("${cov.toInt()} %", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
    }
    Lbl("FORMA")
    Chips { listOf("square" to "Cuadrada", "round" to "Redonda", "vinyl" to "Vinilo", "soft" to "Suave", "leaf" to "Hoja", "arch" to "Arco", "hexagon" to "Hexágono", "octagon" to "Octágono", "diamond" to "Rombo", "flower" to "Flor").forEach { (k, l) -> Chip(l, p.shape == k) { updatePfx { it.copy(shape = k) } } } }
    if (futur) {
        Lbl("BORDE Y MOVIMIENTO")
        Chips {
            Chip("Aro de luz", p.glow) { updatePfx { it.copy(glow = !it.glow) } }
            Chip("Reflejo", p.reflect) { updatePfx { it.copy(reflect = !it.reflect) } }
            Chip("Latido", p.beat) { updatePfx { it.copy(beat = !it.beat) } }
            Chip("Aura", p.aura) { updatePfx { it.copy(aura = !it.aura) } }
            Chip("Anillos", p.rings) { updatePfx { it.copy(rings = !it.rings) } }
            Chip("Glitch", p.glitch) { updatePfx { it.copy(glitch = !it.glitch) } }
        }
    }
    Lbl("AL CAMBIAR DE CANCIÓN")
    Chips { listOf("none" to "Nada", "slide" to "Deslizar", "fade" to "Desvanecer", "zoom" to "Zoom", "spin" to "Girar").forEach { (k, l) -> Chip(l, p.anim == k) { updatePfx { it.copy(anim = k) }; vm.animDemo++ } } }
    Lbl("GESTOS")
    Chips {
        Chip("Volumen ↕", p.gestVol) { updatePfx { it.copy(gestVol = !it.gestVol) } }
        Chip("Cambiar ↔", p.gestSwipe) { updatePfx { it.copy(gestSwipe = !it.gestSwipe) } }
        Chip("Adelantar x2", p.gestHold) { updatePfx { it.copy(gestHold = !it.gestHold) } }
    }
    Box(Modifier.height(16.dp))
    BtnRow {
        Btn("Más opciones del reproductor", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null; vm.pedCat = "portada"; vm.pedSub = 0; vm.pedOpen = true; vm.openPfx() }
        Btn("Listo", "pri", modifier = Modifier.weight(1f)) { vm.sheet = null }
    }
}

/** Colores de la letra (normal) y del karaoke (lo ya cantado), desde el ⋮ de la letra. */
@Composable
private fun LyrColorsSheet(vm: MainVM, d: Data) {
    val p = d.st.pfx
    SheetTitle("Colores de la letra")
    Hint("Si eliges un color que se confunde con el fondo, la app lo aclara u oscurece lo justo para que siempre se lea.", Modifier.padding(bottom = 6.dp))
    var tgt by remember { mutableIntStateOf(0) }   // 0 letra · 1 karaoke
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).clip(RoundedCornerShape(12.dp)).background(P.surface2).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf("Letra", "Karaoke (lo ya cantado)").forEachIndexed { k, l ->
            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (tgt == k) P.fg else Color.Transparent).clickable { tgt = k }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center) { Text(l, color = if (tgt == k) P.bg else P.muted, fontWeight = FontWeight.Bold, fontSize = 13.5.sp) }
        }
    }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val cid = vm.curId
    val cc by androidx.compose.runtime.produceState<Pair<Color, Color>?>(null, cid) {
        value = cid?.let { id -> kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.data.CoverColors.of(ctx, id) } }?.let { Color(it[0]) to Color(it[1]) }
    }
    ColorPalette(if (tgt == 0) p.lyrColor else p.karaColor, cover = cc, onScheme = { cols -> updatePfx { it.copy(lyrColor = cols[1], karaColor = cols[2], karaoke = true) } }) { c ->
        if (tgt == 0) updatePfx { it.copy(lyrColor = c) } else updatePfx { it.copy(karaColor = c, karaoke = true) }
    }
    Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Karaoke", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
        androidx.compose.material3.Switch(p.karaoke, { v -> updatePfx { it.copy(karaoke = v) } })
    }
    // alineación de la letra
    Text("Alineación", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 14.dp))
    val tvOn = com.jdct.reproductor.Tv.isOn
    val curAl = if (p.lyrAlign == "auto") (if (tvOn) "center" else "start") else p.lyrAlign
    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).background(P.surface2).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        listOf("start" to "A la izquierda", "center" to "Centrada").forEach { (k, l) ->
            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (curAl == k) P.fg else Color.Transparent).clickable { updatePfx { it.copy(lyrAlign = k) } }.padding(vertical = 8.dp),
                contentAlignment = Alignment.Center) { Text(l, color = if (curAl == k) P.bg else P.muted, fontWeight = FontWeight.Bold, fontSize = 13.5.sp) }
        }
    }
    Hint("¿Una canción a dúo? En ⋮ › Sincronizar, toca una línea y elige Voz 1, 2, 3 o Todos: cada voz sale con su color.", Modifier.padding(top = 10.dp))
    Btn("Listo", "pri", modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) { vm.sheet = null }
}


/** Un paso numerado de una guía. */
@Composable
private fun GuideStep(n: String, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(P.fg), contentAlignment = Alignment.Center) {
            Text(n, color = P.bg, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
            Text(body, color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
    }
}

/** Tarjeta para elegir la IA: qué tan rápida y qué tan precisa. */
@Composable
private fun AiPickCard(vm: MainVM, m: com.jdct.reproductor.ai.AiModel, emoji: String, speed: String, quality: String, chosen: Boolean, has: Boolean) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp))
        .background(if (chosen) P.fg.copy(alpha = 0.12f) else P.surface2)
        .border(if (chosen) 2.dp else 0.dp, if (chosen) P.fg else Color.Transparent, RoundedCornerShape(16.dp))
        .clickable {
            Store.updateSettings { it.copy(aiPref = m.key) }
            if (!has && vm.aiDl == null) { vm.aiDownload(m); vm.toast("Descargando «${m.label}» (${m.mb} MB)…") }
        }.padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 20.sp)
            Text(m.label, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp).weight(1f))
            Text(if (has) "Descargado" else "${m.mb} MB", color = if (has) P.fg else P.muted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            if (chosen) Icon(Icons.Rounded.CheckCircle, null, tint = P.fg, modifier = Modifier.padding(start = 6.dp).size(18.dp))
        }
        Text("Velocidad: $speed", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
        Text("Al escribir la letra: $quality", color = P.muted, fontSize = 12.5.sp)
    }
}

/** Guías: «Letras e IA» (con la elección de la IA) y «Nombres de las canciones». */
@Composable
private fun GuideSheet(vm: MainVM, topic: String, full: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val st by Store.settings.collectAsState()
    when (topic) {
        "ia" -> {
            SheetTitle("Letras e IA")
            Hint("Así consigues la letra de cualquier canción, con su karaoke. Sigue este orden:", Modifier.padding(bottom = 6.dp))
            GuideStep("1", "Buscar (internet, gratis)", "Letra › Buscar. Casi siempre aparece ya sincronizada. «✓ Tu versión» = dura lo mismo que tu canción.")
            GuideStep("2", "Que la IA la ubique", "Si la letra es de otra versión o viene sin tiempos, la IA escucha tu canción y pone cada línea donde se canta. Es lo más preciso.")
            GuideStep("3", "Escribir con IA (último recurso)", "Si la canción no tiene letra en ningún lado, la IA la escribe escuchándola. Tarda más y puede equivocarse con mucha música: siempre te deja revisarla.")
            Text("ELIGE TU IA", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.7.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            Hint("Funciona sin internet y nada sale del teléfono. Se descarga una sola vez (mejor con Wi-Fi). Para sincronizar siempre se usa la más rápida que tengas; la que elijas aquí es la que ESCRIBE las letras.", Modifier.padding(bottom = 6.dp))
            val ver = vm.aiVer
            fun has(m: com.jdct.reproductor.ai.AiModel) = com.jdct.reproductor.ai.AiLyrics.file(ctx, m).let { it.exists() && it.length() > 1_000_000 }
            val pref = st.aiPref
            val models = com.jdct.reproductor.ai.AiModel.entries
            key(ver) {
                AiPickCard(vm, models[0], "⚡", "la más rápida (sincroniza en menos de 1 min)", "comete más errores", pref == models[0].key, has(models[0]))
                AiPickCard(vm, models[1], "⚖️", "rápida", "acierta bastante", pref == models[1].key, has(models[1]))
                AiPickCard(vm, models[2], "🎯", "más lenta (escribe en 2 a 4 min)", "la que mejor entiende el español con música", pref == models[2].key, has(models[2]))
            }
            vm.aiDl?.let { Text("Descargando… $it", color = P.fg, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
            Hint("Recomendado: «Súper rápido» si solo quieres sincronizar; «Preciso» si quieres que escriba letras.", Modifier.padding(top = 6.dp))
            if (full) {
                Text("MÁS TRUCOS", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.7.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                GuideStep("•", "La letra va adelantada o atrasada", "⋮ de la letra › «Ajustar tiempo»: la mueves medio segundo a la vez mientras suena.")
                GuideStep("•", "La letra es de otra canción", "⋮ de la letra › «Buscar otra letra». Si el nombre está mal, corrígelo primero en «Editar nombre».")
                GuideStep("•", "Corregir a mano", "⋮ de la letra › «Editar letra» (el texto) o «Sincronizar» (tocas «Marcar» cuando se canta cada línea).")
                GuideStep("•", "Que lo haga solo", "Ajustes › Letras: «Buscar la letra sola» y «Sincronizar sola con IA». Cuando suena una canción sin letra, la busca y la sincroniza sin que hagas nada.")
                GuideStep("•", "Borrar o cambiar la IA", "Ajustes › Letras con IA: ahí puedes borrar un modelo para liberar espacio.")
            }
            Btn(if (full) "Listo" else "Entendido", "pri", modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Store.updateSettings { it.copy(tipsSeen = it.tipsSeen + "guide_ia") }; vm.sheet = null
            }
        }
        else -> {
            SheetTitle("Nombres de las canciones")
            Hint("Un nombre bien escrito hace que la letra se encuentre sola. La app te ayuda de tres formas:", Modifier.padding(bottom = 6.dp))
            GuideStep("1", "Se limpian solos", "Al mostrar la lista se quita «Official Video», «Slowed», páginas de descargas, el artista repetido… sin tocar tu archivo (Ajustes › «Mostrar nombres limpios»).")
            GuideStep("2", "Arreglar los nombres de mi música", "Ajustes › Letras. Compara cada canción con MusicBrainz (enciclopedia de música gratuita) y te propone el nombre oficial con acentos y todos los artistas. Solo vienen marcadas las «✓ Verificadas» (mismo nombre y duración). Si algo no te gusta: «Deshacer».")
            GuideStep("3", "Editar nombre", "En ⋮ de cualquier canción. Mientras escribes salen tus artistas y los nombres oficiales: tocas uno y se llenan nombre, artistas y álbum. «+ ft.», «+ x» y «+ &» agregan invitados.")
            if (full) {
                Text("BUENO SABER", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.7.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp))
                GuideStep("•", "Nunca se pierden artistas", "Si MusicBrainz no tiene a todos los invitados, se agregan los que ya tenía tu archivo.")
                GuideStep("•", "Disqueras y canales", "«Pina Records», «VEVO», «Topic»… no son el artista: la app los reconoce y busca el artista de verdad.")
                GuideStep("•", "Letras perdidas", "Si el archivo dice «Pao de Lgrimas», se muestra «Paño de Lágrimas» usando la letra de la canción.")
                GuideStep("•", "Qué sale del teléfono", "Solo el nombre y la duración de la canción que se busca. Tus archivos no se suben a ningún lado.")
            }
            Btn(if (full) "Listo" else "Entendido", "pri", modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Store.updateSettings { it.copy(tipsSeen = it.tipsSeen + "guide_names") }; vm.sheet = null
            }
        }
    }
}

/** Mini tutorial de una sola vez dentro de una hoja: se cierra con «Entendido» y no vuelve a salir. */
@Composable
fun OnceTip(key: String, title: String, body: String, more: (() -> Unit)? = null) {
    val st by Store.settings.collectAsState()
    if (key in st.tipsSeen) return
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(14.dp)).background(P.fg.copy(alpha = 0.08f))
        .border(1.dp, P.fg.copy(alpha = 0.18f), RoundedCornerShape(14.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = P.fg, modifier = Modifier.size(18.dp))
            Text(title, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
        }
        Text(body, color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Entendido", color = P.bg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(P.fg).clickable { Store.updateSettings { it.copy(tipsSeen = it.tipsSeen + key) } }.padding(horizontal = 14.dp, vertical = 7.dp))
            if (more != null) Text("Ver la guía", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(P.surface2).clickable { Store.updateSettings { it.copy(tipsSeen = it.tipsSeen + key) }; more() }.padding(horizontal = 14.dp, vertical = 7.dp))
        }
    }
}

/** Letras con IA: descargar el modelo (una sola vez) o borrarlo. */
@Composable
private fun AiModelSheet(vm: MainVM) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val ver = vm.aiVer
    SheetTitle("Letras con IA (sin internet)")
    Hint("La IA (Whisper) escucha la canción en tu teléfono y escribe la letra con sus tiempos, o sincroniza una letra que no los tiene. " +
        "Funciona sin internet y nada sale del teléfono. Solo hay que descargar el modelo una vez (mejor con Wi-Fi).", Modifier.padding(bottom = 10.dp))
    com.jdct.reproductor.ai.AiModel.entries.forEach { m ->
        val has = remember(ver) { com.jdct.reproductor.ai.AiLyrics.file(ctx, m).let { it.exists() && it.length() > 1_000_000 } }
        MenuItem(if (has) Icons.Rounded.CheckCircle else Icons.Rounded.Download, "${m.label} · ${m.mb} MB",
            m.desc + if (has) " Descargado." else "", selected = has) {
            if (!has) { vm.aiDownload(m); vm.toast("Descargando el modelo «${m.label}»…") }
        }
        if (has) MenuItem(Icons.Rounded.Delete, "Borrar el modelo «${m.label}»", "Libera ${m.mb} MB", danger = true) { com.jdct.reproductor.ai.AiLyrics.remove(ctx, m); vm.aiVer++ }
    }
    vm.aiDl?.let { Text("Descargando… $it", color = P.fg, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
    Hint("Lo más rápido es SINCRONIZAR una letra que ya tienes (búscala primero con «Buscar»): con «Súper rápido» tarda menos de un minuto. ESCRIBIR la letra desde cero tarda más (1 a 4 minutos) y usa el modelo más preciso que tengas. Con mucha música o autotune puede equivocarse: siempre te deja revisar.", Modifier.padding(top = 10.dp))
}

/** Diseño según la hora: uno de día (7 a. m. a 7 p. m.) y otro de noche, automático. */
@Composable
private fun AutoDesignSheet(vm: MainVM, d: Data) {
    val st = d.st
    SheetTitle("Diseño según la hora")
    Hint("De día (7 a. m. a 7 p. m.) se pone uno y de noche otro, solo.", Modifier.padding(bottom = 8.dp))
    MenuItem(if (st.autoTime) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (st.autoTime) "Activado" else "Desactivado", "Toca para " + if (st.autoTime) "apagarlo" else "encenderlo", selected = st.autoTime) {
        Store.updateSettings { it.copy(autoTime = !it.autoTime, autoDay = if (it.autoDay == 0L) it.designs.firstOrNull()?.id ?: 0 else it.autoDay, autoNight = if (it.autoNight == 0L) it.designs.lastOrNull()?.id ?: 0 else it.autoNight) }
    }
    Text("DE DÍA", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.7.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
    st.designs.forEach { dz -> MenuItem(Icons.Rounded.LightMode, dz.name, selected = st.autoDay == dz.id) { Store.updateSettings { it.copy(autoDay = dz.id, autoTime = true) } } }
    Text("DE NOCHE", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, letterSpacing = 0.7.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
    st.designs.forEach { dz -> MenuItem(Icons.Rounded.DarkMode, dz.name, selected = st.autoNight == dz.id) { Store.updateSettings { it.copy(autoNight = dz.id, autoTime = true) } } }
}

/** Qué hace la música en llamadas y audios de otras apps. */
@Composable
private fun FocusModeSheet(vm: MainVM, d: Data) {
    SheetTitle("En llamadas y audios")
    Hint("Por ejemplo, una llamada, una nota de voz de WhatsApp o un video.", Modifier.padding(bottom = 8.dp))
    MenuItem(Icons.Rounded.VolumeDown, "Bajar el volumen", "La música sigue sonando bajito y vuelve a su volumen al terminar", selected = d.st.mixOthers) {
        Store.updateSettings { it.copy(mixOthers = true) }; vm.sheet = null }
    MenuItem(Icons.Rounded.Pause, "Pausar hasta que termine", "La música se detiene y sigue sola cuando termina la llamada o el audio", selected = !d.st.mixOthers) {
        Store.updateSettings { it.copy(mixOthers = false) }; vm.sheet = null }
}

/** Ajustes › Aprende a usar: repetir cualquier tutorial. */
@Composable
private fun LearnSheet(vm: MainVM) {
    SheetTitle("Aprende a usar")
    Hint("Elige un tema: te guío paso a paso, tocando tú cada botón.", Modifier.padding(bottom = 8.dp))
    // tutorial completo que quedó a medias
    val left = Store.settings.collectAsState().value.tourLeft
    if (left.isNotEmpty()) MenuItem(Icons.Rounded.PlayArrow, "Continuar el tutorial completo",
        "Capítulo ${vm.chapterNum()} de ${Store.settings.value.tourTotal}: ${TOUR_TOPICS[left.first()]}") { vm.resumeChapters() }
    TOUR_TOPICS.forEach { (k, name) ->
        val icon = when (k) {
            "basico" -> Icons.Rounded.MusicNote; "ajustes" -> Icons.Rounded.Tune; "reproductor" -> Icons.Rounded.PlayArrow
            "letra" -> Icons.Rounded.Subject; "addlyr" -> Icons.Rounded.Edit; "personalizar" -> Icons.Rounded.Palette
            "listas" -> Icons.Rounded.LibraryAdd; "descargar" -> Icons.Rounded.Download; else -> Icons.Rounded.QueueMusic
        }
        MenuItem(icon, name) { vm.sheet = null; vm.startTour(k, learn = true) }
    }
    MenuItem(Icons.Rounded.AutoAwesome, "Letras e IA (guía completa)", "Buscar, sincronizar y escribir la letra · elegir tu IA") { vm.sheet = Sheet.Guide("ia", full = true) }
    MenuItem(Icons.Rounded.Edit, "Nombres de las canciones (guía completa)", "Arreglar nombres, artistas e invitados") { vm.sheet = Sheet.Guide("nombres", full = true) }
    MenuItem(Icons.Rounded.Restore, "Ver la bienvenida otra vez", "Estilo, gestos, música de internet, efectos y permisos") { vm.sheet = null; vm.onbStep = 0 }
    MenuItem(Icons.Rounded.AutoAwesome, "Volver a ver los mini tutoriales", "Los que salen la primera vez que entras a Personalizar, la letra, la cola, los filtros…") {
        Store.updateSettings { it.copy(tipsSeen = emptySet()) }; vm.sheet = null; vm.toast("Los mini tutoriales volverán a salir")
    }
}

@Composable
private fun LyrRecvSheet(vm: MainVM) {
    SheetTitle("Recibir letra")
    MenuItem(Icons.Rounded.QrCodeScanner, "Escanear código QR", "Del celular de la otra persona") { vm.sheet = null; vm.scanParts.clear(); vm.scanTotal = 0; vm.scanRequest = true }
    MenuItem(Icons.Rounded.InsertDriveFile, "Abrir archivo .lrc", "El que te llegó por Quick Share, WhatsApp, Bluetooth…") { vm.sheet = null; vm.lrcRecvRequest = true }
    Hint("También puedes tocar el archivo en WhatsApp o en Descargas y elegir «Abrir con Música».", Modifier.padding(top = 8.dp))
}

@Composable
private fun LyrAssignSheet(vm: MainVM, d: Data, raw: String, ids: List<Long>) {
    val title = remember(raw) { LyricShare.parseTags(raw)["ti"] }
    SheetTitle("¿De qué canción es esta letra?")
    Hint("No la encontré sola" + (title?.let { " («$it»)" } ?: "") + ". Elige la canción:", Modifier.padding(bottom = 6.dp))
    ids.mapNotNull { d.byId[it] }.forEach { s ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
            LyricsRepo.save(s.id, raw); vm.sheet = null; if (vm.curId == s.id) vm.lyrMode = true; vm.toast("Letra agregada a «${s.title}»")
        }.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(s, Modifier.size(40.dp), radius = 9.dp, textSize = 13.sp)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(s.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${s.artist} · ${fmtTime(s.durationMs)}", color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Qué buscar en YouTube para el video de una canción sin enlace: «artista título» (sin «desconocido») */
fun videoQuery(title: String, artist: String): String {
    val a = artist.trim().takeUnless { it.isBlank() || it.contains("unknown", true) || it.contains("desconocido", true) }
    return if (a == null || title.contains(a, true)) title.trim() else "$a ${title.trim()}"
}
