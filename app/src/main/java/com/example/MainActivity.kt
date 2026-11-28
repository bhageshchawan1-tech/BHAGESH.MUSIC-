package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.auth.GoogleAuthHelper
import com.example.data.local.AppPreferences
import com.example.data.local.UserSettingsState
import com.example.data.model.PlayableTrack
import com.example.data.model.Song
import com.example.data.model.UiState
import com.example.data.model.toPlayableTrack
import com.example.data.offline.OfflineMusicRepository
import com.example.data.remote.DefaultCatalogSeed
import com.example.data.remote.FirestoreMusicRepository
import com.example.player.PlaybackController
import com.example.ui.MainViewModel
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.PlaylistPickerDialog
import com.example.ui.navigation.AdminDashboardRoute
import com.example.ui.navigation.AlbumDetailRoute
import com.example.ui.navigation.ArtistDetailRoute
import com.example.ui.navigation.CategoryDiscoveryRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.LibraryRoute
import com.example.ui.navigation.MonetizationRoute
import com.example.ui.navigation.OfflinePlaylistDetailRoute
import com.example.ui.navigation.PlaylistDetailRoute
import com.example.ui.navigation.ProfileRoute
import com.example.ui.navigation.SearchRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.ArtistDetailScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CategoryDiscoveryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.MonetizationScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.OfflinePlaylistDetailScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.ProfileAccountScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BhageshMusicTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appContext = applicationContext
            val preferences = remember(appContext) { AppPreferences(appContext) }
            val settings by preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettingsState())

            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            DisposableEffect(Unit) {
                val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            BhageshMusicTheme(themeMode = settings.themeMode) {
                val activeUser = currentUser
                if (activeUser == null) {
                    AuthScreen(
                        onAuthSuccess = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                } else {
                    key(activeUser.uid) {
                        AuthenticatedBhageshApp(
                            user = activeUser,
                            preferences = preferences
                        )
                    }
                }
            }
        }
    }
}

private data class TopLevelTab(
    val label: String,
    val icon: ImageVector,
    val route: Any,
    val testTag: String
)

@Composable
private fun AuthenticatedBhageshApp(
    user: FirebaseUser,
    preferences: AppPreferences
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val firestoreRepo = FirestoreMusicRepository(appContext)
                val offlineRepo = OfflineMusicRepository(appContext)
                var onTrackStartedCallback: (PlayableTrack) -> Unit = {}
                val playbackController = PlaybackController(appContext, preferences) { track ->
                    onTrackStartedCallback(track)
                }
                MainViewModel(
                    currentUserId = user.uid,
                    userEmail = user.email ?: "",
                    userDisplayName = user.displayName ?: "Listener",
                    userPhotoUrl = user.photoUrl?.toString(),
                    firestoreRepo = firestoreRepo,
                    offlineRepo = offlineRepo,
                    preferences = preferences,
                    playbackController = playbackController
                ).also { vm ->
                    onTrackStartedCallback = { track -> vm.recordPlayedTrack(track) }
                }
            }
        }
    )

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val songsState by viewModel.songsState.collectAsStateWithLifecycle()
    val songs = (songsState as? UiState.Success)?.data ?: DefaultCatalogSeed.songs
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val banners by viewModel.banners.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val curatedPlaylists by viewModel.curatedPlaylists.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val userPlaylistsState by viewModel.userPlaylistsState.collectAsStateWithLifecycle()
    val userPlaylists = (userPlaylistsState as? UiState.Success)?.data ?: emptyList()
    val offlinePlaylists by viewModel.offlinePlaylists.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val downloadedSongs by viewModel.downloadedSongs.collectAsStateWithLifecycle()
    val localAudioFiles by viewModel.localAudioFiles.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val adminUsers by viewModel.adminUsers.collectAsStateWithLifecycle()
    val isCurrentFav by viewModel.isCurrentTrackFavorite.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    var isFullPlayerOpen by remember { mutableStateOf(false) }
    var playlistPickerTrack by remember { mutableStateOf<PlayableTrack?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collectLatest { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val topTabs = remember {
        listOf(
            TopLevelTab("Home", Icons.Filled.Home, HomeRoute, "nav_home"),
            TopLevelTab("Discover", Icons.Filled.Search, SearchRoute, "nav_search"),
            TopLevelTab("Library", Icons.Filled.LibraryMusic, LibraryRoute, "nav_library"),
            TopLevelTab("Profile", Icons.Filled.Person, ProfileRoute, "nav_profile")
        )
    }

    val isTopLevelRoute = topTabs.any { tab -> currentDest?.hasRoute(tab.route::class) == true }

    val navigateToTab: (Any) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val downloadTrackHelper: (PlayableTrack) -> Unit = { track ->
        val matched = songs.firstOrNull { it.id == track.id } ?: Song(
            id = track.id,
            title = track.title,
            artistId = track.artistId,
            artistName = track.artistName,
            albumId = track.albumId,
            albumName = track.albumName,
            audioUrl = track.audioUrl,
            highQualityUrl = track.highQualityUrl,
            artworkKey = track.artworkKey,
            artworkUrl = track.artworkUrl,
            durationMs = track.durationMs,
            language = track.language,
            category = track.category,
            mood = track.mood,
            lyrics = track.lyrics
        )
        viewModel.downloadSong(matched)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail && isTopLevelRoute) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    topTabs.forEach { tab ->
                        val selected = currentDest?.hasRoute(tab.route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    Column(
                        modifier = if (!isTopLevelRoute || useRail) Modifier.navigationBarsPadding() else Modifier
                    ) {
                        if (playback.currentTrack != null && !isFullPlayerOpen) {
                            MiniPlayerBar(
                                playback = playback,
                                isFavorite = isCurrentFav,
                                onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                                onSkipNext = { viewModel.playbackController.skipNext() },
                                onToggleFavorite = {
                                    playback.currentTrack?.let { viewModel.toggleFavorite(it) }
                                },
                                onOpenFullPlayer = { isFullPlayerOpen = true }
                            )
                        }
                        if (!useRail && isTopLevelRoute) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                topTabs.forEach { tab ->
                                    val selected = currentDest?.hasRoute(tab.route::class) == true
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(tab.route) },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag(tab.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            displayName = userProfile?.displayName?.ifBlank { null }
                                ?: user.displayName ?: "Listener",
                            isOnline = playback.isOnlineAvailable,
                            songs = songs,
                            banners = banners,
                            categories = categories,
                            artists = artists,
                            albums = albums,
                            curatedPlaylists = curatedPlaylists,
                            history = history,
                            onPlaySong = { song, list -> viewModel.playSong(song, list) },
                            onPlayHistoryEntry = { entry ->
                                val matched = songs.firstOrNull { it.id == entry.songId }
                                if (matched != null) {
                                    viewModel.playSong(matched, songs)
                                } else {
                                    val dl = downloadedSongs.firstOrNull { it.songId == entry.songId }?.localFilePath
                                    viewModel.playTracks(
                                        listOf(
                                            PlayableTrack(
                                                id = entry.songId,
                                                title = entry.title,
                                                artistId = "",
                                                artistName = entry.artistName,
                                                albumId = "",
                                                albumName = entry.albumName,
                                                audioUrl = entry.audioUrl,
                                                localFilePath = dl,
                                                artworkKey = entry.artworkKey,
                                                artworkUrl = entry.artworkUrl,
                                                durationMs = entry.durationMs,
                                                isDownloaded = !dl.isNullOrBlank()
                                            )
                                        ),
                                        0
                                    )
                                }
                            },
                            onOpenCategory = { name, kind ->
                                navController.navigate(CategoryDiscoveryRoute(name, kind))
                            },
                            onOpenArtist = { id -> navController.navigate(ArtistDetailRoute(id)) },
                            onOpenAlbum = { id -> navController.navigate(AlbumDetailRoute(id)) },
                            onOpenCuratedPlaylist = { id ->
                                navController.navigate(PlaylistDetailRoute(id, isCurated = true))
                            },
                            onOpenSettings = { navController.navigate(SettingsRoute) }
                        )
                    }

                    composable<SearchRoute> {
                        SearchScreen(
                            songs = songs,
                            artists = artists,
                            albums = albums,
                            curatedPlaylists = curatedPlaylists,
                            categories = categories,
                            recentSearches = recentSearches,
                            favorites = favorites,
                            downloadedSongs = downloadedSongs,
                            downloadProgress = downloadProgress,
                            currentPlayingId = playback.currentTrack?.id,
                            onPlaySong = { song, list -> viewModel.playSong(song, list) },
                            onSaveSearch = { viewModel.saveSearchQuery(it) },
                            onDeleteSearch = { viewModel.deleteRecentSearch(it) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onDownloadSong = { viewModel.downloadSong(it) },
                            onDeleteDownload = { viewModel.deleteDownload(it) },
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onOpenArtist = { id -> navController.navigate(ArtistDetailRoute(id)) },
                            onOpenAlbum = { id -> navController.navigate(AlbumDetailRoute(id)) },
                            onOpenCuratedPlaylist = { id ->
                                navController.navigate(PlaylistDetailRoute(id, isCurated = true))
                            },
                            onOpenCategory = { name, kind ->
                                navController.navigate(CategoryDiscoveryRoute(name, kind))
                            }
                        )
                    }

                    composable<LibraryRoute> {
                        LibraryScreen(
                            songs = songs,
                            userPlaylistsState = userPlaylistsState,
                            offlinePlaylists = offlinePlaylists,
                            favorites = favorites,
                            history = history,
                            downloadedSongs = downloadedSongs,
                            localAudioFiles = localAudioFiles,
                            downloadProgress = downloadProgress,
                            currentPlayingId = playback.currentTrack?.id,
                            onPlayTracks = { tracks, idx -> viewModel.playTracks(tracks, idx) },
                            onCreateCloudPlaylist = { t, d -> viewModel.createUserPlaylist(t, d) },
                            onUpdateCloudPlaylist = { pl, t, d, ids ->
                                viewModel.updateUserPlaylist(pl, t, d, ids)
                            },
                            onDeleteCloudPlaylist = { viewModel.deleteUserPlaylist(it) },
                            onCreateOfflinePlaylist = { n, d -> viewModel.createOfflinePlaylist(n, d) },
                            onDeleteOfflinePlaylist = { viewModel.deleteOfflinePlaylist(it) },
                            onOpenCloudPlaylist = { id ->
                                navController.navigate(PlaylistDetailRoute(id, isCurated = false))
                            },
                            onOpenOfflinePlaylist = { id ->
                                navController.navigate(OfflinePlaylistDetailRoute(id))
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onDeleteDownload = { viewModel.deleteDownload(it) },
                            onScanDeviceAudio = { viewModel.scanDeviceAudio() },
                            onImportAudioUri = { viewModel.importLocalAudio(it) },
                            onRemoveLocalAudio = { viewModel.removeLocalAudio(it) },
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onShowMessage = { viewModel.emitToast(it) }
                        )
                    }

                    composable<ProfileRoute> {
                        ProfileAccountScreen(
                            displayName = user.displayName ?: "Listener",
                            email = user.email ?: "",
                            photoUrl = user.photoUrl?.toString(),
                            profile = userProfile,
                            isAdmin = isAdmin,
                            playlistCount = userPlaylists.size + offlinePlaylists.size,
                            favoriteCount = favorites.size,
                            downloadCount = downloadedSongs.size,
                            historyCount = history.size,
                            onSaveProfile = { name, lang -> viewModel.updateProfilePreferences(name, lang) },
                            onOpenAdminDashboard = { navController.navigate(AdminDashboardRoute) },
                            onOpenMonetization = { navController.navigate(MonetizationRoute) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                            onSignOut = {
                                viewModel.playbackController.pause()
                                GoogleAuthHelper.signOut(credentialManager = credentialManager, scope = scope)
                            }
                        )
                    }

                    composable<ArtistDetailRoute> { entry ->
                        val route = entry.toRoute<ArtistDetailRoute>()
                        ArtistDetailScreen(
                            artistId = route.artistId,
                            artists = artists,
                            albums = albums,
                            songs = songs,
                            favorites = favorites,
                            downloadedSongs = downloadedSongs,
                            downloadProgress = downloadProgress,
                            currentPlayingId = playback.currentTrack?.id,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { s, list -> viewModel.playSong(s, list) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onDownloadSong = { viewModel.downloadSong(it) },
                            onDeleteDownload = { viewModel.deleteDownload(it) },
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onOpenAlbum = { id -> navController.navigate(AlbumDetailRoute(id)) }
                        )
                    }

                    composable<AlbumDetailRoute> { entry ->
                        val route = entry.toRoute<AlbumDetailRoute>()
                        AlbumDetailScreen(
                            albumId = route.albumId,
                            albums = albums,
                            songs = songs,
                            favorites = favorites,
                            downloadedSongs = downloadedSongs,
                            downloadProgress = downloadProgress,
                            currentPlayingId = playback.currentTrack?.id,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { s, list -> viewModel.playSong(s, list) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onDownloadSong = { viewModel.downloadSong(it) },
                            onDeleteDownload = { viewModel.deleteDownload(it) },
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onOpenArtist = { id -> navController.navigate(ArtistDetailRoute(id)) }
                        )
                    }

                    composable<PlaylistDetailRoute> { entry ->
                        val route = entry.toRoute<PlaylistDetailRoute>()
                        PlaylistDetailScreen(
                            playlistId = route.playlistId,
                            isCurated = route.isCurated,
                            songs = songs,
                            userPlaylists = userPlaylists,
                            curatedPlaylists = curatedPlaylists,
                            favorites = favorites,
                            downloadedSongs = downloadedSongs,
                            downloadProgress = downloadProgress,
                            currentPlayingId = playback.currentTrack?.id,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { s, list -> viewModel.playSong(s, list) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onDownloadSong = { viewModel.downloadSong(it) },
                            onDeleteDownload = { viewModel.deleteDownload(it) },
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onRemoveFromUserPlaylist = { pl, songId ->
                                viewModel.removeSongFromUserPlaylist(pl, songId)
                            },
                            onUpdateUserPlaylist = { pl, t, d, ids ->
                                viewModel.updateUserPlaylist(pl, t, d, ids)
                            },
                            onOpenArtist = { id -> navController.navigate(ArtistDetailRoute(id)) }
                        )
                    }

                    composable<OfflinePlaylistDetailRoute> { entry ->
                        val route = entry.toRoute<OfflinePlaylistDetailRoute>()
                        OfflinePlaylistDetailScreen(
                            playlistId = route.playlistId,
                            offlinePlaylists = offlinePlaylists,
                            tracksFlow = viewModel.observeOfflinePlaylistTracks(route.playlistId),
                            currentPlayingId = playback.currentTrack?.id,
                            onBack = { navController.popBackStack() },
                            onPlayTracks = { tracks, idx -> viewModel.playTracks(tracks, idx) },
                            onRemoveTrack = { plId, trackId ->
                                viewModel.removeTrackFromOfflinePlaylist(plId, trackId)
                            }
                        )
                    }

                    composable<CategoryDiscoveryRoute> { entry ->
                        val route = entry.toRoute<CategoryDiscoveryRoute>()
                        CategoryDiscoveryScreen(
                            categoryName = route.categoryName,
                            kind = route.kind,
                            songs = songs,
                            favorites = favorites,
                            downloadedSongs = downloadedSongs,
                            downloadProgress = downloadProgress,
                            currentPlayingId = playback.currentTrack?.id,
                            onBack = { navController.popBackStack() },
                            onPlaySong = { s, list -> viewModel.playSong(s, list) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onDownloadSong = { viewModel.downloadSong(it) },
                            onDeleteDownload = { viewModel.deleteDownload(it) },
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onOpenArtist = { id -> navController.navigate(ArtistDetailRoute(id)) },
                            onOpenAlbum = { id -> navController.navigate(AlbumDetailRoute(id)) }
                        )
                    }

                    composable<AdminDashboardRoute> {
                        AdminDashboardScreen(
                            isAdmin = isAdmin,
                            songs = songs,
                            artists = artists,
                            albums = albums,
                            banners = banners,
                            categories = categories,
                            curatedPlaylists = curatedPlaylists,
                            users = adminUsers,
                            onLoadUsers = { viewModel.startAdminUsersListenerIfAuthorized() },
                            onSeedCatalog = { viewModel.seedCatalogToCloud() },
                            onSaveSong = { s, isNew -> viewModel.adminSaveSong(s, isNew) },
                            onDeleteSong = { viewModel.adminDeleteSong(it) },
                            onSaveArtist = { a, isNew -> viewModel.adminSaveArtist(a, isNew) },
                            onDeleteArtist = { viewModel.adminDeleteArtist(it) },
                            onSaveAlbum = { a, isNew -> viewModel.adminSaveAlbum(a, isNew) },
                            onDeleteAlbum = { viewModel.adminDeleteAlbum(it) },
                            onSaveBanner = { b, isNew -> viewModel.adminSaveBanner(b, isNew) },
                            onDeleteBanner = { viewModel.adminDeleteBanner(it) },
                            onSaveCategory = { c, isNew -> viewModel.adminSaveCategory(c, isNew) },
                            onDeleteCategory = { viewModel.adminDeleteCategory(it) },
                            onSaveCuratedPlaylist = { p, isNew -> viewModel.adminSaveCuratedPlaylist(p, isNew) },
                            onDeleteCuratedPlaylist = { viewModel.adminDeleteCuratedPlaylist(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onSetStreamingQuality = { viewModel.setStreamingQuality(it) },
                            onSetDownloadQuality = { viewModel.setDownloadQuality(it) },
                            onSetWifiOnlyDownloads = { viewModel.setWifiOnlyDownloads(it) },
                            onSetDataSaver = { viewModel.setDataSaver(it) },
                            onSetCrossfade = { viewModel.setCrossfadeSeconds(it) },
                            onSetGapless = { viewModel.setGaplessPlayback(it) },
                            onUpdateEqualizer = { en, pr, b, bass ->
                                viewModel.updateEqualizer(en, pr, b, bass)
                            },
                            onSetThemeMode = { viewModel.setThemeMode(it) },
                            onSetPreferredLanguage = { viewModel.setPreferredLanguage(it) },
                            onSetNotificationsEnabled = { viewModel.setNotificationsEnabled(it) },
                            onOpenProfile = {
                                navController.popBackStack()
                                navigateToTab(ProfileRoute)
                            }
                        )
                    }

                    composable<MonetizationRoute> {
                        MonetizationScreen(
                            profile = userProfile,
                            isAdmin = isAdmin,
                            totalUsersCount = adminUsers.size,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }

        // Full-Screen Now Playing Sheet
        AnimatedVisibility(
            visible = isFullPlayerOpen && playback.currentTrack != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            val track = playback.currentTrack
            val isDl = track != null && downloadedSongs.any { it.songId == track.id }
            val dlProg = track?.let { downloadProgress[it.id] }
            NowPlayingSheet(
                playback = playback,
                settings = settings,
                isFavorite = isCurrentFav,
                isDownloaded = isDl,
                downloadProgress = dlProg,
                onClose = { isFullPlayerOpen = false },
                onTogglePlayPause = { viewModel.playbackController.togglePlayPause() },
                onSeekTo = { viewModel.playbackController.seekTo(it) },
                onSkipNext = { viewModel.playbackController.skipNext() },
                onSkipPrev = { viewModel.playbackController.skipPrevious() },
                onToggleShuffle = { viewModel.playbackController.toggleShuffle() },
                onCycleRepeat = { viewModel.playbackController.cycleRepeatMode() },
                onVolumeChange = { viewModel.playbackController.setVolume(it) },
                onToggleFavorite = { viewModel.toggleFavorite(it) },
                onDownloadTrack = downloadTrackHelper,
                onAddToPlaylist = { playlistPickerTrack = it },
                onRetryStream = { viewModel.playbackController.retryPlayback() },
                onUpdateEqualizer = { en, pr, b, bass ->
                    viewModel.updateEqualizer(en, pr, b, bass)
                },
                onSetSleepTimer = { viewModel.playbackController.setSleepTimer(it) },
                onSetCrossfade = { viewModel.setCrossfadeSeconds(it) },
                onSetGapless = { viewModel.setGaplessPlayback(it) }
            )
        }
    }

    playlistPickerTrack?.let { track ->
        PlaylistPickerDialog(
            track = track,
            cloudPlaylists = userPlaylists,
            offlinePlaylists = offlinePlaylists,
            onAddToCloudPlaylist = { pl -> viewModel.addSongToUserPlaylist(pl, track.id) },
            onAddToOfflinePlaylist = { pl -> viewModel.addTrackToOfflinePlaylist(pl.id, track) },
            onCreateCloudPlaylist = { t, d -> viewModel.createUserPlaylist(t, d) },
            onCreateOfflinePlaylist = { n, d -> viewModel.createOfflinePlaylist(n, d) },
            onDismiss = { playlistPickerTrack = null }
        )
    }
}
