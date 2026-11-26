package app.tictune.core.contract

import kotlinx.coroutines.flow.StateFlow

/** T2. Lo usa T3 dentro del mismo proceso (sin MediaController). */
interface PlaybackStatusSource {
    /** Igual a Player.isPlaying del ExoPlayer del servicio. false si el servicio no existe. */
    val isPlaying: StateFlow<Boolean>
}