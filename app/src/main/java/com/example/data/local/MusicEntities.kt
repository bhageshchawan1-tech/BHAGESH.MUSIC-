package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "downloaded_songs")
data class DownloadedSongEntity(
    @PrimaryKey val songId: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String,
    val albumName: String,
    val localFilePath: String,
    val artworkKey: String,
    val artworkUrl: String?,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val quality: String,
    val language: String,
    val mood: String,
    val lyrics: String,
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_audio")
data class LocalAudioEntity(
    @PrimaryKey val uri: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "offline_playlists")
data class OfflinePlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "offline_playlist_tracks",
    primaryKeys = ["playlistId", "trackId"]
)
data class OfflinePlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val title: String,
    val artistName: String,
    val albumName: String,
    val playbackUri: String,
    val artworkKey: String,
    val artworkUrl: String?,
    val durationMs: Long,
    val isLocalDeviceFile: Boolean,
    val addedAt: Long = System.currentTimeMillis()
)
