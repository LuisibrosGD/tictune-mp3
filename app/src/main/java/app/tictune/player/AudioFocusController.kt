package app.tictune.player

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import app.tictune.core.contract.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

interface AudioFocusGateway {
    fun requestFocus(listener: (Int) -> Unit): Int
    fun abandonFocus()
}

interface AudioFocusTarget {
    fun isActivelyPlaying(): Boolean
    fun pauseFromFocus()
    fun resumeFromFocus()
    fun setDuckGain(gain: Float)
}

class AndroidAudioFocusGateway @Inject constructor(
    @ApplicationContext context: Context,
) : AudioFocusGateway {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentListener: ((Int) -> Unit)? = null

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        currentListener?.invoke(focusChange)
    }

    private val focusRequest: AudioFocusRequest by lazy {
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            // SPEC §3.5: system must not auto-duck; deliver LOSS_TRANSIENT_CAN_DUCK so we duck ourselves
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
            .build()
    }

    override fun requestFocus(listener: (Int) -> Unit): Int {
        currentListener = listener
        return audioManager.requestAudioFocus(focusRequest)
    }

    override fun abandonFocus() {
        audioManager.abandonAudioFocusRequest(focusRequest)
        currentListener = null
    }
}

/**
 * Single process-wide owner of Android audio focus and ducking gain line.
 * Keeps ducking strictly on its own gain multiplier (`player.volume`), never touching system volume.
 */
class AudioFocusController(
    private val audioFocusGateway: AudioFocusGateway,
    settingsRepository: SettingsRepository,
    private val scope: CoroutineScope,
    private val rampDurationMs: Long = DEFAULT_RAMP_DURATION_MS,
) {
    var hasFocus: Boolean = false
        private set

    private var target: AudioFocusTarget? = null
    private var resumeOnFocusGain: Boolean = false
    private var isDucked: Boolean = false
    private var currentDuckLevel: Float = DEFAULT_DUCK_LEVEL
    private var currentGain: Float = FULL_GAIN
    private var rampJob: Job? = null

    init {
        scope.launch {
            settingsRepository.settings.collectLatest { appSettings ->
                currentDuckLevel = appSettings.announcer.musicDuckLevel.coerceIn(0.1f, 0.8f)
                if (isDucked) {
                    applyGainImmediate(currentDuckLevel)
                }
            }
        }
    }

    fun attachTarget(target: AudioFocusTarget) {
        this.target = target
        target.setDuckGain(currentGain)
    }

    fun detachTarget() {
        rampJob?.cancel()
        rampJob = null
        target = null
    }

    fun requestFocus(): Boolean {
        if (hasFocus) return true
        val result = audioFocusGateway.requestFocus(::onAudioFocusChange)
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (hasFocus) {
            resumeOnFocusGain = false
            isDucked = false
            applyGainImmediate(FULL_GAIN)
        }
        return hasFocus
    }

    fun abandonFocus() {
        rampJob?.cancel()
        rampJob = null
        hasFocus = false
        resumeOnFocusGain = false
        isDucked = false
        applyGainImmediate(FULL_GAIN)
        audioFocusGateway.abandonFocus()
    }

    fun onUserPause() {
        resumeOnFocusGain = false
    }

    fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasFocus = false
                resumeOnFocusGain = false
                isDucked = false
                target?.pauseFromFocus()
                applyGainImmediate(FULL_GAIN)
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasFocus = false
                resumeOnFocusGain = target?.isActivelyPlaying() == true
                isDucked = false
                target?.pauseFromFocus()
            }

            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                isDucked = true
                rampGainTo(currentDuckLevel)
            }

            AudioManager.AUDIOFOCUS_GAIN -> {
                hasFocus = true
                isDucked = false
                rampGainTo(FULL_GAIN)
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    target?.resumeFromFocus()
                }
            }
        }
    }

    private fun applyGainImmediate(gain: Float) {
        rampJob?.cancel()
        rampJob = null
        currentGain = gain
        target?.setDuckGain(gain)
    }

    private fun rampGainTo(targetGain: Float) {
        rampJob?.cancel()
        if (rampDurationMs <= 0L) {
            applyGainImmediate(targetGain)
            return
        }
        val startGain = currentGain
        if (startGain == targetGain) {
            target?.setDuckGain(targetGain)
            return
        }
        val steps = RAMP_STEPS.coerceAtMost(rampDurationMs.toInt()).coerceAtLeast(1)
        val stepDelayMs = (rampDurationMs / steps).coerceAtLeast(1L)
        rampJob = scope.launch {
            for (step in 1..steps) {
                val fraction = step.toFloat() / steps.toFloat()
                val interpolated = startGain + (targetGain - startGain) * fraction
                val rounded = (interpolated * 1000f).roundToInt() / 1000f
                currentGain = rounded
                target?.setDuckGain(rounded)
                if (step < steps) {
                    delay(stepDelayMs)
                }
            }
            currentGain = targetGain
            target?.setDuckGain(targetGain)
        }
    }

    companion object {
        const val DEFAULT_RAMP_DURATION_MS = 200L
        private const val RAMP_STEPS = 10
        private const val FULL_GAIN = 1.0f
        private const val DEFAULT_DUCK_LEVEL = 0.3f
    }
}
