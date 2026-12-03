package com.wordmargin.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFFFF8F78)
val Ink = Color(0xFFECE6DA)
val Muted = Color(0xFF9C968C)
val Ground = Color(0xFF141416)
val Card = Color(0xFF1D1E22)

private val Scheme = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF2A0E08),
    background = Ground,
    onBackground = Ink,
    surface = Card,
    onSurface = Ink,
    surfaceVariant = Color(0xFF26272C),
    onSurfaceVariant = Muted,
    secondaryContainer = Color(0xFF3A2320),
    onSecondaryContainer = Accent,
)

@Composable
fun WordMarginTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
