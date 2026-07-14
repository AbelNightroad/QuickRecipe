package com.example.quickcooking.data.db

import com.example.quickcooking.domain.Cuisine
import com.example.quickcooking.domain.Recipe
import java.time.Instant

private const val DELIMITER = "\n"

fun RecipeEntity.toDomain(): Recipe = Recipe(
    id = id,
    title = title,
    ingredients = ingredients.split(DELIMITER),
    steps = steps.split(DELIMITER),
    cuisine = Cuisine.fromDisplayName(cuisine),
    sourceUrl = sourceUrl,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun Recipe.toEntity(): RecipeEntity = RecipeEntity(
    id = id,
    title = title,
    ingredients = ingredients.joinToString(DELIMITER),
    steps = steps.joinToString(DELIMITER),
    cuisine = cuisine.displayName,
    sourceUrl = sourceUrl,
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli(),
)
