package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.OfflinePlaylistEntity
import com.example.data.local.OfflinePlaylistTrackEntity
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.CuratedPlaylist
import com.example.data.model.FavoriteSong
import com.example.data.model.PlayableTrack
import com.example.data.model.Song
import com.example.data.model.UserPlaylist
import com.example.data.model.toPlayableTrack
import com.example.data.offline.toPlayableTrack
import com.example.ui.components.MusicArtwork
import com.example.ui.components.SongRow
import com.example.ui.components.formatDuration
import com.example.ui.components.sharePlaylistIntent
import com.example.ui.components.shareTrackIntent
import com.example.ui.theme.PurpleDeep
import com.example.ui.theme.PurpleElectric
import com.example.ui.theme.RoyalGold
import kotlinx.coroutines.flow.Flow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
    artistId: String,
    artists: List<Artist>,
    albums: List<Album>,
    songs: List<Song>,
    favorites: List<FavoriteSong>,
    downloadedSongs: List<DownloadedSongEntity>,
    downloadProgress: Map<String, Float>,
    currentPlayingId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (PlayableTrack) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onOpenAlbum: (String) -> Unit
) {
    val context = LocalContext.current
    val artist = artists.firstOrNull { it.id == artistId }
    val artistSongs = remember(songs, artistId, artist) {
        songs.filter {
            it.artistId == artistId ||
                (artist != null && it.artistName.equals(artist.name, ignoreCase = true))
        }
    }
    val artistAlbums = remember(albums, artistId, artist) {
        albums.filter {
            it.artistId == artistId ||
                (artist != null && it.artistName.equals(artist.name, ignoreCase = true))
        }
    }
    val favIds = remember(favorites) { favorites.map { it.songId }.toSet() }
    val downloadedIds = remember(downloadedSongs) { downloadedSongs.map { it.songId }.toSet() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(artist?.name ?: "Artist") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("artist_back_button")) {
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
                .testTag("artist_detail_screen"),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(PurpleDeep.copy(alpha = 0.5f), MaterialTheme.colorScheme.background)))
                        .padding(20.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        MusicArtwork(
                            artworkKey = artist?.artworkKey ?: "cosmic",
                            artworkUrl = artist?.imageUrl,
                            contentDescription = artist?.name ?: "Artist",
                            modifier = Modifier.size(144.dp).clip(CircleShape),
                            cornerRadius = 72.dp
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(artist?.name ?: "Unknown Artist", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "${artist?.genre ?: "Music"} • ${formatListeners(artist?.monthlyListeners ?: 0L)} monthly listeners",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PurpleElectric
                        )
                        if (!artist?.bio.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(artist?.bio ?: "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (artistSongs.isNotEmpty()) {
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = { onPlaySong(artistSongs.first(), artistSongs) },
                                modifier = Modifier.testTag("artist_play_all_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Play Artist Mix")
                            }
                        }
                    }
                }
            }

            if (artistAlbums.isNotEmpty()) {
                item {
                    Text("Albums", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp, 8.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(artistAlbums, key = { it.id }) { album ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clickable { onOpenAlbum(album.id) }
                            ) {
                                MusicArtwork(album.artworkKey, album.artworkUrl, album.title, Modifier.size(136.dp), 16.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${album.releaseYear}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item {
                Text("Top Tracks (${artistSongs.size})", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(16.dp, 14.dp))
            }

            items(artistSongs, key = { it.id }) { song ->
                val track = song.toPlayableTrack()
                SongRow(
                    track = track,
                    isPlayingCurrent = currentPlayingId == song.id,
                    isFavorite = song.id in favIds,
                    isDownloaded = song.id in downloadedIds,
                    downloadProgress = downloadProgress[song.id],
                    onPlay = { onPlaySong(song, artistSongs) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onDownloadClick = { onDownloadSong(song) },
                    onDeleteDownloadClick = { onDeleteDownload(song.id) },
                    onAddToPlaylistClick = { onAddToPlaylist(track) },
                    onShareClick = { shareTrackIntent(context, track) },
                    onAlbumClick = { onOpenAlbum(song.albumId) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumDetailScreen(
    albumId: String,
    albums: List<Album>,
    songs: List<Song>,
    favorites: List<FavoriteSong>,
    downloadedSongs: List<DownloadedSongEntity>,
    downloadProgress: Map<String, Float>,
    currentPlayingId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (PlayableTrack) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    val context = LocalContext.current
    val album = albums.firstOrNull { it.id == albumId }
    val albumSongs = remember(songs, albumId, album) {
        songs.filter {
            it.albumId == albumId ||
                (album != null && it.albumName.equals(album.title, ignoreCase = true))
        }
    }
    val favIds = remember(favorites) { favorites.map { it.songId }.toSet() }
    val downloadedIds = remember(downloadedSongs) { downloadedSongs.map { it.songId }.toSet() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(album?.title ?: "Album") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("album_back_button")) {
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
                .testTag("album_detail_screen"),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(PurpleDeep.copy(alpha = 0.5f), MaterialTheme.colorScheme.background)))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MusicArtwork(
                        artworkKey = album?.artworkKey ?: "cosmic",
                        artworkUrl = album?.artworkUrl,
                        contentDescription = album?.title ?: "Album",
                        modifier = Modifier.size(180.dp),
                        cornerRadius = 22.dp
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(album?.title ?: "Album", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = "${album?.artistName ?: ""} • ${album?.language ?: ""} • ${album?.releaseYear ?: 2026}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PurpleElectric,
                        modifier = Modifier.clickable {
                            album?.artistId?.takeIf { it.isNotBlank() }?.let(onOpenArtist)
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { if (albumSongs.isNotEmpty()) onPlaySong(albumSongs.first(), albumSongs) },
                            enabled = albumSongs.isNotEmpty(),
                            modifier = Modifier.testTag("album_play_all_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Play Album")
                        }
                        OutlinedButton(
                            onClick = {
                                albumSongs.filterNot { it.id in downloadedIds }.forEach(onDownloadSong)
                            },
                            enabled = albumSongs.any { it.id !in downloadedIds }
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Download All")
                        }
                    }
                }
            }

            items(albumSongs, key = { it.id }) { song ->
                val track = song.toPlayableTrack()
                SongRow(
                    track = track,
                    isPlayingCurrent = currentPlayingId == song.id,
                    isFavorite = song.id in favIds,
                    isDownloaded = song.id in downloadedIds,
                    downloadProgress = downloadProgress[song.id],
                    onPlay = { onPlaySong(song, albumSongs) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onDownloadClick = { onDownloadSong(song) },
                    onDeleteDownloadClick = { onDeleteDownload(song.id) },
                    onAddToPlaylistClick = { onAddToPlaylist(track) },
                    onShareClick = { shareTrackIntent(context, track) },
                    onArtistClick = { onOpenArtist(song.artistId) }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    isCurated: Boolean,
    songs: List<Song>,
    userPlaylists: List<UserPlaylist>,
    curatedPlaylists: List<CuratedPlaylist>,
    favorites: List<FavoriteSong>,
    downloadedSongs: List<DownloadedSongEntity>,
    downloadProgress: Map<String, Float>,
    currentPlayingId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (PlayableTrack) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onRemoveFromUserPlaylist: (UserPlaylist, String) -> Unit,
    onUpdateUserPlaylist: (UserPlaylist, String, String, List<String>) -> Unit,
    onOpenArtist: (String) -> Unit
) {
    val context = LocalContext.current
    val userPlaylist = if (!isCurated) userPlaylists.firstOrNull { it.id == playlistId } else null
    val curatedPlaylist = if (isCurated) curatedPlaylists.firstOrNull { it.id == playlistId } else null

    val title = curatedPlaylist?.title ?: userPlaylist?.title ?: "Playlist"
    val description = curatedPlaylist?.description ?: userPlaylist?.description ?: ""
    val artworkKey = curatedPlaylist?.artworkKey ?: userPlaylist?.artworkKey ?: "cosmic"
    val artworkUrl = curatedPlaylist?.artworkUrl
    val songIds = curatedPlaylist?.songIds ?: userPlaylist?.songIds ?: emptyList()

    val playlistSongs = remember(songIds, songs) {
        songIds.mapNotNull { id -> songs.firstOrNull { it.id == id } }
    }
    val favIds = remember(favorites) { favorites.map { it.songId }.toSet() }
    val downloadedIds = remember(downloadedSongs) { downloadedSongs.map { it.songId }.toSet() }
    var showEditDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("playlist_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (userPlaylist != null) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit playlist")
                        }
                    }
                    IconButton(onClick = { sharePlaylistIntent(context, title, playlistSongs.map { it.title }) }) {
                        Icon(Icons.Filled.Share, contentDescription = "Share playlist")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("playlist_detail_screen"),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(PurpleDeep.copy(alpha = 0.5f), MaterialTheme.colorScheme.background)))
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    MusicArtwork(artworkKey, artworkUrl, title, Modifier.size(164.dp), 20.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(title, style = MaterialTheme.typography.headlineMedium)
                    if (description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("${playlistSongs.size} songs", style = MaterialTheme.typography.labelLarge, color = RoyalGold)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { if (playlistSongs.isNotEmpty()) onPlaySong(playlistSongs.first(), playlistSongs) },
                        enabled = playlistSongs.isNotEmpty(),
                        modifier = Modifier.testTag("playlist_play_all_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Play Playlist")
                    }
                }
            }

            if (playlistSongs.isEmpty()) {
                item {
                    Text(
                        "No songs in this playlist yet. Use the menu on any song to add tracks here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                items(playlistSongs, key = { it.id }) { song ->
                    val track = song.toPlayableTrack()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SongRow(
                            track = track,
                            isPlayingCurrent = currentPlayingId == song.id,
                            isFavorite = song.id in favIds,
                            isDownloaded = song.id in downloadedIds,
                            downloadProgress = downloadProgress[song.id],
                            onPlay = { onPlaySong(song, playlistSongs) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onDownloadClick = { onDownloadSong(song) },
                            onDeleteDownloadClick = { onDeleteDownload(song.id) },
                            onAddToPlaylistClick = { onAddToPlaylist(track) },
                            onShareClick = { shareTrackIntent(context, track) },
                            onArtistClick = { onOpenArtist(song.artistId) },
                            modifier = Modifier.weight(1f)
                        )
                        if (userPlaylist != null) {
                            IconButton(onClick = { onRemoveFromUserPlaylist(userPlaylist, song.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove from playlist")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog && userPlaylist != null) {
        var newTitle by remember { mutableStateOf(userPlaylist.title) }
        var newDesc by remember { mutableStateOf(userPlaylist.description) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = newDesc, onValueChange = { newDesc = it }, label = { Text("Description") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newTitle.isNotBlank()) {
                        onUpdateUserPlaylist(userPlaylist, newTitle, newDesc, userPlaylist.songIds)
                        showEditDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflinePlaylistDetailScreen(
    playlistId: Long,
    offlinePlaylists: List<OfflinePlaylistEntity>,
    tracksFlow: Flow<List<OfflinePlaylistTrackEntity>>,
    currentPlayingId: String?,
    onBack: () -> Unit,
    onPlayTracks: (List<PlayableTrack>, Int) -> Unit,
    onRemoveTrack: (Long, String) -> Unit
) {
    val playlist = offlinePlaylists.firstOrNull { it.id == playlistId }
    val tracks by tracksFlow.collectAsState(initial = emptyList())
    val playableTracks = remember(tracks) { tracks.map { it.toPlayableTrack() } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(playlist?.name ?: "Offline Playlist") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("offline_playlist_back_button")) {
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
                .testTag("offline_playlist_detail_screen"),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(playlist?.name ?: "Offline Playlist", style = MaterialTheme.typography.headlineMedium)
                    Text("${tracks.size} tracks • Zero-Internet Ready", style = MaterialTheme.typography.bodyMedium, color = PurpleElectric)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { if (playableTracks.isNotEmpty()) onPlayTracks(playableTracks, 0) },
                        enabled = playableTracks.isNotEmpty()
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Play Offline")
                    }
                }
            }

            items(tracks, key = { it.trackId }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .clickable {
                            val idx = tracks.indexOfFirst { it.trackId == item.trackId }.coerceAtLeast(0)
                            onPlayTracks(playableTracks, idx)
                        }
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        MusicArtwork(item.artworkKey, null, item.title, Modifier.size(48.dp), 10.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                item.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (currentPlayingId == item.trackId) PurpleElectric else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("${item.artistName} • ${formatDuration(item.durationMs)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRemoveTrack(playlistId, item.trackId) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove track")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryDiscoveryScreen(
    categoryName: String,
    kind: String,
    songs: List<Song>,
    favorites: List<FavoriteSong>,
    downloadedSongs: List<DownloadedSongEntity>,
    downloadProgress: Map<String, Float>,
    currentPlayingId: String?,
    onBack: () -> Unit,
    onPlaySong: (Song, List<Song>) -> Unit,
    onToggleFavorite: (PlayableTrack) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit
) {
    val context = LocalContext.current
    val filteredSongs = remember(songs, categoryName, kind) {
        songs.filter { s ->
            when (kind.lowercase()) {
                "language" -> s.language.equals(categoryName, ignoreCase = true)
                "mood" -> s.mood.equals(categoryName, ignoreCase = true) || s.category.equals(categoryName, ignoreCase = true)
                else -> s.language.equals(categoryName, true) ||
                    s.mood.equals(categoryName, true) ||
                    s.category.equals(categoryName, true) ||
                    (categoryName.contains("Top", true) && (s.trending || s.popular))
            }
        }.ifEmpty { songs }
    }
    val favIds = remember(favorites) { favorites.map { it.songId }.toSet() }
    val downloadedIds = remember(downloadedSongs) { downloadedSongs.map { it.songId }.toSet() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(categoryName) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("category_back_button")) {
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
                .testTag("category_discovery_screen"),
            contentPadding = PaddingValues(bottom = 148.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(categoryName, style = MaterialTheme.typography.headlineMedium)
                        Text("${filteredSongs.size} full-length tracks", style = MaterialTheme.typography.bodyMedium, color = PurpleElectric)
                    }
                    Button(
                        onClick = { if (filteredSongs.isNotEmpty()) onPlaySong(filteredSongs.first(), filteredSongs) },
                        enabled = filteredSongs.isNotEmpty()
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Play All")
                    }
                }
            }

            items(filteredSongs, key = { it.id }) { song ->
                val track = song.toPlayableTrack()
                SongRow(
                    track = track,
                    isPlayingCurrent = currentPlayingId == song.id,
                    isFavorite = song.id in favIds,
                    isDownloaded = song.id in downloadedIds,
                    downloadProgress = downloadProgress[song.id],
                    onPlay = { onPlaySong(song, filteredSongs) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onDownloadClick = { onDownloadSong(song) },
                    onDeleteDownloadClick = { onDeleteDownload(song.id) },
                    onAddToPlaylistClick = { onAddToPlaylist(track) },
                    onShareClick = { shareTrackIntent(context, track) },
                    onArtistClick = { onOpenArtist(song.artistId) },
                    onAlbumClick = { onOpenAlbum(song.albumId) }
                )
            }
        }
    }
}

private fun formatListeners(count: Long): String = when {
    count >= 1_000_000L -> String.format("%.1fM", count / 1_000_000.0)
    count >= 1_000L -> "${count / 1_000L}K"
    else -> count.toString()
}
