package com.mrpythonist.droiddm.core.download

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Base64

/**
 * File integrity verification (Phase 4).
 *
 * The downloader feeds every received chunk through a SHA-256 digest
 * while it streams to disk, so the hash costs no extra pass over the
 * file. On completion the hash (and the size) is checked against
 * whatever the server promised:
 *
 * - an expected hash supplied by the caller, or
 * - a `Digest: SHA-256=<base64>` response header, when the server
 *   sends one (the only Digest algorithm accepted; MD5 is weak and
 *   is ignored rather than trusted).
 *
 * A mismatch means the bytes are not the file that was asked for, so
 * the download fails instead of handing the user a corrupt file.
 * The partial file is kept, so a manual retry can restart cleanly.
 */
object IntegrityVerifier {

    /** SHA-256 of [bytes], as lowercase hex. */
    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).toHex()
    }

    /** SHA-256 of a whole file, streamed in 64 KiB chunks. */
    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex()
    }

    /** Creates a fresh SHA-256 digest for incremental updates. */
    fun newDigest(): MessageDigest = MessageDigest.getInstance("SHA-256")

    /** True when the finished file matches the expectation, or when
     * there was nothing to check against (no expected hash). */
    fun verify(expectedSha256: String?, actualSha256: String): Boolean {
        if (expectedSha256.isNullOrBlank()) return true
        return expectedSha256.trim().lowercase() == actualSha256.lowercase()
    }

    /**
     * Expected SHA-256 (hex) from response headers, or null. Reads the
     * `Digest` header (`SHA-256=<base64>`); `Content-MD5` is
     * deliberately ignored (MD5 is broken for integrity purposes).
     */
    fun expectedFromHeaders(headers: Map<String, String>): String? {
        val digestHeader = headers.entries
            .firstOrNull { it.key.equals("Digest", ignoreCase = true) }?.value
            ?: return null
        return parseDigestHeader(digestHeader)
    }

    /**
     * Parses `SHA-256=<base64>` (case-insensitive algorithm name, one
     * entry among comma-separated values) into lowercase hex, or null.
     */
    fun parseDigestHeader(header: String?): String? {
        if (header.isNullOrBlank()) return null
        for (part in header.split(',')) {
            val entry = part.trim()
            val equals = entry.indexOf('=')
            if (equals <= 0) continue
            if (!entry.substring(0, equals).trim().equals("SHA-256", ignoreCase = true)) continue
            val base64 = entry.substring(equals + 1).trim().trim('"')
            return try {
                Base64.getDecoder().decode(base64).toHex()
            } catch (_: Exception) {
                null
            }
        }
        return null
    }

    private fun ByteArray.toHex(): String {
        val out = StringBuilder(size * 2)
        for (b in this) {
            out.append(String.format("%02x", b))
        }
        return out.toString()
    }
}
