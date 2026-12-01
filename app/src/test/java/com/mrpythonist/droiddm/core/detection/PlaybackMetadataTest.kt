package com.mrpythonist.droiddm.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [PlaybackInfo.fromRaw] metadata normalisation.
 */
class PlaybackMetadataTest {

    @Test
    fun `blank package name is not a session`() {
        assertNull(
            PlaybackInfo.fromRaw("   ", "Song", "Artist", 180_000, true, false),
        )
        assertNull(
            PlaybackInfo.fromRaw("", "Song", "Artist", 180_000, true, false),
        )
    }

    @Test
    fun `blank title and artist become null`() {
        val info = PlaybackInfo.fromRaw(
            "com.google.android.youtube", "   ", "", 180_000, true, false,
        )!!
        assertNull(info.title)
        assertNull(info.artist)
        assertFalse(info.hasMetadata)
    }

    @Test
    fun `title and artist are trimmed`() {
        val info = PlaybackInfo.fromRaw(
            "com.google.android.youtube", "  Song  ", " Artist ", 180_000, true, false,
        )!!
        assertEquals("Song", info.title)
        assertEquals("Artist", info.artist)
        assertTrue(info.hasMetadata)
    }

    @Test
    fun `non-positive duration becomes null`() {
        val zero = PlaybackInfo.fromRaw(
            "com.google.android.youtube", "Song", null, 0, true, false,
        )!!
        assertNull(zero.durationMs)
        val negative = PlaybackInfo.fromRaw(
            "com.google.android.youtube", "Song", null, -5, true, false,
        )!!
        assertNull(negative.durationMs)
        val positive = PlaybackInfo.fromRaw(
            "com.google.android.youtube", "Song", null, 1, true, false,
        )!!
        assertEquals(1L, positive.durationMs)
    }

    @Test
    fun `package name is trimmed`() {
        val info = PlaybackInfo.fromRaw(
            " com.google.android.youtube ", null, null, null, true, false,
        )!!
        assertEquals("com.google.android.youtube", info.packageName)
    }

    @Test
    fun `playing and paused flags pass through`() {
        val playing = PlaybackInfo.fromRaw("com.x", null, null, null, true, false)!!
        assertTrue(playing.isPlaying)
        assertFalse(playing.isPaused)
        val paused = PlaybackInfo.fromRaw("com.x", null, null, null, false, true)!!
        assertFalse(paused.isPlaying)
        assertTrue(paused.isPaused)
    }
}
