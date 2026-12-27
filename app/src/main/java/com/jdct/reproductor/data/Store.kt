package com.jdct.reproductor.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Todo lo que el usuario cambia: favoritas, listas, ediciones, filtros y ajustes. Se guarda en state.json. */
object Store {
    val favorites = MutableStateFlow<Set<Long>>(emptySet())
    val hidden = MutableStateFlow<Set<Long>>(emptySet())
    val allowed = MutableStateFlow<Set<Long>>(emptySet())
    val playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val overrides = MutableStateFlow<Map<Long, Override>>(emptyMap())
    val recent = MutableStateFlow<List<Long>>(emptyList())
    /** Veces que sonó cada canción (para «Más escuchadas») */
    val plays = MutableStateFlow<Map<Long, Int>>(emptyMap())
    /** Canciones en línea que el usuario guardó en su biblioteca (aparecen en Canciones) */
    val olib = MutableStateFlow<Set<Long>>(emptySet())
    val settings = MutableStateFlow(Settings())
    /** Sube cada vez que cambia una portada, para recargar imágenes. */
    val artVersion = MutableStateFlow(0)

    lateinit var filesDir: File
        private set
    private lateinit var file: File
    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ready = false

    @OptIn(FlowPreview::class)
    fun init(ctx: Context) {
        if (ready) return
        ready = true
        filesDir = ctx.filesDir
        file = File(filesDir, "state.json")
        prefs = ctx.getSharedPreferences("player", Context.MODE_PRIVATE)
        if (file.exists()) runCatching { fromJson(JSONObject(file.readText())) }
        Online.init(ctx)
        Taste.init(ctx)
        Extras.init(ctx)
        // celular con poca memoria: empieza con el reproductor «Simple» (se puede cambiar en Ajustes)
        if (Extras.lowRam && !settings.value.onboarded && settings.value.playerStyle == "inter") settings.update { it.copy(playerStyle = "simple") }
        scope.launch {
            merge(favorites, hidden, allowed, playlists, overrides, recent, plays, olib, settings)
                .debounce(500)
                .collect { runCatching { file.writeText(toJson().toString()) } }
        }
    }

    // ---------- acciones ----------
    fun toggleFav(id: Long) {
        favorites.update { if (id in it) it - id else it + id }
        if (id in favorites.value) {
            addToLib(listOf(id))
            // a tus gustos: una favorita pesa como varias escuchadas completas
            Library.byId(id)?.let { Taste.rememberName(it.artist); Taste.liked(it.title, it.artist) }
        }
    }
    /** Al agregar una en línea a favoritas o a una lista, entra sola a la biblioteca */
    fun addToLib(ids: Collection<Long>) { val on = ids.filter { Online.isOnline(it) }; if (on.isNotEmpty()) olib.update { it + on } }
    fun removeFromLib(ids: Collection<Long>) = olib.update { it - ids.toSet() }
    fun setHidden(ids: Collection<Long>, value: Boolean) = hidden.update { if (value) it + ids else it - ids.toSet() }
    fun setAllowed(id: Long, value: Boolean) = allowed.update { if (value) it + id else it - id }
    fun addRecent(id: Long) = recent.update { (listOf(id) + it.filter { x -> x != id }).take(50) }
    fun addPlay(id: Long) = plays.update { it + (id to (it[id] ?: 0) + 1) }
    fun updateSettings(f: (Settings) -> Settings) = settings.update(f)
    fun setOverride(id: Long, o: Override) = overrides.update { it + (id to o) }
    fun removeOverride(id: Long) = overrides.update { it - id }

    fun newPlaylist(name: String, ids: List<Long>): Playlist {
        val p = Playlist((playlists.value.maxOfOrNull { it.id } ?: 0) + 1, name, ids.distinct())
        playlists.update { it + p }
        addToLib(ids)
        return p
    }
    fun addToPlaylist(pid: Long, ids: List<Long>): Int {
        addToLib(ids)
        var added = 0
        playlists.update { list ->
            list.map { p ->
                if (p.id != pid) p else {
                    val n = ids.filter { it !in p.songs }.distinct()
                    added = n.size
                    p.copy(songs = p.songs + n)
                }
            }
        }
        return added
    }
    /** Deja la lista con el orden dado (p. ej. el del álbum); lo demás que tenga queda al final */
    fun mergePlaylist(pid: Long, ordered: List<Long>) {
        addToLib(ordered)
        playlists.update { l -> l.map { p -> if (p.id != pid) p else p.copy(songs = (ordered + p.songs.filter { it !in ordered }).distinct()) } }
    }
    fun removeFromPlaylist(pid: Long, id: Long) =
        playlists.update { l -> l.map { if (it.id == pid) it.copy(songs = it.songs - id) else it } }
    fun renamePlaylist(pid: Long, name: String) =
        playlists.update { l -> l.map { if (it.id == pid) it.copy(name = name) else it } }
    fun deletePlaylist(pid: Long) = playlists.update { l -> l.filter { it.id != pid } }
    /** Canciones en línea que solo están en estas listas (no en favoritas ni en otra lista): se pueden quitar junto con ellas */
    fun onlineOnlyIn(pids: Collection<Long>): List<Long> {
        val ps = pids.toSet()
        val others = playlists.value.filter { it.id !in ps }.flatMap { it.songs }.toSet()
        val fav = favorites.value
        val lib = olib.value
        return playlists.value.filter { it.id in ps }.flatMap { it.songs }.distinct()
            .filter { Online.isOnline(it) && it in lib && it !in fav && it !in others }
    }
    fun restorePlaylist(p: Playlist, index: Int) =
        playlists.update { l -> l.toMutableList().apply { add(index.coerceIn(0, size), p) } }

    /** Cambia una canción por otra en favoritas, listas y recientes (la versión en línea por la descargada) */
    fun replaceId(old: Long, new: Long) {
        favorites.update { if (old in it) it - old + new else it }
        recent.update { l -> l.map { if (it == old) new else it }.distinct() }
        olib.update { it - old }
        plays.update { m -> m[old]?.let { n -> m - old + (new to n + (m[new] ?: 0)) } ?: m }
        playlists.update { l -> l.map { p -> if (old in p.songs) p.copy(songs = p.songs.map { if (it == old) new else it }.distinct()) else p } }
    }
    /** Mueve una canción dentro de una lista */
    fun movePlaylistSong(pid: Long, from: Int, to: Int) = playlists.update { l ->
        l.map { p ->
            if (p.id != pid || from !in p.songs.indices || to !in p.songs.indices) p
            else p.copy(songs = p.songs.toMutableList().apply { add(to, removeAt(from)) })
        }
    }

    fun forgetSongs(ids: Collection<Long>) {
        val s = ids.toSet()
        favorites.update { it - s }
        hidden.update { it - s }
        allowed.update { it - s }
        recent.update { l -> l.filter { it !in s } }
        plays.update { it - s }
        olib.update { it - s }
        playlists.update { l -> l.map { p -> p.copy(songs = p.songs.filter { it !in s }) } }
        s.forEach { coverFile(it).delete() }
    }

    fun coverFile(id: Long) = File(filesDir, "covers/$id.jpg")
    fun bumpArt() = artVersion.update { it + 1 }

    // ---------- última reproducción (para reanudar y para el widget) ----------
    fun savePlayer(ids: List<Long>, index: Int, posMs: Long) {
        prefs.edit().putString("q", ids.joinToString(",")).putInt("i", index).putLong("p", posMs).apply()
    }
    /** Aleatorio: se recuerda al cerrar la app, con el orden original para poder volver a él */
    fun saveShuffle(on: Boolean, original: List<Long>?) {
        prefs.edit().putBoolean("sh", on).putString("shq", original.orEmpty().joinToString(",")).apply()
    }
    fun loadShuffle(): Pair<Boolean, List<Long>?> =
        prefs.getBoolean("sh", false) to prefs.getString("shq", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }.ifEmpty { null }

    /** Repetir (toda / una / no): se recuerda al cerrar la app */
    fun saveRepeat(mode: Int) { prefs.edit().putInt("rep", mode).apply() }
    fun loadRepeat(): Int = prefs.getInt("rep", 2)

    fun loadPlayer(): Triple<List<Long>, Int, Long> {
        val ids = prefs.getString("q", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        return Triple(ids, prefs.getInt("i", 0), prefs.getLong("p", 0))
    }

    // ---------- JSON ----------
    fun toJson(): JSONObject = JSONObject().apply {
        put("favorites", JSONArray(favorites.value.toList()))
        put("hidden", JSONArray(hidden.value.toList()))
        put("allowed", JSONArray(allowed.value.toList()))
        put("recent", JSONArray(recent.value))
        put("olib", JSONArray(olib.value.toList()))
        put("plays", JSONObject().apply { plays.value.forEach { (id, n) -> put(id.toString(), n) } })
        put("playlists", JSONArray().apply {
            playlists.value.forEach { p ->
                put(JSONObject().put("id", p.id).put("name", p.name).put("songs", JSONArray(p.songs)))
            }
        })
        put("overrides", JSONObject().apply {
            overrides.value.forEach { (id, o) ->
                put(id.toString(), JSONObject().apply {
                    o.title?.let { put("title", it) }
                    o.artist?.let { put("artist", it) }
                    o.album?.let { put("album", it) }
                })
            }
        })
        put("settings", settingsToJson(settings.value))
    }

    fun fromJson(o: JSONObject) {
        fun longs(k: String): List<Long> = o.optJSONArray(k)?.let { a -> List(a.length()) { a.optLong(it) } } ?: emptyList()
        favorites.value = longs("favorites").toSet()
        hidden.value = longs("hidden").toSet()
        allowed.value = longs("allowed").toSet()
        recent.value = longs("recent")
        // antes de existir la biblioteca en línea: entran las que ya estaban en favoritas o en listas
        olib.value = if (o.has("olib")) longs("olib").toCollection(LinkedHashSet())
            else (longs("favorites") + (o.optJSONArray("playlists")?.let { a -> (0 until a.length()).flatMap { i -> a.getJSONObject(i).optJSONArray("songs")?.let { s -> List(s.length()) { s.optLong(it) } } ?: emptyList() } } ?: emptyList()))
                .filter { Online.isOnline(it) }.toCollection(LinkedHashSet())
        plays.value = o.optJSONObject("plays")?.let { j -> j.keys().asSequence().mapNotNull { k -> k.toLongOrNull()?.let { it to j.optInt(k) } }.toMap() } ?: emptyMap()
        playlists.value = o.optJSONArray("playlists")?.let { a ->
            List(a.length()) { i ->
                val p = a.getJSONObject(i)
                val s = p.optJSONArray("songs")
                Playlist(p.optLong("id"), p.optString("name"), s?.let { arr -> List(arr.length()) { arr.optLong(it) } } ?: emptyList())
            }
        } ?: emptyList()
        overrides.value = o.optJSONObject("overrides")?.let { ov ->
            ov.keys().asSequence().mapNotNull { k ->
                val x = ov.optJSONObject(k) ?: return@mapNotNull null
                val id = k.toLongOrNull() ?: return@mapNotNull null
                id to Override(x.optString("title").ifEmpty { null }, x.optString("artist").ifEmpty { null }, x.optString("album").ifEmpty { null })
            }.toMap()
        } ?: emptyMap()
        o.optJSONObject("settings")?.let { settings.value = settingsFromJson(it) }
    }

    private fun settingsToJson(s: Settings) = JSONObject().apply {
        put("sizeOn", s.sizeOn); put("minKB", s.minKB); put("durOn", s.durOn); put("minSec", s.minSec)
        put("excludedFolders", JSONArray(s.excludedFolders.toList()))
        put("bgPlay", s.bgPlay); put("resume", s.resume); put("theme", s.theme)
        put("eqOn", s.eqOn); put("eqPreset", s.eqPreset); put("eqBands", JSONArray(s.eqBands))
        put("bass", s.bass); put("virt", s.virt); put("xfade", s.xfade); put("xfadeSec", s.xfadeSec)
        put("normVol", s.normVol); put("hpPause2", s.hpPause); put("hpResume", s.hpResume)
        put("speed", s.speed.toDouble()); put("sortKey", s.sortKey); put("sortDesc", s.sortDesc)
        put("batteryAsked", s.batteryAsked); put("battDenied", s.battDenied)
        put("hideWhatsApp", s.hideWhatsApp)
        put("playerStyle", s.playerStyle)
        put("onboarded", s.onboarded)
        put("keepAwake", s.keepAwake); put("mixOthers", s.mixOthers)
        put("pfx", pfxToJson(s.pfx))
        put("tipsSeen", org.json.JSONArray(s.tipsSeen.toList())); put("nameSkip", org.json.JSONArray(s.nameSkip.toList())); put("saver", s.saver); put("lockPlayer", s.lockPlayer); put("resumeLong", s.resumeLong); put("autoLyrics", s.autoLyrics); put("cleanNames", s.cleanNames); put("aiAuto", s.aiAuto); put("aiPref", s.aiPref); put("tourFull", s.tourFull); put("tourLeft", org.json.JSONArray(s.tourLeft)); put("tourTotal", s.tourTotal); put("narrate", s.narrate)
        put("autoTime", s.autoTime); put("autoDay", s.autoDay); put("autoNight", s.autoNight)
        put("songColors", JSONObject().apply { s.songColors.forEach { (id, c) -> put(id.toString(), JSONObject().put("t", c.first).put("l", c.second)) } })
        put("songKara", JSONObject().apply { s.songKara.forEach { (id, c) -> put(id.toString(), c) } })
        put("designs", org.json.JSONArray().apply {
            s.designs.forEach { d -> put(JSONObject().apply { put("id", d.id); put("name", d.name); put("style", d.style); put("pfx", pfxToJson(d.pfx)) }) }
        })
    }

    fun pfxToJson(p: Pfx): JSONObject = JSONObject().apply {
        put("shape", p.shape); put("glow", p.glow); put("beat", p.beat); put("rings", p.rings); put("radial", p.radial)
        put("particles", p.particles); put("bgMode", p.bgMode); put("bar", p.bar); put("bgAmt", p.bgAmt)
        put("color", p.color); put("liveLyr", p.liveLyr); put("info", p.info)
        put("cov", p.cov); put("bgKind", p.bgKind); put("bgColor", p.bgColor); put("bgVer", p.bgVer); put("bgVignette", p.bgVignette); put("bgGlow", p.bgGlow); put("bgStars", p.bgStars); put("bgGrain", p.bgGrain); put("bgPulse", p.bgPulse)
        put("aura", p.aura); put("cwave", p.cwave); put("orbits", p.orbits); put("rays", p.rays); put("burst", p.burst)
        put("glitch", p.glitch); put("reflect", p.reflect); put("anim", p.anim)
        put("playShape", p.playShape); put("playColor", p.playColor); put("hideShuf", p.hideShuf); put("hideRep", p.hideRep); put("clock", p.clock)
        put("font", p.font); put("titleSize", p.titleSize); put("lyrSz", p.lyrSz); put("karaoke", p.karaoke); put("blur", p.blur)
        put("gestVol", p.gestVol); put("gestSwipe", p.gestSwipe); put("gestHold", p.gestHold)
        put("titleColor", p.titleColor); put("lyrColor", p.lyrColor); put("karaColor", p.karaColor); put("lyrAlign", p.lyrAlign); put("volFx", p.volFx)
        put("barColor", p.barColor); put("barTimes", p.barTimes); put("barHead", p.barHead); put("playAnim", p.playAnim); put("btnSize", p.btnSize); put("btnBounce", p.btnBounce); put("btnStyle", p.btnStyle); put("barAnim", p.barAnim); put("bgMix", p.bgMix)
    }

    fun pfxFromJson(o: JSONObject?): Pfx {
        val d = Pfx()
        if (o == null) return d
        return Pfx(
            shape = o.optString("shape", d.shape).takeIf { it in COVER_SHAPES } ?: d.shape,
            glow = o.optBoolean("glow", d.glow), beat = o.optBoolean("beat", d.beat), rings = o.optBoolean("rings", d.rings),
            radial = o.optBoolean("radial", d.radial), particles = o.optBoolean("particles", d.particles),
            bgMode = o.optString("bgMode", d.bgMode).takeIf { it in setOf("still", "slow", "waves") } ?: d.bgMode,
            bar = o.optString("bar", d.bar).takeIf { it in BAR_KINDS } ?: d.bar,
            bgAmt = o.optInt("bgAmt", d.bgAmt).coerceIn(20, 100), color = o.optString("color", d.color),
            liveLyr = o.optBoolean("liveLyr", d.liveLyr), info = o.optBoolean("info", d.info),
            cov = o.optInt("cov", d.cov).coerceIn(40, 100),
            bgKind = o.optString("bgKind", d.bgKind).takeIf { it in setOf("cover", "gradient", "color", "image") } ?: d.bgKind,
            bgVignette = o.optBoolean("bgVignette", false), bgGlow = o.optBoolean("bgGlow", false), bgStars = o.optBoolean("bgStars", false), bgGrain = o.optBoolean("bgGrain", false), bgPulse = o.optBoolean("bgPulse", false),
            bgColor = o.optString("bgColor", d.bgColor), bgVer = o.optInt("bgVer", 0),
            aura = o.optBoolean("aura", d.aura), cwave = o.optBoolean("cwave", d.cwave), orbits = o.optBoolean("orbits", d.orbits),
            rays = o.optBoolean("rays", d.rays), burst = o.optBoolean("burst", d.burst), glitch = o.optBoolean("glitch", d.glitch),
            reflect = o.optBoolean("reflect", d.reflect),
            anim = o.optString("anim", d.anim).takeIf { it in setOf("none", "slide", "fade", "zoom", "spin") } ?: d.anim,
            playShape = o.optString("playShape", d.playShape).takeIf { it in PLAY_SHAPES } ?: d.playShape,
            playColor = o.optString("playColor", d.playColor).takeIf { it in setOf("auto", "white", "gray") || it.startsWith("#") } ?: d.playColor,
            hideShuf = o.optBoolean("hideShuf", d.hideShuf), hideRep = o.optBoolean("hideRep", d.hideRep), clock = o.optBoolean("clock", d.clock),
            font = o.optString("font", d.font).takeIf { it in setOf("moderna", "clasica", "condensada", "manuscrita") } ?: d.font,
            titleSize = o.optString("titleSize", d.titleSize).takeIf { it in setOf("s", "m", "l") } ?: d.titleSize,
            lyrSz = o.optString("lyrSz", d.lyrSz).takeIf { it in setOf("s", "m", "l") } ?: d.lyrSz,
            karaoke = o.optBoolean("karaoke", d.karaoke), blur = o.optInt("blur", d.blur).coerceIn(0, 40),
            titleColor = o.optString("titleColor", d.titleColor), volFx = o.optBoolean("volFx", d.volFx), lyrColor = o.optString("lyrColor", d.lyrColor), karaColor = o.optString("karaColor", d.karaColor),
            lyrAlign = o.optString("lyrAlign", d.lyrAlign).takeIf { it in setOf("auto", "start", "center") } ?: d.lyrAlign,
            gestVol = o.optBoolean("gestVol", d.gestVol), gestSwipe = o.optBoolean("gestSwipe", d.gestSwipe), gestHold = o.optBoolean("gestHold", d.gestHold),
            barColor = o.optString("barColor", d.barColor), barTimes = o.optBoolean("barTimes", d.barTimes),
            barHead = o.optString("barHead", d.barHead).takeIf { it in setOf("line", "dot", "none") } ?: d.barHead,
            playAnim = o.optString("playAnim", d.playAnim).takeIf { it in PLAY_ANIMS } ?: d.playAnim,
            btnSize = o.optString("btnSize", d.btnSize).takeIf { it in setOf("s", "m", "l") } ?: d.btnSize, btnBounce = o.optBoolean("btnBounce", d.btnBounce),
            btnStyle = o.optString("btnStyle", d.btnStyle).takeIf { it in setOf("plain", "bg", "color", "glow") } ?: d.btnStyle,
            barAnim = o.optString("barAnim", d.barAnim).takeIf { it in BAR_ANIMS } ?: d.barAnim,
            bgMix = o.optBoolean("bgMix", false),
        )
    }

    private fun settingsFromJson(o: JSONObject): Settings {
        val d = Settings()
        val folders = o.optJSONArray("excludedFolders")?.let { a -> List(a.length()) { a.optString(it) }.toSet() } ?: d.excludedFolders
        val bands = o.optJSONArray("eqBands")?.let { a -> List(5) { a.optInt(it, 0) } } ?: d.eqBands
        return Settings(
            sizeOn = o.optBoolean("sizeOn", d.sizeOn), minKB = o.optInt("minKB", d.minKB),
            durOn = o.optBoolean("durOn", d.durOn), minSec = o.optInt("minSec", d.minSec),
            excludedFolders = folders,
            bgPlay = o.optBoolean("bgPlay", d.bgPlay), resume = o.optBoolean("resume", d.resume),
            theme = o.optString("theme", d.theme),
            eqOn = o.optBoolean("eqOn", d.eqOn), eqPreset = o.optString("eqPreset", d.eqPreset), eqBands = bands,
            bass = o.optInt("bass", d.bass), virt = o.optInt("virt", d.virt),
            xfade = o.optBoolean("xfade", d.xfade), xfadeSec = o.optInt("xfadeSec", d.xfadeSec),
            normVol = o.optBoolean("normVol", d.normVol),
            hpPause = o.optBoolean("hpPause2", d.hpPause), hpResume = o.optBoolean("hpResume", d.hpResume),
            speed = o.optDouble("speed", 1.0).toFloat(),
            sortKey = o.optString("sortKey", d.sortKey), sortDesc = o.optBoolean("sortDesc", d.sortDesc),
            batteryAsked = o.optBoolean("batteryAsked", d.batteryAsked), battDenied = o.optInt("battDenied", 0),
            hideWhatsApp = o.optBoolean("hideWhatsApp", d.hideWhatsApp),
            playerStyle = o.optString("playerStyle", d.playerStyle).takeIf { it in setOf("simple", "inter", "futur") } ?: d.playerStyle,
            onboarded = o.optBoolean("onboarded", d.onboarded),
            pfx = pfxFromJson(o.optJSONObject("pfx")),
            saver = o.optBoolean("saver", true), lockPlayer = o.optBoolean("lockPlayer", false),
            resumeLong = o.optBoolean("resumeLong", true), autoLyrics = o.optBoolean("autoLyrics", true), cleanNames = o.optBoolean("cleanNames", true), aiAuto = o.optBoolean("aiAuto", true), aiPref = o.optString("aiPref", "auto"), tourFull = o.optBoolean("tourFull", false), tourLeft = o.optJSONArray("tourLeft")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList(), tourTotal = o.optInt("tourTotal", 5), narrate = o.optBoolean("narrate", false),
            autoTime = o.optBoolean("autoTime", false), autoDay = o.optLong("autoDay", 0), autoNight = o.optLong("autoNight", 0),
            songColors = o.optJSONObject("songColors")?.let { m ->
                m.keys().asSequence().mapNotNull { k -> val c = m.optJSONObject(k) ?: return@mapNotNull null; k.toLongOrNull()?.let { it to (c.optString("t", "auto") to c.optString("l", "auto")) } }.toMap()
            } ?: emptyMap(),
            songKara = o.optJSONObject("songKara")?.let { m -> m.keys().asSequence().mapNotNull { k -> k.toLongOrNull()?.let { it to m.optString(k, "auto") } }.toMap() } ?: emptyMap(),
            tipsSeen = o.optJSONArray("tipsSeen")?.let { a -> List(a.length()) { a.optString(it) }.toSet() } ?: emptySet(),
            nameSkip = o.optJSONArray("nameSkip")?.let { a -> List(a.length()) { a.optLong(it) }.toSet() } ?: emptySet(),
            designs = o.optJSONArray("designs")?.let { a -> List(a.length()) { a.optJSONObject(it) }.filterNotNull().map {
                Design(it.optLong("id"), it.optString("name", "Mi diseño"), pfxFromJson(it.optJSONObject("pfx")), it.optString("style", "futur"))
            } } ?: emptyList(),
            keepAwake = o.optBoolean("keepAwake", false),
            mixOthers = o.optBoolean("mixOthers", true),
        )
    }
}
