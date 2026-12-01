package com.mrpythonist.droiddm.core.security

/**
 * URL redaction for anything a human might read (Phase 8).
 *
 * Download links often carry signed tokens in the query string, and
 * a token in a log line, a crash report, or an error message is a
 * credential leak. The app writes no logs at all (verified: no
 * `android.util.Log` call anywhere in the app), but error messages
 * from the network layer can still carry a URL, and those messages
 * are shown to the user and kept in download history. [scrubText]
 * is the single choke point: every exception message that becomes a
 * user-visible error passes through it.
 *
 * [redactUrl] keeps the scheme, host, and path — enough to tell
 * which server and file failed — and drops the query and the
 * fragment, where tokens live. A URL that does not parse is replaced
 * with a plain label rather than echoed.
 *
 * Pure logic, no Android dependency, unit-tested.
 */
object UrlRedactor {

    private val urlPattern = Regex("https?://[^\\s\"'<>]+", RegexOption.IGNORE_CASE)

    /** Redacts one URL: scheme, host, and path kept; query and
     * fragment dropped. Unparseable input becomes a plain label. */
    fun redactUrl(url: String): String {
        val trimmed = url.trim()
        val match = Regex(
            "^(https?)://([^/?#]+)([^?#]*)",
            RegexOption.IGNORE_CASE,
        ).find(trimmed) ?: return "a link"
        val scheme = match.groupValues[1].lowercase()
        val host = match.groupValues[2].lowercase()
        val path = match.groupValues[3]
        val shown = if (path.isEmpty()) "/" else path
        return "$scheme://$host$shown?redacted"
    }

    /**
     * Replaces every http(s) URL inside [text] with its redacted
     * form. Text with no URL passes through unchanged.
     */
    fun scrubText(text: String): String =
        urlPattern.replace(text) { result -> redactUrl(result.value) }
}
