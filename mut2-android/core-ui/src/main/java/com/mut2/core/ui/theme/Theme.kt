package com.mut2.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Mut2DarkColors = darkColorScheme(
    primary = Mut2Primary,
    onPrimary = Mut2OnPrimary,
    secondary = Mut2Secondary,
    onSecondary = Mut2OnSecondary,
    background = Mut2Background,
    onBackground = Mut2OnBackground,
    surface = Mut2Surface,
    onSurface = Mut2OnBackground,
    surfaceVariant = Mut2SurfaceVariant,
    onSurfaceVariant = Mut2OnSurfaceVariant,
    outline = Mut2Outline,
    error = Mut2Error,
)

@Composable
fun Mut2Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Mut2DarkColors,
        typography = Mut2Typography,
        content = content,
    )
}
