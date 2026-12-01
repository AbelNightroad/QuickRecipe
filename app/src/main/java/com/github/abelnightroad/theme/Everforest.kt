package com.github.abelnightroad.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Everforest dark and light palettes.
private val evDarkBg = Color(0xFF2D353B)
private val evDarkSurface = Color(0xFF343F44)
private val evDarkFg = Color(0xFFD3C6AA)
private val evDarkDim = Color(0xFF859289)
private val evDarkRed = Color(0xFFE67E80)
private val evDarkBlue = Color(0xFF7FBBB3)
private val evDarkMagenta = Color(0xFFD699B6)
private val evDarkAqua = Color(0xFF83C092)

private val evLightBg = Color(0xFFFDF6E3)
private val evLightSurface = Color(0xFFF4F0D9)
private val evLightFg = Color(0xFF5C6A72)
private val evLightDim = Color(0xFF939F91)
private val evLightRed = Color(0xFFF85552)
private val evLightGreen = Color(0xFF35A77C)
private val evLightBlue = Color(0xFF3A94C5)
private val evLightMagenta = Color(0xFFDF69BA)

object EverforestTheme : Theme {
    override val name: String = "Everforest"

    override val light = lightColorScheme(
        primary = evLightBlue,
        onPrimary = evLightBg,
        primaryContainer = evLightSurface,
        onPrimaryContainer = evLightFg,
        secondary = evLightGreen,
        onSecondary = evLightBg,
        secondaryContainer = evLightSurface,
        onSecondaryContainer = evLightFg,
        tertiary = evLightMagenta,
        onTertiary = evLightBg,
        background = evLightBg,
        onBackground = evLightFg,
        surface = evLightSurface,
        onSurface = evLightFg,
        surfaceVariant = evLightSurface,
        onSurfaceVariant = evLightDim,
        error = evLightRed,
        onError = evLightBg,
        outline = evLightDim,
    )

    override val dark = darkColorScheme(
        primary = evDarkBlue,
        onPrimary = evDarkBg,
        primaryContainer = evDarkSurface,
        onPrimaryContainer = evDarkFg,
        secondary = evDarkAqua,
        onSecondary = evDarkBg,
        secondaryContainer = evDarkSurface,
        onSecondaryContainer = evDarkFg,
        tertiary = evDarkMagenta,
        onTertiary = evDarkBg,
        background = evDarkBg,
        onBackground = evDarkFg,
        surface = evDarkSurface,
        onSurface = evDarkFg,
        surfaceVariant = evDarkSurface,
        onSurfaceVariant = evDarkDim,
        error = evDarkRed,
        onError = evDarkBg,
        outline = evDarkDim,
    )
}
