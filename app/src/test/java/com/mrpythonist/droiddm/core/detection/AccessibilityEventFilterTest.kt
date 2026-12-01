package com.mrpythonist.droiddm.core.detection

import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [AccessibilityEventFilter]. Only the event-type
 * constants from the framework are referenced; no framework method is
 * called, so these run on the JVM.
 */
class AccessibilityEventFilterTest {

    @Test
    fun `window state change in a supported app passes`() {
        assertTrue(
            AccessibilityEventFilter.shouldObserve(
                "com.google.android.youtube",
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            ),
        )
    }

    @Test
    fun `window content change in a supported app passes`() {
        assertTrue(
            AccessibilityEventFilter.shouldObserve(
                "org.mozilla.firefox",
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            ),
        )
    }

    @Test
    fun `every supported package passes for window state changes`() {
        for (packageName in DetectionPolicy.SUPPORTED_PACKAGES) {
            assertTrue(
                "expected $packageName to pass",
                AccessibilityEventFilter.shouldObserve(
                    packageName,
                    AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
                ),
            )
        }
    }

    @Test
    fun `unsupported packages are dropped`() {
        assertFalse(
            AccessibilityEventFilter.shouldObserve(
                "com.spotify.music",
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            ),
        )
        assertFalse(
            AccessibilityEventFilter.shouldObserve(
                "com.android.systemui",
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            ),
        )
    }

    @Test
    fun `null package is dropped`() {
        assertFalse(
            AccessibilityEventFilter.shouldObserve(
                null,
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            ),
        )
    }

    @Test
    fun `irrelevant event types are dropped even for supported apps`() {
        assertFalse(
            AccessibilityEventFilter.shouldObserve(
                "com.google.android.youtube",
                AccessibilityEvent.TYPE_VIEW_CLICKED,
            ),
        )
        assertFalse(
            AccessibilityEventFilter.shouldObserve(
                "com.google.android.youtube",
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED,
            ),
        )
        assertFalse(
            AccessibilityEventFilter.shouldObserve(
                "com.google.android.youtube",
                AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED,
            ),
        )
    }

    @Test
    fun `password and text events never pass`() {
        // TYPE_VIEW_TEXT_SELECTION_CHANGED and TYPE_VIEW_SCROLLED carry
        // content the filter must never notice.
        assertFalse(
            AccessibilityEventFilter.shouldObserve(
                "com.instagram.android",
                AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED,
            ),
        )
        assertFalse(
            AccessibilityEventFilter.shouldObserve(
                "com.instagram.android",
                AccessibilityEvent.TYPE_VIEW_SCROLLED,
            ),
        )
    }
}
