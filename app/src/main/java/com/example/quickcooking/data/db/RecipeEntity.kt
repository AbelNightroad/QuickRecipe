package com.example.quickcooking.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val ingredients: String,
    val steps: String,
    val cuisine: String,
    val sourceUrl: String?,
    val createdAt: Long,
    val updatedAt: Long,
)
