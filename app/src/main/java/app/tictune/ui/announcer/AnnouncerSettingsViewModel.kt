package app.tictune.ui.announcer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.model.AnnouncerSettings
import app.tictune.core.model.TtsVoice
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.common.announcerIndicators
import app.tictune.ui.common.asUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface AnnouncerSettingsUiState {
    data object Loading : AnnouncerSettingsUiState
    data class Content(
        val settings: AnnouncerSettings,
        val voices: List<TtsVoice>,
        val indicator: AnnouncerIndicator,
    ) : AnnouncerSettingsUiState {
        /**
         * Sin voz en español, o con el motor en error: aviso con «Instalar voz» y sin «Probar»
         * (CA-11.4). Sale del indicador para que P9 y P11 digan lo mismo.
         */
        val missingVoice: Boolean get() = indicator == AnnouncerIndicator.MissingVoice
    }
}

@HiltViewModel
class AnnouncerSettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val timeAnnouncer: TimeAnnouncer,
) : ViewModel() {

    val uiState: StateFlow<AnnouncerSettingsUiState> = combine(
        settingsRepository.settings,
        announcerIndicators(settingsRepository.settings, timeAnnouncer.status),
        timeAnnouncer.voices,
    ) { settings, indicator, voices ->
        AnnouncerSettingsUiState.Content(
            settings = settings.announcer,
            voices = voices,
            indicator = indicator,
        )
    }.asUiState(viewModelScope, AnnouncerSettingsUiState.Loading)

    private val failedTests = Channel<Unit>(Channel.BUFFERED)
    val testFailed: Flow<Unit> = failedTests.receiveAsFlow()

    fun onEnabledChange(enabled: Boolean) = update { it.copy(enabled = enabled) }

    fun onIntervalChange(minutes: Int) = update { it.copy(intervalMinutes = minutes) }

    fun onAlignChange(align: Boolean) = update { it.copy(alignToClock = align) }

    fun onVoiceVolumeChange(volume: Float) = update { it.copy(voiceVolume = volume) }

    fun onDuckLevelChange(level: Float) = update { it.copy(musicDuckLevel = level) }

    fun onVoiceSelected(name: String?) = update { it.copy(voiceName = name) }

    fun onTest() {
        viewModelScope.launch {
            if (!timeAnnouncer.speakTest()) failedTests.send(Unit)
        }
    }

    private fun update(transform: (AnnouncerSettings) -> AnnouncerSettings) {
        viewModelScope.launch { settingsRepository.updateAnnouncer(transform) }
    }
}
