package app.tictune.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tictune.R
import app.tictune.ui.components.BackTopBar
import app.tictune.ui.components.EmptyState
import app.tictune.ui.components.LoadingState
import app.tictune.ui.preview.TicTunePreview

@Composable
fun ExcludedFoldersRoute(
    onBack: () -> Unit,
    viewModel: ExcludedFoldersViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ExcludedFoldersScreen(state, onBack, viewModel::onFolderToggle)
}

@Composable
fun ExcludedFoldersScreen(
    state: ExcludedFoldersUiState,
    onBack: () -> Unit,
    onFolderToggle: (String) -> Unit,
) {
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.settings_excluded_folders), onBack) },
    ) { padding ->
        val modifier = Modifier
            .fillMaxSize()
            .padding(padding)
        when {
            state !is ExcludedFoldersUiState.Content -> LoadingState(modifier)
            state.folders.isEmpty() -> EmptyState(
                icon = Icons.Rounded.Folder,
                title = stringResource(R.string.folders_empty),
                modifier = modifier,
            )
            else -> LazyColumn(modifier) {
                item(key = "help") {
                    Text(
                        text = stringResource(R.string.folders_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                items(state.folders, key = FolderItem::path) { folder ->
                    FolderRow(folder, onToggle = { onFolderToggle(folder.path) })
                }
            }
        }
    }
}

@Composable
private fun FolderRow(folder: FolderItem, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = folder.excluded, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = folder.excluded, onCheckedChange = null)
        Text(
            text = folder.path.trimEnd('/'),
            style = MaterialTheme.typography.bodyLarge,
            color = if (folder.excluded) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@PreviewLightDark
@Composable
private fun ExcludedFoldersPreview() = TicTunePreview {
    ExcludedFoldersScreen(
        state = ExcludedFoldersUiState.Content(
            listOf(FolderItem("Music/Costa Verde/", false), FolderItem("Music/Notas de voz/", true)),
        ),
        onBack = {},
        onFolderToggle = {},
    )
}
