package com.mrpythonist.droiddm.core.download

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [FileNameResolver] and [MimeTypeResolver].
 * No Android classes.
 */
class FileNameResolverTest {

    @Test
    fun `content disposition wins over the url`() {
        assertEquals(
            "Annual Report.pdf",
            FileNameResolver.resolve(
                "https://example.com/download?id=42",
                "attachment; filename=\"Annual Report.pdf\"",
                "application/pdf",
            ),
        )
    }

    @Test
    fun `rfc5987 filename star wins over plain filename`() {
        assertEquals(
            "€ rates.pdf",
            FileNameResolver.resolve(
                "https://example.com/dl",
                "attachment; filename=\"wrong.pdf\"; filename*=UTF-8''%E2%82%AC%20rates.pdf",
                null,
            ),
        )
    }

    @Test
    fun `url last segment is used when no header`() {
        assertEquals(
            "song.mp3",
            FileNameResolver.resolve(
                "https://cdn.example.com/music/song.mp3?token=abc",
                null,
                null,
            ),
        )
    }

    @Test
    fun `percent encoded url name is decoded`() {
        assertEquals(
            "my file.pdf",
            FileNameResolver.resolve("https://example.com/my%20file.pdf", null, null),
        )
    }

    @Test
    fun `fallback name gets extension from mime type`() {
        assertEquals(
            "download.pdf",
            FileNameResolver.resolve(
                "https://example.com/download?id=9",
                null,
                "application/pdf; charset=binary",
            ),
        )
    }

    @Test
    fun `extension is added when the url name has none`() {
        assertEquals(
            "video.mp4",
            FileNameResolver.resolve("https://example.com/video", null, "video/mp4"),
        )
    }

    @Test
    fun `server mime type wins over the url extension`() {
        // URL says .bin, server says it is a PDF: trust the server.
        assertEquals(
            "file.pdf",
            FileNameResolver.resolve("https://example.com/file.bin", null, "application/pdf"),
        )
    }

    @Test
    fun `fallback is plain download with no clues`() {
        assertEquals(
            "download",
            FileNameResolver.resolve("https://example.com/download?id=9", null, null),
        )
    }

    @Test
    fun `path separators in a server name are sanitised`() {
        assertEquals(
            "a_b_c.pdf",
            FileNameResolver.sanitize("a/b\\c.pdf"),
        )
    }

    @Test
    fun `leading dots are stripped`() {
        assertEquals("hidden.pdf", FileNameResolver.sanitize("...hidden.pdf"))
        assertEquals("download", FileNameResolver.sanitize(".."))
    }

    @Test
    fun `dot dot in a name is not a traversal`() {
        assertFalse(FileNameResolver.isSafeFileName("../evil.pdf"))
        assertFalse(FileNameResolver.isSafeFileName("a/b.pdf"))
        assertTrue(FileNameResolver.isSafeFileName("report (1).pdf"))
    }

    @Test
    fun `safe destination refuses to escape the directory`() {
        val dir = File("/tmp/droiddm-test-downloads")
        assertNull(FileNameResolver.safeDestination(dir, "../evil.pdf"))
        assertNull(FileNameResolver.safeDestination(dir, "sub/file.pdf"))
        assertEquals(
            File("/tmp/droiddm-test-downloads/report.pdf"),
            FileNameResolver.safeDestination(dir, "report.pdf"),
        )
    }

    @Test
    fun `unique destination appends a counter`() {
        val dir = File(System.getProperty("java.io.tmpdir"), "droiddm-unique-test")
        dir.mkdirs()
        File(dir, "a.pdf").writeText("x")
        File(dir, "a (1).pdf").writeText("x")
        assertEquals(
            File(dir, "a (2).pdf"),
            FileNameResolver.uniqueDestination(dir, "a.pdf"),
        )
        File(dir, "a.pdf").delete()
        File(dir, "a (1).pdf").delete()
        File(dir, "a (2).pdf").delete()
    }

    @Test
    fun `mime type lookup is case insensitive and strips parameters`() {
        assertEquals("video/mp4", MimeTypeResolver.cleanMimeType("Video/MP4; charset=utf-8"))
        assertEquals("video/mp4", MimeTypeResolver.mimeTypeForExtension("MP4"))
        assertEquals("mp4", MimeTypeResolver.extensionForMimeType("video/mp4"))
        assertNull(MimeTypeResolver.cleanMimeType("not-a-mime"))
        assertNull(MimeTypeResolver.mimeTypeForExtension("unknownext"))
    }

    @Test
    fun `content disposition parsing handles bare filename`() {
        assertEquals(
            "setup.apk",
            FileNameResolver.parseContentDisposition("attachment; filename=setup.apk"),
        )
        assertNull(FileNameResolver.parseContentDisposition(null))
        assertNull(FileNameResolver.parseContentDisposition("attachment"))
    }
}
