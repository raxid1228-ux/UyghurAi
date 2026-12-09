package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.TransferRecordEntity
import com.example.device.ChecksumUtil
import com.example.device.InstalledAppInfo
import com.example.device.ReceivedFileStorage
import com.example.network.DiscoveredPeer
import com.example.ui.components.ModernCard
import com.example.ui.components.ModernStatusPill
import com.example.ui.components.SectionHeading
import com.example.ui.components.UyghurAiFooter
import com.example.ui.components.UyghurAtlasRibbon
import com.example.ui.components.UyghurDirectionalActionButton
import com.example.ui.components.UyghurGeometricBackdrop
import com.example.ui.components.UyghurQrCodeCard
import com.example.ui.components.UyghurRadarPulse
import com.example.ui.components.UyghurStarEmblem
import com.example.ui.theme.AtlasCrimson
import com.example.ui.theme.AtlasGold
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.TechMonoFont
import com.example.ui.theme.UyghurDeepLapis
import com.example.ui.theme.UyghurSkyBlue
import com.example.ui.viewmodel.TransferSearchMode
import com.example.ui.viewmodel.UchqurUiState
import com.example.ui.viewmodel.UchqurViewModel

@Composable
fun TransferScreen(
    uiState: UchqurUiState,
    peers: List<DiscoveredPeer>,
    transfers: List<TransferRecordEntity>,
    viewModel: UchqurViewModel,
    onNavigateToShareQr: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showQrModal by remember { mutableStateOf(false) }
    var showManualConnectDialog by remember { mutableStateOf(false) }
    var showAppPickerDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker (Play Policy compliant)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.shareUris(uris)
    }

    // Zero-permission Storage Access Framework document picker
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.shareUris(uris)
    }

    // Runtime permission for LocalOnlyHotspot (API 33+ NEARBY_WIFI_DEVICES, API 26-32 FINE_LOCATION)
    val hotspotPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.startLocalHotspot()
    }

    val toggleHotspot: () -> Unit = {
        if (uiState.hotspotInfo.isActive) {
            viewModel.stopLocalHotspot()
        } else {
            val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.NEARBY_WIFI_DEVICES
            } else {
                Manifest.permission.ACCESS_FINE_LOCATION
            }
            hotspotPermissionLauncher.launch(perm)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("transfer_screen_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Modern Brand Bar + Uyghur-Patterned Send & Receive Directional Hero Buttons
            item {
                TopSendReceiveHeroSection(
                    uiState = uiState,
                    onSendClick = {
                        if (uiState.searchMode == TransferSearchMode.SENDING) {
                            viewModel.stopSearching()
                        } else {
                            viewModel.startSearching(TransferSearchMode.SENDING)
                        }
                    },
                    onReceiveClick = {
                        if (uiState.searchMode == TransferSearchMode.RECEIVING) {
                            viewModel.stopSearching()
                        } else {
                            viewModel.startSearching(TransferSearchMode.RECEIVING)
                        }
                    },
                    onToggleServer = { viewModel.toggleServer() }
                )
            }

            // Live Connected Device Status Banner (clearly visible whenever paired with a peer)
            item {
                val connectedPeer = remember(peers, uiState.selectedPeerId) {
                    peers.firstOrNull { it.id == uiState.selectedPeerId }
                }
                AnimatedVisibility(
                    visible = connectedPeer != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    if (connectedPeer != null) {
                        ConnectedPeerBanner(
                            peer = connectedPeer,
                            onDisconnect = { viewModel.disconnectSelectedPeer() }
                        )
                    }
                }
            }

            // Active Radar Searching Mode (automatically opens after tapping Send or Receive)
            item {
                AnimatedVisibility(
                    visible = uiState.searchMode != TransferSearchMode.IDLE,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    SearchingRadarCard(
                        mode = uiState.searchMode,
                        uiState = uiState,
                        peers = peers,
                        onSelectPeer = { peerId -> viewModel.selectPeer(peerId) },
                        onPickPhotos = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        onPickAudio = { filePicker.launch(arrayOf("audio/*")) },
                        onPickFiles = { filePicker.launch(arrayOf("*/*")) },
                        onPickApps = {
                            viewModel.refreshInstalledApps()
                            showAppPickerDialog = true
                        },
                        onToggleHotspot = toggleHotspot,
                        onShowQr = { showQrModal = true },
                        onManualConnect = { showManualConnectDialog = true },
                        onStopSearching = { viewModel.stopSearching() }
                    )
                }
            }

            // Local LAN Address, Hotspot & Cross-Platform Portal Dashboard
            item {
                LocalPortalCard(
                    uiState = uiState,
                    onCopyAddress = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("Uchqur URL", uiState.portalUrl))
                        viewModel.refreshNetworkAddress()
                    },
                    onShowQr = { showQrModal = true },
                    onToggleHotspot = toggleHotspot
                )
            }

            // Active Transfer Progress
            item {
                AnimatedVisibility(visible = uiState.activeTransferLabel != null) {
                    ModernCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                        contentPadding = 16.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "يۇقىرى سۈرئەتتە يوللىنىۋاتىدۇ: ${uiState.activeTransferLabel.orEmpty()}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${(uiState.activeTransferProgress * 100).toInt()}%",
                                fontFamily = TechMonoFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { uiState.activeTransferProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp))
                        )
                    }
                }
            }

            // Quick File / Photo / Audio / App Single-Row 4 Compact Buttons
            item {
                SectionHeading(title = "تېز تاللاپ يوللاش")
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_pick_single_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        title = "رەسىم",
                        icon = Icons.Filled.PhotoLibrary,
                        accent = UyghurSkyBlue,
                        testTag = "send_photos_button",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    )
                    QuickActionTile(
                        title = "ئاۋاز",
                        icon = Icons.Filled.AudioFile,
                        accent = EmeraldOffline,
                        testTag = "send_audio_button",
                        modifier = Modifier.weight(1f),
                        onClick = { filePicker.launch(arrayOf("audio/*")) }
                    )
                    QuickActionTile(
                        title = "ھۆججەت",
                        icon = Icons.Filled.FolderOpen,
                        accent = AtlasGold,
                        testTag = "send_files_button",
                        modifier = Modifier.weight(1f),
                        onClick = { filePicker.launch(arrayOf("*/*")) }
                    )
                    QuickActionTile(
                        title = "ئەپ",
                        icon = Icons.Filled.Apps,
                        accent = AtlasCrimson,
                        testTag = "send_apps_button",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.refreshInstalledApps()
                            showAppPickerDialog = true
                        }
                    )
                }
            }

            // Shake to Connect & Cross-Platform Banner
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.58f),
                    border = BorderStroke(1.dp, AtlasGold.copy(alpha = 0.42f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(AtlasGold.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Vibration,
                                    contentDescription = stringResource(R.string.shake_to_connect),
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = stringResource(R.string.shake_to_connect),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.cross_platform_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { viewModel.onPhoneShaken() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("trigger_shake_button")
                        ) {
                            Text("ئىزدەش")
                        }
                    }
                }
            }

            // Nearby Peers + Manual LAN Connect
            item {
                SectionHeading(
                    title = stringResource(R.string.nearby_peers),
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                IconButton(
                                    onClick = { showManualConnectDialog = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("manual_connect_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Link,
                                        contentDescription = stringResource(R.string.connect_manual),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ) {
                                IconButton(
                                    onClick = { viewModel.refreshNetworkAddress() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("scan_peers_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = stringResource(R.string.scan_peers),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (peers.isEmpty()) {
                    ModernCard(contentPadding = 16.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Devices,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ئوخشاش Wi-Fi ياكى قىزىق نۇقتىدىكى ئۈسكۈنىلەر كۈتۈلمەكتە",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "يوللاش ياكى قوبۇل قىلىش كۇنۇپكىسىنى بېسىپ ئىزدەڭ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = onNavigateToShareQr,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("open_qr_from_empty_peers")
                            ) {
                                Text("QR كود")
                            }
                        }
                    }
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(peers, key = { it.id }) { peer ->
                            val selected = uiState.selectedPeerId == peer.id
                            PeerChipCard(
                                peer = peer,
                                selected = selected,
                                onClick = {
                                    viewModel.selectPeer(if (selected) null else peer.id)
                                }
                            )
                        }
                    }
                }
            }

            // Currently Shared Queue (Downloadable via iOS/Windows/macOS browser)
            if (uiState.sharedQueue.isNotEmpty()) {
                item {
                    SectionHeading(title = "ھەمبەھىر تىزىملىكىدە تەييار (${uiState.sharedQueue.size})")
                    Spacer(modifier = Modifier.height(10.dp))
                    ModernCard(contentPadding = 14.dp) {
                        uiState.sharedQueue.take(5).forEach { shared ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = shared.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = ChecksumUtil.formatBytes(shared.sizeBytes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Transfer History
            item {
                SectionHeading(title = stringResource(R.string.transfer_history))
            }

            if (transfers.isEmpty()) {
                item {
                    ModernCard(contentPadding = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UyghurStarEmblem(size = 58.dp)
                            Text(
                                text = stringResource(R.string.empty_history),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(transfers, key = { it.id }) { record ->
                    TransferHistoryRow(
                        record = record,
                        onOpen = { viewModel.openReceivedFile(record) }
                    )
                }
            }

            item {
                UyghurAiFooter()
            }
        }
    }

    // Portal QR Dialog
    if (showQrModal) {
        AlertDialog(
            onDismissRequest = { showQrModal = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("تور كۆرگۈچ ۋە QR ئۇلىنىش") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UyghurQrCodeCard(
                        payload = uiState.portalUrl,
                        caption = "iOS، Windows ۋە macOS تىن سىكانىرلاڭ",
                        qrSize = 190.dp
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = uiState.portalUrl,
                            fontFamily = TechMonoFont,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showQrModal = false }) {
                    Text("تاقاش")
                }
            }
        )
    }

    // Manual LAN IP Connect Dialog
    if (showManualConnectDialog) {
        var ipText by remember { mutableStateOf("192.168.43.1:8787") }
        AlertDialog(
            onDismissRequest = { showManualConnectDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.connect_manual)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "قارشى تەرەپ «ئۇچقۇر» ئېكرانىدا كۆرۈنگەن يەرلىك ئادرېسنى كىرگۈزۈڭ:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = ipText,
                        onValueChange = { ipText = it },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        label = { Text("يەرلىك IP:Port") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_ip_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.connectManualPeer(ipText)
                        showManualConnectDialog = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("confirm_manual_connect_button")
                ) {
                    Text("ئۇلىنىش")
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualConnectDialog = false }) {
                    Text("بىكار قىلىش")
                }
            }
        )
    }

    // Modern Full-Featured Installed Apps Picker with Crisp Real Icons & Multi-Select
    if (showAppPickerDialog) {
        AppPickerModalDialog(
            apps = uiState.installedApps,
            onRefresh = { viewModel.refreshInstalledApps() },
            onDismiss = { showAppPickerDialog = false },
            onSendSelected = { selectedApps ->
                viewModel.shareInstalledApps(selectedApps)
                showAppPickerDialog = false
            }
        )
    }
}

/**
 * Prominent top section of the Home screen featuring modern glass header bar and
 * side-by-side Uyghur-patterned Send & Receive directional arrow buttons.
 */
@Composable
fun TopSendReceiveHeroSection(
    uiState: UchqurUiState,
    onSendClick: () -> Unit,
    onReceiveClick: () -> Unit,
    onToggleServer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Sleek Top Brand Bar
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            tonalElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UyghurStarEmblem(size = 44.dp)
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.offline_zero_data),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                ModernStatusPill(
                    label = if (uiState.serverRunning) "مۇلازىمېتىر ئوچۇق" else "مۇلازىمېتىر تاقاق",
                    active = uiState.serverRunning,
                    onClick = onToggleServer,
                    testTag = "toggle_server_chip"
                )
            }
        }

        UyghurAtlasRibbon(height = 6.dp)

        // Primary Uyghur-Patterned Send & Receive Arrow Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_send_receive_row"),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UyghurDirectionalActionButton(
                title = stringResource(R.string.action_send_title),
                subtitle = stringResource(R.string.action_send_subtitle),
                isSend = true,
                isActive = uiState.searchMode == TransferSearchMode.SENDING,
                testTag = "hero_send_button",
                onClick = onSendClick,
                modifier = Modifier.weight(1f)
            )
            UyghurDirectionalActionButton(
                title = stringResource(R.string.action_receive_title),
                subtitle = stringResource(R.string.action_receive_subtitle),
                isSend = false,
                isActive = uiState.searchMode == TransferSearchMode.RECEIVING,
                testTag = "hero_receive_button",
                onClick = onReceiveClick,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Live Radar Searching panel automatically shown when the user taps Send or Receive.
 */
@Composable
fun SearchingRadarCard(
    mode: TransferSearchMode,
    uiState: UchqurUiState,
    peers: List<DiscoveredPeer>,
    onSelectPeer: (String) -> Unit,
    onPickPhotos: () -> Unit,
    onPickAudio: () -> Unit,
    onPickFiles: () -> Unit,
    onPickApps: () -> Unit,
    onToggleHotspot: () -> Unit,
    onShowQr: () -> Unit,
    onManualConnect: () -> Unit,
    onStopSearching: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSend = mode == TransferSearchMode.SENDING
    val accentColor = if (isSend) UyghurSkyBlue else EmeraldOffline

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.6.dp, accentColor.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("searching_radar_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = if (isSend) {
                            stringResource(R.string.searching_send_title)
                        } else {
                            stringResource(R.string.searching_receive_title)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = accentColor
                    )
                }
                IconButton(
                    onClick = onStopSearching,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("stop_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.stop_searching)
                    )
                }
            }

            UyghurRadarPulse(isSendMode = isSend, size = 122.dp)

            Text(
                text = if (isSend) {
                    "يېقىن ئەتراپتىكى قوبۇل قىلغۇچى ئۈسكۈنىلەر ئاپتوماتىك ئىزدەلمەكتە. ئۈسكۈنە تاللاپ ياكى بىۋاسىتە ھۆججەت تاللاپ يوللىيالايسىز."
                } else {
                    "تېلېفونىڭىز قوبۇل قىلىش ھالىتىدە تەييار! يوللىغۇچى ئۈسكۈنە سىزنى بايقاپ ياكى QR/ئادرېس ئارقىلىق بىۋاسىتە يوللىيالايدۇ."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            // Discovered Peers inside Radar panel
            if (peers.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(peers, key = { it.id }) { peer ->
                        PeerChipCard(
                            peer = peer,
                            selected = uiState.selectedPeerId == peer.id,
                            onClick = { onSelectPeer(peer.id) }
                        )
                    }
                }
            }

            if (isSend) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = onPickPhotos,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("radar_pick_photos_button")
                    ) {
                        Text("رەسىم", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onPickAudio,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("radar_pick_audio_button")
                    ) {
                        Text("ئاۋاز", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onPickFiles,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("radar_pick_files_button")
                    ) {
                        Text("ھۆججەت", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    FilledTonalButton(
                        onClick = onPickApps,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("radar_pick_apps_button")
                    ) {
                        Text("ئەپ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onToggleHotspot,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldOffline,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("radar_hotspot_button")
                    ) {
                        Text(if (uiState.hotspotInfo.isActive) "قىزىق نۇقتا ئوچۇق" else "قىزىق نۇقتا قۇرۇش")
                    }
                    OutlinedButton(
                        onClick = onShowQr,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("radar_qr_button")
                    ) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "QR", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("QR")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onManualConnect,
                    modifier = Modifier.testTag("radar_manual_connect_button")
                ) {
                    Text("IP بىلەن ئۇلىنىش")
                }
                TextButton(
                    onClick = onStopSearching,
                    modifier = Modifier.testTag("radar_stop_text_button")
                ) {
                    Text(stringResource(R.string.stop_searching), color = AtlasCrimson)
                }
            }
        }
    }
}

@Composable
private fun LocalPortalCard(
    uiState: UchqurUiState,
    onCopyAddress: () -> Unit,
    onShowQr: () -> Unit,
    onToggleHotspot: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF061B3B), Color(0xFF0A397A), UyghurSkyBlue)
                    )
                )
        ) {
            UyghurGeometricBackdrop(modifier = Modifier.matchParentSize())

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.13f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "يەرلىك تور ئادرېسى (Android • iOS • Windows • macOS)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = uiState.portalUrl,
                                fontFamily = TechMonoFont,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("portal_url_text")
                            )
                        }
                        IconButton(
                            onClick = onCopyAddress,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("copy_portal_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = stringResource(R.string.copy_address),
                                tint = Color.White
                            )
                        }
                        IconButton(
                            onClick = onShowQr,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("show_portal_qr_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.QrCode2,
                                contentDescription = "QR كود",
                                tint = AtlasGold
                            )
                        }
                    }
                }

                if (uiState.hotspotInfo.isActive) {
                    Surface(
                        color = AtlasGold.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, AtlasGold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Wi-Fi نامى: ${uiState.hotspotInfo.ssid}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                            if (uiState.hotspotInfo.passphrase.isNotBlank()) {
                                Text(
                                    text = "پارول: ${uiState.hotspotInfo.passphrase}",
                                    fontFamily = TechMonoFont,
                                    color = AtlasGold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleHotspot,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AtlasGold,
                            contentColor = UyghurDeepLapis
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("hotspot_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiTethering,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.hotspotInfo.isActive) {
                                stringResource(R.string.stop_hotspot)
                            } else {
                                stringResource(R.string.start_hotspot)
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = onShowQr,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("hero_qr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = "QR",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("QR")
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedPeerBanner(
    peer: DiscoveredPeer,
    onDisconnect: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "connected_dot_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = EmeraldOffline.copy(alpha = 0.13f),
        border = BorderStroke(1.5.dp, EmeraldOffline.copy(alpha = 0.65f)),
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connected_peer_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(EmeraldOffline.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "ئۇلاندى",
                        tint = EmeraldOffline,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .alpha(dotAlpha)
                                .clip(CircleShape)
                                .background(EmeraldOffline)
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = EmeraldOffline
                        ) {
                            Text(
                                text = "ئۇلاندى ✓",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = peer.deviceName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${peer.ipAddress}:${peer.httpPort} • ھۆججەت يوللاشقا تەييار",
                        fontFamily = TechMonoFont,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = onDisconnect,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EmeraldOffline.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("disconnect_peer_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.LinkOff,
                    contentDescription = "ئۈزۈش",
                    tint = EmeraldOffline,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "ئۈزۈش",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldOffline
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PeerChipCard(
    peer: DiscoveredPeer,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) EmeraldOffline else MaterialTheme.colorScheme.outline
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) EmeraldOffline.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        shadowElevation = if (selected) 4.dp else 1.dp,
        border = BorderStroke(if (selected) 1.8.dp else 1.dp, borderColor),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(EmeraldOffline)
                    )
                }
                Text(text = peer.deviceName, style = MaterialTheme.typography.labelLarge)
                if (selected) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = EmeraldOffline
                    ) {
                        Text(
                            text = "ئۇلاندى ✓",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Text(
                text = "${peer.ipAddress}:${peer.httpPort}",
                fontFamily = TechMonoFont,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when {
                peer.isShaking -> Text(
                    text = "سىلكىندى • تېز ئۇلىنىش",
                    style = MaterialTheme.typography.labelSmall,
                    color = AtlasCrimson
                )
                peer.role == "RECEIVER" -> Text(
                    text = "قوبۇل قىلىشقا تەييار",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldOffline
                )
                peer.role == "SENDER" -> Text(
                    text = "يوللاشقا تەييار",
                    style = MaterialTheme.typography.labelSmall,
                    color = UyghurSkyBlue
                )
            }
        }
    }
}

@Composable
private fun TransferHistoryRow(
    record: TransferRecordEntity,
    onOpen: () -> Unit
) {
    val isSent = record.direction == "SENT"
    val accent = if (isSent) UyghurSkyBlue else EmeraldOffline
    val folderCategory = remember(record.fileName, record.mimeType) {
        ReceivedFileStorage.categorizeFile(record.fileName, record.mimeType)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSent) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                        contentDescription = if (isSent) "يوللاندى" else "قوبۇل قىلىندى",
                        tint = accent
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = record.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${ChecksumUtil.formatBytes(record.fileSizeBytes)} • ${record.peerName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!isSent) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Folder,
                                contentDescription = null,
                                tint = EmeraldOffline,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Download/${folderCategory.relativeFolderPath} (${folderCategory.uyghurLabel})",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldOffline
                            )
                        }
                    }
                    if (record.sha256.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = "SHA-256",
                                tint = EmeraldOffline,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "SHA-256: ${record.sha256.take(14)}…",
                                fontFamily = TechMonoFont,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (record.speedMbps > 0.05) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = ChecksumUtil.formatSpeed(record.speedMbps * 1024 * 1024),
                            fontFamily = TechMonoFont,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (!isSent && record.localPath.isNotBlank()) {
                FilledTonalButton(
                    onClick = onOpen,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("open_received_file_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "ئېچىش",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ئېچىش")
                }
            }
        }
    }
}

@Composable
private fun AppPickerModalDialog(
    apps: List<InstalledAppInfo>,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onSendSelected: (List<InstalledAppInfo>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }

    val filteredApps = remember(apps, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }
    }
    val selectedList = remember(apps, selectedPackages) {
        apps.filter { it.packageName in selectedPackages }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 560.dp)
                .padding(vertical = 24.dp)
                .testTag("app_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ئەپ (APK) تاللاپ يوللاش",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "قاچىلانغان ئەپلەر: ${apps.size} • تاللاندى: ${selectedPackages.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "يېڭىلاش")
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "تاقاش")
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("ئەپ نامى بويىچە ئىزدەش…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_picker_search_input")
                )

                if (filteredApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "ماس كېلىدىغان ئەپ تېپىلمىدى.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(396.dp)
                            .testTag("app_picker_grid"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        gridItems(filteredApps, key = { it.packageName }) { app ->
                            val isSelected = app.packageName in selectedPackages
                            AppShareGridTile(
                                app = app,
                                selected = isSelected,
                                onToggle = {
                                    selectedPackages = if (isSelected) {
                                        selectedPackages - app.packageName
                                    } else {
                                        selectedPackages + app.packageName
                                    }
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("تاقاش")
                    }
                    Button(
                        onClick = { onSendSelected(selectedList) },
                        enabled = selectedList.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("send_selected_apps_button")
                    ) {
                        Text(
                            text = if (selectedList.isEmpty()) {
                                "ئەپ تاللاڭ"
                            } else {
                                "تاللىغانلارنى يوللاش (${selectedList.size})"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppShareGridTile(
    app: InstalledAppInfo,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val iconImage = remember(app.packageName, app.iconBitmap) {
        app.iconBitmap?.asImageBitmap()
    }
    Surface(
        onClick = onToggle,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(124.dp)
            .minimumInteractiveComponentSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (selected) "تاللاندى" else "تاللاش",
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(15.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (iconImage != null) {
                        Image(
                            bitmap = iconImage,
                            contentDescription = app.label,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(3.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Apps,
                            contentDescription = app.label,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))

                Text(
                    text = app.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = ChecksumUtil.formatBytes(app.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
