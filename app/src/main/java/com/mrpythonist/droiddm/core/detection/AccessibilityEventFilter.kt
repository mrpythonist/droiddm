package com.mrpythonist.droiddm.core.detection

import android.view.accessibility.AccessibilityEvent

/**
 * The gate every accessibility event passes through before anything is
 * recorded. Pure logic, unit-tested.
 *
 * Only two event types are ever observed, and only for packages on the
 * supported list. Everything else is dropped here, before any handling.
 * The service never reads window content (`canRetrieveWindowContent` is
 * false), so there is no content to filter: the filter is about which
 * events may even be noticed.
 *
 * A passing event is only a *hint* that something may be playing in a
 * supported app. It never changes playback state: only a media session
 * can prove playback. See TECHNICAL_DECISIONS.md section 4.
 */
object AccessibilityEventFilter {

    /** Event types the service may notice at all. */
    val ALLOWED_EVENT_TYPES: Set<Int> = setOf(
        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
    )

    /**
     * True when this event may be recorded as a hint: the package is on
     * the supported list and the type is one of [ALLOWED_EVENT_TYPES].
     * Null packages, unknown packages, and every other event type are
     * dropped.
     */
    fun shouldObserve(packageName: CharSequence?, eventType: Int): Boolean {
        if (packageName == null) return false
        if (eventType !in ALLOWED_EVENT_TYPES) return false
        return DetectionPolicy.isSupported(packageName.toString())
    }
}
