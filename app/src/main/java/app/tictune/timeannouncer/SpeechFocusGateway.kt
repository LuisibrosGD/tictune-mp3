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
    /**
     * Pide el foco transitorio con ducking. [onFocusLost] se llama si otra app se queda con el
     * foco mientras hablamos (una llamada, otro reproductor): la frase debe cortarse.
     */
    fun requestTransientDuck(onFocusLost: () -> Unit): Boolean
    fun abandon()
}

@Singleton
class AudioManagerSpeechFocusGateway @Inject constructor(
    @ApplicationContext context: Context,
) : SpeechFocusGateway {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var onFocusLost: (() -> Unit)? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> onFocusLost?.invoke()
        }
    }

    private val focusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
            .build()
    }

    override fun requestTransientDuck(onFocusLost: () -> Unit): Boolean {
        this.onFocusLost = onFocusLost
        return audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    override fun abandon() {
        onFocusLost = null
        audioManager.abandonAudioFocusRequest(focusRequest)
    }
}
