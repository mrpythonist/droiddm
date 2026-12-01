package com.mrpythonist.droiddm.core.integration

import com.mrpythonist.droiddm.core.download.MimeTypeResolver

/**
 * What kind of file a download candidate is (Phase 5).
 *
 * Only direct files are downloadable. A link that opens a web page, a
 * protected stream playlist, or an app's watch/share page is not a file,
 * and the panel must say so instead of offering a download button for
 * it. The classification is deliberately conservative: anything it
 * cannot recognise is [Classification.Unknown], never guessed.
 */
enum class SupportedMedia {
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    APP,
    IMAGE,
    /** A recognised file type that fits no other category (e.g. .txt). */
    OTHER,
}

sealed interface Classification {
    /** A real downloadable file. */
    data class Supported(val media: SupportedMedia, val mimeType: String?) : Classification

    /** The link opens a web page (or another non-file resource). */
    data class WebPage(val reason: String) : Classification

    /** A protected stream playlist (HLS/DASH) or DRM manifest, not a file. */
    data class ProtectedStream(val reason: String) : Classification

    /** Nothing known about this resource: neither a supported file nor a page. */
    object Unknown : Classification
}

object MediaTypeClassifier {

    private val PROTECTED_EXTENSIONS = setOf("m3u8", "m3u", "mpd")
    private val PROTECTED_MIME_TYPES = setOf(
        "application/x-mpegurl",
        "application/vnd.apple.mpegurl",
        "application/dash+xml",
        "application/vnd.ms-sstr+xml",
    )
    private val WEB_PAGE_MIME_TYPES = setOf(
        "text/html",
        "application/xhtml+xml",
    )
    private val WEB_PAGE_EXTENSIONS = setOf("html", "htm", "php", "asp", "aspx", "jsp")

    /**
     * Classifies a resource from its server Content-Type and/or its file
     * extension. Either input may be null; the server's MIME type wins
     * when both are known. The extension is used only when the MIME type
     * is absent or generic (`application/octet-stream`).
     */
    fun classify(mimeType: String?, extension: String?): Classification {
        val cleanMime = MimeTypeResolver.cleanMimeType(mimeType)
        val cleanExt = extension?.trim()?.lowercase()?.trimStart('.')
            ?.takeIf { it.isNotEmpty() }

        if (cleanExt in PROTECTED_EXTENSIONS || cleanMime in PROTECTED_MIME_TYPES) {
            return Classification.ProtectedStream(
                "This is a protected stream, not a downloadable file. " +
                    "DroidDM never bypasses DRM or stream protection.",
            )
        }
        if (cleanMime in WEB_PAGE_MIME_TYPES || cleanExt in WEB_PAGE_EXTENSIONS) {
            return Classification.WebPage(
                "This link opens a web page, not a file. Only direct file links can be downloaded.",
            )
        }
        val fromMime = cleanMime?.let { mediaForMime(it) }
        if (fromMime != null) return Classification.Supported(fromMime, cleanMime)
        val fromExt = cleanExt?.let { MimeTypeResolver.mimeTypeForExtension(it) }
            ?.let { mediaForMime(it) }
        if (fromExt != null) return Classification.Supported(fromExt, cleanMime)
        return Classification.Unknown
    }

    /** The supported media category for a clean MIME type, or null. */
    fun mediaForMime(mimeType: String): SupportedMedia? = when {
        mimeType.startsWith("video/") -> SupportedMedia.VIDEO
        mimeType.startsWith("audio/") -> SupportedMedia.AUDIO
        mimeType.startsWith("image/") -> SupportedMedia.IMAGE
        mimeType == "application/pdf" -> SupportedMedia.DOCUMENT
        mimeType == "application/zip" ||
            mimeType == "application/x-7z-compressed" ||
            mimeType == "application/vnd.rar" ||
            mimeType == "application/x-tar" ||
            mimeType == "application/gzip" -> SupportedMedia.ARCHIVE
        mimeType == "application/vnd.android.package-archive" -> SupportedMedia.APP
        mimeType == "application/epub+zip" ||
            mimeType == "text/plain" ||
            mimeType == "text/csv" ||
            mimeType == "application/json" ||
            mimeType == "application/xml" ||
            mimeType == "application/msword" ||
            mimeType == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
            mimeType == "application/vnd.ms-excel" ||
            mimeType == "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ||
            mimeType == "application/vnd.ms-powerpoint" ||
            mimeType == "application/vnd.openxmlformats-officedocument.presentationml.presentation" ->
            SupportedMedia.DOCUMENT
        mimeType == "application/octet-stream" -> SupportedMedia.OTHER
        else -> null
    }
}
