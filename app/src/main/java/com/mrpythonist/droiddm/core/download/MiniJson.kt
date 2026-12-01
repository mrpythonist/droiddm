package com.mrpythonist.droiddm.core.download

/**
 * Minimal JSON for DroidDM's own small records (Phase 4).
 *
 * The app deliberately has no JSON library dependency, and
 * `org.json` lives in the Android framework, so it cannot run in
 * plain JVM unit tests. This is a tiny, strict writer/parser for
 * flat objects whose values are strings, longs, or null — exactly
 * the shape of [DownloadHistoryRecord] and [DownloadMetadata].
 * It is not a general JSON parser: it rejects anything it does not
 * understand instead of guessing.
 */
object MiniJson {

    /** Escapes one string value (without the surrounding quotes). */
    fun escape(value: String): String {
        val out = StringBuilder(value.length + 2)
        for (ch in value) {
            when (ch) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                '\u000C' -> out.append("\\f")
                else -> {
                    if (ch < ' ') {
                        out.append(String.format("\\u%04x", ch.code))
                    } else {
                        out.append(ch)
                    }
                }
            }
        }
        return out.toString()
    }

    fun stringField(name: String, value: String?): String {
        val rendered = if (value == null) "null" else "\"${escape(value)}\""
        return "\"${escape(name)}\":$rendered"
    }

    fun longField(name: String, value: Long?): String =
        "\"${escape(name)}\":${value?.toString() ?: "null"}"

    fun objectOf(vararg fields: String): String = "{${fields.joinToString(",")}}"

    fun arrayOf(vararg items: String): String = "[${items.joinToString(",")}]"

    /**
     * Parses a flat JSON object (`{"key": "value", "n": 12, "x": null}`)
     * into a map of raw values (strings unescaped, numbers as their
     * text, null as null). Returns null when the text is not such an
     * object. Nested objects and arrays are not supported and return
     * null, which is how a corrupt record is detected.
     */
    fun parseObject(json: String): Map<String, String?>? {
        val text = json.trim()
        if (!text.startsWith("{") || !text.endsWith("}")) return null
        val inner = text.substring(1, text.length - 1).trim()
        if (inner.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String?>()
        var i = 0
        while (i < inner.length) {
            while (i < inner.length && inner[i].isWhitespace()) i++
            if (i >= inner.length) break
            val key = readString(inner, i) ?: return null
            i = key.second
            while (i < inner.length && inner[i].isWhitespace()) i++
            if (i >= inner.length || inner[i] != ':') return null
            i++
            while (i < inner.length && inner[i].isWhitespace()) i++
            if (i >= inner.length) return null
            val value: String?
            if (inner.startsWith("null", i)) {
                value = null
                i += 4
            } else if (inner[i] == '"') {
                val read = readString(inner, i) ?: return null
                value = read.first
                i = read.second
            } else {
                val start = i
                while (i < inner.length && inner[i] != ',' && inner[i] != '}') i++
                value = inner.substring(start, i).trim()
                if (value.isEmpty()) return null
            }
            out[key.first] = value
            while (i < inner.length && inner[i].isWhitespace()) i++
            if (i < inner.length && inner[i] == ',') {
                i++
                continue
            }
            if (i < inner.length) return null
        }
        return out
    }

    /**
     * Splits a top-level JSON array into its object elements
     * (each element must be a flat object). Returns null on bad input.
     */
    fun splitObjectArray(json: String): List<String>? {
        val text = json.trim()
        if (!text.startsWith("[") || !text.endsWith("]")) return null
        val inner = text.substring(1, text.length - 1).trim()
        if (inner.isEmpty()) return emptyList()
        val items = ArrayList<String>()
        var i = 0
        var depth = 0
        var inString = false
        var escaped = false
        var start = 0
        while (i < inner.length) {
            val ch = inner[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
            } else {
                when (ch) {
                    '"' -> inString = true
                    '{', '[' -> depth++
                    '}', ']' -> depth--
                    ',' -> if (depth == 0) {
                        items.add(inner.substring(start, i).trim())
                        start = i + 1
                    }
                }
            }
            i++
        }
        items.add(inner.substring(start).trim())
        return items
    }

    /** Reads a quoted string at [start]; returns the value and the
     * index just past the closing quote, or null. */
    private fun readString(text: String, start: Int): Pair<String, Int>? {
        if (start >= text.length || text[start] != '"') return null
        val out = StringBuilder()
        var i = start + 1
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> return out.toString() to i + 1
                ch == '\\' -> {
                    if (i + 1 >= text.length) return null
                    when (val esc = text[i + 1]) {
                        '"' -> out.append('"')
                        '\\' -> out.append('\\')
                        '/' -> out.append('/')
                        'n' -> out.append('\n')
                        'r' -> out.append('\r')
                        't' -> out.append('\t')
                        'b' -> out.append('\b')
                        'f' -> out.append('\u000C')
                        'u' -> {
                            if (i + 5 >= text.length) return null
                            val code = text.substring(i + 2, i + 6).toIntOrNull(16)
                                ?: return null
                            out.append(code.toChar())
                            i += 4
                        }
                        else -> return null
                    }
                    i += 2
                }
                ch < ' ' -> return null
                else -> {
                    out.append(ch)
                    i++
                }
            }
        }
        return null
    }
}
