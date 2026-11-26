package app.tictune.core.fake

import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.TtsVoice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakeTimeAnnouncer : TimeAnnouncer {

    private val statusState = MutableStateFlow(AnnouncerStatus())
    private val voicesState = MutableStateFlow<List<TtsVoice>>(emptyList())

    override val status: StateFlow<AnnouncerStatus> = statusState.asStateFlow()
    override val voices: StateFlow<List<TtsVoice>> = voicesState.asStateFlow()

    override fun start() = Unit

    override fun stop() = Unit

    override suspend fun speakTest(): Boolean = true
}