package com.mrpythonist.droiddm.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Longer playback sequences (Phase 10). The first state-machine tests
 * cover each transition once; these drive the sequences a real
 * session produces: a full play-pause-resume-stop cycle, a stop
 * followed by the same app starting again, a metadata change while
 * paused, and an app switch to a paused session (the old one stops,
 * the new one does not start).
 */
class PlaybackStateSequencesTest {

    private fun info(
        packageName: String = "com.google.android.youtube",
        title: String? = "Song",
        playing: Boolean = true,
    ) = PlaybackInfo(
        packageName = packageName,
        title = title,
        artist = "Artist",
        durationMs = 180_000,
        isPlaying = playing,
        isPaused = !playing,
    )

    @Test
    fun `full cycle play pause resume stop`() {
        val machine = PlaybackStateMachine()
        assertEquals(
            listOf(PlaybackTransition.Started(info())),
            machine.update(info()),
        )
        assertEquals(PlaybackStatus.PLAYING, machine.status)
        assertEquals(
            listOf(PlaybackTransition.Paused(info(playing = false))),
            machine.update(info(playing = false)),
        )
        assertEquals(PlaybackStatus.PAUSED, machine.status)
        assertEquals(
            listOf(PlaybackTransition.Resumed(info())),
            machine.update(info()),
        )
        assertEquals(PlaybackStatus.PLAYING, machine.status)
        assertEquals(
            listOf(PlaybackTransition.Stopped("com.google.android.youtube")),
            machine.update(null),
        )
        assertEquals(PlaybackStatus.IDLE, machine.status)
        assertNull(machine.current)
    }

    @Test
    fun `stop then the same app starts again`() {
        val machine = PlaybackStateMachine()
        machine.update(info())
        machine.update(null)
        assertEquals(PlaybackStatus.IDLE, machine.status)
        assertEquals(
            listOf(PlaybackTransition.Started(info(title = "Other song"))),
            machine.update(info(title = "Other song")),
        )
        assertEquals(PlaybackStatus.PLAYING, machine.status)
    }

    @Test
    fun `metadata change while paused is its own event`() {
        val machine = PlaybackStateMachine()
        machine.update(info())
        machine.update(info(playing = false))
        val changed = machine.update(info(title = "Next song", playing = false))
        assertEquals(
            listOf(PlaybackTransition.MetadataChanged(info(title = "Next song", playing = false))),
            changed,
        )
        assertEquals(PlaybackStatus.PAUSED, machine.status)
        assertEquals("Next song", machine.current?.title)
    }

    @Test
    fun `switching to a paused session stops the old one and starts nothing`() {
        val machine = PlaybackStateMachine()
        machine.update(info())
        val transitions = machine.update(
            info(packageName = "com.instagram.android", playing = false),
        )
        assertEquals(
            listOf(PlaybackTransition.Stopped("com.google.android.youtube")),
            transitions,
        )
        assertEquals(PlaybackStatus.IDLE, machine.status)
        assertNull(machine.current)
    }

    @Test
    fun `repeated identical updates stay silent`() {
        val machine = PlaybackStateMachine()
        machine.update(info())
        assertTrue(machine.update(info()).isEmpty())
        assertTrue(machine.update(info()).isEmpty())
        assertEquals(
            listOf(PlaybackTransition.Paused(info(playing = false))),
            machine.update(info(playing = false)),
        )
        assertTrue(machine.update(info(playing = false)).isEmpty())
        assertEquals(
            listOf(PlaybackTransition.Resumed(info())),
            machine.update(info()),
        )
        assertTrue(machine.update(info()).isEmpty())
        assertEquals(PlaybackStatus.PLAYING, machine.status)
    }

    @Test
    fun `selectActive ignores a session that is neither playing nor paused`() {
        val dead = PlaybackInfo(
            packageName = "com.google.android.youtube",
            title = null,
            artist = null,
            durationMs = null,
            isPlaying = false,
            isPaused = false,
        )
        // A session that is neither playing nor paused is not active.
        // The observer never reports such sessions, but the selector
        // must not pick one up if it ever sees it.
        assertNull(PlaybackStateMachine.selectActive(listOf(dead)))
    }
}
