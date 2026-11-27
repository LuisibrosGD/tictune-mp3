package app.tictune.ui.preview

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import app.tictune.core.fake.FakeLibraryRepository
import app.tictune.core.fake.FakePlaylistRepository
import app.tictune.core.model.Album
import app.tictune.core.model.AppPalette
import app.tictune.core.model.Artist
import app.tictune.core.model.Playlist
import app.tictune.core.model.Song
import app.tictune.core.model.SongSort
import app.tictune.core.model.ThemeMode
import app.tictune.ui.theme.TicTuneTheme
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** Tema Cobre en claro u oscuro según la preview. */
@Composable
internal fun TicTunePreview(content: @Composable () -> Unit) {
    TicTuneTheme(palette = AppPalette.COBRE, themeMode = ThemeMode.SYSTEM) {
        Surface(content = content)
    }
}

/** Datos de ejemplo de `core/fake` para las previews. */
internal object PreviewData {
    private val library = FakeLibraryRepository()

    val songs: List<Song> = library.observeSongs(SongSort.TITLE).current()
    val albums: List<Album> = library.observeAlbums().current()
    val artists: List<Artist> = library.observeArtists().current()
    val playlists: List<Playlist> = FakePlaylistRepository(library).observePlaylists().current()

    /** Los flujos de los fakes ya tienen valor: la primera lectura nunca llega a suspender. */
    private fun <T : Any> Flow<T>.current(): T {
        var value: Result<T>? = null
        suspend { first() }.startCoroutine(Continuation(EmptyCoroutineContext) { value = it })
        return checkNotNull(value).getOrThrow()
    }
}
