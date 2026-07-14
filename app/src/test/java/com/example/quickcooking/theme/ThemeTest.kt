package com.example.quickcooking.theme

import androidx.compose.material3.ColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {

    @Test
    fun `available themes lists Nord and Catppuccin`() {
        val names = availableThemes.map { it.name }
        assertTrue(names.contains("Nord"))
        assertTrue(names.contains("Catppuccin"))
        assertEquals(2, availableThemes.size)
    }

    @Test
    fun `themeByName resolves case insensitively and defaults to Nord`() {
        assertEquals(NordTheme, themeByName("nord"))
        assertEquals(CatppuccinTheme, themeByName("Catppuccin"))
        assertEquals(NordTheme, themeByName("DoesNotExist"))
    }

    @Test
    fun `both themes expose non-null light and dark schemes`() {
        for (theme in availableThemes) {
            assertNotNull(theme.light.primary)
            assertNotNull(theme.dark.primary)
            assertNotNull(theme.light.background)
            assertNotNull(theme.dark.background)
        }
    }

    @Test
    fun `Nord and Catppuccin light schemes differ`() {
        assertNotEquals(NordTheme.light.primary, CatppuccinTheme.light.primary)
        assertNotEquals(NordTheme.light.background, CatppuccinTheme.light.background)
    }

    @Test
    fun `each theme light and dark schemes differ`() {
        assertLightDarkDiffer(NordTheme)
        assertLightDarkDiffer(CatppuccinTheme)
    }

    private fun assertLightDarkDiffer(theme: Theme) {
        val light: ColorScheme = theme.light
        val dark: ColorScheme = theme.dark
        assertNotEquals(light.background, dark.background)
        assertNotEquals(light.onBackground, dark.onBackground)
    }
}
