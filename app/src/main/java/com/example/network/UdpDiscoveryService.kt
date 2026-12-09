package com.example.network

import com.example.BuildConfig
import com.example.data.local.LocalLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap

data class DiscoveredPeer(
    val id: String,
    val deviceName: String,
    val groupName: String,
    val ipAddress: String,
    val httpPort: Int,
    val isShaking: Boolean = false,
    val role: String = "IDLE", // "IDLE", "SENDER", "RECEIVER"
    val versionCode: Int = BuildConfig.VERSION_CODE,
    val versionName: String = BuildConfig.VERSION_NAME,
    val lastSeenMs: Long = System.currentTimeMillis()
)

/**
 * Local LAN UDP Broadcast peer discovery (port 47892).
 * Enables instant group discovery, Send/Receive active radar search, P2P version propagation,
 * and Shake-to-Connect auto-pairing.
 */
class UdpDiscoveryService(
    private val logger: LocalLogger,
    private val deviceNameProvider: () -> String,
    private val groupNameProvider: () -> String,
    private val httpPortProvider: () -> Int,
    private val roleProvider: () -> String = { "IDLE" }
) {
    companion object {
        const val DISCOVERY_PORT = 47892
        private const val MAGIC = "UCHQUR_PEER_V1"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var listenSocket: DatagramSocket? = null
    private var listenJob: Job? = null
    private var beaconJob: Job? = null

    private val peerMap = ConcurrentHashMap<String, DiscoveredPeer>()
    private val _peers = MutableStateFlow<List<DiscoveredPeer>>(emptyList())
    val peers: StateFlow<List<DiscoveredPeer>> = _peers.asStateFlow()

    fun start() {
        if (listenJob != null) return
        listenJob = scope.launch {
            runCatching {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(DISCOVERY_PORT))
                }
                listenSocket = sock
                val buf = ByteArray(1024)
                while (isActive && !sock.isClosed) {
                    val packet = DatagramPacket(buf, buf.size)
                    runCatching { sock.receive(packet) }.onSuccess {
                        val ip = packet.address?.hostAddress ?: return@onSuccess
                        if (!LocalNetworkUtils.isPrivateLanHost(ip)) return@onSuccess
                        val localIp = LocalNetworkUtils.getLocalIpv4Address()
                        if (ip == localIp) return@onSuccess
                        val payload = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        parseBeacon(payload, ip)?.let { peer ->
                            peerMap[peer.ipAddress] = peer
                            publishPeers()
                        }
                    }
                }
            }.onFailure {
                logger.warn("UdpDiscovery", "UDP تېپىش پورتىغا باغلىنالمىدى: ${it.message}")
            }
        }

        beaconJob = scope.launch {
            while (isActive) {
                broadcastOnce(isShaking = false)
                pruneStalePeers()
                delay(4_000)
            }
        }
    }

    fun triggerShakeBurst() {
        scope.launch {
            repeat(3) {
                broadcastOnce(isShaking = true)
                delay(350)
            }
        }
    }

    fun broadcastSearchPulse() {
        scope.launch {
            broadcastOnce(isShaking = false)
        }
    }

    fun addManualPeer(
        ip: String,
        port: Int,
        name: String,
        group: String,
        versionCode: Int = BuildConfig.VERSION_CODE,
        versionName: String = BuildConfig.VERSION_NAME
    ) {
        if (!LocalNetworkUtils.isPrivateLanHost(ip)) return
        peerMap[ip] = DiscoveredPeer(
            id = "$ip:$port",
            deviceName = name.ifBlank { "ئۈسكۈنە ($ip)" },
            groupName = group.ifBlank { "ئۇچقۇر گۇرۇپپىسى" },
            ipAddress = ip,
            httpPort = port,
            isShaking = false,
            role = "IDLE",
            versionCode = versionCode,
            versionName = versionName,
            lastSeenMs = System.currentTimeMillis()
        )
        publishPeers()
    }

    fun stop() {
        listenJob?.cancel()
        beaconJob?.cancel()
        listenJob = null
        beaconJob = null
        runCatching { listenSocket?.close() }
        listenSocket = null
    }

    private fun broadcastOnce(isShaking: Boolean) {
        val port = httpPortProvider()
        if (port <= 0) return
        val msg = JSONObject().apply {
            put("magic", MAGIC)
            put("deviceName", deviceNameProvider())
            put("groupName", groupNameProvider())
            put("httpPort", port)
            put("shaking", isShaking)
            put("role", roleProvider())
            put("versionCode", BuildConfig.VERSION_CODE)
            put("versionName", BuildConfig.VERSION_NAME)
        }.toString().toByteArray(Charsets.UTF_8)

        runCatching {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                val packet = DatagramPacket(
                    msg,
                    msg.size,
                    InetAddress.getByName("255.255.255.255"),
                    DISCOVERY_PORT
                )
                sock.send(packet)
            }
        }
    }

    private fun parseBeacon(raw: String, ip: String): DiscoveredPeer? {
        val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (obj.optString("magic") != MAGIC) return null
        val port = obj.optInt("httpPort", 8787)
        if (port !in 1024..65535) return null
        return DiscoveredPeer(
            id = "$ip:$port",
            deviceName = obj.optString("deviceName", "ئۇچقۇر ئۈسكۈنىسى").take(40),
            groupName = obj.optString("groupName", "ئۇچقۇر گۇرۇپپىسى").take(40),
            ipAddress = ip,
            httpPort = port,
            isShaking = obj.optBoolean("shaking", false),
            role = obj.optString("role", "IDLE"),
            versionCode = obj.optInt("versionCode", 1),
            versionName = obj.optString("versionName", "1.0.0"),
            lastSeenMs = System.currentTimeMillis()
        )
    }

    private fun pruneStalePeers() {
        val cutoff = System.currentTimeMillis() - 25_000L
        var changed = false
        for ((key, peer) in peerMap) {
            if (peer.lastSeenMs < cutoff) {
                peerMap.remove(key)
                changed = true
            }
        }
        if (changed) publishPeers()
    }

    private fun publishPeers() {
        _peers.value = peerMap.values.sortedWith(
            compareByDescending<DiscoveredPeer> { it.isShaking }
                .thenByDescending { it.role != "IDLE" }
        )
    }
}
