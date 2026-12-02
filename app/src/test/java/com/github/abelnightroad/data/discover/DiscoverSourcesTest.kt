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
    fun `pinch of yum parses article cards with h2 link and wp image`() {
        val html = """
            <html><body>
            <article class="md:grid grid-cols-3 post-230166 post type-post">
              <div class="col-span-1">
                <a class="block" href="https://pinchofyum.com/crispy-chicken-caesar-stacks/">
                  <img class="object-cover wp-post-image" src="https://pinchofyum.com/tachyon/caesar.jpg?resize=800%2C800"/>
                </a>
              </div>
              <div class="col-start-2">
                <h2><a href="https://pinchofyum.com/crispy-chicken-caesar-stacks/">Crispy Chicken Caesar Stacks</a></h2>
              </div>
            </article>
            <article class="post type-post"><div>No heading here</div></article>
            </body></html>
        """.trimIndent()

        val items = PinchOfYumSource().parse(
            Jsoup.parse(html, "https://pinchofyum.com/blog"),
        )

        assertEquals(1, items.size)
        assertEquals("Crispy Chicken Caesar Stacks", items[0].title)
        assertEquals("https://pinchofyum.com/crispy-chicken-caesar-stacks/", items[0].sourceUrl)
        assertEquals(
            "https://pinchofyum.com/tachyon/caesar.jpg?resize=800%2C800",
            items[0].imageUrl,
        )
    }

    @Test
    fun `feedfeed maps api json entries to cards`() = runTest {
        val json = """
            {"current_page":1,"data":[
              {"title":"Gingerbread Tiramisu Cake",
               "image":{"url":"https://data.thefeedfeed.com/static/x.jpg"},
               "urls":{"main":"bakedwithlovebyivy/gingerbread-tiramisu-cake","edit":"x/edit"}},
              {"title":"No slug","image":null,"urls":null},
              {"title":"Gingerbread Tiramisu Cake",
               "image":{"url":"https://data.thefeedfeed.com/static/x.jpg"},
               "urls":{"main":"bakedwithlovebyivy/gingerbread-tiramisu-cake"}}
            ]}
        """.trimIndent()

        val items = TheFeedFeedSource { json }.fetch()

        assertEquals(1, items.size)
        assertEquals("Gingerbread Tiramisu Cake", items[0].title)
        assertEquals(
            "https://thefeedfeed.com/bakedwithlovebyivy/gingerbread-tiramisu-cake",
            items[0].sourceUrl,
        )
        assertEquals("https://data.thefeedfeed.com/static/x.jpg", items[0].imageUrl)
    }

    @Test
    fun `feedfeed without a data array yields nothing`() = runTest {
        val items = TheFeedFeedSource { """{"current_page":1}""" }.fetch()

        assertEquals(0, items.size)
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
