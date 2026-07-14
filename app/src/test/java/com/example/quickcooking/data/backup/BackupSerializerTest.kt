package com.example.quickcooking.data.backup

import com.example.quickcooking.domain.Cuisine
import com.example.quickcooking.domain.Recipe
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupSerializerTest {

    @Test
    fun `serialized json round trips through deserialize`() {
        val recipes = listOf(
            Recipe(
                title = "Mapo Tofu",
                ingredients = listOf("Tofu", "Chili"),
                steps = listOf("Cook"),
                cuisine = Cuisine.CHINESE,
                sourceUrl = "https://example.com/mapo",
            ),
        )

        val text = BackupSerializer.serialize(recipes)
        val restored = BackupSerializer.deserialize(text)

        assertEquals(1, restored.size)
        assertEquals("Mapo Tofu", restored.first().title)
        assertEquals(Cuisine.CHINESE, restored.first().cuisine)
        assertEquals(listOf("Tofu", "Chili"), restored.first().ingredients)
        assertEquals(listOf("Cook"), restored.first().steps)
        assertEquals("https://example.com/mapo", restored.first().sourceUrl)
    }

    @Test
    fun `unknown cuisine falls back to Other`() {
        val json = """{"version":1,"recipes":[{"title":"X","ingredients":["a"],"steps":["s"],"cuisine":"French","sourceUrl":null}]}"""
        val restored = BackupSerializer.deserialize(json)
        assertEquals(Cuisine.OTHER, restored.first().cuisine)
    }
}
