package com.example.data.local

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LocalLogger(baseDir: File) {

    private val logsDir = File(baseDir, "logs").apply { mkdirs() }
    private val logFile = File(logsDir, "uchqur.log")
    private val lock = Any()
    private val maxSizeBytes = 256 * 1024L

    private val sensitivePatterns = listOf(
        Regex("(?i)(password|passphrase|secret|token|apikey|api_key)\\s*[:=]\\s*\\S+"),
        Regex("\\+?\\d[\\d\\s-]{8,}\\d")
    )

    fun info(tag: String, message: String) = write("INFO", tag, message)

    fun warn(tag: String, message: String) = write("WARN", tag, message)

    fun error(tag: String, message: String, throwable: Throwable? = null) {
        val detail = throwable?.let { " (${it::class.java.simpleName}: ${it.message ?: ""})" } ?: ""
        write("ERROR", tag, "$message$detail")
    }

    fun sanitize(text: String): String {
        var result = text.replace("\n", " ").replace("\r", " ")
        for (pattern in sensitivePatterns) {
            result = result.replace(pattern, "[REDACTED]")
        }
        return result
    }

    private fun write(level: String, tag: String, message: String) {
        synchronized(lock) {
            runCatching {
                if (!logsDir.exists()) logsDir.mkdirs()
                if (logFile.exists() && logFile.length() > maxSizeBytes) {
                    val rotated = File(logsDir, "uchqur.prev.log")
                    if (rotated.exists()) rotated.delete()
                    logFile.renameTo(rotated)
                }
                val timestamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
                    .format(Date())
                val cleanMsg = sanitize(message).replace("\"", "\\\"")
                val cleanTag = sanitize(tag).replace("\"", "\\\"")
                val line = """{"ts":"$timestamp","level":"$level","tag":"$cleanTag","msg":"$cleanMsg"}"""
                logFile.appendText("$line\n", Charsets.UTF_8)
            }
        }
    }

    fun readRecentLines(limit: Int = 80): List<String> = synchronized(lock) {
        if (!logFile.exists()) return emptyList()
        runCatching {
            logFile.readLines(Charsets.UTF_8).takeLast(limit).reversed()
        }.getOrDefault(emptyList())
    }

    fun clearLogs() = synchronized(lock) {
        runCatching {
            logsDir.listFiles()?.forEach { it.delete() }
        }
    }

    fun getLogFile(): File = logFile
}
