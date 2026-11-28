package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.CuratedPlaylist
import com.example.data.model.FavoriteSong
import com.example.data.model.FeaturedBanner
import com.example.data.model.MusicCategory
import com.example.data.model.PlayHistoryEntry
import com.example.data.model.PlayableTrack
import com.example.data.model.RecentSearchEntry
import com.example.data.model.Song
import com.example.data.model.UserPlaylist
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreMusicRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun isSafeDocId(id: String): Boolean =
        id.isNotBlank() && id.length <= 128 && Regex("^[a-zA-Z0-9_\\-]+$").matches(id)

    private fun sanitizeDocId(raw: String, prefix: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(96)
        return if (cleaned.isNotBlank()) cleaned else "${prefix}_${System.currentTimeMillis()}"
    }

    // --- USER PROFILE ---

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String,
        photoUrl: String?
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val signedInUid = requireUserId()
            check(signedInUid == uid) { "Signed-in user changed; refusing cross-user profile write." }
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Bhagesh Listener" }.take(80)
            val safeEmail = email.trim().ifBlank { "listener@bhageshmusic.app" }.take(160)
            val safePhoto = photoUrl?.trim()?.take(600)?.takeIf { it.isNotBlank() }

            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "photoUrl" to safePhoto,
                    "role" to "user",
                    "membershipTier" to "free",
                    "preferredLanguage" to "All Languages",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safePhoto != null) updates["photoUrl"] = safePhoto
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logAndRethrowIfRelevant(error, OperationType.GET, path, uid)
                }
        )
    }

    suspend fun updateUserPreferences(userId: String, displayName: String, preferredLanguage: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val safeName = displayName.trim().take(80)
            require(safeName.isNotEmpty()) { "Display name cannot be empty" }
            val safeLang = preferredLanguage.trim().take(40).ifEmpty { "All Languages" }
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "preferredLanguage" to safeLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CATALOG STREAMS ---

    fun observeSongs(): Flow<List<Song>> =
        db.collection("songs").snapshots()
            .map { snap ->
                val remote = snap.toObjects(Song::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                mergeById(DefaultCatalogSeed.songs, remote) { it.id }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "songs")
                emit(DefaultCatalogSeed.songs)
            }

    fun observeAlbums(): Flow<List<Album>> =
        db.collection("albums").snapshots()
            .map { snap ->
                val remote = snap.toObjects(Album::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                mergeById(DefaultCatalogSeed.albums, remote) { it.id }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "albums")
                emit(DefaultCatalogSeed.albums)
            }

    fun observeArtists(): Flow<List<Artist>> =
        db.collection("artists").snapshots()
            .map { snap ->
                val remote = snap.toObjects(Artist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                mergeById(DefaultCatalogSeed.artists, remote) { it.id }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "artists")
                emit(DefaultCatalogSeed.artists)
            }

    fun observeBanners(): Flow<List<FeaturedBanner>> =
        db.collection("banners").snapshots()
            .map { snap ->
                val remote = snap.toObjects(FeaturedBanner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                mergeById(DefaultCatalogSeed.banners, remote) { it.id }
                    .filter { it.active }
                    .sortedBy { it.sortOrder }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "banners")
                emit(DefaultCatalogSeed.banners)
            }

    fun observeCategories(): Flow<List<MusicCategory>> =
        db.collection("categories").snapshots()
            .map { snap ->
                val remote = snap.toObjects(MusicCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                mergeById(DefaultCatalogSeed.categories, remote) { it.id }
                    .sortedBy { it.sortOrder }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "categories")
                emit(DefaultCatalogSeed.categories)
            }

    fun observeCuratedPlaylists(): Flow<List<CuratedPlaylist>> =
        db.collection("curated_playlists").snapshots()
            .map { snap ->
                val remote = snap.toObjects(CuratedPlaylist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                mergeById(DefaultCatalogSeed.curatedPlaylists, remote) { it.id }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, "curated_playlists")
                emit(DefaultCatalogSeed.curatedPlaylists)
            }

    // --- USER-SCOPED PLAYLISTS, FAVORITES, HISTORY, SEARCHES ---

    fun observeUserPlaylists(userId: String): Flow<List<UserPlaylist>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$userId/playlists"
        emitAll(
            db.collection("users").document(userId).collection("playlists")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserPlaylist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrowIfRelevant(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun createUserPlaylist(title: String, description: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/playlists"
        return try {
            val activeUid = requireUserId()
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotEmpty()) { "Playlist title cannot be blank" }
            val safeDesc = description.trim().take(400)
            val docRef = db.collection("users").document(activeUid).collection("playlists").document()
            val payload = mapOf(
                "userId" to activeUid,
                "title" to safeTitle,
                "description" to safeDesc,
                "artworkKey" to "cosmic",
                "songIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPlaylist(playlist: UserPlaylist, newTitle: String, newDescription: String, newSongIds: List<String>): Result<Unit> {
        val path = "users/${playlist.userId}/playlists/${playlist.id}"
        return try {
            val activeUid = requireUserId()
            check(activeUid == playlist.userId)
            require(isSafeDocId(playlist.id)) { "Invalid playlist ID" }
            val safeTitle = newTitle.trim().take(100)
            require(safeTitle.isNotEmpty()) { "Playlist title cannot be blank" }
            db.collection("users").document(activeUid).collection("playlists").document(playlist.id)
                .update(
                    mapOf(
                        "title" to safeTitle,
                        "description" to newDescription.trim().take(400),
                        "songIds" to newSongIds.distinct().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserPlaylist(playlistId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/playlists/$playlistId"
        return try {
            val activeUid = requireUserId()
            require(isSafeDocId(playlistId))
            db.collection("users").document(activeUid).collection("playlists").document(playlistId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeFavorites(userId: String): Flow<List<FavoriteSong>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$userId/favorites"
        emitAll(
            db.collection("users").document(userId).collection("favorites")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FavoriteSong::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> logAndRethrowIfRelevant(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun toggleFavorite(track: PlayableTrack, currentlyFavorite: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid
        val safeSongId = sanitizeDocId(track.id, "fav")
        val path = "users/${uid ?: "unauthenticated"}/favorites/$safeSongId"
        return try {
            val activeUid = requireUserId()
            val ref = db.collection("users").document(activeUid).collection("favorites").document(safeSongId)
            if (currentlyFavorite) {
                ref.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to activeUid,
                    "songId" to track.id.take(128),
                    "title" to track.title.ifBlank { "Untitled Track" }.take(120),
                    "artistName" to track.artistName.ifBlank { "Unknown Artist" }.take(100),
                    "albumName" to track.albumName.ifBlank { "Single" }.take(100),
                    "artworkKey" to track.artworkKey.ifBlank { "cosmic" }.take(100),
                    "artworkUrl" to track.artworkUrl?.take(600),
                    "audioUrl" to track.playbackUri.ifBlank { "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3" }.take(600),
                    "durationMs" to track.durationMs.coerceAtLeast(1000L),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeHistory(userId: String): Flow<List<PlayHistoryEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$userId/history"
        emitAll(
            db.collection("users").document(userId).collection("history")
                .orderBy("playedAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlayHistoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logAndRethrowIfRelevant(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun recordPlayHistory(track: PlayableTrack): Result<Unit> {
        val uid = auth.currentUser?.uid
        val docId = sanitizeDocId(track.id, "hist")
        val path = "users/${uid ?: "unauthenticated"}/history/$docId"
        return try {
            val activeUid = requireUserId()
            val ref = db.collection("users").document(activeUid).collection("history").document(docId)
            val payload = mapOf(
                "userId" to activeUid,
                "songId" to track.id.take(128),
                "title" to track.title.ifBlank { "Untitled Track" }.take(120),
                "artistName" to track.artistName.ifBlank { "Unknown Artist" }.take(100),
                "albumName" to track.albumName.ifBlank { "Single" }.take(100),
                "artworkKey" to track.artworkKey.ifBlank { "cosmic" }.take(100),
                "artworkUrl" to track.artworkUrl?.take(600),
                "audioUrl" to track.playbackUri.ifBlank { "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3" }.take(600),
                "durationMs" to track.durationMs.coerceAtLeast(1000L),
                "playedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeRecentSearches(userId: String): Flow<List<RecentSearchEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "users/$userId/searches"
        emitAll(
            db.collection("users").document(userId).collection("searches")
                .orderBy("searchedAt", Query.Direction.DESCENDING)
                .limit(12)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RecentSearchEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logAndRethrowIfRelevant(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun saveRecentSearch(queryText: String): Result<Unit> {
        val trimmed = queryText.trim().take(100)
        if (trimmed.isEmpty()) return Result.success(Unit)
        val uid = auth.currentUser?.uid
        val docId = sanitizeDocId(trimmed.lowercase(), "srch")
        val path = "users/${uid ?: "unauthenticated"}/searches/$docId"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid).collection("searches").document(docId)
                .set(
                    mapOf(
                        "userId" to activeUid,
                        "query" to trimmed,
                        "searchedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun clearRecentSearch(searchId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}/searches/$searchId"
        return try {
            val activeUid = requireUserId()
            require(isSafeDocId(searchId))
            db.collection("users").document(activeUid).collection("searches").document(searchId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN DASHBOARD OPERATIONS ---

    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> logAndRethrowIfRelevant(error, OperationType.LIST, "users", uid) }
        )
    }

    suspend fun seedCatalogToFirestore(): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            DefaultCatalogSeed.artists.forEach { artist ->
                val ref = db.collection("artists").document(artist.id)
                batch.set(ref, artistToMap(artist, isCreate = true))
            }
            DefaultCatalogSeed.albums.forEach { album ->
                val ref = db.collection("albums").document(album.id)
                batch.set(ref, albumToMap(album, isCreate = true))
            }
            DefaultCatalogSeed.songs.forEach { song ->
                val ref = db.collection("songs").document(song.id)
                batch.set(ref, songToMap(song.copy(uploaderId = uid), isCreate = true))
            }
            DefaultCatalogSeed.banners.forEach { banner ->
                val ref = db.collection("banners").document(banner.id)
                batch.set(ref, bannerToMap(banner, isCreate = true))
            }
            DefaultCatalogSeed.categories.forEach { cat ->
                val ref = db.collection("categories").document(cat.id)
                batch.set(ref, categoryToMap(cat, isCreate = true))
            }
            DefaultCatalogSeed.curatedPlaylists.forEach { pl ->
                val ref = db.collection("curated_playlists").document(pl.id)
                batch.set(ref, curatedPlaylistToMap(pl, isCreate = true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "catalog_seed")
            Result.failure(e)
        }
    }

    suspend fun upsertSong(song: Song, isNew: Boolean): Result<Unit> {
        val docId = if (isNew || song.id.isBlank()) sanitizeDocId(song.title, "song") else song.id
        val path = "songs/$docId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("songs").document(docId)
            val safeSong = song.copy(
                id = docId,
                title = song.title.trim().take(120),
                artistName = song.artistName.trim().take(100),
                albumName = song.albumName.trim().ifBlank { "Single" }.take(100),
                audioUrl = song.audioUrl.trim().take(600),
                uploaderId = if (song.uploaderId.isBlank()) uid else song.uploaderId,
                durationMs = song.durationMs.coerceIn(1000L, 86_400_000L)
            )
            require(safeSong.title.isNotEmpty() && safeSong.artistName.isNotEmpty() && safeSong.audioUrl.length >= 8) {
                "Song title, artist, and valid audio URL are required."
            }
            if (isNew) {
                ref.set(songToMap(safeSong, isCreate = true)).await()
            } else {
                val existing = ref.get().await()
                if (!existing.exists()) {
                    ref.set(songToMap(safeSong, isCreate = true)).await()
                } else {
                    ref.update(songUpdateMap(safeSong)).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSong(songId: String): Result<Unit> {
        val path = "songs/$songId"
        return try {
            requireUserId()
            require(isSafeDocId(songId))
            db.collection("songs").document(songId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertArtist(artist: Artist, isNew: Boolean): Result<Unit> {
        val docId = if (isNew || artist.id.isBlank()) sanitizeDocId(artist.name, "artist") else artist.id
        val path = "artists/$docId"
        return try {
            requireUserId()
            val ref = db.collection("artists").document(docId)
            val safe = artist.copy(name = artist.name.trim().take(100), bio = artist.bio.trim().take(1000))
            require(safe.name.isNotEmpty()) { "Artist name required" }
            if (isNew || !ref.get().await().exists()) {
                ref.set(artistToMap(safe, isCreate = true)).await()
            } else {
                ref.update(artistToMap(safe, isCreate = false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteArtist(artistId: String): Result<Unit> = deleteAdminDoc("artists", artistId)

    suspend fun upsertAlbum(album: Album, isNew: Boolean): Result<Unit> {
        val docId = if (isNew || album.id.isBlank()) sanitizeDocId(album.title, "album") else album.id
        val path = "albums/$docId"
        return try {
            requireUserId()
            val ref = db.collection("albums").document(docId)
            val safe = album.copy(
                title = album.title.trim().take(120),
                artistName = album.artistName.trim().take(100),
                releaseYear = album.releaseYear.coerceIn(1900L, 2100L)
            )
            require(safe.title.isNotEmpty() && safe.artistName.isNotEmpty()) { "Album title & artist required" }
            if (isNew || !ref.get().await().exists()) {
                ref.set(albumToMap(safe, isCreate = true)).await()
            } else {
                ref.update(albumToMap(safe, isCreate = false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAlbum(albumId: String): Result<Unit> = deleteAdminDoc("albums", albumId)

    suspend fun upsertBanner(banner: FeaturedBanner, isNew: Boolean): Result<Unit> {
        val docId = if (isNew || banner.id.isBlank()) sanitizeDocId(banner.title, "banner") else banner.id
        val path = "banners/$docId"
        return try {
            requireUserId()
            val ref = db.collection("banners").document(docId)
            val safe = banner.copy(
                title = banner.title.trim().take(100),
                subtitle = banner.subtitle.trim().take(200),
                badge = banner.badge.trim().take(40)
            )
            require(safe.title.isNotEmpty()) { "Banner title required" }
            if (isNew || !ref.get().await().exists()) {
                ref.set(bannerToMap(safe, isCreate = true)).await()
            } else {
                ref.update(bannerToMap(safe, isCreate = false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBanner(bannerId: String): Result<Unit> = deleteAdminDoc("banners", bannerId)

    suspend fun upsertCategory(category: MusicCategory, isNew: Boolean): Result<Unit> {
        val docId = if (isNew || category.id.isBlank()) sanitizeDocId(category.name, "cat") else category.id
        val path = "categories/$docId"
        return try {
            requireUserId()
            val ref = db.collection("categories").document(docId)
            val safe = category.copy(
                name = category.name.trim().take(60),
                kind = category.kind.takeIf { it in listOf("language", "mood", "chart", "mix") } ?: "mood"
            )
            require(safe.name.isNotEmpty()) { "Category name required" }
            if (isNew || !ref.get().await().exists()) {
                ref.set(categoryToMap(safe, isCreate = true)).await()
            } else {
                ref.update(categoryToMap(safe, isCreate = false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> = deleteAdminDoc("categories", categoryId)

    suspend fun upsertCuratedPlaylist(playlist: CuratedPlaylist, isNew: Boolean): Result<Unit> {
        val docId = if (isNew || playlist.id.isBlank()) sanitizeDocId(playlist.title, "curated") else playlist.id
        val path = "curated_playlists/$docId"
        return try {
            requireUserId()
            val ref = db.collection("curated_playlists").document(docId)
            val safe = playlist.copy(
                title = playlist.title.trim().take(100),
                description = playlist.description.trim().take(400),
                songIds = playlist.songIds.distinct().take(100)
            )
            require(safe.title.isNotEmpty()) { "Curated playlist title required" }
            if (isNew || !ref.get().await().exists()) {
                ref.set(curatedPlaylistToMap(safe, isCreate = true)).await()
            } else {
                ref.update(curatedPlaylistToMap(safe, isCreate = false)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCuratedPlaylist(playlistId: String): Result<Unit> =
        deleteAdminDoc("curated_playlists", playlistId)

    private suspend fun deleteAdminDoc(collection: String, docId: String): Result<Unit> {
        val path = "$collection/$docId"
        return try {
            requireUserId()
            require(isSafeDocId(docId))
            db.collection(collection).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- MAP SERIALIZERS (1:1 PARITY WITH FIRESTORE RULES) ---

    private fun songToMap(s: Song, isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "title" to s.title,
            "artistId" to s.artistId.ifBlank { sanitizeDocId(s.artistName, "artist") },
            "artistName" to s.artistName,
            "albumId" to s.albumId.ifBlank { sanitizeDocId(s.albumName, "album") },
            "albumName" to s.albumName,
            "audioUrl" to s.audioUrl,
            "highQualityUrl" to s.highQualityUrl?.takeIf { it.isNotBlank() },
            "artworkKey" to s.artworkKey.ifBlank { "cosmic" },
            "artworkUrl" to s.artworkUrl?.takeIf { it.isNotBlank() },
            "durationMs" to s.durationMs,
            "language" to s.language.ifBlank { "English" },
            "category" to s.category.ifBlank { "Trending" },
            "mood" to s.mood.ifBlank { "Party" },
            "lyrics" to s.lyrics.take(5000),
            "trending" to s.trending,
            "popular" to s.popular,
            "newRelease" to s.newRelease,
            "recommended" to s.recommended,
            "featured" to s.featured,
            "playCount" to s.playCount.coerceAtLeast(0L),
            "uploaderId" to s.uploaderId,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun songUpdateMap(s: Song): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "title" to s.title,
            "artistId" to s.artistId.ifBlank { sanitizeDocId(s.artistName, "artist") },
            "artistName" to s.artistName,
            "albumId" to s.albumId.ifBlank { sanitizeDocId(s.albumName, "album") },
            "albumName" to s.albumName,
            "audioUrl" to s.audioUrl,
            "highQualityUrl" to s.highQualityUrl?.takeIf { it.isNotBlank() },
            "artworkKey" to s.artworkKey.ifBlank { "cosmic" },
            "artworkUrl" to s.artworkUrl?.takeIf { it.isNotBlank() },
            "durationMs" to s.durationMs,
            "language" to s.language.ifBlank { "English" },
            "category" to s.category.ifBlank { "Trending" },
            "mood" to s.mood.ifBlank { "Party" },
            "lyrics" to s.lyrics.take(5000),
            "trending" to s.trending,
            "popular" to s.popular,
            "newRelease" to s.newRelease,
            "recommended" to s.recommended,
            "featured" to s.featured,
            "playCount" to s.playCount.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun albumToMap(a: Album, isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "title" to a.title,
            "artistId" to a.artistId.ifBlank { sanitizeDocId(a.artistName, "artist") },
            "artistName" to a.artistName,
            "artworkKey" to a.artworkKey.ifBlank { "cosmic" },
            "artworkUrl" to a.artworkUrl?.takeIf { it.isNotBlank() },
            "releaseYear" to a.releaseYear,
            "language" to a.language.ifBlank { "English" },
            "genre" to a.genre.ifBlank { "Pop" },
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun artistToMap(a: Artist, isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "name" to a.name,
            "bio" to a.bio,
            "artworkKey" to a.artworkKey.ifBlank { "cosmic" },
            "imageUrl" to a.imageUrl?.takeIf { it.isNotBlank() },
            "genre" to a.genre.ifBlank { "Pop" },
            "monthlyListeners" to a.monthlyListeners.coerceAtLeast(0L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun bannerToMap(b: FeaturedBanner, isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "title" to b.title,
            "subtitle" to b.subtitle,
            "badge" to b.badge.ifBlank { "FEATURED" },
            "artworkKey" to b.artworkKey.ifBlank { "banner" },
            "imageUrl" to b.imageUrl?.takeIf { it.isNotBlank() },
            "targetSongId" to b.targetSongId?.takeIf { it.isNotBlank() },
            "targetCategory" to b.targetCategory?.takeIf { it.isNotBlank() },
            "sortOrder" to b.sortOrder.coerceIn(0L, 1000L),
            "active" to b.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun categoryToMap(c: MusicCategory, isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "name" to c.name,
            "kind" to c.kind,
            "accentHex" to c.accentHex.ifBlank { "#9D4EDD" },
            "subtitle" to c.subtitle,
            "sortOrder" to c.sortOrder.coerceIn(0L, 1000L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun curatedPlaylistToMap(p: CuratedPlaylist, isCreate: Boolean): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "title" to p.title,
            "description" to p.description,
            "artworkKey" to p.artworkKey.ifBlank { "cosmic" },
            "artworkUrl" to p.artworkUrl?.takeIf { it.isNotBlank() },
            "category" to p.category.ifBlank { "Daily Mix" },
            "songIds" to p.songIds.distinct().take(100),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (isCreate) map["createdAt"] = FieldValue.serverTimestamp()
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    private fun <T> mergeById(defaults: List<T>, remote: List<T>, idSelector: (T) -> String): List<T> {
        val map = LinkedHashMap<String, T>()
        defaults.forEach { map[idSelector(it)] = it }
        remote.forEach { map[idSelector(it)] = it }
        return map.values.toList()
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        handleFirestoreError(firestoreError ?: error, op, path)
    }

    private fun logAndRethrowIfRelevant(error: Throwable, op: OperationType, path: String, uid: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: error
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }
}
