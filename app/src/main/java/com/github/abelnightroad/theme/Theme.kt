package com.github.abelnightroad.theme

import androidx.compose.material3.ColorScheme

/**
 * A theme supplies a Material3 [ColorScheme] for both light and dark modes.
 * Adding a theme means implementing this interface in its own file.
 */
sealed interface Theme {
    val name: String
    val light: ColorScheme
    val dark: ColorScheme
}

val availableThemes: List<Theme> = listOf(NordTheme, CatppuccinTheme, EverforestTheme)

fun themeByName(name: String): Theme =
    availableThemes.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NordTheme
