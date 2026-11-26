package app.tictune.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.tictune.R
import app.tictune.core.permissions.AudioPermission
import app.tictune.ui.navigation.AlbumDetail
import app.tictune.ui.navigation.Albums
import app.tictune.ui.navigation.AnnouncerSettings
import app.tictune.ui.navigation.ArtistDetail
import app.tictune.ui.navigation.Artists
import app.tictune.ui.navigation.Permissions
import app.tictune.ui.navigation.Player
import app.tictune.ui.navigation.PlaylistDetail
import app.tictune.ui.navigation.Playlists
import app.tictune.ui.navigation.Queue
import app.tictune.ui.navigation.Search
import app.tictune.ui.navigation.Settings
import app.tictune.ui.navigation.Songs
import app.tictune.ui.permissions.PermissionsRoute
import kotlin.reflect.KClass

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicTuneApp() {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val startDestination = remember {
        if (AudioPermission.isGranted(context)) Songs else Permissions
    }

    val showTopBar = currentDestination?.hasRoute(Permissions::class) != true
    val showBottomBar = currentDestination?.let { destination ->
        TicTuneTab.entries.any { destination.hasRoute(it.routeClass) }
    } == true

    Scaffold(
        topBar = {
            if (showTopBar) {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        IconButton(onClick = { navController.navigate(Search) { launchSingleTop = true } }) {
                            Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search))
                        }
                        IconButton(onClick = { navController.navigate(Settings) { launchSingleTop = true } }) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.action_settings))
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                TicTuneNavigationBar(
                    navController = navController,
                    currentDestination = currentDestination,
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable<Permissions> {
                PermissionsRoute(
                    onPermissionsGranted = {
                        navController.navigate(Songs) {
                            popUpTo<Permissions> { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable<Songs> { PlaceholderScreen(stringResource(R.string.tab_songs)) }
            composable<Albums> { PlaceholderScreen(stringResource(R.string.tab_albums)) }
            composable<Artists> { PlaceholderScreen(stringResource(R.string.tab_artists)) }
            composable<Playlists> { PlaceholderScreen(stringResource(R.string.tab_playlists)) }
            composable<AlbumDetail> { entry ->
                val route = entry.toRoute<AlbumDetail>()
                PlaceholderScreen(stringResource(R.string.title_album, route.albumId))
            }
            composable<ArtistDetail> { entry ->
                val route = entry.toRoute<ArtistDetail>()
                PlaceholderScreen(stringResource(R.string.title_artist, route.artistId))
            }
            composable<PlaylistDetail> { entry ->
                val route = entry.toRoute<PlaylistDetail>()
                PlaceholderScreen(stringResource(R.string.title_playlist, route.playlistId))
            }
            composable<Search> { PlaceholderScreen(stringResource(R.string.title_search)) }
            composable<Player> { PlaceholderScreen(stringResource(R.string.title_player)) }
            composable<Queue> { PlaceholderScreen(stringResource(R.string.title_queue)) }
            composable<Settings> { PlaceholderScreen(stringResource(R.string.title_settings)) }
            composable<AnnouncerSettings> { PlaceholderScreen(stringResource(R.string.title_announcer_settings)) }
        }
    }
}

@Composable
private fun TicTuneNavigationBar(
    navController: NavHostController,
    currentDestination: NavDestination?,
) {
    NavigationBar {
        TicTuneTab.entries.forEach { tab ->
            val selected = currentDestination?.hasRoute(tab.routeClass) == true
            NavigationBarItem(
                selected = selected,
                onClick = {
                    navController.navigate(tab.route) {
                        popUpTo<Songs> { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.labelRes)) },
            )
        }
    }
}

private enum class TicTuneTab(
    val route: Any,
    val routeClass: KClass<*>,
    val labelRes: Int,
    val icon: ImageVector,
) {
    SONGS(Songs, Songs::class, R.string.tab_songs, Icons.Rounded.MusicNote),
    ALBUMS(Albums, Albums::class, R.string.tab_albums, Icons.Rounded.Album),
    ARTISTS(Artists, Artists::class, R.string.tab_artists, Icons.Rounded.Person),
    PLAYLISTS(Playlists, Playlists::class, R.string.tab_playlists, Icons.AutoMirrored.Rounded.PlaylistPlay),
}

@Composable
internal fun PlaceholderScreen(title: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = title)
    }
}