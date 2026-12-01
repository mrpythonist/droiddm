package com.mrpythonist.droiddm.core.permissions

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mrpythonist.droiddm.core.detection.DroidDMAccessibilityService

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
        accessibilityEnabled = isAccessibilityServiceEnabled(context),
        storageGranted = isWriteExternalStorageGranted(context),
    )

    fun isOverlayGranted(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    /**
     * True when the app may write to the legacy public Downloads
     * folder (Android 8-9 only). Android 10+ uses MediaStore, which
     * needs no storage permission, so this is always true there.
     */
    fun isWriteExternalStorageGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isNotificationsGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        // The listener service exists since Phase 3; this is true only
        // when the user has enabled notification access for DroidDM.
        val enabled = NotificationManagerCompat.getEnabledListenerPackages(context)
        return enabled.contains(context.packageName)
    }

    /**
     * True when the narrow accessibility service is enabled in Settings.
     * Optional and off by default; it only adds playback hints for apps
     * with no usable media session. See TECHNICAL_DECISIONS.md section 4.
     */
    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val manager =
            context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        return manager
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { info ->
                val service = info.resolveInfo.serviceInfo
                service.packageName == context.packageName &&
                    service.name == DroidDMAccessibilityService::class.java.name
            }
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

    /** Opens Settings > Accessibility, where the optional service lives. */
    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    /** Opens the app's own page in system Settings, where the storage permission is granted. */
    fun appDetailsSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.parse("package:${context.packageName}"),
        )
}
