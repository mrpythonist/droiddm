package com.mrpythonist.droiddm.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Permission denial combinations (Phase 10). The earlier tests cover
 * the all-on and all-off ends; these pin down the middle: which
 * single denial blocks what, and that the missing list stays in
 * setup order. Denial here is data only — the revocation that
 * happens live in Settings (the service stopping when the overlay
 * permission is pulled) is Android framework behaviour and stays
 * device-only.
 */
class PermissionDenialTest {

    private fun state(
        overlay: Boolean = true,
        notifications: Boolean = true,
        listener: Boolean = true,
        accessibility: Boolean = false,
        storage: Boolean = true,
    ) = PermissionState(
        overlayGranted = overlay,
        notificationsGranted = notifications,
        notificationListenerEnabled = listener,
        accessibilityEnabled = accessibility,
        storageGranted = storage,
    )

    @Test
    fun `overlay denied blocks the button but detection still works`() {
        val denied = state(overlay = false)
        assertFalse(denied.canShowFloatingButton)
        assertTrue(denied.canDetectPlayback)
        assertFalse(denied.allGranted)
        assertEquals(listOf(PermissionState.MissingPermission.Overlay), denied.missing())
    }

    @Test
    fun `notification access denied blocks detection but not the button`() {
        val denied = state(listener = false)
        assertTrue(denied.canShowFloatingButton)
        assertFalse(denied.canDetectPlayback)
        assertFalse(denied.allGranted)
        assertEquals(
            listOf(PermissionState.MissingPermission.NotificationListener),
            denied.missing(),
        )
    }

    @Test
    fun `notifications denied still blocks allGranted`() {
        val denied = state(notifications = false)
        assertTrue(denied.canShowFloatingButton)
        assertTrue(denied.canDetectPlayback)
        assertFalse(denied.allGranted)
        assertEquals(
            listOf(PermissionState.MissingPermission.Notifications),
            denied.missing(),
        )
    }

    @Test
    fun `accessibility alone enables nothing`() {
        val onlyAccessibility = state(
            overlay = false,
            notifications = false,
            listener = false,
            accessibility = true,
        )
        assertFalse(onlyAccessibility.canShowFloatingButton)
        assertFalse(onlyAccessibility.canDetectPlayback)
        assertFalse(onlyAccessibility.allGranted)
        assertEquals(3, onlyAccessibility.missing().size)
    }

    @Test
    fun `storage denied on old android does not block the core set`() {
        val denied = state(storage = false)
        assertTrue(denied.allGranted)
        assertTrue(denied.missing().isEmpty())
    }

    @Test
    fun `missing list keeps setup order when several are denied`() {
        val denied = state(overlay = false, notifications = false, listener = false)
        assertEquals(
            listOf(
                PermissionState.MissingPermission.Overlay,
                PermissionState.MissingPermission.NotificationListener,
                PermissionState.MissingPermission.Notifications,
            ),
            denied.missing(),
        )
    }
}
