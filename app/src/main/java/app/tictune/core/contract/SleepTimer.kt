package app.tictune.core.contract

import kotlinx.coroutines.flow.StateFlow

/** Pausa la música pasado un tiempo. Vive en el proceso: sigue con la app cerrada mientras suena. */
interface SleepTimer {
    /** Minutos que faltan, o null si está apagado. */
    val minutesLeft: StateFlow<Int?>

    /** Arranca (o reinicia) la cuenta atrás. */
    fun start(minutes: Int)

    fun cancel()
}
