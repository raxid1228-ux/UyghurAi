package com.example.network

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

object LocalNetworkUtils {

    /**
     * Finds the best active private LAN/Hotspot IPv4 address (e.g., 192.168.43.1, 192.168.1.x, 10.x).
     * Prioritizes phone Hotspot interfaces (ap*, swlan*, softap*, wlan1/2, p2p*, bridge*) over wlan0
     * so QR sharing works reliably on Xiaomi/HyperOS, Samsung, and Pixel devices.
     * Falls back to 127.0.0.1 when no Wi-Fi/Hotspot interface is active.
     */
    fun getLocalIpv4Address(): String {
        return getAllLocalIpv4Addresses().firstOrNull() ?: "127.0.0.1"
    }

    /**
     * Returns all active private LAN/Hotspot IPv4 addresses sorted by transfer priority.
     */
    fun getAllLocalIpv4Addresses(): List<String> {
        val candidates = mutableListOf<Pair<Int, String>>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                // Skip cellular/VPN tunnel interfaces that are not reachable over local Wi-Fi/Hotspot
                if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") || name.startsWith("ppp")) {
                    continue
                }
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && isPrivateLanAddress(addr)) {
                        val ip = addr.hostAddress ?: continue
                        val priority = when {
                            name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") -> 1
                            name.startsWith("wlan1") || name.startsWith("wlan2") || name.startsWith("bridge") -> 2
                            name.startsWith("p2p") -> 3
                            ip.startsWith("192.168.43.") || ip.startsWith("192.168.49.") -> 2
                            name.startsWith("wlan") -> 4
                            name.startsWith("eth") -> 5
                            else -> 6
                        }
                        candidates.add(priority to ip)
                    }
                }
            }
        }
        return candidates.sortedBy { it.first }.map { it.second }.distinct()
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
