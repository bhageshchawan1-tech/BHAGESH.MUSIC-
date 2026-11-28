package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalAudioEntity
import com.example.data.local.OfflinePlaylistEntity
import com.example.data.local.OfflinePlaylistTrackEntity
import com.example.data.local.UserSettingsState
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.AudioQuality
import com.example.data.model.CuratedPlaylist
import com.example.data.model.FavoriteSong
import com.example.data.model.FeaturedBanner
import com.example.data.model.MusicCategory
import com.example.data.model.PlayHistoryEntry
import com.example.data.model.PlayableTrack
import com.example.data.model.RecentSearchEntry
import com.example.data.model.Song
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserPlaylist
import com.example.data.model.UserProfile
import com.example.data.model.toPlayableTrack
import com.example.data.offline.OfflineMusicRepository
import com.example.data.offline.toPlayableTrack
import com.example.data.remote.DefaultCatalogSeed
import com.example.data.remote.FirestoreMusicRepository
import com.example.player.PlaybackController
import com.example.player.PlaybackUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(
    private val currentUserId: String,
    private val userEmail: String,
    private val userDisplayName: String,
    private val userPhotoUrl: String?,
    private val firestoreRepo: FirestoreMusicRepository,
    private val offlineRepo: OfflineMusicRepository,
    private val preferences: AppPreferences,
    val playbackController: PlaybackController
) : ViewModel() {

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    val settings: StateFlow<UserSettingsState> = preferences.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettingsState())

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    val songsState: StateFlow<UiState<List<Song>>> = firestoreRepo.observeSongs()
        .toUiStateFlow("songs", DefaultCatalogSeed.songs)

    val albums: StateFlow<List<Album>> = firestoreRepo.observeAlbums()
        .catch { e -> handleStreamFallback(e, "albums", DefaultCatalogSeed.albums) { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultCatalogSeed.albums)

    val artists: StateFlow<List<Artist>> = firestoreRepo.observeArtists()
        .catch { e -> handleStreamFallback(e, "artists", DefaultCatalogSeed.artists) { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultCatalogSeed.artists)

    val banners: StateFlow<List<FeaturedBanner>> = firestoreRepo.observeBanners()
        .catch { e -> handleStreamFallback(e, "banners", DefaultCatalogSeed.banners) { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultCatalogSeed.banners)

    val categories: StateFlow<List<MusicCategory>> = firestoreRepo.observeCategories()
        .catch { e -> handleStreamFallback(e, "categories", DefaultCatalogSeed.categories) { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultCatalogSeed.categories)

    val curatedPlaylists: StateFlow<List<CuratedPlaylist>> = firestoreRepo.observeCuratedPlaylists()
        .catch { e -> handleStreamFallback(e, "curated_playlists", DefaultCatalogSeed.curatedPlaylists) { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DefaultCatalogSeed.curatedPlaylists)

    val userProfile: StateFlow<UserProfile?> = firestoreRepo.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapFirestoreError(error, "userProfile")
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val userPlaylistsState: StateFlow<UiState<List<UserPlaylist>>> =
        firestoreRepo.observeUserPlaylists(currentUserId)
            .toUiStateFlow("userPlaylists", emptyList())

    val favorites: StateFlow<List<FavoriteSong>> =
        firestoreRepo.observeFavorites(currentUserId)
            .catch { error ->
                unwrapFirestoreError(error, "favorites")
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val history: StateFlow<List<PlayHistoryEntry>> =
        firestoreRepo.observeHistory(currentUserId)
            .catch { error ->
                unwrapFirestoreError(error, "history")
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val recentSearches: StateFlow<List<RecentSearchEntry>> =
        firestoreRepo.observeRecentSearches(currentUserId)
            .catch { error ->
                unwrapFirestoreError(error, "searches")
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val downloadedSongs: StateFlow<List<DownloadedSongEntity>> =
        offlineRepo.downloadedSongs
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localAudioFiles: StateFlow<List<LocalAudioEntity>> =
        offlineRepo.localAudioFiles
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val offlinePlaylists: StateFlow<List<OfflinePlaylistEntity>> =
        offlineRepo.offlinePlaylists
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val downloadProgress: StateFlow<Map<String, Float>> = offlineRepo.downloadProgress

    private val _isAdminVerified = MutableStateFlow(
        userEmail.equals("bhageshchawan1@gmail.com", ignoreCase = true)
    )
    val isAdmin: StateFlow<Boolean> = combine(_isAdminVerified, userProfile) { emailAdmin, profile ->
        emailAdmin || profile?.role == "admin"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), _isAdminVerified.value)

    private val _adminUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val adminUsers: StateFlow<List<UserProfile>> = _adminUsers.asStateFlow()

    val isCurrentTrackFavorite: StateFlow<Boolean> = combine(playbackState, favorites) { pb, favs ->
        val id = pb.currentTrack?.id ?: return@combine false
        favs.any { it.songId == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    init {
        viewModelScope.launch {
            firestoreRepo.ensureUserProfile(
                uid = currentUserId,
                displayName = userDisplayName,
                email = userEmail,
                photoUrl = userPhotoUrl
            )
        }
        viewModelScope.launch {
            combine(songsState, downloadedSongs) { songsUi, downloaded ->
                val songs = (songsUi as? UiState.Success)?.data ?: DefaultCatalogSeed.songs
                val downloadMap = downloaded.associateBy { it.songId }
                songs.map { s -> s.toPlayableTrack(downloadMap[s.id]?.localFilePath) }
            }.collect { playableCatalog ->
                playbackController.restoreLastSessionIfNeeded(playableCatalog)
            }
        }
    }

    fun startAdminUsersListenerIfAuthorized() {
        if (!isAdmin.value) return
        viewModelScope.launch {
            firestoreRepo.observeAllUsersForAdmin()
                .catch { error -> unwrapFirestoreError(error, "adminUsers") }
                .collect { _adminUsers.value = it }
        }
    }

    // --- PLAYBACK HELPERS ---

    fun toPlayable(song: Song): PlayableTrack {
        val localPath = downloadedSongs.value.firstOrNull { it.songId == song.id }?.localFilePath
        return song.toPlayableTrack(localPath)
    }

    fun playSong(song: Song, contextList: List<Song>) {
        val list = if (contextList.isEmpty()) listOf(song) else contextList
        val tracks = list.map { toPlayable(it) }
        val idx = tracks.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        playbackController.playQueue(tracks, idx)
    }

    fun playTracks(tracks: List<PlayableTrack>, startIndex: Int = 0) {
        playbackController.playQueue(tracks, startIndex)
    }

    fun playDownloadedSong(entity: DownloadedSongEntity, all: List<DownloadedSongEntity>) {
        val tracks = all.map { it.toPlayableTrack() }
        val idx = tracks.indexOfFirst { it.id == entity.songId }.coerceAtLeast(0)
        playbackController.playQueue(tracks, idx)
    }

    fun playLocalAudio(entity: LocalAudioEntity, all: List<LocalAudioEntity>) {
        val tracks = all.map { it.toPlayableTrack() }
        val idx = tracks.indexOfFirst { it.playbackUri == entity.uri }.coerceAtLeast(0)
        playbackController.playQueue(tracks, idx)
    }

    fun recordPlayedTrack(track: PlayableTrack) {
        if (track.isLocalDeviceFile) return
        viewModelScope.launch {
            firestoreRepo.recordPlayHistory(track)
        }
    }

    // --- USER ACTIONS ---

    fun toggleFavorite(track: PlayableTrack) {
        val isFav = favorites.value.any { it.songId == track.id }
        viewModelScope.launch {
            val res = firestoreRepo.toggleFavorite(track, isFav)
            res.onSuccess {
                emitToast(if (isFav) "Removed from Favorites" else "Added to Favorites")
            }.onFailure {
                emitToast(it.localizedMessage ?: "Failed to update favorites")
            }
        }
    }

    fun createUserPlaylist(title: String, description: String) {
        viewModelScope.launch {
            firestoreRepo.createUserPlaylist(title, description)
                .onSuccess { emitToast("Playlist \"$title\" created") }
                .onFailure { emitToast(it.localizedMessage ?: "Could not create playlist") }
        }
    }

    fun updateUserPlaylist(playlist: UserPlaylist, title: String, description: String, songIds: List<String>) {
        viewModelScope.launch {
            firestoreRepo.updateUserPlaylist(playlist, title, description, songIds)
                .onSuccess { emitToast("Playlist updated") }
                .onFailure { emitToast(it.localizedMessage ?: "Update failed") }
        }
    }

    fun addSongToUserPlaylist(playlist: UserPlaylist, songId: String) {
        if (playlist.songIds.contains(songId)) {
            emitToast("Already in \"${playlist.title}\"")
            return
        }
        updateUserPlaylist(playlist, playlist.title, playlist.description, playlist.songIds + songId)
    }

    fun removeSongFromUserPlaylist(playlist: UserPlaylist, songId: String) {
        updateUserPlaylist(playlist, playlist.title, playlist.description, playlist.songIds - songId)
    }

    fun deleteUserPlaylist(playlistId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteUserPlaylist(playlistId)
                .onSuccess { emitToast("Playlist deleted") }
                .onFailure { emitToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun saveSearchQuery(query: String) {
        if (query.trim().length < 2) return
        viewModelScope.launch { firestoreRepo.saveRecentSearch(query) }
    }

    fun deleteRecentSearch(searchId: String) {
        viewModelScope.launch { firestoreRepo.clearRecentSearch(searchId) }
    }

    fun updateProfilePreferences(displayName: String, preferredLanguage: String) {
        viewModelScope.launch {
            firestoreRepo.updateUserPreferences(currentUserId, displayName, preferredLanguage)
                .onSuccess {
                    preferences.setPreferredLanguage(preferredLanguage)
                    emitToast("Profile preferences saved")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed updating profile") }
        }
    }

    // --- OFFLINE DOWNLOADS & LOCAL STORAGE ---

    fun downloadSong(song: Song) {
        viewModelScope.launch {
            val st = settings.value
            emitToast("Downloading \"${song.title}\"...")
            offlineRepo.downloadSong(song, st.downloadQuality, st.wifiOnlyDownloads)
                .onSuccess { emitToast("Downloaded \"${song.title}\" for offline playback") }
                .onFailure { emitToast(it.localizedMessage ?: "Download failed") }
        }
    }

    fun deleteDownload(songId: String) {
        viewModelScope.launch {
            offlineRepo.deleteDownload(songId)
                .onSuccess { emitToast("Download removed") }
                .onFailure { emitToast("Could not remove download") }
        }
    }

    fun scanDeviceAudio() {
        viewModelScope.launch {
            offlineRepo.scanDeviceAudio()
                .onSuccess { count -> emitToast("Scanned $count audio tracks from phone storage") }
                .onFailure { emitToast(it.localizedMessage ?: "Unable to scan device storage") }
        }
    }

    fun importLocalAudio(uri: Uri) {
        viewModelScope.launch {
            offlineRepo.importLocalAudioUri(uri)
                .onSuccess { emitToast("Imported \"${it.title}\" to Offline Library") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed importing audio file") }
        }
    }

    fun removeLocalAudio(uri: String) {
        viewModelScope.launch {
            offlineRepo.removeLocalAudio(uri)
            emitToast("Removed local audio track")
        }
    }

    fun createOfflinePlaylist(name: String, description: String) {
        viewModelScope.launch {
            offlineRepo.createOfflinePlaylist(name, description)
            emitToast("Offline playlist \"$name\" created")
        }
    }

    fun deleteOfflinePlaylist(id: Long) {
        viewModelScope.launch {
            offlineRepo.deleteOfflinePlaylist(id)
            emitToast("Offline playlist deleted")
        }
    }

    fun observeOfflinePlaylistTracks(playlistId: Long): Flow<List<OfflinePlaylistTrackEntity>> =
        offlineRepo.observeOfflinePlaylistTracks(playlistId)

    fun addTrackToOfflinePlaylist(playlistId: Long, track: PlayableTrack) {
        viewModelScope.launch {
            offlineRepo.addTrackToOfflinePlaylist(playlistId, track)
            emitToast("Added \"${track.title}\" to offline playlist")
        }
    }

    fun removeTrackFromOfflinePlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            offlineRepo.removeTrackFromOfflinePlaylist(playlistId, trackId)
            emitToast("Removed track from offline playlist")
        }
    }

    // --- AUDIO & APP SETTINGS ---

    fun updateEqualizer(enabled: Boolean, presetName: String, bands: List<Int>, bassStrength: Int) {
        viewModelScope.launch {
            preferences.setEqualizer(enabled, presetName, bands, bassStrength)
        }
    }

    fun setCrossfadeSeconds(seconds: Int) = viewModelScope.launch { preferences.setCrossfadeSeconds(seconds) }
    fun setGaplessPlayback(enabled: Boolean) = viewModelScope.launch { preferences.setGaplessPlayback(enabled) }
    fun setStreamingQuality(quality: AudioQuality) = viewModelScope.launch { preferences.setStreamingQuality(quality) }
    fun setDownloadQuality(quality: AudioQuality) = viewModelScope.launch { preferences.setDownloadQuality(quality) }
    fun setWifiOnlyDownloads(enabled: Boolean) = viewModelScope.launch { preferences.setWifiOnlyDownloads(enabled) }
    fun setDataSaver(enabled: Boolean) = viewModelScope.launch { preferences.setDataSaver(enabled) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { preferences.setThemeMode(mode) }
    fun setPreferredLanguage(lang: String) = viewModelScope.launch { preferences.setPreferredLanguage(lang) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { preferences.setNotificationsEnabled(enabled) }

    // --- ADMIN ACTIONS ---

    fun seedCatalogToCloud() {
        viewModelScope.launch {
            firestoreRepo.seedCatalogToFirestore()
                .onSuccess { emitToast("Catalog synced to Cloud Firestore") }
                .onFailure { emitToast(it.localizedMessage ?: "Admin seed failed") }
        }
    }

    fun adminSaveSong(song: Song, isNew: Boolean) {
        viewModelScope.launch {
            firestoreRepo.upsertSong(song, isNew)
                .onSuccess { emitToast(if (isNew) "Song published" else "Song updated") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed saving song") }
        }
    }

    fun adminDeleteSong(songId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteSong(songId)
                .onSuccess { emitToast("Song deleted") }
                .onFailure { emitToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adminSaveArtist(artist: Artist, isNew: Boolean) {
        viewModelScope.launch {
            firestoreRepo.upsertArtist(artist, isNew)
                .onSuccess { emitToast("Artist saved") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed saving artist") }
        }
    }

    fun adminDeleteArtist(artistId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteArtist(artistId)
                .onSuccess { emitToast("Artist deleted") }
                .onFailure { emitToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adminSaveAlbum(album: Album, isNew: Boolean) {
        viewModelScope.launch {
            firestoreRepo.upsertAlbum(album, isNew)
                .onSuccess { emitToast("Album saved") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed saving album") }
        }
    }

    fun adminDeleteAlbum(albumId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteAlbum(albumId)
                .onSuccess { emitToast("Album deleted") }
                .onFailure { emitToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adminSaveBanner(banner: FeaturedBanner, isNew: Boolean) {
        viewModelScope.launch {
            firestoreRepo.upsertBanner(banner, isNew)
                .onSuccess { emitToast("Featured banner saved") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed saving banner") }
        }
    }

    fun adminDeleteBanner(bannerId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteBanner(bannerId)
                .onSuccess { emitToast("Banner deleted") }
                .onFailure { emitToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adminSaveCategory(category: MusicCategory, isNew: Boolean) {
        viewModelScope.launch {
            firestoreRepo.upsertCategory(category, isNew)
                .onSuccess { emitToast("Category saved") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed saving category") }
        }
    }

    fun adminDeleteCategory(categoryId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteCategory(categoryId)
                .onSuccess { emitToast("Category deleted") }
                .onFailure { emitToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adminSaveCuratedPlaylist(playlist: CuratedPlaylist, isNew: Boolean) {
        viewModelScope.launch {
            firestoreRepo.upsertCuratedPlaylist(playlist, isNew)
                .onSuccess { emitToast("Curated playlist saved") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed saving playlist") }
        }
    }

    fun adminDeleteCuratedPlaylist(playlistId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteCuratedPlaylist(playlistId)
                .onSuccess { emitToast("Curated playlist deleted") }
                .onFailure { emitToast(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    private fun <T> Flow<List<T>>.toUiStateFlow(tag: String, initial: List<T>): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w("MainViewModel", "Error observing $tag", root)
                emit(UiState.Error(root.message ?: "Failed loading $tag"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(initial))

    private suspend fun <T> handleStreamFallback(
        error: Throwable,
        tag: String,
        fallback: T,
        emitFallback: suspend (T) -> Unit
    ) {
        unwrapFirestoreError(error, tag)
        emitFallback(fallback)
    }

    private fun unwrapFirestoreError(error: Throwable, tag: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w("MainViewModel", "Firestore stream warning ($tag)", firestoreError ?: error)
    }

    override fun onCleared() {
        super.onCleared()
        playbackController.release()
    }
}
