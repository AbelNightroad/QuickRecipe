package com.github.abelnightroad.ui.theme

import com.github.abelnightroad.data.settings.UserPreferences
import com.github.abelnightroad.theme.CatppuccinTheme
import com.github.abelnightroad.theme.NordTheme
import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeTest {

    @Test
    fun `light mode selects the light scheme`() {
        val scheme = resolveColorScheme(UserPreferences("Nord", isDarkMode = false))
        assertEquals(NordTheme.light, scheme)
    }

    @Test
    fun `dark mode selects the dark scheme`() {
        val scheme = resolveColorScheme(UserPreferences("Nord", isDarkMode = true))
        assertEquals(NordTheme.dark, scheme)
    }

    @Test
    fun `catppuccin theme is resolved by name`() {
        val scheme = resolveColorScheme(UserPreferences("Catppuccin", isDarkMode = false))
        assertEquals(CatppuccinTheme.light, scheme)
    }
}
