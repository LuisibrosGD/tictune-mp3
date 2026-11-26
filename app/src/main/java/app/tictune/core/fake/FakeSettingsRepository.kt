package app.tictune.core.fake

import app.tictune.core.contract.SettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppPalette
import app.tictune.core.model.AppSettings
import app.tictune.core.model.SongSort
import app.tictune.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {

    private val state = MutableStateFlow(initial)

    override val settings: Flow<AppSettings> = state.asStateFlow()

    override suspend fun setThemeMode(mode: ThemeMode) {
        state.update { it.copy(themeMode = mode) }
    }

    override suspend fun setPalette(palette: AppPalette) {
        state.update { it.copy(palette = palette) }
    }

    override suspend fun setSongSort(sort: SongSort) {
        state.update { it.copy(songSort = sort) }
    }

    override suspend fun setExcludedFolders(folders: Set<String>) {
        state.update { it.copy(excludedFolders = folders) }
    }

    override suspend fun updateAnnouncer(transform: (AnnouncerSettings) -> AnnouncerSettings) {
        state.update { it.copy(announcer = clamp(transform(it.announcer))) }
    }

    private fun clamp(settings: AnnouncerSettings): AnnouncerSettings = settings.copy(
        intervalMinutes = settings.intervalMinutes.coerceIn(1, 180),
        voiceVolume = settings.voiceVolume.coerceIn(0.1f, 1.0f),
        musicDuckLevel = settings.musicDuckLevel.coerceIn(0.1f, 0.8f),
    )
}