package com.mrpythonist.droiddm.core.detection

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * The narrow, optional accessibility service. Off by default: the user
 * must enable it in Settings, and nothing in the app ever enables it
 * for them.
 *
 * What it does: on a window-state or window-content change in one of
 * the five supported apps, and only after [AccessibilityEventFilter]
 * passes the event, it records a *hint* in [DetectionHub] that
 * something may be playing there. A hint never changes playback state
 * and never starts a download; only a media session can prove playback.
 *
 * What it never does: it cannot retrieve window content
 * (`canRetrieveWindowContent` is false in the config, and this class
 * never calls `getRootInActiveWindow()`), it performs no gestures and
 * no clicks, it reads no text, passwords, or messages, and it observes
 * no package outside the supported list (enforced both by the config's
 * `packageNames` and by [AccessibilityEventFilter]).
 *
 * Why it exists at all: a few apps publish no usable media session, and
 * a window change is the only remaining signal that playback may have
 * started. Its value is small and its Play review risk is real; see
 * TECHNICAL_DECISIONS.md section 4. If Play rejects it, this service
 * is removed from the Play build and the MediaSession route stays.
 */
class DroidDMAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val packageName = event.packageName ?: return
        if (!AccessibilityEventFilter.shouldObserve(packageName, event.eventType)) return
        DetectionHub.reportAccessibilityHint(packageName.toString(), event.eventType)
    }

    override fun onInterrupt() {
        // No ongoing work to interrupt: the service only records hints.
    }
}
