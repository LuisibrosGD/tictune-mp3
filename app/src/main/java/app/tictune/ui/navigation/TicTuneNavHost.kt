package app.tictune.ui.navigation

import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import app.tictune.ui.albums.AlbumDetailRoute
import app.tictune.ui.albums.AlbumsRoute
import app.tictune.ui.announcer.AnnouncerSettingsRoute
import app.tictune.ui.artists.ArtistDetailRoute
import app.tictune.ui.artists.ArtistsRoute
import app.tictune.ui.permissions.PermissionsRoute
import app.tictune.ui.player.PlayerRoute
import app.tictune.ui.playlists.PlaylistDetailRoute
import app.tictune.ui.playlists.PlaylistsRoute
import app.tictune.ui.playlists.SmartListRoute
import app.tictune.ui.search.SearchRoute
import app.tictune.ui.settings.ExcludedFoldersRoute
import app.tictune.ui.settings.SettingsRoute
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songs.SongsRoute

/** Mapa de pantallas de SPEC §4.1. */
@Composable
fun TicTuneNavHost(
    navController: NavHostController,
    startDestination: Any,
    onPermissionGranted: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(navController = navController, startDestination = startDestination, modifier = modifier) {
        composable<Permissions> {
            PermissionsRoute(onPermissionGranted = onPermissionGranted)
        }
        tabs(navController)
        details(navController)
        player(navController)
        settings(navController, onRescan)
    }
}

private fun NavHostController.open(route: Any) {
    navigate(route) { launchSingleTop = true }
}

/** Vuelve atrás una sola vez: un doble toque no se lleva también la pantalla anterior. */
private fun NavHostController.back(from: NavBackStackEntry) {
    if (currentBackStackEntry?.id == from.id) popBackStack()
}

private fun NavHostController.songDestinations() = SongDestinations(
    onAlbum = { open(AlbumDetail(it)) },
    onArtist = { open(ArtistDetail(it)) },
)

/** Desde el reproductor, ir a un álbum o artista lo cierra primero. */
private fun NavHostController.songDestinationsClosingPlayer() = SongDestinations(
    onAlbum = {
        popBackStack<Player>(inclusive = true)
        open(AlbumDetail(it))
    },
    onArtist = {
        popBackStack<Player>(inclusive = true)
        open(ArtistDetail(it))
    },
)

private fun NavGraphBuilder.tabs(navController: NavHostController) {
    val onSearch = { navController.open(Search) }
    val onSettings = { navController.open(Settings) }
    composable<Songs> {
        SongsRoute(onSearch, onSettings, navController.songDestinations())
    }
    composable<Albums> {
        AlbumsRoute(onSearch, onSettings, onAlbum = { navController.open(AlbumDetail(it)) })
    }
    composable<Artists> {
        ArtistsRoute(onSearch, onSettings, onArtist = { navController.open(ArtistDetail(it)) })
    }
    composable<Playlists> {
        PlaylistsRoute(
            onSearch,
            onSettings,
            onPlaylist = { navController.open(PlaylistDetail(it)) },
            onSmartList = { navController.open(SmartList(it.name)) },
        )
    }
}

private fun NavGraphBuilder.details(navController: NavHostController) {
    composable<AlbumDetail> { entry ->
        AlbumDetailRoute({ navController.back(entry) }, navController.songDestinations())
    }
    composable<ArtistDetail> { entry ->
        ArtistDetailRoute({ navController.back(entry) }, navController.songDestinations())
    }
    composable<PlaylistDetail> { entry ->
        PlaylistDetailRoute({ navController.back(entry) }, navController.songDestinations())
    }
    composable<SmartList> { entry ->
        SmartListRoute({ navController.back(entry) }, navController.songDestinations())
    }
    composable<Search> { entry ->
        SearchRoute({ navController.back(entry) }, navController.songDestinations())
    }
}

private fun NavGraphBuilder.player(navController: NavHostController) {
    // Entra desde abajo y se cierra hacia abajo.
    composable<Player>(
        enterTransition = { slideInVertically { it } },
        popExitTransition = { slideOutVertically { it } },
    ) { entry ->
        PlayerRoute(
            onClose = { navController.back(entry) },
            onAnnouncerSettings = { navController.open(AnnouncerSettings) },
            destinations = navController.songDestinationsClosingPlayer(),
        )
    }
}

private fun NavGraphBuilder.settings(navController: NavHostController, onRescan: () -> Unit) {
    composable<Settings> { entry ->
        SettingsRoute(
            onBack = { navController.back(entry) },
            onAnnouncer = { navController.open(AnnouncerSettings) },
            onExcludedFolders = { navController.open(ExcludedFolders) },
            onRescan = onRescan,
        )
    }
    composable<ExcludedFolders> { entry ->
        ExcludedFoldersRoute({ navController.back(entry) })
    }
    composable<AnnouncerSettings> { entry ->
        AnnouncerSettingsRoute({ navController.back(entry) })
    }
}
