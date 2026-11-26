package app.tictune.core.contract

import app.tictune.core.model.AnnouncerStatus
import app.tictune.core.model.TtsVoice
import kotlinx.coroutines.flow.StateFlow

/** T3. Singleton. PlaybackService (T2) llama start() en onCreate y stop() en onDestroy. */
interface TimeAnnouncer {
    val status: StateFlow<AnnouncerStatus>
    val voices: StateFlow<List<TtsVoice>>          // solo voces en español del motor
    fun start()
    fun stop()
    /** Dice la hora actual con los ajustes actuales, aunque no suene música ni esté activado.
     *  Devuelve false si el TTS no está listo. */
    suspend fun speakTest(): Boolean
}