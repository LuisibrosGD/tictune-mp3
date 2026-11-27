package app.tictune.timeannouncer

import android.media.AudioAttributes
import android.media.AudioManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** La petición de foco real de la frase (SPEC §3.5) y qué cambios de foco la cortan. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpeechFocusGatewayTest {

    private val context = RuntimeEnvironment.getApplication()
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val gateway = AudioManagerSpeechFocusGateway(context)
    private var cuts = 0

    private fun lastRequest() = shadowOf(audioManager).lastAudioFocusRequest

    private fun systemSends(change: Int) {
        lastRequest().listener.onAudioFocusChange(change)
    }

    @Test
    fun `pide foco transitorio con ducking y atributos de voz`() {
        assertTrue(gateway.requestTransientDuck { cuts++ })

        val request = lastRequest().audioFocusRequest
        assertEquals(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK, request.focusGain)
        assertEquals(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE, request.audioAttributes.usage)
        assertEquals(AudioAttributes.CONTENT_TYPE_SPEECH, request.audioAttributes.contentType)
    }

    @Test
    fun `perder el foco del todo o por un rato corta la frase`() {
        gateway.requestTransientDuck { cuts++ }

        systemSends(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        systemSends(AudioManager.AUDIOFOCUS_LOSS)

        assertEquals(2, cuts)
    }

    @Test
    fun `una atenuacion o recuperar el foco no cortan la frase`() {
        gateway.requestTransientDuck { cuts++ }

        systemSends(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        systemSends(AudioManager.AUDIOFOCUS_GAIN)

        assertEquals(0, cuts)
    }

    @Test
    fun `tras abandonar el foco un aviso tardio no corta nada`() {
        gateway.requestTransientDuck { cuts++ }
        val listener = lastRequest().listener

        gateway.abandon()
        listener.onAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)

        assertEquals(0, cuts)
    }
}
