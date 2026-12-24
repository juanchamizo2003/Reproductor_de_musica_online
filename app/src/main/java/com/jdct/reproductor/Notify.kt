package com.jdct.reproductor

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * Avisos de tareas largas (revisar nombres, buscar letras) cuando la app no está en pantalla:
 * mientras trabaja muestra el progreso y al terminar avisa; al tocarlo se abre donde corresponde.
 */
object Notify {
    private const val CH = "tareas"
    /** La app está en pantalla (lo marca MainActivity) */
    @Volatile var visible = false

    private fun channel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val m = ctx.getSystemService(NotificationManager::class.java)
            if (m.getNotificationChannel(CH) == null)
                m.createNotificationChannel(NotificationChannel(CH, "Tareas de la app", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Revisar nombres y buscar letras mientras usas otras apps"
                })
        }
    }

    /**
     * Canal de las descargas: importancia normal (con ícono en la barra de arriba, como el reproductor),
     * pero sin sonido ni vibración. El de tareas es «bajo»: Android lo deja solo dentro de la cortina, sin ícono.
     */
    const val DL = "descargas"
    private fun dlChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val m = ctx.getSystemService(NotificationManager::class.java)
            if (m.getNotificationChannel(DL) == null)
                m.createNotificationChannel(NotificationChannel(DL, "Descargas", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Porcentaje de lo que estás bajando y aviso al terminar"
                    setSound(null, null); enableVibration(false)
                })
        }
    }

    private fun open(ctx: Context, what: String, id: Int) = PendingIntent.getActivity(ctx, 300 + id,
        Intent(ctx, MainActivity::class.java).putExtra("open", what).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    /** Progreso (solo si la app no está en pantalla; si vuelves a ella, se quita) */
    fun progress(ctx: Context, id: Int, title: String, done: Int, total: Int, what: String) {
        val nm = NotificationManagerCompat.from(ctx)
        if (visible) { nm.cancel(id); return }
        if (!nm.areNotificationsEnabled()) return
        channel(ctx)
        val n = NotificationCompat.Builder(ctx, CH).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title).setContentText("$done de $total")
            .setProgress(total, done, false).setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setContentIntent(open(ctx, what, id)).build()
        runCatching { nm.notify(id, n) }
    }

    /** Terminó: avisa solo si la app no está en pantalla (en pantalla ya sale el aviso de la app) */
    fun done(ctx: Context, id: Int, title: String, text: String, what: String) {
        val nm = NotificationManagerCompat.from(ctx)
        nm.cancel(id)
        if (visible || !nm.areNotificationsEnabled()) return
        val dl = id == DOWNLOADS_DONE
        if (dl) dlChannel(ctx) else channel(ctx)
        val n = NotificationCompat.Builder(ctx, if (dl) DL else CH).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title).setContentText(text).setAutoCancel(true)
            .setContentIntent(open(ctx, what, id)).build()
        runCatching { nm.notify(id, n) }
    }

    fun cancel(ctx: Context, id: Int) = NotificationManagerCompat.from(ctx).cancel(id)

    /** Aviso fijo de las descargas (lo usa el servicio que las mantiene vivas) */
    fun downloadingNotif(ctx: Context, title: String, text: String, percent: Int): android.app.Notification {
        dlChannel(ctx)
        return NotificationCompat.Builder(ctx, DL).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title).setContentText(text)
            .setProgress(100, percent.coerceIn(0, 100), percent <= 0)
            .setOngoing(true).setOnlyAlertOnce(true).setSilent(true)
            .setContentIntent(open(ctx, "download", DOWNLOADS)).build()
    }

    fun downloading(ctx: Context, title: String, text: String, percent: Int) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        runCatching { nm.notify(DOWNLOADS, downloadingNotif(ctx, title, text, percent)) }
    }

    /** Un video terminó de bajar: al tocar el aviso se abre (con la Galería u otro reproductor) */
    fun videoDone(ctx: Context, title: String, text: String, uri: android.net.Uri?) {
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return
        dlChannel(ctx)
        val id = VIDEOS_DONE + (System.currentTimeMillis() % 1000).toInt()
        val b = NotificationCompat.Builder(ctx, DL).setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title).setContentText(text).setAutoCancel(true)
        if (uri != null) b.setContentIntent(PendingIntent.getActivity(ctx, id,
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        runCatching { nm.notify(id, b.build()) }
    }

    const val VIDEOS_DONE = 8000
    const val NAMES = 7101
    const val LYRICS = 7102
    const val DOWNLOADS = 7103
    const val DOWNLOADS_DONE = 7104
}
