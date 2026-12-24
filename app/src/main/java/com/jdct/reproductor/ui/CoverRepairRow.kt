package com.jdct.reproductor.ui

import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.jdct.reproductor.data.CoverRepair
import com.jdct.reproductor.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val DL_DIR = android.os.Environment.DIRECTORY_MUSIC + "/Descargas"

/** Ajustes › «Guardar las portadas dentro de las descargas» */
@Composable
fun CoverRepairRow(vm: MainVM, d: Data) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<List<Song>?>(null) }
    // Android pregunta una vez si la app puede cambiar esos archivos (después de reinstalarla ya no son «suyos»)
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val l = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (r.resultCode == android.app.Activity.RESULT_OK) CoverRepair.start(ctx, l)
        else vm.toast("No se cambió ningún archivo")
    }
    val title = when {
        CoverRepair.running -> "Guardando portadas…"
        checking -> "Revisando tus descargas…"
        else -> "Guardar las portadas dentro de las descargas"
    }
    val desc = CoverRepair.result
        ?: "Así se ven al compartir una canción y no se pierden si reinstalas la app. Busca la portada de las que no la tienen y mejora las que se ven borrosas (necesita internet)"
    SetRow(Icons.Rounded.Image, title, desc,
        if (CoverRepair.running) "${CoverRepair.done} de ${CoverRepair.total}" else null,
        chevron = !CoverRepair.running && !checking) {
        if (CoverRepair.running || checking) return@SetRow
        checking = true
        scope.launch {
            val mine = d.all.filter { it.folder.equals(DL_DIR, true) || it.folder.startsWith("$DL_DIR/", true) }
            val need = withContext(Dispatchers.IO) { CoverRepair.needing(ctx, mine) }
            checking = false
            when {
                mine.isEmpty() -> vm.toast("Todavía no tienes canciones descargadas")
                need.isEmpty() -> vm.toast("Todas tus descargas ya tienen la portada adentro")
                Build.VERSION.SDK_INT >= 30 -> {
                    pending = need
                    val pi = MediaStore.createWriteRequest(ctx.contentResolver, need.map { it.uri })
                    ask.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                }
                else -> CoverRepair.start(ctx, need)
            }
        }
    }
}
