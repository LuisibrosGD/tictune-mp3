package app.tictune.ui.player

import androidx.lifecycle.ViewModel
import app.tictune.core.contract.SleepTimer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SleepTimerViewModel @Inject constructor(private val sleepTimer: SleepTimer) : ViewModel() {
    val minutesLeft = sleepTimer.minutesLeft

    fun onStart(minutes: Int) = sleepTimer.start(minutes)

    fun onCancel() = sleepTimer.cancel()
}
