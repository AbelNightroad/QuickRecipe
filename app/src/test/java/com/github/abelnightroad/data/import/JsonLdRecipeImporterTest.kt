package com.github.abelnightroad.data.import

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
        assertEquals(listOf("Chinese"), recipe.cuisine)
        assertEquals(listOf("Tofu", "Chili"), recipe.ingredients)
        assertEquals(listOf("Heat oil", "Add tofu"), recipe.steps)
        assertEquals("https://example.com/mapo", recipe.sourceUrl)
    }

    @Test
    fun `collects multiple cuisines into a list`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Asian Fusion Bowl","recipeCuisine":["Chinese","Japanese"],"recipeIngredient":["Rice"],"recipeInstructions":["Mix"]}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/bowl")

        assertEquals(listOf("Chinese", "Japanese"), recipe.cuisine)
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
        assertEquals(listOf("Japanese"), recipe.cuisine)
    }

    @Test
    fun `float32 fraction artifacts become common fractions`() {
        assertEquals("2/3 cup milk", normalizeIngredientFractions("0.66666668653488 cup milk"))
        assertEquals("1 2/3 cups flour", normalizeIngredientFractions("1.66666662473679 cups flour"))
        assertEquals("Stir in 1/3 tsp salt", normalizeIngredientFractions("Stir in 0.33333334326744 tsp salt"))
    }

    @Test
    fun `near-integer artifacts collapse to the integer`() {
        assertEquals("2 cups", normalizeIngredientFractions("2.00000019 cups"))
    }

    @Test
    fun `genuine decimals and plain numbers pass through`() {
        assertEquals("1.5 cups water", normalizeIngredientFractions("1.5 cups water"))
        assertEquals("1.25 tsp vanilla", normalizeIngredientFractions("1.25 tsp vanilla"))
        assertEquals("1.50000 cups water", normalizeIngredientFractions("1.50000 cups water"))
        assertEquals("2 cups flour", normalizeIngredientFractions("2 cups flour"))
        assertEquals("a pinch of salt", normalizeIngredientFractions("a pinch of salt"))
    }

    @Test
    fun `import repairs float32 ingredients in the recipe`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Batter",
             "recipeIngredient":["0.66666668653488 cup milk","1.5 cups flour"],
             "recipeInstructions":["Mix"]}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/batter")

        assertEquals(listOf("2/3 cup milk", "1.5 cups flour"), recipe.ingredients)
    }

    @Test
    fun `accepts the plain ingredients property used by the feedfeed`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Hot Chocolate",
             "ingredients":["1 1/2 cups whole milk","1/2 cup heavy cream"],
             "recipeInstructions":[{"@type":"HowToStep","text":"Heat it."}]}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://thefeedfeed.com/u/hot-chocolate")

        assertEquals(listOf("1 1/2 cups whole milk", "1/2 cup heavy cream"), recipe.ingredients)
        assertEquals(listOf("Heat it."), recipe.steps)
    }

    @Test
    fun `reads recipeNotes from json ld`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Curry","recipeIngredient":["Rice"],"recipeInstructions":["Cook"],
             "recipeNotes":"Serve with naan &amp; raita."}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/curry")

        assertEquals("Serve with naan & raita.", recipe.notes)
    }

    @Test
    fun `falls back to a notes heading in the article body`() = runTest {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Jaggery Chicken","recipeIngredient":["Chicken"],"recipeInstructions":["Roast"]}
            </script>
            </head><body>
            <h2><span> Notes </span></h2>
            <p>Make it with jaggery for a deeper flavor.</p>
            <p>Leftovers keep for two days.</p>
            <h2>Storage</h2>
            <p>Not a note.</p>
            </body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/se")

        assertEquals(
            "Make it with jaggery for a deeper flavor.\nLeftovers keep for two days.",
            recipe.notes,
        )
    }

    @Test
    fun `falls back to a tips heading when there is no notes section`() = runTest {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Roast Chicken","recipeIngredient":["Chicken"],"recipeInstructions":["Roast"]}
            </script>
            </head><body>
            <h3>Tips</h3>
            <p>Rest the bird for ten minutes before carving.</p>
            <h3>Storage</h3>
            <p>Not a tip.</p>
            </body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/tips")

        assertEquals("Rest the bird for ten minutes before carving.", recipe.notes)
    }

    @Test
    fun `notes section wins when both notes and tips headings exist`() = runTest {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Stew","recipeIngredient":["Beef"],"recipeInstructions":["Simmer"]}
            </script>
            </head><body>
            <h2>Notes</h2>
            <p>The real note.</p>
            <h2>Tips</h2>
            <p>The tip text.</p>
            </body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/both")

        assertEquals("The real note.", recipe.notes)
    }

    @Test
    fun `recipeNotes wins over a tips heading`() = runTest {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Cake","recipeIngredient":["Flour"],"recipeInstructions":["Bake"],
             "recipeNotes":"From the JSON-LD."}
            </script>
            </head><body>
            <h2>Tips</h2>
            <p>From the body.</p>
            </body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/priority")

        assertEquals("From the JSON-LD.", recipe.notes)
    }

    @Test
    fun `notes default to empty when absent`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Plain","recipeIngredient":["Rice"],"recipeInstructions":["Cook"]}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/plain")

        assertEquals("", recipe.notes)
        assertEquals("", recipe.yields)
        assertEquals("", recipe.prepTime)
        assertEquals("", recipe.cookTime)
    }

    @Test
    fun `parses yield and iso durations`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Curry","recipeIngredient":["Rice"],"recipeInstructions":["Cook"],
             "recipeYield":"6 servings","prepTime":"PT15M","cookTime":"PT1H30M"}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/curry")

        assertEquals("6 servings", recipe.yields)
        assertEquals("15 min", recipe.prepTime)
        assertEquals("1 h 30 min", recipe.cookTime)
    }

    @Test
    fun `parses array yield and passes unformatted times through`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Curry","recipeIngredient":["Rice"],"recipeInstructions":["Cook"],
             "recipeYield":["4","6 servings"],"prepTime":"about 30 minutes","cookTime":"PT45M"}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/curry")

        assertEquals("4, 6 servings", recipe.yields)
        assertEquals("about 30 minutes", recipe.prepTime)
        assertEquals("45 min", recipe.cookTime)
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

    @Test
    fun `parses aaronandclaire recipe with HowToSection steps`() = runTest {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Chinese Lo Mein","recipeCuisine":"Chinese",
             "recipeIngredient":["300g beef","2 baby bok choy","1/2 onion"],
             "recipeInstructions":[
               {"@type":"HowToSection","name":"Marinate Beef",
                "itemListElement":[
                  {"@type":"HowToStep","text":"Cut the beef into bite-sized pieces."},
                  {"@type":"HowToStep","text":"Mix with soy sauce and cornstarch."}]},
               {"@type":"HowToSection","name":"Stir Fry",
                "itemListElement":[
                  {"@type":"HowToStep","text":"Heat oil in a wok."},
                  {"@type":"HowToStep","text":"Add noodles and toss."}]}
             ]}
            </script>
            </head><body></body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://aaronandclaire.com/easy-lo-mein-recipe/")

        assertEquals("Chinese Lo Mein", recipe.title)
        assertEquals(listOf("Chinese"), recipe.cuisine)
        assertEquals(
            listOf(
                "Cut the beef into bite-sized pieces.",
                "Mix with soy sauce and cornstarch.",
                "Heat oil in a wok.",
                "Add noodles and toss.",
            ),
            recipe.steps,
        )
        assertEquals("https://aaronandclaire.com/easy-lo-mein-recipe/", recipe.sourceUrl)
    }

    @Test
    fun `parses seriouseats recipe`() = runTest {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Fried Bee Hoon (Singapore Noodles)",
             "recipeCuisine":"Chinese",
             "recipeIngredient":["8 oz rice vermicelli","1/2 cup soy sauce","4 shallots"],
             "recipeInstructions":[
               {"@type":"HowToStep","text":"Soak the vermicelli in warm water."},
               {"@type":"HowToStep","text":"Stir-fry shallots until fragrant."},
               {"@type":"HowToStep","text":"Add noodles and sauce; toss to combine."}]}
            </script>
            </head><body></body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://www.seriouseats.com/fried-bee-hoon-singapore-noodles-recipe")

        assertEquals("Fried Bee Hoon (Singapore Noodles)", recipe.title)
        assertEquals(3, recipe.steps.size)
        assertEquals("Stir-fry shallots until fragrant.", recipe.steps[1])
    }

    @Test
    fun `decodes HTML entities left in JSON-LD values`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Nigella&#8217;s &quot;Fudge&quot; Cake",
             "recipeIngredient":["Tom &amp; Jerry beans","Flour &#43; sugar"],
             "recipeInstructions":[{"@type":"HowToStep","text":"Whisk &amp; fold gently."}]}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/cake")

        assertEquals("Nigella’s \"Fudge\" Cake", recipe.title)
        assertEquals(listOf("Tom & Jerry beans", "Flour + sugar"), recipe.ingredients)
        assertEquals(listOf("Whisk & fold gently."), recipe.steps)
    }

    @Test
    fun `removes the stray comma after an open parenthesis in ingredients`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Kale Pesto Pasta",
             "recipeIngredient":["4 cups kale leaves (, torn by hand, about 4 stems)",
                                 "1 garlic clove (, minced using garlic press)",
                                 "Parmesan (, for serving)"],
             "recipeInstructions":["Blitz everything."]}
            </script>
        """.trimIndent()

        val recipe = importer.parse(html, "https://example.com/pesto")

        assertEquals(
            listOf(
                "4 cups kale leaves ( torn by hand, about 4 stems)",
                "1 garlic clove ( minced using garlic press)",
                "Parmesan ( for serving)",
            ),
            recipe.ingredients,
        )
    }

    @Test
    fun `parses allrecipes recipe`() = runTest {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Japanese Potato Salad",
             "recipeCuisine":["Japanese"],
             "recipeIngredient":["1 egg","1 pound Yukon Gold potatoes","1 tablespoon rice vinegar"],
             "recipeInstructions":[
               {"@type":"HowToStep","text":"Boil potatoes until tender."},
               {"@type":"HowToStep","text":"Mix with dressing and chill."}]}
            </script>
            </head><body></body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://www.allrecipes.com/japanese-potato-salad-recipe-11949566")

        assertEquals("Japanese Potato Salad", recipe.title)
        assertEquals(listOf("Japanese"), recipe.cuisine)
        assertEquals(
            listOf("Boil potatoes until tender.", "Mix with dressing and chill."),
            recipe.steps,
        )
    }
}
