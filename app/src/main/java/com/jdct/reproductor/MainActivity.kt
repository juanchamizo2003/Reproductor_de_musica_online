package com.jdct.reproductor

import androidx.compose.animation.togetherWith
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import com.jdct.reproductor.ui.isCurrent
import com.jdct.reproductor.ui.CarScreen
import androidx.compose.runtime.DisposableEffect
import com.jdct.reproductor.ui.Screensaver
import androidx.compose.ui.input.pointer.pointerInput
import com.jdct.reproductor.ui.TipCard
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import android.Manifest
import android.app.RecoverableSecurityException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.Settings as AndroidSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.jdct.reproductor.data.BgImages
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.jdct.reproductor.data.ArtLoader
import com.jdct.reproductor.data.Backup
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.LyricsRepo
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.hasAudioPermission
import com.jdct.reproductor.data.isWhatsApp
import com.jdct.reproductor.data.withOverride
import com.jdct.reproductor.ui.BottomNav
import com.jdct.reproductor.ui.Btn
import com.jdct.reproductor.ui.Data
import com.jdct.reproductor.ui.Hint
import com.jdct.reproductor.ui.JdctTheme
import com.jdct.reproductor.ui.LibraryScreen
import com.jdct.reproductor.ui.Logo
import com.jdct.reproductor.ui.MainVM
import com.jdct.reproductor.ui.MiniPlayer
import com.jdct.reproductor.ui.P
import com.jdct.reproductor.ui.PageHost
import com.jdct.reproductor.ui.PlayerScreen
import com.jdct.reproductor.ui.SelBar
import com.jdct.reproductor.ui.SettingsScreen
import com.jdct.reproductor.ui.Sheet
import com.jdct.reproductor.ui.SheetHost
import com.jdct.reproductor.ui.TourOverlay
import com.jdct.reproductor.ui.Onboarding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val vm: MainVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // televisor: siempre acostada · tableta: también se usa acostada (en el celular sigue siempre vertical)
        if (Tv.on(this)) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else if (resources.configuration.smallestScreenWidthDp >= 600) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        handle(intent)
        setContent {
            val st by Store.settings.collectAsState()
            JdctTheme(st.theme) { AppRoot(vm) }
        }
    }

    // en pantalla: los avisos de progreso se quitan (ya se ve dentro de la app); fuera: avisa por notificación
    override fun onStart() { super.onStart(); Notify.visible = true; Notify.cancel(this, Notify.NAMES); Notify.cancel(this, Notify.LYRICS) }
    override fun onStop() { Notify.visible = false; super.onStop() }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    fun showOnLock(on: Boolean) {
        if (android.os.Build.VERSION.SDK_INT >= 27) setShowWhenLocked(on)
        else @Suppress("DEPRECATION") if (on) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
    }

    private fun handle(i: Intent?) {
        // «Abrir con Música» un archivo de letra
        if (i?.action == Intent.ACTION_VIEW && i.data != null) { vm.pendingLrcUri = i.data; i.data = null; return }
        // desde la ventana de «Compartir» (ShareActivity): «Escuchar ahora» o una playlist
        i?.getStringExtra("ytlink")?.let { url ->
            val play = i.getBooleanExtra("ytplay", false)
            i.removeExtra("ytlink"); i.removeExtra("ytplay")
            vm.dlStack.clear(); vm.handleOpen("download"); vm.sharedPlay = play; vm.sharedLink = url
            return
        }
        if (i?.getBooleanExtra("lock", false) == true) { i.removeExtra("lock"); showOnLock(true); vm.saverLock = true; return }
        val what = i?.getStringExtra("open") ?: return
        i.removeExtra("open")
        vm.handleOpen(what)
    }
}

@Composable
private fun AppRoot(vm: MainVM) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(hasAudioPermission(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasAudioPermission(ctx) }
    // en pantallas anchas (tableta, acostada) el contenido va centrado con un ancho cómodo
    Box(Modifier.fillMaxSize().background(P.bg), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.fillMaxSize().widthIn(max = 760.dp)) {
            if (!granted) PermissionScreen { granted = hasAudioPermission(ctx) } else MainContent(vm)
        }
    }
}

@Composable
private fun PermissionScreen(onResult: () -> Unit) {
    val ctx = LocalContext.current
    val perms = remember {
        buildList {
            if (Build.VERSION.SDK_INT >= 33) { add(Manifest.permission.READ_MEDIA_AUDIO); add(Manifest.permission.POST_NOTIFICATIONS) }
            else add(Manifest.permission.READ_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT <= 28) add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }.toTypedArray()
    }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { asked = true; onResult() }
    LaunchedEffect(Unit) { launcher.launch(perms) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Logo(96.dp)
        Text("Bienvenido a Música", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 24.dp))
        Hint(
            "Para encontrar tu música, la app necesita permiso para leer los audios del teléfono. " +
                "También pide mostrar notificaciones, para que tengas los controles en la barra y en la pantalla de bloqueo.",
            Modifier.padding(top = 12.dp),
        )
        Box(Modifier.padding(top = 28.dp)) {
            Btn(if (asked) "Abrir ajustes del teléfono" else "Dar permiso", "pri", modifier = Modifier.fillMaxWidth()) {
                if (!asked) launcher.launch(perms)
                else ctx.startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }
        }
        Hint("Solo se leen tus audios. Nada sale del teléfono.", Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun MainContent(vm: MainVM) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val songs by Library.songs.collectAsState()
    val st by Store.settings.collectAsState()
    val favs by Store.favorites.collectAsState()
    val hidden by Store.hidden.collectAsState()
    val allowed by Store.allowed.collectAsState()
    val playlists by Store.playlists.collectAsState()
    val overrides by Store.overrides.collectAsState()
    val recent by Store.recent.collectAsState()
    // al guardar una letra se pueden recuperar palabras del nombre («Pao» → «Paño»)
    val lyrV by com.jdct.reproductor.data.LyricsRepo.version.collectAsState()
    val online by com.jdct.reproductor.data.Online.songs.collectAsState()
    val plays by Store.plays.collectAsState()
    val olib by Store.olib.collectAsState()

    com.jdct.reproductor.data.NameClean.knownArtists = remember(songs) { com.jdct.reproductor.data.NameClean.knownFrom(songs) }
    val data = remember(songs, st, favs, hidden, allowed, playlists, overrides, recent, lyrV, online, plays, olib) {
        val all = songs.map { it.withOverride(overrides[it.id]) }
        val visible = all.filter { it.id !in hidden }
        // Los audios de WhatsApp tienen su propia pantalla; no se mezclan con "Ocultos por filtros"
        val waHidden: (com.jdct.reproductor.data.Song) -> Boolean = { st.hideWhatsApp && isWhatsApp(it) && it.id !in allowed }
        Data(
            all = all,
            lib = visible.filter { Library.inLibrary(it, st, allowed) },
            filtered = visible.filter { !waHidden(it) && !Library.passes(it, st, allowed) },
            byId = all.associateBy { it.id } + online.mapValues { it.value.withOverride(overrides[it.key]) },
            online = online, plays = plays, olib = olib,
            st = st, favs = favs, hidden = hidden, allowed = allowed, playlists = playlists, recent = recent,
            whatsapp = all.filter { isWhatsApp(it) }.sortedByDescending { it.dateAddedSec },
        )
    }

    // tus gustos también miran lo que tienes guardado (del teléfono y en línea): se cuenta de nuevo cuando cambia la biblioteca
    LaunchedEffect(data.lib, data.olib) {
        delay(2500)
        val items = (data.lib + vm.savedOnline(data)).map { it.title to it.artist }
        withContext(Dispatchers.Default) { com.jdct.reproductor.data.Taste.setLibrary(items) }
    }
    LaunchedEffect(Unit) {
        if (!Library.loaded.value) Library.scan(ctx)
        // La primera vez: bienvenida, elegir estilo y recorrido guiado
        if (!Store.settings.value.onboarded && vm.tourStep < 0) vm.onbStep = 0
    }
    // Que la música no se corte: Android no deja activarlo solo, así que mientras no esté permitido,
    // cada vez que se abre la app sale la ventana del sistema (un toque en «Permitir»). No interrumpe un tutorial.
    var battShown by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val tourOn = vm.tourStep >= 0 || vm.onbStep >= 0 || vm.guiding
    // al volver de la ventana: si sigue sin permiso, cuenta como rechazo (a la 3.ª ya no sale sola; queda en Ajustes)
    val battLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (ctx.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(ctx.packageName) != true)
            Store.updateSettings { it.copy(battDenied = it.battDenied + 1) }
    }
    LaunchedEffect(st.onboarded, tourOn) {
        // en el televisor no hay ahorro de batería que pedir (está siempre enchufado)
        if (!st.onboarded || tourOn || battShown || Store.settings.value.battDenied >= 3 || Tv.on(ctx)) return@LaunchedEffect
        delay(1500)
        val pm = ctx.getSystemService(PowerManager::class.java)
        if (pm?.isIgnoringBatteryOptimizations(ctx.packageName) != true) {
            battShown = true
            Store.updateSettings { it.copy(batteryAsked = true) }
            runCatching {
                battLauncher.launch(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:${ctx.packageName}")))
            }.onFailure { if (vm.sheet == null) vm.sheet = Sheet.Battery }
        }
    }

    // ---------- ventanas del sistema ----------
    var pendingDelete by remember { mutableStateOf<List<Long>?>(null) }
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val ids = pendingDelete ?: return@rememberLauncherForActivityResult
        pendingDelete = null
        if (r.resultCode == android.app.Activity.RESULT_OK) {
            if (Build.VERSION.SDK_INT == 29) ids.forEach { id -> data.byId[id]?.let { runCatching { ctx.contentResolver.delete(it.uri, null, null) } } }
            vm.onDeleted(ids)
        } else vm.toast("No se eliminó ningún archivo")
    }
    LaunchedEffect(vm.deleteRequest) {
        val ids = vm.deleteRequest ?: return@LaunchedEffect
        vm.deleteRequest = null
        val uris = ids.mapNotNull { data.byId[it]?.uri }
        if (Build.VERSION.SDK_INT >= 30) {
            pendingDelete = ids
            val pi = MediaStore.createDeleteRequest(ctx.contentResolver, uris)
            deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        } else {
            try {
                withContext(Dispatchers.IO) { uris.forEach { ctx.contentResolver.delete(it, null, null) } }
                vm.onDeleted(ids)
            } catch (e: SecurityException) {
                if (Build.VERSION.SDK_INT >= 29 && e is RecoverableSecurityException) {
                    pendingDelete = ids
                    deleteLauncher.launch(IntentSenderRequest.Builder(e.userAction.actionIntent.intentSender).build())
                } else vm.toast("Android no permitió borrar el archivo")
            }
        }
    }

    var coverFor by remember { mutableStateOf<Long?>(null) }
    val coverLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = coverFor ?: return@rememberLauncherForActivityResult
        coverFor = null
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { ArtLoader.saveCustomCover(ctx, id, uri) }
            vm.toast(if (ok) "Portada actualizada" else "No se pudo leer esa imagen")
        }
    }
    LaunchedEffect(vm.coverRequest) {
        val id = vm.coverRequest ?: return@LaunchedEffect
        vm.coverRequest = null
        coverFor = id
        coverLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    var lrcFor by remember { mutableStateOf<Long?>(null) }
    val lrcLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = lrcFor ?: return@rememberLauncherForActivityResult
        lrcFor = null
        if (uri != null) scope.launch {
            val raw = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull() }
            val l = raw?.let { LyricsRepo.parse(it) }
            if (l == null) vm.toast("Ese archivo no tiene letra")
            else if (vm.pages.lastOrNull() == "lyr") { vm.openLyrEditor(id, if (l.synced) "sync" else "text", raw); vm.toast("Letra cargada: revísala y toca «Guardar letra»") }
            else { LyricsRepo.save(id, raw); vm.lyrMode = true; vm.toast(if (l.synced) "Letra sincronizada agregada" else "Letra agregada") }
        }
    }
    LaunchedEffect(vm.lrcFileRequest) {
        val id = vm.lrcFileRequest ?: return@LaunchedEffect
        vm.lrcFileRequest = null
        lrcFor = id
        lrcLauncher.launch(arrayOf("*/*"))
    }

    // ---------- fondo propio (general o de una canción) ----------
    var bgFor by remember { mutableStateOf<Long?>(null) }
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = bgFor ?: return@rememberLauncherForActivityResult
        bgFor = null
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { BgImages.save(ctx, if (id == 0L) null else id, uri) }
            if (!ok) vm.toast("No se pudo leer esa imagen")
            else if (id == 0L) Store.updateSettings { it.copy(pfx = it.pfx.copy(bgKind = "image", bgVer = it.pfx.bgVer + 1)) }
            else { vm.bgVersion++; vm.toast("Fondo puesto solo para esta canción") }
        }
    }
    LaunchedEffect(vm.bgRequest) {
        val id = vm.bgRequest ?: return@LaunchedEffect
        vm.bgRequest = null
        bgFor = id
        bgLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // ---------- recibir letras: escanear QR o abrir archivo ----------
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { r -> vm.onScanned(r.contents, data.lib) }
    LaunchedEffect(vm.scanRequest) {
        if (!vm.scanRequest) return@LaunchedEffect
        vm.scanRequest = false
        val part = if (vm.scanTotal > 1) " (código ${vm.scanParts.size + 1} de ${vm.scanTotal})" else ""
        scanLauncher.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Apunta al código QR de la letra$part").setBeepEnabled(false).setOrientationLocked(false))
    }
    val recvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) vm.pendingLrcUri = uri }
    LaunchedEffect(vm.lrcRecvRequest) {
        if (!vm.lrcRecvRequest) return@LaunchedEffect
        vm.lrcRecvRequest = false
        recvLauncher.launch(arrayOf("*/*"))
    }
    LaunchedEffect(vm.pendingLrcUri, data.lib.size) {
        val uri = vm.pendingLrcUri ?: return@LaunchedEffect
        if (data.lib.isEmpty()) return@LaunchedEffect
        vm.pendingLrcUri = null
        val (raw, name) = withContext(Dispatchers.IO) {
            val txt = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().take(400_000).toByteArray().decodeToString() } }.getOrNull()
            val nm = runCatching { ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } }.getOrNull()
            txt to (nm ?: uri.lastPathSegment ?: "letra.lrc")
        }
        if (raw == null) vm.toast("No se pudo abrir ese archivo") else vm.receiveLyrics(raw, name, data.lib)
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { Backup.export(ctx, uri) } }
                .onSuccess { vm.toast("Copia guardada: $it") }
                .onFailure { vm.toast("No se pudo crear la copia") }
        }
    }
    LaunchedEffect(vm.exportRequest) {
        if (!vm.exportRequest) return@LaunchedEffect
        vm.exportRequest = false
        exportLauncher.launch("copia-jdct-" + SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(Date()) + ".jdct")
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { withContext(Dispatchers.IO) { Backup.import(ctx, uri) } }
                .onSuccess { vm.toast("Copia restaurada: $it") }
                .onFailure { vm.toast(it.message ?: "No se pudo restaurar la copia") }
        }
    }
    LaunchedEffect(vm.importRequest) {
        if (!vm.importRequest) return@LaunchedEffect
        vm.importRequest = false
        importLauncher.launch(arrayOf("*/*"))
    }
    // tus gustos: historial de YouTube (Google Takeout) o de Spotify
    val tasteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            vm.toast("Leyendo tu historial…")
            runCatching { withContext(Dispatchers.IO) { com.jdct.reproductor.data.Taste.importHistory(ctx, uri) } }
                .onSuccess { vm.toast("Listo: aprendí de $it reproducciones. Mira «Para ti» en Descargar") }
                .onFailure { vm.toast(it.message ?: "No se pudo leer ese archivo") }
        }
    }
    LaunchedEffect(vm.tasteRequest) {
        if (!vm.tasteRequest) return@LaunchedEffect
        vm.tasteRequest = false
        tasteLauncher.launch(arrayOf("*/*"))
    }

    // ---------- diseño según la hora ----------
    LaunchedEffect(st.autoTime, st.autoDay, st.autoNight) {
        if (!st.autoTime) return@LaunchedEffect
        // solo cambia cuando pasa de día a noche (o al activarlo): si cambias algo a mano, se respeta
        var lastDay: Boolean? = null
        while (true) {
            val s0 = Store.settings.value
            val day = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) in 7..18
            if (day != lastDay && vm.pages.lastOrNull() != "pfx") {
                lastDay = day
                val dz = s0.designs.firstOrNull { it.id == (if (day) s0.autoDay else s0.autoNight) }
                if (dz != null && !dz.isCurrent(s0.pfx, s0.playerStyle)) vm.useDesign(dz)
            }
            delay(60_000)
        }
    }

    // ---------- reproductor encima de la pantalla de bloqueo ----------
    val mact = LocalContext.current as? MainActivity
    LaunchedEffect(st.lockPlayer, vm.isPlaying, vm.saverLock) { mact?.showOnLock(st.lockPlayer && (vm.isPlaying || vm.saverLock)) }
    DisposableEffect(Unit) {
        val c = mact ?: return@DisposableEffect onDispose { }
        val r = object : android.content.BroadcastReceiver() {
            override fun onReceive(cx: android.content.Context, i: Intent) {
                when (i.action) {
                    Intent.ACTION_SCREEN_OFF -> if (Store.settings.value.lockPlayer && vm.isPlaying) vm.saverLock = true
                    Intent.ACTION_USER_PRESENT -> vm.saverLock = false
                }
            }
        }
        androidx.core.content.ContextCompat.registerReceiver(c, r, android.content.IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_USER_PRESENT) },
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { runCatching { c.unregisterReceiver(r) } }
    }

    // ---------- pantalla encendida y protector de pantalla ----------
    val act = LocalContext.current as? android.app.Activity
    val awake = (st.keepAwake && vm.playerOpen) || vm.carMode
    LaunchedEffect(awake) {
        val w = act?.window ?: return@LaunchedEffect
        if (awake) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    LaunchedEffect(awake, st.saver) {
        vm.lastTouch = System.currentTimeMillis()
        if (!awake || !st.saver) { vm.saver = false; return@LaunchedEffect }
        while (true) {
            delay(1000)
            val calm = !vm.carMode && vm.isPlaying && vm.tourStep < 0 && vm.onbStep < 0 && vm.sheet == null && vm.pages.isEmpty() && !vm.lyrMode
            if (!vm.saver && calm && System.currentTimeMillis() - vm.lastTouch > 25_000) vm.saver = true
            if (vm.saver && !vm.isPlaying) vm.saver = false
        }
    }
    LaunchedEffect(vm.saver) {
        // a pantalla completa: se ocultan las barras del sistema mientras está el protector
        val w = act?.window ?: return@LaunchedEffect
        val c = androidx.core.view.WindowCompat.getInsetsController(w, w.decorView)
        if (vm.saver) { c.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE; c.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars()) }
        else c.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
    }

    // ---------- interfaz ----------
    Box(Modifier.fillMaxSize().pointerInput(Unit) {
        // cualquier toque cuenta como actividad (para el protector de pantalla); no se consume
        awaitPointerEventScope { while (true) { awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial); vm.lastTouch = System.currentTimeMillis() } }
    }) {
        // televisor: el reproductor y las páginas toman el foco al abrirse y no lo dejan salir (ver tvKeepFocus)
        val tvMode = remember { Tv.on(ctx) }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).statusBarsPadding()) {
                // Biblioteca y Ajustes: se desliza y se desvanece (sin saltos)
                androidx.compose.animation.AnimatedContent(vm.screen, transitionSpec = {
                    val order = listOf("library", "download", "settings")
                    val dir = if (order.indexOf(targetState) > order.indexOf(initialState)) 1 else -1
                    (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240, 60)) +
                        androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(300)) { dir * it / 8 }) togetherWith
                        (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)) +
                            androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(300)) { -dir * it / 8 })
                }, label = "pantalla") { sc ->
                    when (sc) {
                        "library" -> LibraryScreen(vm, data)
                        "download" -> com.jdct.reproductor.ui.DownloadScreen(vm, data)
                        else -> SettingsScreen(vm, data)
                    }
                }
            }
            if (vm.selLists.isNotEmpty() && vm.screen == "library") com.jdct.reproductor.ui.ListSelBar(vm, data)
            else if (vm.selMode && (vm.screen == "library" || (vm.screen == "download" && vm.selScope != null))) SelBar(vm, data) else MiniPlayer(vm, data)
            BottomNav(vm)
        }
        AnimatedVisibility(vm.playerOpen, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            // con una página encima (Cola, Ecualizador…) el foco tiene que poder irse a ella
            Box(if (tvMode) Modifier.tvKeepFocus { vm.pages.isEmpty() } else Modifier) { PlayerScreen(vm, data) }
        }
        // páginas (Filtros, Cola, Personalizar...): entran desde la derecha y al volver salen hacia la derecha
        val prevDepth = remember { mutableIntStateOf(0) }
        val forward = vm.pages.size >= prevDepth.intValue
        SideEffect { prevDepth.intValue = vm.pages.size }
        androidx.compose.animation.AnimatedContent(vm.pages.lastOrNull(), transitionSpec = {
            val t = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            val f = androidx.compose.animation.core.tween<Float>(220)
            when {
                initialState == null -> (androidx.compose.animation.slideInHorizontally(t) { it } + androidx.compose.animation.fadeIn(f)) togetherWith androidx.compose.animation.ExitTransition.None
                targetState == null -> androidx.compose.animation.EnterTransition.None togetherWith (androidx.compose.animation.slideOutHorizontally(t) { it } + androidx.compose.animation.fadeOut(f))
                forward -> (androidx.compose.animation.slideInHorizontally(t) { it / 3 } + androidx.compose.animation.fadeIn(f)) togetherWith (androidx.compose.animation.slideOutHorizontally(t) { -it / 8 } + androidx.compose.animation.fadeOut(f))
                else -> (androidx.compose.animation.slideInHorizontally(t) { -it / 8 } + androidx.compose.animation.fadeIn(f)) togetherWith (androidx.compose.animation.slideOutHorizontally(t) { it / 3 } + androidx.compose.animation.fadeOut(f))
            }.apply { targetContentZIndex = if (forward || initialState == null) 1f else 0f }
        }, label = "paginas") { pk ->
            if (pk != null) {
                if (tvMode) {
                    // televisor: al abrir una página el foco entra a ella (si no, se quedaba en la pantalla de atrás)
                    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
                    LaunchedEffect(pk) { delay(350); runCatching { fr.requestFocus() } }
                    Box(Modifier.focusRequester(fr).tvKeepFocus()) { PageHost(vm, data, pk) }
                } else PageHost(vm, data, pk)
            }
        }
        // Avisos arriba y breves; fondo casi sólido para que no se mezclen con el título de abajo
        SnackbarHost(vm.snack, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp, start = 16.dp, end = 16.dp)) {
            // tarjeta compacta (no una píldora gigante): esquinas suaves, letra chica, el botón a la derecha
            val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
            Row(
                Modifier.widthIn(max = 460.dp).shadow(6.dp, shape).clip(shape).background(androidx.compose.ui.graphics.Color(0xF2202020))
                    .padding(start = 14.dp, end = if (it.visuals.actionLabel != null) 4.dp else 14.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(it.visuals.message, color = androidx.compose.ui.graphics.Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp,
                    maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                it.visuals.actionLabel?.let { a ->
                    Text(a, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                        modifier = Modifier.padding(start = 8.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).clickable { it.performAction() }.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }
        vm.tip?.let { if (vm.tourStep < 0) TipCard(vm, it) }
        TourOverlay(vm, data)
        if (vm.onbStep >= 0) {
            if (tvMode) {
                // televisor: la bienvenida toma el foco del control remoto (si no, quedaba en la pantalla de atrás)
                val fr = remember { androidx.compose.ui.focus.FocusRequester() }
                LaunchedEffect(vm.onbStep) { delay(350); runCatching { fr.requestFocus() } }
                Box(Modifier.fillMaxSize().focusRequester(fr).tvKeepFocus()) { Onboarding(vm, data) }
            } else Onboarding(vm, data)
        }
        if (vm.carMode) CarScreen(vm, data)
        if (vm.saver || vm.saverLock) Screensaver(vm, data)
    }
    vm.sheet?.let { SheetHost(vm, data, it) }
    BackHandler(enabled = vm.canGoBack()) { vm.back() }
}
