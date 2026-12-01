package com.mrpythonist.droiddm.core.system

import com.mrpythonist.droiddm.core.settings.DownloadLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-logic tests for [DownloadDestinationResolver]. The API level,
 * the storage-permission state, and the SAF access check are all
 * parameters, so the whole fallback matrix is covered here.
 */
class DownloadDestinationTest {

    @Test
    fun `app-private is always honoured`() {
        val resolved = DownloadDestinationResolver.resolve(
            location = DownloadLocation.APP_PRIVATE,
            customFolderUri = null,
            apiLevel = 26,
            storagePermissionGranted = false,
            safHasAccess = { false },
        )
        assertEquals(DownloadDestination.AppPrivate, resolved.destination)
        assertNull(resolved.note)
    }

    @Test
    fun `public Downloads works on Android 10 and later without any permission`() {
        val resolved = DownloadDestinationResolver.resolve(
            location = DownloadLocation.PUBLIC_DOWNLOADS,
            customFolderUri = null,
            apiLevel = 29,
            storagePermissionGranted = false,
            safHasAccess = { false },
        )
        assertEquals(DownloadDestination.PublicDownloads, resolved.destination)
        assertNull(resolved.note)
    }

    @Test
    fun `public Downloads works on Android 8-9 with the storage permission`() {
        val resolved = DownloadDestinationResolver.resolve(
            location = DownloadLocation.PUBLIC_DOWNLOADS,
            customFolderUri = null,
            apiLevel = 28,
            storagePermissionGranted = true,
            safHasAccess = { false },
        )
        assertEquals(DownloadDestination.PublicDownloads, resolved.destination)
        assertNull(resolved.note)
    }

    @Test
    fun `public Downloads on Android 8-9 without the permission falls back with a reason`() {
        val resolved = DownloadDestinationResolver.resolve(
            location = DownloadLocation.PUBLIC_DOWNLOADS,
            customFolderUri = null,
            apiLevel = 26,
            storagePermissionGranted = false,
            safHasAccess = { false },
        )
        assertEquals(DownloadDestination.AppPrivate, resolved.destination)
        assertEquals(
            "Public Downloads needs the storage permission on this Android version.",
            resolved.note,
        )
    }

    @Test
    fun `custom folder works when access is held`() {
        val resolved = DownloadDestinationResolver.resolve(
            location = DownloadLocation.CUSTOM_FOLDER,
            customFolderUri = "content://com.android.externalstorage.documents/tree/primary%3ADownloads",
            apiLevel = 36,
            storagePermissionGranted = false,
            safHasAccess = { true },
        )
        assertEquals(
            DownloadDestination.CustomFolder(
                "content://com.android.externalstorage.documents/tree/primary%3ADownloads",
            ),
            resolved.destination,
        )
        assertNull(resolved.note)
    }

    @Test
    fun `custom folder without a chosen folder falls back`() {
        val resolved = DownloadDestinationResolver.resolve(
            location = DownloadLocation.CUSTOM_FOLDER,
            customFolderUri = null,
            apiLevel = 36,
            storagePermissionGranted = false,
            safHasAccess = { false },
        )
        assertEquals(DownloadDestination.AppPrivate, resolved.destination)
        assertEquals("No folder chosen yet.", resolved.note)
    }

    @Test
    fun `custom folder with revoked access falls back`() {
        val resolved = DownloadDestinationResolver.resolve(
            location = DownloadLocation.CUSTOM_FOLDER,
            customFolderUri = "content://com.android.externalstorage.documents/tree/primary%3ADownloads",
            apiLevel = 36,
            storagePermissionGranted = false,
            safHasAccess = { false },
        )
        assertEquals(DownloadDestination.AppPrivate, resolved.destination)
        assertEquals("The chosen folder is no longer accessible.", resolved.note)
    }

    @Test
    fun `saved location is derived from the published Uri`() {
        assertEquals(
            SavedLocation.APP_PRIVATE,
            DownloadDestinationResolver.savedLocationFor(null),
        )
        assertEquals(
            SavedLocation.PUBLIC_DOWNLOADS,
            DownloadDestinationResolver.savedLocationFor(
                "content://media/external/downloads/42",
            ),
        )
        assertEquals(
            SavedLocation.PUBLIC_DOWNLOADS,
            DownloadDestinationResolver.savedLocationFor(
                "file:///storage/emulated/0/Download/a.pdf",
            ),
        )
        assertEquals(
            SavedLocation.CUSTOM_FOLDER,
            DownloadDestinationResolver.savedLocationFor(
                "content://com.android.externalstorage.documents/tree/primary%3ADownloads/document/primary%3ADownloads%2Fa.pdf",
            ),
        )
    }
}
