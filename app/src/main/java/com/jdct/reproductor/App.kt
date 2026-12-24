package com.jdct.reproductor

import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.hasAudioPermission
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class App : Application() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var scanJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        // el despertador vuelve a quedar programado (por si se actualizó la app)
        runCatching { com.jdct.reproductor.data.Extras.schedule(this) }
        // descargas: preferencias, lista guardada y canciones ya bajadas
        com.jdct.reproductor.data.Downloads.load(this)
        // la música aparece al instante (lista guardada) y la búsqueda empieza ya, sin esperar a la pantalla
        if (hasAudioPermission(this)) {
            kotlinx.coroutines.runBlocking(Dispatchers.IO) { Library.loadCache(this@App, warm = false) }
            scope.launch { Library.scan(this@App) }
        }
        // Si aparece o desaparece un audio en el teléfono, la biblioteca se actualiza sola.
        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true,
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = scheduleScan()
            },
        )
    }

    fun scheduleScan(delayMs: Long = 1500) {
        scanJob?.cancel()
        scanJob = scope.launch {
            delay(delayMs)
            if (hasAudioPermission(this@App)) Library.scan(this@App)
        }
    }
}
