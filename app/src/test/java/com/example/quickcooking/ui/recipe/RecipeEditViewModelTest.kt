package com.example.quickcooking.ui.recipe

import com.example.quickcooking.data.import.JsonLdRecipeImporter
import com.example.quickcooking.data.repository.FakeRecipeRepository
import com.example.quickcooking.domain.Cuisine
import com.example.quickcooking.domain.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeEditViewModelTest {

    private val repository = FakeRecipeRepository()
    private lateinit var vm: RecipeEditViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = RecipeEditViewModel(repository, JsonLdRecipeImporter())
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
        vm.onCuisineChange(Cuisine.CHINESE)

        val id = vm.save().getOrThrow()

        assertEquals(1L, id)
        val stored = repository.current().first()
        assertEquals("Mapo Tofu", stored.title)
        assertEquals(listOf("Tofu", "Chili"), stored.ingredients)
        assertEquals(Cuisine.CHINESE, stored.cuisine)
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
            cuisine = Cuisine.THAI,
        )
        vm.load(existing)

        val state = vm.state.value
        assertEquals(7L, state.id)
        assertEquals("Pad Thai", state.title)
        assertTrue(state.isEditing)
    }

    @Test
    fun `importFromUrl parses recipe and fills the form`() = runTest {
        val html = """
            <script type="application/ld+json">
            {"@type":"Recipe","name":"Sushi","recipeIngredient":["Rice"],"recipeInstructions":["Roll"],"recipeCuisine":"Japanese"}
            </script>
        """.trimIndent()

        vm = RecipeEditViewModel(
            repository = repository,
            importer = JsonLdRecipeImporter(),
            fetchHtml = { html },
        )
        vm.onSourceUrlChange("https://example.com/sushi")
        vm.importFromUrl()

        val state = vm.state.value
        assertEquals("Sushi", state.title)
        assertEquals(listOf("Rice"), state.ingredientsText.lines())
        assertEquals(Cuisine.JAPANESE, state.cuisine)
        assertEquals(false, state.importing)
    }
}
