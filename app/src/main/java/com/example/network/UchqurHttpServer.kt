package com.example.network

import com.example.BuildConfig
import com.example.data.local.LocalLogger
import com.example.device.ChecksumUtil
import com.example.device.VoiceMessageCodec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

data class SharedFileItem(
    val id: String,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val sha256: String,
    val openStream: () -> InputStream?
)

data class IncomingUploadEvent(
    val file: File,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val speedMbps: Double,
    val peerName: String,
    val peerIp: String
)

data class IncomingChatEvent(
    val senderName: String,
    val senderIp: String,
    val content: String,
    val timestampMs: Long
)

/**
 * Lightweight, zero-dependency, pure-Kotlin offline LAN HTTP server.
 * Supports high-speed streaming file downloads/uploads, cross-platform browser portal,
 * group chat endpoints, and zero-data APK self-sharing.
 */
class UchqurHttpServer(
    private val receiveDir: File,
    private val logger: LocalLogger,
    private val deviceNameProvider: () -> String,
    private val groupNameProvider: () -> String,
    private val apkProvider: () -> Pair<File, String>?,
    private val onFileReceived: (IncomingUploadEvent) -> Unit,
    private val onChatReceived: (IncomingChatEvent) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private val sharedFiles = ConcurrentHashMap<String, SharedFileItem>()
    private val chatFeed = CopyOnWriteArrayList<IncomingChatEvent>()

    @Volatile
    var boundPort: Int = 0
        private set

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(preferredPort: Int = 8787): Int {
        if (isRunning && boundPort > 0) return boundPort
        receiveDir.mkdirs()
        val socket = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress("0.0.0.0", preferredPort))
            }
        } catch (_: Exception) {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress("0.0.0.0", 0))
            }
        }
        serverSocket = socket
        boundPort = socket.localPort
        isRunning = true
        logger.info("HttpServer", "يەرلىك مۇلازىمېتىر پورت $boundPort دا قوزغالدى")

        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch { handleClient(client) }
            }
        }
        return boundPort
    }

    fun stop() {
        isRunning = false
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        boundPort = 0
        logger.info("HttpServer", "يەرلىك مۇلازىمېتىر توختىتىلدى")
    }

    fun registerSharedFile(item: SharedFileItem) {
        sharedFiles[item.id] = item
    }

    fun clearSharedFiles() {
        sharedFiles.clear()
    }

    fun getSharedFiles(): List<SharedFileItem> = sharedFiles.values.toList()

    fun appendLocalChat(senderName: String, content: String, timestampMs: Long = System.currentTimeMillis()) {
        chatFeed.add(IncomingChatEvent(senderName, "local", content, timestampMs))
        if (chatFeed.size > 200) chatFeed.removeAt(0)
    }

    fun clearChatFeed() {
        chatFeed.clear()
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 120_000
            val input = BufferedInputStream(sock.getInputStream(), 64 * 1024)
            val output = BufferedOutputStream(sock.getOutputStream(), 64 * 1024)
            val peerIp = sock.inetAddress?.hostAddress ?: "127.0.0.1"

            val requestLine = readLineCrlf(input) ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawPath = parts[1].substringBefore('?')

            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLineCrlf(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] =
                        line.substring(colon + 1).trim()
                }
            }

            // Hardening: reject path traversal segments
            if (rawPath.contains("..") || rawPath.contains('\\') || rawPath.contains('\u0000')) {
                writeTextResponse(output, 400, "Bad Request", "text/plain; charset=utf-8", "يول بىخەتەر ئەمەس")
                return
            }

            val isGetOrHead = method == "GET" || method == "HEAD"

            when {
                isGetOrHead && (rawPath == "/" || rawPath == "/index.html") -> {
                    val apkInfo = apkProvider()
                    val apkSize = apkInfo?.first?.length()?.let { ChecksumUtil.formatBytes(it) } ?: "تەييار"
                    val apkHash = apkInfo?.second ?: ""
                    val html = EmbeddedWebPortal.renderHtml(
                        deviceName = deviceNameProvider(),
                        groupName = groupNameProvider(),
                        apkSizeLabel = apkSize,
                        apkSha256 = apkHash
                    )
                    writeTextResponse(output, 200, "OK", "text/html; charset=utf-8", html, headOnly = method == "HEAD")
                }

                isGetOrHead && rawPath == "/install" -> {
                    val apkInfo = apkProvider()
                    val apkSize = apkInfo?.first?.length()?.let { ChecksumUtil.formatBytes(it) } ?: "تەييار"
                    val apkHash = apkInfo?.second ?: ""
                    val html = EmbeddedWebPortal.renderApkInstallHtml(
                        deviceName = deviceNameProvider(),
                        versionName = BuildConfig.VERSION_NAME,
                        apkSizeLabel = apkSize,
                        apkSha256 = apkHash
                    )
                    writeTextResponse(output, 200, "OK", "text/html; charset=utf-8", html, headOnly = method == "HEAD")
                }

                method == "GET" && rawPath == "/api/info" -> {
                    val filesJson = JSONArray()
                    sharedFiles.values.forEach { f ->
                        filesJson.put(
                            JSONObject().apply {
                                put("id", f.id)
                                put("name", f.name)
                                put("sizeBytes", f.sizeBytes)
                                put("sizeLabel", ChecksumUtil.formatBytes(f.sizeBytes))
                                put("mimeType", f.mimeType)
                                put("sha256", f.sha256)
                            }
                        )
                    }
                    val apkInfo = apkProvider()
                    val payload = JSONObject().apply {
                        put("app", "Uchqur")
                        put("organization", "UyghurAI")
                        put("version", BuildConfig.VERSION_NAME)
                        put("versionCode", BuildConfig.VERSION_CODE)
                        put("deviceName", deviceNameProvider())
                        put("groupName", groupNameProvider())
                        put("port", boundPort)
                        put("apkAvailable", apkInfo != null)
                        put("apkSha256", apkInfo?.second ?: "")
                        put("files", filesJson)
                    }.toString()
                    writeTextResponse(output, 200, "OK", "application/json; charset=utf-8", payload)
                }

                isGetOrHead && rawPath.startsWith("/api/files/") -> {
                    val id = decodeUrl(rawPath.removePrefix("/api/files/"))
                    val item = sharedFiles[id]
                    if (item == null) {
                        writeTextResponse(output, 404, "Not Found", "text/plain; charset=utf-8", "ھۆججەت تېپىلمىدى")
                        return
                    }
                    if (method == "HEAD") {
                        writeFileHeadResponse(
                            output = output,
                            fileName = item.name,
                            mimeType = item.mimeType,
                            contentLength = item.sizeBytes,
                            sha256 = item.sha256
                        )
                        return
                    }
                    val stream = item.openStream()
                    if (stream == null) {
                        writeTextResponse(output, 404, "Not Found", "text/plain; charset=utf-8", "ھۆججەت ئوقۇش مەغلۇپ بولدى")
                        return
                    }
                    stream.use { src ->
                        streamFileResponse(
                            output = output,
                            fileName = item.name,
                            mimeType = item.mimeType,
                            contentLength = item.sizeBytes,
                            sha256 = item.sha256,
                            input = src
                        )
                    }
                }

                isGetOrHead && rawPath == "/download/uchqur.apk" -> {
                    val apkInfo = apkProvider()
                    if (apkInfo == null || !apkInfo.first.exists()) {
                        writeTextResponse(output, 503, "Service Unavailable", "text/plain; charset=utf-8", "APK تەييارلىنىۋاتىدۇ، بىر نەچچە سېكۇنتتىن كېيىن قايتا سىناڭ")
                        return
                    }
                    val (apkFile, sha) = apkInfo
                    val apkName = "Uchqur-v${BuildConfig.VERSION_NAME}.apk"
                    val totalSize = apkFile.length()
                    if (method == "HEAD") {
                        writeFileHeadResponse(
                            output = output,
                            fileName = apkName,
                            mimeType = "application/vnd.android.package-archive",
                            contentLength = totalSize,
                            sha256 = sha
                        )
                        return
                    }
                    streamLocalFileWithRange(
                        output = output,
                        file = apkFile,
                        fileName = apkName,
                        mimeType = "application/vnd.android.package-archive",
                        sha256 = sha,
                        rangeHeader = headers["range"]
                    )
                }

                method == "POST" && rawPath == "/api/upload" -> {
                    handleUpload(input, output, headers, peerIp)
                }

                method == "GET" && rawPath == "/api/chat" -> {
                    val arr = JSONArray()
                    chatFeed.forEach { msg ->
                        arr.put(
                            JSONObject().apply {
                                put("sender", msg.senderName)
                                put("senderIp", msg.senderIp)
                                put("content", msg.content)
                                put("timestampMs", msg.timestampMs)
                            }
                        )
                    }
                    writeTextResponse(output, 200, "OK", "application/json; charset=utf-8", arr.toString())
                }

                method == "POST" && rawPath == "/api/chat" -> {
                    val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 32 * 1024) ?: 0
                    val bodyBytes = readFixedBytes(input, contentLength)
                    val obj = runCatching { JSONObject(String(bodyBytes, Charsets.UTF_8)) }.getOrNull()
                    val sender = obj?.optString("sender", "ئۈسكۈنە")?.trim()?.take(40).orEmpty().ifBlank { "ئۈسكۈنە" }
                    val content = obj?.optString("content", "")?.trim()?.take(1000).orEmpty()
                    if (content.isNotBlank()) {
                        val event = IncomingChatEvent(sender, peerIp, content, System.currentTimeMillis())
                        chatFeed.add(event)
                        if (chatFeed.size > 200) chatFeed.removeAt(0)
                        onChatReceived(event)
                        writeTextResponse(output, 200, "OK", "application/json; charset=utf-8", """{"ok":true}""")
                    } else {
                        writeTextResponse(output, 400, "Bad Request", "application/json; charset=utf-8", """{"ok":false}""")
                    }
                }

                method == "POST" && rawPath == "/api/voice" -> {
                    handleVoiceUpload(input, output, headers, peerIp)
                }

                else -> {
                    writeTextResponse(output, 404, "Not Found", "text/plain; charset=utf-8", "بەت تېپىلمىدى")
                }
            }
        }
    }

    private fun handleUpload(
        input: InputStream,
        output: OutputStream,
        headers: Map<String, String>,
        peerIp: String
    ) {
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        if (contentLength <= 0L) {
            writeTextResponse(output, 400, "Bad Request", "application/json; charset=utf-8", """{"ok":false,"error":"empty"}""")
            return
        }
        val rawName = decodeUrl(headers["x-filename"] ?: "uchqur_${System.currentTimeMillis()}.bin")
        val peerName = decodeUrl(headers["x-peer-name"] ?: "يەرلىك ئۈسكۈنە").take(40)
        val safeName = ChecksumUtil.sanitizeFilename(rawName)
        var targetFile = ChecksumUtil.resolveSafeChild(receiveDir, safeName)
        if (targetFile.exists()) {
            val base = safeName.substringBeforeLast('.', safeName)
            val ext = safeName.substringAfterLast('.', "")
            val stamped = if (ext.isNotEmpty() && ext != safeName) {
                "${base}_${System.currentTimeMillis()}.$ext"
            } else {
                "${base}_${System.currentTimeMillis()}"
            }
            targetFile = ChecksumUtil.resolveSafeChild(receiveDir, stamped)
        }

        val startNs = System.nanoTime()
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var remaining = contentLength
        var written = 0L

        targetFile.outputStream().buffered(64 * 1024).use { fileOut ->
            while (remaining > 0L) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val read = input.read(buffer, 0, toRead)
                if (read == -1) break
                fileOut.write(buffer, 0, read)
                digest.update(buffer, 0, read)
                remaining -= read
                written += read
            }
        }

        val elapsedSec = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.001)
        val speedMbps = (written / (1024.0 * 1024.0)) / elapsedSec
        val sha256 = digest.digest().joinToString("") { "%02x".format(it) }

        onFileReceived(
            IncomingUploadEvent(
                file = targetFile,
                fileName = targetFile.name,
                sizeBytes = written,
                sha256 = sha256,
                speedMbps = speedMbps,
                peerName = peerName,
                peerIp = peerIp
            )
        )
        logger.info("HttpServer", "ھۆججەت قوبۇل قىلىندى: ${targetFile.name} (${ChecksumUtil.formatBytes(written)})")
        val resp = JSONObject().apply {
            put("ok", true)
            put("fileName", targetFile.name)
            put("sizeBytes", written)
            put("sha256", sha256)
        }.toString()
        writeTextResponse(output, 200, "OK", "application/json; charset=utf-8", resp)
    }

    private fun handleVoiceUpload(
        input: InputStream,
        output: OutputStream,
        headers: Map<String, String>,
        peerIp: String
    ) {
        val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
        val maxVoiceBytes = 10L * 1024L * 1024L
        if (contentLength <= 0L || contentLength > maxVoiceBytes) {
            writeTextResponse(output, 400, "Bad Request", "application/json; charset=utf-8", """{"ok":false,"error":"invalid_size"}""")
            return
        }
        val senderName = decodeUrl(headers["x-sender-name"] ?: "ئۈسكۈنە").trim().take(40).ifBlank { "ئۈسكۈنە" }
        val durationSec = headers["x-duration-sec"]?.toIntOrNull()?.coerceIn(1, 3600) ?: 1

        val voiceDir = File(receiveDir.parentFile ?: receiveDir, "voice").apply { mkdirs() }
        val safeName = "voice_${System.currentTimeMillis()}_${peerIp.hashCode().toUInt()}.m4a"
        val targetFile = ChecksumUtil.resolveSafeChild(voiceDir, safeName)

        val buffer = ByteArray(32 * 1024)
        var remaining = contentLength
        var written = 0L
        targetFile.outputStream().buffered(32 * 1024).use { fileOut ->
            while (remaining > 0L) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val read = input.read(buffer, 0, toRead)
                if (read == -1) break
                fileOut.write(buffer, 0, read)
                remaining -= read
                written += read
            }
        }

        if (written <= 0L) {
            runCatching { targetFile.delete() }
            writeTextResponse(output, 400, "Bad Request", "application/json; charset=utf-8", """{"ok":false}""")
            return
        }

        val encodedVoice = VoiceMessageCodec.encode(durationSec, targetFile.absolutePath)
        val event = IncomingChatEvent(senderName, peerIp, encodedVoice, System.currentTimeMillis())
        chatFeed.add(event)
        if (chatFeed.size > 200) chatFeed.removeAt(0)
        onChatReceived(event)
        logger.info("HttpServer", "ئاۋازلىق ئۇچۇر قوبۇل قىلىندى: $senderName (${durationSec}s)")
        writeTextResponse(output, 200, "OK", "application/json; charset=utf-8", """{"ok":true}""")
    }

    private fun writeFileHeadResponse(
        output: OutputStream,
        fileName: String,
        mimeType: String,
        contentLength: Long,
        sha256: String
    ) {
        val safeDownloadName = ChecksumUtil.sanitizeFilename(fileName)
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: $mimeType\r\n")
            if (contentLength >= 0) append("Content-Length: $contentLength\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("Content-Disposition: attachment; filename=\"$safeDownloadName\"\r\n")
            if (sha256.isNotBlank()) append("X-Uchqur-Sha256: $sha256\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        output.flush()
    }

    private fun streamLocalFileWithRange(
        output: OutputStream,
        file: File,
        fileName: String,
        mimeType: String,
        sha256: String,
        rangeHeader: String?
    ) {
        val total = file.length()
        val safeDownloadName = ChecksumUtil.sanitizeFilename(fileName)
        var start = 0L
        var end = (total - 1L).coerceAtLeast(0L)
        var isPartial = false

        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=", ignoreCase = true) && total > 0L) {
            val spec = rangeHeader.substringAfter("=", "").substringBefore(",").trim()
            val dash = spec.indexOf('-')
            if (dash >= 0) {
                val startStr = spec.substring(0, dash).trim()
                val endStr = spec.substring(dash + 1).trim()
                val parsedStart = startStr.toLongOrNull()
                val parsedEnd = endStr.toLongOrNull()
                if (parsedStart != null && parsedStart in 0 until total) {
                    start = parsedStart
                    end = (parsedEnd ?: (total - 1L)).coerceIn(start, total - 1L)
                    isPartial = true
                }
            }
        }

        val lengthToSend = if (total == 0L) 0L else (end - start + 1L)
        val header = buildString {
            if (isPartial) {
                append("HTTP/1.1 206 Partial Content\r\n")
                append("Content-Range: bytes $start-$end/$total\r\n")
            } else {
                append("HTTP/1.1 200 OK\r\n")
            }
            append("Content-Type: $mimeType\r\n")
            append("Content-Length: $lengthToSend\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("Content-Disposition: attachment; filename=\"$safeDownloadName\"\r\n")
            if (sha256.isNotBlank()) append("X-Uchqur-Sha256: $sha256\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))

        java.io.RandomAccessFile(file, "r").use { raf ->
            if (start > 0L) raf.seek(start)
            val buffer = ByteArray(64 * 1024)
            var remaining = lengthToSend
            while (remaining > 0L) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val read = raf.read(buffer, 0, toRead)
                if (read == -1) break
                output.write(buffer, 0, read)
                remaining -= read
            }
        }
        output.flush()
    }

    private fun streamFileResponse(
        output: OutputStream,
        fileName: String,
        mimeType: String,
        contentLength: Long,
        sha256: String,
        input: InputStream
    ) {
        val safeDownloadName = ChecksumUtil.sanitizeFilename(fileName)
        val header = buildString {
            append("HTTP/1.1 200 OK\r\n")
            append("Content-Type: $mimeType\r\n")
            if (contentLength >= 0) append("Content-Length: $contentLength\r\n")
            append("Accept-Ranges: bytes\r\n")
            append("Content-Disposition: attachment; filename=\"$safeDownloadName\"\r\n")
            if (sha256.isNotBlank()) append("X-Uchqur-Sha256: $sha256\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        val buffer = ByteArray(64 * 1024)
        var read = input.read(buffer)
        while (read != -1) {
            output.write(buffer, 0, read)
            read = input.read(buffer)
        }
        output.flush()
    }

    private fun writeTextResponse(
        output: OutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: String,
        headOnly: Boolean = false
    ) {
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bodyBytes.size}\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        if (!headOnly) {
            output.write(bodyBytes)
        }
        output.flush()
    }

    private fun readLineCrlf(input: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (baos.size() == 0) null else baos.toString("UTF-8")
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.UTF_8)
            }
            baos.write(b)
            prev = b
            if (baos.size() > 8192) break
        }
        return baos.toString("UTF-8")
    }

    private fun readFixedBytes(input: InputStream, length: Int): ByteArray {
        val out = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val r = input.read(out, offset, length - offset)
            if (r == -1) break
            offset += r
        }
        return out
    }

    private fun decodeUrl(raw: String): String =
        runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
}
