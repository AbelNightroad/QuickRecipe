package com.github.abelnightroad.data.import

import com.github.abelnightroad.domain.Recipe
import com.github.abelnightroad.domain.toTitleCase
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Extracts a recipe from an Instagram reel/share page.
 *
 * Reels are videos, so there is no structured ingredient/step markup. The parser
 * pulls the post caption (preferring the embedded JSON, falling back to
 * `og:description`) and derives a title plus ingredient/step lists. Captions are
 * formatted very differently between accounts, so extraction is heuristic:
 *  - title = first caption line (trimmed of any leading emoji/decorations)
 *  - if the caption contains a section header (a line ending in ':' or a known
 *    heading such as "Filling", "For Cooking", "Toppings"), the block before the
 *    first header is ingredients and everything after is steps (pure header lines
 *    are dropped, but a header with trailing text keeps that text)
 *  - otherwise lines that look like ingredient lines (start with a quantity/measure
 *    or a digit) become ingredients, the rest become steps
 * If no usable content is found, it reports that no recipe was found.
 */
class InstagramRecipeImporter : RecipeImporter {

    override suspend fun parse(html: String, sourceUrl: String): Recipe = runCatching {
        val doc = Jsoup.parse(html)
        val username = extractUsername(doc)
        val caption = extractCaption(doc)
            ?: throw ImportException("No recipe found in this Instagram reel.")

        val (title, body) = splitTitle(caption)
        val (ingredients, steps) = splitRecipe(body)
            ?: throw ImportException("No recipe found in this Instagram reel.")

        val recipeTitle = if (title.isNotBlank()) title
            else if (username != null) "$username's reel" else "Instagram reel"
        val cuisine = extractCuisine(doc).toTitleCase()
        Recipe(
            title = recipeTitle,
            ingredients = ingredients,
            steps = steps,
            cuisine = cuisine,
            sourceUrl = sourceUrl,
        )
    }.getOrElse { e ->
        if (e is ImportException) throw e
        throw ImportException("Could not read this Instagram page (it may be login-walled or unavailable).")
    }

    private fun extractUsername(doc: Document): String? =
        doc.selectFirst("meta[property=og:title]")
            ?.attr("content")
            ?.substringBefore(" on Instagram")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: doc.select("script").firstNotNullOfOrNull { script ->
                JSON_USERNAME.find(script.data())?.groupValues?.get(1)?.takeIf { it.isNotBlank() }
            }

    private fun extractCaption(doc: Document): String? {
        doc.select("script").firstNotNullOfOrNull { script ->
            JSON_CAPTION.find(script.data())?.groupValues?.get(1)
                ?.unescapeJson()?.takeIf { it.isNotBlank() }
        }?.let { return it }

        val raw = doc.selectFirst("meta[property=og:description]")
            ?.attr("content")?.trim() ?: return null
        val start = raw.indexOf('"')
        val caption = if (start >= 0) {
            val end = raw.lastIndexOf('"')
            if (end > start) raw.substring(start + 1, end) else raw.substring(start + 1)
        } else {
            raw
        }
        return caption.takeIf { it.isNotBlank() }
    }

    private fun String.unescapeJson(): String =
        replace("\\n", "\n").replace("\\r", "\n").replace("\\t", " ")
            .replace("\\\"", "\"").replace("\\\\", "\\").trim()

    private fun splitTitle(caption: String): Pair<String, String> {
        val lines = caption.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return "" to ""
        val first = lines.first()
        return if (isHeader(first)) "" to caption else first to lines.drop(1).joinToString("\n")
    }

    private fun splitRecipe(body: String): Pair<List<String>, List<String>>? {
        val lines = body.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return null

        val headerIdxs = lines.mapIndexedNotNull { i, l -> if (isHeader(l)) i else null }
        if (headerIdxs.isEmpty()) {
            val (ing, stp) = lines.partition { isIngredientLine(it) }
            if (ing.isEmpty() || stp.isEmpty()) return null
            return ing to stp
        }
        val h0 = headerIdxs.first()
        val h1 = headerIdxs.getOrNull(1)
        val ingredients = if (h0 > 0) {
            lines.subList(0, h0)
        } else {
            lines.subList(h0 + 1, h1 ?: lines.size)
        }
        val steps = buildList {
            if (h0 > 0) {
                stripInlineHeader(lines[h0]).ifBlank { null }?.let { add(it) }
                for (i in (h0 + 1) until lines.size) addStepLine(lines[i])
            } else {
                val start = h1?.plus(1) ?: lines.size
                for (i in start until lines.size) addStepLine(lines[i])
            }
        }
        if (ingredients.isEmpty() || steps.isEmpty()) return null
        return ingredients to steps
    }

    private fun MutableList<String>.addStepLine(line: String) {
        if (isPureHeader(line)) return
        stripInlineHeader(line).ifBlank { null }?.let { add(it) }
    }

    private fun isHeader(line: String): Boolean =
        line.endsWith(':') || HEADER_KEYWORDS.any { kw ->
            line.equals(kw, ignoreCase = true) ||
                line.contains(Regex("(?i)\\b${Regex.escape(kw)}\\b")) ||
                line.matches(Regex("(?i)^${Regex.escape(kw)}\\b.*"))
        }

    private fun isPureHeader(line: String): Boolean =
        HEADER_KEYWORDS.any { kw -> line.matches(Regex("(?i)^${Regex.escape(kw)}(\\s*:)?$")) }

    private fun stripInlineHeader(line: String): String {
        for (kw in HEADER_KEYWORDS) {
            val m = Regex("(?i)^${Regex.escape(kw)}(\\s*:\\s*|\\s+)(.*)$").matchEntire(line)
            if (m != null) return m.groupValues[2].trim()
        }
        return line.removeSuffix(":").trim()
    }

    private fun extractCuisine(doc: Document): String {
        val text = doc.selectFirst("meta[property=og:description]")?.attr("content").orEmpty()
        val match = CUISINE_KEYWORDS.firstOrNull { kw ->
            text.contains(Regex("(?i)\\b$kw\\b"))
        }
        return match?.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() } ?: ""
    }

    private fun isIngredientLine(line: String): Boolean {
        if (MEASURE_UNITS.any { unit -> line.contains(Regex("(?i)\\b$unit\\b")) }) return true
        if (line.matches(Regex("^\\d+.*"))) return true
        if (line.contains(Regex("[,]"))) return true
        return false
    }

    companion object {
        private val JSON_CAPTION = Regex("\"caption\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        private val JSON_USERNAME = Regex("\"username\"\\s*:\\s*\"([^\"]+)\"")
        private val HEADER_KEYWORDS = listOf(
            "ingredients", "method", "steps", "instructions", "directions",
            "filling", "marinade", "for cooking", "for serving", "toppings", "topping",
        )
        private val MEASURE_UNITS = listOf(
            "cup", "tbsp", "tsp", "tablespoon", "teaspoon", "lb", "lbs", "oz", "g", "kg",
            "ml", "l", "pieces", "piece", "pack", "clove", "cloves", "pinch", "can", "cans",
            "slice", "slices", "bunch", "stalk", "stalks", "sprig", "dash", "quart", "pint",
        )
        private val CUISINE_KEYWORDS = listOf(
            "Chinese", "Thai", "Japanese", "Korean", "Italian", "Mexican", "Indian",
            "Vietnamese", "French", "Spanish", "Greek",
        )
    }
}

fun isInstagramUrl(url: String): Boolean = runCatching {
    val host = java.net.URL(url).host.lowercase()
    host == "instagram.com" || host.endsWith(".instagram.com") ||
        host == "instagr.am" || host.endsWith(".instagr.am")
}.getOrDefault(false)
