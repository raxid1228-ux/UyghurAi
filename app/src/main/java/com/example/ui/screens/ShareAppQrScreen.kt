package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.device.ChecksumUtil
import com.example.network.LocalNetworkUtils
import com.example.ui.components.ModernCard
import com.example.ui.components.SectionHeading
import com.example.ui.components.UyghurAiFooter
import com.example.ui.components.UyghurQrCodeCard
import com.example.ui.components.UyghurStarEmblem
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.TechMonoFont
import com.example.ui.viewmodel.UchqurUiState

@Composable
fun ShareAppQrScreen(
    uiState: UchqurUiState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showWifiQr by remember { mutableStateOf(false) }

    val qrPayload = if (showWifiQr && uiState.hotspotInfo.isActive) {
        LocalNetworkUtils.buildWifiQrPayload(
            ssid = uiState.hotspotInfo.ssid,
            password = uiState.hotspotInfo.passphrase
        )
    } else {
        uiState.apkDownloadUrl
    }

    val qrCaption = if (showWifiQr && uiState.hotspotInfo.isActive) {
        "1-قەدەم: Wi-Fi قىزىق نۇقتىسىغا ئۇلىنىش QR كودى"
    } else {
        "«ئۇچقۇر» APK نى 0 ئېقىم بىلەن بىۋاسىتە چۈشۈرۈش"
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("share_app_qr_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                ModernCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UyghurStarEmblem(size = 50.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeading(title = stringResource(R.string.share_app_title))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.share_app_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (uiState.hotspotInfo.isActive) {
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !showWifiQr,
                            onClick = { showWifiQr = false },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("qr_mode_apk_tab")
                        ) {
                            Text("APK چۈشۈرۈش QR")
                        }
                        SegmentedButton(
                            selected = showWifiQr,
                            onClick = { showWifiQr = true },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("qr_mode_wifi_tab")
                        ) {
                            Text("Wi-Fi قىزىق نۇقتا QR")
                        }
                    }
                }
            }

            item {
                UyghurQrCodeCard(
                    payload = qrPayload,
                    caption = qrCaption,
                    qrSize = 232.dp,
                    modifier = Modifier.testTag("share_apk_qr_card")
                )
            }

            // Localhost URL & APK SHA-256 Verification Card
            item {
                ModernCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "يەرلىك چۈشۈرۈش ئادرېسى (Localhost)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = uiState.apkDownloadUrl,
                                fontFamily = TechMonoFont,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("Uchqur APK URL", uiState.apkDownloadUrl))
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("copy_apk_url_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "ئادرېسنى كۆچۈرۈش",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Surface(
                        color = EmeraldOffline.copy(alpha = 0.09f),
                        border = BorderStroke(1.dp, EmeraldOffline.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = "SHA-256",
                                    tint = EmeraldOffline,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${stringResource(R.string.apk_sha256_label)} • ${ChecksumUtil.formatBytes(uiState.ownApkSizeBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = uiState.ownApkSha256.ifBlank { "ھېسابلىنىۋاتىدۇ…" },
                                fontFamily = TechMonoFont,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("apk_sha256_text")
                            )
                        }
                    }
                }
            }

            // Modern Visual 3-Step Guide
            item {
                ModernCard(contentPadding = 16.dp) {
                    Text(
                        text = "ئىشلىتىش قەدەملىرى",
                        style = MaterialTheme.typography.titleMedium
                    )
                    StepGuideRow(
                        number = "1",
                        text = "باش بەتتىن «قىزىق نۇقتا قۇرۇش» نى بېسىڭ ياكى ئىككى تېلېفوننى ئوخشاش Wi-Fi غا ئۇلاڭ."
                    )
                    StepGuideRow(
                        number = "2",
                        text = "دوستىڭىز تېلېفون كامېراسى ياكى تور كۆرگۈچ بىلەن يۇقىرىدىكى QR كودنى سىكانىرلىسۇن."
                    )
                    StepGuideRow(
                        number = "3",
                        text = "0 ئىنتېرنېت سەرپ قىلماي «ئۇچقۇر» نى بىۋاسىتە چۈشۈرۈپ قاچىلىسۇن."
                    )
                }
            }

            item { UyghurAiFooter() }
        }
    }
}

@Composable
private fun StepGuideRow(number: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}
