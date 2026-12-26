package com.jdct.reproductor

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Reproducir en el televisor: el celular le manda al TV box (por el Wi-Fi de la casa, sin internet de por medio
 * ni cuentas) la canción que suena, en el mismo segundo, y la cola que sigue. Después lo maneja como un control.
 *
 * El televisor se anuncia en la red mientras la app está abierta (NSD: «_jdctmusica._tcp»).
 * Cada pedido es una conexión corta: una línea JSON de ida y una de vuelta.
 */
object Cast {
    const val TYPE = "_jdctmusica._tcp."

    /** Una canción a mandar: [url] de YouTube, o vacío si es del teléfono (el televisor la busca por nombre) */
    data class Item(val url: String, val title: String, val artist: String, val durSec: Long, val thumb: String?)

    /** Un televisor encontrado en la red */
    data class Device(val name: String, val host: String, val port: Int)

    /** Lo que suena en el televisor */
    data class State(val title: String, val artist: String, val playing: Boolean, val posMs: Long, val durMs: Long)

    /** Lo que hace el televisor con cada pedido (lo pone MainVM). Se llama en el hilo principal. */
    interface Receiver {
        fun play(items: List<Item>, index: Int, posMs: Long, from: String)
        fun command(c: String)
        fun state(): State?
    }

    // ---------- televisor: recibir ----------
    private var server: ServerSocket? = null
    private var reg: NsdManager.RegistrationListener? = null
    @Volatile private var receiver: Receiver? = null
    private val main = Handler(Looper.getMainLooper())

    fun deviceName(ctx: Context): String =
        runCatching { android.provider.Settings.Global.getString(ctx.contentResolver, "device_name") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: Build.MODEL.ifBlank { "Televisor" }

    fun startReceiving(ctx: Context, r: Receiver) {
        receiver = r
        if (server != null) return
        val app = ctx.applicationContext
        val ss = runCatching { ServerSocket(0) }.getOrNull() ?: return
        server = ss
        Thread({
            while (!ss.isClosed) {
                val s = runCatching { ss.accept() }.getOrNull() ?: break
                Thread({ serve(s) }, "cast-req").start()
            }
        }, "cast-server").apply { isDaemon = true }.start()
        val info = NsdServiceInfo().apply { serviceName = deviceName(app); serviceType = TYPE; port = ss.localPort }
        val l = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(i: NsdServiceInfo) {}
            override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) { android.util.Log.w("JdctCast", "no se pudo anunciar: $e") }
            override fun onServiceUnregistered(i: NsdServiceInfo) {}
            override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) {}
        }
        reg = l
        runCatching { app.getSystemService(NsdManager::class.java).registerService(info, NsdManager.PROTOCOL_DNS_SD, l) }
    }

    fun stopReceiving(ctx: Context) {
        receiver = null
        reg?.let { l -> runCatching { ctx.applicationContext.getSystemService(NsdManager::class.java).unregisterService(l) } }
        reg = null
        runCatching { server?.close() }
        server = null
    }

    private fun serve(s: Socket) = s.use { sock ->
        runCatching {
            sock.soTimeout = 8000
            val line = sock.getInputStream().bufferedReader().readLine() ?: return@runCatching
            val o = JSONObject(line)
            val r = receiver
            val reply = JSONObject().put("ok", r != null)
            if (r != null) when (o.optString("t")) {
                "play" -> {
                    val arr = o.optJSONArray("items") ?: JSONArray()
                    val items = (0 until arr.length()).map { i ->
                        val x = arr.getJSONObject(i)
                        Item(x.optString("u"), x.optString("ti"), x.optString("ar"), x.optLong("d"), x.optString("th").ifBlank { null })
                    }
                    main.post { r.play(items, o.optInt("i"), o.optLong("pos"), o.optString("from")) }
                }
                "cmd" -> main.post { r.command(o.optString("c")) }
                "state" -> {
                    // el estado se lee en el hilo principal (el reproductor solo se usa desde ahí)
                    var st: State? = null
                    val done = CountDownLatch(1)
                    main.post { st = runCatching { r.state() }.getOrNull(); done.countDown() }
                    done.await(2, TimeUnit.SECONDS)
                    st?.let { reply.put("ti", it.title).put("ar", it.artist).put("pl", it.playing).put("pos", it.posMs).put("dur", it.durMs) }
                }
            }
            sock.getOutputStream().apply { write((reply.toString() + "\n").toByteArray()); flush() }
        }.onFailure { android.util.Log.w("JdctCast", "pedido fallido", it) }
    }

    // ---------- celular: buscar y mandar ----------
    private var disc: NsdManager.DiscoveryListener? = null

    /** Busca televisores en la red; [found] se llama (en el hilo principal) con la lista cada vez que cambia */
    fun discover(ctx: Context, found: (List<Device>) -> Unit) {
        stopDiscovery(ctx)
        val nsd = ctx.applicationContext.getSystemService(NsdManager::class.java) ?: return
        val list = LinkedHashMap<String, Device>()
        // resolver de a uno (en Android 13 o menos, dos a la vez fallan)
        val pending = ArrayDeque<NsdServiceInfo>()
        var busy = false
        fun next() {
            if (busy) return
            val si = pending.removeFirstOrNull() ?: return
            busy = true
            @Suppress("DEPRECATION")
            nsd.resolveService(si, object : NsdManager.ResolveListener {
                override fun onResolveFailed(i: NsdServiceInfo, e: Int) { main.post { busy = false; next() } }
                override fun onServiceResolved(i: NsdServiceInfo) {
                    @Suppress("DEPRECATION")
                    val host = i.host?.hostAddress
                    main.post {
                        busy = false
                        if (host != null) { list[i.serviceName] = Device(i.serviceName, host, i.port); found(list.values.toList()) }
                        next()
                    }
                }
            })
        }
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) { android.util.Log.w("JdctCast", "no se pudo buscar: $e") }
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
            override fun onServiceFound(i: NsdServiceInfo) { main.post { pending.addLast(i); next() } }
            override fun onServiceLost(i: NsdServiceInfo) { main.post { if (list.remove(i.serviceName) != null) found(list.values.toList()) } }
        }
        disc = l
        runCatching { nsd.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, l) }
    }

    fun stopDiscovery(ctx: Context) {
        disc?.let { l -> runCatching { ctx.applicationContext.getSystemService(NsdManager::class.java).stopServiceDiscovery(l) } }
        disc = null
    }

    /** Un pedido al televisor (en un hilo de fondo): la respuesta, o nulo si no contestó */
    private fun ask(d: Device, o: JSONObject): JSONObject? = runCatching {
        Socket().use { s ->
            s.connect(InetSocketAddress(d.host, d.port), 4000)
            s.soTimeout = 6000
            s.getOutputStream().apply { write((o.toString() + "\n").toByteArray()); flush() }
            JSONObject(s.getInputStream().bufferedReader().readLine() ?: return@use null)
        }
    }.getOrNull()

    fun send(d: Device, items: List<Item>, index: Int, posMs: Long, from: String): Boolean {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("u", it.url).put("ti", it.title).put("ar", it.artist).put("d", it.durSec).put("th", it.thumb ?: "")) }
        return ask(d, JSONObject().put("t", "play").put("items", arr).put("i", index).put("pos", posMs).put("from", from))?.optBoolean("ok") == true
    }

    fun command(d: Device, c: String): Boolean = ask(d, JSONObject().put("t", "cmd").put("c", c))?.optBoolean("ok") == true

    fun state(d: Device): State? = ask(d, JSONObject().put("t", "state"))?.takeIf { it.has("ti") }?.let {
        State(it.optString("ti"), it.optString("ar"), it.optBoolean("pl"), it.optLong("pos"), it.optLong("dur"))
    }
}
