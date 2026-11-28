package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.UserSettingsState
import com.example.data.model.PlayableTrack
import com.example.data.model.RepeatModeOption
import com.example.player.AudioEffectsBridge
import com.example.player.PlaybackUiState
import com.example.ui.components.MusicArtwork
import com.example.ui.components.formatDuration
import com.example.ui.components.shareTrackIntent
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.PurpleDeep
import com.example.ui.theme.PurpleElectric
import com.example.ui.theme.PurpleGlow
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VoidBlack

@Composable
fun NowPlayingSheet(
    playback: PlaybackUiState,
    settings: UserSettingsState,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    downloadProgress: Float?,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrev: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleFavorite: (PlayableTrack) -> Unit,
    onDownloadTrack: (PlayableTrack) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onRetryStream: () -> Unit,
    onUpdateEqualizer: (Boolean, String, List<Int>, Int) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSetCrossfade: (Int) -> Unit,
    onSetGapless: (Boolean) -> Unit
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val track = playback.currentTrack ?: return

    var showLyrics by remember { mutableStateOf(false) }
    var showEqualizerDialog by remember { mutableStateOf(false) }
    var showTimerDialog by remember { mutableStateOf(false) }

    var isSeeking by remember { mutableStateOf(false) }
    var sliderPosition by remember(playback.positionMs) {
        mutableFloatStateOf(playback.positionMs.toFloat())
    }
    val totalDuration = playback.durationMs.coerceAtLeast(1000L).toFloat()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        PurpleDeep.copy(alpha = 0.92f),
                        VoidBlack,
                        VoidBlack
                    )
                )
            )
            .safeDrawingPadding()
            .testTag("full_player_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("player_collapse_button")
                ) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Minimize player", tint = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (track.isLocalDeviceFile) "OFFLINE DEVICE AUDIO"
                        else if (track.isDownloaded || isDownloaded) "DOWNLOADED OFFLINE"
                        else "STREAMING • ${settings.streamingQuality.bitrateLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PurpleElectric
                    )
                    Text(
                        text = track.albumName,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { shareTrackIntent(context, track) }) {
                    Icon(Icons.Filled.Share, contentDescription = "Share track", tint = Color.White)
                }
            }

            if (playback.networkError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = playback.networkError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRetryStream) {
                            Text("Retry", color = RoyalGold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Artwork OR Lyrics Panel
            if (!showLyrics) {
                MusicArtwork(
                    artworkKey = track.artworkKey,
                    artworkUrl = track.artworkUrl,
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(290.dp)
                        .clip(RoundedCornerShape(26.dp)),
                    cornerRadius = 26.dp
                )
            } else {
                Surface(
                    color = ObsidianCardElevated.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp)
                    ) {
                        Text("LYRICS", style = MaterialTheme.typography.labelSmall, color = RoyalGold)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = track.lyrics.ifBlank {
                                "Instrumental / Lyrics not provided for this track.\n\nEnjoy pure studio audio on BHAGESH MUSIC."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Title, Artist, Favorite
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artistName} • ${track.language}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFBDB2D5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { onToggleFavorite(track) }) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (isFavorite) CoralAccent else Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Seek Bar
            Slider(
                value = if (isSeeking) sliderPosition else playback.positionMs.toFloat().coerceIn(0f, totalDuration),
                onValueChange = {
                    isSeeking = true
                    sliderPosition = it
                },
                onValueChangeFinished = {
                    isSeeking = false
                    onSeekTo(sliderPosition.toLong())
                },
                valueRange = 0f..totalDuration,
                colors = SliderDefaults.colors(
                    thumbColor = PurpleElectric,
                    activeTrackColor = PurpleElectric,
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("player_seek_bar")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDuration(if (isSeeking) sliderPosition.toLong() else playback.positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFBDB2D5)
                )
                Text(
                    text = formatDuration(playback.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFBDB2D5)
                )
            }

            Spacer(Modifier.height(12.dp))

            // Primary Playback Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("player_shuffle")) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (playback.shuffleEnabled) PurpleElectric else Color(0xFFBDB2D5)
                    )
                }
                IconButton(onClick = onSkipPrev, modifier = Modifier.size(52.dp).testTag("player_prev")) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(PurpleGlow, PurpleElectric)))
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(30.dp), strokeWidth = 3.dp)
                    } else {
                        Icon(
                            imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playback.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                IconButton(onClick = onSkipNext, modifier = Modifier.size(52.dp).testTag("player_next")) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(36.dp))
                }
                IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("player_repeat")) {
                    Icon(
                        imageVector = if (playback.repeatMode == RepeatModeOption.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                        contentDescription = playback.repeatMode.label,
                        tint = if (playback.repeatMode != RepeatModeOption.OFF) PurpleElectric else Color(0xFFBDB2D5)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Volume Control
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume", tint = Color(0xFFBDB2D5))
                Spacer(Modifier.width(10.dp))
                Slider(
                    value = playback.volume,
                    onValueChange = onVolumeChange,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = RoyalGold,
                        activeTrackColor = RoyalGold,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(10.dp))

            // Premium Audio Tools Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ToolButton(
                    icon = Icons.Filled.Lyrics,
                    label = if (showLyrics) "Artwork" else "Lyrics",
                    active = showLyrics,
                    onClick = { showLyrics = !showLyrics }
                )
                ToolButton(
                    icon = Icons.Filled.Equalizer,
                    label = "Equalizer",
                    active = settings.eqEnabled,
                    onClick = { showEqualizerDialog = true }
                )
                ToolButton(
                    icon = Icons.Filled.Timer,
                    label = playback.sleepTimerRemainingSec?.let { "${it / 60}m" } ?: "Sleep",
                    active = playback.sleepTimerRemainingSec != null,
                    onClick = { showTimerDialog = true }
                )
                ToolButton(
                    icon = if (isDownloaded || track.isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                    label = when {
                        downloadProgress != null -> "${(downloadProgress * 100).toInt()}%"
                        isDownloaded || track.isDownloaded -> "Saved"
                        else -> "Save"
                    },
                    active = isDownloaded || track.isDownloaded,
                    onClick = {
                        if (!track.isLocalDeviceFile && !isDownloaded && downloadProgress == null) {
                            onDownloadTrack(track)
                        }
                    }
                )
                ToolButton(
                    icon = Icons.Filled.PlaylistAdd,
                    label = "Playlist",
                    active = false,
                    onClick = { onAddToPlaylist(track) }
                )
            }
        }
    }

    if (showEqualizerDialog) {
        EqualizerDialog(
            settings = settings,
            onSave = onUpdateEqualizer,
            onDismiss = { showEqualizerDialog = false }
        )
    }

    if (showTimerDialog) {
        SleepAndAudioEffectsDialog(
            remainingSec = playback.sleepTimerRemainingSec,
            crossfadeSeconds = settings.crossfadeSeconds,
            gaplessEnabled = settings.gaplessPlayback,
            onSetSleepTimer = onSetSleepTimer,
            onSetCrossfade = onSetCrossfade,
            onSetGapless = onSetGapless,
            onDismiss = { showTimerDialog = false }
        )
    }
}

@Composable
private fun ToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) EmeraldAccent else Color.White,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) EmeraldAccent else Color(0xFFBDB2D5))
    }
}

@Composable
fun EqualizerDialog(
    settings: UserSettingsState,
    onSave: (Boolean, String, List<Int>, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var enabled by remember { mutableStateOf(settings.eqEnabled) }
    var presetName by remember { mutableStateOf(settings.eqPresetName) }
    var bands by remember { mutableStateOf(settings.eqBandLevels) }
    var bass by remember { mutableStateOf(settings.bassBoostStrength) }
    val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("5-Band Equalizer & Bass")
                Switch(checked = enabled, onCheckedChange = {
                    enabled = it
                    onSave(enabled, presetName, bands, bass)
                })
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AudioEffectsBridge.presets) { preset ->
                        FilterChip(
                            selected = presetName == preset.name,
                            onClick = {
                                presetName = preset.name
                                bands = preset.bandsMillibels
                                bass = preset.bassBoost
                                onSave(enabled, presetName, bands, bass)
                            },
                            label = { Text(preset.name) }
                        )
                    }
                }
                bands.forEachIndexed { idx, level ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bandLabels[idx], style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(52.dp))
                        Slider(
                            value = level.toFloat(),
                            onValueChange = { newVal ->
                                presetName = "Custom"
                                bands = bands.toMutableList().also { it[idx] = newVal.toInt() }
                                onSave(enabled, presetName, bands, bass)
                            },
                            valueRange = -1200f..1200f,
                            enabled = enabled,
                            modifier = Modifier.weight(1f)
                        )
                        Text("${level / 100}dB", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bass", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(52.dp))
                    Slider(
                        value = bass.toFloat(),
                        onValueChange = {
                            bass = it.toInt()
                            onSave(enabled, presetName, bands, bass)
                        },
                        valueRange = 0f..1000f,
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${bass / 10}%", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(44.dp), textAlign = TextAlign.End)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun SleepAndAudioEffectsDialog(
    remainingSec: Int?,
    crossfadeSeconds: Int,
    gaplessEnabled: Boolean,
    onSetSleepTimer: (Int?) -> Unit,
    onSetCrossfade: (Int) -> Unit,
    onSetGapless: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep Timer & Playback Engine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = remainingSec?.let { "Timer active: ${it / 60}m ${it % 60}s remaining" }
                        ?: "Set sleep timer to automatically pause playback",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "Off", 15 to "15m", 30 to "30m", 60 to "60m").forEach { (mins, label) ->
                        FilterChip(
                            selected = (mins == null && remainingSec == null),
                            onClick = { onSetSleepTimer(mins) },
                            label = { Text(label) }
                        )
                    }
                }
                Column {
                    Text("Crossfade: ${crossfadeSeconds}s", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = crossfadeSeconds.toFloat(),
                        onValueChange = { onSetCrossfade(it.toInt()) },
                        valueRange = 0f..12f,
                        steps = 11
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Gapless Playback", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = gaplessEnabled, onCheckedChange = onSetGapless)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
