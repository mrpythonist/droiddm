package com.mrpythonist.droiddm.core.download

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The custom downloader (Phase 4).
 *
 * Streams a direct HTTP(S) file to disk with OkHttp, 8 KiB at a time,
 * so a multi-gigabyte file never sits in memory. The response body is
 * the only thing read; no HTML is parsed, no media is extracted, and
 * no URL is ever invented — the caller supplies the URL.
 *
 * Resume: when [download] is called with [resumeFrom] > 0 it sends
 * `Range: bytes=<resumeFrom>-` plus `If-Range: <etag>` when an ETag is
 * known. A 206 answer resumes; a 200 answer (server ignored the
 * range, or the resource changed) or a 416 restarts from byte 0 once,
 * and only once. A `Content-Range` whose start does not match the
 * request is treated the same way.
 *
 * Cancellation is real: cancelling the calling coroutine cancels the
 * OkHttp call, which aborts the stream, and [download] throws
 * [CancellationException] so the engine can tell a pause/cancel apart
 * from a failure. Progress is reported per chunk.
 */
class OkHttpDownloader(private val client: OkHttpClient) {

    /** What a HEAD request learned about a URL, or null when the
     * server would not answer HEAD (the engine falls back to GET). */
    data class HeadInfo(
        val contentLength: Long?,
        val etag: String?,
        val contentDisposition: String?,
        val contentType: String?,
        val acceptRanges: Boolean,
        val finalUrl: String,
    )

    /** A finished download: the partial file now holds the whole file. */
    data class DownloadResult(
        /** Bytes in the file (including any resumed prefix). */
        val bytesDownloaded: Long,
        val totalBytes: Long?,
        val etag: String?,
        val mimeType: String?,
        val contentDisposition: String?,
        val sha256: String,
        val finalUrl: String,
    )

    sealed interface Outcome {
        data class Success(val result: DownloadResult) : Outcome
        data class Failed(val error: DownloadError) : Outcome
    }

    /** Best-effort HEAD: headers only, no body. Null on any failure. */
    suspend fun head(url: String): HeadInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).head().build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                HeadInfo(
                    contentLength = response.header("Content-Length")?.toLongOrNull()
                        ?: response.body?.contentLength()?.takeIf { it >= 0 },
                    etag = response.header("ETag"),
                    contentDisposition = response.header("Content-Disposition"),
                    contentType = response.header("Content-Type"),
                    acceptRanges = ResumePolicy.acceptsRanges(response.header("Accept-Ranges")),
                    finalUrl = response.request.url.toString(),
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Downloads [url] into [partialFile] (appending when
     * [resumeFrom] > 0). [onProgress] receives cumulative bytes and
     * the total when known. Returns [Outcome.Success] only when the
     * file is complete and its hash checks out; anything else is
     * [Outcome.Failed]. Throws [CancellationException] when the
     * calling coroutine is cancelled (pause / cancel).
     */
    suspend fun download(
        url: String,
        partialFile: File,
        resumeFrom: Long = 0,
        etag: String? = null,
        expectedSha256: String? = null,
        onProgress: (bytesDownloaded: Long, totalBytes: Long?) -> Unit = { _, _ -> },
    ): Outcome {
        var offset = resumeFrom
        var currentEtag = etag
        var restarted = false
        while (true) {
            when (val attempt = attempt(url, partialFile, offset, currentEtag, expectedSha256, onProgress)) {
                is AttemptResult.Done -> return attempt.outcome
                is AttemptResult.Restart -> {
                    if (restarted) {
                        return Outcome.Failed(
                            DownloadError.Network("The server would not resume this download."),
                        )
                    }
                    restarted = true
                    partialFile.delete()
                    offset = 0
                    currentEtag = null
                }
            }
        }
    }

    private sealed interface AttemptResult {
        data class Done(val outcome: Outcome) : AttemptResult
        object Restart : AttemptResult
    }

    private suspend fun attempt(
        url: String,
        partialFile: File,
        resumeFrom: Long,
        etag: String?,
        expectedSha256: String?,
        onProgress: (Long, Long?) -> Unit,
    ): AttemptResult = suspendCancellableCoroutine { cont ->
        val requestBuilder = Request.Builder().url(url)
        if (resumeFrom > 0) {
            requestBuilder.header("Range", "bytes=$resumeFrom-")
            if (etag != null) requestBuilder.header("If-Range", etag)
        }
        val call = client.newCall(requestBuilder.build())
        cont.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (cont.isCancelled || call.isCanceled()) {
                    if (cont.isActive) cont.resumeWithException(CancellationException("Download cancelled"))
                } else if (cont.isActive) {
                    cont.resume(AttemptResult.Done(Outcome.Failed(mapIoError(e))))
                }
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    if (cont.isActive) {
                        cont.resume(
                            streamResponse(
                                response, partialFile, resumeFrom, etag,
                                expectedSha256, onProgress,
                            ),
                        )
                    }
                } catch (ce: CancellationException) {
                    if (cont.isActive) cont.resumeWithException(ce)
                } catch (e: IOException) {
                    if (!cont.isActive) {
                        // Already resumed; nothing to do.
                    } else if (cont.isCancelled || call.isCanceled()) {
                        cont.resumeWithException(CancellationException("Download cancelled"))
                    } else {
                        cont.resume(AttemptResult.Done(Outcome.Failed(mapIoError(e))))
                    }
                } finally {
                    response.close()
                }
            }
        })
    }

    private fun streamResponse(
        response: Response,
        partialFile: File,
        resumeFrom: Long,
        etag: String?,
        expectedSha256: String?,
        onProgress: (Long, Long?) -> Unit,
    ): AttemptResult {
        val code = response.code
        when {
            code == 404 || code == 410 -> return AttemptResult.Done(
                Outcome.Failed(DownloadError.Expired("The server says this file is gone (HTTP $code).")),
            )
            code == 416 -> return AttemptResult.Restart
            code == 200 && resumeFrom > 0 -> return AttemptResult.Restart
            code !in 200..299 -> return AttemptResult.Done(
                Outcome.Failed(DownloadError.HttpError(code)),
            )
        }
        val contentRange = response.header("Content-Range")
        val totalBytes: Long? = if (code == 206) {
            val start = ResumePolicy.parseContentRangeStart(contentRange)
            if (start != null && start != resumeFrom) return AttemptResult.Restart
            ResumePolicy.parseContentRangeTotal(contentRange)
                ?: response.header("Content-Length")?.toLongOrNull()
        } else {
            response.header("Content-Length")?.toLongOrNull()
                ?: response.body?.contentLength()?.takeIf { it >= 0 }
        }
        val body = response.body
            ?: return AttemptResult.Done(
                Outcome.Failed(DownloadError.Network("The server sent no body.")),
            )
        val digest = IntegrityVerifier.newDigest()
        var bytesDownloaded = resumeFrom
        val append = resumeFrom > 0 && code == 206
        if (append && resumeFrom > 0) {
            // The hash covers the whole file, so the bytes already on
            // disk must go through the digest before the new bytes do.
            java.io.FileInputStream(partialFile).use { input ->
                val buffer = ByteArray(8 * 1024)
                var remaining = resumeFrom
                var read = 0
                while (remaining > 0 &&
                    input.read(
                        buffer,
                        0,
                        minOf(buffer.size.toLong(), remaining).toInt(),
                    ).also { read = it } != -1
                ) {
                    digest.update(buffer, 0, read)
                    remaining -= read
                }
            }
        }
        FileOutputStream(partialFile, append).use { output ->
            body.byteStream().use { input ->
                val buffer = ByteArray(8 * 1024)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                    output.write(buffer, 0, read)
                    bytesDownloaded += read
                    onProgress(bytesDownloaded, totalBytes)
                }
            }
        }
        if (totalBytes != null && bytesDownloaded != totalBytes) {
            return AttemptResult.Done(
                Outcome.Failed(
                    DownloadError.Network(
                        "The download ended early: got $bytesDownloaded of $totalBytes bytes.",
                    ),
                ),
            )
        }
        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
        val expected = expectedSha256 ?: IntegrityVerifier.expectedFromHeaders(
            response.headers.toMultimap().mapValues { it.value.firstOrNull() ?: "" },
        )
        if (!IntegrityVerifier.verify(expected, sha256)) {
            return AttemptResult.Done(
                Outcome.Failed(
                    DownloadError.IntegrityMismatch(
                        "The downloaded file does not match the expected checksum.",
                    ),
                ),
            )
        }
        return AttemptResult.Done(
            Outcome.Success(
                DownloadResult(
                    bytesDownloaded = bytesDownloaded,
                    totalBytes = totalBytes,
                    etag = response.header("ETag") ?: etag,
                    mimeType = response.header("Content-Type"),
                    contentDisposition = response.header("Content-Disposition"),
                    sha256 = sha256,
                    finalUrl = response.request.url.toString(),
                ),
            ),
        )
    }

    private fun mapIoError(e: IOException): DownloadError {
        val message = e.message.orEmpty()
        return when {
            message.contains("ENOSPC", ignoreCase = true) ||
                message.contains("No space left", ignoreCase = true) ->
                DownloadError.InsufficientStorage(
                    "There is not enough free space for this file.",
                )
            else -> DownloadError.Network(e.message ?: "The connection broke.")
        }
    }
}
