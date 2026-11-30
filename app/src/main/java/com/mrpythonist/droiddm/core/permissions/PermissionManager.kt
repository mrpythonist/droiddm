package com.mrpythonist.droiddm.core.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Reads the real permission state from the system and builds the Settings
 * intents that let the user grant what is missing.
 *
 * Two permissions are granted in Settings, not through runtime prompts:
 * overlay (SYSTEM_ALERT_WINDOW) and notification access (the listener that
 * powers playback detection). This class only opens those Settings pages;
 * it never tries to grant anything itself.
 *
 * Note: notification access is read from [NotificationManagerCompat] and
 * from the enabled-listener setting. The listener service itself is added
 * in Phase 3; until then the check correctly reports "not enabled".
 */
object PermissionManager {

    fun collectState(context: Context): PermissionState = PermissionState(
        overlayGranted = isOverlayGranted(context),
        notificationsGranted = isNotificationsGranted(context),
        notificationListenerEnabled = isNotificationListenerEnabled(context),
    )

    fun isOverlayGranted(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun isNotificationsGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        // Until Phase 3 adds the listener service, this always returns false,
        // which is the honest answer: no listener is enabled yet.
        val enabled = NotificationManagerCompat.getEnabledListenerPackages(context)
        return enabled.contains(context.packageName)
    }

    /** Opens Settings > "Display over other apps" for this app. */
    fun overlaySettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            android.net.Uri.parse("package:${context.packageName}"),
        )

    /** Opens Settings > "Notification access". */
    fun notificationListenerSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
}
