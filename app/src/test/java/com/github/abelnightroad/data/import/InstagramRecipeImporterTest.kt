package com.github.abelnightroad.data.import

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
    fun `parses reel with section headers and measures`() = runTest {
        val caption = """Rice cooker Soy Miso Salmon 🍄
1 cup rice + 1 cup water
2 pieces of salmon
1 pack enoki mushrooms
Marinade: 1 1/2 Tbsp miso paste
1/2 Tbsp soy sauce
garnish with scallions"""
        val html = reelHtml("groovyfoodiess", caption)
        val recipe = importer.parse(html, "https://www.instagram.com/reel/DV9VnnCCeoh/")

        assertEquals("Rice cooker Soy Miso Salmon 🍄", recipe.title)
        assertEquals("https://www.instagram.com/reel/DV9VnnCCeoh/", recipe.sourceUrl)
        assertEquals(listOf("1 cup rice + 1 cup water", "2 pieces of salmon", "1 pack enoki mushrooms"), recipe.ingredients)
        assertEquals(listOf("1 1/2 Tbsp miso paste", "1/2 Tbsp soy sauce", "garnish with scallions"), recipe.steps)
    }

    @Test
    fun `parses dumpling reel with multiple section headers`() = runTest {
        val caption = """The viral no fold dumplings are 1000% worth trying!
Dumpling Filling
1 lb ground chicken
3 green onions (finely sliced)
1 tbsp fresh grated ginger
For Cooking
1 package wonton wrappers
1-2 tbsp avocado oil
Quick Chili Soy Drizzle
3 tbsp coconut aminos
Toppings
Green onions
Sesame seeds"""
        val html = reelHtml("lovelydelites", caption)
        val recipe = importer.parse(html, "https://www.instagram.com/reel/DXKeYCzj5cL/")

        assertEquals("The viral no fold dumplings are 1000% worth trying!", recipe.title)
        assertEquals(listOf("1 lb ground chicken", "3 green onions (finely sliced)", "1 tbsp fresh grated ginger"), recipe.ingredients)
        assertEquals(
            listOf(
                "1 package wonton wrappers",
                "1-2 tbsp avocado oil",
                "Quick Chili Soy Drizzle",
                "3 tbsp coconut aminos",
                "Green onions",
                "Sesame seeds",
            ),
            recipe.steps,
        )
    }

    @Test
    fun `parses groovyfoodiess reel two with packed ingredients`() = runTest {
        val caption = """Spicy Garlic Noodles 🍜
8 oz noodles
3 cloves garlic
2 tbsp chili oil
1 tbsp soy sauce
Method:
Boil noodles then toss with the sauce
Top with sesame seeds"""
        val html = reelHtml("groovyfoodiess", caption)
        val recipe = importer.parse(html, "https://www.instagram.com/reel/C1aL4sQvwQ-/")

        assertEquals("Spicy Garlic Noodles 🍜", recipe.title)
        assertEquals(listOf("8 oz noodles", "3 cloves garlic", "2 tbsp chili oil", "1 tbsp soy sauce"), recipe.ingredients)
        assertEquals(listOf("Boil noodles then toss with the sauce", "Top with sesame seeds"), recipe.steps)
    }

    @Test
    fun `falls back to og description when no json caption`() = runTest {
        val html = """
            <html><head>
            <meta property="og:title" content="chef_lee on Instagram" />
            <meta property="og:description" content='chef_lee on Instagram: "Weeknight tofu
            Tofu
            Chili
            Method:
            Heat oil
            Add tofu"' />
            </head><body></body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://www.instagram.com/reel/abc")

        assertEquals("Weeknight tofu", recipe.title)
        assertEquals(emptyList<String>(), recipe.cuisine)
        assertEquals(listOf("Tofu", "Chili"), recipe.ingredients)
        assertEquals(listOf("Heat oil", "Add tofu"), recipe.steps)
    }

    @Test
    fun `throws when the caption has no recipe structure`() = runTest {
        val html = reelHtml("chef_lee", "Just a nice dinner tonight 🍜")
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
