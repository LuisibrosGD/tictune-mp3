package app.tictune.core.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import app.tictune.core.model.AppPalette
import app.tictune.core.model.SongSort
import app.tictune.core.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DataStoreSettingsRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var dataStore: DataStore<Preferences>
    private lateinit var repository: DataStoreSettingsRepository

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        dataStore = PreferenceDataStoreFactory.createWithPath(scope = scope) {
            tempFolder.root.resolve("settings.preferences_pb").absolutePath.toPath()
        }
        repository = DataStoreSettingsRepository(dataStore)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `defaults coinciden con SPEC 5_4`() = runTest {
        val settings = repository.settings.first()

        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(AppPalette.COBRE, settings.palette)
        assertEquals(SongSort.TITLE, settings.songSort)
        assertTrue(settings.excludedFolders.isEmpty())
        assertEquals(false, settings.announcer.enabled)
        assertEquals(30, settings.announcer.intervalMinutes)
        assertEquals(true, settings.announcer.alignToClock)
        assertEquals(1.0f, settings.announcer.voiceVolume, 0.0001f)
        assertEquals(0.3f, settings.announcer.musicDuckLevel, 0.0001f)
        assertEquals(null, settings.announcer.voiceName)
    }

    @Test
    fun `setPalette persiste y por defecto es COBRE`() = runTest {
        repository.setPalette(AppPalette.INDIGO)

        assertEquals(AppPalette.INDIGO, repository.settings.first().palette)
        assertEquals(AppPalette.INDIGO, DataStoreSettingsRepository(dataStore).settings.first().palette)
    }

    @Test
    fun `setters basicos persisten`() = runTest {
        repository.setThemeMode(ThemeMode.DARK)
        repository.setSongSort(SongSort.ARTIST)
        repository.setExcludedFolders(setOf("Music/Podcasts/", "Music/Rock/"))

        val settings = repository.settings.first()
        assertEquals(ThemeMode.DARK, settings.themeMode)
        assertEquals(SongSort.ARTIST, settings.songSort)
        assertEquals(setOf("Music/Podcasts/", "Music/Rock/"), settings.excludedFolders)
    }

    @Test
    fun `updateAnnouncer recorta intervalo volumen y ducking`() = runTest {
        repository.updateAnnouncer {
            it.copy(intervalMinutes = 0, voiceVolume = 2.0f, musicDuckLevel = 0.0f)
        }
        val clampedLow = repository.settings.first().announcer
        assertEquals(1, clampedLow.intervalMinutes)
        assertEquals(1.0f, clampedLow.voiceVolume, 0.0001f)
        assertEquals(0.1f, clampedLow.musicDuckLevel, 0.0001f)

        repository.updateAnnouncer {
            it.copy(intervalMinutes = 999, voiceVolume = 0.0f, musicDuckLevel = 0.95f)
        }
        val clampedHigh = repository.settings.first().announcer
        assertEquals(180, clampedHigh.intervalMinutes)
        assertEquals(0.1f, clampedHigh.voiceVolume, 0.0001f)
        assertEquals(0.8f, clampedHigh.musicDuckLevel, 0.0001f)
    }

    @Test
    fun `updateAnnouncer conserva enabled align y voz`() = runTest {
        repository.updateAnnouncer {
            it.copy(enabled = true, alignToClock = false, voiceName = "es-pe-x-voice")
        }

        val announcer = repository.settings.first().announcer
        assertEquals(true, announcer.enabled)
        assertEquals(false, announcer.alignToClock)
        assertEquals("es-pe-x-voice", announcer.voiceName)

        repository.updateAnnouncer { it.copy(voiceName = null) }
        assertEquals(null, repository.settings.first().announcer.voiceName)
    }

    @Test
    fun `valores guardados fuera de rango se recortan al leer`() = runTest {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.ANNOUNCER_INTERVAL] = 999
            prefs[SettingsKeys.ANNOUNCER_VOICE_VOLUME] = 3.0f
            prefs[SettingsKeys.ANNOUNCER_DUCK_LEVEL] = 0.0f
        }
        val high = repository.settings.first().announcer
        assertEquals(180, high.intervalMinutes)
        assertEquals(1.0f, high.voiceVolume, 0.0001f)
        assertEquals(0.1f, high.musicDuckLevel, 0.0001f)

        dataStore.edit { prefs ->
            prefs[SettingsKeys.ANNOUNCER_INTERVAL] = 0
            prefs[SettingsKeys.ANNOUNCER_VOICE_VOLUME] = -1.0f
            prefs[SettingsKeys.ANNOUNCER_DUCK_LEVEL] = 0.95f
        }
        val low = repository.settings.first().announcer
        assertEquals(1, low.intervalMinutes)
        assertEquals(0.1f, low.voiceVolume, 0.0001f)
        assertEquals(0.8f, low.musicDuckLevel, 0.0001f)

        dataStore.edit { prefs -> prefs[SettingsKeys.ANNOUNCER_INTERVAL] = -15 }
        assertEquals(1, repository.settings.first().announcer.intervalMinutes)
    }

    @Test
    fun `el intervalo de 1 minuto y los intermedios se guardan tal cual`() = runTest {
        listOf(1, 2, 7, 179, 180).forEach { minutes ->
            repository.updateAnnouncer { it.copy(intervalMinutes = minutes) }

            assertEquals(minutes, repository.settings.first().announcer.intervalMinutes)
        }
    }

    @Test
    fun `valores desconocidos caen a los defectos`() = runTest {
        dataStore.edit { prefs ->
            prefs[SettingsKeys.THEME_MODE] = "NEON"
            prefs[SettingsKeys.APP_PALETTE] = "TURQUESA"
            prefs[SettingsKeys.SONG_SORT] = "RANDOM"
        }

        val settings = repository.settings.first()
        assertEquals(ThemeMode.SYSTEM, settings.themeMode)
        assertEquals(AppPalette.COBRE, settings.palette)
        assertEquals(SongSort.TITLE, settings.songSort)
    }
}