package com.mrpythonist.droiddm.core.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Network-gate edge cases (Phase 10). The earlier gate tests cover
 * the Wi-Fi-only and no-network rules; these pin down the transports
 * the gate actually sees in the wild: OTHER (Ethernet, VPN, a
 * tethered link) and a null transport when the system cannot say.
 * A download already running is never stopped by the gate — that is
 * engine behaviour, covered by the engine tests — but nothing new
 * may start on a transport the gate refuses.
 */
class NetworkGateCasesTest {

    @Test
    fun `other transport is allowed unless wifi-only is on`() {
        assertTrue(NetworkGate.isAllowed(wifiOnly = false, transport = NetworkTransport.OTHER))
        assertFalse(NetworkGate.isAllowed(wifiOnly = true, transport = NetworkTransport.OTHER))
    }

    @Test
    fun `a null transport never allows a download`() {
        assertFalse(NetworkGate.isAllowed(wifiOnly = false, transport = null))
        assertFalse(NetworkGate.isAllowed(wifiOnly = true, transport = null))
    }

    @Test
    fun `wifi is allowed in both modes`() {
        assertTrue(NetworkGate.isAllowed(wifiOnly = false, transport = NetworkTransport.WIFI))
        assertTrue(NetworkGate.isAllowed(wifiOnly = true, transport = NetworkTransport.WIFI))
    }

    @Test
    fun `cellular follows the wifi-only choice`() {
        assertTrue(NetworkGate.isAllowed(wifiOnly = false, transport = NetworkTransport.CELLULAR))
        assertFalse(NetworkGate.isAllowed(wifiOnly = true, transport = NetworkTransport.CELLULAR))
    }

    @Test
    fun `no transport means no download even without wifi-only`() {
        assertFalse(NetworkGate.isAllowed(wifiOnly = false, transport = NetworkTransport.NONE))
    }
}
