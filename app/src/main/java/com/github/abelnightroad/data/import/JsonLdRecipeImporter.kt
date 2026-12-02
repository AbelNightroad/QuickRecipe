package com.github.abelnightroad.data.import

import com.github.abelnightroad.domain.Recipe
import com.github.abelnightroad.domain.toTitleCase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.abs
import kotlin.math.roundToInt
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser

class JsonLdRecipeImporter : RecipeImporter {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override suspend fun parse(html: String, sourceUrl: String): Recipe {
        val doc = Jsoup.parse(html)
        val scripts = doc.select("script[type=application/ld+json]")
        for (script in scripts) {
            val recipe = runCatching { extractRecipe(script.data(), sourceUrl, doc) }
                .getOrNull()
            if (recipe != null) return recipe
        }
        throw ImportException("No schema.org Recipe JSON-LD found in the provided HTML.")
    }

    private fun extractRecipe(raw: String, sourceUrl: String, doc: Document): Recipe? {
        val element = json.parseToJsonElement(raw)
        val recipeJson = findRecipe(element) ?: return null
        return mapRecipe(recipeJson, sourceUrl, doc)
    }

    private fun findRecipe(element: JsonElement): JsonObject? = when (element) {
        is JsonObject -> findRecipeInObject(element)
        is JsonArray -> element.firstNotNullOfOrNull { findRecipe(it) }
        else -> null
    }

    private fun findRecipeInObject(obj: JsonObject): JsonObject? {
        if (isRecipe(obj)) return obj
        obj["@graph"]?.let { graph ->
            if (graph is JsonArray) {
                graph.firstNotNullOfOrNull { if (it is JsonObject) findRecipeInObject(it) else null }
                    ?.let { return it }
            }
        }
        return null
    }

    private fun isRecipe(obj: JsonObject): Boolean {
        val type = obj["@type"] ?: return false
        val types = if (type is JsonArray) type.mapNotNull { it.asText() } else listOfNotNull(type.asText())
        return types.any { it.equals("Recipe", ignoreCase = true) }
    }

    private fun mapRecipe(obj: JsonObject, sourceUrl: String, doc: Document): Recipe {
        val name = obj["name"]?.asText()
            ?: throw ImportException("Recipe JSON-LD is missing a name.")
        val ingredients = (obj["recipeIngredient"] ?: obj["ingredients"])
            ?.asStringList()
            ?.filter { it.isNotBlank() }
            ?.map { normalizeIngredientFractions(it) }
            .orEmpty()

        val steps = obj["recipeInstructions"]
            ?.let { extractSteps(it) }
            .orEmpty()

        if (ingredients.isEmpty() && steps.isEmpty()) {
            throw ImportException("Recipe JSON-LD has neither ingredients nor steps.")
        }

        val cuisine = obj["recipeCuisine"]
            ?.asStringList()
            ?.map { it.toTitleCase() }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            .orEmpty()

        val imageUrl = obj["image"]?.let { extractImageUrl(it) }

        val notes = obj["recipeNotes"]
            ?.asStringList()
            ?.joinToString("\n")
            ?.takeIf { it.isNotBlank() }
            ?: extractNotes(doc)

        val yields = obj["recipeYield"]
            ?.asStringList()
            ?.joinToString(", ")
            ?.takeIf { it.isNotBlank() }
            .orEmpty()
        val prepTime = obj["prepTime"]?.asText()?.let { formatDuration(it) }.orEmpty()
        val cookTime = obj["cookTime"]?.asText()?.let { formatDuration(it) }.orEmpty()

        return Recipe(
            title = name,
            ingredients = ingredients,
            steps = steps,
            cuisine = cuisine,
            sourceUrl = sourceUrl,
            imageUrl = imageUrl,
            notes = notes,
            yields = yields,
            prepTime = prepTime,
            cookTime = cookTime,
        )
    }

    /** ISO-8601 durations from schema.org (`PT1H30M`) become `1 h 30 min`; anything else passes through. */
    private fun formatDuration(value: String): String {
        val match = ISO_DURATION.matchEntire(value.trim()) ?: return value
        val hours = match.groupValues[1].toIntOrNull() ?: 0
        val minutes = match.groupValues[2].toIntOrNull() ?: 0
        if (hours == 0 && minutes == 0) return value
        return buildString {
            if (hours > 0) append("$hours h")
            if (hours > 0 && minutes > 0) append(' ')
            if (minutes > 0) append("$minutes min")
        }
    }

    /** Serious Eats style: an `h1`-`h4` "Notes"/"Tips" heading followed by `<p>` blocks until the next heading. */
    private fun extractNotes(doc: Document): String {
        val heading = doc.select("h1, h2, h3, h4").firstOrNull { element ->
            val text = element.text().trim()
            NOTES_HEADINGS.any { it.equals(text, ignoreCase = true) }
        } ?: return ""
        val paragraphs = mutableListOf<String>()
        var sibling = heading.nextElementSibling()
        while (sibling != null && sibling.tagName() !in HEADING_TAGS) {
            if (sibling.tagName() == "p") {
                sanitize(sibling.text()).trim().takeIf { it.isNotBlank() }?.let { paragraphs += it }
            }
            sibling = sibling.nextElementSibling()
        }
        return paragraphs.joinToString("\n")
    }

    private fun extractImageUrl(element: JsonElement): String? = when (element) {
        is JsonArray -> element.firstNotNullOfOrNull { extractImageUrl(it) }
        is JsonObject -> element["url"]?.asText() ?: element["contentUrl"]?.asText()
        else -> element.asText()
    }

    private fun extractSteps(element: JsonElement): List<String> {
        val flat = when (element) {
            is JsonArray -> element.flatMap { flattenStep(it) }
            else -> flattenStep(element)
        }
        return flat.mapNotNull { stepToText(it) }.filter { it.isNotBlank() }
    }

    private fun flattenStep(element: JsonElement): List<JsonElement> = when (element) {
        is JsonObject -> {
            val type = element["@type"]?.asText().orEmpty()
            if (type.equals("HowToSection", ignoreCase = true)) {
                element["itemListElement"]
                    ?.let { if (it is JsonArray) it else listOf(it) }
                    ?.flatMap { flattenStep(it) }
                    .orEmpty()
            } else {
                listOf(element)
            }
        }
        is JsonArray -> element.flatMap { flattenStep(it) }
        else -> listOf(element)
    }

    private fun stepToText(element: JsonElement): String? = when (element) {
        is JsonObject -> element["text"]?.asText()
        else -> element.asText()
    }

    private fun JsonElement.asStringList(): List<String>? = when (this) {
        is JsonArray -> mapNotNull { it.asText() }
        is JsonPrimitive -> asText()?.let { listOf(it) }
        else -> null
    }

    private fun JsonElement.asText(): String? =
        (this as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }?.let { sanitize(it) }

    /**
     * Yoast double-encodes JSON-LD text (`&quot;`, `&#39;`, `&amp;` survive parsing
     * verbatim) and site-authored notes carry a stray comma after `(` (`(, `).
     */
    private fun sanitize(text: String): String =
        Parser.unescapeEntities(text, true).replace("(, ", "( ")
}

private val HEADING_TAGS = setOf("h1", "h2", "h3", "h4")
private val NOTES_HEADINGS = setOf("Notes", "Note", "Tips", "Tip")
private val ISO_DURATION = Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:\\d+S)?$")
private val LONG_DECIMAL = Regex("""\d+\.\d{5,}""")
private val FRACTION_DENOMINATORS = intArrayOf(2, 3, 4, 6, 8)

/**
 * Site JSON-LD sometimes ships float32 expansions of fractions
 * (`0.66666668653488 cup` instead of `2/3 cup`) — there is no math in the app,
 * so the artifact is repaired here at import time. Tokens with 5+ decimals that
 * sit within `1e-4` of an integer or a `k/d` fraction (d in 2/3/4/6/8) are
 * rewritten; genuine decimals (`1.5`, `1.25`) and short decimals pass through.
 */
fun normalizeIngredientFractions(line: String): String =
    LONG_DECIMAL.replace(line) { match -> commonFraction(match.value) ?: match.value }

private fun commonFraction(token: String): String? {
    // `1.50000` is a genuine decimal wearing extra zeros — leave it alone.
    if (token.trimEnd('0').substringAfter('.', "").length <= 4) return null
    val value = token.toDoubleOrNull() ?: return null
    val nearestInt = value.roundToInt()
    if (abs(value - nearestInt) <= 1e-4) return nearestInt.toString()
    for (denominator in FRACTION_DENOMINATORS) {
        val numerator = (value * denominator).roundToInt()
        if (numerator <= 0 || abs(value - numerator.toDouble() / denominator) > 1e-4) continue
        val whole = numerator / denominator
        val rest = numerator % denominator
        return when {
            whole == 0 -> "$rest/$denominator"
            rest == 0 -> "$whole"
            else -> "$whole $rest/$denominator"
        }
    }
    return null
}
