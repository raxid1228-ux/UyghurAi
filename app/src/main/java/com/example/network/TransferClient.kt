package com.example.network

import com.example.device.ChecksumUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class PeerInfoResponse(
    val deviceName: String,
    val groupName: String,
    val port: Int,
    val fileCount: Int,
    val versionCode: Int = 1,
    val versionName: String = "1.0.0",
    val apkSha256: String = ""
)

data class SendFileResult(
    val fileName: String,
    val bytesSent: Long,
    val sha256: String,
    val speedMbps: Double
)

/**
 * Pure Kotlin LAN-only HTTP transfer client.
 * Enforces LocalNetworkUtils.isPrivateLanHost() before every connection (Zero-Exfiltration).
 */
object TransferClient {

    suspend fun fetchPeerInfo(host: String, port: Int): Result<PeerInfoResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(LocalNetworkUtils.isPrivateLanHost(host)) {
                    "پەقەت يەرلىك تور ئادرېسىغا (LAN) ئۇلىنىشقا رۇخسەت قىلىنىدۇ"
                }
                val conn = (URL("http://$host:$port/api/info").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4_000
                    readTimeout = 4_000
                    requestMethod = "GET"
                }
                try {
                    check(conn.responseCode == 200) { "ئۈسكۈنە جاۋاب قايتۇرمىدى (${conn.responseCode})" }
                    val text = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
                    val obj = JSONObject(text)
                    PeerInfoResponse(
                        deviceName = obj.optString("deviceName", "ئۇچقۇر ئۈسكۈنىسى"),
                        groupName = obj.optString("groupName", "ئۇچقۇر گۇرۇپپىسى"),
                        port = obj.optInt("port", port),
                        fileCount = obj.optJSONArray("files")?.length() ?: 0,
                        versionCode = obj.optInt("versionCode", 1),
                        versionName = obj.optString("version", "1.0.0"),
                        apkSha256 = obj.optString("apkSha256", "")
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }

    suspend fun sendFileStream(
        host: String,
        port: Int,
        fileName: String,
        contentLength: Long,
        senderDeviceName: String,
        inputStream: InputStream,
        onProgress: (Float) -> Unit = {}
    ): Result<SendFileResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(LocalNetworkUtils.isPrivateLanHost(host)) {
                "بىخەتەرلىك چەكلىمىسى: پەقەت يەرلىك تور (LAN) ئادرېسىغا يوللاشقا بولىدۇ"
            }
            val safeName = ChecksumUtil.sanitizeFilename(fileName)
            val conn = (URL("http://$host:$port/api/upload").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 30_000
                requestMethod = "POST"
                doOutput = true
                setFixedLengthStreamingMode(contentLength)
                setRequestProperty("Content-Type", "application/octet-stream")
                setRequestProperty("X-Filename", URLEncoder.encode(safeName, "UTF-8"))
                setRequestProperty("X-Peer-Name", URLEncoder.encode(senderDeviceName, "UTF-8"))
            }
            val startNs = System.nanoTime()
            val digest = MessageDigest.getInstance("SHA-256")
            var totalSent = 0L
            try {
                conn.outputStream.buffered(64 * 1024).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var read = inputStream.read(buffer)
                    while (read != -1) {
                        out.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        totalSent += read
                        if (contentLength > 0) {
                            onProgress((totalSent.toFloat() / contentLength).coerceIn(0f, 1f))
                        }
                        read = inputStream.read(buffer)
                    }
                    out.flush()
                }
                check(conn.responseCode in 200..299) {
                    "ھۆججەت قوبۇل قىلىنمىدى (${conn.responseCode})"
                }
            } finally {
                conn.disconnect()
            }
            val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.001)
            val speedMbps = (totalSent / (1024.0 * 1024.0)) / elapsedSec
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            SendFileResult(safeName, totalSent, sha, speedMbps)
        }
    }

    suspend fun sendChatMessage(
        host: String,
        port: Int,
        senderName: String,
        content: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(LocalNetworkUtils.isPrivateLanHost(host)) {
                "پەقەت يەرلىك تور ئادرېسىغا ئۇچۇر يوللاشقا بولىدۇ"
            }
            val conn = (URL("http://$host:$port/api/chat").openConnection() as HttpURLConnection).apply {
                connectTimeout = 4_000
                readTimeout = 4_000
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
            try {
                val payload = JSONObject().apply {
                    put("sender", senderName)
                    put("content", content)
                }.toString().toByteArray(Charsets.UTF_8)
                conn.outputStream.use { it.write(payload) }
                check(conn.responseCode in 200..299) { "ئۇچۇر يوللانمىدى" }
            } finally {
                conn.disconnect()
            }
        }
    }

    suspend fun sendVoiceMessage(
        host: String,
        port: Int,
        senderName: String,
        durationSec: Int,
        audioFile: java.io.File
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(LocalNetworkUtils.isPrivateLanHost(host)) {
                "پەقەت يەرلىك تور ئادرېسىغا ئاۋازلىق ئۇچۇر يوللاشقا بولىدۇ"
            }
            require(audioFile.exists() && audioFile.length() > 0L) {
                "ئاۋازلىق ھۆججەت تېپىلمىدى"
            }
            val conn = (URL("http://$host:$port/api/voice").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 15_000
                requestMethod = "POST"
                doOutput = true
                setFixedLengthStreamingMode(audioFile.length())
                setRequestProperty("Content-Type", "audio/mp4")
                setRequestProperty("X-Sender-Name", URLEncoder.encode(senderName.take(40), "UTF-8"))
                setRequestProperty("X-Duration-Sec", durationSec.coerceIn(1, 3600).toString())
            }
            try {
                audioFile.inputStream().buffered(32 * 1024).use { src ->
                    conn.outputStream.buffered(32 * 1024).use { out ->
                        src.copyTo(out, 32 * 1024)
                        out.flush()
                    }
                }
                check(conn.responseCode in 200..299) { "ئاۋازلىق ئۇچۇر يوللانمىدى (${conn.responseCode})" }
            } finally {
                conn.disconnect()
            }
        }
    }
}
