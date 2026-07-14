package com.example.quickcooking.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Catppuccin Latte (light) and Mocha (dark) palettes.
private val ctpLatteBase = Color(0xFFEFF1F5)
private val ctpLatteText = Color(0xFF4C4F69)
private val ctpLatteSurface0 = Color(0xFFCCD0DA)
private val ctpLatteBlue = Color(0xFF1E66F5)
private val ctpLatteLavender = Color(0xFF7287FD)
private val ctpLatteRed = Color(0xFFD20F39)
private val ctpLatteSubtext1 = Color(0xFF5C5F77)

private val ctpMochaBase = Color(0xFF1E1E2E)
private val ctpMochaMantle = Color(0xFF181825)
private val ctpMochaText = Color(0xFFCDABEB)
private val ctpMochaSurface0 = Color(0xFF313244)
private val ctpMochaBlue = Color(0xFF89B4FA)
private val ctpMochaRed = Color(0xFFF38BA8)
private val ctpMochaSubtext1 = Color(0xFFBAC2DE)

object CatppuccinTheme : Theme {
    override val name: String = "Catppuccin"

    override val light = lightColorScheme(
        primary = ctpLatteBlue,
        onPrimary = ctpLatteBase,
        primaryContainer = ctpLatteSurface0,
        onPrimaryContainer = ctpLatteText,
        secondary = ctpLatteLavender,
        onSecondary = ctpLatteBase,
        secondaryContainer = ctpLatteSurface0,
        onSecondaryContainer = ctpLatteText,
        tertiary = Color(0xFF8839EF),
        onTertiary = ctpLatteBase,
        background = ctpLatteBase,
        onBackground = ctpLatteText,
        surface = ctpLatteBase,
        onSurface = ctpLatteText,
        surfaceVariant = ctpLatteSurface0,
        onSurfaceVariant = ctpLatteSubtext1,
        error = ctpLatteRed,
        onError = ctpLatteBase,
        outline = ctpLatteSubtext1,
    )

    override val dark = darkColorScheme(
        primary = ctpMochaBlue,
        onPrimary = ctpMochaBase,
        primaryContainer = ctpMochaSurface0,
        onPrimaryContainer = ctpMochaText,
        secondary = Color(0xFFB4BEFE),
        onSecondary = ctpMochaBase,
        secondaryContainer = ctpMochaSurface0,
        onSecondaryContainer = ctpMochaText,
        tertiary = Color(0xFFF5C2E7),
        onTertiary = ctpMochaBase,
        background = ctpMochaBase,
        onBackground = ctpMochaText,
        surface = ctpMochaMantle,
        onSurface = ctpMochaText,
        surfaceVariant = ctpMochaSurface0,
        onSurfaceVariant = ctpMochaSubtext1,
        error = ctpMochaRed,
        onError = ctpMochaBase,
        outline = ctpMochaSubtext1,
    )
}
