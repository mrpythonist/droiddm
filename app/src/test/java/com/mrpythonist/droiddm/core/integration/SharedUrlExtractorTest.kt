package com.mrpythonist.droiddm.core.integration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [SharedUrlExtractor]: links are pulled out of shared
 * sentences, trailing punctuation from the sentence is not kept as
 * part of the link, and text with no link yields nothing.
 */
class SharedUrlExtractorTest {

    @Test
    fun `bare url is extracted`() {
        assertEquals(
            listOf("https://example.com/file.mp4"),
            SharedUrlExtractor.extractUrls("https://example.com/file.mp4"),
        )
    }

    @Test
    fun `url inside a sentence is extracted`() {
        assertEquals(
            listOf("https://example.com/file.mp4"),
            SharedUrlExtractor.extractUrls(
                "Check this out https://example.com/file.mp4, it is great",
            ),
        )
    }

    @Test
    fun `trailing full stop is not part of the url`() {
        assertEquals(
            listOf("https://example.com/file.mp4"),
            SharedUrlExtractor.extractUrls(
                "Download it here: https://example.com/file.mp4.",
            ),
        )
    }

    @Test
    fun `trailing closing bracket and quote are not part of the url`() {
        assertEquals(
            listOf("https://example.com/file.mp4"),
            SharedUrlExtractor.extractUrls(
                "(see https://example.com/file.mp4)",
            ),
        )
        assertEquals(
            listOf("https://example.com/file.mp4"),
            SharedUrlExtractor.extractUrls(
                "\"https://example.com/file.mp4\"",
            ),
        )
    }

    @Test
    fun `multiple urls come back in order`() {
        assertEquals(
            listOf("https://a.example.com/one.mp3", "http://b.example.com/two.pdf"),
            SharedUrlExtractor.extractUrls(
                "first https://a.example.com/one.mp3 then http://b.example.com/two.pdf",
            ),
        )
    }

    @Test
    fun `duplicate urls are kept once`() {
        assertEquals(
            listOf("https://example.com/file.mp4"),
            SharedUrlExtractor.extractUrls(
                "https://example.com/file.mp4 and again https://example.com/file.mp4",
            ),
        )
    }

    @Test
    fun `text with no url yields nothing`() {
        assertTrue(SharedUrlExtractor.extractUrls("just some words").isEmpty())
        assertTrue(SharedUrlExtractor.extractUrls("").isEmpty())
        assertTrue(SharedUrlExtractor.extractUrls(null).isEmpty())
    }

    @Test
    fun `firstUrl returns the first link or null`() {
        assertEquals(
            "https://a.example.com/one.mp3",
            SharedUrlExtractor.firstUrl(
                "first https://a.example.com/one.mp3 then http://b.example.com/two.pdf",
            ),
        )
        assertNull(SharedUrlExtractor.firstUrl("no link here"))
    }
}
