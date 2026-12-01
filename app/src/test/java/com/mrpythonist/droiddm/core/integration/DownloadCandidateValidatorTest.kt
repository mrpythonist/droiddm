package com.mrpythonist.droiddm.core.integration

import com.mrpythonist.droiddm.core.download.OkHttpDownloader
import com.mrpythonist.droiddm.core.integration.DownloadCandidateValidator.CandidateOutcome
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Integration tests for [DownloadCandidateValidator] against a real
 * HTTP server on loopback (JDK's built-in HttpServer). No external
 * network and no playback detection involved: this is the Phase 5
 * proof that the download path is checked on its own, from a link to
 * a validated file, a refused page, or an honest error.
 */
class DownloadCandidateValidatorTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private lateinit var validator: DownloadCandidateValidator

    private val videoBytes = ByteArray(1024) { i -> (i % 251).toByte() }
    private val pageBytes = "<html><body>Hello</body></html>".toByteArray()

    @Before
    fun setUp() {
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/video.mp4") { exchange ->
            val isHead = exchange.requestMethod == "HEAD"
            exchange.responseHeaders.set("Content-Type", "video/mp4")
            exchange.responseHeaders.set("Content-Length", videoBytes.size.toString())
            if (isHead) {
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
            } else {
                exchange.sendResponseHeaders(200, videoBytes.size.toLong())
                exchange.responseBody.use { it.write(videoBytes) }
            }
        }
        server.createContext("/page") { exchange ->
            val isHead = exchange.requestMethod == "HEAD"
            exchange.responseHeaders.set("Content-Type", "text/html; charset=utf-8")
            exchange.responseHeaders.set("Content-Length", pageBytes.size.toString())
            if (isHead) {
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
            } else {
                exchange.sendResponseHeaders(200, pageBytes.size.toLong())
                exchange.responseBody.use { it.write(pageBytes) }
            }
        }
        server.createContext("/stream.m3u8") { exchange ->
            val isHead = exchange.requestMethod == "HEAD"
            exchange.responseHeaders.set("Content-Type", "application/x-mpegurl")
            if (isHead) {
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
            } else {
                val body = "#EXTM3U\n".toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
        server.createContext("/nohead.mp4") { exchange ->
            // Refuses HEAD (405) but serves the file on GET: the
            // validator must fall back to the extension, not give up.
            if (exchange.requestMethod == "HEAD") {
                exchange.sendResponseHeaders(405, -1)
                exchange.responseBody.close()
            } else {
                exchange.responseHeaders.set("Content-Type", "video/mp4")
                exchange.sendResponseHeaders(200, videoBytes.size.toLong())
                exchange.responseBody.use { it.write(videoBytes) }
            }
        }
        server.createContext("/unknown") { exchange ->
            val isHead = exchange.requestMethod == "HEAD"
            exchange.responseHeaders.set("Content-Type", "application/x-unknown-thing")
            if (isHead) {
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
            } else {
                exchange.sendResponseHeaders(200, 0)
                exchange.responseBody.close()
            }
        }
        server.createContext("/gone") { exchange ->
            exchange.sendResponseHeaders(404, -1)
            exchange.responseBody.close()
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
        validator = DownloadCandidateValidator(OkHttpDownloader(OkHttpClient()))
    }

    @After
    fun tearDown() {
        server.stop(0)
    }

    @Test
    fun `direct video file is ready`() = runBlocking {
        val result = validator.validate("$baseUrl/video.mp4")
        assertTrue(result is CandidateOutcome.Ready)
        result as CandidateOutcome.Ready
        assertEquals(SupportedMedia.VIDEO, result.media)
        assertEquals("video.mp4", result.fileName)
        assertEquals(1024L, result.contentLength)
        assertEquals("video/mp4", result.mimeType)
    }

    @Test
    fun `web page is not downloadable`() = runBlocking {
        val result = validator.validate("$baseUrl/page")
        assertTrue(result is CandidateOutcome.NotDownloadable)
        assertTrue(
            (result as CandidateOutcome.NotDownloadable).reason.contains("web page"),
        )
    }

    @Test
    fun `hls playlist is not downloadable`() = runBlocking {
        val result = validator.validate("$baseUrl/stream.m3u8")
        assertTrue(result is CandidateOutcome.NotDownloadable)
        assertTrue(
            (result as CandidateOutcome.NotDownloadable).reason.contains("protected stream"),
        )
    }

    @Test
    fun `server refusing head falls back to the extension`() = runBlocking {
        val result = validator.validate("$baseUrl/nohead.mp4")
        assertTrue(result is CandidateOutcome.Ready)
        result as CandidateOutcome.Ready
        assertEquals(SupportedMedia.VIDEO, result.media)
        assertEquals(null, result.contentLength)
    }

    @Test
    fun `unknown type with no extension is not downloadable`() = runBlocking {
        val result = validator.validate("$baseUrl/unknown")
        assertTrue(result is CandidateOutcome.NotDownloadable)
    }

    @Test
    fun `gone link with no usable extension is an error`() = runBlocking {
        val result = validator.validate("$baseUrl/gone")
        assertTrue(result is CandidateOutcome.Error)
    }

    @Test
    fun `youtube watch link is refused without any network call`() = runBlocking {
        val result = validator.validate("https://www.youtube.com/watch?v=dQw4w9WgXcQ")
        assertTrue(result is CandidateOutcome.NotDownloadable)
        assertTrue(
            (result as CandidateOutcome.NotDownloadable).reason.contains("YouTube"),
        )
    }

    @Test
    fun `facebook and instagram links are refused`() = runBlocking {
        assertTrue(
            validator.validate("https://www.facebook.com/watch/?v=123") is CandidateOutcome.NotDownloadable,
        )
        assertTrue(
            validator.validate("https://www.instagram.com/reel/abc123/") is CandidateOutcome.NotDownloadable,
        )
    }

    @Test
    fun `invalid url is an error`() = runBlocking {
        val result = validator.validate("not a link at all")
        assertTrue(result is CandidateOutcome.Error)
    }

    @Test
    fun `non http scheme is an error`() = runBlocking {
        val result = validator.validate("ftp://example.com/file.mp4")
        assertTrue(result is CandidateOutcome.Error)
    }
}
