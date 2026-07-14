package com.example.quickcooking.data.repository

import com.example.quickcooking.data.backup.BackupSerializer
import com.example.quickcooking.data.db.RecipeDao
import com.example.quickcooking.data.db.SortKey
import com.example.quickcooking.data.db.toDomain
import com.example.quickcooking.data.db.toEntity
import com.example.quickcooking.domain.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomRecipeRepository(
    private val dao: RecipeDao,
) : RecipeRepository {

    override fun recipes(sortKey: SortKey): Flow<List<Recipe>> =
        dao.observeAllSorted(sortKey).map { it.map { entity -> entity.toDomain() } }

    override fun getById(id: Long): Flow<Recipe?> =
        dao.getById(id).map { it?.toDomain() }

    override suspend fun insert(recipe: Recipe): Result<Long> =
        recipe.validate().fold(
            onSuccess = { Result.success(dao.insert(it.toEntity())) },
            onFailure = { Result.failure(it) },
        )

    override suspend fun update(recipe: Recipe): Result<Unit> =
        recipe.validate().fold(
            onSuccess = {
                dao.update(it.toEntity())
                Result.success(Unit)
            },
            onFailure = { Result.failure(it) },
        )

    override suspend fun delete(recipe: Recipe): Result<Unit> =
        runCatching { dao.delete(recipe.toEntity()) }

    override suspend fun exportBackup(): Result<String> = runCatching {
        BackupSerializer.serialize(dao.getAll().map { it.toDomain() })
    }

    override suspend fun importBackup(text: String): Result<Unit> = runCatching {
        val recipes = BackupSerializer.deserialize(text)
        dao.deleteAll()
        recipes.forEach { dao.insert(it.toEntity()) }
    }
}
