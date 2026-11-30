package com.github.abelnightroad.data.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private const val DEFAULT_TIMEOUT_MS = 15_000

/** Fetches [url] as text on the IO dispatcher with connect/read timeouts. */
suspend fun fetchHtml(url: String, timeoutMs: Int = DEFAULT_TIMEOUT_MS): String =
    withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
