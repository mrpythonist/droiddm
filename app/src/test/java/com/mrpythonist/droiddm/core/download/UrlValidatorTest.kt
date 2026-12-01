package com.mrpythonist.droiddm.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [UrlValidator]. No Android classes.
 */
class UrlValidatorTest {

    @Test
    fun `plain http link is valid`() {
        val result = UrlValidator.validate("http://example.com/files/report.pdf")
        assertEquals(
            UrlValidator.Result.Valid("http://example.com/files/report.pdf"),
            result,
        )
    }

    @Test
    fun `https link with query is valid`() {
        val result = UrlValidator.validate("https://cdn.example.com/f.mp4?token=abc&x=1")
        assertEquals(
            UrlValidator.Result.Valid("https://cdn.example.com/f.mp4?token=abc&x=1"),
            result,
        )
    }

    @Test
    fun `scheme and host are lowercased`() {
        val result = UrlValidator.validate("HTTPS://EXAMPLE.COM/File.PDF")
        assertEquals(
            UrlValidator.Result.Valid("https://example.com/File.PDF"),
            result,
        )
    }

    @Test
    fun `fragment is stripped`() {
        val result = UrlValidator.validate("https://example.com/f.pdf#page=2")
        assertEquals(UrlValidator.Result.Valid("https://example.com/f.pdf"), result)
    }

    @Test
    fun `port is kept`() {
        val result = UrlValidator.validate("https://example.com:8443/f.zip")
        assertEquals(UrlValidator.Result.Valid("https://example.com:8443/f.zip"), result)
    }

    @Test
    fun `blank link is invalid`() {
        assertTrue(UrlValidator.validate("   ") is UrlValidator.Result.Invalid)
    }

    @Test
    fun `file scheme is invalid`() {
        val result = UrlValidator.validate("file:///sdcard/secret.pdf")
        assertTrue(result is UrlValidator.Result.Invalid)
    }

    @Test
    fun `javascript scheme is invalid`() {
        assertTrue(UrlValidator.validate("javascript:alert(1)") is UrlValidator.Result.Invalid)
    }

    @Test
    fun `intent scheme is invalid`() {
        assertTrue(
            UrlValidator.validate("intent://example.com#Intent;scheme=https;end")
                is UrlValidator.Result.Invalid,
        )
    }

    @Test
    fun `missing host is invalid`() {
        assertTrue(UrlValidator.validate("https:///files/f.pdf") is UrlValidator.Result.Invalid)
    }

    @Test
    fun `embedded credentials are invalid`() {
        assertTrue(
            UrlValidator.validate("https://user:pass@example.com/f.pdf")
                is UrlValidator.Result.Invalid,
        )
    }

    @Test
    fun `link with a space is invalid`() {
        assertTrue(
            UrlValidator.validate("https://example.com/my file.pdf")
                is UrlValidator.Result.Invalid,
        )
    }

    @Test
    fun `bare host with no path is invalid`() {
        assertTrue(UrlValidator.validate("https://example.com") is UrlValidator.Result.Invalid)
        assertTrue(UrlValidator.validate("https://example.com/") is UrlValidator.Result.Invalid)
    }

    @Test
    fun `normalizedOrNull returns null for bad links`() {
        assertNull(UrlValidator.normalizedOrNull("ftp://example.com/f.pdf"))
        assertEquals(
            "https://example.com/f.pdf",
            UrlValidator.normalizedOrNull("https://example.com/f.pdf#frag"),
        )
    }
}
