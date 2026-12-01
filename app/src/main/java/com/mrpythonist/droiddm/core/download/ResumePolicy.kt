package com.mrpythonist.droiddm.core.download

/**
 * Resume decisions for partial downloads (Phase 4).
 *
 * HTTP resume works with two headers: the client sends
 * `Range: bytes=<already-have>-` and `If-Range: <etag>`. The server
 * answers 206 (same resource, resume) or 200 (resource changed or
 * ranges not supported, start over). This object makes the
 * client-side half of that decision before a request goes out, and
 * parses the server's `Content-Range` answer afterwards.
 *
 * Rule: resume only when the resource can be proven to be the same
 * one that produced the partial file. An ETag mismatch, or a stored
 * ETag that cannot be checked against the server's, means restart —
 * resuming into a different file would corrupt it silently.
 */
object ResumePolicy {

    sealed interface Decision {
        /** Continue at [offset] with `Range: bytes=<offset>-`. */
        data class Resume(val offset: Long) : Decision

        /** Discard the partial file and download from byte 0. */
        object Restart : Decision

        /** The partial file already holds the whole resource. */
        object AlreadyComplete : Decision
    }

    /**
     * Decides what to do with a partial file of [existingBytes].
     *
     * @param totalBytes total size of the resource, when known (from a
     *   HEAD response or stored metadata).
     * @param storedEtag ETag recorded when the partial file was written,
     *   or null when the server never sent one.
     * @param serverEtag ETag the server just sent (HEAD), or null when
     *   unknown yet (the GET response decides then).
     * @param serverSupportsRanges true when the server answered
     *   `Accept-Ranges: bytes` (HEAD) or the caller already knows it.
     */
    fun decide(
        existingBytes: Long,
        totalBytes: Long?,
        storedEtag: String?,
        serverEtag: String?,
        serverSupportsRanges: Boolean,
    ): Decision {
        if (existingBytes <= 0) return Decision.Restart
        if (totalBytes != null && existingBytes >= totalBytes) {
            return Decision.AlreadyComplete
        }
        if (!serverSupportsRanges) return Decision.Restart
        if (storedEtag != null && serverEtag != null && storedEtag != serverEtag) {
            return Decision.Restart
        }
        if (storedEtag == null && serverEtag != null) {
            // Cannot prove the partial file came from this resource.
            return Decision.Restart
        }
        return Decision.Resume(existingBytes)
    }

    /** Parses the total size out of a `Content-Range` header
     * (`bytes 100-199/1000` or `bytes asterisk/1000`), or null. */
    fun parseContentRangeTotal(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val total = header.substringAfter('/', "").trim()
        return total.toLongOrNull()?.takeIf { it >= 0 }
    }

    /** Parses the first byte of a `Content-Range` header, or null. */
    fun parseContentRangeStart(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val range = header.substringBefore('/').trim().removePrefix("bytes").trim()
        return range.substringBefore('-').toLongOrNull()?.takeIf { it >= 0 }
    }

    /** True when the server advertises byte ranges. */
    fun acceptsRanges(acceptRangesHeader: String?): Boolean =
        acceptRangesHeader?.trim()?.equals("bytes", ignoreCase = true) == true
}
