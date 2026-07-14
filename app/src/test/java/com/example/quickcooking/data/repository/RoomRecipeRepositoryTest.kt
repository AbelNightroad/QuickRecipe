package com.example.quickcooking.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.quickcooking.data.db.AppDatabase
import com.example.quickcooking.data.db.SortKey
import com.example.quickcooking.domain.Cuisine
import com.example.quickcooking.domain.Recipe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class RoomRecipeRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: RecipeRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = RoomRecipeRepository(db.recipeDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun recipe(title: String, cuisine: Cuisine) = Recipe(
        title = title,
        ingredients = listOf("a"),
        steps = listOf("s"),
        cuisine = cuisine,
    )

    @Test
    fun `inserted recipes are emitted sorted by name`() = runTest {
        repository.insert(recipe("B", Cuisine.THAI))
        repository.insert(recipe("A", Cuisine.CHINESE))

        val result = repository.recipes(SortKey.NAME).first().map { it.title }
        assertEquals(listOf("A", "B"), result)
    }

    @Test
    fun `insert returns the generated id`() = runTest {
        val id = repository.insert(recipe("X", Cuisine.OTHER)).getOrThrow()
        assertEquals(1L, id)
        assertEquals("X", repository.getById(id).first()?.title)
    }

    @Test
    fun `invalid recipe is rejected on insert`() = runTest {
        val bad = recipe("", Cuisine.OTHER)
        val result = repository.insert(bad)
        assertTrue(result.isFailure)
    }

    @Test
    fun `delete removes the recipe`() = runTest {
        val id = repository.insert(recipe("Z", Cuisine.JAPANESE)).getOrThrow()
        repository.delete(repository.getById(id).first()!!)
        assertTrue(repository.recipes(SortKey.NAME).first().isEmpty())
    }
}
