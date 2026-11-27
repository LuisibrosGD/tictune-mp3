package app.tictune.timeannouncer.debug

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.core.contract.PlayerController
import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.AppSettings
import app.tictune.core.model.Song
import app.tictune.core.model.TtsState
import app.tictune.core.model.TtsVoice
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/**
 * Pantalla de depuración de "Decir la hora" mientras T5 no está en `main`.
 * Reproduce con [PlayerController] y controla [TimeAnnouncer] a mano para que el dueño
 * compruebe CA-T.8, CA-T.9 y CA-T.10 en su teléfono.
 */
@Composable
internal fun AnnouncerDebugScreen(
    player: PlayerController,
    timeAnnouncer: TimeAnnouncer,
    settings: AppSettings,
    status: AnnouncerStatus,
    voices: List<TtsVoice>,
    songs: List<Song>,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onUpdateAnnouncer: (transform: (AnnouncerSettings) -> AnnouncerSettings) -> Unit,
) {
    val playback by player.playbackState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var testResult by remember { mutableStateOf<String?>(null) }
    val announcer = settings.announcer

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.announcer_debug_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            stringResource(R.string.announcer_debug_hint),
            style = MaterialTheme.typography.bodySmall,
        )

        if (!hasPermission) {
            Button(onClick = onRequestPermission) {
                Text(stringResource(R.string.announcer_debug_request_permission))
            }
        }
        OutlinedButton(
            onClick = { player.playSongs(songs, shuffle = true) },
            enabled = songs.isNotEmpty() && hasPermission,
        ) {
            Text("${stringResource(R.string.announcer_debug_random_all)} (${songs.size} canciones)")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = player::togglePlayPause, enabled = playback.currentSong != null) {
                Text(if (playback.isPlaying) "Pausar" else "Reproducir")
            }
            OutlinedButton(onClick = player::skipToNext, enabled = playback.hasNext) {
                Text("Siguiente")
            }
        }
        Text(
            text = "Suena: ${playback.currentSong?.title ?: "nada"}",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )

        HorizontalDivider()

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = announcer.enabled,
                    role = Role.Switch,
                    onValueChange = { enabled -> onUpdateAnnouncer { it.copy(enabled = enabled) } },
                ),
        ) {
            Text("Decir la hora", modifier = Modifier.weight(1f))
            Switch(checked = announcer.enabled, onCheckedChange = null)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = announcer.alignToClock,
                    role = Role.Switch,
                    onValueChange = { align -> onUpdateAnnouncer { it.copy(alignToClock = align) } },
                ),
        ) {
            Text("Alinear al reloj", modifier = Modifier.weight(1f))
            Switch(checked = announcer.alignToClock, onCheckedChange = null)
        }
        Text("Intervalo: ${announcer.intervalMinutes} min", style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(1, 5, 15, 30, 60).forEach { minutes ->
                OutlinedButton(
                    onClick = { onUpdateAnnouncer { it.copy(intervalMinutes = minutes) } },
                    enabled = announcer.intervalMinutes != minutes,
                ) {
                    Text("$minutes")
                }
            }
        }
        Text(
            "Bajar la música al ${(announcer.musicDuckLevel * 100).toInt()} %",
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(0.8f, 0.5f, 0.3f, 0.1f).forEach { duck ->
                OutlinedButton(
                    onClick = { onUpdateAnnouncer { it.copy(musicDuckLevel = duck) } },
                    enabled = announcer.musicDuckLevel != duck,
                ) {
                    Text("${(duck * 100).toInt()} %")
                }
            }
        }

        Button(
            onClick = {
                scope.launch { testResult = if (timeAnnouncer.speakTest()) "Hablando" else "No se pudo hablar" }
            },
            enabled = status.ttsState == TtsState.READY,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Probar")
        }
        testResult?.let { Text(it, style = MaterialTheme.typography.bodySmall) }

        HorizontalDivider()

        Text("Estado del TTS: ${status.ttsState}", style = MaterialTheme.typography.bodyMedium)
        Text(
            "Voces en español: ${if (voices.isEmpty()) "ninguna" else voices.joinToString { it.label }}",
            style = MaterialTheme.typography.bodySmall,
        )
        Text("Activado: ${if (status.enabled) "sí" else "no"}", style = MaterialTheme.typography.bodySmall)
        Text(
            "Suena: ${if (status.isPlaying) "sí" else "no"}",
            style = MaterialTheme.typography.bodySmall,
        )
        Text(
            "Próximo anuncio: ${status.nextAnnouncementAt?.format(TIME_FORMAT) ?: "—"}",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss")
