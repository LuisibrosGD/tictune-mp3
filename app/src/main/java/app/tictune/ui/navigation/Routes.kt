package app.tictune.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object Permissions

@Serializable
data object Songs

@Serializable
data object Albums

@Serializable
data class AlbumDetail(val albumId: Long)

@Serializable
data object Artists

@Serializable
data class ArtistDetail(val artistId: Long)

@Serializable
data object Playlists

@Serializable
data class PlaylistDetail(val playlistId: Long)

/** [kind] es un `SourceKind`: MOST_PLAYED o RECENT. */
@Serializable
data class SmartList(val kind: String)

@Serializable
data object Search

@Serializable
data object Player

@Serializable
data object Settings

@Serializable
data object ExcludedFolders

@Serializable
data object AnnouncerSettings