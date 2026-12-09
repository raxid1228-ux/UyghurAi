package com.example

import com.example.data.local.LocalLogger
import com.example.device.ChecksumUtil
import com.example.network.IncomingChatEvent
import com.example.network.IncomingUploadEvent
import com.example.network.SharedFileItem
import com.example.network.TransferClient
import com.example.network.UchqurHttpServer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UchqurIntegrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: UchqurHttpServer
    private lateinit var receiveDir: File
    private lateinit var fakeApk: File
    private lateinit var fakeApkSha: String
    private val receivedUploads = CopyOnWriteArrayList<IncomingUploadEvent>()
    private val receivedChats = CopyOnWriteArrayList<IncomingChatEvent>()
    private var port: Int = 0

    @Before
    fun setUp() {
        receiveDir = tempFolder.newFolder("received")
        val logDir = tempFolder.newFolder("logs_root")
        fakeApk = File(tempFolder.newFolder("apk_src"), "uchqur-test.apk").apply {
            writeBytes(ByteArray(32 * 1024) { (it % 251).toByte() })
        }
        fakeApkSha = ChecksumUtil.sha256(fakeApk)

        server = UchqurHttpServer(
            receiveDir = receiveDir,
            logger = LocalLogger(logDir),
            deviceNameProvider = { "ئۇچقۇر-<script>alert(1)</script>" },
            groupNameProvider = { "قەشقەر گۇرۇپپىسى" },
            apkProvider = { fakeApk to fakeApkSha },
            onFileReceived = { receivedUploads.add(it) },
            onChatReceived = { receivedChats.add(it) }
        )
        port = server.start(preferredPort = 0)
    }

    @After
    fun tearDown() {
        server.stop()
    }

    @Test
    fun `TC-I01 embedded web portal renders Uyghur RTL HTML with XSS escaping and zero CDNs`() {
        val conn = URL("http://127.0.0.1:$port/").openConnection() as HttpURLConnection
        assertEquals(200, conn.responseCode)
        val html = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
        conn.disconnect()

        assertTrue(html.contains("""dir="rtl""""))
        assertTrue(html.contains("UyghurAI"))
        assertFalse("Raw XSS tag must never appear unescaped", html.contains("<script>alert(1)</script>"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))
        assertFalse("Portal must not depend on external CDNs", html.contains("https://"))
    }

    @Test
    fun `TC-I02 and TC-P01 streaming upload verifies SHA-256 and high LAN speed`() = runBlocking {
        val payload = ByteArray(1024 * 1024) { ((it * 31) % 256).toByte() } // 1 MB
        val expectedSha = ChecksumUtil.sha256(payload)

        val result = TransferClient.sendFileStream(
            host = "127.0.0.1",
            port = port,
            fileName = "تېست_فىلىم.mp4",
            contentLength = payload.size.toLong(),
            senderDeviceName = "ئۈسكۈنە-A",
            inputStream = ByteArrayInputStream(payload)
        )

        assertTrue("Upload should succeed: ${result.exceptionOrNull()}", result.isSuccess)
        val sent = result.getOrThrow()
        assertEquals(expectedSha, sent.sha256)
        assertEquals(payload.size.toLong(), sent.bytesSent)
        assertTrue("LAN loopback speed should exceed 2 MB/s", sent.speedMbps > 2.0)

        assertEquals(1, receivedUploads.size)
        val savedEvent = receivedUploads[0]
        assertEquals(expectedSha, savedEvent.sha256)
        assertEquals(expectedSha, ChecksumUtil.sha256(savedEvent.file))
    }

    @Test
    fun `TC-I03 shared file download and zero-data APK self-share return valid streams and hashes`() {
        val fileBytes = "ئۇچقۇر ھۆججەت مەزمۇنى — UyghurAI".toByteArray(Charsets.UTF_8)
        val fileSha = ChecksumUtil.sha256(fileBytes)
        server.registerSharedFile(
            SharedFileItem(
                id = "doc1",
                name = "خەت.txt",
                sizeBytes = fileBytes.size.toLong(),
                mimeType = "text/plain",
                sha256 = fileSha,
                openStream = { ByteArrayInputStream(fileBytes) }
            )
        )

        // Download shared file
        val fileConn = URL("http://127.0.0.1:$port/api/files/doc1").openConnection() as HttpURLConnection
        assertEquals(200, fileConn.responseCode)
        assertEquals(fileSha, fileConn.getHeaderField("X-Uchqur-Sha256"))
        val downloaded = fileConn.inputStream.readBytes()
        fileConn.disconnect()
        assertEquals(fileSha, ChecksumUtil.sha256(downloaded))

        // Download own APK
        val apkConn = URL("http://127.0.0.1:$port/download/uchqur.apk").openConnection() as HttpURLConnection
        assertEquals(200, apkConn.responseCode)
        assertEquals(fakeApkSha, apkConn.getHeaderField("X-Uchqur-Sha256"))
        val apkBytes = apkConn.inputStream.readBytes()
        apkConn.disconnect()
        assertEquals(fakeApkSha, ChecksumUtil.sha256(apkBytes))
    }

    @Test
    fun `TC-I04 offline group chat POST and GET round-trip preserves Uyghur text`() = runBlocking {
        val msg = "ياخشىمۇسىز! بۇ تورسىز پاراڭ سىنىقى."
        val res = TransferClient.sendChatMessage("127.0.0.1", port, "ئەخمەت", msg)
        assertTrue(res.isSuccess)
        assertEquals(1, receivedChats.size)
        assertEquals(msg, receivedChats[0].content)

        val conn = URL("http://127.0.0.1:$port/api/chat").openConnection() as HttpURLConnection
        assertEquals(200, conn.responseCode)
        val body = conn.inputStream.bufferedReader(Charsets.UTF_8).readText()
        conn.disconnect()
        assertTrue(body.contains(msg))
        assertTrue(body.contains("ئەخمەت"))
    }

    @Test
    fun `TC-S01 path traversal request to HTTP server is blocked with 400`() {
        val conn = URL("http://127.0.0.1:$port/api/files/..%2F..%2Fetc%2Fpasswd").openConnection() as HttpURLConnection
        val code = conn.responseCode
        conn.disconnect()
        assertTrue("Path traversal must be rejected (400 or 404), got $code", code == 400 || code == 404)

        val rawConn = URL("http://127.0.0.1:$port/../../etc/passwd").openConnection() as HttpURLConnection
        val rawCode = rawConn.responseCode
        rawConn.disconnect()
        assertEquals(400, rawCode)
    }

    @Test
    fun `TC-I05 fetchPeerInfo returns valid JSON metadata`() = runBlocking {
        val info = TransferClient.fetchPeerInfo("127.0.0.1", port).getOrNull()
        assertNotNull(info)
        assertEquals("قەشقەر گۇرۇپپىسى", info?.groupName)
        assertEquals(port, info?.port)
    }
}
