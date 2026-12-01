package com.mrpythonist.droiddm.core.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [PlatformCapabilities]. Each gate is checked
 * at the API level where the platform behaviour changes, so a future
 * Android release that moves a gate fails here first.
 */
class PlatformCapabilitiesTest {

    @Test
    fun `notification permission is runtime only from Android 13`() {
        assertFalse(PlatformCapabilities.requiresNotificationPermission(26))
        assertFalse(PlatformCapabilities.requiresNotificationPermission(32))
        assertTrue(PlatformCapabilities.requiresNotificationPermission(33))
        assertTrue(PlatformCapabilities.requiresNotificationPermission(36))
    }

    @Test
    fun `foreground service type is required from Android 10`() {
        assertFalse(PlatformCapabilities.foregroundServiceTypeRequired(26))
        assertFalse(PlatformCapabilities.foregroundServiceTypeRequired(28))
        assertTrue(PlatformCapabilities.foregroundServiceTypeRequired(29))
        assertTrue(PlatformCapabilities.foregroundServiceTypeRequired(36))
    }

    @Test
    fun `background foreground service start is restricted from Android 12`() {
        assertFalse(PlatformCapabilities.backgroundForegroundServiceStartRestricted(30))
        assertTrue(PlatformCapabilities.backgroundForegroundServiceStartRestricted(31))
        assertTrue(PlatformCapabilities.backgroundForegroundServiceStartRestricted(36))
    }

    @Test
    fun `MediaStore Downloads exists from Android 10`() {
        assertFalse(PlatformCapabilities.mediaStoreDownloadsAvailable(28))
        assertTrue(PlatformCapabilities.mediaStoreDownloadsAvailable(29))
        assertTrue(PlatformCapabilities.mediaStoreDownloadsAvailable(36))
    }

    @Test
    fun `legacy public Downloads is Android 8-9 only`() {
        assertTrue(PlatformCapabilities.legacyPublicDownloadsAvailable(26))
        assertTrue(PlatformCapabilities.legacyPublicDownloadsAvailable(28))
        assertFalse(PlatformCapabilities.legacyPublicDownloadsAvailable(29))
    }

    @Test
    fun `dataSync service type exists from Android 10`() {
        assertFalse(PlatformCapabilities.dataSyncServiceTypeAvailable(28))
        assertTrue(PlatformCapabilities.dataSyncServiceTypeAvailable(29))
    }
}
