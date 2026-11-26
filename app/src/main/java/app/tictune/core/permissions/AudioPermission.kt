package app.tictune.core.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object AudioPermission {

    fun audioPermission(sdkInt: Int): String =
        if (sdkInt >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun needsNotificationPermission(sdkInt: Int): Boolean =
        sdkInt >= Build.VERSION_CODES.TIRAMISU

    fun isGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            audioPermission(Build.VERSION.SDK_INT),
        ) == PackageManager.PERMISSION_GRANTED
}