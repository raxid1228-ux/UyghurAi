package com.example

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.device.ChecksumUtil
import com.example.device.ShakeDetector
import com.example.ui.components.UchqurAtmosphericBackground
import com.example.ui.components.UyghurAtlasRibbon
import com.example.ui.components.UyghurStarEmblem
import com.example.ui.screens.GroupChatScreen
import com.example.ui.screens.PhoneCloneScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShareAppQrScreen
import com.example.ui.screens.TransferScreen
import com.example.ui.screens.UchqurSplashOverlay
import com.example.ui.theme.AtlasCrimson
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.TechMonoFont
import com.example.ui.theme.UchqurTheme
import com.example.ui.viewmodel.UchqurViewModel
import com.example.version.UpdateDownloadState
import com.example.version.UpdatePromptInfo

enum class UchqurDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    TRANSFER("transfer", R.string.nav_transfer, Icons.Filled.SwapVert, Icons.Outlined.SwapVert, "nav_transfer"),
    GROUP_CHAT("group_chat", R.string.nav_group, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_group_chat"),
    PHONE_CLONE("phone_clone", R.string.nav_clone, Icons.Filled.PhoneAndroid, Icons.Outlined.PhoneAndroid, "nav_phone_clone"),
    SHARE_QR("share_qr", R.string.nav_share_app, Icons.Filled.QrCode2, Icons.Outlined.QrCode2, "nav_share_qr"),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: UchqurViewModel = viewModel()
            UchqurApp(viewModel = viewModel)
        }
    }
}

@Composable
fun UchqurApp(viewModel: UchqurViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val peers by viewModel.discoveredPeers.collectAsStateWithLifecycle()
    val transfers by viewModel.transfers.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()

    var currentDestination by rememberSaveable { mutableStateOf(UchqurDestination.TRANSFER) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Return to Transfer Home screen on back press from secondary destinations
    BackHandler(enabled = currentDestination != UchqurDestination.TRANSFER) {
        currentDestination = UchqurDestination.TRANSFER
    }

    // Real Accelerometer Shake-to-Connect lifecycle binding
    DisposableEffect(settings.shakeToConnect) {
        val detector = ShakeDetector(context) {
            triggerHapticPulse(context)
            viewModel.onPhoneShaken()
        }
        if (settings.shakeToConnect) detector.start()
        onDispose { detector.stop() }
    }

    // Automatic silent update check against built-in official version.json on launch
    LaunchedEffect(Unit) {
        viewModel.checkRemoteUpdate(silent = true)
    }

    // Display friendly Uyghur status/error messages via Snackbar
    LaunchedEffect(uiState.statusBanner, uiState.errorBanner) {
        val message = uiState.errorBanner ?: uiState.statusBanner
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearBanners()
        }
    }

    UchqurTheme(darkTheme = settings.darkMode) {
        UchqurAtmosphericBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            val isError = uiState.errorBanner != null
                            Snackbar(
                                snackbarData = data,
                                shape = RoundedCornerShape(18.dp),
                                containerColor = if (isError) AtlasCrimson else MaterialTheme.colorScheme.inverseSurface
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            ModernFloatingBottomDock(
                                currentDestination = currentDestination,
                                onSelect = { currentDestination = it }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                modifier = Modifier.testTag("side_nav_rail")
                            ) {
                                UchqurDestination.entries.forEach { dest ->
                                    val selected = currentDestination == dest
                                    val label = stringResource(dest.labelRes)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentDestination = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            Crossfade(
                                targetState = currentDestination,
                                animationSpec = tween(durationMillis = 220),
                                label = "nav_crossfade"
                            ) { destination ->
                                when (destination) {
                                    UchqurDestination.TRANSFER -> TransferScreen(
                                        uiState = uiState,
                                        peers = peers,
                                        transfers = transfers,
                                        viewModel = viewModel,
                                        onNavigateToShareQr = { currentDestination = UchqurDestination.SHARE_QR }
                                    )

                                    UchqurDestination.GROUP_CHAT -> GroupChatScreen(
                                        settings = settings,
                                        peers = peers,
                                        messages = chatMessages,
                                        viewModel = viewModel
                                    )

                                    UchqurDestination.PHONE_CLONE -> PhoneCloneScreen(
                                        uiState = uiState,
                                        viewModel = viewModel
                                    )

                                    UchqurDestination.SHARE_QR -> ShareAppQrScreen(
                                        uiState = uiState,
                                        onToggleHotspot = {
                                            if (uiState.hotspotInfo.isActive) {
                                                viewModel.stopLocalHotspot()
                                            } else {
                                                viewModel.startLocalHotspot()
                                            }
                                        },
                                        onRefreshNetwork = { silent -> viewModel.refreshNetworkAddress(silent = silent) },
                                        onShareApkViaSystem = { viewModel.shareOwnApkViaSystemSheet() }
                                    )

                                    UchqurDestination.SETTINGS -> SettingsScreen(
                                        settings = settings,
                                        uiState = uiState,
                                        viewModel = viewModel
                                    )
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.showSplash,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                UchqurSplashOverlay(onFinished = { viewModel.dismissSplash() })
            }

            uiState.updatePrompt?.let { prompt ->
                UpdatePromptDialog(
                    prompt = prompt,
                    downloadState = uiState.updateDownload,
                    onStartDownload = { viewModel.startInAppUpdateDownload() },
                    onCancelDownload = { viewModel.cancelInAppUpdateDownload() },
                    onInstallDownloaded = { viewModel.installDownloadedUpdate() },
                    onDismiss = { viewModel.dismissUpdatePrompt() }
                )
            }
        }
    }
}

/**
 * Sleek floating glassmorphic pill dock respecting system navigation bar insets.
 */
@Composable
private fun ModernFloatingBottomDock(
    currentDestination: UchqurDestination,
    onSelect: (UchqurDestination) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bottom_nav_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                UchqurDestination.entries.forEach { dest ->
                    val selected = currentDestination == dest
                    val label = stringResource(dest.labelRes)
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "nav_scale_${dest.route}"
                    )
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(200),
                        label = "nav_pill_${dest.route}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(200),
                        label = "nav_color_${dest.route}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillColor)
                            .clickable(role = Role.Tab, onClick = { onSelect(dest) })
                            .minimumInteractiveComponentSize()
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                            .testTag(dest.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(22.dp)
                                .scale(iconScale)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun UpdatePromptDialog(
    prompt: UpdatePromptInfo,
    downloadState: UpdateDownloadState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onDismiss: () -> Unit
) {
    val canDismiss = !prompt.forceUpdate && !downloadState.isDownloading
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Automatically resume APK installation when returning from Android's "Allow from this source" settings
    DisposableEffect(lifecycleOwner, downloadState.needsInstallPermission, downloadState.isCompleted) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                downloadState.needsInstallPermission &&
                downloadState.isCompleted &&
                (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls())
            ) {
                onInstallDownloaded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (downloadState.progressPercent.coerceIn(0, 100)) / 100f,
        animationSpec = tween(durationMillis = 180),
        label = "in_app_update_progress"
    )

    Dialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .testTag("in_app_update_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                UyghurStarEmblem(size = 62.dp)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (prompt.forceUpdate) {
                            "مۇھىم نەشىر يېڭىلاش (v${prompt.latestVersionName})"
                        } else {
                            "يېڭى نەشرى تېپىلدى (v${prompt.latestVersionName})"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "مەنبە: ${prompt.sourceLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                UyghurAtlasRibbon(height = 5.dp)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ھازىرقى: v${prompt.currentVersionName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "يېڭى: v${prompt.latestVersionName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                val releaseLines = remember(prompt.releaseNotes) {
                    prompt.releaseNotes
                        .lines()
                        .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                        .filter { it.isNotEmpty() }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (releaseLines.isEmpty()) {
                            Text(
                                text = prompt.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        } else {
                            releaseLines.forEach { note ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 8.dp)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live 1%–100% In-App Download Progress Section
                if (downloadState.isDownloading || downloadState.isCompleted) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (downloadState.isCompleted) {
                            EmeraldOffline.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (downloadState.isCompleted) {
                                EmeraldOffline.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("in_app_update_progress_panel")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (downloadState.isCompleted) {
                                            Icons.Filled.CheckCircle
                                        } else {
                                            Icons.Filled.Download
                                        },
                                        contentDescription = null,
                                        tint = if (downloadState.isCompleted) {
                                            EmeraldOffline
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (downloadState.isCompleted) {
                                            "چۈشۈرۈش تاماملاندى!"
                                        } else {
                                            "ئەپ ئىچىدە چۈشۈرۈلۈۋاتىدۇ…"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (downloadState.isCompleted) {
                                            EmeraldOffline
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                }
                                Text(
                                    text = "${downloadState.progressPercent}%",
                                    fontFamily = TechMonoFont,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (downloadState.isCompleted) {
                                        EmeraldOffline
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.testTag("in_app_update_percent_text")
                                )
                            }

                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                color = if (downloadState.isCompleted) {
                                    EmeraldOffline
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                trackColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(99.dp))
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val sizeText = if (downloadState.totalBytes > 0L) {
                                    "${ChecksumUtil.formatBytes(downloadState.downloadedBytes)} / ${ChecksumUtil.formatBytes(downloadState.totalBytes)}"
                                } else if (downloadState.downloadedBytes > 0L) {
                                    ChecksumUtil.formatBytes(downloadState.downloadedBytes)
                                } else {
                                    "ئۇلىنىۋاتىدۇ…"
                                }
                                Text(
                                    text = sizeText,
                                    fontFamily = TechMonoFont,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        textDirection = if (downloadState.downloadedBytes > 0L || downloadState.totalBytes > 0L) {
                                            TextDirection.Ltr
                                        } else {
                                            TextDirection.Content
                                        }
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (downloadState.speedBytesPerSec > 0L && downloadState.isDownloading) {
                                    Text(
                                        text = ChecksumUtil.formatSpeed(downloadState.speedBytesPerSec.toDouble()),
                                        fontFamily = TechMonoFont,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            textDirection = TextDirection.Ltr
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (downloadState.needsInstallPermission) {
                                Text(
                                    text = "تەڭشەكتىن «بۇ مەنبەدىن ئەپ قاچىلاش» رۇخسىتىنى ياقىپ قايتىپ كېلىپ، تۆۋەندىكى «ھازىر قاچىلاش» نى بېسىڭ.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            } else if (downloadState.isCompleted) {
                                Text(
                                    text = "ھۆججەت Download/Uchkur/Apps غا ساقلاندى. ئەگەر كونا نۇسخا بىلەن توقۇنۇش چىقسا، كونا ئەپنى بىر قېتىم ئۆچۈرۈپ شۇ يەردىن قاچىلاڭ.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!downloadState.errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AtlasCrimson.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AtlasCrimson.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = downloadState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = AtlasCrimson,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        downloadState.isDownloading -> {
                            OutlinedButton(
                                onClick = onCancelDownload,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("cancel_app_update_button")
                            ) {
                                Text("چۈشۈرۈشنى توختىتىش", color = AtlasCrimson)
                            }
                        }
                        downloadState.isCompleted -> {
                            if (!prompt.forceUpdate) {
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("dismiss_app_update_button")
                                ) {
                                    Text("كېيىنرەك")
                                }
                            }
                            Button(
                                onClick = onInstallDownloaded,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldOffline,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("install_downloaded_update_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("ھازىر قاچىلاش", fontWeight = FontWeight.Bold)
                            }
                        }
                        else -> {
                            if (!prompt.forceUpdate) {
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("dismiss_app_update_button")
                                ) {
                                    Text("كېيىنرەك")
                                }
                            }
                            Button(
                                onClick = onStartDownload,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("confirm_app_update_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (downloadState.errorMessage != null) "قايتا سىناش" else "يېڭىلاش",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun triggerHapticPulse(context: Context) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(90, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(90)
            }
        }
    }
}
