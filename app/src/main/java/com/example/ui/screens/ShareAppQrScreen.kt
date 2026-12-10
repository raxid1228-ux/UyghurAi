package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.device.ChecksumUtil
import com.example.network.LocalNetworkUtils
import com.example.ui.components.ModernCard
import com.example.ui.components.SectionHeading
import com.example.ui.components.UyghurAiFooter
import com.example.ui.components.UyghurQrCodeCard
import com.example.ui.components.UyghurStarEmblem
import com.example.ui.theme.AtlasCrimson
import com.example.ui.theme.AtlasGold
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.TechMonoFont
import com.example.ui.theme.UyghurDeepLapis
import com.example.ui.viewmodel.UchqurUiState
import kotlinx.coroutines.delay

@Composable
fun ShareAppQrScreen(
    uiState: UchqurUiState,
    onToggleHotspot: () -> Unit = {},
    onRefreshNetwork: (Boolean) -> Unit = {},
    onShareApkViaSystem: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showWifiQr by remember { mutableStateOf(false) }

    // Automatically keep LAN/Hotspot IP fresh while QR sharing screen is open
    LaunchedEffect(Unit) {
        onRefreshNetwork(true)
        while (true) {
            delay(3_000)
            onRefreshNetwork(true)
        }
    }

    val hotspotPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onToggleHotspot()
    }

    val requestHotspotToggle: () -> Unit = {
        if (uiState.hotspotInfo.isActive) {
            onToggleHotspot()
        } else {
            val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.NEARBY_WIFI_DEVICES
            } else {
                Manifest.permission.ACCESS_FINE_LOCATION
            }
            hotspotPermissionLauncher.launch(perm)
        }
    }

    val openSystemHotspotSettings: () -> Unit = {
        runCatching {
            val intent = Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    val copyToClipboard: (String, String) -> Unit = { label, text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    val hasReachableLanIp = uiState.localIp != "127.0.0.1" && uiState.localIp.isNotBlank()

    val qrPayload = if (showWifiQr && uiState.hotspotInfo.isActive) {
        LocalNetworkUtils.buildWifiQrPayload(
            ssid = uiState.hotspotInfo.ssid,
            password = uiState.hotspotInfo.passphrase
        )
    } else {
        uiState.apkInstallUrl
    }

    val qrCaption = if (showWifiQr && uiState.hotspotInfo.isActive) {
        "1-قەدەم: قىزىق نۇقتىغا ئۇلىنىش QR"
    } else {
        "«ئۇچقۇر» نى 0 ئېقىم بىلەن چۈشۈرۈش"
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
                        UyghurStarEmblem(size = 48.dp)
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

            // Network readiness + Clean spacious Hotspot & Password Card (zero shadow bleed or text overflow)
            item {
                ModernCard(
                    contentPadding = 16.dp,
                    containerColor = if (hasReachableLanIp) {
                        EmeraldOffline.copy(alpha = 0.08f)
                    } else {
                        AtlasCrimson.copy(alpha = 0.08f)
                    },
                    borderColor = if (hasReachableLanIp) {
                        EmeraldOffline.copy(alpha = 0.40f)
                    } else {
                        AtlasCrimson.copy(alpha = 0.40f)
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasReachableLanIp) {
                                        EmeraldOffline.copy(alpha = 0.14f)
                                    } else {
                                        AtlasCrimson.copy(alpha = 0.14f)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasReachableLanIp) Icons.Filled.WifiTethering else Icons.Filled.Warning,
                                contentDescription = null,
                                tint = if (hasReachableLanIp) EmeraldOffline else AtlasCrimson,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (hasReachableLanIp) {
                                    "تور تەييار"
                                } else {
                                    "Wi-Fi ياكى قىزىق نۇقتا ئېچىلمىغان"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (hasReachableLanIp) EmeraldOffline else AtlasCrimson,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasReachableLanIp) {
                                    "${uiState.localIp}:${uiState.serverPort}"
                                } else {
                                    "تۆۋەندىن قىزىق نۇقتا قۇرۇڭ ياكى Wi-Fi غا ئۇلىنىڭ"
                                },
                                fontFamily = if (hasReachableLanIp) TechMonoFont else null,
                                style = if (hasReachableLanIp) {
                                    MaterialTheme.typography.bodyMedium.copy(
                                        textDirection = TextDirection.Ltr,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                } else {
                                    MaterialTheme.typography.bodySmall
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = if (hasReachableLanIp) 1 else 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            IconButton(
                                onClick = { onRefreshNetwork(false) },
                                modifier = Modifier
                                    .size(42.dp)
                                    .testTag("qr_refresh_ip_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "ئادرېسنى يېڭىلاش",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Dedicated full-width Hotspot SSID & Password box so long strings never clip or overflow
                    if (uiState.hotspotInfo.isActive) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, EmeraldOffline.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("qr_hotspot_credentials_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HotspotCredentialRow(
                                    label = "قىزىق نۇقتا",
                                    value = uiState.hotspotInfo.ssid,
                                    onCopy = { copyToClipboard("Hotspot SSID", uiState.hotspotInfo.ssid) }
                                )
                                if (uiState.hotspotInfo.passphrase.isNotBlank()) {
                                    HotspotCredentialRow(
                                        label = "پارول",
                                        value = uiState.hotspotInfo.passphrase,
                                        onCopy = { copyToClipboard("Hotspot Password", uiState.hotspotInfo.passphrase) }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = requestHotspotToggle,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.hotspotInfo.isActive) AtlasCrimson else AtlasGold,
                                contentColor = if (uiState.hotspotInfo.isActive) Color.White else UyghurDeepLapis
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("qr_toggle_hotspot_button")
                        ) {
                            Icon(Icons.Filled.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.hotspotInfo.isActive) "قىزىق نۇقتىنى تاقاش" else "قىزىق نۇقتا قۇرۇش",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = openSystemHotspotSettings,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("qr_system_hotspot_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "تەڭشەك",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                            Text("APK QR", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SegmentedButton(
                            selected = showWifiQr,
                            onClick = { showWifiQr = true },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("qr_mode_wifi_tab")
                        ) {
                            Text("Wi-Fi QR", maxLines = 1, overflow = TextOverflow.Ellipsis)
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

            // Instant zero-data system share fallback (Bluetooth / Nearby Share / Mi Share)
            item {
                FilledTonalButton(
                    onClick = onShareApkViaSystem,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, AtlasGold.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 13.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("share_apk_system_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Bluetooth / يېقىن ھەمبەھىر بىلەن يوللاش",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
                                text = "يەرلىك چۈشۈرۈش ئادرېسى (تور كۆرگۈچتە ئېچىڭ)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = uiState.apkInstallUrl,
                                fontFamily = TechMonoFont,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDirection = TextDirection.Ltr
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        ) {
                            IconButton(
                                onClick = { copyToClipboard("Uchqur APK URL", uiState.apkInstallUrl) },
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
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                        text = "يۇقىرىدىن «قىزىق نۇقتا قۇرۇش» نى بېسىڭ ياكى ئىككى تېلېفوننى ئوخشاش Wi-Fi غا ئۇلاڭ."
                    )
                    StepGuideRow(
                        number = "2",
                        text = "دوستىڭىز قىزىق نۇقتىغا ئۇلىنىپ، كامېرا ياكى تور كۆرگۈچ بىلەن QR كودنى سىكانىرلىسۇن."
                    )
                    StepGuideRow(
                        number = "3",
                        text = "ئېچىلغان بەتتىكى يېشىل چۈشۈرۈش كۇنۇپكىسىنى بېسىپ 0 ئېقىم بىلەن قاچىلىسۇن."
                    )
                }
            }

            item { UyghurAiFooter() }
        }
    }
}

@Composable
private fun HotspotCredentialRow(
    label: String,
    value: String,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = value,
                fontFamily = TechMonoFont,
                style = MaterialTheme.typography.labelMedium.copy(
                    textDirection = TextDirection.Ltr
                ),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        IconButton(
            onClick = onCopy,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "$label كۆچۈرۈش",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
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
