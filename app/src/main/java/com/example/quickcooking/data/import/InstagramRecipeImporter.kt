package com.example.quickcooking.data.import

import com.example.quickcooking.domain.Cuisine
import com.example.quickcooking.domain.Recipe
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Extracts a recipe from an Instagram reel/share page.
 *
 * Reels are videos, so there is no structured ingredient/step markup. The parser
 * pulls the post caption (from `og:description` / embedded JSON) and splits it on a
 * recognizable "Ingredients / Method" delimiter. If the caption is missing or has no
 * such structure, it reports that no recipe was found.
 */
class InstagramRecipeImporter : RecipeImporter {

    override suspend fun parse(html: String, sourceUrl: String): Recipe {
        val doc = Jsoup.parse(html)
        val username = extractUsername(doc)
        val caption = extractCaption(doc)
            ?: throw ImportException("No recipe found in this Instagram reel.")

        val (ingredients, steps) = splitRecipe(caption)
            ?: throw ImportException("No recipe found in this Instagram reel.")

        val title = if (username != null) "$username's reel" else "Instagram reel"
        return Recipe(
            title = title,
            ingredients = ingredients,
            steps = steps,
            cuisine = Cuisine.OTHER,
            sourceUrl = sourceUrl,
        )
    }

    private fun extractUsername(doc: Document): String? =
        doc.selectFirst("meta[property=og:title]")
            ?.attr("content")
            ?.substringBefore(" on Instagram")
            ?.trim()
            ?.takeIf { it.isNotBlank() }

    private fun extractCaption(doc: Document): String? {
        val raw = doc.selectFirst("meta[property=og:description]")
            ?.attr("content")
            ?.trim()
            ?: return null
        val start = raw.indexOf('"')
        val caption = if (start >= 0) {
            val end = raw.lastIndexOf('"')
            if (end > start) raw.substring(start + 1, end) else raw.substring(start + 1)
        } else {
            raw
        }
        return caption.takeIf { it.isNotBlank() }
    }

    private fun splitRecipe(caption: String): Pair<List<String>, List<String>>? {
        val lines = caption.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        val divider = lines.indexOfFirst { it.matches(SECTION_DELIMITER) }
        if (divider < 0) return null
        val ingredients = lines.subList(0, divider)
        val steps = lines.subList(divider + 1, lines.size)
        if (ingredients.isEmpty() || steps.isEmpty()) return null
        return ingredients to steps
    }

    companion object {
        private val SECTION_DELIMITER =
            Regex("(?i)^(ingredients?|method|steps?|instructions?|recipe|directions?)\\s*[:\\-—]?$")
    }
}

fun isInstagramUrl(url: String): Boolean = runCatching {
    val host = java.net.URL(url).host.lowercase()
    host == "instagram.com" || host.endsWith(".instagram.com") ||
        host == "instagr.am" || host.endsWith(".instagr.am")
}.getOrDefault(false)
