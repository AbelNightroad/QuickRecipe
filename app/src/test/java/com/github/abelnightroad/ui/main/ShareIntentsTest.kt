package com.github.abelnightroad.ui.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareIntentsTest {

    @Test
    fun `a bare url is extracted as-is`() {
        assertEquals(
            "https://example.com/recipe",
            extractUrlFromSharedText("https://example.com/recipe"),
        )
    }

    @Test
    fun `a url mid-sentence loses its trailing punctuation`() {
        assertEquals(
            "https://example.com/recipe",
            extractUrlFromSharedText("Check this out: https://example.com/recipe. Enjoy!"),
        )
    }

    @Test
    fun `only the first url wins`() {
        assertEquals(
            "https://a.com/1",
            extractUrlFromSharedText("https://a.com/1 or https://b.com/2"),
        )
    }

    @Test
    fun `http urls are accepted`() {
        assertEquals(
            "http://example.com/x",
            extractUrlFromSharedText("http://example.com/x"),
        )
    }

    @Test
    fun `closing brackets and quotes are stripped`() {
        assertEquals(
            "https://example.com/x",
            extractUrlFromSharedText("see (https://example.com/x)"),
        )
        assertEquals(
            "https://example.com/x",
            extractUrlFromSharedText("'https://example.com/x'"),
        )
    }

    @Test
    fun `text without a url yields null`() {
        assertNull(extractUrlFromSharedText("no link here"))
        assertNull(extractUrlFromSharedText(""))
        assertNull(extractUrlFromSharedText("https://"))
    }
}
