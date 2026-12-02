package com.github.abelnightroad.data.import

import kotlin.test.fail
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    fun `stores a canonical source url`() = runTest {
        val caption = """Simple bowl
Ingredients:
1 cup rice
Method:
1. Cook the rice"""
        val html = reelHtml("chef_lee", caption)
        val recipe = importer.parse(html, "https://www.instagram.com/reel/ABC123/?igsh=trash")

        assertEquals("https://www.instagram.com/reel/ABC123/", recipe.sourceUrl)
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
    fun `parses a real reel caption with description notes and keyword sections`() = runTest {
        val caption = """St. Paddy's Day Series Part 4: Irish Beer Cheese Gnocchi Soup Recipe👇:
If you aren't drinking Guinness for St. Patrick's Day then you aren't celebrating correctly.
Now, take some of that Guinness and make an incredible, delicious, cheesy soup out of it.
Believe it or not I had it made in 30 minutes!
Recipe:
Ingredients
• 6 slices bacon, chopped
• 1 tbsp butter
• 1 small yellow onion, diced
• 4 garlic cloves, minced
• 3 cups chicken broth
• 1 lb potato gnocchi
Instructions
1. In a large pot over medium heat, cook the chopped bacon until crisp. Remove and set aside.
2. Add the butter, then stir in the paprika and lemon juice. Add the onion and cook 3-4 minutes.
3. Ladle and top with extra bacon and serve with the butter-toasted rye dipper on the side.
There's no better way to celebrate the holiday!
Follow @Poggiolieats for more recipes that make YOU want to cook!
#stpaddysday #irish #soup #cheese #recipe"""
        val html = reelHtml("poggiolieats", caption)
        val recipe = importer.parse(html, "https://www.instagram.com/reel/DV9VnnCCeoh/")

        assertEquals("St. Paddy's Day Series Part 4: Irish Beer Cheese Gnocchi Soup Recipe👇", recipe.title)
        assertEquals(
            listOf(
                "If you aren't drinking Guinness for St. Patrick's Day then you aren't celebrating correctly.",
                "Now, take some of that Guinness and make an incredible, delicious, cheesy soup out of it.",
                "Believe it or not I had it made in 30 minutes!",
            ),
            recipe.notes.lines().map { it.trim() }.filter { it.isNotBlank() },
        )
        assertEquals(
            listOf(
                "• 6 slices bacon, chopped",
                "• 1 tbsp butter",
                "• 1 small yellow onion, diced",
                "• 4 garlic cloves, minced",
                "• 3 cups chicken broth",
                "• 1 lb potato gnocchi",
            ),
            recipe.ingredients,
        )
        assertEquals(4, recipe.steps.size)
        assertEquals("There's no better way to celebrate the holiday!", recipe.steps.last())
    }

    @Test
    fun `parses a sectioned reel caption instead of failing`() = runTest {
        val caption = """This is the recipe you probably know best from me, with over 3.2 million views on the original video.
Ingredients- SERVES 8 GREEDY PEOPLE
For the Meatballs:
470 g ground pork OR Veal @gingerpigltd
650 g ground beef
60g Panko Breadcrumbs
120 ml whole milk
30 ml heavy cream
1 large egg
6g Flaked Salt
1/2 White onion, grated
Oil to fry
Sauce & Pasta ✨
3 Carrots roughly chopped
60 g salted butter
35 g plain flour
800 ml beef stock
To Garnish:
Lingonberry jam or cranberry sauce
Chopped fresh parsley
Method 🧡
1) Add all the meatball ingredients together into a bowl and mush together until combined.
2) In a large pot fry the vegetables in the butter on a medium heat for 20 minutes.
3) Fry the meatballs in 3/4 batches on a low heat with a generous amount of vegetable oil.
4) Add the cooked meatballs to the sauce and cook for 4/5 minutes. Serve into bowls with parsley.
.
.
#swedishfood #swedishmeatballs #souprecipes"""
        val html = reelHtml("theculinarybee", caption)
        val recipe = importer.parse(html, "https://www.instagram.com/reel/DSzUZE2jZdz/")

        assertEquals(
            "This is the recipe you probably know best from me, with over 3.2 million views on the original video.",
            recipe.title,
        )
        assertEquals("", recipe.notes)
        assertEquals("For the Meatballs", recipe.ingredients.first())
        assertEquals(
            listOf(
                "470 g ground pork OR Veal @gingerpigltd",
                "650 g ground beef",
                "60g Panko Breadcrumbs",
                "120 ml whole milk",
                "30 ml heavy cream",
                "1 large egg",
                "6g Flaked Salt",
                "1/2 White onion, grated",
                "Oil to fry",
            ),
            recipe.ingredients.subList(1, 10),
        )
        assertTrue(recipe.ingredients.contains("Sauce & Pasta ✨"))
        assertTrue(recipe.ingredients.contains("To Garnish"))
        assertEquals(4, recipe.steps.size)
        assertTrue(recipe.steps.none { it.startsWith("#") })
    }

    @Test
    fun `parses a real reel caption with broth section and numbered steps`() = runTest {
        val caption = """Soup season episode 4 - mille feuille nabe 😌
Follow @thefoodinbox for more FOOD 🍜
We're back with another soup recipe for you to try at home!
This Japanese hotpot soup recipe looks impressive and is pretty healthy for you too 😎
Ingredients:
250g thin beef slices (I use defrosted hotpot rolls)
Half a wombok/napa/chinese cabbage, whole leaves kept intact
Sukiyaki broth:
1 cup dashi stock
1/3 cup soy sauce
1/3 cup mirin
1/3 cup sake
1.5 tbsp brown sugar
Method:
1. Layer the beef slices and cabbage leaves into a stack, making sure you have cabbage leaves on both the bottom and top of the stack.
2. Chop the stack into 3 or 4 strips, depending on how high you want them to sit up in the pot.
3. Tightly pack the strips into your pot, making sure they are tightly packed in.
4. Mix together all the sukiyaki broth ingredients and then pour over the cabbage/beef.
5. Cover the pot with a lid and simmer on low until the beef is cooked through and the cabbage is tender.
#soupseason #millefeuillenabe #souprecipe easy Japanese meals, mille feuille nabe, soup recipes"""
        val html = reelHtml("thefoodinbox", caption)
        val recipe = importer.parse(html, "https://www.instagram.com/reel/DbunpNgRofC/")

        assertEquals("Soup season episode 4 - mille feuille nabe 😌", recipe.title)
        assertEquals(
            listOf(
                "We're back with another soup recipe for you to try at home!",
                "This Japanese hotpot soup recipe looks impressive and is pretty healthy for you too 😎",
            ),
            recipe.notes.lines().map { it.trim() }.filter { it.isNotBlank() },
        )
        assertEquals(
            listOf(
                "250g thin beef slices (I use defrosted hotpot rolls)",
                "Half a wombok/napa/chinese cabbage, whole leaves kept intact",
                "Sukiyaki broth",
                "1 cup dashi stock",
                "1/3 cup soy sauce",
                "1/3 cup mirin",
                "1/3 cup sake",
                "1.5 tbsp brown sugar",
            ),
            recipe.ingredients,
        )
        assertEquals(5, recipe.steps.size)
        assertTrue(recipe.steps.none { it.startsWith("#") })
    }

    @Test
    fun `parses a real reel caption without a method header into prose steps`() = runTest {
        val caption = """ep 1: stuffed cabbage rolls🥬 follow @itsuofficial for more recipes💛
full recipe below👇
ingredients [makes 2 servings / 12 rolls]:
🍗 250g ground meat [we used chicken]
🧅 1/2 white onion [diced]
🥕 1 small carrot [diced]
🥬 1 large chinese cabbage
🫚 thumb of grated ginger
sauce mix:
🥄 3 tbsp soy sauce
🥄 2 tbsp mirin
🥄 4 tbsp itsu teriyaki sauce
🥄 1 tsp sesame oil
🥄 3 tbsp water
start by seperating the outer leaves of the cabbage and thoroughly washing them. blanch for 20 seconds in salted boiling water and immediately remove.
prepare the meat filling by sauteeing the diced core of the cabbage with onion, carrot, and ginger on medium heat. after 3 minutes add the ground meat and cook for 10 minutes.
pat the blanched cabbage leaves dry and add 1.5 tbsp of the meat mixture, rolling tightly and tucking the sides in like a burrito.
in a bit of sesame oil, fry the cabbage rolls then add the remaining sauce. baste until the teriyaki has thickened, and enjoy over rice🍚
#cabbagerolls #cabbage #foodhack #easyrecipe"""
        val html = reelHtml("itsuofficial", caption)
        val recipe = importer.parse(html, "https://www.instagram.com/reel/DVHIBxlDATS/")

        assertEquals("ep 1: stuffed cabbage rolls🥬 follow @itsuofficial for more recipes💛", recipe.title)
        assertEquals("full recipe below👇", recipe.notes)
        assertEquals("🍗 250g ground meat [we used chicken]", recipe.ingredients.first())
        assertTrue(recipe.ingredients.contains("sauce mix"))
        assertEquals(11, recipe.ingredients.size)
        assertEquals(4, recipe.steps.size)
        assertTrue(recipe.steps.none { it.startsWith("#") })
    }

    @Test
    fun `extracts the cover from og image`() = runTest {
        val html = """
            <html><head>
            <meta property="og:title" content="chef_lee on Instagram" />
            <meta property="og:description" content='chef_lee on Instagram: "Tofu stir fry
Tofu
Method:
Fry"' />
            <meta property="og:image" content="https://scontent.example.com/cover.jpg" />
            </head><body></body></html>
        """.trimIndent()

        val recipe = importer.parse(html, "https://www.instagram.com/reel/abc")

        assertEquals("https://scontent.example.com/cover.jpg", recipe.imageUrl)
    }

    @Test
    fun `extracts the embed cover frame`() {
        val html = """<html><body>
            <img class="EmbeddedMediaImage" alt="Instagram post shared by @chef"
                 src="https://scontent.example.com/frame.jpg?stp=dst-jpg_e15_tt6&amp;oe=6B14AB6E" />
            </body></html>"""

        assertEquals(
            "https://scontent.example.com/frame.jpg?stp=dst-jpg_e15_tt6&oe=6B14AB6E",
            extractEmbedCover(html),
        )
        assertEquals(null, extractEmbedCover("<html><body></body></html>"))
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
