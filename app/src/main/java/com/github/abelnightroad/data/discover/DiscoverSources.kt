package com.github.abelnightroad.data.discover

import com.github.abelnightroad.data.net.fetchHtml as httpFetchHtml
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

data class DiscoveredRecipe(
    val title: String,
    val imageUrl: String?,
    val sourceUrl: String,
)

interface DiscoverSource {
    val name: String
    suspend fun fetch(): List<DiscoveredRecipe>
}

/**
 * Fetches a listing page and parses its cards; subclasses encode the site's
 * markup. Parsing is isolated per source — one broken site never blanks the page.
 */
abstract class HtmlListingSource(
    override val name: String,
    private val url: String,
    private val fetchHtml: suspend (String) -> String = { u -> httpFetchHtml(u) },
) : DiscoverSource {

    final override suspend fun fetch(): List<DiscoveredRecipe> =
        parse(Jsoup.parse(fetchHtml(url), url)).distinctBy { it.sourceUrl }

    abstract fun parse(doc: Document): List<DiscoveredRecipe>
}

class RecipeTinEatsSource : HtmlListingSource(
    "Recipe Tin Eats",
    "https://www.recipetineats.com/recipes/",
) {
    override fun parse(doc: Document): List<DiscoveredRecipe> =
        doc.select("article[aria-label]").mapNotNull { article ->
            val title = article.attr("aria-label").trim()
            val href = article.select("a.entry-image-link[href]").first()?.absUrl("href")
            if (title.isBlank() || href.isNullOrBlank()) return@mapNotNull null
            DiscoveredRecipe(
                title = title,
                imageUrl = article.select("img").first()?.absUrl("src")?.takeIf { it.isNotBlank() },
                sourceUrl = href,
            )
        }
}

class AaronAndClaireSource : HtmlListingSource(
    "Aaron and Claire",
    "https://aaronandclaire.com/category/recipes/",
) {
    override fun parse(doc: Document): List<DiscoveredRecipe> =
        doc.select("article.l-post").mapNotNull { article ->
            val link = article.select("a.image-link[href]").first() ?: return@mapNotNull null
            val title = link.attr("title").trim()
            val href = link.absUrl("href")
            if (title.isBlank() || href.isBlank()) return@mapNotNull null
            val image = article.select("[data-bgsrc]").first()?.absUrl("data-bgsrc")
                ?: article.select("img[src]").first()?.absUrl("src")
            DiscoveredRecipe(
                title = title,
                imageUrl = image?.takeIf { it.isNotBlank() },
                sourceUrl = href,
            )
        }
}

class AmericasTestKitchenSource : HtmlListingSource(
    "America's Test Kitchen",
    "https://www.americastestkitchen.com/recipes/all?s=everest_search_popularity_desc",
) {
    override fun parse(doc: Document): List<DiscoveredRecipe> =
        doc.select("a[href^=\"/recipes/\"]").mapNotNull { link ->
            val img = link.select("img").first() ?: return@mapNotNull null
            val title = img.attr("alt").trim()
            val href = link.absUrl("href")
            if (title.isBlank() || href.isBlank()) return@mapNotNull null
            DiscoveredRecipe(
                title = title,
                imageUrl = img.absUrl("src").takeIf { it.isNotBlank() },
                sourceUrl = href,
            )
        }
}

class SeriousEatsSource : HtmlListingSource(
    "Serious Eats",
    "https://www.seriouseats.com/all-recipes-5117985",
) {
    override fun parse(doc: Document): List<DiscoveredRecipe> =
        doc.select("a.mntl-document-card[href]").mapNotNull { card ->
            val title = card.select("span.card__title-text").first()?.text()?.trim()
                ?: card.select("[data-doc-heading]").first()?.attr("data-doc-heading")?.trim()
            val href = card.absUrl("href")
            if (title.isNullOrBlank() || href.isBlank()) return@mapNotNull null
            DiscoveredRecipe(
                title = title,
                imageUrl = card.select("img[src]").first()?.absUrl("src")?.takeIf { it.isNotBlank() },
                sourceUrl = href,
            )
        }
}

class PinchOfYumSource : HtmlListingSource(
    "Pinch of Yum",
    "https://pinchofyum.com/blog",
) {
    override fun parse(doc: Document): List<DiscoveredRecipe> =
        doc.select("article.post").mapNotNull { article ->
            val link = article.select("h2 a[href]").first() ?: return@mapNotNull null
            val title = link.text().trim()
            val href = link.absUrl("href")
            if (title.isBlank() || href.isBlank()) return@mapNotNull null
            DiscoveredRecipe(
                title = title,
                imageUrl = article.select("img.wp-post-image, img[src]").first()
                    ?.absUrl("src")?.takeIf { it.isNotBlank() },
                sourceUrl = href,
            )
        }
}

/**
 * The top-recipes grid is rendered client-side from the site's own JSON API,
 * so the listing HTML carries no cards — the API is the source of truth.
 */
class TheFeedFeedSource(
    private val fetchText: suspend (String) -> String = { url -> httpFetchHtml(url) },
) : DiscoverSource {
    override val name: String = "The Feed Feed"

    override suspend fun fetch(): List<DiscoveredRecipe> {
        val root = Json.parseToJsonElement(fetchText(API_URL)).jsonObject
        val data = root["data"] as? JsonArray ?: return emptyList()
        return data.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            val title = item.string("title") ?: return@mapNotNull null
            val slug = (item["urls"] as? JsonObject)?.let { it.string("main") }
                ?: return@mapNotNull null
            DiscoveredRecipe(
                title = title,
                imageUrl = (item["image"] as? JsonObject)?.string("url"),
                sourceUrl = "https://thefeedfeed.com/$slug",
            )
        }.distinctBy { it.sourceUrl }
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

    companion object {
        internal const val API_URL = "https://api.thefeedfeed.com/api/pages/recipe-feeds/posts"
    }
}
