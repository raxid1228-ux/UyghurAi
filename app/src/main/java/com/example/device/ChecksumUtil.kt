package com.example.device

import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

object ChecksumUtil {

    private const val BUFFER_SIZE = 64 * 1024

    fun sha256(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return digest.digest(bytes).toHexString()
    }

    fun sha256(input: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        var read = input.read(buffer)
        while (read != -1) {
            digest.update(buffer, 0, read)
            read = input.read(buffer)
        }
        return digest.digest().toHexString()
    }

    fun sha256(file: File): String {
        if (!file.exists() || !file.isFile) return ""
        return file.inputStream().buffered(BUFFER_SIZE).use { sha256(it) }
    }

    fun sanitizeFilename(rawName: String, fallback: String = "uchqur_file.bin"): String {
        val stripped = rawName
            .replace('\\', '/')
            .substringAfterLast('/')
            .replace("\u0000", "")
            .replace("..", "_")
            .replace(Regex("[\\p{Cntrl}:*?\"<>|]"), "_")
            .trim()
            .trimStart('.')
        return if (stripped.isBlank()) fallback else stripped.take(180)
    }

    fun resolveSafeChild(baseDir: File, rawName: String): File {
        val safeName = sanitizeFilename(rawName)
        val candidate = File(baseDir, safeName)
        val baseCanonical = baseDir.canonicalFile
        val childCanonical = candidate.canonicalFile
        require(
            childCanonical.path.startsWith(baseCanonical.path + File.separator) ||
                childCanonical.path == baseCanonical.path
        ) {
            "بىخەتەر بولمىغان ھۆججەت يولى بايقالدى"
        }
        return childCanonical
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0) return "0 بايت"
        return when {
            bytes < 1024L -> "$bytes بايت"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L ->
                String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatSpeed(bytesPerSecond: Double): String {
        if (bytesPerSecond <= 0.0) return "0 MB/s"
        val mbps = bytesPerSecond / (1024.0 * 1024.0)
        return if (mbps >= 0.1) {
            String.format(Locale.US, "%.1f MB/s", mbps)
        } else {
            String.format(Locale.US, "%.0f KB/s", bytesPerSecond / 1024.0)
        }
    }

    private fun ByteArray.toHexString(): String =
        joinToString(separator = "") { "%02x".format(it) }
}
