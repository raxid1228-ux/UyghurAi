package com.example.version

import com.example.BuildConfig
import com.example.network.LocalNetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

enum class UpdateSource {
    LAN_PEER,
    REMOTE_MANIFEST
}

data class UpdateDownloadState(
    val isDownloading: Boolean = false,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val downloadedApkPath: String? = null,
    val publicApkUri: String? = null,
    val needsInstallPermission: Boolean = false,
    val errorMessage: String? = null
) {
    val isCompleted: Boolean
        get() = !isDownloading &&
            (!downloadedApkPath.isNullOrBlank() || !publicApkUri.isNullOrBlank()) &&
            progressPercent >= 100
}

data class UpdatePromptInfo(
    val source: UpdateSource,
    val currentVersionName: String,
    val currentVersionCode: Int,
    val latestVersionName: String,
    val latestVersionCode: Int,
    val forceUpdate: Boolean,
    val releaseNotes: String,
    val downloadUrl: String,
    val sha256: String,
    val sourceLabel: String,
    val directApkUrl: String = "",
    val packageSizeBytes: Long = 0L
) {
    val effectiveDownloadUrl: String
        get() = directApkUrl.ifBlank { downloadUrl }

    val isDirectApkLink: Boolean
        get() = effectiveDownloadUrl.lowercase().substringBefore('?').endsWith(".apk")
}

/**
 * Clean, zero-telemetry Version Control & In-App Update Manager.
 *
 * Supports two update propagation paths:
 * 1) 100% Offline P2P LAN propagation: detects newer Uchqur versions on nearby Wi-Fi/Hotspot peers.
 * 2) User-controlled Release Manifest (`version.json`): fetches a static HTTPS JSON manifest with
 *    zero tracking headers and strict Chinese-domain blocking, streams the verified `.apk` inside
 *    the app with 0%–100% live progress, and hands it off to Android's System Package Installer.
 */
object VersionControlManager {

    val OFFICIAL_MANIFEST_URL: String
        get() = BuildConfig.UPDATE_MANIFEST_URL

    private val blockedTlds = listOf(".cn")

    fun isNewerVersion(
        remoteCode: Int,
        remoteName: String,
        localCode: Int = BuildConfig.VERSION_CODE,
        localName: String = BuildConfig.VERSION_NAME
    ): Boolean {
        if (remoteCode > localCode) return true
        if (remoteCode < localCode) return false
        return compareSemVer(remoteName, localName) > 0
    }

    fun compareSemVer(a: String, b: String): Int {
        val partsA = a.removePrefix("v").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val partsB = b.removePrefix("v").split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(partsA.size, partsB.size)
        for (i in 0 until maxLen) {
            val va = partsA.getOrElse(i) { 0 }
            val vb = partsB.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    fun isAllowedManifestUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val parsed = runCatching { URL(trimmed) }.getOrNull() ?: return false
        if (parsed.protocol != "https") return false
        val host = parsed.host.lowercase()
        if (host.isBlank() || !host.contains('.')) return false
        return blockedTlds.none { host.endsWith(it) }
    }

    fun isAllowedDownloadUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val parsed = runCatching { URL(trimmed) }.getOrNull() ?: return false
        val host = parsed.host.lowercase()
        if (host.isBlank()) return false
        if (blockedTlds.any { host.endsWith(it) }) return false
        return when (parsed.protocol.lowercase()) {
            "https" -> host.contains('.')
            "http" -> LocalNetworkUtils.isPrivateLanHost(host)
            else -> false
        }
    }

    fun parseManifest(
        jsonText: String,
        localCode: Int = BuildConfig.VERSION_CODE,
        localName: String = BuildConfig.VERSION_NAME
    ): UpdatePromptInfo? {
        val obj = JSONObject(jsonText)
        val latestCode = obj.optInt("latestVersionCode", localCode)
        val latestName = obj.optString("latestVersionName", localName).ifBlank { localName }
        val minSupported = obj.optInt("minSupportedVersionCode", 1)
        val force = obj.optBoolean("forceUpdate", false) || localCode < minSupported
        val notes = obj.optString(
            "releaseNotesUg",
            "يېڭى ئىقتىدارلار ۋە بىخەتەرلىك ياخشىلاشلىرى قوشۇلدى."
        )
        val downloadUrl = obj.optString("downloadUrl", "").trim()
        val sha256 = obj.optString("sha256", "").trim()

        if (!isNewerVersion(latestCode, latestName, localCode, localName)) return null
        val directApk = if (downloadUrl.lowercase().substringBefore('?').endsWith(".apk")) {
            downloadUrl
        } else {
            ""
        }
        return UpdatePromptInfo(
            source = UpdateSource.REMOTE_MANIFEST,
            currentVersionName = localName,
            currentVersionCode = localCode,
            latestVersionName = latestName,
            latestVersionCode = latestCode,
            forceUpdate = force,
            releaseNotes = notes,
            downloadUrl = downloadUrl,
            sha256 = sha256,
            sourceLabel = "رەسمىي نەشىر مەنبەسى",
            directApkUrl = directApk
        )
    }

    fun fromLanPeer(
        peerDeviceName: String,
        peerIp: String,
        peerPort: Int,
        peerVersionCode: Int,
        peerVersionName: String,
        peerApkSha256: String = "",
        localCode: Int = BuildConfig.VERSION_CODE,
        localName: String = BuildConfig.VERSION_NAME
    ): UpdatePromptInfo? {
        if (!isNewerVersion(peerVersionCode, peerVersionName, localCode, localName)) return null
        val lanApkUrl = "http://$peerIp:$peerPort/download/uchqur.apk"
        return UpdatePromptInfo(
            source = UpdateSource.LAN_PEER,
            currentVersionName = localName,
            currentVersionCode = localCode,
            latestVersionName = peerVersionName,
            latestVersionCode = peerVersionCode,
            forceUpdate = false,
            releaseNotes = "يېقىن ئەتراپتىكى «$peerDeviceName» ئۈسكۈنىسىدە «ئۇچقۇر» نىڭ تېخىمۇ يېڭى نەشرى تېپىلدى. 0 ئېقىم بىلەن يەرلىك توردىن بىۋاسىتە يېڭىلىيالايسىز.",
            downloadUrl = lanApkUrl,
            sha256 = peerApkSha256,
            sourceLabel = "تورسىز يەرلىك تور ($peerDeviceName)",
            directApkUrl = lanApkUrl
        )
    }

    fun normalizeManifestUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val match = Regex("^https://github\\.com/([^/]+)/([^/]+)/blob/(.+)$").matchEntire(trimmed)
        return if (match != null) {
            val (owner, repo, rest) = match.destructured
            "https://raw.githubusercontent.com/$owner/$repo/$rest"
        } else {
            trimmed
        }
    }

    fun extractGitHubRepo(rawUrl: String): Pair<String, String>? {
        val trimmed = rawUrl.trim()
        val gh = Regex("^https://github\\.com/([^/]+)/([^/?#]+).*$").matchEntire(trimmed)
        if (gh != null) {
            return gh.groupValues[1] to gh.groupValues[2]
        }
        val raw = Regex("^https://raw\\.githubusercontent\\.com/([^/]+)/([^/?#]+).*$").matchEntire(trimmed)
        if (raw != null) {
            return raw.groupValues[1] to raw.groupValues[2]
        }
        return null
    }

    fun parseGitHubReleaseApkAsset(jsonText: String): Pair<String, Long>? {
        val obj = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
        val assets = obj.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val item = assets.optJSONObject(i) ?: continue
            val name = item.optString("name", "")
            val url = item.optString("browser_download_url", "").trim()
            if (name.lowercase().endsWith(".apk") && isAllowedManifestUrl(url)) {
                return url to item.optLong("size", 0L)
            }
        }
        return null
    }

    private fun resolveGitHubLatestApkAsset(owner: String, repo: String): Pair<String, Long>? {
        val apiUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        return runCatching {
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5_000
                readTimeout = 5_000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Uchqur-UpdateChecker")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
                parseGitHubReleaseApkAsset(body)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    suspend fun fetchRemoteManifest(
        manifestUrl: String = OFFICIAL_MANIFEST_URL
    ): Result<UpdatePromptInfo?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolvedUrl = normalizeManifestUrl(manifestUrl)
                require(isAllowedManifestUrl(resolvedUrl)) {
                    "پەقەت ئىشەنچلىك HTTPS نەشىر ئادرېسى (version.json) كىرگۈزۈڭ."
                }
                val conn = (URL(resolvedUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 6_000
                    readTimeout = 6_000
                    useCaches = false
                    // Zero telemetry: send no device ID or personal metadata
                    setRequestProperty("Accept", "application/json")
                }
                val parsedPrompt = try {
                    check(conn.responseCode in 200..299) {
                        "نەشىر ئۇچۇرىنى ئوقۇغىلى بولمىدى (${conn.responseCode})."
                    }
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
                    parseManifest(body)
                } finally {
                    conn.disconnect()
                }

                if (parsedPrompt != null && !parsedPrompt.isDirectApkLink) {
                    val repoPair = extractGitHubRepo(parsedPrompt.downloadUrl)
                        ?: extractGitHubRepo(resolvedUrl)
                    val resolvedAsset = repoPair?.let { (owner, repo) ->
                        resolveGitHubLatestApkAsset(owner, repo)
                    }
                    if (resolvedAsset != null) {
                        parsedPrompt.copy(
                            directApkUrl = resolvedAsset.first,
                            packageSizeBytes = resolvedAsset.second
                        )
                    } else {
                        parsedPrompt
                    }
                } else {
                    parsedPrompt
                }
            }
        }

    /**
     * Streams the update APK directly inside the app with real-time 0%–100% progress,
     * safe redirect handling (e.g. GitHub Releases -> objects.githubusercontent.com),
     * APK ZIP header verification, and optional SHA-256 verification.
     */
    suspend fun downloadUpdateApk(
        prompt: UpdatePromptInfo,
        updatesDir: File,
        onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            updatesDir.mkdirs()
            val targetUrl = if (prompt.isDirectApkLink) {
                prompt.effectiveDownloadUrl
            } else {
                val repoPair = extractGitHubRepo(prompt.downloadUrl)
                    ?: extractGitHubRepo(OFFICIAL_MANIFEST_URL)
                val resolved = repoPair?.let { (owner, repo) ->
                    resolveGitHubLatestApkAsset(owner, repo)?.first
                }
                resolved ?: prompt.effectiveDownloadUrl
            }

            require(isAllowedDownloadUrl(targetUrl)) {
                "چۈشۈرۈش ئادرېسى ئىناۋەتسىز ياكى بىخەتەر ئەمەس."
            }

            val conn = openFollowingSafeRedirects(targetUrl)
            val partFile = File(updatesDir, "uchqur-v${prompt.latestVersionName}.apk.part")
            val finalFile = File(updatesDir, "uchqur-v${prompt.latestVersionName}.apk")
            if (partFile.exists()) partFile.delete()

            try {
                check(conn.responseCode in 200..299) {
                    "يېڭىلاش ھۆججىتىنى چۈشۈرگىلى بولمىدى (${conn.responseCode})."
                }

                val reportedLength = conn.contentLengthLong.takeIf { it > 0L }
                    ?: prompt.packageSizeBytes.takeIf { it > 0L }
                    ?: -1L

                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(32 * 1024)
                var downloaded = 0L
                val startTimeMs = System.currentTimeMillis()
                var lastEmitMs = 0L
                var headerChecked = false

                onProgress(1, 0L, reportedLength.coerceAtLeast(0L), 0L)

                conn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break

                            if (!headerChecked) {
                                headerChecked = true
                                val isZipApk = read >= 4 &&
                                    buffer[0] == 0x50.toByte() &&
                                    buffer[1] == 0x4B.toByte() &&
                                    buffer[2] == 0x03.toByte() &&
                                    buffer[3] == 0x04.toByte()
                                check(isZipApk) {
                                    "چۈشۈرۈلگەن ھۆججەت ئىناۋەتلىك APK ئەمەس. Releases بۆلىكىدە APK بارلىقىنى تەكشۈرۈڭ."
                                }
                            }

                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 100L) {
                                lastEmitMs = now
                                val elapsedSec = ((now - startTimeMs).coerceAtLeast(1L)) / 1000.0
                                val speed = (downloaded / elapsedSec).toLong()
                                val pct = if (reportedLength > 0L) {
                                    ((downloaded * 100L) / reportedLength).toInt().coerceIn(1, 99)
                                } else {
                                    // Smooth progress indicator if server omitted Content-Length
                                    (10 + (downloaded / (256 * 1024)).toInt()).coerceIn(1, 95)
                                }
                                onProgress(pct, downloaded, reportedLength.coerceAtLeast(downloaded), speed)
                            }
                        }
                        output.flush()
                    }
                }

                check(downloaded > 0L && headerChecked) {
                    "يېڭىلاش ھۆججىتى قۇرۇق چىقتى."
                }

                val computedSha = digest.digest().joinToString("") { "%02x".format(it) }
                if (prompt.sha256.isNotBlank()) {
                    check(computedSha.equals(prompt.sha256.trim(), ignoreCase = true)) {
                        "APK بىخەتەرلىك تەكشۈرۈشى (SHA-256) ماس كەلمىدى."
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                val totalElapsedSec = ((System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)) / 1000.0
                val finalSpeed = (downloaded / totalElapsedSec).toLong()
                onProgress(100, downloaded, downloaded, finalSpeed)
                finalFile
            } catch (e: Throwable) {
                if (partFile.exists()) partFile.delete()
                throw e
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun openFollowingSafeRedirects(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            require(isAllowedDownloadUrl(currentUrl)) {
                "ئىشەنچسىز يۆتكىلىش ئادرېسى چەكلەندى."
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                setRequestProperty("User-Agent", "Uchqur-InAppUpdater")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                check(!location.isNullOrBlank()) { "يۆتكىلىش ئادرېسى تېپىلمىدى." }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        error("يۆتكىلىش قېتىم سانى بەك كۆپ بولۇپ كەتتى.")
    }
}
