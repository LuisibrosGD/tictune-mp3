package app.tictune.player.debug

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
import app.tictune.core.model.SongSort
import app.tictune.core.permissions.AudioPermission
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

/** Second launcher icon of the debug build; it does not exist in release. */
@AndroidEntryPoint
class PlayerDebugActivity : ComponentActivity() {

    @Inject
    lateinit var playerController: PlayerController

    @Inject
    lateinit var libraryRepository: LibraryRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val songsFlow = remember { libraryRepository.observeSongs(SongSort.TITLE) }
            val songs by songsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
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
                        PlayerDebugScreen(
                            player = playerController,
                            songs = songs,
                            hasPermission = hasPermission,
                            onRequestPermission = { permissionLauncher.launch(requiredPermissions()) },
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
