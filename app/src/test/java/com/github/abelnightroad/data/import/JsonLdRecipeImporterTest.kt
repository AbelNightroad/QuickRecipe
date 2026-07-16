package com.github.abelnightroad.data.import

import com.github.abelnightroad.domain.Cuisine
import kotlin.test.fail
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class JsonLdRecipeImporterTest {

    private val importer = JsonLdRecipeImporter()

    @Test
    fun `parses a basic schema org Recipe`() = runTest {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {
              "@context": "https://schema.org",
              "@type": "Recipe",
              "name": "Mapo Tofu",
              "recipeCuisine": "Chinese",
              "recipeIngredient": ["Tofu", "Chili"],
              "recipeInstructions": ["Heat oil", "Add tofu"]
            }
            </script>
            </head><body></body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/mapo")

        assertEquals("Mapo Tofu", recipe.title)
        assertEquals(Cuisine.CHINESE, recipe.cuisine)
        assertEquals(listOf("Tofu", "Chili"), recipe.ingredients)
        assertEquals(listOf("Heat oil", "Add tofu"), recipe.steps)
        assertEquals("https://example.com/mapo", recipe.sourceUrl)
    }

    @Test
    fun `parses instructions given as objects with text`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Pad Thai","recipeIngredient":["Rice noodles"],
             "recipeInstructions":[{"@type":"HowToStep","text":"Soak noodles"},{"text":"Stir fry"}]}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/pad")
        assertEquals(listOf("Soak noodles", "Stir fry"), recipe.steps)
    }

    @Test
    fun `parses recipes nested inside an @graph`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@graph":[{"@type":"WebPage"},{"@type":"Recipe","name":"Sushi","recipeCuisine":"Japanese","recipeIngredient":["Rice"],"recipeInstructions":["Roll"]}]}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/sushi")
        assertEquals("Sushi", recipe.title)
        assertEquals(Cuisine.JAPANESE, recipe.cuisine)
    }

    @Test
    fun `throws when no recipe JSON-LD is present`() = runTest {
        val html = "<html><body><p>No recipe here</p></body></html>"
        try {
            importer.parse(html, "https://example.com/x")
            fail("Expected ImportException")
        } catch (e: ImportException) {
            // expected
        }
    }

    @Test
    fun `throws when recipe has no name`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","recipeIngredient":["X"],"recipeInstructions":["Y"]}
            </script>
        """.trimIndent()
        try {
            importer.parse(html, "https://example.com/x")
            fail("Expected ImportException")
        } catch (e: ImportException) {
            // expected
        }
    }
}
