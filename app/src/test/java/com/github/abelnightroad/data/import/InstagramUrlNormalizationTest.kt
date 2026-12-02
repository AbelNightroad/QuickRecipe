package com.github.abelnightroad.data.import

import org.junit.Assert.assertEquals
import org.junit.Test

class InstagramUrlNormalizationTest {

    @Test
    fun `reel url with tracking params is canonicalized`() {
        assertEquals(
            "https://www.instagram.com/reel/ABC123/",
            normalizeInstagramUrl("https://www.instagram.com/reel/ABC123/?igsh=xyz&utm_source=share"),
        )
    }

    @Test
    fun `fragment is dropped too`() {
        assertEquals(
            "https://www.instagram.com/reel/ABC123/",
            normalizeInstagramUrl("https://www.instagram.com/reel/ABC123/#comment-1"),
        )
    }

    @Test
    fun `http and host variants are canonicalized`() {
        assertEquals(
            "https://www.instagram.com/reel/ABC/",
            normalizeInstagramUrl("http://instagram.com/reel/ABC"),
        )
        assertEquals(
            "https://www.instagram.com/reel/ABC/",
            normalizeInstagramUrl("https://m.instagram.com/reel/ABC/"),
        )
        assertEquals(
            "https://www.instagram.com/p/XYZ/",
            normalizeInstagramUrl("https://instagr.am/p/XYZ/?utm_medium=copy_link"),
        )
    }

    @Test
    fun `tv posts are canonicalized`() {
        assertEquals(
            "https://www.instagram.com/tv/DEF456/",
            normalizeInstagramUrl("https://www.instagram.com/tv/DEF456/?hl=en"),
        )
    }

    @Test
    fun `embedded and sub paths keep only the post pair`() {
        assertEquals(
            "https://www.instagram.com/reel/ABC/",
            normalizeInstagramUrl("https://www.instagram.com/reel/ABC/embed/"),
        )
    }

    @Test
    fun `non-instagram urls pass through trimmed`() {
        assertEquals(
            "https://example.com/recipe?a=1",
            normalizeInstagramUrl("  https://example.com/recipe?a=1  "),
        )
    }

    @Test
    fun `profile and story paths pass through unchanged`() {
        assertEquals(
            "https://www.instagram.com/someuser/?hl=en",
            normalizeInstagramUrl("https://www.instagram.com/someuser/?hl=en"),
        )
        assertEquals(
            "https://www.instagram.com/stories/someuser/12345/",
            normalizeInstagramUrl("https://www.instagram.com/stories/someuser/12345/"),
        )
    }

    @Test
    fun `unparseable input returns trimmed`() {
        assertEquals("not a url", normalizeInstagramUrl("  not a url  "))
        assertEquals("", normalizeInstagramUrl(""))
    }
}
