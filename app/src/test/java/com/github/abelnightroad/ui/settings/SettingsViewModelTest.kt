package com.github.abelnightroad.ui.settings

import com.github.abelnightroad.data.image.FakeCoverImageStore
import com.github.abelnightroad.data.repository.FakeRecipeRepository
import com.github.abelnightroad.data.settings.FakeUserPreferencesRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val repository = FakeRecipeRepository()
    private val prefs = FakeUserPreferencesRepository()
    private val coverStore = FakeCoverImageStore()
    private lateinit var vm: SettingsViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = SettingsViewModel(
            prefs,
            repository,
            File.createTempFile("qcb", "backup").parentFile!!,
            coverStore,
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `setTheme updates the preference`() = runTest {
        vm.setTheme("Catppuccin")
        assertEquals("Catppuccin", prefs.userPreferences.first().themeName)
    }

    @Test
    fun `setDarkMode updates the preference`() = runTest {
        vm.setDarkMode(true)
        assertTrue(prefs.userPreferences.first().isDarkMode)
    }

    @Test
    fun `exportBackup produces a json file`() = runTest {
        vm.exportBackup()
        assertNotNull(vm.exportedFile.value)
        assertTrue(vm.exportedFile.value!!.readText().contains("recipes"))
    }

    @Test
    fun `importBackup loads recipes and reports success`() = runTest {
        val json = """{"version":1,"recipes":[{"title":"X","ingredients":["a"],"steps":["s"],"cuisine":"Thai","sourceUrl":null}]}"""
        vm.importBackup(json)
        assertTrue(vm.importResult.value == true)
        assertEquals(1, repository.current().size)
        assertEquals("X", repository.current().first().title)
    }

    @Test
    fun `importBackup clears old covers and re-downloads restored ones`() = runTest {
        val json = """{"version":1,"recipes":[{"title":"X","ingredients":["a"],"steps":["s"],"cuisine":"Thai","sourceUrl":null,"imageUrl":"https://example.com/x.jpg"}]}"""
        vm.importBackup(json)
        assertEquals(1, coverStore.clearCount)
        assertEquals(listOf("https://example.com/x.jpg"), coverStore.savedUrls)
        assertEquals("/fake/covers/1.img", repository.current().first().localCoverPath)
    }
}
