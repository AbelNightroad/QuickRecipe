package com.github.abelnightroad.data.import

import com.github.abelnightroad.domain.Cuisine
import kotlin.test.fail
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class InstagramRecipeImporterTest {

    private val importer = InstagramRecipeImporter()

    @Test
    fun `routes instagram hosts`() {
        assertEquals(true, isInstagramUrl("https://www.instagram.com/reel/abc"))
        assertEquals(true, isInstagramUrl("https://instagram.com/p/abc"))
        assertEquals(true, isInstagramUrl("https://instagr.am/reel/abc"))
        assertEquals(false, isInstagramUrl("https://example.com/recipe"))
    }

    @Test
    fun `parses a caption split into ingredients and method`() = runTest {
        val html = """
            <html><head>
            <meta property="og:title" content="chef_lee on Instagram" />
            <meta property="og:description" content='chef_lee on Instagram: "Tofu
            Chili
            Method:
            Heat oil
            Add tofu"' />
            </head><body></body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://www.instagram.com/reel/abc")

        assertEquals("chef_lee's reel", recipe.title)
        assertEquals(Cuisine.OTHER, recipe.cuisine)
        assertEquals(listOf("Tofu", "Chili"), recipe.ingredients)
        assertEquals(listOf("Heat oil", "Add tofu"), recipe.steps)
        assertEquals("https://www.instagram.com/reel/abc", recipe.sourceUrl)
    }

    @Test
    fun `splits ingredients and steps when divider is mid-line`() = runTest {
        val html = """
            <html><head>
            <meta property="og:title" content="chef_lee on Instagram" />
            <meta property="og:description" content='chef_lee on Instagram: "Tofu
            Chili
            Method: Heat oil then add tofu"' />
            </head><body></body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://www.instagram.com/reel/abc")

        assertEquals(listOf("Tofu", "Chili"), recipe.ingredients)
        assertEquals(listOf("Heat oil then add tofu"), recipe.steps)
    }

    @Test
    fun `throws when the caption has no recipe structure`() = runTest {
        val html = """
            <html><head>
            <meta property="og:description" content='chef_lee on Instagram: "Just a nice dinner tonight 🍜"' />
            </head><body></body></html>
        """.trimIndent()
        try {
            importer.parse(html, "https://www.instagram.com/reel/abc")
            fail("Expected ImportException")
        } catch (e: ImportException) {
            // expected
        }
    }

    @Test
    fun `throws when no caption is present`() = runTest {
        val html = """<html><head>
            <meta property="og:title" content="chef_lee on Instagram" />
            </head><body></body></html>""".trimIndent()
        try {
            importer.parse(html, "https://www.instagram.com/reel/abc")
            fail("Expected ImportException")
        } catch (e: ImportException) {
            // expected
        }
    }
}
