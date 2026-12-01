package com.mrpythonist.droiddm.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [ResumePolicy], [RetryPolicy], and [SpeedTracker].
 */
class ResumePolicyTest {

    @Test
    fun `no partial file restarts`() {
        assertEquals(
            ResumePolicy.Decision.Restart,
            ResumePolicy.decide(0, 1000, null, null, true),
        )
    }

    @Test
    fun `complete partial file is already complete`() {
        assertEquals(
            ResumePolicy.Decision.AlreadyComplete,
            ResumePolicy.decide(1000, 1000, "v1", "v1", true),
        )
    }

    @Test
    fun `matching etag resumes`() {
        assertEquals(
            ResumePolicy.Decision.Resume(400),
            ResumePolicy.decide(400, 1000, "\"abc\"", "\"abc\"", true),
        )
    }

    @Test
    fun `changed etag restarts`() {
        assertEquals(
            ResumePolicy.Decision.Restart,
            ResumePolicy.decide(400, 1000, "\"abc\"", "\"def\"", true),
        )
    }

    @Test
    fun `no range support restarts`() {
        assertEquals(
            ResumePolicy.Decision.Restart,
            ResumePolicy.decide(400, 1000, "\"abc\"", "\"abc\"", false),
        )
    }

    @Test
    fun `unverifiable etag restarts`() {
        // Partial file has no ETag, server now sends one: cannot prove
        // the partial file is the same resource.
        assertEquals(
            ResumePolicy.Decision.Restart,
            ResumePolicy.decide(400, 1000, null, "\"abc\"", true),
        )
    }

    @Test
    fun `neither side has an etag resumes best effort`() {
        assertEquals(
            ResumePolicy.Decision.Resume(400),
            ResumePolicy.decide(400, 1000, null, null, true),
        )
    }

    @Test
    fun `content range parsing`() {
        assertEquals(1000L, ResumePolicy.parseContentRangeTotal("bytes 100-199/1000"))
        assertEquals(100L, ResumePolicy.parseContentRangeStart("bytes 100-199/1000"))
        assertEquals(1000L, ResumePolicy.parseContentRangeTotal("bytes */1000"))
        assertNull(ResumePolicy.parseContentRangeTotal(null))
        assertNull(ResumePolicy.parseContentRangeTotal("bytes 0-99/*"))
        assertTrue(ResumePolicy.acceptsRanges("bytes"))
        assertFalse(ResumePolicy.acceptsRanges("none"))
        assertFalse(ResumePolicy.acceptsRanges(null))
    }
}

class RetryPolicyTest {

    private val policy = RetryPolicy(maxAttempts = 3)

    @Test
    fun `network errors are retryable`() {
        assertTrue(policy.shouldRetry(1, DownloadError.Network("broken")))
        assertTrue(policy.shouldRetry(2, DownloadError.Network("broken")))
        assertFalse(policy.shouldRetry(3, DownloadError.Network("broken")))
    }

    @Test
    fun `server errors are retryable, client errors are not`() {
        assertTrue(policy.shouldRetry(1, DownloadError.HttpError(500)))
        assertTrue(policy.shouldRetry(1, DownloadError.HttpError(429)))
        assertTrue(policy.shouldRetry(1, DownloadError.HttpError(408)))
        assertFalse(policy.shouldRetry(1, DownloadError.HttpError(404)))
        assertFalse(policy.shouldRetry(1, DownloadError.HttpError(403)))
        assertFalse(policy.shouldRetry(1, DownloadError.Expired()))
        assertFalse(policy.shouldRetry(1, DownloadError.InsufficientStorage("full")))
        assertFalse(policy.shouldRetry(1, DownloadError.IntegrityMismatch("bad hash")))
        assertFalse(policy.shouldRetry(1, DownloadError.InvalidUrl("bad")))
    }

    @Test
    fun `delays grow exponentially and cap`() {
        assertEquals(1_000L, policy.delayForAttempt(1))
        assertEquals(2_000L, policy.delayForAttempt(2))
        assertEquals(4_000L, policy.delayForAttempt(3))
        assertEquals(8_000L, policy.delayForAttempt(4))
        assertEquals(30_000L, RetryPolicy(baseDelayMs = 1_000).delayForAttempt(10))
    }
}

class SpeedTrackerTest {

    @Test
    fun `no speed until half a second of transfer`() {
        var now = 0L
        val tracker = SpeedTracker(clock = { now })
        tracker.record(0)
        now = 100
        tracker.record(100_000)
        assertNull(tracker.bytesPerSecond)
    }

    @Test
    fun `speed is bytes over elapsed time`() {
        var now = 0L
        val tracker = SpeedTracker(clock = { now })
        tracker.record(0)
        now = 2_000
        tracker.record(200_000)
        assertEquals(100_000L, tracker.bytesPerSecond)
    }

    @Test
    fun `eta is remaining bytes over speed`() {
        var now = 0L
        val tracker = SpeedTracker(clock = { now })
        tracker.record(0)
        now = 2_000
        tracker.record(200_000)
        assertEquals(8_000L, tracker.etaMs(200_000, 1_000_000))
        assertNull(tracker.etaMs(200_000, null))
        assertNull(tracker.etaMs(1_000_000, 1_000_000))
    }

    @Test
    fun `old samples leave the window`() {
        var now = 0L
        val tracker = SpeedTracker(windowMs = 5_000, clock = { now })
        tracker.record(0)
        now = 1_000
        tracker.record(100_000)
        now = 10_000
        tracker.record(150_000)
        // Both old samples fell out of the 5 s window, so no speed yet.
        assertNull(tracker.bytesPerSecond)
        now = 11_000
        tracker.record(160_000)
        // Only the 10 s -> 11 s samples remain: 10_000 bytes in 1 s.
        assertEquals(10_000L, tracker.bytesPerSecond)
    }
}
