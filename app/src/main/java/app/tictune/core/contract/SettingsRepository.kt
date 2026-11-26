package app.tictune.core.contract

import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppPalette
import app.tictune.core.model.AppSettings
import app.tictune.core.model.SongSort
import app.tictune.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow

/** T1. Ajustes persistidos en DataStore. Valores fuera de rango se recortan (coerceIn) al guardar. */
interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setPalette(palette: AppPalette)
    suspend fun setSongSort(sort: SongSort)
    suspend fun setExcludedFolders(folders: Set<String>)
    suspend fun updateAnnouncer(transform: (AnnouncerSettings) -> AnnouncerSettings)
}