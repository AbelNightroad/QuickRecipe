package com.github.abelnightroad.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val ingredients: List<String>,
    val steps: List<String>,
    val cuisine: List<String>,
    val notes: String = "",
    val yields: String = "",
    val prepTime: String = "",
    val cookTime: String = "",
    val sourceUrl: String?,
    val imageUrl: String? = null,
    val localCoverPath: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)
