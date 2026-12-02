package com.github.abelnightroad.data.db

import com.github.abelnightroad.domain.Recipe
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

class RecipeMappersTest {

    @Test
    fun `round-trips multi-line ingredient and step without corruption`() {
        val recipe = Recipe(
            id = 1,
            title = "Test",
            ingredients = listOf("Line one\nLine two", "Plain"),
            steps = listOf("Step\nwith newline"),
            cuisine = listOf("Chinese"),
            notes = "n",
            sourceUrl = null,
            imageUrl = null,
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
        )

        val entity = recipe.toEntity()
        val restored = entity.toDomain()

        assertEquals(recipe.ingredients, restored.ingredients)
        assertEquals(recipe.steps, restored.steps)
    }

    @Test
    fun `instagram source url is canonicalized on read`() {
        val recipe = Recipe(
            title = "T",
            ingredients = listOf("a"),
            steps = listOf("b"),
            sourceUrl = "https://www.instagram.com/reel/ABC/?igsh=trash",
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
        )

        assertEquals("https://www.instagram.com/reel/ABC/", recipe.toEntity().toDomain().sourceUrl)
    }

    @Test
    fun `non-instagram source url passes through unchanged`() {
        val recipe = Recipe(
            title = "T",
            ingredients = listOf("a"),
            steps = listOf("b"),
            sourceUrl = "https://example.com/recipe?x=1",
            createdAt = Instant.now(),
            updatedAt = Instant.now(),
        )

        assertEquals("https://example.com/recipe?x=1", recipe.toEntity().toDomain().sourceUrl)
        assertEquals(null, recipe.copy(sourceUrl = null).toEntity().toDomain().sourceUrl)
    }
}
