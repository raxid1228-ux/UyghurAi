package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.UserSettings
import com.example.ui.components.ModernCard
import com.example.ui.components.SectionHeading
import com.example.ui.components.UyghurAiFooter
import com.example.ui.components.UyghurStarEmblem
import com.example.ui.theme.AtlasCrimson
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.TechMonoFont
import com.example.ui.theme.UyghurSkyBlue
import com.example.ui.viewmodel.UchqurUiState
import com.example.ui.viewmodel.UchqurViewModel

@Composable
fun SettingsScreen(
    settings: UserSettings,
    uiState: UchqurUiState,
    viewModel: UchqurViewModel,
    modifier: Modifier = Modifier
) {
    var deviceNameInput by remember(settings.deviceName) { mutableStateOf(settings.deviceName) }
    var passphraseInput by remember { mutableStateOf("") }
    var showWipeConfirm by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showLogsExpanded by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportDataToUri(
                uri = uri,
                asMarkdown = false,
                passphrase = passphraseInput.takeIf { it.length >= 4 }
            )
        }
    }

    val exportMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null) viewModel.exportDataToUri(uri = uri, asMarkdown = true)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importDataFromUri(
                uri = uri,
                passphrase = passphraseInput.takeIf { it.length >= 4 }
            )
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
                .testTag("settings_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionHeading(title = stringResource(R.string.settings_title))
            }

            // Device Identity & Preferences
            item {
                ModernCard(contentPadding = 18.dp) {
                    SettingsCardHeader(
                        icon = Icons.Filled.Smartphone,
                        accent = UyghurSkyBlue,
                        title = "ئۈسكۈنە ۋە كۆرۈنمە تەڭشەكلىرى"
                    )
                    OutlinedTextField(
                        value = deviceNameInput,
                        onValueChange = { deviceNameInput = it },
                        label = { Text(stringResource(R.string.device_name_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("device_name_input")
                    )
                    FilledTonalButton(
                        onClick = { viewModel.updateDeviceName(deviceNameInput) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("save_device_name_button")
                    ) {
                        Text("ئۈسكۈنە نامىنى ساقلاش")
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.dark_mode_label),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Switch(
                            checked = settings.darkMode,
                            onCheckedChange = { viewModel.setDarkMode(it) },
                            modifier = Modifier.testTag("dark_mode_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.shake_enabled_label),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Switch(
                            checked = settings.shakeToConnect,
                            onCheckedChange = { viewModel.setShakeToConnect(it) },
                            modifier = Modifier.testTag("shake_sensor_switch")
                        )
                    }
                }
            }

            // App Version & In-App Update Check (clean one-tap button, no manual URL field)
            item {
                ModernCard(contentPadding = 18.dp) {
                    SettingsCardHeader(
                        icon = Icons.Filled.SystemUpdate,
                        accent = UyghurSkyBlue,
                        title = "ئەپ نەشرى ۋە يېڭىلاش"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "ھازىرقى نەشرى",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontFamily = TechMonoFont,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "يېڭى نەشىر چىققان بولسا ئەپ ئىچىدىلا بىۋاسىتە چۈشۈرۈپ يېڭىلىيالايسىز.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { viewModel.checkRemoteUpdate(silent = false) },
                        enabled = !uiState.checkingUpdate,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("settings_check_update_button")
                    ) {
                        if (uiState.checkingUpdate) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("تەكشۈرۈلۈۋاتىدۇ…")
                        } else {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("يېڭىلاشنى تەكشۈرۈش")
                        }
                    }
                }
            }

            // Data Sovereignty: Export / Import / Encryption / Clean Wipe
            item {
                ModernCard(contentPadding = 18.dp) {
                    SettingsCardHeader(
                        icon = Icons.Filled.Lock,
                        accent = EmeraldOffline,
                        title = "سانلىق مەلۇمات ئىگىلىك ھوقۇقى ۋە زاپاسلاش"
                    )
                    Text(
                        text = "ئىختىيارىي AES-256-GCM مەخپىي سۆز (بوش قالدۇرسىڭىز ئوچۇق JSON چىقىدۇ):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = passphraseInput,
                        onValueChange = { passphraseInput = it },
                        label = { Text("مەخپىي سۆز (كەم دېگەندە 4 ھەرپ، ئىختىيارىي)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_passphrase_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { exportJsonLauncher.launch("uchqur_backup.json") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("export_json_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("JSON چىقىرىش")
                        }
                        FilledTonalButton(
                            onClick = { exportMarkdownLauncher.launch("uchqur_report.md") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("export_markdown_button")
                        ) {
                            Icon(Icons.Filled.Description, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Markdown")
                        }
                    }

                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("import_json_button")
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.import_json))
                    }

                    Button(
                        onClick = { showWipeConfirm = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AtlasCrimson),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("clean_wipe_button")
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.clean_wipe))
                    }
                }
            }

            // Local Structured Logs Viewer
            item {
                ModernCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsCardHeader(
                            icon = Icons.Filled.Terminal,
                            accent = MaterialTheme.colorScheme.primary,
                            title = stringResource(R.string.view_logs)
                        )
                        TextButton(
                            onClick = {
                                viewModel.refreshLogs()
                                showLogsExpanded = !showLogsExpanded
                            },
                            modifier = Modifier.testTag("toggle_logs_button")
                        ) {
                            Text(if (showLogsExpanded) "يوشۇرۇش" else "كۆرۈش (${uiState.recentLogs.size})")
                        }
                    }
                    if (showLogsExpanded) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (uiState.recentLogs.isEmpty()) {
                                    Text("يەرلىك خاتىرە بوش.", style = MaterialTheme.typography.bodySmall)
                                } else {
                                    uiState.recentLogs.take(15).forEach { line ->
                                        Text(
                                            text = line,
                                            fontFamily = TechMonoFont,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // About UyghurAI Button
            item {
                OutlinedButton(
                    onClick = { showAboutDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("about_uchqur_button")
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.about_title))
                }
            }

            item { UyghurAiFooter() }
        }
    }

    if (showWipeConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeConfirm = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text(stringResource(R.string.clean_wipe)) },
            text = {
                Text("بارلىق يوللاش تارىخى، گۇرۇپپا پاراڭلىرى، قوبۇل قىلىنغان ھۆججەتلەر ۋە يەرلىك خاتىرىلەر پۈتۈنلەي ئۆچۈرۈلىدۇ. داۋاملاشتۇرامسىز؟")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.cleanWipeAll()
                        showWipeConfirm = false
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AtlasCrimson),
                    modifier = Modifier.testTag("confirm_wipe_button")
                ) {
                    Text("ئۆچۈرۈش")
                }
            },
            dismissButton = {
                TextButton(onClick = { showWipeConfirm = false }) {
                    Text("بىكار قىلىش")
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            shape = RoundedCornerShape(28.dp),
            icon = { UyghurStarEmblem(size = 58.dp) },
            title = { Text("ئۇچقۇر v${BuildConfig.VERSION_NAME} — UyghurAI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "«ئۇچقۇر» — UyghurAI گۇرۇپپىسى تەرىپىدىن شەرقىي تۈركىستانلىقلار ئۈچۈن ياسالغان پاكىز، بىخەتەر، %100 تورسىز ۋە نۆل تېلېمېتىرىيەلىك ھۆججەت ئالماشتۇرۇش قۇرالى.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "• ھېچقانداق سىرتقى مۇلازىمېتىر، بۇلۇت ياكى خىتاي API سىغا ئۇلانمايدۇ.\n• بارلىق سانلىق مەلۇمات پەقەت ئۆز ئۈسكۈنىڭىزدە ساقلىنىدۇ.\n• Android، iOS، Windows ۋە macOS نى قوللايدۇ.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.wisdom_quote),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("ياخشى")
                }
            }
        )
    }
}

@Composable
private fun SettingsCardHeader(
    icon: ImageVector,
    accent: Color,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(21.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium
        )
    }
}
