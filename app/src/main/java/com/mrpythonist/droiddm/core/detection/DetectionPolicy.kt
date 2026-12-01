package com.mrpythonist.droiddm.core.detection

/**
 * The per-application detection policy.
 *
 * Recorded from Phase 0 research and Phase 3 investigation. The key
 * fact in every row: a media session never exposes a downloadable media
 * URL, so `mediaAvailability` is [MediaAvailability.NOT_EXPOSED] for the
 * social/video apps and [MediaAvailability.DIRECT_FILES_ONLY] for
 * browsers, where only a direct file link the user opens can be
 * downloaded (Phase 4). "Playback detectable" means the app publishes a
 * media session Android can see; it does not mean its media can be
 * downloaded.
 */
enum class MetadataAccess {
    /** Title/artist/duration are published for most playback. */
    EXPECTED,
    /** Some playback publishes metadata, some does not. */
    PARTIAL,
    /** Unknown until tested on a real device. */
    UNKNOWN,
}

enum class MediaAvailability {
    /** The app never exposes a downloadable media URL. */
    NOT_EXPOSED,
    /** Only direct file links the user opens; never in-app media. */
    DIRECT_FILES_ONLY,
    /** Unknown until tested on a real device. */
    UNKNOWN,
}

data class AppDetectionPolicy(
    val packageName: String,
    val displayName: String,
    val metadataAccess: MetadataAccess,
    val playbackDetectable: Boolean,
    val mediaAvailability: MediaAvailability,
    /** The user can share/paste a URL into DroidDM instead. */
    val sharedUrlSupported: Boolean,
    /** DRM or authenticated streams are present in this app. */
    val protectedMedia: Boolean,
    val notes: String,
)

object DetectionPolicy {

    val YOUTUBE = AppDetectionPolicy(
        packageName = "com.google.android.youtube",
        displayName = "YouTube",
        metadataAccess = MetadataAccess.EXPECTED,
        playbackDetectable = true,
        mediaAvailability = MediaAvailability.NOT_EXPOSED,
        sharedUrlSupported = true,
        protectedMedia = true,
        notes = "Publishes a media session with title and channel. No downloadable URL is exposed; YouTube terms prohibit downloading. Shared-URL fallback only.",
    )

    val FACEBOOK = AppDetectionPolicy(
        packageName = "com.facebook.katana",
        displayName = "Facebook",
        metadataAccess = MetadataAccess.PARTIAL,
        playbackDetectable = true,
        mediaAvailability = MediaAvailability.NOT_EXPOSED,
        sharedUrlSupported = true,
        protectedMedia = true,
        notes = "In-feed video usually publishes a session; metadata is often missing for short clips. No downloadable URL is exposed.",
    )

    val INSTAGRAM = AppDetectionPolicy(
        packageName = "com.instagram.android",
        displayName = "Instagram",
        metadataAccess = MetadataAccess.PARTIAL,
        playbackDetectable = true,
        mediaAvailability = MediaAvailability.NOT_EXPOSED,
        sharedUrlSupported = true,
        protectedMedia = true,
        notes = "Reels usually publish a session; metadata is often missing. No downloadable URL is exposed.",
    )

    val CHROME = AppDetectionPolicy(
        packageName = "com.android.chrome",
        displayName = "Chrome",
        metadataAccess = MetadataAccess.EXPECTED,
        playbackDetectable = true,
        mediaAvailability = MediaAvailability.DIRECT_FILES_ONLY,
        sharedUrlSupported = true,
        protectedMedia = true,
        notes = "Publishes a session for web media. Only a direct file link the user opens is downloadable; in-page video and DRM streams are not.",
    )

    val FIREFOX = AppDetectionPolicy(
        packageName = "org.mozilla.firefox",
        displayName = "Firefox",
        metadataAccess = MetadataAccess.EXPECTED,
        playbackDetectable = true,
        mediaAvailability = MediaAvailability.DIRECT_FILES_ONLY,
        sharedUrlSupported = true,
        protectedMedia = true,
        notes = "Publishes a session for web media. Only a direct file link the user opens is downloadable; in-page video and DRM streams are not.",
    )

    /** Every app with a written policy, in the order the UI lists them. */
    val SUPPORTED: List<AppDetectionPolicy> =
        listOf(YOUTUBE, FACEBOOK, INSTAGRAM, CHROME, FIREFOX)

    /** Package names the accessibility filter and the policy table agree on. */
    val SUPPORTED_PACKAGES: Set<String> = SUPPORTED.map { it.packageName }.toSet()

    /** The policy for a package, or null when the app has no policy (unsupported). */
    fun policyFor(packageName: String?): AppDetectionPolicy? =
        SUPPORTED.firstOrNull { it.packageName == packageName }

    fun isSupported(packageName: String?): Boolean = policyFor(packageName) != null

    /** A display name for any package: the policy name, or the last package segment. */
    fun displayNameFor(packageName: String): String =
        policyFor(packageName)?.displayName ?: packageName.substringAfterLast('.')

    /**
     * Whether a download can be offered for this playback, and why not.
     * The answer is always unavailable: detection sees no URL. Phase 5
     * refines this in [PanelStateResolver], which adds a validated
     * direct link from the user (typed or shared) on top of this
     * detection-only answer; it never changes the fact that
     * MediaSession exposes no URL.
     */
    fun downloadAvailability(policy: AppDetectionPolicy?): Pair<Boolean, String> =
        when {
            policy == null -> false to
                "Playback in an app DroidDM has no policy for. Nothing downloadable was exposed."
            policy.mediaAvailability == MediaAvailability.NOT_EXPOSED -> false to
                "${policy.displayName} does not expose a downloadable file. " +
                "You can share a direct link into DroidDM instead."
            else -> false to
                "No direct file link was exposed for this playback. " +
                "Only a direct file link opened in ${policy.displayName} can be downloaded."
        }
}
