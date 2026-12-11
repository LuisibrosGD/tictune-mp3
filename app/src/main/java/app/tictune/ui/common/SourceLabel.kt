package app.tictune.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.tictune.R
import app.tictune.core.model.QueueSource
import app.tictune.core.model.SourceKind

@Composable
fun sourceName(source: QueueSource): String = when (source.kind) {
    SourceKind.PLAYLIST, SourceKind.ALBUM, SourceKind.ARTIST -> source.name
    SourceKind.ALL_SONGS -> stringResource(R.string.source_all_songs)
    SourceKind.SEARCH -> stringResource(R.string.source_search)
    SourceKind.MOST_PLAYED -> stringResource(R.string.source_most_played)
    SourceKind.RECENT -> stringResource(R.string.source_recent)
}
