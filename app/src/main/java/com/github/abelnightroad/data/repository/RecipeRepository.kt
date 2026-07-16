package com.github.abelnightroad.data.repository

import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.domain.Recipe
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
