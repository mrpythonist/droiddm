package com.mrpythonist.droiddm.core.download

import com.mrpythonist.droiddm.test.FakeContext
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Engine-level integration tests (Phase 10).
 *
 * The [DownloadEngine] needs a [android.content.Context] for its
 * downloads directory and its DataStore history. On the JVM the
 * Android stubs throw, so these tests run the engine against a
 * [FakeContext] whose files directory is a temp dir: DataStore reads
 * and writes real files there, and the loopback server below stands
 * in for the network. No device, no Robolectric, no new dependency.
 *
 * These are the scenarios the checklist asks for at engine level:
 * end-to-end download, duplicate rejection, already-downloaded,
 * pause/resume, cancel, retry after a server error, the network
 * gate, concurrent limits, recovery of interrupted downloads, and
 * delete-all-local-data. Insufficient storage cannot be driven at
 * engine level on the JVM (the free-space read is an Android stub
 * that reports unlimited space); the decision itself is pinned down
 * by [StorageCheckTest].
 */
class DownloadEngineTest {

    private lateinit var server: HttpServer
    private lateinit var baseUrl: String
    private lateinit var tmpDir: File
    private lateinit var scope: CoroutineScope
    private lateinit var engine: DownloadEngine

    private val content: ByteArray = ByteArray(64 * 1024) { i -> (i % 251).toByte() }
    private val contentSha256: String =
        MessageDigest.getInstance("SHA-256").digest(content)
            .joinToString("") { "%02x".format(it) }
    private val etag = "\"engine-test-etag\""

    /** Slow-drip payload: 1 MiB in 8 KiB chunks, 50 ms apart (~6 s). */
    private val slowContent: ByteArray = ByteArray(1024 * 1024) { i -> (i % 251).toByte() }
    private val slowSha256: String =
        MessageDigest.getInstance("SHA-256").digest(slowContent)
            .joinToString("") { "%02x".format(it) }

    /** How many times /flaky should fail with 500 before succeeding. */
    private val flakyFailuresLeft = AtomicInteger(0)

    @Before
    fun setUp() {
        tmpDir = File(System.getProperty("java.io.tmpdir"), "droiddm-engine-test")
            .apply { deleteRecursively(); mkdirs() }
        flakyFailuresLeft.set(0)
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/file.bin") { exchange ->
            exchange.responseHeaders.set("ETag", etag)
            exchange.responseHeaders.set("Accept-Ranges", "bytes")
            exchange.responseHeaders.set("Content-Type", "application/octet-stream")
            exchange.responseHeaders.set(
                "Content-Disposition",
                "attachment; filename=\"server-name.bin\"",
            )
            val range = exchange.requestHeaders.getFirst("Range")
            val isHead = exchange.requestMethod == "HEAD"
            if (isHead) {
                exchange.responseHeaders.set("Content-Length", content.size.toString())
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
                return@createContext
            }
            if (range != null) {
                val start = range.removePrefix("bytes=").substringBefore('-').toLong()
                val slice = content.copyOfRange(start.toInt(), content.size)
                exchange.responseHeaders.set(
                    "Content-Range",
                    "bytes $start-${content.size - 1}/${content.size}",
                )
                exchange.sendResponseHeaders(206, slice.size.toLong())
                exchange.responseBody.use { it.write(slice) }
            } else {
                exchange.sendResponseHeaders(200, content.size.toLong())
                exchange.responseBody.use { it.write(content) }
            }
        }
        server.createContext("/slow") { exchange ->
            exchange.responseHeaders.set("ETag", etag)
            exchange.responseHeaders.set("Accept-Ranges", "bytes")
            exchange.responseHeaders.set("Content-Type", "application/octet-stream")
            if (exchange.requestMethod == "HEAD") {
                exchange.responseHeaders.set("Content-Length", slowContent.size.toString())
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
                return@createContext
            }
            // Honours Range like a well-behaved server: a resumed
            // request gets 206 with only the remaining bytes, dripped
            // slowly so pause/cancel/concurrency tests have time to act.
            val range = exchange.requestHeaders.getFirst("Range")
            val start = if (range != null) {
                range.removePrefix("bytes=").substringBefore('-').toLong().toInt()
            } else {
                0
            }
            val remaining = slowContent.size - start
            if (range != null) {
                exchange.responseHeaders.set(
                    "Content-Range",
                    "bytes $start-${slowContent.size - 1}/${slowContent.size}",
                )
                exchange.sendResponseHeaders(206, remaining.toLong())
            } else {
                exchange.sendResponseHeaders(200, remaining.toLong())
            }
            exchange.responseBody.use { out ->
                var offset = start
                while (offset < slowContent.size) {
                    val n = minOf(8 * 1024, slowContent.size - offset)
                    out.write(slowContent, offset, n)
                    out.flush()
                    offset += n
                    Thread.sleep(50)
                }
            }
        }
        server.createContext("/flaky") { exchange ->
            if (flakyFailuresLeft.get() > 0) {
                flakyFailuresLeft.decrementAndGet()
                exchange.sendResponseHeaders(500, -1)
                return@createContext
            }
            exchange.responseHeaders.set("ETag", etag)
            exchange.responseHeaders.set("Accept-Ranges", "bytes")
            exchange.responseHeaders.set("Content-Type", "application/octet-stream")
            if (exchange.requestMethod == "HEAD") {
                exchange.responseHeaders.set("Content-Length", content.size.toString())
                exchange.sendResponseHeaders(200, -1)
                exchange.responseBody.close()
                return@createContext
            }
            exchange.sendResponseHeaders(200, content.size.toLong())
            exchange.responseBody.use { it.write(content) }
        }
        server.start()
        baseUrl = "http://127.0.0.1:${server.address.port}"
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        engine = DownloadEngine(context = FakeContext(tmpDir), scope = scope)
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.stop(0)
        tmpDir.deleteRecursively()
    }

    private suspend fun awaitTerminal(
        target: DownloadEngine,
        id: String,
        timeoutMs: Long = 20_000,
    ): DownloadTask? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val task = target.tasks.value.firstOrNull { it.id == id }
            if (task != null && task.isTerminal) return task
            delay(50)
        }
        return target.tasks.value.firstOrNull { it.id == id }
    }

    private suspend fun awaitTerminal(id: String, timeoutMs: Long = 20_000): DownloadTask? =
        awaitTerminal(engine, id, timeoutMs)

    private suspend fun awaitState(
        target: DownloadEngine,
        id: String,
        state: DownloadState,
        timeoutMs: Long = 10_000,
    ): DownloadTask? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val task = target.tasks.value.firstOrNull { it.id == id }
            if (task?.state == state) return task
            delay(50)
        }
        return target.tasks.value.firstOrNull { it.id == id }
    }

    private suspend fun awaitState(id: String, state: DownloadState, timeoutMs: Long = 10_000): DownloadTask? =
        awaitState(engine, id, state, timeoutMs)

    private suspend fun awaitDownloadingWithBytes(
        target: DownloadEngine,
        id: String,
        timeoutMs: Long = 10_000,
    ): DownloadTask? {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val task = target.tasks.value.firstOrNull { it.id == id }
            if (task?.state == DownloadState.DOWNLOADING && task.bytesDownloaded > 0) return task
            delay(50)
        }
        return target.tasks.value.firstOrNull { it.id == id }
    }

    private suspend fun awaitDownloadingWithBytes(id: String, timeoutMs: Long = 10_000): DownloadTask? =
        awaitDownloadingWithBytes(engine, id, timeoutMs)

    @Test
    fun `enqueue downloads the file end to end`() = runBlocking {
        val outcome = engine.enqueue("$baseUrl/file.bin")
        assertTrue(outcome is DownloadEngine.EnqueueOutcome.Enqueued)
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        val done = awaitTerminal(task.id)
        assertTrue("expected COMPLETED, got ${done?.state} (${done?.error?.message})",
            done?.state == DownloadState.COMPLETED)
        assertEquals(content.size.toLong(), done?.bytesDownloaded)
        assertEquals(contentSha256, done?.sha256)
        val file = File(engine.downloadsDir, done!!.fileName)
        assertTrue(file.exists())
        assertTrue(file.readBytes().contentEquals(content))
    }

    @Test
    fun `invalid url is rejected without a task`() = runBlocking {
        val outcome = engine.enqueue("not a url")
        assertTrue(outcome is DownloadEngine.EnqueueOutcome.Invalid)
        assertTrue(engine.tasks.value.isEmpty())
    }

    @Test
    fun `duplicate url while active is rejected`() = runBlocking {
        val first = engine.enqueue("$baseUrl/file.bin")
        assertTrue(first is DownloadEngine.EnqueueOutcome.Enqueued)
        val second = engine.enqueue("$baseUrl/file.bin")
        assertTrue(second is DownloadEngine.EnqueueOutcome.Duplicate)
        assertEquals(1, engine.tasks.value.size)
        val done = awaitTerminal((first as DownloadEngine.EnqueueOutcome.Enqueued).task.id)
        assertEquals(DownloadState.COMPLETED, done?.state)
    }

    @Test
    fun `re-enqueue after completion reports already downloaded`() = runBlocking {
        val first = engine.enqueue("$baseUrl/file.bin")
        val task = (first as DownloadEngine.EnqueueOutcome.Enqueued).task
        val done = awaitTerminal(task.id)
        assertEquals(DownloadState.COMPLETED, done?.state)
        // History is written asynchronously; wait for the record.
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && engine.history.value.isEmpty()) {
            delay(50)
        }
        assertTrue(engine.history.value.isNotEmpty())
        val second = engine.enqueue("$baseUrl/file.bin")
        assertTrue(second is DownloadEngine.EnqueueOutcome.AlreadyDownloaded)
        assertEquals(1, engine.tasks.value.size)
    }

    @Test
    fun `pause keeps the partial file and resume completes`() = runBlocking {
        val outcome = engine.enqueue("$baseUrl/slow")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        val downloading = awaitDownloadingWithBytes(task.id)
        assertEquals(DownloadState.DOWNLOADING, downloading?.state)
        assertTrue((downloading?.bytesDownloaded ?: 0) > 0)
        engine.pause(task.id)
        val paused = awaitState(task.id, DownloadState.PAUSED)
        assertEquals(DownloadState.PAUSED, paused?.state)
        val partial = File(engine.downloadsDir, "${task.id}.partial")
        assertTrue("partial file must survive a pause", partial.exists())
        assertTrue(partial.length() > 0)
        assertTrue(File(engine.downloadsDir, "${task.id}.json").exists())
        engine.resume(task.id)
        val done = awaitTerminal(task.id)
        assertTrue("expected COMPLETED, got ${done?.state} (${done?.error?.message})",
            done?.state == DownloadState.COMPLETED)
        assertEquals(slowContent.size.toLong(), done?.bytesDownloaded)
        assertEquals(slowSha256, done?.sha256)
    }

    @Test
    fun `cancel deletes the partial file`() = runBlocking {
        val outcome = engine.enqueue("$baseUrl/slow")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        assertTrue(awaitDownloadingWithBytes(task.id) != null)
        engine.cancel(task.id)
        val cancelled = awaitTerminal(task.id)
        assertEquals(DownloadState.CANCELLED, cancelled?.state)
        assertFalse(File(engine.downloadsDir, "${task.id}.partial").exists())
        assertFalse(File(engine.downloadsDir, "${task.id}.json").exists())
    }

    @Test
    fun `retry after server errors completes from scratch`() = runBlocking {
        // Three failures: the HEAD request consumes one, then two GETs
        // fail with 500 before the third succeeds. Retry delays are
        // 1 s then 2 s, so this takes about 3 s.
        flakyFailuresLeft.set(3)
        val outcome = engine.enqueue("$baseUrl/flaky")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        // Two 500s, then success: retry delays are 1 s and 2 s.
        val done = awaitTerminal(task.id, timeoutMs = 25_000)
        assertTrue("expected COMPLETED, got ${done?.state} (${done?.error?.message})",
            done?.state == DownloadState.COMPLETED)
        assertEquals(contentSha256, done?.sha256)
    }

    @Test
    fun `network gate holds downloads queued until it opens`() = runBlocking {
        // Its own directory: two DataStore instances over one file
        // would go stale on each other.
        val dir = File(tmpDir, "gate").apply { mkdirs() }
        val gate = AtomicBoolean(false)
        val gated = DownloadEngine(
            context = FakeContext(dir),
            scope = scope,
            isNetworkAllowed = { gate.get() },
        )
        val outcome = gated.enqueue("$baseUrl/file.bin")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        delay(600)
        assertEquals(
            DownloadState.QUEUED,
            gated.tasks.value.firstOrNull { it.id == task.id }?.state,
        )
        gate.set(true)
        gated.onConnectivityChanged()
        val deadline = System.currentTimeMillis() + 10_000
        var done: DownloadTask? = null
        while (System.currentTimeMillis() < deadline) {
            done = gated.tasks.value.firstOrNull { it.id == task.id }
            if (done?.isTerminal == true) break
            delay(50)
        }
        assertEquals(DownloadState.COMPLETED, done?.state)
    }

    @Test
    fun `two downloads run at once and the third waits`() = runBlocking {
        val outcomes = listOf(
            engine.enqueue("$baseUrl/slow?a=1"),
            engine.enqueue("$baseUrl/slow?a=2"),
            engine.enqueue("$baseUrl/slow?a=3"),
        )
        val ids = outcomes.map { (it as DownloadEngine.EnqueueOutcome.Enqueued).task.id }
        // Let the pump start the first two.
        delay(800)
        val states = engine.tasks.value.associate { it.id to it.state }
        assertEquals(2, states.values.count { it == DownloadState.DOWNLOADING })
        assertEquals(1, states.values.count { it == DownloadState.QUEUED })
        for (id in ids) {
            val done = awaitTerminal(id, timeoutMs = 25_000)
            assertEquals(DownloadState.COMPLETED, done?.state)
        }
    }

    @Test
    fun `lowering the limit at runtime starts no new download`() = runBlocking {
        engine.setMaxConcurrent(1)
        val first = engine.enqueue("$baseUrl/slow?a=1")
        val second = engine.enqueue("$baseUrl/slow?a=2")
        val firstId = (first as DownloadEngine.EnqueueOutcome.Enqueued).task.id
        val secondId = (second as DownloadEngine.EnqueueOutcome.Enqueued).task.id
        delay(800)
        assertEquals(
            DownloadState.DOWNLOADING,
            engine.tasks.value.firstOrNull { it.id == firstId }?.state,
        )
        assertEquals(
            DownloadState.QUEUED,
            engine.tasks.value.firstOrNull { it.id == secondId }?.state,
        )
        awaitTerminal(firstId, timeoutMs = 25_000)
        val done = awaitTerminal(secondId, timeoutMs = 25_000)
        assertEquals(DownloadState.COMPLETED, done?.state)
    }

    @Test
    fun `interrupted download is recovered as paused on next start`() = runBlocking {
        // Simulate a kill mid-download: a partial file and its sidecar
        // on disk, no engine running.
        val dir = engine.downloadsDir
        val partial = File(dir, "recovered-1.partial")
        partial.writeBytes(slowContent.copyOfRange(0, 10_000))
        val metadata = DownloadMetadata(
            url = "$baseUrl/slow",
            etag = etag,
            totalBytes = slowContent.size.toLong(),
            bytesDownloaded = 10_000,
            fileName = "slow.bin",
        )
        File(dir, "recovered-1.json").writeText(DownloadMetadataCodec.encode(metadata))
        // A fresh engine over the same directory recovers it.
        val fresh = DownloadEngine(context = FakeContext(tmpDir), scope = scope)
        val deadline = System.currentTimeMillis() + 5_000
        var recovered: DownloadTask? = null
        while (System.currentTimeMillis() < deadline) {
            recovered = fresh.tasks.value.firstOrNull { it.id == "recovered-1" }
            if (recovered != null) break
            delay(50)
        }
        assertTrue(recovered != null)
        assertEquals(DownloadState.PAUSED, recovered?.state)
        assertEquals(10_000L, recovered?.bytesDownloaded)
        // And resuming it finishes the download from the partial file.
        fresh.resume("recovered-1")
        val doneDeadline = System.currentTimeMillis() + 20_000
        var done: DownloadTask? = null
        while (System.currentTimeMillis() < doneDeadline) {
            done = fresh.tasks.value.firstOrNull { it.id == "recovered-1" }
            if (done?.isTerminal == true) break
            delay(50)
        }
        assertEquals(DownloadState.COMPLETED, done?.state)
        assertEquals(slowSha256, done?.sha256)
    }

    @Test
    fun `delete all local data wipes tasks history and files`() = runBlocking {
        val outcome = engine.enqueue("$baseUrl/file.bin")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        assertEquals(DownloadState.COMPLETED, awaitTerminal(task.id)?.state)
        assertTrue(File(engine.downloadsDir, "server-name.bin").exists())
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && engine.history.value.isEmpty()) {
            delay(50)
        }
        assertTrue(engine.history.value.isNotEmpty())
        engine.deleteAllLocalData()
        assertTrue(engine.tasks.value.isEmpty())
        assertEquals(0, engine.downloadsDir.listFiles()?.size ?: 0)
        val historyDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < historyDeadline && engine.history.value.isNotEmpty()) {
            delay(50)
        }
        assertTrue(engine.history.value.isEmpty())
    }

    @Test
    fun `progress is published monotonically and ends at total`() = runBlocking {
        val outcome = engine.enqueue("$baseUrl/slow")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        val samples = mutableListOf<Long>()
        val collector = launch {
            while (true) {
                val current = engine.tasks.value.firstOrNull { it.id == task.id }
                if (current != null) samples.add(current.bytesDownloaded)
                if (current?.isTerminal == true) break
                delay(100)
            }
        }
        val done = awaitTerminal(task.id, timeoutMs = 25_000)
        collector.join()
        assertEquals(DownloadState.COMPLETED, done?.state)
        assertTrue(samples.isNotEmpty())
        for (i in 1 until samples.size) {
            assertTrue(
                "progress went backwards: ${samples[i - 1]} -> ${samples[i]}",
                samples[i] >= samples[i - 1],
            )
        }
        assertEquals(slowContent.size.toLong(), samples.last())
        // At least one genuine intermediate sample: progress was
        // published mid-flight, not just 0 then total.
        assertTrue(samples.any { it > 0 && it < slowContent.size.toLong() })
    }

    @Test
    fun `closing the network gate mid-download does not stop it`() = runBlocking {
        // Documented Phase 6 behaviour: Wi-Fi-only gates *starting* a
        // download, not one already running. This pins it down so a
        // future change does not silently alter it.
        val dir = File(tmpDir, "gate-mid-download").apply { mkdirs() }
        val gate = AtomicBoolean(true)
        val gated = DownloadEngine(
            context = FakeContext(dir),
            scope = scope,
            isNetworkAllowed = { gate.get() },
        )
        val outcome = gated.enqueue("$baseUrl/slow")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        val downloading = awaitDownloadingWithBytes(gated, task.id)
        assertEquals(DownloadState.DOWNLOADING, downloading?.state)
        val bytesAtGateClose = downloading?.bytesDownloaded ?: 0
        gate.set(false)
        gated.onConnectivityChanged()
        delay(1_000)
        val stillRunning = gated.tasks.value.firstOrNull { it.id == task.id }
        assertEquals(DownloadState.DOWNLOADING, stillRunning?.state)
        assertTrue((stillRunning?.bytesDownloaded ?: 0) > bytesAtGateClose)
        val done = awaitTerminal(gated, task.id, timeoutMs = 25_000)
        assertEquals(DownloadState.COMPLETED, done?.state)
        assertEquals(slowSha256, done?.sha256)
    }

    @Test
    fun `cancelling the engine scope ends downloads cleanly`() = runBlocking {
        // A service shutdown: the scope is cancelled, not paused, so
        // the partial file is discarded and the task ends CANCELLED.
        // A later engine over the same directory finds nothing to
        // recover — unlike a process kill, which leaves the partial
        // file and its sidecar behind (see the recovery test).
        val dir = File(tmpDir, "scope-cancel").apply { mkdirs() }
        val scope2 = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val engine2 = DownloadEngine(context = FakeContext(dir), scope = scope2)
        val outcome = engine2.enqueue("$baseUrl/slow")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        assertTrue(awaitDownloadingWithBytes(engine2, task.id) != null)
        scope2.cancel()
        val deadline = System.currentTimeMillis() + 5_000
        var cancelled: DownloadTask? = null
        while (System.currentTimeMillis() < deadline) {
            cancelled = engine2.tasks.value.firstOrNull { it.id == task.id }
            if (cancelled?.state == DownloadState.CANCELLED) break
            delay(50)
        }
        assertEquals(DownloadState.CANCELLED, cancelled?.state)
        assertFalse(File(engine2.downloadsDir, "${task.id}.partial").exists())
        val fresh = DownloadEngine(context = FakeContext(dir), scope = scope)
        delay(500)
        assertTrue(fresh.tasks.value.isEmpty())
    }

    @Test
    fun `history survives engine recreation`() = runBlocking {
        // An app restart: a fresh engine over the same directory reads
        // the same DataStore file and sees the same history.
        val outcome = engine.enqueue("$baseUrl/file.bin")
        val task = (outcome as DownloadEngine.EnqueueOutcome.Enqueued).task
        assertEquals(DownloadState.COMPLETED, awaitTerminal(task.id)?.state)
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && engine.history.value.isEmpty()) {
            delay(50)
        }
        assertTrue(engine.history.value.isNotEmpty())
        val fresh = DownloadEngine(context = FakeContext(tmpDir), scope = scope)
        val freshDeadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < freshDeadline && fresh.history.value.isEmpty()) {
            delay(50)
        }
        val record = fresh.history.value.firstOrNull { it.fileName == "server-name.bin" }
        assertTrue(record != null)
        assertEquals(content.size.toLong(), record?.bytesDownloaded)
        assertEquals(DownloadState.COMPLETED, record?.state)
    }
}
