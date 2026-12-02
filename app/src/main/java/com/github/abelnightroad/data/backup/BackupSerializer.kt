package com.github.abelnightroad.data.backup

import com.github.abelnightroad.domain.Recipe
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant

private const val BACKUP_VERSION = 1

@Serializable
private data class BackupRecipe(
    val title: String,
    val ingredients: List<String>,
    val steps: List<String>,
    val cuisine: JsonElement,
    val notes: String = "",
    val yields: String = "",
    val prepTime: String = "",
    val cookTime: String = "",
    val sourceUrl: String?,
    val imageUrl: String? = null,
)

@Serializable
private data class BackupFile(
    val version: Int = BACKUP_VERSION,
    val recipes: List<BackupRecipe>,
)

/**
 * Serializes the collection to/from JSON for backup export/import.
 */
object BackupSerializer {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun serialize(recipes: List<Recipe>): String {
        val file = BackupFile(
            recipes = recipes.map {
                BackupRecipe(
                    title = it.title,
                    ingredients = it.ingredients,
                    steps = it.steps,
                    cuisine = JsonArray(it.cuisine.map { JsonPrimitive(it) }),
                    notes = it.notes,
                    yields = it.yields,
                    prepTime = it.prepTime,
                    cookTime = it.cookTime,
                    sourceUrl = it.sourceUrl,
                    imageUrl = it.imageUrl,
                )
            },
        )
        return json.encodeToString(file)
    }

    fun deserialize(text: String): List<Recipe> {
        val file = json.decodeFromString<BackupFile>(text)
        if (file.version > BACKUP_VERSION) {
            throw IllegalArgumentException(
                "Unsupported backup version ${file.version}. This app supports version $BACKUP_VERSION.",
            )
        }
        return file.recipes.map {
            Recipe(
                title = it.title,
                ingredients = it.ingredients,
                steps = it.steps,
                cuisine = jsonElementToCuisine(it.cuisine),
                notes = it.notes,
                yields = it.yields,
                prepTime = it.prepTime,
                cookTime = it.cookTime,
                sourceUrl = it.sourceUrl,
                imageUrl = it.imageUrl,
                createdAt = Instant.now(),
                updatedAt = Instant.now(),
            )
        }
    }

    private fun jsonElementToCuisine(element: JsonElement): List<String> {
        return when (element) {
            is JsonArray -> element.mapNotNull { (it as? JsonPrimitive)?.content?.takeIf { c -> c.isNotBlank() } }
            is JsonPrimitive -> element.content.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList()
            else -> emptyList()
        }
    }
}
