package app.tictune.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SAMPLE_SIZE = 32

/**
 * Color que representa a una imagen: la media de sus píxeles ARGB, pesando más los vivos para que
 * un borde negro o blanco no lo deje gris. Null si no hay píxeles opacos.
 */
fun dominantColor(pixels: IntArray): Color? {
    var red = 0.0
    var green = 0.0
    var blue = 0.0
    var total = 0.0
    for (pixel in pixels) {
        if (pixel ushr 24 < 128) continue
        val r = pixel shr 16 and 0xFF
        val g = pixel shr 8 and 0xFF
        val b = pixel and 0xFF
        val weight = 1.0 + (maxOf(r, g, b) - minOf(r, g, b)) / 16.0
        red += r * weight
        green += g * weight
        blue += b * weight
        total += weight
    }
    if (total == 0.0) return null
    return Color((red / total).toInt(), (green / total).toInt(), (blue / total).toInt())
}

/** El color de la carátula, o null mientras carga o si la canción no tiene. */
@Composable
fun rememberArtworkColor(uri: String?): Color? {
    val context = LocalContext.current
    val color by produceState<Color?>(null, uri) {
        value = if (uri == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                try {
                    val request = ImageRequest.Builder(context)
                        .data(uri)
                        .size(SAMPLE_SIZE)
                        .allowHardware(false)
                        .build()
                    val result = SingletonImageLoader.get(context).execute(request)
                    (result as? SuccessResult)?.image?.toBitmap()?.let { bitmap ->
                        val pixels = IntArray(bitmap.width * bitmap.height)
                        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                        dominantColor(pixels)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Una imagen rota deja el fondo del tema.
                    null
                }
            }
        }
    }
    return color
}
