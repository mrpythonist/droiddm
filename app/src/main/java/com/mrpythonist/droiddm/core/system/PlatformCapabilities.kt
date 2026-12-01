package com.mrpythonist.droiddm.core.system

/**
 * Version gates for the platform behaviours Phase 7 depends on.
 *
 * Every function takes the API level explicitly, so unit tests drive
 * them directly and the app code passes [android.os.Build.VERSION.SDK_INT]
 * at the one call site. The gates record what the platform actually
 * requires — they are not guesses:
 *
 * - Notification permission: POST_NOTIFICATIONS became a runtime
 *   permission in Android 13 (API 33). Below it, notifications are
 *   always allowed.
 * - Foreground service types: Android 10 (API 29) made a declared
 *   type mandatory for every foreground service.
 * - Background FGS start: Android 12 (API 31) forbids starting a
 *   foreground service from the background (with narrow exemptions
 *   that do not cover this app). The app must catch the failure and
 *   keep downloading in its own process instead of crashing.
 * - MediaStore.Downloads: the public Downloads collection exists
 *   from Android 10 (API 29). Below it, the legacy public directory
 *   is the only route, and it needs WRITE_EXTERNAL_STORAGE.
 */
object PlatformCapabilities {

    /** True on Android 13 (API 33) and later. */
    fun requiresNotificationPermission(apiLevel: Int): Boolean = apiLevel >= 33

    /** True on Android 10 (API 29) and later. */
    fun foregroundServiceTypeRequired(apiLevel: Int): Boolean = apiLevel >= 29

    /** True on Android 12 (API 31) and later. */
    fun backgroundForegroundServiceStartRestricted(apiLevel: Int): Boolean =
        apiLevel >= 31

    /** True on Android 10 (API 29) and later. */
    fun mediaStoreDownloadsAvailable(apiLevel: Int): Boolean = apiLevel >= 29

    /** True on Android 8-9 (API 26-28) only. */
    fun legacyPublicDownloadsAvailable(apiLevel: Int): Boolean = apiLevel < 29

    /** True on Android 10 (API 29) and later: the dataSync type exists. */
    fun dataSyncServiceTypeAvailable(apiLevel: Int): Boolean = apiLevel >= 29
}
