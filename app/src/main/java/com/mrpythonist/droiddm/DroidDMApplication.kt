package com.mrpythonist.droiddm

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import com.mrpythonist.droiddm.core.detection.DetectionHub
import com.mrpythonist.droiddm.core.download.CompletedFilePublisher
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.download.DownloadState
import com.mrpythonist.droiddm.core.download.NetworkGate
import com.mrpythonist.droiddm.core.download.NetworkTransport
import com.mrpythonist.droiddm.core.permissions.PermissionManager
import com.mrpythonist.droiddm.core.settings.AppPreferences
import com.mrpythonist.droiddm.core.system.DownloadDestination
import com.mrpythonist.droiddm.core.system.DownloadDestinationResolver
import com.mrpythonist.droiddm.core.system.DownloadForegroundService
import com.mrpythonist.droiddm.core.system.DownloadNotificationChannels
import com.mrpythonist.droiddm.core.system.DownloadNotificationController
import com.mrpythonist.droiddm.core.system.DownloadNotifier
import com.mrpythonist.droiddm.core.system.MediaStorePublisher
import com.mrpythonist.droiddm.core.system.SafPublisher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Application entry point.
 *
 * Phase 1: holds the single [AppPreferences] instance. No services, no
 * background work and no network access happen here; those arrive with the
 * phases that own them.
 *
 * Phase 4: also holds the single [DownloadEngine] instance and the
 * application-wide coroutine scope it runs in. Downloads run in this
 * scope on Dispatchers.IO; they do not survive the app being killed
 * while backgrounded (a foreground service for that arrives in
 * Phase 7), but partial files and their metadata do, so interrupted
 * downloads resume as PAUSED on the next start.
 *
 * Phase 6: applies the user's settings to the engine and the detection
 * hub whenever they change — simultaneous downloads, the Wi-Fi-only
 * gate, and the per-app detection set — and re-checks the download
 * queue whenever the network changes.
 *
 * Phase 7: owns the download notifications and the foreground
 * service. It collects the engine's task list, feeds it to the
 * notification controller, and starts the dataSync foreground
 * service while a download runs. Starting the service from the
 * background is restricted on Android 12+, so the start is wrapped
 * in a try/catch: when it fails, downloads keep running in the app
 * process, as they did before Phase 7. It also creates the
 * notification channels whenever the choices change, and applies the
 * download-location choice to the engine as a publisher.
 */
class DroidDMApplication : Application() {
    val appPreferences: AppPreferences by lazy { AppPreferences(this) }

    private val applicationScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    private val notificationController = DownloadNotificationController()
    private val notifier: DownloadNotifier by lazy { DownloadNotifier(this) }

    /** The user's Wi-Fi-only choice, read by the engine's network gate. */
    @Volatile
    private var wifiOnlyDownloads = false

    private val connectivityManager: ConnectivityManager by lazy {
        getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            downloadEngine.onConnectivityChanged()
        }

        override fun onLost(network: Network) {
            downloadEngine.onConnectivityChanged()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
        ) {
            downloadEngine.onConnectivityChanged()
        }
    }

    val downloadEngine: DownloadEngine by lazy {
        DownloadEngine(
            context = this,
            scope = applicationScope,
            isNetworkAllowed = {
                NetworkGate.isAllowed(wifiOnlyDownloads, currentTransport())
            },
        )
    }

    override fun onCreate() {
        super.onCreate()
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
        applicationScope.launch {
            appPreferences.maxConcurrentDownloads.collectLatest { limit ->
                downloadEngine.setMaxConcurrent(limit)
            }
        }
        applicationScope.launch {
            appPreferences.wifiOnlyDownloads.collectLatest { wifiOnly ->
                wifiOnlyDownloads = wifiOnly
                downloadEngine.onConnectivityChanged()
            }
        }
        applicationScope.launch {
            appPreferences.detectionEnabledApps.collectLatest { packages ->
                DetectionHub.setEnabledApps(packages)
            }
        }
        // Phase 7: notification channels exist from launch, and are
        // re-created whenever the choices change (creating an existing
        // channel is a no-op).
        applicationScope.launch {
            appPreferences.notificationPrefs.collectLatest {
                DownloadNotificationChannels.ensureChannels(this@DroidDMApplication)
            }
        }
        // Phase 7: the download-location choice becomes the engine's
        // publisher. A choice that cannot be honoured falls back to
        // the app-private folder (see DownloadDestinationResolver).
        applicationScope.launch {
            combine(
                appPreferences.downloadLocation,
                appPreferences.customFolderUri,
            ) { location, customUri -> location to customUri }
                .collectLatest { (location, customUri) ->
                    val resolved = DownloadDestinationResolver.resolve(
                        location = location,
                        customFolderUri = customUri,
                        apiLevel = Build.VERSION.SDK_INT,
                        storagePermissionGranted =
                            PermissionManager.isWriteExternalStorageGranted(
                                this@DroidDMApplication,
                            ),
                        safHasAccess = { uri ->
                            SafPublisher.hasAccess(
                                this@DroidDMApplication,
                                Uri.parse(uri),
                            )
                        },
                    )
                    downloadEngine.setCompletedFilePublisher(
                        when (val destination = resolved.destination) {
                            DownloadDestination.AppPrivate -> null
                            DownloadDestination.PublicDownloads ->
                                CompletedFilePublisher { task, file ->
                                    MediaStorePublisher.publish(
                                        this@DroidDMApplication,
                                        file,
                                        task.fileName,
                                        task.mimeType,
                                    )?.toString()
                                }
                            is DownloadDestination.CustomFolder ->
                                CompletedFilePublisher { task, file ->
                                    SafPublisher.publish(
                                        this@DroidDMApplication,
                                        Uri.parse(destination.treeUri),
                                        file,
                                        task.fileName,
                                        task.mimeType,
                                    )?.toString()
                                }
                        },
                    )
                }
        }
        // Phase 7: notifications and the foreground service. The
        // controller turns task snapshots into notification events;
        // the service runs only while a download is downloading.
        applicationScope.launch {
            combine(
                downloadEngine.tasks,
                appPreferences.notificationPrefs,
            ) { tasks, prefs -> tasks to prefs }
                .collectLatest { (tasks, prefs) ->
                    val events = notificationController.update(
                        tasks,
                        prefs,
                        System.currentTimeMillis(),
                    )
                    for (event in events) {
                        when (event) {
                            is DownloadNotificationController.NotificationEvent.Progress ->
                                notifier.showProgress(event.task)
                            is DownloadNotificationController.NotificationEvent.Completed ->
                                notifier.showCompleted(event.task)
                            is DownloadNotificationController.NotificationEvent.Failed ->
                                notifier.showFailed(event.task)
                            is DownloadNotificationController.NotificationEvent.Dismiss ->
                                notifier.dismiss(event.taskId)
                        }
                    }
                    val downloading = tasks.any {
                        it.state == DownloadState.DOWNLOADING
                    }
                    if (downloading && !DownloadForegroundService.isRunning()) {
                        try {
                            DownloadForegroundService.start(
                                this@DroidDMApplication,
                            )
                        } catch (_: Exception) {
                            // Android 12+ forbids starting a foreground
                            // service from the background. The download
                            // keeps running in the app process, as it
                            // did before Phase 7; only the background
                            // protection is lost.
                        }
                    }
                }
        }
    }

    /** The transport of the currently active network, or NONE. */
    private fun currentTransport(): NetworkTransport {
        val network = connectivityManager.activeNetwork ?: return NetworkTransport.NONE
        val capabilities = connectivityManager.getNetworkCapabilities(network)
            ?: return NetworkTransport.NONE
        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ->
                NetworkTransport.WIFI
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                NetworkTransport.CELLULAR
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ->
                NetworkTransport.OTHER
            else -> NetworkTransport.NONE
        }
    }
}
