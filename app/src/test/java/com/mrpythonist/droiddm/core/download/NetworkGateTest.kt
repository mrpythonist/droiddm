package com.mrpythonist.droiddm.core.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Wi-Fi-only network gate (Phase 6). */
class NetworkGateTest {

    @Test
    fun `without wifi-only any live transport is allowed`() {
        assertTrue(NetworkGate.isAllowed(false, NetworkTransport.WIFI))
        assertTrue(NetworkGate.isAllowed(false, NetworkTransport.CELLULAR))
        assertTrue(NetworkGate.isAllowed(false, NetworkTransport.OTHER))
    }

    @Test
    fun `with wifi-only only wifi is allowed`() {
        assertTrue(NetworkGate.isAllowed(true, NetworkTransport.WIFI))
        assertFalse(NetworkGate.isAllowed(true, NetworkTransport.CELLULAR))
        assertFalse(NetworkGate.isAllowed(true, NetworkTransport.OTHER))
    }

    @Test
    fun `no network never allows a download`() {
        assertFalse(NetworkGate.isAllowed(false, NetworkTransport.NONE))
        assertFalse(NetworkGate.isAllowed(true, NetworkTransport.NONE))
        assertFalse(NetworkGate.isAllowed(false, null))
        assertFalse(NetworkGate.isAllowed(true, null))
    }
}
