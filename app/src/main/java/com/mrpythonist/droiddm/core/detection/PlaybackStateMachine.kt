package com.mrpythonist.droiddm.core.detection

/**
 * What changed when the active session was re-evaluated. Pure data; the
 * overlay and the diagnostics log consume these, they never drive a
 * download on their own.
 */
sealed interface PlaybackTransition {
    data class Started(val info: PlaybackInfo) : PlaybackTransition
    data class Resumed(val info: PlaybackInfo) : PlaybackTransition
    data class Paused(val info: PlaybackInfo) : PlaybackTransition
    data class Stopped(val packageName: String) : PlaybackTransition
    data class MetadataChanged(val info: PlaybackInfo) : PlaybackTransition
}

/**
 * The playback state machine. Pure Kotlin, no Android classes, fully
 * unit-tested.
 *
 * One active session at a time: the observer picks it with
 * [selectActive] and calls [update] whenever the session list changes.
 * Rules:
 * - A paused-only session appearing is not a start; only playing starts.
 * - The same session, same state, same metadata is no event at all.
 * - A metadata change while playing is its own event (the overlay text
 *   updates without a fake stop/start).
 * - A different package playing ends the old session and starts the new
 *   one, in that order.
 * - When the active session disappears, the state returns to idle.
 */
class PlaybackStateMachine {

    /** The session the machine is tracking, or null when idle. */
    var current: PlaybackInfo? = null
        private set

    var status: PlaybackStatus = PlaybackStatus.IDLE
        private set

    /**
     * Re-evaluates the machine against the currently active session
     * (or null when there is none) and returns the transitions that
     * happened, in order. An empty list means nothing changed.
     */
    fun update(active: PlaybackInfo?): List<PlaybackTransition> {
        val previous = current
        if (active == null) {
            if (previous == null) return emptyList()
            current = null
            status = PlaybackStatus.IDLE
            return listOf(PlaybackTransition.Stopped(previous.packageName))
        }
        if (previous == null) {
            if (!active.isPlaying) return emptyList()
            current = active
            status = PlaybackStatus.PLAYING
            return listOf(PlaybackTransition.Started(active))
        }
        if (active.packageName != previous.packageName) {
            val transitions = mutableListOf<PlaybackTransition>()
            transitions += PlaybackTransition.Stopped(previous.packageName)
            if (active.isPlaying) {
                current = active
                status = PlaybackStatus.PLAYING
                transitions += PlaybackTransition.Started(active)
            } else {
                current = null
                status = PlaybackStatus.IDLE
            }
            return transitions
        }
        // Same session.
        if (active.isPlaying) {
            return if (status == PlaybackStatus.PLAYING) {
                if (metadataChanged(previous, active)) {
                    current = active
                    listOf(PlaybackTransition.MetadataChanged(active))
                } else {
                    emptyList()
                }
            } else {
                current = active
                status = PlaybackStatus.PLAYING
                listOf(PlaybackTransition.Resumed(active))
            }
        }
        // Same session, now paused.
        return if (status == PlaybackStatus.PLAYING) {
            current = active
            status = PlaybackStatus.PAUSED
            listOf(PlaybackTransition.Paused(active))
        } else {
            if (metadataChanged(previous, active)) {
                current = active
                listOf(PlaybackTransition.MetadataChanged(active))
            } else {
                emptyList()
            }
        }
    }

    private fun metadataChanged(old: PlaybackInfo, new: PlaybackInfo): Boolean =
        old.title != new.title || old.artist != new.artist || old.durationMs != new.durationMs

    companion object {
        /**
         * Picks the active session from the current list: the first
         * playing session, else the first paused session, else null.
         * Stopped or dead sessions never become active; the observer
         * does not report them at all.
         */
        fun selectActive(infos: List<PlaybackInfo>): PlaybackInfo? =
            infos.firstOrNull { it.isPlaying } ?: infos.firstOrNull { it.isPaused }
    }
}
