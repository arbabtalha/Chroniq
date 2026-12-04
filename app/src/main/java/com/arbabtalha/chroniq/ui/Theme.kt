package com.arbabtalha.chroniq.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ChroniqTokens {
    val Background = Color(0xFF0C0E10)
    val Surface = Color(0xFF15181C)
    val SurfaceElevated = Color(0xFF1E2228)
    val Border = Color(0xFF2A2F37)
    val TextPrimary = Color(0xFFF4F5F7)
    val TextSecondary = Color(0xFF9BA3AE)
    val Accent = Color(0xFFF59E0B)
    val AccentDark = Color(0xFF1A1407)
    val Success = Color(0xFF22C55E)
    val Danger = Color(0xFFEF4444)
}

private val ChroniqColorScheme = darkColorScheme(
    primary = ChroniqTokens.Accent,
    onPrimary = Color(0xFF111315),
    background = ChroniqTokens.Background,
    onBackground = ChroniqTokens.TextPrimary,
    surface = ChroniqTokens.Surface,
    onSurface = ChroniqTokens.TextPrimary,
    surfaceVariant = ChroniqTokens.SurfaceElevated,
    onSurfaceVariant = ChroniqTokens.TextSecondary,
    outline = ChroniqTokens.Border,
    error = ChroniqTokens.Danger
)

@Composable
fun ChroniqTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ChroniqColorScheme,
        content = content
    )
}
