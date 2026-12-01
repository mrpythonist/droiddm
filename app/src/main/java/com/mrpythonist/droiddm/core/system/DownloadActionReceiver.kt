package com.mrpythonist.droiddm.core.system

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mrpythonist.droiddm.DroidDMApplication

/**
 * Notification actions for downloads (Phase 7).
 *
 * The progress and foreground-service notifications offer Pause and
 * Cancel. Both arrive here as broadcasts; the receiver calls the
 * engine in the same process. Not exported: only this app's own
 * PendingIntents can send these actions.
 */
class DownloadActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_PAUSE = "com.mrpythonist.droiddm.download.ACTION_PAUSE"
        const val ACTION_CANCEL = "com.mrpythonist.droiddm.download.ACTION_CANCEL"
        const val EXTRA_TASK_ID = "task_id"

        fun pauseIntent(context: Context, taskId: String): PendingIntent =
            actionIntent(context, ACTION_PAUSE, taskId, requestCode = taskId.hashCode())

        fun cancelIntent(context: Context, taskId: String): PendingIntent =
            actionIntent(context, ACTION_CANCEL, taskId, requestCode = taskId.hashCode() xor 0x5F3759DF.toInt())

        private fun actionIntent(
            context: Context,
            action: String,
            taskId: String,
            requestCode: Int,
        ): PendingIntent {
            val intent = Intent(context, DownloadActionReceiver::class.java).apply {
                this.action = action
                putExtra(EXTRA_TASK_ID, taskId)
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
        val engine = (context.applicationContext as DroidDMApplication).downloadEngine
        when (intent.action) {
            ACTION_PAUSE -> engine.pause(taskId)
            ACTION_CANCEL -> engine.cancel(taskId)
        }
    }
}
