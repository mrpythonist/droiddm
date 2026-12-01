package com.mrpythonist.droiddm.core.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.mrpythonist.droiddm.R

/**
 * The user's notification choices, as plain data (Phase 6 stores them
 * in [com.mrpythonist.droiddm.core.settings.AppPreferences]; Phase 7
 * applies them here).
 *
 * The choices gate whether a notification is *posted*, not whether
 * its channel exists: deleting a channel the user may have customised
 * in system Settings would be rude, and the foreground service needs
 * the progress channel to exist whenever a download runs, even when
 * the user turned live progress off (then it shows a minimal
 * notification instead of progress, as Android requires *some*
 * notification while a foreground service runs).
 */
data class NotificationPrefs(
    val progress: Boolean,
    val complete: Boolean,
    val failed: Boolean,
)

/**
 * The two download notification channels (Phase 7).
 *
 * - [CHANNEL_PROGRESS]: live progress while a download runs, and the
 *   foreground-service notification. Low importance: no sound, no
 *   heads-up, it just sits in the shade.
 * - [CHANNEL_DOWNLOADS]: finished downloads, failures, and the
 *   "downloads paused after restart" message. Default importance.
 *
 * The overlay service keeps its own channel (`droiddm_overlay`,
 * Phase 2); these two are only for downloads.
 */
object DownloadNotificationChannels {

    const val CHANNEL_PROGRESS = "droiddm_download_progress"
    const val CHANNEL_DOWNLOADS = "droiddm_downloads"

    /** One channel, as data: [plan] is pure and unit-tested. */
    data class ChannelSpec(
        val id: String,
        val nameRes: Int,
        val descriptionRes: Int,
        val importance: Int,
    )

    /** The channels this app creates, with their importance. */
    fun plan(): List<ChannelSpec> = listOf(
        ChannelSpec(
            id = CHANNEL_PROGRESS,
            nameRes = R.string.download_channel_progress,
            descriptionRes = R.string.download_channel_progress_desc,
            importance = NotificationManager.IMPORTANCE_LOW,
        ),
        ChannelSpec(
            id = CHANNEL_DOWNLOADS,
            nameRes = R.string.download_channel_downloads,
            descriptionRes = R.string.download_channel_downloads_desc,
            importance = NotificationManager.IMPORTANCE_DEFAULT,
        ),
    )

    /**
     * Creates both channels. Creating an existing channel is a no-op,
     * so this is safe to call whenever the preferences change.
     */
    fun ensureChannels(context: Context) {
        val manager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        for (spec in plan()) {
            val channel = NotificationChannel(
                spec.id,
                context.getString(spec.nameRes),
                spec.importance,
            ).apply {
                description = context.getString(spec.descriptionRes)
            }
            manager.createNotificationChannel(channel)
        }
    }
}
