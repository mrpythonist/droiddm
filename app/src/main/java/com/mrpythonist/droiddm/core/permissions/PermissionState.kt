package com.mrpythonist.droiddm.core.permissions

/**
 * The permission state DroidDM actually cares about, as plain data so the
 * logic can be unit-tested without Android.
 *
 * - [overlayGranted]: "Display over other apps". Essential: without it there
 *   is no floating button.
 * - [notificationsGranted]: POST_NOTIFICATIONS (Android 13+). Needed for
 *   download progress notifications. Always true below API 33.
 * - [notificationListenerEnabled]: notification access for the
 *   NotificationListenerService. Needed for playback detection (Phase 3).
 *   The user enables it in Settings; it is never requested at runtime.
 * - [accessibilityEnabled]: the narrow, optional accessibility service
 *   (Phase 3). Off by default, never required: it only adds playback
 *   hints for apps with no usable media session.
 * - [storageGranted]: WRITE_EXTERNAL_STORAGE (Android 8-9 only).
 *   Needed for the public Downloads folder on those versions, where
 *   MediaStore.Downloads does not exist. Always true on Android 10+.
 *   Not part of [allGranted]: the app works without it, it only
 *   limits where files can go.
 */
data class PermissionState(
    val overlayGranted: Boolean,
    val notificationsGranted: Boolean,
    val notificationListenerEnabled: Boolean,
    val accessibilityEnabled: Boolean = false,
    val storageGranted: Boolean = true,
) {
    /** The product cannot work at all without the overlay permission. */
    val canShowFloatingButton: Boolean get() = overlayGranted

    /** Playback detection (Phase 3) needs notification access. */
    val canDetectPlayback: Boolean get() = notificationListenerEnabled

    /** Everything the app can use right now. */
    val allGranted: Boolean get() = overlayGranted && notificationsGranted && notificationListenerEnabled

    /** Human-readable list of what is still missing, in setup order. */
    fun missing(): List<MissingPermission> = buildList {
        if (!overlayGranted) add(MissingPermission.Overlay)
        if (!notificationListenerEnabled) add(MissingPermission.NotificationListener)
        if (!notificationsGranted) add(MissingPermission.Notifications)
    }

    enum class MissingPermission {
        Overlay,
        NotificationListener,
        Notifications,
    }
}
