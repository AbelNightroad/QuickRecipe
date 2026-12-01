package com.github.abelnightroad.data.update

import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    private fun releaseJson(
        tag: String,
        assets: String = """[{"name":"QuickCook.apk","browser_download_url":"https://example.com/app.apk"}]""",
        notes: String = "Bug fixes",
    ): String = """{"tag_name":"$tag","body":"$notes","assets":$assets}"""

    private fun checker(json: String) = UpdateChecker { json }

    @Test
    fun `newer release with v prefix is available`() = runTest {
        val result = checker(releaseJson("v1.4")).check("1.3")

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        result as UpdateCheckResult.UpdateAvailable
        assertEquals("1.4", result.version)
        assertEquals("https://example.com/app.apk", result.apkUrl)
        assertEquals("Bug fixes", result.notes)
    }

    @Test
    fun `tag without v prefix is available`() = runTest {
        val result = checker(releaseJson("1.4")).check("1.3")

        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        assertEquals("1.4", (result as UpdateCheckResult.UpdateAvailable).version)
    }

    @Test
    fun `segments compare numerically not lexically`() = runTest {
        assertTrue(checker(releaseJson("v1.10")).check("1.9") is UpdateCheckResult.UpdateAvailable)
        assertTrue(checker(releaseJson("v1.9")).check("1.10") is UpdateCheckResult.UpToDate)
    }

    @Test
    fun `same version is up to date`() = runTest {
        assertTrue(checker(releaseJson("v1.3")).check("1.3") is UpdateCheckResult.UpToDate)
    }

    @Test
    fun `older release is up to date`() = runTest {
        assertTrue(checker(releaseJson("v1.2")).check("1.3") is UpdateCheckResult.UpToDate)
    }

    @Test
    fun `missing apk asset fails`() = runTest {
        val result = checker(releaseJson("v1.4", assets = "[]")).check("1.3")

        assertEquals(UpdateCheckResult.Failed, result)
    }

    @Test
    fun `missing tag fails`() = runTest {
        val result = checker("""{"assets":[{"name":"a.apk","browser_download_url":"https://x/a.apk"}]}""")
            .check("1.3")

        assertEquals(UpdateCheckResult.Failed, result)
    }

    @Test
    fun `http failure fails`() = runTest {
        val checker = UpdateChecker { throw IOException("offline") }

        assertEquals(UpdateCheckResult.Failed, checker.check("1.3"))
    }

    @Test
    fun `malformed body fails`() = runTest {
        assertEquals(UpdateCheckResult.Failed, checker("<html>404</html>").check("1.3"))
    }
}
