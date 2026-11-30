package com.mrpythonist.droiddm

import android.app.Application
import com.mrpythonist.droiddm.core.settings.AppPreferences

/**
 * Application entry point.
 *
 * Phase 1: holds the single [AppPreferences] instance. No services, no
 * background work and no network access happen here; those arrive with the
 * phases that own them.
 */
class DroidDMApplication : Application() {
    val appPreferences: AppPreferences by lazy { AppPreferences(this) }
}
