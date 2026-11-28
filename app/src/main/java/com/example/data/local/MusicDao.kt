package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Query("SELECT * FROM downloaded_songs ORDER BY downloadedAt DESC")
    fun observeDownloadedSongs(): Flow<List<DownloadedSongEntity>>

    @Query("SELECT * FROM downloaded_songs WHERE songId = :songId LIMIT 1")
    suspend fun getDownloadedSong(songId: String): DownloadedSongEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownloadedSong(entity: DownloadedSongEntity)

    @Query("DELETE FROM downloaded_songs WHERE songId = :songId")
    suspend fun deleteDownloadedSong(songId: String)

    @Query("SELECT * FROM local_audio ORDER BY title ASC")
    fun observeLocalAudio(): Flow<List<LocalAudioEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalAudio(items: List<LocalAudioEntity>)

    @Query("DELETE FROM local_audio WHERE uri = :uri")
    suspend fun deleteLocalAudio(uri: String)

    @Query("SELECT * FROM offline_playlists ORDER BY createdAt DESC")
    fun observeOfflinePlaylists(): Flow<List<OfflinePlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOfflinePlaylist(playlist: OfflinePlaylistEntity): Long

    @Query("DELETE FROM offline_playlists WHERE id = :playlistId")
    suspend fun deleteOfflinePlaylist(playlistId: Long)

    @Query("DELETE FROM offline_playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deleteOfflinePlaylistTracks(playlistId: Long)

    @Query("SELECT * FROM offline_playlist_tracks WHERE playlistId = :playlistId ORDER BY addedAt ASC")
    fun observeOfflinePlaylistTracks(playlistId: Long): Flow<List<OfflinePlaylistTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflinePlaylistTrack(track: OfflinePlaylistTrackEntity)

    @Query("DELETE FROM offline_playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeOfflinePlaylistTrack(playlistId: Long, trackId: String)
}
