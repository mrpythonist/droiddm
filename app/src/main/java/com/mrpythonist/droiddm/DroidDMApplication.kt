package com.mrpythonist.droiddm

import android.app.Application
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.settings.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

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
 */
class DroidDMApplication : Application() {
    val appPreferences: AppPreferences by lazy { AppPreferences(this) }

    private val applicationScope: CoroutineScope by lazy {
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }

    val downloadEngine: DownloadEngine by lazy {
        DownloadEngine(context = this, scope = applicationScope)
    }
}
