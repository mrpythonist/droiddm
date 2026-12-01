package com.mrpythonist.droiddm.core.detection

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper

/**
 * The Android adapter between real media sessions and the pure detection
 * engine. One instance lives in [PlaybackDetectionService].
 *
 * How it works: the listener service's component name is passed to
 * `MediaSessionManager.getActiveSessions()`, the only way a normal app
 * may see other apps' sessions (see TECHNICAL_DECISIONS.md section 3).
 * An `OnActiveSessionsChangedListener` keeps the list live, and a
 * `MediaController.Callback` per controller reports state and metadata
 * changes. There is no polling and no timer.
 *
 * Defensive by design: a controller with no playback state, a stopped
 * or dead session, and missing metadata are all normal and are skipped
 * or reported with nulls, never crashed on. A `SecurityException` (the
 * listener was revoked while running) is reported to the hub as an
 * error instead of crashing the service.
 */
class MediaSessionObserver(private val context: Context) {

    private val sessionManager =
        context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val componentName = ComponentName(context, PlaybackDetectionService::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val callbacks = mutableMapOf<MediaController, ControllerCallback>()

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            refresh(controllers)
        }

    /** Starts observing. Safe to call when the listener is not enabled: reports an error. */
    fun start() {
        try {
            sessionManager.addOnActiveSessionsChangedListener(sessionsListener, componentName)
            refresh(sessionManager.getActiveSessions(componentName))
        } catch (e: SecurityException) {
            DetectionHub.reportListenerError(
                "Notification access was revoked while detection was starting.",
            )
        } catch (e: Exception) {
            DetectionHub.reportListenerError("Could not read media sessions: ${e.message}")
        }
    }

    /** Stops observing and unregisters every controller callback. */
    fun stop() {
        try {
            sessionManager.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
            // Best effort: the listener may already be gone.
        }
        unregisterAll()
        DetectionHub.reportSessions(emptyList())
    }

    private fun refresh(controllers: List<MediaController>?) {
        val live = controllers.orEmpty()
        // Unregister callbacks for controllers that are gone.
        val gone = callbacks.keys - live.toSet()
        for (controller in gone) {
            callbacks.remove(controller)?.let { controller.unregisterCallback(it) }
        }
        for (controller in live) {
            if (controller !in callbacks) {
                val callback = ControllerCallback(controller)
                callbacks[controller] = callback
                controller.registerCallback(callback, handler)
            }
        }
        emit()
    }

    private fun emit() {
        val infos = callbacks.keys.mapNotNull { infoOf(it) }
        DetectionHub.reportSessions(infos)
    }

    /**
     * Reads one controller into a [PlaybackInfo], or null when the
     * controller has nothing to report (no state, stopped, dead, or an
     * error state). Buffering counts as playing: media is active.
     */
    internal fun infoOf(controller: MediaController): PlaybackInfo? {
        val state = controller.playbackState ?: return null
        when (state.state) {
            PlaybackState.STATE_NONE,
            PlaybackState.STATE_STOPPED,
            PlaybackState.STATE_ERROR,
            -> return null
            else -> Unit
        }
        val metadata = controller.metadata
        return PlaybackInfo.fromRaw(
            packageName = controller.packageName,
            title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE),
            artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST),
            durationMs = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION),
            isPlaying = state.state == PlaybackState.STATE_PLAYING ||
                state.state == PlaybackState.STATE_BUFFERING,
            isPaused = state.state == PlaybackState.STATE_PAUSED,
        )
    }

    private fun unregisterAll() {
        for ((controller, callback) in callbacks) {
            try {
                controller.unregisterCallback(callback)
            } catch (_: Exception) {
                // Best effort.
            }
        }
        callbacks.clear()
    }

    private inner class ControllerCallback(
        private val controller: MediaController,
    ) : MediaController.Callback() {

        override fun onPlaybackStateChanged(state: PlaybackState?) {
            emit()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            emit()
        }

        override fun onSessionDestroyed() {
            callbacks.remove(controller)
            emit()
        }
    }
}
