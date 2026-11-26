package com.github.abelnightroad.ui

import androidx.compose.runtime.saveable.Saver

internal sealed interface Screen {
    data object Main : Screen
    data object Discover : Screen
    data object Settings : Screen
    data class Recipe(val recipeId: Long? = null) : Screen
}

internal val ScreenSaver = Saver<Screen, String>(
    save = { screen ->
        when (screen) {
            Screen.Main -> "main"
            Screen.Discover -> "discover"
            Screen.Settings -> "settings"
            is Screen.Recipe -> "recipe:${screen.recipeId ?: 0}"
        }
    },
    restore = { value ->
        when {
            value == "discover" -> Screen.Discover
            value == "settings" -> Screen.Settings
            value.startsWith("recipe:") -> {
                val id = value.removePrefix("recipe:").toLongOrNull() ?: 0L
                Screen.Recipe(recipeId = id.takeIf { it != 0L })
            }
            else -> Screen.Main
        }
    },
)
