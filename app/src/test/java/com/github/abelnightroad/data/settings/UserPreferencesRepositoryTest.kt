package com.github.abelnightroad.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import org.junit.Assert.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class UserPreferencesRepositoryTest {

    private val tempFolder = TemporaryFolder()
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: UserPreferencesRepository

    @Before
    fun setup() {
        tempFolder.create()
        val file = tempFolder.newFile("prefs.preferences_pb")
        dataStore = PreferenceDataStoreFactory.create { file }
        repository = UserPreferencesRepository(dataStore)
    }

    @After
    fun tearDown() {
        tempFolder.delete()
    }

    @Test
    fun `defaults are Nord and light mode`() = runTest {
        repository.userPreferences.test {
            val prefs = awaitItem()
            assertEquals("Nord", prefs.themeName)
            assertEquals(false, prefs.isDarkMode)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `setTheme and setDarkMode update the flow`() = runTest {
        repository.userPreferences.test {
            awaitItem() // defaults
            repository.setTheme("Catppuccin")
            repository.setDarkMode(true)
            val updated = awaitItem()
            assertEquals("Catppuccin", updated.themeName)
            assertEquals(true, updated.isDarkMode)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
