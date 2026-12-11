package app.tictune

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.model.AppSettings
import app.tictune.player.PlayHistory
import app.tictune.player.PlaybackEngine
import app.tictune.player.PlaybackMemory
import app.tictune.ui.TicTuneApp
import app.tictune.ui.theme.TicTuneTheme
import app.tictune.ui.theme.resolveDarkTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var playbackMemory: PlaybackMemory

    @Inject
    lateinit var playHistory: PlayHistory

    private val openPlayerRequests = Channel<Unit>(Channel.CONFLATED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Al recrearse, o al abrirse desde recientes, la intención de la notificación ya se atendió.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) {
            requestPlayerIfAsked(intent)
        }
        val openPlayer = openPlayerRequests.receiveAsFlow()
        var settingsLoaded = false
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle<AppSettings?>(
                initialValue = null,
            )
            val loaded = settings ?: return@setContent
            SideEffect { settingsLoaded = true }
            val dark = resolveDarkTheme(loaded.themeMode)
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose {}
            }
            TicTuneTheme(
                palette = loaded.palette,
                themeMode = loaded.themeMode,
            ) {
                TicTuneApp(openPlayerRequests = openPlayer)
            }
        }
        holdFirstFrameUntil { settingsLoaded }
    }

    override fun onStart() {
        super.onStart()
        playbackMemory.start()
        playHistory.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestPlayerIfAsked(intent)
    }

    private fun requestPlayerIfAsked(intent: Intent) {
        if (intent.getBooleanExtra(PlaybackEngine.EXTRA_OPEN_PLAYER, false)) {
            openPlayerRequests.trySend(Unit)
        }
    }

    /** No se pinta nada hasta conocer el tema elegido, para que no se vea antes otro. */
    private fun holdFirstFrameUntil(ready: () -> Boolean) {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!ready()) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
    }
}
