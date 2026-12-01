package com.mrpythonist.droiddm.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Queue concurrency (Phase 10). The queue tests so far check
 * duplicates and ordering; these pin down the slot rules the engine
 * relies on: at most [DownloadQueue.DEFAULT_MAX_CONCURRENT] tasks
 * start, a paused task frees nothing because it never held a slot,
 * raising the limit at runtime starts waiting tasks, and lowering it
 * never kills a running one.
 */
class DownloadQueueConcurrencyTest {

    private fun task(url: String, state: DownloadState = DownloadState.QUEUED) =
        DownloadTask(
            url = url,
            fileName = "file",
            mimeType = null,
            state = state,
        )

    @Test
    fun `only two tasks start by default`() {
        val queue = DownloadQueue()
        queue.enqueue(task("https://example.com/1"))
        queue.enqueue(task("https://example.com/2"))
        queue.enqueue(task("https://example.com/3"))
        val first = queue.nextToStart()!!
        queue.update(first.copy(state = DownloadState.DOWNLOADING))
        val second = queue.nextToStart()!!
        queue.update(second.copy(state = DownloadState.DOWNLOADING))
        assertNull("third task must wait for a free slot", queue.nextToStart())
        assertEquals(2, queue.runningCount())
    }

    @Test
    fun `a finished task frees its slot for the next queued task`() {
        val queue = DownloadQueue()
        queue.enqueue(task("https://example.com/1"))
        queue.enqueue(task("https://example.com/2"))
        queue.enqueue(task("https://example.com/3"))
        val first = queue.nextToStart()!!
        queue.update(first.copy(state = DownloadState.DOWNLOADING))
        val second = queue.nextToStart()!!
        queue.update(second.copy(state = DownloadState.DOWNLOADING))
        assertNull("no slot free while two run", queue.nextToStart())
        queue.update(first.copy(state = DownloadState.COMPLETED, finishedAtMs = 1))
        val third = queue.nextToStart()
        assertTrue(third != null)
        assertEquals("https://example.com/3", third!!.url)
    }

    @Test
    fun `raising the limit at runtime starts waiting tasks`() {
        val queue = DownloadQueue(maxConcurrent = 1)
        queue.enqueue(task("https://example.com/1"))
        queue.enqueue(task("https://example.com/2"))
        val first = queue.nextToStart()!!
        queue.update(first.copy(state = DownloadState.DOWNLOADING))
        assertNull(queue.nextToStart())
        queue.setMaxConcurrent(2)
        assertTrue(queue.nextToStart() != null)
    }

    @Test
    fun `lowering the limit never kills a running task`() {
        val queue = DownloadQueue(maxConcurrent = 2)
        queue.enqueue(task("https://example.com/1"))
        queue.enqueue(task("https://example.com/2"))
        val first = queue.nextToStart()!!
        queue.update(first.copy(state = DownloadState.DOWNLOADING))
        val second = queue.nextToStart()!!
        queue.update(second.copy(state = DownloadState.DOWNLOADING))
        queue.setMaxConcurrent(1)
        assertEquals(2, queue.runningCount())
        assertNull(queue.nextToStart())
    }

    @Test
    fun `a paused task never holds a slot`() {
        val queue = DownloadQueue(maxConcurrent = 1)
        val paused = task("https://example.com/1", DownloadState.PAUSED)
        queue.enqueue(paused)
        queue.enqueue(task("https://example.com/2"))
        val next = queue.nextToStart()
        assertTrue(next != null)
        assertEquals("https://example.com/2", next!!.url)
    }

    @Test
    fun `limit clamps to one through four`() {
        val queue = DownloadQueue(maxConcurrent = 99)
        queue.enqueue(task("https://example.com/1"))
        queue.enqueue(task("https://example.com/2"))
        queue.enqueue(task("https://example.com/3"))
        queue.enqueue(task("https://example.com/4"))
        queue.enqueue(task("https://example.com/5"))
        var started = 0
        while (queue.nextToStart() != null) {
            val next = queue.nextToStart()!!
            queue.update(next.copy(state = DownloadState.DOWNLOADING))
            started++
        }
        assertEquals(4, started)
    }
}
