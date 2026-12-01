package com.mrpythonist.droiddm.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mrpythonist.droiddm.core.overlay.OverlayPositioner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "droiddm")

/**
 * Local preferences, stored on the device with DataStore. Nothing leaves the
 * device. Phase 1 stores only the onboarding flag; Phase 2 adds the overlay
 * switch and the floating-button position.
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

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OVERLAY_X_FRACTION = floatPreferencesKey("overlay_x_fraction")
        val OVERLAY_Y_FRACTION = floatPreferencesKey("overlay_y_fraction")
    }
}
