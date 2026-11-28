package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.CuratedPlaylist
import com.example.data.model.FeaturedBanner
import com.example.data.model.MusicCategory
import com.example.data.model.Song

@Composable
fun SongEditorDialog(
    initial: Song?,
    onSave: (Song, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val isNew = initial == null
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var artistName by remember { mutableStateOf(initial?.artistName ?: "") }
    var albumName by remember { mutableStateOf(initial?.albumName ?: "Single") }
    var audioUrl by remember { mutableStateOf(initial?.audioUrl ?: "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3") }
    var artworkUrl by remember { mutableStateOf(initial?.artworkUrl ?: "") }
    var artworkKey by remember { mutableStateOf(initial?.artworkKey ?: "cosmic") }
    var language by remember { mutableStateOf(initial?.language ?: "Hindi") }
    var mood by remember { mutableStateOf(initial?.mood ?: "Romantic") }
    var category by remember { mutableStateOf(initial?.category ?: "Trending") }
    var durationSec by remember { mutableStateOf(((initial?.durationMs ?: 240_000L) / 1000L).toString()) }
    var lyrics by remember { mutableStateOf(initial?.lyrics ?: "") }
    var trending by remember { mutableStateOf(initial?.trending ?: true) }
    var popular by remember { mutableStateOf(initial?.popular ?: false) }
    var newRelease by remember { mutableStateOf(initial?.newRelease ?: true) }
    var recommended by remember { mutableStateOf(initial?.recommended ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Upload / Publish Song" else "Edit Song") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Song Title *") }, singleLine = true)
                OutlinedTextField(value = artistName, onValueChange = { artistName = it }, label = { Text("Artist Name *") }, singleLine = true)
                OutlinedTextField(value = albumName, onValueChange = { albumName = it }, label = { Text("Album Name") }, singleLine = true)
                OutlinedTextField(value = audioUrl, onValueChange = { audioUrl = it }, label = { Text("Authorized Audio URL (MP3/AAC) *") })
                OutlinedTextField(value = artworkUrl, onValueChange = { artworkUrl = it }, label = { Text("Artwork Image URL (optional)") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("cosmic", "acoustic", "classical", "banner").forEach { key ->
                        FilterChip(
                            selected = artworkKey == key,
                            onClick = { artworkKey = key },
                            label = { Text(key) }
                        )
                    }
                }
                OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language (Hindi/Kannada/English/Telugu/Tamil/Punjabi)") }, singleLine = true)
                OutlinedTextField(value = mood, onValueChange = { mood = it }, label = { Text("Mood (Romantic/Sad/Party/Devotional/Workout/Relaxing)") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(value = durationSec, onValueChange = { durationSec = it }, label = { Text("Duration (seconds)") }, singleLine = true)
                OutlinedTextField(value = lyrics, onValueChange = { lyrics = it }, label = { Text("Lyrics") }, maxLines = 4)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = trending, onCheckedChange = { trending = it })
                    Text("Trending", modifier = Modifier.weight(1f))
                    Checkbox(checked = popular, onCheckedChange = { popular = it })
                    Text("Popular", modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = newRelease, onCheckedChange = { newRelease = it })
                    Text("New Release", modifier = Modifier.weight(1f))
                    Checkbox(checked = recommended, onCheckedChange = { recommended = it })
                    Text("Recommended", modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val durMs = (durationSec.toLongOrNull() ?: 240L).coerceAtLeast(10L) * 1000L
                    val song = (initial ?: Song()).copy(
                        title = title,
                        artistName = artistName,
                        albumName = albumName,
                        audioUrl = audioUrl,
                        artworkUrl = artworkUrl.takeIf { it.isNotBlank() },
                        artworkKey = artworkKey,
                        language = language,
                        mood = mood,
                        category = category,
                        durationMs = durMs,
                        lyrics = lyrics,
                        trending = trending,
                        popular = popular,
                        newRelease = newRelease,
                        recommended = recommended,
                        featured = trending
                    )
                    onSave(song, isNew)
                    onDismiss()
                },
                enabled = title.isNotBlank() && artistName.isNotBlank() && audioUrl.length >= 8
            ) {
                Text("Save Song")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ArtistEditorDialog(
    initial: Artist?,
    onSave: (Artist, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val isNew = initial == null
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var bio by remember { mutableStateOf(initial?.bio ?: "") }
    var genre by remember { mutableStateOf(initial?.genre ?: "Pop") }
    var listeners by remember { mutableStateOf((initial?.monthlyListeners ?: 500_000L).toString()) }
    var imageUrl by remember { mutableStateOf(initial?.imageUrl ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Artist" else "Edit Artist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Artist Name *") }, singleLine = true)
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true)
                OutlinedTextField(value = listeners, onValueChange = { listeners = it }, label = { Text("Monthly Listeners") }, singleLine = true)
                OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("Image URL (optional)") })
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, maxLines = 4)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val artist = (initial ?: Artist()).copy(
                        name = name,
                        bio = bio,
                        genre = genre,
                        monthlyListeners = listeners.toLongOrNull() ?: 0L,
                        imageUrl = imageUrl.takeIf { it.isNotBlank() }
                    )
                    onSave(artist, isNew)
                    onDismiss()
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AlbumEditorDialog(
    initial: Album?,
    onSave: (Album, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val isNew = initial == null
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var artistName by remember { mutableStateOf(initial?.artistName ?: "") }
    var language by remember { mutableStateOf(initial?.language ?: "Hindi") }
    var genre by remember { mutableStateOf(initial?.genre ?: "Pop") }
    var year by remember { mutableStateOf((initial?.releaseYear ?: 2026L).toString()) }
    var artworkUrl by remember { mutableStateOf(initial?.artworkUrl ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Album" else "Edit Album") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Album Title *") }, singleLine = true)
                OutlinedTextField(value = artistName, onValueChange = { artistName = it }, label = { Text("Artist Name *") }, singleLine = true)
                OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language") }, singleLine = true)
                OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true)
                OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Release Year") }, singleLine = true)
                OutlinedTextField(value = artworkUrl, onValueChange = { artworkUrl = it }, label = { Text("Artwork URL (optional)") })
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val album = (initial ?: Album()).copy(
                        title = title,
                        artistName = artistName,
                        language = language,
                        genre = genre,
                        releaseYear = year.toLongOrNull() ?: 2026L,
                        artworkUrl = artworkUrl.takeIf { it.isNotBlank() }
                    )
                    onSave(album, isNew)
                    onDismiss()
                },
                enabled = title.isNotBlank() && artistName.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun BannerEditorDialog(
    initial: FeaturedBanner?,
    onSave: (FeaturedBanner, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val isNew = initial == null
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var subtitle by remember { mutableStateOf(initial?.subtitle ?: "") }
    var badge by remember { mutableStateOf(initial?.badge ?: "FEATURED") }
    var targetCategory by remember { mutableStateOf(initial?.targetCategory ?: "") }
    var sortOrder by remember { mutableStateOf((initial?.sortOrder ?: 1L).toString()) }
    var active by remember { mutableStateOf(initial?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Featured Banner" else "Edit Banner") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Banner Title *") }, singleLine = true)
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Subtitle") })
                OutlinedTextField(value = badge, onValueChange = { badge = it }, label = { Text("Badge Label") }, singleLine = true)
                OutlinedTextField(value = targetCategory, onValueChange = { targetCategory = it }, label = { Text("Target Category (optional)") }, singleLine = true)
                OutlinedTextField(value = sortOrder, onValueChange = { sortOrder = it }, label = { Text("Sort Order") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Active on Home")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val banner = (initial ?: FeaturedBanner()).copy(
                        title = title,
                        subtitle = subtitle,
                        badge = badge,
                        targetCategory = targetCategory.takeIf { it.isNotBlank() },
                        sortOrder = sortOrder.toLongOrNull() ?: 1L,
                        active = active
                    )
                    onSave(banner, isNew)
                    onDismiss()
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CategoryEditorDialog(
    initial: MusicCategory?,
    onSave: (MusicCategory, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val isNew = initial == null
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var kind by remember { mutableStateOf(initial?.kind ?: "mood") }
    var subtitle by remember { mutableStateOf(initial?.subtitle ?: "") }
    var accentHex by remember { mutableStateOf(initial?.accentHex ?: "#9D4EDD") }
    var sortOrder by remember { mutableStateOf((initial?.sortOrder ?: 1L).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Category / Mood" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name *") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("language", "mood", "chart", "mix").forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k) })
                    }
                }
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Subtitle") }, singleLine = true)
                OutlinedTextField(value = accentHex, onValueChange = { accentHex = it }, label = { Text("Accent Hex (e.g. #9D4EDD)") }, singleLine = true)
                OutlinedTextField(value = sortOrder, onValueChange = { sortOrder = it }, label = { Text("Sort Order") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cat = (initial ?: MusicCategory()).copy(
                        name = name,
                        kind = kind,
                        subtitle = subtitle,
                        accentHex = accentHex,
                        sortOrder = sortOrder.toLongOrNull() ?: 1L
                    )
                    onSave(cat, isNew)
                    onDismiss()
                },
                enabled = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CuratedPlaylistEditorDialog(
    initial: CuratedPlaylist?,
    allSongs: List<Song>,
    onSave: (CuratedPlaylist, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val isNew = initial == null
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: "Daily Mix") }
    var selectedIds by remember { mutableStateOf(initial?.songIds?.toSet() ?: emptySet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "Add Curated Playlist" else "Edit Curated Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Playlist Title *") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category (Daily Mix / Top Chart)") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") })
                Text("Select Tracks (${selectedIds.size}):", style = MaterialTheme.typography.titleSmall)
                allSongs.take(18).forEach { song ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = song.id in selectedIds,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + song.id else selectedIds - song.id
                            }
                        )
                        Text("${song.title} • ${song.artistName}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pl = (initial ?: CuratedPlaylist()).copy(
                        title = title,
                        description = description,
                        category = category,
                        songIds = selectedIds.toList()
                    )
                    onSave(pl, isNew)
                    onDismiss()
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
