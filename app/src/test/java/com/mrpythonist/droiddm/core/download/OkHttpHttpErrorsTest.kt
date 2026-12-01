package com.mrpythonist.droiddm.core.download

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * HTTP error mapping (Phase 10). The earlier downloader tests cover
 * 410 (expired) and 500 (retryable server error); the client-error
 * side was untested: 404 is also expired, 403 is a plain HTTP error
 * that must not be retried, and 408/429 are retryable. Progress
 * reporting is pinned down here too: monotonic, and ending exactly
 * on the total.
 */
class OkHttpHttpErrorsTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private lateinit var downloader: OkHttpDownloader
    private lateinit var tmpDir: File

    private val content: ByteArray = ByteArray(256 * 1024) { i -> (i % 251).toByte() }

    @Before
    fun setUp() {
        tmpDir = File(System.getProperty("java.io.tmpdir"), "droiddm-http-errors-test")
        tmpDir.mkdirs()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/notfound") { exchange ->
            exchange.sendResponseHeaders(404, -1)
        }
        server.createContext("/forbidden") { exchange ->
            exchange.sendResponseHeaders(403, -1)
        }
        server.createContext("/ratelimited") { exchange ->
            exchange.sendResponseHeaders(429, -1)
        }
        server.createContext("/timeout") { exchange ->
            exchange.sendResponseHeaders(408, -1)
        }
        server.createContext("/file") { exchange ->
            exchange.responseHeaders.set("Content-Type", "application/octet-stream")
            exchange.sendResponseHeaders(200, content.size.toLong())
            exchange.responseBody.use { it.write(content) }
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

    private fun failed(url: String): DownloadError = runBlocking {
        val outcome = downloader.download(url, File(tmpDir, "test.partial"))
        assertTrue("expected Failed, got $outcome", outcome is OkHttpDownloader.Outcome.Failed)
        (outcome as OkHttpDownloader.Outcome.Failed).error
    }

    @Test
    fun `404 is expired, like 410`() {
        val error = failed("$baseUrl/notfound")
        assertTrue(error is DownloadError.Expired)
        assertTrue(!error.isRetryable)
    }

    @Test
    fun `403 is an http error and is not retryable`() {
        val error = failed("$baseUrl/forbidden")
        assertTrue(error is DownloadError.HttpError)
        assertEquals(403, (error as DownloadError.HttpError).code)
        assertTrue(!error.isRetryable)
    }

    @Test
    fun `429 is a retryable http error`() {
        val error = failed("$baseUrl/ratelimited")
        assertTrue(error is DownloadError.HttpError)
        assertEquals(429, (error as DownloadError.HttpError).code)
        assertTrue(error.isRetryable)
    }

    @Test
    fun `408 is a retryable http error`() {
        val error = failed("$baseUrl/timeout")
        assertTrue(error is DownloadError.HttpError)
        assertEquals(408, (error as DownloadError.HttpError).code)
        assertTrue(error.isRetryable)
    }

    @Test
    fun `progress is monotonic and ends on the total`() = runBlocking {
        val seen = mutableListOf<Long>()
        val outcome = downloader.download(
            "$baseUrl/file",
            File(tmpDir, "progress.partial"),
        ) { bytes, _ -> seen.add(bytes) }
        assertTrue(outcome is OkHttpDownloader.Outcome.Success)
        assertTrue("no progress reported", seen.isNotEmpty())
        assertEquals(content.size.toLong(), seen.last())
        for (i in 1 until seen.size) {
            assertTrue("progress went backwards: ${seen[i - 1]} -> ${seen[i]}", seen[i] >= seen[i - 1])
        }
    }
}
