package com.mrpythonist.droiddm.core.system

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for [DownloadNotificationChannels.plan]. Channel
 * creation itself needs Android and is covered on device; the plan —
 * which channels exist and how loud they are — is decided here.
 */
class NotificationChannelPlanTest {

    @Test
    fun `plan creates exactly two channels`() {
        val specs = DownloadNotificationChannels.plan()
        assertEquals(
            listOf(
                DownloadNotificationChannels.CHANNEL_PROGRESS,
                DownloadNotificationChannels.CHANNEL_DOWNLOADS,
            ),
            specs.map { it.id },
        )
    }

    @Test
    fun `progress channel is low importance, downloads channel is default`() {
        val specs = DownloadNotificationChannels.plan().associateBy { it.id }
        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            specs.getValue(DownloadNotificationChannels.CHANNEL_PROGRESS).importance,
        )
        assertEquals(
            NotificationManager.IMPORTANCE_DEFAULT,
            specs.getValue(DownloadNotificationChannels.CHANNEL_DOWNLOADS).importance,
        )
    }

    @Test
    fun `channel ids are distinct and namespaced`() {
        val ids = DownloadNotificationChannels.plan().map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.all { it.startsWith("droiddm_") })
    }
}
