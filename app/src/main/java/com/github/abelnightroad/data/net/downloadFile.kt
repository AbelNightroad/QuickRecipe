package com.github.abelnightroad.data.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val DEFAULT_TIMEOUT_MS = 15_000

/** Streams [url] into [target] on the IO dispatcher with connect/read timeouts. */
suspend fun downloadFile(url: String, target: File, timeoutMs: Int = DEFAULT_TIMEOUT_MS): Unit =
    withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        try {
            connection.inputStream.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            connection.disconnect()
        }
    }
