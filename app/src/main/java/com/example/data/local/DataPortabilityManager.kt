package com.example.data.local

import com.example.device.ChecksumUtil
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ImportedBackup(
    val transfers: List<TransferRecordEntity>,
    val messages: List<ChatMessageEntity>
)

object DataPortabilityManager {

    fun exportToJson(
        transfers: List<TransferRecordEntity>,
        messages: List<ChatMessageEntity>,
        deviceName: String
    ): String {
        val root = JSONObject().apply {
            put("app", "ئۇچقۇر (Uchqur)")
            put("organization", "UyghurAI")
            put("schemaVersion", 1)
            put("exportedAt", System.currentTimeMillis())
            put("deviceName", deviceName)
        }
        val transferArr = JSONArray()
        transfers.forEach { t ->
            transferArr.put(
                JSONObject().apply {
                    put("fileName", t.fileName)
                    put("fileSizeBytes", t.fileSizeBytes)
                    put("mimeType", t.mimeType)
                    put("direction", t.direction)
                    put("peerName", t.peerName)
                    put("sha256", t.sha256)
                    put("speedMbps", t.speedMbps)
                    put("status", t.status)
                    put("localPath", t.localPath)
                    put("timestampMs", t.timestampMs)
                }
            )
        }
        val msgArr = JSONArray()
        messages.forEach { m ->
            msgArr.put(
                JSONObject().apply {
                    put("roomName", m.roomName)
                    put("senderName", m.senderName)
                    put("senderIp", m.senderIp)
                    put("content", m.content)
                    put("isMine", m.isMine)
                    put("attachedFileName", m.attachedFileName ?: "")
                    put("timestampMs", m.timestampMs)
                }
            )
        }
        root.put("transfers", transferArr)
        root.put("chatMessages", msgArr)
        return root.toString(2)
    }

    fun importFromJson(jsonText: String): ImportedBackup {
        val root = JSONObject(jsonText)
        val transfers = mutableListOf<TransferRecordEntity>()
        val tArr = root.optJSONArray("transfers") ?: JSONArray()
        for (i in 0 until tArr.length()) {
            val obj = tArr.getJSONObject(i)
            transfers.add(
                TransferRecordEntity(
                    fileName = ChecksumUtil.sanitizeFilename(obj.optString("fileName", "file.bin")),
                    fileSizeBytes = obj.optLong("fileSizeBytes", 0L).coerceAtLeast(0L),
                    mimeType = obj.optString("mimeType", "application/octet-stream"),
                    direction = obj.optString("direction", "RECEIVED"),
                    peerName = obj.optString("peerName", "ئۈسكۈنە"),
                    sha256 = obj.optString("sha256", ""),
                    speedMbps = obj.optDouble("speedMbps", 0.0),
                    status = obj.optString("status", "COMPLETED"),
                    localPath = obj.optString("localPath", ""),
                    timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                )
            )
        }
        val messages = mutableListOf<ChatMessageEntity>()
        val mArr = root.optJSONArray("chatMessages") ?: JSONArray()
        for (i in 0 until mArr.length()) {
            val obj = mArr.getJSONObject(i)
            val attached = obj.optString("attachedFileName", "").takeIf { it.isNotBlank() }
            messages.add(
                ChatMessageEntity(
                    roomName = obj.optString("roomName", "ئۇچقۇر گۇرۇپپىسى"),
                    senderName = obj.optString("senderName", "ئۈسكۈنە"),
                    senderIp = obj.optString("senderIp", "127.0.0.1"),
                    content = obj.optString("content", ""),
                    isMine = obj.optBoolean("isMine", false),
                    attachedFileName = attached,
                    timestampMs = obj.optLong("timestampMs", System.currentTimeMillis())
                )
            )
        }
        return ImportedBackup(transfers = transfers, messages = messages)
    }

    fun exportToMarkdown(
        transfers: List<TransferRecordEntity>,
        messages: List<ChatMessageEntity>,
        deviceName: String
    ): String {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return buildString {
            appendLine("# «ئۇچقۇر» (Uchqur) — يەرلىك سانلىق مەلۇمات زاپىسى")
            appendLine()
            appendLine("- **گۇرۇپپا:** UyghurAI")
            appendLine("- **ئۈسكۈنە:** $deviceName")
            appendLine("- **ۋاقىت:** ${df.format(Date())}")
            appendLine()
            appendLine("## ھۆججەت يوللاش تارىخى (${transfers.size})")
            appendLine()
            if (transfers.isEmpty()) {
                appendLine("_خاتىرە يوق._")
            } else {
                appendLine("| ھۆججەت | ھەجىمى | يۆنىلىش | ئۈسكۈنە | SHA-256 |")
                appendLine("|--------|--------|---------|---------|---------|")
                transfers.forEach { t ->
                    val dirLabel = if (t.direction == "SENT") "يوللاندى" else "قوبۇل قىلىندى"
                    val shortHash = t.sha256.take(12).ifBlank { "—" }
                    appendLine("| ${t.fileName} | ${ChecksumUtil.formatBytes(t.fileSizeBytes)} | $dirLabel | ${t.peerName} | `$shortHash` |")
                }
            }
            appendLine()
            appendLine("## تورسىز پاراڭ تارىخى (${messages.size})")
            appendLine()
            if (messages.isEmpty()) {
                appendLine("_پاراڭ يوق._")
            } else {
                messages.forEach { m ->
                    appendLine("- **[${df.format(Date(m.timestampMs))}] ${m.senderName}** (${m.roomName}): ${m.content}")
                }
            }
        }
    }
}
