package com.example.data.offline

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.local.BhageshMusicDatabase
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalAudioEntity
import com.example.data.local.OfflinePlaylistEntity
import com.example.data.local.OfflinePlaylistTrackEntity
import com.example.data.model.AudioQuality
import com.example.data.model.PlayableTrack
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class OfflineMusicRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val dao = BhageshMusicDatabase.getInstance(appContext).musicDao()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    val downloadedSongs: Flow<List<DownloadedSongEntity>> = dao.observeDownloadedSongs()
    val localAudioFiles: Flow<List<LocalAudioEntity>> = dao.observeLocalAudio()
    val offlinePlaylists: Flow<List<OfflinePlaylistEntity>> = dao.observeOfflinePlaylists()

    fun observeOfflinePlaylistTracks(playlistId: Long): Flow<List<OfflinePlaylistTrackEntity>> =
        dao.observeOfflinePlaylistTracks(playlistId)

    fun isOnWifi(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    suspend fun downloadSong(song: Song, quality: AudioQuality, wifiOnly: Boolean): Result<DownloadedSongEntity> =
        withContext(Dispatchers.IO) {
            try {
                if (wifiOnly && !isOnWifi()) {
                    return@withContext Result.failure(IllegalStateException("Wi-Fi only downloads enabled. Connect to Wi-Fi or disable the toggle in Settings."))
                }
                val sourceUrl = if (quality == AudioQuality.HIGH || quality == AudioQuality.LOSSLESS) {
                    song.highQualityUrl?.takeIf { it.isNotBlank() } ?: song.audioUrl
                } else {
                    song.audioUrl
                }
                require(sourceUrl.startsWith("http://") || sourceUrl.startsWith("https://")) {
                    "Cannot download a local or invalid audio URI."
                }

                val downloadsDir = File(appContext.filesDir, "downloads").apply { mkdirs() }
                val safeName = song.id.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                val targetFile = File(downloadsDir, "$safeName.mp3")
                val tempFile = File(downloadsDir, "$safeName.tmp")

                _downloadProgress.update { it + (song.id to 0.02f) }

                val request = Request.Builder().url(sourceUrl).build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Download failed with HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty audio response")
                    val totalBytes = body.contentLength()
                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var bytesRead: Int
                            var downloaded = 0L
                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                downloaded += bytesRead
                                if (totalBytes > 0) {
                                    val pct = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 0.99f)
                                    _downloadProgress.update { it + (song.id to pct) }
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                val entity = DownloadedSongEntity(
                    songId = song.id,
                    title = song.title,
                    artistId = song.artistId,
                    artistName = song.artistName,
                    albumId = song.albumId,
                    albumName = song.albumName,
                    localFilePath = targetFile.toURI().toString(),
                    artworkKey = song.artworkKey,
                    artworkUrl = song.artworkUrl,
                    durationMs = song.durationMs,
                    fileSizeBytes = targetFile.length(),
                    quality = quality.bitrateLabel,
                    language = song.language,
                    mood = song.mood,
                    lyrics = song.lyrics
                )
                dao.upsertDownloadedSong(entity)
                _downloadProgress.update { it - song.id }
                Result.success(entity)
            } catch (e: Exception) {
                _downloadProgress.update { it - song.id }
                Result.failure(e)
            }
        }

    suspend fun deleteDownload(songId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val existing = dao.getDownloadedSong(songId)
            if (existing != null) {
                runCatching {
                    val file = File(Uri.parse(existing.localFilePath).path ?: "")
                    if (file.exists()) file.delete()
                }
            }
            dao.deleteDownloadedSong(songId)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun scanDeviceAudio(): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val found = mutableListOf<LocalAudioEntity>()
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.IS_MUSIC
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            appContext.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.TITLE} ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val duration = cursor.getLong(durationCol)
                    if (duration < 5000L) continue
                    found += LocalAudioEntity(
                        uri = contentUri.toString(),
                        title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Audio Track",
                        artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Local Artist",
                        album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Device Storage",
                        durationMs = duration,
                        sizeBytes = cursor.getLong(sizeCol),
                        mimeType = cursor.getString(mimeCol) ?: "audio/mpeg"
                    )
                }
            }
            if (found.isNotEmpty()) {
                dao.upsertLocalAudio(found)
            }
            Result.success(found.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importLocalAudioUri(uri: Uri): Result<LocalAudioEntity> = withContext(Dispatchers.IO) {
        try {
            val resolver = appContext.contentResolver
            var displayName = "Imported Audio"
            var sizeBytes = 0L
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }

            val importDir = File(appContext.filesDir, "imported_audio").apply { mkdirs() }
            val safeFileName = "${System.currentTimeMillis()}_${displayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")}"
            val destFile = File(importDir, safeFileName)
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Unable to read selected audio file.")

            val retriever = MediaMetadataRetriever()
            var title = displayName.substringBeforeLast('.')
            var artist = "Imported Track"
            var album = "Phone Storage"
            var durationMs = 180_000L
            try {
                retriever.setDataSource(destFile.absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }?.let { title = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }?.let { artist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }?.let { album = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { durationMs = it }
            } catch (_: Exception) {
            } finally {
                runCatching { retriever.release() }
            }

            val entity = LocalAudioEntity(
                uri = destFile.toURI().toString(),
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs.coerceAtLeast(1000L),
                sizeBytes = if (sizeBytes > 0L) sizeBytes else destFile.length(),
                mimeType = resolver.getType(uri) ?: "audio/mpeg"
            )
            dao.upsertLocalAudio(listOf(entity))
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun removeLocalAudio(uri: String) = withContext(Dispatchers.IO) {
        if (uri.startsWith("file:")) {
            runCatching {
                val f = File(Uri.parse(uri).path ?: "")
                if (f.exists()) f.delete()
            }
        }
        dao.deleteLocalAudio(uri)
    }

    suspend fun createOfflinePlaylist(name: String, description: String): Long = withContext(Dispatchers.IO) {
        dao.insertOfflinePlaylist(
            OfflinePlaylistEntity(
                name = name.trim().ifBlank { "Offline Mix" },
                description = description.trim()
            )
        )
    }

    suspend fun deleteOfflinePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        dao.deleteOfflinePlaylistTracks(playlistId)
        dao.deleteOfflinePlaylist(playlistId)
    }

    suspend fun addTrackToOfflinePlaylist(playlistId: Long, track: PlayableTrack) = withContext(Dispatchers.IO) {
        dao.upsertOfflinePlaylistTrack(
            OfflinePlaylistTrackEntity(
                playlistId = playlistId,
                trackId = track.id,
                title = track.title,
                artistName = track.artistName,
                albumName = track.albumName,
                playbackUri = track.playbackUri,
                artworkKey = track.artworkKey,
                artworkUrl = track.artworkUrl,
                durationMs = track.durationMs,
                isLocalDeviceFile = track.isLocalDeviceFile
            )
        )
    }

    suspend fun removeTrackFromOfflinePlaylist(playlistId: Long, trackId: String) = withContext(Dispatchers.IO) {
        dao.removeOfflinePlaylistTrack(playlistId, trackId)
    }
}

fun DownloadedSongEntity.toPlayableTrack(): PlayableTrack = PlayableTrack(
    id = songId,
    title = title,
    artistId = artistId,
    artistName = artistName,
    albumId = albumId,
    albumName = albumName,
    audioUrl = localFilePath,
    localFilePath = localFilePath,
    artworkKey = artworkKey,
    artworkUrl = artworkUrl,
    durationMs = durationMs,
    language = language,
    category = "Downloaded",
    mood = mood,
    lyrics = lyrics,
    isLocalDeviceFile = false,
    isDownloaded = true
)

fun LocalAudioEntity.toPlayableTrack(): PlayableTrack = PlayableTrack(
    id = "local_${uri.hashCode()}",
    title = title,
    artistId = "local_artist",
    artistName = artist,
    albumId = "local_album",
    albumName = album,
    audioUrl = uri,
    localFilePath = uri,
    artworkKey = "acoustic",
    durationMs = durationMs,
    language = "Local",
    category = "Phone Storage",
    mood = "Offline",
    lyrics = "",
    isLocalDeviceFile = true,
    isDownloaded = false
)

fun OfflinePlaylistTrackEntity.toPlayableTrack(): PlayableTrack = PlayableTrack(
    id = trackId,
    title = title,
    artistId = "offline",
    artistName = artistName,
    albumId = "offline_album",
    albumName = albumName,
    audioUrl = playbackUri,
    localFilePath = playbackUri,
    artworkKey = artworkKey,
    artworkUrl = artworkUrl,
    durationMs = durationMs,
    language = "Offline",
    category = "Offline Playlist",
    mood = "Offline",
    isLocalDeviceFile = isLocalDeviceFile,
    isDownloaded = !isLocalDeviceFile
)
