package com.mrpythonist.droiddm.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-logic tests for per-app detection filtering (Phase 6): the
 * Settings screen lets the user turn detection off for one app, and
 * the engine must not see that app's sessions at all.
 */
class DetectionEnabledAppsTest {

    private fun playing(packageName: String) =
        PlaybackInfo(packageName, "Song", "Artist", 180_000, true, false)

    @Test
    fun `a disabled app session never reaches the snapshot`() {
        val engine = DetectionEngine()
        engine.applySessions(
            listOf(playing("com.google.android.youtube")),
            enabledPackages = setOf("org.mozilla.firefox"),
        )
        assertEquals(PlaybackStatus.IDLE, engine.snapshot.status)
        assertNull(engine.snapshot.info)
        assertEquals(0, engine.snapshot.diagnostics.sessionsObserved)
    }

    @Test
    fun `an enabled app session still plays`() {
        val engine = DetectionEngine()
        engine.applySessions(
            listOf(playing("com.google.android.youtube")),
            enabledPackages = setOf("com.google.android.youtube"),
        )
        assertEquals(PlaybackStatus.PLAYING, engine.snapshot.status)
        assertEquals("YouTube", engine.snapshot.policy?.displayName)
    }

    @Test
    fun `null means every supported app is enabled`() {
        val engine = DetectionEngine()
        engine.applySessions(
            listOf(playing("com.instagram.android")),
            enabledPackages = null,
        )
        assertEquals(PlaybackStatus.PLAYING, engine.snapshot.status)
        assertEquals("Instagram", engine.snapshot.policy?.displayName)
    }

    @Test
    fun `only the enabled session is visible when several play`() {
        val engine = DetectionEngine()
        engine.applySessions(
            listOf(
                playing("com.google.android.youtube"),
                playing("org.mozilla.firefox"),
            ),
            enabledPackages = setOf("org.mozilla.firefox"),
        )
        assertEquals(PlaybackStatus.PLAYING, engine.snapshot.status)
        assertEquals("org.mozilla.firefox", engine.snapshot.info?.packageName)
    }
}
