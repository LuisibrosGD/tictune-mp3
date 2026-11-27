package app.tictune.timeannouncer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Foco de audio de la frase, separado del de T2: una petición `GAIN_TRANSIENT_MAY_DUCK` con
 * atributos de voz hace que el `AudioFocusController` del player reciba `LOSS_TRANSIENT_CAN_DUCK`
 * y baje la música; al abandonarla recibe `GAIN` y la sube (SPEC §3.5).
 */
interface SpeechFocusGateway {
    fun requestTransientDuck(): Boolean
    fun abandon()
}

@Singleton
class AudioManagerSpeechFocusGateway @Inject constructor(
    @ApplicationContext context: Context,
) : SpeechFocusGateway {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val focusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener({ }, mainHandler)
            .build()
    }

    override fun requestTransientDuck(): Boolean =
        audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED

    override fun abandon() {
        audioManager.abandonAudioFocusRequest(focusRequest)
    }
}
