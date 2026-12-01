package com.mrpythonist.droiddm.core.system

import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.download.DownloadTask
import com.mrpythonist.droiddm.core.system.DownloadNotificationController.NotificationEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [DownloadNotificationController]. The clock
 * is passed in, so throttling is deterministic here.
 */
class DownloadNotificationControllerTest {

    private val allOn = NotificationPrefs(progress = true, complete = true, failed = true)
    private val allOff = NotificationPrefs(progress = false, complete = false, failed = false)

    private fun task(
        id: String,
        state: DownloadState,
        bytes: Long = 0,
        total: Long? = 1000,
    ) = DownloadTask(
        id = id,
        url = "https://example.com/$id.bin",
        fileName = "$id.bin",
        mimeType = "application/octet-stream",
        state = state,
        bytesDownloaded = bytes,
        totalBytes = total,
    )

    @Test
    fun `downloading task emits one progress event, then throttles`() {
        val controller = DownloadNotificationController()
        val downloading = task("a", DownloadState.DOWNLOADING, bytes = 100)
        assertEquals(
            listOf(NotificationEvent.Progress(downloading)),
            controller.update(listOf(downloading), allOn, nowMs = 0),
        )
        // Same snapshot again at +100 ms and only 1 KiB more: throttled.
        val same = downloading.copy(bytesDownloaded = 1100)
        assertEquals(
            emptyList<NotificationEvent>(),
            controller.update(listOf(same), allOn, nowMs = 100),
        )
        // After the throttle window it emits again.
        assertEquals(
            listOf(NotificationEvent.Progress(same)),
            controller.update(listOf(same), allOn, nowMs = 1_100),
        )
    }

    @Test
    fun `a big jump in bytes emits progress before the time window`() {
        val controller = DownloadNotificationController()
        val start = task("a", DownloadState.DOWNLOADING, bytes = 0)
        controller.update(listOf(start), allOn, nowMs = 0)
        val jumped = start.copy(bytesDownloaded = 200 * 1024)
        assertEquals(
            listOf(NotificationEvent.Progress(jumped)),
            controller.update(listOf(jumped), allOn, nowMs = 100),
        )
    }

    @Test
    fun `completed task emits Completed once and never again`() {
        val controller = DownloadNotificationController()
        val done = task("a", DownloadState.COMPLETED, bytes = 1000)
        assertEquals(
            listOf(NotificationEvent.Completed(done)),
            controller.update(listOf(done), allOn, nowMs = 0),
        )
        assertEquals(
            emptyList<NotificationEvent>(),
            controller.update(listOf(done), allOn, nowMs = 5_000),
        )
    }

    @Test
    fun `failed task emits Failed once`() {
        val controller = DownloadNotificationController()
        val failed = task("a", DownloadState.FAILED)
        assertEquals(
            listOf(NotificationEvent.Failed(failed)),
            controller.update(listOf(failed), allOn, nowMs = 0),
        )
        assertEquals(
            emptyList<NotificationEvent>(),
            controller.update(listOf(failed), allOn, nowMs = 5_000),
        )
    }

    @Test
    fun `completed with the choice off dismisses the progress notification`() {
        val controller = DownloadNotificationController()
        val downloading = task("a", DownloadState.DOWNLOADING, bytes = 100)
        controller.update(listOf(downloading), allOn, nowMs = 0)
        val done = downloading.copy(state = DownloadState.COMPLETED, bytesDownloaded = 1000)
        assertEquals(
            listOf(NotificationEvent.Dismiss("a")),
            controller.update(listOf(done), allOff, nowMs = 2_000),
        )
    }

    @Test
    fun `failed with the choice off dismisses the progress notification`() {
        val controller = DownloadNotificationController()
        val downloading = task("a", DownloadState.DOWNLOADING, bytes = 100)
        controller.update(listOf(downloading), allOn, nowMs = 0)
        val failed = downloading.copy(state = DownloadState.FAILED)
        assertEquals(
            listOf(NotificationEvent.Dismiss("a")),
            controller.update(listOf(failed), allOff, nowMs = 2_000),
        )
    }

    @Test
    fun `completed with the choice off dismisses even without prior progress`() {
        // Cancelling a notification that was never posted is a no-op
        // on the system side, so emitting Dismiss unconditionally
        // keeps the controller simple.
        val controller = DownloadNotificationController()
        val done = task("a", DownloadState.COMPLETED, bytes = 1000)
        assertEquals(
            listOf(NotificationEvent.Dismiss("a")),
            controller.update(listOf(done), allOff, nowMs = 0),
        )
    }

    @Test
    fun `cancelled and paused tasks dismiss their progress notification once`() {
        val controller = DownloadNotificationController()
        val downloading = task("a", DownloadState.DOWNLOADING, bytes = 100)
        controller.update(listOf(downloading), allOn, nowMs = 0)
        val paused = downloading.copy(state = DownloadState.PAUSED)
        assertEquals(
            listOf(NotificationEvent.Dismiss("a")),
            controller.update(listOf(paused), allOn, nowMs = 2_000),
        )
        assertEquals(
            emptyList<NotificationEvent>(),
            controller.update(listOf(paused), allOn, nowMs = 3_000),
        )
        val cancelled = task("b", DownloadState.CANCELLED)
        assertEquals(
            listOf(NotificationEvent.Dismiss("b")),
            controller.update(listOf(paused, cancelled), allOn, nowMs = 4_000),
        )
    }

    @Test
    fun `a task that vanishes from the list has its progress dismissed`() {
        val controller = DownloadNotificationController()
        val downloading = task("a", DownloadState.DOWNLOADING, bytes = 100)
        controller.update(listOf(downloading), allOn, nowMs = 0)
        assertEquals(
            listOf(NotificationEvent.Dismiss("a")),
            controller.update(emptyList(), allOn, nowMs = 2_000),
        )
    }

    @Test
    fun `queued tasks emit nothing`() {
        val controller = DownloadNotificationController()
        val queued = task("a", DownloadState.QUEUED)
        assertTrue(controller.update(listOf(queued), allOn, nowMs = 0).isEmpty())
    }

    @Test
    fun `progress is not emitted when the progress choice is off`() {
        val controller = DownloadNotificationController()
        val downloading = task("a", DownloadState.DOWNLOADING, bytes = 100)
        assertTrue(
            controller.update(listOf(downloading), allOff, nowMs = 0).isEmpty(),
        )
    }
}
