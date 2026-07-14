package com.example.quickcooking.data.repository

import com.example.quickcooking.data.db.SortKey
import com.example.quickcooking.domain.Recipe
import kotlinx.coroutines.flow.Flow

interface RecipeRepository {
    fun recipes(sortKey: SortKey): Flow<List<Recipe>>
    fun getById(id: Long): Flow<Recipe?>
    suspend fun insert(recipe: Recipe): Result<Long>
    suspend fun update(recipe: Recipe): Result<Unit>
    suspend fun delete(recipe: Recipe): Result<Unit>
    suspend fun exportBackup(): Result<String>
    suspend fun importBackup(text: String): Result<Unit>
}
