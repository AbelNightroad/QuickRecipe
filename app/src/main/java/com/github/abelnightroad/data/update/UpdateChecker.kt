package com.github.abelnightroad.data.update

import com.github.abelnightroad.data.net.fetchHtml as httpFetchHtml
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val version: String, val apkUrl: String, val notes: String) : UpdateCheckResult
    data object Failed : UpdateCheckResult
}

/**
 * Checks the QuickRecipe GitHub releases for a newer APK.
 *
 * Network, HTTP and parse errors all map to [UpdateCheckResult.Failed] so the
 * caller can stay silent. Versions compare numerically per segment
 * (`1.4` < `1.10`, not string order). Requires a public repo — GitHub returns
 * 404 unauthenticated for private ones.
 */
class UpdateChecker(
    private val fetch: suspend (String) -> String = { url ->
        httpFetchHtml(
            url,
            headers = mapOf("User-Agent" to "QuickCooking", "Accept" to "application/vnd.github+json"),
        )
    },
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(currentVersionName: String): UpdateCheckResult = runCatching {
        val release = json.decodeFromString<Release>(fetch(RELEASES_URL))
        val tag = release.tagName?.removePrefix("v")?.takeIf { it.isNotBlank() }
            ?: return@runCatching UpdateCheckResult.Failed
        val apkUrl = release.assets
            .firstOrNull { it.name?.endsWith(".apk", ignoreCase = true) == true }
            ?.downloadUrl ?: return@runCatching UpdateCheckResult.Failed
        if (compareVersions(tag, currentVersionName.removePrefix("v")) > 0) {
            UpdateCheckResult.UpdateAvailable(tag, apkUrl, release.body.orEmpty().trim())
        } else {
            UpdateCheckResult.UpToDate
        }
    }.getOrElse { UpdateCheckResult.Failed }

    @Serializable
    private data class Release(
        @SerialName("tag_name") val tagName: String? = null,
        val body: String? = null,
        val assets: List<Asset> = emptyList(),
    )

    @Serializable
    private data class Asset(
        val name: String? = null,
        @SerialName("browser_download_url") val downloadUrl: String? = null,
    )

    companion object {
        const val RELEASES_URL = "https://api.github.com/repos/AbelNightroad/QuickRecipe/releases/latest"

        /** Numeric per-segment compare; missing or unparsable segments count as 0. */
        private fun compareVersions(a: String, b: String): Int {
            val left = a.split('.').map { it.toIntOrNull() ?: 0 }
            val right = b.split('.').map { it.toIntOrNull() ?: 0 }
            for (i in 0 until maxOf(left.size, right.size)) {
                val diff = left.getOrElse(i) { 0 } - right.getOrElse(i) { 0 }
                if (diff != 0) return diff.compareTo(0)
            }
            return 0
        }
    }
}
