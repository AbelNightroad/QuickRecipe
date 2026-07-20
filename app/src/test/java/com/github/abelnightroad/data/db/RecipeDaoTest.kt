package com.github.abelnightroad.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.github.abelnightroad.domain.Recipe
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE)
class RecipeDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: RecipeDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.recipeDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun recipe(title: String, cuisine: List<String>) = Recipe(
        title = title,
        ingredients = listOf("a", "b"),
        steps = listOf("step"),
        cuisine = cuisine,
    )

    @Test
    fun `insert then observe sorted by name is alphabetical`() = runTest {
        dao.insert(recipe("Banana", listOf("Japanese")).toEntity())
        dao.insert(recipe("Apple", listOf("Chinese")).toEntity())

        val result = dao.observeAllSorted(SortKey.NAME).first().map { it.toDomain() }

        assertEquals(listOf("Apple", "Banana"), result.map { it.title })
    }

    @Test
    fun `observe sorted by cuisine groups in Chinese Thai Japanese Other order`() = runTest {
        dao.insert(recipe("Sushi", listOf("Japanese")).toEntity())
        dao.insert(recipe("Pad Thai", listOf("Thai")).toEntity())
        dao.insert(recipe("Kung Pao", listOf("Chinese")).toEntity())
        dao.insert(recipe("Ratatouille", listOf("Other")).toEntity())

        val result = dao.observeAllSorted(SortKey.CUISINE).first().map { it.toDomain() }

        assertEquals(
            listOf("Chinese", "Thai", "Japanese", "Other"),
            result.map { it.cuisine.firstOrNull().orEmpty() },
        )
    }

    @Test
    fun `getById returns the matching entity`() = runTest {
        val id = dao.insert(recipe("Pho", listOf("Other")).toEntity())
        val loaded = dao.getByIdOneShot(id)
        assertEquals("Pho", loaded?.title)
    }

    @Test
    fun `delete removes the entity`() = runTest {
        val entity = recipe("Tempura", listOf("Japanese")).toEntity()
        val id = dao.insert(entity)
        dao.delete(entity.copy(id = id))
        assertNull(dao.getByIdOneShot(id))
    }

    @Test
    fun `ingredients and steps round trip through delimited storage`() = runTest {
        val id = dao.insert(
            Recipe(
                title = "Ramen",
                ingredients = listOf("noodles", "egg"),
                steps = listOf("boil", "serve"),
                cuisine = listOf("Japanese"),
            ).toEntity(),
        )
        val loaded = dao.getByIdOneShot(id)!!.toDomain()
        assertEquals(listOf("noodles", "egg"), loaded.ingredients)
        assertEquals(listOf("boil", "serve"), loaded.steps)
    }
}
