package com.yasir.signal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class SignalPalette(
    val background: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val border: Color,
    val specularTop: Color,
    val specularBottom: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,        // Pure White in Dark, Pure Black in Light
    val onAccent: Color,      // Pure Black in Dark, Pure White in Light
    val subtleFill: Color,    // Soft monochrome fill for chips/tracks
    val isDark: Boolean
)

private val ObsidianPalette = SignalPalette(
    background = SignalColors.ObsidianBg,
    glassSurface = SignalColors.GlassSurface.copy(alpha = 0.82f),
    glassElevated = SignalColors.GlassSurfaceElevated.copy(alpha = 0.92f),
    border = SignalColors.HairlineBorder,
    specularTop = SignalColors.SpecularTopBorder,
    specularBottom = SignalColors.SpecularBottomBorder,
    textPrimary = SignalColors.TextPrimary,
    textSecondary = SignalColors.TextSecondary,
    textMuted = SignalColors.TextMuted,
    accent = SignalColors.PureWhite,
    onAccent = SignalColors.PureBlack,
    subtleFill = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    isDark = true
)

private val LightCardBorder = Color(0x2E0F172A) // Crisp ~18% slate border on pure white

private val PureWhitePalette = SignalPalette(
    background = SignalColors.LightBg,
    glassSurface = Color(0xFFFFFFFF),
    glassElevated = Color(0xFFF6F7F9),
    border = LightCardBorder,
    specularTop = LightCardBorder,
    specularBottom = Color(0x240F172A),
    textPrimary = SignalColors.LightTextPrimary,
    textSecondary = SignalColors.LightTextSecondary,
    textMuted = SignalColors.LightTextMuted,
    accent = SignalColors.PureBlack,
    onAccent = SignalColors.PureWhite,
    subtleFill = Color(0xFF000000).copy(alpha = 0.06f),
    isDark = false
)

val LocalSignalPalette = staticCompositionLocalOf { ObsidianPalette }

object SignalTheme {
    val colors: SignalPalette
        @Composable get() = LocalSignalPalette.current
}

private val DarkMaterialScheme = darkColorScheme(
    primary = SignalColors.PureWhite,
    onPrimary = SignalColors.PureBlack,
    background = SignalColors.ObsidianBg,
    onBackground = SignalColors.TextPrimary,
    surface = SignalColors.GlassSurface,
    onSurface = SignalColors.TextPrimary,
    surfaceVariant = SignalColors.GlassSurfaceElevated,
    onSurfaceVariant = SignalColors.TextSecondary,
    outline = SignalColors.HairlineBorder
)

private val LightMaterialScheme = lightColorScheme(
    primary = SignalColors.PureBlack,
    onPrimary = SignalColors.PureWhite,
    background = SignalColors.LightBg,
    onBackground = SignalColors.LightTextPrimary,
    surface = Color(0xFFFFFFFF),
    onSurface = SignalColors.LightTextPrimary,
    surfaceVariant = Color(0xFFF6F7F9),
    onSurfaceVariant = SignalColors.LightTextSecondary,
    outline = LightCardBorder
)

@Composable
fun SignalTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) ObsidianPalette else PureWhitePalette
    val materialScheme = if (darkTheme) DarkMaterialScheme else LightMaterialScheme

    CompositionLocalProvider(LocalSignalPalette provides palette) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = SignalTypography,
            content = content
        )
    }
}
