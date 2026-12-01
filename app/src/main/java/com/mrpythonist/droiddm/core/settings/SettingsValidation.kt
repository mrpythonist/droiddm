package com.mrpythonist.droiddm.core.settings

import com.mrpythonist.droiddm.core.detection.DetectionPolicy

/** Where completed files are stored. */
enum class DownloadLocation {
    /** The app-private files directory. Needs no storage permission. */
    APP_PRIVATE,

    /** The public Downloads collection through MediaStore. Phase 7. */
    PUBLIC_DOWNLOADS,

    /** A folder the user picked with the Storage Access Framework. Phase 7. */
    CUSTOM_FOLDER,
}

/**
 * Pure validation and encoding for the settings Phase 6 stores.
 *
 * Nothing here touches DataStore or the network, so unit tests drive it
 * directly. The rules:
 *
 * - Simultaneous downloads are clamped to 1..4. The engine default is 2;
 *   1 is for a slow connection, 4 is the most the queue allows.
 * - A stored location string that is not a known enum name falls back to
 *   the app-private folder instead of crashing.
 * - Detection is per app: the enabled set is stored as one comma-joined
 *   string of package names. A blank or missing value means every
 *   supported app is enabled, which is the default.
 */
object SettingsValidation {

    const val MIN_CONCURRENT = 1
    const val MAX_CONCURRENT = 4
    const val DEFAULT_CONCURRENT = 2

    /** Clamps a stored or user-entered limit into the allowed range. */
    fun clampMaxConcurrent(value: Int): Int = value.coerceIn(MIN_CONCURRENT, MAX_CONCURRENT)

    /** Parses a stored location, falling back to the app-private folder. */
    fun parseLocation(raw: String?): DownloadLocation = when (raw) {
        DownloadLocation.PUBLIC_DOWNLOADS.name -> DownloadLocation.PUBLIC_DOWNLOADS
        DownloadLocation.CUSTOM_FOLDER.name -> DownloadLocation.CUSTOM_FOLDER
        else -> DownloadLocation.APP_PRIVATE
    }

    /**
     * Encodes the enabled-app set for storage: package names, sorted,
     * comma-joined. An empty set encodes to an empty string, which
     * decodes back to the default (all supported apps enabled) — an
     * empty set is never stored as a real choice, because disabling
     * every app is the same as detection being off, and the user turns
     * that off with the overlay/notification-access switches instead.
     */
    fun encodeEnabledApps(packages: Set<String>): String =
        packages.filter { it.isNotBlank() }.sorted().joinToString(",")

    /**
     * Decodes the stored enabled-app set. Blank means the default: every
     * supported app. Unknown package names are dropped, so a renamed or
     * removed app can never linger in the set.
     */
    fun decodeEnabledApps(raw: String?): Set<String> {
        if (raw.isNullOrBlank()) return DetectionPolicy.SUPPORTED_PACKAGES
        val decoded = raw.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        val known = decoded.intersect(DetectionPolicy.SUPPORTED_PACKAGES)
        return if (known.isEmpty()) DetectionPolicy.SUPPORTED_PACKAGES else known
    }
}
