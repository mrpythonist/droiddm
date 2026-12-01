package com.mrpythonist.droiddm.core.download

/**
 * Download history (Phase 4).
 *
 * History is a local record of finished downloads — completed,
 * failed, cancelled, and handed off to the system manager — kept on
 * the device only, newest first, capped at [MAX_RECORDS]. It is what
 * Phase 6 shows as the download list, and it is also how the engine
 * answers "did I already download this?" without re-downloading.
 *
 * The codec is hand-written over [MiniJson] (no JSON library in the
 * app, and `org.json` cannot run in unit tests). Decoding is
 * tolerant: a corrupt record is skipped, a corrupt file decodes to
 * an empty history — history must never crash the app.
 */
data class DownloadHistoryRecord(
    val id: String,
    val url: String,
    val fileName: String,
    val bytesDownloaded: Long,
    val totalBytes: Long?,
    val state: DownloadState,
    val errorMessage: String?,
    val sha256: String?,
    val finishedAtMs: Long,
    /**
     * Where the finished file lives outside the app-private folder
     * (Phase 7): the MediaStore or SAF Uri it was published to, or
     * null when it stayed app-private. Old records decode to null.
     */
    val publicUri: String? = null,
)

object DownloadHistoryCodec {

    const val MAX_RECORDS = 100

    fun encode(records: List<DownloadHistoryRecord>): String {
        val items = records.take(MAX_RECORDS).map { record ->
            MiniJson.objectOf(
                MiniJson.stringField("id", record.id),
                MiniJson.stringField("url", record.url),
                MiniJson.stringField("fileName", record.fileName),
                MiniJson.longField("bytesDownloaded", record.bytesDownloaded),
                MiniJson.longField("totalBytes", record.totalBytes),
                MiniJson.stringField("state", record.state.name),
                MiniJson.stringField("errorMessage", record.errorMessage),
                MiniJson.stringField("sha256", record.sha256),
                MiniJson.longField("finishedAtMs", record.finishedAtMs),
                MiniJson.stringField("publicUri", record.publicUri),
            )
        }
        return MiniJson.arrayOf(*items.toTypedArray())
    }

    fun decode(json: String): List<DownloadHistoryRecord> {
        val items = MiniJson.splitObjectArray(json) ?: return emptyList()
        val out = ArrayList<DownloadHistoryRecord>()
        for (item in items) {
            val map = MiniJson.parseObject(item) ?: continue
            val id = map["id"] ?: continue
            val url = map["url"] ?: continue
            val fileName = map["fileName"] ?: continue
            val state = try {
                DownloadState.valueOf(map["state"] ?: continue)
            } catch (_: Exception) {
                continue
            }
            val bytes = map["bytesDownloaded"]?.toLongOrNull() ?: continue
            val finishedAt = map["finishedAtMs"]?.toLongOrNull() ?: continue
            out.add(
                DownloadHistoryRecord(
                    id = id,
                    url = url,
                    fileName = fileName,
                    bytesDownloaded = bytes,
                    totalBytes = map["totalBytes"]?.toLongOrNull(),
                    state = state,
                    errorMessage = map["errorMessage"],
                    sha256 = map["sha256"],
                    finishedAtMs = finishedAt,
                    publicUri = map["publicUri"],
                ),
            )
        }
        return out
    }
}
