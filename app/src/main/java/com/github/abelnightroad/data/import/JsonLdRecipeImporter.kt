package com.github.abelnightroad.data.import

import com.github.abelnightroad.domain.Cuisine
import com.github.abelnightroad.domain.Recipe
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup

class JsonLdRecipeImporter : RecipeImporter {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    override suspend fun parse(html: String, sourceUrl: String): Recipe {
        val doc = Jsoup.parse(html)
        val scripts = doc.select("script[type=application/ld+json]")
        for (script in scripts) {
            val recipe = runCatching { extractRecipe(script.data(), sourceUrl) }
                .getOrNull()
            if (recipe != null) return recipe
        }
        throw ImportException("No schema.org Recipe JSON-LD found in the provided HTML.")
    }

    private fun extractRecipe(raw: String, sourceUrl: String): Recipe? {
        val element = json.parseToJsonElement(raw)
        val recipeJson = findRecipe(element) ?: return null
        return mapRecipe(recipeJson, sourceUrl)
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

    private fun mapRecipe(obj: JsonObject, sourceUrl: String): Recipe {
        val name = obj["name"]?.asText()
            ?: throw ImportException("Recipe JSON-LD is missing a name.")
        val ingredients = obj["recipeIngredient"]
            ?.asStringList()
            ?: throw ImportException("Recipe JSON-LD has no recipeIngredient list.")

        val steps = obj["recipeInstructions"]
            ?.let { extractSteps(it) }
            .orEmpty()

        val cuisine = obj["recipeCuisine"]
            ?.asStringList()
            ?.firstOrNull()
            ?.let { Cuisine.fromDisplayName(it) }
            ?: Cuisine.OTHER

        val imageUrl = obj["image"]?.asText()

        return Recipe(
            title = name,
            ingredients = ingredients,
            steps = steps,
            cuisine = cuisine,
            sourceUrl = sourceUrl,
            imageUrl = imageUrl,
        )
    }

    private fun extractSteps(element: JsonElement): List<String> = when (element) {
        is JsonArray -> element.mapNotNull { stepToText(it) }
        is JsonObject -> listOfNotNull(stepToText(element))
        else -> listOfNotNull(element.asText())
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
        (this as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }
}
