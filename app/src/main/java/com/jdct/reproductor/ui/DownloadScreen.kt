package com.jdct.reproductor.ui

import com.jdct.reproductor.tvTextInput

import com.jdct.reproductor.tvRow
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.rounded.ThumbDownOffAlt
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.Dl
import com.jdct.reproductor.data.DlStore
import com.jdct.reproductor.data.Downloads
import com.jdct.reproductor.data.Online
import androidx.compose.material.icons.rounded.Shuffle
import com.jdct.reproductor.data.Song
import com.jdct.reproductor.data.YtCollection
import com.jdct.reproductor.data.YtDownloader
import com.jdct.reproductor.data.YtItem
import com.jdct.reproductor.data.YtPage
import com.jdct.reproductor.data.YtPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Lo que se buscó: se conserva al cambiar de pestaña o abrir un álbum */
private object Search {
    var q by mutableStateOf("")
    var mode by mutableStateOf("songs")   // songs · videos · albums · artists
    var results by mutableStateOf<List<YtItem>>(emptyList())
    var page by mutableStateOf<YtPage?>(null)
    var loading by mutableStateOf(false)
    var loadingMore by mutableStateOf(false)
    var err by mutableStateOf<String?>(null)
    var searched by mutableStateOf(false)
    var lastSearched by mutableStateOf<String?>(null)
    /** Página que se ve (de 20 en 20, como el correo): no se dibujan todos los resultados juntos */
    var pg by mutableIntStateOf(0)
    /** dentro de «Descargas»: music · videos */
    var dlKind by mutableStateOf("music")
}
private const val PER_PAGE = 20

// «Videos» se quitó: traía las mismas canciones en versión videoclip (títulos largos, intros). En su lugar, tus descargas.
private val MODES = listOf("songs" to "Canciones", "albums" to "Álbumes", "artists" to "Artistas", "downloads" to "Descargas")

private fun errText(e: Throwable?) =
    // una lista privada de YouTube: sin iniciar sesión YouTube responde que «no existe»
    if (e?.message?.let { it.contains("playlist does not exist", true) || it.contains("private", true) } == true)
        "Esta lista es privada y solo la ves tú con tu cuenta. En YouTube, toca los tres puntos de la lista › Editar › Privacidad, ponla en «No listada» o «Pública» y vuelve a compartirla."
    else if (e is java.net.UnknownHostException || e is java.io.IOException) "Sin conexión. Revisa tu internet e inténtalo de nuevo."
    else "No se pudo abrir: ${e?.message ?: e?.javaClass?.simpleName ?: "error"}"

private var lowSpaceToldOnce = false

/** Guía de la primera vez en Descargar: cómo se usa y cuánto guardar de lo que escuchas (para qué sirve) */
@Composable
private fun DlIntro(onDone: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDone, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(P.surface)
            .verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text("Música de internet", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, modifier = Modifier.padding(bottom = 14.dp))
            @Composable fun Step(icon: androidx.compose.ui.graphics.vector.ImageVector, t: String) {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(P.surface2), contentAlignment = Alignment.Center) { Icon(icon, null, tint = P.fg, modifier = Modifier.size(18.dp)) }
                    Text(t, color = P.fg, fontSize = 14.5.sp, modifier = Modifier.padding(start = 12.dp))
                }
            }
            Step(Icons.Rounded.PlayArrow, "Toca una canción y suena")
            Step(Icons.Rounded.MoreVert, "Me gusta, no me interesa, video")
            Step(Icons.Rounded.Download, "Guárdala en el teléfono")
            Step(Icons.Rounded.Favorite, "Para ti: mezclas a tu gusto")
            Text("Guardar lo que escuchas", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(top = 8.dp))
            Text("Para repetir sin cargar ni gastar datos.", color = P.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
            CacheChooser()
            Box(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(50)).background(P.fg).clickable(onClick = onDone).padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                Text("Listo", color = P.bg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

private class DlActions(
    /** Escuchar en línea en el reproductor principal: [r] suena y [rows] queda como cola */
    val listen: (r: YtItem, rows: List<YtItem>, shuffle: Boolean) -> Unit,
    val menu: (YtItem) -> Unit,
    val isCur: (YtItem) -> Boolean,
    val playing: () -> Boolean,
    val loading: () -> Boolean,
    /** Guarda las canciones como lista en Biblioteca (sin bajarlas) */
    val saveList: (name: String, rows: List<YtItem>) -> Unit,
    val download: (YtItem) -> Unit,
    val open: (YtItem) -> Unit,
    val owned: (YtItem) -> Song?,
    val play: (Long) -> Unit,
    /** Menú de tres puntos de cada resultado */
    val isFav: (YtItem) -> Boolean = { false },
    val toggleFav: (YtItem) -> Unit = {},
    /** null: ya está en el teléfono (no aplica «agregar a mi biblioteca») */
    val inLib: (YtItem) -> Boolean? = { null },
    val toggleLib: (YtItem) -> Unit = {},
    val video: (YtItem) -> Unit = {},
    val no: (YtItem) -> Unit = {},
)

/** Pestaña «Descargar»: buscar, escuchar antes y bajar a Música/Descargas. */
@Composable
fun DownloadScreen(vm: MainVM, data: Data) {
    val ctx = LocalContext.current
    // ¿ya la tengo? (se calcula una vez por resultado)
    val ownedCache = remember(data.all) { HashMap<String, Song?>() }
    // también se usa fuera del hilo de la pantalla (al armar la cola): por eso con candado
    val owned: (YtItem) -> Song? = { r ->
        val hit = synchronized(ownedCache) { if (r.url in ownedCache) Result.success(ownedCache[r.url]) else null }
        hit?.getOrNull() ?: if (hit != null) null else YtDownloader.owned(r, data.all, data.byId).also { s -> synchronized(ownedCache) { ownedCache[r.url] = s } }
    }

    fun play(id: Long) {
        if (data.byId[id] == null) { vm.toast("Un momento: la canción se está agregando a la biblioteca"); return }
        YtPreview.stop()
        vm.playIds(listOf(id), id)
    }
    // la que tienes en el teléfono suena desde el archivo; la que no, por internet
    fun idOf(r: YtItem): Long = owned(r)?.id ?: Downloads.find(r.url)?.takeIf { it.state == "done" }?.songId?.takeIf { data.byId[it] != null } ?: Online.idFor(r.url)
    val act = DlActions(
        listen = { r, rows, mix ->
            YtPreview.stop()
            val songs = rows.filter { it.kind != "album" && it.kind != "artist" }.ifEmpty { listOf(r) }
            val cur = vm.curId
            val first = idOf(r)
            if (!mix && cur != null && cur == first) vm.toggle { emptyList() }
            else {
                // sin internet (o «solo con Wi-Fi» con datos): se avisa; lo ya escuchado igual puede sonar
                if (Online.isOnline(first)) { Online.blocked(ctx)?.let { vm.toast(it) }; Online.register(r) }
                // el resto (revisar si ya las tienes) se arma aparte: la que tocaste suena ya
                fun rest(): List<Long> {
                    Online.registerAll(songs.filter { idOf(it) == Online.idFor(it.url) })
                    return songs.map(::idOf).distinct()
                }
                if (mix) vm.shuffleAll(rest())
                else {
                    vm.playFirstThen(first) { rest() }
                    if (songs.size == 1) vm.toast("Sonando en línea: «${r.title}»")
                }
            }
        },
        menu = { r ->
            val id = idOf(r)
            if (Online.isOnline(id)) Online.register(r)
            vm.sheet = Sheet.SongMenu(id, false)
        },
        isCur = { r -> vm.curId != null && vm.curId == idOf(r) },
        playing = { vm.isPlaying },
        loading = { vm.loading },
        saveList = { name, rows ->
            val songs = rows.filter { it.kind != "album" && it.kind != "artist" }
            Online.registerAll(songs.filter { idOf(it) == Online.idFor(it.url) })
            val ids = songs.map(::idOf).distinct()
            val old = data.playlists.firstOrNull { it.name.equals(name, true) }
            if (old != null) { val n = com.jdct.reproductor.data.Store.addToPlaylist(old.id, ids); vm.toast(if (n == 0) "Ya estaban en la lista «${old.name}»" else "$n agregadas a la lista «${old.name}»") }
            else { com.jdct.reproductor.data.Store.newPlaylist(name, ids); vm.toast("Lista «$name» creada en Biblioteca › Listas") }
        },
        download = { r ->
            val d = Downloads.find(r.url)
            val have = owned(r)
            when {
                d?.state == "done" -> d.songId?.let(::play)
                d?.state == "wait" || d?.state == "run" -> Unit
                have != null -> play(have.id)
                else -> { Downloads.start(ctx, r); if (!vm.notifHint()) vm.toast("Descargando «${r.title}»") }
            }
        },
        open = { r -> vm.dlStack.add(r) },
        owned = owned,
        play = ::play,
        isFav = { r -> idOf(r) in com.jdct.reproductor.data.Store.favorites.value },
        toggleFav = { r ->
            val id = idOf(r)
            if (Online.isOnline(id)) Online.register(r)
            val was = id in com.jdct.reproductor.data.Store.favorites.value
            com.jdct.reproductor.data.Store.toggleFav(id)   // al agregarla, tus gustos la cuentan (+3)
            vm.toast(if (was) "Quitada de favoritas" else "Te gusta: agregada a favoritas", "Deshacer") { com.jdct.reproductor.data.Store.toggleFav(id) }
        },
        inLib = { r -> idOf(r).let { if (Online.isOnline(it)) it in com.jdct.reproductor.data.Store.olib.value else null } },
        toggleLib = { r ->
            val id = idOf(r)
            Online.register(r)
            val S = com.jdct.reproductor.data.Store
            if (id in S.olib.value) { S.removeFromLib(listOf(id)); vm.toast("Quitada de tu biblioteca", "Deshacer") { S.addToLib(listOf(id)) } }
            else { S.addToLib(listOf(id)); vm.toast("Agregada a tu biblioteca: está en Canciones") }
        },
        video = { r ->
            val why = Online.blocked(ctx)
            if (why != null) vm.toast(why)
            else ctx.startActivity(android.content.Intent(ctx, com.jdct.reproductor.VideoActivity::class.java)
                .putExtra("ytq", videoQuery(r.title, r.artist)).putExtra("title", r.title).putExtra("song", r.url))
        },
        no = { r ->
            val T = com.jdct.reproductor.data.Taste
            if (T.isNo(r.title, r.artist)) { T.undoNotInterested(r.title, r.artist); vm.toast("Listo: puede volver a salir en la radio") }
            else { T.rememberName(r.artist); T.notInterested(r.title, r.artist)
                vm.toast("No te la pondremos en la radio ni en «Para ti»", "Deshacer") { T.undoNotInterested(r.title, r.artist) } }
        },
    )

    // vista previa: la barra avanza; si empieza la música de la app, la vista previa se detiene
    LaunchedEffect(YtPreview.item, YtPreview.playing) { while (YtPreview.item != null && YtPreview.playing) { YtPreview.tick(); delay(250) } }
    LaunchedEffect(vm.isPlaying) { if (vm.isPlaying && YtPreview.playing) YtPreview.pause() }
    DisposableEffect(Unit) {
        YtPreview.beforePlay = { if (vm.isPlaying) vm.controller?.pause() }
        onDispose { YtPreview.beforePlay = null; YtPreview.stop(); if (vm.selScope != null) vm.endSel() }
    }
    // avisos del gestor de descargas (p. ej. «Lista creada»)
    LaunchedEffect(Downloads.message) { Downloads.message?.let { vm.toast(it); Downloads.message = null } }
    // sin espacio para guardar lo que suena: se avisa una vez por sesión
    LaunchedEffect(Online.lowSpace) {
        if (Online.lowSpace && !lowSpaceToldOnce) {
            lowSpaceToldOnce = true
            vm.toast("Tu teléfono tiene poco espacio: las canciones no se pueden guardar y al repetirlas tendrán que cargar otra vez")
        }
    }

    Box(Modifier.fillMaxSize()) {
        val top = vm.dlStack.lastOrNull()
        when (top?.kind) {
            "album" -> CollectionView(vm, data, top, act)
            "artist" -> ArtistView(vm, top, act)
            else -> SearchView(vm, data, act)
        }
        // la primera vez: cómo se usa Descargar y cuánto guardar de lo que escuchas
        if (!Online.dlIntroSeen && vm.tourStep < 0) DlIntro { Online.markDlIntro() }
        YtPreview.item?.let { p -> PreviewBar(p, Downloads.find(p.url), owned(p) != null, Modifier.align(Alignment.BottomCenter), onDownload = { act.download(p) }) }
    }
}

// ================= búsqueda =================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchView(vm: MainVM, data: Data, act: DlActions) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val kb = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }
    var sugs by remember { mutableStateOf<List<String>>(emptyList()) }
    var showSettings by remember { mutableStateOf(false) }
    var allDownloads by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    if (Search.mode == "downloads" && Search.dlKind == "videos") VideoSelBack()
    // videos bajados (se vuelven a leer al terminar o borrar uno)
    val vids by androidx.compose.runtime.produceState(emptyList<com.jdct.reproductor.data.SavedVideo>(), com.jdct.reproductor.data.VideoDownloads.version, Search.mode) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.data.VideoDownloads.saved(ctx) }
    }

    fun go(text: String = Search.q) {
        val t = text.trim()
        if (t.isBlank() || Search.loading) return
        if (Search.mode == "downloads") Search.mode = "songs"
        Search.q = t; Search.lastSearched = t; sugs = emptyList()
        focus.clearFocus(); kb?.hide()
        // enlace de Spotify: se pasa la lista entera a Música
        if (com.jdct.reproductor.data.Extras.isSpotify(t)) { vm.importSpotify(t); Search.q = ""; Search.lastSearched = null; return }
        if (!YtDownloader.isLink(t)) DlStore.addHistory(t)   // los enlaces no llenan el historial
        // enlace de una playlist o álbum: se abre entero
        if (YtDownloader.isPlaylistLink(t)) { act.open(YtItem(t, "Playlist", "", 0, null, "album")); return }
        Search.loading = true; Search.err = null; Search.page = null; Search.pg = 0
        scope.launch {
            runCatching { YtDownloader.search(t, Search.mode) }
                .onSuccess { p ->
                    Search.results = p.items; Search.page = p; Search.searched = true
                    // las primeras canciones quedan listas de una vez (6 con Wi-Fi, 2 con datos): si tocas una, suena casi al instante.
                    // Con Wi-Fi guardan además sus primeros segundos (128 KB cada una): suenan desde el teléfono mientras se conecta.
                    val wifi = Online.net(ctx) == "wifi"
                    p.items.filter { it.kind != "album" && it.kind != "artist" && act.owned(it) == null }.take(when { Online.lowQuality(ctx) -> 0; wifi -> if (com.jdct.reproductor.data.Extras.lowRam) 3 else 6; else -> 2 }).forEachIndexed { i, it ->
                        com.jdct.reproductor.playback.OnlineSource.prefetch(ctx, android.net.Uri.parse("${Online.SCHEME}://v/${Online.videoId(it.url)}"),
                            warm = wifi, warmBytes = com.jdct.reproductor.playback.OnlineSource.WARM_SMALL)
                    }
                }
                .onFailure { Search.results = emptyList(); Search.searched = true; Search.err = errText(it) }
            Search.loading = false
            list.scrollToItem(0)
        }
    }

    // buscar hablando: lo que digas se busca de una vez
    val voice = rememberVoice(vm) { t -> go(t) }

    // enlace compartido desde YouTube: se busca solo y queda listo para escuchar o bajar
    LaunchedEffect(vm.sharedLink) {
        val l = vm.sharedLink ?: return@LaunchedEffect
        vm.sharedLink = null
        val play = vm.sharedPlay; vm.sharedPlay = false
        if (com.jdct.reproductor.data.Extras.isSpotify(l)) { vm.importSpotify(l); return@LaunchedEffect }
        if (YtDownloader.isPlaylistLink(l)) { Search.loading = false; go(l); return@LaunchedEffect }
        Search.mode = "songs"; Search.q = l; Search.lastSearched = l; sugs = emptyList()
        Search.loading = true; Search.err = null; Search.page = null; Search.pg = 0
        runCatching { YtDownloader.search(l, "songs") }
            .onSuccess { p ->
                Search.results = p.items; Search.page = p; Search.searched = true
                if (play) p.items.firstOrNull()?.let { r -> act.listen(r, p.items, false); vm.playerOpen = true }
            }
            .onFailure { Search.results = emptyList(); Search.searched = true; Search.err = errText(it) }
        Search.loading = false
    }

    LaunchedEffect(Search.results.size, Search.mode) { vm.dlResults = if (Search.mode == "downloads") 0 else Search.results.size }

    // cambiar de página: si la siguiente aún no se trajo, se piden más resultados a YouTube
    fun goPage(to: Int) {
        if (to < 0 || Search.loadingMore) return
        scope.launch {
            var guard = 0
            while (Search.results.size < (to + 1) * PER_PAGE && guard++ < 5) {
                val p = Search.page ?: break
                if (p.more == null) break
                Search.loadingMore = true
                val np = runCatching { YtDownloader.more(p) }.getOrNull()
                Search.loadingMore = false
                if (np == null || Search.page !== p) break
                Search.results = (Search.results + np.items).distinctBy { it.kind + it.url }; Search.page = np
                if (np.items.isEmpty()) break
            }
            if (Search.results.size > to * PER_PAGE) { Search.pg = to; list.scrollToItem(0) }
        }
    }

    // al cerrar el teclado (botón atrás) también se cierran las sugerencias
    val imeOn = WindowInsets.isImeVisible
    // (en el televisor no: ahí el teclado se esconde solo al pasar por el buscador, y soltar el foco hacía que
    // volviera enseguida, una y otra vez: las búsquedas recientes aparecían y desaparecían y la pantalla temblaba)
    LaunchedEffect(imeOn) { if (!imeOn && focused && !com.jdct.reproductor.Tv.isOn) focus.clearFocus() }
    // televisor: las recientes siguen abiertas mientras el foco esté en el buscador o en una de ellas
    var inSearch by remember { mutableStateOf(false) }
    // sugerencias mientras escribe (espera un instante para no pedir una por cada letra)
    LaunchedEffect(Search.q, focused) {
        val t = Search.q.trim()
        if (!focused || t.length < 2 || t == Search.lastSearched || t.startsWith("http")) { sugs = emptyList(); return@LaunchedEffect }
        delay(250)
        sugs = YtDownloader.suggest(t)
    }

    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = if (YtPreview.item != null) 120.dp else 24.dp)) {
        item {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Descargar", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, modifier = Modifier.weight(1f))
                Box(Modifier.tourTarget(vm, "dlgear").size(42.dp).clip(CircleShape).background(P.surface2).clickable { showSettings = true }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Settings, "Opciones de descarga", tint = P.fg, modifier = Modifier.size(20.dp))
                }
            }

            // buscador: una píldora; al abrir historial o sugerencias se despliega hacia abajo
            val hist = if ((focused || (inSearch && com.jdct.reproductor.Tv.isOn)) && Search.q.isBlank()) DlStore.history.take(8) else emptyList()
            val open = sugs.isNotEmpty() || hist.isNotEmpty()
            val shape = RoundedCornerShape(if (open) 20.dp else 26.dp)
            Column(Modifier.padding(top = 16.dp).tourTarget(vm, "dlsearch").fillMaxWidth().onFocusChanged { inSearch = it.hasFocus }.clip(shape).background(P.surface2)
                .border(1.dp, if (focused) P.line else Color.Transparent, shape)) {
                Row(Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Search, null, tint = P.muted, modifier = Modifier.size(20.dp))
                    Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        if (Search.q.isEmpty()) Text("Canción, artista o enlace", color = P.muted, fontSize = 15.sp, maxLines = 1)
                        BasicTextField(
                            Search.q, { Search.q = it; if (it.trim() != Search.lastSearched) Search.lastSearched = null }, singleLine = true,
                            textStyle = TextStyle(color = P.fg, fontSize = 15.sp),
                            cursorBrush = SolidColor(P.rose),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { go() }),
                            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.tvTextInput(),
                        )
                    }
                    if (Search.q.isEmpty()) Icon(Icons.Rounded.Mic, "Buscar por voz", tint = P.muted,
                        modifier = Modifier.clip(CircleShape).clickable { voice() }.padding(10.dp).size(20.dp))
                    if (Search.q.isNotEmpty()) {
                        Icon(Icons.Rounded.Close, "Borrar", tint = P.muted,
                            modifier = Modifier.clip(CircleShape).clickable {
                                Search.q = ""; Search.results = emptyList(); Search.page = null; Search.searched = false; Search.err = null; Search.lastSearched = null
                            }.padding(8.dp).size(18.dp))
                        Box(Modifier.padding(start = 2.dp).size(40.dp).clip(CircleShape).background(P.fg).clickable { go() }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.ArrowForward, "Buscar", tint = P.bg, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                // con el buscador vacío: lo último que buscaste; escribiendo: sugerencias para completar
                if (open) HorizontalDivider(color = P.line, thickness = 1.dp)
                if (hist.isNotEmpty()) {
                    hist.forEach { h ->
                        Row(Modifier.fillMaxWidth().tvRow().clickable { go(h) }.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, null, tint = P.muted, modifier = Modifier.size(18.dp))
                            Text(h, color = P.fg, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp))
                            Icon(Icons.Rounded.Close, "Quitar del historial", tint = P.muted,
                                modifier = Modifier.clip(CircleShape).clickable { DlStore.removeHistory(h) }.padding(10.dp).size(16.dp))
                        }
                    }
                    Text("Borrar historial", color = P.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.align(Alignment.End).clip(RoundedCornerShape(8.dp)).clickable { DlStore.clearHistory() }.padding(horizontal = 14.dp, vertical = 10.dp))
                } else sugs.forEach { s -> SuggestionRow(s, Search.q, onPick = { go(s) }, onFill = { Search.q = "$s "; Search.lastSearched = null }) }
            }

            // qué buscar: control segmentado de una sola fila
            Row(Modifier.padding(top = 12.dp).tourTarget(vm, "dlmodes").fillMaxWidth().clip(RoundedCornerShape(50)).background(P.surface2).padding(4.dp)) {
                MODES.forEach { (k, l) ->
                    val on = Search.mode == k
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (on) P.fg else Color.Transparent)
                            .clickable { if (!on) { Search.mode = k; if (vm.selScope != null) vm.endSel(); if (Search.searched && k != "downloads") go() } }.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(l, color = if (on) P.bg else P.muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1, softWrap = false) }
                }
            }
        }

        // ---------- pestaña «Descargas»: lo que bajaste, lo que está bajando y lo que falló ----------
        if (Search.mode == "downloads") myDownloads(vm, data, act, ctx, vids)
        else {
            // buscando: arriba solo lo que está bajando ahora (lo demás está en «Descargas»)
            val active = Downloads.list.filter { it.state == "run" || it.state == "wait" }
            if (active.isNotEmpty()) {
                item {
                    Section("Bajando ahora (${active.size})", action = if (active.size >= 2) "Cancelar todas" else "Ver en Descargas",
                        onAction = { if (active.size >= 2) active.forEach { Downloads.cancel(it) } else Search.mode = "downloads" })
                }
                items(active, key = { "dl" + it.item.url + it.hashCode() }) { d -> DlRow(d, onPlay = { d.songId?.let(act.play) }, onRetry = { Downloads.retry(ctx, d) }, onCancel = { Downloads.cancel(d) }) }
            }
        }

        // ---------- resultados ----------
        if (Search.mode != "downloads") when {
            Search.loading -> item { Loading() }
            Search.err != null -> item { Empty("Algo salió mal", Search.err!!) }
            Search.searched && Search.results.isEmpty() -> item { Empty("Sin resultados", "Prueba con otro nombre o con el artista") }
            Search.results.isNotEmpty() -> {
                item {
                    val n = Search.results.size
                    val what = when (Search.mode) { "albums" -> if (n == 1) "álbum" else "álbumes"; "artists" -> if (n == 1) "artista" else "artistas"; else -> if (n == 1) "canción" else "canciones" }
                    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
                        Text("Resultados", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Text("$n${if (Search.page?.more != null) "+" else ""} $what", color = P.muted, fontSize = 13.sp)
                    }
                }
                val from = (Search.pg * PER_PAGE).coerceAtMost(((Search.results.size - 1) / PER_PAGE) * PER_PAGE)
                val shown = Search.results.subList(from, (from + PER_PAGE).coerceAtMost(Search.results.size))
                itemRows(shown, act, vm = vm)
                item(key = "pager") {
                    val hasNext = Search.results.size > from + PER_PAGE || Search.page?.more != null
                    Pager(from, shown.size, Search.results.size, Search.page?.more != null, from > 0, hasNext, Search.loadingMore,
                        onPrev = { goPage(from / PER_PAGE - 1) }, onNext = { goPage(from / PER_PAGE + 1) })
                }
            }
            else -> item(key = "idle" + Search.mode) {
                Column {
                    when (Search.mode) {
                        "artists" -> IdleArtists(act)
                        "albums" -> IdleAlbums(act)
                        else -> Idle(vm, data, act) { go(it) }
                    }
                }
            }
        }
        item {
            Text("Baja solo música que tengas derecho a guardar.",
                color = P.muted.copy(alpha = 0.7f), fontSize = 11.5.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp, start = 12.dp, end = 12.dp))
        }
    }
    if (showSettings) DlSettingsSheet { showSettings = false }
}

private val DL_FOLDER = android.os.Environment.DIRECTORY_MUSIC + "/Descargas"

/** Lo que bajaste: agrupado por fecha, con lo que está bajando y lo que falló arriba. Mantener presionada = elegir varias. */
private fun LazyListScope.myDownloads(vm: MainVM, data: Data, act: DlActions, ctx: android.content.Context, vids: List<com.jdct.reproductor.data.SavedVideo>) {
    val doneIds = Downloads.list.mapNotNull { if (it.state == "done") it.songId else null }.toSet()
    val mine = data.all.filter { it.folder.equals(DL_FOLDER, true) || it.id in doneIds }.sortedByDescending { it.dateAddedSec }
    // Música o Videos
    item(key = "dlkind") {
        DlKindSwitch(Search.dlKind, mine.size, vids.size, com.jdct.reproductor.data.VideoDownloads.list.size) { k -> if (vm.selMode) vm.endSel(); VideoSel.end(); Search.dlKind = k }
    }
    if (Search.dlKind == "videos") { myVideos(vids); return }
    val active = Downloads.list.filter { it.state == "run" || it.state == "wait" }
    val failed = Downloads.list.filter { it.state == "error" }
    item {
        Row(Modifier.fillMaxWidth().padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (mine.size == 1) "1 canción descargada" else "${mine.size} canciones descargadas", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                val high = mine.count { it.mime.contains("ogg") || it.fileName.endsWith(".ogg", true) }
                Text(listOfNotNull(fmtSize(mine.sumOf { it.kb }), if (high > 0) "$high en calidad Alta" else null).joinToString(" · ") + " · Música/Descargas",
                    color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (mine.isNotEmpty()) Box(Modifier.size(44.dp).clip(CircleShape).background(P.fg).clickable { vm.playIds(mine.map { it.id }, mine.first().id) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, "Reproducir todas", tint = P.bg, modifier = Modifier.size(24.dp))
            }
        }
        if (mine.isNotEmpty()) Text("Mantén presionada una canción para elegir varias y borrarlas o agregarlas a una lista.", color = P.muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
    }
    if (active.isNotEmpty()) {
        item { Section("Bajando ahora (${active.size})", action = if (active.size >= 2) "Cancelar todas" else null, onAction = { active.forEach { Downloads.cancel(it) } }) }
        items(active, key = { "a" + it.item.url + it.hashCode() }) { d -> DlRow(d, onPlay = {}, onRetry = {}, onCancel = { Downloads.cancel(d) }) }
    }
    if (failed.isNotEmpty()) {
        item { Section("No se pudieron bajar (${failed.size})", action = "Reintentar todas", onAction = { failed.forEach { Downloads.retry(ctx, it) } }) }
        items(failed, key = { "e" + it.item.url + it.hashCode() }) { d -> DlRow(d, onPlay = {}, onRetry = { Downloads.retry(ctx, d) }, onCancel = { Downloads.cancel(d) }) }
    }
    if (mine.isEmpty() && active.isEmpty() && failed.isEmpty()) { item { Empty("Aún no has bajado nada", "Busca una canción en «Canciones» y toca la flecha para bajarla. Aquí verás todo lo que descargues.") }; return }
    // por fecha: hoy, ayer, esta semana, este mes y antes
    val now = System.currentTimeMillis() / 1000
    val day = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0) }.timeInMillis / 1000
    fun bucket(sec: Long) = when { sec >= day -> "Hoy"; sec >= day - 86_400 -> "Ayer"; sec >= now - 7 * 86_400 -> "Esta semana"; sec >= now - 30 * 86_400 -> "Este mes"; else -> "Antes" }
    val ids = mine.map { it.id }
    mine.groupBy { bucket(it.dateAddedSec) }.forEach { (label, songs) ->
        item(key = "h$label") { Section("$label · ${songs.size}") }
        items(songs, key = { "m" + it.id }) { s ->
            DlSongRow(vm, s,
                onClick = { if (vm.selMode) vm.toggleSel(s.id) else vm.playIds(ids, s.id) },
                onLong = { if (!vm.selMode) { vm.selScope = ids; vm.startSel(s.id) } else vm.toggleSel(s.id) })
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DlSongRow(vm: MainVM, s: Song, onClick: () -> Unit, onLong: () -> Unit) {
    val sel = vm.selMode && s.id in vm.sel
    val now = vm.curId == s.id
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (sel) P.surface2 else Color.Transparent)
        .tvRow().combinedClickable(onClick = onClick, onLongClick = onLong).padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (vm.selMode) Icon(if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (sel) P.fg else P.muted, modifier = Modifier.padding(end = 10.dp).size(22.dp))
        Cover(s, Modifier.size(52.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(s.title, color = if (now) P.rose else P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val q = if (s.mime.contains("ogg") || s.fileName.endsWith(".ogg", true)) "Alta" else "Normal"
            Text("${s.artist} · $q · ${fmtSize(s.kb)}", color = P.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (!vm.selMode) Icon(Icons.Rounded.MoreVert, "Opciones", tint = P.muted,
            modifier = Modifier.clip(CircleShape).clickable { vm.sheet = Sheet.SongMenu(s.id, false) }.padding(10.dp).size(20.dp))
    }
}

/** Nada buscado y nada descargado: qué hacer y lo último que buscaste */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Idle(vm: MainVM, data: Data, act: DlActions, onPick: (String) -> Unit) {
    // «Para ti»: lo arma tu propio gusto (lo que escuchas completo, favoritas y lo que importaste)
    val tv by com.jdct.reproductor.data.Taste.version.collectAsState()
    // los artistas de la mezcla ya vienen repartidos entre tus géneros
    val top = remember(tv) { com.jdct.reproductor.data.Taste.mixArtists(8) }
    // directo a «Para ti» (el buscador ya dice qué se puede buscar; las recientes salen al tocarlo)
    ImportBar(vm)   // solo se ve mientras se pasa una lista de Spotify
    if (top.isNotEmpty()) ForYou(vm, top)
    GenresRow(vm)
    RecentAndRecs(vm, data, act)
    Moments(vm)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ForYou(vm: MainVM, top: List<String>) {
    Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
        Text("Para ti", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("Según lo que escuchas", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 10.dp))
        // la mezcla: un botón grande
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.surface2).clickable { vm.forYou() }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(CircleShape).background(P.fg), contentAlignment = Alignment.Center) {
                if (vm.forYouBusy == "mix") CircularProgressIndicator(color = P.bg, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                else Icon(Icons.Rounded.PlayArrow, null, tint = P.bg, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Mezcla para ti", color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(top.take(3).joinToString(", ") + if (top.size > 3) " y más" else "", color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // cada artista tiene su página en la pestaña «Artistas»
    }
}

/** Fotos y álbumes ya buscados para las pestañas vacías (no se piden otra vez al cambiar de pestaña) */
private object IdleCache {
    val photos = HashMap<String, String?>()
    val albums = HashMap<String, List<YtItem>>()
    val recs = HashMap<String, List<YtItem>>()
}

/**
 * Canciones sin buscar: lo que escuchaste hace poco (portadas de lado) y canciones parecidas a la última.
 * Al tocar una parecida suena con las demás como cola, y lo que escuchas completo le enseña tu gusto a «Para ti».
 */
@Composable
private fun RecentAndRecs(vm: MainVM, data: Data, act: DlActions) {
    val hist = com.jdct.reproductor.data.Extras.history
    val recent = remember(hist, data.byId) { hist.asSequence().map { it.first }.distinct().mapNotNull { data.byId[it] }.take(12).toList() }
    if (recent.isNotEmpty()) {
        Section("Escuchado hace poco", Modifier.padding(top = 24.dp, bottom = 10.dp))
        val ids = recent.map { it.id }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(recent, key = { s -> "h" + s.id }) { s ->
                Column(Modifier.width(112.dp).clip(RoundedCornerShape(12.dp)).clickable { vm.playIds(ids, s.id) }.padding(bottom = 4.dp)) {
                    Cover(s, Modifier.size(112.dp), radius = 12.dp, px = 240)
                    Text(s.title, color = if (vm.curId == s.id) P.rose else P.fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                    Text(s.artist, color = P.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    // la semilla: la última que escuchaste o, si aún no escuchas nada, lo último que buscaste
    val from = recent.firstOrNull()
    val seedQ = from?.let { "${it.title} ${it.artist}" } ?: DlStore.history.firstOrNull { !YtDownloader.isLink(it) } ?: return
    val recs by produceState(IdleCache.recs[seedQ], seedQ) {
        if (value == null) value = runCatching { YtDownloader.recommend(seedQ) }.getOrNull()?.also { IdleCache.recs[seedQ] = it }
    }
    val l = recs
    if (l != null && l.isEmpty()) return
    Section("Te puede gustar", Modifier.padding(top = 24.dp, bottom = 2.dp))
    Text("Parecidas a «${from?.title ?: seedQ}». Toca una y suena con las demás.", color = P.muted, fontSize = 12.5.sp,
        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 6.dp))
    if (l == null) Box(Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = P.muted, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
    } else l.forEach { r ->
        androidx.compose.runtime.key(r.url) {
            ResultRow(r, Downloads.find(r.url), act.owned(r), null, act.isCur(r), act.playing(), act.loading(),
                onPreview = { act.listen(r, l, false) }, onLong = { act.menu(r) }, onDownload = { act.download(r) }, rows = l, act = act)
        }
    }
}

private fun artistItem(name: String, photo: String?) =
    YtItem(url = "artist:$name", title = name, artist = name, durationSec = 0, thumb = photo, kind = "artist")

/** Pestaña «Artistas» sin buscar: los que abriste hace poco y los que más escuchas */
@Composable
private fun IdleArtists(act: DlActions) {
    val tv by com.jdct.reproductor.data.Taste.version.collectAsState()
    val recent = DlStore.artists.toList()
    val top = remember(tv, recent) { com.jdct.reproductor.data.Taste.topArtists(10).filter { a -> recent.none { it.first.equals(a, true) } }.take(8) }
    if (recent.isNotEmpty()) {
        Section("Artistas recientes", action = "Borrar", onAction = { recent.forEach { DlStore.removeArtist(it.first) } })
        recent.forEach { (n, p) -> ArtistLine(n, p, act) }
    }
    if (top.isNotEmpty()) {
        Section("Tus artistas")
        Text("Los que más escuchas. Toca uno para ver sus canciones y álbumes.", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 6.dp))
        top.forEach { n -> ArtistLine(n, null, act) }
    }
    if (recent.isEmpty() && top.isEmpty()) Empty("Busca un artista", "Escribe su nombre arriba y toca su foto para ver sus canciones y álbumes.")
}

@Composable
private fun ArtistLine(name: String, photo: String?, act: DlActions) {
    val pic by produceState(photo ?: IdleCache.photos[name], name) {
        if (value == null && name !in IdleCache.photos) {
            value = runCatching { YtDownloader.search(name, "artists").items.firstOrNull { it.kind == "artist" }?.let { it.small ?: it.thumb } }.getOrNull()
            IdleCache.photos[name] = value
        }
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { act.open(artistItem(name, pic)) }.padding(vertical = 7.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Thumb(pic, Modifier.size(52.dp), 26.dp, Icons.Rounded.Person)
        Text(name, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = P.muted, modifier = Modifier.size(20.dp))
    }
}

/** Pestaña «Álbumes» sin buscar: álbumes de los artistas que abriste o que más escuchas */
@Composable
private fun IdleAlbums(act: DlActions) {
    val tv by com.jdct.reproductor.data.Taste.version.collectAsState()
    val who = remember(tv, DlStore.artists.size) {
        (DlStore.artists.map { it.first } + com.jdct.reproductor.data.Taste.topArtists(6)).distinctBy { it.lowercase() }.take(5)
    }
    if (who.isEmpty()) { Empty("Busca un álbum", "Escribe el nombre de un álbum o de un artista arriba."); return }
    Text("Álbumes de tus artistas", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 22.dp))
    Text("Según los artistas que buscas y escuchas", color = P.muted, fontSize = 12.5.sp)
    who.forEach { name ->
        val albums by produceState(IdleCache.albums[name], name) {
            if (value == null) value = runCatching { YtDownloader.albumsOf(name) }.getOrDefault(emptyList()).also { IdleCache.albums[name] = it }
        }
        val l = albums
        if (l == null || l.isNotEmpty()) {
            Section(name, Modifier.padding(top = 18.dp, bottom = 10.dp), action = "Ver artista", onAction = { act.open(artistItem(name, IdleCache.photos[name])) })
            if (l == null) Box(Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = P.muted, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            } else LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(l.take(10), key = { a -> a.url }) { a -> AlbumCard(a) { act.open(a) } }
            }
        }
    }
}

/** Título de sección con una acción opcional a la derecha */
@Composable
private fun Section(title: String, modifier: Modifier = Modifier.padding(top = 24.dp, bottom = 6.dp), action: String? = null, onAction: () -> Unit = {}) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (action != null) Text(action, color = P.muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 4.dp))
    }
}

/** Filas según el tipo: canción, álbum o artista */
private fun LazyListScope.itemRows(rows: List<YtItem>, act: DlActions, numbered: Boolean = false, vm: MainVM? = null) {
    itemsIndexed(rows, key = { _, it -> "r" + it.kind + it.url }) { i, r ->
        when (r.kind) {
            "album" -> GroupRow(r, round = false) { act.open(r) }
            "artist" -> GroupRow(r, round = true) { act.open(r) }
            else -> Box(if (i == 0 && vm != null) Modifier.tourTarget(vm, "dlresult") else Modifier) { ResultRow(r, Downloads.find(r.url), act.owned(r), if (numbered) i + 1 else null, act.isCur(r), act.playing(), act.loading(),
                onPreview = { act.listen(r, rows, false) }, onLong = { act.menu(r) }, onDownload = { act.download(r) }, rows = rows,
                act = act) }
        }
    }
}

@Composable
private fun Loading(top: Dp = 40.dp) {
    Box(Modifier.fillMaxWidth().padding(top = top, bottom = 8.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = P.rose, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
    }
}

/** Opciones: calidad, letra y listas (hoja que sube desde abajo) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DlSettingsSheet(onClose: () -> Unit) {
    AppSheet(onDismiss = onClose) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 20.dp, top = if (com.jdct.reproductor.Tv.isOn) 16.dp else 0.dp).navigationBarsPadding()) {
            SheetTitle("Opciones de descarga")
            Text("Calidad del audio", color = P.muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QualityCard("Normal", "M4A · 128 kbps", "3–4 MB por canción", !DlStore.high, Modifier.weight(1f)) { DlStore.useHigh(false) }
                QualityCard("Alta", "Opus · 160 kbps", "Mejor sonido, pesa más", DlStore.high, Modifier.weight(1f)) { DlStore.useHigh(true) }
            }
            HorizontalDivider(color = P.line, thickness = 1.dp, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
            SwitchLine("Bajar la letra", "Busca la letra de cada canción al terminar", DlStore.lyrics, DlStore::useLyrics)
            SwitchLine("Crear lista con los álbumes", "Al bajar un álbum o playlist, se crea una lista con su nombre", DlStore.makeList, DlStore::useMakeList)
            Hint("Se guarda en Música/Descargas.", Modifier.padding(top = 10.dp))
        }
    }
}

@Composable
private fun QualityCard(title: String, format: String, note: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(modifier.clip(shape).background(if (on) P.surface2 else Color.Transparent).border(if (on) 1.5.dp else 1.dp, if (on) P.fg else P.line, shape)
        .clickable(onClick = onClick).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            if (on) Icon(Icons.Rounded.CheckCircle, null, tint = P.fg, modifier = Modifier.size(18.dp))
        }
        Text(format, color = P.fg, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
        Text(note, color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 1.dp))
    }
}

@Composable
private fun SwitchLine(title: String, desc: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { set(!on) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = P.fg, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = P.muted, fontSize = 12.5.sp)
        }
        Toggle(on, set)
    }
}

// ================= álbum o playlist =================
@Composable
private fun CollectionView(vm: MainVM, data: Data, it: YtItem, act: DlActions) {
    val ctx = LocalContext.current
    var retry by remember { mutableStateOf(0) }
    // la primera página sale enseguida; el resto va llegando (se puede escuchar mientras tanto)
    val state by produceState<Result<YtCollection>?>(null, it.url, retry) {
        value = null
        try { YtDownloader.collectionFlow(it.url).collect { c -> value = Result.success(c) } }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Throwable) {
            // si ya se ve una parte, se queda esa (marcada como completa); si no, el error
            val got = value?.getOrNull()
            value = if (got != null) Result.success(YtCollection(got.title, got.artist, got.thumb, got.items, done = true)) else Result.failure(e)
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = if (YtPreview.item != null) 120.dp else 24.dp)) {
        item { BackBar(vm) }
        val res = state
        val c = res?.getOrNull()
        when {
            res == null -> item { Loading() }
            c == null -> item {
                Empty("No se pudo abrir", errText(res.exceptionOrNull()))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Btn("Reintentar", "sec") { retry++ } }
            }
            else -> {
                item {
                    val have = c.items.count { r -> act.owned(r) != null || Downloads.find(r.url)?.state == "done" }
                    val missing = c.items.size - have
                    val mins = c.items.sumOf { x -> x.durationSec.coerceAtLeast(0) } / 60
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Thumb(c.thumb ?: it.thumb, Modifier.size(200.dp).shadow(18.dp, RoundedCornerShape(18.dp)), 18.dp, Icons.Rounded.LibraryMusic, side = 480)
                        Text(c.title, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
                        if (c.artist.isNotBlank()) Text(c.artist, color = P.fg.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
                        Text(listOf("${c.items.size}${if (c.done) "" else "+"} canciones", if (mins > 0) "$mins min" else "", if (have > 0) "ya tienes $have" else "")
                            .filter { x -> x.isNotBlank() }.joinToString(" · "), color = P.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp))
                        if (YtDownloader.isMix(it.url)) Text("Mix de YouTube: las primeras 100", color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    ListenRow(Modifier.padding(top = 18.dp), { act.listen(c.items.first(), c.items, false) }, { act.listen(c.items.first(), c.items, true) }, c.items.isNotEmpty())
                    // guardar o bajar espera a que llegue la lista entera (si no, quedaría a medias)
                    if (!c.done) Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = P.muted, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Text("Cargando el resto de la lista… ya puedes escucharla", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(start = 10.dp))
                    }
                    Btn("Guardar como lista (sin descargar)", "sec", Icons.Rounded.LibraryMusic, Modifier.padding(top = 10.dp).fillMaxWidth()) {
                        if (!c.done) { vm.toast("Un momento: falta cargar el resto de la lista"); return@Btn }
                        if (c.items.isNotEmpty()) act.saveList(c.title, c.items)
                    }
                    Btn(if (missing == 0 && c.done) "Ya tienes todo" else "Descargar ${if (have == 0) "todo ($missing)" else if (missing == 1) "la que falta" else "las $missing que faltan"}",
                        "sec", Icons.Rounded.Download, Modifier.padding(top = 10.dp).fillMaxWidth()) {
                        if (!c.done) { vm.toast("Un momento: falta cargar el resto de la lista"); return@Btn }
                        if (missing == 0) return@Btn
                        val n = Downloads.startBatch(ctx, c.title, c.items, data.all, data.byId)
                        if (n == 0 || !vm.notifHint()) vm.toast(if (n == 0) "Ya está todo bajando o descargado" else "Descargando $n canciones")
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp)).clickable { DlStore.useMakeList(!DlStore.makeList) }
                        .padding(vertical = 6.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.LibraryMusic, null, tint = P.muted, modifier = Modifier.size(22.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text("Crear la lista en Biblioteca", color = P.fg, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("«${c.title}», en el mismo orden", color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Toggle(DlStore.makeList, DlStore::useMakeList)
                    }
                    HorizontalDivider(color = P.line, thickness = 1.dp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                }
                // en un álbum todas tienen la misma portada: se numeran en vez de repetirla
                itemRows(c.items, act, numbered = c.items.isNotEmpty() && c.items.all { x -> x.album != null })
            }
        }
    }
}

// ================= artista =================
@Composable
private fun ArtistView(vm: MainVM, it: YtItem, act: DlActions) {
    val scope = rememberCoroutineScope()
    var retry by remember { mutableStateOf(0) }
    val state by produceState<Result<Pair<YtPage, List<YtItem>>>?>(null, it.url, retry) { value = runCatching { YtDownloader.artist(it.title) } }
    var songs by remember(state) { mutableStateOf(state?.getOrNull()?.first?.items.orEmpty()) }
    var page by remember(state) { mutableStateOf(state?.getOrNull()?.first) }
    var loadingMore by remember { mutableStateOf(false) }
    // de 20 en 20, como en la búsqueda: no se dibujan todas las canciones juntas
    var pg by remember(state) { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = if (YtPreview.item != null) 120.dp else 24.dp)) {
        item {
            BackBar(vm)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                // abierto desde «Tus artistas» no trae foto: se busca aparte
                val photo by produceState(it.thumb, it.url) {
                    if (value == null) value = runCatching { YtDownloader.search(it.title, "artists").items.firstOrNull { a -> a.kind == "artist" }?.thumb }.getOrNull()
                }
                // queda en «Artistas recientes»
                LaunchedEffect(it.title, photo) { DlStore.addArtist(it.title, photo) }
                Thumb(photo, Modifier.size(150.dp).shadow(18.dp, CircleShape), 75.dp, Icons.Rounded.Person, side = 400)
                Text(it.title, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
                Text(count(it.count, "suscriptor", "suscriptores").ifBlank { "Artista" }, color = P.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        val res = state
        val r = res?.getOrNull()
        when {
            res == null -> item { Loading() }
            r == null -> item {
                Empty("No se pudo abrir", errText(res.exceptionOrNull()))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Btn("Reintentar", "sec") { retry++ } }
            }
            else -> {
                if (r.second.isNotEmpty()) {
                    item {
                        Section("Álbumes", Modifier.padding(top = 24.dp, bottom = 10.dp))
                        // en fila que se desliza de lado, como en las apps de música
                        // de borde a borde (la lista tiene 18 dp de margen a cada lado)
                        LazyRow(
                            Modifier.fillMaxWidth().layout { m, c ->
                                val extra = 36.dp.roundToPx()
                                val pl = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
                                layout(c.maxWidth, pl.height) { pl.place(-extra / 2, 0) }
                            },
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(r.second.take(12), key = { a -> a.url }) { a -> AlbumCard(a) { act.open(a) } }
                        }
                    }
                }
                item {
                    Section("Canciones")
                    if (songs.isNotEmpty()) ListenRow(Modifier.padding(bottom = 6.dp), { act.listen(songs.first(), songs, false) }, { act.listen(songs.first(), songs, true) })
                }
                if (songs.isEmpty()) item { Hint("No encontré canciones de este artista.") }
                val from = (pg * PER_PAGE).coerceAtMost(((songs.size - 1).coerceAtLeast(0) / PER_PAGE) * PER_PAGE)
                val shown = songs.subList(from, (from + PER_PAGE).coerceAtMost(songs.size))
                itemRows(shown, act)
                item(key = "apager") {
                    val more = page?.more != null
                    fun goTo(to: Int) {
                        if (to < 0 || loadingMore) return
                        scope.launch {
                            var guard = 0
                            while (songs.size < (to + 1) * PER_PAGE && guard++ < 5) {
                                val p = page ?: break
                                if (p.more == null) break
                                loadingMore = true
                                val np = runCatching { YtDownloader.more(p) }.getOrNull()
                                loadingMore = false
                                if (np == null) break
                                songs = (songs + np.items).distinctBy { x -> x.url }; page = np
                                if (np.items.isEmpty()) break
                            }
                            if (songs.size > to * PER_PAGE) { pg = to; list.scrollToItem(1) }
                        }
                    }
                    Pager(from, shown.size, songs.size, more, from > 0, songs.size > from + PER_PAGE || more, loadingMore,
                        onPrev = { goTo(from / PER_PAGE - 1) }, onNext = { goTo(from / PER_PAGE + 1) })
                }
            }
        }
    }
}

/** «Escuchar todo» y «Aleatorio»: suena por internet, sin bajar nada */
@Composable
private fun ListenRow(modifier: Modifier, onAll: () -> Unit, onShuffle: () -> Unit, enabled: Boolean = true) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Escuchar todo", "pri", Icons.Rounded.PlayArrow, Modifier.weight(1f)) { if (enabled) onAll() }
            Btn("Aleatorio", "sec", Icons.Rounded.Shuffle, Modifier.weight(1f)) { if (enabled) onShuffle() }
        }
        Text("Suena por internet, sin ocupar espacio. Mantén presionada una canción para guardarla en favoritas o en una lista.",
            color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, start = 2.dp))
    }
}

@Composable
private fun BackBar(vm: MainVM) {
    Box(Modifier.padding(top = 12.dp, bottom = 12.dp).size(42.dp).clip(CircleShape).background(P.surface2)
        .clickable { if (vm.dlStack.isNotEmpty()) vm.dlStack.removeAt(vm.dlStack.lastIndex) }, contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.ArrowBack, "Volver", tint = P.fg, modifier = Modifier.size(22.dp))
    }
}

/** Portada de un álbum en la fila del artista */
@Composable
private fun AlbumCard(a: YtItem, onClick: () -> Unit) {
    Column(Modifier.width(136.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(bottom = 6.dp)) {
        Thumb(a.thumb, Modifier.size(136.dp), 12.dp, Icons.Rounded.LibraryMusic, side = 300)
        Text(a.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, end = 4.dp))
    }
}

// ================= filas =================
/** Una sugerencia: lo que ya escribiste en gris y lo que completa en negrita */
@Composable
private fun SuggestionRow(s: String, typed: String, onPick: () -> Unit, onFill: () -> Unit) {
    val t = typed.trim()
    val text = buildAnnotatedString {
        if (t.isNotEmpty() && s.startsWith(t, ignoreCase = true)) {
            withStyle(SpanStyle(color = P.muted)) { append(s.substring(0, t.length)) }
            withStyle(SpanStyle(color = P.fg, fontWeight = FontWeight.Bold)) { append(s.substring(t.length)) }
        } else withStyle(SpanStyle(color = P.fg)) { append(s) }
    }
    Row(Modifier.fillMaxWidth().tvRow().clickable(onClick = onPick).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Search, null, tint = P.muted, modifier = Modifier.size(18.dp))
        Text(text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp))
        Icon(Icons.Rounded.NorthWest, "Completar", tint = P.muted,
            modifier = Modifier.clip(CircleShape).clickable(onClick = onFill).padding(10.dp).size(18.dp))
    }
}

@Composable
private fun Thumb(url: String?, modifier: Modifier, radius: Dp = 9.dp, icon: ImageVector = Icons.Rounded.MusicNote, side: Int = 160) {
    val bmp by produceState(url?.let { YtDownloader.peekThumb(it, side) }, url) { if (value == null && url != null) value = YtDownloader.thumb(url, side) }
    Box(modifier.clip(RoundedCornerShape(radius)).background(P.surface2), contentAlignment = Alignment.Center) {
        val b = bmp
        if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else Icon(icon, null, tint = P.muted, modifier = Modifier.size(22.dp))
    }
}

private fun dur(s: Long) = if (s <= 0) "" else if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)

private fun count(n: Long, one: String, many: String) = when {
    n < 0 -> ""
    n >= 1_000_000 -> "%.1f M %s".format(n / 1_000_000.0, many)
    n >= 1_000 -> "%d mil %s".format(n / 1_000, many)
    n == 1L -> "1 $one"
    else -> "$n $many"
}

/** Álbum o artista */
@Composable
private fun GroupRow(r: YtItem, round: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Thumb(r.small ?: r.thumb, Modifier.size(56.dp), if (round) 28.dp else 9.dp, if (round) Icons.Rounded.Person else Icons.Rounded.LibraryMusic)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(r.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = if (round) count(r.count, "suscriptor", "suscriptores").ifBlank { "Artista" }
                else listOf(r.artist, count(r.count, "canción", "canciones")).filter { it.isNotBlank() }.joinToString(" · ")
            Text(sub, color = P.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = P.muted, modifier = Modifier.padding(end = 4.dp).size(22.dp))
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun ResultRow(r: YtItem, d: Dl?, have: Song?, num: Int?, on: Boolean, isPlaying: Boolean, isLoading: Boolean, onPreview: () -> Unit, onLong: () -> Unit, onDownload: () -> Unit, rows: List<YtItem> = listOf(r), act: DlActions? = null) {
    val playing = on && isPlaying
    val tv by com.jdct.reproductor.data.Taste.version.collectAsState()
    val no = remember(tv, r.url) { com.jdct.reproductor.data.Taste.isNo(r.title, r.artist) }
    Row(
        Modifier.fillMaxWidth().alpha(if (no && !on) 0.5f else 1f).clip(RoundedCornerShape(12.dp)).background(if (on) P.surface2 else Color.Transparent)
            .tvRow().combinedClickable(onClick = onPreview, onLongClick = onLong).padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // la miniatura (o el número de pista) muestra si se está escuchando
        if (num != null) Box(Modifier.width(36.dp).height(44.dp), contentAlignment = Alignment.Center) {
            when {
                on && isLoading -> CircularProgressIndicator(color = P.rose, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                on -> Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = P.rose, modifier = Modifier.size(22.dp))
                else -> Text("$num", color = P.muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        } else Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            Thumb(r.small ?: r.thumb, Modifier.fillMaxSize())
            if (on) Box(Modifier.size(30.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                if (on && isLoading) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                else Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(r.title, color = if (on) P.rose else P.fg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (have != null || d?.state == "done") {
                    Text("Ya la tienes", color = P.fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier.padding(end = 6.dp).border(1.dp, P.line, RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
                } else if (no) {
                    Text("No te interesa", color = P.muted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier.padding(end = 6.dp).border(1.dp, P.line, RoundedCornerShape(5.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
                } else if (d?.state == "error") {
                    Text("No se pudo", color = P.rose, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(end = 6.dp))
                }
                Text(listOf(r.artist, dur(r.durationSec)).filter { it.isNotBlank() }.joinToString(" · "),
                    color = P.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // tres puntos: menú corto (me gusta, no me interesa, video, biblioteca); el completo en «Más opciones»
        if (act != null) Box {
            var open by remember { mutableStateOf(false) }
            Box(Modifier.size(40.dp).clip(CircleShape).clickable { open = true }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MoreVert, "Opciones de «${r.title}»", tint = P.muted, modifier = Modifier.size(22.dp))
            }
            DropdownMenu(open, { open = false }, containerColor = P.surface2) {
                @Composable fun Opt(icon: androidx.compose.ui.graphics.vector.ImageVector, t: String, on: () -> Unit) =
                    DropdownMenuItem(text = { Text(t, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp) },
                        leadingIcon = { Icon(icon, null, tint = P.fg, modifier = Modifier.size(20.dp)) }, onClick = { open = false; on() })
                val fav = remember(open) { act.isFav(r) }
                Opt(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (fav) "Ya no me gusta" else "Me gusta") { act.toggleFav(r) }
                if (have == null && d?.state != "done")
                    Opt(if (no) Icons.Rounded.ThumbDown else Icons.Rounded.ThumbDownOffAlt, if (no) "Quitar «No me interesa»" else "No me interesa") { act.no(r) }
                Opt(Icons.Rounded.SmartDisplay, "Ver el video") { act.video(r) }
                val lib = remember(open) { act.inLib(r) }
                if (lib != null) Opt(if (lib) Icons.Rounded.Delete else Icons.Rounded.LibraryAdd, if (lib) "Quitar de mi biblioteca" else "Agregar a mi biblioteca") { act.toggleLib(r) }
                Opt(Icons.Rounded.MoreHoriz, "Más opciones") { onLong() }
            }
        }
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onDownload), contentAlignment = Alignment.Center) {
            when {
                d?.state == "run" || d?.state == "wait" -> CircularProgressIndicator(progress = { d.progress }, color = P.rose, trackColor = P.line, strokeWidth = 3.dp, modifier = Modifier.size(26.dp))
                d?.state == "done" || have != null -> Icon(Icons.Rounded.CheckCircle, "Ya la tienes: escuchar", tint = P.fg, modifier = Modifier.size(26.dp))
                d?.state == "error" -> Icon(Icons.Rounded.Refresh, "Reintentar", tint = P.rose, modifier = Modifier.size(24.dp))
                else -> Box(Modifier.size(36.dp).clip(CircleShape).border(1.5.dp, P.line, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Download, "Descargar", tint = P.fg, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun DlRow(d: Dl, onPlay: () -> Unit, onRetry: () -> Unit, onCancel: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(enabled = d.state == "done", onClick = onPlay).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumb(d.item.small ?: d.item.thumb, Modifier.size(46.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(d.item.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            when (d.state) {
                "wait" -> Text("En espera…", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
                "run" -> {
                    LinearProgressIndicator(progress = { d.progress }, color = P.rose, trackColor = P.line,
                        modifier = Modifier.padding(top = 7.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                    Text(if (d.progress <= 0f) "Preparando…" else "${(d.progress * 100).toInt()} %", color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
                }
                "done" -> Text("Descargada · toca para escuchar", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
                "error" -> Text(d.error ?: "No se pudo descargar", color = P.danger, fontSize = 12.5.sp, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
            }
        }
        when (d.state) {
            "done" -> Icon(Icons.Rounded.CheckCircle, null, tint = P.muted, modifier = Modifier.padding(end = 8.dp).size(22.dp))
            "error" -> {
                Icon(Icons.Rounded.Refresh, "Reintentar", tint = P.fg, modifier = Modifier.clip(CircleShape).clickable(onClick = onRetry).padding(8.dp).size(22.dp))
                Icon(Icons.Rounded.Close, "Quitar", tint = P.muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onCancel).padding(8.dp).size(20.dp))
            }
            else -> Icon(Icons.Rounded.Close, "Cancelar", tint = P.muted, modifier = Modifier.clip(CircleShape).clickable(onClick = onCancel).padding(8.dp).size(20.dp))
        }
    }
}

/** Barra de la vista previa: lo que suena, avance, pausa, descargar y cerrar */
@Composable
private fun PreviewBar(r: YtItem, d: Dl?, have: Boolean, modifier: Modifier, onDownload: () -> Unit) {
    val ctx = LocalContext.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth()
            .shadow(12.dp, shape).clip(shape).background(P.surface).border(1.dp, P.line, shape)
            .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(r.small ?: r.thumb, Modifier.size(44.dp))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(r.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(YtPreview.error ?: ("Vista previa · " + r.artist), color = if (YtPreview.error != null) P.danger else P.muted,
                    fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Box(Modifier.size(42.dp).clip(CircleShape).clickable { YtPreview.toggle(ctx, r) }, contentAlignment = Alignment.Center) {
                if (YtPreview.loading && !YtPreview.playing) CircularProgressIndicator(color = P.rose, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                else Icon(if (YtPreview.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (YtPreview.playing) "Pausar" else "Escuchar", tint = P.fg, modifier = Modifier.size(28.dp))
            }
            Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onDownload), contentAlignment = Alignment.Center) {
                when {
                    d?.state == "run" || d?.state == "wait" -> CircularProgressIndicator(progress = { d.progress }, color = P.rose, trackColor = P.line, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                    d?.state == "done" || have -> Icon(Icons.Rounded.CheckCircle, "Ya la tienes", tint = P.fg, modifier = Modifier.size(24.dp))
                    else -> Icon(Icons.Rounded.Download, "Descargar", tint = P.fg, modifier = Modifier.size(24.dp))
                }
            }
            Icon(Icons.Rounded.Close, "Cerrar", tint = P.muted, modifier = Modifier.clip(CircleShape).clickable { YtPreview.stop() }.padding(9.dp).size(20.dp))
        }
        // barra fina: tocar o arrastrar para ir a esa parte
        val total = YtPreview.durMs.coerceAtLeast(1)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp, end = 6.dp)) {
            Text(fmtMs(YtPreview.posMs), color = P.muted, fontSize = 11.sp)
            val frac = (YtPreview.posMs.toFloat() / total).coerceIn(0f, 1f)
            var w by remember { mutableStateOf(1) }
            Box(
                Modifier.weight(1f).padding(horizontal = 10.dp).height(24.dp)
                    .onSizeChanged { w = it.width.coerceAtLeast(1) }
                    .pointerInput(Unit) { detectTapGestures { o -> YtPreview.seek((o.x / w * YtPreview.durMs).toLong().coerceAtLeast(0)) } }
                    .pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> YtPreview.seek((ch.position.x.coerceIn(0f, w.toFloat()) / w * YtPreview.durMs).toLong()) } },
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(P.line))
                Box(Modifier.fillMaxWidth(frac).height(4.dp).clip(RoundedCornerShape(2.dp)).background(P.grad))
            }
            Text(fmtMs(YtPreview.durMs), color = P.muted, fontSize = 11.sp)
        }
    }
}

private fun fmtMs(ms: Long) = (ms / 1000).let { s -> "%d:%02d".format(s / 60, s % 60) }

/** Barra de páginas: ‹  21–40 de 60+  › */
@Composable
private fun Pager(from: Int, count: Int, total: Int, more: Boolean, hasPrev: Boolean, hasNext: Boolean, busy: Boolean, onPrev: () -> Unit, onNext: () -> Unit) {
    if (!hasPrev && !hasNext) return
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        PageBtn(Icons.Rounded.ChevronLeft, "Página anterior", hasPrev && !busy, onPrev)
        Column(Modifier.padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Página ${from / PER_PAGE + 1}", color = P.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("${from + 1}–${from + count} de $total${if (more) "+" else ""}", color = P.muted, fontSize = 12.sp)
        }
        if (busy) Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = P.rose, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp)) }
        else PageBtn(Icons.Rounded.ChevronRight, "Página siguiente", hasNext, onNext)
    }
}

@Composable
private fun PageBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(if (on) P.surface2 else P.surface2.copy(alpha = 0.35f)).clickable(enabled = on, onClick = onClick),
        contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = if (on) P.fg else P.muted.copy(alpha = 0.4f), modifier = Modifier.size(24.dp))
    }
}
