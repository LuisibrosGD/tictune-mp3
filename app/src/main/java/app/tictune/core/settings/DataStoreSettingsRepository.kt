package app.tictune.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import app.tictune.BuildConfig
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.AppPalette
import app.tictune.core.model.AppSettings
import app.tictune.core.model.SongSort
import app.tictune.core.model.ThemeMode
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    private val minIntervalMinutes: Int = if (BuildConfig.DEBUG) 1 else 5

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { it.toAppSettings() }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[SettingsKeys.THEME_MODE] = mode.name }
    }

    override suspend fun setPalette(palette: AppPalette) {
        dataStore.edit { it[SettingsKeys.APP_PALETTE] = palette.name }
    }

    override suspend fun setSongSort(sort: SongSort) {
        dataStore.edit { it[SettingsKeys.SONG_SORT] = sort.name }
    }

    override suspend fun setExcludedFolders(folders: Set<String>) {
        dataStore.edit { it[SettingsKeys.EXCLUDED_FOLDERS] = folders }
    }

    override suspend fun updateAnnouncer(transform: (AnnouncerSettings) -> AnnouncerSettings) {
        dataStore.edit { prefs ->
            val updated = clamp(transform(prefs.toAnnouncerSettings()))
            prefs[SettingsKeys.ANNOUNCER_ENABLED] = updated.enabled
            prefs[SettingsKeys.ANNOUNCER_INTERVAL] = updated.intervalMinutes
            prefs[SettingsKeys.ANNOUNCER_ALIGN] = updated.alignToClock
            prefs[SettingsKeys.ANNOUNCER_VOICE_VOLUME] = updated.voiceVolume
            prefs[SettingsKeys.ANNOUNCER_DUCK_LEVEL] = updated.musicDuckLevel
            val voiceName = updated.voiceName
            if (voiceName == null) {
                prefs.remove(SettingsKeys.ANNOUNCER_VOICE_NAME)
            } else {
                prefs[SettingsKeys.ANNOUNCER_VOICE_NAME] = voiceName
            }
        }
    }

    private fun clamp(settings: AnnouncerSettings): AnnouncerSettings = settings.copy(
        intervalMinutes = settings.intervalMinutes.coerceIn(minIntervalMinutes, 180),
        voiceVolume = settings.voiceVolume.coerceIn(0.1f, 1.0f),
        musicDuckLevel = settings.musicDuckLevel.coerceIn(0.1f, 0.8f),
    )

    private fun Preferences.toAppSettings(): AppSettings = AppSettings(
        themeMode = enumOrDefault(this[SettingsKeys.THEME_MODE], ThemeMode.SYSTEM),
        palette = enumOrDefault(this[SettingsKeys.APP_PALETTE], AppPalette.COBRE),
        excludedFolders = this[SettingsKeys.EXCLUDED_FOLDERS] ?: emptySet(),
        songSort = enumOrDefault(this[SettingsKeys.SONG_SORT], SongSort.TITLE),
        announcer = toAnnouncerSettings(),
    )

    private fun Preferences.toAnnouncerSettings(): AnnouncerSettings {
        val defaults = AnnouncerSettings()
        return clamp(
            AnnouncerSettings(
                enabled = this[SettingsKeys.ANNOUNCER_ENABLED] ?: defaults.enabled,
                intervalMinutes = this[SettingsKeys.ANNOUNCER_INTERVAL] ?: defaults.intervalMinutes,
                alignToClock = this[SettingsKeys.ANNOUNCER_ALIGN] ?: defaults.alignToClock,
                voiceVolume = this[SettingsKeys.ANNOUNCER_VOICE_VOLUME] ?: defaults.voiceVolume,
                musicDuckLevel = this[SettingsKeys.ANNOUNCER_DUCK_LEVEL] ?: defaults.musicDuckLevel,
                voiceName = this[SettingsKeys.ANNOUNCER_VOICE_NAME],
            ),
        )
    }
}

private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default

internal object SettingsKeys {
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val APP_PALETTE = stringPreferencesKey("app_palette")
    val SONG_SORT = stringPreferencesKey("song_sort")
    val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
    val ANNOUNCER_ENABLED = booleanPreferencesKey("announcer_enabled")
    val ANNOUNCER_INTERVAL = intPreferencesKey("announcer_interval_min")
    val ANNOUNCER_ALIGN = booleanPreferencesKey("announcer_align")
    val ANNOUNCER_VOICE_VOLUME = floatPreferencesKey("announcer_voice_volume")
    val ANNOUNCER_DUCK_LEVEL = floatPreferencesKey("announcer_duck_level")
    val ANNOUNCER_VOICE_NAME = stringPreferencesKey("announcer_voice_name")
}