package com.github.abelnightroad.domain

import java.time.Instant

fun String.toTitleCase(): String =
    split(Regex("\\s+")).filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            part.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }

/** Parses a comma-separated cuisine field into a normalized, de-duplicated list. */
fun String.toCuisineList(): List<String> =
    split(",").map { it.trim() }.filter { it.isNotBlank() }
        .map { it.toTitleCase() }.distinct()

data class Recipe(
    val id: Long = 0,
    val title: String,
    val ingredients: List<String>,
    val steps: List<String>,
    val cuisine: List<String> = emptyList(),
    val notes: String = "",
    val yields: String = "",
    val prepTime: String = "",
    val cookTime: String = "",
    val sourceUrl: String? = null,
    val imageUrl: String? = null,
    val localCoverPath: String? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
) {
    fun validate(): Result<Recipe> = runCatching {
        require(title.isNotBlank()) { "Recipe title must not be blank." }
        require(ingredients.isNotEmpty()) { "Recipe must have at least one ingredient." }
        require(ingredients.none { it.isBlank() }) { "Ingredients must not be blank." }
        require(steps.none { it.isBlank() }) { "Steps must not be blank." }
        this
    }

    fun toShareText(): String = buildString {
        appendLine(title)
        if (!sourceUrl.isNullOrBlank()) appendLine("Source: $sourceUrl")
    }.trimEnd()
}
