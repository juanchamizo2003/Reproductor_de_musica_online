package com.jdct.reproductor.ui

import com.jdct.reproductor.tvTextInput

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.App
import com.jdct.reproductor.data.SaveToMusic
import com.jdct.reproductor.data.Song
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.whatsAppKind
import kotlinx.coroutines.launch

private val KINDS = listOf("all" to "Todos", "voice" to "Notas de voz", "audio" to "Audios", "doc" to "Documentos")
private fun kindName(k: String) = when (k) { "voice" -> "Nota de voz"; "doc" -> "Documento"; else -> "Audio" }

/** Buscar en WhatsApp: los audios de WhatsApp no salen en la biblioteca, pero aquí se pueden encontrar y rescatar. */
@Composable
fun WhatsAppPage(vm: MainVM, d: Data) {
    var kind by rememberSaveable { mutableStateOf("all") }
    var q by rememberSaveable { mutableStateOf("") }
    val nq = norm(q.trim())
    val list = d.whatsapp.filter { s ->
        (kind == "all" || whatsAppKind(s) == kind) && (nq.isEmpty() || norm("${s.title} ${s.artist} ${s.fileName}").contains(nq))
    }

    Hint(
        if (d.st.hideWhatsApp) "Estos audios no aparecen en tu biblioteca. Escúchalos aquí y rescata las canciones que te envíen."
        else "Los audios de WhatsApp se están mostrando en tu biblioteca. Puedes ocultarlos en Ajustes.",
        Modifier.padding(4.dp, 6.dp),
    )

    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).height(46.dp).clip(RoundedCornerShape(14.dp)).background(P.surface2).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = P.muted, modifier = Modifier.size(20.dp))
        Box(Modifier.weight(1f).padding(start = 8.dp)) {
            if (q.isEmpty()) Text("Buscar por nombre", color = P.muted, fontSize = 14.5.sp)
            BasicTextField(q, { q = it }, singleLine = true, textStyle = TextStyle(color = P.fg, fontSize = 15.sp), cursorBrush = SolidColor(P.rose), modifier = Modifier.fillMaxWidth().tvTextInput())
        }
        if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Rounded.Close, "Borrar búsqueda", tint = P.muted) }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KINDS.forEach { (k, l) ->
            val n = if (k == "all") d.whatsapp.size else d.whatsapp.count { whatsAppKind(it) == k }
            TabChip("$l ($n)", kind == k) { kind = k }
        }
    }

    if (list.isEmpty()) {
        Empty(if (d.whatsapp.isEmpty()) "No hay audios de WhatsApp" else "Sin resultados",
            if (d.whatsapp.isEmpty()) "Cuando te envíen audios o canciones por WhatsApp aparecerán aquí." else "Prueba con otro nombre o filtro.")
        return
    }
    Group {
        list.forEachIndexed { i, s ->
            if (i > 0) GroupDivider()
            WaRow(vm, d, s)
        }
    }
    Hint("«Guardar en mi música» hace una copia en la carpeta Música, así no se pierde si borras el chat o WhatsApp libera espacio.", Modifier.padding(4.dp, 12.dp))
}

@Composable
private fun WaRow(vm: MainVM, d: Data, s: Song) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    val now = vm.curId == s.id
    val shown = s.id in d.allowed
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(if (now) P.grad else androidx.compose.ui.graphics.SolidColor(P.surface2)),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = { if (now) vm.toggle { emptyList() } else vm.playIds(listOf(s.id), s.id) }) {
                Icon(if (now && vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Escuchar", tint = if (now) P.ink else P.fg)
            }
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(s.title, color = if (now) P.rose else P.fg, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${kindName(whatsAppKind(s))} · ${fmtTime(s.durationMs)} · ${fmtSize(s.kb)} · ${fmtDate(s.dateAddedSec)}" + if (shown) " · En tu biblioteca" else "",
                color = if (shown) P.amberTx else P.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Opciones", tint = P.muted) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text(if (shown) "Quitar de mi biblioteca" else "Mostrar en mi biblioteca") },
                    leadingIcon = { Icon(if (shown) Icons.Rounded.LibraryAddCheck else Icons.Rounded.LibraryAdd, null) },
                    onClick = {
                        menu = false
                        Store.setAllowed(s.id, !shown)
                        vm.toast(if (shown) "Ya no aparece en tu biblioteca" else "«${s.title}» ahora aparece en tu biblioteca")
                    },
                )
                DropdownMenuItem(
                    text = { Text("Guardar en mi música") },
                    leadingIcon = { Icon(Icons.Rounded.SaveAlt, null) },
                    onClick = {
                        menu = false
                        scope.launch {
                            val ok = SaveToMusic.copy(ctx, s, s.title)
                            if (ok) (ctx.applicationContext as App).scheduleScan(600)
                            vm.toast(if (ok) "Guardada en Música › Música" else "No se pudo guardar la copia")
                        }
                    },
                )
            }
        }
    }
}
