package com.jdct.reproductor.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.RemoveDone
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.mutableStateListOf
import android.net.Uri
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.VideoActivity
import com.jdct.reproductor.data.SavedVideo
import com.jdct.reproductor.data.VDl
import com.jdct.reproductor.data.VideoDownloads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun mb(b: Long) = when {
    b <= 0 -> ""
    b >= 1_000_000_000 -> "%.1f GB".format(b / 1e9)
    b >= 10_000_000 -> "%.0f MB".format(b / 1e6)
    else -> "%.1f MB".format(b / 1e6)
}

private fun durTxt(ms: Long) = (ms / 1000).let { s -> if (s <= 0) "" else if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }

/** Música o Videos, dentro de «Descargas» */
@Composable
fun DlKindSwitch(kind: String, songs: Int, videos: Int, busyVideos: Int, onPick: (String) -> Unit) {
    Row(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(50)).background(P.surface2).padding(4.dp)) {
        listOf("music" to "Música ($songs)", "videos" to "Videos ($videos)" + if (busyVideos > 0) " · $busyVideos bajando" else "").forEach { (k, l) ->
            val on = kind == k
            Box(Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (on) P.fg else androidx.compose.ui.graphics.Color.Transparent)
                .clickable { onPick(k) }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                Text(l, color = if (on) P.bg else P.muted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

fun openVideo(ctx: Context, v: SavedVideo) = ctx.startActivity(Intent(ctx, VideoActivity::class.java).setData(v.uri).putExtra("title", v.name.substringBeforeLast('.')))

/** Videos elegidos para borrar o compartir varios a la vez (mantener presionado uno para empezar) */
object VideoSel {
    val picked = mutableStateListOf<Uri>()
    var on by mutableStateOf(false)
    fun start(u: Uri) { on = true; if (u !in picked) picked += u }
    fun toggle(u: Uri) { if (u in picked) picked -= u else picked += u; if (picked.isEmpty()) on = false }
    fun end() { on = false; picked.clear() }
}

/** El botón «atrás» sale de la selección en vez de salir de la pantalla */
@Composable
fun VideoSelBack() = androidx.activity.compose.BackHandler(VideoSel.on) { VideoSel.end() }

/** Los videos que bajaste y los que se están bajando */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun LazyListScope.myVideos(vids: List<SavedVideo>) {
    val active = VideoDownloads.list.toList()
    stickyHeader(key = "vhead") {
        if (VideoSel.on) SelBar(vids)
        else Column(Modifier.fillMaxWidth().background(P.bg).padding(top = 20.dp, bottom = 4.dp)) {
            Text(if (vids.size == 1) "1 video descargado" else "${vids.size} videos descargados", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(listOf(mb(vids.sumOf { it.bytes }), "Movies/Descargas · también en la Galería").filter { it.isNotEmpty() }.joinToString(" · "),
                color = P.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (active.isNotEmpty()) {
        item(key = "vbusy") { Text("Bajando ahora (${active.size})", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.padding(top = 22.dp, bottom = 6.dp)) }
        items(active, key = { "vd" + it.hashCode() }) { d -> VDlRow(d) }
    }
    if (vids.isEmpty() && active.isEmpty()) {
        item(key = "vempty") { Empty("Aún no has bajado videos", "En YouTube toca Compartir › Música › «Descargar video o elegir formato». Aquí verás tus videos para verlos, compartirlos o borrarlos.") }
        return
    }
    if (vids.isNotEmpty()) item(key = "vhint") { Text(if (VideoSel.on) "Toca los videos que quieras agregar o quitar de la selección." else "Toca uno para verlo. Mantén presionado para elegir varios y borrarlos o compartirlos.", color = P.muted, lineHeight = 16.sp, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp)) }
    items(vids, key = { "v" + it.uri }) { v -> VideoRow(v) }
}

/** Barra de la selección: cuántos, todos, compartir y borrar */
@Composable
private fun SelBar(vids: List<SavedVideo>) {
    val ctx = LocalContext.current
    var ask by remember { mutableStateOf(false) }
    val chosen = vids.filter { it.uri in VideoSel.picked }
    val all = chosen.size == vids.size
    Row(Modifier.fillMaxWidth().background(P.bg).padding(top = 12.dp, bottom = 6.dp).clip(RoundedCornerShape(16.dp)).background(P.surface2).padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Close, "Terminar la selección", tint = P.fg, modifier = Modifier.clip(CircleShape).clickable { VideoSel.end() }.padding(10.dp).size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(if (chosen.size == 1) "1 elegido" else "${chosen.size} elegidos", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(mb(chosen.sumOf { it.bytes }), color = P.muted, fontSize = 12.sp)
        }
        Icon(if (all) Icons.Rounded.RemoveDone else Icons.Rounded.DoneAll, if (all) "Quitar todos" else "Elegir todos", tint = P.fg,
            modifier = Modifier.clip(CircleShape).clickable { if (all) VideoSel.end() else { VideoSel.picked.clear(); VideoSel.picked.addAll(vids.map { it.uri }) } }.padding(10.dp).size(22.dp))
        Icon(Icons.Rounded.Share, "Compartir", tint = P.fg, modifier = Modifier.clip(CircleShape).clickable {
            val uris = ArrayList(chosen.map { it.uri })
            val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
                else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            runCatching { ctx.startActivity(Intent.createChooser(send.setType("video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Compartir videos")) }
        }.padding(10.dp).size(22.dp))
        Icon(Icons.Rounded.Delete, "Borrar", tint = P.danger, modifier = Modifier.clip(CircleShape).clickable { ask = true }.padding(10.dp).size(22.dp))
    }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text(if (chosen.size == 1) "¿Borrar 1 video?" else "¿Borrar ${chosen.size} videos?") },
        text = { Text("Se borran del teléfono (también de la Galería) y liberas ${mb(chosen.sumOf { it.bytes })}.") },
        confirmButton = { TextButton({
            ask = false
            val n = VideoDownloads.deleteMany(ctx, chosen)
            VideoSel.end()
            Toast.makeText(ctx, when {
                n == chosen.size -> if (n == 1) "Video borrado" else "$n videos borrados"
                n == 0 -> "No se pudieron borrar. Bórralos desde la Galería"
                else -> "$n borrados; ${chosen.size - n} no se pudieron borrar"
            }, Toast.LENGTH_LONG).show()
        }) { Text("Borrar", color = P.danger) } },
        dismissButton = { TextButton({ ask = false }) { Text("Cancelar") } },
        containerColor = P.surface, titleContentColor = P.fg, textContentColor = P.muted,
    )
}

@Composable
private fun VDlRow(d: VDl) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(96.dp, 54.dp).clip(RoundedCornerShape(8.dp)).background(P.surface2), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Movie, null, tint = P.muted)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(d.title, color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (d.state == "wait") Text("En espera… · ${d.opt.title}", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
            else {
                LinearProgressIndicator(progress = { d.progress }, color = P.rose, trackColor = P.line,
                    modifier = Modifier.padding(top = 7.dp).fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                val pct = (d.progress * 100).toInt()
                Text(if (d.state == "join") "$pct % · Uniendo imagen y sonido…"
                    else listOf("$pct %", if (d.opt.bytes > 0) "${(d.progress * d.opt.bytes).toLong() / 1_000_000} de ${d.opt.bytes / 1_000_000} MB" else "", d.opt.title).filter { it.isNotEmpty() }.joinToString(" · "),
                    color = P.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
        Icon(Icons.Rounded.Close, "Cancelar", tint = P.muted, modifier = Modifier.clip(CircleShape).clickable { VideoDownloads.cancel(d) }.padding(8.dp).size(20.dp))
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun VideoRow(v: SavedVideo) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf(false) }
    val thumb by produceState<Bitmap?>(null, v.uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 29) ctx.contentResolver.loadThumbnail(v.uri, android.util.Size(320, 180), null)
                else @Suppress("DEPRECATION") MediaStore.Video.Thumbnails.getThumbnail(ctx.contentResolver, android.content.ContentUris.parseId(v.uri), MediaStore.Video.Thumbnails.MINI_KIND, null)
            }.getOrNull()
        }
    }
    val sel = VideoSel.on; val picked = v.uri in VideoSel.picked
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (picked) P.surface2 else androidx.compose.ui.graphics.Color.Transparent)
        .combinedClickable(onClick = { if (sel) VideoSel.toggle(v.uri) else openVideo(ctx, v) }, onLongClick = { if (sel) VideoSel.toggle(v.uri) else VideoSel.start(v.uri) })
        .padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(96.dp, 54.dp).clip(RoundedCornerShape(8.dp)).background(P.surface2), contentAlignment = Alignment.Center) {
            val b = thumb
            if (b != null) Image(b.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Icon(Icons.Rounded.PlayArrow, null, tint = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f), modifier = Modifier.size(26.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(v.name.substringBeforeLast('.'), color = P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(v.name.substringAfterLast('.', "").uppercase(), mb(v.bytes), durTxt(v.durMs)).filter { it.isNotEmpty() }.joinToString(" · "),
                color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (sel) Icon(if (picked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, if (picked) "Elegido" else "Sin elegir",
            tint = if (picked) P.fg else P.muted, modifier = Modifier.padding(8.dp).size(24.dp))
        else Box {
            Icon(Icons.Rounded.MoreVert, "Más opciones", tint = P.muted, modifier = Modifier.clip(CircleShape).clickable { menu = true }.padding(8.dp).size(22.dp))
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Compartir") }, leadingIcon = { Icon(Icons.Rounded.Share, null) }, onClick = {
                    menu = false
                    val send = Intent(Intent.ACTION_SEND).setType("video/*").putExtra(Intent.EXTRA_STREAM, v.uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    ctx.startActivity(Intent.createChooser(send, "Compartir video"))
                })
                DropdownMenuItem({ Text("Abrir con otra app") }, leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) }, onClick = {
                    menu = false
                    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(v.uri, "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Abrir con")) }
                })
                DropdownMenuItem({ Text("Borrar") }, leadingIcon = { Icon(Icons.Rounded.Delete, null) }, onClick = { menu = false; ask = true })
            }
        }
    }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        title = { Text("¿Borrar este video?") },
        text = { Text("«${v.name.substringBeforeLast('.')}» se borra del teléfono (también de la Galería).") },
        confirmButton = { TextButton({
            ask = false
            if (!VideoDownloads.delete(ctx, v)) Toast.makeText(ctx, "No se pudo borrar. Bórralo desde la Galería", Toast.LENGTH_LONG).show()
        }) { Text("Borrar") } },
        dismissButton = { TextButton({ ask = false }) { Text("Cancelar") } },
        containerColor = P.surface, titleContentColor = P.fg, textContentColor = P.muted,
    )
}
