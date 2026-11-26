package com.github.abelnightroad.ui

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenSaverTest {

    private val scope = object : SaverScope {
        override fun canBeSaved(value: Any): Boolean = true
    }

    private fun roundTrip(screen: Screen): Screen? =
        with(ScreenSaver) {
            val saved = scope.save(screen)
            restore(saved!!)
        }

    @Test
    fun `saves and restores main`() {
        assertEquals(Screen.Main, roundTrip(Screen.Main))
    }

    @Test
    fun `saves and restores discover`() {
        assertEquals(Screen.Discover, roundTrip(Screen.Discover))
    }

    @Test
    fun `saves and restores settings`() {
        assertEquals(Screen.Settings, roundTrip(Screen.Settings))
    }

    @Test
    fun `saves and restores recipe without id`() {
        assertEquals(Screen.Recipe(null), roundTrip(Screen.Recipe(null)))
    }

    @Test
    fun `saves and restores recipe with id`() {
        assertEquals(Screen.Recipe(42L), roundTrip(Screen.Recipe(42L)))
    }

    @Test
    fun `unknown value restores to main`() {
        assertEquals(Screen.Main, ScreenSaver.restore("bogus"))
    }
}
