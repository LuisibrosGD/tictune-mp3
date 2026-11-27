package app.tictune.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tictune.R
import app.tictune.ui.common.AnnouncerIndicator
import app.tictune.ui.common.formatClockTime

/** Indicador del reloj del reproductor (P9, CA-9.5). */
@Composable
fun ClockChip(indicator: AnnouncerIndicator, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (indicator) {
        is AnnouncerIndicator.Next -> colors.secondaryContainer to colors.onSecondaryContainer
        AnnouncerIndicator.Paused,
        AnnouncerIndicator.Off,
        -> colors.surfaceContainerHigh to colors.onSurfaceVariant
        AnnouncerIndicator.MissingVoice -> colors.errorContainer to colors.onErrorContainer
    }
    val text = when (indicator) {
        is AnnouncerIndicator.Next -> stringResource(R.string.clock_next, formatClockTime(indicator.at))
        AnnouncerIndicator.Paused -> stringResource(R.string.clock_paused)
        AnnouncerIndicator.Off -> stringResource(R.string.clock_off)
        AnnouncerIndicator.MissingVoice -> stringResource(R.string.clock_missing_voice)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = container,
        contentColor = content,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
