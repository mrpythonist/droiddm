package com.mrpythonist.droiddm.core.overlay

import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.detection.PlaybackInfo
import com.mrpythonist.droiddm.core.detection.PlaybackStatus
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure-logic tests for [OverlayStateMachine.reduce].
 */
class OverlayStateTest {

    private fun playingInfo(packageName: String = "com.google.android.youtube") =
        PlaybackInfo(packageName, "Song", "Artist", 180_000, true, false)

    private fun playingNoMetadata(packageName: String = "com.facebook.katana") =
        PlaybackInfo(packageName, null, null, null, true, false)

    @Test
    fun `disabled overlay is DISABLED whatever is playing`() {
        assertEquals(
            OverlayPhase.DISABLED,
            OverlayStateMachine.reduce(
                overlayEnabled = false,
                status = PlaybackStatus.PLAYING,
                info = playingInfo(),
                policy = DetectionPolicy.YOUTUBE,
            ),
        )
    }

    @Test
    fun `enabled overlay with nothing playing is WAITING`() {
        assertEquals(
            OverlayPhase.WAITING,
            OverlayStateMachine.reduce(
                overlayEnabled = true,
                status = PlaybackStatus.IDLE,
                info = null,
                policy = null,
            ),
        )
    }

    @Test
    fun `paused playback is WAITING, not a detection`() {
        assertEquals(
            OverlayPhase.WAITING,
            OverlayStateMachine.reduce(
                overlayEnabled = true,
                status = PlaybackStatus.PAUSED,
                info = playingInfo().copy(isPlaying = false, isPaused = true),
                policy = DetectionPolicy.YOUTUBE,
            ),
        )
    }

    @Test
    fun `playing in an unknown app is PLAYBACK_DETECTED`() {
        assertEquals(
            OverlayPhase.PLAYBACK_DETECTED,
            OverlayStateMachine.reduce(
                overlayEnabled = true,
                status = PlaybackStatus.PLAYING,
                info = playingInfo("com.example.player"),
                policy = null,
            ),
        )
    }

    @Test
    fun `playing with no metadata in a known app is PLAYBACK_DETECTED`() {
        assertEquals(
            OverlayPhase.PLAYBACK_DETECTED,
            OverlayStateMachine.reduce(
                overlayEnabled = true,
                status = PlaybackStatus.PLAYING,
                info = playingNoMetadata(),
                policy = DetectionPolicy.FACEBOOK,
            ),
        )
    }

    @Test
    fun `playing with metadata is DOWNLOAD_UNAVAILABLE in Phase 3`() {
        // No media URL is ever exposed, so availability is always no.
        assertEquals(
            OverlayPhase.DOWNLOAD_UNAVAILABLE,
            OverlayStateMachine.reduce(
                overlayEnabled = true,
                status = PlaybackStatus.PLAYING,
                info = playingInfo(),
                policy = DetectionPolicy.YOUTUBE,
            ),
        )
        assertEquals(
            OverlayPhase.DOWNLOAD_UNAVAILABLE,
            OverlayStateMachine.reduce(
                overlayEnabled = true,
                status = PlaybackStatus.PLAYING,
                info = playingInfo("com.android.chrome"),
                policy = DetectionPolicy.CHROME,
            ),
        )
    }

    @Test
    fun `a detection error is ERROR`() {
        assertEquals(
            OverlayPhase.ERROR,
            OverlayStateMachine.reduce(
                overlayEnabled = true,
                status = PlaybackStatus.IDLE,
                info = null,
                policy = null,
                error = "Notification access was revoked.",
            ),
        )
    }

    @Test
    fun `error wins over playing state`() {
        assertEquals(
            OverlayPhase.ERROR,
            OverlayStateMachine.reduce(
                overlayEnabled = true,
                status = PlaybackStatus.PLAYING,
                info = playingInfo(),
                policy = DetectionPolicy.YOUTUBE,
                error = "Could not read media sessions.",
            ),
        )
    }
}
