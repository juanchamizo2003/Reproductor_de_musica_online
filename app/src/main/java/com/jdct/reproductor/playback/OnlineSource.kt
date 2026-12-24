package com.jdct.reproductor.playback

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.jdct.reproductor.data.Online
import com.jdct.reproductor.data.YtDownloader
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File

/**
 * Cómo suena una canción en línea: se pide a YouTube la dirección del audio justo cuando hace falta
 * (las direcciones vencen en unas horas) y lo que se escucha queda en un espacio temporal con tope:
 * si la repites no gasta datos, y cuando se llena se borra solo lo más viejo.
 */
@OptIn(UnstableApi::class)
object OnlineSource {
    private var cache: SimpleCache? = null
    private lateinit var app: Context
    /** «Recientes» (cacheMb = 0): siempre se guardan las últimas ~15 canciones escuchadas, para repetirlas sin cargar ni gastar datos */
    const val RECENT_MB = 60
    @Synchronized fun cache(ctx: Context): SimpleCache = cache ?: run {
        val mb = 1024L * 1024L
        val want = (if (Online.cacheMb == 0) RECENT_MB else Online.cacheMb.coerceIn(50, 10_000)) * mb
        // nunca más de lo que cabe: se deja libre al menos 400 MB para el teléfono
        val d = dir(ctx)
        val have = runCatching { d.usableSpace + d.walkTopDown().filter { it.isFile }.sumOf { it.length() } }.getOrDefault(want + 400 * mb)
        val cap = minOf(want, maxOf(20 * mb, have - 400 * mb))
        Online.lowSpace = cap < want && cap < 300 * mb
        capBytes = cap
        SimpleCache(d, KeepEvictor(cap), StandaloneDatabaseProvider(ctx.applicationContext)).also { cache = it }
    }

    private var capBytes = 0L

    // ---------- guardar la biblioteca en línea para escucharla sin internet ----------
    private val saverPool = java.util.concurrent.Executors.newSingleThreadExecutor()
    @Volatile private var savingAll = false
    /** Con Wi-Fi guarda completas, una por una, las canciones en línea que guardaste (favoritas primero).
     *  Para si se va el Wi-Fi o si ya ocupan el 70 % del espacio temporal elegido (lo demás queda para lo reciente). */
    fun saveLibrary(ctx: Context, uris: List<Uri>) {
        if (savingAll || uris.isEmpty()) return
        if (!::app.isInitialized) app = ctx.applicationContext
        val w = writer ?: return
        if (Online.cacheMb == 0 || Online.net(app) != "wifi") return
        savingAll = true
        saverPool.execute {
            try {
                for (u in uris) {
                    if (!com.jdct.reproductor.data.Extras.autoSave || Online.net(app) != "wifi") break
                    if (isComplete(app, u)) continue
                    if (runCatching { cache(app).cacheSpace }.getOrDefault(0L) > capBytes * 7 / 10) break
                    val spec = DataSpec.Builder().setUri(u).setPosition(0).setKey(keyFor(app, u.toString())).build()
                    runCatching { androidx.media3.datasource.cache.CacheWriter(w.createDataSource(), spec, null, null).cache() }
                }
            } finally { savingAll = false }
        }
    }

    /** ¿Esta clave del espacio temporal es de una canción que guardaste (biblioteca, favoritas o una lista)? */
    private fun keptKey(key: String): Boolean = runCatching {
        val vid = key.substringAfter("://v/").substringBefore("|").ifBlank { return false }
        val id = Online.idFor(Online.urlOfVideo(vid))
        val S = com.jdct.reproductor.data.Store
        id in S.olib.value || id in S.favorites.value || S.playlists.value.any { id in it.songs }
    }.getOrDefault(false)

    /**
     * Cuando se llena el espacio temporal se borra primero lo que NO guardaste (lo que solo escuchaste de paso),
     * y entre iguales lo que hace más tiempo no suena. Lo de tu biblioteca, favoritas y listas es lo último en irse.
     */
    private class KeepEvictor(private val max: Long) : androidx.media3.datasource.cache.CacheEvictor {
        private val prio = java.util.concurrent.ConcurrentHashMap<String, Boolean>()   // clave → guardada
        private val spans = java.util.TreeSet<androidx.media3.datasource.cache.CacheSpan>(compareBy<androidx.media3.datasource.cache.CacheSpan>(
            { prio[it.key] == true }, { it.lastTouchTimestamp }, { it.key }, { it.position }))
        private var size = 0L
        private fun kept(key: String) = prio.getOrPut(key) { keptKey(key) }
        override fun requiresCacheSpanTouches() = true
        override fun onCacheInitialized() {}
        override fun onStartFile(cache: androidx.media3.datasource.cache.Cache, key: String, position: Long, length: Long) {
            if (length != androidx.media3.common.C.LENGTH_UNSET.toLong()) evict(cache, length)
        }
        override fun onSpanAdded(cache: androidx.media3.datasource.cache.Cache, span: androidx.media3.datasource.cache.CacheSpan) {
            kept(span.key); spans.add(span); size += span.length; evict(cache, 0)
        }
        override fun onSpanRemoved(cache: androidx.media3.datasource.cache.Cache, span: androidx.media3.datasource.cache.CacheSpan) {
            if (spans.remove(span)) size -= span.length
        }
        override fun onSpanTouched(cache: androidx.media3.datasource.cache.Cache, oldSpan: androidx.media3.datasource.cache.CacheSpan, newSpan: androidx.media3.datasource.cache.CacheSpan) {
            // (si la agregaste a la biblioteca, cuenta como guardada al volver a abrir la app)
            onSpanRemoved(cache, oldSpan)
            onSpanAdded(cache, newSpan)
        }
        private fun evict(cache: androidx.media3.datasource.cache.Cache, required: Long) {
            while (size + required > max && spans.isNotEmpty()) {
                val s = spans.first()
                runCatching { cache.removeSpan(s) }
                // si no se pudo quitar (o no avisó), se saca de la cuenta igual para no quedar dando vueltas
                if (spans.isNotEmpty() && spans.first() === s) { spans.pollFirst(); size -= s.length }
            }
        }
    }

    /** ¿La canción está guardada completa? (sin internet solo suenan esas: así no se cortan a la mitad) */
    fun isComplete(ctx: Context?, uri: Uri?): Boolean {
        if (uri?.scheme != Online.SCHEME) return false
        val c = (if (ctx != null) runCatching { cache(ctx) }.getOrNull() else cache) ?: return false
        val base = uri.toString()
        return listOf("$base|high", "$base|low", base).any { k -> runCatching {
            val len = androidx.media3.datasource.cache.ContentMetadata.getContentLength(c.getContentMetadata(k))
            len > 0 && c.isCached(k, 0, len)
        }.getOrDefault(false) }
    }

    /**
     * Guarda en el espacio temporal, pero si el teléfono se queda sin espacio no corta la música: deja de guardar
     * y avisa (Online.lowSpace) que después tendrá que cargar otra vez.
     */
    private class SafeSink(private val inner: androidx.media3.datasource.DataSink) : androidx.media3.datasource.DataSink {
        private var broken = false
        private fun guard(b: () -> Unit) {
            if (broken) return
            try { b() } catch (e: Exception) {
                broken = true
                android.util.Log.w("JdctOnline", "no se pudo guardar en el espacio temporal: ${e.message}")
                if (e.message?.contains("ENOSPC") == true || e.message?.contains("space", true) == true || e.cause?.message?.contains("ENOSPC") == true) Online.lowSpace = true
                runCatching { inner.close() }
            }
        }
        override fun open(dataSpec: DataSpec) { broken = false; guard { inner.open(dataSpec) } }
        override fun write(buffer: ByteArray, offset: Int, length: Int) = guard { inner.write(buffer, offset, length) }
        override fun close() = guard { inner.close() }
    }

    /** ¿Hay algo de esta canción guardado? (sin internet puede sonar) */
    fun hasCached(ctx: Context, uri: Uri?): Boolean {
        if (uri?.scheme != Online.SCHEME) return false
        val c = runCatching { cache(ctx) }.getOrNull() ?: return false
        val base = uri.toString()
        return listOf("$base|high", "$base|low", base).any { k -> runCatching { c.getCachedSpans(k).isNotEmpty() }.getOrDefault(false) }
    }

    /** para dejar listo el comienzo de la siguiente canción */
    private var writer: CacheDataSource.Factory? = null
    private val warmed: MutableSet<String> = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap())
    private const val WARM_BYTES = 400L * 1024   // ~25 s de audio: arranca al instante cuando le toca
    /** resultados de búsqueda (solo con Wi-Fi): los primeros ~8 s, para sonar desde el teléfono mientras se conecta */
    const val WARM_SMALL = 128L * 1024

    /** Cuánto ocupa lo escuchado en línea (para Ajustes) */
    private fun dir(ctx: Context) = File(ctx.cacheDir, "en_linea")
    fun usedBytes(ctx: Context): Long = cache?.let { runCatching { it.cacheSpace }.getOrNull() }
        ?: dir(ctx).walkTopDown().filter { it.isFile }.sumOf { it.length() }
    fun clear(ctx: Context) {
        val c = cache
        if (c != null) runCatching { c.keys.toList().forEach { c.removeResource(it) } }
        else runCatching { dir(ctx).deleteRecursively() }
    }

    private class Resolved(val url: String, val ua: String, val at: Long)
    private val resolved = HashMap<String, Resolved>()
    /** Olvida la dirección de un video (venció o YouTube la rechazó): la próxima vez se pide otra */
    fun forget(videoId: String) { synchronized(resolved) { resolved.remove("$videoId|true"); resolved.remove("$videoId|false") } }

    /** pedidos en curso: si el reproductor pide una que ya se está preparando, espera esa en vez de pedirla otra vez */
    private val pending = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<Resolved>>()
    private val pool = java.util.concurrent.Executors.newFixedThreadPool(3)

    /** de qué video es cada dirección (para pedir otra si YouTube la rechaza a mitad de canción) */
    private val urlIds = java.util.concurrent.ConcurrentHashMap<String, Pair<String, Boolean>>()

    /**
     * YouTube rechazó la dirección (a veces pasa con la rápida al pedir el segundo pedazo): se pide otra por el camino
     * normal y se sigue leyendo desde el mismo punto, sin que el reproductor se entere (el primer pedazo trae ~1 minuto).
     */
    private fun refreshed(old: DataSpec): DataSpec? {
        val (id, low) = urlIds[old.uri.toString()] ?: return null
        android.util.Log.w("JdctOnline", "YouTube rechazó la dirección de $id: se pide otra")
        forget(id); slow.add(id)
        val r = runCatching { resolve(id, low) }.getOrNull() ?: return null
        urlIds[r.url] = id to low
        return old.buildUpon().setUri(Uri.parse(r.url)).setHttpRequestHeaders(old.httpRequestHeaders + ("User-Agent" to r.ua)).build()
    }

    /** último punto que pidió el reproductor de cada video (para notar reintentos) */
    private val lastOpen = HashMap<String, Pair<String, Long>>()
    /** videos cuya dirección rápida falló: van por el camino normal */
    private val slow: MutableSet<String> = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap())

    private fun fresh(key: String): Resolved? =
        synchronized(resolved) { resolved[key]?.takeIf { System.currentTimeMillis() - it.at < 3 * 3600_000L } }

    private fun resolve(videoId: String, low: Boolean): Resolved {
        val key = "$videoId|$low"
        fresh(key)?.let { return it }
        Online.blocked(app)?.let { throw java.io.IOException(it) }
        val mine = java.util.concurrent.CompletableFuture<Resolved>()
        val f = pending.putIfAbsent(key, mine) ?: run {
            try { mine.complete(fetch(videoId, low)) } catch (e: Throwable) { mine.completeExceptionally(e) } finally { pending.remove(key) }
            mine
        }
        return try { f.get(45, java.util.concurrent.TimeUnit.SECONDS) } catch (e: java.util.concurrent.ExecutionException) {
            throw (e.cause as? java.io.IOException) ?: java.io.IOException(e.cause)
        } catch (e: java.util.concurrent.TimeoutException) { throw java.io.IOException("YouTube tardó demasiado") }
    }

    private fun fetch(videoId: String, low: Boolean): Resolved {
        val t0 = System.currentTimeMillis()
        YtDownloader.init()
        // camino corto: un solo pedido a YouTube (el normal hace tres seguidos y además baja datos que aquí no se usan)
        if (videoId !in slow) try {
            val r = fast(videoId, low)
            if (r != null) {
                android.util.Log.i("JdctOnline", "dirección de $videoId lista en ${System.currentTimeMillis() - t0} ms (rápida)")
                return r.also { synchronized(resolved) { resolved["$videoId|$low"] = it } }
            }
        } catch (e: Throwable) { android.util.Log.w("JdctOnline", "camino rápido falló: ${e.message}") }
        val info = try { StreamInfo.getInfo(ServiceList.YouTube, Online.urlOfVideo(videoId)) } catch (e: Throwable) {
            // el video ya no está (lo borraron o lo hicieron privado): suena otra copia de la misma canción
            replacement(videoId)?.let { alt ->
                android.util.Log.w("JdctOnline", "$videoId ya no está en YouTube (${e.message}): suena $alt en su lugar")
                return fetch(alt, low).also { r -> synchronized(resolved) { resolved["$videoId|$low"] = r } }
            }
            throw e
        }
        val a = YtDownloader.pickAudio(info.audioStreams, low = low) ?: throw java.io.IOException("Esta canción no tiene audio")
        val u = a.content
        val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(u)) YoutubeParsingHelper.getVisionOsUserAgent(null) else YtDownloader.UA
        android.util.Log.i("JdctOnline", "dirección de $videoId lista en ${System.currentTimeMillis() - t0} ms")
        return Resolved(u, ua, System.currentTimeMillis()).also { r -> synchronized(resolved) { resolved["$videoId|$low"] = r } }
    }

    /** video que ya no existe → otra copia de la misma canción (para no buscarla cada vez) */
    private val replaced = java.util.concurrent.ConcurrentHashMap<String, String>()

    /**
     * Otra copia de una canción cuyo video borraron: se busca por su nombre y artista y se toma la primera
     * que se llame parecido (otro video, el audio oficial, otra subida). Null si no aparece ninguna.
     */
    private fun replacement(videoId: String): String? {
        replaced[videoId]?.let { return it }
        val s = Online.song(Online.idFor(Online.urlOfVideo(videoId))) ?: return null
        val q = listOf(s.title, s.artist.takeIf { it != "Artista desconocido" }.orEmpty()).joinToString(" ").trim()
        if (q.isBlank()) return null
        val items = runCatching { kotlinx.coroutines.runBlocking { YtDownloader.search(q, "songs").items } }.getOrNull() ?: return null
        val pick = items.firstOrNull { it.kind == "song" && Online.videoId(it.url) != videoId &&
            com.jdct.reproductor.data.NameClean.titleSim(it.title, s.title) >= 0.5 } ?: return null
        return Online.videoId(pick.url).also { replaced[videoId] = it }
    }

    /** Pide solo la lista de audios del video (lo mismo que usa el camino normal por dentro) y elige uno. Null si no sirve. */
    private fun fast(videoId: String, low: Boolean): Resolved? {
        val cpn = YoutubeParsingHelper.generateContentPlaybackNonce()
        val pr = org.schabi.newpipe.extractor.services.youtube.YoutubeStreamHelper.getVisionOsPlayerResponse(
            org.schabi.newpipe.extractor.NewPipe.getPreferredContentCountry(),
            org.schabi.newpipe.extractor.NewPipe.getPreferredLocalization(), videoId, cpn,
        )
        val ps = pr.getObject("playabilityStatus").getString("status", "")
        if (ps != "OK") { android.util.Log.w("JdctOnline", "camino rápido no sirve para $videoId: $ps"); return null }
        val formats = pr.getObject("streamingData").getArray("adaptiveFormats")
        val audios = (0 until formats.size).mapNotNull { formats.getObject(it) }
            .filter { it.getString("mimeType", "").startsWith("audio/") && (it.has("url") || it.has("signatureCipher") || it.has("cipher")) }
        // el audio original (no doblado) y sin «volumen nivelado» si hay de los dos
        val orig = audios.filter { !it.has("audioTrack") || it.getObject("audioTrack").getBoolean("audioIsDefault", false) }.ifEmpty { audios }
        val plain = orig.filter { f -> (0 until f.getArray("xtags").size).none { f.getArray("xtags").getString(it, "").contains("drc") } && !f.getBoolean("isDrc", false) }.ifEmpty { orig }
        val pick = if (low) plain.minByOrNull { it.getInt("bitrate", Int.MAX_VALUE) }
        else plain.filter { it.getString("mimeType", "").startsWith("audio/mp4") }.maxByOrNull { it.getInt("bitrate", 0) }
            ?: plain.maxByOrNull { it.getInt("bitrate", 0) }
        pick ?: return null
        var url = if (pick.has("url")) pick.getString("url") else {
            val m = org.schabi.newpipe.extractor.utils.Parser.compatParseMap(pick.getString("signatureCipher", pick.getString("cipher", "")))
            val s = org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager.deobfuscateSignature(videoId, m["s"] ?: return null)
            "${m["url"] ?: return null}&${m["sp"] ?: "sig"}=$s"
        }
        url = org.schabi.newpipe.extractor.services.youtube.YoutubeJavaScriptPlayerManager.getUrlWithThrottlingParameterDeobfuscated(videoId, url) + "&cpn=" + cpn
        val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) YoutubeParsingHelper.getVisionOsUserAgent(null) else YtDownloader.UA
        return Resolved(url, ua, System.currentTimeMillis())
    }

    /**
     * Prepara antes de tiempo la dirección de una canción en línea (la siguiente de la cola, o la que acabas de tocar),
     * así cuando le toca empieza casi al instante. No hace nada sin internet o si ya está lista.
     */
    fun prefetch(ctx: Context, uri: Uri?, warm: Boolean = false, warmBytes: Long = WARM_BYTES) {
        if (uri?.scheme != Online.SCHEME) return
        val id = uri.lastPathSegment ?: return
        if (!::app.isInitialized) app = ctx.applicationContext
        if (Online.blocked(app) != null) return
        val low = Online.lowQuality(app)
        val key = "$id|$low"
        // además de la dirección, se guarda el comienzo del audio (no con ahorro de datos: ahí solo lo que se escucha)
        val doWarm = warm && !low && writer != null && warmed.add("$uri|$warmBytes")
        if (!doWarm && (fresh(key) != null || pending.containsKey(key))) return
        pool.execute {
            runCatching { resolve(id, low) }
            if (doWarm) runCatching {
                val w = writer ?: return@runCatching
                val spec = DataSpec.Builder().setUri(uri).setPosition(0).setLength(warmBytes).setKey(keyFor(app, uri.toString())).build()
                androidx.media3.datasource.cache.CacheWriter(w.createDataSource(), spec, null, null).cache()
            }.onFailure { warmed.remove("$uri|$warmBytes") }
        }
    }

    /** Fábrica para el reproductor: archivos del teléfono como siempre; las canciones en línea por internet y con espacio temporal */
    fun factory(ctx: Context): DataSource.Factory {
        app = ctx.applicationContext
        val local = DefaultDataSource.Factory(app)
        // sin navegador fijo: cada dirección lleva el suyo (algunas exigen uno en particular)
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(10_000).setReadTimeoutMs(8_000)
        // YouTube frena lo que se pide de corrido (llegaba más lento de lo que suena y se quedaba cargando):
        // se pide en pedazos de 1 MB, igual que las descargas
        val chunked = DataSource.Factory { Chunked(http.createDataSource()) }
        val resolving = ResolvingDataSource.Factory(chunked) { spec ->
            val id = spec.uri.lastPathSegment ?: throw java.io.IOException("Sin video")
            // el reproductor vuelve a pedir el punto donde falló un pedazo: puede que YouTube ya no acepte esa dirección,
            // así que se pide otra (y por el camino normal). Solo si de verdad falló: abrir dos veces el mismo punto
            // también pasa al seguir por internet después de lo ya guardado.
            val mark = "$id@${spec.position}"
            val retry = synchronized(lastOpen) { val was = lastOpen.remove(id); was?.first == mark && System.currentTimeMillis() - was.second < 60_000 }
            if (retry && spec.position > 0) { android.util.Log.w("JdctOnline", "reintento en ${spec.position}: dirección nueva para $id"); forget(id); slow.add(id) }
            val low = spec.key?.endsWith("|low") ?: Online.lowQuality(app)
            val r = resolve(id, low)
            urlIds[r.url] = id to low
            spec.buildUpon().setUri(Uri.parse(r.url)).setHttpRequestHeaders(spec.httpRequestHeaders + ("User-Agent" to r.ua)).build()
        }
        // siempre con espacio temporal: como mínimo las últimas canciones («Recientes»); retroceder o repetir no vuelve a cargar
        val sinks = androidx.media3.datasource.cache.CacheDataSink.Factory().setCache(cache(app))
        val cached = CacheDataSource.Factory().setCache(cache(app)).setUpstreamDataSourceFactory(resolving)
            .setCacheWriteDataSinkFactory { SafeSink(sinks.createDataSink()) }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            // la calidad va en la clave: lo guardado en una calidad nunca se mezcla con la otra
            .setCacheKeyFactory { spec -> spec.key ?: keyFor(app, spec.uri.toString()) }
        writer = cached
        return DataSource.Factory { Routing(local.createDataSource(), cached.createDataSource()) }
    }

    /**
     * Clave en el espacio temporal: si la canción ya está guardada (en cualquier calidad, o de la versión anterior que
     * no la marcaba) se usa esa, así suena sin internet; si no, la calidad que toca según la red.
     */
    private fun keyFor(ctx: Context, base: String): String {
        val c = cache(ctx)
        val keys = runCatching { c.keys }.getOrDefault(emptySet())
        fun has(k: String) = k in keys && runCatching { c.getCachedSpans(k).isNotEmpty() }.getOrDefault(false)
        val want = base + if (Online.lowQuality(ctx)) "|low" else "|high"
        return when {
            has(want) -> want
            has("$base|high") -> "$base|high"
            has("$base|low") -> "$base|low"
            has(base) -> base
            else -> want
        }
    }

    /**
     * Lee una dirección de internet en pedazos de [CHUNK] con «Range»: por fuera se ve como una sola lectura seguida.
     * Al terminar un pedazo abre el siguiente desde donde iba.
     */
    /** Para otros reproductores (la vista previa de Descargar): la misma lectura por pedazos */
    fun chunked(http: DataSource.Factory): DataSource.Factory = DataSource.Factory { Chunked(http.createDataSource()) }

    private class Chunked(private val up: DataSource) : DataSource {
        companion object { const val CHUNK = 1L shl 20 }
        private var spec: DataSpec? = null
        private var pos = 0L
        private var end = androidx.media3.common.C.LENGTH_UNSET.toLong()   // fin pedido (sin incluir), si se pidió un tramo
        private var total = androidx.media3.common.C.LENGTH_UNSET.toLong() // tamaño del archivo, si el servidor lo dice
        private var left = 0L
        private var isOpen = false
        private var renewed = false

        override fun addTransferListener(l: TransferListener) = up.addTransferListener(l)

        override fun open(dataSpec: DataSpec): Long {
            spec = dataSpec; pos = dataSpec.position; renewed = false
            end = if (dataSpec.length != androidx.media3.common.C.LENGTH_UNSET.toLong()) pos + dataSpec.length else androidx.media3.common.C.LENGTH_UNSET.toLong()
            total = androidx.media3.common.C.LENGTH_UNSET.toLong()
            openChunk()
            return when {
                end != androidx.media3.common.C.LENGTH_UNSET.toLong() -> end - pos
                total != androidx.media3.common.C.LENGTH_UNSET.toLong() -> total - pos
                else -> androidx.media3.common.C.LENGTH_UNSET.toLong()
            }
        }

        private fun openChunk() {
            val s = spec ?: throw java.io.IOException("Sin abrir")
            val lim = listOf(end, total).filter { it != androidx.media3.common.C.LENGTH_UNSET.toLong() }.minOrNull()
            // con ahorro de datos, pedazos más chicos: si pasas de canción se baja menos de más
            val size = if (::app.isInitialized && Online.lowQuality(app)) CHUNK / 4 else CHUNK
            val len = if (lim != null) minOf(size, lim - pos) else size
            try { openChunkInner(s, len) } catch (e: Exception) {
                // se anota dónde falló: si el reproductor vuelve a pedir ese punto, se usa otra dirección
                urlIds[(spec ?: s).uri.toString()]?.first?.let { id -> synchronized(lastOpen) { lastOpen[id] = "$id@$pos" to System.currentTimeMillis() } }
                throw e
            }
        }
        private fun openChunkInner(s: DataSpec, len: Long) {
            val got = try { up.open(s.buildUpon().setPosition(pos).setLength(len).build()) } catch (e: androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
                // dirección rechazada: una sola vez se cambia por otra y se sigue
                val fresh = if (e.responseCode == 403 && !renewed) refreshed(s) else null
                if (fresh == null) { android.util.Log.w("JdctOnline", "pedazo en $pos falló: ${e.responseCode}"); throw e }
                renewed = true; spec = fresh
                up.open(fresh.buildUpon().setPosition(pos).setLength(len).build())
            } catch (e: Exception) {
                android.util.Log.w("JdctOnline", "pedazo en $pos falló: ${(e as? androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)?.responseCode ?: e}"); throw e }
            isOpen = true
            // «Content-Range: bytes 0-1048575/3456789» → tamaño total
            if (total == androidx.media3.common.C.LENGTH_UNSET.toLong()) {
                val cr = up.responseHeaders.entries.firstOrNull { it.key.equals("Content-Range", true) }?.value?.firstOrNull()
                cr?.substringAfter('/')?.trim()?.toLongOrNull()?.let { total = it }
            }
            left = if (got != androidx.media3.common.C.LENGTH_UNSET.toLong()) got else len
        }

        private fun atEnd(): Boolean =
            (end != androidx.media3.common.C.LENGTH_UNSET.toLong() && pos >= end) || (total != androidx.media3.common.C.LENGTH_UNSET.toLong() && pos >= total)

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (length == 0) return 0
            if (atEnd()) return androidx.media3.common.C.RESULT_END_OF_INPUT
            if (left <= 0) {
                up.close(); isOpen = false
                openChunk()
                if (left <= 0) return androidx.media3.common.C.RESULT_END_OF_INPUT
            }
            val n = up.read(buffer, offset, minOf(length.toLong(), left).toInt())
            if (n == androidx.media3.common.C.RESULT_END_OF_INPUT) {
                // el pedazo vino más corto: si no sabemos el total, es el final del archivo
                if (total == androidx.media3.common.C.LENGTH_UNSET.toLong()) total = pos
                left = 0
                return if (atEnd()) androidx.media3.common.C.RESULT_END_OF_INPUT else read(buffer, offset, length)
            }
            pos += n; left -= n
            return n
        }

        override fun getUri(): Uri? = up.uri
        override fun getResponseHeaders(): Map<String, List<String>> = up.responseHeaders
        override fun close() { if (isOpen) { isOpen = false; up.close() } else runCatching { up.close() } }
    }

    /** Elige por dónde leer según la dirección: «jdctyt://» es en línea, lo demás es del teléfono */
    private class Routing(private val local: DataSource, private val online: DataSource) : DataSource {
        private var cur: DataSource? = null
        override fun addTransferListener(l: TransferListener) { local.addTransferListener(l); online.addTransferListener(l) }
        override fun open(dataSpec: DataSpec): Long {
            val ds = if (dataSpec.uri.scheme == Online.SCHEME) online else local
            cur = ds
            return ds.open(dataSpec)
        }
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = cur?.read(buffer, offset, length) ?: -1
        override fun getUri(): Uri? = cur?.uri
        override fun getResponseHeaders(): Map<String, List<String>> = cur?.responseHeaders ?: emptyMap()
        override fun close() { try { cur?.close() } finally { cur = null } }
    }
}
