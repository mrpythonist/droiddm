package com.mrpythonist.droiddm.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlRedactorTest {

    @Test
    fun `query and fragment are dropped`() {
        assertEquals(
            "https://example.com/file.mp4?redacted",
            UrlRedactor.redactUrl("https://example.com/file.mp4?token=abc123&x=1#part"),
        )
    }

    @Test
    fun `url without a query is kept with a marker`() {
        assertEquals(
            "https://example.com/file.mp4?redacted",
            UrlRedactor.redactUrl("https://example.com/file.mp4"),
        )
    }

    @Test
    fun `scheme and host are lowercased`() {
        assertEquals(
            "https://example.com/file.mp4?redacted",
            UrlRedactor.redactUrl("HTTPS://EXAMPLE.COM/file.mp4?token=abc"),
        )
    }

    @Test
    fun `unparseable input becomes a plain label`() {
        assertEquals("a link", UrlRedactor.redactUrl("not a url at all"))
        assertEquals("a link", UrlRedactor.redactUrl(""))
    }

    @Test
    fun `scrub replaces a url inside an error message`() {
        val scrubbed = UrlRedactor.scrubText(
            "Failed to connect to https://example.com/file.mp4?token=secret123",
        )
        assertEquals(
            "Failed to connect to https://example.com/file.mp4?redacted",
            scrubbed,
        )
        assertFalse(scrubbed.contains("secret123"))
    }

    @Test
    fun `scrub leaves text without a url unchanged`() {
        assertEquals(
            "The connection broke.",
            UrlRedactor.scrubText("The connection broke."),
        )
    }

    @Test
    fun `scrub handles several urls`() {
        val scrubbed = UrlRedactor.scrubText(
            "from https://a.example.com/x?a=1 to https://b.example.com/y?b=2",
        )
        assertTrue(scrubbed.contains("https://a.example.com/x?redacted"))
        assertTrue(scrubbed.contains("https://b.example.com/y?redacted"))
        assertFalse(scrubbed.contains("a=1"))
        assertFalse(scrubbed.contains("b=2"))
    }
}
