package app.tictune.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.tictune.R
import app.tictune.core.permissions.AudioPermission
import app.tictune.ui.common.CollectEvents
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.common.Messages
import app.tictune.ui.components.MiniPlayer
import app.tictune.ui.navigation.AlbumDetail
import app.tictune.ui.navigation.Albums
import app.tictune.ui.navigation.ArtistDetail
import app.tictune.ui.navigation.Artists
import app.tictune.ui.navigation.Permissions
import app.tictune.ui.navigation.Player
import app.tictune.ui.navigation.PlaylistDetail
import app.tictune.ui.navigation.Playlists
import app.tictune.ui.navigation.Search
import app.tictune.ui.navigation.Songs
import app.tictune.ui.navigation.TicTuneNavHost
import app.tictune.ui.player.MiniPlayerUiState
import app.tictune.ui.player.MiniPlayerViewModel
import kotlin.reflect.KClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first

/**
 * La app: navegación, barra de pestañas, mini‑player y Snackbar.
 *
 * @param openPlayerRequests emite cuando se toca la notificación de reproducción (CA-13.3).
 */
@Composable
fun TicTuneApp(openPlayerRequests: Flow<Unit> = emptyFlow()) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val navController = rememberNavController()
    // Fuera del NavHost: viven con la actividad, no con una pantalla.
    val appViewModel: AppViewModel = hiltViewModel()
    val miniPlayerViewModel: MiniPlayerViewModel = hiltViewModel()
    // El avance cambia varias veces por segundo: aquí solo se lee si hay canción.
    val miniPlayer = miniPlayerViewModel.uiState.collectAsStateWithLifecycle()
    val hasSong by remember { derivedStateOf { miniPlayer.value is MiniPlayerUiState.Visible } }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val messages = remember { Messages(snackbarHostState, scope) }
    val rescanDone = stringResource(R.string.settings_rescan_done)
    CollectEvents(appViewModel.rescanFinished) { messages.show(rescanDone) }
    val startDestination: Any = remember {
        if (AudioPermission.isGranted(context)) Songs else Permissions
    }

    val destination = navController.currentBackStackEntryAsState().value?.destination
    var selectedTab by rememberSaveable { mutableStateOf(TicTuneTab.SONGS) }
    LaunchedEffect(destination) {
        TicTuneTab.entries.firstOrNull { destination.isRoute(it.routeClass) }?.let { selectedTab = it }
    }
    val showTabs = TabbedRoutes.any { destination.isRoute(it) }
    val showMiniPlayer = hasSong && (showTabs || destination.isRoute(Search::class))

    CompositionLocalProvider(LocalMessages provides messages) {
        Surface(Modifier.fillMaxSize()) {
            Scaffold(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
                ),
                // Cada pantalla pone sus propios márgenes del sistema; aquí solo la parte de abajo.
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    Column {
                        if (showMiniPlayer) {
                            BottomMiniPlayer(
                                state = miniPlayer,
                                viewModel = miniPlayerViewModel,
                                onOpen = { navController.navigate(Player) { launchSingleTop = true } },
                                modifier = if (showTabs) Modifier else Modifier.navigationBarsPadding(),
                            )
                        }
                        if (showTabs) {
                            TicTuneNavigationBar(selectedTab) { tab ->
                                val reselected = tab == selectedTab
                                // Al restaurar una pila puede quedar arriba un detalle, no la pestaña.
                                selectedTab = tab
                                navController.selectTab(tab, reselected)
                            }
                        }
                    }
                },
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = if (showTabs || showMiniPlayer) Modifier else Modifier.navigationBarsPadding(),
                    )
                },
            ) { padding ->
                TicTuneNavHost(
                    navController = navController,
                    startDestination = startDestination,
                    onPermissionGranted = {
                        appViewModel.onAudioPermissionGranted()
                        navController.navigate(Songs) {
                            popUpTo<Permissions> { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                    onRescan = appViewModel::onRescanRequested,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .consumeWindowInsets(padding),
                )
            }
        }
    }

    // Si el permiso se revocó con la app en segundo plano, al volver se muestra P1 (CA-1.6).
    LaunchedEffect(navController, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val current = navController.currentBackStackEntryFlow.first().destination
            if (!current.isRoute(Permissions::class) && !AudioPermission.isGranted(context)) {
                navController.navigate(Permissions) {
                    popUpTo(navController.graph.id) { inclusive = true }
                }
            }
        }
    }
    LaunchedEffect(navController, openPlayerRequests) {
        openPlayerRequests.collect {
            // Espera a que exista el grafo: la petición puede llegar antes del primer dibujo.
            val current = navController.currentBackStackEntryFlow.first().destination
            if (current.isRoute(Permissions::class)) return@collect
            if (!navController.popBackStack<Player>(inclusive = false)) {
                navController.navigate(Player) { launchSingleTop = true }
            }
        }
    }
}

private fun NavDestination?.isRoute(route: KClass<*>): Boolean = this?.hasRoute(route) == true

@Composable
private fun BottomMiniPlayer(
    state: State<MiniPlayerUiState>,
    viewModel: MiniPlayerViewModel,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val player = state.value as? MiniPlayerUiState.Visible ?: return
    Box(
        Modifier
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .then(modifier),
    ) {
        MiniPlayer(
            song = player.song,
            isPlaying = player.isPlaying,
            progress = player.progress,
            onOpen = onOpen,
            onTogglePlayPause = viewModel::onTogglePlayPause,
            onNext = viewModel::onNext,
            onPrevious = viewModel::onPrevious,
        )
    }
}

private fun NavHostController.selectTab(tab: TicTuneTab, reselected: Boolean) {
    // Volver a tocar la pestaña abierta regresa a su pantalla raíz.
    if (reselected && popBackStack(tab.route, inclusive = false)) return
    navigate(tab.route) {
        popUpTo<Songs> { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun TicTuneNavigationBar(selected: TicTuneTab, onSelect: (TicTuneTab) -> Unit) {
    NavigationBar {
        TicTuneTab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, contentDescription = null) },
                label = { Text(stringResource(tab.labelRes)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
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
    PLAYLISTS(Playlists, Playlists::class, R.string.tab_playlists, Icons.AutoMirrored.Rounded.QueueMusic),
}

/** Pantallas con barra de pestañas: las pestañas y sus detalles. */
private val TabbedRoutes: List<KClass<*>> =
    TicTuneTab.entries.map { it.routeClass } +
        listOf(AlbumDetail::class, ArtistDetail::class, PlaylistDetail::class)
