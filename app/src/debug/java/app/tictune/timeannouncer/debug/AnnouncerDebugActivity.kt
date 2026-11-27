package app.tictune.timeannouncer.debug

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.tictune.core.contract.LibraryRepository
import app.tictune.core.contract.PlayerController
import app.tictune.core.contract.SettingsRepository
import app.tictune.core.contract.TimeAnnouncer
import app.tictune.core.model.AppSettings
import app.tictune.core.model.SongSort
import app.tictune.core.permissions.AudioPermission
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Second launcher icon of the debug build; it does not exist in release. */
@AndroidEntryPoint
class AnnouncerDebugActivity : ComponentActivity() {

    @Inject
    lateinit var playerController: PlayerController

    @Inject
    lateinit var libraryRepository: LibraryRepository

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var timeAnnouncer: TimeAnnouncer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val songsFlow = remember { libraryRepository.observeSongs(SongSort.TITLE) }
            val songs by songsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings(),
            )
            val status by timeAnnouncer.status.collectAsStateWithLifecycle()
            val voices by timeAnnouncer.voices.collectAsStateWithLifecycle()
            var hasPermission by remember { mutableStateOf(AudioPermission.isGranted(this)) }
            val permissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions(),
            ) {
                hasPermission = AudioPermission.isGranted(this)
                if (hasPermission) {
                    lifecycleScope.launch { libraryRepository.rescan() }
                }
            }

            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                Surface {
                    Box(Modifier.safeDrawingPadding()) {
                        AnnouncerDebugScreen(
                            player = playerController,
                            timeAnnouncer = timeAnnouncer,
                            settings = settings,
                            status = status,
                            voices = voices,
                            songs = songs,
                            hasPermission = hasPermission,
                            onRequestPermission = { permissionLauncher.launch(requiredPermissions()) },
                            onUpdateAnnouncer = { transform ->
                                lifecycleScope.launch {
                                    settingsRepository.updateAnnouncer(transform)
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    private fun requiredPermissions(): Array<String> = buildList {
        add(AudioPermission.audioPermission(Build.VERSION.SDK_INT))
        if (AudioPermission.needsNotificationPermission(Build.VERSION.SDK_INT)) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }.toTypedArray()
}
