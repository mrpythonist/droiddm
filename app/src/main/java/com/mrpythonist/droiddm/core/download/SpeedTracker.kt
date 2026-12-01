package com.mrpythonist.droiddm.core.download

/**
 * Download speed and remaining-time estimation (Phase 4).
 *
 * Keeps a rolling window of (time, cumulative bytes) samples and
 * derives the speed from the oldest sample still in the window, so a
 * single fast or slow chunk does not swing the number wildly. The
 * clock is injectable so tests can drive time exactly.
 *
 * Speed is null until at least 500 ms of transfer has been observed;
 * showing a speed from a few milliseconds of data would be noise.
 * ETA is null when the total size is unknown or no speed is known.
 */
class SpeedTracker(
    private val windowMs: Long = 5_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val samples = ArrayDeque<Pair<Long, Long>>()

    /** Records the cumulative bytes downloaded at the current time. */
    fun record(bytesDownloaded: Long) {
        val now = clock()
        // Ignore duplicate timestamps (no time passed, no speed to learn).
        if (samples.isNotEmpty() && samples.last().first == now) {
            samples.removeLast()
        }
        samples.addLast(now to bytesDownloaded)
        while (samples.size > 1 && now - samples.first().first > windowMs) {
            samples.removeFirst()
        }
    }

    /** Bytes per second over the window, or null when not measurable. */
    val bytesPerSecond: Long?
        get() {
            if (samples.size < 2) return null
            val (firstTime, firstBytes) = samples.first()
            val (lastTime, lastBytes) = samples.last()
            val elapsedMs = lastTime - firstTime
            if (elapsedMs < 500) return null
            val deltaBytes = lastBytes - firstBytes
            if (deltaBytes <= 0) return null
            return deltaBytes * 1_000L / elapsedMs
        }

    /** Estimated milliseconds remaining, or null when unknown. */
    fun etaMs(bytesDownloaded: Long, totalBytes: Long?): Long? {
        if (totalBytes == null || totalBytes <= bytesDownloaded) return null
        val speed = bytesPerSecond ?: return null
        if (speed <= 0) return null
        return (totalBytes - bytesDownloaded) * 1_000L / speed
    }

    fun reset() {
        samples.clear()
    }
}
