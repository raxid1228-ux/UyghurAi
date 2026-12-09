package com.example.network

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

object LocalNetworkUtils {

    /**
     * Finds the best active private LAN/Hotspot IPv4 address (e.g., 192.168.43.1, 192.168.1.x, 10.x).
     * Falls back to 127.0.0.1 when no Wi-Fi/Hotspot interface is active.
     */
    fun getLocalIpv4Address(): String {
        val candidates = mutableListOf<Pair<Int, String>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "127.0.0.1"
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && isPrivateLanAddress(addr)) {
                        val ip = addr.hostAddress ?: continue
                        val priority = when {
                            name.startsWith("ap") || name.startsWith("swlan") -> 1
                            name.startsWith("wlan") || name.startsWith("p2p") -> 2
                            name.startsWith("eth") -> 3
                            else -> 4
                        }
                        candidates.add(priority to ip)
                    }
                }
            }
        }
        return candidates.minByOrNull { it.first }?.second ?: "127.0.0.1"
    }

    /**
     * Enforces Zero-Exfiltration: only private RFC1918, link-local, or loopback IPv4 addresses are allowed.
     */
    fun isPrivateLanHost(host: String): Boolean {
        val trimmed = host.trim()
        if (trimmed == "localhost" || trimmed == "127.0.0.1") return true
        val parts = trimmed.split('.')
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        return when {
            octets[0] == 10 -> true
            octets[0] == 127 -> true
            octets[0] == 192 && octets[1] == 168 -> true
            octets[0] == 172 && octets[1] in 16..31 -> true
            octets[0] == 169 && octets[1] == 254 -> true
            else -> false
        }
    }

    private fun isPrivateLanAddress(addr: InetAddress): Boolean {
        val host = addr.hostAddress ?: return false
        return isPrivateLanHost(host)
    }

    fun buildWifiQrPayload(ssid: String, password: String): String {
        val escSsid = ssid.replace("\\", "\\\\").replace(";", "\\;").replace(":", "\\:")
        val escPass = password.replace("\\", "\\\\").replace(";", "\\;").replace(":", "\\:")
        return "WIFI:T:WPA;S:$escSsid;P:$escPass;;"
    }
}
