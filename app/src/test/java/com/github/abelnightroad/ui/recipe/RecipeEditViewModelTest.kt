package com.github.abelnightroad.ui.recipe

import android.app.Application
import com.github.abelnightroad.data.image.FakeCoverImageStore
import com.github.abelnightroad.data.repository.FakeRecipeRepository
import com.github.abelnightroad.domain.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeEditViewModelTest {

    private val repository = FakeRecipeRepository()
    private val coverStore = FakeCoverImageStore()
    private lateinit var vm: RecipeEditViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = RecipeEditViewModel(Application(), repository, coverStore)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `save inserts a valid recipe`() = runTest {
        vm.onTitleChange("Mapo Tofu")
        vm.onIngredientsChange("Tofu\nChili")
        vm.onStepsChange("Cook")
        vm.onCuisineChange("Chinese")

        val id = vm.save().getOrThrow()

        assertEquals(1L, id)
        val stored = repository.current().first()
        assertEquals("Mapo Tofu", stored.title)
        assertEquals(listOf("Tofu", "Chili"), stored.ingredients)
        assertEquals(listOf("Chinese"), stored.cuisine)
    }

    @Test
    fun `save maps the meta fields`() = runTest {
        vm.onTitleChange("Stew")
        vm.onIngredientsChange("Beef")
        vm.onStepsChange("Simmer")
        vm.onYieldsChange("  4 servings ")
        vm.onPrepTimeChange(" 15 min ")
        vm.onCookTimeChange(" 2 h ")

        vm.save().getOrThrow()

        val stored = repository.current().first()
        assertEquals("4 servings", stored.yields)
        assertEquals("15 min", stored.prepTime)
        assertEquals("2 h", stored.cookTime)
    }

    @Test
    fun `save rejects a recipe with blank title`() = runTest {
        vm.onTitleChange("   ")
        vm.onIngredientsChange("Tofu")
        vm.onStepsChange("Cook")

        assertTrue(vm.save().isFailure)
    }

    @Test
    fun `load populates the editing state`() = runTest {
        val existing = Recipe(
            id = 7,
            title = "Pad Thai",
            ingredients = listOf("Noodles"),
            steps = listOf("Boil"),
            cuisine = listOf("Thai"),
        )
        vm.open(existing)

        val state = vm.state.value
        assertEquals(7L, state.id)
        assertEquals("Pad Thai", state.title)
        assertTrue(state.isEditing)
    }

    @Test
    fun `save downloads the cover and stores the local path`() = runTest {
        vm.onTitleChange("Sushi")
        vm.onIngredientsChange("Rice")
        vm.onStepsChange("Roll")
        vm.onImageUrlChange("https://example.com/sushi.jpg")

        vm.save().getOrThrow()

        assertEquals(listOf("https://example.com/sushi.jpg"), coverStore.savedUrls)
        assertEquals("/fake/covers/1.img", repository.current().first().localCoverPath)
    }

    @Test
    fun `save reuses the stored cover without downloading again`() = runTest {
        repository.insert(
            Recipe(
                id = 5,
                title = "Pad Thai",
                ingredients = listOf("Noodles"),
                steps = listOf("Boil"),
                imageUrl = "https://example.com/pad-thai.jpg",
                localCoverPath = "/fake/covers/1.img",
            ),
        )
        vm.open(repository.current().first())

        vm.save().getOrThrow()

        assertTrue(coverStore.savedUrls.isEmpty())
        assertEquals("/fake/covers/1.img", repository.current().first().localCoverPath)
    }

    @Test
    fun `save deletes the stale cover when the url changes`() = runTest {
        repository.insert(
            Recipe(
                id = 5,
                title = "Pad Thai",
                ingredients = listOf("Noodles"),
                steps = listOf("Boil"),
                imageUrl = "https://example.com/old.jpg",
                localCoverPath = "/fake/covers/old.img",
            ),
        )
        vm.open(repository.current().first())
        vm.onImageUrlChange("https://example.com/new.jpg")

        vm.save().getOrThrow()

        assertEquals(listOf("/fake/covers/old.img"), coverStore.deletedPaths)
        assertEquals("https://example.com/new.jpg", repository.current().first().imageUrl)
    }

    @Test
    fun `save still stores the recipe when the cover download fails`() = runTest {
        coverStore.failSave = true
        vm.onTitleChange("Sushi")
        vm.onIngredientsChange("Rice")
        vm.onStepsChange("Roll")
        vm.onImageUrlChange("https://example.com/sushi.jpg")

        vm.save().getOrThrow()

        assertNull(repository.current().first().localCoverPath)
    }
}
