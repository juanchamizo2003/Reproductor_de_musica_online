package com.jdct.reproductor.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

data class Pal(
    val bg: Color, val surface: Color, val surface2: Color, val line: Color,
    val fg: Color, val muted: Color, val rose: Color, val amber: Color, val amberTx: Color,
    val danger: Color, val ink: Color, val overlay: Color, val dark: Boolean,
) {
    val grad: Brush get() = Brush.linearGradient(listOf(rose, amber))
}

val DarkPal = Pal(
    bg = Color(0xFF0C0B10), surface = Color(0xFF16141C), surface2 = Color(0xFF211E29), line = Color(0xFF2D2937),
    fg = Color(0xFFF3EFF5), muted = Color(0xFF9C95A8), rose = Color(0xFFFF5C8A), amber = Color(0xFFFFB15C),
    amberTx = Color(0xFFFFB15C), danger = Color(0xFFFF5468), ink = Color(0xFF1D0B12), overlay = Color(0x14FFFFFF), dark = true,
)
val LightPal = Pal(
    bg = Color(0xFFFAF8FB), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFF0ECF3), line = Color(0xFFE3DEE8),
    fg = Color(0xFF1C1821), muted = Color(0xFF6D6677), rose = Color(0xFFE3406E), amber = Color(0xFFF0963E),
    amberTx = Color(0xFFB9620F), danger = Color(0xFFD7334F), ink = Color(0xFF1D0B12), overlay = Color(0x101C1821), dark = false,
)

val LocalPal = staticCompositionLocalOf { DarkPal }
val P: Pal
    @Composable @ReadOnlyComposable get() = LocalPal.current

@Composable
fun JdctTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) { "light" -> false; "system" -> isSystemInDarkTheme(); else -> true }
    val p = if (dark) DarkPal else LightPal
    val scheme = if (dark) darkColorScheme(
        primary = p.rose, onPrimary = p.ink, secondary = p.amber, background = p.bg, onBackground = p.fg,
        surface = p.surface, onSurface = p.fg, surfaceVariant = p.surface2, onSurfaceVariant = p.muted,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface2, surfaceContainerLow = p.surface,
        error = p.danger, outline = p.line,
    ) else lightColorScheme(
        primary = p.rose, onPrimary = Color.White, secondary = p.amber, background = p.bg, onBackground = p.fg,
        surface = p.surface, onSurface = p.fg, surfaceVariant = p.surface2, onSurfaceVariant = p.muted,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface2, surfaceContainerLow = p.surface,
        error = p.danger, outline = p.line,
    )
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(w, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val tv = com.jdct.reproductor.Tv.on(view.context)
    CompositionLocalProvider(LocalPal provides p) {
        MaterialTheme(colorScheme = scheme) {
            // televisor: lo que tiene el foco del control remoto se marca bien claro (de lejos no se veía)
            if (tv) TvFocus(dark, content) else content()
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TvFocus(dark: Boolean, content: @Composable () -> Unit) {
    val cfg = androidx.compose.material3.RippleConfiguration(
        color = if (dark) Color.White else Color.Black,
        rippleAlpha = androidx.compose.material.ripple.RippleAlpha(draggedAlpha = 0.16f, focusedAlpha = 0.34f, hoveredAlpha = 0.12f, pressedAlpha = 0.24f),
    )
    CompositionLocalProvider(androidx.compose.material3.LocalRippleConfiguration provides cfg, content = content)
}
