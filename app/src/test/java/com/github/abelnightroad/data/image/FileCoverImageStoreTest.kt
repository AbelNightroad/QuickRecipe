package com.github.abelnightroad.data.image

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileCoverImageStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var dir: File

    private fun store(download: suspend (String) -> ByteArray): FileCoverImageStore {
        dir = tmp.newFolder("covers")
        return FileCoverImageStore(dir, download)
    }

    @Test
    fun `save writes the bytes and returns the file path`() = runBlocking {
        val store = store { "image-bytes".toByteArray() }

        val path = store.save("https://example.com/pic.jpg")

        assertNotNull(path)
        assertTrue(path!!.endsWith(".jpg"))
        assertEquals("image-bytes", File(path).readText())
    }

    @Test
    fun `save uses the same path for the same url`() = runBlocking {
        val store = store { "v1".toByteArray() }

        val first = store.save("https://example.com/pic.jpg")
        val second = store.save("https://example.com/pic.jpg")

        assertEquals(first, second)
        assertEquals(1, dir.listFiles()!!.size)
    }

    @Test
    fun `save strips query strings and falls back to img extension`() = runBlocking {
        val store = store { "b".toByteArray() }

        assertTrue(store.save("https://example.com/pic.png?w=100")!!.endsWith(".png"))
        assertTrue(store.save("https://example.com/pic")!!.endsWith(".img"))
    }

    @Test
    fun `save returns null when the download fails`() = runBlocking {
        val store = store { error("network down") }

        assertNull(store.save("https://example.com/pic.jpg"))
    }

    @Test
    fun `save returns null for empty content and writes no file`() = runBlocking {
        val store = store { ByteArray(0) }

        assertNull(store.save("https://example.com/pic.jpg"))
        assertEquals(0, dir.listFiles()!!.size)
    }

    @Test
    fun `delete removes the file and tolerates null or missing paths`() = runBlocking {
        val store = store { "b".toByteArray() }
        val path = store.save("https://example.com/pic.jpg")!!

        store.delete(path)
        assertFalse(File(path).exists())

        store.delete(null)
        store.delete("")
        store.delete("/does/not/exist.jpg")
    }

    @Test
    fun `clear removes every stored file`() = runBlocking {
        val store = store { "b".toByteArray() }
        store.save("https://example.com/a.jpg")
        store.save("https://example.com/b.jpg")
        assertEquals(2, dir.listFiles()!!.size)

        store.clear()

        assertEquals(0, dir.listFiles()!!.size)
    }
}
