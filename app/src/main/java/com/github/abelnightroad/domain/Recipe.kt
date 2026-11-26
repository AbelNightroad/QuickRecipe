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
        if (cuisine.isNotEmpty()) appendLine("Cuisine: ${cuisine.joinToString(", ")}")
        if (!sourceUrl.isNullOrBlank()) appendLine("Source: $sourceUrl")
        appendLine()
        appendLine("Ingredients")
        ingredients.forEach { appendLine("- $it") }
        appendLine()
        appendLine("Steps")
        steps.forEachIndexed { i, step -> appendLine("${i + 1}. $step") }
        if (notes.isNotBlank()) {
            appendLine()
            appendLine("Notes")
            appendLine(notes)
        }
    }
}
