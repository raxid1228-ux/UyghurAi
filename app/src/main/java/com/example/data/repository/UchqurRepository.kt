package com.example.data.repository

import android.content.Context
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DataPortabilityManager
import com.example.data.local.LocalCryptoVault
import com.example.data.local.LocalLogger
import com.example.data.local.TransferRecordEntity
import com.example.data.local.UchqurDao
import com.example.data.local.UserPreferencesStore
import com.example.data.local.UserSettings
import com.example.device.ChecksumUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

class UchqurRepository(
    private val context: Context,
    private val dao: UchqurDao,
    private val prefs: UserPreferencesStore,
    val logger: LocalLogger
) {
    val settingsFlow: Flow<UserSettings> = prefs.settingsFlow
    val transfersFlow: Flow<List<TransferRecordEntity>> = dao.observeTransfers()

    fun observeChat(roomName: String): Flow<List<ChatMessageEntity>> =
        dao.observeChatMessages(roomName)

    suspend fun recordTransfer(record: TransferRecordEntity): Long = dao.insertTransfer(record)

    suspend fun deleteTransfer(id: Long) = dao.deleteTransfer(id)

    suspend fun insertChatMessage(message: ChatMessageEntity): Long = dao.insertChatMessage(message)

    suspend fun updateDeviceName(name: String) = prefs.updateDeviceName(name)

    suspend fun updateGroupRoom(room: String) = prefs.updateGroupRoom(room)

    suspend fun setDarkMode(enabled: Boolean) = prefs.setDarkMode(enabled)

    suspend fun setShakeToConnect(enabled: Boolean) = prefs.setShakeToConnect(enabled)

    suspend fun updateManifestUrl(url: String) = prefs.updateManifestUrl(url)

    suspend fun setAutoCheckUpdates(enabled: Boolean) = prefs.setAutoCheckUpdates(enabled)

    suspend fun exportJson(deviceName: String, passphrase: String? = null): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val transfers = dao.getAllTransfersOnce()
            val messages = dao.getAllChatMessagesOnce()
            val rawJson = DataPortabilityManager.exportToJson(transfers, messages, deviceName)
            val payload = if (!passphrase.isNullOrBlank()) {
                LocalCryptoVault.encrypt(rawJson, passphrase)
            } else {
                rawJson
            }
            val sha = ChecksumUtil.sha256(payload.toByteArray(Charsets.UTF_8))
            logger.info("Export", "سانلىق مەلۇمات JSON شەكلىدە چىقىرىلدى (${transfers.size} يوللاش، ${messages.size} پاراڭ)")
            payload to sha
        }

    suspend fun exportMarkdown(deviceName: String): Pair<String, String> =
        withContext(Dispatchers.IO) {
            val transfers = dao.getAllTransfersOnce()
            val messages = dao.getAllChatMessagesOnce()
            val md = DataPortabilityManager.exportToMarkdown(transfers, messages, deviceName)
            val sha = ChecksumUtil.sha256(md.toByteArray(Charsets.UTF_8))
            logger.info("Export", "سانلىق مەلۇمات Markdown شەكلىدە چىقىرىلدى")
            md to sha
        }

    suspend fun importJson(rawContent: String, passphrase: String? = null): Pair<Int, Int> =
        withContext(Dispatchers.IO) {
            val plainJson = if (rawContent.startsWith("UCHQUR_ENC_V1:")) {
                require(!passphrase.isNullOrBlank()) {
                    "بۇ زاپاس ھۆججەت مەخپىيلەشتۈرۈلگەن، ئېچىش ئۈچۈن مەخپىي سۆز كىرگۈزۈڭ."
                }
                LocalCryptoVault.decrypt(rawContent, passphrase)
            } else {
                rawContent
            }
            val parsed = DataPortabilityManager.importFromJson(plainJson)
            parsed.transfers.forEach { dao.insertTransfer(it) }
            parsed.messages.forEach { dao.insertChatMessage(it) }
            logger.info("Import", "${parsed.transfers.size} يوللاش ۋە ${parsed.messages.size} پاراڭ ئەسلىگە كەلتۈرۈلدى")
            parsed.transfers.size to parsed.messages.size
        }

    suspend fun cleanWipeAllData() = withContext(Dispatchers.IO) {
        dao.clearAllTransfers()
        dao.clearAllChatMessages()
        prefs.clearAll()
        logger.clearLogs()
        File(context.filesDir, "received").deleteRecursively()
        File(context.filesDir, "exports").deleteRecursively()
        File(context.cacheDir, "apks").deleteRecursively()
    }
}
