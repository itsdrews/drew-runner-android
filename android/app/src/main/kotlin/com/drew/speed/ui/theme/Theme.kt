package com.drew.speed.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

val Neon = Color(0xFFD0FF00)
private val Background = Color(0xFF0D0D0D)
private val Surface = Color(0xFF171717)
private val SurfaceHigh = Color(0xFF242424)
private val OnSurface = Color(0xFFF2F2F2)

// Contraste AA no fundo escuro: #B3B3B3 sobre #171717 ≈ 8,6:1; #FF8A80 sobre #0D0D0D ≈ 8:1.
private val OnSurfaceMuted = Color(0xFFB3B3B3)
private val ErrorRed = Color(0xFFFF8A80)

private val DarkColors = darkColorScheme(
    primary = Neon,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF2E3800),
    onPrimaryContainer = Neon,
    secondary = Neon,
    onSecondary = Color.Black,
    background = Background,
    onBackground = OnSurface,
    surface = Surface,
    onSurface = OnSurface,
    surfaceVariant = SurfaceHigh,
    onSurfaceVariant = OnSurfaceMuted,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = SurfaceHigh,
    outline = Color(0xFF5C5C5C),
    error = ErrorRed,
    onError = Color.Black
)

private val DefaultTypography = Typography()
private val AppTypography = DefaultTypography.copy(
    headlineLarge = DefaultTypography.headlineLarge.copy(fontWeight = FontWeight.Black),
    headlineMedium = DefaultTypography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
    titleLarge = DefaultTypography.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = DefaultTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
)

/** Identidade "Drew ⚡Speed": sempre escura, com destaque neon. */
@Composable
fun DrewSpeedTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, typography = AppTypography, content = content)
}
