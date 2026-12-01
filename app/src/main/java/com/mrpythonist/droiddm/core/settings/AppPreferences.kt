package com.mrpythonist.droiddm.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import com.mrpythonist.droiddm.core.overlay.OverlayPositioner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "droiddm")

/**
 * Local preferences, stored on the device with DataStore. Nothing leaves the
 * device. Phase 1 stores only the onboarding flag; Phase 2 adds the overlay
 * switch and the floating-button position; Phase 6 adds the download,
 * detection, and notification settings the Settings screen edits.
 */
class AppPreferences(private val context: Context) {

    /** True once the user has completed the onboarding flow. */
    val onboardingCompleted: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[Keys.ONBOARDING_COMPLETED] ?: false }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    /** True while the user wants the floating button shown. */
    val overlayEnabled: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[Keys.OVERLAY_ENABLED] ?: false }

    /**
     * Saved floating-button position as fractions of the usable travel
     * range (0 = safe edge, 1 = opposite safe edge). Fractions, not
     * pixels, so rotation and screen-size changes restore the same
     * relative spot. See [OverlayPositioner].
     */
    val overlayPosition: Flow<Pair<Float, Float>> = context.dataStore.data
        .map { preferences ->
            (preferences[Keys.OVERLAY_X_FRACTION]
                ?: OverlayPositioner.DEFAULT_X_FRACTION) to
                (preferences[Keys.OVERLAY_Y_FRACTION]
                    ?: OverlayPositioner.DEFAULT_Y_FRACTION)
        }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.OVERLAY_ENABLED] = enabled
        }
    }

    suspend fun setOverlayPosition(xFraction: Float, yFraction: Float) {
        context.dataStore.edit { preferences ->
            preferences[Keys.OVERLAY_X_FRACTION] = xFraction.coerceIn(0f, 1f)
            preferences[Keys.OVERLAY_Y_FRACTION] = yFraction.coerceIn(0f, 1f)
        }
    }

    /**
     * Simultaneous downloads, 1..4. Stored values are clamped on read,
     * so a corrupt or out-of-range value can never break the queue.
     * The application applies this to the engine whenever it changes.
     */
    val maxConcurrentDownloads: Flow<Int> = context.dataStore.data
        .map { preferences ->
            SettingsValidation.clampMaxConcurrent(
                preferences[Keys.MAX_CONCURRENT_DOWNLOADS]
                    ?: SettingsValidation.DEFAULT_CONCURRENT,
            )
        }

    suspend fun setMaxConcurrentDownloads(value: Int) {
        context.dataStore.edit { preferences ->
            preferences[Keys.MAX_CONCURRENT_DOWNLOADS] =
                SettingsValidation.clampMaxConcurrent(value)
        }
    }

    /** True when downloads may start only on Wi-Fi. */
    val wifiOnlyDownloads: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[Keys.WIFI_ONLY_DOWNLOADS] ?: false }

    suspend fun setWifiOnlyDownloads(wifiOnly: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.WIFI_ONLY_DOWNLOADS] = wifiOnly
        }
    }

    /**
     * Where completed files go. Only [DownloadLocation.APP_PRIVATE] is
     * effective in this version; the public Downloads folder arrives
     * in Phase 7, and the Settings screen says so instead of letting
     * the user pick a location that does nothing.
     */
    val downloadLocation: Flow<DownloadLocation> = context.dataStore.data
        .map { preferences ->
            SettingsValidation.parseLocation(preferences[Keys.DOWNLOAD_LOCATION])
        }

    suspend fun setDownloadLocation(location: DownloadLocation) {
        context.dataStore.edit { preferences ->
            preferences[Keys.DOWNLOAD_LOCATION] = location.name
        }
    }

    /**
     * Per-app detection: the package names detection listens to. Blank
     * means the default (every supported app). The application applies
     * this to [DetectionHub] whenever it changes, so turning an app off
     * here stops its sessions and its accessibility hints.
     */
    val detectionEnabledApps: Flow<Set<String>> = context.dataStore.data
        .map { preferences ->
            SettingsValidation.decodeEnabledApps(preferences[Keys.DETECTION_ENABLED_APPS])
        }

    suspend fun setDetectionAppEnabled(packageName: String, enabled: Boolean) {
        context.dataStore.edit { preferences ->
            val current = SettingsValidation.decodeEnabledApps(
                preferences[Keys.DETECTION_ENABLED_APPS],
            )
            val updated = if (enabled) {
                current + packageName
            } else {
                current - packageName
            }
            preferences[Keys.DETECTION_ENABLED_APPS] =
                SettingsValidation.encodeEnabledApps(updated)
        }
    }

    /**
     * Notification choices. The channels and the notifications
     * themselves arrive in Phase 7; these are stored now and applied
     * then, and the Settings screen says so.
     */
    val notifyDownloadComplete: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[Keys.NOTIFY_COMPLETE] ?: true }

    val notifyDownloadFailed: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[Keys.NOTIFY_FAILED] ?: true }

    val notifyDownloadProgress: Flow<Boolean> = context.dataStore.data
        .map { preferences -> preferences[Keys.NOTIFY_PROGRESS] ?: true }

    suspend fun setNotifyDownloadComplete(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIFY_COMPLETE] = enabled
        }
    }

    suspend fun setNotifyDownloadFailed(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIFY_FAILED] = enabled
        }
    }

    suspend fun setNotifyDownloadProgress(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[Keys.NOTIFY_PROGRESS] = enabled
        }
    }

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OVERLAY_X_FRACTION = floatPreferencesKey("overlay_x_fraction")
        val OVERLAY_Y_FRACTION = floatPreferencesKey("overlay_y_fraction")
        val MAX_CONCURRENT_DOWNLOADS = intPreferencesKey("max_concurrent_downloads")
        val WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val DOWNLOAD_LOCATION = stringPreferencesKey("download_location")
        val DETECTION_ENABLED_APPS = stringPreferencesKey("detection_enabled_apps")
        val NOTIFY_COMPLETE = booleanPreferencesKey("notify_download_complete")
        val NOTIFY_FAILED = booleanPreferencesKey("notify_download_failed")
        val NOTIFY_PROGRESS = booleanPreferencesKey("notify_download_progress")
    }
}
