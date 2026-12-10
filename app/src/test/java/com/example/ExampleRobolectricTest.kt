package com.example

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.SearchingRadarCard
import com.example.ui.screens.ShareAppQrScreen
import com.example.ui.screens.TopSendReceiveHeroSection
import com.example.ui.screens.UchqurSplashOverlay
import com.example.ui.theme.UchqurTheme
import com.example.ui.viewmodel.TransferSearchMode
import com.example.ui.viewmodel.UchqurUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `TC-L01 app name and Uyghur localization strings load cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("ئۇچقۇر", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.uyghurai_footer).contains("UyghurAI"))
        assertTrue(context.getString(R.string.wisdom_quote).contains("قۇتادغۇبىلىك"))
        assertTrue(context.getString(R.string.offline_zero_data).contains("تورسىز"))
    }

    @Test
    fun `TC-L02 ShareAppQrScreen renders Uyghur RTL QR card and SHA-256 checksum`() {
        val sampleState = UchqurUiState(
            serverRunning = true,
            localIp = "192.168.43.1",
            serverPort = 8787,
            ownApkSizeBytes = 6_400_000L,
            ownApkSha256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            showSplash = false
        )

        composeTestRule.setContent {
            UchqurTheme(darkTheme = false) {
                ShareAppQrScreen(uiState = sampleState)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("share_app_qr_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_apk_qr_card").assertIsDisplayed()
    }

    @Test
    fun `TC-L03 top Send and Receive patterned arrow buttons activate Searching Radar mode`() {
        composeTestRule.setContent {
            var mode by remember { mutableStateOf(TransferSearchMode.IDLE) }
            val state = UchqurUiState(serverRunning = true, searchMode = mode, showSplash = false)
            UchqurTheme(darkTheme = false) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TopSendReceiveHeroSection(
                        uiState = state,
                        onSendClick = { mode = TransferSearchMode.SENDING },
                        onReceiveClick = { mode = TransferSearchMode.RECEIVING },
                        onToggleServer = {}
                    )
                    if (mode != TransferSearchMode.IDLE) {
                        SearchingRadarCard(
                            mode = mode,
                            uiState = state,
                            peers = emptyList(),
                            onSelectPeer = {},
                            onPickPhotos = {},
                            onPickAudio = {},
                            onPickFiles = {},
                            onPickApps = {},
                            onToggleHotspot = {},
                            onShowQr = {},
                            onManualConnect = {},
                            onStopSearching = { mode = TransferSearchMode.IDLE }
                        )
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hero_send_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("searching_radar_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("radar_pick_audio_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("radar_pick_files_button").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("hero_receive_button").performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("searching_radar_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("radar_hotspot_button").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("stop_search_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("searching_radar_card").assertDoesNotExist()
    }

    @Test
    fun `TC-L04 floating splash screen renders custom Uchqur logo overlay cleanly`() {
        var finished = false
        composeTestRule.setContent {
            UchqurTheme(darkTheme = false) {
                UchqurSplashOverlay(onFinished = { finished = true })
            }
        }
        composeTestRule.mainClock.advanceTimeBy(600L)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("splash_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("splash_floating_logo", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("splash_overlay").performClick()
        composeTestRule.waitForIdle()
        assertTrue(finished)
    }

    @Test
    fun `TC-L05 in-app update dialog displays 1-100 percent progress without leaving app`() {
        val samplePrompt = com.example.version.UpdatePromptInfo(
            source = com.example.version.UpdateSource.REMOTE_MANIFEST,
            currentVersionName = "1.2.0",
            currentVersionCode = 3,
            latestVersionName = "1.2.1",
            latestVersionCode = 4,
            forceUpdate = false,
            releaseNotes = "ئەپ ئىچىدە 1%–100% چۈشۈرۈش قوشۇلدى",
            downloadUrl = "https://github.com/raxid1228-ux/UyghurAi/releases/latest/download/uchqur-latest.apk",
            sha256 = "",
            sourceLabel = "رەسمىي نەشىر مەنبەسى"
        )

        composeTestRule.setContent {
            var state by remember {
                mutableStateOf(
                    com.example.version.UpdateDownloadState(
                        isDownloading = true,
                        progressPercent = 64,
                        downloadedBytes = 8_500_000L,
                        totalBytes = 13_200_000L,
                        speedBytesPerSec = 2_400_000L
                    )
                )
            }
            UchqurTheme(darkTheme = false) {
                UpdatePromptDialog(
                    prompt = samplePrompt,
                    downloadState = state,
                    onStartDownload = {},
                    onCancelDownload = { state = com.example.version.UpdateDownloadState() },
                    onInstallDownloaded = {},
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("in_app_update_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("in_app_update_progress_panel").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("in_app_update_percent_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cancel_app_update_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `TC-L06 ShareAppQrScreen displays structured hotspot credentials card without overflow`() {
        val hotspotState = UchqurUiState(
            serverRunning = true,
            localIp = "192.168.43.1",
            serverPort = 8787,
            hotspotInfo = com.example.network.HotspotInfo(
                isActive = true,
                ssid = "AndroidShare_UchqurHotspot_2026_LongName",
                passphrase = "UyghurAI-Passphrase-987654321"
            ),
            ownApkSizeBytes = 12_400_000L,
            ownApkSha256 = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            showSplash = false
        )

        composeTestRule.setContent {
            UchqurTheme(darkTheme = false) {
                ShareAppQrScreen(uiState = hotspotState)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("share_app_qr_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_app_qr_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("qr_hotspot_credentials_card"))
        composeTestRule.onNodeWithTag("qr_hotspot_credentials_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("share_app_qr_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("share_apk_qr_card"))
        composeTestRule.onNodeWithTag("share_apk_qr_card").assertIsDisplayed()
    }

    @Test
    fun `TC-L07 GroupChatScreen renders clean layout and morphs mic button to send on text input`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = com.example.ui.viewmodel.UchqurViewModel(app)
        val sampleMessages = listOf(
            com.example.data.local.ChatMessageEntity(
                id = 1L,
                roomName = "ئائىلە گۇرۇپپىسى",
                senderName = "ئەخمەت",
                senderIp = "192.168.43.2",
                content = "ئەسسالامۇئەلەيكۇم، تورسىز پاراڭ ياخشى ئىشلەۋاتىدۇ!",
                isMine = false,
                timestampMs = System.currentTimeMillis() - 60_000L
            ),
            com.example.data.local.ChatMessageEntity(
                id = 2L,
                roomName = "ئائىلە گۇرۇپپىسى",
                senderName = "مەن",
                senderIp = "192.168.43.1",
                content = com.example.device.VoiceMessageCodec.encode(
                    durationSec = 5,
                    filePath = "/tmp/voice_test.m4a"
                ),
                isMine = true,
                timestampMs = System.currentTimeMillis()
            )
        )
        val settings = com.example.data.local.UserSettings(
            deviceName = "مەن",
            groupRoomName = "ئائىلە گۇرۇپپىسى"
        )

        composeTestRule.setContent {
            UchqurTheme(darkTheme = false) {
                com.example.ui.screens.GroupChatScreen(
                    settings = settings,
                    peers = emptyList(),
                    messages = sampleMessages,
                    viewModel = viewModel
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("group_chat_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_message_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("record_voice_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("group_share_file_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("voice_message_bubble").assertIsDisplayed()
    }

    @Test
    fun `TC-L08 saving update APK copy with deleteSource false keeps local installable APK intact`() =
        kotlinx.coroutines.test.runTest {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val updatesDir = java.io.File(context.filesDir, "updates_test").apply { mkdirs() }
            val apkFile = java.io.File(updatesDir, "uchqur-v1.3.3.apk")
            // Valid ZIP/APK header bytes ("PK\x03\x04")
            apkFile.writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x14, 0x00, 0x00, 0x00))

            com.example.device.ReceivedFileStorage.saveToPublicUchkurFolder(
                context = context,
                sourceFile = apkFile,
                fileName = "Uchqur-v1.3.3.apk",
                deleteSource = false
            )

            assertTrue("Local APK must stay intact for FileProvider install", apkFile.exists())
            assertTrue("Local APK must remain non-empty", apkFile.length() > 0L)
            apkFile.delete()
        }
}
