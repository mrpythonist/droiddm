package com.mrpythonist.droiddm.core.detection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [DetectionPolicy]: the per-app table and the
 * honest download-availability answers.
 */
class DetectionPolicyTest {

    @Test
    fun `all five supported apps have a policy`() {
        assertEquals(5, DetectionPolicy.SUPPORTED.size)
        assertEquals(
            setOf(
                "com.google.android.youtube",
                "com.facebook.katana",
                "com.instagram.android",
                "com.android.chrome",
                "org.mozilla.firefox",
            ),
            DetectionPolicy.SUPPORTED_PACKAGES,
        )
    }

    @Test
    fun `policyFor returns the right app and null for unknown packages`() {
        assertEquals("YouTube", DetectionPolicy.policyFor("com.google.android.youtube")?.displayName)
        assertEquals("Firefox", DetectionPolicy.policyFor("org.mozilla.firefox")?.displayName)
        assertNull(DetectionPolicy.policyFor("com.example.player"))
        assertNull(DetectionPolicy.policyFor(null))
    }

    @Test
    fun `isSupported is true only for the five apps`() {
        assertTrue(DetectionPolicy.isSupported("com.instagram.android"))
        assertFalse(DetectionPolicy.isSupported("com.spotify.music"))
    }

    @Test
    fun `YouTube media is never exposed as downloadable`() {
        assertEquals(MediaAvailability.NOT_EXPOSED, DetectionPolicy.YOUTUBE.mediaAvailability)
        assertTrue(DetectionPolicy.YOUTUBE.protectedMedia)
    }

    @Test
    fun `browsers allow only direct files, never in-app media`() {
        assertEquals(MediaAvailability.DIRECT_FILES_ONLY, DetectionPolicy.CHROME.mediaAvailability)
        assertEquals(MediaAvailability.DIRECT_FILES_ONLY, DetectionPolicy.FIREFOX.mediaAvailability)
    }

    @Test
    fun `download availability is always unavailable in Phase 3`() {
        for (policy in DetectionPolicy.SUPPORTED) {
            val (available, reason) = DetectionPolicy.downloadAvailability(policy)
            assertFalse("expected unavailable for ${policy.displayName}", available)
            assertTrue("reason must say why for ${policy.displayName}", reason.isNotBlank())
        }
        val (available, _) = DetectionPolicy.downloadAvailability(null)
        assertFalse(available)
    }

    @Test
    fun `download availability for YouTube names the app and the shared-URL fallback`() {
        val (_, reason) = DetectionPolicy.downloadAvailability(DetectionPolicy.YOUTUBE)
        assertTrue(reason.contains("YouTube"))
        assertTrue(reason.contains("share"))
    }

    @Test
    fun `displayNameFor falls back to the last package segment`() {
        assertEquals("player", DetectionPolicy.displayNameFor("com.example.player"))
        assertEquals("YouTube", DetectionPolicy.displayNameFor("com.google.android.youtube"))
    }
}
