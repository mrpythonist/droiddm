package com.mrpythonist.droiddm.core.security

/**
 * Permission audit (Phase 8).
 *
 * Every permission the app declares, with what grants it, what uses
 * it, and why it is needed. This is the single source of truth for
 * the audit: the Permissions screen renders the "Other permissions"
 * section from it, and PRIVACY.md repeats the same list. If a
 * permission is added later, it must be added here with a
 * justification first, or the audit is out of date.
 *
 * Audit result, 2026-12-01: nine `uses-permission` entries and two
 * system-bound services. Every one is used by a real code path (see
 * [usedBy]); none was unnecessary, so nothing was removed. The
 * closest call is `WRITE_EXTERNAL_STORAGE`, which only exists for
 * Android 8-9 (`maxSdkVersion="28"`); Android 10+ uses MediaStore
 * and never asks for it.
 *
 * Grant kinds:
 * - [Grant.INSTALL_TIME]: granted at install, never prompted.
 * - [Grant.RUNTIME]: the user grants it while using the app.
 * - [Grant.SPECIAL]: granted in system Settings, never at runtime.
 * - [Grant.SYSTEM_BOUND]: not a `uses-permission` at all; the
 *   system binds the service only when the user enables it, and
 *   the manifest entry is the permission that protects the bind.
 */
object PermissionAudit {

    enum class Grant { INSTALL_TIME, RUNTIME, SPECIAL, SYSTEM_BOUND }

    data class Entry(
        val permission: String,
        val grant: Grant,
        val usedBy: String,
        val why: String,
    )

    val entries: List<Entry> = listOf(
        Entry(
            permission = "android.permission.INTERNET",
            grant = Grant.INSTALL_TIME,
            usedBy = "The download engine (OkHttp)",
            why = "Downloads the files the user asks for. The app makes no other network requests.",
        ),
        Entry(
            permission = "android.permission.ACCESS_NETWORK_STATE",
            grant = Grant.INSTALL_TIME,
            usedBy = "The Wi-Fi-only gate",
            why = "Tells a broken connection from no connection, and whether the network is Wi-Fi.",
        ),
        Entry(
            permission = "android.permission.POST_NOTIFICATIONS",
            grant = Grant.RUNTIME,
            usedBy = "Download notifications",
            why = "Shows download progress and completion. Each kind can be turned off in Settings.",
        ),
        Entry(
            permission = "android.permission.SYSTEM_ALERT_WINDOW",
            grant = Grant.SPECIAL,
            usedBy = "The floating button",
            why = "Draws the button over other apps. Granted in Settings, never at runtime.",
        ),
        Entry(
            permission = "android.permission.FOREGROUND_SERVICE",
            grant = Grant.INSTALL_TIME,
            usedBy = "Both foreground services",
            why = "Lets the overlay button and the download service keep running while the user is in another app.",
        ),
        Entry(
            permission = "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
            grant = Grant.INSTALL_TIME,
            usedBy = "The overlay service",
            why = "Android 14 requires a declared service type; the overlay has no dedicated type, so the subtype property states the use case.",
        ),
        Entry(
            permission = "android.permission.FOREGROUND_SERVICE_DATA_SYNC",
            grant = Grant.INSTALL_TIME,
            usedBy = "The download service",
            why = "Keeps a download the user started running in the background.",
        ),
        Entry(
            permission = "android.permission.RECEIVE_BOOT_COMPLETED",
            grant = Grant.INSTALL_TIME,
            usedBy = "The boot receiver",
            why = "After a restart, tells the user downloads are waiting, paused. Nothing resumes on its own.",
        ),
        Entry(
            permission = "android.permission.WRITE_EXTERNAL_STORAGE",
            grant = Grant.RUNTIME,
            usedBy = "Public Downloads on Android 8-9 only",
            why = "Only for Android 8 and 9 (maxSdkVersion 28). Android 10 and later use MediaStore and never ask for it.",
        ),
        Entry(
            permission = "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
            grant = Grant.SYSTEM_BOUND,
            usedBy = "Playback detection",
            why = "The system binds it only when the user enables notification access. It reads media sessions, never message content.",
        ),
        Entry(
            permission = "android.permission.BIND_ACCESSIBILITY_SERVICE",
            grant = Grant.SYSTEM_BOUND,
            usedBy = "Optional accessibility hints",
            why = "Off by default. Window changes in the five supported apps only, no screen content, no gestures, no taps.",
        ),
    )

    /**
     * The entries that need no user action and no row of their own on
     * the Permissions screen: install-time permissions and the
     * storage permission on Android 10+, where it does not exist.
     * The screen lists these under "Other permissions" so the user
     * still sees them with their justifications.
     */
    fun backgroundEntries(apiLevel: Int): List<Entry> = entries.filter { entry ->
        when (entry.permission) {
            "android.permission.WRITE_EXTERNAL_STORAGE" -> apiLevel < 29
            "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
            "android.permission.BIND_ACCESSIBILITY_SERVICE",
            "android.permission.POST_NOTIFICATIONS",
            "android.permission.SYSTEM_ALERT_WINDOW",
            -> false
            else -> true
        }
    }
}
