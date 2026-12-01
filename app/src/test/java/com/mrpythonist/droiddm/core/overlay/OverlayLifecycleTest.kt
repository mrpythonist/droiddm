package com.mrpythonist.droiddm.core.overlay

import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.detection.PlaybackInfo
import com.mrpythonist.droiddm.core.detection.PlaybackStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Overlay lifecycle sequences (Phase 10).
 *
 * [OverlayStateTest] pins down [OverlayStateMachine.reduce] one input
 * at a time. These tests run it over a timeline, the way a real
 * session unfolds: the button switches off, playback starts and
 * stops, detection fails, the user pulls a permission. The point is
 * the transitions: no phase may get stuck, and no phase may promise
 * a download that does not exist.
 *
 * The honest-state rule is pinned down here too: [OverlayPhase]
 * .DOWNLOAD_AVAILABLE is unreachable while no media session exposes
 * a downloadable URL. [DetectionPolicy.downloadAvailability] says
 * unavailable for every supported app, so the machine must never
 * land on DOWNLOAD_AVAILABLE for any of them, whatever the metadata.
 */
class OverlayLifecycleTest {

    private fun playing(packageName: String, withMetadata: Boolean) = PlaybackInfo(
        packageName = packageName,
        title = if (withMetadata) "Some video" else null,
        artist = if (withMetadata) "Some channel" else null,
        durationMs = 120_000,
        isPlaying = true,
        isPaused = false,
    )

    private fun reduce(
        enabled: Boolean = true,
        status: PlaybackStatus = PlaybackStatus.IDLE,
        info: PlaybackInfo? = null,
        policy: com.mrpythonist.droiddm.core.detection.AppDetectionPolicy? = null,
        error: String? = null,
    ) = OverlayStateMachine.reduce(enabled, status, info, policy, error)

    @Test
    fun `full session from switch on to switch off`() {
        val policy = DetectionPolicy.YOUTUBE
        // Off: DISABLED whatever is playing.
        assertEquals(OverlayPhase.DISABLED, reduce(enabled = false))
        assertEquals(
            OverlayPhase.DISABLED,
            reduce(enabled = false, status = PlaybackStatus.PLAYING, info = playing("com.google.android.youtube", true), policy = policy),
        )
        // On, nothing playing: WAITING.
        assertEquals(OverlayPhase.WAITING, reduce())
        // Playback starts, no metadata yet: neutral indicator only.
        assertEquals(
            OverlayPhase.PLAYBACK_DETECTED,
            reduce(status = PlaybackStatus.PLAYING, info = playing("com.google.android.youtube", false), policy = policy),
        )
        // Metadata arrives; YouTube exposes no file: honest unavailable.
        assertEquals(
            OverlayPhase.DOWNLOAD_UNAVAILABLE,
            reduce(status = PlaybackStatus.PLAYING, info = playing("com.google.android.youtube", true), policy = policy),
        )
        // Playback stops: back to waiting, not stuck on unavailable.
        assertEquals(OverlayPhase.WAITING, reduce())
        // Overlay switched off mid-session: DISABLED.
        assertEquals(OverlayPhase.DISABLED, reduce(enabled = false))
    }

    @Test
    fun `detection error beats playback and clears when it does`() {
        val policy = DetectionPolicy.YOUTUBE
        val info = playing("com.google.android.youtube", true)
        assertEquals(
            OverlayPhase.ERROR,
            reduce(status = PlaybackStatus.PLAYING, info = info, policy = policy, error = "Notification access not enabled"),
        )
        // Error cleared, playback still going: back to the honest phase.
        assertEquals(
            OverlayPhase.DOWNLOAD_UNAVAILABLE,
            reduce(status = PlaybackStatus.PLAYING, info = info, policy = policy),
        )
        // Error while idle: still ERROR, not WAITING; the user must see it.
        assertEquals(
            OverlayPhase.ERROR,
            reduce(error = "NotificationListenerService not bound"),
        )
    }

    @Test
    fun `unknown app playing shows detected never available`() {
        // No policy for the app: the button may show "something is
        // playing" but must never offer a download.
        assertEquals(
            OverlayPhase.PLAYBACK_DETECTED,
            reduce(
                status = PlaybackStatus.PLAYING,
                info = playing("com.example.player", true),
                policy = null,
            ),
        )
    }

    @Test
    fun `download available is unreachable for every supported app`() {
        val policies = listOf(
            DetectionPolicy.YOUTUBE,
            DetectionPolicy.FACEBOOK,
            DetectionPolicy.INSTAGRAM,
            DetectionPolicy.CHROME,
            DetectionPolicy.FIREFOX,
        )
        for (policy in policies) {
            val phase = reduce(
                status = PlaybackStatus.PLAYING,
                info = playing(policy.packageName, true),
                policy = policy,
            )
            assertNotEquals(
                "DOWNLOAD_AVAILABLE must stay unreachable for ${policy.displayName}: " +
                    "no media session exposes a downloadable URL",
                OverlayPhase.DOWNLOAD_AVAILABLE,
                phase,
            )
            assertEquals(OverlayPhase.DOWNLOAD_UNAVAILABLE, phase)
        }
    }

    @Test
    fun `pausing playback returns to waiting not to unavailable`() {
        val policy = DetectionPolicy.YOUTUBE
        val info = playing("com.google.android.youtube", true)
        assertEquals(
            OverlayPhase.DOWNLOAD_UNAVAILABLE,
            reduce(status = PlaybackStatus.PLAYING, info = info, policy = policy),
        )
        // Paused is not playing: the overlay waits again.
        assertEquals(
            OverlayPhase.WAITING,
            reduce(status = PlaybackStatus.PAUSED, info = info, policy = policy),
        )
    }
}
