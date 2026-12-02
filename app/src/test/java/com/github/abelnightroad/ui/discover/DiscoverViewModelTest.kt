package com.github.abelnightroad.ui.discover

import com.github.abelnightroad.data.discover.DiscoverSource
import com.github.abelnightroad.data.discover.DiscoveredRecipe
import com.github.abelnightroad.data.image.FakeCoverImageStore
import com.github.abelnightroad.data.import.JsonLdRecipeImporter
import com.github.abelnightroad.data.repository.FakeRecipeRepository
import com.github.abelnightroad.domain.Recipe
import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverViewModelTest {

    private val repository = FakeRecipeRepository()
    private val coverStore = FakeCoverImageStore()
    private val importer = JsonLdRecipeImporter()

    private val recipeHtml = """
        <script type="application/ld+json">
        {"@type":"Recipe","name":"Mapo Tofu","recipeIngredient":["Tofu"],
         "recipeInstructions":["Cook"],"recipeCuisine":"Chinese",
         "image":"https://example.com/mapo.jpg"}
        </script>
    """.trimIndent()

    private class FakeSource(
        override val name: String,
        private val items: List<DiscoveredRecipe> = emptyList(),
        private val failure: Exception? = null,
    ) : DiscoverSource {
        override suspend fun fetch(): List<DiscoveredRecipe> =
            failure?.let { throw it } ?: items
    }

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.createViewModel(
        sources: List<DiscoverSource>,
        fetchHtml: suspend (String) -> String = { recipeHtml },
        random: Random = Random.Default,
    ): DiscoverViewModel = DiscoverViewModel(repository, importer, coverStore, sources, fetchHtml, random)

    private fun TestScope.observe(vm: DiscoverViewModel): Job =
        launch { vm.state.collect {} }

    @Test
    fun `load lists recipes from every source`() = runTest {
        val vm = createViewModel(
            listOf(
                FakeSource("A", listOf(DiscoveredRecipe("One", null, "https://a.com/1"))),
                FakeSource("B", listOf(DiscoveredRecipe("Two", null, "https://b.com/2"))),
            ),
        )
        val collector = observe(vm)
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.loading)
        assertNull(state.error)
        assertEquals(2, state.items.size)
        assertTrue(state.items.any { it.title == "One" })
        assertTrue(state.items.any { it.title == "Two" })
        collector.cancel()
    }

    @Test
    fun `no sources configured shows the empty state`() = runTest {
        val vm = createViewModel(emptyList())
        val collector = observe(vm)
        advanceUntilIdle()

        val state = vm.state.value
        assertFalse(state.sourcesConfigured)
        assertTrue(state.items.isEmpty())
        assertNull(state.error)
        collector.cancel()
    }

    @Test
    fun `every source failing surfaces an error`() = runTest {
        val vm = createViewModel(
            listOf(
                FakeSource("A", failure = IOException("site A down")),
                FakeSource("B", failure = IOException("site B down")),
            ),
        )
        val collector = observe(vm)
        advanceUntilIdle()

        val state = vm.state.value
        assertNotNull(state.error)
        assertTrue(state.items.isEmpty())
        assertFalse(state.loading)
        collector.cancel()
    }

    @Test
    fun `shuffled listing keeps every item from every source`() = runTest {
        val vm = createViewModel(
            listOf(
                FakeSource("A", listOf(
                    DiscoveredRecipe("One", null, "https://a.com/1"),
                    DiscoveredRecipe("Two", null, "https://a.com/2"),
                )),
                FakeSource("B", listOf(
                    DiscoveredRecipe("Three", null, "https://b.com/3"),
                    DiscoveredRecipe("Four", null, "https://b.com/4"),
                )),
            ),
            random = Random(42),
        )
        val collector = observe(vm)
        advanceUntilIdle()

        val state = vm.state.value
        assertEquals(
            setOf("One", "Two", "Three", "Four"),
            state.items.map { it.title }.toSet(),
        )
        collector.cancel()
    }

    @Test
    fun `one failing source does not blank the others`() = runTest {
        val vm = createViewModel(
            listOf(
                FakeSource("A", failure = IOException("site A down")),
                FakeSource("B", listOf(DiscoveredRecipe("Two", null, "https://b.com/2"))),
            ),
        )
        val collector = observe(vm)
        advanceUntilIdle()

        val state = vm.state.value
        assertNull(state.error)
        assertEquals(1, state.items.size)
        assertEquals("Two", state.items[0].title)
        collector.cancel()
    }

    @Test
    fun `save inserts the recipe and downloads its cover`() = runTest {
        val vm = createViewModel(emptyList())
        val collector = observe(vm)
        advanceUntilIdle()

        vm.save(DiscoveredRecipe("Mapo Tofu", "https://example.com/mapo.jpg", "https://example.com/mapo"))
        advanceUntilIdle()

        val stored = repository.current().single()
        assertEquals("Mapo Tofu", stored.title)
        assertEquals(listOf("https://example.com/mapo.jpg"), coverStore.savedUrls)
        assertEquals("/fake/covers/1.img", stored.localCoverPath)
        assertEquals(setOf("https://example.com/mapo"), vm.state.value.savedSourceUrls)
        assertTrue(vm.state.value.savingUrls.isEmpty())
        assertNull(vm.state.value.saveError)
        collector.cancel()
    }

    @Test
    fun `save reports an error and clears the saving flag on failure`() = runTest {
        val vm = createViewModel(emptyList(), fetchHtml = { throw IOException("network down") })
        val collector = observe(vm)
        advanceUntilIdle()

        vm.save(DiscoveredRecipe("Mapo Tofu", null, "https://example.com/mapo"))
        advanceUntilIdle()

        val state = vm.state.value
        assertNotNull(state.saveError)
        assertTrue(repository.current().isEmpty())
        assertTrue(state.savingUrls.isEmpty())
        collector.cancel()
    }

    @Test
    fun `save ignores a recipe already in the collection`() = runTest {
        repository.insert(
            Recipe(
                id = 3,
                title = "Mapo Tofu",
                ingredients = listOf("Tofu"),
                steps = listOf("Cook"),
                sourceUrl = "https://example.com/mapo",
            ),
        )
        val vm = createViewModel(emptyList())
        val collector = observe(vm)
        advanceUntilIdle()

        vm.save(DiscoveredRecipe("Mapo Tofu", null, "https://example.com/mapo"))
        advanceUntilIdle()

        assertEquals(1, repository.current().size)
        assertTrue(coverStore.savedUrls.isEmpty())
        collector.cancel()
    }
}
