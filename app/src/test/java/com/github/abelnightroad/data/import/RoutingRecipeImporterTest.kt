package com.github.abelnightroad.data.import

import com.github.abelnightroad.domain.Recipe
import kotlin.test.fail
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class RoutingRecipeImporterTest {

    private val jsonLd = JsonLdRecipeImporter()
    private val instagram = InstagramRecipeImporter()
    private val router = RoutingRecipeImporter(
        default = jsonLd,
        routes = listOf({ url: String -> isInstagramUrl(url) } to instagram),
    )

    @Test
    fun `routes instagram urls to the instagram importer`() = runTest {
        val html = reelHtml("chef", "My Egg Recipe\nEggs\nMethod:\nFry")

        val recipe = router.parse(html, "https://www.instagram.com/reel/abc")
        assertEquals("My Egg Recipe", recipe.title)
        assertEquals(listOf("Eggs"), recipe.ingredients)
        assertEquals(listOf("Fry"), recipe.steps)
    }

    @Test
    fun `falls back to the default importer for non instagram urls`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Sushi","recipeIngredient":["Rice"],"recipeInstructions":["Roll"]}
            </script>
        """.trimIndent()

        val recipe = router.parse(html, "https://example.com/sushi")
        assertEquals("Sushi", recipe.title)
    }

    @Test
    fun `instagram url without a recipe reports an error`() = runTest {
        val html = """<html><body></body></html>"""
        try {
            router.parse(html, "https://www.instagram.com/reel/abc")
            fail("Expected ImportException")
        } catch (e: ImportException) {
            // expected
        }
    }

    private fun reelHtml(username: String, caption: String): String {
        val escaped = caption.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
        return """
            <html><head>
            <meta property="og:title" content="$username on Instagram" />
            <meta property="og:description" content="$username on Instagram: &quot;$caption&quot;" />
            <script type="application/ld+json">{"username":"$username","caption":"$escaped"}</script>
            </head><body></body></html>
        """.trimIndent()
    }
}
