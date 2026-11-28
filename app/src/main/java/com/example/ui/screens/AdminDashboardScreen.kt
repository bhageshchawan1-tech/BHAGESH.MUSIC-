package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.CuratedPlaylist
import com.example.data.model.FeaturedBanner
import com.example.data.model.MusicCategory
import com.example.data.model.Song
import com.example.data.model.UserProfile
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.PurpleElectric
import com.example.ui.theme.RoyalGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    isAdmin: Boolean,
    songs: List<Song>,
    artists: List<Artist>,
    albums: List<Album>,
    banners: List<FeaturedBanner>,
    categories: List<MusicCategory>,
    curatedPlaylists: List<CuratedPlaylist>,
    users: List<UserProfile>,
    onLoadUsers: () -> Unit,
    onSeedCatalog: () -> Unit,
    onSaveSong: (Song, Boolean) -> Unit,
    onDeleteSong: (String) -> Unit,
    onSaveArtist: (Artist, Boolean) -> Unit,
    onDeleteArtist: (String) -> Unit,
    onSaveAlbum: (Album, Boolean) -> Unit,
    onDeleteAlbum: (String) -> Unit,
    onSaveBanner: (FeaturedBanner, Boolean) -> Unit,
    onDeleteBanner: (String) -> Unit,
    onSaveCategory: (MusicCategory, Boolean) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSaveCuratedPlaylist: (CuratedPlaylist, Boolean) -> Unit,
    onDeleteCuratedPlaylist: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(isAdmin) {
        if (isAdmin) onLoadUsers()
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var songDialogTarget by remember { mutableStateOf<Pair<Song?, Boolean>?>(null) }
    var artistDialogTarget by remember { mutableStateOf<Pair<Artist?, Boolean>?>(null) }
    var albumDialogTarget by remember { mutableStateOf<Pair<Album?, Boolean>?>(null) }
    var bannerDialogTarget by remember { mutableStateOf<Pair<FeaturedBanner?, Boolean>?>(null) }
    var categoryDialogTarget by remember { mutableStateOf<Pair<MusicCategory?, Boolean>?>(null) }
    var playlistDialogTarget by remember { mutableStateOf<Pair<CuratedPlaylist?, Boolean>?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Studio Console") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (!isAdmin) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Access restricted: Verified administrator privileges are required to manage catalog records.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
            return@Scaffold
        }

        val tabs = listOf("Overview", "Songs", "Artists & Albums", "Banners & Tags", "Playlists & Users")

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .testTag("admin_dashboard_screen")
        ) {
            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
                tabs.forEachIndexed { idx, title ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 148.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AdminMetricCard("Songs", songs.size.toString(), Modifier.weight(1f))
                                AdminMetricCard("Artists", artists.size.toString(), Modifier.weight(1f))
                                AdminMetricCard("Albums", albums.size.toString(), Modifier.weight(1f))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                AdminMetricCard("Banners", banners.size.toString(), Modifier.weight(1f))
                                AdminMetricCard("Mixes", curatedPlaylists.size.toString(), Modifier.weight(1f))
                                AdminMetricCard("Users", users.size.toString(), Modifier.weight(1f))
                            }
                        }
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                tonalElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Cloud Catalog Synchronization", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                                    Text(
                                        "Publish the authorized multi-language starter catalog (songs, artists, albums, banners, categories, and daily mixes) directly to Cloud Firestore.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = onSeedCatalog,
                                        modifier = Modifier.testTag("admin_seed_catalog_button")
                                    ) {
                                        Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Sync Default Catalog to Cloud")
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            AdminActionHeader("Catalog Songs (${songs.size})", "Upload Song") {
                                songDialogTarget = null to true
                            }
                        }
                        items(songs, key = { it.id }) { song ->
                            AdminRowCard(
                                title = song.title,
                                subtitle = "${song.artistName} • ${song.language} • ${song.mood}",
                                onEdit = { songDialogTarget = song to false },
                                onDelete = { onDeleteSong(song.id) }
                            )
                        }
                    }

                    2 -> {
                        item {
                            AdminActionHeader("Artists (${artists.size})", "Add Artist") {
                                artistDialogTarget = null to true
                            }
                        }
                        items(artists, key = { "art_${it.id}" }) { artist ->
                            AdminRowCard(
                                title = artist.name,
                                subtitle = "${artist.genre} • ${artist.monthlyListeners} listeners",
                                onEdit = { artistDialogTarget = artist to false },
                                onDelete = { onDeleteArtist(artist.id) }
                            )
                        }
                        item {
                            Spacer(Modifier.height(8.dp))
                            AdminActionHeader("Albums (${albums.size})", "Add Album") {
                                albumDialogTarget = null to true
                            }
                        }
                        items(albums, key = { "alb_${it.id}" }) { album ->
                            AdminRowCard(
                                title = album.title,
                                subtitle = "${album.artistName} • ${album.language} • ${album.releaseYear}",
                                onEdit = { albumDialogTarget = album to false },
                                onDelete = { onDeleteAlbum(album.id) }
                            )
                        }
                    }

                    3 -> {
                        item {
                            AdminActionHeader("Featured Banners (${banners.size})", "Add Banner") {
                                bannerDialogTarget = null to true
                            }
                        }
                        items(banners, key = { "ban_${it.id}" }) { banner ->
                            AdminRowCard(
                                title = banner.title,
                                subtitle = "${banner.badge} • ${banner.subtitle}",
                                onEdit = { bannerDialogTarget = banner to false },
                                onDelete = { onDeleteBanner(banner.id) }
                            )
                        }
                        item {
                            Spacer(Modifier.height(8.dp))
                            AdminActionHeader("Categories & Moods (${categories.size})", "Add Category") {
                                categoryDialogTarget = null to true
                            }
                        }
                        items(categories, key = { "cat_${it.id}" }) { cat ->
                            AdminRowCard(
                                title = cat.name,
                                subtitle = "${cat.kind.uppercase()} • ${cat.subtitle}",
                                onEdit = { categoryDialogTarget = cat to false },
                                onDelete = { onDeleteCategory(cat.id) }
                            )
                        }
                    }

                    4 -> {
                        item {
                            AdminActionHeader("Curated Playlists (${curatedPlaylists.size})", "Add Playlist") {
                                playlistDialogTarget = null to true
                            }
                        }
                        items(curatedPlaylists, key = { "cur_${it.id}" }) { pl ->
                            AdminRowCard(
                                title = pl.title,
                                subtitle = "${pl.category} • ${pl.songIds.size} songs",
                                onEdit = { playlistDialogTarget = pl to false },
                                onDelete = { onDeleteCuratedPlaylist(pl.id) }
                            )
                        }
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text("Registered Listeners (${users.size})", style = MaterialTheme.typography.titleMedium, color = EmeraldAccent)
                        }
                        items(users, key = { "usr_${it.userId}" }) { user ->
                            Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                    Text("${user.email} • ${user.role.uppercase()} • ${user.membershipTier}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    songDialogTarget?.let { (target, _) ->
        SongEditorDialog(initial = target, onSave = onSaveSong, onDismiss = { songDialogTarget = null })
    }
    artistDialogTarget?.let { (target, _) ->
        ArtistEditorDialog(initial = target, onSave = onSaveArtist, onDismiss = { artistDialogTarget = null })
    }
    albumDialogTarget?.let { (target, _) ->
        AlbumEditorDialog(initial = target, onSave = onSaveAlbum, onDismiss = { albumDialogTarget = null })
    }
    bannerDialogTarget?.let { (target, _) ->
        BannerEditorDialog(initial = target, onSave = onSaveBanner, onDismiss = { bannerDialogTarget = null })
    }
    categoryDialogTarget?.let { (target, _) ->
        CategoryEditorDialog(initial = target, onSave = onSaveCategory, onDismiss = { categoryDialogTarget = null })
    }
    playlistDialogTarget?.let { (target, _) ->
        CuratedPlaylistEditorDialog(initial = target, allSongs = songs, onSave = onSaveCuratedPlaylist, onDismiss = { playlistDialogTarget = null })
    }
}

@Composable
private fun AdminMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), tonalElevation = 2.dp, modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.headlineSmall, color = PurpleElectric)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminActionHeader(title: String, buttonText: String, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Button(onClick = onAdd, shape = RoundedCornerShape(12.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text(buttonText)
        }
    }
}

@Composable
private fun AdminRowCard(
    title: String,
    subtitle: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(shape = RoundedCornerShape(14.dp), tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}
