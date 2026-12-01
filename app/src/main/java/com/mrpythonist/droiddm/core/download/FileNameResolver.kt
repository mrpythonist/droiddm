package com.mrpythonist.droiddm.core.download

import java.io.File
import java.net.URLDecoder

/**
 * File names for downloads (Phase 4).
 *
 * Order of preference, matching how browsers name a download:
 *
 * 1. `Content-Disposition` from the server (`filename*=` RFC 5987 first,
 *    then `filename="..."`), because the server knows the real name.
 * 2. The last segment of the URL path, URL-decoded.
 * 3. `download`, with an extension from the MIME type when one is known.
 *
 * The server's Content-Type is authoritative over the URL extension:
 * a URL ending in `.bin` that serves `application/pdf` is named
 * `.pdf`. It does not override an explicit Content-Disposition name.
 *
 * Every name is sanitised: path separators, control characters and the
 * characters Windows and Android both dislike become `_`, leading dots
 * are stripped (no hidden files, no `..`), and the result is capped so
 * it always fits the filesystem. [safeDestination] is the last line of
 * defence: it refuses to resolve a name outside the downloads
 * directory, so a hostile server header can never write outside it
 * (path traversal).
 */
object FileNameResolver {

    private const val FALLBACK_NAME = "download"
    private const val MAX_NAME_LENGTH = 200

    /**
     * Resolves the file name for a download. `contentDisposition` and
     * `contentType` are the raw response headers (may be null).
     */
    fun resolve(url: String, contentDisposition: String?, contentType: String?): String {
        val fromHeader = parseContentDisposition(contentDisposition)
        val fromUrl = fromHeader ?: fileNameFromUrl(url)
        val base = fromUrl ?: FALLBACK_NAME
        val sanitized = sanitize(base)
        val extension = MimeTypeResolver.extensionForMimeType(
            MimeTypeResolver.cleanMimeType(contentType),
        )
        return when {
            sanitized == FALLBACK_NAME && extension != null -> "$FALLBACK_NAME.$extension"
            // The server's Content-Type is authoritative over the URL:
            // a .bin that is really a PDF gets the PDF extension. An
            // explicit Content-Disposition name is left alone, because
            // there the server named the file itself.
            fromHeader == null && extension != null && hasExtension(sanitized) &&
                sanitized.substringAfterLast('.').lowercase() != extension ->
                sanitized.substringBeforeLast('.') + ".$extension"
            hasExtension(sanitized) -> sanitized
            extension != null -> "$sanitized.$extension"
            else -> sanitized
        }
    }

    /** File name from the last segment of the URL path, or null. */
    fun fileNameFromUrl(url: String): String? {
        val path = try {
            java.net.URI(url).rawPath
        } catch (_: Exception) {
            return null
        } ?: return null
        val last = path.substringAfterLast('/').trim()
        if (last.isBlank()) return null
        return try {
            URLDecoder.decode(last, Charsets.UTF_8.name())
        } catch (_: Exception) {
            last
        }.takeIf { it.isNotBlank() }
    }

    /**
     * Parses a Content-Disposition header. Prefers RFC 5987
     * `filename*=UTF-8''...` (percent-encoded, may carry non-ASCII),
     * then a plain `filename="..."` or `filename=...`. Returns null
     * when the header is absent or carries no usable name.
     */
    fun parseContentDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        // RFC 5987: filename*=UTF-8''%E2%82%AC%20rates.pdf
        val extended = Regex("filename\\*\\s*=\\s*([^;]+)", RegexOption.IGNORE_CASE)
            .find(header)?.groupValues?.getOrNull(1)?.trim()
        if (extended != null) {
            val value = extended.substringAfter("''", extended)
            return try {
                URLDecoder.decode(value, Charsets.UTF_8.name()).takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
        }
        // Plain: filename="report.pdf" or filename=report.pdf
        val plain = Regex(
            "filename\\s*=\\s*\"((?:[^\"\\\\]|\\\\.)*)\"|filename\\s*=\\s*([^;\\s]+)",
            RegexOption.IGNORE_CASE,
        ).find(header) ?: return null
        val quoted = plain.groupValues.getOrNull(1)
        val bare = plain.groupValues.getOrNull(2)
        val raw = if (!quoted.isNullOrBlank()) {
            quoted.replace("\\\"", "\"").replace("\\\\", "\\")
        } else {
            bare
        }
        return raw?.trim()?.takeIf { it.isNotBlank() }
    }

    /** Sanitises a file name: no separators, no control characters, no
     * leading dots, no trailing dots/spaces, capped length. */
    fun sanitize(name: String): String {
        var cleaned = name.map { ch ->
            if (ch < ' ' || ch == '/' || ch == '\\' || ch == ':' || ch == '*' ||
                ch == '?' || ch == '"' || ch == '<' || ch == '>' || ch == '|'
            ) {
                '_'
            } else {
                ch
            }
        }.joinToString("")
        cleaned = cleaned.trim().trimEnd('.', ' ')
        cleaned = cleaned.trimStart('.')
        if (cleaned.isBlank() || cleaned == "." || cleaned == "..") return FALLBACK_NAME
        if (cleaned.length > MAX_NAME_LENGTH) {
            val dot = cleaned.lastIndexOf('.')
            cleaned = if (dot > 0 && cleaned.length - dot <= 12) {
                cleaned.take(MAX_NAME_LENGTH - (cleaned.length - dot)) + cleaned.substring(dot)
            } else {
                cleaned.take(MAX_NAME_LENGTH)
            }
        }
        return cleaned
    }

    /** True when the name is a single safe file name (no separators,
     * no `..`, not blank). */
    fun isSafeFileName(name: String): Boolean {
        if (name.isBlank()) return false
        if (name == "." || name == "..") return false
        if (name.contains('/') || name.contains('\\')) return false
        if (name.contains("..")) return false
        return true
    }

    /**
     * Resolves [fileName] inside [directory] and refuses (returns null)
     * when the result would escape the directory. Callers use the
     * sanitised name from [resolve]; this is the belt-and-braces check
     * for a name that came from anywhere else.
     */
    fun safeDestination(directory: File, fileName: String): File? {
        if (!isSafeFileName(fileName)) return null
        val base = try {
            directory.canonicalFile
        } catch (_: Exception) {
            return null
        }
        val target = try {
            File(base, fileName).canonicalFile
        } catch (_: Exception) {
            return null
        }
        if (target.parentFile != base) return null
        return target
    }

    /** A file name that does not collide with an existing file: appends
     * ` (1)`, ` (2)`, … before the extension. */
    fun uniqueDestination(directory: File, fileName: String): File? {
        val target = safeDestination(directory, fileName) ?: return null
        if (!target.exists()) return target
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        val extension = if (dot > 0) fileName.substring(dot) else ""
        for (n in 1..999) {
            val candidate = safeDestination(directory, "$stem ($n)$extension") ?: return null
            if (!candidate.exists()) return candidate
        }
        return null
    }

    private fun hasExtension(name: String): Boolean {
        val dot = name.lastIndexOf('.')
        return dot > 0 && dot < name.length - 1
    }
}
