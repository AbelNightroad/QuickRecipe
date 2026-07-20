package com.github.abelnightroad.data.repository

import com.github.abelnightroad.data.backup.BackupSerializer
import com.github.abelnightroad.data.db.RecipeDao
import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.data.db.toDomain
import com.github.abelnightroad.data.db.toEntity
import com.github.abelnightroad.domain.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomRecipeRepository(
    private val dao: RecipeDao,
) : RecipeRepository {

    override fun recipes(sortKey: SortKey): Flow<List<Recipe>> =
        dao.observeAllSorted(sortKey).map { list ->
            list.map { it.toDomain() }.let { recipes ->
                if (sortKey == SortKey.CUISINE) {
                    recipes.sortedWith(
                        compareBy(
                            { it.cuisine.firstOrNull().orEmpty().lowercase() },
                            { it.title.lowercase() },
                        ),
                    )
                } else {
                    recipes
                }
            }
        }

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
        recipes.forEach { it.validate().getOrThrow() }
        dao.replaceAll(recipes.map { it.toEntity() })
    }
}
