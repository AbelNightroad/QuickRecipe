package com.github.abelnightroad.data.backup

import com.github.abelnightroad.domain.Recipe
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
                cuisine = listOf("Chinese"),
                notes = "Use aged doubanjiang.",
                sourceUrl = "https://example.com/mapo",
            ),
        )

        val text = BackupSerializer.serialize(recipes)
        val restored = BackupSerializer.deserialize(text)

        assertEquals(1, restored.size)
        assertEquals("Mapo Tofu", restored.first().title)
        assertEquals(listOf("Chinese"), restored.first().cuisine)
        assertEquals("Use aged doubanjiang.", restored.first().notes)
        assertEquals(listOf("Tofu", "Chili"), restored.first().ingredients)
        assertEquals(listOf("Cook"), restored.first().steps)
        assertEquals("https://example.com/mapo", restored.first().sourceUrl)
    }

    @Test
    fun `free text cuisine is preserved on round trip`() {
        val json = """{"version":1,"recipes":[{"title":"X","ingredients":["a"],"steps":["s"],"cuisine":"French","notes":"","sourceUrl":null}]}"""
        val restored = BackupSerializer.deserialize(json)
        assertEquals(listOf("French"), restored.first().cuisine)
    }
}
