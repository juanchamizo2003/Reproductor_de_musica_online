package com.jdct.reproductor.data

import android.content.Context

/** Dónde quedó cada audio largo (podcasts, audiolibros, sesiones), para seguir desde ahí. */
object Positions {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("posiciones", Context.MODE_PRIVATE)
    fun get(ctx: Context, id: Long): Long = prefs(ctx).getLong(id.toString(), 0L)
    fun put(ctx: Context, id: Long, ms: Long) = prefs(ctx).edit().putLong(id.toString(), ms).apply()
    fun remove(ctx: Context, id: Long) = prefs(ctx).edit().remove(id.toString()).apply()
}
