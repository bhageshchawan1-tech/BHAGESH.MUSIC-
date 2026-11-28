package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.DownloadedSongEntity
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.CuratedPlaylist
import com.example.data.model.FavoriteSong
import com.example.data.model.MusicCategory
import com.example.data.model.PlayableTrack
import com.example.data.model.RecentSearchEntry
import com.example.data.model.Song
import com.example.data.model.toPlayableTrack
import com.example.ui.components.MusicArtwork
import com.example.ui.components.SongRow
import com.example.ui.components.parseHexColor
import com.example.ui.components.shareTrackIntent
import com.example.ui.theme.PurpleElectric

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    songs: List<Song>,
    artists: List<Artist>,
    albums: List<Album>,
    curatedPlaylists: List<CuratedPlaylist>,
    categories: List<MusicCategory>,
    recentSearches: List<RecentSearchEntry>,
    favorites: List<FavoriteSong>,
    downloadedSongs: List<DownloadedSongEntity>,
    downloadProgress: Map<String, Float>,
    currentPlayingId: String?,
    onPlaySong: (Song, List<Song>) -> Unit,
    onSaveSearch: (String) -> Unit,
    onDeleteSearch: (String) -> Unit,
    onToggleFavorite: (PlayableTrack) -> Unit,
    onDownloadSong: (Song) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenCuratedPlaylist: (String) -> Unit,
    onOpenCategory: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val trimmed = query.trim()

    val downloadedIds = remember(downloadedSongs) { downloadedSongs.map { it.songId }.toSet() }
    val favIds = remember(favorites) { favorites.map { it.songId }.toSet() }

    val suggestions = remember(trimmed, songs, artists, categories) {
        if (trimmed.isEmpty()) listOf("Hindi", "Kannada", "Romantic", "Workout", "Devotional", "Aarav Rao")
        else (songs.map { it.title } + artists.map { it.name } + categories.map { it.name })
            .distinct()
            .filter { it.contains(trimmed, ignoreCase = true) && !it.equals(trimmed, ignoreCase = true) }
            .take(6)
    }

    val matchedSongs = remember(trimmed, songs) {
        if (trimmed.isEmpty()) emptyList()
        else songs.filter {
            it.title.contains(trimmed, true) ||
                it.artistName.contains(trimmed, true) ||
                it.albumName.contains(trimmed, true) ||
                it.language.contains(trimmed, true) ||
                it.mood.contains(trimmed, true) ||
                it.category.contains(trimmed, true)
        }
    }
    val matchedArtists = remember(trimmed, artists) {
        if (trimmed.isEmpty()) emptyList()
        else artists.filter { it.name.contains(trimmed, true) || it.genre.contains(trimmed, true) }
    }
    val matchedAlbums = remember(trimmed, albums) {
        if (trimmed.isEmpty()) emptyList()
        else albums.filter {
            it.title.contains(trimmed, true) ||
                it.artistName.contains(trimmed, true) ||
                it.language.contains(trimmed, true)
        }
    }
    val matchedPlaylists = remember(trimmed, curatedPlaylists) {
        if (trimmed.isEmpty()) emptyList()
        else curatedPlaylists.filter {
            it.title.contains(trimmed, true) || it.category.contains(trimmed, true)
        }
    }
    val matchedLanguages = remember(trimmed, categories) {
        if (trimmed.isEmpty()) emptyList()
        else categories.filter { it.kind == "language" && it.name.contains(trimmed, true) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("search_screen"),
        contentPadding = PaddingValues(bottom = 148.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text(
                    text = "Search & Discover",
                    style = MaterialTheme.typography.displaySmall
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Songs, artists, albums, playlists, languages...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSaveSearch(query) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input")
                )
            }
        }

        // Suggestions
        if (suggestions.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suggestions) { sug ->
                        AssistChip(
                            onClick = {
                                query = sug
                                onSaveSearch(sug)
                            },
                            label = { Text(sug) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }

        // Recent Searches
        if (trimmed.isEmpty() && recentSearches.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Searches",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recentSearches.forEach { entry ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            tonalElevation = 2.dp,
                            modifier = Modifier.clickable { query = entry.query }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp), tint = PurpleElectric)
                                Spacer(Modifier.width(6.dp))
                                Text(entry.query, style = MaterialTheme.typography.bodyMedium)
                                IconButton(
                                    onClick = { onDeleteSearch(entry.id) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove recent search", modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        if (trimmed.isNotEmpty()) {
            if (matchedLanguages.isNotEmpty()) {
                item {
                    Text("Languages", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp, 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(matchedLanguages, key = { it.id }) { cat ->
                            CategoryTile(cat = cat, onClick = { onOpenCategory(cat.name, cat.kind) })
                        }
                    }
                }
            }

            if (matchedArtists.isNotEmpty()) {
                item {
                    Text("Artists", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp, 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(matchedArtists, key = { it.id }) { artist ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .width(150.dp)
                                    .clickable {
                                        onSaveSearch(query)
                                        onOpenArtist(artist.id)
                                    }
                            ) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    MusicArtwork(artist.artworkKey, artist.imageUrl, artist.name, Modifier.size(44.dp), 22.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(artist.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            if (matchedAlbums.isNotEmpty()) {
                item {
                    Text("Albums", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp, 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(matchedAlbums, key = { it.id }) { album ->
                            Column(
                                modifier = Modifier
                                    .width(130.dp)
                                    .clickable {
                                        onSaveSearch(query)
                                        onOpenAlbum(album.id)
                                    }
                            ) {
                                MusicArtwork(album.artworkKey, album.artworkUrl, album.title, Modifier.size(130.dp), 14.dp)
                                Spacer(Modifier.height(6.dp))
                                Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(album.artistName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (matchedPlaylists.isNotEmpty()) {
                item {
                    Text("Playlists", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp, 8.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(matchedPlaylists, key = { it.id }) { pl ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier
                                    .width(200.dp)
                                    .clickable {
                                        onSaveSearch(query)
                                        onOpenCuratedPlaylist(pl.id)
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(pl.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${pl.songIds.size} tracks • ${pl.category}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (matchedSongs.isNotEmpty()) {
                item {
                    Text("Songs", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp, 10.dp))
                }
                items(matchedSongs, key = { it.id }) { song ->
                    val track = song.toPlayableTrack()
                    SongRow(
                        track = track,
                        isPlayingCurrent = currentPlayingId == song.id,
                        isFavorite = song.id in favIds,
                        isDownloaded = song.id in downloadedIds,
                        downloadProgress = downloadProgress[song.id],
                        onPlay = {
                            onSaveSearch(query)
                            onPlaySong(song, matchedSongs)
                        },
                        onToggleFavorite = { onToggleFavorite(track) },
                        onDownloadClick = { onDownloadSong(song) },
                        onDeleteDownloadClick = { onDeleteDownload(song.id) },
                        onAddToPlaylistClick = { onAddToPlaylist(track) },
                        onShareClick = { shareTrackIntent(context, track) },
                        onArtistClick = { onOpenArtist(song.artistId) },
                        onAlbumClick = { onOpenAlbum(song.albumId) }
                    )
                }
            } else if (matchedArtists.isEmpty() && matchedAlbums.isEmpty() && matchedPlaylists.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No results found for \"$trimmed\". Try Hindi, Kannada, Romantic, or Workout.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Music Discovery by Languages & Moods
            val languages = categories.filter { it.kind == "language" }
            val moods = categories.filter { it.kind != "language" }

            item {
                Text(
                    text = "Browse by Language",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
                DiscoveryGrid(items = languages, onClick = { onOpenCategory(it.name, it.kind) })
            }

            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Moods & Genres",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
                DiscoveryGrid(items = moods, onClick = { onOpenCategory(it.name, it.kind) })
            }
        }
    }
}

@Composable
private fun DiscoveryGrid(
    items: List<MusicCategory>,
    onClick: (MusicCategory) -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { cat ->
                    CategoryTile(
                        cat = cat,
                        onClick = { onClick(cat) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(
    cat: MusicCategory,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = parseHexColor(cat.accentHex)
    Box(
        modifier = modifier
            .height(86.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.35f),
                        accent.copy(alpha = 0.12f)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
            Text(cat.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(cat.subtitle, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
