@file:OptIn(kotlinx.coroutines.FlowPreview::class)
package com.jdct.reproductor.ui

import com.jdct.reproductor.data.withOverride
import android.app.Application
import android.content.ComponentName
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.Playlist
import com.jdct.reproductor.data.Settings
import com.jdct.reproductor.data.Song
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.LyricsRepo
import com.jdct.reproductor.data.LyricShare
import com.jdct.reproductor.playback.Items
import com.jdct.reproductor.playback.PlaybackService
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Lo que se muestra: canciones ya con los nombres editados y los filtros aplicados. */
data class Data(
    val all: List<Song>,
    val lib: List<Song>,
    val filtered: List<Song>,
    val byId: Map<Long, Song>,
    val st: Settings,
    val favs: Set<Long>,
    val hidden: Set<Long>,
    val allowed: Set<Long>,
    val playlists: List<Playlist>,
    val recent: List<Long>,
    val whatsapp: List<Song> = emptyList(),
    /** Canciones en línea que ya se escucharon (no están en el teléfono) */
    val online: Map<Long, Song> = emptyMap(),
    val plays: Map<Long, Int> = emptyMap(),
    /** Las en línea que el usuario guardó en su biblioteca */
    val olib: Set<Long> = emptySet(),
)

sealed interface Sheet {
    data class SongMenu(val id: Long, val fromPlayer: Boolean) : Sheet
    data class Remove(val id: Long) : Sheet
    data class ConfirmHide(val ids: List<Long>) : Sheet
    data class ConfirmDelete(val ids: List<Long>) : Sheet
    data class Edit(val id: Long) : Sheet
    /** Corregir a mano una sugerencia del agente de nombres */
    data class NameEdit(val id: Long) : Sheet
    data object Sort : Sheet
    data object Speed : Sheet
    data object Timer : Sheet
    data object TimerClock : Sheet
    data object Theme : Sheet
    data class AddToList(val ids: List<Long>) : Sheet
    data class NewList(val ids: List<Long>) : Sheet
    data class PlMenu(val id: Long) : Sheet
    data class PlOrder(val id: Long) : Sheet
    data class PlRename(val id: Long) : Sheet
    data class PlDelete(val id: Long) : Sheet
    data class PlDeleteMany(val ids: List<Long>) : Sheet
    data class LyrAdd(val id: Long) : Sheet
    data class LyrEdit(val id: Long) : Sheet
    data class LyrSearch(val id: Long) : Sheet
    data object Battery : Sheet
    data object Style : Sheet
    data class LyrSend(val id: Long) : Sheet
    data class LyrQR(val id: Long) : Sheet
    data object LyrShareList : Sheet
    data object LyrRecv : Sheet
    data class LyrAssign(val raw: String, val ids: List<Long>) : Sheet
    data object PfxUnsaved : Sheet
    data object DesignSave : Sheet
    data object DesignAll : Sheet
    data object Learn : Sheet
    /** «Tus géneros»: elegir en qué géneros se enfoca el algoritmo */
    data object GenrePick : Sheet
    data object Cast : Sheet
    data object FocusMode : Sheet
    data object AutoDesign : Sheet
    data object AiModel : Sheet
    /** Guía de un tema: "ia" (letras e IA, con la elección del modelo) o "nombres". full = versión completa */
    data class Guide(val topic: String, val full: Boolean = false) : Sheet
    data object LyrColors : Sheet
    data object CoverQuick : Sheet
    data class SongColors(val id: Long) : Sheet
    data class DesignMenu(val id: Long) : Sheet
    data class DesignQR(val id: Long) : Sheet
    data class SongShare(val id: Long) : Sheet
    data object Alarm : Sheet
    data object Year : Sheet
    data object Update : Sheet
    data class WhatsNew(val version: String) : Sheet
}

/** Una línea en «Sincronizar letra»: el texto y el momento en que empieza (o null si falta marcarla). */
data class SyncLine(val text: String, val ms: Long?)

class MainVM(app: Application) : AndroidViewModel(app) {
    private val ctx get() = getApplication<Application>()

    // ---------- reproductor ----------
    var controller by mutableStateOf<MediaController?>(null); private set
    private var future: ListenableFuture<MediaController>? = null
    var curId by mutableStateOf<Long?>(null); private set
    var isPlaying by mutableStateOf(false); private set
    /** Cargando (una canción en línea que todavía no empieza a sonar) */
    var loading by mutableStateOf(false); private set
    /** Favoritas y listas: "all" todas · "local" solo del teléfono · "online" solo en línea */
    var src by mutableStateOf("all")
    /** Cuántos resultados hay en Descargar (para el tutorial) */
    var dlResults by mutableIntStateOf(0)
    var repeat by mutableIntStateOf(Store.loadRepeat()); private set
    var shuffle by mutableStateOf(Store.loadShuffle().first); private set
    var queue by mutableStateOf<List<Long>>(emptyList()); private set
    var curIndex by mutableIntStateOf(-1); private set
    var posMs by mutableLongStateOf(0L); private set
    var bufMs by mutableLongStateOf(0L); private set
    var durMs by mutableLongStateOf(0L); private set
    private var unshuffled: List<Long>? = Store.loadShuffle().second
    private fun saveShuffle() = Store.saveShuffle(shuffle, unshuffled)

    // ---------- interfaz ----------
    var screen by mutableStateOf("library")
    /** Descargar: álbum o artista abierto encima de la búsqueda (el último es el que se ve) */
    val dlStack = mutableStateListOf<com.jdct.reproductor.data.YtItem>()
    var tab by mutableStateOf("songs")
    var query by mutableStateOf("")
    /** ("artist", nombre) · ("album", nombre) · ("list", id) */
    var group by mutableStateOf<Pair<String, String>?>(null)
    var playerOpen by mutableStateOf(false)
    val pages = mutableStateListOf<String>()
    var sheet by mutableStateOf<Sheet?>(null)
    var selMode by mutableStateOf(false)
    val sel = mutableStateListOf<Long>()
    /** Canciones entre las que se elige fuera de la Biblioteca (p. ej. Descargar › Descargas): «Todas» marca estas */
    var selScope by mutableStateOf<List<Long>?>(null)
    /** listas elegidas (mantener presionada una lista en Biblioteca › Listas) */
    val selLists = mutableStateListOf<Long>()
    var lyrMode by mutableStateOf(false)
    var lyrSize by mutableIntStateOf(0)
    var fltKey by mutableStateOf("kb")
    var fltDesc by mutableStateOf(true)
    var pendingShuffle by mutableStateOf(false)
    val snack = SnackbarHostState()

    // ---------- bienvenida y recorrido guiado ----------
    var onbStep by mutableIntStateOf(-1)
    /** el paso de gestos empieza con todo apagado (una vez por cada inicio guiado) */
    var onbGestReset = false
    var tourStep by mutableIntStateOf(-1)
    var tourPaused by mutableStateOf(false)
    val tourRects = androidx.compose.runtime.mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>()

    var tour by mutableStateOf(tourFor("basico", "inter"))
    var tourTopic = "basico"
    /** Primera vez (recién instalada): el tutorial no se puede saltar, solo «Siguiente». */
    var tourFirst by mutableStateOf(false)
    /** Recorriendo el tutorial completo por capítulos */
    var inChapters by mutableStateOf(false)
    /** El tutorial se abrió desde Ajustes › Aprende a usar: al terminar se vuelve a esa lista */
    var fromLearn = false
    fun startTour(topic: String = "basico", chapter: Boolean = false, learn: Boolean = false) {
        // televisor: el recorrido guiado pide tocar partes de la pantalla; con el control remoto no se puede seguir
        if (com.jdct.reproductor.Tv.on(ctx)) {
            if (!Store.settings.value.onboarded) Store.updateSettings { it.copy(onboarded = true) }
            tourStep = -1; return
        }
        fromLearn = learn
        val s0 = Store.settings.value
        // tutorial completo la primera vez: se arma la lista de capítulos
        if (topic == "basico" && s0.tourFull && !s0.onboarded) {
            // si al inicio no hizo «Personalizar», va como capítulo después del reproductor
            val ch = if (onbGuided) FULL_CHAPTERS else FULL_CHAPTERS.flatMap { if (it == "reproductor") listOf(it, "personalizar") else listOf(it) }
            Store.updateSettings { it.copy(tourLeft = ch, tourTotal = ch.size) }; inChapters = true
        }
        else inChapters = chapter
        tourTopic = topic; tourFirst = !Store.settings.value.onboarded; tip = null
        tour = tourFor(topic, Store.settings.value.playerStyle); tourPaused = false; tourDir = 1; tourStep = 0
    }
    // Personalizar: categoría y sub-tema elegidos; animDemo hace que la portada muestre la animación elegida
    var pedCat by mutableStateOf("estilos")
    var pedSub by mutableIntStateOf(0)
    /** Personalizar interactivo: el panel solo aparece cuando tocas una parte del reproductor */
    var pedOpen by mutableStateOf(false)
    var animDemo by mutableIntStateOf(0)
    // Protector de pantalla (con el candado): se activa tras un rato sin tocar
    var saver by mutableStateOf(false)
    /** Mostrando el reproductor encima de la pantalla de bloqueo */
    var saverLock by mutableStateOf(false)
    /** Modo carro: botones gigantes */
    var carMode by mutableStateOf(false)
    var lastTouch = System.currentTimeMillis()
    // Consejos de primera vez
    var tip by mutableStateOf<String?>(null)
    /** La primera vez que entras a una opción: su mini tutorial (o una nota corta si no tiene). */
    fun tipOnce(k: String) {
        val st = Store.settings.value
        if (tourStep >= 0 || !st.onboarded || com.jdct.reproductor.Tv.on(ctx)) return   // en el televisor no salen consejos flotantes
        if (k !in MINI_TOURS && k !in TIPS) return
        if (k in st.tipsSeen) return
        Store.updateSettings { it.copy(tipsSeen = it.tipsSeen + k) }
        if (k in MINI_TOURS) startTour("mini_$k") else tip = k
    }
    // ---------- agente de letras ----------
    private val lyrTried = HashSet<Long>()
    /** Progreso de «Buscar letras de toda mi música» (null = no está buscando) */
    var lyrBatch by mutableStateOf<String?>(null)
    private var lyrJob: kotlinx.coroutines.Job? = null
    /** Ajuste rápido del tiempo de la letra (en el reproductor) y cuánto se ha movido */
    var lyrAdjust by mutableStateOf(false)
    var lyrMoved by mutableLongStateOf(0L)

    /** Mientras hay internet, deja guardadas las letras de lo que viene en la cola y de otras canciones del mismo artista:
     *  así después se ven aunque no tengas conexión. Va de a una, sin avisos, y nunca repite una que ya intentó. */
    private var prefetchJob: kotlinx.coroutines.Job? = null
    private fun prefetchLyrics(id: Long) {
        if (prefetchJob?.isActive == true || lyrJob != null) return
        val s = com.jdct.reproductor.data.Library.byId(id) ?: return
        val next = queue.drop(curIndex + 1).take(4).mapNotNull { com.jdct.reproductor.data.Library.byId(it) }
        val same = if (s.artist == "Artista desconocido") emptyList()
            else com.jdct.reproductor.data.Library.songs.value.filter { it.id != id && it.artist.equals(s.artist, true) }.take(6)
        val todo = (next + same).distinctBy { it.id }.filter { it.id !in lyrTried && it.id != id }
        if (todo.isEmpty()) return
        prefetchJob = viewModelScope.launch {
            for (x in todo) {
                if (LyricsRepo.rawOf(x.id).isNotBlank()) { lyrTried += x.id; continue }
                val raw = runCatching { LyricsRepo.autoFind(x) }.getOrNull()
                lyrTried += x.id
                if (raw != null && LyricsRepo.rawOf(x.id).isBlank()) LyricsRepo.save(x.id, raw)
                kotlinx.coroutines.delay(1500)
            }
        }
    }

    private fun autoLyricsFor(id: Long) {
        if (!Store.settings.value.autoLyrics) return
        prefetchLyrics(id)
        if (id in lyrTried || LyricsRepo.rawOf(id).isNotBlank()) return
        lyrTried += id
        val s = com.jdct.reproductor.data.Library.byId(id) ?: return
        viewModelScope.launch {
            val ai = Store.settings.value.aiAuto && com.jdct.reproductor.ai.AiLyrics.installed(ctx) != null
            val raw = runCatching { LyricsRepo.autoFind(s, ai) }.getOrNull() ?: return@launch
            if (LyricsRepo.rawOf(id).isNotBlank()) return@launch
            LyricsRepo.save(id, raw)
            val synced = LyricsRepo.parse(raw)?.synced == true
            if (curId == id) toast(when {
                synced -> "Encontré la letra de «${s.title}»"
                ai -> "Encontré la letra de «${s.title}» · la IA la está sincronizando"
                else -> "Encontré la letra (sin tiempos). Descarga la IA en Ajustes y se sincroniza sola"
            })
            // sin tiempos: la IA la sincroniza sola (si el modelo está descargado)
            aiAutoSync(s, raw)
        }
    }

    /** El agente: si la letra encontrada no tiene tiempos y hay modelo de IA, la sincroniza escuchando la canción. */
    private var aiAutoBusy = false
    private suspend fun aiAutoSync(s: com.jdct.reproductor.data.Song, raw: String, batch: Boolean = false) {
        if (!Store.settings.value.aiAuto || aiJob != null || aiAutoBusy) return
        if (!batch && curId != s.id) return
        val l = LyricsRepo.parse(raw) ?: return
        if (l.synced || com.jdct.reproductor.ai.AiLyrics.installed(ctx) == null) return
        aiAutoBusy = true
        val synced = try { runCatching { com.jdct.reproductor.ai.AiLyrics.syncExisting(ctx, s, l.text.lines()) }.getOrNull() } finally { aiAutoBusy = false } ?: return
        if (LyricsRepo.rawOf(s.id) == raw) { LyricsRepo.save(s.id, synced); if (curId == s.id) toast("La IA sincronizó la letra de «${s.title}»") }
    }

    // ---------- letras con IA (Whisper en el teléfono) ----------
    /** Texto de progreso mientras la IA trabaja (null = no está trabajando) */
    var aiBusy by mutableStateOf<String?>(null)
    /** Progreso de la descarga del modelo */
    var aiDl by mutableStateOf<String?>(null)
    var aiVer by mutableIntStateOf(0)
    private var aiJob: kotlinx.coroutines.Job? = null

    /** mode = "write" (escribir desde el audio) o "sync" (ubicar la letra que ya hay). Al terminar abre el editor para revisar. */
    fun aiRun(id: Long, mode: String) {
        val s = com.jdct.reproductor.data.Library.byId(id) ?: return
        if (com.jdct.reproductor.ai.AiLyrics.installed(ctx) == null) { sheet = Sheet.Guide("ia"); toast("Primero elige y descarga tu IA (una sola vez)"); return }
        if (aiJob != null) { toast("La IA ya está trabajando"); return }
        // si el agente estaba sincronizando otra canción por su cuenta, se detiene para darle paso a esta
        if (aiAutoBusy) com.jdct.reproductor.ai.AiLyrics.stop()
        val lines = if (mode == "sync") LyricsRepo.load(id)?.let { l -> if (l.synced) l.lines.map { it.text } else l.text.lines() } ?: emptyList() else emptyList()
        val label = if (mode == "sync" && lines.isNotEmpty()) "Escuchando y ubicando cada línea" else "Escuchando y escribiendo la letra"
        aiBusy = "$label…"
        aiJob = viewModelScope.launch {
            val poll = launch { while (true) { aiBusy = "$label… ${com.jdct.reproductor.ai.AiLyrics.progress()}%"; kotlinx.coroutines.delay(500) } }
            val res = runCatching {
                if (mode == "sync" && lines.isNotEmpty()) com.jdct.reproductor.ai.AiLyrics.syncExisting(ctx, s, lines)
                else com.jdct.reproductor.ai.AiLyrics.writeFromAudio(ctx, s)
            }
            poll.cancel()
            // detenido por la persona: no se muestra nada más
            if (!isActive || res.exceptionOrNull() is kotlinx.coroutines.CancellationException) return@launch
            aiBusy = null; aiJob = null
            res.onSuccess { raw ->
                if (raw == null) toast(if (mode == "sync") "No pude ubicar la letra en esta canción" else "No pude entender la letra de esta canción")
                else { openLyrEditor(id, "sync", raw); lyrFromAi = mode != "sync"; toast("Revisa la letra y toca «Guardar letra»") }
            }.onFailure { toast("No se pudo: " + (it.message ?: "error")) }
        }
    }
    /** «Detener»: corta el motor y cierra el aviso en el momento (no espera a que la IA termine). */
    fun aiStop() {
        com.jdct.reproductor.ai.AiLyrics.stop()
        aiJob?.cancel(); aiJob = null; aiBusy = null
        toast("IA detenida")
    }
    fun aiDownload(m: com.jdct.reproductor.ai.AiModel) {
        if (aiDl != null) return
        viewModelScope.launch {
            aiDl = "0 %"
            runCatching { com.jdct.reproductor.ai.AiLyrics.download(ctx, m) { p -> aiDl = "$p %" } }
                .onSuccess { toast("Modelo «${m.label}» listo") }
                .onFailure { toast("No se pudo descargar. Revisa tu internet") }
            aiDl = null; aiVer++
        }
    }

    /** Busca y guarda las letras de todas las canciones que no tienen (o lo detiene si ya está buscando). */
    fun findAllLyrics(songs: List<com.jdct.reproductor.data.Song>) {
        lyrJob?.let { it.cancel(); lyrJob = null; lyrBatch = null; com.jdct.reproductor.Notify.cancel(ctx, com.jdct.reproductor.Notify.LYRICS); toast("Búsqueda detenida"); return }
        val todo = songs.filter { LyricsRepo.rawOf(it.id).isBlank() }
        if (todo.isEmpty()) { toast("Todas tus canciones ya tienen letra"); return }
        lyrJob = viewModelScope.launch {
            var found = 0
            todo.forEachIndexed { i, s ->
                lyrBatch = "${i + 1} de ${todo.size}"
                if (i % 3 == 0) com.jdct.reproductor.Notify.progress(ctx, com.jdct.reproductor.Notify.LYRICS, "Buscando letras de tu música", i, todo.size, "settings")
                val raw = runCatching { LyricsRepo.autoFind(s) }.getOrNull()
                if (raw != null && LyricsRepo.rawOf(s.id).isBlank()) { LyricsRepo.save(s.id, raw); found++; aiAutoSync(s, raw, batch = true) }
                lyrTried += s.id
            }
            lyrBatch = null; lyrJob = null
            toast("Listo: encontré $found de ${todo.size} letras")
            com.jdct.reproductor.Notify.done(ctx, com.jdct.reproductor.Notify.LYRICS, "Terminé de buscar letras", "Encontré $found de ${todo.size}. Ya quedan guardadas para usarlas sin internet", "settings")
        }
    }

    // ---------- agente de nombres ----------
    data class NameFix(val id: Long, val oldTitle: String, val oldArtist: String, val newTitle: String, val newArtist: String, val verified: Boolean)
    val nameFixes = androidx.compose.runtime.mutableStateListOf<NameFix>()
    val nameFixOn = androidx.compose.runtime.mutableStateListOf<Long>()
    var nameBatch by mutableStateOf<String?>(null)
    private var nameJob: kotlinx.coroutines.Job? = null

    /** Pausado: (revisadas, total). Se puede continuar desde ahí. */
    var namePausedAt by mutableStateOf<Pair<Int, Int>?>(null)
    private var nameTodo: List<com.jdct.reproductor.data.Song> = emptyList()
    private var nameIx = 0
    fun pauseNameFixes() {
        nameJob?.cancel(); nameJob = null; nameBatch = null
        com.jdct.reproductor.Notify.cancel(ctx, com.jdct.reproductor.Notify.NAMES)
        if (nameTodo.isNotEmpty()) namePausedAt = nameIx to nameTodo.size
    }
    private fun openNames() { if (pages.lastOrNull() != "names") { sheet = null; pages.add("names") } }
    fun showNameFixes() = openNames()
    /** Corregida a mano: queda marcada para aplicar */
    fun editNameFix(id: Long, title: String, artist: String) {
        val i = nameFixes.indexOfFirst { it.id == id }; if (i < 0) return
        nameFixes[i] = nameFixes[i].copy(newTitle = title.trim(), newArtist = artist.trim())
        if (id !in nameFixOn) nameFixOn += id
        sheet = null
    }
    /** Ya está como la quieres: sale de la lista y no se vuelve a sugerir */
    fun skipNameFix(id: Long) {
        nameFixes.removeAll { it.id == id }; nameFixOn.remove(id)
        Store.updateSettings { it.copy(nameSkip = it.nameSkip + id) }
        toast("No la vuelvo a sugerir", "Deshacer") { Store.updateSettings { it.copy(nameSkip = it.nameSkip - id) } }
    }

    /** Revisa los nombres de la música y propone cómo arreglarlos (con internet, los verifica por nombre y duración).
     *  Lo encontrado aparece en la lista mientras busca; se puede pausar y continuar donde quedó. */
    fun findNameFixes(songs: List<com.jdct.reproductor.data.Song>, resume: Boolean = false) {
        if (nameJob != null) { pauseNameFixes(); return }
        if (!resume || nameTodo.isEmpty()) {
            // todas las que no cambiaste a mano (las que ya revisó MusicBrainz quedan guardadas y van rápido)
            val ov = Store.overrides.value
            val skip = Store.settings.value.nameSkip
            nameTodo = songs.filter { ov[it.id] == null && it.id !in skip }; nameIx = 0
            nameFixes.clear(); nameFixOn.clear()
        }
        namePausedAt = null
        if (nameTodo.isEmpty()) { openNames(); return }
        nameJob = viewModelScope.launch {
            while (nameIx < nameTodo.size) {
                nameBatch = "${nameIx + 1} de ${nameTodo.size}"
                // si sales de la app sigue revisando y lo muestra en una notificación
                if (nameIx % 3 == 0) com.jdct.reproductor.Notify.progress(ctx, com.jdct.reproductor.Notify.NAMES, "Revisando los nombres de tu música", nameIx, nameTodo.size, "names")
                val f = checkName(nameTodo[nameIx])
                if (f != null && nameFixes.none { it.id == f.id }) {
                    // se agregan al final: la lista no se mueve mientras la estás viendo (las verificadas vienen marcadas)
                    nameFixes += f; if (f.verified) nameFixOn += f.id
                }
                nameIx++
            }
            nameBatch = null; nameJob = null; nameTodo = emptyList(); nameIx = 0
            // al terminar, las verificadas primero (solo si no la estás viendo, para no moverla)
            if (pages.lastOrNull() != "names") { val sorted = nameFixes.sortedByDescending { it.verified }; nameFixes.clear(); nameFixes.addAll(sorted) }
            toast(if (nameFixes.isEmpty()) "Revisé tu música: los nombres están bien" else "Listo: ${nameFixes.size} nombres para revisar")
            com.jdct.reproductor.Notify.done(ctx, com.jdct.reproductor.Notify.NAMES, "Terminé de revisar los nombres",
                if (nameFixes.isEmpty()) "Todos los nombres están bien" else "${nameFixes.size} nombres para revisar. Toca para verlos", "names")
            openNames()
        }
    }

    /** Una canción: nombre oficial (MusicBrainz) o, si se ve mal, una limpieza verificada con internet. */
    private suspend fun checkName(s: com.jdct.reproductor.data.Song): NameFix? {
        val nc = com.jdct.reproductor.data.NameClean
        // 1) MusicBrainz: nombre oficial con acentos y todos los artistas (solo si coinciden nombre, artista y duración)
        val mb = runCatching { com.jdct.reproductor.data.MusicBrainz.match(s) }.getOrNull()
        if (mb != null) {
            val t = if (mb.title.equals(s.title, true)) s.title else mb.title
            // nunca se quita un artista que tu archivo ya tenía (MusicBrainz a veces no los tiene todos)
            val official = nc.allArtists("", mb.artist)
            val missing = nc.allArtists(s.title, s.artist).filter { x -> !nc.isUploader(x) && official.none { o -> nc.titleSim(o, x) >= 0.6 } }
            val full = if (missing.isEmpty()) mb.artist else mb.artist + ", " + missing.joinToString(", ")
            val a = if (full.equals(s.artist, true)) s.artist else full
            return if (t != s.title || a != s.artist) NameFix(s.id, s.title, s.artist, t, a, true) else null
        }
        // 2) si no está en MusicBrainz: las reglas de siempre (solo nombres que se ven mal)
        if (!nc.looksBad(s.title, s.artist)) return null
        val guess = nc.variants(s.title, s.artist).firstOrNull() ?: return null
        var t = guess.first; var a = guess.second; var ok = false
        // conservar a los invitados («feat.») que la limpieza quitó del título
        val feats = nc.featured(s.title, "")
        if (feats.isNotEmpty() && feats.none { t.contains(it, true) }) t = "$t (feat. ${feats.joinToString(", ")})"
        // verificar con internet: una canción real con nombre parecido y la misma duración
        val r = runCatching { LyricsRepo.smartSearch(s.title, s.artist, s.durationMs) }.getOrNull()?.firstOrNull()
        if (r != null && nc.sameLength(r, s.durationMs) && nc.titleSim(r.title, t) >= 0.6) { t = r.title; a = r.artist; ok = true }
        if (a.isBlank()) a = s.artist
        return if (t.isNotBlank() && (!t.equals(s.title, true) || !a.equals(s.artist, true))) NameFix(s.id, s.title, s.artist, t, a, ok) else null
    }

    /** Cómo estaban antes del último arreglo (para «Deshacer»). */
    var nameUndo by mutableStateOf<List<Pair<Long, com.jdct.reproductor.data.Override?>>?>(null)
    fun undoNameFixes() {
        val u = nameUndo ?: return
        u.forEach { (id, o) -> if (o == null) Store.removeOverride(id) else Store.setOverride(id, o) }
        nameUndo = null
        toast("Devolví ${u.size} nombres a como estaban")
    }
    fun applyNameFixes() {
        val chosen = nameFixes.filter { it.id in nameFixOn }
        nameUndo = chosen.map { it.id to Store.overrides.value[it.id] }
        chosen.forEach { f -> Store.setOverride(f.id, com.jdct.reproductor.data.Override(title = f.newTitle, artist = f.newArtist, album = Store.overrides.value[f.id]?.album)) }
        // las que no elegiste siguen en la lista (por si quieres volver a verlas)
        nameFixes.removeAll { it.id in nameFixOn }; nameFixOn.clear()
        if (nameFixes.isEmpty() && nameJob == null && pages.lastOrNull() == "names") pages.removeAt(pages.lastIndex)
        toast("Arreglé ${chosen.size} nombres", "Deshacer") { undoNameFixes() }
    }

    /** Mueve la letra de lo que suena: + la retrasa, − la adelanta. */
    fun lyrNudgeAll(ms: Long) {
        val id = curId ?: return
        if (LyricsRepo.shift(id, ms)) lyrMoved += ms
    }

    /** Comparte la canción como imagen (con la línea de la letra que suena, si hay). */
    fun shareImage(id: Long) {
        val s = com.jdct.reproductor.data.Library.byId(id) ?: return
        val pos = if (id == curId) posMs else -1L
        viewModelScope.launch {
            val line = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val l = LyricsRepo.load(id)
                if (l != null && l.synced && pos >= 0) l.lines.lastOrNull { it.ms <= pos + 150 }?.text?.takeIf { it.isNotBlank() } else null
            }
            runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { com.jdct.reproductor.data.ShareCard.share(ctx, s, line) } }
                .onFailure { toast("No se pudo crear la imagen") }
        }
    }
    fun useDesign(dz: com.jdct.reproductor.data.Design) {
        var p = dz.pfx
        if (p.bgKind == "image" && !com.jdct.reproductor.data.BgImages.has(ctx, null)) p = p.copy(bgKind = "cover")
        Store.updateSettings { it.copy(pfx = p.copy(bgVer = it.pfx.bgVer), playerStyle = dz.style) }
    }
    var tourMark: Any? = null
    var searching by mutableStateOf(false)
    var pfxTab by mutableStateOf("portada")
    /** 1 = avanzando, -1 = retrocediendo (para saltar pasos que ya no aplican) */
    var tourDir = 1
    fun tourNext() {
        tour.getOrNull(tourStep)?.after?.invoke(this); tourDir = 1
        // el último paso de un mini tutorial lo termina
        if (tourStep >= tour.lastIndex) { if (tourStep >= 0) endTour(); return }
        tourStep++
    }
    fun tourPrev() { tour.getOrNull(tourStep)?.after?.invoke(this); tourDir = -1; if (tourStep > 0) tourStep-- }
    /** Temas que siguen (tutorial completo): al terminar uno empieza el siguiente. */
    private val tourChain = ArrayList<String>()
    /** Capítulo n (1..total) del tutorial completo que se está viendo */
    fun chapterNum() = Store.settings.value.tourTotal - Store.settings.value.tourLeft.size + 1
    /** Hizo «Personalizar» en el inicio guiado (entonces no se repite como capítulo) */
    var onbGuided = false
    /** Sigue con el capítulo que falta (también desde Ajustes › Aprende a usar) */
    fun resumeChapters() {
        val next = Store.settings.value.tourLeft.firstOrNull() ?: return
        sheet = null; startTour(next, chapter = true)
    }
    /** done = terminó el capítulo; goOn = empieza el siguiente ya (si no, queda para después) */
    fun endTour(done: Boolean = true, goOn: Boolean = true) {
        tour.getOrNull(tourStep)?.after?.invoke(this)
        tourStep = -1; tourFirst = false
        if (inChapters) {
            if (done) Store.updateSettings { s -> s.copy(tourLeft = s.tourLeft.filterNot { it == tourTopic }) }
            val left = Store.settings.value.tourLeft
            inChapters = false
            Store.updateSettings { it.copy(onboarded = true) }
            if ("pfx" in pages) pfxRevertQuiet()   // capítulo Personalizar saltado sin guardar: queda como estaba
            pages.clear(); sheet = null; lyrMode = false; lyrFull = false
            // si sigue el próximo capítulo no se pasa por la biblioteca (se veía un salto): el capítulo va directo a su pantalla
            if (left.isNotEmpty() && done && goOn) viewModelScope.launch { kotlinx.coroutines.delay(350); startTour(left.first(), chapter = true) }
            else {
                playerOpen = false; screen = "library"
                // el final del tutorial completo ya lo dice la tarjeta; solo se avisa si quedó pendiente
                if (left.isNotEmpty()) toast("Puedes seguir cuando quieras en Ajustes › Aprende a usar")
            }
            return
        }
        if (fromLearn) {
            fromLearn = false
            // si quedó Personalizar abierto sin guardar (por «Saltar»), se deja como estaba
            if ("pfx" in pages) pfxRevertQuiet()
            playerOpen = false; pages.clear(); lyrMode = false; lyrFull = false; searching = false; query = ""
            screen = "settings"
            Store.updateSettings { it.copy(onboarded = true) }
            viewModelScope.launch { kotlinx.coroutines.delay(300); if (tourStep < 0) sheet = Sheet.Learn }
            return
        }
        if (tourTopic == "basico") {
            playerOpen = false; pages.clear(); sheet = null; screen = "library"
            // tutorial completo: después de lo básico siguen las demás partes
        }
        Store.updateSettings { it.copy(onboarded = true) }
        if (tourChain.isNotEmpty()) {
            val next = tourChain.removeAt(0)
            toast("Sigue: " + (TOUR_TOPICS[next] ?: next))
            viewModelScope.launch { kotlinx.coroutines.delay(900); startTour(next) }
        }
    }
    /** Lleva la app a la pantalla del paso actual. */
    fun tourGo() {
        val st = tour.getOrNull(tourStep) ?: return
        if (st.place == "here") return
        pages.clear(); sheet = null; selMode = false; sel.clear(); searching = false; query = ""
        if (st.place != "player") { lyrMode = false; lyrFull = false }
        when (st.place) {
            "pfx" -> { screen = "library"; playerOpen = curId != null; pages.add("pfx") }
            "player" -> { screen = "library"; playerOpen = curId != null }
            "settings" -> { playerOpen = false; screen = "settings" }
            else -> { playerOpen = false; screen = "library"; tab = "songs"; group = null }
        }
    }

    // Pedidos que la Activity resuelve (necesitan ventanas del sistema)
    var deleteRequest by mutableStateOf<List<Long>?>(null)
    /** Foto de fondo: id de la canción, o 0 para el fondo de todas */
    var bgRequest by mutableStateOf<Long?>(null)
    var scanRequest by mutableStateOf(false)
    var lrcRecvRequest by mutableStateOf(false)
    /** Archivo de letra que llegó (abrir con Música o elegido en «Recibir letra») */
    var pendingLrcUri by mutableStateOf<android.net.Uri?>(null)
    /** Enlace de YouTube compartido a la app: Descargar lo busca al abrirse */
    var sharedLink by mutableStateOf<String?>(null)
    /** y además que empiece a sonar («Escuchar ahora» en la ventana de Compartir) */
    var sharedPlay = false
    /** Partes de QR leídas (para letras que vienen en varios códigos) */
    val scanParts = androidx.compose.runtime.mutableStateMapOf<Int, String>()
    var scanTotal by mutableIntStateOf(0)
    /** Se abrió el reproductor desde «Ver en grande» de Personalizar */
    var fromPfx by mutableStateOf(false)
    var lyrFull by mutableStateOf(false)
    /** el menú ⋮ de la letra (en el televisor se abre con ▼, porque el control no llega al botón) */
    var lyrMenu by mutableStateOf(false)
    /** la letra tiene el foco del control (para devolvérselo cuando se vuelve a armar, p. ej. al ir a pantalla completa) */
    var lyrFocused = false
    /** devolverle el foco a la letra la próxima vez que se arme (al entrar o salir de pantalla completa) */
    var lyrRefocus = false
    var bgVersion by mutableIntStateOf(0)

    // ---------- letra: una sola pantalla (✎ Texto + ⏱ Sincronizar) ----------
    var syncId by mutableStateOf<Long?>(null)
    val syncLines = mutableStateListOf<SyncLine>()
    /** Línea elegida: «Marcar» le pone el momento actual */
    var syncI by mutableIntStateOf(0)
    var lyrEdMode by mutableStateOf("text")
    var lyrEdText by mutableStateOf("")
    var syncSlow by mutableStateOf(false)
    private val syncHist = ArrayList<Pair<List<Long?>, Int>>()

    private fun lrcT(ms: Long): String { val m = ms / 60000; val s = (ms % 60000) / 1000.0; return "%02d:%05.2f".format(java.util.Locale.US, m, s) }
    /** Las líneas marcadas se muestran con su tiempo [mm:ss.xx] para poder corregirlo escribiendo. */
    private fun linesToText() = syncLines.joinToString("\n") { (it.ms?.let { m -> "[" + lrcT(m) + "]" } ?: "") + it.text }
    private val timeTag = Regex("""^\[(\d{1,3}):(\d{1,2}(?:[.:]\d{1,3})?)]\s*""")

    /** Pasa el texto a líneas: lee tiempos escritos ([00:09.52]…) y conserva los de las líneas que no cambiaron. */
    fun textToLines() {
        val old = syncLines.toList(); val used = HashSet<Int>()
        val out = lyrEdText.lines().map { it.trim() }.filter { it.isNotEmpty() && !Regex("""^\[[a-zA-Z]+:.*]$""").matches(it) }.mapIndexed { i, line ->
            val m = timeTag.find(line)
            if (m != null) SyncLine(line.substring(m.range.last + 1).trim(), m.groupValues[1].toLong() * 60000 + (m.groupValues[2].replace(':', '.').toDouble() * 1000).toLong())
            else {
                var t: Long? = null
                if (i < old.size && old[i].text == line && i !in used) { t = old[i].ms; used += i }
                else { val k = old.indices.firstOrNull { it !in used && old[it].text == line }; if (k != null) { t = old[k].ms; used += k } }
                SyncLine(line, t)
            }
        }
        syncLines.clear(); syncLines.addAll(out)
        syncI = syncLines.indexOfFirst { it.ms == null }.coerceAtLeast(0)
    }

    /** Abre la pantalla de la letra con lo que ya tenga (texto y tiempos). */
    /** La letra del editor la escribió la IA (se muestra el aviso «ya puso los tiempos»). */
    var lyrFromAi by mutableStateOf(false)

    /**
     * «Volver a ubicar con IA»: la IA escucha otra vez la canción, pero ya sabe qué palabras buscar
     * (las del editor, aunque las hayas corregido), así que los tiempos quedan más exactos.
     */
    fun aiRelocate() {
        val id = syncId ?: return
        val s = com.jdct.reproductor.data.Library.byId(id) ?: return
        if (com.jdct.reproductor.ai.AiLyrics.installed(ctx) == null) { sheet = Sheet.Guide("ia"); return }
        if (aiJob != null) { toast("La IA ya está trabajando"); return }
        if (lyrEdMode == "text") textToLines()
        val voice = Regex("""^\{(\d)\}\s*""")
        val rows = syncLines.filter { it.text.isNotBlank() }
        if (rows.size < 2) { toast("Primero escribe la letra"); return }
        val clean = rows.map { it.text.replace(voice, "").trim() }
        val label = "Ubicando tu letra con IA"
        aiBusy = "$label…"
        aiJob = viewModelScope.launch {
            val poll = launch { while (true) { aiBusy = "$label… ${com.jdct.reproductor.ai.AiLyrics.progress()}%"; kotlinx.coroutines.delay(500) } }
            val res = runCatching { com.jdct.reproductor.ai.AiLyrics.syncExisting(ctx, s, clean, precise = true) }
            poll.cancel()
            if (!isActive || res.exceptionOrNull() is kotlinx.coroutines.CancellationException) return@launch
            aiBusy = null; aiJob = null
            val parsed = res.getOrNull()?.let { LyricsRepo.parse(it) }
            if (parsed == null || parsed.lines.size != rows.size) { toast("No pude ubicar la letra en esta canción"); return@launch }
            push()
            // misma letra (con sus voces), tiempos nuevos
            val out = rows.mapIndexed { i, r -> r.copy(ms = parsed.lines[i].ms) }
            syncLines.clear(); syncLines.addAll(out)
            syncI = 0; lyrEdMode = "sync"; lyrFromAi = false
            toast("Listo: la IA ubicó tu letra. Revísala y toca «Guardar letra»")
        }
    }

    fun openLyrEditor(id: Long, mode: String? = null, raw: String = LyricsRepo.rawOf(id)) {
        lyrFromAi = false
        val l = LyricsRepo.parse(raw)
        syncId = id; syncLines.clear(); syncHist.clear()
        if (l != null) {
            if (l.synced) syncLines.addAll(l.lines.map { SyncLine(if (it.voice > 0) "{${it.voice}} ${it.text}" else it.text, it.ms) })
            else syncLines.addAll(l.text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { SyncLine(it, null) })
        }
        lyrEdText = linesToText()
        syncI = syncLines.indexOfFirst { it.ms == null }.coerceAtLeast(0)
        lyrEdMode = mode ?: if (syncLines.isEmpty()) "text" else "sync"
        lyrMode = false; lyrFull = false; sheet = null
        if (pages.lastOrNull() != "lyr") openPage("lyr")
    }
    fun lyrSetMode(m: String) {
        if (lyrEdMode == "text") textToLines() else if (m == "text") lyrEdText = linesToText()
        lyrEdMode = m
    }
    private fun push() { syncHist += syncLines.map { it.ms } to syncI; if (syncHist.size > 80) syncHist.removeAt(0) }
    fun syncMark() {
        if (syncI >= syncLines.size) return
        push(); syncLines[syncI] = syncLines[syncI].copy(ms = controller?.currentPosition ?: posMs); syncI++
    }
    fun syncPick(i: Int) { syncI = i }
    fun syncNudge(ms: Long) { val l = syncLines.getOrNull(syncI) ?: return; val t = l.ms ?: return; push(); syncLines[syncI] = l.copy(ms = (t + ms).coerceAtLeast(0)) }
    /** Marca quién canta la línea (0 = sin marcar). Se guarda como «{2}» al inicio del texto. */
    fun syncVoice(i: Int, v: Int) {
        val l = syncLines.getOrNull(i) ?: return
        val txt = com.jdct.reproductor.data.splitVoice(l.text).second
        push(); syncLines[i] = l.copy(text = if (v > 0) "{$v} $txt" else txt)
    }
    fun syncClear(i: Int) { val l = syncLines.getOrNull(i) ?: return; push(); syncLines[i] = l.copy(ms = null) }
    fun syncPlayLine(i: Int) { val t = syncLines.getOrNull(i)?.ms ?: return; seek((t - 500).coerceAtLeast(0)); controller?.play() }
    fun syncUndo() {
        val h = syncHist.removeLastOrNull() ?: run { toast("No hay nada que deshacer"); return }
        h.first.forEachIndexed { k, t -> if (k < syncLines.size) syncLines[k] = syncLines[k].copy(ms = t) }
        syncI = h.second
    }
    fun syncShift(ms: Long) { push(); for (i in syncLines.indices) syncLines[i].ms?.let { syncLines[i] = syncLines[i].copy(ms = (it + ms).coerceAtLeast(0)) } }
    fun syncJump(ms: Long) { val c = controller ?: return; val p = (c.currentPosition + ms).coerceIn(0, durMs.coerceAtLeast(0)); c.seekTo(p); posMs = p }
    fun toggleSlow() {
        syncSlow = !syncSlow
        controller?.setPlaybackSpeed(Store.settings.value.speed * if (syncSlow) 0.75f else 1f)
    }
    /** Al salir de la pantalla de la letra vuelve la velocidad normal. */
    fun leaveLyrEditor() {
        if (syncSlow) { syncSlow = false; controller?.setPlaybackSpeed(Store.settings.value.speed) }
        syncId = null
    }
    fun syncSave() {
        val id = syncId ?: return
        if (lyrEdMode == "text") textToLines()
        val done = syncLines.filter { it.ms != null }
        val msg: String
        if (done.isEmpty()) {
            val txt = syncLines.joinToString("\n") { it.text }
            if (txt.isBlank()) { toast("La letra está vacía"); return }
            LyricsRepo.save(id, txt); msg = "Letra guardada (sin tiempos)"
        } else {
            LyricsRepo.save(id, done.sortedBy { it.ms }.joinToString("\n") { "[" + lrcT(it.ms!!) + "]" + it.text })
            val miss = syncLines.size - done.size
            msg = if (miss > 0) "Letra sincronizada (faltaron $miss líneas)" else "¡Letra sincronizada!"
        }
        leaveLyrEditor()
        if (pages.lastOrNull() == "lyr") pages.removeAt(pages.lastIndex)
        lyrMode = true
        toast(msg)
    }
    fun lyrRemove() {
        val id = syncId ?: return
        LyricsRepo.save(id, null); leaveLyrEditor()
        if (pages.lastOrNull() == "lyr") pages.removeAt(pages.lastIndex)
        toast("Letra quitada")
    }

    // ---------- Personalizar: Guardar / Descartar ----------
    private var pfxSnap: Pair<com.jdct.reproductor.data.Pfx, String>? = null
    fun openPfx() { if (pfxSnap == null) Store.settings.value.let { pfxSnap = it.pfx to it.playerStyle }; openPage("pfx") }
    fun pfxDirty(): Boolean { val s = pfxSnap ?: return false; val st = Store.settings.value; return st.pfx != s.first || st.playerStyle != s.second }
    /** El recorrido deja Personalizar como estaba. */
    fun pfxRevertQuiet() { pfxSnap?.let { (p, st) -> Store.updateSettings { it.copy(pfx = p, playerStyle = st) } }; pfxSnap = null }
    // ---------- Personalizar paso a paso: recorre en orden cada parte del reproductor ----------
    /** (categoría, sub-tema) en orden; vacío = no hay paso a paso */
    var guide by mutableStateOf<List<Pair<String, String>>>(emptyList())
    /** Sube cuando tocan fuera del panel sin tocar «Listo» (el botón da un salto para que lo vean) */
    var pedNudge by mutableIntStateOf(0)
    var guideIx by mutableIntStateOf(-1)
    /** paso del inicio guiado desde el que se empezó (-1 = desde Personalizar) */
    private var guideFrom = -1
    val guiding get() = guideIx >= 0 && guide.isNotEmpty()

    /** basic = solo lo esencial (unos 8 pasos); si no, todas las opciones. */
    fun startGuide(fromOnb: Int = -1, basic: Boolean = true) {
        val st = Store.settings.value.playerStyle
        val cats = pedCats(st).map { it.first }
        guide = listOf("portada", "efectos", "texto", "barra", "botones", "fondo").filter { it in cats }
            .flatMap { c -> pedSubs(c, st).map { c to it } }
            // los gestos ya se eligieron en el inicio guiado: no se vuelven a preguntar
            .filterNot { fromOnb >= 0 && it == ("portada" to "Gestos") }
            .filter { !basic || "${it.first}/${it.second}" in setOf("portada/Forma", "portada/Tamaño", "efectos/Alrededor", "efectos/Color", "texto/Color del título", "texto/Color de la letra", "texto/Debajo del título", "texto/Karaoke", "barra/Color", "botones/Movimiento", "botones/Color del play", "fondo/Qué se ve", "efectos/Qué se ve") }
            .let { g ->
                // el tamaño de la portada va después de los efectos: así se ajusta viendo lo que hay alrededor
                val size = "portada" to "Tamaño"
                val lastFx = g.indexOfLast { it.first == "efectos" }
                if (lastFx < 0 || size !in g) g else (g - size).toMutableList().apply { add(indexOfLast { it.first == "efectos" } + 1, size) }
            }
            // el fondo (en Futurista va dentro de «Fondo y efectos») se deja para el final, como en los demás estilos
            .let { g -> g.filterNot { it.first == "efectos" && it.second in FONDO_SUBS } + g.filter { it.first == "efectos" && it.second in FONDO_SUBS } }
        guideFrom = fromOnb; guideIx = 0; guideCatSaid = null
        if (fromOnb >= 0) onbGuided = true
        tip = null; if (fromOnb >= 0) playerOpen = false   // desde el reproductor: al terminar vuelve a él
        if (pages.lastOrNull() != "pfx") {
            if (pfxSnap == null) Store.settings.value.let { pfxSnap = it.pfx to it.playerStyle }
            pages.add("pfx")   // sin mini tutorial: el paso a paso ya explica
        }
        // el inicio guiado se quita cuando Personalizar ya terminó de entrar: así no se ve la biblioteca un instante
        if (fromOnb >= 0) viewModelScope.launch { kotlinx.coroutines.delay(450); if (guideFrom == fromOnb) onbStep = -1 }
        applyGuide()
    }
    private var guideCatSaid: String? = null
    private fun applyGuide() {
        val (c, s) = guide.getOrNull(guideIx) ?: return
        // narrador (solo en el inicio guiado): una frase al pasar a otra parte, no en cada opción
        if (guideFrom >= 0 && c != guideCatSaid) {
            val label = pedCats(Store.settings.value.playerStyle).firstOrNull { it.first == c }?.second ?: c
            Narrator.say(ctx, if (guideCatSaid == null) "Vamos a armar tu reproductor. Elige una opción y mira cómo cambia. Primero: ${label.lowercase()}."
                else "Ahora: ${label.lowercase()}.", isPlaying)
            guideCatSaid = c
        }
        pedCat = c; pedSub = pedSubs(c, Store.settings.value.playerStyle).indexOf(s).coerceAtLeast(0); pedOpen = true
    }
    fun guideNext() { if (guideIx < guide.size - 1) { guideIx++; applyGuide() } else guideEnd(true) }
    /** salta lo que queda de esta parte (por ejemplo, todo lo de la portada) */
    fun guideSkipPart() {
        val c = guide.getOrNull(guideIx)?.first ?: return
        val nx = (guideIx until guide.size).firstOrNull { guide[it].first != c }
        if (nx == null) guideEnd(true) else { guideIx = nx; applyGuide() }
    }
    fun guidePrev() { if (guideIx > 0) { guideIx--; applyGuide() } else guideEnd(false) }
    /** done = terminó (guarda y, si venía del inicio guiado, empieza el recorrido); si no, vuelve a donde estaba */
    fun guideEnd(done: Boolean) {
        val from = guideFrom
        guideIx = -1; guide = emptyList(); guideFrom = -1; pedOpen = false
        if (from >= 0) {
            pfxSnap = null
            if (pages.lastOrNull() == "pfx") pages.removeAt(pages.lastIndex)
            if (done) {
                // primero se cierra Personalizar; el recorrido empieza cuando ya se ve la biblioteca
                pages.clear(); playerOpen = false; fromPfx = false
                // sin aviso aquí: tapaba el título «Música» justo cuando empieza el recorrido
                viewModelScope.launch { kotlinx.coroutines.delay(700); startTour("basico") }
            } else { onbStep = from; onbGuided = false }
        } else if (done) pfxSave()
    }

    fun pfxSave() { pfxSnap = null; if (pages.lastOrNull() == "pfx") pages.removeAt(pages.lastIndex); toast("Cambios guardados") }
    fun pfxDiscard() {
        pfxSnap?.let { (p, st) -> Store.updateSettings { it.copy(pfx = p, playerStyle = st) } }
        pfxSnap = null; sheet = null
        if (pages.lastOrNull() == "pfx") pages.removeAt(pages.lastIndex)
        toast("Cambios descartados")
    }

    // ---------- recibir letras ----------
    /** Pone sola la letra en su canción; si no está segura, pregunta. */
    fun receiveLyrics(raw: String, name: String, songs: List<Song>) {
        if (LyricsRepo.parse(raw) == null) { toast("Eso no tiene letra"); return }
        val m = LyricShare.match(raw, name, songs)
        if (m.isNotEmpty() && (m.size == 1 || m[0].second > m[1].second)) {
            LyricsRepo.save(m[0].first.id, raw)
            if (curId == m[0].first.id) lyrMode = true
            toast("Letra agregada a «" + m[0].first.title + "»")
        } else sheet = Sheet.LyrAssign(raw, (if (m.isNotEmpty()) m.map { it.first } else songs).take(40).map { it.id })
    }
    /** Diseño recibido por código QR («MD1:…»): se agrega a «Mis diseños». */
    fun receiveDesign(t: String) {
        val raw = LyricShare.unpack(t.trim().removePrefix("MD1:"))
        val ok = raw != null && runCatching {
            val o = org.json.JSONObject(raw)
            var p = Store.pfxFromJson(o.optJSONObject("p"))
            if (p.bgKind == "image") p = p.copy(bgKind = "cover")
            val n = o.optString("n", "Diseño").take(24)
            Store.updateSettings { it.copy(designs = it.designs + com.jdct.reproductor.data.Design(System.currentTimeMillis(), "$n (recibido)", p, o.optString("st", "futur"))) }
            pedCat = "estilos"; pedSub = pedSubs("estilos", Store.settings.value.playerStyle).indexOf("Personalizados").coerceAtLeast(0); pedOpen = true
            toast("Diseño «$n» recibido")
        }.isSuccess
        if (!ok) toast("No se pudo leer el código")
    }

    fun onScanned(text: String?, songs: List<Song>) {
        if (text != null && text.trim().startsWith("MD1:")) { receiveDesign(text); return }
        // el código QR de una canción que compartió otra persona
        if (text != null && openLink(text)) return
        val ch = text?.let { LyricShare.parseChunk(it) }
        if (ch == null) { if (text != null) toast("Ese código no es de Música"); scanParts.clear(); scanTotal = 0; return }
        if (scanTotal != ch.second) { scanParts.clear(); scanTotal = ch.second }
        scanParts[ch.first] = ch.third
        if (scanParts.size < scanTotal) { toast("Código " + scanParts.size + " de " + scanTotal + " leído. Escanea el siguiente"); scanRequest = true; return }
        val raw = LyricShare.qrDecode(scanParts.toMap())
        scanParts.clear(); scanTotal = 0
        if (raw == null) toast("No se pudo leer el código") else receiveLyrics(raw, "qr.lrc", songs)
    }

    /** Cola deslizada desde abajo en el reproductor: 0 cerrada · 1 a media pantalla · 2 completa */
    var qPanel by mutableStateOf(0)
    fun closePlayer() {
        playerOpen = false; lyrFull = false; qPanel = 0
        if (fromPfx) { fromPfx = false; pages.add("pfx") }
    }
    var coverRequest by mutableStateOf<Long?>(null)
    var lrcFileRequest by mutableStateOf<Long?>(null)
    var exportRequest by mutableStateOf(false)
    var importRequest by mutableStateOf(false)
    var tasteRequest by mutableStateOf(false)

    /**
     * Una sola vez: el 3 de diciembre se aplicaron por error todas las propuestas de «Arreglar los nombres».
     * Se deshacen solo las malas: las no verificadas (adivinadas por reglas) y las verificadas que perdieron
     * artistas. Las verificadas buenas se quedan. (Esas canciones no tenían nombres cambiados a mano antes.)
     */
    private fun repairNames1() = viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {
        Library.loaded.first { it }
        val flag = java.io.File(Store.filesDir, "name_repair_1.done")
        if (flag.exists()) return@launch
        val nc = com.jdct.reproductor.data.NameClean
        var n = 0
        Store.overrides.value.forEach { (id, o) ->
            val raw = Library.byId(id) ?: return@forEach
            val s = raw.withOverride(null)
            val mb = com.jdct.reproductor.data.MusicBrainz.peek(id)
            val bad = runCatching {
                if (mb != null) {
                    val t = if (mb.title.equals(s.title, true)) s.title else mb.title
                    val a = if (mb.artist.equals(s.artist, true)) s.artist else mb.artist
                    if (o.title != t || o.artist != a) false
                    else { val off = nc.allArtists("", mb.artist); nc.allArtists(s.title, s.artist).any { x -> !nc.isUploader(x) && off.none { y -> nc.titleSim(y, x) >= 0.6 } } }
                } else {
                    val g = nc.variants(s.title, s.artist).firstOrNull()
                    if (g == null) false else {
                        var t = g.first; var a = g.second
                        val feats = nc.featured(s.title, "")
                        if (feats.isNotEmpty() && feats.none { t.contains(it, true) }) t = "$t (feat. ${feats.joinToString(", ")})"
                        if (a.isBlank()) a = s.artist
                        o.title == t && o.artist == a
                    }
                }
            }.getOrDefault(false)
            if (bad) { Store.removeOverride(id); n++ }
        }
        flag.writeText("ok")
        if (n > 0) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { toast("Devolví $n nombres que se habían cambiado mal") }
    }

    init {
        repairNames1()
        // televisor: se anuncia en el Wi-Fi para que el celular le mande música
        if (com.jdct.reproductor.Tv.on(ctx)) viewModelScope.launch { kotlinx.coroutines.yield(); com.jdct.reproductor.Cast.startReceiving(ctx, castReceiver) }
        // tus gustos: la primera vez arrancan con lo que ya se sabía (veces escuchadas y favoritas)
        viewModelScope.launch { Library.loaded.first { it }; com.jdct.reproductor.data.Taste.seed(Store.plays.value, Store.favorites.value.toSet()) { Library.byId(it) } }
        connect()
        // con Wi-Fi se guardan completas las en línea de tu biblioteca y favoritas (para escucharlas sin internet)
        viewModelScope.launch {
            kotlinx.coroutines.flow.merge(Store.olib, Store.favorites, androidx.compose.runtime.snapshotFlow { com.jdct.reproductor.data.Online.reachable to com.jdct.reproductor.data.Extras.autoSave })
                .debounce(25_000).collect { saveOffline() }
        }
        // recién actualizada: se cuenta qué hay de nuevo (una sola vez por versión)
        viewModelScope.launch {
            delay(1500)
            val v = runCatching { com.jdct.reproductor.data.Extras.justUpdated(ctx) }.getOrNull()
            if (v != null && sheet == null && onbStep < 0 && tourStep < 0) sheet = Sheet.WhatsNew(v)
        }
        // con Wi-Fi: las portadas en línea que quedaron chicas se vuelven a bajar en buena calidad (una sola vez)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            delay(15_000)
            val n = runCatching { com.jdct.reproductor.data.Online.upgradeCovers(ctx) }.getOrDefault(0)
            if (n > 0) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { Store.bumpArt() }
        }
        // ¿hay una versión nueva en GitHub? (una vez al día, sin molestar al abrir)
        viewModelScope.launch {
            delay(6000)
            val X = com.jdct.reproductor.data.Extras
            val u = runCatching { X.checkUpdate(ctx) }.getOrNull()
            // aviso tranquilo: un mensaje corto una sola vez por versión; después queda el puntito en «Ajustes»
            // y la tarjeta arriba de Ajustes hasta que actualices (nada se abre solo ni interrumpe la música)
            if (u != null && X.shouldTellUpdate(u.version) && onbStep < 0 && tourStep < 0) {
                // si estás en medio de algo (un panel abierto), se espera a que termines
                var waited = 0
                while ((sheet != null || pages.isNotEmpty()) && waited < 120) { delay(1000); waited++ }
                X.toldUpdate(u.version); X.updateShown = true
                toast("Música ${u.version} está disponible. Se instala encima, sin borrar nada", "Ver") { sheet = Sheet.Update }
            }
        }
        // cuando cambia la canción, el agente busca su letra si no tiene
        viewModelScope.launch { androidx.compose.runtime.snapshotFlow { curId }.collect { id -> lyrAdjust = false; lyrMoved = 0; id?.let { autoLyricsFor(it) } } }
        viewModelScope.launch {
            while (isActive) {
                if (castOn) castPos()?.let { posMs = it }
                else controller?.let { c ->
                    posMs = c.currentPosition.coerceAtLeast(0)
                    // cuánto hay cargado (las en línea lo muestran en la barra, como en un video)
                    bufMs = c.bufferedPosition.coerceAtLeast(0)
                    if (c.duration > 0) durMs = c.duration
                }
                delay(250)
            }
        }
    }

    /**
     * Conectarse al servicio de música. Si falla (pasa justo después de instalar o actualizar, mientras Android
     * termina) o el servicio se cae, se vuelve a intentar: antes la pantalla quedaba sin poder manejar la música.
     */
    private var connectTries = 0
    private var vmCleared = false
    private fun connect() {
        if (vmCleared) return
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val f = MediaController.Builder(ctx, token)
            .setListener(object : MediaController.Listener {
                override fun onDisconnected(mc: MediaController) {
                    if (controller === mc) { controller = null; retryConnect() }
                }
            })
            .buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull() ?: run { retryConnect(); return@addListener }
            connectTries = 0
            controller = c
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = sync()
            })
            sync()
            maybeResume(c)
        }, ContextCompat.getMainExecutor(ctx))
    }

    /** Reinicia la app (solo si está a la vista y no se reinició en el último minuto). */
    private fun restartOnce(): Boolean {
        val sp = ctx.getSharedPreferences("arranque", android.content.Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (now - sp.getLong("reinicio", 0L) < 60_000) return false
        val st = android.app.ActivityManager.RunningAppProcessInfo().also { android.app.ActivityManager.getMyMemoryState(it) }
        if (st.importance > android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND) return false
        val pm = ctx.packageManager
        val i = (pm.getLaunchIntentForPackage(ctx.packageName) ?: pm.getLeanbackLaunchIntentForPackage(ctx.packageName)) ?: return false
        sp.edit().putLong("reinicio", now).commit()
        ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK))
        android.os.Process.killProcess(android.os.Process.myPid())
        return true
    }

    private fun retryConnect() {
        if (vmCleared) return
        // abierta justo mientras Android terminaba de actualizarla, la app queda con datos de la instalación vieja
        // y nunca logra conectarse con el reproductor (decía «Toca para empezar»): se reinicia sola, una vez
        if (connectTries >= 3 && restartOnce()) return
        val wait = minOf(500L shl minOf(connectTries, 4), 5000L)
        connectTries++
        android.util.Log.w("JdctVM", "sin conexión con el reproductor; reintento en $wait ms")
        viewModelScope.launch { delay(wait); if (controller == null && !vmCleared) connect() }
    }

    /** Lo que ya sonó en esta sesión (la más reciente primero), para volver a escucharlo desde la cola. */
    val played = mutableStateListOf<Long>()

    private fun sync() {
        val c = controller ?: return
        val prev = curId
        curId = c.currentMediaItem?.mediaId?.toLongOrNull()
        val now = curId
        if (prev != null && now != null && prev != now) {
            played.remove(prev); played.remove(now); played.add(0, prev)
            while (played.size > 60) played.removeAt(played.lastIndex)
        }
        if (castOn) {
            // suena en el televisor: si algo lo hace sonar aquí (la notificación, los audífonos), se pausa aquí y sigue allá
            if (c.isPlaying) { c.pause(); castCommand("play") }
            isPlaying = castState?.playing ?: false
        } else isPlaying = c.isPlaying
        loading = c.playWhenReady && c.playbackState == Player.STATE_BUFFERING
        repeat = c.repeatMode
        curIndex = c.currentMediaItemIndex
        if (prev != now) {
            // al pasar a otra canción que no es la última, se borra la marca: la próxima vuelta completa sí mezcla
            if (c.currentMediaItemIndex != c.mediaItemCount - 1) reshuffledAt = null
            runCatching { reshuffleNextRound(c) }
        }
        queue = List(c.mediaItemCount) { c.getMediaItemAt(it).mediaId.toLongOrNull() ?: -1L }
        if (prev != now && !castOn) maybeRadio(c)
        if (!castOn) durMs = c.duration.coerceAtLeast(0)
    }

    /** Radio: al llegar a la última canción en línea, se agregan más del mismo artista para que no pare */
    private var radioFor: Long? = null
    private fun maybeRadio(c: MediaController) {
        val id = curId ?: return
        if (!com.jdct.reproductor.data.Online.radio || !com.jdct.reproductor.data.Online.isOnline(id) || radioFor == id) return
        if (c.repeatMode == Player.REPEAT_MODE_ONE) return
        val last = c.currentTimeline.isEmpty || c.currentTimeline.getNextWindowIndex(c.currentMediaItemIndex, Player.REPEAT_MODE_OFF, c.shuffleModeEnabled) == androidx.media3.common.C.INDEX_UNSET
        if (!last) return
        if (com.jdct.reproductor.data.Online.blocked(ctx) != null) return
        val s = com.jdct.reproductor.data.Online.song(id) ?: return
        radioFor = id
        viewModelScope.launch {
            val inQueue = queue.toSet()
            fun isNew(it: com.jdct.reproductor.data.YtItem) = com.jdct.reproductor.data.Online.idFor(it.url) !in inQueue
            val key = s.artist.lowercase().trim()
            // 0) vienes de una mezcla de género y sigue sonando ese género: más de ese género
            val T = com.jdct.reproductor.data.Taste
            val rg = radioGenre?.let { com.jdct.reproductor.data.Genres.byId(it) }
            if (rg != null && T.genreOf(s.title, s.artist) == rg.id) {
                val more = genreSongs(rg, inQueue, 15).shuffled()
                if (more.size >= 3) {
                    T.tagGenre(rg.id, more.map { it.title to it.artist })
                    val ids = com.jdct.reproductor.data.Online.registerAll(more)
                    val cc = controller ?: return@launch
                    val gone = trimPlayed(cc)
                    cc.addMediaItems(ids.map(Items::stub))
                    unshuffled = unshuffled?.let { u -> u.filter { it !in gone } + ids }; saveShuffle()
                    toast("Sigue sonando: más de ${rg.name}")
                    return@launch
                }
            }
            // 1) más del mismo artista (la primera vez); 2) si ya se pusieron o no quedan nuevas, parecidas de otros artistas
            var fresh = emptyList<com.jdct.reproductor.data.YtItem>()
            if (key !in radioArtists) {
                val found = runCatching { com.jdct.reproductor.data.YtDownloader.search(s.artist, "songs").items }.getOrDefault(emptyList())
                fresh = com.jdct.reproductor.data.Taste.rank(found.filter { it.kind != "album" && it.kind != "artist" }.filter(::isNew), { it.title }, { it.artist }).take(15)
                if (fresh.size < 3) fresh = emptyList()
            }
            val similar = fresh.isEmpty()
            if (similar) fresh = similarTo(s, ::isNew)
            if (fresh.isEmpty()) return@launch
            radioArtists += key
            val ids = com.jdct.reproductor.data.Online.registerAll(fresh)
            val cc = controller ?: return@launch
            val gone = trimPlayed(cc)
            cc.addMediaItems(ids.map(Items::stub))
            unshuffled = unshuffled?.let { u -> u.filter { it !in gone } + ids }; saveShuffle()
            toast(if (similar) "Sigue sonando: parecidas a ${s.artist}" else "Sigue sonando: más de ${s.artist}")
        }
    }
    /**
     * La radio no para, pero la cola no crece sin fin: de las que ya sonaron quedan solo las últimas [keep]
     * (para poder volver atrás); las más viejas se quitan. Devuelve las que se quitaron.
     */
    private fun trimPlayed(c: MediaController, keep: Int = 20): Set<Long> {
        val tl = c.currentTimeline
        if (tl.isEmpty) return emptySet()
        val played = ArrayList<Int>()
        var i = tl.getPreviousWindowIndex(c.currentMediaItemIndex, Player.REPEAT_MODE_OFF, c.shuffleModeEnabled)
        while (i != androidx.media3.common.C.INDEX_UNSET && played.size < 5000) {
            played += i
            i = tl.getPreviousWindowIndex(i, Player.REPEAT_MODE_OFF, c.shuffleModeEnabled)
        }
        if (played.size <= keep) return emptySet()
        val drop = played.drop(keep).sortedDescending()
        val ids = drop.mapNotNull { c.getMediaItemAt(it).mediaId.toLongOrNull() }.toSet()
        // de atrás hacia adelante, por tramos seguidos (menos avisos al reproductor)
        var k = 0
        while (k < drop.size) {
            var start = drop[k]; val end = drop[k] + 1
            while (k + 1 < drop.size && drop[k + 1] == start - 1) { k++; start = drop[k] }
            c.removeMediaItems(start, end)
            k++
        }
        return ids
    }

    /** «Para ti»: se está armando una mezcla (la pantalla muestra que carga) */
    var forYouBusy by mutableStateOf<String?>(null)

    /**
     * Mezcla con tus artistas favoritos (según lo que escuchas): unas canciones de cada uno, ordenadas por tus gustos.
     * Con [artist] es la radio de ese artista. Al terminar, la radio sigue con parecidas.
     */
    fun forYou(artist: String? = null) {
        if (forYouBusy != null) return
        com.jdct.reproductor.data.Online.blocked(ctx)?.let { toast(it); return }
        // la mezcla reparte entre tus géneros (y si elegiste géneros pero aún no escuchas mucho, arranca con sus artistas)
        val who = artist?.let { listOf(it) } ?: com.jdct.reproductor.data.Taste.mixArtists(8)
        if (who.isEmpty()) { toast("Elige tus géneros o escucha un poco más y aquí aparecerán mezclas para ti"); return }
        if (artist == null) radioGenre = null
        forYouBusy = artist ?: "mix"
        viewModelScope.launch {
            try {
                val per = if (artist != null) 25 else 6
                val found = who.map { a ->
                    async(kotlinx.coroutines.Dispatchers.IO) {
                        runCatching { com.jdct.reproductor.data.YtDownloader.search(a, "songs").items }.getOrDefault(emptyList())
                            .filter { it.kind != "album" && it.kind != "artist" && it.durationSec in 60..600 }
                            // solo las de ese artista (la búsqueda trae también canciones de otros con nombres parecidos)
                            .filter { com.jdct.reproductor.data.Taste.sameArtist(it.artist, a) }.take(per)
                    }
                }.flatMap { it.await() }.distinctBy { com.jdct.reproductor.data.Online.idFor(it.url) }
                val ranked = com.jdct.reproductor.data.Taste.rank(found, { it.title }, { it.artist })
                // la mezcla va revuelta (si no, sonarían todas las de un artista seguidas)
                val list = if (artist != null) ranked else ranked.take(35).shuffled()
                if (list.isEmpty()) { toast("No pude armar la mezcla. Revisa tu internet"); return@launch }
                val ids = com.jdct.reproductor.data.Online.registerAll(list)
                playIds(ids, ids.first())
                playerOpen = true
                toast(if (artist != null) "Radio de $artist" else "Mezcla para ti: ${ids.size} canciones")
            } finally { forYouBusy = null }
        }
    }

    /** La última mezcla de género que pusiste: la radio sigue con ese género mientras suenen canciones de él */
    private var radioGenre: String? = null

    /**
     * Canciones de un género, ordenadas por tus gustos: búsquedas típicas del género + tus artistas de ese género
     * (los que más escuchas) + algunos de sus ejemplos para descubrir. Nunca lo que marcaste con «No me gusta».
     */
    private suspend fun genreSongs(g: com.jdct.reproductor.data.Genre, skip: Set<Long> = emptySet(), max: Int = 40): List<com.jdct.reproductor.data.YtItem> {
        val T = com.jdct.reproductor.data.Taste
        val Y = com.jdct.reproductor.data.YtDownloader
        val O = com.jdct.reproductor.data.Online
        fun ok(l: List<com.jdct.reproductor.data.YtItem>) = l.filter { it.kind != "album" && it.kind != "artist" && it.durationSec in 60..600 }
        // tus artistas que son de este género (por los ejemplos o porque ya sonaron en esta mezcla)
        val mine = T.topArtists(40).filter { T.genreOfArtist(it) == g.id }.take(3)
        val sample = g.artists.filter { a -> mine.none { T.sameArtist(it, a) } }.shuffled().take(if (mine.isEmpty()) 4 else 2)
        val queries = g.queries.shuffled().take(2)
        val found = kotlinx.coroutines.coroutineScope {
            val byArtist = (mine + sample).map { a ->
                async(kotlinx.coroutines.Dispatchers.IO) { ok(runCatching { Y.search(a, "songs").items }.getOrDefault(emptyList())).filter { T.sameArtist(it.artist, a) }.take(6) }
            }
            val byQuery = queries.map { q -> async(kotlinx.coroutines.Dispatchers.IO) { ok(runCatching { Y.search(q, "songs").items }.getOrDefault(emptyList())).take(15) } }
            (byArtist + byQuery).flatMap { it.await() }
        }.filter { O.idFor(it.url) !in skip }.distinctBy { O.idFor(it.url) }
        // no más de 4 por artista (si no, una búsqueda llena la mezcla con uno solo)
        val per = HashMap<String, Int>()
        return T.rank(found, { it.title }, { it.artist }).filter { per.merge(T.artistKey(it.artist), 1, Int::plus)!! <= 4 }.take(max)
    }

    /** Mezcla de un género (desde «Para ti» › Tus géneros). Al terminar, la radio sigue con ese género. */
    fun genreMix(id: String) {
        if (forYouBusy != null) return
        com.jdct.reproductor.data.Online.blocked(ctx)?.let { toast(it); return }
        val g = com.jdct.reproductor.data.Genres.byId(id) ?: return
        forYouBusy = "g:$id"
        viewModelScope.launch {
            try {
                val list = genreSongs(g).shuffled()
                if (list.isEmpty()) { toast("No pude armar la mezcla. Revisa tu internet"); return@launch }
                // así aprende: lo que escuches completo de aquí suma a este género (y conoce a sus artistas)
                com.jdct.reproductor.data.Taste.tagGenre(g.id, list.map { it.title to it.artist })
                list.forEach { com.jdct.reproductor.data.Taste.rememberName(it.artist) }
                val ids = com.jdct.reproductor.data.Online.registerAll(list)
                radioGenre = g.id
                playIds(ids, ids.first())
                playerOpen = true
                toast("Mezcla de ${g.name}: ${ids.size} canciones")
            } finally { forYouBusy = null }
        }
    }

    /** Guarda para escuchar sin internet (con Wi-Fi) las canciones en línea que guardaste: favoritas primero */
    fun saveOffline() {
        if (!com.jdct.reproductor.data.Extras.autoSave) return
        val on = com.jdct.reproductor.data.Online::isOnline
        val ids = (Store.favorites.value.filter(on) + Store.olib.value + Store.playlists.value.flatMap { it.songs }.filter(on)).distinct()
        com.jdct.reproductor.playback.OnlineSource.saveLibrary(ctx, ids.mapNotNull { Library.byId(it)?.uri })
    }

    /** La mezcla automática de YouTube que sale de una canción (canciones parecidas) */
    private suspend fun mixOf(seed: com.jdct.reproductor.data.YtItem, max: Int = 50) = runCatching {
        val vid = com.jdct.reproductor.data.Online.videoId(seed.url)
        com.jdct.reproductor.data.YtDownloader.collection("https://www.youtube.com/watch?v=$vid&list=RD$vid", max = max).items
    }.getOrDefault(emptyList())

    /**
     * Mezclas por momento: «new» novedades de tus artistas · «gym» para entrenar · «sleep» para dormir ·
     * «discover» artistas nuevos parecidos a los tuyos.
     */
    fun moodMix(kind: String) {
        if (forYouBusy != null) return
        com.jdct.reproductor.data.Online.blocked(ctx)?.let { toast(it); return }
        val T = com.jdct.reproductor.data.Taste
        val Y = com.jdct.reproductor.data.YtDownloader
        val top = T.topArtists(8)
        if ((kind == "new" || kind == "discover") && top.isEmpty()) { toast("Escucha un poco más y aquí aparecerán tus artistas"); return }
        forYouBusy = kind
        viewModelScope.launch {
            try {
                fun ok(l: List<com.jdct.reproductor.data.YtItem>, maxSec: Long = 600) = l.filter { it.kind != "album" && it.kind != "artist" && it.durationSec in 60..maxSec }
                val list: List<com.jdct.reproductor.data.YtItem> = when (kind) {
                    "new" -> {
                        val y = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                        top.take(6).map { a ->
                            async(kotlinx.coroutines.Dispatchers.IO) {
                                ok(runCatching { Y.search("$a $y", "songs").items }.getOrDefault(emptyList())).filter { T.sameArtist(it.artist, a) }.take(4)
                            }
                        }.flatMap { it.await() }.shuffled()
                    }
                    "discover" -> {
                        // de la canción más fuerte de tus artistas sale una mezcla: se quedan solo los artistas que aún no escuchas
                        val known = T.topArtists(40)
                        val seeds = top.shuffled().take(2).mapNotNull { a -> runCatching { ok(Y.search(a, "songs").items).firstOrNull() }.getOrNull() }
                        seeds.flatMap { mixOf(it) }.let(::ok).filter { x -> known.none { T.sameArtist(x.artist, it) } }
                            .distinctBy { it.artist.lowercase() }.shuffled()
                    }
                    else -> {
                        val q = if (kind == "gym") "música para entrenar motivación" else "música relajante para dormir"
                        val seed = ok(runCatching { Y.search(q, "songs").items }.getOrDefault(emptyList()), 1800)
                        (seed.take(6) + seed.take(2).flatMap { mixOf(it) }).let { ok(it, if (kind == "sleep") 1800 else 600) }
                    }
                }.distinctBy { com.jdct.reproductor.data.Online.idFor(it.url) }.take(40)
                if (list.isEmpty()) { toast("No pude armar la mezcla. Revisa tu internet"); return@launch }
                val ids = com.jdct.reproductor.data.Online.registerAll(list)
                playIds(ids, ids.first())
                playerOpen = true
                toast(when (kind) { "new" -> "Novedades de tus artistas"; "gym" -> "Para entrenar"; "sleep" -> "Para dormir"; else -> "Descubrir" } + ": ${ids.size} canciones")
            } finally { forYouBusy = null }
        }
    }

    /** Importando una lista de Spotify: el progreso que se muestra */
    var importBusy by mutableStateOf<String?>(null)
    /** Pasa una lista (o álbum) de Spotify a Música: busca cada canción y crea la lista con el mismo nombre */
    private var notifHintShown = false

    /**
     * Al empezar una descarga: si las notificaciones de la app están apagadas (o solo su canal de tareas),
     * el porcentaje no se vería en la barra. Se avisa una vez por sesión con «Activar». true = se avisó.
     */
    fun notifHint(): Boolean {
        if (notifHintShown) return false
        val nm = androidx.core.app.NotificationManagerCompat.from(ctx)
        val appOff = !nm.areNotificationsEnabled()
        val chOff = android.os.Build.VERSION.SDK_INT >= 26 &&
            ctx.getSystemService(android.app.NotificationManager::class.java).getNotificationChannel(com.jdct.reproductor.Notify.DL)?.importance == android.app.NotificationManager.IMPORTANCE_NONE
        if (!appOff && !chOff) return false
        notifHintShown = true
        toast("Activa las notificaciones para ver el porcentaje de las descargas en la barra", "Activar") {
            val i = if (android.os.Build.VERSION.SDK_INT >= 26) {
                if (appOff) android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                else android.content.Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, com.jdct.reproductor.Notify.DL)
            } else android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
            i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(i) }
        }
        return true
    }

    fun importSpotify(link: String) {
        if (importBusy != null) return
        com.jdct.reproductor.data.Online.blocked(ctx)?.let { toast(it); return }
        importBusy = "Leyendo la lista de Spotify…"
        viewModelScope.launch {
            try {
                val (name, tracks) = runCatching { com.jdct.reproductor.data.Extras.spotify(link) }.getOrElse {
                    com.jdct.reproductor.data.Extras.log("Importar de Spotify", it); toast("No pude leer ese enlace de Spotify"); return@launch
                }
                if (tracks.isEmpty()) { toast("Esa lista de Spotify está vacía o es privada"); return@launch }
                val found = ArrayList<com.jdct.reproductor.data.YtItem>()
                tracks.chunked(4).forEachIndexed { ci, ch ->
                    importBusy = "Buscando ${minOf((ci + 1) * 4, tracks.size)} de ${tracks.size}…"
                    ch.map { (t, a) ->
                        async(kotlinx.coroutines.Dispatchers.IO) {
                            runCatching { com.jdct.reproductor.data.YtDownloader.search("$t $a", "songs").items.firstOrNull { it.kind != "album" && it.kind != "artist" } }.getOrNull()
                        }
                    }.forEach { d -> d.await()?.let(found::add) }
                }
                if (found.isEmpty()) { toast("No encontré esas canciones. Revisa tu internet"); return@launch }
                val ids = com.jdct.reproductor.data.Online.registerAll(found.distinctBy { it.url })
                val pl = Store.newPlaylist(name, ids)
                pages.clear(); playerOpen = false; screen = "library"; tab = "lists"; group = "list" to pl.id.toString()
                toast("Lista creada: ${ids.size} canciones", "Escuchar") { playIds(ids, ids.first()) }
            } finally { importBusy = null }
        }
    }

    /** Enlace para compartir una canción: el de YouTube Music (si es del teléfono, una búsqueda con su nombre) */
    fun songLink(id: Long): String? {
        val s = Library.byId(id) ?: return null
        com.jdct.reproductor.data.Online.url(id)?.let { return "https://music.youtube.com/watch?v=" + com.jdct.reproductor.data.Online.videoId(it) }
        val q = (s.title + " " + s.artist.takeIf { it != "Artista desconocido" }.orEmpty()).trim()
        return "https://music.youtube.com/search?q=" + java.net.URLEncoder.encode(q, "UTF-8")
    }

    /** Llegó un enlace (QR, compartir): YouTube, búsqueda de YouTube Music o Spotify */
    fun openLink(t: String): Boolean {
        val l = t.trim()
        if (com.jdct.reproductor.data.Extras.isSpotify(l)) { importSpotify(l); return true }
        if (!com.jdct.reproductor.data.YtDownloader.isLink(l)) return false
        val q = if (l.contains("/search")) runCatching { android.net.Uri.parse(l).getQueryParameter("q") }.getOrNull() else null
        dlStack.clear(); handleOpen("download")
        sharedPlay = !com.jdct.reproductor.data.YtDownloader.isPlaylistLink(l); sharedLink = q ?: l
        return true
    }

    /** artistas de los que la radio ya puso canciones (la próxima vez van parecidas de otros) */
    private val radioArtists = HashSet<String>()

    /**
     * Canciones del mismo estilo de otros artistas: la mezcla automática que YouTube arma para esa canción
     * (la misma que sale al darle «Mix» allá). Se quitan las del mismo artista, las largas (recopilaciones) y las repetidas.
     */
    private suspend fun similarTo(s: Song, isNew: (com.jdct.reproductor.data.YtItem) -> Boolean): List<com.jdct.reproductor.data.YtItem> {
        val url = curId?.let { com.jdct.reproductor.data.Online.url(it) } ?: return emptyList()
        val vid = com.jdct.reproductor.data.Online.videoId(url)
        val mix = runCatching { com.jdct.reproductor.data.YtDownloader.collection("https://www.youtube.com/watch?v=$vid&list=RD$vid", max = 50).items }
            .getOrDefault(emptyList())
        val me = s.artist.lowercase().trim()
        val ok = mix.filter { isNew(it) && it.durationSec in 60..600 }
        val others = ok.filter { a -> a.artist.lowercase().trim().let { it != me && !it.contains(me) && !me.contains(it) } }
        // varios artistas, no diez del mismo: hasta 3 por artista
        val per = HashMap<String, Int>()
        // tus gustos: fuera lo que no te interesa, primero artistas que te gustan y de vez en cuando uno nuevo
        val ranked = com.jdct.reproductor.data.Taste.rank(others.ifEmpty { ok }, { it.title }, { it.artist })
        return ranked.filter { per.merge(it.artist.lowercase().trim(), 1, Int::plus)!! <= 3 }.take(15)
    }

    /** Reanudar donde quedó: carga la última cola en pausa. */
    private fun maybeResume(c: MediaController) {
        if (c.mediaItemCount > 0 || !Store.settings.value.resume) return
        viewModelScope.launch { Library.loaded.first { it }; restoreSaved(c, play = false) }
    }

    /**
     * Vuelve a poner la última cola donde quedó (también las canciones en línea). Devuelve false si no había nada guardado.
     * Lo usan el arranque, el botón de play y la barra de abajo cuando todavía no hay nada cargado: así nunca empieza
     * una aleatoria si había una canción a medias.
     */
    private fun restoreSaved(c: MediaController, play: Boolean): Boolean {
        if (c.mediaItemCount > 0) { if (play) { c.prepare(); c.play() }; return true }
        val (ids, idx, pos) = Store.loadPlayer()
        val valid = ids.filter { Library.byId(it) != null }
        if (valid.isEmpty()) return false
        val start = ids.getOrNull(idx)?.let { valid.indexOf(it) }?.takeIf { it >= 0 } ?: 0
        c.setMediaItems(valid.map(Items::stub), start, if (ids.getOrNull(idx) == valid[start]) pos else 0L)
        c.prepare()
        if (play) c.play()
        return true
    }

    /** Barra de abajo sin canción puesta: sigue con la última que sonó; si nunca sonó nada, mezcla todo */
    fun resumeOrShuffle(all: List<Long>) {
        val c = controller ?: return
        // si la biblioteca todavía se está leyendo, se espera un momento (antes salía una aleatoria)
        viewModelScope.launch { Library.loaded.first { it }; if (restoreSaved(c, play = true)) playerOpen = true else shuffleAll(all) }
    }

    override fun onCleared() {
        vmCleared = true
        future?.let { MediaController.releaseFuture(it) }
        com.jdct.reproductor.Cast.stopReceiving(ctx)
        com.jdct.reproductor.Cast.stopDiscovery(ctx)
    }

    // ---------- reproducir en el televisor ----------
    /** Televisores encontrados en el Wi-Fi */
    val castDevices = androidx.compose.runtime.mutableStateListOf<com.jdct.reproductor.Cast.Device>()
    /** El televisor al que se mandó la música (nulo = suena aquí) */
    var castTarget by mutableStateOf<com.jdct.reproductor.Cast.Device?>(null); private set
    /** Lo que suena en ese televisor (se pregunta seguido mientras la ventana está abierta) */
    var castState by mutableStateOf<com.jdct.reproductor.Cast.State?>(null); private set
    var castBusy by mutableStateOf(false); private set

    fun castSearch(on: Boolean) {
        if (on) com.jdct.reproductor.Cast.discover(ctx) { list -> castDevices.clear(); castDevices.addAll(list) }
        else com.jdct.reproductor.Cast.stopDiscovery(ctx)
    }

    /** Manda al televisor la que suena (en el mismo segundo) y las que siguen; aquí se pausa */
    fun castTo(d: com.jdct.reproductor.Cast.Device) {
        val c = controller ?: return
        val cur = curId ?: run { toast("Pon una canción primero"); return }
        val q = queue.ifEmpty { listOf(cur) }
        castSend(d, q, q.indexOf(cur).coerceAtLeast(0), c.currentPosition, first = true)
    }

    /** Las canciones de la cola desde [from], listas para el televisor (las del teléfono van por el Wi-Fi) */
    private fun castItems(ids: List<Long>, from: Int): List<com.jdct.reproductor.Cast.Item> = ids.drop(from).take(41).mapNotNull { id ->
        val s = Library.byId(id) ?: return@mapNotNull null
        val yt = com.jdct.reproductor.data.Online.url(id)
        if (yt != null) com.jdct.reproductor.Cast.Item(yt, s.title, s.artist, s.durationMs / 1000, com.jdct.reproductor.data.Online.item(id)?.thumb)
        else {
            val lan = com.jdct.reproductor.Cast.fileUrls(ctx, id)
            com.jdct.reproductor.Cast.Item(lan?.first.orEmpty(), s.title, s.artist, s.durationMs / 1000, lan?.second)
        }
    }

    private fun castSend(d: com.jdct.reproductor.Cast.Device, ids: List<Long>, from: Int, pos: Long, first: Boolean) {
        castBusy = true
        viewModelScope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                val items = castItems(ids, from)
                items.isNotEmpty() && com.jdct.reproductor.Cast.send(d, items, 0, pos, com.jdct.reproductor.Cast.deviceName(ctx))
            }
            castBusy = false
            if (!ok) { toast("${d.name} no respondió. Abre Música en el televisor y que estén en el mismo Wi-Fi"); return@launch }
            controller?.pause()
            castState = null; castShown = null
            if (castTarget != d) { castTarget = d; castFollow(d) }
            if (first) toast("Sonando en ${d.name}. Los botones de aquí manejan el televisor")
        }
    }

    fun castCommand(cmd: String) {
        val d = castTarget ?: return
        // se ve enseguida en el celular, sin esperar a que conteste el televisor
        castState?.let { st -> if (cmd == "toggle") castState = st.copy(playing = !st.playing) }
        viewModelScope.launch {
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.Cast.command(d, cmd) }
            if (!ok) toast("${d.name} no respondió")
            kotlinx.coroutines.delay(500); castPoll()
        }
    }

    private var castAt = 0L
    private var castShown: String? = null
    private var castMiss = 0
    suspend fun castPoll() {
        val d = castTarget ?: return
        val st = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.Cast.state(d) }
        if (castTarget != d) return
        if (st == null) {
            // si el televisor deja de contestar un rato (se apagó o se cerró la app), se vuelve a manejar el celular
            if (++castMiss >= 6) { castForget(); toast("Se perdió la conexión con ${d.name}") }
            return
        }
        castMiss = 0
        castState = st; castAt = System.currentTimeMillis()
        isPlaying = st.playing
        if (st.durMs > 0) durMs = st.durMs
        posMs = st.posMs
        // el celular muestra la misma canción que suena allá (en pausa aquí): título, portada y letra
        if (st.title.isNotBlank() && st.title != castShown) {
            castShown = st.title
            val c = controller ?: return
            val key = com.jdct.reproductor.data.NameClean.ascii(st.title.lowercase())
            val i = queue.indexOfFirst { id -> Library.byId(id)?.title?.let { com.jdct.reproductor.data.NameClean.ascii(it.lowercase()) } == key }
            if (i >= 0 && i != c.currentMediaItemIndex) { c.playWhenReady = false; c.seekTo(i, 0) }
        }
    }

    /** Mientras suena en el televisor, se le pregunta cada segundo qué suena */
    private var castJob: kotlinx.coroutines.Job? = null
    /** Campo simple (no estado de Compose): se lee desde el arranque, antes de que existan los demás */
    private var castOn = false
    private fun castFollow(d: com.jdct.reproductor.Cast.Device) {
        castJob?.cancel(); castMiss = 0; castOn = true
        castJob = viewModelScope.launch { while (isActive && castTarget == d) { castPoll(); delay(1000) } }
    }

    /** La posición que se ve en el celular corre sola entre una pregunta y otra */
    private fun castPos(): Long? {
        val st = castState ?: return null
        val p = st.posMs + if (st.playing) System.currentTimeMillis() - castAt else 0
        return if (st.durMs > 0) p.coerceAtMost(st.durMs) else p
    }

    /** Vuelve a sonar aquí, en la canción y el segundo en que iba el televisor (y el televisor se pausa) */
    fun castBack() {
        val d = castTarget ?: return
        viewModelScope.launch {
            val st = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.jdct.reproductor.Cast.state(d).also { com.jdct.reproductor.Cast.command(d, "pause") } }
            castForget()
            val c = controller ?: return@launch
            if (st != null) {
                val key = com.jdct.reproductor.data.NameClean.ascii(st.title.lowercase())
                val i = queue.indexOfFirst { id -> Library.byId(id)?.title?.let { com.jdct.reproductor.data.NameClean.ascii(it.lowercase()) } == key }
                if (i >= 0) c.seekTo(i, st.posMs) else if (st.title.isNotBlank()) c.seekTo(st.posMs)
            }
            c.prepare(); c.play()
            toast("Sonando otra vez en este celular")
        }
    }

    fun castForget() {
        castJob?.cancel(); castJob = null; castOn = false
        castTarget = null; castState = null; castShown = null
        controller?.let { isPlaying = it.isPlaying; if (it.duration > 0) durMs = it.duration; posMs = it.currentPosition.coerceAtLeast(0) }
    }

    /** Televisor: lo que llega del celular */
    private val castReceiver by lazy { object : com.jdct.reproductor.Cast.Receiver {
        override fun play(items: List<com.jdct.reproductor.Cast.Item>, index: Int, posMs: Long, from: String) { castPlay(items, index, posMs, from) }
        override fun command(c: String) {
            val p = controller ?: return
            when (c) {
                "toggle" -> toggle { emptyList() }
                "pause" -> p.pause()
                "play" -> { p.prepare(); p.play() }
                "next" -> next()
                "prev" -> prev()
                else -> if (c.startsWith("seek:")) c.substringAfter(':').toLongOrNull()?.let { ms ->
                    p.seekTo(ms); if (!p.isPlaying) { p.prepare(); p.play() }
                }
            }
        }
        override fun state(): com.jdct.reproductor.Cast.State? {
            val p = controller ?: return null
            val s = curId?.let { Library.byId(it) } ?: return com.jdct.reproductor.Cast.State("", "", false, 0, 0)
            return com.jdct.reproductor.Cast.State(s.title, s.artist, p.isPlaying, p.currentPosition, p.duration.coerceAtLeast(0))
        }
    } }

    private fun castPlay(items: List<com.jdct.reproductor.Cast.Item>, index: Int, posMs: Long, from: String) {
        val cur = items.getOrNull(index) ?: return
        viewModelScope.launch {
            // las del teléfono no están aquí: se buscan en YouTube por nombre y artista
            suspend fun resolve(it: com.jdct.reproductor.Cast.Item): com.jdct.reproductor.data.YtItem? =
                if (it.url.isNotBlank()) com.jdct.reproductor.data.YtItem(it.url, it.title, it.artist, it.durSec, it.thumb)
                else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { com.jdct.reproductor.data.YtDownloader.search("${it.artist} ${it.title}", "songs").items.firstOrNull { x -> x.kind == "song" } }.getOrNull()
                }?.let { x -> com.jdct.reproductor.data.YtItem(x.url, it.title, it.artist, if (x.durationSec > 0) x.durationSec else it.durSec, x.thumb) }
            toast("Llegó del celular: ${cur.title}")
            val first = resolve(cur) ?: run { toast("No encontré «${cur.title}» en YouTube"); return@launch }
            val firstId = com.jdct.reproductor.data.Online.register(first)
            val c = controller ?: return@launch
            pages.clear(); sheet = null
            playIds(listOf(firstId), firstId)
            if (posMs > 2000) c.seekTo(posMs)
            playerOpen = true
            // las que siguen van justo detrás, en el mismo orden que en el celular, apenas se encuentra cada una
            // (si se agregaran al final, la radio llenaba antes la cola con otras y quedaban atrás)
            var put = 0
            for (x in items.drop(index + 1)) {
                val y = resolve(x) ?: continue
                val id = com.jdct.reproductor.data.Online.register(y)
                val cc = controller ?: break
                val base = (0 until cc.mediaItemCount).firstOrNull { cc.getMediaItemAt(it).mediaId.toLongOrNull() == firstId } ?: break   // ya pusiste otra cosa
                cc.addMediaItem((base + 1 + put).coerceAtMost(cc.mediaItemCount), Items.stub(id))
                put++
            }
        }
    }

    // ---------- acciones del reproductor ----------
    /** [tail]: canciones que siguen después de [ids] (p. ej. el resto de la biblioteca tras una búsqueda). */
    /**
     * Suena ya la que tocaste y el resto de la lista se arma aparte (revisar cuáles ya tienes en el teléfono tarda):
     * cuando está, se pone antes y después de ella en la cola sin cortarla.
     */
    fun playFirstThen(firstId: Long, rest: suspend () -> List<Long>) {
        playIds(listOf(firstId), firstId)
        viewModelScope.launch {
            val ids = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { rest() }.getOrNull() }
                ?.distinct() ?: return@launch
            val c = controller ?: return@launch
            // si mientras tanto pusiste otra cosa, no se toca
            if (c.mediaItemCount != 1 || c.getMediaItemAt(0).mediaId != firstId.toString()) return@launch
            val at = ids.indexOf(firstId)
            if (at < 0 || ids.size < 2) return@launch
            val before = ids.subList(0, at); val after = ids.subList(at + 1, ids.size)
            unshuffled = ids; saveShuffle()
            if (shuffle) c.addMediaItems((before + after).shuffled().map(Items::stub))
            else {
                if (after.isNotEmpty()) c.addMediaItems(after.map(Items::stub))
                if (before.isNotEmpty()) c.addMediaItems(0, before.map(Items::stub))
            }
        }
    }

    fun playIds(ids: List<Long>, startId: Long, tail: List<Long> = emptyList(), autoplay: Boolean = true) {
        val c = controller ?: return
        if (ids.isEmpty()) return
        val rest = tail.filter { it !in ids.toSet() }
        unshuffled = ids + rest
        saveShuffle()
        val order = (if (shuffle) listOf(startId) + ids.filter { it != startId }.shuffled() else ids) + (if (shuffle) rest.shuffled() else rest)
        val at = order.indexOf(startId).coerceAtLeast(0)
        c.setMediaItems(order.map(Items::stub), at, 0L)
        c.prepare()
        // conectado al televisor: lo que elijas aquí suena allá (aquí queda en pausa, mostrando lo mismo)
        if (castOn) castTarget?.let { d -> if (autoplay) { castSend(d, order, at, 0L, first = false); return } }
        if (autoplay) c.play()
    }

    /** Deja una canción cargada EN PAUSA (sin sonar): la usan el tutorial y Personalizar para mostrar el reproductor. */
    fun shuffleQuiet(ids: List<Long>) {
        if (ids.isEmpty()) return
        // si había una canción guardada se usa esa (en pausa), no una al azar
        controller?.let { if (restoreSaved(it, play = false)) return }
        shuffle = true
        playIds(ids, ids.random(), autoplay = false)
    }

    fun shuffleAll(ids: List<Long>) {
        if (ids.isEmpty()) return
        shuffle = true
        playIds(ids, ids.random())
        playerOpen = true
    }

    fun toggle(fallback: () -> List<Long>) {
        if (castOn) { castCommand("toggle"); return }
        val c = controller ?: return
        if (c.mediaItemCount == 0) { viewModelScope.launch { Library.loaded.first { it }; if (!restoreSaved(c, play = true)) shuffleAll(fallback()) }; return }
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_ENDED) c.seekToDefaultPosition()
            c.prepare(); c.play()
        }
    }

    /** Siguiente: en la última vuelve a la primera (en aleatorio, esa ya es de un orden nuevo). */
    fun next() {
        if (castOn) { castCommand("next"); return }
        val c = controller ?: return
        if (c.hasNextMediaItem()) c.seekToNextMediaItem() else if (c.mediaItemCount > 0) c.seekTo(0, 0)
        if (tourStep < 0) c.play()
    }
    /** Anterior: en la primera va a la última de la lista (con cualquier modo de repetir; antes no hacía nada). */
    fun prev() {
        if (castOn) { castCommand("prev"); return }
        val c = controller ?: return
        // en la primera se maneja aquí siempre (con «repetir todo» el reproductor daba la vuelta solo y la lista se mezclaba)
        if (c.currentMediaItemIndex > 0 && c.hasPreviousMediaItem()) c.seekToPreviousMediaItem()
        else if (c.mediaItemCount > 0) {
            // ir hacia atrás nunca mezcla: se marca la última como «ya mezclada» para que al volver adelante sigas en tu canción
            reshuffledAt = c.getMediaItemAt(c.mediaItemCount - 1).mediaId.toLongOrNull()
            c.seekTo(c.mediaItemCount - 1, 0)
        }
        if (tourStep < 0) c.play()
    }

    /**
     * Aleatorio: cuando suena la última de la lista, lo que ya sonó se vuelve a mezclar para la próxima vuelta
     * (la anterior a la actual se queda en su lugar para que «Anterior» siga funcionando, y la que suena
     * no puede salir primera). Así cada vuelta tiene un orden nuevo.
     */
    private var reshuffledAt: Long? = null
    private fun reshuffleNextRound(c: MediaController) {
        if (!shuffle) return
        val n = c.mediaItemCount; val i = c.currentMediaItemIndex
        if (n < 4 || i != n - 1) return
        val cur = c.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        if (reshuffledAt == cur) return
        reshuffledAt = cur
        val head = (0 until n - 2).map { c.getMediaItemAt(it).mediaId.toLongOrNull() ?: return }
        val mixed = head.shuffled().toMutableList()
        // que la primera de la vuelta nueva no sea la misma que empezó la anterior
        if (mixed.size > 1 && mixed[0] == head[0]) { val t = mixed[0]; mixed[0] = mixed[1]; mixed[1] = t }
        c.removeMediaItems(0, n - 2)
        c.addMediaItems(0, mixed.map(Items::stub))
    }
    /** Velocidad a la que suena (para que la barra corra al mismo paso). */
    fun liveSpeed(): Float = runCatching { controller?.playbackParameters?.speed }.getOrNull() ?: 1f
    /** Mover la barra: salta a ese punto y, si estaba en pausa, empieza a sonar desde ahí */
    fun seek(ms: Long) {
        if (castOn) {
            castState?.let { castState = it.copy(posMs = ms); castAt = System.currentTimeMillis() }; posMs = ms
            castCommand("seek:$ms"); return
        }
        val c = controller ?: return
        c.seekTo(ms); posMs = ms
        if (!c.isPlaying && c.mediaItemCount > 0) { if (c.playbackState == androidx.media3.common.Player.STATE_ENDED || c.playbackState == androidx.media3.common.Player.STATE_IDLE) c.prepare(); c.play() }
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
            else -> Player.REPEAT_MODE_ALL
        }
        toast(when (c.repeatMode) { Player.REPEAT_MODE_ALL -> "Repetir toda la lista"; Player.REPEAT_MODE_ONE -> "Repetir esta canción"; else -> "Sin repetir" })
    }

    fun toggleShuffle() {
        shuffle = !shuffle
        toast(if (shuffle) "Aleatorio activado" else "Aleatorio desactivado")
        saveShuffle()
        val c = controller ?: return
        val cur = curId ?: return
        val q = queue
        // el orden original solo sirve si es de esta misma cola (si no, se queda la actual)
        val orig = unshuffled?.takeIf { it.toSet() == q.toSet() }
        val order = if (shuffle) { unshuffled = q; listOf(cur) + q.filter { it != cur }.shuffled() } else (orig ?: q)
        saveShuffle()
        // se reordenan solo las demás canciones: la que suena no se toca (antes se recargaba y el sonido se cortaba)
        val idx = c.currentMediaItemIndex
        if (idx < 0 || c.getMediaItemAt(idx).mediaId != cur.toString()) {
            val pos = c.currentPosition; val was = c.isPlaying
            c.setMediaItems(order.map(Items::stub), order.indexOf(cur).coerceAtLeast(0), pos); c.prepare(); if (was) c.play()
            return
        }
        if (idx + 1 < c.mediaItemCount) c.removeMediaItems(idx + 1, c.mediaItemCount)
        if (idx > 0) c.removeMediaItems(0, idx)
        val i = order.indexOf(cur).coerceAtLeast(0)
        val before = order.take(i); val after = order.drop(i + 1)
        if (before.isNotEmpty()) c.addMediaItems(0, before.map(Items::stub))
        if (after.isNotEmpty()) c.addMediaItems(after.map(Items::stub))
    }

    fun playNext(id: Long, title: String) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) { playIds(listOf(id), id); return }
        val at = c.currentMediaItemIndex + 1
        c.addMediaItem(at, Items.stub(id))
        toast("«$title» sonará a continuación", "Deshacer") {
            runCatching { if (at < c.mediaItemCount && c.getMediaItemAt(at).mediaId == id.toString()) c.removeMediaItem(at) }
        }
    }

    /** Vuelve a poner una canción que ya sonó: suena ya y luego la cola sigue donde iba. */
    fun playFromHistory(id: Long) {
        val c = controller ?: return
        val cur = c.currentMediaItemIndex
        val j = (0 until c.mediaItemCount).firstOrNull { c.getMediaItemAt(it).mediaId.toLongOrNull() == id }
        if (j == null) c.addMediaItem(cur + 1, Items.stub(id))
        else if (j != cur) c.moveMediaItem(j, if (j < cur) cur else cur + 1)
        c.seekToNextMediaItem(); c.play()
    }

    // ---------- gestos en la portada: mantener para x2 adelante o atrás ----------
    var holdMode by mutableStateOf<String?>(null); private set
    private var holdJob: kotlinx.coroutines.Job? = null
    private var holdWasPlaying = false
    fun holdStart(fast: Boolean) {
        val c = controller ?: return
        val base = Store.settings.value.speed
        holdMode = if (fast) "ff" else "rew"
        if (fast) c.setPlaybackSpeed(base * 2)
        else {
            holdWasPlaying = c.isPlaying; c.pause()
            holdJob = viewModelScope.launch { while (isActive) { val p = (c.currentPosition - (200 * base).toLong()).coerceAtLeast(0); c.seekTo(p); posMs = p; delay(100) } }
        }
    }
    fun holdEnd() {
        val c = controller ?: return
        when (holdMode) {
            "ff" -> c.setPlaybackSpeed(Store.settings.value.speed)
            "rew" -> { holdJob?.cancel(); if (holdWasPlaying) c.play() }
        }
        holdMode = null
    }

    fun queueMove(from: Int, to: Int) { controller?.moveMediaItem(from, to) }
    fun queueRemove(i: Int) { controller?.removeMediaItem(i) }
    fun queueJump(i: Int) { controller?.let { it.seekToDefaultPosition(i); it.play() } }

    /** Quita canciones de la cola (sin tocar la que suena, salvo que se pida). */
    fun dropFromQueue(ids: Collection<Long>, includeCurrent: Boolean) {
        val c = controller ?: return
        val s = ids.toSet()
        for (i in (0 until c.mediaItemCount).reversed()) {
            val id = c.getMediaItemAt(i).mediaId.toLongOrNull()
            if (id in s && (includeCurrent || i != c.currentMediaItemIndex)) c.removeMediaItem(i)
        }
    }

    // ---------- canciones ----------
    fun hide(ids: List<Long>) {
        Store.setHidden(ids, true)
        dropFromQueue(ids, includeCurrent = false)
        endSel()
        toast(if (ids.size == 1) "Quitada del reproductor" else "${ids.size} canciones quitadas", "Deshacer") { Store.setHidden(ids, false) }
    }

    fun onDeleted(ids: List<Long>) {
        dropFromQueue(ids, includeCurrent = true)
        Library.remove(ids)
        Store.forgetSongs(ids)
        endSel()
        toast(if (ids.size == 1) "Archivo eliminado del teléfono" else "${ids.size} archivos eliminados del teléfono")
    }

    // ---------- selección múltiple ----------
    fun startSel(id: Long? = null) {
        selMode = true; sel.clear(); id?.let { sel.add(it) }
        if (tab == "lists" && group == null) tab = "songs"
        sheet = null
    }
    fun endSel() { selMode = false; sel.clear(); selScope = null }
    fun toggleSel(id: Long) { if (id in sel) sel.remove(id) else sel.add(id) }

    // ---------- navegación ----------
    fun openPage(p: String) { pages.add(p); tipOnce(p) }
    fun canGoBack() = saverLock || carMode || tip != null || tourStep >= 0 || onbStep >= 1 || sheet != null || pages.isNotEmpty() || playerOpen || selMode || selLists.isNotEmpty() || group != null || screen != "library" || dlStack.isNotEmpty() || searching || query.isNotEmpty() || lyrMenu
    fun back() {
        when {
            saverLock -> Unit
            carMode -> carMode = false
            tip != null -> tip = null
            // en el tutorial «atrás» funciona normal; solo termina un paso de explicación si no es la primera vez
            tourStep >= 0 && !tourFirst && tour.getOrNull(tourStep)?.done == null -> endTour(done = false)
            onbStep >= 1 -> onbStep--
            sheet != null -> sheet = null
            pages.lastOrNull() == "pfx" && guiding -> guidePrev()
            pages.lastOrNull() == "pfx" && pedOpen -> pedOpen = false
            pages.lastOrNull() == "pfx" && pfxDirty() -> sheet = Sheet.PfxUnsaved
            pages.isNotEmpty() -> {
                val p = pages.removeAt(pages.lastIndex)
                if (p == "lyr") leaveLyrEditor()
                if (p == "pfx") pfxSnap = null
            }
            playerOpen && qPanel > 0 -> qPanel = 0
            lyrMenu -> lyrMenu = false
            // letra en pantalla completa: «atrás» primero vuelve al reproductor normal
            playerOpen && lyrFull -> { lyrRefocus = true; lyrFull = false }
            playerOpen -> closePlayer()
            selMode -> endSel()
            // «atrás» con el buscador de la biblioteca abierto lo cierra (en el televisor no había otra forma de salir)
            searching || query.isNotEmpty() -> { searching = false; query = "" }
            selLists.isNotEmpty() -> selLists.clear()
            group != null -> group = null
            screen == "download" && dlStack.isNotEmpty() -> dlStack.removeAt(dlStack.lastIndex)
            screen != "library" -> screen = "library"
        }
    }

    fun handleOpen(what: String?) {
        when (what) {
            "player" -> if (curId != null) { pages.clear(); playerOpen = true }
            "lists" -> { pages.clear(); playerOpen = false; screen = "library"; tab = "lists"; group = null }
            "favs" -> { pages.clear(); playerOpen = false; screen = "library"; tab = "favs"; group = null }
            "timer" -> sheet = Sheet.Timer
            "shuffle" -> { pages.clear(); screen = "library"; tab = "songs"; group = null; pendingShuffle = true }
            // desde la notificación de «Arreglar los nombres»
            "names" -> { playerOpen = false; screen = "settings"; if (nameFixes.isNotEmpty() || nameJob != null) openNames() }
            "settings" -> { pages.clear(); playerOpen = false; screen = "settings" }
            // desde la notificación de descargas
            "download" -> { pages.clear(); playerOpen = false; screen = "download" }
        }
    }

    fun toast(msg: String, action: String? = null, onAction: (() -> Unit)? = null) {
        viewModelScope.launch {
            snack.currentSnackbarData?.dismiss()
            // Breve: 1,8 s (3,5 s si tiene "Deshacer")
            val timer = launch {
                delay(if (action != null) 3500 else 1800)
                if (snack.currentSnackbarData?.visuals?.message == msg) snack.currentSnackbarData?.dismiss()
            }
            val r = snack.showSnackbar(msg, action, duration = SnackbarDuration.Indefinite)
            timer.cancel()
            if (r == SnackbarResult.ActionPerformed) onAction?.invoke()
        }
    }

    // ---------- lista visible ----------
    /** Índice de letras (texto limpio) para buscar frases; se arma la primera vez y se actualiza si cambian las letras. */
    private var lyrIndex: Map<Long, String>? = null
    private var lyrIndexVer = -1
    /** Sube cuando el índice de letras queda listo (la lista se vuelve a filtrar con las letras) */
    var lyrIndexTick by mutableIntStateOf(0); private set
    private var lyrIndexJob: kotlinx.coroutines.Job? = null
    /** Las letras se leen en segundo plano: con miles de canciones antes se trababa la pantalla al buscar */
    private fun lyricHit(id: Long, q: String): Boolean {
        val ver = LyricsRepo.version.value
        if ((lyrIndex == null || lyrIndexVer != ver) && lyrIndexJob?.isActive != true) {
            lyrIndexJob = viewModelScope.launch {
                val idx = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    Library.songs.value.mapNotNull { s -> LyricsRepo.load(s.id)?.let { l -> s.id to norm(if (l.synced) l.lines.joinToString(" ") { it.text } else l.text) } }.toMap()
                }
                lyrIndex = idx; lyrIndexVer = ver; lyrIndexTick++
            }
        }
        return lyrIndex?.get(id)?.contains(q) == true
    }
    /** Título, artista y álbum ya preparados para buscar (se calcula una vez por canción, no en cada letra que escribes) */
    // (la clave es el texto mismo: si editas el nombre de una canción, se vuelve a preparar)
    private val searchText = HashMap<String, String>()
    private fun searchTextOf(s: Song): String {
        val raw = "${s.title} ${s.artist} ${s.album}"
        if (searchText.size > 50_000) searchText.clear()
        return searchText.getOrPut(raw) { norm(raw) }
    }

    /** Listas automáticas (se arman solas, no se guardan): fav · top · local · online · all */
    fun savedOnline(d: Data): List<Song> {
        return d.olib.filter { it in d.online }.mapNotNull { d.byId[it] }
    }
    fun autoSongs(d: Data, key: String): List<Song> = when (key) {
        "fav" -> (d.lib + savedOnline(d)).filter { it.id in d.favs }
        "top" -> {
            val lib = d.lib.associateBy { it.id }
            d.plays.entries.sortedByDescending { it.value }.mapNotNull { (id, _) -> lib[id] ?: d.byId[id]?.takeIf { id in d.online } }.take(50)
        }
        "local" -> d.lib
        "online" -> savedOnline(d)
        "all" -> d.lib + savedOnline(d)
        // las que escuchabas mucho y hace rato no suenan
        "forgot" -> {
            val lately = Store.recent.value.take(40).toSet()
            val lib = d.lib.associateBy { it.id }
            d.plays.entries.filter { it.value >= 3 && it.key !in lately }.sortedByDescending { it.value }
                .mapNotNull { (id, _) -> lib[id] ?: d.byId[id]?.takeIf { id in d.online } }.take(50)
        }
        else -> emptyList()
    }

    fun listFor(d: Data): List<Song> {
        val q = norm(query.trim())
        // también busca dentro de las letras (con 4 letras o más): escribes una frase y aparece la canción
        fun match(s: Song) = q.isEmpty() || searchTextOf(s).contains(q) || (q.length >= 4 && lyricHit(s.id, q))
        val g = group
        if (g?.first == "auto") {
            val l = autoSongs(d, g.second).filter(::match)
            return if (g.second == "top" || g.second == "forgot") l else sortSongs(l, d.st.sortKey, d.st.sortDesc)
        }
        if (g?.first == "list") {
            val pl = d.playlists.find { it.id.toString() == g.second } ?: return emptyList()
            val m = d.lib.associateBy { it.id }
            return pl.songs.mapNotNull { m[it] ?: d.byId[it]?.takeIf { s -> s.id in d.online } }.filter(::match)
                .filter { src == "all" || (it.mime == "online") == (src == "online") }
        }
        // favoritas y recientes también muestran las canciones en línea
        // Canciones: también las en línea que guardaste en tu biblioteca
        val extra = when {
            g != null -> emptyList()
            tab == "favs" || tab == "recent" -> d.online.keys.mapNotNull { d.byId[it] }
            tab == "songs" -> savedOnline(d)
            else -> emptyList()
        }
        var l = (if (extra.isNotEmpty()) d.lib + extra else d.lib).filter(::match)
        if (tab == "favs") l = l.filter { it.id in d.favs }
        if ((tab == "favs" || tab == "songs") && g == null && src != "all") l = l.filter { (it.mime == "online") == (src == "online") }
        if (g != null) l = l.filter { (if (g.first == "artist") it.artist else it.album) == g.second }
        if (tab == "recent") {
            val m = l.associateBy { it.id }
            return d.recent.mapNotNull { m[it] }
        }
        return sortSongs(l, d.st.sortKey, d.st.sortDesc)
    }
}
