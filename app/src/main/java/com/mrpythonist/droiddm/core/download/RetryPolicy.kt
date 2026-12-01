package com.mrpythonist.droiddm.core.download

/**
 * Retry policy for failed downloads (Phase 4).
 *
 * Only failures that could plausibly succeed on another attempt are
 * retried: broken connections, timeouts, and server-side errors
 * (408, 429, 5xx). A wrong URL, an expired link, no free space, or a
 * hash mismatch will fail the same way every time, so the engine does
 * not waste the user's battery and data retrying them; the user can
 * still retry manually, which restarts from scratch.
 *
 * Delays grow exponentially (1s, 2s, 4s …) up to a cap, with no jitter:
 * the schedule is deterministic, which keeps the unit tests honest.
 */
data class RetryPolicy(
    /** Attempts in total, including the first try. */
    val maxAttempts: Int = 3,
    /** Delay after the first failure. */
    val baseDelayMs: Long = 1_000L,
    /** Longest delay between attempts. */
    val maxDelayMs: Long = 30_000L,
    /** Multiplier applied after each failure. */
    val multiplier: Double = 2.0,
) {
    init {
        require(maxAttempts >= 1) { "maxAttempts must be at least 1" }
        require(baseDelayMs >= 0) { "baseDelayMs must not be negative" }
        require(multiplier >= 1.0) { "multiplier must be at least 1" }
    }

    /** True when [attempt] (1-based, the attempt that just failed) may
     * be followed by another attempt. */
    fun shouldRetry(attempt: Int, error: DownloadError): Boolean =
        attempt < maxAttempts && error.isRetryable

    /** Delay before attempt `attempt + 1`, after failure number
     * [attempt] (1-based). */
    fun delayForAttempt(attempt: Int): Long {
        var delay = baseDelayMs.toDouble()
        repeat((attempt - 1).coerceAtLeast(0)) { delay *= multiplier }
        return delay.toLong().coerceAtMost(maxDelayMs)
    }
}
