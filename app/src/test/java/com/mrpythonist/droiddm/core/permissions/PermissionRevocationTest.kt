package com.mrpythonist.droiddm.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Permission revocation sequences (Phase 10).
 *
 * [PermissionDenialTest] covers denial combinations from a cold
 * start. Revocation is the live version: the user grants everything
 * in setup, then pulls one permission in Settings while the app is
 * running. The state is plain data, so revocation is a `copy()` —
 * but the transitions are the contract: pulling the overlay
 * permission must kill the button and nothing else, pulling
 * notification access must kill detection and nothing else, and the
 * missing list must reappear in setup order.
 *
 * What this cannot cover: the Android framework actually stopping
 * the overlay service when the permission is revoked, and the
 * Settings screens themselves. Those stay device-only.
 */
class PermissionRevocationTest {

    private val fullyGranted = PermissionState(
        overlayGranted = true,
        notificationsGranted = true,
        notificationListenerEnabled = true,
        accessibilityEnabled = false,
        storageGranted = true,
    )

    @Test
    fun `revoking the overlay permission kills only the button`() {
        val revoked = fullyGranted.copy(overlayGranted = false)
        assertFalse(revoked.canShowFloatingButton)
        // Detection keeps working: the service still sees playback,
        // it just has nowhere to show the button.
        assertTrue(revoked.canDetectPlayback)
        assertFalse(revoked.allGranted)
        assertEquals(
            listOf(PermissionState.MissingPermission.Overlay),
            revoked.missing(),
        )
    }

    @Test
    fun `revoking notification access kills only detection`() {
        val revoked = fullyGranted.copy(notificationListenerEnabled = false)
        assertTrue(revoked.canShowFloatingButton)
        assertFalse(revoked.canDetectPlayback)
        assertFalse(revoked.allGranted)
        assertEquals(
            listOf(PermissionState.MissingPermission.NotificationListener),
            revoked.missing(),
        )
    }

    @Test
    fun `revoking everything one by one in setup order`() {
        var state = fullyGranted
        assertTrue(state.allGranted)
        assertTrue(state.missing().isEmpty())

        state = state.copy(overlayGranted = false)
        assertEquals(
            listOf(PermissionState.MissingPermission.Overlay),
            state.missing(),
        )
        state = state.copy(notificationListenerEnabled = false)
        assertEquals(
            listOf(
                PermissionState.MissingPermission.Overlay,
                PermissionState.MissingPermission.NotificationListener,
            ),
            state.missing(),
        )
        state = state.copy(notificationsGranted = false)
        assertEquals(
            listOf(
                PermissionState.MissingPermission.Overlay,
                PermissionState.MissingPermission.NotificationListener,
                PermissionState.MissingPermission.Notifications,
            ),
            state.missing(),
        )
        assertFalse(state.canShowFloatingButton)
        assertFalse(state.canDetectPlayback)
        assertFalse(state.allGranted)
    }

    @Test
    fun `re-granting after revocation restores the state`() {
        val revoked = fullyGranted.copy(
            overlayGranted = false,
            notificationListenerEnabled = false,
        )
        assertFalse(revoked.allGranted)
        val restored = revoked.copy(
            overlayGranted = true,
            notificationListenerEnabled = true,
        )
        assertEquals(fullyGranted, restored)
        assertTrue(restored.allGranted)
        assertTrue(restored.missing().isEmpty())
    }

    @Test
    fun `revoking storage on old android changes nothing about capability`() {
        // WRITE_EXTERNAL_STORAGE is not part of allGranted: on
        // Android 8-9 it only limits where files can go, it never
        // stops the app working.
        val revoked = fullyGranted.copy(storageGranted = false)
        assertTrue(revoked.allGranted)
        assertTrue(revoked.missing().isEmpty())
        assertTrue(revoked.canShowFloatingButton)
        assertTrue(revoked.canDetectPlayback)
    }

    @Test
    fun `turning off the optional accessibility service changes nothing`() {
        val on = fullyGranted.copy(accessibilityEnabled = true)
        assertTrue(on.allGranted)
        val off = on.copy(accessibilityEnabled = false)
        assertEquals(fullyGranted, off)
        assertTrue(off.allGranted)
    }
}
