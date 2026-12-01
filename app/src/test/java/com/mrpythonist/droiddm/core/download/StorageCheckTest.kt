package com.mrpythonist.droiddm.core.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Free-space gate (Phase 10). The engine checks free space before
 * writing a byte, through [DownloadEngine.isSpaceSufficient]. On the
 * JVM the real free-space read is an Android stub, so the engine
 * level path cannot be driven here — but the decision itself is pure
 * and this is where it is pinned down: the 1 MiB margin, the exact
 * boundary, and the zero-byte edge.
 */
class StorageCheckTest {

    private val oneMiB = 1024L * 1024L

    @Test
    fun `plenty of space is sufficient`() {
        assertTrue(DownloadEngine.isSpaceSufficient(freeBytes = 10 * oneMiB, requiredBytes = 5 * oneMiB))
    }

    @Test
    fun `exactly required plus the margin is sufficient`() {
        assertTrue(DownloadEngine.isSpaceSufficient(freeBytes = 5 * oneMiB + oneMiB, requiredBytes = 5 * oneMiB))
    }

    @Test
    fun `one byte under the margin is insufficient`() {
        assertFalse(
            DownloadEngine.isSpaceSufficient(
                freeBytes = 5 * oneMiB + oneMiB - 1,
                requiredBytes = 5 * oneMiB,
            ),
        )
    }

    @Test
    fun `zero free space is insufficient for any file`() {
        assertFalse(DownloadEngine.isSpaceSufficient(freeBytes = 0, requiredBytes = 1))
    }

    @Test
    fun `a zero byte file still needs the margin`() {
        assertFalse(DownloadEngine.isSpaceSufficient(freeBytes = oneMiB - 1, requiredBytes = 0))
        assertTrue(DownloadEngine.isSpaceSufficient(freeBytes = oneMiB, requiredBytes = 0))
    }

    @Test
    fun `a huge file against a small disk is insufficient`() {
        assertFalse(
            DownloadEngine.isSpaceSufficient(
                freeBytes = 100 * oneMiB,
                requiredBytes = 4L * 1024L * 1024L * 1024L,
            ),
        )
    }
}
