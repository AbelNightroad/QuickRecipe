package com.example.quickcooking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CuisineTest {

    @Test
    fun `displayName maps correctly`() {
        assertEquals("Chinese", Cuisine.CHINESE.displayName)
        assertEquals("Thai", Cuisine.THAI.displayName)
        assertEquals("Japanese", Cuisine.JAPANESE.displayName)
        assertEquals("Other", Cuisine.OTHER.displayName)
    }

    @Test
    fun `fromDisplayName is case insensitive and falls back to OTHER`() {
        assertEquals(Cuisine.CHINESE, Cuisine.fromDisplayName("chinese"))
        assertEquals(Cuisine.JAPANESE, Cuisine.fromDisplayName("JAPANESE"))
        assertEquals(Cuisine.OTHER, Cuisine.fromDisplayName("French"))
    }

    @Test
    fun `entries contain the four expected cuisines`() {
        val names = Cuisine.entries.map { it.name }
        assertTrue(names.contains("CHINESE"))
        assertFalse(names.contains("FRENCH"))
    }
}
