package com.jdct.reproductor

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.composed
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import java.io.File

/**
 * ¿Corre en un televisor (Android TV, Google TV o un TV box)? Ahí se usa acostada y con el control remoto.
 * Para probarlo en un celular: crear el archivo Android/data/com.jdct.reproductor/files/modo_tv
 */
/** El foco del control remoto no sale de aquí (con «Atrás» se cierra, como siempre) */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun androidx.compose.ui.Modifier.tvKeepFocus(active: () -> Boolean = { true }): androidx.compose.ui.Modifier =
    focusProperties { exit = { if (active()) androidx.compose.ui.focus.FocusRequester.Cancel else androidx.compose.ui.focus.FocusRequester.Default } }.focusGroup()

/**
 * Para una fila tocable que tiene botones adentro (⋮, descargar, quitar…). Ponerlo justo antes de su clickable.
 * Con el control, la búsqueda normal no entra a esos botones porque quedan dentro de la fila: aquí la flecha
 * derecha entra a ellos y la izquierda vuelve, botón por botón, hasta la fila. En el celular no hace nada.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun androidx.compose.ui.Modifier.tvRow(): androidx.compose.ui.Modifier = if (!Tv.isOn) this else composed {
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    val self = androidx.compose.runtime.remember { booleanArrayOf(false, false) }   // [la fila tiene el foco, algo adentro lo tiene]
    this.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (e.key) {
            Key.DirectionRight -> self[0] && fm.moveFocus(FocusDirection.Enter)
            Key.DirectionLeft -> !self[0] && self[1] && fm.moveFocus(FocusDirection.Previous)
            else -> false
        }
    }.onFocusChanged { self[0] = it.isFocused; self[1] = it.hasFocus }
}

/**
 * Para un campo de texto en el televisor: al pasar por él con las flechas el teclado ya no se abre solo
 * (antes se abría y atrapaba el control); se abre con el botón central. Mientras tiene el foco se marca.
 * En el celular no hace nada.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
fun androidx.compose.ui.Modifier.tvTextInput(): androidx.compose.ui.Modifier = if (!Tv.isOn) this else composed {
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val fm = androidx.compose.ui.platform.LocalFocusManager.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val focusedSt = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val editing = androidx.compose.runtime.remember { booleanArrayOf(false) }
    val mark = androidx.compose.ui.graphics.Color(0x55808080)
    // al cerrar el teclado (con «Atrás» o al buscar) se deja de escribir: las flechas vuelven a mover el foco
    val imeOn = androidx.compose.foundation.layout.WindowInsets.isImeVisible
    androidx.compose.runtime.LaunchedEffect(imeOn) { if (!imeOn) editing[0] = false }
    this.onFocusChanged {
        focusedSt.value = it.isFocused
        if (!it.isFocused) editing[0] = false
        else if (!editing[0]) scope.launch {
            // el campo pide el teclado justo después de recibir el foco: se esconde otra vez un momento después
            repeat(4) { kb?.hide(); kotlinx.coroutines.delay(90) }
        }
    }.onPreviewKeyEvent { e ->
        if (e.type != KeyEventType.KeyDown || editing[0]) return@onPreviewKeyEvent false
        when (e.key) {
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> { editing[0] = true; kb?.show(); true }
            // sin escribir, el campo no se queda con arriba y abajo (los usaba para mover el cursor)
            Key.DirectionDown -> fm.moveFocus(FocusDirection.Down)
            Key.DirectionUp -> fm.moveFocus(FocusDirection.Up)
            // tampoco con los lados: así se llega a los botones de al lado (micrófono, cerrar, buscar)
            Key.DirectionRight -> fm.moveFocus(FocusDirection.Right)
            Key.DirectionLeft -> fm.moveFocus(FocusDirection.Left)
            else -> false
        }
    }.then(if (focusedSt.value) androidx.compose.ui.Modifier.background(mark, androidx.compose.foundation.shape.RoundedCornerShape(8.dp)) else androidx.compose.ui.Modifier)
}

/** Nada de aquí dentro recibe el foco del control (p. ej. la vista previa del reproductor al personalizar) */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun androidx.compose.ui.Modifier.noFocusInside(): androidx.compose.ui.Modifier =
    focusProperties { canFocus = false; enter = { androidx.compose.ui.focus.FocusRequester.Cancel } }.focusGroup()

/**
 * Barra de tiempo en el televisor: se puede llegar a ella con las flechas (antes el control la saltaba)
 * y ◀ ▶ retroceden o adelantan. Mientras tiene el foco se marca. En el celular no hace nada.
 */
fun androidx.compose.ui.Modifier.tvSeek(onStep: (Int) -> Unit): androidx.compose.ui.Modifier = if (!Tv.isOn) this else composed {
    val focusedSt = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    this.onFocusChanged { focusedSt.value = it.isFocused }
        .onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (e.key) {
                Key.DirectionLeft -> { onStep(-1); true }
                Key.DirectionRight -> { onStep(1); true }
                else -> false
            }
        }
        .focusable()
        .then(if (focusedSt.value) androidx.compose.ui.Modifier.background(androidx.compose.ui.graphics.Color(0x40808080), androidx.compose.foundation.shape.RoundedCornerShape(12.dp)) else androidx.compose.ui.Modifier)
}

object Tv {
    @Volatile private var cached: Boolean? = null

    /** Ya se sabe al abrir la app (MainActivity llama a on() al crearse) */
    val isOn: Boolean get() = cached == true

    fun on(ctx: Context): Boolean = cached ?: run {
        val ui = ctx.getSystemService(UiModeManager::class.java)
        val tv = ui?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            runCatching { File(ctx.getExternalFilesDir(null), "modo_tv").exists() }.getOrDefault(false)
        cached = tv
        tv
    }
}
