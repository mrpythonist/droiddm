package com.mrpythonist.droiddm.core.integration

import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.download.FileNameResolver
import com.mrpythonist.droiddm.core.download.MimeTypeResolver
import com.mrpythonist.droiddm.core.download.OkHttpDownloader
import com.mrpythonist.droiddm.core.download.UrlValidator
import java.net.URI

/**
 * Validates a download candidate before the panel offers it (Phase 5).
 *
 * A candidate is only `Ready` when it is a real, direct, downloadable
 * file: a valid http(s) URL that is not an app's watch/share page, and
 * whose server answers HEAD with a supported file type (or, when the
 * server will not answer HEAD, whose extension names a supported file).
 * Everything else is `NotDownloadable` or `Error`, and the panel shows
 * the reason instead of a download button. This is the rule that stops
 * misleading download buttons: a YouTube watch link, a web page, a
 * protected stream, or a dead link never reaches the engine as a
 * download the user was promised.
 *
 * The check never downloads a body: HEAD only. The engine does its
 * own HEAD again when the download starts (Phase 4), so a file that
 * changed between check and start is still handled safely there.
 */
class DownloadCandidateValidator(
    private val downloader: OkHttpDownloader =
        OkHttpDownloader(DownloadEngine.defaultClient()),
) {

    sealed interface CandidateOutcome {
        /** A real downloadable file. The panel may offer the download. */
        data class Ready(
            val url: String,
            val media: SupportedMedia,
            val fileName: String,
            val contentLength: Long?,
            val mimeType: String?,
        ) : CandidateOutcome

        /** Checked, and it is not a downloadable file. No download button. */
        data class NotDownloadable(val reason: String) : CandidateOutcome

        /** Could not be checked (bad link, server unreachable). No download button. */
        data class Error(val reason: String) : CandidateOutcome
    }

    suspend fun validate(rawUrl: String): CandidateOutcome {
        val normalized = when (val result = UrlValidator.validate(rawUrl)) {
            is UrlValidator.Result.Invalid -> return CandidateOutcome.Error(result.reason)
            is UrlValidator.Result.Valid -> result.normalized
        }
        mediaPageReason(normalized)?.let { return CandidateOutcome.NotDownloadable(it) }

        val head = try {
            downloader.head(normalized)
        } catch (_: Exception) {
            null
        }
        if (head != null) {
            val fileName = FileNameResolver.resolve(
                head.finalUrl,
                head.contentDisposition,
                head.contentType,
            )
            val mime = head.contentType?.let { MimeTypeResolver.cleanMimeType(it) }
            return when (val classification = MediaTypeClassifier.classify(mime, extensionOf(fileName))) {
                is Classification.Supported -> CandidateOutcome.Ready(
                    url = head.finalUrl,
                    media = classification.media,
                    fileName = fileName,
                    contentLength = head.contentLength,
                    mimeType = mime,
                )
                is Classification.WebPage ->
                    CandidateOutcome.NotDownloadable(classification.reason)
                is Classification.ProtectedStream ->
                    CandidateOutcome.NotDownloadable(classification.reason)
                Classification.Unknown -> CandidateOutcome.NotDownloadable(
                    "DroidDM could not tell what kind of file this link points at. " +
                        "Only direct links to video, audio, documents, archives, apps, or images can be downloaded.",
                )
            }
        }

        // The server would not answer HEAD. Fall back to the extension
        // alone: a supported extension is still a real file, and the
        // engine re-checks with its own HEAD when the download starts.
        // Anything else stays unchecked rather than guessed.
        val extension = extensionOf(normalized.substringAfterLast('/'))
        return when (val classification = MediaTypeClassifier.classify(null, extension)) {
            is Classification.Supported -> CandidateOutcome.Ready(
                url = normalized,
                media = classification.media,
                fileName = FileNameResolver.fileNameFromUrl(normalized)?.let {
                    FileNameResolver.sanitize(it)
                } ?: "download",
                contentLength = null,
                mimeType = null,
            )
            is Classification.WebPage ->
                CandidateOutcome.NotDownloadable(classification.reason)
            is Classification.ProtectedStream ->
                CandidateOutcome.NotDownloadable(classification.reason)
            Classification.Unknown -> CandidateOutcome.Error(
                "DroidDM could not reach the server to check this link. " +
                    "Check the link and your connection, then try again.",
            )
        }
    }

    /**
     * Watch/share pages of the supported apps are never direct files,
     * however they arrive (typed, pasted, or shared). The check is by
     * host, so a direct file on a CDN host (for example fbcdn.net) is
     * not caught by it. Returns the honest reason, or null when the URL
     * is not a known media page.
     */
    fun mediaPageReason(normalizedUrl: String): String? {
        val host = try {
            URI(normalizedUrl).host?.lowercase()
        } catch (_: Exception) {
            null
        } ?: return null
        return when {
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ->
                "YouTube links are watch pages, not downloadable files. " +
                    "YouTube does not expose a file to download, and DroidDM never bypasses that. " +
                    "A direct file link is needed instead."
            host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch" ->
                "Facebook links are posts and watch pages, not downloadable files. " +
                    "Facebook does not expose a file to download. A direct file link is needed instead."
            host == "instagram.com" || host.endsWith(".instagram.com") ->
                "Instagram links are posts and reels pages, not downloadable files. " +
                    "Instagram does not expose a file to download. A direct file link is needed instead."
            else -> null
        }
    }

    private fun extensionOf(fileName: String): String? =
        fileName.substringAfterLast('.', "").takeIf { it.isNotEmpty() && it != fileName }
}
