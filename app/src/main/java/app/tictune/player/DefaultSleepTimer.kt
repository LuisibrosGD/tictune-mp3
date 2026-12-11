package app.tictune.player

import app.tictune.core.contract.PlayerController
import app.tictune.core.contract.SleepTimer
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Singleton
class DefaultSleepTimer(
    private val playerController: PlayerController,
    dispatcher: CoroutineDispatcher,
) : SleepTimer {

    @Inject
    constructor(playerController: PlayerController) : this(playerController, Dispatchers.Main)

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private var countdown: Job? = null

    private val _minutesLeft = MutableStateFlow<Int?>(null)
    override val minutesLeft: StateFlow<Int?> = _minutesLeft.asStateFlow()

    override fun start(minutes: Int) {
        countdown?.cancel()
        if (minutes <= 0) {
            _minutesLeft.value = null
            return
        }
        _minutesLeft.value = minutes
        countdown = scope.launch {
            for (left in minutes downTo 1) {
                _minutesLeft.value = left
                delay(MINUTE_MS)
            }
            _minutesLeft.value = null
            // Con el servicio ya cerrado no hay nada sonando, y no hay que reconectarlo.
            if (playerController.playbackState.value.isPlaying) playerController.pause()
        }
    }

    override fun cancel() {
        countdown?.cancel()
        countdown = null
        _minutesLeft.value = null
    }

    private companion object {
        const val MINUTE_MS = 60_000L
    }
}
