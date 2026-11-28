package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.CuratedPlaylist
import com.example.data.model.FeaturedBanner
import com.example.data.model.MusicCategory
import com.example.data.model.PlayHistoryEntry
import com.example.data.model.PlayableTrack
import com.example.data.model.Song
import com.example.ui.components.MusicArtwork
import com.example.ui.components.parseHexColor
import com.example.ui.theme.PurpleDeep
import com.example.ui.theme.PurpleElectric
import com.example.ui.theme.PurpleGlow
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.VoidBlack
import java.util.Calendar

@Composable
fun HomeScreen(
    displayName: String,
    isOnline: Boolean,
    songs: List<Song>,
    banners: List<FeaturedBanner>,
    categories: List<MusicCategory>,
    artists: List<Artist>,
    albums: List<Album>,
    curatedPlaylists: List<CuratedPlaylist>,
    history: List<PlayHistoryEntry>,
    onPlaySong: (Song, List<Song>) -> Unit,
    onPlayHistoryEntry: (PlayHistoryEntry) -> Unit,
    onOpenCategory: (String, String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenCuratedPlaylist: (String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..21 -> "Good Evening"
            else -> "Late Night Vibe"
        }
    }

    val trending = remember(songs) { songs.filter { it.trending }.ifEmpty { songs.take(6) } }
    val popular = remember(songs) { songs.filter { it.popular }.sortedByDescending { it.playCount }.take(8) }
    val newReleases = remember(songs) { songs.filter { it.newRelease }.ifEmpty { songs.takeLast(6) } }
    val recommended = remember(songs) { songs.filter { it.recommended }.ifEmpty { songs.shuffled().take(6) } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 148.dp)
    ) {
        // Greeting & Brand Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(PurpleDeep.copy(alpha = 0.45f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = RoyalGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.brand_display_name),
                                style = MaterialTheme.typography.labelLarge,
                                color = PurpleElectric
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$greeting, ${displayName.substringBefore(" ")}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.brand_tagline),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        if (!isOnline) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.CloudOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = "You are offline. Downloaded & local device songs in Library play without internet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Featured Music Banners
        item {
            SectionTitle(title = "Featured Showcase", accent = RoyalGold)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(banners, key = { it.id }) { banner ->
                    BannerCard(
                        banner = banner,
                        onPlay = {
                            val targetSong = songs.firstOrNull { it.id == banner.targetSongId } ?: songs.firstOrNull()
                            if (targetSong != null) onPlaySong(targetSong, songs)
                        },
                        onClick = {
                            val cat = banner.targetCategory
                            if (!cat.isNullOrBlank()) {
                                onOpenCategory(cat, "featured")
                            } else {
                                val targetSong = songs.firstOrNull { it.id == banner.targetSongId } ?: songs.firstOrNull()
                                if (targetSong != null) onPlaySong(targetSong, songs)
                            }
                        }
                    )
                }
            }
        }

        // Categories & Moods Chips
        item {
            Spacer(Modifier.height(20.dp))
            SectionTitle(title = "Categories & Moods")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(categories, key = { it.id }) { cat ->
                    val accent = parseHexColor(cat.accentHex)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .clickable { onOpenCategory(cat.name, cat.kind) }
                            .testTag("home_category_${cat.id}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = cat.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }
            }
        }

        // Recently Played
        if (history.isNotEmpty()) {
            item {
                Spacer(Modifier.height(22.dp))
                SectionTitle(title = "Recently Played")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(history, key = { it.id }) { entry ->
                        Column(
                            modifier = Modifier
                                .width(126.dp)
                                .clickable { onPlayHistoryEntry(entry) }
                        ) {
                            MusicArtwork(
                                artworkKey = entry.artworkKey,
                                artworkUrl = entry.artworkUrl,
                                contentDescription = entry.title,
                                modifier = Modifier.size(126.dp),
                                cornerRadius = 16.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(entry.artistName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Trending Songs
        item {
            Spacer(Modifier.height(22.dp))
            SectionTitle(title = "Trending Now", accent = PurpleElectric)
            SongCardShelf(songs = trending, onPlay = { s -> onPlaySong(s, trending) })
        }

        // Daily Music Mixes & Top Charts
        item {
            Spacer(Modifier.height(22.dp))
            SectionTitle(title = "Top Charts & Daily Mixes")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(curatedPlaylists, key = { it.id }) { pl ->
                    Column(
                        modifier = Modifier
                            .width(164.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .clickable { onOpenCuratedPlaylist(pl.id) }
                            .padding(10.dp)
                    ) {
                        MusicArtwork(
                            artworkKey = pl.artworkKey,
                            artworkUrl = pl.artworkUrl,
                            contentDescription = pl.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp),
                            cornerRadius = 14.dp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(pl.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = RoyalGold)
                        Text(pl.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(pl.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Popular Songs
        item {
            Spacer(Modifier.height(22.dp))
            SectionTitle(title = "Popular Hits")
            SongCardShelf(songs = popular, onPlay = { s -> onPlaySong(s, popular) })
        }

        // New Releases
        item {
            Spacer(Modifier.height(22.dp))
            SectionTitle(title = "New Releases")
            SongCardShelf(songs = newReleases, onPlay = { s -> onPlaySong(s, newReleases) })
        }

        // Recommended For You
        item {
            Spacer(Modifier.height(22.dp))
            SectionTitle(title = "Recommended For You")
            SongCardShelf(songs = recommended, onPlay = { s -> onPlaySong(s, recommended) })
        }

        // Top Artists
        item {
            Spacer(Modifier.height(22.dp))
            SectionTitle(title = "Top Artists")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(artists, key = { it.id }) { artist ->
                    Column(
                        modifier = Modifier
                            .width(112.dp)
                            .clickable { onOpenArtist(artist.id) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        MusicArtwork(
                            artworkKey = artist.artworkKey,
                            artworkUrl = artist.imageUrl,
                            contentDescription = artist.name,
                            modifier = Modifier
                                .size(104.dp)
                                .clip(CircleShape)
                                .border(2.dp, PurpleGlow.copy(alpha = 0.6f), CircleShape),
                            cornerRadius = 52.dp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = artist.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = artist.genre,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Popular Albums
        item {
            Spacer(Modifier.height(22.dp))
            SectionTitle(title = "Popular Albums")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(albums, key = { it.id }) { album ->
                    Column(
                        modifier = Modifier
                            .width(152.dp)
                            .clickable { onOpenAlbum(album.id) }
                    ) {
                        MusicArtwork(
                            artworkKey = album.artworkKey,
                            artworkUrl = album.artworkUrl,
                            contentDescription = album.title,
                            modifier = Modifier.size(152.dp),
                            cornerRadius = 18.dp
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(album.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${album.artistName} • ${album.releaseYear}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, accent: Color = MaterialTheme.colorScheme.onBackground) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = accent
        )
    }
}

@Composable
private fun BannerCard(
    banner: FeaturedBanner,
    onPlay: () -> Unit,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(310.dp)
            .height(176.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        MusicArtwork(
            artworkKey = banner.artworkKey,
            artworkUrl = banner.imageUrl,
            contentDescription = banner.title,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 22.dp
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            VoidBlack.copy(alpha = 0.25f),
                            VoidBlack.copy(alpha = 0.9f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                color = PurpleGlow.copy(alpha = 0.85f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = banner.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = banner.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = banner.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFDCD3EE),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = onPlay,
                    shape = CircleShape,
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = VoidBlack),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play featured")
                }
            }
        }
    }
}

@Composable
private fun SongCardShelf(
    songs: List<Song>,
    onPlay: (Song) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(songs, key = { it.id }) { song ->
            Column(
                modifier = Modifier
                    .width(146.dp)
                    .clickable { onPlay(song) }
                    .testTag("home_song_card_${song.id}")
            ) {
                Box {
                    MusicArtwork(
                        artworkKey = song.artworkKey,
                        artworkUrl = song.artworkUrl,
                        contentDescription = song.title,
                        modifier = Modifier.size(146.dp),
                        cornerRadius = 18.dp
                    )
                    Surface(
                        color = VoidBlack.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = song.language,
                            style = MaterialTheme.typography.labelSmall,
                            color = PurpleElectric,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artistName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
