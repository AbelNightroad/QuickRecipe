package com.github.abelnightroad.data.discover

import kotlinx.coroutines.test.runTest
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiscoverSourcesTest {

    @Test
    fun `recipe tin eats parses aria-label article cards`() {
        val html = """
            <html><body>
            <article aria-label="Mapo Tofu">
              <a class="entry-image-link" href="/mapo-tofu/">
                <img src="/wp-content/uploads/mapo.jpg"/>
              </a>
            </article>
            <article aria-label="">
              <a class="entry-image-link" href="/ignored/"><img src="/x.jpg"/></a>
            </article>
            </body></html>
        """.trimIndent()

        val items = RecipeTinEatsSource().parse(
            Jsoup.parse(html, "https://www.recipetineats.com/recipes/"),
        )

        assertEquals(1, items.size)
        assertEquals("Mapo Tofu", items[0].title)
        assertEquals("https://www.recipetineats.com/mapo-tofu/", items[0].sourceUrl)
        assertEquals("https://www.recipetineats.com/wp-content/uploads/mapo.jpg", items[0].imageUrl)
    }

    @Test
    fun `aaron and claire prefers the lazy background and falls back to img`() {
        val html = """
            <html><body>
            <article class="l-post">
              <a class="image-link" title="Kimchi Fried Rice" href="/kimchi-fried-rice/">
                <div data-bgsrc="/wp-content/uploads/kimchi.jpg"></div>
              </a>
            </article>
            <article class="l-post">
              <a class="image-link" title="Garlic Bread" href="/garlic-bread/">
                <img src="/wp-content/uploads/garlic.jpg"/>
              </a>
            </article>
            <article class="l-post">
              <a class="image-link" href="/no-title/"><img src="/y.jpg"/></a>
            </article>
            </body></html>
        """.trimIndent()

        val items = AaronAndClaireSource().parse(
            Jsoup.parse(html, "https://aaronandclaire.com/category/recipes/"),
        )

        assertEquals(2, items.size)
        assertEquals("Kimchi Fried Rice", items[0].title)
        assertEquals("https://aaronandclaire.com/kimchi-fried-rice/", items[0].sourceUrl)
        assertEquals("https://aaronandclaire.com/wp-content/uploads/kimchi.jpg", items[0].imageUrl)
        assertEquals("Garlic Bread", items[1].title)
        assertEquals("https://aaronandclaire.com/wp-content/uploads/garlic.jpg", items[1].imageUrl)
    }

    @Test
    fun `americas test kitchen takes the title from the image alt`() {
        val html = """
            <html><body>
            <a href="/recipes/one-pot-pasta">
              <img alt="One-Pot Pasta" src="https://www.americastestkitchen.com/img/pasta.jpg"/>
            </a>
            <a href="/recipes/no-image"><span>Not a recipe card</span></a>
            </body></html>
        """.trimIndent()

        val items = AmericasTestKitchenSource().parse(
            Jsoup.parse(html, "https://www.americastestkitchen.com/recipes/all"),
        )

        assertEquals(1, items.size)
        assertEquals("One-Pot Pasta", items[0].title)
        assertEquals("https://www.americastestkitchen.com/recipes/one-pot-pasta", items[0].sourceUrl)
        assertEquals("https://www.americastestkitchen.com/img/pasta.jpg", items[0].imageUrl)
    }

    @Test
    fun `serious eats parses document cards with either heading style`() {
        val html = """
            <html><body>
            <a class="mntl-document-card" href="https://www.seriouseats.com/crispy-potatoes-xyz">
              <span class="card__title-text">Crispy Potatoes</span>
              <img src="https://www.seriouseats.com/img/potatoes.jpg"/>
            </a>
            <a class="mntl-document-card" href="https://www.seriouseats.com/roast-chicken">
              <div data-doc-heading="Roast Chicken"></div>
            </a>
            </body></html>
        """.trimIndent()

        val items = SeriousEatsSource().parse(
            Jsoup.parse(html, "https://www.seriouseats.com/all-recipes-5117985"),
        )

        assertEquals(2, items.size)
        assertEquals("Crispy Potatoes", items[0].title)
        assertEquals("https://www.seriouseats.com/img/potatoes.jpg", items[0].imageUrl)
        assertEquals("Roast Chicken", items[1].title)
        assertEquals("https://www.seriouseats.com/roast-chicken", items[1].sourceUrl)
        assertNull(items[1].imageUrl)
    }

    @Test
    fun `fetch parses with the listing url as base and drops duplicate cards`() = runTest {
        var requestedUrl: String? = null
        val fetchHtml: suspend (String) -> String = { url ->
            requestedUrl = url
            "<html><body>cards</body></html>"
        }
        var parsedBaseUri: String? = null
        val source = object : HtmlListingSource("Fixture", "https://example.com/list/", fetchHtml) {
            override fun parse(doc: Document): List<DiscoveredRecipe> {
                parsedBaseUri = doc.baseUri()
                return listOf(
                    DiscoveredRecipe("A", null, "https://example.com/a"),
                    DiscoveredRecipe("A (duplicate)", null, "https://example.com/a"),
                    DiscoveredRecipe("B", null, "https://example.com/b"),
                )
            }
        }

        val items = source.fetch()

        assertEquals("https://example.com/list/", requestedUrl)
        assertEquals("https://example.com/list/", parsedBaseUri)
        assertEquals(
            listOf("https://example.com/a", "https://example.com/b"),
            items.map { it.sourceUrl },
        )
    }
}
