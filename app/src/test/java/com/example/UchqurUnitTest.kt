package com.example

import com.example.data.local.ChatMessageEntity
import com.example.data.local.DataPortabilityManager
import com.example.data.local.LocalCryptoVault
import com.example.data.local.LocalLogger
import com.example.data.local.TransferRecordEntity
import com.example.device.ChecksumUtil
import com.example.network.LocalNetworkUtils
import com.example.qr.QrCodeGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UchqurUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `TC-U01 sha256 produces deterministic 64-char hex digest`() {
        val digest1 = ChecksumUtil.sha256("UyghurAI-Uchqur".toByteArray(Charsets.UTF_8))
        val digest2 = ChecksumUtil.sha256("UyghurAI-Uchqur".toByteArray(Charsets.UTF_8))
        val digest3 = ChecksumUtil.sha256("Different".toByteArray(Charsets.UTF_8))

        assertEquals(64, digest1.length)
        assertEquals(digest1, digest2)
        assertNotEquals(digest1, digest3)
        assertTrue(digest1.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `TC-U02 filename sanitization blocks path traversal and unsafe chars`() {
        val baseDir = tempFolder.newFolder("received")
        val safe1 = ChecksumUtil.sanitizeFilename("../../etc/passwd")
        val safe2 = ChecksumUtil.sanitizeFilename("..\\windows\\system.ini")
        val safe3 = ChecksumUtil.sanitizeFilename("....//secret\u0000.txt")

        assertFalse(safe1.contains(".."))
        assertFalse(safe1.contains('/'))
        assertFalse(safe2.contains('\\'))
        assertFalse(safe3.contains('\u0000'))

        val resolved = ChecksumUtil.resolveSafeChild(baseDir, "../../evil.apk")
        assertTrue(resolved.canonicalPath.startsWith(baseDir.canonicalPath + File.separator))
    }

    @Test
    fun `TC-U03 qr code generator produces valid ISO matrix with finder patterns`() {
        val url = "http://192.168.43.1:8787/download/uchqur.apk"
        val startNs = System.nanoTime()
        val matrix = QrCodeGenerator.encode(url)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000

        assertTrue("QR size should be valid ISO version >= 21", matrix.size >= 21 && (matrix.size - 17) % 4 == 0)
        assertEquals(matrix.size * matrix.size, matrix.modules.size)
        // Top-left finder pattern center (3,3) and border (0,0) must be dark
        assertTrue(matrix.get(0, 0))
        assertTrue(matrix.get(3, 3))
        assertFalse(matrix.get(1, 1))
        // Top-right and bottom-left finder centers must be dark
        assertTrue(matrix.get(matrix.size - 4, 3))
        assertTrue(matrix.get(3, matrix.size - 4))
        assertTrue("QR generation should be fast (<500ms), was ${elapsedMs}ms", elapsedMs < 500)
    }

    @Test
    fun `TC-U04 AES-256-GCM encrypts decrypts and rejects wrong passphrase`() {
        val secretPayload = """{"msg":"شەرقىي تۈركىستان — ئۇچقۇر","count":42}"""
        val encrypted = LocalCryptoVault.encrypt(secretPayload, "Kashgar2026!")

        assertTrue(encrypted.startsWith("UCHQUR_ENC_V1:"))
        assertFalse(encrypted.contains("Kashgar"))
        assertEquals(secretPayload, LocalCryptoVault.decrypt(encrypted, "Kashgar2026!"))

        var failed = false
        try {
            LocalCryptoVault.decrypt(encrypted, "WrongPass!")
        } catch (_: Exception) {
            failed = true
        }
        assertTrue("Decrypting with wrong passphrase must fail", failed)
    }

    @Test
    fun `TC-U05 JSON and Markdown export-import round trip preserves Uyghur records`() {
        val transfers = listOf(
            TransferRecordEntity(
                fileName = "ناخشا.mp3",
                fileSizeBytes = 4_250_000L,
                mimeType = "audio/mpeg",
                direction = "SENT",
                peerName = "ئۈرۈمچى-تېلېفون",
                sha256 = "abcdef1234567890",
                speedMbps = 28.5,
                status = "COMPLETED",
                localPath = "/tmp/song.mp3"
            )
        )
        val messages = listOf(
            ChatMessageEntity(
                roomName = "ئائىلە گۇرۇپپىسى",
                senderName = "ئەلى",
                senderIp = "192.168.43.5",
                content = "ئەسسالامۇئەلەيكۇم، رەسىملەرنى يوللىدىم!",
                isMine = true
            )
        )

        val json = DataPortabilityManager.exportToJson(transfers, messages, "ئۇچقۇر-تېست")
        val imported = DataPortabilityManager.importFromJson(json)
        assertEquals(1, imported.transfers.size)
        assertEquals("ناخشا.mp3", imported.transfers[0].fileName)
        assertEquals(1, imported.messages.size)
        assertEquals("ئەسسالامۇئەلەيكۇم، رەسىملەرنى يوللىدىم!", imported.messages[0].content)

        val md = DataPortabilityManager.exportToMarkdown(transfers, messages, "ئۇچقۇر-تېست")
        assertTrue(md.contains("UyghurAI"))
        assertTrue(md.contains("ناخشا.mp3"))
    }

    @Test
    fun `TC-U06 LocalLogger writes structured logs and redacts secrets and phone numbers`() {
        val dir = tempFolder.newFolder("app_files")
        val logger = LocalLogger(dir)
        logger.info("AuthTest", "user connected password=mySuperSecret123 phone=+905551234567")

        val lines = logger.readRecentLines(10)
        assertEquals(1, lines.size)
        assertFalse(lines[0].contains("mySuperSecret123"))
        assertFalse(lines[0].contains("905551234567"))
        assertTrue(lines[0].contains("[REDACTED]"))
    }

    @Test
    fun `TC-U07 LocalNetworkUtils allows private LAN only and blocks public IPs`() {
        assertTrue(LocalNetworkUtils.isPrivateLanHost("127.0.0.1"))
        assertTrue(LocalNetworkUtils.isPrivateLanHost("192.168.43.1"))
        assertTrue(LocalNetworkUtils.isPrivateLanHost("10.0.0.5"))
        assertTrue(LocalNetworkUtils.isPrivateLanHost("172.16.10.2"))
        assertFalse(LocalNetworkUtils.isPrivateLanHost("8.8.8.8"))
        assertFalse(LocalNetworkUtils.isPrivateLanHost("1.1.1.1"))
        assertFalse(LocalNetworkUtils.isPrivateLanHost("example.com"))
    }

    @Test
    fun `TC-U08 VersionControlManager detects newer manifest and LAN peer versions`() {
        assertTrue(com.example.version.VersionControlManager.isNewerVersion(2, "1.1.0", 1, "1.0.0"))
        assertTrue(com.example.version.VersionControlManager.isNewerVersion(1, "1.0.2", 1, "1.0.1"))
        assertFalse(com.example.version.VersionControlManager.isNewerVersion(1, "1.0.0", 1, "1.0.0"))

        val json = """
            {
              "latestVersionCode": 3,
              "latestVersionName": "1.2.0",
              "minSupportedVersionCode": 2,
              "forceUpdate": false,
              "releaseNotesUg": "يېڭى ئىقتىدارلار قوشۇلدى",
              "downloadUrl": "https://github.com/UyghurAI/uchqur/releases/latest",
              "sha256": "abc123"
            }
        """.trimIndent()
        val parsed = com.example.version.VersionControlManager.parseManifest(json, localCode = 1, localName = "1.0.0")
        assertTrue(parsed != null)
        assertEquals("1.2.0", parsed?.latestVersionName)
        assertTrue("Local code 1 < minSupported 2 must enforce forceUpdate", parsed?.forceUpdate == true)

        val lanPrompt = com.example.version.VersionControlManager.fromLanPeer(
            peerDeviceName = "قەشقەر-تېلېفون",
            peerIp = "192.168.43.1",
            peerPort = 8787,
            peerVersionCode = 2,
            peerVersionName = "1.1.0",
            localCode = 1,
            localName = "1.0.0"
        )
        assertTrue(lanPrompt != null)
        assertEquals("http://192.168.43.1:8787/download/uchqur.apk", lanPrompt?.downloadUrl)
    }

    @Test
    fun `TC-U09 VersionControlManager enforces HTTPS and blocks cn domains`() {
        assertTrue(com.example.version.VersionControlManager.isAllowedManifestUrl("https://raw.githubusercontent.com/raxid1228-ux/UyghurAi/main/version.json"))
        assertEquals(
            "https://raw.githubusercontent.com/raxid1228-ux/UyghurAi/main/version.json",
            com.example.version.VersionControlManager.normalizeManifestUrl("https://github.com/raxid1228-ux/UyghurAi/blob/main/version.json")
        )
        assertFalse(com.example.version.VersionControlManager.isAllowedManifestUrl("http://insecure.example.com/version.json"))
        assertFalse(com.example.version.VersionControlManager.isAllowedManifestUrl("https://mirror.example.cn/version.json"))
    }

    @Test
    fun `TC-U10 ReceivedFileStorage classifies files into Uchkur Apps Audio Video Images Documents Other`() {
        assertEquals(
            "Uchkur/Apps",
            com.example.device.ReceivedFileStorage.categorizeFile("Uchqur.apk").relativeFolderPath
        )
        assertEquals(
            "Uchkur/Audio",
            com.example.device.ReceivedFileStorage.categorizeFile("nahsha.mp3").relativeFolderPath
        )
        assertEquals(
            "Uchkur/Video",
            com.example.device.ReceivedFileStorage.categorizeFile("film.mp4").relativeFolderPath
        )
        assertEquals(
            "Uchkur/Images",
            com.example.device.ReceivedFileStorage.categorizeFile("resim.jpg").relativeFolderPath
        )
        assertEquals(
            "Uchkur/Documents",
            com.example.device.ReceivedFileStorage.categorizeFile("kitab.pdf").relativeFolderPath
        )
        assertEquals(
            "Uchkur/Other",
            com.example.device.ReceivedFileStorage.categorizeFile("archive.unknownbin").relativeFolderPath
        )
    }

    @Test
    fun `TC-U11 VersionControlManager resolves GitHub Releases direct APK asset URL and size`() {
        val repo = com.example.version.VersionControlManager.extractGitHubRepo(
            "https://github.com/raxid1228-ux/UyghurAi/releases/latest"
        )
        assertEquals("raxid1228-ux" to "UyghurAi", repo)

        val releaseJson = """
            {
              "tag_name": "v1.2.0",
              "assets": [
                {
                  "name": "notes.txt",
                  "size": 512,
                  "browser_download_url": "https://github.com/raxid1228-ux/UyghurAi/releases/download/v1.2.0/notes.txt"
                },
                {
                  "name": "Uchqur-v1.2.0.apk",
                  "size": 14680064,
                  "browser_download_url": "https://github.com/raxid1228-ux/UyghurAi/releases/download/v1.2.0/Uchqur-v1.2.0.apk"
                }
              ]
            }
        """.trimIndent()
        val asset = com.example.version.VersionControlManager.parseGitHubReleaseApkAsset(releaseJson)
        assertEquals(
            "https://github.com/raxid1228-ux/UyghurAi/releases/download/v1.2.0/Uchqur-v1.2.0.apk",
            asset?.first
        )
        assertEquals(14680064L, asset?.second)
    }

    @Test
    fun `TC-U12 VersionControlManager validates in-app download URLs safely`() {
        assertTrue(
            com.example.version.VersionControlManager.isAllowedDownloadUrl(
                "https://github.com/raxid1228-ux/UyghurAi/releases/latest/download/uchqur-latest.apk"
            )
        )
        assertTrue(
            com.example.version.VersionControlManager.isAllowedDownloadUrl(
                "http://192.168.43.1:8787/download/uchqur.apk"
            )
        )
        assertFalse(
            com.example.version.VersionControlManager.isAllowedDownloadUrl(
                "http://public.example.com/uchqur.apk"
            )
        )
        assertFalse(
            com.example.version.VersionControlManager.isAllowedDownloadUrl(
                "https://cdn.example.cn/uchqur.apk"
            )
        )
    }

    @Test
    fun `TC-U13 VoiceMessageCodec encodes parses and formats offline voice messages`() {
        val encoded = com.example.device.VoiceMessageCodec.encode(12, "/data/user/0/app/files/voice/clip.m4a")
        assertTrue(com.example.device.VoiceMessageCodec.isVoiceMessage(encoded))
        val parsed = com.example.device.VoiceMessageCodec.parse(encoded)
        assertTrue(parsed != null)
        assertEquals(12, parsed?.durationSec)
        assertEquals("/data/user/0/app/files/voice/clip.m4a", parsed?.filePath)

        assertFalse(com.example.device.VoiceMessageCodec.isVoiceMessage("ئەسسالامۇئەلەيكۇم"))
        assertEquals(null, com.example.device.VoiceMessageCodec.parse("ئەسسالامۇئەلەيكۇم"))
        assertEquals("0:07", com.example.device.VoiceMessageCodec.formatDuration(7))
        assertEquals("1:25", com.example.device.VoiceMessageCodec.formatDuration(85))
    }

    @Test
    fun `TC-U14 UchqurHttpServer serves install landing page, HEAD, and 206 Range for zero-data APK QR sharing`() {
        val recvDir = tempFolder.newFolder("http_recv")
        val logDir = tempFolder.newFolder("http_logs")
        val fakeApk = File(tempFolder.root, "Uchqur-test.apk").apply {
            writeBytes("PK\u0003\u0004UCHQUR_APK_PAYLOAD_1234567890".toByteArray(Charsets.UTF_8))
        }
        val sha = ChecksumUtil.sha256(fakeApk)
        val server = com.example.network.UchqurHttpServer(
            receiveDir = recvDir,
            logger = LocalLogger(logDir),
            deviceNameProvider = { "ئۇچقۇر-تېست" },
            groupNameProvider = { "گۇرۇپپا" },
            apkProvider = { fakeApk to sha },
            onFileReceived = {},
            onChatReceived = {}
        )
        val port = server.start(0)
        try {
            // 1. GET /install landing page
            val installConn = (java.net.URL("http://127.0.0.1:$port/install").openConnection() as java.net.HttpURLConnection)
            assertEquals(200, installConn.responseCode)
            val html = installConn.inputStream.bufferedReader(Charsets.UTF_8).readText()
            assertTrue(html.contains("/download/uchqur.apk"))
            installConn.disconnect()

            // 2. HEAD /download/uchqur.apk (used by Chrome/Mi Browser/DownloadManager)
            val headConn = (java.net.URL("http://127.0.0.1:$port/download/uchqur.apk").openConnection() as java.net.HttpURLConnection).apply {
                requestMethod = "HEAD"
            }
            assertEquals(200, headConn.responseCode)
            assertEquals(fakeApk.length().toString(), headConn.getHeaderField("Content-Length"))
            assertEquals("bytes", headConn.getHeaderField("Accept-Ranges"))
            headConn.disconnect()

            // 3. GET /download/uchqur.apk with Range header -> 206 Partial Content
            val rangeConn = (java.net.URL("http://127.0.0.1:$port/download/uchqur.apk").openConnection() as java.net.HttpURLConnection).apply {
                setRequestProperty("Range", "bytes=0-9")
            }
            assertEquals(206, rangeConn.responseCode)
            val slice = rangeConn.inputStream.readBytes()
            assertEquals(10, slice.size)
            assertEquals("PK\u0003\u0004UCHQUR", String(slice, Charsets.UTF_8))
            rangeConn.disconnect()
        } finally {
            server.stop()
        }
    }
}
