package com.mrpythonist.droiddm.core.download

/**
 * Whether a download may start on the current network.
 *
 * Pure logic, no Android classes: the caller supplies the current
 * transport, the engine supplies the user's Wi-Fi-only choice. A
 * missing transport (no network, or the system could not say) means
 * no download starts — starting a download with no network can only
 * fail immediately, so the queue waits instead.
 *
 * This is the gate, not the enforcement: the engine asks it before
 * starting a download, and the application re-asks it whenever the
 * network changes. A download already running is not stopped by it;
 * it finishes, and the next one waits for an allowed network.
 */
enum class NetworkTransport {
    WIFI,
    CELLULAR,
    OTHER,
    NONE,
}

object NetworkGate {

    /**
     * True when a download may start. Wi-Fi-only allows Wi-Fi and
     * nothing else; without it, any live transport (Wi-Fi, cellular,
     * or other) is allowed.
     */
    fun isAllowed(wifiOnly: Boolean, transport: NetworkTransport?): Boolean =
        when (transport) {
            null, NetworkTransport.NONE -> false
            NetworkTransport.WIFI -> true
            NetworkTransport.CELLULAR, NetworkTransport.OTHER -> !wifiOnly
        }
}
