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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalAudioEntity
import com.example.data.local.OfflinePlaylistEntity
import com.example.data.model.FavoriteSong
import com.example.data.model.PlayHistoryEntry
import com.example.data.model.PlayableTrack
import com.example.data.model.Song
import com.example.data.model.UiState
import com.example.data.model.UserPlaylist
import com.example.data.model.toPlayableTrack
import com.example.data.offline.toPlayableTrack
import com.example.ui.components.MusicArtwork
import com.example.ui.components.SongRow
import com.example.ui.components.formatDuration
import com.example.ui.components.sharePlaylistIntent
import com.example.ui.components.shareTrackIntent
import com.example.ui.theme.CoralAccent
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.PurpleElectric

@Composable
fun LibraryScreen(
    songs: List<Song>,
    userPlaylistsState: UiState<List<UserPlaylist>>,
    offlinePlaylists: List<OfflinePlaylistEntity>,
    favorites: List<FavoriteSong>,
    history: List<PlayHistoryEntry>,
    downloadedSongs: List<DownloadedSongEntity>,
    localAudioFiles: List<LocalAudioEntity>,
    downloadProgress: Map<String, Float>,
    currentPlayingId: String?,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onCreateCloudPlaylist: (String, String) -> Unit,
    onUpdateCloudPlaylist: (UserPlaylist, String, String, List<String>) -> Unit,
    onDeleteCloudPlaylist: (String) -> Unit,
    onCreateOfflinePlaylist: (String, String) -> Unit,
    onDeleteOfflinePlaylist: (Long) -> Unit,
    onOpenCloudPlaylist: (String) -> Unit,
    onOpenOfflinePlaylist: (Long) -> Unit,
    onToggleFavorite: (PlayableTrack) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onScanDeviceAudio: () -> Unit,
    onImportAudioUri: (android.net.Uri) -> Unit,
    onRemoveLocalAudio: (String) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onScanDeviceAudio()
        else onShowMessage("Audio permission denied. You can still use \"Import Audio File\" without permissions.")
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportAudioUri(uri)
    }

    val tabs = listOf("Playlists", "Favorites", "Downloads", "Phone Audio")
    val downloadedIds = remember(downloadedSongs) { downloadedSongs.map { it.songId }.toSet() }
    val favIds = remember(favorites) { favorites.map { it.songId }.toSet() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("library_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Your Library", style = MaterialTheme.typography.displaySmall)
            Button(
                onClick = { showCreatePlaylistDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("create_playlist_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text("New Playlist")
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 16.dp
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 12.dp, bottom = 148.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    // Recently Played Auto-Playlist
                    if (history.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .clickable {
                                        val tracks = history.map { h ->
                                            val matched = songs.firstOrNull { it.id == h.songId }
                                            matched?.toPlayableTrack() ?: PlayableTrack(
                                                id = h.songId,
                                                title = h.title,
                                                artistId = "",
                                                artistName = h.artistName,
                                                albumId = "",
                                                albumName = h.albumName,
                                                audioUrl = h.audioUrl,
                                                artworkKey = h.artworkKey,
                                                artworkUrl = h.artworkUrl,
                                                durationMs = h.durationMs
                                            )
                                        }
                                        onPlayTracks(tracks, 0)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.History, contentDescription = null, tint = PurpleElectric, modifier = Modifier.size(32.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text("Recently Played", style = MaterialTheme.typography.titleMedium)
                                            Text("${history.size} songs • Cloud Synced", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play recently played")
                                }
                            }
                        }
                    }

                    // Cloud Playlists
                    item {
                        Text(
                            text = "Cloud Synced Playlists",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    when (userPlaylistsState) {
                        is UiState.Loading -> item { Text("Loading playlists...", Modifier.padding(16.dp)) }
                        is UiState.Error -> item { Text(userPlaylistsState.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
                        is UiState.Success -> {
                            val playlists = userPlaylistsState.data
                            if (playlists.isEmpty()) {
                                item {
                                    Text(
                                        "No cloud playlists yet. Tap \"New Playlist\" to create one.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                items(playlists, key = { it.id }) { pl ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        tonalElevation = 2.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 5.dp)
                                            .clickable { onOpenCloudPlaylist(pl.id) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Filled.CloudQueue, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(pl.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${pl.songIds.size} songs", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(onClick = {
                                                val names = pl.songIds.mapNotNull { id -> songs.firstOrNull { it.id == id }?.title }
                                                sharePlaylistIntent(context, pl.title, names)
                                            }) {
                                                Icon(Icons.Filled.Share, contentDescription = "Share playlist")
                                            }
                                            IconButton(onClick = { editingPlaylist = pl }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit playlist")
                                            }
                                            IconButton(onClick = { onDeleteCloudPlaylist(pl.id) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Offline Playlists
                    item {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Offline Playlists (Works Without Internet)",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    if (offlinePlaylists.isEmpty()) {
                        item {
                            Text(
                                "No offline playlists yet. Create one for zero-internet playback.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                        }
                    } else {
                        items(offlinePlaylists, key = { "off_${it.id}" }) { pl ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 5.dp)
                                    .clickable { onOpenOfflinePlaylist(pl.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.OfflinePin, contentDescription = null, tint = EmeraldAccent)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(pl.description.ifBlank { "Offline Device Playlist" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    IconButton(onClick = { onDeleteOfflinePlaylist(pl.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete offline playlist")
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Favorites
                    if (favorites.isEmpty()) {
                        item {
                            EmptyLibraryCard("No favorite songs yet", "Tap the heart icon on any song to sync it across your devices.")
                        }
                    } else {
                        val favTracks = favorites.map { fav ->
                            val localPath = downloadedSongs.firstOrNull { it.songId == fav.songId }?.localFilePath
                            PlayableTrack(
                                id = fav.songId,
                                title = fav.title,
                                artistId = "",
                                artistName = fav.artistName,
                                albumId = "",
                                albumName = fav.albumName,
                                audioUrl = fav.audioUrl,
                                localFilePath = localPath,
                                artworkKey = fav.artworkKey,
                                artworkUrl = fav.artworkUrl,
                                durationMs = fav.durationMs,
                                isDownloaded = !localPath.isNullOrBlank()
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Favorite, contentDescription = null, tint = CoralAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Text("${favorites.size} Liked Songs", style = MaterialTheme.typography.titleMedium)
                                }
                                Button(onClick = { onPlayTracks(favTracks, 0) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Text("Play All")
                                }
                            }
                        }
                        items(favTracks, key = { it.id }) { track ->
                            SongRow(
                                track = track,
                                isPlayingCurrent = currentPlayingId == track.id,
                                isFavorite = true,
                                isDownloaded = track.id in downloadedIds,
                                downloadProgress = downloadProgress[track.id],
                                onPlay = {
                                    val idx = favTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                    onPlayTracks(favTracks, idx)
                                },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onAddToPlaylistClick = { onAddToPlaylist(track) },
                                onShareClick = { shareTrackIntent(context, track) }
                            )
                        }
                    }
                }

                2 -> {
                    // Downloads
                    if (downloadedSongs.isEmpty()) {
                        item {
                            EmptyLibraryCard("No offline downloads", "Tap the download arrow on any song to store it securely for internet-free listening.")
                        }
                    } else {
                        val totalMb = downloadedSongs.sumOf { it.fileSizeBytes } / (1024.0 * 1024.0)
                        val tracks = downloadedSongs.map { it.toPlayableTrack() }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.DownloadDone, contentDescription = null, tint = EmeraldAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Text("${downloadedSongs.size} Offline • %.1f MB".format(totalMb), style = MaterialTheme.typography.titleMedium)
                                }
                                Button(onClick = { onPlayTracks(tracks, 0) }) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                    Text("Play Offline")
                                }
                            }
                        }
                        items(downloadedSongs, key = { it.songId }) { dl ->
                            val track = dl.toPlayableTrack()
                            SongRow(
                                track = track,
                                isPlayingCurrent = currentPlayingId == dl.songId,
                                isFavorite = dl.songId in favIds,
                                isDownloaded = true,
                                downloadProgress = null,
                                onPlay = {
                                    val idx = downloadedSongs.indexOfFirst { it.songId == dl.songId }.coerceAtLeast(0)
                                    onPlayTracks(tracks, idx)
                                },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onDeleteDownloadClick = { onDeleteDownload(dl.songId) },
                                onAddToPlaylistClick = { onAddToPlaylist(track) },
                                onShareClick = { shareTrackIntent(context, track) }
                            )
                        }
                    }
                }

                3 -> {
                    // Phone Storage / Local MP3s
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("import_local_audio_button")
                            ) {
                                Icon(Icons.Filled.AudioFile, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Import Audio")
                            }
                            OutlinedButton(
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
                                    if (granted) onScanDeviceAudio()
                                    else permissionLauncher.launch(audioPermission)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("scan_device_audio_button")
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Scan MP3s")
                            }
                        }
                    }

                    if (localAudioFiles.isEmpty()) {
                        item {
                            EmptyLibraryCard(
                                "No local MP3s imported yet",
                                "Use \"Import Audio\" to pick any MP3/audio file with zero permissions, or tap \"Scan MP3s\" to scan your phone music folder."
                            )
                        }
                    } else {
                        val localTracks = localAudioFiles.map { it.toPlayableTrack() }
                        items(localAudioFiles, key = { it.uri }) { item ->
                            val track = item.toPlayableTrack()
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp)
                                    .clickable {
                                        val idx = localAudioFiles.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
                                        onPlayTracks(localTracks, idx)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MusicArtwork("acoustic", null, item.title, Modifier.size(48.dp), 10.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.artist} • ${formatDuration(item.durationMs)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    IconButton(onClick = { onAddToPlaylist(track) }) {
                                        Icon(Icons.Filled.Add, contentDescription = "Add to offline playlist")
                                    }
                                    IconButton(onClick = { onRemoveLocalAudio(item.uri) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove local audio")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        PlaylistEditorDialog(
            titleHeading = "Create Playlist",
            initialTitle = "",
            initialDescription = "",
            showOfflineToggle = true,
            onConfirm = { title, desc, isOffline ->
                if (isOffline) onCreateOfflinePlaylist(title, desc)
                else onCreateCloudPlaylist(title, desc)
                showCreatePlaylistDialog = false
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    editingPlaylist?.let { target ->
        PlaylistEditorDialog(
            titleHeading = "Edit Playlist",
            initialTitle = target.title,
            initialDescription = target.description,
            showOfflineToggle = false,
            onConfirm = { title, desc, _ ->
                onUpdateCloudPlaylist(target, title, desc, target.songIds)
                editingPlaylist = null
            },
            onDismiss = { editingPlaylist = null }
        )
    }
}

@Composable
private fun EmptyLibraryCard(title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PlaylistEditorDialog(
    titleHeading: String,
    initialTitle: String,
    initialDescription: String,
    showOfflineToggle: Boolean,
    onConfirm: (String, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var description by remember { mutableStateOf(initialDescription) }
    var isOffline by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titleHeading) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (showOfflineToggle) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { isOffline = false }) {
                            Text("Cloud Synced", color = if (!isOffline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { isOffline = true }) {
                            Text("Offline Only", color = if (isOffline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onConfirm(title, description, isOffline) }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
