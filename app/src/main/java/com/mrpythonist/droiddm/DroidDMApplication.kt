package com.mrpythonist.droiddm

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.mrpythonist.droiddm.core.detection.DetectionHub
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.download.NetworkGate
import com.mrpythonist.droiddm.core.download.NetworkTransport
import com.mrpythonist.droiddm.core.settings.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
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
 */
class DroidDMApplication : Application() {
    val appPreferences: AppPreferences by lazy { AppPreferences(this) }

    private val applicationScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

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
