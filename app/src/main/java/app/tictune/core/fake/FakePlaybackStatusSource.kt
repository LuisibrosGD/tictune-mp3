package app.tictune.core.fake

import app.tictune.core.contract.PlaybackStatusSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakePlaybackStatusSource : PlaybackStatusSource {

    private val playing = MutableStateFlow(false)

    override val isPlaying: StateFlow<Boolean> = playing.asStateFlow()

    fun setPlaying(value: Boolean) {
        playing.value = value
    }
}