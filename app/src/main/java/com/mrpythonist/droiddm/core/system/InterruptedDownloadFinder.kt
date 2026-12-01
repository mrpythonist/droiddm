package com.mrpythonist.droiddm.core.system

import com.mrpythonist.droiddm.core.download.DownloadMetadataCodec
import java.io.File

/**
 * Finds downloads a restart (or a kill) interrupted.
 *
 * Pure over a directory: it scans the engine's downloads folder for
 * metadata sidecars (`.json`) that still have their partial file
 * (`.partial`) next to them. Those are exactly the downloads the
 * engine re-queues as paused on the next start (Phase 4 recovery).
 * The boot receiver uses it to tell the user what is waiting; unit
 * tests drive it against a temporary directory.
 */
object InterruptedDownloadFinder {

    data class InterruptedDownload(
        val fileName: String,
        val url: String,
        val bytesDownloaded: Long,
    )

    fun find(downloadsDir: File): List<InterruptedDownload> {
        if (!downloadsDir.isDirectory) return emptyList()
        val sidecars = downloadsDir.listFiles { file -> file.name.endsWith(".json") }
            .orEmpty()
        return sidecars.mapNotNull { sidecar ->
            val metadata = try {
                DownloadMetadataCodec.decode(sidecar.readText())
            } catch (_: Exception) {
                null
            } ?: return@mapNotNull null
            val partial = File(downloadsDir, "${sidecar.nameWithoutExtension}.partial")
            if (!partial.exists() || partial.length() <= 0) return@mapNotNull null
            InterruptedDownload(
                fileName = metadata.fileName,
                url = metadata.url,
                bytesDownloaded = metadata.bytesDownloaded,
            )
        }
    }
}
