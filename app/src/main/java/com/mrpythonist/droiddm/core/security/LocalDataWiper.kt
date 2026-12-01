package com.mrpythonist.droiddm.core.security

import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.settings.AppPreferences

/**
 * Deletes all local data (Phase 8).
 *
 * One action, in Settings under Privacy, with a confirmation dialog:
 * every download task and partial file, the whole download history,
 * and every stored preference — including onboarding, so the app
 * shows onboarding again on the next launch, exactly as if it had
 * just been installed.
 *
 * What is deliberately NOT deleted: files already published to the
 * public Downloads folder or to a folder the user picked. Those are
 * the user's files, outside the app, and deleting them would destroy
 * work the user asked to keep. The confirmation dialog says so.
 */
class LocalDataWiper(
    private val engine: DownloadEngine,
    private val preferences: AppPreferences,
) {

    /** Deletes everything the app stores on the device. */
    suspend fun wipeAll() {
        engine.deleteAllLocalData()
        preferences.clearAll()
    }
}
