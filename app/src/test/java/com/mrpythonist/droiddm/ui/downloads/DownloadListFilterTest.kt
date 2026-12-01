package com.mrpythonist.droiddm.ui.downloads

import com.mrpythonist.droiddm.core.download.DownloadHistoryRecord
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.download.DownloadTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Downloads screen list mapping (Phase 6). */
class DownloadListFilterTest {

    private fun task(id: String, state: DownloadState) = DownloadTask(
        id = id,
        url = "https://example.com/$id.mp4",
        fileName = "$id.mp4",
        mimeType = "video/mp4",
        state = state,
    )

    private val tasks = listOf(
        task("queued", DownloadState.QUEUED),
        task("downloading", DownloadState.DOWNLOADING),
        task("paused", DownloadState.PAUSED),
        task("completed", DownloadState.COMPLETED),
        task("failed", DownloadState.FAILED),
        task("cancelled", DownloadState.CANCELLED),
    )

    @Test
    fun `active tab holds queued and downloading only`() {
        val active = DownloadListFilter.filter(tasks, DownloadsTab.ACTIVE)
        assertEquals(listOf("queued", "downloading"), active.map { it.id })
    }

    @Test
    fun `paused completed and failed tabs hold their own state`() {
        assertEquals(listOf("paused"), DownloadListFilter.filter(tasks, DownloadsTab.PAUSED).map { it.id })
        assertEquals(listOf("completed"), DownloadListFilter.filter(tasks, DownloadsTab.COMPLETED).map { it.id })
        assertEquals(listOf("failed"), DownloadListFilter.filter(tasks, DownloadsTab.FAILED).map { it.id })
    }

    @Test
    fun `cancelled and handed-off tasks appear in no tab`() {
        val counts = DownloadListFilter.counts(tasks)
        assertEquals(2, counts[DownloadsTab.ACTIVE])
        assertEquals(1, counts[DownloadsTab.PAUSED])
        assertEquals(1, counts[DownloadsTab.COMPLETED])
        assertEquals(1, counts[DownloadsTab.FAILED])
        val shown = DownloadsTab.entries.flatMap { DownloadListFilter.filter(tasks, it) }
        assertTrue(shown.none { it.id == "cancelled" })
    }

    @Test
    fun `details prefer the live task over history`() {
        val record = DownloadHistoryRecord(
            id = "completed",
            url = "https://example.com/completed.mp4",
            fileName = "old.mp4",
            bytesDownloaded = 10,
            totalBytes = 10,
            state = DownloadState.COMPLETED,
            errorMessage = null,
            sha256 = null,
            finishedAtMs = 1000,
        )
        val found = DownloadListFilter.findDetails(tasks, listOf(record), "completed")
        assertTrue(found is DownloadDetails.Live)
        assertEquals("completed.mp4", found?.fileName)
    }

    @Test
    fun `details fall back to history when the task left the live list`() {
        val record = DownloadHistoryRecord(
            id = "gone",
            url = "https://example.com/gone.mp4",
            fileName = "gone.mp4",
            bytesDownloaded = 10,
            totalBytes = 10,
            state = DownloadState.COMPLETED,
            errorMessage = null,
            sha256 = "abc",
            finishedAtMs = 1000,
        )
        val found = DownloadListFilter.findDetails(tasks, listOf(record), "gone")
        assertTrue(found is DownloadDetails.FromHistory)
        assertEquals("abc", found?.sha256)
    }

    @Test
    fun `details return null for an unknown id`() {
        assertNull(DownloadListFilter.findDetails(tasks, emptyList(), "nope"))
    }
}
