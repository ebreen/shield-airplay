package io.github.jqssun.airplay.discovery

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

enum class LanTransport { ETHERNET, WIFI, OTHER, OFFLINE }

/** Local LAN status for on-screen TV diagnostics only (never written to logs). */
data class LanStatus(
    val transport: LanTransport = LanTransport.OFFLINE,
    val localIpv4: String? = null,
)

internal object LanNetworkInfo {
    fun current(context: Context): LanStatus {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val active = cm?.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        val transport = when {
            caps == null -> LanTransport.OFFLINE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> LanTransport.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> LanTransport.WIFI
            else -> LanTransport.OTHER
        }
        val ip = findLanIpv4(cm, active)
        return LanStatus(transport = transport, localIpv4 = ip)
    }

    private fun findLanIpv4(cm: ConnectivityManager?, active: android.net.Network?): String? {
        // Prefer LinkProperties of the active network so Tailscale/VPN addresses are avoided.
        val activeIp = runCatching {
            active?.let { cm?.getLinkProperties(it) }?.linkAddresses
                ?.map { it.address }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress && it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
        if (activeIp != null) return activeIp

        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()
                ?.filter { it.isUp && !it.isLoopback && (it.name.startsWith("eth") || it.name.startsWith("wlan")) }
                ?.flatMap { it.inetAddresses.toList() }
                ?.filterIsInstance<Inet4Address>()
                ?.firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress && it.isSiteLocalAddress }
                ?.hostAddress
        }.getOrNull()
    }
}
