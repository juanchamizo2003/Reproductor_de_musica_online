package com.jdct.reproductor.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.Extras
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.LyricShare
import com.jdct.reproductor.data.Store
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

// ================= búsqueda por voz =================

/** Devuelve una función que abre el dictado de Android; lo que digas llega a [onText] */
@Composable
fun rememberVoice(vm: MainVM, onText: (String) -> Unit): () -> Unit {
    val l = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf { it.isNotBlank() }?.let(onText)
    }
    return {
        runCatching {
            l.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Di una canción o un artista"))
        }.onFailure { vm.toast("Tu teléfono no tiene dictado por voz") }
    }
}

// ================= compartir una canción (enlace y código QR) =================

@Composable
fun SongShareSheet(vm: MainVM, d: Data, id: Long) {
    val ctx = LocalContext.current
    val s = d.byId[id] ?: return
    val link = remember(id) { vm.songLink(id) } ?: return
    val bmp = remember(link) { LyricShare.qrBitmap(link).asImageBitmap() }
    SheetTitle("Compartir «${s.title}»")
    Hint("Con la cámara de cualquier celular se abre en YouTube Music. Con Música: Ajustes › Recibir letra › Escanear, y suena al instante.", Modifier.padding(bottom = 10.dp))
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Image(bmp, "Código QR de la canción", Modifier.fillMaxWidth(0.7f).aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp))
    }
    BtnRow {
        Btn("Listo", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Enviar enlace", "pri", modifier = Modifier.weight(1f)) {
            val who = s.artist.takeIf { it != "Artista desconocido" }?.let { " de $it" }.orEmpty()
            val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Escucha «${s.title}»$who: $link")
            runCatching { ctx.startActivity(Intent.createChooser(i, "Enviar canción")) }
            vm.sheet = null
        }
    }
}

// ================= despertador =================

@Composable
fun AlarmSheet(vm: MainVM) {
    val ctx = LocalContext.current
    var h by remember { mutableIntStateOf(Extras.alarmH) }
    var m by remember { mutableIntStateOf(Extras.alarmM) }
    SheetTitle("Despertador con música")
    Hint("Suena lo último que escuchabas (o tus favoritas). Empieza bajito y sube poco a poco en un minuto. Se repite todos los días.", Modifier.padding(bottom = 14.dp))
    @Composable fun Stepper(label: String, value: String, minus: () -> Unit, plus: () -> Unit) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = P.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(P.surface2).clickable(onClick = minus), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Remove, "Menos", tint = P.fg) }
                Text(value, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, textAlign = TextAlign.Center, modifier = Modifier.width(76.dp))
                Box(Modifier.size(44.dp).clip(CircleShape).background(P.surface2).clickable(onClick = plus), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, "Más", tint = P.fg) }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        Stepper("Hora", (if (h % 12 == 0) 12 else h % 12).toString(), { h = (h + 23) % 24 }, { h = (h + 1) % 24 })
        Stepper("Minutos", "%02d".format(m), { m = (m + 55) % 60 }, { m = (m + 5) % 60 })
    }
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center) {
        TabChip("a. m.", h < 12) { if (h >= 12) h -= 12 }
        Box(Modifier.width(8.dp))
        TabChip("p. m.", h >= 12) { if (h < 12) h += 12 }
    }
    BtnRow {
        Btn(if (Extras.alarmOn) "Apagar" else "Cancelar", "sec", modifier = Modifier.weight(1f)) {
            if (Extras.alarmOn) { Extras.setAlarm(ctx, false); vm.toast("Despertador apagado") }
            vm.sheet = null
        }
        Btn("Guardar", "pri", modifier = Modifier.weight(1f)) {
            Extras.setAlarm(ctx, true, h, m)
            val mins = ((Extras.nextAlarm() - System.currentTimeMillis()) / 60_000).toInt()
            vm.sheet = null
            vm.toast("Sonará a las ${Extras.alarmLabel()} (en ${mins / 60} h ${mins % 60} min)")
        }
    }
}

// ================= tu año en música =================

@Composable
fun YearSheet(vm: MainVM, d: Data) {
    val ctx = LocalContext.current
    val y = remember(d.plays) { Extras.year(d.plays) }
    SheetTitle("Tu ${y.year} en música")
    if (y.plays == 0) { Hint("Aún no hay nada: escucha música y aquí verás tus canciones y artistas del año."); return }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        @Composable fun Stat(n: String, t: String, mod: Modifier) = Column(mod.clip(RoundedCornerShape(14.dp)).background(P.surface2).padding(12.dp)) {
            Text(n, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
            Text(t, color = P.muted, fontSize = 12.sp)
        }
        Stat(y.plays.toString(), "veces que sonó algo", Modifier.weight(1f))
        Stat(if (y.minutes >= 120) "${y.minutes / 60} h" else "${y.minutes} min", "escuchando", Modifier.weight(1f))
    }
    Text("Tus canciones", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 16.dp, bottom = 6.dp))
    y.songs.forEachIndexed { i, (s, n) ->
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { vm.sheet = null; vm.playIds(y.songs.map { it.first.id }, s.id) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.width(22.dp))
            Cover(s, Modifier.size(40.dp), radius = 8.dp, px = 96)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(s.title, color = P.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(s.artist, color = P.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("$n", color = P.muted, fontSize = 12.sp)
        }
    }
    if (y.artists.isNotEmpty()) {
        Text("Tus artistas", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
        Text(y.artists.mapIndexed { i, (a, _) -> "${i + 1}. $a" }.joinToString("\n"), color = P.fg, fontSize = 14.sp, lineHeight = 22.sp)
    }
    BtnRow {
        Btn("Cerrar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
        Btn("Compartir imagen", "pri", modifier = Modifier.weight(1f)) { shareYear(ctx, y) }
    }
}

/** Una imagen vertical (para estados e historias) con el resumen del año */
private fun shareYear(ctx: android.content.Context, y: Extras.Year) {
    runCatching {
        val w = 1080; val h = 1920
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        c.drawColor(0xFF121212.toInt())
        val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        fun p(size: Float, color: Int, tf: Typeface = Typeface.DEFAULT) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = tf }
        fun fit(t: String, pt: Paint, max: Float): String { var s = t; while (pt.measureText(s) > max && s.length > 3) s = s.dropLast(2) + "…"; return s }
        val white = 0xFFFFFFFF.toInt(); val grey = 0xFFA0A0A0.toInt()
        var yy = 220f
        c.drawText("Mi ${y.year}", 90f, yy, p(110f, white, bold)); yy += 90
        c.drawText("en música", 90f, yy, p(70f, grey, bold)); yy += 150
        val hours = if (y.minutes >= 120) "${y.minutes / 60} horas" else "${y.minutes} minutos"
        c.drawText("${y.plays} canciones escuchadas · $hours", 90f, yy, p(44f, white)); yy += 140
        c.drawText("Mis canciones", 90f, yy, p(54f, white, bold)); yy += 80
        val pt = p(46f, white); val ps = p(36f, grey)
        y.songs.forEachIndexed { i, (s, _) ->
            c.drawText("${i + 1}", 90f, yy, p(46f, grey, bold))
            c.drawText(fit(s.title, pt, 820f), 160f, yy, pt); yy += 50
            c.drawText(fit(s.artist, ps, 820f), 160f, yy, ps); yy += 80
        }
        if (y.artists.isNotEmpty()) {
            yy += 40
            c.drawText("Mis artistas", 90f, yy, p(54f, white, bold)); yy += 80
            y.artists.forEachIndexed { i, (a, _) -> c.drawText("${i + 1}   " + fit(a, pt, 820f), 90f, yy, pt); yy += 66 }
        }
        c.drawText("Música · JDCT", 90f, h - 110f, p(38f, grey, bold))
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "mi-anio-${y.year}.png")
        FileOutputStream(f).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, "Compartir mi año en música"))
    }.onFailure { Extras.log("Imagen del año", it) }
}

// ================= actualizaciones =================

@Composable
fun UpdateSheet(vm: MainVM) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(Extras.update == null) }
    LaunchedEffect(Unit) { if (Extras.update == null) { Extras.checkUpdate(ctx, force = true); checking = false } }
    var dlId by remember { mutableStateOf<Long?>(null) }
    var prog by remember { mutableIntStateOf(0) }
    LaunchedEffect(dlId) {
        val id = dlId ?: return@LaunchedEffect
        while (true) {
            prog = Extras.downloadProgress(ctx, id)
            if (prog == 100) { Extras.install(ctx, id); break }
            if (prog < 0) { vm.toast("No se pudo bajar. Revisa tu internet"); break }
            kotlinx.coroutines.delay(600)
        }
    }
    val u = Extras.update
    val mine = appVersion(ctx)
    SheetTitle("Actualizaciones")
    when {
        checking -> Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(color = P.fg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Hint("Buscando una versión nueva…", Modifier.padding(start = 10.dp))
        }
        u == null && Extras.checkFailed -> {
            Hint("No se pudo revisar ahora. Revisa tu internet y vuelve a intentar en un rato. Tienes la $mine.")
            BtnRow {
                Btn("Cerrar", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
                Btn("Reintentar", "pri", modifier = Modifier.weight(1f)) {
                    checking = true
                    scope.launch { Extras.checkUpdate(ctx, force = true); checking = false }
                }
            }
        }
        u == null -> {
            Hint("Tienes la versión más nueva ($mine).")
            Btn("Listo", "pri", modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) { vm.sheet = null }
        }
        else -> {
            Text("Versión ${u.version}", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
            Hint("Tienes la $mine. Se instala encima: no se borra nada (favoritas, listas, letras ni ajustes).", Modifier.padding(top = 4.dp, bottom = 8.dp))
            if (u.notes.isNotBlank()) Text(u.notes.lines().filter { it.isNotBlank() }.take(12).joinToString("\n") { it.trim().removePrefix("- ").removePrefix("* ").let { l -> "· $l" } },
                color = P.fg, fontSize = 13.5.sp, lineHeight = 19.sp)
            if (dlId != null && prog in 0..99) {
                LinearProgressIndicator(progress = { prog / 100f }, color = P.fg, trackColor = P.surface2, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
                Hint("Bajando… $prog %", Modifier.padding(top = 6.dp))
            }
            BtnRow {
                Btn("Después", "sec", modifier = Modifier.weight(1f)) { vm.sheet = null }
                Btn(if (prog == 100) "Instalar" else "Actualizar", "pri", modifier = Modifier.weight(1f)) {
                    val id = dlId
                    if (prog == 100 && id != null) { Extras.install(ctx, id); return@Btn }
                    if (id != null) return@Btn
                    val n = Extras.downloadUpdate(ctx, u)
                    if (n == null) runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(u.page))) } else { prog = 0; dlId = n }
                }
            }
        }
    }
}

/** Se abre sola la primera vez que se usa la app después de actualizar */
@Composable
fun WhatsNewSheet(vm: MainVM, version: String) {
    val notes = Extras.WHATS_NEW[version].orEmpty()
    SheetTitle("Música se actualizó a la $version")
    Hint(if (notes.isEmpty()) "La actualización se instaló bien. Tus favoritas, listas y ajustes siguen igual."
        else "Se instaló bien y no se borró nada. Esto es lo nuevo:", Modifier.padding(bottom = 8.dp))
    notes.forEach { Text("· $it", color = P.fg, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(vertical = 3.dp)) }
    Btn("Entendido", "pri", modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { vm.sheet = null }
}

// ================= tus géneros =================

/** Elegir los géneros en los que se enfoca el algoritmo (se pueden elegir varios; el orden es el de los toques) */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun GenrePickSheet(vm: MainVM) {
    val T = com.jdct.reproductor.data.Taste
    val pick = remember { androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(T.chosenGenres()) } }
    SheetTitle("Tus géneros")
    Hint("Elige los que te gustan. «Para ti» reparte sus mezclas entre ellos y cada uno tiene su propia mezcla. " +
        "Lo que escuchas completo, tus favoritas y «No me gusta» siguen afinando el algoritmo.", Modifier.padding(bottom = 12.dp))
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        com.jdct.reproductor.data.Genres.ALL.forEach { g ->
            val on = g.id in pick
            TabChip(if (on) "✓ ${g.name}" else g.name, on) { if (on) pick.remove(g.id) else pick.add(g.id) }
        }
    }
    // lo que la app aprendió solita (aunque no lo hayas elegido)
    val learned = remember { T.genreRanking().filter { it !in T.chosenGenres() }.take(3) }
    if (learned.isNotEmpty()) Hint("Por lo que escuchas también te gusta: " + learned.joinToString(", ") { com.jdct.reproductor.data.Genres.name(it) },
        Modifier.padding(top = 12.dp))
    Btn(if (pick.isEmpty()) "Listo" else "Guardar (${pick.size})", "pri", modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
        T.setGenres(pick.toList()); vm.sheet = null
        vm.toast(if (pick.isEmpty()) "Sin géneros: el algoritmo sigue solo con lo que escuchas" else "Listo: «Para ti» se enfoca en tus géneros")
    }
}

/** En «Para ti»: una mezcla por cada uno de tus géneros (o la invitación a elegirlos) */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun GenresRow(vm: MainVM) {
    val T = com.jdct.reproductor.data.Taste
    val tv by T.version.collectAsState()
    val order = remember(tv) { T.genreRanking() }
    Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tus géneros", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(if (order.isEmpty()) "Dile al algoritmo qué te gusta" else "Una mezcla de cada uno, con tus gustos",
                    color = P.muted, fontSize = 12.5.sp)
            }
            Text(if (order.isEmpty()) "Elegir" else "Cambiar", color = P.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(P.surface2).clickable { vm.sheet = Sheet.GenrePick }.padding(horizontal = 12.dp, vertical = 7.dp))
        }
        if (order.isEmpty()) {
            // sin géneros: una tarjeta grande para que se note
            Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).background(P.surface2).clickable { vm.sheet = Sheet.GenrePick }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Reguetón, salsa, vallenato, rock… Elige los tuyos y las mezclas se ajustan desde hoy", color = P.fg, fontSize = 14.sp, modifier = Modifier.weight(1f))
            }
        } else androidx.compose.foundation.layout.FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            order.forEach { id ->
                val n = com.jdct.reproductor.data.Genres.name(id)
                TabChip(if (vm.forYouBusy == "g:$id") "$n…" else n, false) { vm.genreMix(id) }
            }
        }
    }
}

// ================= historial por día =================

@Composable
fun HistoryPage(vm: MainVM, d: Data) {
    val days = remember(Extras.history) { Extras.historyByDay() }
    if (days.isEmpty()) { Empty("Aún no hay historial", "Aquí verás día por día lo que escuchaste."); return }
    val fmt = remember { java.text.SimpleDateFormat("h:mm a", java.util.Locale("es")) }
    var confirm by remember { mutableStateOf(false) }
    days.take(60).forEach { (day, l) ->
        Text("$day · ${plural(l.size, "canción", "canciones")}", color = P.muted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(P.surface).padding(horizontal = 6.dp, vertical = 4.dp)) {
            val ids = l.map { it.first }.distinct().filter { d.byId[it] != null }
            l.forEach { (id, at) ->
                val s = d.byId[id] ?: return@forEach
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.playIds(ids, id) }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Cover(s, Modifier.size(42.dp), radius = 9.dp, px = 96)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(s.title, color = P.fg, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.artist, color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(fmt.format(java.util.Date(at)), color = P.muted, fontSize = 12.sp)
                }
            }
        }
    }
    Text(if (confirm) "Toca otra vez para borrar todo el historial" else "Borrar historial", color = if (confirm) P.danger else P.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 18.dp).clip(RoundedCornerShape(8.dp)).clickable {
            if (confirm) { Extras.clearHistory(); vm.toast("Historial borrado") } else confirm = true
        }.padding(8.dp))
}

// ================= momentos (en Descargar) =================

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun Moments(vm: MainVM) {
    Column(Modifier.fillMaxWidth().padding(top = 22.dp)) {
        Text("Para cada momento", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("Mezclas listas para escuchar en línea", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(bottom = 10.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("new" to "Novedades de tus artistas", "discover" to "Descubrir", "gym" to "Para entrenar", "sleep" to "Para dormir").forEach { (k, t) ->
                TabChip(if (vm.forYouBusy == k) "$t…" else t, false) { vm.moodMix(k) }
            }
        }
    }
}

/** Fila con el avance al importar una lista de Spotify */
@Composable
fun ImportBar(vm: MainVM) {
    val t = vm.importBusy ?: return
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(P.surface2).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(color = P.fg, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
        Text(t, color = P.fg, fontSize = 13.5.sp, modifier = Modifier.padding(start = 10.dp))
    }
}

/** Cuántas en línea guardadas ya se pueden escuchar sin internet */
fun offlineReady(ctx: android.content.Context): Pair<Int, Int> {
    val on = com.jdct.reproductor.data.Online::isOnline
    val ids = (Store.favorites.value.filter(on) + Store.olib.value + Store.playlists.value.flatMap { it.songs }.filter(on)).distinct()
    val ok = ids.count { id -> Library.byId(id)?.uri?.let { com.jdct.reproductor.playback.OnlineSource.isComplete(ctx, it) } == true }
    return ok to ids.size
}

/** Reproducir en el televisor: buscar el TV box en el Wi-Fi, mandarle la que suena y manejarlo desde aquí */
@Composable
fun CastSheet(vm: MainVM) {
    val t = vm.castTarget
    if (t == null) {
        androidx.compose.runtime.DisposableEffect(Unit) { vm.castSearch(true); onDispose { vm.castSearch(false) } }
        SheetTitle("Reproducir en el televisor")
        Hint("Abre Música en el televisor. El celular y el televisor tienen que estar en el mismo Wi-Fi.")
        Column(Modifier.padding(top = 14.dp)) {
            if (vm.castDevices.isEmpty()) Row(Modifier.padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = P.rose, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                Text("Buscando televisores…", color = P.fg, fontSize = 15.sp, modifier = Modifier.padding(start = 12.dp))
            }
            vm.castDevices.forEach { d ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(P.surface2).clickable(enabled = !vm.castBusy) { vm.castTo(d) }
                    .padding(14.dp).padding(bottom = 0.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(androidx.compose.material.icons.Icons.Rounded.Tv, null, tint = P.fg, modifier = Modifier.size(26.dp))
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(d.name, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (vm.castBusy) "Mandando…" else "Toca para que suene ahí la que estás escuchando", color = P.muted, fontSize = 12.5.sp)
                    }
                    if (vm.castBusy) CircularProgressIndicator(color = P.rose, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
                Box(Modifier.size(8.dp))
            }
        }
        Hint("Las canciones del teléfono se le pasan al televisor por el Wi-Fi: deja la app abierta en el celular mientras suenan. Mientras estés conectado, los botones del celular manejan el televisor.", Modifier.padding(top = 10.dp))
        return
    }
    // ya suena en el televisor: control remoto
    LaunchedEffect(t) { while (true) { vm.castPoll(); kotlinx.coroutines.delay(2000) } }
    val st = vm.castState
    SheetTitle("Sonando en ${t.name}")
    Text(st?.title?.ifBlank { null } ?: "Cargando…", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(st?.artist.orEmpty(), color = P.muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    if (st != null && st.durMs > 0) {
        LinearProgressIndicator(progress = { (st.posMs.toFloat() / st.durMs).coerceIn(0f, 1f) }, color = P.rose, trackColor = P.line,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
        Text("${fmtTime(st.posMs)} · ${fmtTime(st.durMs)}", color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.IconButton(onClick = { vm.castCommand("prev") }) {
            Icon(androidx.compose.material.icons.Icons.Rounded.SkipPrevious, "Anterior en el televisor", tint = P.fg, modifier = Modifier.size(34.dp))
        }
        Box(Modifier.padding(horizontal = 18.dp).size(64.dp).clip(CircleShape).background(P.fg).clickable { vm.castCommand("toggle") }, contentAlignment = Alignment.Center) {
            Icon(if (st?.playing == true) androidx.compose.material.icons.Icons.Rounded.Pause else androidx.compose.material.icons.Icons.Rounded.PlayArrow,
                "Pausar o seguir en el televisor", tint = P.bg, modifier = Modifier.size(34.dp))
        }
        androidx.compose.material3.IconButton(onClick = { vm.castCommand("next") }) {
            Icon(androidx.compose.material.icons.Icons.Rounded.SkipNext, "Siguiente en el televisor", tint = P.fg, modifier = Modifier.size(34.dp))
        }
    }
    Btn("Escuchar aquí otra vez", "pri", modifier = Modifier.fillMaxWidth()) { vm.castBack(); vm.sheet = null }
    Box(Modifier.size(8.dp))
    Btn("Dejarla sonando allá", "sec", modifier = Modifier.fillMaxWidth()) { vm.sheet = null }
    Box(Modifier.fillMaxWidth().padding(top = 12.dp), contentAlignment = Alignment.Center) {
        Text("Desconectar", color = P.muted, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.castForget() }.padding(10.dp))
    }
}
