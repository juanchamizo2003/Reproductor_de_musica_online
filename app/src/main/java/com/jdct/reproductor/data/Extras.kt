package com.jdct.reproductor.data

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Lo nuevo de la 10.0: celulares de gama baja, registro de errores, historial por día, aviso de actualizaciones,
 * despertador con música e importar listas de Spotify. Se guarda aparte (prefs «extras») para no tocar state.json.
 */
object Extras {
    private lateinit var prefs: SharedPreferences
    private lateinit var app: Context

    /** Celular con poca memoria: reproductor «Simple» al empezar y se prepara menos por adelantado */
    var lowRam = false; private set

    fun init(ctx: Context) {
        if (::prefs.isInitialized) return
        app = ctx.applicationContext
        prefs = app.getSharedPreferences("extras", Context.MODE_PRIVATE)
        lowRam = runCatching {
            val am = app.getSystemService(ActivityManager::class.java)
            val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            am.isLowRamDevice || am.memoryClass <= 192 || mi.totalMem < 3L * 1024 * 1024 * 1024
        }.getOrDefault(false)
        watchCrashes()
        loadHistory()
        alarmOn = prefs.getBoolean("alarmOn", false)
        alarmH = prefs.getInt("alarmH", 7); alarmM = prefs.getInt("alarmM", 0)
        autoSave = prefs.getBoolean("autoSave", !lowRam)
    }

    // ================= registro de errores =================
    private val logFile get() = File(app.filesDir, "errores.txt")

    private fun watchCrashes() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { write("CIERRE INESPERADO (hilo ${t.name})", e) }
            prev?.uncaughtException(t, e)
        }
    }

    /** Anota un error (no cierra la app): queda para «Enviar registro de errores» */
    fun log(what: String, e: Throwable? = null) { runCatching { write(what, e) } }

    @Synchronized private fun write(what: String, e: Throwable?) {
        val f = logFile
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val trace = e?.let { android.util.Log.getStackTraceString(it).lines().take(25).joinToString("\n") }.orEmpty()
        f.appendText("[$stamp] $what\n$trace\n\n")
        // solo lo último (unos 60 KB): no crece sin fin
        if (f.length() > 90_000) f.writeText(f.readText().takeLast(60_000))
    }

    fun errorCount(): Int = runCatching { Regex("""^\[\d{4}-""", RegexOption.MULTILINE).findAll(logFile.readText()).count() }.getOrDefault(0)
    fun clearLog() { runCatching { logFile.delete() } }

    /** El texto que se envía: modelo, Android, versión y los errores. No lleva nombres de canciones ni datos personales */
    fun report(ctx: Context): String {
        val ver = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
        val body = runCatching { logFile.readText() }.getOrDefault("").takeLast(20_000)
        return "Registro de errores de Música $ver\n${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})" +
            (if (lowRam) " · poca memoria" else "") + "\n\n" + body.ifBlank { "Sin errores anotados." }
    }

    fun shareLog(ctx: Context) {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report(ctx))
            .putExtra(Intent.EXTRA_SUBJECT, "Errores de Música")
        ctx.startActivity(Intent.createChooser(i, "Enviar registro de errores").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ================= historial por día =================
    /** (id de la canción, momento en que empezó) · lo más nuevo primero · hasta 3000 */
    var history by mutableStateOf<List<Pair<Long, Long>>>(emptyList()); private set

    private fun loadHistory() {
        history = runCatching {
            val a = JSONArray(prefs.getString("hist", "[]"))
            List(a.length() / 2) { a.getLong(it * 2) to a.getLong(it * 2 + 1) }
        }.getOrDefault(emptyList())
    }

    fun addHistory(id: Long) {
        if (!::prefs.isInitialized) return
        val now = System.currentTimeMillis()
        // la misma canción tocada dos veces seguidas en menos de un minuto cuenta una vez
        history.firstOrNull()?.let { (last, at) -> if (last == id && now - at < 60_000) return }
        val l = (listOf(id to now) + history).take(3000)
        history = l
        val a = JSONArray(); l.forEach { a.put(it.first); a.put(it.second) }
        prefs.edit().putString("hist", a.toString()).apply()
    }

    fun clearHistory() { history = emptyList(); prefs.edit().remove("hist").apply() }

    /** Agrupa por día: «Hoy», «Ayer» o la fecha */
    fun historyByDay(): List<Pair<String, List<Pair<Long, Long>>>> {
        val cal = Calendar.getInstance()
        fun day(ms: Long): Int { cal.timeInMillis = ms; return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR) }
        val today = day(System.currentTimeMillis()); val yest = day(System.currentTimeMillis() - 86_400_000L)
        val fmt = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es"))
        return history.groupBy { day(it.second) }.map { (d, l) ->
            (when (d) { today -> "Hoy"; yest -> "Ayer"; else -> fmt.format(Date(l.first().second)).replaceFirstChar { it.uppercase() } }) to l
        }
    }

    // ================= tu año en música =================
    class Year(val year: Int, val plays: Int, val minutes: Long, val songs: List<Pair<Song, Int>>, val artists: List<Pair<String, Int>>, val fromHistory: Boolean)

    /** Lo más escuchado del año (del historial; si aún es corto, de todas las veces que sonó cada canción) */
    fun year(plays: Map<Long, Int>): Year {
        val y = Calendar.getInstance().get(Calendar.YEAR)
        val start = Calendar.getInstance().apply { set(y, 0, 1, 0, 0, 0) }.timeInMillis
        val h = history.filter { it.second >= start }
        val counts: Map<Long, Int> = if (h.size >= 30) h.groupingBy { it.first }.eachCount() else plays
        val songs = counts.entries.mapNotNull { (id, n) -> Library.byId(id)?.let { it to n } }.sortedByDescending { it.second }
        val artists = songs.flatMap { (s, n) -> NameClean.allArtists("", s.artist).ifEmpty { listOf(s.artist) }.map { it to n } }
            .filter { it.first != "Artista desconocido" }
            .groupBy({ it.first.trim() }, { it.second }).mapValues { it.value.sum() }.entries.sortedByDescending { it.value }.map { it.key to it.value }
        val total = songs.sumOf { it.second }
        val minutes = songs.sumOf { (s, n) -> s.durationMs * n } / 60_000
        return Year(y, total, minutes, songs.take(5), artists.take(5), h.size >= 30)
    }

    // ================= actualizaciones =================
    const val REPO = "juanchamizo2003/Reproductor_de_musica_online"
    class Update(val version: String, val notes: String, val apkUrl: String?, val page: String)
    /** Versión nueva encontrada en GitHub (null = estás al día o no se pudo revisar) */
    var update by mutableStateOf<Update?>(null)
    /** Ya se mostró el aviso en esta sesión */
    var updateShown = false
    /** El aviso corto de una versión nueva sale una sola vez por versión (no cada vez que abres la app) */
    fun shouldTellUpdate(v: String): Boolean = prefs.getString("updTold", null) != v
    fun toldUpdate(v: String) { prefs.edit().putString("updTold", v).apply() }

    /** Novedades de cada versión: se muestran una vez al abrir la app después de actualizar (van en la app: sin internet también) */
    val WHATS_NEW = mapOf(
        "10.32" to listOf(
            "Televisor: mientras suena allá, los botones del celular (reproducir, siguiente, anterior y la barra) manejan el televisor",
            "Televisor: el celular muestra la canción que suena allá, con su portada, su tiempo y su letra",
            "Televisor: lo que elijas en el celular mientras estás conectado suena en el televisor",
            "Televisor: las canciones del teléfono se le pasan por el Wi-Fi tal cual (ya no se buscan en YouTube ni salta a otra)",
        ),
        "10.31" to listOf(
            "Videos: la letra ya no va adelantada en los videoclips con intro (se ajusta sola)",
            "Videos: el botón «Letra» permite atrasarla o adelantarla de a 1 segundo (se recuerda en cada canción)",
        ),
        "10.30" to listOf(
            "Televisor: la letra en pantalla completa ahora se ve como en Spotify (portada y título a la izquierda, letra a la derecha), con karaoke",
            "Videos: la letra de la canción sale encima del video con karaoke (botón «Letra» arriba para quitarla)",
            "Videos: una barra fina abajo muestra siempre cuánto va del video",
            "Después de actualizar, la app ya no se queda en «Toca para empezar» sin poder poner música",
        ),
        "10.29" to listOf(
            "Televisor: nueva pantalla completa de la letra, con la portada grande a la izquierda y la letra a la derecha",
            "Videos: si YouTube los bloquea por un rato, la app avisa y ya no salta sola por toda la cola",
            "Videos en el televisor: ◀ ▶ adelantan o retroceden 10 segundos",
        ),
        "10.28" to listOf(
            "Televisor: la letra en pantalla completa ocupa toda la pantalla, y el paso de una línea a otra es más fluido",
            "Televisor: la línea de la letra debajo del título sale más grande",
            "Celular: la letra en pantalla completa ya no repite la barra de tiempo (queda solo la de abajo)",
            "Con el tema claro, el artista y los tiempos se leen mejor sobre cualquier portada",
        ),
        "10.27" to listOf(
            "Letra con un estilo nuevo, como en Spotify: fondo de un color de la portada, lo que suena en blanco y lo que viene en oscuro",
            "La letra sale más grande y ya no se agranda ni se desenfoca línea por línea",
            "Reproductor: con portadas claras, el título, los botones y los tiempos ya no se pierden con el fondo",
        ),
        "10.26" to listOf(
            "Televisor: al poner la letra en pantalla completa con OK ya no te saca a la biblioteca",
        ),
        "10.25" to listOf(
            "Canciones en línea: también salen los cantantes invitados («ft.») que antes faltaban",
        ),
        "10.24" to listOf(
            "La línea de la letra debajo del título ya no salta: tiene un alto fijo y cambia con un fundido suave",
        ),
        "10.23" to listOf(
            "Letra en pantalla completa renovada: en el televisor ocupa toda la pantalla, con la canción arriba y el tiempo abajo",
            "La letra pasa de una línea a otra más rápido y fluido",
            "Canciones en línea: debajo del título salen todos los cantantes, y abajo el género y el álbum (antes decía «En línea» dos veces)",
            "Los nombres ya no pierden el «Remix», «En vivo» o «Acústico»",
        ),
        "10.22" to listOf(
            "Letra sin tiempos más clara: resalta la estrofa que va sonando y la deja en el centro; las demás quedan tenues",
            "Letra sin tiempos: un botón arriba para sincronizarla con IA",
            "Televisor: con la letra elegida, ▼ abre sus opciones (editar, sincronizar, buscar otra letra); antes el control no llegaba al ⋮",
            "Televisor: la letra se desliza suave aunque el aparato tenga las animaciones apagadas",
            "Televisor: la ayuda del control sobre la letra sale solo un momento",
        ),
        "10.21" to listOf(
            "Arreglado: a veces, justo después de actualizar, la música sonaba pero la app no dejaba poner otra canción ni pausar",
        ),
        "10.20" to listOf(
            "«Atrás» con el buscador de la biblioteca abierto lo cierra; antes cerraba la app",
            "Televisor: desde un buscador, ◀ ▶ llegan a los botones de al lado (micrófono, cerrar, buscar)",
        ),
        "10.19" to listOf(
            "Televisor: ya se puede salir del buscador de la biblioteca con las flechas; OK abre el teclado para escribir",
            "«Atrás» cierra el buscador de la biblioteca",
            "Televisor: «Personalizar reproductor» muestra el reproductor como se ve en el televisor",
            "Televisor: el control ya no salta la barra de tiempo del reproductor; ahí ◀ ▶ mueven 10 segundos",
            "Televisor: al personalizar, abajo hay una fila (Portada, Barra, Botones, Texto, Colores…) que se elige con el control",
        ),
        "10.18" to listOf(
            "Televisor: la letra se maneja con el control. Llega a ella con las flechas y OK la pone en pantalla completa",
            "En pantalla completa, ▲ ▼ eligen una línea y OK salta a esa parte de la canción",
            "Televisor: la letra va más grande y ocupa más espacio al lado de los controles",
            "«Atrás» con la letra en pantalla completa vuelve al reproductor, ya no lo cierra",
            "Con el tema claro, la letra se lee mejor sobre la portada",
            "Televisor: el buscador de Descargar ya no tiembla cuando salen las búsquedas recientes",
        ),
        "10.17" to listOf(
            "Nuevo diseño de la letra: la línea que suena va en el centro, más grande, y las demás se desvanecen",
            "Fondo con la portada desenfocada y sus colores en movimiento",
            "En las partes sin voz, tres puntos marcan cuánto falta para que vuelva a cantar",
            "Puedes deslizar la letra; con «Volver a la línea actual» (o a los segundos) sigue la canción",
            "Duetos: cada voz a un lado. Letra sin tiempos: estrofas separadas, el coro marcado y se mueve sola",
            "En el ⋮ de la letra › Colores y alineación puedes ponerla a la izquierda o centrada",
        ),
        "10.16" to listOf(
            "«Ver el video» abre los videos de toda tu cola: siguiente y anterior pasan al video de la otra canción",
            "Al terminar un video sigue el de la próxima canción",
            "Las teclas del control remoto y de los audífonos manejan el video, ya no cambian la música de fondo",
        ),
        "10.15" to listOf(
            "Nuevo: «Reproducir en el televisor». En el reproductor del celular, toca el ícono de transmitir (arriba)",
            "La canción sigue en el televisor en el mismo segundo, con las que venían después",
            "Desde el celular puedes pausar y cambiar de canción en el televisor, o volver a escuchar en el celular",
            "Solo hace falta que los dos estén en el mismo Wi-Fi y Música abierta en el televisor",
        ),
        "10.14" to listOf(
            "«Ver el video» ya no se queda cargando: si YouTube niega el video, se pide de nuevo y sigue donde iba",
            "Si vuelve a fallar, baja un poco la calidad sola para que se pueda ver",
            "Si no se puede, el aviso dice la causa real (antes decía que se había cortado el internet)",
            "En el televisor, la flecha arriba llega a «Volver», a la calidad y a «Descargar», y se ve cuál está elegido",
        ),
        "10.13" to listOf(
            "Televisor: el control remoto ahora llega a todo",
            "En la barra de lo que suena se puede ir a anterior, reproducir y siguiente con las flechas",
            "En las canciones y los resultados de búsqueda, la flecha derecha llega al ⋮ y al botón de descarga",
            "El buscador ya no abre el teclado solo al pasar por él: se abre con el botón central",
            "Al abrir la app ya se ve dónde estás, y las opciones de descarga salen en una ventana centrada",
        ),
        "10.12" to listOf(
            "Nuevo: «Tus géneros». Elige reguetón, salsa, vallenato, rock y más en Descargar › Para ti o en Ajustes",
            "Cada género tiene su propia mezcla, y la radio sigue con ese género",
            "«Mezcla para ti» ahora reparte entre tus géneros, y el algoritmo aprende cuáles te gustan más",
            "Lo que ya tienes guardado, del teléfono y en línea, también cuenta para tus gustos",
            "Las versiones nuevas se avisan con calma: un mensaje corto una vez y un puntito en Ajustes",
            "En el televisor, los menús salen como una ventana centrada que se maneja bien con el control",
        ),
        "10.11" to listOf(
            "Nuevo botón «No me gusta» en el reproductor, al lado de la estrella: pasa a la siguiente y la radio aprende a no ponértela",
            "Si te equivocas, toca «Deshacer» o vuelve a tocar el botón",
        ),
        "10.10" to listOf(
            "En el televisor, la cola de reproducción ya se maneja con el control remoto",
            "Al abrir la cola, el control empieza en la canción que suena; al volver, regresa al botón de reproducir",
        ),
        "10.9" to listOf(
            "En el televisor y con el celular acostado, el reproductor muestra la portada grande a la izquierda",
            "El tutorial del inicio ya no se queda trabado si todavía no tienes canciones",
        ),
        "10.8" to listOf(
            "Ahora funciona en Android TV y TV box: aparece en el inicio del televisor con su propio banner",
            "Se maneja con el control remoto: lo que eliges se resalta y puedes moverte con las flechas",
            "En el televisor se ve siempre acostada",
        ),
        "10.7" to listOf(
            "La app abre mucho más rápido: unas 3 veces más rápido que antes",
            "Al abrir, vuelve la canción que estabas escuchando (antes a veces salía «Reproducción aleatoria»)",
        ),
        "10.6" to listOf(
            "Al actualizar, la app te cuenta qué hay de nuevo, como ahora",
            "Portadas de las canciones en línea en alta calidad, también con ahorro de datos",
            "Al borrar una lista puedes quitar también sus canciones en línea",
            "Las listas y Mix de YouTube aparecen mientras cargan: puedes escucharlas antes de que terminen",
            "El porcentaje de las descargas se ve en la barra de notificaciones",
        ),
    )

    /** La versión instalada si se acaba de actualizar (null en la primera instalación o si ya se mostró) */
    fun justUpdated(ctx: Context): String? {
        val cur = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: return null
        val seen = prefs.getString("seenVer", null)
        if (seen == cur) return null
        prefs.edit().putString("seenVer", cur).apply()
        // sin versión guardada: o es la primera vez que se abre la app (no hay nada que contar), o viene de una versión
        // anterior a este aviso (ya había usado la app)
        return if (seen == null && !Store.settings.value.onboarded) null else cur
    }

    private fun parts(v: String) = v.trim().removePrefix("v").removePrefix("V").split('.', '-', ' ').mapNotNull { it.toIntOrNull() }
    fun newer(remote: String, local: String): Boolean {
        val a = parts(remote); val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) { val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }; if (x != y) return x > y }
        return false
    }

    /** La última revisión no pudo hablar con GitHub (sin internet o GitHub no respondió) */
    var checkFailed by mutableStateOf(false)

    /** La página github.com/…/releases/latest redirige a la etiqueta de la última versión; el APK se llama Musica-<versión>.apk */
    private fun viaWeb(): Update? {
        val c = URL("https://github.com/$REPO/releases/latest").openConnection() as HttpURLConnection
        c.instanceFollowRedirects = false
        c.connectTimeout = 8000; c.readTimeout = 8000
        c.setRequestProperty("User-Agent", "Musica-app")
        val loc = c.getHeaderField("Location"); c.responseCode; c.disconnect()
        val tag = loc?.substringAfterLast("/tag/", "")?.substringBefore('?')?.takeIf { it.isNotBlank() } ?: return null
        val v = tag.removePrefix("v")
        return Update(v, "", "https://github.com/$REPO/releases/download/$tag/Musica-$v.apk", "https://github.com/$REPO/releases/tag/$tag")
    }

    /** Revisa en GitHub si hay una versión nueva (como mucho una vez al día, salvo que se pida a mano) */
    suspend fun checkUpdate(ctx: Context, force: Boolean = false): Update? = withContext(Dispatchers.IO) {
        val local = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull().orEmpty()
        if (!force && System.currentTimeMillis() - prefs.getLong("updAt", 0) < 20 * 3600_000L) {
            // sin volver a preguntar a GitHub: la última versión que se encontró queda guardada (antes se perdía al cerrar la app)
            val saved = update ?: prefs.getString("updVer", null)?.let { Update(it, prefs.getString("updNotes", "").orEmpty(), prefs.getString("updApk", null), prefs.getString("updPage", "").orEmpty()) }
            val u = saved?.takeIf { newer(it.version, local) }
            withContext(Dispatchers.Main) { update = u }
            return@withContext u
        }
        if (Online.net(ctx) == "none") { checkFailed = true; return@withContext null }
        val r = runCatching {
            val c = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 8000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("User-Agent", "Musica-app")
            if (c.responseCode != 200) { log("Revisar actualizaciones", Exception("GitHub respondió ${c.responseCode}")); c.disconnect(); return@runCatching null }
            val o = JSONObject(c.inputStream.bufferedReader().use { it.readText() }); c.disconnect()
            val tag = o.optString("tag_name")
            val assets = o.optJSONArray("assets") ?: JSONArray()
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk") }?.optString("browser_download_url")
            Update(tag.removePrefix("v"), o.optString("body").trim(), apk, o.optString("html_url"))
        }.onFailure { log("Revisar actualizaciones", it) }.getOrNull()
            // la API deja pocas consultas por hora a cada red: si se acabaron, se mira la página pública de la última versión
            ?: runCatching { viaWeb() }.onFailure { log("Revisar actualizaciones (página)", it) }.getOrNull()
        checkFailed = r == null
        if (r != null) prefs.edit().putLong("updAt", System.currentTimeMillis())
            .putString("updVer", r.version).putString("updNotes", r.notes).putString("updApk", r.apkUrl).putString("updPage", r.page).apply()
        val u = r?.takeIf { newer(it.version, local) }
        withContext(Dispatchers.Main) { update = u }
        u
    }

    /** Baja el APK nuevo con el administrador de descargas de Android y abre el instalador al terminar */
    fun downloadUpdate(ctx: Context, u: Update): Long? = runCatching {
        val url = u.apkUrl ?: return null
        val dm = ctx.getSystemService(android.app.DownloadManager::class.java)
        val req = android.app.DownloadManager.Request(android.net.Uri.parse(url))
            .setTitle("Música ${u.version}")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(ctx, android.os.Environment.DIRECTORY_DOWNLOADS, "Musica-${u.version}.apk")
        File(ctx.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), "Musica-${u.version}.apk").delete()
        dm.enqueue(req)
    }.onFailure { log("Bajar actualización", it) }.getOrNull()

    /** 0..100, o -1 si falló; 100 = listo */
    fun downloadProgress(ctx: Context, id: Long): Int = runCatching {
        val dm = ctx.getSystemService(android.app.DownloadManager::class.java)
        dm.query(android.app.DownloadManager.Query().setFilterById(id)).use { c ->
            if (!c.moveToFirst()) return -1
            when (c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS))) {
                android.app.DownloadManager.STATUS_SUCCESSFUL -> 100
                android.app.DownloadManager.STATUS_FAILED -> -1
                else -> {
                    val done = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val all = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    if (all > 0) (done * 99 / all).toInt() else 0
                }
            }
        }
    }.getOrDefault(-1)

    fun install(ctx: Context, id: Long) {
        val dm = ctx.getSystemService(android.app.DownloadManager::class.java)
        val uri = dm.getUriForDownloadedFile(id) ?: return
        // Android pide una vez permitir «instalar apps desconocidas» para Música
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            runCatching {
                ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:" + ctx.packageName))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            return
        }
        runCatching {
            ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { log("Abrir instalador", it) }
    }

    // ================= despertador con música =================
    var alarmOn by mutableStateOf(false); private set
    var alarmH by mutableStateOf(7); private set
    var alarmM by mutableStateOf(0); private set

    fun setAlarm(ctx: Context, on: Boolean, h: Int = alarmH, m: Int = alarmM) {
        alarmOn = on; alarmH = h; alarmM = m
        prefs.edit().putBoolean("alarmOn", on).putInt("alarmH", h).putInt("alarmM", m).apply()
        schedule(ctx)
    }

    /** El próximo momento de la alarma (hoy si aún no pasó, si no mañana) */
    fun nextAlarm(): Long {
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, alarmH); set(Calendar.MINUTE, alarmM); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        if (c.timeInMillis <= System.currentTimeMillis() + 5_000) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    private fun alarmIntent(ctx: Context): PendingIntent {
        val i = Intent(ctx, com.jdct.reproductor.playback.PlaybackService::class.java).setAction(ALARM_ACTION)
        return PendingIntent.getForegroundService(ctx, 77, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
    const val ALARM_ACTION = "jdct.ALARM"

    /** Programa (o quita) la alarma en Android. Se llama al cambiarla, al sonar y al encender el teléfono */
    fun schedule(ctx: Context) {
        if (!::prefs.isInitialized) init(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent(ctx)
        am.cancel(pi)
        if (!alarmOn) return
        val at = nextAlarm()
        runCatching {
            val show = PendingIntent.getActivity(ctx, 78, Intent(ctx, com.jdct.reproductor.MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        }.onFailure {
            // sin permiso de alarma exacta: suena igual, con unos minutos de diferencia como mucho
            log("Programar alarma exacta", it)
            runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
        }
    }

    fun alarmLabel(): String = "%d:%02d %s".format(if (alarmH % 12 == 0) 12 else alarmH % 12, alarmM, if (alarmH < 12) "a. m." else "p. m.")

    // ================= guardar la biblioteca en línea para escucharla sin internet =================
    var autoSave by mutableStateOf(true); private set
    fun useAutoSave(v: Boolean) { autoSave = v; prefs.edit().putBoolean("autoSave", v).apply() }

    // ================= importar de Spotify =================
    fun isSpotify(link: String) = Regex("""https?://open\.spotify\.com/(intl-[a-z]+/)?(playlist|album|track)/[A-Za-z0-9]+""", RegexOption.IGNORE_CASE).containsMatchIn(link.trim())

    /** Nombre y canciones (título, artista) de una lista, álbum o canción de Spotify, desde su página pública (sin cuenta) */
    suspend fun spotify(link: String): Pair<String, List<Pair<String, String>>> = withContext(Dispatchers.IO) {
        val m = Regex("""open\.spotify\.com/(?:intl-[a-z]+/)?(playlist|album|track)/([A-Za-z0-9]+)""", RegexOption.IGNORE_CASE).find(link) ?: error("Enlace no válido")
        val (k0, id) = m.destructured
        val kind = k0.lowercase()
        val c = URL("https://open.spotify.com/embed/$kind/$id").openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
        val html = c.inputStream.bufferedReader().use { it.readText() }; c.disconnect()
        fun unesc(s: String) = runCatching { JSONObject("{\"v\":\"$s\"}").getString("v") }.getOrDefault(s)
        val name = Regex(""""type":"$kind","name":"((?:[^"\\]|\\.)*)"""").find(html)?.groupValues?.get(1)?.let(::unesc) ?: "Spotify"
        val tl = html.substringAfter("\"trackList\":[", "")
        val tracks = Regex(""""title":"((?:[^"\\]|\\.)*)","subtitle":"((?:[^"\\]|\\.)*)"""").findAll(tl)
            .map { unesc(it.groupValues[1]) to unesc(it.groupValues[2]).replace(" ", " ") }.toList()
            .ifEmpty { if (kind == "track") listOf(name to (Regex(""""artists":\[\{"name":"((?:[^"\\]|\\.)*)"""").find(html)?.groupValues?.get(1)?.let(::unesc) ?: "")) else emptyList() }
        name to tracks.distinct()
    }
}
