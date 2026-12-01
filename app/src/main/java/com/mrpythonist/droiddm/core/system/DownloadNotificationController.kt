package com.mrpythonist.droiddm.core.system

import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.download.DownloadTask

/**
 * Decides which download notifications to show, from task snapshots.
 *
 * Pure: it holds no Android object, takes the clock as a parameter,
 * and emits events the caller (the application) hands to
 * [DownloadNotifier]. Unit tests drive it directly.
 *
 * Rules:
 *
 * - A downloading task emits Progress, at most once per
 *   [progressThrottleMs] or 64 KiB of new bytes, and only when the
 *   progress choice is on. The engine already throttles its own
 *   task updates (Phase 4), so this is a second, coarser guard for
 *   the notification shade.
 * - A completed task emits Completed once, when the complete choice
 *   is on; with the choice off it emits Dismiss instead, so a
 *   progress notification shown earlier does not linger.
 * - A failed task emits Failed once, when the failed choice is on;
 *   with the choice off it emits Dismiss instead.
 * - A cancelled or paused task emits Dismiss once, removing its
 *   progress notification.
 * - A task that vanishes from the list (dismissed by the user) has
 *   any progress notification dismissed too. A completed or failed
 *   notification is a real notification and stays: dismissing it is
 *   the user's job in the shade.
 */
class DownloadNotificationController(
    private val progressThrottleMs: Long = 1_000,
    private val progressMinBytes: Long = 64 * 1024,
) {

    sealed interface NotificationEvent {
        data class Progress(val task: DownloadTask) : NotificationEvent
        data class Completed(val task: DownloadTask) : NotificationEvent
        data class Failed(val task: DownloadTask) : NotificationEvent
        data class Dismiss(val taskId: String) : NotificationEvent
    }

    /** Task ids whose terminal event was already emitted. */
    private val seenTerminal = mutableSetOf<String>()

    /** Task id to (last emitted time, last emitted bytes). */
    private val lastProgress = mutableMapOf<String, Pair<Long, Long>>()

    fun update(
        tasks: List<DownloadTask>,
        prefs: NotificationPrefs,
        nowMs: Long,
    ): List<NotificationEvent> {
        val events = ArrayList<NotificationEvent>()
        for (task in tasks) {
            when (task.state) {
                DownloadState.DOWNLOADING -> {
                    if (!prefs.progress) continue
                    val last = lastProgress[task.id]
                    if (last == null ||
                        nowMs - last.first >= progressThrottleMs ||
                        task.bytesDownloaded - last.second >= progressMinBytes
                    ) {
                        lastProgress[task.id] = nowMs to task.bytesDownloaded
                        events.add(NotificationEvent.Progress(task))
                    }
                }
                DownloadState.COMPLETED -> {
                    if (seenTerminal.add(task.id)) {
                        if (prefs.complete) {
                            events.add(NotificationEvent.Completed(task))
                        } else {
                            events.add(NotificationEvent.Dismiss(task.id))
                        }
                    }
                    lastProgress.remove(task.id)
                }
                DownloadState.FAILED -> {
                    if (seenTerminal.add(task.id)) {
                        if (prefs.failed) {
                            events.add(NotificationEvent.Failed(task))
                        } else {
                            events.add(NotificationEvent.Dismiss(task.id))
                        }
                    }
                    lastProgress.remove(task.id)
                }
                DownloadState.CANCELLED -> {
                    if (seenTerminal.add(task.id)) {
                        events.add(NotificationEvent.Dismiss(task.id))
                    }
                    lastProgress.remove(task.id)
                }
                DownloadState.PAUSED -> {
                    if (lastProgress.remove(task.id) != null) {
                        events.add(NotificationEvent.Dismiss(task.id))
                    }
                }
                else -> Unit
            }
        }
        val liveIds = tasks.map { it.id }.toSet()
        val stale = lastProgress.keys - liveIds
        for (id in stale) {
            events.add(NotificationEvent.Dismiss(id))
            lastProgress.remove(id)
        }
        seenTerminal.retainAll(liveIds)
        return events
    }
}
