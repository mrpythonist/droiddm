package com.mrpythonist.droiddm.core.integration

/**
 * Extracts URLs from shared text (Phase 5).
 *
 * When another app shares text into DroidDM (Android Share menu,
 * `ACTION_SEND` with `text/plain`), the shared text is usually a
 * sentence with a link inside it ("Check this out https://…"), not a
 * bare URL. This pulls the links out so the panel can validate them.
 * Pure string work, no Android classes, unit-tested.
 */
object SharedUrlExtractor {

    private val URL_REGEX = Regex("""https?://[^\s"'<>]+""")

    /** Characters that end a sentence but are never part of a pasted URL. */
    private val TRAILING_PUNCTUATION = setOf('.', ',', ';', ':', '!', '?', ')', ']', '"', '\'')

    /** Every distinct http(s) URL in [text], in order, or empty. */
    fun extractUrls(text: String?): List<String> {
        if (text.isNullOrBlank()) return emptyList()
        return URL_REGEX.findAll(text)
            .map { trimTrailingPunctuation(it.value) }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    /** The first URL in [text], or null when there is none. */
    fun firstUrl(text: String?): String? = extractUrls(text).firstOrNull()

    private fun trimTrailingPunctuation(url: String): String {
        var end = url.length
        while (end > 0 && url[end - 1] in TRAILING_PUNCTUATION) end--
        return url.substring(0, end)
    }
}
