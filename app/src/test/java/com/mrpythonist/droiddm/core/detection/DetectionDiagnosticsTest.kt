package com.mrpythonist.droiddm.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Detection diagnostics counting (Phase 10). The engine tests cover
 * the snapshot itself; these pin down the counters the diagnostics
 * surface shows: sessions observed counts once per update that saw
 * anything (not once per session), unsupported sessions count per
 * update, filtered-out sessions count for nothing, and accessibility
 * hints count without ever changing playback state.
 */
class DetectionDiagnosticsTest {

    private fun info(packageName: String, playing: Boolean = true) = PlaybackInfo(
        packageName = packageName,
        title = "Track",
        artist = "Artist",
        durationMs = 120_000,
        isPlaying = playing,
        isPaused = !playing,
    )

    @Test
    fun `sessions observed counts once per update, not once per session`() {
        val engine = DetectionEngine()
        engine.applySessions(listOf(info("com.google.android.youtube"), info("com.instagram.android")))
        assertEquals(1, engine.snapshot.diagnostics.sessionsObserved)
        engine.applySessions(listOf(info("com.google.android.youtube")))
        assertEquals(2, engine.snapshot.diagnostics.sessionsObserved)
    }

    @Test
    fun `an unsupported app counts as unsupported and still plays`() {
        val engine = DetectionEngine()
        engine.applySessions(listOf(info("com.spotify.music")))
        assertEquals(1, engine.snapshot.diagnostics.unsupportedSessions)
        assertEquals(PlaybackStatus.PLAYING, engine.snapshot.status)
        assertEquals("com.spotify.music", engine.snapshot.info?.packageName)
        assertEquals(null, engine.snapshot.policy)
    }

    @Test
    fun `unsupported sessions accumulate across updates`() {
        val engine = DetectionEngine()
        engine.applySessions(listOf(info("com.spotify.music")))
        engine.applySessions(listOf(info("com.spotify.music")))
        assertEquals(2, engine.snapshot.diagnostics.unsupportedSessions)
    }

    @Test
    fun `a filtered-out session counts for nothing`() {
        val engine = DetectionEngine()
        engine.applySessions(
            listOf(info("com.instagram.android")),
            enabledPackages = setOf("com.google.android.youtube"),
        )
        assertEquals(0, engine.snapshot.diagnostics.sessionsObserved)
        assertEquals(0, engine.snapshot.diagnostics.transitions)
        assertEquals(PlaybackStatus.IDLE, engine.snapshot.status)
        assertEquals(null, engine.snapshot.info)
    }

    @Test
    fun `transitions counter follows the state machine`() {
        val engine = DetectionEngine()
        engine.applySessions(listOf(info("com.google.android.youtube")))
        assertEquals(1, engine.snapshot.diagnostics.transitions)
        engine.applySessions(listOf(info("com.google.android.youtube", playing = false)))
        assertEquals(2, engine.snapshot.diagnostics.transitions)
        engine.applySessions(listOf(info("com.google.android.youtube", playing = false)))
        assertEquals(2, engine.snapshot.diagnostics.transitions)
    }

    @Test
    fun `accessibility hints count without changing state`() {
        val engine = DetectionEngine()
        engine.applySessions(listOf(info("com.google.android.youtube")))
        engine.reportAccessibilityHint("com.google.android.youtube", 32)
        engine.reportAccessibilityHint("com.google.android.youtube", 32)
        assertEquals(2, engine.snapshot.diagnostics.accessibilityHints)
        assertEquals(PlaybackStatus.PLAYING, engine.snapshot.status)
        assertEquals(1, engine.snapshot.diagnostics.transitions)
    }
}
