package com.jdct.reproductor

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import java.io.File

/**
 * ¿Corre en un televisor (Android TV, Google TV o un TV box)? Ahí se usa acostada y con el control remoto.
 * Para probarlo en un celular: crear el archivo Android/data/com.jdct.reproductor/files/modo_tv
 */
/** El foco del control remoto no sale de aquí (con «Atrás» se cierra, como siempre) */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun androidx.compose.ui.Modifier.tvKeepFocus(active: () -> Boolean = { true }): androidx.compose.ui.Modifier =
    focusProperties { exit = { if (active()) androidx.compose.ui.focus.FocusRequester.Cancel else androidx.compose.ui.focus.FocusRequester.Default } }.focusGroup()

object Tv {
    @Volatile private var cached: Boolean? = null

    fun on(ctx: Context): Boolean = cached ?: run {
        val ui = ctx.getSystemService(UiModeManager::class.java)
        val tv = ui?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            runCatching { File(ctx.getExternalFilesDir(null), "modo_tv").exists() }.getOrDefault(false)
        cached = tv
        tv
    }
}
