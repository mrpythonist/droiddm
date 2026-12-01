package com.mrpythonist.droiddm.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [DetectionEngine]: state plus diagnostics, with
 * no Android classes and no global state.
 */
class DetectionEngineTest {

    private fun playing(packageName: String, title: String = "Song") =
        PlaybackInfo(packageName, title, "Artist", 180_000, true, false)

    @Test
    fun `engine starts idle with empty diagnostics`() {
        val engine = DetectionEngine()
        assertEquals(PlaybackStatus.IDLE, engine.snapshot.status)
        assertNull(engine.snapshot.info)
        assertEquals(0, engine.snapshot.diagnostics.transitions)
        assertTrue(engine.snapshot.diagnostics.events.isEmpty())
    }

    @Test
    fun `a playing session updates the snapshot and logs the start`() {
        val engine = DetectionEngine()
        engine.applySessions(listOf(playing("com.google.android.youtube")))
        assertEquals(PlaybackStatus.PLAYING, engine.snapshot.status)
        assertEquals("Song", engine.snapshot.info?.title)
        assertEquals("YouTube", engine.snapshot.policy?.displayName)
        assertEquals(1, engine.snapshot.diagnostics.transitions)
        assertEquals(1, engine.snapshot.diagnostics.sessionsObserved)
        assertEquals(1, engine.snapshot.diagnostics.events.size)
        assertTrue(engine.snapshot.diagnostics.events[0].message.contains("Started"))
    }

    @Test
    fun `an unsupported app counts as unsupported but still plays`() {
        val engine = DetectionEngine()
        engine.applySessions(listOf(playing("com.example.player")))
        assertEquals(PlaybackStatus.PLAYING, engine.snapshot.status)
        assertNull(engine.snapshot.policy)
        assertEquals(1, engine.snapshot.diagnostics.unsupportedSessions)
    }

    @Test
    fun `no change means no new transitions or events`() {
        val engine = DetectionEngine()
        engine.applySessions(listOf(playing("com.google.android.youtube")))
        engine.applySessions(listOf(playing("com.google.android.youtube")))
        assertEquals(1, engine.snapshot.diagnostics.transitions)
        assertEquals(1, engine.snapshot.diagnostics.events.size)
    }

    @Test
    fun `an error is recorded and clears when sessions return`() {
        val engine = DetectionEngine()
        engine.reportError("Notification access was revoked.")
        assertEquals("Notification access was revoked.", engine.snapshot.error)
        engine.applySessions(listOf(playing("com.google.android.youtube")))
        assertNull(engine.snapshot.error)
        assertEquals(PlaybackStatus.PLAYING, engine.snapshot.status)
    }

    @Test
    fun `accessibility hints count but never change playback state`() {
        val engine = DetectionEngine()
        engine.reportAccessibilityHint("com.google.android.youtube", 32)
        assertEquals(PlaybackStatus.IDLE, engine.snapshot.status)
        assertNull(engine.snapshot.info)
        assertEquals(1, engine.snapshot.diagnostics.accessibilityHints)
        assertEquals(1, engine.snapshot.diagnostics.events.size)
    }

    @Test
    fun `the event log is capped at fifty entries`() {
        val engine = DetectionEngine()
        repeat(60) { i ->
            engine.reportAccessibilityHint("com.google.android.youtube", i)
        }
        assertEquals(DetectionEngine.MAX_EVENTS, engine.snapshot.diagnostics.events.size)
        assertEquals(60, engine.snapshot.diagnostics.accessibilityHints)
    }
}
