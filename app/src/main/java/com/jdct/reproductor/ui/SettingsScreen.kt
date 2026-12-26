@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.jdct.reproductor.ui

import com.jdct.reproductor.tvRow
import com.jdct.reproductor.tvTextInput
import androidx.compose.ui.focus.focusRequester
import androidx.compose.material.icons.rounded.Tune

import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import com.jdct.reproductor.data.LyricsRepo
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Person
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.App
import com.jdct.reproductor.data.EQ_LABELS
import com.jdct.reproductor.data.EQ_PRESETS
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.Song
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.shortFolder
import com.jdct.reproductor.playback.Sleep
import com.jdct.reproductor.widget.WidgetLarge
import kotlin.math.roundToInt

private val THEMES = linkedMapOf("system" to "Igual que el teléfono", "dark" to "Oscuro", "light" to "Claro")
fun themeName(k: String) = THEMES[k] ?: "Igual que el teléfono"
val THEME_KEYS get() = THEMES.keys.toList()

@Composable
fun SettingsScreen(vm: MainVM, d: Data) {
    val ctx = LocalContext.current
    val st = d.st
    val sleep by Sleep.state.collectAsState()
    val nf = d.all.map { it.folder }.distinct().count { it in st.excludedFolders }
    // lista larga: barra para desplazarse y flechas para ir al principio o al final (como en la biblioteca)
    val sc = rememberScrollState()
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().verticalScroll(sc).padding(horizontal = 16.dp)) {
        Text("Ajustes", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
        // versión nueva: una tarjeta arriba (sin abrir nada sola); se va cuando actualizas
        com.jdct.reproductor.data.Extras.update?.let { u ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp).clip(RoundedCornerShape(16.dp)).background(P.rose.copy(alpha = 0.12f))
                .clickable { vm.sheet = Sheet.Update }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = P.rose)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Música ${u.version} está disponible", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Toca para ver qué trae. Se instala encima, sin borrar nada", color = P.muted, fontSize = 12.5.sp)
                }
            }
        }

        SectionTitle("Qué aparece en la biblioteca")
        Group {
            Box(Modifier.tourTarget(vm, "filters")) { SetRow(Icons.Rounded.FilterAlt, "Filtros", "Oculta audios que no son música por tamaño y duración", "${d.filtered.size} ocultos", chevron = true) { vm.openPage("filters") } }
            GroupDivider()
            Box(Modifier.tourTarget(vm, "folders")) { SetRow(Icons.Rounded.Folder, "Por carpeta", "Elige de qué carpetas se carga la música", if (nf > 0) plural(nf, "excluida", "excluidas") else "Todas", chevron = true) { vm.openPage("folders") } }
            GroupDivider()
            Box(Modifier.tourTarget(vm, "hiddenrow")) { SetRow(Icons.Rounded.VisibilityOff, "Quitadas del reproductor", "Siguen en el teléfono; puedes recuperarlas", d.all.count { it.id in d.hidden }.toString(), chevron = true) { vm.openPage("hidden") } }
            GroupDivider()
            SetRow(Icons.Rounded.Refresh, "Buscar música nueva", "Vuelve a revisar las carpetas del teléfono", chevron = true) {
                (ctx.applicationContext as App).scheduleScan(0)
                vm.toast("Buscando música nueva…")
            }
        }

        SectionTitle("WhatsApp")
        Group {
            SwitchRow(Icons.Rounded.Chat, "Ocultar audios de WhatsApp", "Notas de voz, audios y documentos de WhatsApp no aparecen en tu biblioteca", st.hideWhatsApp) { v ->
                Store.updateSettings { it.copy(hideWhatsApp = v) }
            }
            GroupDivider()
            SetRow(Icons.Rounded.Search, "Buscar en WhatsApp", "Escucha los audios que te enviaron y guarda las canciones en tu música", d.whatsapp.size.toString(), chevron = true) { vm.openPage("whatsapp") }
        }

        SectionTitle("Reproducción")
        Group {
            SwitchRow(Icons.Rounded.NightsStay, "Seguir sonando con la pantalla apagada", "Controles en la notificación y en la pantalla de bloqueo", st.bgPlay) { v -> Store.updateSettings { it.copy(bgPlay = v) } }
            GroupDivider()
            SwitchRow(Icons.Rounded.Restore, "Reanudar donde quedó", "Al abrir la app, retoma la última canción y posición", st.resume) { v -> Store.updateSettings { it.copy(resume = v) } }
            GroupDivider()
            SetRow(Icons.Rounded.Timer, "Temporizador de suspensión", "Al final la música baja poco a poco", value = Sleep.label() ?: "Apagado", chevron = true) { vm.sheet = Sheet.Timer }
            GroupDivider()
            SetRow(Icons.Rounded.DirectionsCar, "Modo carro", "Botones gigantes y letra grande para usar sin mirar. También funciona con Android Auto", chevron = true) { vm.carMode = true }
            GroupDivider()
            SetRow(Icons.Rounded.Alarm, "Despertador con música", "Te despierta con tu música, empezando bajito", if (com.jdct.reproductor.data.Extras.alarmOn) com.jdct.reproductor.data.Extras.alarmLabel() else "Apagado", chevron = true) { vm.sheet = Sheet.Alarm }
            GroupDivider()
            SetRow(Icons.Rounded.History, "Historial", "Lo que escuchaste, día por día", chevron = true) { vm.openPage("history") }
            GroupDivider()
            SwitchRow(Icons.Rounded.Bookmark, "Recordar dónde quedé en audios largos", "En audios de más de 10 minutos (podcasts, audiolibros) sigue desde donde lo dejaste", st.resumeLong) { v -> Store.updateSettings { it.copy(resumeLong = v) } }
            GroupDivider()
            SetRow(Icons.Rounded.Equalizer, "Ecualizador", value = if (st.eqOn) st.eqPreset else "Apagado", chevron = true) { vm.openPage("eq") }
            GroupDivider()
            SwitchRow(Icons.Rounded.Waves, "Mezclar canciones", "La siguiente empieza mientras la otra termina, sin silencios", st.xfade) { v -> Store.updateSettings { it.copy(xfade = v) } }
            SliderBlock("Duración de la transición", "${st.xfadeSec} s", st.xfadeSec.toFloat(), 1f..12f, 10, st.xfade, "1 s", "12 s") { v ->
                Store.updateSettings { it.copy(xfadeSec = v.roundToInt()) }
            }
            GroupDivider()
            SwitchRow(Icons.Rounded.VolumeUp, "Volumen igualado", "Evita que unas canciones suenen mucho más fuerte que otras", st.normVol) { v -> Store.updateSettings { it.copy(normVol = v) } }
            GroupDivider()
            // se revisa cada vez que se vuelve a la pantalla (por si lo activó en los ajustes del teléfono)
            val battOk = remember(vm.sheet) { ctx.getSystemService(android.os.PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) == true }
            SetRow(Icons.Rounded.BatteryAlert, "Que no se corte la música",
                if (battOk) "Permitido" + (if (oemBatteryTip() != null || oemAutostartTip() != null) " · revisa también los ajustes de ${android.os.Build.BRAND.replaceFirstChar { it.uppercase() }}" else "") else "La música se corta en segundo plano · Arreglar", chevron = true) { vm.sheet = Sheet.Battery }
        }

        SectionTitle("Audífonos y llamadas")
        Group {
            Box(Modifier.tourTarget(vm, "mixrow")) { SetRow(Icons.Rounded.Headphones, "En llamadas y audios", "Qué hace la música si entra una llamada o suena un audio de WhatsApp", if (st.mixOthers) "Bajar volumen" else "Pausar", chevron = true) { vm.sheet = Sheet.FocusMode } }
            GroupDivider()
            SwitchRow(Icons.Rounded.Headphones, "Pausar al desconectar", "Si se desconectan los audífonos o el Bluetooth, la música se pausa", st.hpPause) { v -> Store.updateSettings { it.copy(hpPause = v) } }
            GroupDivider()
            SwitchRow(Icons.Rounded.Bluetooth, "Reanudar al conectar", "Al conectar los audífonos o el Bluetooth, sigue donde quedó", st.hpResume) { v -> Store.updateSettings { it.copy(hpResume = v) } }
        }

        SectionTitle("Apariencia")
        Group {
            SetRow(Icons.Rounded.DarkMode, "Tema", "Modo oscuro, claro o igual que el teléfono", themeName(st.theme), chevron = true) { vm.sheet = Sheet.Theme }
            GroupDivider()
            Box(Modifier.tourTarget(vm, "style")) {
                SetRow(Icons.Rounded.Waves, "Estilo del reproductor", "Simple, intermedio o futurista", styleName(st.playerStyle), chevron = true) { vm.sheet = Sheet.Style }
            }
            GroupDivider()
            Box(Modifier.tourTarget(vm, "pfxrow")) {
                SetRow(Icons.Rounded.Palette, "Personalizar reproductor", "Vinilo, efectos al ritmo, fondo y colores (estilo Futurista)", presetOf(st.pfx)?.name ?: "A mi gusto", chevron = true) { vm.openPfx() }
            }
        }

        SectionTitle("Pantalla de bloqueo y widget")
        Group {
            SwitchRow(Icons.Rounded.Lock, "Reproductor en la pantalla de bloqueo", "Al encender la pantalla con música sonando ves tu reproductor con sus luces y botones, sin desbloquear", st.lockPlayer) { v ->
                Store.updateSettings { it.copy(lockPlayer = v) }
                if (v && !android.provider.Settings.canDrawOverlays(ctx)) {
                    vm.toast("Activa «Mostrar sobre otras apps» para Música")
                    runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + ctx.packageName))) }
                }
            }
            val lockTip = remember { oemLockTip() }
            if (st.lockPlayer && lockTip != null) {
                GroupDivider()
                SetRow(Icons.Rounded.Lock, lockTip.title, lockTip.sub, chevron = true) { lockTip.open(ctx) }
            }
            GroupDivider()
            SwitchRow(Icons.Rounded.Lock, "Protector de pantalla", "Con el candado puesto, tras un rato sin tocar el reproductor se muestra a pantalla completa con sus luces y efectos", st.saver) { v -> Store.updateSettings { it.copy(saver = v) } }
            GroupDivider()
            SetRow(Icons.Rounded.Widgets, "Widget", "Controla la música sin abrir la app", chevron = true) { vm.openPage("widget") }
        }

        SectionTitle("Música en línea")
        Box(Modifier.tourTarget(vm, "onlineset")) { OnlineGroup(vm) }

        SectionTitle("Letras y nombres")
        Group {
            SwitchRow(Icons.Rounded.AutoAwesome, "Buscar la letra sola", "Cuando suena una canción sin letra, la busca en internet y la guarda si está seguro de que es la correcta", st.autoLyrics) { v -> Store.updateSettings { it.copy(autoLyrics = v) } }
            GroupDivider()
            SwitchRow(Icons.Rounded.TextFields, "Mostrar nombres limpios", "Quita «(By …)», páginas web y «Official Video» de los nombres sin cambiar tus archivos", st.cleanNames) { v -> Store.updateSettings { it.copy(cleanNames = v) } }
            GroupDivider()
            val aiM = remember(vm.aiVer) { com.jdct.reproductor.ai.AiLyrics.installed(ctx) }
            SetRow(Icons.Rounded.AutoAwesome, "Letras con IA (sin internet)", "Escribe la letra escuchando la canción, o sincroniza una letra sin tiempos. Sirve para mezclas y remixes",
                vm.aiDl?.let { "Descargando $it" } ?: aiM?.label ?: "Sin descargar", chevron = true) { vm.sheet = Sheet.AiModel }
            if (aiM != null) {
                GroupDivider()
                SwitchRow(Icons.Rounded.AutoAwesome, "Sincronizar sola con IA", "Si el agente encuentra una letra sin tiempos, la IA la ubica escuchando la canción", st.aiAuto) { v -> Store.updateSettings { it.copy(aiAuto = v) } }
            }
            GroupDivider()
            val paused = vm.namePausedAt
            when {
                vm.nameBatch != null -> SetRow(Icons.Rounded.AutoAwesome, "Revisando nombres… (toca para pausar)", "Lo que encuentra ya aparece en la lista", vm.nameBatch) { vm.pauseNameFixes() }
                paused != null -> SetRow(Icons.Rounded.AutoAwesome, "Continuar revisando nombres", "Pausado: sigue desde donde quedó", "${paused.first} de ${paused.second}", chevron = true) { vm.findNameFixes(d.lib, resume = true) }
                else -> SetRow(Icons.Rounded.AutoAwesome, "Arreglar los nombres de mi música",
                    "Compara cada canción con MusicBrainz (enciclopedia de música gratuita) y te propone el nombre oficial con acentos y todos los artistas. Solo se envía el nombre de la canción",
                    chevron = true) { vm.findNameFixes(d.lib) }
            }
            if (vm.nameFixes.isNotEmpty()) {
                GroupDivider()
                SetRow(Icons.Rounded.Edit, "Ver los nombres encontrados", "Elige cuáles aplicar", "${vm.nameFixes.size}", chevron = true) { vm.showNameFixes() }
            }
            if (paused != null) {
                GroupDivider()
                SetRow(Icons.Rounded.Refresh, "Empezar la revisión de nuevo", "Desde la primera canción", chevron = true) { vm.findNameFixes(d.lib) }
            }
            if (vm.nameUndo != null) {
                GroupDivider()
                SetRow(Icons.Rounded.Undo, "Deshacer el último arreglo de nombres", "Vuelven a como estaban (${vm.nameUndo?.size ?: 0} canciones)", chevron = true) { vm.undoNameFixes() }
            }
            GroupDivider()
            SetRow(Icons.Rounded.Search, if (vm.lyrBatch != null) "Buscando letras… (toca para detener)" else "Buscar letras de toda mi música",
                "Revisa todas las canciones sin letra y guarda las que encuentre con seguridad (necesita internet)", vm.lyrBatch, chevron = vm.lyrBatch == null) { vm.findAllLyrics(d.lib) }
            GroupDivider()
            CoverRepairRow(vm, d)
        }
        SectionTitle("Compartir letras")
        Group {
            Box(Modifier.tourTarget(vm, "lyrshare")) {
                SetRow(Icons.Rounded.Upload, "Enviar letra", "Por Quick Share, código QR, WhatsApp o Bluetooth", chevron = true) { vm.sheet = Sheet.LyrShareList }
            }
            GroupDivider()
            SetRow(Icons.Rounded.Download, "Recibir letra", "Escanea el QR o abre el archivo: la app busca sola la canción", chevron = true) { vm.sheet = Sheet.LyrRecv }
        }
        SectionTitle("Tus gustos")
        Group { SetRow(Icons.Rounded.EmojiEvents, "Tu año en música", "Tus canciones y artistas más escuchados del año, para compartir", chevron = true) { vm.sheet = Sheet.Year } }
        Box(Modifier.height(10.dp))
        TasteGroup(vm)
        SectionTitle("Copia de seguridad")
        Group {
            SetRow(Icons.Rounded.Save, "Guardar copia", "Favoritas, listas, letras, portadas, fondos, diseños y ajustes en un archivo", chevron = true) { vm.exportRequest = true }
            GroupDivider()
            SetRow(Icons.Rounded.Restore, "Restaurar copia", "Para pasar todo a otro celular o recuperarlo", chevron = true) { vm.importRequest = true }
        }

        SectionTitle("Ayuda e información")
        Group {
            Box(Modifier.tourTarget(vm, "learn")) { SetRow(Icons.Rounded.School, "Aprende a usar", "Lo básico, los ajustes, el reproductor, la letra, Personalizar…", chevron = true) { vm.sheet = Sheet.Learn } }
            GroupDivider()
            Box(Modifier.tourTarget(vm, "about")) {
                SetRow(Icons.Rounded.Info, "Acerca de", "Versión y creador de la app", appVersion(ctx), chevron = true) { vm.openPage("about") }
            }
            GroupDivider()
            val upd = com.jdct.reproductor.data.Extras.update
            SetRow(Icons.Rounded.SystemUpdate, if (upd != null) "Actualizar a la versión ${upd.version}" else "Buscar actualizaciones",
                if (upd != null) "Hay una versión nueva: se instala encima sin borrar nada" else "Revisa si salió una versión nueva", chevron = true) { vm.sheet = Sheet.Update }
            GroupDivider()
            val errs = remember(vm.sheet) { com.jdct.reproductor.data.Extras.errorCount() }
            SetRow(Icons.Rounded.BugReport, "Enviar registro de errores", "Si algo falló, envíalo por WhatsApp o correo para arreglarlo. No lleva tus canciones ni datos personales",
                if (errs > 0) errs.toString() else "Sin errores", chevron = true) { com.jdct.reproductor.data.Extras.shareLog(ctx) }
            // (la bienvenida está dentro de «Aprende a usar»)
        }
        Box(Modifier.height(24.dp))
        if (sleep.active) Box(Modifier.height(0.dp))
    }
    FastScroll(sc.ctl(), top = 8.dp, bottom = if (vm.curId != null) 22.dp else 8.dp)   // encima de la barra de la canción
    }
}

// ======================= PÁGINAS =======================

@Composable
fun PageHost(vm: MainVM, d: Data, shown: String? = null) {
    // «shown» = la página que se dibuja (durante la animación puede ser la que se está yendo)
    val page = shown ?: vm.pages.lastOrNull() ?: return
    if (page == "pfx") { PfxEditor(vm, d); return }
    val title = when (page) {
        "filters" -> "Filtros"; "ocultos" -> "Ocultos"; "folders" -> "Carpetas"; "hidden" -> "Quitadas del reproductor"
        "eq" -> "Ecualizador"; "queue" -> "Cola de reproducción"; "history" -> "Historial"; "widget" -> "Widget"; "whatsapp" -> "Buscar en WhatsApp"; "names" -> "Nombres para arreglar"; "about" -> "Acerca de"; "pfx" -> "Personalizar reproductor"; "lyr" -> "Letra"; else -> ""
    }
    Column(Modifier.fillMaxSize().background(P.bg).clickable(enabled = false) {}.statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.back() }, modifier = Modifier.tourTarget(vm, "pageback")) { Icon(Icons.Rounded.ArrowBack, "Volver", tint = P.fg) }
            Text(title, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (page == "lyr") { LyrEditorPage(vm, d); return@Column }
        val pageScroll = rememberScrollState()
        Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(pageScroll).padding(horizontal = 16.dp).padding(bottom = if (page == "names") 150.dp else 24.dp)) {
            when (page) {
                "filters" -> FiltersPage(vm, d)
                "ocultos" -> HiddenByFilterPage(vm, d)
                "folders" -> FoldersPage(d)
                "hidden" -> RemovedPage(vm, d)
                "eq" -> EqPage(d)
                "queue" -> QueuePage(vm, d)
                "widget" -> WidgetPage()
                "whatsapp" -> WhatsAppPage(vm, d)
                "names" -> NamesPage(vm, d)
                "about" -> AboutPage(vm, d)
                "history" -> HistoryPage(vm, d)
            }
        }
        // listas largas (cola, WhatsApp, ocultos, quitadas): barra rápida y botones al principio / al final
        if (page in setOf("queue", "whatsapp", "ocultos", "hidden", "names", "history"))
            FastScroll(pageScroll.ctl(), top = 8.dp, bottom = if (page == "names") 150.dp else 8.dp, long = if (page == "queue") vm.queue.size >= 15 else true)
        // nombres: elegir y aplicar siempre a la mano, abajo
        if (page == "names") NamesBar(vm, d, Modifier.align(Alignment.BottomCenter))
        }
    }
}

/** Nombre de quien creó la app (aparece en Acerca de). */
const val CREATOR = "Juan Diego Chamizo Tiafi"

fun appVersion(ctx: android.content.Context): String =
    runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: ""

@Composable
private fun AboutPage(vm: MainVM, d: Data) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Logo(104.dp)
        Text("Música", style = androidx.compose.ui.text.TextStyle(brush = P.grad), fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, modifier = Modifier.padding(top = 12.dp))
        Text("Versión ${appVersion(ctx)}", color = P.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp))
    }
    SectionTitle("Información")
    Group {
        SetRow(Icons.Rounded.Person, "Creado por", CREATOR)
        GroupDivider()
        SetRow(Icons.Rounded.Headphones, "Qué es", "Un reproductor para la música que ya tienes en el teléfono. Sin anuncios, sin cuentas y sin internet (solo «Buscar letra» se conecta).")
        GroupDivider()
        SetRow(Icons.Rounded.Waves, "Estilo actual", "${styleName(d.st.playerStyle)} · ${STYLE_NAMES[d.st.playerStyle]?.second.orEmpty()}")
    }
    Box(Modifier.height(16.dp))
    Btn("Aprende a usar", "pri", Icons.Rounded.School, Modifier.fillMaxWidth()) { vm.sheet = Sheet.Learn }
    Hint("© ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)} $CREATOR", Modifier.fillMaxWidth().padding(top = 18.dp).wrapContentWidth(Alignment.CenterHorizontally))
}

@Composable
private fun FiltersPage(vm: MainVM, d: Data) {
    val st = d.st
    Hint("Oculta los audios que no son música. Los archivos no se borran del teléfono.", Modifier.padding(4.dp))
    SectionTitle("Por tamaño")
    Group {
        SwitchRow(null, "Ocultar audios pequeños", "Una nota de voz o un tono pesa entre 20 y 300 KB; una canción, de 3 a 10 MB", st.sizeOn) { v -> Store.updateSettings { it.copy(sizeOn = v) } }
        SliderBlock("Ocultar archivos menores de", if (st.minKB == 0) "Sin límite" else fmtSize(st.minKB.toDouble()), st.minKB.toFloat(), 0f..3072f, 0, st.sizeOn, "0 KB", "3 MB") { v ->
            Store.updateSettings { it.copy(minKB = (v / 10).roundToInt() * 10) }
        }
    }
    SectionTitle("Por duración")
    Group {
        SwitchRow(null, "Ocultar audios cortos", "Una nota de voz dura segundos; casi todas las canciones duran más de 2 minutos", st.durOn) { v -> Store.updateSettings { it.copy(durOn = v) } }
        SliderBlock("Ocultar audios de menos de", if (st.minSec == 0) "Sin límite" else fmtTime(st.minSec * 1000L), st.minSec.toFloat(), 0f..300f, 59, st.durOn, "0 s", "5 min") { v ->
            Store.updateSettings { it.copy(minSec = v.roundToInt()) }
        }
    }
    SectionTitle("Archivos ocultos")
    Group { SetRow(Icons.Rounded.VisibilityOff, "Ocultos", "Ve todos los audios que esconden los filtros y recupera los que quieras", d.filtered.size.toString(), chevron = true) { vm.openPage("ocultos") } }
}

@Composable
private fun HiddenByFilterPage(vm: MainVM, d: Data) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Ordenar por", color = P.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Chip("Tamaño", vm.fltKey == "kb") { vm.fltKey = "kb" }
        Chip("Duración", vm.fltKey == "dur") { vm.fltKey = "dur" }
        Row(Modifier.clip(RoundedCornerShape(10.dp)).background(P.surface2).clickable { vm.fltDesc = !vm.fltDesc }.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SwapVert, null, tint = P.fg, modifier = Modifier.size(16.dp))
            Text(if (vm.fltDesc) "Mayor" else "Menor", color = P.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 4.dp))
        }
    }
    val sel: (Song) -> Long = { if (vm.fltKey == "kb") it.sizeBytes else it.durationMs }
    val l = if (vm.fltDesc) d.filtered.sortedByDescending(sel) else d.filtered.sortedBy(sel)
    if (l.isEmpty()) Empty("Nada oculto", "Ningún audio está oculto por los filtros.")
    else {
        Group {
            l.forEachIndexed { i, s ->
                if (i > 0) GroupDivider()
                SongLine(s, whyHidden(s, d)) { Btn("Mostrar", "sec", modifier = Modifier.height(36.dp)) { Store.setAllowed(s.id, true); vm.toast("«${s.title}» vuelve a aparecer en el reproductor") } }
            }
        }
        Hint("Si un audio se ocultó por error, toca «Mostrar» y volverá al reproductor aunque no cumpla el filtro.", Modifier.padding(4.dp, 10.dp))
    }
    val al = d.all.filter { it.id in d.allowed && it.id !in d.hidden && !Library.passesRaw(it, d.st) }
    if (al.isNotEmpty()) {
        SectionTitle("Mostrados aunque no cumplen el filtro")
        Group {
            al.forEachIndexed { i, s ->
                if (i > 0) GroupDivider()
                SongLine(s, whyHidden(s, d)) { Btn("Ocultar", "sec", modifier = Modifier.height(36.dp)) { Store.setAllowed(s.id, false) } }
            }
        }
    }
}

private fun whyHidden(s: Song, d: Data): String {
    val w = mutableListOf("Pesa ${fmtSize(s.kb)}", "Dura ${fmtTime(s.durationMs)}")
    if (s.folder in d.st.excludedFolders) w += "Carpeta excluida"
    return w.joinToString(" · ")
}

@Composable
private fun SongLine(s: Song, sub: String, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Cover(s, Modifier.size(40.dp), radius = 9.dp, textSize = 13.sp)
        Column(Modifier.weight(1f)) {
            Text(s.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
private fun FoldersPage(d: Data) {
    val folders = d.all.groupBy { it.folder }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
    Hint("Solo se muestra música de las carpetas activadas.", Modifier.padding(4.dp, 6.dp))
    Group {
        folders.entries.forEachIndexed { i, (f, l) ->
            if (i > 0) GroupDivider()
            SwitchRow(Icons.Rounded.Folder, shortFolder(f), plural(l.size, "archivo", "archivos"), f !in d.st.excludedFolders) { on ->
                Store.updateSettings { it.copy(excludedFolders = if (on) it.excludedFolders - f else it.excludedFolders + f) }
            }
        }
    }
}

@Composable
private fun RemovedPage(vm: MainVM, d: Data) {
    val l = d.all.filter { it.id in d.hidden }
    if (l.isEmpty()) { Empty("No has quitado ninguna canción", "Mantén presionada una canción y elige «Quitar del reproductor»."); return }
    Hint("Siguen en el teléfono, solo no aparecen en la app.", Modifier.padding(4.dp, 6.dp))
    Group {
        l.forEachIndexed { i, s ->
            if (i > 0) GroupDivider()
            SongLine(s, s.artist) { Btn("Recuperar", "sec", modifier = Modifier.height(36.dp)) { Store.setHidden(listOf(s.id), false); vm.toast("Vuelve a aparecer en la biblioteca") } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EqPage(d: Data) {
    val st = d.st
    Group { SwitchRow(null, "Activar ecualizador", "Se aplica a todo lo que suena en la app", st.eqOn) { v -> Store.updateSettings { it.copy(eqOn = v) } } }
    SectionTitle("Preajustes")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EQ_PRESETS.forEach { (name, bands) ->
            Chip(name, st.eqPreset == name) { Store.updateSettings { it.copy(eqPreset = name, eqBands = bands ?: it.eqBands, eqOn = true) } }
        }
    }
    SectionTitle("Ajuste manual")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(P.surface).padding(vertical = 16.dp, horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        st.eqBands.forEachIndexed { i, v ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text((if (v > 0) "+" else "") + v, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Box(Modifier.height(180.dp).width(44.dp), contentAlignment = Alignment.Center) {
                    Slider(
                        value = v.toFloat(),
                        onValueChange = { nv ->
                            Store.updateSettings { s -> s.copy(eqBands = s.eqBands.toMutableList().also { it[i] = nv.roundToInt() }, eqPreset = "Personalizar", eqOn = true) }
                        },
                        valueRange = -12f..12f,
                        colors = SliderDefaults.colors(thumbColor = P.rose, activeTrackColor = P.rose, inactiveTrackColor = P.line),
                        modifier = Modifier
                            .graphicsLayer { rotationZ = 270f; transformOrigin = TransformOrigin(0f, 0f) }
                            .layout { m, c ->
                                val p = m.measure(Constraints(minWidth = c.minHeight, maxWidth = c.maxHeight, minHeight = c.minWidth, maxHeight = c.maxWidth))
                                layout(p.height, p.width) { p.place(-p.width, 0) }
                            },
                    )
                }
                Text(EQ_LABELS[i], color = P.muted, fontSize = 11.sp)
            }
        }
    }
    SectionTitle("Mejorar sonido")
    Group {
        Box(Modifier.height(12.dp))
        SliderBlock("Refuerzo de graves", "${st.bass}%", st.bass.toFloat(), 0f..100f, 0, true, "0%", "100%") { v -> Store.updateSettings { it.copy(bass = v.roundToInt(), eqOn = true) } }
        SliderBlock("Audio envolvente", "${st.virt}%", st.virt.toFloat(), 0f..100f, 0, true, "0%", "100%") { v -> Store.updateSettings { it.copy(virt = v.roundToInt(), eqOn = true) } }
    }
    Hint("Usa audífonos para notar mejor los efectos. Algunos teléfonos no permiten todos los efectos.", Modifier.padding(4.dp, 12.dp))
}

@Composable
internal fun QueuePage(vm: MainVM, d: Data) {
    val cur = vm.curId?.let { d.byId[it] }
    if (cur == null) { Empty("No hay nada sonando", "Elige una canción para empezar."); return }
    // Una sola lista con TODA la cola, siempre completa: lo que ya sonó (un poco apagado), la que suena (marcada) y lo que sigue.
    val items = vm.queue.withIndex().filter { d.byId[it.value] != null }
    val nowReq = remember { BringIntoViewRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(150); runCatching { nowReq.bringIntoView() } }
    // televisor: el control remoto empieza en la canción que suena (no en la primera de la cola)
    val tvQCtx = androidx.compose.ui.platform.LocalContext.current
    val nowFr = remember { if (com.jdct.reproductor.Tv.on(tvQCtx)) androidx.compose.ui.focus.FocusRequester() else null }
    if (nowFr != null) LaunchedEffect(Unit) { kotlinx.coroutines.delay(550); runCatching { nowFr.requestFocus() } }
    val haptic = LocalHapticFeedback.current
    val list by rememberUpdatedState(items)
    var dragK by remember { mutableIntStateOf(-1) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var rowH by remember { mutableFloatStateOf(1f) }
    val target = if (dragK >= 0) (dragK + (dragDy / rowH).roundToInt()).coerceIn(0, items.lastIndex) else -1
    val start: (Int) -> Unit = { k -> dragK = k; dragDy = 0f; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    val move: (Float) -> Unit = { dy -> val l = list; if (dragK >= 0) dragDy = (dragDy + dy).coerceIn(-dragK * rowH, (l.lastIndex - dragK) * rowH) }
    val finish: () -> Unit = {
        val l = list; val k = dragK
        if (k >= 0) {
            val to = (k + (dragDy / rowH).roundToInt()).coerceIn(0, l.lastIndex)
            if (to != k) vm.queueMove(l[k].index, l[to].index)
        }
        dragK = -1; dragDy = 0f
    }
    // al ver la cola se preparan las direcciones de las que vienen (un pedido chico cada una): tocar una arranca rápido
    val qctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(vm.curIndex) {
        val O = com.jdct.reproductor.data.Online
        if (O.lowQuality(qctx)) return@LaunchedEffect
        items.filter { it.index > vm.curIndex && O.isOnline(it.value) }.take(12).forEach { (_, id) ->
            val u = O.url(id) ?: return@forEach
            com.jdct.reproductor.playback.OnlineSource.prefetch(qctx, android.net.Uri.parse("${O.SCHEME}://v/${O.videoId(u)}"))
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("${items.size} canciones · ${items.indexOfFirst { it.index == vm.curIndex } + 1} de ${items.size}", color = P.muted, fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 6.dp, top = 6.dp, bottom = 8.dp))
        // la cola entera queda como una lista para después
        Text("Guardar como lista", color = P.fg, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(P.surface2).clickable { vm.sheet = Sheet.NewList(items.map { it.value }) }.padding(horizontal = 10.dp, vertical = 6.dp))
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(P.surface).padding(horizontal = 6.dp, vertical = 4.dp)) {
        items.forEachIndexed { k, (qi, id) ->
            val s = d.byId.getValue(id)
            val now = qi == vm.curIndex
            val past = qi < vm.curIndex
            val shift = when {
                dragK < 0 || k == dragK -> 0f
                k in (dragK + 1)..target -> -rowH
                k in target until dragK -> rowH
                else -> 0f
            }
            val anim by animateFloatAsState(shift, label = "q$qi")
            val dragging = k == dragK
            Row(
                Modifier.fillMaxWidth()
                    .then(if (now) Modifier.bringIntoViewRequester(nowReq) else Modifier)
                    .onGloballyPositioned { rowH = it.size.height.toFloat().coerceAtLeast(1f) }
                    .zIndex(if (dragging) 1f else 0f)
                    .graphicsLayer { translationY = if (dragging) dragDy else anim; shadowElevation = if (dragging) 16f else 0f }
                    .clip(RoundedCornerShape(12.dp))
                    .background(when { dragging -> P.surface2; now -> P.rose.copy(alpha = 0.13f); else -> P.surface })
                    .pointerInput(qi) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { start(k) },
                            onDrag = { c, o -> c.consume(); move(o.y) },
                            onDragEnd = { finish() },
                            onDragCancel = { finish() },
                        )
                    }
                    .padding(start = 6.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // tocar la que suena la pausa o la sigue (como en el resto de la app); otra, salta a esa
                Row(Modifier.weight(1f).alpha(if (past && !dragging) 0.55f else 1f)
                    .then(if (now && nowFr != null) Modifier.focusRequester(nowFr) else Modifier).clickable { if (now) vm.toggle { emptyList() } else vm.queueJump(qi) },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                        Cover(s, Modifier.fillMaxSize(), radius = 9.dp, textSize = 13.sp)
                        // en la portada: barritas si suena, play si está en pausa
                        if (now) Box(Modifier.fillMaxSize().clip(RoundedCornerShape(9.dp)).background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
                            if (vm.isPlaying) EqBars(true) else Icon(Icons.Rounded.PlayArrow, "En pausa: toca para seguir", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(s.title, color = if (now) P.rose else P.fg, fontWeight = if (now) FontWeight.Bold else FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${s.artist} · ${fmtTime(s.durationMs)}", color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                // la que suena: «Me gusta» en vez de quitar (quitar la que suena no tiene sentido); enseña a tus gustos
                if (now) {
                    val favs by Store.favorites.collectAsState()
                    val fav = id in favs
                    IconButton(onClick = { Store.toggleFav(id); vm.toast(if (fav) "Quitada de favoritas" else "Te gusta: agregada a favoritas") }) {
                        Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (fav) "Quitar de favoritas" else "Me gusta", tint = if (fav) P.rose else P.muted)
                    }
                }
                else IconButton(onClick = { vm.queueRemove(qi); vm.toast("«${s.title}» quitada de la cola") }) { Icon(Icons.Rounded.Close, "Quitar de la cola", tint = P.muted) }
                Box(
                    Modifier.size(44.dp).pointerInput(qi) {
                        detectDragGestures(
                            onDragStart = { start(k) },
                            onDrag = { c, o -> c.consume(); move(o.y) },
                            onDragEnd = { finish() },
                            onDragCancel = { finish() },
                        )
                    },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.DragHandle, "Arrastra para mover", tint = if (dragging) P.rose else P.muted) }
            }
        }
    }
    Hint("Toca una canción para escucharla; la que suena, para pausarla. Arrastra las tres líneas para moverla.", Modifier.padding(6.dp, 12.dp))
}

@Composable
private fun WidgetPage() {
    val ctx = LocalContext.current
    Hint("Hay tres widgets: grande con accesos directos (Listas, Aleatorio, Temporizador y Favoritas), ancho y cuadrado.", Modifier.padding(4.dp, 6.dp))
    Group {
        SetRow(Icons.Rounded.Widgets, "Cómo ponerlo", "Mantén presionado el fondo de pantalla › Widgets › Música, y arrástralo a donde quieras.")
    }
    val mgr = AppWidgetManager.getInstance(ctx)
    if (mgr.isRequestPinAppWidgetSupported) {
        Box(Modifier.height(16.dp))
        Btn("Agregar el widget grande ahora", "pri", Icons.Rounded.Add, Modifier.fillMaxWidth()) {
            mgr.requestPinAppWidget(ComponentName(ctx, WidgetLarge::class.java), null, null)
        }
    }
}


/** Letra: una sola pantalla. ✎ Texto para escribir o pegar; ⏱ Sincronizar para marcar cuándo empieza cada línea. */
@Composable
private fun LyrEditorPage(vm: MainVM, d: Data) {
    val s = vm.syncId?.let { d.byId[it] }
    if (s == null) { Empty("Nada que editar", "Abre la letra de una canción."); return }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        // pestañas
        Row(Modifier.fillMaxWidth().tourTarget(vm, "lyrtabs").clip(RoundedCornerShape(14.dp)).background(P.surface).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf("text" to "Texto", "sync" to "Sincronizar").forEach { (k, l) ->
                val on = vm.lyrEdMode == k
                Row(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).background(if (on) P.fg else Color.Transparent).clickable { vm.lyrSetMode(k) }.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (k == "text") Icons.Rounded.Edit else Icons.Rounded.Timer, null, tint = if (on) P.bg else P.muted, modifier = Modifier.size(16.dp))
                    Text(" $l", color = if (on) P.bg else P.muted, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }
        if (vm.lyrEdMode == "text") LyrTextTab(vm, s) else LyrSyncTab(vm, s)
    }
}

@Composable
private fun ColumnScope.LyrTextTab(vm: MainVM, s: com.jdct.reproductor.data.Song) {
    Hint("«${s.title}». Escribe o pega la letra, una línea por renglón. Si una línea empieza con su tiempo, por ejemplo [00:09.52], se usa ese tiempo.", Modifier.padding(top = 10.dp, bottom = 8.dp))
    Row(Modifier.tourTarget(vm, "lyrsrc"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Chip("Archivo", false) { vm.lrcFileRequest = s.id }
        Chip("Buscar en internet", false) { vm.sheet = Sheet.LyrSearch(s.id) }
    }
    OutlinedTextField(
        vm.lyrEdText, { vm.lyrEdText = it },
        placeholder = { Text("Primera línea\nSegunda línea\n…\n\nTambién puedes poner el tiempo al inicio:\n[00:09.52] Ella dice que cambie", color = P.muted) },
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = P.fg, unfocusedTextColor = P.fg, focusedBorderColor = P.rose, unfocusedBorderColor = P.line, cursorColor = P.rose),
        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 15.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        modifier = Modifier.fillMaxWidth().weight(1f).padding(top = 10.dp).tourTarget(vm, "lyrtext").tvTextInput(),
    )
    Btn("Siguiente: sincronizar", "sec", Icons.Rounded.Timer, Modifier.fillMaxWidth().padding(top = 10.dp)) { vm.lyrSetMode("sync") }
    Btn("Guardar letra", "pri", modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { vm.syncSave() }
    if (LyricsRepo.rawOf(s.id).isNotBlank()) Text("Quitar letra", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(8.dp)).clickable { vm.lyrRemove() }.padding(10.dp))
    Box(Modifier.height(8.dp))
}

@Composable
private fun ColumnScope.LyrSyncTab(vm: MainVM, s: com.jdct.reproductor.data.Song) {
    if (vm.syncLines.isEmpty()) { Empty("Primero escribe la letra", "Ve a «Texto», pega la letra y vuelve aquí para marcar los tiempos."); return }
    val list = rememberLazyListState()
    LaunchedEffect(vm.syncI) { if (vm.syncI in vm.syncLines.indices) list.animateScrollToItem(vm.syncI, -220) }
    fun t(ms: Long) = "%02d:%04.1f".format(java.util.Locale.US, ms / 60000, (ms % 60000) / 1000.0)
    val dur = vm.durMs.coerceAtLeast(1)
    // tiempo y play
    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(fmtTime(vm.posMs), color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
            Text(s.title, color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Chip(if (vm.syncSlow) "0,75x" else "1x", vm.syncSlow) { vm.toggleSlow() }
        Box(Modifier.padding(start = 8.dp).size(52.dp).clip(CircleShape).background(P.grad).clickable { vm.toggle { emptyList() } }, contentAlignment = Alignment.Center) {
            Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (vm.isPlaying) "Pausar" else "Reproducir", tint = P.ink)
        }
    }
    // barra para moverse por la canción, con marquitas donde ya hay líneas marcadas
    var drag by remember { mutableStateOf<Float?>(null) }
    val marks = vm.syncLines.mapNotNull { it.ms }
    val amber = P.amber
    Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(6.dp).padding(horizontal = 10.dp)) {
            marks.forEach { m -> val x = (m.toFloat() / dur).coerceIn(0f, 1f) * size.width; drawRect(amber, androidx.compose.ui.geometry.Offset(x - 1f, 0f), androidx.compose.ui.geometry.Size(2.dp.toPx(), size.height)) }
        }
        Slider(drag ?: vm.posMs.coerceAtMost(dur).toFloat(), { drag = it }, valueRange = 0f..dur.toFloat(),
            onValueChangeFinished = { drag?.let { vm.seek(it.toLong()) }; drag = null },
            colors = SliderDefaults.colors(thumbColor = P.fg, activeTrackColor = P.rose, inactiveTrackColor = P.line), modifier = Modifier.padding(top = 2.dp))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(-5000L to "−5 s", -2000L to "−2 s", 2000L to "+2 s", 5000L to "+5 s").forEach { (ms, l) -> Btn(l, "sec", modifier = Modifier.weight(1f)) { vm.syncJump(ms) } }
    }
    // la IA escribió la letra: ya tiene tiempos; si están mal o corregiste palabras, la IA la vuelve a ubicar
    if (vm.lyrFromAi) Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(P.fg.copy(alpha = 0.08f)).padding(12.dp)) {
        Text("La IA ya puso los tiempos", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
        Text("Revisa las palabras y toca «Guardar letra». Si los tiempos quedaron mal o corregiste palabras, toca «Volver a ubicar con IA»: escucha otra vez buscando tu letra y acierta más.",
            color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
    }
    if (vm.syncLines.size >= 2) Btn(if (vm.aiBusy != null) "La IA está trabajando…" else "Volver a ubicar con IA", "sec", Icons.Rounded.AutoAwesome,
        Modifier.fillMaxWidth().padding(top = 8.dp)) { if (vm.aiBusy == null) vm.aiRelocate() }
    Hint("Toca una línea para elegirla. «Marcar» le pone el momento actual y pasa a la siguiente. Muévete por la canción con la barra: lo marcado no se borra.", Modifier.padding(vertical = 8.dp))
    // la línea que va sonando según lo marcado
    val live = vm.syncLines.withIndex().filter { (it.value.ms ?: Long.MAX_VALUE) <= vm.posMs + 50 }.maxByOrNull { it.value.ms ?: 0 }?.index ?: -1
    LazyColumn(state = list, modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.surface), contentPadding = PaddingValues(8.dp)) {
        itemsIndexed(vm.syncLines) { i, l ->
            val sel = i == vm.syncI
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(if (sel) P.rose.copy(alpha = 0.12f) else Color.Transparent)) {
                Row(Modifier.fillMaxWidth().clickable { vm.syncPick(i) }.padding(horizontal = 8.dp, vertical = 9.dp)) {
                    Text((l.ms?.let { t(it) } ?: if (sel) "elegida" else "—") + if (i == live) " ♪" else "", color = when { i == live -> P.amberTx; l.ms != null -> P.rose; else -> P.muted },
                        fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.width(76.dp))
                    val (vz, shown) = com.jdct.reproductor.data.splitVoice(l.text)
                    if (vz > 0) Box(Modifier.padding(end = 6.dp).size(9.dp).clip(CircleShape).background(VOICE_COLORS[vz] ?: P.fg))
                    Text(shown, color = when { i == live -> P.amberTx; l.ms != null || sel -> P.fg; else -> P.muted }, fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold, fontSize = 14.5.sp)
                }
                // quién canta esta línea (para dúos y colaboraciones)
                if (sel) Row(Modifier.padding(start = 84.dp, bottom = 6.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val vz = com.jdct.reproductor.data.splitVoice(l.text).first
                    listOf(1, 2, 3, 9).forEach { v ->
                        Row(Modifier.clip(RoundedCornerShape(50)).background(if (vz == v) P.fg else P.surface2).clickable { vm.syncVoice(i, if (vz == v) 0 else v) }.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(9.dp).clip(CircleShape).background(VOICE_COLORS[v] ?: P.fg))
                            Text(" " + (VOICE_NAMES[v] ?: ""), color = if (vz == v) P.bg else P.fg, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
                if (sel && l.ms != null) Row(Modifier.padding(start = 84.dp, bottom = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip("▶ Escuchar", false) { vm.syncPlayLine(i) }
                    Chip("−0,1 s", false) { vm.syncNudge(-100) }
                    Chip("+0,1 s", false) { vm.syncNudge(100) }
                    Chip("Quitar marca", false) { vm.syncClear(i) }
                }
            }
        }
    }
    val done = vm.syncI >= vm.syncLines.size
    val again = vm.syncLines.getOrNull(vm.syncI)?.ms != null
    Box(
        Modifier.padding(top = 10.dp).fillMaxWidth().height(60.dp).tourTarget(vm, "lyrmark").clip(RoundedCornerShape(18.dp)).background(P.grad).alpha(if (done) 0.5f else 1f)
            .clickable(enabled = !done) { vm.syncMark() },
        contentAlignment = Alignment.Center,
    ) { Text(if (done) "¡Listo! Guarda la letra" else (if (again) "Volver a marcar la línea " else "Marcar línea ") + "${vm.syncI + 1} de ${vm.syncLines.size}", color = P.ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("Deshacer", "sec", modifier = Modifier.weight(1f)) { vm.syncUndo() }
        Btn("Todas −0,3 s", "sec", modifier = Modifier.weight(1f)) { vm.syncShift(-300) }
        Btn("Todas +0,3 s", "sec", modifier = Modifier.weight(1f)) { vm.syncShift(300) }
    }
    Btn("Guardar letra", "pri", modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp).tourTarget(vm, "lyrsave")) { vm.syncSave() }
}


/** Nombres para arreglar: lo que encontró el agente; tú eliges cuáles aplicar (la barra de abajo siempre está a la mano). */
@Composable
private fun NamesPage(vm: MainVM, d: Data) {
    val list = vm.nameFixes
    OnceTip("tip_names", "Revisa antes de aplicar", "Solo vienen marcadas las «✓ Verificadas» (coinciden con una canción real por nombre y duración). Las demás son una suposición: márcalas solo si están bien. Después de aplicar puedes tocar «Deshacer».") { vm.sheet = Sheet.Guide("nombres") }
    // estado de la búsqueda: sigue, pausada o terminada
    val paused = vm.namePausedAt
    if (vm.nameBatch != null || paused != null) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(14.dp)).background(P.surface).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (vm.nameBatch != null) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), color = P.fg, strokeWidth = 2.dp)
        Text(if (vm.nameBatch != null) "Revisando ${vm.nameBatch}…" else "Pausado en ${paused!!.first} de ${paused.second}", color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp,
            modifier = Modifier.weight(1f).padding(start = if (vm.nameBatch != null) 10.dp else 0.dp))
        Text(if (vm.nameBatch != null) "Pausar" else "Continuar", color = P.bg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(P.fg).clickable { if (vm.nameBatch != null) vm.pauseNameFixes() else vm.findNameFixes(emptyList(), resume = true) }
                .padding(horizontal = 14.dp, vertical = 7.dp))
    }
    if (list.isEmpty()) {
        Text(if (vm.nameBatch != null) "Todavía no encuentro nombres para arreglar. Aparecen aquí apenas los encuentre." else "No encontré nombres para arreglar. ¡Tu música está bien nombrada!",
            color = P.muted, fontSize = 13.5.sp, modifier = Modifier.padding(vertical = 12.dp))
        return
    }
    Text("Toca una para marcarla o quitarla. Toca la portada para escucharla. En ⋮ la corriges a mano.", color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 6.dp))
    // con muchas: buscar dentro de la lista
    var q by remember { mutableStateOf("") }
    if (list.size > 12) OutlinedTextField(q, { q = it }, placeholder = { Text("Buscar en la lista", color = P.muted) }, singleLine = true,
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = P.muted) },
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = P.fg, unfocusedTextColor = P.fg, focusedBorderColor = P.rose, unfocusedBorderColor = P.line, cursorColor = P.rose),
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).tvTextInput())
    val shown = if (q.isBlank()) list else list.filter { f -> listOf(f.newTitle, f.newArtist, f.oldTitle, f.oldArtist).any { it.contains(q.trim(), true) } }
    if (shown.isEmpty()) Text("Ninguna coincide con «${q.trim()}»", color = P.muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 10.dp))
    shown.forEach { f ->
        val on = f.id in vm.nameFixOn
        val song = d.byId[f.id]
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).then(Modifier.tvRow()).clickable { if (on) vm.nameFixOn.remove(f.id) else vm.nameFixOn.add(f.id) }.padding(vertical = 6.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(if (on) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (on) P.fg else P.muted, modifier = Modifier.size(22.dp))
            // portada: tocarla la reproduce, para confirmar cuál es
            if (song != null) Box(Modifier.padding(start = 10.dp).clip(RoundedCornerShape(9.dp)).clickable { vm.playIds(listOf(f.id), f.id) }) {
                Cover(song, Modifier.size(42.dp), radius = 9.dp, textSize = 13.sp)
                if (vm.curId == f.id && vm.isPlaying) Box(Modifier.size(42.dp).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.GraphicEq, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(f.newTitle + " · " + f.newArtist, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text((if (f.verified) "✓ Verificado · " else "") + "antes: " + f.oldTitle + (if (f.oldArtist.isNotBlank()) " · " + f.oldArtist else ""),
                    color = P.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box {
                var menu by remember { mutableStateOf(false) }
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Más opciones", tint = P.muted) }
                androidx.compose.material3.DropdownMenu(menu, { menu = false }, Modifier.background(P.surface)) {
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Corregir a mano", color = P.fg) }, leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = P.fg) },
                        onClick = { menu = false; vm.sheet = Sheet.NameEdit(f.id) })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("No volver a sugerir", color = P.fg) }, leadingIcon = { Icon(Icons.Rounded.Block, null, tint = P.fg) },
                        onClick = { menu = false; vm.skipNameFix(f.id) })
                }
            }
        }
    }
}

/** Abajo y fija: marcar varias de una vez, cancelar y aplicar. */
@Composable
private fun NamesBar(vm: MainVM, d: Data, modifier: Modifier) {
    val list = vm.nameFixes
    if (list.isEmpty()) return
    Column(modifier.fillMaxWidth().background(P.bg).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            @Composable fun Chip(t: String, on: Boolean, go: () -> Unit) = Text(t, color = if (on) P.bg else P.fg, fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) P.fg else P.surface2).clickable(onClick = go).padding(horizontal = 12.dp, vertical = 7.dp))
            val all = list.all { it.id in vm.nameFixOn }
            val ver = list.filter { it.verified }.map { it.id }.toSet()
            Chip("Todas (${list.size})", all) { vm.nameFixOn.clear(); vm.nameFixOn.addAll(list.map { it.id }) }
            if (ver.isNotEmpty() && ver.size < list.size) Chip("Solo verificadas (${ver.size})", vm.nameFixOn.toSet() == ver) { vm.nameFixOn.clear(); vm.nameFixOn.addAll(ver) }
            Chip("Ninguna", vm.nameFixOn.isEmpty()) { vm.nameFixOn.clear() }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Cerrar", "sec", modifier = Modifier.weight(1f)) { vm.back() }
            Btn("Aplicar (${vm.nameFixOn.size})", "pri", modifier = Modifier.weight(1f)) { if (vm.nameFixOn.isNotEmpty()) vm.applyNameFixes() }
        }
    }
}

/** Ajustes › Música en línea: datos, espacio temporal y radio */
@Composable
private fun OnlineGroup(vm: MainVM) {
    val ctx = LocalContext.current
    val O = com.jdct.reproductor.data.Online
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var used by remember { mutableStateOf(-1L) }
    LaunchedEffect(Unit) { used = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.playback.OnlineSource.usedBytes(ctx) } }
    val startMb = remember { O.cacheMb }
    Group {
        SwitchRow(Icons.Rounded.Wifi, "Solo con Wi-Fi", "Con datos móviles solo suena lo que ya escuchaste hace poco (lo que está en el espacio temporal)", O.wifiOnly) { O.useWifiOnly(it) }
        GroupDivider()
        SwitchRow(Icons.Rounded.DataUsage, "Ahorro de datos", "Con datos móviles: audio liviano, carga solo lo necesario y portadas chicas. Gasta unas 4 veces menos", O.saver) { O.useSaver(it) }
        GroupDivider()
        SwitchRow(Icons.Rounded.Radio, "Seguir sonando", "Al terminar la cola en línea, agrega más canciones del mismo artista", O.radio) { O.useRadio(it) }
        GroupDivider()
        val E = com.jdct.reproductor.data.Extras
        val ready = remember(used, E.autoSave) { offlineReady(ctx) }
        SwitchRow(Icons.Rounded.CloudDownload, "Guardar mi biblioteca para escuchar sin internet",
            "Con Wi-Fi guarda completas tus favoritas y tu biblioteca en línea, sin gastar datos" + (if (ready.second > 0) " · ${ready.first} de ${ready.second} listas" else "") +
                (if (O.cacheMb == 0) ". Necesita un espacio temporal de 500 MB o más" else ""), E.autoSave) { E.useAutoSave(it); if (it) vm.saveOffline() }
        GroupDivider()
        SetRow(Icons.Rounded.Storage, "Espacio temporal",
            (if (O.lowSpace) "Tu teléfono tiene poco espacio: casi no se puede guardar lo que escuchas, así que al repetir una canción tendrá que cargar otra vez y gastar datos. Libera espacio para que suene al instante. "
            else "") +
            (if (O.cacheMb == 0) "Recientes: guarda solo las últimas canciones que escuchaste (unas 15). Si retrocedes o las repites, suenan al instante y no gastan datos."
            else "Lo que escuchas en línea se guarda aquí: si lo repites suena al instante, sin gastar datos (y también sin internet). Cuando se llena se borra lo más viejo.") +
                if (O.cacheMb != startMb) " El tamaño nuevo se aplica al volver a abrir la app." else "",
            value = if (used < 0) "…" else fmtMb(used) + " de ${cacheLabel(O.cacheMb)}")
        CacheChooser(Modifier.padding(bottom = 12.dp))
        GroupDivider()
        SetRow(Icons.Rounded.DeleteSweep, "Vaciar el espacio temporal", "No borra tus favoritas ni tus listas", enabled = used != 0L) {
            scope.launch {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.playback.OnlineSource.clear(ctx) }
                used = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.playback.OnlineSource.usedBytes(ctx) }
                vm.toast("Espacio temporal vaciado")
            }
        }
    }
}

/** Tamaños ya listos del espacio temporal (0 = «Recientes») */
val CACHE_PRESETS = listOf(0, 500, 1000, 2000)

/**
 * Elegir cuánto guardar de lo que se escucha: opciones listas y «Otro» con una barra para el tamaño exacto
 * (hasta lo que el teléfono tiene libre, dejando 1 GB). Se usa en la guía de Descargar y en Ajustes.
 */
@Composable
fun CacheChooser(modifier: Modifier = Modifier) {
    val O = com.jdct.reproductor.data.Online
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val freeMb = remember { (runCatching { ctx.cacheDir.usableSpace }.getOrDefault(0L) / 1_048_576L).toInt() }
    // hasta 10 GB, sin pasar de lo libre menos 1 GB (y con al menos 500 MB de recorrido)
    val maxMb = ((freeMb - 1000).coerceIn(500, 10_000) / 100) * 100
    var custom by remember { mutableStateOf(O.cacheMb !in CACHE_PRESETS) }
    Column(modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (CACHE_PRESETS.map { it to (if (it == 0) "Recientes" else cacheLabel(it)) } + (-1 to "Otro")).forEach { (mb, label) ->
                val on = if (mb == -1) custom else !custom && O.cacheMb == mb
                Text(label, color = if (on) P.bg else P.fg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1,
                    modifier = Modifier.weight(if (mb == 0) 1.45f else 1f).clip(RoundedCornerShape(50)).background(if (on) P.fg else P.surface2)
                        .clickable {
                            if (mb == -1) { custom = true; if (O.cacheMb in CACHE_PRESETS) O.useCacheMb(1500.coerceAtMost(maxMb)) }
                            else { custom = false; O.useCacheMb(mb) }
                        }.padding(vertical = 8.dp))
            }
        }
        if (custom) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Slider(
                    value = O.cacheMb.coerceIn(100, maxMb).toFloat(), onValueChange = { O.useCacheMb(((it / 100).roundToInt() * 100).coerceIn(100, maxMb)) },
                    valueRange = 100f..maxMb.toFloat(), modifier = Modifier.weight(1f),
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = P.fg, activeTrackColor = P.fg, inactiveTrackColor = P.surface2))
                Text(cacheLabel(O.cacheMb), color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(start = 12.dp).width(64.dp), textAlign = TextAlign.End)
            }
        }
        val freeTxt = if (freeMb >= 1000) String.format(java.util.Locale("es", "CO"), "%.1f GB", freeMb / 1000.0) else "$freeMb MB"
        Text(if (freeMb < 2000) "Solo $freeTxt libres: con poco espacio las canciones tendrán que cargar otra vez" else "$freeTxt libres · 1 GB ≈ 250 canciones",
            color = if (freeMb < 2000) P.rose else P.muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/** 0 → «Recientes» (60 MB); 1000 → «1 GB»; 2000 → «2 GB» */
fun cacheLabel(mb: Int) = when {
    mb == 0 -> "${com.jdct.reproductor.playback.OnlineSource.RECENT_MB} MB"
    mb >= 1000 -> if (mb % 1000 == 0) "${mb / 1000} GB" else String.format(java.util.Locale("es", "CO"), "%.1f GB", mb / 1000.0)
    else -> "$mb MB"
}

private fun fmtMb(b: Long) = if (b < 1024 * 1024) "0 MB" else String.format(java.util.Locale("es", "CO"), "%.0f MB", b / 1048576.0)


/** Lo que el algoritmo aprendió de ti, traer tu historial de YouTube o Spotify y empezar de cero */
@Composable
private fun TasteGroup(vm: MainVM) {
    val T = com.jdct.reproductor.data.Taste
    val tv by T.version.collectAsState()
    val (songs, artists, no) = remember(tv) { T.summary() }
    val top = remember(tv) { T.topArtists(5) }
    var help by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(false) }
    Group {
        SetRow(Icons.Rounded.Favorite, if (top.isEmpty()) "Aún aprendiendo" else "Te gusta: " + top.joinToString(", "),
            if (songs == 0) "Escucha canciones completas, marca favoritas o usa «No me interesa»: la radio y «Para ti» se van ajustando"
            else "$songs canciones y $artists artistas aprendidos" + if (no > 0) " · $no que no te interesan" else "")
        GroupDivider()
        // los géneros en los que se enfoca el algoritmo
        val gs = remember(tv) { T.chosenGenres() }
        SetRow(Icons.Rounded.Tune, "Tus géneros", if (gs.isEmpty()) "Elige qué géneros te gustan para que las mezclas se enfoquen en ellos"
            else gs.joinToString(", ") { com.jdct.reproductor.data.Genres.name(it) }, chevron = true) { vm.sheet = Sheet.GenrePick }
        GroupDivider()
        SetRow(Icons.Rounded.Download, "Traer mi historial de YouTube o Spotify", "Así la app ya sabe qué te gusta (sin iniciar sesión)", chevron = true) { help = true }
        if (songs > 0 || no > 0) {
            GroupDivider()
            SetRow(Icons.Rounded.Refresh, "Empezar de cero", "Borra lo aprendido y los «No me interesa»", chevron = true) { ask = true }
        }
    }
    Hint("Se guarda en tu teléfono y en la copia de seguridad (la tuya y la de Google), así no se pierde al cambiar de celular.", Modifier.padding(start = 6.dp, top = 6.dp))
    if (help) androidx.compose.ui.window.Dialog(onDismissRequest = { help = false }) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(P.surface).padding(20.dp)) {
            Text("Traer tu historial", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("YouTube / YouTube Music", color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(top = 14.dp))
            Text("1. Entra a takeout.google.com\n2. Deja marcado solo «YouTube y YouTube Music» y en «Todos los datos de YouTube incluidos» elige solo «historial»\n3. Crea la exportación y descarga el .zip",
                color = P.muted, fontSize = 13.sp, lineHeight = 19.sp)
            Text("Spotify", color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
            Text("1. En spotify.com › Cuenta › Privacidad, pide «Descargar tus datos»\n2. Te llega un correo con el .zip (puede tardar unos días)",
                color = P.muted, fontSize = 13.sp, lineHeight = 19.sp)
            Text("Luego elige aquí el .zip (o el archivo de historial que viene adentro).", color = P.muted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 12.dp))
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.End) {
                Text("Cancelar", color = P.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { help = false }.padding(12.dp))
                Text("Elegir archivo", color = P.fg, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { help = false; vm.tasteRequest = true }.padding(12.dp))
            }
        }
    }
    if (ask) androidx.compose.ui.window.Dialog(onDismissRequest = { ask = false }) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(P.surface).padding(20.dp)) {
            Text("¿Empezar de cero?", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Se borra lo que la app aprendió de lo que escuchas. Tu música, favoritas y listas no se tocan.", color = P.muted, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.End) {
                Text("Cancelar", color = P.muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { ask = false }.padding(12.dp))
                Text("Borrar", color = P.rose, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { ask = false; T.clear(); vm.toast("Listo: empieza a aprender de nuevo") }.padding(12.dp))
            }
        }
    }
}
