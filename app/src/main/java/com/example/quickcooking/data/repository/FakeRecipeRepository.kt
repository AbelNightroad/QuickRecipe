package com.example.quickcooking.data.repository

import com.example.quickcooking.data.backup.BackupSerializer
import com.example.quickcooking.data.db.SortKey
import com.example.quickcooking.domain.Cuisine
import com.example.quickcooking.domain.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory [RecipeRepository] for UI tests and previews.
 */
class FakeRecipeRepository(
    initial: List<Recipe> = emptyList(),
) : RecipeRepository {

    private val store = MutableStateFlow(initial)

    override fun recipes(sortKey: SortKey): Flow<List<Recipe>> =
        store.map { list ->
            when (sortKey) {
                SortKey.NAME -> list.sortedBy { it.title.lowercase() }
                SortKey.CUISINE -> list.sortedWith(
                    compareBy({ cuisineOrder(it.cuisine) }, { it.title.lowercase() }),
                )
            }
        }

    override fun getById(id: Long): Flow<Recipe?> =
        store.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun insert(recipe: Recipe): Result<Long> =
        recipe.validate().fold(
            onSuccess = {
                val id = if (it.id == 0L) {
                    (store.value.maxOfOrNull { r -> r.id } ?: 0) + 1
                } else {
                    it.id
                }
                val withId = it.copy(id = id)
                store.value = store.value + withId
                Result.success(id)
            },
            onFailure = { Result.failure(it) },
        )

    override suspend fun update(recipe: Recipe): Result<Unit> =
        recipe.validate().fold(
            onSuccess = {
                store.value = store.value.map { existing ->
                    if (existing.id == it.id) it else existing
                }
                Result.success(Unit)
            },
            onFailure = { Result.failure(it) },
        )

    override suspend fun delete(recipe: Recipe): Result<Unit> =
        runCatching { store.value = store.value.filter { it.id != recipe.id } }

    override suspend fun exportBackup(): Result<String> =
        runCatching { BackupSerializer.serialize(store.value) }

    override suspend fun importBackup(text: String): Result<Unit> = runCatching {
        val recipes = BackupSerializer.deserialize(text)
        store.value = emptyList()
        recipes.forEach { insert(it) }
    }

    fun current(): List<Recipe> = store.value
}

private fun cuisineOrder(cuisine: Cuisine): Int = when (cuisine) {
    Cuisine.CHINESE -> 0
    Cuisine.THAI -> 1
    Cuisine.JAPANESE -> 2
    Cuisine.OTHER -> 3
}
