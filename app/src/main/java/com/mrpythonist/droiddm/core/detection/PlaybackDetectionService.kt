package com.mrpythonist.droiddm.core.detection

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * The media-session gateway. The user enables notification access for
 * DroidDM in Settings; Android then binds this service, and only then
 * may [MediaSessionObserver] read other apps' media sessions (see
 * TECHNICAL_DECISIONS.md section 3).
 *
 * This service reads notification *sessions*, not notification *content*:
 * [onNotificationPosted] and [onNotificationRemoved] are deliberately
 * empty. No message text, no notification title, no sender is ever read.
 * Detection comes only from media sessions, event-driven, with no
 * polling and no foreground service kept alive just for detection.
 *
 * If notification access is revoked, Android unbinds this service and
 * the observer stops; the hub reports idle and Home says detection is
 * not set up. The app keeps working as a manual download manager.
 */
class PlaybackDetectionService : NotificationListenerService() {

    private lateinit var observer: MediaSessionObserver

    override fun onCreate() {
        super.onCreate()
        observer = MediaSessionObserver(this)
    }

    override fun onListenerConnected() {
        observer.start()
    }

    override fun onListenerDisconnected() {
        observer.stop()
    }

    override fun onDestroy() {
        if (::observer.isInitialized) observer.stop()
        super.onDestroy()
    }

    /**
     * Deliberately ignored. DroidDM never reads notification content;
     * media sessions are the only detection source.
     */
    override fun onNotificationPosted(sbn: StatusBarNotification?) = Unit

    /**
     * Deliberately ignored, same as [onNotificationPosted].
     */
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = Unit
}
