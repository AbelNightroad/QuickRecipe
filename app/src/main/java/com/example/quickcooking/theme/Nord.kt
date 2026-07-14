package com.example.quickcooking.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

private val nordSnowStorm = Color(0xFFECEFF4)
private val nordPolarNight = Color(0xFF2E3440)
private val nordSurfaceDark = Color(0xFF3B4252)
private val nordFrostDeep = Color(0xFF5E81AC)
private val nordFrostLight = Color(0xFF88C0D0)
private val nordFrostMid = Color(0xFF81A1C1)
private val nordAuroraRed = Color(0xFFBF616A)
private val nordAuroraYellow = Color(0xFFEBCB8B)

object NordTheme : Theme {
    override val name: String = "Nord"

    override val light = lightColorScheme(
        primary = nordFrostDeep,
        onPrimary = nordSnowStorm,
        primaryContainer = Color(0xFFD8DEE9),
        onPrimaryContainer = nordPolarNight,
        secondary = nordFrostMid,
        onSecondary = nordSnowStorm,
        secondaryContainer = Color(0xFFE5E9F0),
        onSecondaryContainer = nordPolarNight,
        tertiary = Color(0xFFB48EAD),
        onTertiary = nordSnowStorm,
        background = nordSnowStorm,
        onBackground = nordPolarNight,
        surface = nordSnowStorm,
        onSurface = nordPolarNight,
        surfaceVariant = Color(0xFFD8DEE9),
        onSurfaceVariant = Color(0xFF434C5E),
        error = nordAuroraRed,
        onError = nordSnowStorm,
        outline = Color(0xFF4C566A),
    )

    override val dark = darkColorScheme(
        primary = nordFrostLight,
        onPrimary = nordPolarNight,
        primaryContainer = Color(0xFF4C566A),
        onPrimaryContainer = nordSnowStorm,
        secondary = nordFrostMid,
        onSecondary = nordPolarNight,
        secondaryContainer = Color(0xFF434C5E),
        onSecondaryContainer = nordSnowStorm,
        tertiary = Color(0xFFB48EAD),
        onTertiary = nordPolarNight,
        background = nordPolarNight,
        onBackground = nordSnowStorm,
        surface = nordSurfaceDark,
        onSurface = nordSnowStorm,
        surfaceVariant = Color(0xFF434C5E),
        onSurfaceVariant = Color(0xFFD8DEE9),
        error = nordAuroraRed,
        onError = nordPolarNight,
        outline = Color(0xFF4C566A),
    )
}
