package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ModernCard
import com.example.ui.components.SectionHeading
import com.example.ui.components.UyghurAiFooter
import com.example.ui.components.UyghurQrCodeCard
import com.example.ui.components.UyghurStarEmblem
import com.example.ui.theme.AtlasCrimson
import com.example.ui.theme.AtlasGold
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.TechMonoFont
import com.example.ui.theme.UyghurSkyBlue
import com.example.ui.viewmodel.UchqurUiState
import com.example.ui.viewmodel.UchqurViewModel

@Composable
fun PhoneCloneScreen(
    uiState: UchqurUiState,
    viewModel: UchqurViewModel,
    modifier: Modifier = Modifier
) {
    var isOldPhoneMode by remember { mutableStateOf(true) }
    var targetAddress by remember { mutableStateOf("192.168.43.1:8787") }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.prepareCloneContacts() else viewModel.prepareCloneContacts()
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.shareUris(uris, sendDirectlyToSelectedPeer = false)
    }

    val docsPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.shareUris(uris, sendDirectlyToSelectedPeer = false)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("phone_clone_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ModernCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UyghurStarEmblem(size = 46.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            SectionHeading(title = stringResource(R.string.clone_title))
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.clone_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = isOldPhoneMode,
                        onClick = { isOldPhoneMode = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("clone_old_phone_tab")
                    ) {
                        Text("كونا تېلېفون", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    SegmentedButton(
                        selected = !isOldPhoneMode,
                        onClick = { isOldPhoneMode = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("clone_new_phone_tab")
                    ) {
                        Text("يېڭى تېلېفون", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            if (isOldPhoneMode) {
                item {
                    CloneCategoryCard(
                        icon = Icons.Filled.Contacts,
                        accent = UyghurSkyBlue,
                        title = stringResource(R.string.clone_contacts),
                        description = if (uiState.cloneContactsReady) {
                            "${uiState.cloneContactsCount} ئالاقىداش vCard بوغچىسىدا تەييار"
                        } else {
                            "ئالاقىداشلارنى بىخەتەر vCard (.vcf) قىلىپ بوغچىلاش"
                        },
                        ready = uiState.cloneContactsReady,
                        buttonText = "بوغچىلاش",
                        testTag = "clone_contacts_button",
                        onClick = { contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS) }
                    )
                }

                item {
                    CloneCategoryCard(
                        icon = Icons.Filled.PhotoLibrary,
                        accent = EmeraldOffline,
                        title = stringResource(R.string.clone_media),
                        description = "رەسىم ۋە فىلىملەرنى يۇقىرى سۈپەتتە كۆچۈرۈش",
                        ready = false,
                        buttonText = "تاللاش",
                        testTag = "clone_media_button",
                        onClick = {
                            mediaPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    )
                }

                item {
                    CloneCategoryCard(
                        icon = Icons.Filled.Description,
                        accent = AtlasGold,
                        title = stringResource(R.string.clone_docs),
                        description = "PDF، Word، ناخشا ۋە باشقا ھۆججەتلەر",
                        ready = false,
                        buttonText = "تاللاش",
                        testTag = "clone_docs_button",
                        onClick = { docsPicker.launch(arrayOf("*/*")) }
                    )
                }

                item {
                    CloneCategoryCard(
                        icon = Icons.Filled.Apps,
                        accent = AtlasCrimson,
                        title = stringResource(R.string.clone_apps),
                        description = "قاچىلانغان ${uiState.installedApps.size} ئەپنى بىر كۇنۇپكا بىلەن بوغچىغا قوشۇش",
                        ready = false,
                        buttonText = "ھەممىنى قوشۇش",
                        testTag = "clone_apps_button",
                        onClick = {
                            uiState.installedApps.take(12).forEach { app ->
                                viewModel.shareInstalledApp(app)
                            }
                        }
                    )
                }

                item {
                    ModernCard(contentPadding = 18.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Text(
                                    text = "كۆچۈرۈش بوغچىسىدا ${uiState.sharedQueue.size} تۈر تەييار",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                            UyghurQrCodeCard(
                                payload = uiState.portalUrl,
                                caption = "يېڭى تېلېفوندىن بۇ QR كودنى سىكانىرلاپ چۈشۈرۈڭ",
                                qrSize = 185.dp
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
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
                    }
                }
            } else {
                item {
                    ModernCard(contentPadding = 18.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "كونا تېلېفونغا ئۇلىنىش",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "1. كونا تېلېفون قۇرغان Wi-Fi قىزىق نۇقتىسىغا ئۇلىنىڭ.\n2. كونا تېلېفوندىكى يەرلىك ئادرېسنى كىرگۈزۈڭ ياكى QR نى سىكانىرلاڭ.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = targetAddress,
                            onValueChange = { targetAddress = it },
                            label = { Text("كونا تېلېفون ئادرېسى (IP:Port)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clone_target_ip_input")
                        )
                        Button(
                            onClick = { viewModel.connectManualPeer(targetAddress) },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("clone_connect_button")
                        ) {
                            Text("كونا تېلېفونغا ئۇلىنىش")
                        }
                    }
                }
            }

            item { UyghurAiFooter() }
        }
    }
}

@Composable
private fun CloneCategoryCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    description: String,
    ready: Boolean,
    buttonText: String,
    testTag: String,
    onClick: () -> Unit
) {
    val activeAccent = if (ready) EmeraldOffline else accent
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (ready) EmeraldOffline.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(activeAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (ready) Icons.Filled.CheckCircle else icon,
                    contentDescription = title,
                    tint = activeAccent,
                    modifier = Modifier.size(25.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            FilledTonalButton(
                onClick = onClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(testTag)
            ) {
                Text(buttonText)
            }
        }
    }
}
