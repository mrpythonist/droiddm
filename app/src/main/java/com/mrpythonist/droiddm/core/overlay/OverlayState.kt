package com.mrpythonist.droiddm.core.overlay

import com.mrpythonist.droiddm.core.detection.AppDetectionPolicy
import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.detection.PlaybackInfo
import com.mrpythonist.droiddm.core.detection.PlaybackStatus

/**
 * The overlay's phase, from ARCHITECTURE.md. Pure logic, unit-tested.
 *
 * Only DOWNLOAD_AVAILABLE shows an actionable download. In Phase 3 that
 * phase is unreachable: detection never sees a media URL, so
 * [DetectionPolicy.downloadAvailability] always says unavailable. Phases
 * 4 and 5 feed it once a real direct URL is in hand.
 */
enum class OverlayPhase {
    /** The floating button is off. */
    DISABLED,
    /** The button is on, nothing is playing. */
    WAITING,
    /** Something is playing, but no usable metadata yet. Neutral indicator only. */
    PLAYBACK_DETECTED,
    /**
     * Something is playing with metadata; availability is being decided.
     * Transient: Phase 5 uses it while a candidate URL is validated.
     * Phase 3 decides synchronously, so [reduce] skips it.
     */
    POTENTIAL_MEDIA,
    /** A direct download can be offered. Not reachable in Phase 3. */
    DOWNLOAD_AVAILABLE,
    /** Playing, but honestly nothing downloadable: the reason is shown. */
    DOWNLOAD_UNAVAILABLE,
    /** Detection itself failed (listener not enabled, SecurityException). */
    ERROR,
}

object OverlayStateMachine {

    /**
     * Reduces the current detection picture to one overlay phase.
     * `error` is a human-readable detection failure, or null.
     */
    fun reduce(
        overlayEnabled: Boolean,
        status: PlaybackStatus,
        info: PlaybackInfo?,
        policy: AppDetectionPolicy?,
        error: String? = null,
    ): OverlayPhase {
        if (!overlayEnabled) return OverlayPhase.DISABLED
        if (error != null) return OverlayPhase.ERROR
        if (status != PlaybackStatus.PLAYING || info == null) return OverlayPhase.WAITING
        if (policy == null) return OverlayPhase.PLAYBACK_DETECTED
        if (!info.hasMetadata) return OverlayPhase.PLAYBACK_DETECTED
        val (available, _) = DetectionPolicy.downloadAvailability(policy)
        return if (available) OverlayPhase.DOWNLOAD_AVAILABLE else OverlayPhase.DOWNLOAD_UNAVAILABLE
    }
}
