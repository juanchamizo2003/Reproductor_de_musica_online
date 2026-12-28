package com.jdct.reproductor.ui

import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.shadow
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlaylistRemove
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import com.jdct.reproductor.tvTextInput
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.Song

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(vm: MainVM, d: Data) {
    val list = remember(d, vm.query, vm.tab, vm.group, vm.lyrIndexTick, vm.src) { vm.listFor(d) }
    val libIds = remember(d) { d.lib.mapTo(HashSet()) { it.id } }
    val g = vm.group
    val inList = g?.first == "list"
    val inTop = g == "auto" to "top"
    val autoCounts = remember(d, vm.tab) { if (vm.tab != "lists") emptyMap() else AUTO_LISTS.associate { (k, _) -> k to vm.autoSongs(d, k).size } }
    val grouping = (vm.tab == "artists" || vm.tab == "albums" || vm.tab == "lists") && g == null
    val state = rememberLazyListState()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    LaunchedEffect(vm.pendingShuffle, d.lib.size) {
        if (vm.pendingShuffle && d.lib.isNotEmpty()) { vm.pendingShuffle = false; vm.shuffleAll(d.lib.map { it.id }) }
    }

    // al cambiar de pestaña o de grupo, la lista aparece suave (se desvanece y sube un poco)
    val enter = remember(vm.tab, vm.group) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(vm.tab, vm.group) { enter.animateTo(1f, androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    // índice A–Z: solo ordenando por nombre o por artista (en el mismo orden de la lista, también Z–A)
    val cards = (vm.tab == "favs" || vm.tab == "recent") && g == null && vm.query.isBlank() && !vm.selMode
    val byName = !grouping && !cards && vm.tab != "recent" && !inList && !inTop && (d.st.sortKey == "name" || d.st.sortKey == "artist")
    val firstSong = 1 + (if (!grouping) 1 else 0) + (if (g != null) 1 else 0)
    // artistas o álbumes: cada uno con sus canciones, en orden alfabético
    val groups = remember(d, vm.query, vm.tab, grouping) {
        if (!grouping || vm.tab == "lists") emptyList() else {
            val byArtist = vm.tab == "artists"
            val q = norm(vm.query.trim())
            d.lib.groupBy { if (byArtist) it.artist else it.album }
                .filterKeys { q.isEmpty() || norm(it).contains(q) }
                .entries.map { it.key to it.value }
                // primero por la letra del índice (símbolos y números arriba, la Ñ después de la N), luego por nombre
                .sortedWith(compareBy<Pair<String, List<Song>>, String>(ES_ORDER) { indexLetter(it.first).let { l -> if (l == "#") "" else l } }
                    .thenBy(ES_ORDER) { it.first })
        }
    }
    val letters = remember(list, byName, d.st.sortKey, groups) {
        if (groups.size >= 15) {
            // en artistas y álbumes la primera fila (índice 1) es el primer grupo
            val out = ArrayList<Pair<String, suspend () -> Unit>>(); val seen = HashSet<String>()
            groups.forEachIndexed { i, (name, _) ->
                val l = indexLetter(name)
                if (seen.add(l)) { val at = 1 + i; out += l to { state.scrollToItem(at) } }
            }
            out.takeIf { it.size >= 2 }
        } else if (!byName || list.size < 15) null else {
            val out = ArrayList<Pair<String, suspend () -> Unit>>(); var last = ""
            list.forEachIndexed { i, s ->
                val l = indexLetter(if (d.st.sortKey == "artist") s.artist else s.title)
                if (l != last) { last = l; val at = firstSong + i; out += l to { state.scrollToItem(at) } }
            }
            out.takeIf { it.size >= 2 }
        }
    }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    LazyColumn(state = state, modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(end = if (letters != null) 14.dp else 0.dp)) {
        stickyHeader {
          // barra de arriba sólida y siempre encima (antes se veían las canciones a través)
          Column(Modifier.fillMaxWidth().zIndex(10f).background(P.bg)) {
            // Logo + "Música" y la lupa; al tocar la lupa, la búsqueda ocupa el lugar del texto
            Row(Modifier.fillMaxWidth().height(70.dp).padding(top = 14.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Logo(34.dp)
                if (vm.searching || vm.query.isNotEmpty()) {
                    SearchField(vm.query, Modifier.weight(1f).padding(start = 10.dp).tourTarget(vm, "searchfield"), Modifier.tourTarget(vm, "searchclose"), onClose = { vm.query = ""; vm.searching = false }, voice = rememberVoice(vm) { vm.query = it }) { vm.query = it }
                } else {
                    Text("Música", style = TextStyle(brush = P.grad), fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, modifier = Modifier.padding(start = 10.dp).weight(1f))
                    // la cola al lado del buscador (se esconde mientras buscas)
                    if (vm.curId != null) IconButton(onClick = { vm.openPage("queue") }) { Icon(Icons.Rounded.QueueMusic, "Cola de reproducción", tint = P.fg) }
                    IconButton(onClick = { vm.searching = true }, modifier = Modifier.tourTarget(vm, "search")) { Icon(Icons.Rounded.Search, "Buscar en tu música", tint = P.fg) }
                }
            }
            Row(Modifier.fillMaxWidth().tourTarget(vm, "tabs").horizontalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("songs" to "Canciones", "favs" to "Favoritas", "lists" to "Listas", "recent" to "Recientes", "artists" to "Artistas", "albums" to "Álbumes").forEach { (k, l) ->
                    TabChip(l, vm.tab == k, Modifier.tourTarget(vm, "tab_$k")) { vm.tab = k; vm.group = null; vm.src = "all"; vm.selLists.clear(); if (vm.selMode) vm.endSel() }
                }
            }
            // sin internet y con canciones en línea guardadas: se avisa una sola vez arriba, no en cada canción
            if (!com.jdct.reproductor.data.Online.reachable && d.olib.any { it in d.online }) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp).clip(RoundedCornerShape(12.dp)).background(P.surface).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CloudOff, null, tint = P.muted, modifier = Modifier.size(18.dp))
                    val lctx = androidx.compose.ui.platform.LocalContext.current
                    val wifiOnly = remember(com.jdct.reproductor.data.Online.reachable) { com.jdct.reproductor.data.Online.blocked(lctx)?.startsWith("Activaste") == true }
                    Text(if (wifiOnly) "Sin Wi-Fi (activaste «Solo con Wi-Fi»): suenan las en línea que ya escuchaste completas; las demás se ven en gris" else "Sin conexión: suenan las en línea que ya escuchaste completas; las demás se ven en gris", color = P.muted, fontSize = 12.5.sp, lineHeight = 16.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
            }
        }

        if (!grouping) item {
            Row(Modifier.fillMaxWidth().tourTarget(vm, "shuffle").padding(top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Toda la zona (botón y texto) inicia la reproducción aleatoria
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { vm.shuffleAll(list.map { it.id }) }.padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(P.grad), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Shuffle, "Reproducción aleatoria", tint = P.ink, modifier = Modifier.size(20.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Reproducción aleatoria", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(plural(list.size, "canción", "canciones"), color = P.muted, fontSize = 12.5.sp, maxLines = 1)
                    }
                }
                if (vm.tab != "recent" && !inList && !inTop) {
                    val sk = SORTS[d.st.sortKey] ?: SORTS.getValue("date")
                    Box(Modifier.tourTarget(vm, "sort").clip(RoundedCornerShape(10.dp)).background(P.surface2).clickable { vm.sheet = Sheet.Sort }.padding(8.dp)) {
                        Icon(Icons.Rounded.FilterList, "Ordenar por: ${sk.first}", tint = P.fg, modifier = Modifier.size(18.dp))
                    }
                    Box(Modifier.tourTarget(vm, "flip").clip(RoundedCornerShape(10.dp)).background(P.surface2).clickable {
                        val nd = !d.st.sortDesc
                        com.jdct.reproductor.data.Store.updateSettings { it.copy(sortDesc = nd) }
                        vm.toast("Orden: " + if (nd) sk.second.second else sk.second.first)
                    }.padding(8.dp)) {
                        Icon(Icons.Rounded.SwapVert, "Cambiar orden", tint = P.fg, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        when {
            grouping && vm.tab == "lists" -> {
                if (vm.selLists.isEmpty()) {
                    item(key = "autoT") { SectionTitle("Automáticas") }
                    items(AUTO_LISTS, key = { "au" + it.first }) { (k, t) ->
                        val n = autoCounts[k] ?: 0
                        val sub = when (k) {
                            "top" -> if (n == 0) "Se llena sola mientras escuchas" else "Las $n que más suenan"
                            "local" -> plural(n, "canción", "canciones") + " · suenan sin internet"
                            "online" -> plural(n, "canción", "canciones") + " · por internet"
                            "all" -> plural(n, "canción", "canciones") + " · del teléfono y en línea"
                            else -> plural(n, "canción", "canciones")
                        }
                        Box(Modifier.animateItem().fadeUp(enter).then(if (k == "fav") Modifier.tourTarget(vm, "autolists") else Modifier)) {
                            GroupRow(null, t, sub, icon = { Icon(autoIcon(k), null, tint = P.fg) }) { vm.group = "auto" to k }
                        }
                    }
                    item(key = "mineT") { SectionTitle("Tus listas") }
                }
                item {
                    Box(Modifier.tourTarget(vm, "newlist")) {
                    GroupRow(null, "Nueva lista", "Junta tus canciones como quieras", icon = { Icon(Icons.Rounded.Add, null, tint = P.rose) }) { vm.sheet = Sheet.NewList(emptyList()) }
                    }
                }
                if (d.playlists.size >= 2 && vm.selLists.isEmpty()) item { Hint("Mantén presionada una lista para elegir varias y borrarlas.", Modifier.padding(top = 2.dp, bottom = 4.dp)) }
                items(d.playlists, key = { "pl" + it.id }) { p ->
                    Box(Modifier.animateItem().fadeUp(enter)) {
                    val n = p.songs.count { id -> id in libIds || id in d.online }
                    val nOn = p.songs.count { id -> id in d.online }
                    val picking = vm.selLists.isNotEmpty()
                    val sub = plural(n, "canción", "canciones") + when { nOn == 0 -> ""; nOn == n -> " · en línea"; else -> " · $nOn en línea" }
                    GroupRow(p.songs.firstNotNullOfOrNull { d.byId[it] }, p.name, sub,
                        selState = if (picking) (if (p.id in vm.selLists) 2 else 0) else -1,
                        onLong = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); if (p.id !in vm.selLists) vm.selLists.add(p.id) }) {
                        if (picking) { if (p.id in vm.selLists) vm.selLists.remove(p.id) else vm.selLists.add(p.id) }
                        else vm.group = "list" to p.id.toString()
                    }
                    }
                }
            }
            grouping -> {
                val byArtist = vm.tab == "artists"
                if (groups.isEmpty()) item { Empty("Sin resultados", "Prueba con otra búsqueda.") }
                items(groups, key = { "g" + it.first }) { (name, l) ->
                    // en selección: tocar marca o desmarca todas sus canciones
                    val ids = l.map { it.id }
                    val got = if (vm.selMode) ids.count { it in vm.sel } else 0
                    Box(Modifier.animateItem().fadeUp(enter)) {
                        GroupRow(l.first(), name, plural(l.size, "canción", "canciones"),
                            selState = if (vm.selMode) (if (got == ids.size) 2 else if (got > 0) 1 else 0) else -1,
                            onLong = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (!vm.selMode) vm.startSel()
                                ids.forEach { if (it !in vm.sel) vm.sel.add(it) }
                            }) {
                            if (vm.selMode) { if (got == ids.size) vm.sel.removeAll(ids) else ids.forEach { if (it !in vm.sel) vm.sel.add(it) } }
                            else vm.group = (if (byArtist) "artist" else "album") to name
                        }
                    }
                }
            }
            else -> {
                if (g != null) item {
                    val name = if (inList) d.playlists.find { it.id.toString() == g.second }?.name.orEmpty()
                        else if (g.first == "auto") AUTO_LISTS.find { it.first == g.second }?.second.orEmpty() else g.second
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).clickable { vm.group = null }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.ArrowBack, "Volver", tint = P.fg)
                            Text(name, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
                        }
                        if (inList) IconButton(onClick = { vm.sheet = Sheet.PlMenu(g.second.toLong()) }) { Icon(Icons.Rounded.MoreVert, "Opciones de la lista", tint = P.muted) }
                    }
                }
                // lista con canciones en línea: bajarlas todas al teléfono de una vez
                if (g != null && !vm.selMode) {
                    val pend = list.filter { com.jdct.reproductor.data.Online.isOnline(it.id) }.mapNotNull { s ->
                        val u = com.jdct.reproductor.data.Online.url(s.id) ?: return@mapNotNull null
                        val dl = com.jdct.reproductor.data.Downloads.find(u)
                        if (dl == null || dl.state == "error") s.id else null
                    }
                    if (pend.isNotEmpty()) item(key = "dlall") {
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        Btn(if (pend.size == 1) "Guardar en el teléfono la canción en línea" else "Guardar en el teléfono las ${pend.size} en línea", "sec", Icons.Rounded.Download, Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            if (!com.jdct.reproductor.data.Online.reachable) { vm.toast("Sin internet: conéctate para descargarlas"); return@Btn }
                            val its = pend.mapNotNull { com.jdct.reproductor.data.Online.item(it) }
                            its.forEach { com.jdct.reproductor.data.Downloads.start(ctx, it) }
                            vm.toast(if (its.size == 1) "Descargando 1 canción" else "Descargando ${its.size} canciones: las ves en Descargar › Descargas")
                        }
                    }
                }
                // Favoritas y listas con canciones en línea: elegir ver todas, solo las del teléfono o solo las en línea
                val srcIds = when {
                    inList -> d.playlists.find { it.id.toString() == g?.second }?.songs.orEmpty()
                    vm.tab == "favs" && g == null -> d.favs.toList()
                    vm.tab == "songs" && g == null -> d.lib.take(1).map { it.id } + d.olib.filter { it in d.online }
                    else -> emptyList()
                }
                val mixed = srcIds.any { com.jdct.reproductor.data.Online.isOnline(it) } && srcIds.any { !com.jdct.reproductor.data.Online.isOnline(it) }
                if (mixed || vm.src != "all" && srcIds.isNotEmpty()) item(key = "src") {
                    SrcChips(vm.src, listOf("all" to "Todas", "local" to "En el teléfono", "online" to "En línea")) { vm.src = it }
                }
                if ((vm.tab == "favs" || vm.tab == "recent") && g == null && vm.query.isBlank() && !vm.selMode) {
                    items(list.chunked(2), key = { r -> "c" + r.first().id }) { row ->
                        Row(Modifier.animateItem().fadeUp(enter).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { s ->
                                SongCard(vm, s, Modifier.weight(1f), onLong = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.startSel(s.id) }) {
                                    if (offline(s)) vm.toast("Sin internet: esta canción es en línea") else vm.playIds(list.map { it.id }, s.id, emptyList())
                                }
                            }
                            if (row.size == 1) Box(Modifier.weight(1f))
                        }
                    }
                } else items(list, key = { it.id }) { s ->
                    SwipeRow(vm, s, Modifier.animateItem().fadeUp(enter).then(if (s.id == list.first().id) Modifier.tourTarget(vm, "firstSong") else Modifier)) {
                        SongRow(
                            s, now = s.id == vm.curId, playing = vm.isPlaying, selMode = vm.selMode, selected = s.id in vm.sel,
                            dim = offline(s),
                            onClick = { if (vm.selMode) vm.toggleSel(s.id) else if (offline(s)) vm.toast("Sin internet: esta canción es en línea") else vm.playIds(list.map { it.id }, s.id, if (vm.query.isNotBlank() && g == null) d.lib.map { it.id } else emptyList()) },
                            onLong = { if (!vm.selMode) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.startSel(s.id) } },
                            onMenu = { vm.sheet = Sheet.SongMenu(s.id, false) },
                            menuMod = if (s.id == list.first().id) Modifier.tourTarget(vm, "songmenu") else Modifier,
                            note = if (inTop) (d.plays[s.id] ?: 0).let { n -> if (n == 1) "1 vez" else "$n veces" } else null,
                        )
                    }
                }
                if (list.isEmpty()) item {
                    when {
                        vm.query.isNotBlank() -> Empty("Sin resultados", "No hay canciones que coincidan con «${vm.query}».")
                        inList -> Empty("Esta lista está vacía", "En cualquier canción toca ⋮ › «Agregar a una lista».")
                        g?.first == "auto" -> when (g.second) {
                            "top" -> Empty("Todavía no hay", "Las canciones que escuches más de 30 segundos se cuentan aquí.")
                            "online" -> Empty("Sin canciones en línea guardadas", "En Descargar mantén presionada una canción y elige «Agregar a mi biblioteca».")
                            "fav" -> Empty("Aún no tienes favoritas", "Toca la estrella en el reproductor para guardarlas aquí.")
                            else -> Empty("Sin canciones", "Aquí aparecerá tu música.")
                        }
                        vm.tab == "favs" -> Empty("Aún no tienes favoritas", "Toca la estrella en el reproductor para guardarlas aquí.")
                        vm.tab == "recent" -> Empty("Nada reciente", "Las canciones que escuches aparecerán aquí.")
                        !Library.loaded.value -> Empty("Buscando música…", "Revisando las carpetas del teléfono.")
                        else -> Empty("No se encontró música", "Revisa los filtros en Ajustes.")
                    }
                }
            }
        }
        item { Box(Modifier.height(16.dp)) }
    }
    // barra para moverse rápido (letras A–Z si está ordenada por nombre) y botones al principio / al final
    if (vm.tourStep < 0) FastScroll(state.ctl(), top = 150.dp, bottom = 8.dp, letters = letters, long = list.size >= 15 || grouping)
    }
}

/** Aparece desvaneciéndose y subiendo un poco (k va de 0 a 1). */
private fun Modifier.fadeUp(a: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>): Modifier =
    this.graphicsLayer { val k = a.value; alpha = k; translationY = (1f - k) * 14.dp.toPx() }

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun GroupRow(cover: Song?, title: String, sub: String, icon: (@Composable () -> Unit)? = null, selState: Int = -1, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    // selState: -1 sin selección · 0 sin marcar · 1 en parte · 2 marcado
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (selState == 2) P.surface2 else Color.Transparent)
        .combinedClickable(onClick = onClick, onLongClick = onLong).padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (icon != null) Box(Modifier.size(52.dp).clip(RoundedCornerShape(11.dp)).background(P.overlay), contentAlignment = Alignment.Center) { icon() }
        else if (cover != null) Cover(cover, Modifier.size(52.dp))
        else Box(Modifier.size(52.dp).clip(RoundedCornerShape(11.dp)).background(P.overlay), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MusicNote, null, tint = P.muted) }
        Column(Modifier.weight(1f)) {
            Text(title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, color = P.muted, fontSize = 13.sp)
        }
        when (selState) {
            2 -> Icon(Icons.Rounded.CheckCircle, "Elegido", tint = P.rose, modifier = Modifier.padding(end = 6.dp))
            1 -> Icon(Icons.Rounded.RemoveCircle, "Elegido en parte", tint = P.rose.copy(alpha = 0.6f), modifier = Modifier.padding(end = 6.dp))
            0 -> Icon(Icons.Rounded.RadioButtonUnchecked, "Sin elegir", tint = P.muted, modifier = Modifier.padding(end = 6.dp))
            else -> Icon(Icons.Rounded.ChevronRight, null, tint = P.muted)
        }
    }
}

@Composable
private fun SearchField(value: String, modifier: Modifier, closeMod: Modifier, onClose: () -> Unit, voice: (() -> Unit)? = null, onChange: (String) -> Unit) {
    val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Row(modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(P.surface2).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Search, null, tint = P.muted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(start = 8.dp)) {
            if (value.isEmpty()) Text("Buscar en tu música del teléfono", color = P.muted, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(value, onChange, singleLine = true, textStyle = TextStyle(color = P.fg, fontSize = 15.sp), cursorBrush = SolidColor(P.rose),
                // televisor: las flechas salen del buscador (antes el teclado las atrapaba) y OK abre el teclado
                modifier = Modifier.fillMaxWidth().focusRequester(focus).tvTextInput())
        }
        // buscar hablando
        if (value.isEmpty() && voice != null) IconButton(onClick = voice) { Icon(Icons.Rounded.Mic, "Buscar por voz", tint = P.muted) }
        IconButton(onClick = onClose, modifier = closeMod) { Icon(Icons.Rounded.Close, "Cerrar búsqueda", tint = P.muted) }
    }
}

@Composable
fun MiniPlayer(vm: MainVM, d: Data) {
    val s = vm.curId?.let { d.byId[it] }
    // En el televisor solo la parte de la portada y el título abre el reproductor: si toda la barra fuera tocable,
    // con las flechas no se llegaría a anterior, reproducir y siguiente (quedan dentro de ella)
    val tv = com.jdct.reproductor.Tv.isOn
    val open = { if (s != null) vm.playerOpen = true else vm.resumeOrShuffle(d.lib.map { it.id }) }
    Box(Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth().tourTarget(vm, "mini").clip(RoundedCornerShape(16.dp)).background(P.surface2)
        .then(if (tv) Modifier else Modifier.clickable { open() })) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).then(if (tv) Modifier.clickable { open() } else Modifier),
              verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (s != null) Cover(s, Modifier.size(44.dp), radius = 10.dp)
            else Box(Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(P.overlay), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.MusicNote, null, tint = P.muted) }
            Column(Modifier.weight(1f).padding(start = 2.dp)) {
                Text(s?.title ?: "Reproducción aleatoria", color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val ct = vm.castTarget
                if (ct != null) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tv, null, tint = P.rose, modifier = Modifier.size(14.dp))
                    Text(" En ${ct.name}" + (s?.artist?.let { " · $it" } ?: ""), color = P.rose, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                else Text(s?.artist ?: "Toca para empezar", color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
            if (s != null) IconButton(onClick = { vm.prev() }) { Icon(Icons.Rounded.SkipPrevious, "Anterior", tint = P.fg) }
            IconButton(onClick = { vm.toggle { d.lib.map { it.id } } }) {
                Icon(if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Reproducir o pausar", tint = P.fg)
                if (vm.loading) androidx.compose.material3.CircularProgressIndicator(color = P.fg, strokeWidth = 2.dp, modifier = Modifier.size(34.dp))
            }
            if (s != null) IconButton(onClick = { vm.next() }) { Icon(Icons.Rounded.SkipNext, "Siguiente", tint = P.fg) }
        }
        if (s != null && vm.durMs > 0) {
            val live = rememberLivePos(vm)
            val g = P.grad
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(2.dp).drawBehind {
                val f = (live.value.toFloat() / vm.durMs.coerceAtLeast(1)).coerceIn(0f, 1f)
                drawRect(g, size = androidx.compose.ui.geometry.Size(size.width * f, size.height))
            })
        }
    }
}

@Composable
fun SelBar(vm: MainVM, d: Data) {
    val n = vm.sel.size
    val visible = vm.selScope?.mapNotNull { d.byId[it] } ?: vm.listFor(d)
    val all = visible.isNotEmpty() && visible.all { it.id in vm.sel }
    val ids = vm.sel.toList()
    // Una sola fila de íconos: cerrar, cantidad, todas, agregar a lista, quitar y eliminar
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.surface2).padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { vm.endSel() }, modifier = Modifier.tourTarget(vm, "selclose")) { Icon(Icons.Rounded.Close, "Terminar selección", tint = P.fg) }
        Text("$n", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 4.dp))
        IconButton(onClick = { if (all) vm.sel.clear() else visible.forEach { if (it.id !in vm.sel) vm.sel.add(it.id) } }) {
            Icon(Icons.Rounded.DoneAll, if (all) "Quitar selección" else "Seleccionar todas", tint = if (all) P.rose else P.fg)
        }
        Box(Modifier.weight(1f))
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val pid = vm.group?.takeIf { it.first == "list" }?.second?.toLongOrNull()
        // las canciones en línea no tienen archivo: no se editan, borran ni comparten
        val files = ids.filterNot { com.jdct.reproductor.data.Online.isOnline(it) }
        val saved = ids.filter { it in d.olib }
        if (n == 1 && files.size == 1) SelIcon(Icons.Rounded.Edit, "Editar nombre, artista y portada", true) { vm.sheet = Sheet.Edit(ids.first()) }
        if (pid != null) SelIcon(Icons.Rounded.Delete, "Quitar de esta lista", n > 0) {
            val before = d.playlists.find { it.id == pid }?.songs.orEmpty()
            ids.forEach { com.jdct.reproductor.data.Store.removeFromPlaylist(pid, it) }
            vm.endSel()
            vm.toast(if (n == 1) "Quitada de la lista" else "$n quitadas de la lista", "Deshacer") { com.jdct.reproductor.data.Store.mergePlaylist(pid, before) }
        }
        else SelIcon(Icons.Rounded.PlaylistAdd, "Agregar a una lista", n > 0) { vm.sheet = Sheet.AddToList(ids) }
        if (vm.tab == "favs" && pid == null) SelIcon(Icons.Rounded.StarBorder, "Quitar de favoritas", n > 0) {
            val gone = ids.filter { it in d.favs }
            gone.forEach { com.jdct.reproductor.data.Store.toggleFav(it) }
            vm.endSel()
            vm.toast(if (gone.size == 1) "Quitada de favoritas" else "${gone.size} quitadas de favoritas", "Deshacer") { gone.forEach { com.jdct.reproductor.data.Store.toggleFav(it) } }
        }
        else if (files.isNotEmpty() || saved.isEmpty()) SelIcon(Icons.Rounded.Delete, "Eliminar del teléfono", files.isNotEmpty(), danger = true) { vm.sheet = Sheet.ConfirmDelete(files) }
        // las guardadas en línea se quitan todas de una vez (antes era de una en una desde su menú)
        if (saved.isNotEmpty() && pid == null) SelIcon(Icons.Rounded.Delete, "Quitar de mi biblioteca", true) {
            com.jdct.reproductor.data.Store.removeFromLib(saved)
            vm.endSel()
            vm.toast(if (saved.size == 1) "Quitada de tu biblioteca" else "${saved.size} quitadas de tu biblioteca", "Deshacer") { com.jdct.reproductor.data.Store.addToLib(saved) }
        }
        // lo que se usa menos va en «más»
        var more by remember { mutableStateOf(false) }
        Box {
            SelIcon(Icons.Rounded.MoreVert, "Más opciones", n > 0) { more = true }
            DropdownMenu(more, { more = false }, containerColor = P.surface) {
                if (pid != null) DropdownMenuItem({ Text("Agregar a otra lista", color = P.fg) }, { more = false; vm.sheet = Sheet.AddToList(ids) },
                    leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, null, tint = P.fg) })
                if (vm.tab == "favs" && pid == null && files.isNotEmpty()) DropdownMenuItem({ Text("Eliminar del teléfono", color = P.danger) }, { more = false; vm.sheet = Sheet.ConfirmDelete(files) },
                    leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = P.danger) })
                DropdownMenuItem({ Text("Compartir", color = P.fg) }, {
                    more = false
                    if (files.isEmpty() || !com.jdct.reproductor.data.ShareSong.send(ctx, files.mapNotNull { d.byId[it] })) vm.toast("No se pudo abrir para compartir")
                }, leadingIcon = { Icon(Icons.Rounded.Share, null, tint = P.fg) })
                DropdownMenuItem({ Text("Quitar del reproductor", color = P.fg) }, { more = false; if (files.isNotEmpty()) vm.sheet = Sheet.ConfirmHide(files) },
                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null, tint = P.fg) })
            }
        }
    }
}

/** Barra para varias listas elegidas: reproducirlas juntas, cambiar el nombre (una) o borrarlas */
@Composable
fun ListSelBar(vm: MainVM, d: Data) {
    val n = vm.selLists.size
    val all = d.playlists.isNotEmpty() && d.playlists.all { it.id in vm.selLists }
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.surface2).padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SelIcon(Icons.Rounded.Close, "Terminar selección", true) { vm.selLists.clear() }
        Text("$n", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 4.dp))
        IconButton(onClick = { if (all) vm.selLists.clear() else d.playlists.forEach { if (it.id !in vm.selLists) vm.selLists.add(it.id) } }) {
            Icon(Icons.Rounded.DoneAll, if (all) "Quitar selección" else "Elegir todas", tint = if (all) P.rose else P.fg)
        }
        Box(Modifier.weight(1f))
        SelIcon(Icons.Rounded.PlayArrow, "Reproducir juntas", n > 0) {
            val ids = d.playlists.filter { it.id in vm.selLists }.flatMap { it.songs }.distinct().filter { d.byId[it] != null && it !in d.hidden }
            if (ids.isEmpty()) vm.toast("Las listas están vacías") else { vm.selLists.clear(); vm.playIds(ids, ids.first()); vm.playerOpen = true }
        }
        if (n == 1) SelIcon(Icons.Rounded.Edit, "Cambiar nombre", true) { val id = vm.selLists.first(); vm.selLists.clear(); vm.sheet = Sheet.PlRename(id) }
        SelIcon(Icons.Rounded.Delete, "Borrar listas", n > 0, danger = true) { vm.sheet = Sheet.PlDeleteMany(vm.selLists.toList()) }
    }
}

@Composable
private fun SelIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, enabled: Boolean, danger: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.alpha(if (enabled) 1f else 0.35f)) {
        Icon(icon, desc, tint = if (danger) P.danger else P.fg)
    }
}

@Composable
fun BottomNav(vm: MainVM) {
    Row(Modifier.fillMaxWidth().background(P.bg).navigationBarsPadding(), verticalAlignment = Alignment.Bottom) {   // abajo: los 3 nombres quedan a la misma altura
        @Composable
        fun Tab(k: String, l: String, ic: androidx.compose.ui.graphics.vector.ImageVector, mod: Modifier = Modifier) {
            val on = vm.screen == k
            Column(Modifier.weight(1f).then(mod).clickable { vm.screen = k; if (k != "library") vm.endSel(); if (k == "download") vm.tipOnce("download") }.padding(top = 10.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // versión nueva: un puntito discreto en «Ajustes» hasta que actualices
                val dot = k == "settings" && com.jdct.reproductor.data.Extras.update != null
                Box {
                    Icon(ic, if (dot) "Ajustes: hay una versión nueva" else null, tint = if (on) P.rose else P.muted)
                    if (dot) Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp).size(9.dp).clip(CircleShape).background(P.rose))
                }
                Text(l, color = if (on) P.fg else P.muted, fontSize = capSp(11.5f), maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
            }
        }
        // televisor: al abrir la app el control empieza marcado en «Biblioteca» (antes no se veía nada marcado)
        val startFr = androidx.compose.runtime.remember { if (com.jdct.reproductor.Tv.isOn) androidx.compose.ui.focus.FocusRequester() else null }
        if (startFr != null) androidx.compose.runtime.LaunchedEffect(Unit) { kotlinx.coroutines.delay(700); runCatching { startFr.requestFocus() } }
        Tab("library", "Biblioteca", Icons.Rounded.Headphones, if (startFr != null) Modifier.focusRequester(startFr) else Modifier)
        // televisor: al cerrar el reproductor, el control remoto vuelve a «Reproductor» (no a una fila cualquiera de la lista)
        val tvCtx = androidx.compose.ui.platform.LocalContext.current
        val playerFr = androidx.compose.runtime.remember { if (com.jdct.reproductor.Tv.on(tvCtx)) androidx.compose.ui.focus.FocusRequester() else null }
        if (playerFr != null) {
            var wasOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            androidx.compose.runtime.LaunchedEffect(vm.playerOpen) {
                if (wasOpen && !vm.playerOpen) { kotlinx.coroutines.delay(350); runCatching { playerFr.requestFocus() } }
                wasOpen = vm.playerOpen
            }
        }
        // Abre el reproductor completo (si no suena nada, empieza en aleatorio). Mismo tamaño que las demás pestañas.
        Column(
            Modifier.weight(1f).tourTarget(vm, "navplayer").then(if (playerFr != null) Modifier.focusRequester(playerFr) else Modifier).clickable {
                vm.endSel()
                if (vm.curId != null) { vm.pages.clear(); vm.playerOpen = true } else { vm.screen = "library"; vm.pendingShuffle = true }
            }.padding(top = 10.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(if (vm.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow, "Abrir el reproductor", tint = if (vm.isPlaying) P.rose else P.muted)
            Text("Reproductor", color = if (vm.isPlaying) P.fg else P.muted, fontSize = capSp(11.5f), maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
        }
        // Al lado del reproductor: buscar y bajar música (módulo Descargar)
        Tab("download", "Descargar", Icons.Rounded.Download, Modifier.tourTarget(vm, "navdl"))
        Tab("settings", "Ajustes", Icons.Rounded.Tune, Modifier.tourTarget(vm, "navsettings"))
    }
}


/** Deslizar la fila: → «A continuación» · ← «Favorita» (como en las apps de música). */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(vm: MainVM, s: Song, modifier: Modifier, content: @Composable () -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    // solo cuenta si la fila se arrastró de verdad hasta la mitad (un toque o un movimiento rápido al bajar no)
    var rowW by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var ref: androidx.compose.material3.SwipeToDismissBoxState? = null
    val state = androidx.compose.material3.rememberSwipeToDismissBoxState(
        confirmValueChange = { v ->
            val dragged = kotlin.math.abs(runCatching { ref?.requireOffset() ?: 0f }.getOrDefault(0f))
            if (rowW <= 0f || dragged < rowW * 0.5f) return@rememberSwipeToDismissBoxState false
            when (v) {
                androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.playNext(s.id, s.title)
                }
                androidx.compose.material3.SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val fav = s.id in com.jdct.reproductor.data.Store.favorites.value
                    com.jdct.reproductor.data.Store.toggleFav(s.id)
                    vm.toast(if (fav) "Quitada de favoritas" else "Agregada a favoritas", "Deshacer") { com.jdct.reproductor.data.Store.toggleFav(s.id) }
                }
                else -> Unit
            }
            false   // la fila vuelve a su lugar
        },
        positionalThreshold = { it * 0.5f },
    )
    ref = state
    if (vm.selMode) { Box(modifier) { content() }; return }
    androidx.compose.material3.SwipeToDismissBox(
        state = state, modifier = modifier.onSizeChanged { rowW = it.width.toFloat() },
        backgroundContent = {
            val dir = state.dismissDirection
            val right = dir == androidx.compose.material3.SwipeToDismissBoxValue.StartToEnd
            if (dir != androidx.compose.material3.SwipeToDismissBoxValue.Settled) Box(
                Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)).background(if (right) P.grad else androidx.compose.ui.graphics.SolidColor(P.surface2)).padding(horizontal = 22.dp),
                contentAlignment = if (right) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Icon(if (right) Icons.Rounded.QueueMusic else Icons.Rounded.Star, null, tint = if (right) P.ink else P.rose)
            }
        },
    ) { Box(Modifier.background(P.bg)) { content() } }
}

/** Tarjeta grande: la portada arriba y el nombre debajo. */
@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun SongCard(vm: MainVM, s: Song, modifier: Modifier, onLong: () -> Unit, onClick: () -> Unit) {
    val now = s.id == vm.curId
    Column(modifier.alpha(if (offline(s)) 0.4f else 1f).clip(RoundedCornerShape(16.dp)).combinedClickable(onClick = onClick, onLongClick = onLong)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).shadow(10.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))) {
            Cover(s, Modifier.fillMaxSize(), radius = 0.dp, px = 400, textSize = 40.sp)
            if (now) Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(RoundedCornerShape(50)).background(Color(0xB3141219)).padding(horizontal = 10.dp, vertical = 6.dp)) { EqBars(vm.isPlaying) }
        }
        Text(s.title, color = if (now) P.rose else P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
        Text(s.artist, color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Selector en píldoras: Todas · En el teléfono · En línea */
@Composable
private fun SrcChips(value: String, opts: List<Pair<String, String>>, onPick: (String) -> Unit) {
    Row(Modifier.padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        opts.forEach { (k, t) ->
            val on = value == k
            Text(t, color = if (on) P.bg else P.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) P.fg else P.surface2)
                    .clickable { onPick(k) }.padding(horizontal = 14.dp, vertical = 7.dp))
        }
    }
}

/** Listas automáticas: se arman solas con lo que tienes (no se pueden borrar ni editar) */
private val AUTO_LISTS = listOf("fav" to "Favoritas", "top" to "Más escuchadas", "forgot" to "Tus olvidadas", "local" to "En el teléfono", "online" to "En línea", "all" to "Todas")
private fun autoIcon(k: String) = when (k) {
    "fav" -> Icons.Rounded.Star
    "top" -> Icons.Rounded.TrendingUp
    "local" -> Icons.Rounded.PhoneAndroid
    "online" -> Icons.Rounded.Cloud
    else -> Icons.Rounded.LibraryMusic
}

/** Una canción en línea sin internet (se ve en gris y no se puede tocar) */
// sin internet: en gris solo las que no están guardadas completas (las completas suenan igual)
private fun offline(s: Song) = s.mime == "online" && !com.jdct.reproductor.data.Online.reachable &&
    !com.jdct.reproductor.playback.OnlineSource.isComplete(null, s.uri)
