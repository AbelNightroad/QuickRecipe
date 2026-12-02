package com.github.abelnightroad.ui.main

import android.content.Intent

/** One received `ACTION_SEND` text payload, tagged so sharing identical text twice still fires. */
data class SharedText(val text: String, val id: Long)

private val URL_TOKEN = Regex("""https?://\S+""")

/** First `http(s)://` token in the shared text, with trailing punctuation stripped. */
fun extractUrlFromSharedText(text: String): String? =
    URL_TOKEN.find(text)?.value
        ?.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '"', '\'')
        ?.takeIf { it.substringAfter("://").isNotEmpty() }

/** The shared text of an `ACTION_SEND` intent, or `null` for any other intent. */
fun sharedTextFrom(intent: Intent?): SharedText? {
    if (intent?.action != Intent.ACTION_SEND) return null
    val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }
    return text?.let { SharedText(it, System.nanoTime()) }
}
