package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.local.ChatMessageEntity
import com.example.data.local.LocalLogger
import com.example.data.local.TransferRecordEntity
import com.example.data.local.UchqurDatabase
import com.example.data.local.UserPreferencesStore
import com.example.data.local.UserSettings
import com.example.data.repository.UchqurRepository
import com.example.device.ApkExtractor
import com.example.device.ChecksumUtil
import com.example.device.InstalledAppInfo
import com.example.device.PhoneCloneManager
import com.example.device.ReceivedFileStorage
import com.example.device.VoiceMessageCodec
import com.example.network.DiscoveredPeer
import com.example.network.HotspotController
import com.example.network.HotspotInfo
import com.example.network.LocalNetworkUtils
import com.example.network.SharedFileItem
import com.example.network.TransferClient
import com.example.network.UchqurHttpServer
import com.example.network.UdpDiscoveryService
import com.example.version.UpdateDownloadState
import com.example.version.UpdatePromptInfo
import com.example.version.VersionControlManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

enum class TransferSearchMode {
    IDLE,
    SENDING,
    RECEIVING
}

data class UchqurUiState(
    val serverRunning: Boolean = false,
    val localIp: String = "127.0.0.1",
    val serverPort: Int = 8787,
    val searchMode: TransferSearchMode = TransferSearchMode.IDLE,
    val hotspotInfo: HotspotInfo = HotspotInfo(),
    val sharedQueue: List<SharedFileItem> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val ownApkSizeBytes: Long = 0L,
    val ownApkSha256: String = "",
    val activeTransferLabel: String? = null,
    val activeTransferProgress: Float = 0f,
    val selectedPeerId: String? = null,
    val shakePulseCount: Int = 0,
    val statusBanner: String? = null,
    val errorBanner: String? = null,
    val recentLogs: List<String> = emptyList(),
    val cloneContactsReady: Boolean = false,
    val cloneContactsCount: Int = 0,
    val updatePrompt: UpdatePromptInfo? = null,
    val updateDownload: UpdateDownloadState = UpdateDownloadState(),
    val checkingUpdate: Boolean = false,
    val showSplash: Boolean = true
) {
    val portalUrl: String get() = "http://$localIp:$serverPort"
    val apkInstallUrl: String get() = "http://$localIp:$serverPort/install"
    val apkDownloadUrl: String get() = "http://$localIp:$serverPort/download/uchqur.apk"
}

@OptIn(ExperimentalCoroutinesApi::class)
class UchqurViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val logger = LocalLogger(appContext.filesDir)
    private val database = UchqurDatabase.getInstance(appContext)
    private val prefs = UserPreferencesStore(appContext)
    private val repository = UchqurRepository(appContext, database.uchqurDao(), prefs, logger)
    private val hotspotController = HotspotController(appContext, logger)

    val settings: StateFlow<UserSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = UserSettings()
    )

    val transfers: StateFlow<List<TransferRecordEntity>> = repository.transfersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val chatMessages: StateFlow<List<ChatMessageEntity>> = settings
        .flatMapLatest { repository.observeChat(it.groupRoomName) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _uiState = MutableStateFlow(UchqurUiState())
    val uiState: StateFlow<UchqurUiState> = _uiState.asStateFlow()

    @Volatile
    private var cachedOwnApk: Pair<File, String>? = null
    private var updateDownloadJob: Job? = null

    private val httpServer = UchqurHttpServer(
        receiveDir = File(appContext.filesDir, "received"),
        logger = logger,
        deviceNameProvider = { settings.value.deviceName },
        groupNameProvider = { settings.value.groupRoomName },
        apkProvider = { cachedOwnApk },
        onFileReceived = { event ->
            viewModelScope.launch {
                val saved = ReceivedFileStorage.saveToPublicUchkurFolder(
                    context = appContext,
                    sourceFile = event.file,
                    fileName = event.fileName
                )
                repository.recordTransfer(
                    TransferRecordEntity(
                        fileName = event.fileName,
                        fileSizeBytes = event.sizeBytes,
                        mimeType = saved.mimeType,
                        direction = "RECEIVED",
                        peerName = event.peerName,
                        sha256 = event.sha256,
                        speedMbps = event.speedMbps,
                        status = "COMPLETED",
                        localPath = saved.uriOrPath
                    )
                )
                showStatus(
                    "«${event.fileName}» قوبۇل قىلىندى → Download/${saved.displayPath} (${ChecksumUtil.formatBytes(event.sizeBytes)})"
                )
            }
        },
        onChatReceived = { event ->
            viewModelScope.launch {
                repository.insertChatMessage(
                    ChatMessageEntity(
                        roomName = settings.value.groupRoomName,
                        senderName = event.senderName,
                        senderIp = event.senderIp,
                        content = event.content,
                        isMine = false,
                        timestampMs = event.timestampMs
                    )
                )
            }
        }
    )

    private val discoveryService = UdpDiscoveryService(
        logger = logger,
        deviceNameProvider = { settings.value.deviceName },
        groupNameProvider = { settings.value.groupRoomName },
        httpPortProvider = { httpServer.boundPort },
        roleProvider = {
            when (_uiState.value.searchMode) {
                TransferSearchMode.SENDING -> "SENDER"
                TransferSearchMode.RECEIVING -> "RECEIVER"
                TransferSearchMode.IDLE -> "IDLE"
            }
        }
    )

    private var activeSearchJob: Job? = null
    private var dismissedVersionCode: Int = 0
    private var manuallyDisconnectedPeer: Boolean = false

    val discoveredPeers: StateFlow<List<DiscoveredPeer>> = discoveryService.peers

    init {
        startOfflineServices()
        loadApkAndApps()
        refreshLogs()
        observeLanPeerVersions()
    }

    private fun observeLanPeerVersions() {
        viewModelScope.launch {
            discoveredPeers.collect { peerList ->
                // Keep live connected peer indicator in sync when devices discover/leave each other
                val currentSelected = _uiState.value.selectedPeerId
                val stillPresent = currentSelected != null && peerList.any { it.id == currentSelected }
                if (peerList.isEmpty()) {
                    manuallyDisconnectedPeer = false
                    if (currentSelected != null) {
                        _uiState.update { it.copy(selectedPeerId = null) }
                    }
                } else if (!stillPresent) {
                    if (!manuallyDisconnectedPeer) {
                        val firstPeer = peerList.first()
                        _uiState.update { it.copy(selectedPeerId = firstPeer.id) }
                    } else if (currentSelected != null) {
                        _uiState.update { it.copy(selectedPeerId = null) }
                    }
                }

                val newerPeer = peerList.firstOrNull { peer ->
                    peer.versionCode > dismissedVersionCode &&
                        VersionControlManager.isNewerVersion(peer.versionCode, peer.versionName)
                }
                if (newerPeer != null && _uiState.value.updatePrompt == null) {
                    val prompt = VersionControlManager.fromLanPeer(
                        peerDeviceName = newerPeer.deviceName,
                        peerIp = newerPeer.ipAddress,
                        peerPort = newerPeer.httpPort,
                        peerVersionCode = newerPeer.versionCode,
                        peerVersionName = newerPeer.versionName
                    )
                    if (prompt != null) {
                        _uiState.update { it.copy(updatePrompt = prompt) }
                        logger.info("VersionControl", "يەرلىك توردىن يېڭى نەشىر بايقالدى: v${prompt.latestVersionName}")
                    }
                }
            }
        }
    }

    fun dismissSplash() {
        _uiState.update { it.copy(showSplash = false) }
    }

    private fun startOfflineServices() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val port = httpServer.start(settings.value.serverPort)
                val ip = LocalNetworkUtils.getLocalIpv4Address()
                discoveryService.start()
                _uiState.update {
                    it.copy(
                        serverRunning = true,
                        localIp = ip,
                        serverPort = port
                    )
                }
            }.onFailure { ex ->
                logger.error("Init", "يەرلىك مۇلازىمېتىر قوزغىلىش خاتالىقى", ex)
                showError("يەرلىك مۇلازىمېتىر قوزغىلالمىدى. Wi-Fi نى تەكشۈرۈپ قايتا سىناڭ.")
            }
        }
    }

    fun toggleServer() {
        viewModelScope.launch(Dispatchers.IO) {
            if (httpServer.isRunning) {
                httpServer.stop()
                discoveryService.stop()
                _uiState.update { it.copy(serverRunning = false) }
                showStatus("يەرلىك مۇلازىمېتىر تاقالدى")
            } else {
                val port = httpServer.start(settings.value.serverPort)
                val ip = LocalNetworkUtils.getLocalIpv4Address()
                discoveryService.start()
                _uiState.update { it.copy(serverRunning = true, localIp = ip, serverPort = port) }
                showStatus("يەرلىك مۇلازىمېتىر قوزغىتىلدى ($ip:$port)")
            }
        }
    }

    fun refreshNetworkAddress(silent: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            if (!httpServer.isRunning) {
                runCatching {
                    val port = httpServer.start(settings.value.serverPort)
                    discoveryService.start()
                    _uiState.update { it.copy(serverRunning = true, serverPort = port) }
                }
            }
            if (cachedOwnApk == null) {
                val apk = ApkExtractor.getOwnApkWithChecksum(appContext)
                if (apk != null) {
                    cachedOwnApk = apk
                    _uiState.update {
                        it.copy(
                            ownApkSizeBytes = apk.first.length(),
                            ownApkSha256 = apk.second
                        )
                    }
                }
            }
            val ip = LocalNetworkUtils.getLocalIpv4Address()
            _uiState.update { it.copy(localIp = ip) }
            if (!silent) {
                discoveryService.triggerShakeBurst()
                showStatus("يەرلىك تور ئادرېسى يېڭىلاندى: $ip")
            }
        }
    }

    fun shareOwnApkViaSystemSheet() {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val apkInfo = cachedOwnApk ?: ApkExtractor.getOwnApkWithChecksum(appContext)
                    ?: error("ئەپ APK ھۆججىتى تېپىلمىدى")
                cachedOwnApk = apkInfo
                val shareDir = File(appContext.cacheDir, "apks").apply { mkdirs() }
                val outApk = File(shareDir, "Uchqur-v${BuildConfig.VERSION_NAME}.apk")
                if (!outApk.exists() || outApk.length() != apkInfo.first.length()) {
                    apkInfo.first.copyTo(outApk, overwrite = true)
                }
                val contentUri = FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    outApk
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/vnd.android.package-archive"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_SUBJECT, "ئۇچقۇر (Uchqur) v${BuildConfig.VERSION_NAME}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, "«ئۇچقۇر» ئەپىنى 0 ئېقىم بىلەن يوللاش").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                withContext(Dispatchers.Main) {
                    appContext.startActivity(chooser)
                }
            }.onFailure {
                showError("ئەپنى سىستېما ئارقىلىق يوللىغىلى بولمىدى.")
            }
        }
    }

    fun startSearching(mode: TransferSearchMode) {
        if (mode == TransferSearchMode.IDLE) {
            stopSearching()
            return
        }
        activeSearchJob?.cancel()
        if (!httpServer.isRunning) {
            startOfflineServices()
        }
        _uiState.update {
            it.copy(
                searchMode = mode,
                statusBanner = if (mode == TransferSearchMode.SENDING) {
                    "يوللاش ھالىتى: ئەتراپتىكى قوبۇل قىلغۇچى ئۈسكۈنىلەر ئىزدەلمەكتە…"
                } else {
                    "قوبۇل قىلىش ھالىتى: ئەتراپتىكى يوللىغۇچى ئۈسكۈنىلەر ئىزدەلمەكتە…"
                },
                errorBanner = null
            )
        }
        logger.info("SearchMode", "ئىزدەش ھالىتى باشلاندى: $mode")
        activeSearchJob = viewModelScope.launch(Dispatchers.IO) {
            val ip = LocalNetworkUtils.getLocalIpv4Address()
            _uiState.update { it.copy(localIp = ip) }
            discoveryService.start()
            while (isActive && _uiState.value.searchMode == mode) {
                discoveryService.broadcastSearchPulse()
                delay(1_400)
            }
        }
    }

    fun stopSearching() {
        activeSearchJob?.cancel()
        activeSearchJob = null
        _uiState.update { it.copy(searchMode = TransferSearchMode.IDLE) }
    }

    fun startLocalHotspot() {
        hotspotController.startLocalHotspot(
            onResult = { info ->
                val ip = LocalNetworkUtils.getLocalIpv4Address()
                _uiState.update { it.copy(hotspotInfo = info, localIp = ip) }
                if (info.isActive) showStatus("تورسىز Wi-Fi قىزىق نۇقتىسى ئوچۇق: ${info.ssid}")
            },
            onError = { msg -> showError(msg) }
        )
    }

    fun stopLocalHotspot() {
        hotspotController.stopHotspot()
        _uiState.update { it.copy(hotspotInfo = HotspotInfo(isActive = false)) }
        showStatus("قىزىق نۇقتا تاقالدى")
    }

    fun onPhoneShaken() {
        if (!settings.value.shakeToConnect) return
        discoveryService.triggerShakeBurst()
        _uiState.update {
            it.copy(
                shakePulseCount = it.shakePulseCount + 1,
                statusBanner = "سىلكىش بايقالدى! ئەتراپتىكى «ئۇچقۇر» ئۈسكۈنىلىرى ئىزدەلمەكتە…"
            )
        }
        logger.info("Shake", "تېلېفون سىلكىش بايقالدى — تېز ئۇلىنىش سىگنالى ئەۋەتىلدى")
    }

    fun selectPeer(peerId: String?) {
        manuallyDisconnectedPeer = (peerId == null)
        _uiState.update { it.copy(selectedPeerId = peerId) }
        if (peerId != null) {
            val peerName = discoveredPeers.value.firstOrNull { it.id == peerId }?.deviceName
            if (!peerName.isNullOrBlank()) {
                showStatus("«$peerName» ئۈسكۈنىسىگە ئۇلاندى ✓")
            }
        }
    }

    fun disconnectSelectedPeer() {
        manuallyDisconnectedPeer = true
        _uiState.update { it.copy(selectedPeerId = null) }
        showStatus("ئۈسكۈنە ئۇلىنىشى ئۈزۈلدى")
    }

    fun connectManualPeer(rawAddress: String) {
        viewModelScope.launch {
            val cleaned = rawAddress.trim()
                .removePrefix("http://")
                .removePrefix("https://")
                .substringBefore('/')
            val host = cleaned.substringBefore(':')
            val port = cleaned.substringAfter(':', "8787").toIntOrNull() ?: 8787
            if (!LocalNetworkUtils.isPrivateLanHost(host)) {
                showError("پەقەت يەرلىك تور IP ئادرېسى (مەسىلەن: 192.168.43.1:8787) كىرگۈزۈڭ.")
                return@launch
            }
            val result = TransferClient.fetchPeerInfo(host, port)
            result.onSuccess { info ->
                discoveryService.addManualPeer(
                    ip = host,
                    port = port,
                    name = info.deviceName,
                    group = info.groupName,
                    versionCode = info.versionCode,
                    versionName = info.versionName
                )
                val lanUpdate = VersionControlManager.fromLanPeer(
                    peerDeviceName = info.deviceName,
                    peerIp = host,
                    peerPort = port,
                    peerVersionCode = info.versionCode,
                    peerVersionName = info.versionName,
                    peerApkSha256 = info.apkSha256
                )
                manuallyDisconnectedPeer = false
                _uiState.update {
                    it.copy(
                        selectedPeerId = "$host:$port",
                        updatePrompt = lanUpdate ?: it.updatePrompt
                    )
                }
                showStatus("«${info.deviceName}» غا مۇۋەپپەقىيەتلىك ئۇلاندى!")
            }.onFailure {
                // Still allow adding the LAN peer so user can send when peer opens server
                discoveryService.addManualPeer(host, port, "ئۈسكۈنە ($host)", settings.value.groupRoomName)
                showError("ئۈسكۈنىگە ئۇلىنالمىدى. ئىككى تېلېفوننىڭ ئوخشاش Wi-Fi ياكى قىزىق نۇقتىدا ئىكەنلىكىنى تەكشۈرۈڭ.")
            }
        }
    }

    fun shareUris(uris: List<Uri>, sendDirectlyToSelectedPeer: Boolean = true) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val targetPeer = if (sendDirectlyToSelectedPeer) {
                discoveredPeers.value.firstOrNull { it.id == _uiState.value.selectedPeerId }
            } else {
                null
            }
            for (uri in uris) {
                val (name, size) = queryUriMetadata(uri)
                val mime = appContext.contentResolver.getType(uri) ?: "application/octet-stream"
                val sha = runCatching {
                    appContext.contentResolver.openInputStream(uri)?.use { ChecksumUtil.sha256(it) } ?: ""
                }.getOrDefault("")
                val item = SharedFileItem(
                    id = UUID.randomUUID().toString().take(10),
                    name = name,
                    sizeBytes = size,
                    mimeType = mime,
                    sha256 = sha,
                    openStream = { appContext.contentResolver.openInputStream(uri) }
                )
                httpServer.registerSharedFile(item)
                _uiState.update { it.copy(sharedQueue = httpServer.getSharedFiles()) }

                if (targetPeer != null && size > 0L) {
                    _uiState.update { it.copy(activeTransferLabel = name, activeTransferProgress = 0.05f) }
                    val stream = appContext.contentResolver.openInputStream(uri)
                    if (stream != null) {
                        val res = stream.use { s ->
                            TransferClient.sendFileStream(
                                host = targetPeer.ipAddress,
                                port = targetPeer.httpPort,
                                fileName = name,
                                contentLength = size,
                                senderDeviceName = settings.value.deviceName,
                                inputStream = s,
                                onProgress = { p ->
                                    _uiState.update { it.copy(activeTransferProgress = p) }
                                }
                            )
                        }
                        res.onSuccess { sent ->
                            repository.recordTransfer(
                                TransferRecordEntity(
                                    fileName = sent.fileName,
                                    fileSizeBytes = sent.bytesSent,
                                    mimeType = mime,
                                    direction = "SENT",
                                    peerName = targetPeer.deviceName,
                                    sha256 = sent.sha256,
                                    speedMbps = sent.speedMbps,
                                    status = "COMPLETED",
                                    localPath = uri.toString()
                                )
                            )
                            showStatus("«${sent.fileName}» يوللاندى (${ChecksumUtil.formatSpeed(sent.speedMbps * 1024 * 1024)})")
                        }.onFailure {
                            showError("«$name» نى بىۋاسىتە يوللىغىلى بولمىدى، ئەمما يەرلىك ھەمبەھىر تىزىملىكىگە قوشۇلدى.")
                        }
                    }
                    _uiState.update { it.copy(activeTransferLabel = null, activeTransferProgress = 0f) }
                } else {
                    repository.recordTransfer(
                        TransferRecordEntity(
                            fileName = name,
                            fileSizeBytes = size,
                            mimeType = mime,
                            direction = "SENT",
                            peerName = "گۇرۇپپا / تور كۆرگۈچ",
                            sha256 = sha,
                            speedMbps = 0.0,
                            status = "COMPLETED",
                            localPath = uri.toString()
                        )
                    )
                    showStatus("«$name» ھەمبەھىر تىزىملىكىگە قوشۇلدى — باشقا ئۈسكۈنىلەر دەرھال چۈشۈرەلەيدۇ")
                }
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = ApkExtractor.listShareableApps(appContext)
            _uiState.update { it.copy(installedApps = apps) }
        }
    }

    fun openReceivedFile(record: TransferRecordEntity) {
        if (record.localPath.isBlank()) {
            showError("بۇ ھۆججەتنىڭ يەرلىك ئورنى تېپىلمىدى.")
            return
        }
        val opened = ReceivedFileStorage.openSavedFile(appContext, record.localPath, record.mimeType)
        if (!opened) {
            showError("بۇ ھۆججەتنى ئاچىدىغان ئەپ تېپىلمىدى. ھۆججەت باشقۇرغۇچتىن Download/Uchkur فولدىرىنى كۆرۈڭ.")
        }
    }

    fun saveReceivedFileToUri(record: TransferRecordEntity, targetUri: Uri) {
        viewModelScope.launch {
            val res = ReceivedFileStorage.copySavedFileToUri(appContext, record.localPath, targetUri)
            res.onSuccess {
                showStatus("«${record.fileName}» تېلېفونغا مۇۋەپپەقىيەتلىك ساقلاندى!")
            }.onFailure { ex ->
                showError(ex.message ?: "ھۆججەتنى ساقلاش مەغلۇپ بولدى.")
            }
        }
    }

    fun shareInstalledApp(app: InstalledAppInfo) {
        shareInstalledApps(listOf(app))
    }

    fun shareInstalledApps(apps: List<InstalledAppInfo>) {
        if (apps.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val targetPeer = discoveredPeers.value.firstOrNull { it.id == _uiState.value.selectedPeerId }
            var successCount = 0

            for (app in apps) {
                val file = File(app.apkPath)
                if (!file.exists()) continue
                val sha = ChecksumUtil.sha256(file)
                val safeFileName = ChecksumUtil.sanitizeFilename("${app.label}.apk")
                val item = SharedFileItem(
                    id = "apk_${app.packageName.hashCode().toUInt()}",
                    name = safeFileName,
                    sizeBytes = file.length(),
                    mimeType = "application/vnd.android.package-archive",
                    sha256 = sha,
                    openStream = { file.inputStream().buffered(64 * 1024) }
                )
                httpServer.registerSharedFile(item)
                _uiState.update { it.copy(sharedQueue = httpServer.getSharedFiles()) }

                if (targetPeer != null && file.length() > 0L) {
                    _uiState.update { it.copy(activeTransferLabel = safeFileName, activeTransferProgress = 0.05f) }
                    val res = file.inputStream().buffered(64 * 1024).use { stream ->
                        TransferClient.sendFileStream(
                            host = targetPeer.ipAddress,
                            port = targetPeer.httpPort,
                            fileName = safeFileName,
                            contentLength = file.length(),
                            senderDeviceName = settings.value.deviceName,
                            inputStream = stream,
                            onProgress = { p ->
                                _uiState.update { it.copy(activeTransferProgress = p) }
                            }
                        )
                    }
                    res.onSuccess { sent ->
                        repository.recordTransfer(
                            TransferRecordEntity(
                                fileName = sent.fileName,
                                fileSizeBytes = sent.bytesSent,
                                mimeType = "application/vnd.android.package-archive",
                                direction = "SENT",
                                peerName = targetPeer.deviceName,
                                sha256 = sent.sha256,
                                speedMbps = sent.speedMbps,
                                status = "COMPLETED",
                                localPath = file.absolutePath
                            )
                        )
                    }.onFailure {
                        repository.recordTransfer(
                            TransferRecordEntity(
                                fileName = safeFileName,
                                fileSizeBytes = file.length(),
                                mimeType = "application/vnd.android.package-archive",
                                direction = "SENT",
                                peerName = "گۇرۇپپا / تور كۆرگۈچ",
                                sha256 = sha,
                                speedMbps = 0.0,
                                status = "COMPLETED",
                                localPath = file.absolutePath
                            )
                        )
                    }
                    _uiState.update { it.copy(activeTransferLabel = null, activeTransferProgress = 0f) }
                } else {
                    repository.recordTransfer(
                        TransferRecordEntity(
                            fileName = safeFileName,
                            fileSizeBytes = file.length(),
                            mimeType = "application/vnd.android.package-archive",
                            direction = "SENT",
                            peerName = "گۇرۇپپا / كۆچۈرۈش",
                            sha256 = sha,
                            speedMbps = 0.0,
                            status = "COMPLETED",
                            localPath = file.absolutePath
                        )
                    )
                }
                successCount++
            }

            if (successCount == 1) {
                showStatus("«${apps.first().label}» ئەپى يوللاشقا تەييارلاندى (SHA-256 دەلىللەندى)")
            } else if (successCount > 1) {
                showStatus("$successCount ئەپ يوللاشقا تەييارلاندى (SHA-256 دەلىللەندى)")
            } else {
                showError("تاللانغان ئەپنىڭ APK ھۆججىتى تېپىلمىدى.")
            }
        }
    }

    fun prepareCloneContacts() {
        viewModelScope.launch {
            val dir = File(appContext.filesDir, "exports")
            val result = PhoneCloneManager.exportContactsToVcf(appContext, dir)
            result.onSuccess { exported ->
                val item = SharedFileItem(
                    id = "clone_contacts",
                    name = exported.file.name,
                    sizeBytes = exported.file.length(),
                    mimeType = "text/vcard",
                    sha256 = exported.sha256,
                    openStream = { exported.file.inputStream().buffered(64 * 1024) }
                )
                httpServer.registerSharedFile(item)
                _uiState.update {
                    it.copy(
                        sharedQueue = httpServer.getSharedFiles(),
                        cloneContactsReady = true,
                        cloneContactsCount = exported.count
                    )
                }
                showStatus("${exported.count} ئالاقىداش vCard بوغچىسىغا قوشۇلدى")
            }.onFailure {
                showError("ئالاقىداشلارنى ئوقۇش ئۈچۈن ئالاقىداش ھوقۇقىغا رۇخسەت بېرىڭ.")
            }
        }
    }

    fun sendChatMessage(content: String) {
        val text = content.trim()
        if (text.isEmpty()) return
        viewModelScope.launch {
            val currentSettings = settings.value
            val now = System.currentTimeMillis()
            repository.insertChatMessage(
                ChatMessageEntity(
                    roomName = currentSettings.groupRoomName,
                    senderName = currentSettings.deviceName,
                    senderIp = _uiState.value.localIp,
                    content = text,
                    isMine = true,
                    timestampMs = now
                )
            )
            httpServer.appendLocalChat(currentSettings.deviceName, text, now)
            // Broadcast to all discovered LAN peers in the group
            discoveredPeers.value.forEach { peer ->
                launch(Dispatchers.IO) {
                    TransferClient.sendChatMessage(
                        host = peer.ipAddress,
                        port = peer.httpPort,
                        senderName = currentSettings.deviceName,
                        content = text
                    )
                }
            }
        }
    }

    fun sendVoiceMessage(audioFile: File, durationSec: Int) {
        if (!audioFile.exists() || audioFile.length() <= 0L) return
        viewModelScope.launch {
            val currentSettings = settings.value
            val now = System.currentTimeMillis()
            val safeDuration = durationSec.coerceIn(1, 3600)
            val encoded = VoiceMessageCodec.encode(safeDuration, audioFile.absolutePath)
            repository.insertChatMessage(
                ChatMessageEntity(
                    roomName = currentSettings.groupRoomName,
                    senderName = currentSettings.deviceName,
                    senderIp = _uiState.value.localIp,
                    content = encoded,
                    isMine = true,
                    timestampMs = now
                )
            )
            httpServer.appendLocalChat(currentSettings.deviceName, encoded, now)
            discoveredPeers.value.forEach { peer ->
                launch(Dispatchers.IO) {
                    TransferClient.sendVoiceMessage(
                        host = peer.ipAddress,
                        port = peer.httpPort,
                        senderName = currentSettings.deviceName,
                        durationSec = safeDuration,
                        audioFile = audioFile
                    )
                }
            }
            logger.info("VoiceChat", "ئاۋازلىق ئۇچۇر يوللاندى (${safeDuration}s)")
        }
    }

    fun updateDeviceName(name: String) {
        viewModelScope.launch {
            repository.updateDeviceName(name)
            showStatus("ئۈسكۈنە نامى ساقلاندى")
        }
    }

    fun updateGroupRoom(room: String) {
        viewModelScope.launch {
            repository.updateGroupRoom(room)
            showStatus("گۇرۇپپا نامى يېڭىلاندى")
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.setDarkMode(enabled) }
    }

    fun setShakeToConnect(enabled: Boolean) {
        viewModelScope.launch { repository.setShakeToConnect(enabled) }
    }

    fun updateManifestUrl(url: String) {
        viewModelScope.launch {
            if (url.isNotBlank() && !VersionControlManager.isAllowedManifestUrl(url)) {
                showError("پەقەت ئىشەنچلىك HTTPS نەشىر مەنبەسى (version.json) قوبۇل قىلىنىدۇ.")
                return@launch
            }
            repository.updateManifestUrl(url)
            showStatus("نەشىر مەنبە ئادرېسى ساقلاندى")
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoCheckUpdates(enabled) }
    }

    fun checkRemoteUpdate(customUrl: String? = null, silent: Boolean = false) {
        val url = (customUrl?.takeIf { it.isNotBlank() } ?: VersionControlManager.OFFICIAL_MANIFEST_URL).trim()
        if (url.isEmpty()) return
        if (!silent) {
            dismissedVersionCode = 0
        }
        viewModelScope.launch {
            _uiState.update { it.copy(checkingUpdate = true) }
            val result = VersionControlManager.fetchRemoteManifest(url)
            _uiState.update { it.copy(checkingUpdate = false) }
            result.onSuccess { prompt ->
                if (prompt != null && (!silent || prompt.latestVersionCode > dismissedVersionCode)) {
                    _uiState.update { it.copy(updatePrompt = prompt) }
                    logger.info("VersionControl", "يېڭى نەشىر تېپىلدى: v${prompt.latestVersionName}")
                } else if (!silent) {
                    showStatus("سىز ھازىر ئەڭ يېڭى نەشرىنى ئىشلىتىۋاتىسىز!")
                }
            }.onFailure { ex ->
                logger.warn("VersionControl", "نەشىر تەكشۈرۈش مەغلۇپ بولدى: ${ex.message}")
                if (!silent) {
                    showError(ex.message ?: "نەشىر تەكشۈرۈش مەغلۇپ بولدى. تور ئۇلىنىشىڭىزنى تەكشۈرۈڭ.")
                }
            }
        }
    }

    fun startInAppUpdateDownload() {
        val prompt = _uiState.value.updatePrompt ?: return
        if (_uiState.value.updateDownload.isDownloading) return

        updateDownloadJob?.cancel()
        _uiState.update {
            it.copy(
                updateDownload = UpdateDownloadState(
                    isDownloading = true,
                    progressPercent = 1,
                    totalBytes = prompt.packageSizeBytes
                )
            )
        }

        updateDownloadJob = viewModelScope.launch {
            val updatesDir = File(appContext.filesDir, "updates").apply { mkdirs() }
            // Clean up older update APKs so internal storage stays lean
            updatesDir.listFiles()?.forEach { old ->
                if (old.isFile && (old.name.endsWith(".apk") || old.name.endsWith(".part"))) {
                    runCatching { old.delete() }
                }
            }

            val result = VersionControlManager.downloadUpdateApk(
                prompt = prompt,
                updatesDir = updatesDir
            ) { pct, downloaded, total, speed ->
                _uiState.update { state ->
                    state.copy(
                        updateDownload = state.updateDownload.copy(
                            isDownloading = true,
                            progressPercent = pct,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            speedBytesPerSec = speed,
                            errorMessage = null
                        )
                    )
                }
            }

            result.onSuccess { apkFile ->
                val apkSize = apkFile.length()
                // Also copy into public Download/Uchkur/Apps WITHOUT deleting the installable local APK
                val publicCopy = runCatching {
                    ReceivedFileStorage.saveToPublicUchkurFolder(
                        context = appContext,
                        sourceFile = apkFile,
                        fileName = "Uchqur-v${prompt.latestVersionName}.apk",
                        deleteSource = false
                    )
                }.getOrNull()

                _uiState.update { state ->
                    state.copy(
                        updateDownload = state.updateDownload.copy(
                            isDownloading = false,
                            progressPercent = 100,
                            downloadedBytes = apkSize,
                            totalBytes = apkSize,
                            downloadedApkPath = apkFile.absolutePath,
                            publicApkUri = publicCopy?.uriOrPath,
                            errorMessage = null
                        )
                    )
                }
                logger.info("VersionControl", "يېڭىلاش APK تولۇق چۈشتى ($apkSize بايت)")
                installDownloadedUpdate()
            }.onFailure { ex ->
                if (ex is CancellationException) {
                    _uiState.update { it.copy(updateDownload = UpdateDownloadState()) }
                } else {
                    logger.warn("VersionControl", "ئەپ ئىچىدە يېڭىلاش چۈشۈرۈش مەغلۇپ بولدى: ${ex.message}")
                    _uiState.update { state ->
                        state.copy(
                            updateDownload = state.updateDownload.copy(
                                isDownloading = false,
                                errorMessage = ex.message ?: "چۈشۈرۈش مەغلۇپ بولدى، تورنى تەكشۈرۈپ قايتا سىناڭ."
                            )
                        )
                    }
                }
            }
        }
    }

    fun cancelInAppUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _uiState.update { it.copy(updateDownload = UpdateDownloadState()) }
    }

    fun installDownloadedUpdate() {
        val downloadState = _uiState.value.updateDownload
        val localFile = downloadState.downloadedApkPath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        val fallbackUri = downloadState.publicApkUri?.takeIf { it.startsWith("content://") }

        if (localFile == null && fallbackUri == null) {
            _uiState.update {
                it.copy(
                    updateDownload = UpdateDownloadState(
                        errorMessage = "چۈشۈرۈلگەن ھۆججەت تېپىلمىدى، قايتا چۈشۈرۈڭ."
                    )
                )
            }
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !appContext.packageManager.canRequestPackageInstalls()
        ) {
            _uiState.update {
                it.copy(
                    updateDownload = it.updateDownload.copy(
                        needsInstallPermission = true,
                        errorMessage = null
                    )
                )
            }
            runCatching {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${appContext.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(settingsIntent)
            }.onFailure {
                showError("تەڭشەكتىن «بۇ مەنبەدىن ئەپ قاچىلاش» رۇخسىتىنى ياقىڭ.")
            }
            return
        }

        runCatching {
            val contentUri = if (localFile != null) {
                FileProvider.getUriForFile(
                    appContext,
                    "${appContext.packageName}.fileprovider",
                    localFile
                )
            } else {
                Uri.parse(fallbackUri!!)
            }
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            _uiState.update {
                it.copy(
                    updateDownload = it.updateDownload.copy(
                        needsInstallPermission = false,
                        errorMessage = null
                    )
                )
            }
            appContext.startActivity(installIntent)
        }.onFailure { ex ->
            logger.warn("VersionControl", "قاچىلىغۇچنى ئېچىش مەغلۇپ بولدى: ${ex.message}")
            _uiState.update {
                it.copy(
                    updateDownload = it.updateDownload.copy(
                        errorMessage = "قاچىلاش كۆزنىكىنى ئاچقىلى بولمىدى: ${ex.message}"
                    )
                )
            }
        }
    }

    fun dismissUpdatePrompt() {
        val current = _uiState.value.updatePrompt ?: return
        if (current.forceUpdate || _uiState.value.updateDownload.isDownloading) return
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        dismissedVersionCode = current.latestVersionCode
        _uiState.update {
            it.copy(
                updatePrompt = null,
                updateDownload = UpdateDownloadState()
            )
        }
    }

    fun exportDataToUri(uri: Uri, asMarkdown: Boolean, passphrase: String? = null) {
        viewModelScope.launch {
            runCatching {
                val (content, sha) = if (asMarkdown) {
                    repository.exportMarkdown(settings.value.deviceName)
                } else {
                    repository.exportJson(settings.value.deviceName, passphrase)
                }
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("ھۆججەت يېزىش ئېقىمى ئېچىلمىدى")
                }
                showStatus("زاپاس مۇۋەپپەقىيەتلىك چىقىرىلدى! SHA-256: ${sha.take(12)}…")
                refreshLogs()
            }.onFailure {
                showError("سانلىق مەلۇماتنى چىقىرىش مەغلۇپ بولدى. قايتا سىناڭ.")
            }
        }
    }

    fun importDataFromUri(uri: Uri, passphrase: String? = null) {
        viewModelScope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.readText()
                        ?: error("ھۆججەت ئوقۇش مەغلۇپ بولدى")
                }
                val (tCount, mCount) = repository.importJson(text, passphrase)
                showStatus("$tCount يوللاش خاتىرىسى ۋە $mCount پاراڭ ئەسلىگە كەلتۈرۈلدى!")
                refreshLogs()
            }.onFailure { ex ->
                showError(ex.message ?: "زاپاس ھۆججەتنى ئەسلىگە كەلتۈرۈش مەغلۇپ بولدى.")
            }
        }
    }

    fun cleanWipeAll() {
        viewModelScope.launch {
            httpServer.clearSharedFiles()
            httpServer.clearChatFeed()
            repository.cleanWipeAllData()
            _uiState.update {
                it.copy(
                    sharedQueue = emptyList(),
                    recentLogs = emptyList(),
                    cloneContactsReady = false,
                    cloneContactsCount = 0
                )
            }
            showStatus("بارلىق يەرلىك سانلىق مەلۇمات، پاراڭ ۋە خاتىرىلەر پاكىز ئۆچۈرۈلدى")
        }
    }

    fun refreshLogs() {
        viewModelScope.launch(Dispatchers.IO) {
            val lines = logger.readRecentLines(60)
            _uiState.update { it.copy(recentLogs = lines) }
        }
    }

    fun clearBanners() {
        _uiState.update { it.copy(statusBanner = null, errorBanner = null) }
    }

    private fun showStatus(msg: String) {
        _uiState.update { it.copy(statusBanner = msg, errorBanner = null) }
    }

    private fun showError(msg: String) {
        _uiState.update { it.copy(errorBanner = msg, statusBanner = null) }
    }

    private fun loadApkAndApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apk = ApkExtractor.getOwnApkWithChecksum(appContext)
            cachedOwnApk = apk
            val apps = ApkExtractor.listShareableApps(appContext)
            _uiState.update {
                it.copy(
                    ownApkSizeBytes = apk?.first?.length() ?: 0L,
                    ownApkSha256 = apk?.second ?: "",
                    installedApps = apps
                )
            }
        }
    }

    private fun queryUriMetadata(uri: Uri): Pair<String, Long> {
        var name = "uchqur_${System.currentTimeMillis()}.bin"
        var size = -1L
        runCatching {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx)
                    }
                }
            }
        }
        return ChecksumUtil.sanitizeFilename(name) to size.coerceAtLeast(0L)
    }

    override fun onCleared() {
        super.onCleared()
        activeSearchJob?.cancel()
        updateDownloadJob?.cancel()
        hotspotController.stopHotspot()
        discoveryService.stop()
        httpServer.stop()
    }
}
