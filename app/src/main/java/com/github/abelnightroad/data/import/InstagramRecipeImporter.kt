package com.github.abelnightroad.data.import

import com.github.abelnightroad.domain.Recipe
import com.github.abelnightroad.domain.toCuisineList
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

/**
 * Extracts a recipe from an Instagram reel/share page.
 *
 * Reels are videos, so there is no structured ingredient/step markup. The parser
 * pulls the post caption (preferring the embedded JSON, falling back to
 * `og:description`) and derives a title plus ingredient/step lists. Captions are
 * formatted very differently between accounts, so extraction is heuristic:
 *  - title = first caption line, unless it is a known section header
 *  - headers are classified as ingredient sections ("Ingredients", "Filling", …),
 *    step sections ("Method", "Instructions", …) or generic labels (line ends `:`)
 *  - with a step header: the description (lines before the first header) becomes
 *    notes, ingredients run from the first header to the step header, steps follow it
 *  - with ingredient headers only: a description block becomes notes and the rest is
 *    split at the first step-like line; otherwise the legacy split applies
 *  - hashtag / "follow @" / punctuation-only lines are dropped from steps and notes
 * If no usable content is found, it reports that no recipe was found.
 */
class InstagramRecipeImporter : RecipeImporter {

    override suspend fun parse(html: String, sourceUrl: String): Recipe = runCatching {
        val doc = Jsoup.parse(html)
        val username = extractUsername(doc)
        val caption = extractCaption(doc)
            ?: throw ImportException("No recipe found in this Instagram reel.")

        val (title, body) = splitTitle(caption)
        val split = splitRecipe(body)
            ?: throw ImportException("No recipe found in this Instagram reel.")

        val recipeTitle = if (title.isNotBlank()) title
            else if (username != null) "$username's reel" else "Instagram reel"
        val cuisine = extractCuisine(doc).toCuisineList()
        Recipe(
            title = recipeTitle,
            ingredients = split.ingredients,
            steps = split.steps,
            cuisine = cuisine,
            notes = split.notes,
            imageUrl = extractCover(doc),
            sourceUrl = normalizeInstagramUrl(sourceUrl),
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

    private fun extractCover(doc: Document): String? =
        doc.selectFirst("meta[property=og:image]")
            ?.attr("content")?.trim()?.takeIf { it.isNotBlank() }

    private fun String.unescapeJson(): String =
        replace("\\n", "\n").replace("\\r", "\n").replace("\\t", " ")
            .replace("\\\"", "\"").replace("\\\\", "\\").trim()

    private fun splitTitle(caption: String): Pair<String, String> {
        val lines = caption.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return "" to ""
        val first = lines.first()
        val kind = headerKind(first)
        return if (kind == Hdr.STEP || kind == Hdr.ING) {
            "" to caption
        } else {
            first.removeSuffix(":").trim() to lines.drop(1).joinToString("\n")
        }
    }

    private fun splitRecipe(body: String): Split? {
        val lines = body.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return null

        val kinds = lines.map { headerKind(it) }
        val stepIdx = kinds.indexOf(Hdr.STEP)
        if (stepIdx >= 0) return splitAtStepHeader(lines, kinds, stepIdx)
        if (Hdr.ING in kinds) return splitAtIngredientHeader(lines)
        return legacySplit(lines)
    }

    /** Description before the first header → notes, ingredients up to the step header, steps after it. */
    private fun splitAtStepHeader(lines: List<String>, kinds: List<Hdr?>, stepIdx: Int): Split? {
        val firstHeader = kinds.indexOfFirst { it != null }
        val notes: List<String>
        val ingredients: List<String>
        if (firstHeader in 0 until stepIdx) {
            notes = junkFilter(lines.subList(0, firstHeader))
            ingredients = ingredientRegion(lines.subList(firstHeader + 1, stepIdx))
        } else {
            notes = emptyList()
            ingredients = ingredientRegion(lines.subList(0, stepIdx))
        }
        val steps = stepLines(lines.subList(stepIdx + 1, lines.size))
        if (ingredients.isEmpty() || steps.isEmpty()) return null
        return Split(ingredients, steps, notes.joinToString("\n"))
    }

    /** No step header: description block → notes, the rest splits at the first step-like line. */
    private fun splitAtIngredientHeader(lines: List<String>): Split? {
        val firstHeader = lines.indexOfFirst { headerKind(it) != null }
        val pre = lines.subList(0, firstHeader)
        if (pre.isEmpty() || pre.count { isIngredientLine(it) } * 2 >= pre.size) {
            return legacySplit(lines)
        }
        val rest = lines.subList(firstHeader, lines.size)
        val stepStart = rest.indexOfFirst { isStepLike(it) }
        if (stepStart <= 0) return legacySplit(lines)
        val ingredients = ingredientRegion(rest.subList(0, stepStart))
        val steps = stepLines(rest.subList(stepStart, rest.size))
        if (ingredients.isEmpty() || steps.isEmpty()) return legacySplit(lines)
        return Split(ingredients, steps, junkFilter(pre).joinToString("\n"))
    }

    /** The original heuristic, kept for captions without keyword section headers. */
    private fun legacySplit(lines: List<String>): Split? {
        val headerIdxs = lines.mapIndexedNotNull { i, l -> if (isHeader(l)) i else null }
        if (headerIdxs.isEmpty()) {
            val (ing, stp) = lines.partition { isIngredientLine(it) }
            val steps = stp.filterNot { isJunkLine(it) }
            if (ing.isEmpty() || steps.isEmpty()) return null
            return Split(ing, steps, "")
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
        return Split(ingredients, steps, "")
    }

    private fun MutableList<String>.addStepLine(line: String) {
        if (isJunkLine(line)) return
        if (isPureHeader(line)) return
        stripInlineHeader(line).ifBlank { null }?.let { add(it) }
    }

    private fun stepLines(lines: List<String>): List<String> = buildList { lines.forEach { addStepLine(it) } }

    private fun junkFilter(lines: List<String>): List<String> = lines.filterNot { isJunkLine(it) }

    private fun isJunkLine(line: String): Boolean =
        line.startsWith("#") ||
            FOLLOW_MENTION.containsMatchIn(line) ||
            line.none { it.isLetterOrDigit() }

    /** Keyword-header lines are dropped; generic section labels stay with their colon stripped. */
    private fun ingredientRegion(lines: List<String>): List<String> =
        lines.filterNot { startsWithKeywordHeader(it) }
            .map { it.removeSuffix(":").trim() }
            .filter { it.isNotBlank() }

    private fun startsWithKeywordHeader(line: String): Boolean =
        HEADER_KEYWORDS.any { kw -> line.matches(Regex("(?i)^${Regex.escape(kw)}\\b.*")) }

    private fun isStepLike(line: String): Boolean =
        NUMBERED_STEP.matches(line) || (line.length >= STEP_PROSE_MIN_LENGTH && line.endsWith("."))

    private fun headerKind(line: String): Hdr? = when {
        startsWithKeyword(line, STEP_KEYWORDS) -> Hdr.STEP
        startsWithKeyword(line, ING_KEYWORDS) -> Hdr.ING
        line.length <= SECTION_TITLE_MAX && containsWord(line, STEP_KEYWORDS) -> Hdr.STEP
        line.length <= SECTION_TITLE_MAX && containsWord(line, ING_KEYWORDS) -> Hdr.ING
        line.endsWith(':') -> Hdr.GENERIC
        else -> null
    }

    private fun startsWithKeyword(line: String, keywords: List<String>): Boolean =
        keywords.any { kw -> line.matches(Regex("(?i)^${Regex.escape(kw)}\\b.*")) }

    private fun containsWord(line: String, keywords: List<String>): Boolean =
        keywords.any { kw -> line.contains(Regex("(?i)\\b${Regex.escape(kw)}\\b")) }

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
        val matches = CUISINE_KEYWORDS.filter { kw ->
            text.contains(Regex("(?i)\\b$kw\\b"))
        }
        return matches.joinToString(", ")
    }

    private fun isIngredientLine(line: String): Boolean {
        if (MEASURE_UNITS.any { unit -> line.contains(Regex("(?i)\\b$unit\\b")) }) return true
        if (line.matches(Regex("^\\d+.*"))) return true
        if (line.contains(Regex("[,]"))) return true
        return false
    }

    private enum class Hdr { ING, STEP, GENERIC }

    private data class Split(val ingredients: List<String>, val steps: List<String>, val notes: String)

    companion object {
        private val JSON_CAPTION = Regex("\"caption\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        private val JSON_USERNAME = Regex("\"username\"\\s*:\\s*\"([^\"]+)\"")
        private val STEP_KEYWORDS = listOf("method", "steps", "instructions", "directions")
        private val ING_KEYWORDS = listOf(
            "ingredients", "filling", "marinade", "for cooking", "for serving", "toppings", "topping",
        )
        private val HEADER_KEYWORDS = STEP_KEYWORDS + ING_KEYWORDS
        private val NUMBERED_STEP = Regex("^\\d+[.)]\\s*.*")
        private val FOLLOW_MENTION = Regex("(?i)^follow\\s+@")
        private const val SECTION_TITLE_MAX = 40
        private const val STEP_PROSE_MIN_LENGTH = 50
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

private val IG_POST_KINDS = setOf("reel", "p", "tv")

/**
 * Canonicalizes an Instagram post link to `https://www.instagram.com/{reel|p|tv}/{id}/`,
 * dropping tracking query/fragment params and host variants (`http`, `m.`, `instagr.am`).
 * Any other URL (or an unparseable one) is returned trimmed and unchanged.
 */
fun normalizeInstagramUrl(url: String): String {
    val trimmed = url.trim()
    val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return trimmed
    val scheme = uri.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") return trimmed
    val host = uri.host?.lowercase() ?: return trimmed
    val isInstagram = host == "instagram.com" || host.endsWith(".instagram.com") ||
        host == "instagr.am" || host.endsWith(".instagr.am")
    if (!isInstagram) return trimmed
    val segments = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
    if (segments.size < 2) return trimmed
    val kind = segments[0].lowercase()
    if (kind !in IG_POST_KINDS) return trimmed
    return "https://www.instagram.com/$kind/${segments[1]}/"
}

/** Best-effort extraction of the video cover frame from an Instagram embed page. */
fun extractEmbedCover(html: String): String? = runCatching {
    Jsoup.parse(html).selectFirst("img.EmbeddedMediaImage")
        ?.attr("src")?.trim()?.takeIf { it.isNotBlank() }
}.getOrNull()
