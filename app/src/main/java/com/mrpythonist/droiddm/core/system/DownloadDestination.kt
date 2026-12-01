package com.mrpythonist.droiddm.core.system

import com.mrpythonist.droiddm.core.settings.DownloadLocation

/** Where a finished file goes. */
sealed interface DownloadDestination {
    /** The app-private files directory. Always available. */
    object AppPrivate : DownloadDestination

    /** The public Downloads folder, through MediaStore (API 29+) or the legacy directory (API 26-28). */
    object PublicDownloads : DownloadDestination

    /** A folder the user picked with the Storage Access Framework. */
    data class CustomFolder(val treeUri: String) : DownloadDestination
}

/** Where a finished file ended up, for the details screen. */
enum class SavedLocation {
    APP_PRIVATE,
    PUBLIC_DOWNLOADS,
    CUSTOM_FOLDER,
}

/**
 * Resolves the user's download-location choice into the destination
 * the engine actually uses (Phase 7).
 *
 * Pure: it takes the API level, the storage-permission state, and a
 * function that answers whether the app still holds access to a SAF
 * folder, so unit tests drive it directly. A choice that cannot be
 * honoured falls back to the app-private folder with a note saying
 * why, instead of failing the download or silently doing something
 * else:
 *
 * - Public Downloads on Android 8-9 needs WRITE_EXTERNAL_STORAGE;
 *   without the grant the file stays app-private.
 * - A custom folder whose SAF permission was revoked (or never
 *   taken) falls back the same way.
 */
object DownloadDestinationResolver {

    data class Resolved(
        val destination: DownloadDestination,
        /** Why the choice fell back, or null when it was honoured. */
        val note: String?,
    )

    fun resolve(
        location: DownloadLocation,
        customFolderUri: String?,
        apiLevel: Int,
        storagePermissionGranted: Boolean,
        safHasAccess: (String) -> Boolean,
    ): Resolved = when (location) {
        DownloadLocation.APP_PRIVATE ->
            Resolved(DownloadDestination.AppPrivate, null)
        DownloadLocation.PUBLIC_DOWNLOADS -> {
            if (PlatformCapabilities.mediaStoreDownloadsAvailable(apiLevel) ||
                storagePermissionGranted
            ) {
                Resolved(DownloadDestination.PublicDownloads, null)
            } else {
                Resolved(
                    DownloadDestination.AppPrivate,
                    "Public Downloads needs the storage permission on this Android version.",
                )
            }
        }
        DownloadLocation.CUSTOM_FOLDER -> {
            val uri = customFolderUri
            if (uri.isNullOrBlank()) {
                Resolved(
                    DownloadDestination.AppPrivate,
                    "No folder chosen yet.",
                )
            } else if (safHasAccess(uri)) {
                Resolved(DownloadDestination.CustomFolder(uri), null)
            } else {
                Resolved(
                    DownloadDestination.AppPrivate,
                    "The chosen folder is no longer accessible.",
                )
            }
        }
    }

    /**
     * Where a finished file ended up, from the Uri the publisher
     * returned (stored on the history record). MediaStore Uris start
     * with `content://media/`, legacy public files are `file://`
     * Uris; anything else that is a content Uri is the user's own
     * folder.
     */
    fun savedLocationFor(publicUri: String?): SavedLocation = when {
        publicUri == null -> SavedLocation.APP_PRIVATE
        publicUri.startsWith("content://media/") ||
            publicUri.startsWith("file://") -> SavedLocation.PUBLIC_DOWNLOADS
        else -> SavedLocation.CUSTOM_FOLDER
    }
}
