package com.mrpythonist.droiddm.core.system

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.mrpythonist.droiddm.MainActivity
import com.mrpythonist.droiddm.R
import com.mrpythonist.droiddm.core.download.DownloadTask
import com.mrpythonist.droiddm.core.permissions.PermissionManager

/**
 * Builds and posts the download notifications (Phase 7).
 *
 * One notification id per task, so a progress notification is replaced
 * in place by the completed or failed one, and dismissed by id. The
 * foreground-service notification is separate (id 2, shared by the
 * service) and always ongoing.
 *
 * Notifications are skipped silently when POST_NOTIFICATIONS is not
 * granted (Android 13+): the system would drop them anyway, and
 * posting must never crash. The foreground-service notification is
 * the exception — Android exempts it from the runtime permission,
 * because a foreground service must always show one.
 */
class DownloadNotifier(private val context: Context) {

    private val manager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        /** Foreground-service notification, shared by the service. */
        const val FOREGROUND_NOTIFICATION_ID = 2

        /** "Downloads paused after restart" notification. */
        const val BOOT_NOTIFICATION_ID = 3

        /**
         * Per-task notification id. Kept in a range far from the
         * overlay (1), foreground-service (2), and boot (3) ids, so a
         * task hash can never collide with one of them.
         */
        fun notificationIdFor(taskId: String): Int =
            0x1000000 + (taskId.hashCode() and 0xFFFFFF)
    }

    /** Live progress for one downloading task. */
    fun showProgress(task: DownloadTask) {
        if (!PermissionManager.isNotificationsGranted(context)) return
        manager.notify(notificationIdFor(task.id), buildProgress(task))
    }

    /** Replaces the progress notification with the finished one. */
    fun showCompleted(task: DownloadTask) {
        if (!PermissionManager.isNotificationsGranted(context)) return
        manager.notify(notificationIdFor(task.id), buildCompleted(task))
    }

    /** Replaces the progress notification with the failure one. */
    fun showFailed(task: DownloadTask) {
        if (!PermissionManager.isNotificationsGranted(context)) return
        manager.notify(notificationIdFor(task.id), buildFailed(task))
    }

    /** Removes one task's notification, whatever it currently shows. */
    fun dismiss(taskId: String) {
        manager.cancel(notificationIdFor(taskId))
    }

    /**
     * The foreground-service notification. It shows the active
     * download's progress when [showProgress] is on, and a minimal
     * "a download is running" message when the user turned live
     * progress off — Android requires *some* notification while a
     * foreground service runs, and the choice cannot remove it.
     */
    fun buildForegroundNotification(
        activeTask: DownloadTask?,
        showProgress: Boolean,
    ): Notification {
        val openPendingIntent = activityPendingIntent(0)
        val builder = NotificationCompat.Builder(
            context,
            DownloadNotificationChannels.CHANNEL_PROGRESS,
        )
            .setSmallIcon(R.drawable.ic_download_24)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (activeTask != null && showProgress) {
            val percent = activeTask.progress?.let { (it * 100).toInt() }
            builder
                .setContentTitle(activeTask.fileName)
                .setContentText(
                    if (percent != null) {
                        context.getString(R.string.download_notify_progress_text, percent)
                    } else {
                        context.getString(R.string.download_notify_progress_unknown)
                    },
                )
            if (percent != null) {
                builder.setProgress(100, percent, false)
            } else {
                builder.setProgress(0, 0, true)
            }
            builder.addAction(
                R.drawable.ic_download_24,
                context.getString(R.string.download_pause),
                DownloadActionReceiver.pauseIntent(context, activeTask.id),
            )
            builder.addAction(
                R.drawable.ic_download_24,
                context.getString(R.string.download_cancel),
                DownloadActionReceiver.cancelIntent(context, activeTask.id),
            )
        } else {
            builder
                .setContentTitle(context.getString(R.string.download_notify_running_title))
                .setContentText(context.getString(R.string.download_notify_running_text))
        }
        return builder.build()
    }

    /**
     * Posted by [BootReceiver] when a restart interrupted downloads.
     * One summary notification for all of them; the engine re-queues
     * them as paused the next time the app runs.
     */
    fun showBootPaused(count: Int) {
        if (!PermissionManager.isNotificationsGranted(context)) return
        val notification = NotificationCompat.Builder(
            context,
            DownloadNotificationChannels.CHANNEL_DOWNLOADS,
        )
            .setSmallIcon(R.drawable.ic_download_24)
            .setContentTitle(context.getString(R.string.download_notify_boot_title))
            .setContentText(
                context.getString(R.string.download_notify_boot_text, count),
            )
            .setContentIntent(activityPendingIntent(1))
            .setAutoCancel(true)
            .build()
        manager.notify(BOOT_NOTIFICATION_ID, notification)
    }

    private fun buildProgress(task: DownloadTask): Notification {
        val percent = task.progress?.let { (it * 100).toInt() }
        val builder = NotificationCompat.Builder(
            context,
            DownloadNotificationChannels.CHANNEL_PROGRESS,
        )
            .setSmallIcon(R.drawable.ic_download_24)
            .setContentTitle(task.fileName)
            .setContentText(
                if (percent != null) {
                    context.getString(R.string.download_notify_progress_text, percent)
                } else {
                    context.getString(R.string.download_notify_progress_unknown)
                },
            )
            .setContentIntent(activityPendingIntent(0))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (percent != null) {
            builder.setProgress(100, percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        builder.addAction(
            R.drawable.ic_download_24,
            context.getString(R.string.download_pause),
            DownloadActionReceiver.pauseIntent(context, task.id),
        )
        builder.addAction(
            R.drawable.ic_download_24,
            context.getString(R.string.download_cancel),
            DownloadActionReceiver.cancelIntent(context, task.id),
        )
        return builder.build()
    }

    private fun buildCompleted(task: DownloadTask): Notification =
        NotificationCompat.Builder(
            context,
            DownloadNotificationChannels.CHANNEL_DOWNLOADS,
        )
            .setSmallIcon(R.drawable.ic_download_24)
            .setContentTitle(context.getString(R.string.download_notify_complete_title))
            .setContentText(task.fileName)
            .setContentIntent(activityPendingIntent(0))
            .setAutoCancel(true)
            .build()

    private fun buildFailed(task: DownloadTask): Notification =
        NotificationCompat.Builder(
            context,
            DownloadNotificationChannels.CHANNEL_DOWNLOADS,
        )
            .setSmallIcon(R.drawable.ic_download_24)
            .setContentTitle(context.getString(R.string.download_notify_failed_title))
            .setContentText(task.fileName)
            .setContentIntent(activityPendingIntent(0))
            .setAutoCancel(true)
            .build()

    private fun activityPendingIntent(requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}
