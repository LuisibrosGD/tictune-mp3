package app.tictune.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage

/** `ROW` para las filas y el mini‑player; `LARGE` para álbumes y el reproductor. */
enum class ArtworkStyle { ROW, LARGE }

/** Carátula con el marcador de nota debajo: se ve si no hay imagen o si no carga (SPEC §3.5). */
@Composable
fun Artwork(
    uri: String?,
    modifier: Modifier = Modifier,
    style: ArtworkStyle = ArtworkStyle.ROW,
    cornerRadius: Dp = 8.dp,
) {
    val colors = MaterialTheme.colorScheme
    val background = if (style == ArtworkStyle.ROW) colors.surfaceVariant else colors.primaryContainer
    val tint = if (style == ArtworkStyle.ROW) colors.onSurfaceVariant else colors.onPrimaryContainer
    PlaceholderBox(
        icon = Icons.Rounded.MusicNote,
        background = background,
        tint = tint,
        shape = RoundedCornerShape(cornerRadius),
        modifier = modifier,
        iconFraction = if (style == ArtworkStyle.ROW) 0.5f else 0.4f,
    ) {
        if (uri != null) {
            AsyncImage(
                model = uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun ArtistAvatar(modifier: Modifier = Modifier) {
    PlaceholderBox(
        icon = Icons.Rounded.Person,
        background = MaterialTheme.colorScheme.tertiaryContainer,
        tint = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = CircleShape,
        modifier = modifier,
    )
}

@Composable
fun PlaylistArtwork(modifier: Modifier = Modifier, cornerRadius: Dp = 8.dp) {
    PlaceholderBox(
        icon = Icons.AutoMirrored.Rounded.QueueMusic,
        background = MaterialTheme.colorScheme.primaryContainer,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(cornerRadius),
        modifier = modifier,
    )
}

@Composable
private fun PlaceholderBox(
    icon: ImageVector,
    background: Color,
    tint: Color,
    shape: Shape,
    modifier: Modifier = Modifier,
    iconFraction: Float = 0.5f,
    overlay: @Composable () -> Unit = {},
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.fillMaxSize(iconFraction),
        )
        overlay()
    }
}
