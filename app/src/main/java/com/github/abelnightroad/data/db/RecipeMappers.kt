package com.github.abelnightroad.data.db

import com.github.abelnightroad.data.import.normalizeInstagramUrl
import com.github.abelnightroad.domain.Recipe
import java.time.Instant

fun RecipeEntity.toDomain(): Recipe = Recipe(
    id = id,
    title = title,
    ingredients = ingredients,
    steps = steps,
    cuisine = cuisine,
    notes = notes,
    yields = yields,
    prepTime = prepTime,
    cookTime = cookTime,
    sourceUrl = sourceUrl?.let { normalizeInstagramUrl(it) },
    imageUrl = imageUrl,
    localCoverPath = localCoverPath,
    createdAt = Instant.ofEpochMilli(createdAt),
    updatedAt = Instant.ofEpochMilli(updatedAt),
)

fun Recipe.toEntity(): RecipeEntity = RecipeEntity(
    id = id,
    title = title,
    ingredients = ingredients,
    steps = steps,
    cuisine = cuisine,
    notes = notes,
    yields = yields,
    prepTime = prepTime,
    cookTime = cookTime,
    sourceUrl = sourceUrl,
    imageUrl = imageUrl,
    localCoverPath = localCoverPath,
    createdAt = createdAt.toEpochMilli(),
    updatedAt = updatedAt.toEpochMilli(),
)
