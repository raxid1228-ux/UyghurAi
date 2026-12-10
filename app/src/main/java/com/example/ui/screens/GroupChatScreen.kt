package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.ChatMessageEntity
import com.example.data.local.UserSettings
import com.example.device.VoiceMessageCodec
import com.example.device.VoiceMessagePlayer
import com.example.device.VoiceMessageRecorder
import com.example.network.DiscoveredPeer
import com.example.ui.components.ModernCard
import com.example.ui.components.UyghurAtlasRibbon
import com.example.ui.components.UyghurGeometricBackdrop
import com.example.ui.components.UyghurStarEmblem
import com.example.ui.theme.AtlasCrimson
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.TechMonoFont
import com.example.ui.theme.UyghurSkyBlue
import com.example.ui.viewmodel.UchqurViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GroupChatScreen(
    settings: UserSettings,
    peers: List<DiscoveredPeer>,
    messages: List<ChatMessageEntity>,
    viewModel: UchqurViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val recorder = remember(context) { VoiceMessageRecorder(context) }
    val player = remember { VoiceMessagePlayer() }
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var showEditRoomDialog by remember { mutableStateOf(false) }

    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var liveWaveBars by remember { mutableStateOf(List(10) { 0.16f }) }
    var playingFilePath by remember { mutableStateOf<String?>(null) }
    var voiceFeedback by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            recorder.stopAndDiscard()
            player.stop()
        }
    }

    // Auto-scroll smoothly to the latest message whenever new text or voice arrives
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            while (isRecording) {
                recordingSeconds = recorder.elapsedSeconds()
                val amp = recorder.getNormalizedAmplitude()
                liveWaveBars = liveWaveBars.drop(1) + amp
                delay(120)
            }
        } else {
            recordingSeconds = 0
            liveWaveBars = List(10) { 0.16f }
        }
    }

    val startVoiceRecording: () -> Unit = {
        player.stop()
        playingFilePath = null
        voiceFeedback = null
        recorder.startRecording()
            .onSuccess { isRecording = true }
            .onFailure {
                isRecording = false
                voiceFeedback = "مىكروفوننى قوزغىتىش مەغلۇپ بولدى. قايتا سىناڭ."
            }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceRecording()
        } else {
            voiceFeedback = "ئاۋازلىق پاراڭ ئۈچۈن مىكروفون رۇخسىتى كېرەك."
        }
    }

    val groupFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.shareUris(uris, sendDirectlyToSelectedPeer = false)
            viewModel.sendChatMessage("گۇرۇپپىغا ${uris.size} ھۆججەت ھەمبەھىرلەندى")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("group_chat_screen")
        ) {
            // Clean, balanced, non-overflowing Group Chat Header
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF061B3B), Color(0xFF0A397A), UyghurSkyBlue))
                        )
                ) {
                    UyghurGeometricBackdrop(modifier = Modifier.matchParentSize())
                    Column(modifier = Modifier.fillMaxWidth()) {
                        UyghurAtlasRibbon(height = 5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(23.dp)
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = settings.groupRoomName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldOffline)
                                    )
                                    Text(
                                        text = "تورسىز پاراڭ • ${peers.size + 1} ئەزا",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.9f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                IconButton(
                                    onClick = { showEditRoomDialog = true },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("edit_group_name_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = stringResource(R.string.group_name_label),
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional transient voice feedback hint
            AnimatedVisibility(visible = voiceFeedback != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AtlasCrimson.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, AtlasCrimson.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = voiceFeedback.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = AtlasCrimson,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Messages List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        ModernCard(
                            contentPadding = 24.dp,
                            modifier = Modifier.padding(top = 18.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                UyghurStarEmblem(size = 60.dp)
                                Text(
                                    text = stringResource(R.string.empty_chat),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "تۆۋەندىن يېزىپ ياكى مىكروفوننى بېسىپ تورسىز پاراڭلىشالايسىز",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val parsedVoice = remember(msg.content) { VoiceMessageCodec.parse(msg.content) }
                        val isPlayingThis = parsedVoice != null && playingFilePath == parsedVoice.filePath
                        ChatBubbleItem(
                            msg = msg,
                            isPlayingVoice = isPlayingThis,
                            onToggleVoicePlay = { filePath ->
                                voiceFeedback = null
                                player.togglePlay(
                                    filePath = filePath,
                                    onStateChanged = { active -> playingFilePath = active },
                                    onError = { err -> voiceFeedback = err }
                                )
                            }
                        )
                    }
                }
            }

            // Clean, Modern Messenger Composer (Attach + Spacious Input + Smart Mic/Send Morph Button)
            Surface(
                shape = RoundedCornerShape(26.dp),
                tonalElevation = 4.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (isRecording) 1.5.dp else 1.dp,
                    color = if (isRecording) {
                        AtlasCrimson.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                if (isRecording) {
                    LiveVoiceRecordingBar(
                        elapsedSec = recordingSeconds,
                        amplitudes = liveWaveBars,
                        onCancel = {
                            isRecording = false
                            recorder.stopAndDiscard()
                            voiceFeedback = null
                        },
                        onSend = {
                            isRecording = false
                            recorder.stopAndSave()
                                .onSuccess { (file, duration) ->
                                    voiceFeedback = null
                                    viewModel.sendVoiceMessage(file, duration)
                                }
                                .onFailure { err ->
                                    voiceFeedback = err.message ?: "ئاۋازلىق ئۇچۇر ساقلانمىدى."
                                }
                        }
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = { groupFilePicker.launch(arrayOf("*/*")) },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("group_share_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AttachFile,
                                contentDescription = "گۇرۇپپىغا ھۆججەت يوللاش",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            placeholder = {
                                Text(
                                    text = "پاراڭ يېزىڭ…",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(22.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                focusedBorderColor = MaterialTheme.colorScheme.primary
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (draft.isNotBlank()) {
                                        viewModel.sendChatMessage(draft)
                                        draft = ""
                                    }
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_message_input")
                        )

                        if (draft.isBlank()) {
                            FilledIconButton(
                                onClick = {
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (hasMic) {
                                        startVoiceRecording()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = EmeraldOffline,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("record_voice_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = "ئاۋازلىق ئۇچۇر ئېلىش"
                                )
                            }
                        } else {
                            FilledIconButton(
                                onClick = {
                                    viewModel.sendChatMessage(draft)
                                    draft = ""
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("send_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.send_message)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditRoomDialog) {
        var roomInput by remember(settings.groupRoomName) { mutableStateOf(settings.groupRoomName) }
        AlertDialog(
            onDismissRequest = { showEditRoomDialog = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.group_name_label)) },
            text = {
                OutlinedTextField(
                    value = roomInput,
                    onValueChange = { roomInput = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("يېڭى گۇرۇپپا نامى") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateGroupRoom(roomInput)
                        showEditRoomDialog = false
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("ساقلاش")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditRoomDialog = false }) {
                    Text("بىكار قىلىش")
                }
            }
        )
    }
}

@Composable
private fun LiveVoiceRecordingBar(
    elapsedSec: Int,
    amplitudes: List<Float>,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "voice_rec_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_dot_alpha"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp)
            .testTag("voice_recording_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledIconButton(
            onClick = onCancel,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = AtlasCrimson.copy(alpha = 0.14f),
                contentColor = AtlasCrimson
            ),
            modifier = Modifier
                .size(46.dp)
                .testTag("cancel_voice_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "ئۈن ئېلىشنى بىكار قىلىش"
            )
        }

        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(AtlasCrimson)
            )
            Text(
                text = VoiceMessageCodec.formatDuration(elapsedSec),
                fontFamily = TechMonoFont,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = AtlasCrimson
            )
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                amplitudes.forEach { amp ->
                    val barHeight = (8f + amp * 18f).dp
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(99.dp))
                            .background(AtlasCrimson.copy(alpha = 0.78f))
                    )
                }
            }
        }

        FilledIconButton(
            onClick = onSend,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = EmeraldOffline,
                contentColor = Color.White
            ),
            modifier = Modifier
                .size(48.dp)
                .testTag("send_voice_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "ئاۋازلىق ئۇچۇر يوللاش"
            )
        }
    }
}

@Composable
private fun ChatBubbleItem(
    msg: ChatMessageEntity,
    isPlayingVoice: Boolean,
    onToggleVoicePlay: (String) -> Unit
) {
    val timeStr = remember(msg.timestampMs) {
        SimpleDateFormat("HH:mm", Locale.US).format(Date(msg.timestampMs))
    }
    val voicePayload = remember(msg.content) { VoiceMessageCodec.parse(msg.content) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.isMine) Arrangement.Start else Arrangement.End
    ) {
        Surface(
            color = if (msg.isMine) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surface
            },
            shadowElevation = 2.dp,
            border = if (msg.isMine) {
                null
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            },
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (msg.isMine) 6.dp else 20.dp,
                bottomEnd = if (msg.isMine) 20.dp else 6.dp
            ),
            modifier = Modifier.widthIn(min = 120.dp, max = 300.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (!msg.isMine) {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (voicePayload != null) {
                    VoiceBubbleContent(
                        durationSec = voicePayload.durationSec,
                        isMine = msg.isMine,
                        isPlaying = isPlayingVoice,
                        onTogglePlay = { onToggleVoicePlay(voicePayload.filePath) }
                    )
                } else {
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (msg.isMine) Color.White else MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = timeStr,
                    fontFamily = TechMonoFont,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (msg.isMine) {
                        Color.White.copy(alpha = 0.78f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun VoiceBubbleContent(
    durationSec: Int,
    isMine: Boolean,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit
) {
    val staticHeights = remember { listOf(10, 18, 12, 22, 15, 20, 12, 18, 14, 10) }
    val barColor = if (isMine) Color.White else MaterialTheme.colorScheme.primary
    val btnBg = if (isMine) Color.White.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primaryContainer
    val btnTint = if (isMine) Color.White else MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .widthIn(min = 176.dp)
            .testTag("voice_message_bubble"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FilledIconButton(
            onClick = onTogglePlay,
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = btnBg,
                contentColor = btnTint
            ),
            modifier = Modifier
                .size(40.dp)
                .testTag("voice_play_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "توختىتىش" else "ئاۋازنى قويۇش",
                modifier = Modifier.size(22.dp)
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                staticHeights.forEachIndexed { idx, h ->
                    val alpha = if (isPlaying && idx % 2 == 0) 1f else if (isPlaying) 0.7f else 0.78f
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(h.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(barColor.copy(alpha = alpha))
                    )
                }
            }
            Text(
                text = if (isPlaying) {
                    "قويۇلۇۋاتىدۇ • ${VoiceMessageCodec.formatDuration(durationSec)}"
                } else {
                    "ئاۋازلىق ئۇچۇر • ${VoiceMessageCodec.formatDuration(durationSec)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (isMine) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
