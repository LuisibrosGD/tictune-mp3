package app.tictune.ui.permissions

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.tictune.R
import app.tictune.ui.preview.TicTunePreview

@Composable
fun PermissionsScreen(
    denied: Boolean,
    canAskAgain: Boolean,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Illustration()
            Text(
                text = stringResource(
                    if (denied) R.string.permissions_denied else R.string.permissions_title,
                ),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            if (denied) {
                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    WideButton(R.string.permissions_open_settings, onOpenSettings)
                    // Solo si el sistema todavía muestra el diálogo (SPEC §4.2, P1).
                    if (canAskAgain) {
                        OutlinedButton(
                            onClick = onAllow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text(stringResource(R.string.permissions_retry))
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(R.string.permissions_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                WideButton(R.string.permissions_allow, onAllow)
            }
        }
    }
}

@Composable
private fun Illustration() {
    Box(
        modifier = Modifier
            .size(160.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(80.dp),
        )
    }
}

@Composable
private fun WideButton(label: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
    ) {
        Text(stringResource(label))
    }
}

@PreviewLightDark
@Composable
private fun PermissionsPreview() = TicTunePreview {
    PermissionsScreen(denied = false, canAskAgain = false, onAllow = {}, onOpenSettings = {})
}

@PreviewLightDark
@Composable
private fun PermissionsDeniedPreview() = TicTunePreview {
    PermissionsScreen(denied = true, canAskAgain = true, onAllow = {}, onOpenSettings = {})
}
