package com.mrpythonist.droiddm.core.integration

import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.detection.DetectionSnapshot
import com.mrpythonist.droiddm.core.detection.PlaybackInfo
import com.mrpythonist.droiddm.core.detection.PlaybackStatus
import com.mrpythonist.droiddm.core.integration.DownloadCandidateValidator.CandidateOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [PanelStateResolver]: the panel shows a download
 * button only for a validated direct file, and every other state
 * explains itself instead. Detection contributes the source app, never
 * a URL.
 */
class PanelStateResolverTest {

    private fun youtubePlaying(title: String? = "Some video", artist: String? = "Some channel") =
        DetectionSnapshot(
            status = PlaybackStatus.PLAYING,
            info = PlaybackInfo(
                packageName = "com.google.android.youtube",
                title = title,
                artist = artist,
                durationMs = 120_000,
                isPlaying = true,
                isPaused = false,
            ),
            policy = DetectionPolicy.YOUTUBE,
        )

    private val readyCandidate = CandidateOutcome.Ready(
        url = "https://example.com/file.mp4",
        media = SupportedMedia.VIDEO,
        fileName = "file.mp4",
        contentLength = 1024,
        mimeType = "video/mp4",
    )

    @Test
    fun `idle when nothing is playing and nothing checked`() {
        assertEquals(
            PanelState.Idle(pausedInApp = null),
            PanelStateResolver.resolve(DetectionSnapshot(), null),
        )
    }

    @Test
    fun `idle names the paused app`() {
        val snapshot = DetectionSnapshot(
            status = PlaybackStatus.PAUSED,
            info = PlaybackInfo(
                packageName = "com.google.android.youtube",
                title = "Some video",
                artist = null,
                durationMs = null,
                isPlaying = false,
                isPaused = true,
            ),
            policy = DetectionPolicy.YOUTUBE,
        )
        assertEquals(
            PanelState.Idle(pausedInApp = "YouTube"),
            PanelStateResolver.resolve(snapshot, null),
        )
    }

    @Test
    fun `playing youtube is unavailable with the honest reason`() {
        val state = PanelStateResolver.resolve(youtubePlaying(), null)
        assertTrue(state is PanelState.PlayingUnavailable)
        state as PanelState.PlayingUnavailable
        assertEquals("YouTube", state.sourceApp)
        assertEquals("Some video", state.title)
        assertTrue(state.reason.contains("does not expose a downloadable file"))
    }

    @Test
    fun `playing without metadata reports no metadata`() {
        val state = PanelStateResolver.resolve(youtubePlaying(title = null, artist = null), null)
        assertEquals(
            PanelState.PlayingNoMetadata("YouTube"),
            state,
        )
    }

    @Test
    fun `playing in an unknown app is unavailable`() {
        val snapshot = DetectionSnapshot(
            status = PlaybackStatus.PLAYING,
            info = PlaybackInfo(
                packageName = "com.example.player",
                title = "Song",
                artist = null,
                durationMs = null,
                isPlaying = true,
                isPaused = false,
            ),
            policy = null,
        )
        val state = PanelStateResolver.resolve(snapshot, null)
        assertTrue(state is PanelState.PlayingUnavailable)
        assertTrue((state as PanelState.PlayingUnavailable).reason.contains("no policy"))
    }

    @Test
    fun `detection error is reported`() {
        val snapshot = DetectionSnapshot(error = "Notification access is off.")
        assertEquals(
            PanelState.DetectionError("Notification access is off."),
            PanelStateResolver.resolve(snapshot, null),
        )
    }

    @Test
    fun `validated file is offered even while something plays`() {
        val state = PanelStateResolver.resolve(youtubePlaying(), readyCandidate)
        assertTrue(state is PanelState.CandidateReady)
        state as PanelState.CandidateReady
        assertEquals("YouTube", state.sourceApp)
        assertEquals("file.mp4", state.candidate.fileName)
    }

    @Test
    fun `validated file is offered with nothing playing`() {
        val state = PanelStateResolver.resolve(DetectionSnapshot(), readyCandidate)
        assertTrue(state is PanelState.CandidateReady)
        assertEquals(null, (state as PanelState.CandidateReady).sourceApp)
    }

    @Test
    fun `rejected link explains itself`() {
        val state = PanelStateResolver.resolve(
            youtubePlaying(),
            CandidateOutcome.NotDownloadable("This link opens a web page, not a file."),
        )
        assertEquals(
            PanelState.CandidateRejected("This link opens a web page, not a file."),
            state,
        )
    }

    @Test
    fun `failed check explains itself`() {
        val state = PanelStateResolver.resolve(
            DetectionSnapshot(),
            CandidateOutcome.Error("That is not a valid link."),
        )
        assertEquals(PanelState.CandidateError("That is not a valid link."), state)
    }

    @Test
    fun `sourceAppOf names the playing app`() {
        assertEquals("YouTube", PanelStateResolver.sourceAppOf(youtubePlaying()))
        assertEquals(null, PanelStateResolver.sourceAppOf(DetectionSnapshot()))
    }
}
