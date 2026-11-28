package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.R
import com.example.data.local.UserSettingsState
import com.example.data.model.AudioQuality
import com.example.data.model.ThemeMode
import com.example.ui.theme.PurpleElectric

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: UserSettingsState,
    onBack: () -> Unit,
    onSetStreamingQuality: (AudioQuality) -> Unit,
    onSetDownloadQuality: (AudioQuality) -> Unit,
    onSetWifiOnlyDownloads: (Boolean) -> Unit,
    onSetDataSaver: (Boolean) -> Unit,
    onSetCrossfade: (Int) -> Unit,
    onSetGapless: (Boolean) -> Unit,
    onUpdateEqualizer: (Boolean, String, List<Int>, Int) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetPreferredLanguage: (String) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onOpenProfile: () -> Unit
) {
    val context = LocalContext.current
    var showEqualizer by remember { mutableStateOf(false) }
    var dialogTitle by remember { mutableStateOf<String?>(null) }
    var dialogBody by remember { mutableStateOf("") }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetNotificationsEnabled(granted)
    }

    val languages = listOf("All Languages", "Hindi", "Kannada", "English", "Telugu", "Tamil", "Punjabi")

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("settings_screen"),
            contentPadding = PaddingValues(16.dp, 10.dp, 16.dp, 148.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsSection("Account") {
                    SettingClickRow("Manage Profile & Sync", "Update display name, language & sign-out", onClick = onOpenProfile)
                }
            }

            item {
                SettingsSection("Audio & Playback") {
                    Text("Streaming Quality", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        AudioQuality.entries.forEach { q ->
                            FilterChip(
                                selected = settings.streamingQuality == q,
                                onClick = { onSetStreamingQuality(q) },
                                label = { Text(q.label) }
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "Data Saver Mode",
                        subtitle = "Reduces streaming bitrate to 96 kbps on cellular data",
                        checked = settings.dataSaver,
                        onCheckedChange = onSetDataSaver
                    )

                    SettingSwitchRow(
                        title = "Gapless Playback",
                        subtitle = "Seamless album transitions with zero silence",
                        checked = settings.gaplessPlayback,
                        onCheckedChange = onSetGapless
                    )

                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        Text("Crossfade: ${settings.crossfadeSeconds}s", style = MaterialTheme.typography.titleSmall)
                        Slider(
                            value = settings.crossfadeSeconds.toFloat(),
                            onValueChange = { onSetCrossfade(it.toInt()) },
                            valueRange = 0f..12f,
                            steps = 11
                        )
                    }

                    SettingClickRow(
                        title = "5-Band Equalizer & Bass Boost",
                        subtitle = if (settings.eqEnabled) "Active preset: ${settings.eqPresetName}" else "Equalizer bypassed",
                        onClick = { showEqualizer = true }
                    )
                }
            }

            item {
                SettingsSection("Offline Downloads") {
                    Text("Download Quality", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        listOf(AudioQuality.NORMAL, AudioQuality.HIGH, AudioQuality.LOSSLESS).forEach { q ->
                            FilterChip(
                                selected = settings.downloadQuality == q,
                                onClick = { onSetDownloadQuality(q) },
                                label = { Text(q.label) }
                            )
                        }
                    }
                    SettingSwitchRow(
                        title = "Download over Wi-Fi Only",
                        subtitle = "Prevent mobile data usage during offline caching",
                        checked = settings.wifiOnlyDownloads,
                        onCheckedChange = onSetWifiOnlyDownloads
                    )
                }
            }

            item {
                SettingsSection("Appearance & Discovery") {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("Preferred Music Language", style = MaterialTheme.typography.titleSmall)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 6.dp)) {
                        languages.chunked(3).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { lang ->
                                    FilterChip(
                                        selected = settings.preferredLanguage == lang,
                                        onClick = { onSetPreferredLanguage(lang) },
                                        label = { Text(lang) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                SettingsSection("Notifications") {
                    SettingSwitchRow(
                        title = "Media & Release Notifications",
                        subtitle = "Playback lock-screen controls & new catalog alerts",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) onSetNotificationsEnabled(true)
                                else notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSetNotificationsEnabled(enable)
                            }
                        }
                    )
                }
            }

            item {
                val privacyTitle = stringResource(R.string.privacy_policy_title)
                val privacyBody = stringResource(R.string.privacy_policy_body)
                val termsTitle = stringResource(R.string.terms_title)
                val termsBody = stringResource(R.string.terms_body)
                val aboutBody = stringResource(R.string.about_body)

                SettingsSection("Legal & About") {
                    SettingClickRow(privacyTitle, "Data collection, local audio & Cloud Firestore privacy") {
                        dialogTitle = privacyTitle
                        dialogBody = privacyBody
                    }
                    SettingClickRow(termsTitle, "Authorized audio licensing & usage disclosures") {
                        dialogTitle = termsTitle
                        dialogBody = termsBody
                    }
                    SettingClickRow("About BHAGESH MUSIC", "Your Music. Your World. Your Vibe.") {
                        dialogTitle = "About BHAGESH MUSIC"
                        dialogBody = aboutBody
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("App Version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.labelLarge, color = PurpleElectric)
                    }
                }
            }
        }
    }

    if (showEqualizer) {
        EqualizerDialog(
            settings = settings,
            onSave = onUpdateEqualizer,
            onDismiss = { showEqualizer = false }
        )
    }

    if (dialogTitle != null) {
        AlertDialog(
            onDismissRequest = { dialogTitle = null },
            title = { Text(dialogTitle ?: "") },
            text = { Text(dialogBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { dialogTitle = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = PurpleElectric)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingClickRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
