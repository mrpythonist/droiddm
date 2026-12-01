package com.mrpythonist.droiddm.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionAuditTest {

    @Test
    fun `every entry has a permission, a grant, a user, and a justification`() {
        assertTrue(PermissionAudit.entries.isNotEmpty())
        for (entry in PermissionAudit.entries) {
            assertTrue(entry.permission.startsWith("android.permission."))
            assertTrue(entry.usedBy.isNotBlank())
            assertTrue(entry.why.isNotBlank())
        }
    }

    @Test
    fun `no permission is listed twice`() {
        val names = PermissionAudit.entries.map { it.permission }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun `the audit covers every permission the manifest declares`() {
        // Nine uses-permission entries in AndroidManifest.xml plus the
        // two system-bound service permissions. If the manifest gains
        // a permission, this count must grow with it.
        assertEquals(11, PermissionAudit.entries.size)
    }

    @Test
    fun `background entries exclude the rows the permissions screen already shows`() {
        val shown = PermissionAudit.backgroundEntries(36)
            .map { it.permission }
        assertTrue(!shown.contains("android.permission.POST_NOTIFICATIONS"))
        assertTrue(!shown.contains("android.permission.SYSTEM_ALERT_WINDOW"))
        assertTrue(!shown.contains("android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"))
        assertTrue(!shown.contains("android.permission.BIND_ACCESSIBILITY_SERVICE"))
        assertTrue(shown.contains("android.permission.INTERNET"))
        assertTrue(shown.contains("android.permission.RECEIVE_BOOT_COMPLETED"))
    }

    @Test
    fun `storage is a background entry only on android 8 and 9`() {
        val api28 = PermissionAudit.backgroundEntries(28).map { it.permission }
        val api36 = PermissionAudit.backgroundEntries(36).map { it.permission }
        assertTrue(api28.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
        assertTrue(!api36.contains("android.permission.WRITE_EXTERNAL_STORAGE"))
    }
}
