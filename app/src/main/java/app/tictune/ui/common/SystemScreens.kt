package app.tictune.ui.common

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** Abre una pantalla del sistema; devuelve `false` si el teléfono no la tiene. */
fun Context.openSystemScreen(intent: Intent): Boolean = try {
    startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}
