package com.github.abelnightroad.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeTest {

    private fun validRecipe() = Recipe(
        title = "Mapo Tofu",
        ingredients = listOf("Tofu", "Chili"),
        steps = listOf("Cook"),
        cuisine = listOf("Chinese"),
    )

    @Test
    fun `validate succeeds for a well formed recipe`() {
        assertTrue(validRecipe().validate().isSuccess)
    }

    @Test
    fun `validate rejects blank title`() {
        val result = validRecipe().copy(title = "   ").validate()
        assertFalse(result.isSuccess)
        assertEquals("Recipe title must not be blank.", result.exceptionOrNull()?.message)
    }

    @Test
    fun `validate rejects empty ingredients`() {
        val result = validRecipe().copy(ingredients = emptyList()).validate()
        assertFalse(result.isSuccess)
    }

    @Test
    fun `validate rejects blank ingredient`() {
        val result = validRecipe().copy(ingredients = listOf("Tofu", "")).validate()
        assertFalse(result.isSuccess)
    }

    @Test
    fun `validate rejects blank step`() {
        val result = validRecipe().copy(steps = listOf("")).validate()
        assertFalse(result.isSuccess)
    }

    @Test
    fun `toShareText emits only title and source`() {
        val text = validRecipe().copy(sourceUrl = "https://example.com/mapo").toShareText()
        assertEquals("Mapo Tofu\nSource: https://example.com/mapo", text)
    }

    @Test
    fun `toShareText omits the source line when blank`() {
        assertEquals("Mapo Tofu", validRecipe().toShareText())
        assertEquals("Mapo Tofu", validRecipe().copy(sourceUrl = "  ").toShareText())
    }
}
