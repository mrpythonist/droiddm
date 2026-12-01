package com.mrpythonist.droiddm.core.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mrpythonist.droiddm.core.download.DownloadEngine
import com.mrpythonist.droiddm.core.permissions.PermissionManager

/**
 * Device restart (Phase 7).
 *
 * When the device restarts, downloads that were running are
 * interrupted — but nothing is lost: the partial files and their
 * metadata sidecars survive in the app-private folder, and the
 * engine re-queues them as paused the next time the app process
 * starts (Phase 4 recovery). This receiver only tells the user that
 * happened, with one summary notification.
 *
 * It deliberately does NOT start the foreground service or resume
 * anything: starting a foreground service from the background is
 * restricted on Android 12+, and a download must never restart
 * itself without the user. Resuming is the user's tap in the app.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val interrupted =
            InterruptedDownloadFinder.find(DownloadEngine.downloadsDirFor(context))
        if (interrupted.isEmpty()) return
        if (!PermissionManager.isNotificationsGranted(context)) return
        DownloadNotifier(context).showBootPaused(interrupted.size)
    }
}
