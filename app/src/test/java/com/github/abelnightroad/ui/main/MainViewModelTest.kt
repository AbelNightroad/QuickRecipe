package com.github.abelnightroad.ui.main

import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.data.image.FakeCoverImageStore
import com.github.abelnightroad.data.import.InstagramRecipeImporter
import com.github.abelnightroad.data.import.JsonLdRecipeImporter
import com.github.abelnightroad.data.repository.FakeRecipeRepository
import com.github.abelnightroad.data.settings.FakeUserPreferencesRepository
import com.github.abelnightroad.domain.Recipe
import java.io.IOException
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
    private val coverStore = FakeCoverImageStore()
    private val recipeHtml = """
        <script type="application/ld+json">
        {"@type":"Recipe","name":"Mapo Tofu","recipeIngredient":["Tofu"],
         "recipeInstructions":["Cook"],"recipeCuisine":"Chinese",
         "image":"https://example.com/mapo.jpg"}
        </script>
    """.trimIndent()
    private lateinit var vm: MainViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = MainViewModel(repository, prefs, coverStore, JsonLdRecipeImporter()) { "<html></html>" }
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
            Recipe(title = "B", ingredients = listOf("a"), steps = listOf("s"), cuisine = listOf("Other")),
        )
        repository.insert(
            Recipe(title = "A", ingredients = listOf("a"), steps = listOf("s"), cuisine = listOf("Other")),
        )
        val titles = vm.recipes.first { it.size == 2 }.map { it.title }
        assertEquals(listOf("A", "B"), titles)
    }

    @Test
    fun `delete removes the recipe via the repository`() = runTest {
        val recipe = Recipe(title = "Z", ingredients = listOf("a"), steps = listOf("s"), cuisine = listOf("Other"))
        repository.insert(recipe)
        vm.delete(repository.current().first())
        assertTrue(vm.recipes.first { it.isEmpty() }.isEmpty())
    }

    @Test
    fun `delete also removes the local cover file`() = runTest {
        repository.insert(
            Recipe(
                title = "Z",
                ingredients = listOf("a"),
                steps = listOf("s"),
                localCoverPath = "/fake/covers/1.img",
            ),
        )
        vm.delete(repository.current().first())
        assertEquals(listOf("/fake/covers/1.img"), coverStore.deletedPaths)
    }

    @Test
    fun `importFromUrl parses the page and saves the recipe with its cover`() = runTest {
        vm = MainViewModel(repository, prefs, coverStore, JsonLdRecipeImporter()) { recipeHtml }

        vm.importFromUrl(" https://example.com/mapo ")

        val stored = repository.current().single()
        assertEquals("Mapo Tofu", stored.title)
        assertEquals("https://example.com/mapo", stored.sourceUrl)
        assertEquals(listOf("https://example.com/mapo.jpg"), coverStore.savedUrls)
        assertEquals("/fake/covers/1.img", stored.localCoverPath)
        assertEquals(ImportState.Done, vm.importState.value)
    }

    @Test
    fun `importFromUrl falls back to the embed cover for instagram reels`() = runTest {
        val reelHtml = """<html><head>
            <meta property="og:title" content="chef_lee on Instagram" />
            <script type="application/ld+json">{"username":"chef_lee","caption":"Tofu stir fry\nTofu\nMethod:\nFry"}</script>
            </head><body></body></html>""".trimIndent()
        val embedHtml = """<html><body>
            <img class="EmbeddedMediaImage" src="https://scontent.example.com/frame.jpg" />
            </body></html>""".trimIndent()
        vm = MainViewModel(repository, prefs, coverStore, InstagramRecipeImporter()) { url ->
            if (url.endsWith("/embed/")) embedHtml else reelHtml
        }

        vm.importFromUrl("https://www.instagram.com/reel/abc/")

        val stored = repository.current().single()
        assertEquals("Tofu stir fry", stored.title)
        assertEquals(listOf("https://scontent.example.com/frame.jpg"), coverStore.savedUrls)
        assertEquals("/fake/covers/1.img", stored.localCoverPath)
        assertEquals(ImportState.Done, vm.importState.value)
    }

    @Test
    fun `importFromUrl reports a failure without saving`() = runTest {
        vm = MainViewModel(repository, prefs, coverStore, JsonLdRecipeImporter()) {
            throw IOException("network down")
        }

        vm.importFromUrl("https://example.com/mapo")

        assertTrue(vm.importState.value is ImportState.Failed)
        assertTrue(repository.current().isEmpty())
        assertTrue(coverStore.savedUrls.isEmpty())
    }

    @Test
    fun `consumeImport resets the state to idle`() = runTest {
        vm = MainViewModel(repository, prefs, coverStore, JsonLdRecipeImporter()) {
            throw IOException("network down")
        }
        vm.importFromUrl("https://example.com/mapo")

        vm.consumeImport()

        assertEquals(ImportState.Idle, vm.importState.value)
    }

    @Test
    fun `onSharedText with a url opens the import dialog`() {
        vm.onSharedText("Try this one! https://example.com/mapo?ig=share, thanks")

        assertEquals(ShareEvent.OpenImport("https://example.com/mapo?ig=share"), vm.shareEvent.value)
    }

    @Test
    fun `onSharedText without a url reports no url`() {
        vm.onSharedText("just some text, no link at all")

        assertEquals(ShareEvent.NoUrl, vm.shareEvent.value)
    }

    @Test
    fun `consumeShareEvent clears the event`() {
        vm.onSharedText("https://example.com/mapo")

        vm.consumeShareEvent()

        assertEquals(null, vm.shareEvent.value)
    }

    @Test
    fun `a shared url imports through the normal flow`() = runTest {
        vm = MainViewModel(repository, prefs, coverStore, JsonLdRecipeImporter()) { recipeHtml }

        vm.onSharedText("Made this! https://example.com/mapo")
        val event = vm.shareEvent.value as ShareEvent.OpenImport
        vm.consumeShareEvent()
        vm.importFromUrl(event.url)

        assertEquals("Mapo Tofu", repository.current().single().title)
        assertEquals(ImportState.Done, vm.importState.value)
    }
}
