package com.mrpythonist.droiddm.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [PermissionState]. The Android-dependent reads live
 * in PermissionManager and are covered by on-device checks, not here.
 */
class PermissionStateTest {

    @Test
    fun `all granted when every permission is on`() {
        val state = PermissionState(
            overlayGranted = true,
            notificationsGranted = true,
            notificationListenerEnabled = true,
        )
        assertTrue(state.allGranted)
        assertTrue(state.canShowFloatingButton)
        assertTrue(state.canDetectPlayback)
        assertTrue(state.missing().isEmpty())
    }

    @Test
    fun `nothing granted reports all three missing in setup order`() {
        val state = PermissionState(
            overlayGranted = false,
            notificationsGranted = false,
            notificationListenerEnabled = false,
        )
        assertFalse(state.allGranted)
        assertFalse(state.canShowFloatingButton)
        assertFalse(state.canDetectPlayback)
        assertEquals(
            listOf(
                PermissionState.MissingPermission.Overlay,
                PermissionState.MissingPermission.NotificationListener,
                PermissionState.MissingPermission.Notifications,
            ),
            state.missing(),
        )
    }

    @Test
    fun `overlay alone enables the floating button but not detection`() {
        val state = PermissionState(
            overlayGranted = true,
            notificationsGranted = false,
            notificationListenerEnabled = false,
        )
        assertTrue(state.canShowFloatingButton)
        assertFalse(state.canDetectPlayback)
        assertFalse(state.allGranted)
        assertEquals(
            listOf(
                PermissionState.MissingPermission.NotificationListener,
                PermissionState.MissingPermission.Notifications,
            ),
            state.missing(),
        )
    }

    @Test
    fun `notification listener alone enables detection but not the button`() {
        val state = PermissionState(
            overlayGranted = false,
            notificationsGranted = true,
            notificationListenerEnabled = true,
        )
        assertFalse(state.canShowFloatingButton)
        assertTrue(state.canDetectPlayback)
        assertEquals(
            listOf(PermissionState.MissingPermission.Overlay),
            state.missing(),
        )
    }

    @Test
    fun `storage is granted by default, for Android 10 and later`() {
        val state = PermissionState(
            overlayGranted = true,
            notificationsGranted = true,
            notificationListenerEnabled = true,
        )
        assertTrue(state.storageGranted)
    }

    @Test
    fun `storage does not affect the core permission set`() {
        val state = PermissionState(
            overlayGranted = true,
            notificationsGranted = true,
            notificationListenerEnabled = true,
            storageGranted = false,
        )
        assertTrue(state.allGranted)
        assertTrue(state.missing().isEmpty())
    }
}
