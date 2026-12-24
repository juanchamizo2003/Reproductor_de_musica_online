package com.jdct.reproductor.widget

import androidx.compose.ui.graphics.toArgb
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.view.KeyEvent
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaButtonReceiver
import com.jdct.reproductor.MainActivity
import com.jdct.reproductor.R
import com.jdct.reproductor.data.ArtLoader
import com.jdct.reproductor.data.CoverColors
import com.jdct.reproductor.data.Store
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WidgetLarge : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.updateAll(context)
}
class WidgetWide : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.updateAll(context)
}
class WidgetSmall : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.updateAll(context)
}
class WidgetLyrics : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.updateAll(context)
}

object Widgets {
    data class Snap(val id: Long?, val title: String?, val artist: String?, val playing: Boolean, val line: String? = null)

    @Volatile var last = Snap(null, null, null, false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun push(ctx: Context, s0: Snap) {
        // la biblioteca aún no cargó (recién abierta): el nombre guardado de esa misma canción
        val s = if (s0.id != null && s0.title == null) saved(ctx)?.takeIf { it.id == s0.id }?.let { s0.copy(title = it.title, artist = it.artist) } ?: s0 else s0
        // misma canción (play/pausa): la línea de la letra se mantiene
        last = if (s.line == null && s.id == last.id) s.copy(line = last.line) else s
        // se guarda: al actualizar la app o si Android la cierra, el widget sigue mostrando la última canción
        if (s.id != null) runCatching {
            ctx.applicationContext.getSharedPreferences("widget", Context.MODE_PRIVATE).edit()
                .putLong("id", s.id).putString("title", s.title).putString("artist", s.artist).apply()
        }
        updateAll(ctx)
    }

    fun updateAll(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch { runCatching { render(app) } }
    }

    /** La última canción guardada (en pausa), si la app recién arranca y todavía no hay nada sonando */
    private fun saved(ctx: Context): Snap? = runCatching {
        val p = ctx.getSharedPreferences("widget", Context.MODE_PRIVATE)
        if (!p.contains("id")) null else Snap(p.getLong("id", 0), p.getString("title", null), p.getString("artist", null), false)
    }.getOrNull()

    private fun render(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        if (last.id == null) saved(ctx)?.let { last = it }
        val s = last
        val art = s.id?.let { ArtLoader.load(ctx, it, 240) }
        // el widget con portada grande la pide con más resolución (solo si está puesto)
        val bigArt = if (s.id != null && mgr.getAppWidgetIds(ComponentName(ctx, WidgetLyrics::class.java)).isNotEmpty()) ArtLoader.load(ctx, s.id, 600) else null
        val cols = art?.let { CoverColors.fromBitmap(it) }
        val fav = s.id != null && s.id in Store.favorites.value
        val kinds = listOf(
            WidgetLarge::class.java to R.layout.widget_large,
            WidgetWide::class.java to R.layout.widget_wide,
            WidgetSmall::class.java to R.layout.widget_small,
            WidgetLyrics::class.java to R.layout.widget_lyrics,
        )
        for ((cls, layout) in kinds) {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, cls))
            if (ids.isEmpty()) continue
            val rv = RemoteViews(ctx.packageName, layout)
            rv.setTextViewText(R.id.w_title, s.title ?: ctx.getString(R.string.w_default_title))
            rv.setTextViewText(R.id.w_artist, s.artist ?: ctx.getString(R.string.w_default_artist))
            val a = if (layout == R.layout.widget_lyrics) bigArt ?: art else art
            if (layout == R.layout.widget_lyrics) lineInto(rv, s.line)
            if (a != null) rv.setImageViewBitmap(R.id.w_art, a) else rv.setImageViewResource(R.id.w_art, R.drawable.logo)
            rv.setImageViewResource(R.id.w_play, if (s.playing) R.drawable.ic_pause_dark else R.drawable.ic_play_dark)
            if (Build.VERSION.SDK_INT >= 31) {
                // colores del diseño elegido en Personalizar (si no, los de la portada)
                val p = Store.settings.value.pfx
                val fixed = com.jdct.reproductor.ui.PFX_COLORS[p.color]?.first?.toArgb()
                val accent = when {
                    p.playColor == "white" -> 0xFFFFFFFF.toInt()
                    p.playColor == "gray" -> 0xFF55525C.toInt()
                    p.playColor.startsWith("#") -> runCatching { android.graphics.Color.parseColor(p.playColor) }.getOrDefault(0xFFFF5C8A.toInt())
                    fixed != null -> fixed
                    else -> cols?.get(0) ?: 0xFFFF5C8A.toInt()
                }
                val bgFixed = if (p.bgKind == "color") com.jdct.reproductor.ui.PBG_COLORS[p.bgColor]?.toArgb() else null
                val bg = bgFixed ?: (fixed?.let { CoverColors.dark(it) }) ?: cols?.let { CoverColors.dark(it[0]) } ?: ctx.getColor(R.color.widget_bg)
                rv.setColorStateList(R.id.w_root, "setBackgroundTintList", ColorStateList.valueOf(bg))
                rv.setColorStateList(R.id.w_play, "setBackgroundTintList", ColorStateList.valueOf(accent))
            }
            rv.setOnClickPendingIntent(R.id.w_prev, action(ctx, WidgetActionReceiver.PREV, 11))
            rv.setOnClickPendingIntent(R.id.w_play, action(ctx, WidgetActionReceiver.TOGGLE, 12))
            rv.setOnClickPendingIntent(R.id.w_next, action(ctx, WidgetActionReceiver.NEXT, 13))
            rv.setOnClickPendingIntent(R.id.w_art, open(ctx, "player", 1))
            // Toda la zona de portada y nombre abre el reproductor (en el ancho y el pequeño, el widget entero).
            rv.setOnClickPendingIntent(if (layout == R.layout.widget_large || layout == R.layout.widget_lyrics) R.id.w_info else R.id.w_root, open(ctx, "player", 1))
            if (layout == R.layout.widget_large) {
                rv.setOnClickPendingIntent(R.id.w_lists, open(ctx, "lists", 2))
                rv.setOnClickPendingIntent(R.id.w_shuffle, action(ctx, WidgetActionReceiver.SHUFFLE, 14))
                rv.setOnClickPendingIntent(R.id.w_timer, open(ctx, "timer", 4))
                rv.setOnClickPendingIntent(R.id.w_favs, open(ctx, "favs", 5))
                rv.setImageViewResource(R.id.w_favs, if (fav) R.drawable.ic_star_on else R.drawable.ic_star)
            }
            mgr.updateAppWidget(ids, rv)
        }
    }

    private fun lineInto(rv: RemoteViews, line: String?) {
        rv.setTextViewText(R.id.w_line, line.orEmpty())
        rv.setViewVisibility(R.id.w_line, if (line.isNullOrBlank()) android.view.View.GONE else android.view.View.VISIBLE)
    }

    /** ¿Hay un widget con letra en la pantalla de inicio? (se revisa cada pocos segundos, no en cada línea) */
    @Volatile private var lyrWidgetAt = 0L
    @Volatile private var lyrWidgetOn = false
    fun hasLyricsWidget(ctx: Context): Boolean {
        val now = System.currentTimeMillis()
        if (now - lyrWidgetAt > 5000) {
            lyrWidgetAt = now
            lyrWidgetOn = runCatching { AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, WidgetLyrics::class.java)).isNotEmpty() }.getOrDefault(false)
        }
        return lyrWidgetOn
    }

    /** Cambió la línea de la letra que suena: solo se cambia ese texto (sin volver a cargar la portada) */
    fun pushLine(ctx: Context, line: String?) {
        if (line == last.line) return
        last = last.copy(line = line)
        val app = ctx.applicationContext
        scope.launch {
            runCatching {
                val mgr = AppWidgetManager.getInstance(app)
                val ids = mgr.getAppWidgetIds(ComponentName(app, WidgetLyrics::class.java))
                if (ids.isEmpty()) return@runCatching
                val rv = RemoteViews(app.packageName, R.layout.widget_lyrics)
                lineInto(rv, line)
                mgr.partiallyUpdateAppWidget(ids, rv)
            }
        }
    }

    private fun action(ctx: Context, act: String, req: Int): PendingIntent {
        val i = Intent(ctx, WidgetActionReceiver::class.java).setAction(act)
        return PendingIntent.getBroadcast(ctx, req, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun open(ctx: Context, what: String, req: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java)
            .putExtra("open", what)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(ctx, 100 + req, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
