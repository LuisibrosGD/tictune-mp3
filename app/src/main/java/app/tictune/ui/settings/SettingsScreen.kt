package app.tictune.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import app.tictune.core.model.AppPalette
import app.tictune.core.model.ThemeMode
import app.tictune.ui.common.CollectEvents
import app.tictune.ui.common.LocalMessages
import app.tictune.ui.components.BackTopBar
import app.tictune.ui.components.CircleIcon
import app.tictune.ui.components.LoadingState
import app.tictune.ui.components.SectionLabel
import app.tictune.ui.components.SettingRow
import app.tictune.ui.preview.TicTunePreview
import app.tictune.ui.theme.colorSchemeFor

/** Acciones de los ajustes generales. */
data class SettingsActions(
    val onBack: () -> Unit = {},
    val onThemeSelected: (ThemeMode) -> Unit = {},
    val onPaletteSelected: (AppPalette) -> Unit = {},
    val onAnnouncerEnabledChange: (Boolean) -> Unit = {},
    val onAnnouncer: () -> Unit = {},
    val onExcludedFolders: () -> Unit = {},
    val onRescan: () -> Unit = {},
)

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    onAnnouncer: () -> Unit,
    onExcludedFolders: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    val rescanDone = stringResource(R.string.settings_rescan_done)
    CollectEvents(viewModel.rescanFinished) { messages.show(rescanDone) }
    SettingsScreen(
        state = state,
        actions = SettingsActions(
            onBack = onBack,
            onThemeSelected = viewModel::onThemeSelected,
            onPaletteSelected = viewModel::onPaletteSelected,
            onAnnouncerEnabledChange = viewModel::onAnnouncerEnabledChange,
            onAnnouncer = onAnnouncer,
            onExcludedFolders = onExcludedFolders,
            onRescan = viewModel::onRescan,
        ),
    )
}

@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions) {
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.settings_title), actions.onBack) },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        if (state !is SettingsUiState.Content) {
            LoadingState(modifier)
            return@Scaffold
        }
        Column(modifier.verticalScroll(rememberScrollState())) {
            SectionLabel(stringResource(R.string.settings_theme))
            SettingRow(
                title = stringResource(R.string.settings_theme),
                leading = { CircleIcon(Icons.Rounded.Palette) },
            ) {
                ThemeSelector(state.themeMode, actions.onThemeSelected)
            }
            SectionLabel(stringResource(R.string.settings_palette))
            PaletteSelector(state.palette, actions.onPaletteSelected)
            SectionLabel(stringResource(R.string.announcer_title))
            AnnouncerRow(state.announcer, actions)
            SectionLabel(stringResource(R.string.settings_library))
            SettingRow(
                title = stringResource(R.string.settings_excluded_folders),
                leading = { CircleIcon(Icons.Rounded.Folder) },
                modifier = Modifier.clickable(onClick = actions.onExcludedFolders),
            ) {
                Text(
                    text = state.excludedFolderCount.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
            }
            SettingRow(
                title = stringResource(R.string.settings_rescan),
                subtitle = if (state.isScanning) stringResource(R.string.settings_rescanning) else null,
                leading = { CircleIcon(Icons.Rounded.Refresh) },
                modifier = Modifier.clickable(enabled = !state.isScanning, onClick = actions.onRescan),
            ) {
                if (state.isScanning) CircularProgressIndicator(Modifier.size(24.dp))
            }
            SectionLabel(stringResource(R.string.settings_about))
            SettingRow(
                title = stringResource(R.string.settings_about_name, BuildConfig.VERSION_NAME),
                subtitle = stringResource(R.string.settings_about_body),
            )
        }
    }
}

@Composable
private fun ThemeSelector(selected: ThemeMode, onSelected: (ThemeMode) -> Unit) {
    Box {
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = 6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        )
        Row(
            modifier = Modifier
                .selectableGroup()
                .padding(horizontal = 2.dp),
        ) {
            ThemeMode.entries.forEach { mode ->
                val isSelected = mode == selected
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelected(mode) }
                        .padding(vertical = 8.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                        )
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(mode.label),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

/** Cada muestra pinta el color de su paleta, sea cual sea la activa (SPEC §4.2, P12). */
@Composable
private fun PaletteSelector(selected: AppPalette, onSelected: (AppPalette) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            text = stringResource(R.string.settings_palette_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .padding(top = 8.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppPalette.entries.forEach { palette ->
                val isSelected = palette == selected
                val swatch = colorSchemeFor(palette, dark = false)
                Column(
                    modifier = Modifier
                        .widthIn(min = 48.dp)
                        .selectable(selected = isSelected, role = Role.RadioButton) { onSelected(palette) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(swatch.primary)
                            .then(
                                if (isSelected) {
                                    Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = swatch.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Text(
                        text = stringResource(palette.label),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

private val AppPalette.label: Int
    get() = when (this) {
        AppPalette.COBRE -> R.string.palette_cobre
        AppPalette.MENTA -> R.string.palette_menta
        AppPalette.INDIGO -> R.string.palette_indigo
    }

@Composable
private fun AnnouncerRow(announcer: AnnouncerSettings, actions: SettingsActions) {
    val interval = pluralStringResource(
        R.plurals.minutes,
        announcer.intervalMinutes,
        announcer.intervalMinutes,
    )
    val title = stringResource(R.string.announcer_title)
    SettingRow(
        title = title,
        subtitle = stringResource(
            if (announcer.alignToClock) R.string.settings_announcer_aligned else R.string.settings_announcer_free,
            interval,
        ),
        leading = {
            CircleIcon(
                Icons.Rounded.Schedule,
                background = MaterialTheme.colorScheme.secondaryContainer,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        },
        modifier = Modifier.clickable(onClick = actions.onAnnouncer),
    ) {
        Switch(
            checked = announcer.enabled,
            onCheckedChange = actions.onAnnouncerEnabledChange,
            modifier = Modifier.semantics { contentDescription = title },
        )
        IconButton(onClick = actions.onAnnouncer) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.settings_announcer_open),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SettingsPreview() = TicTunePreview {
    SettingsScreen(
        state = SettingsUiState.Content(
            themeMode = ThemeMode.SYSTEM,
            palette = AppPalette.COBRE,
            announcer = AnnouncerSettings(enabled = true),
            excludedFolderCount = 2,
            isScanning = false,
        ),
        actions = SettingsActions(),
    )
}
