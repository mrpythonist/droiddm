package com.mrpythonist.droiddm.core.system

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.mrpythonist.droiddm.DroidDMApplication
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.settings.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Foreground service that keeps an active download running while the
 * user is in another app (Phase 7).
 *
 * - Type `dataSync` (API 29+): the download is a data transfer the
 *   user asked for, and it is the type Android documents for this.
 *   The `FOREGROUND_SERVICE_DATA_SYNC` permission is declared in the
 *   manifest.
 * - Started by the application when a task starts downloading, and
 *   stopped by itself when nothing is downloading any more. A queued
 *   task alone does not hold the service up: if the Wi-Fi gate holds
 *   it, the service stops and the application restarts it when the
 *   download actually starts.
 * - `START_STICKY`: if the system kills the service for resources it
 *   comes back; on restart it re-reads the task list, and with no
 *   active download it stops itself again. The engine's partial
 *   files and metadata (Phase 4) mean a kill never loses a download:
 *   it is found again on the next start and re-queued as paused.
 * - `startForeground` is called at once in [onStartCommand]: the
 *   system kills a service that does not call it quickly after
 *   `startForegroundService`.
 * - The service never starts a download itself and never touches the
 *   network; it is only the foreground anchor for the engine, which
 *   lives in the application scope.
 */
class DownloadForegroundService : Service() {

    companion object {
        /** Intent action that stops the service. */
        const val ACTION_STOP = "com.mrpythonist.droiddm.download.ACTION_STOP"

        private val isRunningFlag = AtomicBoolean(false)

        /** True while the service is up. The application reads this, never a guess. */
        fun isRunning(): Boolean = isRunningFlag.get()

        /** Starts the service. Throws on API 31+ when called from the background; the caller catches that. */
        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DownloadForegroundService::class.java),
            )
        }

        /** Stops the service, if it is running. */
        fun stop(context: Context) {
            context.stopService(Intent(context, DownloadForegroundService::class.java))
        }
    }

    private lateinit var notifier: DownloadNotifier
    private lateinit var appPreferences: AppPreferences

    /** The user's progress choice, cached so the notification text follows it. */
    @Volatile
    private var showProgress = true

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        notifier = DownloadNotifier(this)
        appPreferences = (application as DroidDMApplication).appPreferences
        DownloadNotificationChannels.ensureChannels(this)
        showProgress = try {
            runBlocking { appPreferences.notifyDownloadProgress.first() }
        } catch (_: Exception) {
            true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Foreground at once: the notification is a placeholder until
        // the task collector below has a real download to show.
        startForeground(
            DownloadNotifier.FOREGROUND_NOTIFICATION_ID,
            notifier.buildForegroundNotification(null, showProgress),
        )
        if (!isRunningFlag.getAndSet(true)) {
            serviceScope.launch {
                appPreferences.notifyDownloadProgress.collect { progress ->
                    showProgress = progress
                }
            }
            serviceScope.launch {
                val engine = (application as DroidDMApplication).downloadEngine
                engine.tasks.collect { tasks ->
                    val active = tasks.firstOrNull {
                        it.state == DownloadState.DOWNLOADING
                    }
                    if (active == null) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        startForeground(
                            DownloadNotifier.FOREGROUND_NOTIFICATION_ID,
                            notifier.buildForegroundNotification(active, showProgress),
                        )
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunningFlag.set(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
