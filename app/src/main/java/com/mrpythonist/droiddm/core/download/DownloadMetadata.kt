package com.mrpythonist.droiddm.core.download

/**
 * Metadata for a partial download (Phase 4).
 *
 * Written next to the partial file whenever a download stops with
 * bytes on disk (pause, app killed, network lost), so a later resume
 * can prove the partial file still belongs to the same resource:
 * the URL, the ETag, the total size, and how many bytes were already
 * written. Without this file a resume would be a guess.
 *
 * Stored as a tiny JSON file (`<taskId>.json` in the downloads
 * directory), encoded with [MiniJson] for the same reason as history:
 * no JSON library in the app, and the codec must be unit-testable.
 */
data class DownloadMetadata(
    val url: String,
    val etag: String?,
    val totalBytes: Long?,
    val bytesDownloaded: Long,
    val fileName: String,
)

object DownloadMetadataCodec {

    fun encode(metadata: DownloadMetadata): String =
        MiniJson.objectOf(
            MiniJson.stringField("url", metadata.url),
            MiniJson.stringField("etag", metadata.etag),
            MiniJson.longField("totalBytes", metadata.totalBytes),
            MiniJson.longField("bytesDownloaded", metadata.bytesDownloaded),
            MiniJson.stringField("fileName", metadata.fileName),
        )

    fun decode(json: String): DownloadMetadata? {
        val map = MiniJson.parseObject(json) ?: return null
        val url = map["url"] ?: return null
        val fileName = map["fileName"] ?: return null
        val bytes = map["bytesDownloaded"]?.toLongOrNull() ?: return null
        return DownloadMetadata(
            url = url,
            etag = map["etag"],
            totalBytes = map["totalBytes"]?.toLongOrNull(),
            bytesDownloaded = bytes,
            fileName = fileName,
        )
    }
}
