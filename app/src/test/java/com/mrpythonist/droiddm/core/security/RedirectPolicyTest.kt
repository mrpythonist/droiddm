package com.mrpythonist.droiddm.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RedirectPolicyTest {

    @Test
    fun `absolute https redirect to another host is followed`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            "https://cdn.example.net/file.mp4",
            0,
        )
        assertEquals(
            RedirectPolicy.Decision.Follow("https://cdn.example.net/file.mp4"),
            decision,
        )
    }

    @Test
    fun `relative location is resolved against the current url`() {
        val decision = RedirectPolicy.next(
            "https://example.com/a/file.mp4",
            "/b/file.mp4",
            0,
        )
        assertEquals(
            RedirectPolicy.Decision.Follow("https://example.com/b/file.mp4"),
            decision,
        )
    }

    @Test
    fun `http to https upgrade is followed`() {
        val decision = RedirectPolicy.next(
            "http://example.com/file.mp4",
            "https://example.com/file.mp4",
            0,
        )
        assertEquals(
            RedirectPolicy.Decision.Follow("https://example.com/file.mp4"),
            decision,
        )
    }

    @Test
    fun `https to http downgrade is refused`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            "http://example.com/file.mp4",
            0,
        )
        assertTrue(decision is RedirectPolicy.Decision.Refuse)
        val reason = (decision as RedirectPolicy.Decision.Refuse).reason
        assertTrue(reason.contains("insecure"))
    }

    @Test
    fun `redirect to a non http scheme is refused`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            "file:///etc/passwd",
            0,
        )
        assertTrue(decision is RedirectPolicy.Decision.Refuse)
    }

    @Test
    fun `redirect to a javascript url is refused`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            "javascript:alert(1)",
            0,
        )
        assertTrue(decision is RedirectPolicy.Decision.Refuse)
    }

    @Test
    fun `redirect to a url with embedded credentials is refused`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            "https://user:pass@evil.example.com/file.mp4",
            0,
        )
        assertTrue(decision is RedirectPolicy.Decision.Refuse)
    }

    @Test
    fun `redirect to a bare host with no file path is refused`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            "https://other.example.com/",
            0,
        )
        assertTrue(decision is RedirectPolicy.Decision.Refuse)
    }

    @Test
    fun `missing location is refused`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            null,
            0,
        )
        assertTrue(decision is RedirectPolicy.Decision.Refuse)
    }

    @Test
    fun `too many hops are refused`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            "https://example.com/other.mp4",
            RedirectPolicy.MAX_HOPS,
        )
        assertTrue(decision is RedirectPolicy.Decision.Refuse)
    }

    @Test
    fun `one hop below the cap is still followed`() {
        val decision = RedirectPolicy.next(
            "https://example.com/file.mp4",
            "https://example.com/other.mp4",
            RedirectPolicy.MAX_HOPS - 1,
        )
        assertEquals(
            RedirectPolicy.Decision.Follow("https://example.com/other.mp4"),
            decision,
        )
    }

    @Test
    fun `redirect status codes are the 3xx set`() {
        for (code in listOf(301, 302, 303, 307, 308)) {
            assertTrue(RedirectPolicy.isRedirect(code))
        }
        for (code in listOf(200, 206, 304, 404, 500)) {
            assertTrue(!RedirectPolicy.isRedirect(code))
        }
    }
}
