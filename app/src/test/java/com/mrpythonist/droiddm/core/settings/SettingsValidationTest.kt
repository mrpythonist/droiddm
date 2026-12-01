package com.mrpythonist.droiddm.core.settings

import com.mrpythonist.droiddm.core.detection.DetectionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the settings validation (Phase 6). */
class SettingsValidationTest {

    @Test
    fun `concurrency clamps to one through four`() {
        assertEquals(1, SettingsValidation.clampMaxConcurrent(0))
        assertEquals(1, SettingsValidation.clampMaxConcurrent(1))
        assertEquals(2, SettingsValidation.clampMaxConcurrent(2))
        assertEquals(4, SettingsValidation.clampMaxConcurrent(4))
        assertEquals(4, SettingsValidation.clampMaxConcurrent(99))
    }

    @Test
    fun `unknown location strings fall back to the app-private folder`() {
        assertEquals(DownloadLocation.APP_PRIVATE, SettingsValidation.parseLocation(null))
        assertEquals(DownloadLocation.APP_PRIVATE, SettingsValidation.parseLocation(""))
        assertEquals(DownloadLocation.APP_PRIVATE, SettingsValidation.parseLocation("SD_CARD"))
        assertEquals(
            DownloadLocation.PUBLIC_DOWNLOADS,
            SettingsValidation.parseLocation("PUBLIC_DOWNLOADS"),
        )
    }

    @Test
    fun `blank enabled-apps value means every supported app`() {
        assertEquals(
            DetectionPolicy.SUPPORTED_PACKAGES,
            SettingsValidation.decodeEnabledApps(null),
        )
        assertEquals(
            DetectionPolicy.SUPPORTED_PACKAGES,
            SettingsValidation.decodeEnabledApps(""),
        )
    }

    @Test
    fun `enabled-apps round trip through storage`() {
        val apps = setOf("com.google.android.youtube", "org.mozilla.firefox")
        val encoded = SettingsValidation.encodeEnabledApps(apps)
        assertEquals(apps, SettingsValidation.decodeEnabledApps(encoded))
    }

    @Test
    fun `unknown package names are dropped on decode`() {
        val decoded = SettingsValidation.decodeEnabledApps(
            "com.google.android.youtube,com.example.gone",
        )
        assertEquals(setOf("com.google.android.youtube"), decoded)
    }

    @Test
    fun `decoding only unknown names falls back to all supported apps`() {
        assertEquals(
            DetectionPolicy.SUPPORTED_PACKAGES,
            SettingsValidation.decodeEnabledApps("com.example.gone"),
        )
    }

    @Test
    fun `encoding is sorted so the stored value is stable`() {
        val encoded = SettingsValidation.encodeEnabledApps(
            setOf("org.mozilla.firefox", "com.google.android.youtube"),
        )
        assertTrue(encoded.startsWith("com.google.android.youtube,"))
    }
}
