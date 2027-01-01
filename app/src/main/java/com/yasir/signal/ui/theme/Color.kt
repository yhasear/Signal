package com.yasir.signal.ui.theme

import androidx.compose.ui.graphics.Color

object SignalColors {
    // True-Black OLED Dark Palette
    val ObsidianBg = Color(0xFF050507)
    val GlassSurface = Color(0xFF111114)
    val GlassSurfaceElevated = Color(0xFF18181D)
    val HairlineBorder = Color(0xFFFFFFFF).copy(alpha = 0.09f)
    val SpecularTopBorder = Color(0xFFFFFFFF).copy(alpha = 0.18f)
    val SpecularBottomBorder = Color(0xFFFFFFFF).copy(alpha = 0.03f)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFA1A1AA)
    val TextMuted = Color(0xFF63636B)

    // Crisp Pure-White Light Palette
    val LightBg = Color(0xFFF6F6F8)
    val LightGlassSurface = Color(0xFFFFFFFF)
    val LightGlassElevated = Color(0xFFFFFFFF)
    val LightBorder = Color(0xFF000000).copy(alpha = 0.08f)
    val LightSpecularTop = Color(0xFFFFFFFF)
    val LightSpecularBottom = Color(0xFF000000).copy(alpha = 0.06f)

    val LightTextPrimary = Color(0xFF09090B)
    val LightTextSecondary = Color(0xFF52525B)
    val LightTextMuted = Color(0xFF8E8E93)

    // Pure Monochrome Accents (Zero Green)
    val PureWhite = Color(0xFFFFFFFF)
    val PureBlack = Color(0xFF09090B)
    val Platinum = Color(0xFFE4E4E7)
    val Graphite = Color(0xFF27272A)
}
