package app.tictune.core.fake

import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.TtsState
import app.tictune.core.model.TtsVoice
import java.time.LocalDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakeTimeAnnouncer : TimeAnnouncer {

    private val statusState = MutableStateFlow(AnnouncerStatus(ttsState = TtsState.READY))
    private val voicesState = MutableStateFlow(
        listOf(
            TtsVoice(name = "es-es-x-eef-local", label = "Español (España)", requiresNetwork = false),
            TtsVoice(name = "es-us-x-sfb-network", label = "Español (EE. UU.)", requiresNetwork = true),
        ),
    )

    override val status: StateFlow<AnnouncerStatus> = statusState.asStateFlow()
    override val voices: StateFlow<List<TtsVoice>> = voicesState.asStateFlow()

    override fun start() = Unit

    override fun stop() = Unit

    override suspend fun speakTest(): Boolean = statusState.value.ttsState == TtsState.READY

    fun setTtsState(state: TtsState) {
        statusState.update { it.copy(ttsState = state) }
    }

    fun setVoices(voices: List<TtsVoice>) {
        voicesState.value = voices
    }

    fun setEnabled(enabled: Boolean) {
        statusState.update { it.copy(enabled = enabled) }
    }

    fun setPlaying(isPlaying: Boolean) {
        statusState.update { it.copy(isPlaying = isPlaying) }
    }

    fun setNextAnnouncementAt(at: LocalDateTime?) {
        statusState.update { it.copy(nextAnnouncementAt = at) }
    }
}
