package com.mrpythonist.droiddm.core.download

/**
 * MIME types (Phase 4).
 *
 * Two directions, both pure lookups over the formats DroidDM supports
 * plus the common file types a direct link is likely to point at:
 *
 * - extension -> MIME type, to fill in [DownloadTask.mimeType] when the
 *   server sends no Content-Type;
 * - MIME type -> extension, to give a downloaded file a usable name
 *   when the URL has no extension at all.
 *
 * The server's Content-Type always wins over the extension. Unknown
 * types stay null rather than guessed as `application/octet-stream`:
 * a null MIME type is honest, a wrong one is not.
 */
object MimeTypeResolver {

    private val BY_EXTENSION: Map<String, String> = mapOf(
        "mp4" to "video/mp4",
        "m4v" to "video/mp4",
        "mov" to "video/quicktime",
        "webm" to "video/webm",
        "mkv" to "video/x-matroska",
        "avi" to "video/x-msvideo",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "aac" to "audio/aac",
        "ogg" to "audio/ogg",
        "opus" to "audio/opus",
        "flac" to "audio/flac",
        "wav" to "audio/wav",
        "pdf" to "application/pdf",
        "zip" to "application/zip",
        "apk" to "application/vnd.android.package-archive",
        "epub" to "application/epub+zip",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "bmp" to "image/bmp",
        "svg" to "image/svg+xml",
        "txt" to "text/plain",
        "csv" to "text/csv",
        "html" to "text/html",
        "htm" to "text/html",
        "xml" to "application/xml",
        "json" to "application/json",
        "doc" to "application/msword",
        "docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "xls" to "application/vnd.ms-excel",
        "xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "ppt" to "application/vnd.ms-powerpoint",
        "pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "7z" to "application/x-7z-compressed",
        "rar" to "application/vnd.rar",
        "tar" to "application/x-tar",
        "gz" to "application/gzip",
    )

    private val BY_MIME: Map<String, String> = run {
        // First extension wins for MIME types with several spellings.
        val out = LinkedHashMap<String, String>()
        for ((extension, mime) in BY_EXTENSION) {
            out.putIfAbsent(mime, extension)
        }
        out
    }

    /** MIME type for a file extension (without the dot), or null. */
    fun mimeTypeForExtension(extension: String?): String? {
        if (extension.isNullOrBlank()) return null
        return BY_EXTENSION[extension.trim().lowercase().trimStart('.')]
    }

    /** A file extension (without the dot) for a MIME type, or null. */
    fun extensionForMimeType(mimeType: String?): String? {
        val clean = cleanMimeType(mimeType) ?: return null
        return BY_MIME[clean]
    }

    /**
     * Strips parameters (`; charset=utf-8`) and lowercases a raw
     * Content-Type value. Returns null for a blank value or one that is
     * not shaped like `type/subtype`.
     */
    fun cleanMimeType(raw: String?): String? {
        val value = raw?.substringBefore(';')?.trim()?.lowercase() ?: return null
        if (value.isBlank()) return null
        val slash = value.indexOf('/')
        if (slash <= 0 || slash == value.length - 1) return null
        if (value.any { it.isWhitespace() }) return null
        return value
    }
}
