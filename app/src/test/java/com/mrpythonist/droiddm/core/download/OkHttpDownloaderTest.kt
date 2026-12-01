package com.mrpythonist.droiddm.core.download

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Integration tests for [OkHttpDownloader] against a real HTTP server
 * running on loopback (JDK's built-in HttpServer). No external network:
 * the server serves deterministic bytes, supports Range + ETag, and
 * can be told to fail in controlled ways. This is the closest the VM
 * gets to a real download: real sockets, real streaming, real resume.
 */
class OkHttpDownloaderTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private lateinit var downloader: OkHttpDownloader
    private lateinit var tmpDir: File

    /** Bytes the server serves for /file.bin (deterministic pattern). */
    private val content: ByteArray = ByteArray(64 * 1024) { i -> (i % 251).toByte() }
    private val contentSha256: String =
        MessageDigest.getInstance("SHA-256").digest(content)
            .joinToString("") { "%02x".format(it) }
    private val etag = "\"test-etag-1\""

    /** How many times /flaky should fail before succeeding. */
    private val flakyFailuresLeft = AtomicInteger(0)
    /** How many bytes /flaky should send before cutting the connection. */
    private val flakyCutAfter = AtomicInteger(-1)

    @Before
    fun setUp() {
        tmpDir = File(System.getProperty("java.io.tmpdir"), "droiddm-downloader-test")
        tmpDir.mkdirs()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/file.bin") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            val ifRange = exchange.requestHeaders.getFirst("If-Range")
            exchange.responseHeaders.set("ETag", etag)
            exchange.responseHeaders.set("Accept-Ranges", "bytes")
            exchange.responseHeaders.set("Content-Type", "application/octet-stream")
            exchange.responseHeaders.set(
                "Content-Disposition",
                "attachment; filename=\"server-name.bin\"",
            )
            val isHead = exchange.requestMethod == "HEAD"
            if (isHead) {
                // The JDK server does not send a real Content-Length
                // for HEAD unless it is set explicitly; a real server
                // always sends one, and head() reads it.
                exchange.responseHeaders.set("Content-Length", content.size.toString())
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
                return@createContext
            }
            if (range != null) {
                if (ifRange != null && ifRange != etag) {
                    // Resource changed: ignore the range, send it all.
                    exchange.sendResponseHeaders(200, content.size.toLong())
                    if (!isHead) exchange.responseBody.use { it.write(content) }
                    else exchange.responseBody.close()
                    return@createContext
                }
                val start = range.removePrefix("bytes=").substringBefore('-').toLong()
                val slice = content.copyOfRange(start.toInt(), content.size)
                exchange.responseHeaders.set(
                    "Content-Range",
                    "bytes $start-${content.size - 1}/${content.size}",
                )
                exchange.sendResponseHeaders(206, slice.size.toLong())
                if (!isHead) exchange.responseBody.use { it.write(slice) }
                else exchange.responseBody.close()
            } else {
                exchange.sendResponseHeaders(200, content.size.toLong())
                if (!isHead) exchange.responseBody.use { it.write(content) }
                else exchange.responseBody.close()
            }
        }
        server.createContext("/flaky") { exchange ->
            val cut = flakyCutAfter.get()
            if (flakyFailuresLeft.get() > 0) {
                flakyFailuresLeft.decrementAndGet()
                if (cut >= 0) {
                    exchange.sendResponseHeaders(200, content.size.toLong())
                    exchange.responseBody.use { out ->
                        out.write(content, 0, cut)
                        out.flush()
                        // Close mid-stream: the client sees a truncation.
                    }
                } else {
                    exchange.sendResponseHeaders(500, -1)
                }
                return@createContext
            }
            exchange.responseHeaders.set("ETag", etag)
            exchange.sendResponseHeaders(200, content.size.toLong())
            exchange.responseBody.use { it.write(content) }
        }
        server.createContext("/gone") { exchange ->
            exchange.sendResponseHeaders(410, -1)
        }
        server.createContext("/big") { exchange ->
            // 32 MiB of a repeating pattern, generated on the fly.
            val total = 32L * 1024L * 1024L
            exchange.responseHeaders.set("Content-Type", "application/octet-stream")
            exchange.sendResponseHeaders(200, total)
            val chunk = ByteArray(64 * 1024) { i -> (i % 251).toByte() }
            exchange.responseBody.use { out ->
                var sent = 0L
                while (sent < total) {
                    val n = minOf(chunk.size.toLong(), total - sent).toInt()
                    out.write(chunk, 0, n)
                    sent += n
                }
            }
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
        downloader = OkHttpDownloader(OkHttpClient())
    }

    @After
    fun tearDown() {
        server.stop(0)
        tmpDir.deleteRecursively()
    }

    private fun partialFile(name: String = "test.partial") = File(tmpDir, name)

    @Test
    fun `full download writes the file and verifies the hash`() = runBlocking {
        val partial = partialFile()
        val outcome = downloader.download("$baseUrl/file.bin", partial)
        assertTrue(outcome is OkHttpDownloader.Outcome.Success)
        val result = (outcome as OkHttpDownloader.Outcome.Success).result
        assertEquals(content.size.toLong(), result.bytesDownloaded)
        assertEquals(content.size.toLong(), result.totalBytes)
        assertEquals(etag, result.etag)
        assertEquals(contentSha256, result.sha256)
        assertEquals("server-name.bin", result.contentDisposition?.let {
            FileNameResolver.parseContentDisposition(it)
        })
        assertTrue(partial.readBytes().contentEquals(content))
    }

    @Test
    fun `resume continues from the partial file`() = runBlocking {
        val partial = partialFile()
        partial.writeBytes(content.copyOfRange(0, 10_000))
        var lastProgress = 0L
        val outcome = downloader.download(
            "$baseUrl/file.bin",
            partial,
            resumeFrom = 10_000,
            etag = etag,
        ) { bytes, _ -> lastProgress = bytes }
        assertTrue(outcome is OkHttpDownloader.Outcome.Success)
        val result = (outcome as OkHttpDownloader.Outcome.Success).result
        assertEquals(content.size.toLong(), result.bytesDownloaded)
        assertEquals(content.size.toLong(), lastProgress)
        assertEquals(contentSha256, result.sha256)
        assertTrue(partial.readBytes().contentEquals(content))
    }

    @Test
    fun `changed etag restarts from zero`() = runBlocking {
        val partial = partialFile()
        partial.writeBytes(content.copyOfRange(0, 10_000))
        val outcome = downloader.download(
            "$baseUrl/file.bin",
            partial,
            resumeFrom = 10_000,
            etag = "\"stale-etag\"",
        )
        assertTrue(outcome is OkHttpDownloader.Outcome.Success)
        val result = (outcome as OkHttpDownloader.Outcome.Success).result
        assertEquals(content.size.toLong(), result.bytesDownloaded)
        assertEquals(contentSha256, result.sha256)
        assertTrue(partial.readBytes().contentEquals(content))
    }

    @Test
    fun `gone resource is an expired error`() = runBlocking {
        val outcome = downloader.download("$baseUrl/gone", partialFile())
        assertTrue(outcome is OkHttpDownloader.Outcome.Failed)
        val error = (outcome as OkHttpDownloader.Outcome.Failed).error
        assertTrue(error is DownloadError.Expired)
        assertFalse(error.isRetryable)
    }

    @Test
    fun `server error is a retryable http error`() = runBlocking {
        flakyFailuresLeft.set(1)
        flakyCutAfter.set(-1)
        val outcome = downloader.download("$baseUrl/flaky", partialFile())
        assertTrue(outcome is OkHttpDownloader.Outcome.Failed)
        val error = (outcome as OkHttpDownloader.Outcome.Failed).error
        assertTrue(error is DownloadError.HttpError)
        assertEquals(500, (error as DownloadError.HttpError).code)
        assertTrue(error.isRetryable)
    }

    @Test
    fun `truncated stream is a retryable network error`() = runBlocking {
        flakyFailuresLeft.set(1)
        flakyCutAfter.set(1_000)
        val outcome = downloader.download("$baseUrl/flaky", partialFile())
        assertTrue(outcome is OkHttpDownloader.Outcome.Failed)
        val error = (outcome as OkHttpDownloader.Outcome.Failed).error
        assertTrue(
            "expected Network, got $error",
            error is DownloadError.Network || error is DownloadError.HttpError,
        )
        assertTrue(error.isRetryable)
    }

    @Test
    fun `head returns headers without a body`() = runBlocking {
        val head = downloader.head("$baseUrl/file.bin")
        assertTrue(head != null)
        assertEquals(content.size.toLong(), head!!.contentLength)
        assertEquals(etag, head.etag)
        assertTrue(head.acceptRanges)
        assertEquals("application/octet-stream", head.contentType)
    }

    @Test
    fun `head of a missing resource returns null`() = runBlocking {
        assertNull(downloader.head("$baseUrl/gone"))
    }

    @Test
    fun `large file streams without loading it into memory`() = runBlocking {
        val partial = partialFile("big.partial")
        val outcome = downloader.download("$baseUrl/big", partial)
        assertTrue(outcome is OkHttpDownloader.Outcome.Success)
        val result = (outcome as OkHttpDownloader.Outcome.Success).result
        assertEquals(32L * 1024L * 1024L, result.bytesDownloaded)
        assertEquals(32L * 1024L * 1024L, partial.length())
        // The hash of the repeating pattern, computed independently.
        val expected = MessageDigest.getInstance("SHA-256")
        val chunk = ByteArray(64 * 1024) { i -> (i % 251).toByte() }
        var remaining = 32L * 1024L * 1024L
        while (remaining > 0) {
            val n = minOf(chunk.size.toLong(), remaining).toInt()
            expected.update(chunk, 0, n)
            remaining -= n
        }
        assertEquals(
            expected.digest().joinToString("") { "%02x".format(it) },
            result.sha256,
        )
    }

    @Test
    fun `cancel aborts the download`() = runBlocking {
        // A slow drip: the server sends 1 KiB, then waits. Cancelling
        // the test coroutine must abort the download, not hang it.
        val slow = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        slow.createContext("/slow") { exchange ->
            exchange.sendResponseHeaders(200, 1024L * 1024L)
            exchange.responseBody.use { out ->
                out.write(ByteArray(1024))
                out.flush()
                Thread.sleep(10_000)
            }
        }
        slow.start()
        val job = launch {
            downloader.download(
                "http://127.0.0.1:${slow.address.port}/slow",
                partialFile("slow.partial"),
            )
        }
        kotlinx.coroutines.delay(500)
        job.cancel()
        job.join()
        slow.stop(0)
        assertTrue(job.isCancelled)
    }
}
