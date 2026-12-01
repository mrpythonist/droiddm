package com.mrpythonist.droiddm.core.integration

import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.detection.DetectionSnapshot
import com.mrpythonist.droiddm.core.detection.PlaybackStatus
import com.mrpythonist.droiddm.core.integration.DownloadCandidateValidator.CandidateOutcome

/**
 * What the contextual download action panel shows (Phase 5).
 *
 * The panel's rule, in one place, so the overlay, the share target,
 * and the manual input all agree: a download button appears only in
 * [CandidateReady], when a real direct file has been validated. Every
 * other state shows an honest explanation instead of a button. This is
 * what connects Phase 3 detection with the Phase 4 engine without
 * letting detection invent a download: detection contributes the
 * source app and the now-playing line, never a URL.
 */
sealed interface PanelState {
    /** Nothing is playing and no link has been checked yet. */
    data class Idle(val pausedInApp: String? = null) : PanelState

    /** Something is playing in a supported app, but no file is exposed. */
    data class PlayingUnavailable(
        val sourceApp: String,
        val title: String?,
        val artist: String?,
        val reason: String,
    ) : PanelState

    /** Something is playing but the app published no title or artist. */
    data class PlayingNoMetadata(val sourceApp: String) : PanelState

    /** A link was validated as a real downloadable file. */
    data class CandidateReady(
        val sourceApp: String?,
        val candidate: CandidateOutcome.Ready,
    ) : PanelState

    /** A link was checked and is not a downloadable file. */
    data class CandidateRejected(val reason: String) : PanelState

    /** A link could not be checked (bad link, server unreachable). */
    data class CandidateError(val reason: String) : PanelState

    /** Detection itself failed (listener not enabled, SecurityException). */
    data class DetectionError(val reason: String) : PanelState
}

object PanelStateResolver {

    /**
     * Reduces the detection snapshot plus the latest candidate check
     * into one panel state. The candidate wins when one has been
     * checked: a validated file is offered even while nothing plays,
     * and a rejected link explains itself even while something plays.
     */
    fun resolve(
        snapshot: DetectionSnapshot,
        candidate: CandidateOutcome?,
    ): PanelState {
        when (candidate) {
            is CandidateOutcome.Ready ->
                return PanelState.CandidateReady(sourceAppOf(snapshot), candidate)
            is CandidateOutcome.NotDownloadable ->
                return PanelState.CandidateRejected(candidate.reason)
            is CandidateOutcome.Error ->
                return PanelState.CandidateError(candidate.reason)
            null -> Unit
        }
        if (snapshot.error != null) return PanelState.DetectionError(snapshot.error)
        val info = snapshot.info
        if (snapshot.status != PlaybackStatus.PLAYING || info == null) {
            val pausedApp = if (snapshot.status == PlaybackStatus.PAUSED && info != null) {
                DetectionPolicy.displayNameFor(info.packageName)
            } else {
                null
            }
            return PanelState.Idle(pausedInApp = pausedApp)
        }
        val sourceApp = DetectionPolicy.displayNameFor(info.packageName)
        if (!info.hasMetadata) return PanelState.PlayingNoMetadata(sourceApp)
        val (_, reason) = DetectionPolicy.downloadAvailability(snapshot.policy)
        return PanelState.PlayingUnavailable(
            sourceApp = sourceApp,
            title = info.title,
            artist = info.artist,
            reason = reason,
        )
    }

    /** Display name of the app currently playing, or null. */
    fun sourceAppOf(snapshot: DetectionSnapshot): String? =
        snapshot.info?.let { DetectionPolicy.displayNameFor(it.packageName) }
}
