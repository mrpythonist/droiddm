package com.mrpythonist.droiddm.core.overlay

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.core.permissions.PermissionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The UI-facing switch for the floating button. Home owns the toggle;
 * this object owns the permission check, the preference write, and the
 * service start/stop.
 *
 * Enabling is deliberate and stays off until the user turns it on: granting
 * the overlay permission in Settings does not auto-start the button, and
 * the service is never started without the permission.
 */
object OverlayController {

    fun isRunning(): Boolean = FloatingOverlayService.isRunning()

    /**
     * Turns the overlay on or off. Returns false when enabling was refused
     * because the overlay permission is missing; the caller should open the
     * overlay Settings page instead.
     */
    fun setEnabled(context: Context, scope: CoroutineScope, enabled: Boolean): Boolean {
        val appContext = context.applicationContext
        if (enabled && !PermissionManager.isOverlayGranted(appContext)) {
            return false
        }
        val preferences = (appContext as DroidDMApplication).appPreferences
        scope.launch { preferences.setOverlayEnabled(enabled) }
        if (enabled) {
            if (!FloatingOverlayService.isRunning()) {
                ContextCompat.startForegroundService(
                    appContext,
                    Intent(appContext, FloatingOverlayService::class.java),
                )
            }
        } else {
            appContext.stopService(
                Intent(appContext, FloatingOverlayService::class.java),
            )
        }
        return true
    }

    /**
     * Called when the app comes to the foreground. If the user revoked the
     * overlay permission in Settings while the service was running, the
     * service must stop: the button disappears instead of lingering
     * without permission. The service's onDestroy records the overlay
     * as off, so the Home toggle reflects reality.
     */
    fun stopIfPermissionRevoked(context: Context) {
        val appContext = context.applicationContext
        if (FloatingOverlayService.isRunning() &&
            !PermissionManager.isOverlayGranted(appContext)
        ) {
            appContext.stopService(
                Intent(appContext, FloatingOverlayService::class.java),
            )
        }
    }
}
