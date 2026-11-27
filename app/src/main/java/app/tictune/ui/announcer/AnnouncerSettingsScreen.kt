package app.tictune.ui.announcer

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.BuildConfig
import app.tictune.R
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.TtsVoice
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.common.CollectEvents
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.common.formatClockTime
import app.tictune.ui.common.openSystemScreen
import app.tictune.ui.components.BackTopBar
import app.tictune.ui.components.CircleIcon
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.SectionLabel
import app.tictune.ui.components.SettingRow
import app.tictune.ui.components.ThinSlider
import app.tictune.ui.preview.TicTunePreview
import kotlin.math.roundToInt

private const val TTS_SETTINGS_ACTION = "com.android.settings.TTS_SETTINGS"
private const val DISABLED_ALPHA = 0.38f
private val VolumeRange = 0.1f..1f

/** «Un poco» deja la música al 80 %; «mucho», al 10 %. */
private const val DUCK_LITTLE = 0.8f
private const val DUCK_LOT = 0.1f

/** Acciones de «Decir la hora». */
data class AnnouncerActions(
    val onBack: () -> Unit = {},
    val onEnabledChange: (Boolean) -> Unit = {},
    val onIntervalChange: (Int) -> Unit = {},
    val onAlignChange: (Boolean) -> Unit = {},
    val onVoiceVolumeChange: (Float) -> Unit = {},
    val onDuckLevelChange: (Float) -> Unit = {},
    val onVoiceSelected: (String?) -> Unit = {},
    val onVoiceSettings: () -> Unit = {},
    val onInstallVoice: () -> Unit = {},
    val onTest: () -> Unit = {},
)

@Composable
fun AnnouncerSettingsRoute(
    onBack: () -> Unit,
    viewModel: AnnouncerSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val messages = LocalMessages.current
    val testFailed = stringResource(R.string.announcer_test_failed)
    val unavailable = stringResource(R.string.system_screen_unavailable)
    CollectEvents(viewModel.testFailed) { messages.show(testFailed) }

    fun open(action: String) {
        if (!context.openSystemScreen(Intent(action))) messages.show(unavailable)
    }
    AnnouncerSettingsScreen(
        state = state,
        actions = AnnouncerActions(
            onBack = onBack,
            onEnabledChange = viewModel::onEnabledChange,
            onIntervalChange = viewModel::onIntervalChange,
            onAlignChange = viewModel::onAlignChange,
            onVoiceVolumeChange = viewModel::onVoiceVolumeChange,
            onDuckLevelChange = viewModel::onDuckLevelChange,
            onVoiceSelected = viewModel::onVoiceSelected,
            onVoiceSettings = { open(TTS_SETTINGS_ACTION) },
            onInstallVoice = { open(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA) },
            onTest = viewModel::onTest,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncerSettingsScreen(state: AnnouncerSettingsUiState, actions: AnnouncerActions) {
    var choosingInterval by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.announcer_title), actions.onBack) },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        if (state !is AnnouncerSettingsUiState.Content) {
            LoadingState(modifier)
            return@Scaffold
        }
        val settings = state.settings
        val enabled = settings.enabled
        Column(
            modifier
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            EnabledRow(enabled, actions.onEnabledChange)
            if (state.missingVoice) MissingVoiceCard(actions.onInstallVoice)
            // Apagado, los controles se atenúan sin esconderse; «Probar» sigue funcionando.
            Column(Modifier.alpha(if (enabled) 1f else DISABLED_ALPHA)) {
                SectionLabel(stringResource(R.string.announcer_interval_section))
                IntervalRow(settings.intervalMinutes, enabled) { choosingInterval = true }
                SettingRow(
                    title = stringResource(R.string.announcer_align_title),
                    subtitle = stringResource(R.string.announcer_align_help),
                    modifier = Modifier.toggleable(
                        value = settings.alignToClock,
                        enabled = enabled,
                        role = Role.Switch,
                        onValueChange = actions.onAlignChange,
                    ),
                ) {
                    Switch(checked = settings.alignToClock, onCheckedChange = null, enabled = enabled)
                }
                VolumeControl(settings.voiceVolume, enabled, actions.onVoiceVolumeChange)
                DuckControl(settings.musicDuckLevel, enabled, actions.onDuckLevelChange)
                VoiceList(state.voices, settings.voiceName, enabled, actions)
            }
            FilledTonalButton(
                onClick = actions.onTest,
                enabled = !state.missingVoice,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .size(18.dp),
                )
                Text(stringResource(R.string.announcer_test))
            }
            Text(
                text = statusText(state.indicator),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            Text(
                text = stringResource(R.string.announcer_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        if (choosingInterval) {
            ModalBottomSheet(onDismissRequest = { choosingInterval = false }) {
                IntervalOptions(
                    minutes = settings.intervalMinutes,
                    onChange = actions.onIntervalChange,
                    allowOneMinute = BuildConfig.DEBUG,
                )
            }
        }
    }
}

@Composable
private fun EnabledRow(enabled: Boolean, onChange: (Boolean) -> Unit) {
    SettingRow(
        title = stringResource(R.string.announcer_title),
        subtitle = stringResource(R.string.announcer_only_while_playing_short),
        leading = {
            CircleIcon(
                Icons.Rounded.Schedule,
                background = MaterialTheme.colorScheme.secondaryContainer,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        },
        modifier = Modifier.toggleable(value = enabled, role = Role.Switch, onValueChange = onChange),
    ) {
        Switch(checked = enabled, onCheckedChange = null)
    }
}

@Composable
private fun MissingVoiceCard(onInstall: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(R.string.announcer_no_voice_title),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Text(
                text = stringResource(R.string.announcer_no_voice_body),
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = onInstall) {
                Text(
                    text = stringResource(R.string.announcer_install_voice),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    }
}

@Composable
private fun IntervalRow(minutes: Int, enabled: Boolean, onChange: () -> Unit) {
    SettingRow(
        title = stringResource(
            R.string.announcer_interval_every,
            pluralStringResource(R.plurals.minutes, minutes, minutes),
        ),
        modifier = Modifier.clickable(enabled = enabled, onClick = onChange),
    ) {
        TextButton(onClick = onChange, enabled = enabled) {
            Text(stringResource(R.string.action_change))
        }
    }
}

@Composable
private fun VolumeControl(volume: Float, enabled: Boolean, onChange: (Float) -> Unit) {
    val title = stringResource(R.string.announcer_volume_section)
    SectionLabel(title)
    // Se guarda al soltar; mientras tanto se muestra el valor que se está eligiendo.
    var dragged by remember { mutableStateOf<Float?>(null) }
    val shown = dragged ?: volume
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThinSlider(
            value = shown,
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let(onChange)
                dragged = null
            },
            valueRange = VolumeRange,
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = title },
        )
        Text(
            text = stringResource(R.string.announcer_percent, (shown * 100).roundToInt()),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 40.dp),
        )
    }
}

/** Posición del deslizador (0 «un poco», 1 «mucho») del volumen que le queda a la música. */
internal fun duckPosition(level: Float): Float =
    ((DUCK_LITTLE - level) / (DUCK_LITTLE - DUCK_LOT)).coerceIn(0f, 1f)

internal fun duckLevel(position: Float): Float = DUCK_LITTLE - position * (DUCK_LITTLE - DUCK_LOT)

@Composable
private fun DuckControl(level: Float, enabled: Boolean, onChange: (Float) -> Unit) {
    SectionLabel(stringResource(R.string.announcer_duck_section))
    val title = stringResource(R.string.announcer_duck_title)
    var dragged by remember { mutableStateOf<Float?>(null) }
    val position = dragged ?: duckPosition(level)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        val secondary = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            text = stringResource(R.string.announcer_duck_remaining, (duckLevel(position) * 100).roundToInt()),
            style = MaterialTheme.typography.bodySmall,
            color = secondary,
        )
        ThinSlider(
            value = position,
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let { onChange(duckLevel(it)) }
                dragged = null
            },
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = stringResource(R.string.announcer_duck_little),
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
            Text(
                text = stringResource(R.string.announcer_duck_lot),
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
        }
    }
}

@Composable
private fun VoiceList(
    voices: List<TtsVoice>,
    selectedName: String?,
    enabled: Boolean,
    actions: AnnouncerActions,
) {
    SectionLabel(stringResource(R.string.announcer_voice_section))
    // Una voz guardada que ya no existe cuenta como la predeterminada (SPEC §5.4).
    val selected = voices.firstOrNull { it.name == selectedName }?.name
    Column(Modifier.selectableGroup()) {
        VoiceRow(
            label = stringResource(R.string.announcer_voice_default),
            detail = stringResource(R.string.announcer_voice_default_help),
            selected = selected == null,
            enabled = enabled,
            onClick = { actions.onVoiceSelected(null) },
        )
        voices.forEach { voice ->
            VoiceRow(
                label = voice.label,
                detail = if (voice.requiresNetwork) {
                    stringResource(R.string.announcer_voice_network, voice.name)
                } else {
                    voice.name
                },
                selected = selected == voice.name,
                enabled = enabled,
                onClick = { actions.onVoiceSelected(voice.name) },
            )
        }
    }
    TextButton(
        onClick = actions.onVoiceSettings,
        enabled = enabled,
        modifier = Modifier.padding(horizontal = 4.dp),
    ) {
        Icon(
            Icons.Rounded.Settings,
            contentDescription = null,
            modifier = Modifier
                .padding(end = 8.dp)
                .size(20.dp),
        )
        Text(stringResource(R.string.announcer_voice_settings))
    }
}

@Composable
private fun VoiceRow(
    label: String,
    detail: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) colors.secondaryContainer else colors.surface,
                RoundedCornerShape(8.dp),
            )
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column {
            val titleColor = if (selected) colors.onSecondaryContainer else colors.onSurface
            val detailColor = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant
            Text(label, style = MaterialTheme.typography.bodyLarge, color = titleColor)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = detailColor)
        }
    }
}

@Composable
private fun statusText(indicator: AnnouncerIndicator): String = when (indicator) {
    is AnnouncerIndicator.Next ->
        stringResource(R.string.announcer_status_next, formatClockTime(indicator.at))
    AnnouncerIndicator.Paused -> stringResource(R.string.announcer_status_paused)
    AnnouncerIndicator.Off -> stringResource(R.string.announcer_status_off)
    AnnouncerIndicator.MissingVoice -> stringResource(R.string.clock_missing_voice)
}

@PreviewLightDark
@Composable
private fun AnnouncerSettingsPreview() = TicTunePreview {
    AnnouncerSettingsScreen(
        state = AnnouncerSettingsUiState.Content(
            settings = AnnouncerSettings(enabled = true),
            voices = listOf(TtsVoice("es-us-x-sfb-local", "Español (Estados Unidos)", false)),
            indicator = AnnouncerIndicator.Paused,
            missingVoice = false,
        ),
        actions = AnnouncerActions(),
    )
}
