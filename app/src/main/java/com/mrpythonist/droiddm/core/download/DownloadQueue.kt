package com.mrpythonist.droiddm.core.download

/**
 * The download queue (Phase 4).
 *
 * Pure state, no threads of its own: the engine owns the coroutines
 * and asks the queue what to run next. Two rules, both enforced here:
 *
 * 1. Concurrency limit — at most [maxConcurrent] downloads run at
 *    once (2 by default). Further tasks wait in QUEUED order.
 * 2. Duplicate detection — the same normalised URL cannot be queued
 *    twice while it is active (QUEUED, DOWNLOADING, or PAUSED).
 *    Re-downloading a finished or failed file is allowed; that is a
 *    deliberate new download, not a duplicate.
 *
 * The queue is not persisted: on restart, interrupted downloads are
 * recovered from the partial files and their metadata on disk (the
 * engine re-queues them as PAUSED), and history lives separately in
 * DataStore.
 */
class DownloadQueue(maxConcurrent: Int = DEFAULT_MAX_CONCURRENT) {

    /** The current limit, clamped to 1..4. The Settings screen changes it. */
    @Volatile
    private var maxConcurrent: Int = maxConcurrent.coerceIn(1, MAX_LIMIT)

    /** Changes the concurrency limit at runtime; queued tasks start on the next pump. */
    @Synchronized
    fun setMaxConcurrent(value: Int) {
        maxConcurrent = value.coerceIn(1, MAX_LIMIT)
    }

    sealed interface EnqueueResult {
        /** The task was accepted into the queue. */
        data class Accepted(val task: DownloadTask) : EnqueueResult

        /** The same URL is already active; [existing] is that task. */
        data class Duplicate(val existing: DownloadTask) : EnqueueResult
    }

    private val tasks = LinkedHashMap<String, DownloadTask>()

    /** Number of downloads currently running (not just queued). */
    @Synchronized
    fun runningCount(): Int = tasks.values.count { it.state == DownloadState.DOWNLOADING }

    /** Number of tasks the queue holds, in any state. */
    @Synchronized
    fun size(): Int = tasks.size

    @Synchronized
    fun enqueue(task: DownloadTask): EnqueueResult {
        val duplicate = tasks.values.firstOrNull {
            it.url == task.url && it.isActive
        }
        if (duplicate != null) return EnqueueResult.Duplicate(duplicate)
        tasks[task.id] = task
        return EnqueueResult.Accepted(task)
    }

    /** The next QUEUED task that may start, or null when the slots are
     * full or nothing is waiting. */
    @Synchronized
    fun nextToStart(): DownloadTask? {
        if (runningCount() >= maxConcurrent) return null
        return tasks.values.firstOrNull { it.state == DownloadState.QUEUED }
    }

    @Synchronized
    fun update(task: DownloadTask) {
        tasks[task.id] = task
    }

    @Synchronized
    fun remove(id: String): DownloadTask? = tasks.remove(id)

    @Synchronized
    fun find(id: String): DownloadTask? = tasks[id]

    @Synchronized
    fun findByUrl(normalizedUrl: String): DownloadTask? =
        tasks.values.firstOrNull { it.url == normalizedUrl }

    /** All tasks, oldest first. */
    @Synchronized
    fun snapshot(): List<DownloadTask> = tasks.values.toList()

    @Synchronized
    fun clearFinished() {
        tasks.entries.removeIf { it.value.isTerminal }
    }

    /** Removes every task, finished or not. Used by "Delete all my data". */
    @Synchronized
    fun clearAll() {
        tasks.clear()
    }

    companion object {
        /** Two simultaneous downloads: enough to make progress on a
         * second file while the first streams, small enough to keep
         * battery, data, and memory use honest on a phone. */
        const val DEFAULT_MAX_CONCURRENT = 2

        /** The most the queue allows; the Settings screen offers 1..4. */
        const val MAX_LIMIT = 4
    }
}
