package com.mrpythonist.droiddm.core.download

import java.util.UUID

/**
 * The download task model (Phase 4).
 *
 * A task is immutable data: the engine copies it with updates and
 * publishes the list through a StateFlow, so the UI (Phase 6) and the
 * overlay (Phase 5) always see the same snapshot. Nothing here touches
 * the network or the filesystem; the downloader and the engine do that.
 *
 * Only direct, user-supplied HTTP(S) resources are ever downloaded.
 * Detection never produces a URL (MediaSession exposes none), so a task
 * always starts from a URL the user typed or shared (Phase 5).
 */
data class DownloadTask(
    /** Stable id, also used for the temp/partial/metadata files. */
    val id: String = UUID.randomUUID().toString(),
    /** Normalised URL (see [UrlValidator]); the fragment is stripped. */
    val url: String,
    /** Final file name, resolved before the download starts when the
     * server answered HEAD, otherwise from the URL; fixed up from the
     * GET response headers on completion. */
    val fileName: String,
    /** MIME type from the server (Content-Type) or the file extension. */
    val mimeType: String?,
    val state: DownloadState,
    /** Bytes written to the partial file so far. */
    val bytesDownloaded: Long = 0,
    /** Total bytes when the server told us (Content-Length / Content-Range). */
    val totalBytes: Long? = null,
    /** ETag the server returned, used to validate a resume (If-Range). */
    val etag: String? = null,
    /** SHA-256 of the completed file, when the download finished cleanly. */
    val sha256: String? = null,
    /**
     * Where the finished file lives outside the app-private folder
     * (Phase 7): the MediaStore or SAF Uri it was published to, or
     * null when it stayed app-private.
     */
    val publicUri: String? = null,
    /** Most recent bytes-per-second while downloading, or null. */
    val speedBytesPerSec: Long? = null,
    /** Estimated milliseconds left while downloading, or null. */
    val etaMs: Long? = null,
    val error: DownloadError? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val finishedAtMs: Long? = null,
) {
    /** 0..1 progress when the total is known, or null. */
    val progress: Float?
        get() = totalBytes?.takeIf { it > 0 }?.let { bytesDownloaded.toFloat() / it }

    /** True while the task is using a download slot. */
    val isActive: Boolean get() = state == DownloadState.QUEUED || state == DownloadState.DOWNLOADING

    /** True once the task will never run again without a manual retry. */
    val isTerminal: Boolean
        get() = state == DownloadState.COMPLETED ||
            state == DownloadState.FAILED ||
            state == DownloadState.CANCELLED ||
            state == DownloadState.HANDED_OFF
}

/** Lifecycle of one download. */
enum class DownloadState {
    /** Waiting for a free slot in the queue. */
    QUEUED,
    /** Actively receiving bytes. */
    DOWNLOADING,
    /** Stopped by the user (or the engine) with the partial file kept,
     * so it can resume where it stopped when the server allows it. */
    PAUSED,
    /** Finished, size and hash verified. */
    COMPLETED,
    /** Failed; see [DownloadTask.error]. Retryable failures are retried
     * by the engine first (see [RetryPolicy]); a manual retry restarts
     * from scratch. */
    FAILED,
    /** Stopped by the user and discarded; the partial file is deleted. */
    CANCELLED,
    /** Handed to the system DownloadManager instead of the custom
     * downloader (see [SystemDownloadManager]). */
    HANDED_OFF,
}

/** Why a download failed. The engine uses [isRetryable] to decide
 * whether an automatic retry makes sense at all. */
sealed class DownloadError(val message: String) {
    /** The URL itself is not a downloadable HTTP(S) address. */
    class InvalidUrl(message: String) : DownloadError(message)

    /** The server answered with an HTTP error status. */
    class HttpError(val code: Int) : DownloadError("Server returned HTTP $code")

    /** The resource is gone or its link expired (HTTP 404/410). */
    class Expired(message: String = "The link has expired or the file is gone") :
        DownloadError(message)

    /** The connection broke mid-transfer (network change, server closed
     * the connection, timeout). Retrying may succeed. */
    class Network(message: String) : DownloadError(message)

    /** Not enough free space for the file. */
    class InsufficientStorage(message: String) : DownloadError(message)

    /** The finished bytes do not match the expected size or hash. */
    class IntegrityMismatch(message: String) : DownloadError(message)

    /** Anything else unexpected. */
    class Unknown(message: String) : DownloadError(message)

    /** True when trying the same request again could plausibly work. */
    val isRetryable: Boolean
        get() = when (this) {
            is Network -> true
            is HttpError -> code == 408 || code == 429 || code >= 500
            else -> false
        }
}
