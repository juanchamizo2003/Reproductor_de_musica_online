package com.jdct.reproductor.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jdct.reproductor.Notify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer

/** Un video que se está bajando */
class VDl(val url: String, val title: String, val opt: VideoOpt) {
    var state by mutableStateOf("wait")   // wait · run · join · done · error
    var progress by mutableFloatStateOf(0f)
    var error by mutableStateOf<String?>(null)
    var uri: Uri? = null
    internal var job: kotlinx.coroutines.Job? = null
}

/** Un video ya guardado en Movies/Descargas */
class SavedVideo(val uri: Uri, val name: String, val bytes: Long, val durMs: Long, val dateSec: Long, val height: Int)

/**
 * Videos de YouTube en la calidad y el formato que elijas. Se guardan en Movies/Descargas
 * (salen en la Galería). En HD YouTube da la imagen y el sonido por separado: se bajan los dos
 * y se unen en el teléfono sin recodificar (rápido y sin perder calidad).
 */
object VideoDownloads {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val gate = Semaphore(2)   // los videos pesan: de 2 en 2
    val list = mutableStateListOf<VDl>()
    private lateinit var app: Context

    /** Cambia cuando se guarda o se borra un video (para que la lista se vuelva a leer) */
    var version by mutableStateOf(0)

    fun cancel(d: VDl) { d.job?.cancel(); list.remove(d); poke() }

    /** Los videos que bajaste (los de Movies/Descargas), del más nuevo al más viejo */
    @Suppress("DEPRECATION")
    fun saved(ctx: Context): List<SavedVideo> {
        val out = ArrayList<SavedVideo>()
        val col = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val proj = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DURATION, MediaStore.Video.Media.DATE_ADDED, MediaStore.Video.Media.HEIGHT)
        val (sel, arg) = if (Build.VERSION.SDK_INT >= 29) "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?" to "${Environment.DIRECTORY_MOVIES}/Descargas%"
            else "${MediaStore.Video.Media.DATA} LIKE ?" to "%/${Environment.DIRECTORY_MOVIES}/Descargas/%"
        runCatching {
            ctx.contentResolver.query(col, proj, sel, arrayOf(arg), "${MediaStore.Video.Media.DATE_ADDED} DESC")?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    out += SavedVideo(android.content.ContentUris.withAppendedId(col, id), c.getString(1).orEmpty(), c.getLong(2), c.getLong(3), c.getLong(4), c.getInt(5))
                }
            }
        }
        return out
    }

    /** Borra un video que bajó la app */
    fun delete(ctx: Context, v: SavedVideo): Boolean {
        val ok = runCatching { ctx.contentResolver.delete(v.uri, null, null) > 0 }.getOrDefault(false)
        if (ok) version++
        return ok
    }

    /** Borra varios de una vez; devuelve cuántos se borraron */
    fun deleteMany(ctx: Context, vs: List<SavedVideo>): Int {
        val n = vs.count { v -> runCatching { ctx.contentResolver.delete(v.uri, null, null) > 0 }.getOrDefault(false) }
        if (n > 0) version++
        return n
    }

    fun busy() = list.any { it.state == "wait" || it.state == "run" || it.state == "join" }

    fun start(ctx: Context, url: String, title: String, opt: VideoOpt) {
        app = ctx.applicationContext
        val d = VDl(url, title, opt)
        list.add(0, d)
        DownloadService.kick(app)
        d.job = scope.launch {
            gate.withPermit {
                d.state = "run"; poke()
                try {
                    d.uri = withContext(Dispatchers.IO) { fetch(d) }
                    d.state = "done"; d.progress = 1f; version++
                    Toast.makeText(app, "Video guardado: está en Descargar › Descargas › Videos y en la Galería", Toast.LENGTH_LONG).show()
                    Notify.videoDone(app, d.title, "${opt.title} · ${opt.sub.substringBefore(" ·")}", d.uri)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    d.state = "error"; d.error = friendly(e)
                    Toast.makeText(app, "No se pudo bajar el video «${d.title}»: ${d.error}", Toast.LENGTH_LONG).show()
                    Notify.videoDone(app, "No se pudo bajar el video", d.error ?: d.title, null)
                }
                list.remove(d)   // la lista solo guarda los que siguen bajando
                poke()
            }
        }
    }

    /** Actualiza el aviso del sistema (si también bajan canciones, ese aviso lo maneja Descargas) */
    fun poke() {
        if (!::app.isInitialized || Downloads.busy()) return
        val active = list.filter { it.state != "done" && it.state != "error" }
        if (active.isEmpty()) { DownloadService.stop(app); return }
        val run = active.filter { it.state == "run" || it.state == "join" }
        val p = if (run.isEmpty()) 0f else run.map { it.progress }.average().toFloat()
        val joining = run.any { it.state == "join" }
        val pct = (p * 100).toInt()
        // «45 % · 38 de 85 MB · 1080p»
        val got = run.sumOf { (it.progress * it.opt.bytes).toLong() }; val all = run.sumOf { it.opt.bytes }
        val text = when {
            joining -> "$pct % · Uniendo imagen y sonido…"
            run.isEmpty() -> "En espera…"
            else -> listOfNotNull("$pct %", if (all > 0) "${got / 1_000_000} de ${all / 1_000_000} MB" else null, active.joinToString(", ") { it.opt.title }).joinToString(" · ")
        }
        Notify.downloading(app, if (active.size == 1) "Descargando video «${active[0].title}»" else "Descargando ${active.size} videos", text, pct)
    }

    private var lastTick = 0L
    private fun tick() {
        val now = System.currentTimeMillis()
        if (now - lastTick < 1000) return
        lastTick = now
        scope.launch { poke() }
    }

    private fun friendly(e: Throwable): String = when {
        e is ReCaptchaException -> "YouTube pidió verificar. Inténtalo más tarde."
        e is java.net.UnknownHostException || e is java.net.SocketTimeoutException -> "Sin conexión. Revisa tu internet."
        e.message?.contains("ENOSPC") == true || e.message?.contains("No space", true) == true -> "No hay espacio en el teléfono"
        e.javaClass.simpleName.contains("AgeRestricted") -> "Video con restricción de edad"
        e.javaClass.simpleName.contains("Unavailable") || e.javaClass.simpleName.contains("Private") -> "No disponible en YouTube"
        e.javaClass.simpleName.contains("Geographic") -> "No disponible en tu país"
        else -> e.message?.take(90) ?: "No se pudo descargar"
    }

    /** Baja un pedazo (imagen o sonido) a [out]; si YouTube niega la dirección, pide otra (hasta 3 veces) */
    private suspend fun bring(d: VDl, video: Boolean, out: File, from: Float, span: Float) {
        YtDownloader.init()
        var info = StreamInfo.getInfo(ServiceList.YouTube, d.url)
        var tries = 0
        while (true) {
            val (v, a) = YtDownloader.streamsOf(info, d.opt)
            val s: Stream = (if (video) v else a) ?: throw IOException("YouTube ya no ofrece esta calidad. Elige otra")
            val url = s.content
            val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) YoutubeParsingHelper.getVisionOsUserAgent(null) else YtDownloader.UA
            try {
                FileOutputStream(out).use { o -> Downloads.stream(url, ua, o) { p -> d.progress = from + p * span; tick() } }
                return
            } catch (e: Downloads.Forbidden) {
                if (++tries >= 3) throw IOException("YouTube no dejó bajarlo. Inténtalo en un rato")
                delay(1500L * tries)
                info = StreamInfo.getInfo(ServiceList.YouTube, d.url)
            }
        }
    }

    private suspend fun fetch(d: VDl): Uri? {
        val o = d.opt
        val clean = d.title.replace(Regex("""[\\/:*?"<>|\n\r\t]"""), "_").trim().take(110).ifEmpty { "Video" } + " (${o.title})"
        val tag = System.nanoTime()
        val vf = File(app.cacheDir, "vd_${tag}_v"); val af = File(app.cacheDir, "vd_${tag}_a")
        try {
            if (o.aItag == null) {
                // ya trae sonido: se baja y se guarda tal cual
                bring(d, true, vf, 0f, 1f)
                return publish(clean, o) { fd -> java.io.FileOutputStream(fd).use { out -> vf.inputStream().use { it.copyTo(out) } } }
            }
            val share = 0.95f
            bring(d, true, vf, 0f, share * 0.85f)
            bring(d, false, af, share * 0.85f, share * 0.15f)
            d.state = "join"; d.progress = share; tick()
            return publish(clean, o) { fd -> join(vf, af, fd, o.ext == "webm") }
        } finally {
            vf.delete(); af.delete()
        }
    }

    /** Crea el archivo en Movies/Descargas y deja que [write] lo llene */
    private fun publish(clean: String, o: VideoOpt, write: (java.io.FileDescriptor) -> Unit): Uri? {
        val name = "$clean.${o.ext}"
        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, o.mime)
                put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Descargas")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val cr = app.contentResolver
            val dest = cr.insert(MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: error("Android no dejó crear el archivo")
            try {
                cr.openFileDescriptor(dest, "rw")?.use { pfd -> write(pfd.fileDescriptor) } ?: error("Sin acceso a Movies")
                values.clear(); values.put(MediaStore.Video.Media.IS_PENDING, 0)
                cr.update(dest, values, null, null)
            } catch (e: Throwable) {
                runCatching { cr.delete(dest, null, null) }
                throw e
            }
            return dest
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Descargas").apply { mkdirs() }
        var f = File(dir, name); var n = 1
        while (f.exists()) { f = File(dir, "$clean ($n).${o.ext}"); n++ }
        try { java.io.RandomAccessFile(f, "rw").use { raf -> write(raf.fd) } } catch (e: Throwable) { f.delete(); throw e }
        android.media.MediaScannerConnection.scanFile(app, arrayOf(f.absolutePath), arrayOf(o.mime), null)
        return Uri.fromFile(f)
    }

    /** Une la imagen y el sonido en un solo archivo (MP4 o WebM), copiando sin recodificar */
    private fun join(video: File, audio: File, fd: java.io.FileDescriptor, webm: Boolean) {
        val ev = MediaExtractor(); val ea = MediaExtractor()
        var mux: MediaMuxer? = null
        try {
            ev.setDataSource(video.path); ea.setDataSource(audio.path)
            fun pick(e: MediaExtractor, kind: String) = (0 until e.trackCount).firstOrNull { i ->
                e.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME).orEmpty().startsWith(kind)
            } ?: throw IOException("El archivo de ${if (kind == "video/") "imagen" else "sonido"} llegó dañado")
            val tv = pick(ev, "video/"); val ta = pick(ea, "audio/")
            ev.selectTrack(tv); ea.selectTrack(ta)
            val fv = ev.getTrackFormat(tv); val fa = ea.getTrackFormat(ta)
            val m = MediaMuxer(fd, if (webm) MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM else MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            mux = m
            val ov = m.addTrack(fv); val oa = m.addTrack(fa)
            m.start()
            fun cap(f: android.media.MediaFormat) = if (f.containsKey(android.media.MediaFormat.KEY_MAX_INPUT_SIZE)) f.getInteger(android.media.MediaFormat.KEY_MAX_INPUT_SIZE) else 0
            val buf = ByteBuffer.allocate(maxOf(8 shl 20, cap(fv), cap(fa)))
            val info = MediaCodec.BufferInfo()
            var vDone = false; var aDone = false; var frames = 0
            // se van alternando por tiempo (así el archivo queda bien intercalado)
            while (!vDone || !aDone) {
                val useVideo = !vDone && (aDone || ev.sampleTime <= ea.sampleTime)
                val e = if (useVideo) ev else ea
                val n = e.readSampleData(buf, 0)
                if (n < 0) { if (useVideo) vDone = true else aDone = true; continue }
                val key = e.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
                info.set(0, n, e.sampleTime, if (key) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0)
                m.writeSampleData(if (useVideo) ov else oa, buf, info)
                if (useVideo) frames++
                e.advance()
            }
            if (frames == 0) throw IOException("El video llegó vacío")
            m.stop()
        } finally {
            runCatching { mux?.release() }
            ev.release(); ea.release()
        }
    }
}
