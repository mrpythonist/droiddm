package com.mrpythonist.droiddm.ui.downloads

import com.mrpythonist.droiddm.core.download.DownloadHistoryRecord
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.download.DownloadTask

/** The tabs of the Downloads screen (Phase 6). One tab, one list. */
enum class DownloadsTab {
    ACTIVE,
    PAUSED,
    COMPLETED,
    FAILED,
}

/**
 * What the details screen shows for one download: either a live task
 * from the engine, or a finished record from history when the task
 * has left the live list. Both carry the same fields the screen needs.
 */
sealed interface DownloadDetails {
    val id: String
    val url: String
    val fileName: String
    val bytesDownloaded: Long
    val totalBytes: Long?
    val state: DownloadState
    val errorMessage: String?
    val sha256: String?
    val finishedAtMs: Long?
    /**
     * Where the finished file lives outside the app-private folder
     * (Phase 7): the MediaStore or SAF Uri it was published to, or
     * null when it stayed app-private or is not finished yet.
     */
    val publicUri: String?

    data class Live(val task: DownloadTask) : DownloadDetails {
        override val id: String get() = task.id
        override val url: String get() = task.url
        override val fileName: String get() = task.fileName
        override val bytesDownloaded: Long get() = task.bytesDownloaded
        override val totalBytes: Long? get() = task.totalBytes
        override val state: DownloadState get() = task.state
        override val errorMessage: String? get() = task.error?.message
        override val sha256: String? get() = task.sha256
        override val finishedAtMs: Long? get() = task.finishedAtMs
        override val publicUri: String? get() = task.publicUri
    }

    data class FromHistory(val record: DownloadHistoryRecord) : DownloadDetails {
        override val id: String get() = record.id
        override val url: String get() = record.url
        override val fileName: String get() = record.fileName
        override val bytesDownloaded: Long get() = record.bytesDownloaded
        override val totalBytes: Long? get() = record.totalBytes
        override val state: DownloadState get() = record.state
        override val errorMessage: String? get() = record.errorMessage
        override val sha256: String? get() = record.sha256
        override val finishedAtMs: Long? get() = record.finishedAtMs
        override val publicUri: String? get() = record.publicUri
    }
}

/**
 * Pure list mapping for the Downloads screen (Phase 6). The engine
 * publishes one task list; the screen shows four views of it, plus
 * history for finished downloads that left the live list.
 */
object DownloadListFilter {

    /** Tasks for one tab, oldest first. */
    fun filter(tasks: List<DownloadTask>, tab: DownloadsTab): List<DownloadTask> =
        when (tab) {
            DownloadsTab.ACTIVE -> tasks.filter {
                it.state == DownloadState.QUEUED || it.state == DownloadState.DOWNLOADING
            }
            DownloadsTab.PAUSED -> tasks.filter { it.state == DownloadState.PAUSED }
            DownloadsTab.COMPLETED -> tasks.filter { it.state == DownloadState.COMPLETED }
            DownloadsTab.FAILED -> tasks.filter { it.state == DownloadState.FAILED }
        }

    /** How many tasks each tab holds, for the tab labels. */
    fun counts(tasks: List<DownloadTask>): Map<DownloadsTab, Int> =
        DownloadsTab.entries.associateWith { filter(tasks, it).size }

    /**
     * Finds one download for the details screen: the live task first,
     * then a history record. Returns null when neither has the id, and
     * the screen shows a "not found" state instead of crashing.
     */
    fun findDetails(
        tasks: List<DownloadTask>,
        history: List<DownloadHistoryRecord>,
        id: String,
    ): DownloadDetails? {
        tasks.firstOrNull { it.id == id }?.let { return DownloadDetails.Live(it) }
        history.firstOrNull { it.id == id }?.let { return DownloadDetails.FromHistory(it) }
        return null
    }
}
