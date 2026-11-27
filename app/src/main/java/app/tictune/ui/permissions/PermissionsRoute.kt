package app.tictune.ui.permissions

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.core.permissions.AudioPermission
import app.tictune.ui.common.openSystemScreen

/**
 * P1. [onPermissionGranted] se llama una sola vez, cuando ya hay permiso de audio y se ha
 * respondido a la petición de notificaciones.
 */
@SuppressLint("InlinedApi")
@Composable
fun PermissionsRoute(
    onPermissionGranted: () -> Unit,
    viewModel: PermissionsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val audioPermission = AudioPermission.audioPermission(Build.VERSION.SDK_INT)

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onNotificationsResult()
    }
    val audioLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onAudioResult(
            granted = granted,
            needsNotifications = AudioPermission.needsNotificationPermission(Build.VERSION.SDK_INT),
            canAskAgain = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, audioPermission),
        )
    }
    val requestAudio = {
        viewModel.onAudioRequested()
        audioLauncher.launch(audioPermission)
    }

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume(AudioPermission.isGranted(context))
        onPauseOrDispose {}
    }
    LaunchedEffect(state.step) {
        when (state.step) {
            // Solo se pide en API 33+, que es donde existe el permiso.
            PermissionStep.ASK_NOTIFICATIONS -> {
                viewModel.onNotificationsRequested()
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            PermissionStep.DONE -> onPermissionGranted()
            PermissionStep.IDLE,
            PermissionStep.REQUESTING_AUDIO,
            PermissionStep.WAITING_NOTIFICATIONS,
            -> Unit
        }
    }

    PermissionsScreen(
        denied = state.denied,
        canAskAgain = state.canAskAgain,
        onAllow = requestAudio,
        onOpenSettings = {
            context.openSystemScreen(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ),
            )
        },
    )
}
