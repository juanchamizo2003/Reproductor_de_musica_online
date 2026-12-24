package com.jdct.reproductor.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.last
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchExtractor
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.VideoStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Un resultado de YouTube. kind: "song" (canción o video), "album" (álbum o playlist) o "artist".
 * [album]: nombre del álbum cuando la canción viene de uno (se escribe dentro del archivo).
 */
data class YtItem(
    val url: String, val title: String, val artist: String, val durationSec: Long, val thumb: String?,
    val kind: String = "song", val count: Long = -1, val album: String? = null,
    /** Miniatura pequeña para las listas (la grande, [thumb], se usa para la portada del archivo) */
    val small: String? = null,
)

/**
 * Una forma de bajar un video. [vItag]: la imagen (si ya trae sonido, [aItag] es nulo);
 * [aItag]: el sonido (que se une a la imagen, o solo, si [audioOnly]). [bytes]: tamaño aproximado.
 */
class VideoOpt(val title: String, val sub: String, val bytes: Long, val vItag: Int?, val aItag: Int?,
               val ext: String, val mime: String, val audioOnly: Boolean)

/** Una página de resultados y cómo pedir la siguiente */
class YtPage(val items: List<YtItem>, internal val more: (suspend () -> YtPage)?)

/** Un álbum o playlist con todas sus canciones */
/** [done] = ya llegaron todas las páginas (mientras es false se sigue cargando el resto) */
class YtCollection(val title: String, val artist: String, val thumb: String?, val items: List<YtItem>, val done: Boolean = true)

/**
 * Módulo «Descargar»: busca en YouTube / YouTube Music y baja el audio a Música/Descargas,
 * donde la biblioteca lo encuentra sola. Usa NewPipeExtractor (sin claves ni cuentas).
 */
object YtDownloader {
    const val UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
    @Volatile private var ready = false

    fun init() {
        if (ready) return
        synchronized(this) {
            if (ready) return
            val loc = Locale.getDefault()
            NewPipe.init(HttpDl, Localization(loc.language.ifEmpty { "es" }, loc.country.ifEmpty { null }),
                ContentCountry(loc.country.ifEmpty { "US" }))
            ready = true
        }
    }

    private val YT_URL = Regex("""(?i)^(https?://)?(www\.|m\.|music\.)?(youtube\.com|youtu\.be)/\S+""")
    fun isLink(q: String) = YT_URL.matches(q.trim())
    fun isPlaylistLink(q: String) = isLink(q) && Regex("""[?&]list=""").containsMatchIn(q)

    /** mode: songs (YouTube Music) · videos · albums · artists. Un enlace de video da ese video. */
    suspend fun search(q: String, mode: String): YtPage = withContext(Dispatchers.IO) {
        init()
        val text = q.trim()
        if (isLink(text) && !isPlaylistLink(text)) {
            val i = StreamInfo.getInfo(ServiceList.YouTube, text)
            // un video suele llamarse «Artista - Canción»: se quita el artista repetido
            val art = cleanArtist(i.uploaderName)
            val name = i.name.split(Regex("""\s[-–—]\s"""), limit = 2).let { p -> if (p.size == 2 && p[0].trim().equals(art, true)) p[1].trim() else i.name }
            return@withContext YtPage(listOf(YtItem(i.url, name, art, i.duration, bestThumb(i.thumbnails))), null)
        }
        val f = when (mode) {
            "videos" -> YoutubeSearchQueryHandlerFactory.VIDEOS
            "albums" -> YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS
            "artists" -> YoutubeSearchQueryHandlerFactory.MUSIC_ARTISTS
            else -> YoutubeSearchQueryHandlerFactory.MUSIC_SONGS
        }
        val ex = ServiceList.YouTube.getSearchExtractor(text, listOf(f), "")
        ex.fetchPage()
        val p = ex.initialPage
        YtPage(p.items.mapNotNull(::toItem), p.nextPage?.takeIf { p.hasNextPage() }?.let { np -> nextOf(ex, np) })
    }

    private fun nextOf(ex: SearchExtractor, page: Page): suspend () -> YtPage = {
        withContext(Dispatchers.IO) {
            val p = ex.getPage(page)
            YtPage(p.items.mapNotNull(::toItem), p.nextPage?.takeIf { p.hasNextPage() }?.let { np -> nextOf(ex, np) })
        }
    }

    suspend fun more(p: YtPage): YtPage? = p.more?.invoke()

    private fun toItem(i: InfoItem): YtItem? = when (i) {
        is StreamInfoItem -> YtItem(i.url, i.name, cleanArtist(i.uploaderName), i.duration, bestThumb(i.thumbnails), small = smallThumb(i.thumbnails))
        is PlaylistInfoItem -> YtItem(i.url, i.name, cleanArtist(i.uploaderName), 0, bestThumb(i.thumbnails), "album", i.streamCount, small = smallThumb(i.thumbnails))
        is ChannelInfoItem -> YtItem(i.url, cleanArtist(i.name), "", 0, bestThumb(i.thumbnails), "artist", i.subscriberCount, small = smallThumb(i.thumbnails))
        else -> null
    }

    /** Un «Mix» de YouTube (list=RD…): la radio automática, que no se acaba y repite canciones entre páginas */
    fun isMix(url: String) = Regex("""[?&]list=RD""").containsMatchIn(url)

    /** Todas las canciones de un álbum o playlist (hasta [max]), cuando ya llegaron todas */
    suspend fun collection(url: String, max: Int = 400): YtCollection = collectionFlow(url, max).last()

    /**
     * Un álbum o playlist por partes: la primera página sale enseguida (se puede escuchar ya) y luego,
     * página por página, el resto. Sin repetidas; un Mix llega hasta 100 canciones.
     */
    fun collectionFlow(url: String, max: Int = 400): Flow<YtCollection> = flow {
        init()
        val info = PlaylistInfo.getInfo(ServiceList.YouTube, url)
        val albumTag = Regex("""^\s*(Album|Álbum)\s*[-‐-―:]\s*""", RegexOption.IGNORE_CASE)
        val name = info.name.replace(albumTag, "").trim()
        val owner = cleanArtist(info.uploaderName)
        val thumb = bestThumb(info.thumbnails)
        val isAlbum = url.contains("OLAK5uy_") || albumTag.containsMatchIn(info.name)
        val cap = if (isMix(url)) minOf(max, 100) else max
        val seen = HashSet<String>()
        val all = ArrayList<YtItem>()
        fun add(items: List<StreamInfoItem>) = items.forEach {
            if (all.size < cap && seen.add(Online.videoId(it.url)))
                all += YtItem(it.url, it.name, cleanArtist(it.uploaderName).ifBlank { owner }, it.duration, bestThumb(it.thumbnails),
                    album = if (isAlbum) name else null, small = smallThumb(it.thumbnails))
        }
        add(info.relatedItems)
        var next = info.nextPage
        emit(YtCollection(name, owner, thumb, all.toList(), done = !Page.isValid(next) || all.size >= cap))
        var pages = 0
        while (Page.isValid(next) && all.size < cap && pages++ < 20) {
            val p = PlaylistInfo.getMoreItems(ServiceList.YouTube, url, next)
            if (p.items.isEmpty()) break   // página vacía: no seguir pidiendo
            val before = all.size
            add(p.items)
            next = p.nextPage
            if (all.size == before) break   // solo trajo repetidas
            emit(YtCollection(name, owner, thumb, all.toList(), done = false))
        }
        emit(YtCollection(name, owner, thumb, all.toList(), done = true))
    }.flowOn(Dispatchers.IO)

    /** Página de un artista: sus canciones y sus álbumes (búsqueda filtrada por el nombre) */
    suspend fun artist(name: String): Pair<YtPage, List<YtItem>> {
        val songs = search(name, "songs")
        val albums = runCatching { search(name, "albums").items }.getOrDefault(emptyList())
        fun mine(a: String) = a.isBlank() || NameClean.titleSim(a, name) >= 0.6 || a.contains(name, true)
        fun filter(p: YtPage): YtPage = YtPage(p.items.filter { mine(it.artist) }, p.more?.let { m -> val f: suspend () -> YtPage = { filter(m()) }; f })
        return filter(songs) to albums.filter { mine(it.artist) }
    }

    /**
     * Canciones parecidas a [q] (una canción «título artista» o lo que buscaste): la radio de YouTube de la primera que encuentra.
     * Trae artistas del mismo estilo; sin la de partida y sin videos largos.
     */
    suspend fun recommend(q: String, max: Int = 15): List<YtItem> {
        val seed = search(q, "songs").items.firstOrNull { it.kind != "album" && it.kind != "artist" } ?: return emptyList()
        val vid = Online.videoId(seed.url)
        val mix = runCatching { collection("https://www.youtube.com/watch?v=$vid&list=RD$vid", max = 40).items }.getOrDefault(emptyList())
        return mix.filter { it.kind != "album" && it.kind != "artist" && it.durationSec in 60..600 && !it.url.contains(vid) }
            .distinctBy { it.title.lowercase() }.take(max)
    }

    /** Solo los álbumes de un artista (sin buscar sus canciones) */
    suspend fun albumsOf(name: String): List<YtItem> =
        search(name, "albums").items.filter { a -> a.artist.isBlank() || NameClean.titleSim(a.artist, name) >= 0.6 || a.artist.contains(name, true) }

    /** Sugerencias para completar lo que se escribe (nombres de canciones y artistas como los busca la gente) */
    suspend fun suggest(q: String): List<String> = withContext(Dispatchers.IO) {
        init()
        runCatching { ServiceList.YouTube.suggestionExtractor.suggestionList(q.trim()) }.getOrDefault(emptyList())
            .map { it.trim() }.filter { it.isNotEmpty() && !it.equals(q.trim(), true) }.distinct().take(7)
    }

    fun cleanArtist(s: String?) = (s ?: "").removeSuffix(" - Topic").removeSuffix("VEVO").trim()

    fun bestThumb(l: List<Image>?) = l?.maxByOrNull { it.height }?.url
    /** La más chica que todavía se ve bien en una fila (antes se bajaba la más grande para un cuadrito de 56 dp) */
    fun smallThumb(l: List<Image>?) = l?.filter { it.height >= 90 }?.minByOrNull { it.height }?.url ?: bestThumb(l)

    /**
     * El audio a bajar. Normal: M4A/AAC ~128 kbps (lo abre cualquier teléfono y lleva nombre y portada adentro).
     * Alta: Opus ~160 kbps (mejor sonido) (se guarda como .ogg).
     */
    fun pickAudio(list: List<AudioStream>, high: Boolean = false, low: Boolean = false): AudioStream? {
        val ok = list.filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.audioTrackType.let { t -> t == null || t.name == "ORIGINAL" } }
            .ifEmpty { list.filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP } }
        fun rate(a: AudioStream) = maxOf(a.averageBitrate, a.bitrate / 1000)
        val m4a = ok.filter { it.format == MediaFormat.M4A }.maxByOrNull(::rate)
        val opus = ok.filter { it.format == MediaFormat.WEBMA_OPUS || it.format == MediaFormat.WEBMA }.maxByOrNull(::rate)
        // ahorro de datos: la de menos peso (sigue sonando bien para escuchar)
        if (low) ok.filter { rate(it) > 0 }.minByOrNull(::rate)?.let { return it }
        return (if (high) opus ?: m4a else m4a ?: opus) ?: ok.maxByOrNull(::rate)
    }

    // ---------- videos en cualquier formato ----------
    private fun progressive(s: Stream) = s.isUrl && s.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
    private fun audRate(a: AudioStream) = maxOf(a.averageBitrate, a.bitrate / 1000)
    private fun originalAudio(info: StreamInfo) = info.audioStreams.filter { progressive(it) && it.audioTrackType.let { t -> t == null || t.name == "ORIGINAL" } }
        .ifEmpty { info.audioStreams.filter(::progressive) }

    /** Todas las formas de bajar este video: con imagen (cada calidad y formato) y solo el sonido */
    suspend fun videoOptions(url: String): List<VideoOpt> = withContext(Dispatchers.IO) {
        init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, url)
        lastInfo = info
        val dur = info.duration
        val auds = originalAudio(info)
        val m4a = auds.filter { it.format == MediaFormat.M4A }.maxByOrNull(::audRate)
        val opus = auds.filter { it.format == MediaFormat.WEBMA_OPUS || it.format == MediaFormat.WEBMA }.maxByOrNull(::audRate)
        fun size(s: Stream?): Long = when {
            s == null -> 0
            (s.itagItem?.contentLength ?: 0) > 0 -> s.itagItem!!.contentLength
            s is AudioStream -> audRate(s) * 1000L * dur / 8
            s is VideoStream -> maxOf(0, s.bitrate).toLong() * dur / 8
            else -> 0
        }
        fun codecName(c: String) = c.lowercase().let { when {
            it.startsWith("avc") -> "H.264"; it.startsWith("av01") -> "AV1"; it.startsWith("vp09") || it.startsWith("vp9") -> "VP9"
            it.startsWith("vp8") -> "VP8"; it.startsWith("mp4v") -> "MPEG-4"; else -> "" } }
        val vids = HashMap<String, Pair<Int, VideoOpt>>()
        var hidden = 0
        fun add(v: VideoStream, a: AudioStream?) {
            val fmt = v.format ?: return
            // lo que el teléfono no puede reproducir (p. ej. 4K en un teléfono que llega a 1080p) no se ofrece
            if (!canPlay(v)) { hidden++; return }
            val ext = fmt.suffix; val codec = codecName(v.codec.orEmpty())
            val bytes = size(v) + size(a)
            val o = VideoOpt(v.resolution.ifBlank { "${v.height}p" }, listOf(ext.uppercase(), codec, if (a == null) "con sonido" else "").filter { it.isNotEmpty() }.joinToString(" · "),
                bytes, v.itag, a?.itag, ext, fmt.mimeType, false)
            val key = "${o.title}|$ext|$codec"
            val old = vids[key]
            if (old == null || old.second.bytes < bytes) vids[key] = v.height to o
        }
        info.videoStreams.filter(::progressive).forEach { add(it, null) }
        info.videoOnlyStreams.filter(::progressive).forEach { v ->
            val c = v.codec.orEmpty().lowercase()
            when (v.format) {
                MediaFormat.WEBM -> opus?.let { add(v, it) }
                // Android 13 o menos no sabe meter AV1 en un MP4
                MediaFormat.MPEG_4 -> if (!c.startsWith("av01") || android.os.Build.VERSION.SDK_INT >= 34) m4a?.let { add(v, it) }
                else -> {}
            }
        }
        hiddenLast = hidden
        val video = vids.values.sortedWith(compareByDescending<Pair<Int, VideoOpt>> { it.first }.thenBy { if (it.second.ext == "mp4") 0 else 1 }).map { it.second }
        val audio = auds.groupBy { it.format to audRate(it) / 16 }.values.map { l -> l.maxBy(::audRate) }
            .filter { it.format == MediaFormat.M4A || it.format == MediaFormat.WEBMA_OPUS || it.format == MediaFormat.WEBMA }
            .sortedWith(compareBy<AudioStream> { if (it.format == MediaFormat.M4A) 0 else 1 }.thenByDescending(::audRate))
            .map { a ->
                val m = a.format == MediaFormat.M4A
                VideoOpt(if (m) "M4A" else "OPUS", "${audRate(a)} kbps", size(a), null, a.itag, if (m) "m4a" else "ogg", if (m) "audio/mp4" else "audio/ogg", true)
            }
        video + audio
    }

    /** Cuántas calidades se ocultaron en la última lista porque este teléfono no las puede reproducir */
    @Volatile var hiddenLast = 0; private set
    /** Los datos del último video consultado (para verlo sin pedirlos otra vez) */
    @Volatile var lastInfo: StreamInfo? = null; private set

    private fun codecMime(codec: String) = codec.lowercase().let { c -> when {
        c.startsWith("avc") -> "video/avc"
        c.startsWith("vp09") || c.startsWith("vp9") -> "video/x-vnd.on2.vp9"
        c.startsWith("av01") -> "video/av01"
        c.startsWith("vp8") -> "video/x-vnd.on2.vp8"
        c.startsWith("mp4v") -> "video/mp4v-es"
        c.startsWith("hev") || c.startsWith("hvc") -> "video/hevc"
        else -> null
    } }

    private val playCache = HashMap<String, Boolean>()
    /** ¿Algún decodificador del teléfono puede con este tamaño, velocidad y formato? (HDR incluido) */
    fun canPlay(v: VideoStream): Boolean {
        val codec = v.codec.orEmpty()
        val h = if (v.height > 0) v.height else Regex("""(\d+)p""").find(v.resolution)?.groupValues?.get(1)?.toIntOrNull() ?: return true
        val mime = codecMime(codec) ?: return h <= 720   // formato desconocido: solo lo pequeño
        val w = if (v.width > 0) v.width else h * 16 / 9
        val fps = if (v.fps > 0) v.fps else 30
        // VP9 perfil 2 (vp09.02…) = HDR de 10 bits: pocos teléfonos lo decodifican
        val hdr = codec.lowercase().startsWith("vp09.02") || v.resolution.contains("HDR", true)
        val key = "$mime|$w|$h|$fps|$hdr"
        synchronized(playCache) { playCache[key] }?.let { return it }
        val ok = runCatching {
            android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.any { ci ->
                !ci.isEncoder && ci.supportedTypes.any { it.equals(mime, true) } && runCatching {
                    val caps = ci.getCapabilitiesForType(mime)
                    val vc = caps.videoCapabilities
                    val size = vc.areSizeAndRateSupported(w, h, fps.toDouble()) || vc.areSizeAndRateSupported(h, w, fps.toDouble())
                    val prof = !hdr || caps.profileLevels.any { pl ->
                        pl.profile == android.media.MediaCodecInfo.CodecProfileLevel.VP9Profile2 || pl.profile == android.media.MediaCodecInfo.CodecProfileLevel.VP9Profile2HDR
                    }
                    size && prof
                }.getOrDefault(false)
            }
        }.getOrDefault(true)
        synchronized(playCache) { playCache[key] = ok }
        return ok
    }

    /** Las direcciones (nuevas) de imagen y sonido de una opción */
    fun streamsOf(info: StreamInfo, o: VideoOpt): Pair<VideoStream?, AudioStream?> =
        o.vItag?.let { t -> (info.videoStreams + info.videoOnlyStreams).firstOrNull { it.itag == t && progressive(it) } } to
            o.aItag?.let { t -> originalAudio(info).firstOrNull { it.itag == t } ?: info.audioStreams.firstOrNull { it.itag == t && progressive(it) } }

    // ---------- ¿ya la tengo? ----------
    private val PAREN = Regex("""\s*[(\[][^)\]]*[)\]]""")
    private val NOISE = Regex("""(?i)\b(official|oficial|video|audio|lyrics?|letra|visualizer|hd|4k|remaster(izado|ed)?( \d{4})?)\b""")
    private val SYMBOLS = Regex("""[^\p{L}\p{N} ]""")
    private val SPACES = Regex("""\s+""")
    /** Los nombres ya limpiados se recuerdan: antes se limpiaba cada canción de la biblioteca por cada resultado */
    private val cores = HashMap<String, String>()
    private fun core(s: String): String = synchronized(cores) { cores[s] } ?: NameClean.ascii(s.lowercase()).replace(PAREN, " ").replace(NOISE, " ")
        .replace(SYMBOLS, " ").replace(SPACES, " ").trim()
        .also { c -> synchronized(cores) { if (cores.size > 20_000) cores.clear(); cores[s] = c } }

    /** La canción de la biblioteca que es la misma que este resultado (por descargas anteriores o por nombre y artista) */
    fun owned(it: YtItem, songs: List<Song>, byId: Map<Long, Song>): Song? {
        DlStore.ownedId(it.url)?.let { id -> byId[id]?.let { s -> return s } }
        if (it.kind != "song") return null
        val t = core(it.title.substringAfter(" - ", it.title).takeIf { _ -> it.title.contains(" - ") && it.artist.isNotBlank() && it.title.startsWith(it.artist, true) } ?: it.title)
        if (t.length < 2) return null
        val a = core(it.artist)
        return songs.firstOrNull { s ->
            val st = core(s.title)
            // si el largo es muy distinto no pueden parecerse al 90 %: no se compara letra por letra
            val sameTitle = st == t || (st.length > 3 && kotlin.math.abs(st.length - t.length) <= maxOf(st.length, t.length) / 5 + 1 && NameClean.titleSim(st, t) >= 0.9)
            if (!sameTitle) return@firstOrNull false
            val sa = core(s.artist)
            a.isBlank() || sa.isBlank() || sa.contains(a) || a.contains(sa) || NameClean.titleSim(sa, a) >= 0.6 ||
                // archivos sin etiqueta: el artista está en el nombre del archivo
                core(s.fileName).contains(a)
        } ?: run {
            // archivos con «Artista - Título» en el título
            songs.firstOrNull { s -> core(s.title) == core("${it.artist} ${it.title}") }
        }
    }

    /** Cliente HTTP para NewPipe (sin librerías extra) */
    private object HttpDl : Downloader() {
        override fun execute(req: Request): Response {
            val c = URL(req.url()).openConnection() as HttpURLConnection
            c.requestMethod = req.httpMethod()
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", UA)
            req.headers().forEach { (k, vs) ->
                if (k.equals("Accept-Encoding", true)) return@forEach   // Android descomprime solo si no se pide a mano
                c.setRequestProperty(k, null); vs.forEach { v -> c.addRequestProperty(k, v) }
            }
            req.dataToSend()?.let { body -> c.doOutput = true; c.outputStream.use { it.write(body) } }
            val code = c.responseCode
            if (code == 429) { c.disconnect(); throw ReCaptchaException("reCaptcha", req.url()) }
            val body = if (req.httpMethod() == "HEAD") "" else
                runCatching { (if (code >= 400) c.errorStream else c.inputStream)?.use { it.readBytes().decodeToString() } }.getOrNull() ?: ""
            val headers = c.headerFields.filterKeys { it != null }
            val latest = c.url.toString()
            val msg = runCatching { c.responseMessage }.getOrNull() ?: ""
            c.disconnect()
            return Response(code, msg, headers, body, latest)
        }
    }

    // ---------- miniaturas de los resultados ----------
    private val thumbs = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    fun peekThumb(url: String, side: Int = 160): Bitmap? = thumbs.get("$side|$url")
    /** Pocas descargas de miniaturas a la vez: así no se traba el internet mientras haces scroll */
    private val thumbGate = kotlinx.coroutines.sync.Semaphore(4)
    suspend fun thumb(url: String, side: Int = 160): Bitmap? = thumbs.get("$side|$url") ?: withContext(Dispatchers.IO) {
        thumbGate.acquire()
        try {
            thumbs.get("$side|$url") ?: runCatching {
                val c = URL(url).openConnection() as HttpURLConnection
                c.setRequestProperty("User-Agent", UA); c.connectTimeout = 10_000; c.readTimeout = 15_000
                val bytes = c.inputStream.use { it.readBytes() }
                c.disconnect()
                // se decodifica ya reducida (menos memoria y más rápido)
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
                var smp = 1
                while (minOf(o.outWidth, o.outHeight) / (smp * 2) >= side) smp *= 2
                val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = smp })
                val sc = side.toFloat() / maxOf(1, minOf(raw.width, raw.height))
                (if (sc < 1f) Bitmap.createScaledBitmap(raw, maxOf(1, (raw.width * sc).toInt()), maxOf(1, (raw.height * sc).toInt()), true) else raw)
                    .also { thumbs.put("$side|$url", it) }
            }.getOrNull()
        } finally { thumbGate.release() }
    }
}
