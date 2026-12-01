package com.mrpythonist.droiddm.core.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment

/**
 * Android DownloadManager integration (Phase 4).
 *
 * DroidDM's own OkHttp downloader is the primary path: it is the one
 * with progress, pause/resume, queueing, and integrity checks. The
 * system DownloadManager is the fallback hand-off: when the user
 * explicitly chooses it (or the custom path cannot handle a link),
 * the download is handed to the OS, which runs it in its own service
 * with its own notifications. The engine records the hand-off in
 * history, and [query] reads the system state back on demand — no
 * polling loop, no broadcast receiver.
 *
 * The destination is the public Downloads folder, so the file is
 * visible in the user's file manager. `setDestinationInExternalPublicDir`
 * is deprecated since API 29 for direct app writes, but it remains
 * the supported way to tell DownloadManager where to put a file;
 * Phase 7 revisits this with MediaStore when the download location
 * settings land.
 */
class SystemDownloadManager(private val context: Context) {

    /** A system download's current state, read on demand. */
    data class SystemDownloadStatus(
        val state: DownloadState,
        val bytesDownloaded: Long,
        val totalBytes: Long?,
        val error: DownloadError?,
        /** Content URI of the finished file, when available. */
        val fileUri: Uri?,
    )

    private fun manager(): DownloadManager? =
        context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager

    /**
     * Hands a download to the system manager. Returns the system
     * download id, or null when the manager is unavailable (some
     * devices disable it) or the request was rejected.
     */
    @Suppress("DEPRECATION")
    fun enqueue(url: String, fileName: String): Long? {
        val dm = manager() ?: return null
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(fileName)
            .setDescription("Downloaded with DroidDM")
            .setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
            )
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)
        return try {
            dm.enqueue(request)
        } catch (_: Exception) {
            null
        }
    }

    /** Reads the current state of a handed-off download, or null
     * when the id is unknown (finished downloads are pruned by the
     * system, and a null means "ask history instead"). */
    fun query(id: Long): SystemDownloadStatus? {
        val dm = manager() ?: return null
        val cursor = try {
            dm.query(DownloadManager.Query().setFilterById(id))
        } catch (_: Exception) {
            return null
        } ?: return null
        cursor.use {
            if (!it.moveToFirst()) return null
            val status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
            val bytes = it.getLong(
                it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR),
            )
            val total = it.getLong(
                it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES),
            ).takeIf { value -> value >= 0 }
            val uriString = it.getString(
                it.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI),
            )
            val state = mapStatus(status)
            return SystemDownloadStatus(
                state = state,
                bytesDownloaded = bytes,
                totalBytes = total,
                error = if (state == DownloadState.FAILED) mapFailure(reason) else null,
                fileUri = uriString?.let { value -> Uri.parse(value) },
            )
        }
    }

    fun cancel(id: Long) {
        try {
            manager()?.remove(id)
        } catch (_: Exception) {
            // Already gone; nothing to cancel.
        }
    }

    companion object {
        /** Maps a DownloadManager status constant to a task state. */
        fun mapStatus(status: Int): DownloadState = when (status) {
            DownloadManager.STATUS_PENDING -> DownloadState.QUEUED
            DownloadManager.STATUS_RUNNING -> DownloadState.DOWNLOADING
            DownloadManager.STATUS_PAUSED -> DownloadState.PAUSED
            DownloadManager.STATUS_SUCCESSFUL -> DownloadState.COMPLETED
            DownloadManager.STATUS_FAILED -> DownloadState.FAILED
            else -> DownloadState.FAILED
        }

        /** Maps a DownloadManager failure reason to a task error. */
        fun mapFailure(reason: Int): DownloadError = when (reason) {
            DownloadManager.ERROR_INSUFFICIENT_SPACE ->
                DownloadError.InsufficientStorage(
                    "There is not enough free space for this file.",
                )
            DownloadManager.ERROR_FILE_ERROR,
            DownloadManager.ERROR_FILE_ALREADY_EXISTS ->
                DownloadError.Unknown("The system download could not write the file.")
            DownloadManager.ERROR_CANNOT_RESUME,
            DownloadManager.ERROR_DEVICE_NOT_FOUND,
            DownloadManager.ERROR_HTTP_DATA_ERROR,
            DownloadManager.ERROR_TOO_MANY_REDIRECTS ->
                DownloadError.Network("The download was interrupted.")
            DownloadManager.ERROR_UNHANDLED_HTTP_CODE ->
                DownloadError.Unknown("The server returned a status the system downloader cannot handle.")
            else -> DownloadError.Unknown("The system download failed (reason $reason).")
        }
    }
}
