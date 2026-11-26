package com.github.abelnightroad.data.image

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private const val MAX_BYTES = 10 * 1024 * 1024
private const val TIMEOUT_MS = 10_000

/**
 * Stores recipe cover images locally so displaying them never needs a
 * network call once the recipe is saved.
 */
interface CoverImageStore {
    /** Downloads [url] and stores it; returns the absolute file path, or null on failure. */
    suspend fun save(url: String): String?

    /** Deletes the file at [path]; no-op for null/blank/missing. */
    fun delete(path: String?)

    /** Removes every stored cover (used when the collection is replaced by a backup import). */
    fun clear()
}

class FileCoverImageStore(
    private val coversDir: File,
    private val download: suspend (String) -> ByteArray = { downloadBytes(it) },
) : CoverImageStore {

    init {
        coversDir.mkdirs()
    }

    override suspend fun save(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = download(url)
            if (bytes.isEmpty()) return@runCatching null
            val file = File(coversDir, "${sha1(url)}${extensionFor(url)}")
            file.writeBytes(bytes)
            file.absolutePath
        }.getOrNull()
    }

    override fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).takeIf { it.exists() }?.delete() }
    }

    override fun clear() {
        coversDir.listFiles()?.forEach { runCatching { it.delete() } }
    }
}

private fun sha1(url: String): String =
    MessageDigest.getInstance("SHA-1")
        .digest(url.toByteArray())
        .joinToString("") { "%02x".format(it) }

private fun extensionFor(url: String): String {
    val ext = url.substringBefore('?').substringAfterLast('.', "").lowercase()
    return if (ext in setOf("jpg", "jpeg", "png", "webp", "gif")) ".$ext" else ".img"
}

private fun downloadBytes(url: String): ByteArray {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = TIMEOUT_MS
    connection.readTimeout = TIMEOUT_MS
    try {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        connection.inputStream.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > MAX_BYTES) error("Cover image exceeds $MAX_BYTES bytes.")
                out.write(buffer, 0, read)
            }
        }
        return out.toByteArray()
    } finally {
        connection.disconnect()
    }
}
