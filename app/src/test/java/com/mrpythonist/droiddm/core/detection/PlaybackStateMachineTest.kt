package com.mrpythonist.droiddm.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [PlaybackStateMachine]. No Android classes.
 */
class PlaybackStateMachineTest {

    private fun playing(packageName: String, title: String = "Song") =
        PlaybackInfo(packageName, title, "Artist", 180_000, true, false)

    private fun paused(packageName: String, title: String = "Song") =
        PlaybackInfo(packageName, title, "Artist", 180_000, false, true)

    @Test
    fun `first playing session starts playback`() {
        val machine = PlaybackStateMachine()
        val transitions = machine.update(playing("com.google.android.youtube"))
        assertEquals(listOf(PlaybackTransition.Started(playing("com.google.android.youtube"))), transitions)
        assertEquals(PlaybackStatus.PLAYING, machine.status)
    }

    @Test
    fun `paused-only session appearing is not a start`() {
        val machine = PlaybackStateMachine()
        assertTrue(machine.update(paused("com.google.android.youtube")).isEmpty())
        assertEquals(PlaybackStatus.IDLE, machine.status)
        assertNull(machine.current)
    }

    @Test
    fun `same session same state same metadata is no event`() {
        val machine = PlaybackStateMachine()
        machine.update(playing("com.google.android.youtube"))
        assertTrue(machine.update(playing("com.google.android.youtube")).isEmpty())
    }

    @Test
    fun `playing then paused emits Paused`() {
        val machine = PlaybackStateMachine()
        machine.update(playing("com.google.android.youtube"))
        val transitions = machine.update(paused("com.google.android.youtube"))
        assertEquals(listOf(PlaybackTransition.Paused(paused("com.google.android.youtube"))), transitions)
        assertEquals(PlaybackStatus.PAUSED, machine.status)
    }

    @Test
    fun `paused then playing emits Resumed`() {
        val machine = PlaybackStateMachine()
        machine.update(playing("com.google.android.youtube"))
        machine.update(paused("com.google.android.youtube"))
        val transitions = machine.update(playing("com.google.android.youtube"))
        assertEquals(listOf(PlaybackTransition.Resumed(playing("com.google.android.youtube"))), transitions)
        assertEquals(PlaybackStatus.PLAYING, machine.status)
    }

    @Test
    fun `metadata change while playing emits MetadataChanged`() {
        val machine = PlaybackStateMachine()
        machine.update(playing("com.google.android.youtube", "Song"))
        val transitions = machine.update(playing("com.google.android.youtube", "Other song"))
        assertEquals(
            listOf(PlaybackTransition.MetadataChanged(playing("com.google.android.youtube", "Other song"))),
            transitions,
        )
        assertEquals(PlaybackStatus.PLAYING, machine.status)
    }

    @Test
    fun `session disappearing emits Stopped and returns to idle`() {
        val machine = PlaybackStateMachine()
        machine.update(playing("com.google.android.youtube"))
        val transitions = machine.update(null)
        assertEquals(
            listOf(PlaybackTransition.Stopped("com.google.android.youtube")),
            transitions,
        )
        assertEquals(PlaybackStatus.IDLE, machine.status)
        assertNull(machine.current)
    }

    @Test
    fun `no session while idle is no event`() {
        val machine = PlaybackStateMachine()
        assertTrue(machine.update(null).isEmpty())
    }

    @Test
    fun `switching apps stops the old session and starts the new one`() {
        val machine = PlaybackStateMachine()
        machine.update(playing("com.google.android.youtube"))
        val transitions = machine.update(playing("com.instagram.android"))
        assertEquals(
            listOf(
                PlaybackTransition.Stopped("com.google.android.youtube"),
                PlaybackTransition.Started(playing("com.instagram.android")),
            ),
            transitions,
        )
        assertEquals(PlaybackStatus.PLAYING, machine.status)
    }

    @Test
    fun `selectActive prefers playing over paused`() {
        val active = PlaybackStateMachine.selectActive(
            listOf(paused("com.facebook.katana"), playing("com.google.android.youtube")),
        )
        assertEquals("com.google.android.youtube", active?.packageName)
    }

    @Test
    fun `selectActive returns the paused session when nothing plays`() {
        val active = PlaybackStateMachine.selectActive(
            listOf(paused("com.facebook.katana")),
        )
        assertEquals("com.facebook.katana", active?.packageName)
        assertTrue(active?.isPaused == true)
    }

    @Test
    fun `selectActive returns null for an empty list`() {
        assertNull(PlaybackStateMachine.selectActive(emptyList()))
    }
}
