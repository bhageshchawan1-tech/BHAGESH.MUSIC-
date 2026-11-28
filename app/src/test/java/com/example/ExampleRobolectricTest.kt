package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.credentials.CredentialManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.GoogleAuthHelper
import com.example.auth.GoogleAuthHelper.findActivity
import com.example.data.local.AppPreferences
import com.example.data.local.BhageshMusicDatabase
import com.example.data.local.DownloadedSongEntity
import com.example.data.local.LocalAudioEntity
import com.example.data.local.OfflinePlaylistEntity
import com.example.data.local.OfflinePlaylistTrackEntity
import com.example.data.model.AudioQuality
import com.example.data.model.ThemeMode
import com.example.data.remote.DefaultCatalogSeed
import com.example.player.AudioEffectsBridge
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ProfileAccountScreen
import com.example.ui.theme.BhageshMusicTheme
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `brand strings and firestore db config match Bhagesh Music`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Bhagesh Music", context.getString(R.string.app_name))
        assertEquals("BHAGESH MUSIC", context.getString(R.string.brand_display_name))
        assertEquals("Your Music. Your World. Your Vibe.", context.getString(R.string.brand_tagline))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `google oauth client id is generated and ContextWrapper unwraps to Activity`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webClientId = context.getString(R.string.default_web_client_id).trim()
        assertTrue("Expected valid Google Web Client ID, got: $webClientId", webClientId.endsWith(".apps.googleusercontent.com"))
        assertNull(context.findActivity())

        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertSame(activity, wrapped.findActivity())
    }

    @Test
    fun `google sign-in reports descriptive error if called without an Activity context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val credentialManager = CredentialManager.create(context)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var capturedError: String? = null

        GoogleAuthHelper.onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onAuthError = { capturedError = it },
            scope = scope
        )

        assertTrue(!capturedError.isNullOrBlank())
        assertTrue(capturedError!!.contains("screen context", ignoreCase = true))
    }

    @Test
    fun `auth screen renders sign in button`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        composeRule.setContent {
            BhageshMusicTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `profile screen triggers sign out when tapped`() {
        var signedOut = false
        composeRule.setContent {
            BhageshMusicTheme {
                ProfileAccountScreen(
                    displayName = "Bhagesh Listener",
                    email = "listener@example.com",
                    photoUrl = null,
                    profile = null,
                    isAdmin = false,
                    playlistCount = 2,
                    favoriteCount = 5,
                    downloadCount = 1,
                    historyCount = 4,
                    onSaveProfile = { _, _ -> },
                    onOpenAdminDashboard = {},
                    onOpenMonetization = {},
                    onOpenSettings = {},
                    onSignOut = { signedOut = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_screen").performScrollToNode(hasTestTag("sign_out_button"))
        composeRule.onNodeWithTag("sign_out_button").performClick()
        assertTrue(signedOut)
    }

    @Test
    fun `default catalog has full-length authorized streams across all languages and moods`() {
        val songs = DefaultCatalogSeed.songs
        assertTrue(songs.size >= 16)
        assertTrue(songs.all { it.audioUrl.startsWith("https://") })
        assertTrue(songs.all { it.durationMs > 60_000L })

        val languages = songs.map { it.language }.toSet()
        listOf("Hindi", "Kannada", "English", "Telugu", "Tamil", "Punjabi").forEach { lang ->
            assertTrue("Missing language $lang", lang in languages)
        }

        val moods = songs.map { it.mood }.toSet()
        listOf("Romantic", "Sad", "Party", "Devotional", "Workout", "Relaxing").forEach { mood ->
            assertTrue("Missing mood $mood", mood in moods)
        }
    }

    @Test
    fun `room offline database handles downloads local audio and offline playlists`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BhageshMusicDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.musicDao()

        val dl = DownloadedSongEntity(
            songId = "song_1",
            title = "Neon Pulse",
            artistId = "art_1",
            artistName = "Aarav Rao",
            albumId = "alb_1",
            albumName = "Midnight Mirage",
            localFilePath = "file:///data/user/0/song_1.mp3",
            artworkKey = "cosmic",
            artworkUrl = null,
            durationMs = 372_000L,
            fileSizeBytes = 6_400_000L,
            quality = "320 kbps",
            language = "Hindi",
            mood = "Party",
            lyrics = "Sample lyrics"
        )
        dao.upsertDownloadedSong(dl)
        assertEquals(1, dao.observeDownloadedSongs().first().size)

        val local = LocalAudioEntity(
            uri = "file:///storage/emulated/0/Music/track.mp3",
            title = "Local Track",
            artist = "Device Artist",
            album = "My Music",
            durationMs = 210_000L,
            sizeBytes = 4_200_000L,
            mimeType = "audio/mpeg"
        )
        dao.upsertLocalAudio(listOf(local))
        assertEquals(1, dao.observeLocalAudio().first().size)

        val playlistId = dao.insertOfflinePlaylist(
            OfflinePlaylistEntity(name = "Flight Mix", description = "No internet needed")
        )
        dao.upsertOfflinePlaylistTrack(
            OfflinePlaylistTrackEntity(
                playlistId = playlistId,
                trackId = dl.songId,
                title = dl.title,
                artistName = dl.artistName,
                albumName = dl.albumName,
                playbackUri = dl.localFilePath,
                artworkKey = dl.artworkKey,
                artworkUrl = null,
                durationMs = dl.durationMs,
                isLocalDeviceFile = false
            )
        )
        assertEquals(1, dao.observeOfflinePlaylistTracks(playlistId).first().size)

        dao.removeOfflinePlaylistTrack(playlistId, dl.songId)
        assertEquals(0, dao.observeOfflinePlaylistTracks(playlistId).first().size)

        dao.deleteDownloadedSong(dl.songId)
        assertEquals(0, dao.observeDownloadedSongs().first().size)
        db.close()
    }

    @Test
    fun `preferences persist playback position theme and equalizer settings`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences(context)
        prefs.savePlaybackPosition("song_3", 94_500L)
        prefs.setThemeMode(ThemeMode.LIGHT)
        prefs.setStreamingQuality(AudioQuality.LOSSLESS)
        prefs.setEqualizer(true, "Bass Boost", listOf(500, 350, 50, 0, 100), 800)
        prefs.setDataSaver(false)

        val state = prefs.settingsFlow.first()
        assertEquals("song_3", state.lastSongId)
        assertEquals(94_500L, state.lastPositionMs)
        assertEquals(ThemeMode.LIGHT, state.themeMode)
        assertEquals(AudioQuality.LOSSLESS, state.streamingQuality)
        assertEquals("Bass Boost", state.eqPresetName)
        assertEquals(800, state.bassBoostStrength)
        assertFalse(state.dataSaver)
        assertTrue(AudioEffectsBridge.presets.isNotEmpty())
    }
}
