package app.tictune.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.model.QueueSource
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.common.formatDuration
import app.tictune.ui.common.sourceName
import app.tictune.ui.components.Artwork
import app.tictune.ui.components.ArtworkStyle
import app.tictune.ui.components.ClockChip
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.ThinSlider
import app.tictune.ui.components.rememberArtworkColor
import app.tictune.ui.components.swipeToSkip
import app.tictune.ui.preview.PreviewData
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.songmenu.SongDestinations
import app.tictune.ui.songmenu.SongMenuHost
import app.tictune.ui.songmenu.SongMenuViewModel
import java.time.LocalDateTime

private val SwipeDownThreshold = 96.dp
private val CompactHeight = 560.dp
private val SeekBarHeight = 48.dp

/** Cuánto pesa el color de la carátula sobre el fondo: poco, para no perder contraste. */
private const val ARTWORK_TINT = 0.35f

/** Acciones del reproductor completo. */
data class PlayerActions(
    val onClose: () -> Unit = {},
    val onMenu: (Song) -> Unit = {},
    val onClock: () -> Unit = {},
    val onSleepTimer: () -> Unit = {},
    val onSeek: (Long) -> Unit = {},
    val onToggleShuffle: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onTogglePlayPause: () -> Unit = {},
    val onNext: () -> Unit = {},
    val onCycleRepeat: () -> Unit = {},
    val onToggleFavorite: () -> Unit = {},
    val onPlayAt: (Int) -> Unit = {},
    val onMove: (Int, Int) -> Unit = { _, _ -> },
    val onRemove: (Int) -> Unit = {},
)

@Composable
fun PlayerRoute(
    onClose: () -> Unit,
    onAnnouncerSettings: () -> Unit,
    destinations: SongDestinations,
    viewModel: PlayerViewModel = hiltViewModel(),
    songMenu: SongMenuViewModel = hiltViewModel(),
    sleepTimer: SleepTimerViewModel = hiltViewModel(),
    extrasViewModel: PlayerExtrasViewModel = hiltViewModel(),
) {
    val extras by extrasViewModel.uiState.collectAsStateWithLifecycle()
    val sleepMinutesLeft by sleepTimer.minutesLeft.collectAsStateWithLifecycle()
    var showSleepTimer by rememberSaveable { mutableStateOf(false) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Vacío al abrir desde la notificación significa «aún conectando»; vacío después, cola vaciada.
    var hadSong by rememberSaveable { mutableStateOf(false) }
    val isEmpty = state == PlayerUiState.Empty
    LaunchedEffect(isEmpty) {
        if (!isEmpty) hadSong = true else if (hadSong) onClose()
    }
    PlayerScreen(
        state = state,
        actions = PlayerActions(
            onClose = onClose,
            onMenu = songMenu::open,
            onClock = onAnnouncerSettings,
            onSleepTimer = { showSleepTimer = true },
            onSeek = viewModel::onSeek,
            onToggleShuffle = viewModel::onToggleShuffle,
            onPrevious = viewModel::onPrevious,
            onTogglePlayPause = viewModel::onTogglePlayPause,
            onNext = viewModel::onNext,
            onCycleRepeat = viewModel::onCycleRepeat,
            onToggleFavorite = extrasViewModel::onToggleFavorite,
            onPlayAt = extrasViewModel::onPlayAt,
            onMove = extrasViewModel::onMove,
            onRemove = extrasViewModel::onRemove,
        ),
        sleepTimerActive = sleepMinutesLeft != null,
        extras = extras,
    )
    if (showSleepTimer) {
        SleepTimerSheet(
            minutesLeft = sleepMinutesLeft,
            onStart = sleepTimer::onStart,
            onCancel = sleepTimer::onCancel,
            onDismiss = { showSleepTimer = false },
        )
    }
    SongMenuHost(songMenu, destinations)
}

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    actions: PlayerActions,
    sleepTimerActive: Boolean = false,
    extras: PlayerExtras = PlayerExtras(),
) {
    var showQueue by rememberSaveable { mutableStateOf(false) }
    val surface = MaterialTheme.colorScheme.surface
    val artworkColor = rememberArtworkColor((state as? PlayerUiState.Content)?.song?.artworkUri)
    val tint by animateColorAsState(
        targetValue = artworkColor?.copy(alpha = ARTWORK_TINT)?.compositeOver(surface) ?: surface,
        label = "artworkTint",
    )
    val close by rememberUpdatedState(actions.onClose)
    var dragged by remember { mutableFloatStateOf(0f) }
    Scaffold(
        modifier = Modifier
            .graphicsLayer { translationY = dragged }
            // El color de la carátula arriba, que se apaga hacia el color del tema.
            .background(Brush.verticalGradient(listOf(tint, surface)))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragged > SwipeDownThreshold.toPx()) close() else dragged = 0f
                    },
                    onDragCancel = { dragged = 0f },
                ) { change, amount ->
                    change.consume()
                    dragged = (dragged + amount).coerceAtLeast(0f)
                }
            },
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = { PlayerTopBar(state as? PlayerUiState.Content, actions, sleepTimerActive, extras.source) },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        if (state !is PlayerUiState.Content) {
            LoadingState(modifier)
            return@Scaffold
        }
        BoxWithConstraints(modifier) {
            // En horizontal no cabe todo: la carátula se achica y la columna se desplaza.
            val compact = maxHeight < CompactHeight
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = 24.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(
                    modifier = if (compact) {
                        Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    if (showQueue) {
                        QueueList(
                            queue = extras.queue,
                            currentIndex = extras.currentIndex,
                            onPlayAt = actions.onPlayAt,
                            onMove = actions.onMove,
                            onRemove = actions.onRemove,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Artwork(
                            uri = state.song.artworkUri,
                            style = ArtworkStyle.LARGE,
                            cornerRadius = 16.dp,
                            modifier = Modifier
                                .aspectRatio(1f, matchHeightConstraintsFirst = compact)
                                .swipeToSkip(actions.onNext, actions.onPrevious),
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SongTitle(state.song) }
                    IconButton(onClick = actions.onToggleFavorite) {
                        Icon(
                            imageVector = if (extras.isFavorite) {
                                Icons.Rounded.Favorite
                            } else {
                                Icons.Rounded.FavoriteBorder
                            },
                            contentDescription = stringResource(
                                if (extras.isFavorite) R.string.favorite_remove else R.string.favorite_add,
                            ),
                            tint = if (extras.isFavorite) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                LocalContentColor.current
                            },
                        )
                    }
                    IconButton(onClick = { showQueue = !showQueue }) {
                        Icon(
                            imageVector = if (showQueue) {
                                Icons.Rounded.Image
                            } else {
                                Icons.AutoMirrored.Rounded.QueueMusic
                            },
                            contentDescription = stringResource(
                                if (showQueue) R.string.player_show_song else R.string.player_show_queue,
                            ),
                        )
                    }
                }
                ClockChip(state.indicator, actions.onClock)
                SeekBar(state, actions.onSeek)
                Controls(state, actions)
            }
        }
    }
}

@Composable
private fun PlayerTopBar(
    content: PlayerUiState.Content?,
    actions: PlayerActions,
    sleepTimerActive: Boolean,
    source: QueueSource?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions.onClose) {
            Icon(
                Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.player_close),
            )
        }
        Text(
            text = if (source == null) {
                stringResource(R.string.player_now_playing)
            } else {
                stringResource(R.string.source_from, sourceName(source))
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            // El margen compensa los dos botones de la derecha para que el texto quede centrado.
            modifier = Modifier
                .weight(1f)
                .padding(start = 48.dp),
        )
        IconButton(onClick = actions.onSleepTimer) {
            Icon(
                Icons.Rounded.Bedtime,
                contentDescription = stringResource(R.string.sleep_timer),
                tint = if (sleepTimerActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    LocalContentColor.current
                },
            )
        }
        IconButton(onClick = { content?.let { actions.onMenu(it.song) } }, enabled = content != null) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.action_more))
        }
    }
}

@Composable
private fun SongTitle(song: Song) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = song.title,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.song_subtitle, song.artist, song.album),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Salta al soltar, no durante el arrastre (CA-9.1). */
@Composable
private fun SeekBar(state: PlayerUiState.Content, onSeek: (Long) -> Unit) {
    var dragFraction by remember(state.song.id) { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(0)
    val fraction = dragFraction
        ?: if (duration > 0) (state.positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val shownPosition = dragFraction?.let { (it * duration).toLong() } ?: state.positionMs
    val description = stringResource(R.string.player_progress)
    val spokenPosition = stringResource(
        R.string.player_progress_state,
        formatDuration(shownPosition),
        formatDuration(duration),
    )
    Column {
        ThinSlider(
            value = fraction,
            onValueChange = { dragFraction = it },
            onValueChangeFinished = {
                dragFraction?.let { onSeek((it * duration).toLong()) }
                dragFraction = null
            },
            // Sin duración conocida no hay a dónde saltar (CA-9.7).
            enabled = duration > 0,
            inactiveColor = MaterialTheme.colorScheme.outlineVariant,
            height = SeekBarHeight,
            modifier = Modifier.semantics {
                contentDescription = description
                stateDescription = spokenPosition
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val color = MaterialTheme.colorScheme.onSurfaceVariant
            Text(formatDuration(shownPosition), style = MaterialTheme.typography.bodySmall, color = color)
            Text(formatDuration(duration), style = MaterialTheme.typography.bodySmall, color = color)
        }
    }
}

@Composable
private fun Controls(state: PlayerUiState.Content, actions: PlayerActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModeButton(
            active = state.shuffleEnabled,
            onClick = actions.onToggleShuffle,
        ) {
            Icon(
                Icons.Rounded.Shuffle,
                contentDescription = stringResource(
                    if (state.shuffleEnabled) R.string.player_shuffle_on else R.string.player_shuffle_off,
                ),
            )
        }
        IconButton(onClick = actions.onPrevious) {
            Icon(
                Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.player_previous),
                modifier = Modifier.size(28.dp),
            )
        }
        FilledIconButton(onClick = actions.onTogglePlayPause, modifier = Modifier.size(64.dp)) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = stringResource(
                    if (state.isPlaying) R.string.player_pause else R.string.player_play,
                ),
                modifier = Modifier.size(30.dp),
            )
        }
        IconButton(onClick = actions.onNext) {
            Icon(
                Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.player_next),
                modifier = Modifier.size(28.dp),
            )
        }
        ModeButton(
            active = state.repeatMode != RepeatMode.OFF,
            onClick = actions.onCycleRepeat,
        ) {
            val (icon, label) = when (state.repeatMode) {
                RepeatMode.OFF -> Icons.Rounded.Repeat to R.string.player_repeat_off
                RepeatMode.ALL -> Icons.Rounded.Repeat to R.string.player_repeat_all
                RepeatMode.ONE -> Icons.Rounded.RepeatOne to R.string.player_repeat_one
            }
            Icon(icon, contentDescription = stringResource(label))
        }
    }
}

/** Aleatorio y repetir: con fondo `secondaryContainer` cuando están activos (Figma 66:73 y 66:83). */
@Composable
private fun ModeButton(active: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (active) colors.secondaryContainer else Color.Transparent,
            contentColor = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
        ),
        content = content,
    )
}

@PreviewLightDark
@Composable
private fun PlayerPreview() = TicTunePreview {
    val song = PreviewData.songs.first()
    PlayerScreen(
        state = PlayerUiState.Content(
            song = song,
            isPlaying = true,
            positionMs = 72_000,
            durationMs = song.durationMs,
            shuffleEnabled = false,
            repeatMode = RepeatMode.ALL,
            indicator = AnnouncerIndicator.Next(LocalDateTime.of(2026, 11, 27, 15, 30)),
        ),
        actions = PlayerActions(),
    )
}
