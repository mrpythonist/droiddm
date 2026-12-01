package com.mrpythonist.droiddm.core.download

import java.net.URI

/**
 * URL validation for downloads (Phase 4).
 *
 * Only plain HTTP(S) addresses are downloadable. This rejects, before
 * any network access: other schemes (`file:`, `content:`, `javascript:`,
 * `intent:` …), URLs with no host, URLs carrying embedded credentials
 * (a phishing vector; signed links carry their token in the query, not
 * in user-info), and anything with whitespace or control characters.
 *
 * Normalisation lowercases the scheme and host and strips the fragment
 * (fragments never reach the server). The normalised form is what the
 * queue uses for duplicate detection, so the same file linked twice
 * with a different fragment or casing is still one download.
 */
object UrlValidator {

    sealed interface Result {
        /** The URL is downloadable; [normalized] is the canonical form. */
        data class Valid(val normalized: String) : Result

        /** The URL is not downloadable; [reason] is shown to the user. */
        data class Invalid(val reason: String) : Result
    }

    private const val MAX_LENGTH = 2048

    fun validate(raw: String): Result {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.Invalid("Enter a download link.")
        if (trimmed.length > MAX_LENGTH) return Result.Invalid("That link is too long.")
        if (trimmed.any { it.isWhitespace() || it < ' ' }) {
            return Result.Invalid("That link contains spaces or hidden characters.")
        }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return Result.Invalid("That is not a valid link.")
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return Result.Invalid("Only http:// and https:// links can be downloaded.")
        }
        val host = uri.host
        if (host.isNullOrBlank()) {
            return Result.Invalid("That link has no address to download from.")
        }
        if (uri.userInfo != null) {
            return Result.Invalid("Links with a username and password in them are not supported.")
        }
        if (uri.rawPath.isNullOrBlank() || uri.rawPath == "/") {
            return Result.Invalid("That link does not point at a file.")
        }
        return Result.Valid(normalize(uri))
    }

    /** Canonical form: lowercase scheme and host, fragment stripped. */
    fun normalize(uri: URI): String {
        val builder = StringBuilder()
        builder.append(uri.scheme.lowercase()).append("://")
        builder.append(uri.host.lowercase())
        if (uri.port != -1) builder.append(':').append(uri.port)
        builder.append(uri.rawPath)
        if (uri.rawQuery != null) builder.append('?').append(uri.rawQuery)
        return builder.toString()
    }

    /** Convenience: validate and return the normalised URL, or null. */
    fun normalizedOrNull(raw: String): String? =
        when (val result = validate(raw)) {
            is Result.Valid -> result.normalized
            is Result.Invalid -> null
        }
}
