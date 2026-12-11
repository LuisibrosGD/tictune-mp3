package app.tictune.ui.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.tictune.R
import app.tictune.ui.components.SheetOption

private val SleepOptions = listOf(15, 30, 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    minutesLeft: Int?,
    onStart: (Int) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(
                text = if (minutesLeft == null) {
                    stringResource(R.string.sleep_timer)
                } else {
                    stringResource(R.string.sleep_timer_left, minutesLeft)
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            SleepOptions.forEach { minutes ->
                SheetOption(
                    icon = Icons.Rounded.Bedtime,
                    label = stringResource(R.string.sleep_timer_minutes, minutes),
                    onClick = {
                        onStart(minutes)
                        onDismiss()
                    },
                )
            }
            if (minutesLeft != null) {
                SheetOption(
                    icon = Icons.Rounded.Close,
                    label = stringResource(R.string.sleep_timer_cancel),
                    onClick = {
                        onCancel()
                        onDismiss()
                    },
                )
            }
        }
    }
}
