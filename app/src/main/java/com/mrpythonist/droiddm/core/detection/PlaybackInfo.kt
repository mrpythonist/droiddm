package com.mrpythonist.droiddm.core.detection

/**
 * What playback detection can see about a media session.
 *
 * This is deliberately small: a media session publishes a package name,
 * a playback state, and whatever metadata the playing app chooses to
 * publish (title, artist, duration). It never exposes a media URL, a
 * file, or a stream address. Detection and extraction stay separate:
 * this class holds no URL and nothing downstream may invent one from it.
 *
 * Instances come from [MediaSessionObserver], which reads real
 * `MediaController` objects, or from tests. The factory normalises the
 * raw values: blank titles/artists become null, and a non-positive
 * duration becomes null, so callers never have to re-check that.
 */
data class PlaybackInfo(
    /** Package name of the app that owns the session, e.g. com.google.android.youtube. */
    val packageName: String,
    /** Track/video title as published by the app, or null. */
    val title: String?,
    /** Artist or channel as published by the app, or null. */
    val artist: String?,
    /** Total duration in milliseconds as published by the app, or null. */
    val durationMs: Long?,
    /** True while the session reports playing (or buffering). */
    val isPlaying: Boolean,
    /** True while the session reports paused. */
    val isPaused: Boolean,
) {
    /** True when the app published at least a title or an artist. */
    val hasMetadata: Boolean get() = title != null || artist != null

    companion object {
        /**
         * Normalises raw session values into a [PlaybackInfo], or null
         * when the package name itself is blank (a session with no owner
         * is not a session we can attribute or act on).
         *
         * `playbackState` is one of [PlaybackStatus] values as a string
         * in tests; the Android adapter maps `PlaybackState` ints to
         * [isPlaying]/[isPaused] before calling this.
         */
        fun fromRaw(
            packageName: String,
            title: String?,
            artist: String?,
            durationMs: Long?,
            isPlaying: Boolean,
            isPaused: Boolean,
        ): PlaybackInfo? {
            if (packageName.isBlank()) return null
            return PlaybackInfo(
                packageName = packageName.trim(),
                title = title?.trim().takeUnless { it.isNullOrBlank() },
                artist = artist?.trim().takeUnless { it.isNullOrBlank() },
                durationMs = durationMs?.takeIf { it > 0 },
                isPlaying = isPlaying,
                isPaused = isPaused,
            )
        }
    }
}

/** The playback status the detection engine cares about. */
enum class PlaybackStatus {
    /** No session is playing or paused. */
    IDLE,
    /** A session is playing right now. */
    PLAYING,
    /** A session exists but is paused. */
    PAUSED,
}
