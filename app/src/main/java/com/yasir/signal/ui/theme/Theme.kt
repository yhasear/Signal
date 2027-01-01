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
    val silver: Color,
    val emerald: Color,
    val amber: Color,
    val violet: Color,
    val isDark: Boolean
)

private val ObsidianPalette = SignalPalette(
    background = SignalColors.ObsidianBg,
    glassSurface = SignalColors.GlassSurface.copy(alpha = 0.78f),
    glassElevated = SignalColors.GlassSurfaceElevated.copy(alpha = 0.88f),
    border = SignalColors.HairlineBorder,
    specularTop = SignalColors.SpecularTopBorder,
    specularBottom = SignalColors.SpecularBottomBorder,
    textPrimary = SignalColors.TextPrimary,
    textSecondary = SignalColors.TextSecondary,
    textMuted = SignalColors.TextMuted,
    silver = SignalColors.Silver,
    emerald = SignalColors.Emerald,
    amber = SignalColors.Amber,
    violet = SignalColors.Violet,
    isDark = true
)

private val CleanLightPalette = SignalPalette(
    background = SignalColors.LightBg,
    glassSurface = SignalColors.LightGlassSurface.copy(alpha = 0.86f),
    glassElevated = SignalColors.LightGlassSurface,
    border = SignalColors.LightBorder,
    specularTop = Color.White,
    specularBottom = SignalColors.LightBorder,
    textPrimary = SignalColors.LightTextPrimary,
    textSecondary = SignalColors.LightTextSecondary,
    textMuted = SignalColors.LightTextMuted,
    silver = Color(0xFF1C1C1E),
    emerald = Color(0xFF248A3D),
    amber = Color(0xFFD97706),
    violet = Color(0xFF9333EA),
    isDark = false
)

val LocalSignalPalette = staticCompositionLocalOf { ObsidianPalette }

object SignalTheme {
    val colors: SignalPalette
        @Composable get() = LocalSignalPalette.current
}

private val DarkMaterialScheme = darkColorScheme(
    primary = SignalColors.Silver,
    onPrimary = SignalColors.ObsidianBg,
    background = SignalColors.ObsidianBg,
    onBackground = SignalColors.TextPrimary,
    surface = SignalColors.GlassSurface,
    onSurface = SignalColors.TextPrimary,
    surfaceVariant = SignalColors.GlassSurfaceElevated,
    onSurfaceVariant = SignalColors.TextSecondary,
    outline = SignalColors.HairlineBorder
)

private val LightMaterialScheme = lightColorScheme(
    primary = Color(0xFF1C1C1E),
    onPrimary = Color.White,
    background = SignalColors.LightBg,
    onBackground = SignalColors.LightTextPrimary,
    surface = SignalColors.LightGlassSurface,
    onSurface = SignalColors.LightTextPrimary,
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = SignalColors.LightTextSecondary,
    outline = SignalColors.LightBorder
)

@Composable
fun SignalTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) ObsidianPalette else CleanLightPalette
    val materialScheme = if (darkTheme) DarkMaterialScheme else LightMaterialScheme

    CompositionLocalProvider(LocalSignalPalette provides palette) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = SignalTypography,
            content = content
        )
    }
}
