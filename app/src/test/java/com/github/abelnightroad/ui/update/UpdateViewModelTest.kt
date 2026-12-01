package com.github.abelnightroad.ui.update

import com.github.abelnightroad.data.settings.FakeUserPreferencesRepository
import com.github.abelnightroad.data.settings.UserPreferences
import com.github.abelnightroad.data.update.UpdateCheckResult
import com.github.abelnightroad.data.update.UpdateChecker
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val now = 1_700_000_000_000L
    private val day = 24L * 60 * 60 * 1000
    private var installed: File? = null
    private val downloads = mutableListOf<String>()

    @Before
    fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(
        result: UpdateCheckResult,
        prefs: FakeUserPreferencesRepository = FakeUserPreferencesRepository(),
    ): UpdateViewModel = UpdateViewModel(
        prefs = prefs,
        currentVersion = "1.3",
        cacheDir = tempFolder.root,
        install = { installed = it },
        checker = UpdateChecker {
            when (result) {
                UpdateCheckResult.Failed -> throw IOException("offline")
                UpdateCheckResult.UpToDate ->
                    """{"tag_name":"v1.3","assets":[{"name":"a.apk","browser_download_url":"https://x/a.apk"}]}"""
                is UpdateCheckResult.UpdateAvailable ->
                    """{"tag_name":"v${result.version}","body":"${result.notes}","assets":[
                        {"name":"QuickCook.apk","browser_download_url":"${result.apkUrl}"}]}"""
            }
        },
        download = { url, file ->
            downloads += url
            file.parentFile?.mkdirs()
            file.writeText("apk")
        },
        now = { now },
    )

    private fun availableResult() =
        UpdateCheckResult.UpdateAvailable("1.4", "https://example.com/app.apk", "Fixes")

    @Test
    fun `startup check is throttled for 15 days`() = runTest {
        val prefs = FakeUserPreferencesRepository(UserPreferences(lastUpdateCheck = now - day))
        val v = vm(availableResult(), prefs)

        v.checkForUpdates(force = false)

        assertEquals(UpdateState.Idle, v.state.value)
        assertEquals(now - day, prefs.userPreferences.first().lastUpdateCheck)
    }

    @Test
    fun `startup check runs when the throttle expired`() = runTest {
        val prefs = FakeUserPreferencesRepository(UserPreferences(lastUpdateCheck = now - 16 * day))
        val v = vm(availableResult(), prefs)

        v.checkForUpdates(force = false)

        assertEquals(UpdateState.Available("1.4", "https://example.com/app.apk", "Fixes"), v.state.value)
        assertEquals(now, prefs.userPreferences.first().lastUpdateCheck)
    }

    @Test
    fun `force check ignores the throttle`() = runTest {
        val prefs = FakeUserPreferencesRepository(UserPreferences(lastUpdateCheck = now))
        val v = vm(availableResult(), prefs)

        v.checkForUpdates(force = true)

        assertTrue(v.state.value is UpdateState.Available)
    }

    @Test
    fun `dismiss closes the prompt without re-checking`() = runTest {
        val v = vm(availableResult())

        v.checkForUpdates(force = true)
        v.dismiss()

        assertEquals(UpdateState.Dismissed, v.state.value)
    }

    @Test
    fun `forced check with no update reports up to date then clears`() = runTest {
        val v = vm(UpdateCheckResult.UpToDate)

        v.checkForUpdates(force = true)
        assertEquals(UpdateState.UpToDate, v.state.value)

        v.clearUpToDate()
        assertEquals(UpdateState.Idle, v.state.value)
    }

    @Test
    fun `startup check failure stays silent`() = runTest {
        val v = vm(UpdateCheckResult.Failed)

        v.checkForUpdates(force = false)

        assertEquals(UpdateState.Idle, v.state.value)
    }

    @Test
    fun `download streams the apk and fires the install intent`() = runTest {
        val v = vm(availableResult())
        v.checkForUpdates(force = true)

        v.downloadAndInstall()

        assertEquals(listOf("https://example.com/app.apk"), downloads)
        assertEquals(File(File(tempFolder.root, "updates"), "quickcook-1.4.apk"), installed)
        assertEquals("apk", installed?.readText())
        assertEquals(UpdateState.Dismissed, v.state.value)
    }

    @Test
    fun `download failure returns to idle`() = runTest {
        val v = UpdateViewModel(
            prefs = FakeUserPreferencesRepository(),
            currentVersion = "1.3",
            cacheDir = tempFolder.root,
            install = { installed = it },
            checker = UpdateChecker {
                """{"tag_name":"v1.4","assets":[{"name":"a.apk","browser_download_url":"https://x/a.apk"}]}"""
            },
            download = { _, _ -> throw IOException("offline") },
            now = { now },
        )
        v.checkForUpdates(force = true)

        v.downloadAndInstall()

        assertEquals(UpdateState.Idle, v.state.value)
    }
}
