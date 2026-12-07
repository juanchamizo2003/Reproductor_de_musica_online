package com.jdct.reproductor.widget

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.jdct.reproductor.data.Library
import com.jdct.reproductor.data.Store
import com.jdct.reproductor.data.hasAudioPermission
import com.jdct.reproductor.playback.Items
import com.jdct.reproductor.playback.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

/**
 * Botones del widget: se conecta al reproductor y ejecuta la orden sin abrir la app.
 * Si la app estaba cerrada, arranca el reproductor y sigue donde quedó.
 */
class WidgetActionReceiver : BroadcastReceiver() {
    companion object {
        const val PREV = "com.jdct.reproductor.W_PREV"
        const val TOGGLE = "com.jdct.reproductor.W_TOGGLE"
        const val NEXT = "com.jdct.reproductor.W_NEXT"
        const val SHUFFLE = "com.jdct.reproductor.W_SHUFFLE"
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext
        val pending = goAsync()
        scope.launch {
            var c: MediaController? = null
            try {
                withTimeout(8_000) {
                    Store.init(app)
                    val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
                    c = MediaController.Builder(app, token).buildAsync().await()
                    val ctl = c!!
                    when (action) {
                        SHUFFLE -> shuffleAll(app, ctl)
                        TOGGLE -> {
                            if (ctl.mediaItemCount == 0) restore(app, ctl)
                            if (ctl.isPlaying) ctl.pause() else {
                                if (ctl.playbackState == Player.STATE_ENDED) ctl.seekToDefaultPosition()
                                ctl.prepare(); ctl.play()
                            }
                        }
                        NEXT -> { if (ctl.mediaItemCount == 0) restore(app, ctl); ctl.seekToNextMediaItem() }
                        PREV -> { if (ctl.mediaItemCount == 0) restore(app, ctl); ctl.seekToPreviousMediaItem() }
                    }
                    delay(400)
                }
            } catch (_: Exception) {
            } finally {
                c?.release()
                pending.finish()
            }
        }
    }

    private suspend fun ensureLibrary(app: Context): Boolean {
        if (!hasAudioPermission(app)) return false
        if (!Library.loaded.value) Library.scan(app)
        return true
    }

    private suspend fun restore(app: Context, c: MediaController) {
        if (!ensureLibrary(app)) return
        val (ids, idx, pos) = Store.loadPlayer()
        val valid = ids.filter { Library.byId(it) != null }
        if (valid.isEmpty()) return
        val start = ids.getOrNull(idx)?.let { valid.indexOf(it) }?.takeIf { it >= 0 } ?: 0
        c.setMediaItems(valid.map(Items::stub), start, pos)
        c.prepare()
    }

    private suspend fun shuffleAll(app: Context, c: MediaController) {
        if (!ensureLibrary(app)) return
        val st = Store.settings.value
        val hidden = Store.hidden.value
        val allowed = Store.allowed.value
        val ids = Library.songs.value.filter { it.id !in hidden && Library.inLibrary(it, st, allowed) }.map { it.id }.shuffled()
        if (ids.isEmpty()) return
        c.setMediaItems(ids.map(Items::stub), 0, 0L)
        c.prepare()
        c.play()
    }
}
