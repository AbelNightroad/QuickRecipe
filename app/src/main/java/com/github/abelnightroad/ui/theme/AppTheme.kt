package com.github.abelnightroad.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.github.abelnightroad.data.settings.UserPreferences
import com.github.abelnightroad.theme.Theme
import com.github.abelnightroad.theme.themeByName

fun resolveColorScheme(userPreferences: UserPreferences): ColorScheme {
    val theme: Theme = themeByName(userPreferences.themeName)
    return if (userPreferences.isDarkMode) theme.dark else theme.light
}

@Composable
fun AppTheme(
    userPreferences: UserPreferences,
    content: @Composable () -> Unit,
) {
    val colorScheme = remember(userPreferences) { resolveColorScheme(userPreferences) }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content,
    )
}
