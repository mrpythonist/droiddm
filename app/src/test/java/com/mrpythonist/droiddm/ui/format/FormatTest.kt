package com.mrpythonist.droiddm.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the shared formatters (Phase 6). */
class FormatTest {

    @Test
    fun `bytes under a kilobyte are plain bytes`() {
        assertEquals("0 B", formatBytes(0))
        assertEquals("512 B", formatBytes(512))
        assertEquals("1023 B", formatBytes(1023))
    }

    @Test
    fun `bytes use kilobytes megabytes and gigabytes with one decimal`() {
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.5 KB", formatBytes(1536))
        assertEquals("2.0 MB", formatBytes(2L * 1024 * 1024))
        assertEquals("1.5 GB", formatBytes(1_610_612_736))
    }

    @Test
    fun `eta under a minute is seconds`() {
        assertEquals("0 s", formatEta(0))
        assertEquals("45 s", formatEta(45_000))
    }

    @Test
    fun `eta uses minutes and hours`() {
        assertEquals("1 min 30 s", formatEta(90_000))
        assertEquals("2 h 5 min", formatEta(7_500_000))
    }

    @Test
    fun `finished time is shaped like hours and minutes`() {
        // The timezone is the device's, so only the shape is asserted.
        assertTrue(formatFinishedTime(1_700_000_000_000).matches(Regex("\\d{2}:\\d{2}")))
        assertTrue(formatFinishedDateTime(1_700_000_000_000).contains(", "))
    }
}
