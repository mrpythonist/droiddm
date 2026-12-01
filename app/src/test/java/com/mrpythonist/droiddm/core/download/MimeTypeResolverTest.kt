package com.mrpythonist.droiddm.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * MIME type lookups (Phase 10). [MimeTypeResolver] had no dedicated
 * tests: it was only exercised indirectly through the downloader's
 * HEAD handling. The server's Content-Type always wins over the
 * extension, so these lookups are what fills the gap when the server
 * sends nothing usable.
 */
class MimeTypeResolverTest {

    @Test
    fun `supported formats map from their extensions`() {
        assertEquals("video/mp4", MimeTypeResolver.mimeTypeForExtension("mp4"))
        assertEquals("audio/mpeg", MimeTypeResolver.mimeTypeForExtension("mp3"))
        assertEquals("audio/mp4", MimeTypeResolver.mimeTypeForExtension("m4a"))
        assertEquals("application/pdf", MimeTypeResolver.mimeTypeForExtension("pdf"))
        assertEquals("application/zip", MimeTypeResolver.mimeTypeForExtension("zip"))
        assertEquals(
            "application/vnd.android.package-archive",
            MimeTypeResolver.mimeTypeForExtension("apk"),
        )
    }

    @Test
    fun `extension lookup is case insensitive and tolerates a dot`() {
        assertEquals("video/mp4", MimeTypeResolver.mimeTypeForExtension("MP4"))
        assertEquals("video/mp4", MimeTypeResolver.mimeTypeForExtension(".mp4"))
        assertEquals("audio/mpeg", MimeTypeResolver.mimeTypeForExtension(" Mp3 "))
    }

    @Test
    fun `unknown extensions stay null instead of guessed`() {
        assertNull(MimeTypeResolver.mimeTypeForExtension("xyz"))
        assertNull(MimeTypeResolver.mimeTypeForExtension(""))
        assertNull(MimeTypeResolver.mimeTypeForExtension(null))
        assertNull(MimeTypeResolver.mimeTypeForExtension("   "))
    }

    @Test
    fun `mime type maps back to an extension`() {
        assertEquals("mp4", MimeTypeResolver.extensionForMimeType("video/mp4"))
        assertEquals("mp3", MimeTypeResolver.extensionForMimeType("audio/mpeg"))
        assertEquals("pdf", MimeTypeResolver.extensionForMimeType("application/pdf"))
        assertEquals("zip", MimeTypeResolver.extensionForMimeType("application/zip"))
    }

    @Test
    fun `first extension wins for a mime type with several spellings`() {
        // video/mp4 is both mp4 and m4v; the map keeps the first.
        assertEquals("mp4", MimeTypeResolver.extensionForMimeType("video/mp4"))
        // image/jpeg is both jpg and jpeg.
        assertEquals("jpg", MimeTypeResolver.extensionForMimeType("image/jpeg"))
    }

    @Test
    fun `unknown mime types stay null`() {
        assertNull(MimeTypeResolver.extensionForMimeType("application/x-unknown"))
        assertNull(MimeTypeResolver.extensionForMimeType(null))
        assertNull(MimeTypeResolver.extensionForMimeType(""))
    }

    @Test
    fun `clean mime type strips parameters and lowercases`() {
        assertEquals(
            "text/html",
            MimeTypeResolver.cleanMimeType("text/html; charset=utf-8"),
        )
        assertEquals("video/mp4", MimeTypeResolver.cleanMimeType("VIDEO/MP4"))
        assertEquals("application/pdf", MimeTypeResolver.cleanMimeType("  application/pdf  "))
    }

    @Test
    fun `clean mime type rejects values that are not type slash subtype`() {
        assertNull(MimeTypeResolver.cleanMimeType(null))
        assertNull(MimeTypeResolver.cleanMimeType(""))
        assertNull(MimeTypeResolver.cleanMimeType("text"))
        assertNull(MimeTypeResolver.cleanMimeType("text/"))
        assertNull(MimeTypeResolver.cleanMimeType("/plain"))
        assertNull(MimeTypeResolver.cleanMimeType("text /plain"))
        assertNull(MimeTypeResolver.cleanMimeType("text/plain extra"))
    }
}
