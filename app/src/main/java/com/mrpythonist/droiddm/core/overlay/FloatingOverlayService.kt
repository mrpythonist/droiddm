package com.mrpythonist.droiddm.core.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.MainActivity
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.detection.DetectionHub
import com.mrpythonist.droiddm.core.detection.PlaybackStatus
import com.mrpythonist.droiddm.core.permissions.PermissionManager
import com.mrpythonist.droiddm.core.settings.AppPreferences
import com.mrpythonist.droiddm.ui.panel.DownloadPanelActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground service that hosts the floating download button.
 *
 * - One instance at most: [isRunning] guards against a second button, and
 *   the controller refuses to add a view that is already showing.
 * - Foreground service type `specialUse` (API 34+): the overlay has no
 *   dedicated type, and the subtype property in the manifest states the
 *   use case. See TECHNICAL_DECISIONS.md.
 * - `START_STICKY`: if the system kills the service for resources it comes
 *   back and re-shows the button at its saved position. The user turns it
 *   off from Home or from the notification, never by swiping the app away:
 *   [onTaskRemoved] deliberately keeps the overlay up.
 * - The service never shows an overlay without the permission: if overlay
 *   permission is revoked, the next start (or the system restart after a
 *   kill) stops itself at once, and MainActivity stops it on resume.
 * - Phase 5: the tap opens the contextual download action panel
 *   ([DownloadPanelActivity]), which shows what is playing, checks a
 *   link the user types or shares, and offers a download only for a
 *   validated direct file. The button colour is only an indicator,
 *   never a promise of a download.
 * - The saved position is read synchronously in [onStartCommand] with
 *   [runBlocking]: a one-shot local DataStore read, milliseconds, so the
 *   button appears at its saved spot instead of flashing at the default.
 * - Stopping is always deliberate (toggle off, notification action,
 *   permission revoked), so [onDestroy] records the overlay as off. A
 *   system kill for resources does not call onDestroy, so a sticky restart
 *   correctly keeps the saved "on" state.
 */
class FloatingOverlayService : Service() {

    companion object {
        /** Intent action that stops the service (notification "Turn off"). */
        const val ACTION_STOP = "com.mrpythonist.droiddm.overlay.ACTION_STOP"

        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "droiddm_overlay"

        private val isRunningFlag = AtomicBoolean(false)

        /** True while the service is up. The UI reads this, never a guess. */
        fun isRunning(): Boolean = isRunningFlag.get()
    }

    private lateinit var appPreferences: AppPreferences
    private lateinit var overlayWindowManager: OverlayWindowManager
    private lateinit var buttonController: FloatingButtonController
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        appPreferences = (application as DroidDMApplication).appPreferences
        overlayWindowManager = OverlayWindowManager(this)
        buttonController = FloatingButtonController(
            context = this,
            windowManager = overlayWindowManager,
            appPreferences = appPreferences,
            scope = serviceScope,
            onTap = { openPanel() },
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!PermissionManager.isOverlayGranted(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        if (!isRunningFlag.getAndSet(true)) {
            val (xFraction, yFraction) = try {
                runBlocking { appPreferences.overlayPosition.first() }
            } catch (_: Exception) {
                OverlayPositioner.DEFAULT_X_FRACTION to
                    OverlayPositioner.DEFAULT_Y_FRACTION
            }
            buttonController.show(xFraction, yFraction)
            serviceScope.launch {
                DetectionHub.snapshot.collect { snapshot ->
                    buttonController.setPlaybackDetected(
                        snapshot.status == PlaybackStatus.PLAYING,
                    )
                }
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (isRunningFlag.get()) {
            buttonController.onConfigurationChanged()
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Deliberate: the floating button is meant to outlive the app task.
        // The user turns it off from Home or from its notification.
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        buttonController.hide()
        isRunningFlag.set(false)
        try {
            runBlocking { appPreferences.setOverlayEnabled(false) }
        } catch (_: Exception) {
            // Best effort: the Home toggle re-syncs from the service state
            // on the next resume.
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /**
     * Tap action since Phase 5: opens the contextual download action
     * panel, which shows what is playing and checks a link before
     * offering a download. It never opens the app as a placeholder
     * and never offers a download on its own.
     */
    private fun openPanel() {
        val intent = Intent(this, DownloadPanelActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(intent)
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.overlay_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.overlay_notification_channel_desc)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = Intent(this, FloatingOverlayService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_download_24)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(openPendingIntent)
            .addAction(
                R.drawable.ic_download_24,
                getString(R.string.overlay_notification_turn_off),
                stopPendingIntent,
            )
            .setOngoing(true)
            .build()
    }
}
