package com.mrpythonist.droiddm.core.system

import com.mrpythonist.droiddm.core.download.DownloadMetadata
import com.mrpythonist.droiddm.core.download.DownloadMetadataCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Pure-logic tests for [InterruptedDownloadFinder], driven against a
 * temporary directory. A download counts as interrupted only when
 * both the partial file and its metadata sidecar are there.
 */
class InterruptedDownloadFinderTest {

    private fun writeInterrupted(dir: File, id: String, bytes: Long) {
        File(dir, "$id.partial").writeBytes(ByteArray(bytes.toInt()) { 1 })
        val metadata = DownloadMetadata(
            url = "https://example.com/$id.bin",
            etag = null,
            totalBytes = 1000L,
            bytesDownloaded = bytes,
            fileName = "$id.bin",
        )
        File(dir, "$id.json").writeText(DownloadMetadataCodec.encode(metadata))
    }

    @Test
    fun `finds interrupted downloads with partial and sidecar`() {
        val dir = Files.createTempDirectory("droiddm-finder").toFile()
        try {
            writeInterrupted(dir, "aaa", 400)
            writeInterrupted(dir, "bbb", 700)
            val found = InterruptedDownloadFinder.find(dir)
            assertEquals(2, found.size)
            assertEquals(
                setOf("aaa.bin", "bbb.bin"),
                found.map { it.fileName }.toSet(),
            )
            assertEquals(400L, found.first { it.fileName == "aaa.bin" }.bytesDownloaded)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a sidecar without a partial file is not interrupted`() {
        val dir = Files.createTempDirectory("droiddm-finder").toFile()
        try {
            val metadata = DownloadMetadata(
                url = "https://example.com/aaa.bin",
                etag = null,
                totalBytes = 1000L,
                bytesDownloaded = 400L,
                fileName = "aaa.bin",
            )
            File(dir, "aaa.json").writeText(DownloadMetadataCodec.encode(metadata))
            assertTrue(InterruptedDownloadFinder.find(dir).isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a partial file without a sidecar is not interrupted`() {
        val dir = Files.createTempDirectory("droiddm-finder").toFile()
        try {
            File(dir, "aaa.partial").writeBytes(ByteArray(400) { 1 })
            assertTrue(InterruptedDownloadFinder.find(dir).isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a corrupt sidecar is skipped, the rest survive`() {
        val dir = Files.createTempDirectory("droiddm-finder").toFile()
        try {
            writeInterrupted(dir, "aaa", 400)
            File(dir, "bbb.partial").writeBytes(ByteArray(100) { 1 })
            File(dir, "bbb.json").writeText("not json")
            val found = InterruptedDownloadFinder.find(dir)
            assertEquals(listOf("aaa.bin"), found.map { it.fileName })
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `a missing directory finds nothing`() {
        val dir = File(Files.createTempDirectory("droiddm-finder").toFile(), "nope")
        assertTrue(InterruptedDownloadFinder.find(dir).isEmpty())
    }
}
