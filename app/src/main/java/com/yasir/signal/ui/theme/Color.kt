package com.yasir.signal.ui.theme

import androidx.compose.ui.graphics.Color

object SignalColors {
    // Obsidian Dark Palette (Primary Experience)
    val ObsidianBg = Color(0xFF0A0A0C)
    val GlassSurface = Color(0xFF141418)
    val GlassSurfaceElevated = Color(0xFF1C1C22)
    val HairlineBorder = Color(0xFFFFFFFF).copy(alpha = 0.08f)
    val SpecularTopBorder = Color(0xFFFFFFFF).copy(alpha = 0.16f)
    val SpecularBottomBorder = Color(0xFFFFFFFF).copy(alpha = 0.03f)

    // Typography
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFF8E8E93)
    val TextMuted = Color(0xFF5C5C62)

    // Clean Adaptive Light Palette (Optional Light Mode support)
    val LightBg = Color(0xFFF5F5F7)
    val LightGlassSurface = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFF000000).copy(alpha = 0.07f)
    val LightTextPrimary = Color(0xFF111114)
    val LightTextSecondary = Color(0xFF636366)
    val LightTextMuted = Color(0xFF8E8E93)

    // Semantic Accents
    val Silver = Color(0xFFE5E5EA)
    val Emerald = Color(0xFF30D158)
    val Amber = Color(0xFFFF9F0A)
    val Violet = Color(0xFFBF5AF2)
}
