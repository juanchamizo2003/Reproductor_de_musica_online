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
    @Synchronized fun cache(ctx: Context): SimpleCache = cache ?: SimpleCache(
        File(ctx.cacheDir, "en_linea"), LeastRecentlyUsedCacheEvictor(Online.cacheMb.coerceIn(50, 2000) * 1024L * 1024L), StandaloneDatabaseProvider(ctx.applicationContext),
    ).also { cache = it }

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

    private fun resolve(videoId: String, low: Boolean): Resolved {
        val key = "$videoId|$low"
        synchronized(resolved) { resolved[key]?.takeIf { System.currentTimeMillis() - it.at < 3 * 3600_000L }?.let { return it } }
        Online.blocked(app)?.let { throw java.io.IOException(it) }
        YtDownloader.init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, Online.urlOfVideo(videoId))
        val a = YtDownloader.pickAudio(info.audioStreams, low = low) ?: throw java.io.IOException("Esta canción no tiene audio")
        val u = a.content
        val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(u)) YoutubeParsingHelper.getVisionOsUserAgent(null) else YtDownloader.UA
        return Resolved(u, ua, System.currentTimeMillis()).also { r -> synchronized(resolved) { resolved[key] = r } }
    }

    /** Fábrica para el reproductor: archivos del teléfono como siempre; las canciones en línea por internet y con espacio temporal */
    fun factory(ctx: Context): DataSource.Factory {
        app = ctx.applicationContext
        val local = DefaultDataSource.Factory(app)
        // sin navegador fijo: cada dirección lleva el suyo (algunas exigen uno en particular)
        val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15_000).setReadTimeoutMs(20_000)
        val resolving = ResolvingDataSource.Factory(http) { spec ->
            val id = spec.uri.lastPathSegment ?: throw java.io.IOException("Sin video")
            val r = resolve(id, spec.key?.endsWith("|low") ?: Online.lowQuality(app))
            spec.buildUpon().setUri(Uri.parse(r.url)).setHttpRequestHeaders(spec.httpRequestHeaders + ("User-Agent" to r.ua)).build()
        }
        val cached by lazy {
            CacheDataSource.Factory().setCache(cache(app)).setUpstreamDataSourceFactory(resolving)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                // la calidad va en la clave: lo guardado en una calidad nunca se mezcla con la otra
                .setCacheKeyFactory { spec -> spec.key ?: keyFor(app, spec.uri.toString()) }
        }
        // «Sin espacio temporal»: no se guarda nada del audio (y se borra lo que hubiera de antes)
        if (Online.cacheMb == 0 && cache == null) Thread { runCatching { dir(app).deleteRecursively() } }.start()
        return DataSource.Factory {
            val online = if (Online.cacheMb == 0) resolving.createDataSource() else cached.createDataSource()
            Routing(local.createDataSource(), online)
        }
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
