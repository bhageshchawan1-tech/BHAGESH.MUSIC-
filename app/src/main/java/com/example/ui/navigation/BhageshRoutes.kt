package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object HomeRoute

@Serializable
data object SearchRoute

@Serializable
data object LibraryRoute

@Serializable
data object ProfileRoute

@Serializable
data class ArtistDetailRoute(val artistId: String)

@Serializable
data class AlbumDetailRoute(val albumId: String)

@Serializable
data class PlaylistDetailRoute(val playlistId: String, val isCurated: Boolean)

@Serializable
data class OfflinePlaylistDetailRoute(val playlistId: Long)

@Serializable
data class CategoryDiscoveryRoute(val categoryName: String, val kind: String)

@Serializable
data object AdminDashboardRoute

@Serializable
data object SettingsRoute

@Serializable
data object MonetizationRoute
