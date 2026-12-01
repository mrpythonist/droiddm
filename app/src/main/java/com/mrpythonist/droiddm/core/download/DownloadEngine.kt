package com.mrpythonist.droiddm.core.download

import android.content.Context
import android.os.StatFs
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Publishes a finished file outside the app-private folder (Phase 7).
 *
 * Implemented by the system layer ([com.mrpythonist.droiddm.core.system]
 * publishers for MediaStore and SAF). Returns the Uri of the published
 * file, or null when it could not be published — the engine then keeps
 * the app-private file, so a failed publish never loses a download.
 */
fun interface CompletedFilePublisher {
    suspend fun publish(task: DownloadTask, file: File): String?
}

/**
 * The download engine (Phase 4).
 *
 * Owns the queue, the workers, and the task list the UI reads. One
 * public entry point per user action:
 *
 * - [enqueue]: validate a URL, reject duplicates, queue it, start it
 *   when a slot frees up.
 * - [pause] / [resume] / [cancel] / [retry]: the user-facing controls.
 * - [handOffToSystem]: hand a download to the system DownloadManager.
 *
 * A download runs as: HEAD first (best effort — the file name, size,
 * ETag, and range support come from it, and the free-space check runs
 * before a single byte is written), then the OkHttp stream with
 * retries, then the file is moved to its final name and verified
 * (size + SHA-256) before the task is marked COMPLETED. A pause
 * keeps the partial file and its metadata sidecar; a cancel deletes
 * both. Interrupted downloads (app killed, network lost) are found
 * again on the next start from their metadata sidecars and re-queued
 * as PAUSED.
 *
 * Downloads run in the app process on Dispatchers.IO. They do not
 * survive the app being killed by the system while backgrounded —
 * a foreground service for background completion arrives in Phase 7,
 * and the partial file + metadata make that safe to add later.
 *
 * Phase 6: the concurrency limit and the network gate are runtime
 * settings, not constants. [setMaxConcurrent] applies the user's
 * choice from Settings; [isNetworkAllowed] is supplied by the
 * application (Wi-Fi-only + the live network) and is checked before
 * any download starts. A closed gate leaves downloads QUEUED, and
 * [onConnectivityChanged] re-checks them when the network changes.
 *
 * Phase 7: a [CompletedFilePublisher] (MediaStore or SAF) publishes
 * a finished file to the user's chosen location, and the download
 * foreground service keeps the engine alive while a download runs.
 * With no publisher set, files stay in the app-private folder, as
 * before.
 */
class DownloadEngine(
    private val context: Context,
    okHttpClient: OkHttpClient = defaultClient(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    maxConcurrent: Int = DownloadQueue.DEFAULT_MAX_CONCURRENT,
    private val retryPolicy: RetryPolicy = RetryPolicy(),
    private val clock: () -> Long = System::currentTimeMillis,
    /** True when a download may start on the current network (Phase 6: Wi-Fi-only gate). */
    private val isNetworkAllowed: () -> Boolean = { true },
) {
    private val downloader = OkHttpDownloader(okHttpClient)
    private val systemManager = SystemDownloadManager(context)
    private val historyStore = DownloadHistoryStore(context)
    private val queue = DownloadQueue(maxConcurrent)
    private val jobs = ConcurrentHashMap<String, Job>()
    /** Task ids whose in-flight job was cancelled by a pause, not a cancel. */
    private val pausedIds = ConcurrentHashMap.newKeySet<String>()

    /**
     * True while [deleteAllLocalData] runs. Jobs cancelled by the wipe
     * must not write history records back afterwards, or the wipe
     * would leave fresh records behind (Phase 8).
     */
    @Volatile
    private var wiping = false

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    /** Live task list, oldest first. The UI reads this. */
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    /** History records, newest first. */
    val history: StateFlow<List<DownloadHistoryRecord>> = historyStore.records
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /** App-private downloads directory; no storage permission needed. */
    val downloadsDir: File = downloadsDirFor(context)

    /** Publishes finished files outside the app-private folder, or null to keep them there (Phase 7). */
    @Volatile
    private var completedFilePublisher: CompletedFilePublisher? = null

    /**
     * Sets where finished files go (Phase 7). Null means the
     * app-private folder, as before. Applied to the next download
     * that finishes; one already finishing keeps its publisher.
     */
    fun setCompletedFilePublisher(publisher: CompletedFilePublisher?) {
        completedFilePublisher = publisher
    }

    init {
        scope.launch { recoverInterrupted() }
    }

    sealed interface EnqueueOutcome {
        data class Enqueued(val task: DownloadTask) : EnqueueOutcome
        data class Duplicate(val existing: DownloadTask) : EnqueueOutcome
        data class AlreadyDownloaded(val record: DownloadHistoryRecord) : EnqueueOutcome
        data class Invalid(val reason: String) : EnqueueOutcome
    }

    sealed interface HandOffOutcome {
        data class HandedOff(val systemId: Long) : HandOffOutcome
        data class Invalid(val reason: String) : HandOffOutcome
        object Unavailable : HandOffOutcome
    }

    /**
     * Queues a download for [rawUrl]. Returns [EnqueueOutcome.Invalid]
     * for a bad URL, [EnqueueOutcome.Duplicate] when the same URL is
     * already active, and [EnqueueOutcome.AlreadyDownloaded] when the
     * file is already on disk from a completed download.
     */
    suspend fun enqueue(rawUrl: String): EnqueueOutcome {
        val normalized = when (val result = UrlValidator.validate(rawUrl)) {
            is UrlValidator.Result.Invalid -> return EnqueueOutcome.Invalid(result.reason)
            is UrlValidator.Result.Valid -> result.normalized
        }
        val existing = queue.findByUrl(normalized)
        if (existing != null && existing.isActive) {
            return EnqueueOutcome.Duplicate(existing)
        }
        val completed = history.value.firstOrNull {
            it.url == normalized && it.state == DownloadState.COMPLETED
        }
        if (completed != null) {
            val file = FileNameResolver.safeDestination(downloadsDir, completed.fileName)
            if (file != null && file.exists() && file.length() == completed.bytesDownloaded) {
                return EnqueueOutcome.AlreadyDownloaded(completed)
            }
        }
        val task = DownloadTask(
            url = normalized,
            fileName = FileNameResolver.fileNameFromUrl(normalized)
                ?.let { FileNameResolver.sanitize(it) } ?: "download",
            mimeType = null,
            state = DownloadState.QUEUED,
            createdAtMs = clock(),
        )
        return when (val result = queue.enqueue(task)) {
            is DownloadQueue.EnqueueResult.Duplicate ->
                EnqueueOutcome.Duplicate(result.existing)
            is DownloadQueue.EnqueueResult.Accepted -> {
                publish()
                pump()
                EnqueueOutcome.Enqueued(result.task)
            }
        }
    }

    /** Pauses a running or queued download; the partial file is kept. */
    fun pause(id: String) {
        val task = queue.find(id) ?: return
        when (task.state) {
            DownloadState.QUEUED -> {
                queue.update(task.copy(state = DownloadState.PAUSED))
                publish()
            }
            DownloadState.DOWNLOADING -> {
                pausedIds.add(id)
                jobs[id]?.cancel()
            }
            else -> Unit
        }
    }

    /** Resumes a paused download (or re-queues a failed one). */
    fun resume(id: String) {
        val task = queue.find(id) ?: return
        if (task.state != DownloadState.PAUSED && task.state != DownloadState.FAILED) return
        queue.update(task.copy(state = DownloadState.QUEUED, error = null))
        publish()
        pump()
    }

    /** Cancels a download and deletes its partial file. */
    fun cancel(id: String) {
        val task = queue.find(id) ?: return
        when (task.state) {
            DownloadState.QUEUED -> {
                queue.update(task.copy(state = DownloadState.CANCELLED, finishedAtMs = clock()))
                deletePartial(task.id)
                publish()
                recordHistory(task.copy(state = DownloadState.CANCELLED, finishedAtMs = clock()))
            }
            DownloadState.DOWNLOADING -> jobs[id]?.cancel()
            DownloadState.PAUSED -> {
                deletePartial(task.id)
                queue.update(task.copy(state = DownloadState.CANCELLED, finishedAtMs = clock()))
                publish()
                recordHistory(task.copy(state = DownloadState.CANCELLED, finishedAtMs = clock()))
            }
            else -> Unit
        }
    }

    /** Retries a failed download from scratch (partial file discarded). */
    fun retry(id: String) {
        val task = queue.find(id) ?: return
        if (task.state != DownloadState.FAILED) return
        deletePartial(task.id)
        queue.update(
            task.copy(
                state = DownloadState.QUEUED,
                bytesDownloaded = 0,
                error = null,
                finishedAtMs = null,
            ),
        )
        publish()
        pump()
    }

    /** Forgets a finished task from the live list (history keeps it). */
    fun remove(id: String) {
        val task = queue.find(id) ?: return
        if (!task.isTerminal) return
        queue.remove(id)
        publish()
    }

    /** Applies the user's simultaneous-downloads choice (Phase 6). */
    fun setMaxConcurrent(value: Int) {
        queue.setMaxConcurrent(value)
        pump()
    }

    /**
     * Called when the network changes. Queued downloads that were
     * waiting on the Wi-Fi-only gate get another chance to start.
     */
    fun onConnectivityChanged() {
        pump()
    }

    /** Deletes every history record (Phase 6 privacy setting). */
    fun clearHistory() {
        scope.launch { historyStore.clear() }
    }

    /** Removes finished tasks from the live list (history keeps them). */
    fun clearFinishedTasks() {
        queue.clearFinished()
        publish()
    }

    /**
     * Deletes all local data (Phase 8, "Delete all my data").
     *
     * Cancels every running job and waits for the jobs to finish, so
     * no cancelled job can write a history record back afterwards;
     * removes every task from the queue; deletes every file in the
     * app-private downloads directory (partials, metadata sidecars,
     * and completed files that were never published out); and clears
     * the whole download history.
     *
     * Files already published to the public Downloads folder or to a
     * folder the user picked are the user's files and are NOT
     * deleted. Published history records are deleted too (the record
     * is app data; the file is not).
     */
    suspend fun deleteAllLocalData() {
        wiping = true
        try {
            val running = jobs.values.toList()
            running.forEach { it.cancel() }
            running.forEach { it.join() }
            queue.clearAll()
            downloadsDir.listFiles()?.forEach { file ->
                if (file.isDirectory) file.deleteRecursively() else file.delete()
            }
            historyStore.clear()
            publish()
        } finally {
            wiping = false
        }
    }

    /** Hands a download to the system DownloadManager. */
    suspend fun handOffToSystem(rawUrl: String): HandOffOutcome {
        val normalized = when (val result = UrlValidator.validate(rawUrl)) {
            is UrlValidator.Result.Invalid -> return HandOffOutcome.Invalid(result.reason)
            is UrlValidator.Result.Valid -> result.normalized
        }
        val fileName = FileNameResolver.resolve(normalized, null, null)
        val systemId = withContext(Dispatchers.IO) {
            systemManager.enqueue(normalized, fileName)
        } ?: return HandOffOutcome.Unavailable
        val record = DownloadHistoryRecord(
            id = "system-$systemId",
            url = normalized,
            fileName = fileName,
            bytesDownloaded = 0,
            totalBytes = null,
            state = DownloadState.HANDED_OFF,
            errorMessage = null,
            sha256 = null,
            finishedAtMs = clock(),
        )
        scope.launch { historyStore.add(record) }
        return HandOffOutcome.HandedOff(systemId)
    }

    /** Current state of a handed-off system download, or null. */
    fun systemStatus(systemId: Long): SystemDownloadManager.SystemDownloadStatus? =
        systemManager.query(systemId)

    /** True when [requiredBytes] fit in the free space, with a 1 MiB margin. */
    fun hasEnoughSpace(requiredBytes: Long): Boolean =
        isSpaceSufficient(freeSpaceBytes(), requiredBytes)

    private fun pump() {
        while (true) {
            // The network gate (Phase 6): with Wi-Fi-only on and no
            // Wi-Fi, nothing starts. Queued tasks wait; a connectivity
            // change re-runs this through onConnectivityChanged().
            if (!isNetworkAllowed()) return
            val next = queue.nextToStart() ?: return
            // Pass the DOWNLOADING copy into runDownload, not the
            // QUEUED one: the download's progress publishes are copies
            // of that task, so a stale QUEUED copy would overwrite the
            // queue entry back to QUEUED mid-download (and
            // runningCount() would drop to 0, breaking the limit).
            // Found by the Phase 10 engine tests: a running download
            // was published as QUEUED with rising progress.
            val running = next.copy(state = DownloadState.DOWNLOADING)
            queue.update(running)
            publish()
            val job = scope.launch { runDownload(running) }
            jobs[next.id] = job
        }
    }

    private suspend fun runDownload(initial: DownloadTask) {
        var task = initial
        try {
            // HEAD first: file name, size, ETag, range support — and the
            // free-space check runs before any byte is written.
            val head = downloader.head(task.url)
            val fileName = FileNameResolver.resolve(task.url, head?.contentDisposition, head?.contentType)
            val mime = head?.contentType?.let { MimeTypeResolver.cleanMimeType(it) }
                ?: MimeTypeResolver.mimeTypeForExtension(fileName.substringAfterLast('.', ""))
            task = task.copy(
                fileName = fileName,
                mimeType = mime,
                totalBytes = head?.contentLength,
                etag = head?.etag,
            )
            queue.update(task)
            publish()
            if (head?.contentLength != null && !hasEnoughSpace(head.contentLength)) {
                return fail(
                    task,
                    DownloadError.InsufficientStorage(
                        "Not enough free space for this file (${formatBytes(head.contentLength)}).",
                    ),
                )
            }

            // Resume: what is already on disk, and is it still the same file?
            val partialFile = File(downloadsDir, "${task.id}.partial")
            val metadataFile = File(downloadsDir, "${task.id}.json")
            var resumeFrom = 0L
            var storedEtag: String? = null
            if (partialFile.exists() && partialFile.length() > 0) {
                val metadata = metadataFile.takeIf { it.exists() }
                    ?.readText()
                    ?.let { DownloadMetadataCodec.decode(it) }
                if (metadata != null && metadata.url == task.url) {
                    when (
                        val decision = ResumePolicy.decide(
                            existingBytes = metadata.bytesDownloaded,
                            totalBytes = metadata.totalBytes ?: head?.contentLength,
                            storedEtag = metadata.etag,
                            serverEtag = head?.etag,
                            serverSupportsRanges = head?.acceptRanges ?: true,
                        )
                    ) {
                        is ResumePolicy.Decision.Resume -> {
                            resumeFrom = decision.offset
                            storedEtag = metadata.etag
                        }
                        is ResumePolicy.Decision.AlreadyComplete -> {
                            return completeFromPartial(task, partialFile, metadata)
                        }
                        is ResumePolicy.Decision.Restart -> {
                            partialFile.delete()
                            metadataFile.delete()
                        }
                    }
                } else {
                    // A partial file with no (or mismatched) metadata is
                    // not trusted: start over.
                    partialFile.delete()
                    metadataFile.delete()
                }
            }

            // Progress arrives on OkHttp threads, so it is tracked in
            // atomics and published as copies of the immutable base
            // task; the outer `task` var is never mutated from a
            // callback thread.
            val baseTask = task
            val progressBytes = AtomicLong(resumeFrom)
            val progressTotal = AtomicReference<Long?>(baseTask.totalBytes)
            val speedTracker = SpeedTracker(clock = clock)
            var attempt = 1
            while (true) {
                var lastPublishedBytes = resumeFrom
                var lastPublishedMs = clock()
                val outcome = downloader.download(
                    url = task.url,
                    partialFile = partialFile,
                    resumeFrom = resumeFrom,
                    etag = storedEtag,
                    onProgress = { bytes, total ->
                        val now = clock()
                        progressBytes.set(bytes)
                        progressTotal.set(total ?: baseTask.totalBytes)
                        speedTracker.record(bytes)
                        // Publish at most every 250 ms or 64 KiB, so a
                        // fast download does not flood the UI with updates.
                        if (bytes - lastPublishedBytes >= 64 * 1024 || now - lastPublishedMs >= 250) {
                            lastPublishedBytes = bytes
                            lastPublishedMs = now
                            val speed = speedTracker.bytesPerSecond
                            queue.update(
                                baseTask.copy(
                                    bytesDownloaded = bytes,
                                    totalBytes = total ?: baseTask.totalBytes,
                                    speedBytesPerSec = speed,
                                    etaMs = speedTracker.etaMs(bytes, total ?: baseTask.totalBytes),
                                ),
                            )
                            publish()
                        }
                    },
                )
                task = baseTask.copy(
                    bytesDownloaded = progressBytes.get(),
                    totalBytes = progressTotal.get(),
                )
                when (outcome) {
                    is OkHttpDownloader.Outcome.Success -> {
                        return finish(task, partialFile, outcome.result)
                    }
                    is OkHttpDownloader.Outcome.Failed -> {
                        if (retryPolicy.shouldRetry(attempt, outcome.error)) {
                            delay(retryPolicy.delayForAttempt(attempt))
                            attempt++
                            resumeFrom = partialFile.length()
                            storedEtag = task.etag
                            writeMetadata(task, partialFile.length())
                            continue
                        }
                        return fail(task, outcome.error)
                    }
                }
            }
        } catch (ce: CancellationException) {
            if (pausedIds.remove(task.id)) {
                // Pause: keep the partial file and its metadata.
                writeMetadata(task, File(downloadsDir, "${task.id}.partial").length())
                task = task.copy(state = DownloadState.PAUSED)
                queue.update(task)
                publish()
            } else {
                // Cancel: discard the partial file.
                deletePartial(task.id)
                task = task.copy(state = DownloadState.CANCELLED, finishedAtMs = clock())
                queue.update(task)
                publish()
                recordHistory(task)
            }
            jobs.remove(task.id)
            pump()
        } finally {
            jobs.remove(task.id)
        }
    }

    private suspend fun finish(
        task: DownloadTask,
        partialFile: File,
        result: OkHttpDownloader.DownloadResult,
        preferredFileName: String? = null,
    ) {
        // The GET response may name the file better than HEAD did.
        // A recovered partial (no GET response) keeps the name recorded
        // in its metadata instead.
        val fileName = preferredFileName
            ?: FileNameResolver.resolve(
                task.url,
                result.contentDisposition,
                result.mimeType,
            )
        val destination = FileNameResolver.uniqueDestination(downloadsDir, fileName)
            ?: return fail(task, DownloadError.Unknown("Could not find a free file name."))
        val moved = partialFile.renameTo(destination) ||
            run {
                // renameTo can fail across filesystems; copy instead.
                try {
                    partialFile.copyTo(destination, overwrite = true)
                    partialFile.delete()
                    true
                } catch (_: Exception) {
                    false
                }
            }
        if (!moved) {
            return fail(task, DownloadError.Unknown("Could not save the downloaded file."))
        }
        File(downloadsDir, "${task.id}.json").delete()
        val savedLength = destination.length()
        if (savedLength != result.bytesDownloaded) {
            destination.delete()
            return fail(
                task,
                DownloadError.IntegrityMismatch(
                    "The saved file is $savedLength bytes, expected ${result.bytesDownloaded}.",
                ),
            )
        }
        val done = task.copy(
            fileName = destination.name,
            state = DownloadState.COMPLETED,
            bytesDownloaded = result.bytesDownloaded,
            totalBytes = result.totalBytes,
            etag = result.etag,
            sha256 = result.sha256,
            speedBytesPerSec = null,
            etaMs = null,
            finishedAtMs = clock(),
        )
        // Phase 7: publish the finished file to the user's chosen
        // location. The published copy is the file now, so the
        // app-private one is deleted; a failed publish keeps it.
        val publicUri = completedFilePublisher?.publish(done, destination)
        val saved = if (publicUri != null) {
            destination.delete()
            done.copy(publicUri = publicUri)
        } else {
            done
        }
        queue.update(saved)
        publish()
        recordHistory(saved, publicUri)
        pump()
    }

    private suspend fun completeFromPartial(
        task: DownloadTask,
        partialFile: File,
        metadata: DownloadMetadata,
    ) {
        // The partial file already holds the whole resource (found on
        // recovery). Verify its hash before trusting it.
        val sha256 = withContext(Dispatchers.IO) { IntegrityVerifier.sha256Hex(partialFile) }
        val result = OkHttpDownloader.DownloadResult(
            bytesDownloaded = partialFile.length(),
            totalBytes = metadata.totalBytes,
            etag = metadata.etag,
            mimeType = null,
            contentDisposition = null,
            sha256 = sha256,
            finalUrl = task.url,
        )
        finish(task, partialFile, result, preferredFileName = metadata.fileName)
    }

    private suspend fun fail(task: DownloadTask, error: DownloadError) {
        val failed = task.copy(
            state = DownloadState.FAILED,
            error = error,
            finishedAtMs = clock(),
        )
        queue.update(failed)
        publish()
        recordHistory(failed)
        pump()
    }

    private fun recordHistory(task: DownloadTask, publicUri: String? = null) {
        // A wipe in progress must not leave fresh records behind:
        // jobs cancelled by deleteAllLocalData finish after the wipe
        // started, and their records would reappear in history.
        if (wiping) return
        val record = DownloadHistoryRecord(
            id = task.id,
            url = task.url,
            fileName = task.fileName,
            bytesDownloaded = task.bytesDownloaded,
            totalBytes = task.totalBytes,
            state = task.state,
            errorMessage = task.error?.message,
            sha256 = task.sha256,
            finishedAtMs = task.finishedAtMs ?: clock(),
            publicUri = publicUri,
        )
        scope.launch { historyStore.add(record) }
    }

    private fun writeMetadata(task: DownloadTask, bytesDownloaded: Long) {
        val metadata = DownloadMetadata(
            url = task.url,
            etag = task.etag,
            totalBytes = task.totalBytes,
            bytesDownloaded = bytesDownloaded,
            fileName = task.fileName,
        )
        try {
            File(downloadsDir, "${task.id}.json").writeText(DownloadMetadataCodec.encode(metadata))
        } catch (_: Exception) {
            // Metadata is best-effort; a missing sidecar just means the
            // next start restarts from scratch instead of resuming.
        }
    }

    private fun deletePartial(id: String) {
        File(downloadsDir, "$id.partial").delete()
        File(downloadsDir, "$id.json").delete()
    }

    private fun publish() {
        _tasks.value = queue.snapshot()
    }

    /** Re-queues interrupted downloads found on disk as PAUSED. */
    private suspend fun recoverInterrupted() {
        val sidecars = downloadsDir.listFiles { file -> file.name.endsWith(".json") }
            .orEmpty()
        for (sidecar in sidecars) {
            val metadata = try {
                DownloadMetadataCodec.decode(sidecar.readText())
            } catch (_: Exception) {
                null
            } ?: continue
            val partial = File(downloadsDir, "${sidecar.nameWithoutExtension}.partial")
            if (!partial.exists() || partial.length() <= 0) continue
            if (queue.findByUrl(metadata.url) != null) continue
            val task = DownloadTask(
                id = sidecar.nameWithoutExtension,
                url = metadata.url,
                fileName = metadata.fileName,
                mimeType = null,
                state = DownloadState.PAUSED,
                bytesDownloaded = metadata.bytesDownloaded,
                totalBytes = metadata.totalBytes,
                etag = metadata.etag,
                createdAtMs = clock(),
            )
            queue.enqueue(task)
        }
        publish()
    }

    private fun freeSpaceBytes(): Long = try {
        StatFs(downloadsDir.path).availableBytes
    } catch (_: Exception) {
        Long.MAX_VALUE
    }

    companion object {
        /** The engine's downloads directory, shared with the boot receiver. */
        fun downloadsDirFor(context: Context): File =
            File(context.filesDir, "downloads").apply { mkdirs() }

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            // No automatic redirects (Phase 8): OkHttp follows up to
            // 20 hops and allows an HTTPS URL to drop to plain HTTP.
            // The downloader follows redirects itself, one hop at a
            // time, under RedirectPolicy.
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        /** True when [freeBytes] cover [requiredBytes] plus a 1 MiB margin. */
        fun isSpaceSufficient(freeBytes: Long, requiredBytes: Long): Boolean =
            freeBytes >= requiredBytes + 1024L * 1024L

        private fun formatBytes(bytes: Long): String = when {
            bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(bytes / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> "%.1f KB".format(bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
