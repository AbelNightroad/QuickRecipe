package com.github.abelnightroad.ui.main

import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.data.repository.FakeRecipeRepository
import com.github.abelnightroad.data.settings.FakeUserPreferencesRepository
import com.github.abelnightroad.domain.Cuisine
import com.github.abelnightroad.domain.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val repository = FakeRecipeRepository()
    private val prefs = FakeUserPreferencesRepository()
    private lateinit var vm: MainViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = MainViewModel(repository, prefs)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `setSortKey updates the selected sort`() {
        vm.setSortKey(SortKey.CUISINE)
        assertEquals(SortKey.CUISINE, vm.sortKey.value)
    }

    @Test
    fun `toggleDarkMode flips the preference`() = runTest {
        assertFalse(prefs.userPreferences.first().isDarkMode)
        vm.toggleDarkMode()
        assertTrue(prefs.userPreferences.first().isDarkMode)
    }

    @Test
    fun `inserted recipe is emitted from the repository`() = runTest {
        repository.insert(
            Recipe(title = "B", ingredients = listOf("a"), steps = listOf("s"), cuisine = Cuisine.OTHER),
        )
        repository.insert(
            Recipe(title = "A", ingredients = listOf("a"), steps = listOf("s"), cuisine = Cuisine.OTHER),
        )
        val titles = vm.recipes.first { it.size == 2 }.map { it.title }
        assertEquals(listOf("A", "B"), titles)
    }

    @Test
    fun `delete removes the recipe via the repository`() = runTest {
        val recipe = Recipe(title = "Z", ingredients = listOf("a"), steps = listOf("s"), cuisine = Cuisine.OTHER)
        repository.insert(recipe)
        vm.delete(repository.current().first())
        assertTrue(vm.recipes.first { it.isEmpty() }.isEmpty())
    }
}
