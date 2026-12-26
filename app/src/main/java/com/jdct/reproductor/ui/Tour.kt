package com.jdct.reproductor.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Splitscreen
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.ScatterPlot
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.BlurCircular
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.Waveform
import kotlin.math.roundToInt

/**
 * Paso del tutorial. Una frase corta junto al botón ([title]) y, si hace falta, una aclaración ([text]).
 * Con [done] avanza solo cuando el usuario lo hace; con [ok] muestra un botón («Entendido»).
 * place: "lib", "player", "settings" mueven la app; "here" la deja donde está.
 * [need]: si no se cumple al llegar, el paso se salta. [g]: tema (un puntito de progreso).
 */
data class TourStep(
    val key: String?, val place: String, val title: String, val text: String? = null,
    val g: Int = 0,
    val done: ((MainVM, Data) -> Boolean)? = null,
    val on: ((MainVM, Data) -> Unit)? = null,
    val after: ((MainVM) -> Unit)? = null,
    val need: ((MainVM, Data) -> Boolean)? = null,
    val ok: String? = null,
    val end: Boolean = false,
    /** Lo que hace «Siguiente» si aún no tocaste lo indicado (así no se salta el resto del tutorial) */
    val act: ((MainVM) -> Unit)? = null,
)

/** Temas de «Aprende a usar». */
/** Capítulos del tutorial completo, en orden */
/** Capítulos que se hacen dentro del reproductor: sin canciones no se pueden hacer */
val SONG_TOPICS = setOf("reproductor", "letra", "cola", "personalizar")
val FULL_CHAPTERS = listOf("basico", "listas", "descargar", "ajustes", "reproductor", "letra", "cola")

val TOUR_TOPICS = linkedMapOf(
    "basico" to "Lo básico", "listas" to "Tus listas", "descargar" to "Música de internet", "ajustes" to "Los ajustes", "reproductor" to "El reproductor",
    "letra" to "La letra", "addlyr" to "Agregar y sincronizar la letra", "personalizar" to "Personalizar", "cola" to "Cola y ecualizador",
)

private fun pageIs(p: String): (MainVM, Data) -> Boolean = { vm, _ -> vm.pages.lastOrNull() == p }
private val noPages: (MainVM, Data) -> Boolean = { vm, _ -> vm.pages.isEmpty() }

/** Los ajustes: lo que hace cada parte importante (sigue después de «Lo básico»). */
private fun ajustesSteps(g0: Int) = listOf(
    TourStep("filters", "settings", "Toca «Filtros»", "Para ocultar lo que no es música", g0, done = pageIs("filters"), act = { it.openPage("filters") }),
    TourStep("pageback", "here", "Aquí ocultas notas de voz y audios cortos", "Por duración o tamaño. Lo oculto se puede recuperar. Toca ← para volver", g0,
        need = pageIs("filters"), done = noPages, act = { it.pages.clear() }),
    TourStep("folders", "settings", "Toca «Por carpeta»", "Para elegir de dónde sale tu música", g0 + 1, done = pageIs("folders"), act = { it.openPage("folders") }),
    TourStep("pageback", "here", "Aquí apagas las carpetas que no quieras ver", "Por ejemplo, la de WhatsApp. Toca ← para volver", g0 + 1,
        need = pageIs("folders"), done = noPages, act = { it.pages.clear() }),
    TourStep("hiddenrow", "settings", "Aquí quedan las canciones que quitaste", "Siguen en el teléfono; desde aquí las devuelves", g0 + 2, ok = "Entendido"),
    TourStep("mixrow", "settings", "Qué pasa en llamadas y audios", "Bajar el volumen o pausar hasta que termine: tú eliges", g0 + 2, ok = "Entendido"),
    TourStep("style", "settings", "Cambia el estilo del reproductor", "Simple: lo básico. Intermedio: ondas, fondo y gestos. Futurista: todo, con efectos al ritmo", g0 + 3, ok = "Entendido"),
    TourStep("onlineset", "settings", "Música en línea", "Escuchar solo con Wi-Fi, ahorrar datos y que siga sonando música parecida al terminar", g0 + 3, ok = "Entendido"),
    TourStep("lyrshare", "settings", "Envía y recibe letras", "Por código QR, Quick Share o un archivo", g0 + 3, ok = "Entendido"),
    TourStep("learn", "settings", "Aquí repites cualquier tutorial", "El reproductor, la letra, Personalizar…", g0 + 4, ok = "Entendido"),
)

/** Pasos dentro de la pantalla de la letra: traerla o escribirla, sincronizar y guardar. */
private fun lyrEditorSteps(g0: Int, isPage: (MainVM, Data) -> Boolean) = listOf(
    TourStep("lyrsrc", "here", "Tráela de un archivo o búscala en internet", "«Buscar en internet» la encuentra aunque el nombre esté mal escrito", g0, need = isPage, ok = "Entendido"),
    TourStep("lyrtext", "here", "O escríbela o pégala aquí", "Una línea por renglón. Si ya trae tiempos como [00:09.52], la app los entiende", g0, need = isPage, ok = "Entendido"),
    TourStep("lyrtabs", "here", "Ahora toca «Sincronizar»", "Para que cada línea salga justo cuando se canta", g0 + 1, need = isPage, done = { vm, _ -> vm.lyrEdMode == "sync" }, act = { it.lyrEdMode = "sync" }),
    TourStep("lyrmark", "here", "Dale play y toca «Marcar» cuando empiece cada línea", "¿Te equivocaste? «Deshacer», o toca la línea y ajústala ±0,1 s", g0 + 1,
        need = { vm, d -> isPage(vm, d) && vm.lyrEdMode == "sync" }, ok = "Entendido"),
    TourStep("lyrsave", "here", "Al terminar, toca «Guardar letra»", "Desde ahí la letra va sola con la canción, también en karaoke", g0 + 2,
        need = { vm, d -> isPage(vm, d) && vm.lyrEdMode == "sync" }, ok = "Entendido"),
)

/** Opciones que tienen su propio mini tutorial (sale solo la primera vez que entras). */
val MINI_TOURS = setOf("pfx", "queue", "eq", "filters", "folders", "hidden", "lyr", "lyrics")

/** Tutoriales cortos: el usuario toca cada cosa; iguales para los 3 estilos. */
fun tourFor(topic: String, style: String): List<TourStep> = buildList {
    when (topic) {
        // ----- mini tutoriales (la app ya está en esa pantalla) -----
        "mini_pfx" -> {
            add(TourStep("cover", "here", "Toca la portada", "Tocas una parte del reproductor y salen sus opciones", 0,
                on = { vm, _ -> vm.pedOpen = false }, done = { vm, _ -> vm.pedOpen && vm.pedCat == "portada" }, act = { it.pedCat = "portada"; it.pedSub = 0; it.pedOpen = true }))
            add(TourStep("pedopts", "here", "Toca una opción", "El panel deja ver el reproductor: cambia al instante", 1,
                on = { vm, d -> vm.pedSub = 0; vm.tourMark = d.st.pfx }, done = { vm, d -> d.st.pfx != vm.tourMark }))
            add(TourStep("pedcats", "here", "Cuando termines, toca «Listo»", "Luego toca otra parte (título, barra, botones o fondo) si quieres cambiar algo más", 2, ok = "Entendido"))
            // el panel ya no se abre solo en «Estilos»: el estilo se cambia desde ✨ › Estilos y diseños
            add(TourStep("pedbg", "here", "El fondo también se cambia", "Toca «Cambiar fondo»: portada, degradado, color o tu foto", 3,
                need = { _, d -> d.st.playerStyle != "simple" }, on = { vm, _ -> vm.pedOpen = false }, ok = "Entendido"))
            add(TourStep("pedguide", "here", "¿Quieres que te guíe?", "En ✨: paso a paso (todas las opciones), lo esencial, o estilos y diseños", 4, on = { vm, _ -> vm.pedOpen = false }, ok = "Entendido"))
            add(TourStep("pedmore", "here", "Tus diseños", "Guarda este diseño con un nombre, recibe otros por código QR o restablece todo", 4, ok = "Entendido"))
            add(TourStep("pfxsave", "here", "Cuando te guste, toca «Guardar»", "Si sales sin guardar, te pregunta qué hacer", 5, ok = "Entendido"))
        }
        "mini_lyrics" -> {
            add(TourStep("cover", "here", "Aquí está la letra", "La línea que suena se ilumina. Tócala para volver a la portada; en ⋮ › Pantalla completa puedes deslizar y saltar a una línea", 0, need = { vm, _ -> vm.lyrMode }, ok = "Entendido"))
            add(TourStep("lyrmenu", "here", "Más opciones de la letra", "Pantalla completa, sincronizar los tiempos, tamaño y editar", 1,
                need = { vm, _ -> vm.lyrMode && vm.tourRects.containsKey("lyrmenu") }, ok = "Entendido"))
            add(TourStep("chipLyr", "here", "Con «Portada» vuelves", "Puedes abrir la letra cuando quieras desde aquí", 2, need = { vm, _ -> vm.lyrMode }, ok = "Entendido"))
        }
        "mini_queue" -> {
            add(TourStep(null, "here", "La cola de reproducción", "Arriba, en gris, lo que ya sonó; luego la que suena y lo que sigue. Toca una para ir a ella", 0, ok = "Siguiente"))
            add(TourStep(null, "here", "Ordena a tu gusto", "Mantén presionado ☰ y arrastra para cambiar el orden. Con ✕ la quitas de la cola", 1, ok = "Siguiente"))
            add(TourStep("pageback", "here", "Toca ← para volver", null, 2, done = noPages, act = { it.pages.clear() }))
        }
        "mini_eq" -> {
            add(TourStep(null, "here", "El ecualizador", "Elige un modo listo (Graves, Voces…) o mueve cada barra: izquierda graves, derecha agudos", 0, ok = "Siguiente"))
            add(TourStep("pageback", "here", "Toca ← para volver", "Los cambios ya quedaron puestos", 1, done = noPages, act = { it.pages.clear() }))
        }
        "mini_filters" -> {
            add(TourStep(null, "here", "Filtros", "Oculta audios que no son música: notas de voz y audios muy cortos o muy pequeños", 0, ok = "Siguiente"))
            add(TourStep(null, "here", "Nada se borra", "Lo oculto aparece en la lista de ocultos y lo puedes mostrar otra vez", 1, ok = "Siguiente"))
            add(TourStep("pageback", "here", "Toca ← para volver", null, 2, done = noPages, act = { it.pages.clear() }))
        }
        "mini_folders" -> {
            add(TourStep(null, "here", "Por carpeta", "Apaga las carpetas que no quieras ver en tu biblioteca, por ejemplo la de WhatsApp", 0, ok = "Siguiente"))
            add(TourStep("pageback", "here", "Toca ← para volver", null, 1, done = noPages, act = { it.pages.clear() }))
        }
        "mini_hidden" -> {
            add(TourStep(null, "here", "Quitadas del reproductor", "Las canciones que quitaste siguen en el teléfono. Desde aquí las devuelves", 0, ok = "Siguiente"))
            add(TourStep("pageback", "here", "Toca ← para volver", null, 1, done = noPages, act = { it.pages.clear() }))
        }
        "mini_lyr" -> addAll(lyrEditorSteps(0, pageIs("lyr")))
        "addlyr" -> {
            add(TourStep("chipLyr", "player", "Toca «Letra»", null, 0, on = { vm, _ -> vm.lyrMode = false }, done = { vm, _ -> vm.lyrMode }, act = { it.lyrMode = true }))
            add(TourStep("lyradd", "here", "Esta canción no tiene letra: toca «Agregar»", "«Buscar» la trae de internet directo; con «Agregar» la escribes, la buscas o la sincronizas", 1,
                need = { vm, _ -> vm.lyrMode && vm.tourRects.containsKey("lyradd") }, done = pageIs("lyr"), act = { vm -> vm.curId?.let { vm.openLyrEditor(it, "text") } }))
            add(TourStep("lyrmenu", "here", "Esta canción ya tiene letra: toca ⋮ y luego «Editar letra»", "Ahí la corriges o la sincronizas", 1,
                need = { vm, _ -> vm.lyrMode && !vm.tourRects.containsKey("lyradd") && vm.tourRects.containsKey("lyrmenu") }, done = pageIs("lyr"), act = { vm -> vm.curId?.let { vm.openLyrEditor(it) } }))
            addAll(lyrEditorSteps(2, pageIs("lyr")))
            add(TourStep(null, "here", "¡Ya sabes agregar letras!", "Toca «Guardar letra» cuando termines. Después la ves en «Letra» y, si quieres, en karaoke.", end = true))
        }
        "listas" -> {
            add(TourStep("tab_lists", "lib", "Toca «Listas»", null, 0, done = { vm, _ -> vm.tab == "lists" }, act = { it.tab = "lists"; it.group = null }))
            add(TourStep("autolists", "here", "Estas listas se arman solas", "Favoritas, las más escuchadas, las del teléfono (suenan sin internet), las en línea y todas juntas. No se pueden borrar", 1,
                need = { vm, _ -> vm.tab == "lists" }, ok = "Entendido"))
            add(TourStep("newlist", "here", "Aquí creas tus propias listas", "También desde cualquier canción: ⋮ › «Agregar a una lista». Mantén presionada una lista para borrar varias", 2,
                need = { vm, _ -> vm.tab == "lists" }, ok = "Entendido"))
            add(TourStep(null, "here", "¡Listo!", "Dentro de una lista, ⋮ › «Ordenar canciones» para moverlas a tu gusto.", end = true))
        }
        "descargar" -> {
            val inDl: (MainVM, Data) -> Boolean = { vm, _ -> vm.screen == "download" }
            add(TourStep("navdl", "lib", "Toca «Descargar»", "Aquí buscas música en internet", 0, done = inDl, act = { it.screen = "download" }))
            add(TourStep("dlsearch", "here", "Escribe una canción o un artista y busca", "También puedes pegar un enlace de YouTube", 0,
                need = inDl, done = { vm, _ -> vm.dlResults > 0 }))
            add(TourStep("dlresult", "here", "Tócala para escucharla por internet", "Sin descargarla. Mantenla presionada para agregarla a favoritas, a una lista o a tu biblioteca", 1,
                need = { vm, d -> inDl(vm, d) && vm.dlResults > 0 }, ok = "Entendido"))
            add(TourStep("dlresult", "here", "La flecha de la derecha la guarda en el teléfono", "Así suena aunque no tengas internet", 1,
                need = { vm, d -> inDl(vm, d) && vm.dlResults > 0 }, ok = "Entendido"))
            add(TourStep("dlmodes", "here", "Busca también álbumes y artistas", "En «Descargas» están las que ya bajaste", 2, need = inDl, ok = "Entendido"))
            add(TourStep("dlgear", "here", "Calidad y opciones de descarga", "Normal o Alta, buscar la letra y crear la lista del álbum", 3, need = inDl, ok = "Entendido"))
            add(TourStep(null, "here", "¡Listo!", "Lo que agregas a tu biblioteca aparece en Canciones con la marca «En línea». Sin internet se ve en gris y se salta.", end = true))
        }
        "ajustes" -> {
            addAll(ajustesSteps(0))
            add(TourStep(null, "settings", "¡Listo! Ya conoces los ajustes", "Cuando abras algo por primera vez te diré para qué sirve.", end = true))
        }
        "reproductor" -> {
            add(TourStep("cover", "player", "La portada también es un control", "Mantén presionada la mitad derecha: adelanta x2. La izquierda retrocede. Deslízala a los lados para cambiar de canción", 0,
                need = { _, d -> d.st.pfx.gestHold || d.st.pfx.gestSwipe || d.st.pfx.gestVol }, ok = "Entendido"))
            add(TourStep("cover", "player", "Puedes controlar con la portada", "Activa los gestos en Personalizar › Portada › Gestos: volumen, cambiar de canción y adelantar", 0,
                need = { _, d -> !(d.st.pfx.gestHold || d.st.pfx.gestSwipe || d.st.pfx.gestVol) }, ok = "Entendido"))
            add(TourStep("seek", "here", if (style == "simple") "Toca la barra para saltar a otra parte" else "Toca las ondas para saltar a otra parte", null, 1,
                need = { vm, _ -> vm.playerOpen }, on = { vm, _ -> vm.tourMark = vm.posMs },
                done = { vm, _ -> kotlin.math.abs(vm.posMs - ((vm.tourMark as? Long) ?: 0L)) > 4000 }))
            add(TourStep("play", "here", "Reproducir y pausar", "A los lados: anterior y siguiente. En los extremos: aleatorio y repetir", 2, need = { vm, _ -> vm.playerOpen }, ok = "Entendido"))
            add(TourStep("chips", "here", "Letra, cola, temporizador y más", "En «Más» están la velocidad y el candado (deja la pantalla encendida)", 3, need = { vm, _ -> vm.playerOpen }, ok = "Entendido"))
            add(TourStep(null, "here", "¡Eso es el reproductor!", "Cuando quieras cambiar cómo se ve, toca la paleta de arriba.", end = true))
        }
        "letra" -> {
            add(TourStep("chipLyr", "player", "Toca «Letra»", null, 0, on = { vm, _ -> vm.lyrMode = false }, done = { vm, _ -> vm.lyrMode }, act = { it.lyrMode = true }))
            add(TourStep("cover", "here", "Aquí aparece la letra", "Tócala para volver a la portada. En ⋮: pantalla completa (ahí deslizas y tocas una línea para saltar), sincronizar, tamaño y editar", 1,
                need = { vm, _ -> vm.lyrMode }, ok = "Entendido"))
            add(TourStep("chipLyr", "here", "Toca «Portada» para volver", null, 2, need = { vm, _ -> vm.lyrMode }, done = { vm, _ -> !vm.lyrMode }, act = { it.lyrMode = false }))
            add(TourStep(null, "here", "¡Listo!", "Si una canción no tiene letra, toca «Letra» y luego «Buscar» o «Agregar».", end = true))
        }
        "personalizar" -> {
            val inPfx = pageIs("pfx")
            add(TourStep("pfxbtn", "player", "Toca la paleta", "Arriba a la derecha: ahí cambias cómo se ve el reproductor", 0, done = inPfx, act = { it.openPfx() }))
            add(TourStep("cover", "here", "Toca la parte que quieras cambiar", "Portada, título, barra o botones. Empieza por la portada", 1, need = inPfx,
                on = { vm, _ -> vm.pedOpen = false }, done = { vm, _ -> vm.pedOpen && vm.pedCat == "portada" },
                act = { it.pedCat = "portada"; it.pedSub = 0; it.pedOpen = true }))
            add(TourStep("pedopts", "here", "Elige una opción", "Cambia al instante. Arriba están las pestañas: forma, tamaño, borde…", 2, need = { vm, _ -> vm.pages.lastOrNull() == "pfx" && vm.pedOpen },
                on = { vm, d -> vm.pedSub = 0; vm.tourMark = d.st.pfx.shape }, done = { vm, d -> d.st.pfx.shape != vm.tourMark }))
            add(TourStep("pedcats", "here", "Toca «Listo» para cambiar otra parte", "Sin «Listo» no se abre otra parte: así un toque sin querer no te saca", 3,
                need = { vm, _ -> vm.pages.lastOrNull() == "pfx" && vm.pedOpen }, done = { vm, _ -> !vm.pedOpen }, act = { it.pedOpen = false }))
            add(TourStep("pedbg", "here", "El fondo también se cambia", "Toca «Cambiar fondo»: portada, degradado, color o tu foto", 4,
                need = { vm, d -> vm.pages.lastOrNull() == "pfx" && d.st.playerStyle != "simple" }, on = { vm, _ -> vm.pedOpen = false }, ok = "Entendido"))
            add(TourStep("pedguide", "here", "¿Quieres verlo todo?", "Con ✨ te llevo paso a paso por todas las opciones. También están «Lo esencial» y los estilos", 4,
                need = inPfx, on = { vm, _ -> vm.pedOpen = false }, ok = "Entendido"))
            add(TourStep("pedmore", "here", "Tus diseños", "Guarda este diseño con un nombre, recibe otros por código QR o restablece todo", 4, need = inPfx, ok = "Entendido"))
            add(TourStep("pfxsave", "here", "Toca «Guardar» para dejarlo puesto", "Si sales sin guardar, te pregunto qué hacer", 5, need = inPfx,
                done = { vm, _ -> vm.pages.lastOrNull() != "pfx" && vm.sheet == null }, act = { it.pfxSave() }))
            add(TourStep(null, "here", "¡Tu reproductor, a tu gusto!", "En Estilos › Personalizados guardas tus diseños con un nombre.", end = true))
        }
        "cola" -> {
            add(TourStep("queue", "player", "Toca la cola", null, 0, done = pageIs("queue"), act = { it.openPage("queue") }))
            add(TourStep("pageback", "here", "Arriba lo que sonó, abajo lo que sigue", "Arrastra ☰ para cambiar el orden. Toca ← para volver", 0, need = pageIs("queue"), done = noPages, act = { it.pages.clear() }))
            add(TourStep("chipMore", "here", "Toca «Más» y luego «Ecualizador»", null, 1, need = { vm, _ -> vm.playerOpen }, done = pageIs("eq"), act = { it.openPage("eq") }))
            add(TourStep("pageback", "here", "Sube graves o agudos a tu gusto", "Toca ← para volver", 1, need = pageIs("eq"), done = noPages, act = { it.pages.clear() }))
            add(TourStep(null, "here", "¡Listo!", "La cola se abre desde el reproductor, con el botón «Cola» de abajo.", end = true))
        }
        else -> {
            // Lo básico… y al llegar a Ajustes sigue con los ajustes
            add(TourStep("search", "lib", "Toca la lupa para buscar tus canciones", "Busca entre la música guardada en tu teléfono, no en internet", 0, done = { vm, _ -> vm.searching }, act = { it.searching = true }))
            add(TourStep("searchfield", "here", "Escribe el nombre de una canción", "La lista de tu teléfono se filtra mientras escribes. Funciona sin internet", 0,
                need = { vm, _ -> vm.searching }, done = { vm, _ -> vm.query.trim().length >= 3 }))
            add(TourStep("searchclose", "here", "Toca la X para cerrar la búsqueda", null, 0, need = { vm, _ -> vm.searching }, done = { vm, _ -> !vm.searching }, act = { it.searching = false; it.query = "" }))
            add(TourStep("shuffle", "lib", "Este botón mezcla toda tu música", "Lo usarás cuando quieras escuchar en aleatorio", 1, ok = "Entendido"))
            add(TourStep("mini", "lib", "Toca aquí para abrir el reproductor", "Esta barra muestra lo que suena. Aquí está en pausa, para que lo conozcas", 2, done = { vm, _ -> vm.playerOpen }, act = { it.playerOpen = true }))
            // con el gesto activado se desliza la portada; si no, se usa el botón ⏭
            add(TourStep("cover", "player", "Desliza la portada hacia la izquierda", "Así pasas a la siguiente canción", 3,
                need = { _, d -> d.st.pfx.gestSwipe }, on = { vm, _ -> vm.tourMark = vm.curId }, done = { vm, _ -> vm.curId != vm.tourMark }, act = { it.next() }))
            add(TourStep("next", "player", "Toca aquí para pasar a la siguiente canción", "Con el de la izquierda vuelves a la anterior", 3,
                need = { _, d -> !d.st.pfx.gestSwipe }, on = { vm, _ -> vm.tourMark = vm.curId }, done = { vm, _ -> vm.curId != vm.tourMark }, act = { it.next() }))
            add(TourStep("chipLyr", "here", "Toca «Letra» para verla mientras suena", null, 4, need = { vm, _ -> vm.playerOpen }, done = { vm, _ -> vm.lyrMode }, act = { it.lyrMode = true }))
            add(TourStep("cover", "here", "Aquí aparece la letra", "Si no tiene, toca «Buscar» o «Agregar» cuando quieras", 4, need = { vm, _ -> vm.lyrMode }, ok = "Entendido"))
            add(TourStep("chipLyr", "here", "Toca «Portada» para volver", null, 4, need = { vm, _ -> vm.lyrMode }, done = { vm, _ -> !vm.lyrMode }, act = { it.lyrMode = false }))
            add(TourStep("playerclose", "here", "Toca la flecha para bajar el reproductor", "Si hay música sonando, sigue sonando", 5, need = { vm, _ -> vm.playerOpen && vm.pages.isEmpty() }, done = { vm, _ -> !vm.playerOpen }, act = { it.playerOpen = false }))
            // simple: solo dónde repetir los tutoriales · completo: cada ajuste importante
            val full = Store.settings.value.tourFull
            if (!full) add(TourStep("tab_lists", "lib", "En «Listas» están tus listas", "Y las automáticas: favoritas, más escuchadas, del teléfono y en línea", 5, ok = "Entendido"))
            if (!full) add(TourStep("navdl", "lib", "En «Descargar» buscas música de internet", "Escúchala sin descargar, guárdala en tu biblioteca o bájala al teléfono", 5, ok = "Entendido"))
            if (!full) add(TourStep("navsettings", "lib", "Toca «Ajustes»", "Aquí cambias todo lo de la app", 5, done = { vm, _ -> vm.screen == "settings" }, act = { it.screen = "settings" }))
            // completo: los ajustes son el capítulo siguiente
            if (!full) add(TourStep("learn", "settings", "Aquí repites cualquier tutorial", "Y cuando abras algo por primera vez, te explico para qué sirve", 6, ok = "Entendido"))
            add(TourStep(null, "settings", "¡Listo! Ya conoces la app", "Cuando abras algo por primera vez te diré para qué sirve. En Ajustes › «Aprende a usar» repites cualquier tema.", end = true))
        }
    }
}

// ---------- consejos: la primera vez que abres algo ----------
/** clave → (título, texto, tema de «Muéstrame cómo» o null) */
val TIPS = mapOf(
    "download" to Triple("Música de internet", "Busca y toca una canción para escucharla sin descargarla. Mantenla presionada para guardarla en tu biblioteca o en una lista; con la flecha la bajas al teléfono.", "descargar"),
    "queue" to Triple("Cola de reproducción", "Arriba, en gris, lo que ya sonó; luego la que suena y lo que sigue. Arrastra ☰ para cambiar el orden.", "cola"),
    "eq" to Triple("Ecualizador", "Sube o baja graves y agudos, o elige un modo listo. Se aplica al instante.", null),
    "pfx" to Triple("Personalizar", "Toca la parte del reproductor que quieres cambiar (portada, título, botones o fondo) y elige en el panel. Al terminar, «Guardar».", "personalizar"),
    "filters" to Triple("Filtros", "Oculta notas de voz y audios cortos por duración y tamaño. Lo oculto lo puedes revisar y recuperar.", null),
    "folders" to Triple("Carpetas", "Apaga las carpetas que no quieras ver en tu biblioteca, por ejemplo la de WhatsApp.", null),
    "hidden" to Triple("Quitadas del reproductor", "Aquí están las canciones que quitaste. Siguen en el teléfono; puedes devolverlas.", null),
    "lyr" to Triple("Editar letra", "En «Texto» escribes o pegas la letra. En «Sincronizar» dale play y toca «Marcar» cuando empiece cada línea.", null),
    "lyrics" to Triple("La letra", "Toca la letra para volver a la portada. En ⋮ › Pantalla completa puedes deslizar y tocar una línea para saltar ahí.", "letra"),
)

@Composable
fun TipCard(vm: MainVM, key: String) {
    val (t, txt, topic) = TIPS[key] ?: return
    val top = vm.pages.lastOrNull() == "pfx"
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp, vertical = if (top) 60.dp else 16.dp),
        contentAlignment = if (top) Alignment.TopCenter else Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(P.surface).border(1.dp, P.line, RoundedCornerShape(18.dp))
                .pointerInput(Unit) { detectTapGestures { } }.padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = P.muted, modifier = Modifier.size(18.dp))
                Text("  $t", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
            Text(txt, color = P.muted, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (topic != null) Btn("Muéstrame cómo", "sec") { vm.tip = null; vm.startTour(topic) }
                Btn("Entendido", "pri") { vm.tip = null }
            }
        }
    }
}

val STYLE_NAMES = linkedMapOf(
    "simple" to ("Simple" to "Solo lo básico: portada, barra y botones. Sin efectos ni fondo. Ideal para celulares antiguos. Si quieres, activas los gestos de la portada."),
    "inter" to ("Intermedio" to "Lo básico más las ondas de la canción, el fondo con tu portada y los gestos para el volumen y cambiar de canción."),
    "futur" to ("Futurista" to "Todo: efectos al ritmo de la música, colores de la portada, letra en vivo, karaoke y personalización completa."),
)
fun styleName(k: String) = STYLE_NAMES[k]?.first ?: "Intermedio"

/** Marca un elemento para que el tutorial pueda señalarlo (y lo trae a la vista si está más abajo). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.tourTarget(vm: MainVM, key: String): Modifier {
    val req = remember { BringIntoViewRequester() }
    val active = vm.tourStep >= 0 && vm.tour.getOrNull(vm.tourStep)?.key == key
    LaunchedEffect(active) { if (active) { kotlinx.coroutines.delay(300); runCatching { req.bringIntoView() } } }
    // se anota siempre (no solo durante el tutorial): así un mini tutorial encuentra botones que ya estaban en pantalla
    androidx.compose.runtime.DisposableEffect(key) { onDispose { vm.tourRects.remove(key) } }
    return this.bringIntoViewRequester(req).onGloballyPositioned { val r = it.boundsInRoot(); if (vm.tourRects[key] != r) vm.tourRects[key] = r }
}

/**
 * Inicio guiado: la persona arma su reproductor paso a paso (estilo, gestos, portada, efectos)
 * y luego empieza el recorrido. La primera vez no se puede saltar.
 */
@Composable
fun Onboarding(vm: MainVM, d: Data) {
    val first = !d.st.onboarded
    val style = d.st.playerStyle
    val p = d.st.pfx
    // pasos: 0 bienvenida · 1 estilo · 2 tutorial simple o completo · 3 gestos · 4 llamadas · 5 permisos ·
    // 6 efectos (Futurista) o «a tu gusto» (Simple/Intermedio), ambos con el paso a paso · 7 letra (solo Futurista)
    // 2 = tutorial simple o completo (justo después de elegir el reproductor)
    val total = if (style == "futur") 9 else 8
    val step = vm.onbStep.coerceIn(0, total - 1)
    val nctx = androidx.compose.ui.platform.LocalContext.current
    // narrador (si lo activó en la bienvenida): una frase corta por pantalla
    LaunchedEffect(step, d.st.narrate) { if (d.st.narrate) Narrator.say(nctx, onbLine(step, style, d.st.tourFull), vm.isPlaying) }
    Column(Modifier.fillMaxSize().background(P.bg).clickable(enabled = false) {}.statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            // pausa / repetir: mientras habla la calla; después vuelve a leer lo de esta pantalla
            if (step > 0 && d.st.narrate && Narrator.current != null) androidx.compose.material3.IconButton(onClick = { narrPlayPause(nctx, vm) }) {
                Icon(if (Narrator.speaking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (Narrator.speaking) "Pausar la voz" else "Repetir lo que dijo la voz", tint = P.fg)
            }
            // bocina: apaga o vuelve a encender la voz en cualquier momento (siempre visible)
            if (step > 0) androidx.compose.material3.IconButton(onClick = { narrToggle(nctx, vm, !d.st.narrate) }) {
                Icon(if (d.st.narrate) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    if (d.st.narrate) "Apagar la voz" else "Encender la voz", tint = if (d.st.narrate) P.fg else P.muted)
            }
            if (!first) Text("Saltar", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { vm.onbStep = -1; Store.updateSettings { it.copy(onboarded = true) } }.padding(8.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
            when (step) {
                0 -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    LaunchedEffect(Unit) { vm.onbGestReset = false }
                    Logo(96.dp)
                    Text("Bienvenido a Música", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, modifier = Modifier.padding(top = 18.dp))
                    Text("Tu música del teléfono y de internet, sin anuncios y sin cuentas. Primero armamos tu reproductor a tu gusto y luego te muestro la app.",
                        color = P.muted, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp, modifier = Modifier.padding(top = 10.dp, start = 12.dp, end = 12.dp))
                    Text("Creado por $CREATOR", color = P.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
                    // al empezar: ¿quiere que le lean el tutorial? (apagado si no lo elige)
                    Spacer(Modifier.height(22.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (d.st.narrate) P.surface2 else P.surface)
                        .border(1.5.dp, if (d.st.narrate) P.fg else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable {
                            val v = !d.st.narrate
                            Narrator.setOn(nctx, v)
                            if (v && Narrator.silenced(nctx)) vm.toast("Tu teléfono está en silencio: quítalo para oír la voz")
                            else if (v) { Narrator.stop(); Narrator.say(nctx, onbLine(0, style, d.st.tourFull)) }
                        }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (d.st.narrate) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff, null, tint = P.fg, modifier = Modifier.size(24.dp))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("Leerme el tutorial en voz alta", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Una voz te explica cada paso. Lo apagas cuando quieras con la bocina de arriba", color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                        Box(Modifier.padding(start = 10.dp).size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (d.st.narrate) P.fg else Color.Transparent)
                            .border(1.5.dp, if (d.st.narrate) P.fg else P.muted, RoundedCornerShape(7.dp)), contentAlignment = Alignment.Center) {
                            if (d.st.narrate) Icon(Icons.Rounded.Check, null, tint = P.bg, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                1 -> {
                    OnbHead("¿Cómo quieres tu reproductor?", "Elige el que más te guste. Lo cambias cuando quieras.")
                    StyleCards(style) { k ->
                        // Simple viene sin gestos (lo básico); los otros, con gestos
                        Store.updateSettings { it.copy(playerStyle = k, pfx = it.pfx.copy(gestVol = k != "simple", gestSwipe = k != "simple", gestHold = k != "simple")) }
                    }
                }
                2 -> {
                    // cómo quiere aprender: el recorrido corto o todo en detalle
                    OnbHead("¿Cómo quieres aprender a usarla?", "Después de armar tu reproductor te muestro la app. Lo repites cuando quieras en Ajustes › Aprende a usar.")
                    OnbToggle("Tutorial simple", "Lo esencial en unos minutos. Lo demás te lo explico cuando lo uses por primera vez", !d.st.tourFull, radio = true) {
                        Store.updateSettings { it.copy(tourFull = false) } }
                    OnbToggle("Tutorial completo", "Te muestro cada parte en detalle: el reproductor, la letra, los ajustes y la cola", d.st.tourFull, radio = true) {
                        Store.updateSettings { it.copy(tourFull = true) } }
                }
                3 -> {
                    // la animación muestra el gesto que tocaste por última vez
                    var demo by remember { mutableStateOf("vol") }
                    // la primera vez que llegas aquí, los gestos empiezan apagados: los vas marcando y ves qué hace cada uno
                    LaunchedEffect(Unit) { if (!vm.onbGestReset) { vm.onbGestReset = true; updatePfx { it.copy(gestVol = false, gestSwipe = false, gestHold = false) } } }
                    OnbHead("¿Quieres controlar con la portada?", "Marca los que quieras usar. Arriba ves qué hace cada uno.")
                    GestureDemo(demo)
                    OnbToggle("Subir y bajar el volumen", "Desliza la portada hacia arriba o hacia abajo", p.gestVol, focus = demo == "vol") { demo = "vol"; updatePfx { it.copy(gestVol = !it.gestVol) } }
                    OnbToggle("Cambiar de canción", "Desliza la portada a la izquierda o a la derecha", p.gestSwipe, focus = demo == "swipe") { demo = "swipe"; updatePfx { it.copy(gestSwipe = !it.gestSwipe) } }
                    OnbToggle("Adelantar rápido", "Mantén presionada la portada: a la derecha x2, a la izquierda retrocede", p.gestHold, focus = demo == "hold") { demo = "hold"; updatePfx { it.copy(gestHold = !it.gestHold) } }
                }
                4 -> {
                    OnbHead("Si entra una llamada o suena un audio", "Por ejemplo, una nota de voz de WhatsApp o un video. ¿Qué hace tu música?")
                    OnbToggle("Bajar el volumen", "La música sigue sonando bajito y vuelve a su volumen al terminar", d.st.mixOthers, radio = true) {
                        Store.updateSettings { it.copy(mixOthers = true) } }
                    OnbToggle("Pausar hasta que termine", "La música se detiene y sigue sola cuando termina la llamada o el audio", !d.st.mixOthers, radio = true) {
                        Store.updateSettings { it.copy(mixOthers = false) } }
                    Text("Lo cambias cuando quieras en Ajustes › Audífonos.", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
                }
                5 -> OnbInternet()
                6 -> OnbPermisos(d)
                7 -> if (style != "futur") {
                    OnbHead("Tu reproductor a tu gusto", "Si quieres, lo armamos juntos parte por parte. Si no, toca «Seguir así».")
                    GuideCard(style, true)
                } else OnbEffects(vm, d, step)
                8 -> {
                    OnbHead("La letra mientras suena", "Si la canción tiene letra con tiempos, puedes verla debajo del título.")
                    PfxSample(p, style, lyrics = true)
                    OnbToggle("Letra en vivo", "La línea que se está cantando aparece debajo del título", p.liveLyr) { updatePfx { it.copy(liveLyr = !it.liveLyr) } }
                    OnbToggle("Karaoke", "La línea se va pintando de color mientras se canta, también en la letra completa", p.karaoke) { updatePfx { it.copy(karaoke = !it.karaoke) } }
                    OnbToggle("Datos del archivo", "Formato, calidad y tamaño de la canción", p.info) { updatePfx { it.copy(info = !it.info) } }
                    Text("Las letras se buscan en el reproductor › Letra › Buscar. Lo cambias cuando quieras en Personalizar › Texto.",
                        color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
                }
                else -> Unit
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center) {
            repeat(total) { k ->
                Box(Modifier.padding(horizontal = 3.dp).height(7.dp).width(if (k == step) 22.dp else 7.dp).clip(RoundedCornerShape(4.dp)).background(if (k == step) P.fg else P.line))
            }
        }
        if (step == 7) {
            // paso del paso a paso: el botón grande lo empieza (así no se salta sin querer)
            // «paso a paso» siempre recorre todo. Con el tutorial simple lo principal es «lo esencial» (más corto);
            // con el completo, «paso a paso». La otra opción queda como enlace debajo.
            val full = d.st.tourFull
            Btn(if (full) "Personalizar paso a paso" else "Personalizar lo esencial", "pri", Icons.Rounded.AutoAwesome, Modifier.fillMaxWidth()) { vm.startGuide(step, basic = !full) }
            Text(if (full) "O solo lo esencial, más rápido" else "O todas las opciones, paso a paso", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp).clip(RoundedCornerShape(50)).clickable { vm.startGuide(step, basic = full) }
                    .padding(horizontal = 12.dp, vertical = 6.dp))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Atrás", color = P.muted, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { vm.onbStep = step - 1 }.padding(horizontal = 14.dp, vertical = 10.dp))
                // seguir con lo elegido (por ejemplo «Seguir con Vinilo») sin el paso a paso
                val keep = if (style == "futur") presetOf(p)?.name?.let { "Seguir con $it" } ?: "Seguir así" else "Seguir así"
                Text(keep, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                        if (step < total - 1) vm.onbStep = step + 1 else { vm.onbStep = -1; vm.startTour("basico") }
                    }.padding(horizontal = 14.dp, vertical = 10.dp))
            }
        } else BtnRow {
            if (step > 0) Btn("Atrás", "sec", modifier = Modifier.weight(1f)) { vm.onbStep = step - 1 }
            Btn(if (step == total - 1) "Empezar el recorrido" else "Siguiente", "pri", modifier = Modifier.weight(1f)) {
                if (step < total - 1) vm.onbStep = step + 1
                else { vm.onbStep = -1; vm.startTour("basico") }
            }
        }
    }
}

/** Enciende o apaga la voz desde la bocina; al encenderla con el teléfono en silencio avisa (si no, la pantalla actual se lee sola) */
private fun narrToggle(ctx: android.content.Context, vm: MainVM, v: Boolean) {
    Narrator.setOn(ctx, v)
    if (v && Narrator.silenced(ctx)) vm.toast("Tu teléfono está en silencio: quítalo para oír la voz")
    else if (v && vm.isPlaying) vm.toast("La voz habla cuando no está sonando música")
    else if (!v) vm.toast("Voz apagada · tócala para encenderla otra vez")
}

/** Pausa la voz si está hablando; si no, repite desde el principio la frase de esta pantalla */
private fun narrPlayPause(ctx: android.content.Context, vm: MainVM) {
    if (Narrator.speaking) Narrator.pause()
    else if (Narrator.silenced(ctx)) vm.toast("Tu teléfono está en silencio: quítalo para oír la voz")
    else Narrator.replay(ctx)
}

/** Paso de permisos: batería sin restricciones (y la de Xiaomi) y el reproductor sobre la pantalla de bloqueo. */
@Composable
private fun OnbPermisos(d: Data) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    // al volver de la pantalla de permisos se vuelve a revisar qué ya está dado
    var tick by remember { mutableIntStateOf(0) }
    androidx.compose.runtime.DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
    }
    val pkg = ctx.packageName
    val battOk = remember(tick) { (ctx.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(pkg) }
    val overOk = remember(tick) { android.provider.Settings.canDrawOverlays(ctx) }
    fun open(vararg intents: android.content.Intent) {
        for (i in intents) if (runCatching { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    }
    val details = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$pkg"))
    // ya se pidió aquí: al terminar no se vuelve a preguntar por la batería
    LaunchedEffect(Unit) { if (!d.st.batteryAsked) Store.updateSettings { it.copy(batteryAsked = true) } }
    OnbHead("Que todo funcione bien", "Unos permisos para que la música no se corte. Toca cada uno, actívalo y vuelve aquí.")
    OnbPerm("Que la música no se corte", "Batería «Sin restricciones»: el teléfono no pausará la música para ahorrar batería", battOk) {
        Store.updateSettings { it.copy(batteryAsked = true) }
        open(android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:$pkg")),
            android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), details)
    }
    oemBatteryTip()?.let { t -> OnbPerm(t.title, t.sub, null) { Store.updateSettings { it.copy(batteryAsked = true) }; t.open(ctx) } }
    oemAutostartTip()?.let { t -> OnbPerm(t.title, t.sub, null) { t.open(ctx) } }
    OnbToggle("Tu reproductor en la pantalla de bloqueo", "Al bloquear el teléfono con música, aparece tu reproductor con tus efectos y controles", d.st.lockPlayer) {
        Store.updateSettings { it.copy(lockPlayer = !it.lockPlayer) }
    }
    if (d.st.lockPlayer) {
        OnbPerm("Mostrar sobre otras apps", "Necesario para que tu reproductor salga al bloquear", overOk) {
            open(android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:$pkg")), details)
        }
        oemLockTip()?.let { t -> OnbPerm(t.title, t.sub, null) { t.open(ctx) } }
    }
    Text("Lo puedes cambiar cuando quieras en Ajustes.", color = P.muted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 4.dp))
}

/** Botón de permiso: abre la pantalla del sistema; muestra ✓ cuando ya está dado (null = no se puede saber). */
@Composable
private fun OnbPerm(t: String, sub: String, ok: Boolean?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(P.surface)
        .border(1.5.dp, if (ok == true) P.fg else Color.Transparent, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(sub, color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (ok == true) Box(Modifier.padding(start = 10.dp).size(24.dp).clip(CircleShape).background(P.fg), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Check, null, tint = P.bg, modifier = Modifier.size(16.dp))
        } else Text("Abrir", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.padding(start = 10.dp).clip(RoundedCornerShape(10.dp)).background(P.surface2).padding(horizontal = 12.dp, vertical = 7.dp))
    }
}

/** Efectos al ritmo (Futurista): estilos listos y, abajo, el paso a paso para armar todo con detalle. */
@Composable
private fun OnbEffects(vm: MainVM, d: Data, step: Int) {
    val p = d.st.pfx
    OnbHead("Efectos al ritmo", "Se mueven con la música (aquí con un ritmo de muestra, sin sonido).")
    PfxSample(p, d.st.playerStyle, compact = true)
    val pk = presetOf(p)?.key
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PFX_PRESETS.forEach { pr ->
            val on = pk == pr.key
            Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) P.surface2 else P.surface)
                .border(1.5.dp, if (on) P.fg else Color.Transparent, RoundedCornerShape(12.dp)).clickable { updatePfx(pr.apply) }.padding(vertical = 11.dp),
                contentAlignment = Alignment.Center) {
                Text(pr.name, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
    Text(when (pk) {
        "clasico" -> "Sin efectos, solo un aro de luz."
        "vinilo" -> "Disco que gira con aura de luz."
        "fiesta" -> "Anillos, barras, chispas y explosiones."
        "relajado" -> "Ondas suaves y órbitas."
        else -> "Tienes una mezcla propia de efectos."
    }, color = P.muted, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    GuideCard(d.st.playerStyle, true)
}

/** Explica el paso a paso (solo las partes que tiene el estilo) y lo empieza. */
@Composable
private fun GuideCard(style: String, full: Boolean = false) {
    // tutorial completo: todas las opciones de cada parte; simple: lo esencial
    val parts = if (full) buildList {
        add("Portada" to if (style == "futur") "forma, tamaño, borde, al cambiar de canción y gestos" else "forma, tamaño, al cambiar de canción y gestos")
        add("Letra" to "tipo de letra, título y colores" + if (style == "futur") ", letra en vivo y karaoke" else " y karaoke")
        add("Barra de tiempo" to (if (style != "simple") "tipo, movimiento, " else "") + "color, indicador y tiempos")
        add("Botones" to "movimiento, forma del play, tamaño, colores y cuáles se muestran")
        if (style == "futur") add("Fondo y efectos" to "qué se ve, detalles, desenfoque, luces alrededor, en la portada y por la pantalla, color, movimiento, intensidad y volumen")
        else if (style != "simple") add("Fondo" to "qué se ve, detalles y desenfoque")
    } else buildList {
        add("Portada" to "forma y tamaño")
        add("Letra" to "colores" + if (style == "futur") ", letra en vivo y karaoke" else " y karaoke")
        add("Barra de tiempo" to "su color")
        add("Botones" to "movimiento y color del play")
        if (style == "futur") add("Fondo y efectos" to "qué se ve, las luces alrededor y su color")
        else if (style != "simple") add("Fondo" to "qué se ve")
    }
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).clip(RoundedCornerShape(16.dp)).background(P.surface).border(1.5.dp, P.line, RoundedCornerShape(16.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.AutoAwesome, null, tint = P.fg, modifier = Modifier.size(20.dp))
            Text("Personalizar paso a paso", color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
        }
        Text("Vamos parte por parte en tu reproductor de verdad, y cada cambio lo ves al instante:", color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
        parts.forEachIndexed { i, (t, sub) ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                Box(Modifier.size(20.dp).clip(CircleShape).background(P.surface2), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = P.fg, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                Text(androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = P.fg, fontWeight = FontWeight.Bold)); append(t); pop()
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = P.muted)); append(": $sub"); pop()
                }, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Text(if (full) "Todas las opciones, una por una. Puedes saltar una parte completa con «Saltar esta parte»." else "Son ${when (style) { "futur" -> 11; "simple" -> 8; else -> 9 }} pasos. Lo demás (borde, animaciones, tipo de letra y tamaños) lo cambias cuando quieras con la paleta del reproductor.", color = P.muted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/**
 * Animación del gesto: una portada de muestra y un dedo que hace el movimiento.
 * vol = arriba/abajo con barra de volumen · swipe = desliza y entra otra canción · hold = mantener y avanza x2.
 */
@Composable
private fun GestureDemo(kind: String) {
    val t = rememberInfiniteTransition(label = "gesto").animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = androidx.compose.animation.core.LinearEasing)), label = "t").value
    val rose = P.rose; val amber = P.amber; val fg = P.fg; val line = P.line
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(16.dp)).background(P.surface), horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.fillMaxWidth().height(150.dp)) {
            val s = 96.dp.toPx(); val cx = size.width / 2; val cy = size.height / 2
            val r = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx())
            fun cover(x: Float, a: Float, alt: Boolean = false) = drawRoundRect(
                androidx.compose.ui.graphics.Brush.linearGradient(if (alt) listOf(amber, rose) else listOf(rose, amber), androidx.compose.ui.geometry.Offset(x - s / 2, cy - s / 2), androidx.compose.ui.geometry.Offset(x + s / 2, cy + s / 2)),
                topLeft = androidx.compose.ui.geometry.Offset(x - s / 2, cy - s / 2), size = androidx.compose.ui.geometry.Size(s, s), cornerRadius = r, alpha = a.coerceIn(0f, 1f))
            fun finger(x: Float, y: Float, press: Float = 0f) {
                drawCircle(Color.White.copy(alpha = 0.25f), 20.dp.toPx() + press * 8.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y))
                drawCircle(Color.White.copy(alpha = 0.9f), 11.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y))
            }
            val wave = kotlin.math.sin(t * 2 * Math.PI).toFloat()
            when (kind) {
                "vol" -> {
                    cover(cx, 1f)
                    finger(cx, cy - wave * s * 0.32f)
                    // barra de volumen a la derecha
                    val bx = cx + s / 2 + 28.dp.toPx(); val top = cy - s / 2; val w = 8.dp.toPx()
                    val cr = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx())
                    drawRoundRect(line, androidx.compose.ui.geometry.Offset(bx - w / 2, top), androidx.compose.ui.geometry.Size(w, s), cr)
                    val lvl = (0.5f + wave * 0.4f).coerceIn(0f, 1f)
                    drawRoundRect(fg, androidx.compose.ui.geometry.Offset(bx - w / 2, top + s * (1 - lvl)), androidx.compose.ui.geometry.Size(w, s * lvl), cr)
                }
                "swipe" -> {
                    val k = (t / 0.55f).coerceIn(0f, 1f)
                    val e = k * k * (3 - 2 * k)
                    cover(cx + e * s * 1.3f, 1f - e)   // la canción actual se va
                    if (t > 0.3f) cover(cx - (1f - ((t - 0.3f) / 0.5f).coerceIn(0f, 1f)) * s * 0.6f, (t - 0.3f) / 0.4f, alt = true)   // entra la siguiente
                    if (t < 0.6f) finger(cx - s * 0.3f + e * s * 0.8f, cy + s * 0.15f)
                }
                else -> {
                    cover(cx, 1f)
                    val press = ((t - 0.15f) / 0.2f).coerceIn(0f, 1f)
                    finger(cx + s * 0.22f, cy, press)
                    // flechas de adelantar mientras se mantiene presionado
                    val a = ((t - 0.3f) / 0.15f).coerceIn(0f, 1f) * (1f - ((t - 0.9f) / 0.1f).coerceIn(0f, 1f))
                    val fx = cx + s / 2 + 22.dp.toPx(); val h = 14.dp.toPx()
                    for (i in 0..1) {
                        val x0 = fx + i * h * 0.9f
                        val path = androidx.compose.ui.graphics.Path().apply { moveTo(x0, cy - h / 2); lineTo(x0 + h * 0.9f, cy); lineTo(x0, cy + h / 2); close() }
                        drawPath(path, fg.copy(alpha = a))
                    }
                }
            }
        }
        Text(when (kind) {
            "vol" -> "Deslizas arriba o abajo y sube o baja el volumen"
            "swipe" -> "Deslizas a un lado y pasa a otra canción"
            else -> "Mantienes presionado y la canción va rápido (x2)"
        }, color = P.muted, fontSize = 12.5.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp))
    }
}

/** Lo que dice el narrador en cada pantalla del inicio guiado (corto: explica para qué sirve, no lee todo) */
private fun onbLine(step: Int, style: String, full: Boolean): String? = when (step) {
    0 -> "Bienvenido a Música. Tu música del teléfono y de internet, sin anuncios y sin cuentas. Primero armamos tu reproductor y luego te muestro la app. Toca Siguiente."
    1 -> "Elige cómo quieres tu reproductor. Simple trae solo lo básico. Intermedio suma las ondas y el fondo con tu portada. Futurista trae todos los efectos al ritmo de la música."
    2 -> "¿Cómo quieres aprender? El tutorial simple es corto, solo lo esencial. El completo te muestra cada parte con calma."
    3 -> "Puedes controlar la música con la portada. Marca los gestos que quieras: subir y bajar el volumen, cambiar de canción o adelantar. Arriba ves qué hace cada uno."
    4 -> "Si entra una llamada o suena un audio de WhatsApp, tu música puede bajar el volumen o pausarse hasta que termine. Elige la que prefieras."
    5 -> "También puedes escuchar música de internet sin descargarla. Elige si quieres que suene solo con Wi-Fi y si ahorras datos."
    6 -> "Estos permisos son para que todo funcione bien: que la música no se corte cuando apagas la pantalla y que veas tu reproductor al bloquear el teléfono. Actívalos uno por uno. Nada sale de tu teléfono."
    7 -> if (style == "futur") "Estos son los efectos al ritmo de la música. Elige uno de los estilos listos, o toca Personalizar para armarlo a tu gusto."
        else if (full) "Ahora, si quieres, armamos tu reproductor parte por parte. Toca Personalizar paso a paso, o Seguir así para dejarlo como está."
        else "Ahora, si quieres, cambiamos lo más importante de tu reproductor. Toca Personalizar lo esencial, o Seguir así para dejarlo como está."
    8 -> "Si la canción tiene letra con tiempos, puedes verla debajo del título mientras suena, y hasta en modo karaoke."
    else -> null
}

@Composable
private fun OnbHead(t: String, sub: String) {
    Text(t, color = P.fg, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, lineHeight = 29.sp)
    Text(sub, color = P.muted, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp))
}

@Composable
private fun OnbChoice(t: String, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(if (on) P.surface2 else P.surface).border(1.5.dp, if (on) P.fg else Color.Transparent, RoundedCornerShape(14.dp))
        .clickable(onClick = onClick).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
        Text(t, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
private fun OnbToggle(t: String, sub: String, on: Boolean, radio: Boolean = false, focus: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(if (focus) P.surface2 else if (on) P.surface2.copy(alpha = 0.7f) else P.surface)
        .border(1.5.dp, if (on) P.fg else Color.Transparent, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(t, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(sub, color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Box(Modifier.padding(start = 10.dp).size(24.dp).clip(if (radio) CircleShape else RoundedCornerShape(7.dp))
            .background(if (on) P.fg else Color.Transparent).border(2.dp, if (on) P.fg else P.line, if (radio) CircleShape else RoundedCornerShape(7.dp)),
            contentAlignment = Alignment.Center) {
            if (on) Icon(Icons.Rounded.Check, null, tint = P.bg, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun StyleCards(selected: String, onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        STYLE_NAMES.forEach { (k, v) ->
            val on = selected == k
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (on) P.surface2 else P.surface)
                    .border(1.5.dp, if (on) P.fg else Color.Transparent, RoundedCornerShape(16.dp)).clickable { onPick(k) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(width = 110.dp, height = 56.dp).clip(RoundedCornerShape(10.dp)).background(if (on) P.bg else P.surface2).padding(horizontal = 8.dp)) {
                    StylePreview(k)
                }
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(v.first, color = P.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        val tag = when (k) { "simple" -> "Celulares antiguos"; "inter" -> "Recomendado"; else -> null }
                        if (tag != null) Text(tag, color = P.fg, fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(50)).background(P.overlay).padding(horizontal = 7.dp, vertical = 2.dp))
                    }
                    Text(v.second, color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun StylePreview(style: String) {
    val peaks = remember { Waveform.pseudo(7) }
    val line = P.line; val fg = P.fg
    val c1 = if (style == "futur") Color(0xFF7C5CFF) else P.rose
    val c2 = if (style == "futur") Color(0xFF34D6FF) else P.amber
    Canvas(Modifier.fillMaxSize()) { drawWave(peaks, 0.45f, style, c1, c2, line, fg, 0f, false) }
}

/** Explicación dentro de un panel que se abrió (los paneles van encima de todo). */
@Composable
fun TourSheetHint(vm: MainVM) {
    val st = vm.tour.getOrNull(vm.tourStep) ?: return
    if (vm.tourStep < 0 || st.key != "sheet") return
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(14.dp)).background(Color.White).padding(12.dp)) {
        Text(st.title, color = INK, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
        st.text?.let { Text(it, color = Color(0xFF5D5A66), fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp)) }
    }
}

private val INK = Color(0xFF141218)

@Composable
private fun Pill(t: String, onClick: () -> Unit) {
    Text(t, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, softWrap = false,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(INK).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp))
}

/**
 * Tutorial: la app se ve detrás (un poco más oscura), el botón a tocar queda iluminado con un borde que late
 * y al lado sale una burbuja con una frase corta. Solo se puede tocar lo iluminado.
 * La primera vez solo hay «Siguiente»; cuando se repite, también «Saltar».
 */
@Composable
fun TourOverlay(vm: MainVM, d: Data) {
    val i = vm.tourStep
    if (i < 0) return
    val st = vm.tour.getOrNull(i) ?: return
    var ready by remember(i) { mutableStateOf(false) }
    LaunchedEffect(i) {
        if (st.need?.invoke(vm, d) == false) {
            vm.tourStep = if (vm.tourDir < 0) (i - 1).coerceAtLeast(0) else (i + 1).coerceAtMost(vm.tour.lastIndex)
            return@LaunchedEffect
        }
        if (vm.curId == null && d.lib.isNotEmpty()) vm.shuffleQuiet(d.lib.map { it.id })
        // sin ninguna canción no hay reproductor que abrir: esos pasos (y los capítulos del reproductor) se saltan
        if (vm.curId == null) {
            if (i == 0 && vm.tourTopic in SONG_TOPICS) {
                if (!vm.inChapters) vm.toast("Primero agrega canciones: este tutorial se hace con el reproductor")
                vm.endTour(done = true)
                return@LaunchedEffect
            }
            if (st.place == "player" || st.key == "mini") {
                vm.tourStep = if (vm.tourDir < 0) (i - 1).coerceAtLeast(0) else (i + 1).coerceAtMost(vm.tour.lastIndex)
                return@LaunchedEffect
            }
        }
        // tutorial de la letra: si la canción puesta no tiene letra, se pone una que sí (solo si no está sonando nada)
        if (i == 0 && vm.tourTopic == "letra" && !vm.isPlaying && vm.curId?.let { com.jdct.reproductor.data.LyricsRepo.has(it) } != true) {
            val pick = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { d.lib.firstOrNull { com.jdct.reproductor.data.LyricsRepo.has(it.id) } }
            if (pick != null) { vm.playIds(d.lib.map { it.id }, pick.id, autoplay = false); kotlinx.coroutines.delay(250) }
        }
        vm.tourGo()
        if (st.place == "player") vm.playerOpen = true
        kotlinx.coroutines.delay(350)
        st.on?.invoke(vm, d)
        // espera a que la pantalla deje de moverse (p. ej. Ajustes baja hasta la opción): así el globo aparece directo en su sitio
        if (!st.end && st.key != null) {
            var last: androidx.compose.ui.geometry.Rect? = null; var still = 0; var n = 0
            while (n++ < 30 && still < 3) {
                kotlinx.coroutines.delay(60)
                val r = vm.tourRects[st.key]
                if (r == null && n >= 6) break
                if (r != null && r == last) still++ else still = 0
                last = r
            }
        }
        ready = true
    }
    val ok = ready && st.done?.invoke(vm, d) == true
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(ok) { if (ok) { haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress); kotlinx.coroutines.delay(450); if (vm.tourStep == i) vm.tourNext() } }
    // con un panel abierto, el tutorial espera a que se cierre
    if (vm.sheet != null) return
    // mientras busca dónde va el globo, el fondo oscuro se queda puesto (antes se apagaba y volvía: parpadeo entre pasos)
    if (!ready) { Box(Modifier.fillMaxSize().background(Color(0x99050408)).pointerInput(Unit) { detectTapGestures { } }); return }
    // narrador: solo en el tutorial del inicio (o el completo por capítulos) y solo en lo importante:
    // el comienzo de cada capítulo, los pasos donde hay que tocar algo y el final
    val nctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(i, d.st.narrate) {
        if (!d.st.narrate || !(vm.tourFirst || vm.inChapters)) return@LaunchedEffect
        val next = if (vm.inChapters) d.st.tourLeft.firstOrNull { it != vm.tourTopic } else null
        val line = when {
            st.end && vm.inChapters && next == null -> "Terminaste el tutorial completo. Ya conoces toda la app."
            st.end && vm.inChapters -> "Terminaste este capítulo. Toca Seguir para continuar, o Más tarde para dejarlo para después."
            st.end -> "Listo, ya conoces la app. Toca Empezar a usar la app."
            i == 0 && vm.inChapters -> "Capítulo ${vm.chapterNum()}: ${TOUR_TOPICS[vm.tourTopic] ?: ""}. ${st.title}"
            i == 0 -> "Ahora te muestro la app. ${st.title}"
            st.done != null -> st.title
            else -> null
        }?.let {
            // la búsqueda: que quede claro que es en el teléfono (no música de internet)
            if (st.key == "search") "$it. Esta búsqueda es solo para la música guardada en tu teléfono, no busca en internet." else it
        }
        Narrator.say(nctx, line?.replace("«", "")?.replace("»", ""), vm.isPlaying)
    }
    // ya lo tocaste: la pantalla cambia (se abre una página, se cierra el reproductor…), así que el globo y el marco
    // se quitan al instante en vez de quedar en un lugar viejo; solo queda el fondo oscuro hasta el paso siguiente
    if (ok && !st.end) { Box(Modifier.fillMaxSize().background(Color(0x99050408)).pointerInput(Unit) { detectTapGestures { } }); return }
    val rect = if (st.end) null else st.key?.let { vm.tourRects[it] }
    val density = LocalDensity.current
    val groups = (vm.tour.filter { !it.end }.maxOfOrNull { it.g } ?: 0) + 1
    val ring = if (ok) Color(0xFF2FD98B) else Color.White
    val bubbleBg = if (ok) Color(0xFFEAFFF4) else Color.White
    val pulse = rememberInfiniteTransition(label = "latido").animateFloat(0f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Restart), label = "p")
    var bw by remember(i) { mutableIntStateOf(0) }
    var bh by remember(i) { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize().then(if (rect != null) Modifier else Modifier.pointerInput(Unit) { detectTapGestures { } })) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val pad = with(density) { 6.dp.toPx() }
        Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            drawRect(Color(0x99050408))
            if (rect != null) {
                // el marco no se sale de la pantalla (botones pegados al borde)
                val e0 = 3.dp.toPx()
                val tl = Offset((rect.left - pad).coerceAtLeast(e0), (rect.top - pad).coerceAtLeast(e0))
                val br = Offset((rect.right + pad).coerceAtMost(size.width - e0), (rect.bottom + pad).coerceAtMost(size.height - e0))
                val sz = Size(br.x - tl.x, br.y - tl.y)
                val r = CornerRadius(16.dp.toPx())
                drawRoundRect(Color.Black, tl, sz, r, blendMode = BlendMode.Clear)
                drawRoundRect(ring, tl, sz, r, style = Stroke(2.dp.toPx()))
                if (!ok) {
                    val e = pulse.value * 12.dp.toPx()
                    drawRoundRect(ring.copy(alpha = (1 - pulse.value) * 0.8f), Offset(tl.x - e, tl.y - e), Size(sz.width + 2 * e, sz.height + 2 * e), CornerRadius(r.x + e), style = Stroke(2.dp.toPx()))
                }
            }
        }
        // solo se puede tocar lo iluminado: se bloquea todo lo de alrededor
        if (rect != null) {
            val l = (rect.left - pad).coerceIn(0f, w); val t = (rect.top - pad).coerceIn(0f, h)
            val r = (rect.right + pad).coerceIn(0f, w); val b = (rect.bottom + pad).coerceIn(0f, h)
            @Composable fun Block(x: Float, y: Float, bw0: Float, bh0: Float) {
                if (bw0 > 0 && bh0 > 0) Box(Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(with(density) { bw0.toDp() }, with(density) { bh0.toDp() }).pointerInput(Unit) { detectTapGestures { } })
            }
            Block(0f, 0f, w, t); Block(0f, b, w, h - b); Block(0f, t, l, b - t); Block(r, t, w - r, b - t)
        }
        val m = with(density) { 12.dp.toPx() }
        val gap = with(density) { 14.dp.toPx() }
        val fitsBelow = rect == null || rect.bottom + pad + gap + bh < h - m * 2
        val bx: Float
        val by: Float
        if (rect == null) { bx = (w - bw) / 2f; by = (h - bh) / 2f }
        else {
            bx = (rect.center.x - bw / 2f).coerceIn(m, (w - bw - m).coerceAtLeast(m))
            by = if (fitsBelow) rect.bottom + pad + gap else (rect.top - pad - gap - bh).coerceAtLeast(m)
        }
        // flecha que apunta al botón
        if (rect != null && bw > 0) {
            val edge = with(density) { 18.dp.toPx() }
            val ax = (rect.center.x - bx).coerceIn(edge, (bw - edge).coerceAtLeast(edge))
            val half = with(density) { 6.dp.toPx() }
            Box(Modifier.offset { IntOffset((bx + ax - half).roundToInt(), (if (fitsBelow) by - half else by + bh - half).roundToInt()) }
                .size(12.dp).rotate(45f).background(bubbleBg))
        }
        Column(
            // hasta medirlo se pone fuera de la pantalla: así nunca se ve a medias pegado al borde
            Modifier.offset { if (bw > 0 && bh > 0) IntOffset(bx.roundToInt(), by.roundToInt()) else IntOffset(-100000, 0) }
                // invisible hasta saber su tamaño: no se dibuja en un lugar y luego salta a otro
                .graphicsLayer { alpha = if (bw > 0 && bh > 0) 1f else 0f }
                .widthIn(max = if (st.end) 300.dp else 272.dp)
                .onGloballyPositioned { bw = it.size.width; bh = it.size.height }
                .clip(RoundedCornerShape(14.dp)).background(bubbleBg).pointerInput(Unit) { detectTapGestures { } }
                .padding(horizontal = if (st.end) 18.dp else 14.dp, vertical = if (st.end) 18.dp else 10.dp),
            horizontalAlignment = if (st.end) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            if (st.end) {
                Box(Modifier.size(52.dp).clip(CircleShape).background(INK), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.height(10.dp))
            }
            // tutorial completo: en qué capítulo vas; al final de cada uno, «Seguir» o «Más tarde»
            val chNum = vm.chapterNum()
            val nextCh = if (vm.inChapters) d.st.tourLeft.firstOrNull { it != vm.tourTopic } else null
            if (vm.inChapters) Text("CAPÍTULO ${chNum.coerceAtMost(d.st.tourTotal)} DE ${d.st.tourTotal} ·${(TOUR_TOPICS[vm.tourTopic] ?: "").uppercase()}",
                color = Color(0xFF8D8A96), fontWeight = FontWeight.Bold, fontSize = 10.5.sp, letterSpacing = 0.6.sp,
                textAlign = if (st.end) TextAlign.Center else TextAlign.Start, modifier = Modifier.padding(bottom = 4.dp))
            // último capítulo: la tarjeta lo dice (antes salía un aviso arriba que tapaba el título)
            val lastCh = st.end && vm.inChapters && nextCh == null
            Text(if (st.end && nextCh != null) "¡Terminaste «${TOUR_TOPICS[vm.tourTopic]}»!" else if (lastCh) "¡Terminaste el tutorial completo!" else st.title, color = INK, fontWeight = FontWeight.ExtraBold, fontSize = if (st.end) 18.sp else 15.sp, lineHeight = if (st.end) 23.sp else 19.sp,
                textAlign = if (st.end) TextAlign.Center else TextAlign.Start)
            (if (st.end && nextCh != null) "Sigue el capítulo ${chNum + 1}: ${TOUR_TOPICS[nextCh]}. Si prefieres, déjalo para después: lo retomas en Ajustes › Aprende a usar."
                else if (lastCh) "Ya conoces toda la app. En Ajustes › Aprende a usar repites cualquier tema cuando quieras." else st.text)?.let {
                Text(it, color = Color(0xFF5D5A66), fontSize = 12.5.sp, lineHeight = 17.sp, textAlign = if (st.end) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.padding(top = 3.dp))
            }
            if (st.end && nextCh != null) {
                Spacer(Modifier.height(14.dp))
                Pill("Seguir") { vm.endTour() }
                Text("Más tarde", color = Color(0xFF6B6876), fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp)).clickable { vm.endTour(goOn = false) }.padding(horizontal = 8.dp, vertical = 4.dp))
            } else if (st.end) { Spacer(Modifier.height(14.dp)); Pill(if (vm.tourTopic == "basico" || lastCh) "Empezar a usar la app" else "Listo") { vm.endTour() } }
            else {
                // los puntitos en su propia línea; debajo «Saltar» y «Siguiente» (así nada se parte)
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(groups) { k ->
                        Box(Modifier.height(6.dp).width(if (k == st.g) 16.dp else 6.dp).clip(RoundedCornerShape(3.dp))
                            .background(when { k == st.g -> INK; k < st.g -> Color(0xFF8D8A96); else -> Color(0xFFD6D4DC) }))
                    }
                }
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    // narrador encendido: la bocina lo apaga al momento
                    if ((vm.tourFirst || vm.inChapters) && d.st.narrate && Narrator.current != null) Icon(if (Narrator.speaking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (Narrator.speaking) "Pausar la voz" else "Repetir lo que dijo la voz", tint = Color(0xFF6B6876),
                        modifier = Modifier.size(28.dp).clip(CircleShape).clickable { narrPlayPause(nctx, vm) }.padding(4.dp))
                    if (vm.tourFirst || vm.inChapters) Icon(if (d.st.narrate) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        if (d.st.narrate) "Apagar la voz" else "Encender la voz", tint = Color(0xFF6B6876),
                        modifier = Modifier.size(28.dp).clip(CircleShape).clickable { narrToggle(nctx, vm, !d.st.narrate) }.padding(4.dp))
                    if (!vm.tourFirst) Text("Saltar", color = Color(0xFF6B6876), fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { vm.endTour(done = false) }.padding(horizontal = 4.dp, vertical = 2.dp))
                    // siempre en el mismo lugar: «Entendido» o «Siguiente»
                    Pill(st.ok ?: "Siguiente") { if (st.act != null && st.done?.invoke(vm, d) != true) st.act.invoke(vm) else vm.tourNext() }
                }
            }
        }
    }
}

/** Inicio guiado: música de internet (solo con Wi-Fi y ahorro de datos) */
@Composable
private fun OnbInternet() {
    val O = com.jdct.reproductor.data.Online
    OnbHead("Música de internet", "En «Descargar» buscas cualquier canción y la escuchas sin bajarla.")
    OnbToggle("Solo con Wi-Fi", "Con datos móviles no suena nada de internet", O.wifiOnly) { O.useWifiOnly(!O.wifiOnly) }
    OnbToggle("Ahorro de datos", "Con datos móviles usa menos calidad para gastar menos", O.saver) { O.useSaver(!O.saver) }
    Text("Sin internet, las canciones en línea se ven en gris y se saltan. Para oírlas siempre, bájalas con la flecha. Lo cambias en Ajustes › Música en línea.",
        color = P.muted, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
}
