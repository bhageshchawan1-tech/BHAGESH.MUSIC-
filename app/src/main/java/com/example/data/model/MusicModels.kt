package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AudioQuality(val label: String, val bitrateLabel: String, val maxBitrateBps: Int) {
    DATA_SAVER("Data Saver", "96 kbps", 96_000),
    NORMAL("Normal", "160 kbps", 160_000),
    HIGH("High", "320 kbps", 320_000),
    LOSSLESS("Studio HD", "Lossless", Int.MAX_VALUE)
}

enum class RepeatModeOption(val label: String) {
    OFF("Repeat Off"),
    ALL("Repeat All"),
    ONE("Repeat One")
}

enum class ThemeMode(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Daylight"),
    SYSTEM("System Default")
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = "user",
    val membershipTier: String = "free",
    val preferredLanguage: String = "All Languages",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Song(
    @DocumentId val id: String = "",
    val title: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val albumId: String = "",
    val albumName: String = "",
    val audioUrl: String = "",
    val highQualityUrl: String? = null,
    val artworkKey: String = "cosmic",
    val artworkUrl: String? = null,
    val durationMs: Long = 0L,
    val language: String = "English",
    val category: String = "Trending",
    val mood: String = "Party",
    val lyrics: String = "",
    val trending: Boolean = false,
    val popular: Boolean = false,
    val newRelease: Boolean = false,
    val recommended: Boolean = false,
    val featured: Boolean = false,
    val playCount: Long = 0L,
    val uploaderId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Album(
    @DocumentId val id: String = "",
    val title: String = "",
    val artistId: String = "",
    val artistName: String = "",
    val artworkKey: String = "cosmic",
    val artworkUrl: String? = null,
    val releaseYear: Long = 2026L,
    val language: String = "English",
    val genre: String = "Electronic",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Artist(
    @DocumentId val id: String = "",
    val name: String = "",
    val bio: String = "",
    val artworkKey: String = "cosmic",
    val imageUrl: String? = null,
    val genre: String = "Pop",
    val monthlyListeners: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FeaturedBanner(
    @DocumentId val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val badge: String = "FEATURED",
    val artworkKey: String = "banner",
    val imageUrl: String? = null,
    val targetSongId: String? = null,
    val targetCategory: String? = null,
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MusicCategory(
    @DocumentId val id: String = "",
    val name: String = "",
    val kind: String = "mood",
    val accentHex: String = "#9D4EDD",
    val subtitle: String = "",
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CuratedPlaylist(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val artworkKey: String = "cosmic",
    val artworkUrl: String? = null,
    val category: String = "Daily Mix",
    val songIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPlaylist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val artworkKey: String = "cosmic",
    val songIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteSong(
    @DocumentId val id: String = "",
    val userId: String = "",
    val songId: String = "",
    val title: String = "",
    val artistName: String = "",
    val albumName: String = "",
    val artworkKey: String = "cosmic",
    val artworkUrl: String? = null,
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val songId: String = "",
    val title: String = "",
    val artistName: String = "",
    val albumName: String = "",
    val artworkKey: String = "cosmic",
    val artworkUrl: String? = null,
    val audioUrl: String = "",
    val durationMs: Long = 0L,
    @ServerTimestamp val playedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecentSearchEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val query: String = "",
    @ServerTimestamp val searchedAt: Timestamp? = null
)

data class PlayableTrack(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String,
    val albumName: String,
    val audioUrl: String,
    val highQualityUrl: String? = null,
    val localFilePath: String? = null,
    val artworkKey: String = "cosmic",
    val artworkUrl: String? = null,
    val durationMs: Long = 0L,
    val language: String = "English",
    val category: String = "Music",
    val mood: String = "Chill",
    val lyrics: String = "",
    val isLocalDeviceFile: Boolean = false,
    val isDownloaded: Boolean = false
) {
    val playbackUri: String
        get() = localFilePath?.takeIf { it.isNotBlank() } ?: audioUrl
}

fun Song.toPlayableTrack(localFilePath: String? = null): PlayableTrack = PlayableTrack(
    id = id,
    title = title,
    artistId = artistId,
    artistName = artistName,
    albumId = albumId,
    albumName = albumName,
    audioUrl = audioUrl,
    highQualityUrl = highQualityUrl,
    localFilePath = localFilePath,
    artworkKey = artworkKey,
    artworkUrl = artworkUrl,
    durationMs = durationMs,
    language = language,
    category = category,
    mood = mood,
    lyrics = lyrics,
    isLocalDeviceFile = false,
    isDownloaded = !localFilePath.isNullOrBlank()
)
