package app.tictune.library

import android.content.Context
import android.database.ContentObserver
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import app.tictune.core.di.IoDispatcher
import app.tictune.core.permissions.AudioPermission
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class MediaStoreDataSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : LibraryDataSource {

    @Suppress("DEPRECATION")
    private val storageRoot: String by lazy {
        Environment.getExternalStorageDirectory().absolutePath
    }

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val refreshes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val contentChanges: Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                trySend(Unit)
            }
        }
        context.contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            observer,
        )
        trySend(Unit)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private val tracks: Flow<List<LibraryTrack>> =
        merge(contentChanges, refreshes)
            .debounce(REFRESH_DEBOUNCE_MS)
            .conflate()
            .mapLatest { queryTracks() }
            .flowOn(ioDispatcher)
            .shareIn(scope, SharingStarted.WhileSubscribed(SUBSCRIBE_TIMEOUT_MS), replay = 1)

    override fun observeTracks(): Flow<List<LibraryTrack>> = tracks

    override suspend fun queryTracks(): List<LibraryTrack> {
        if (!AudioPermission.isGranted(context)) return emptyList()
        return withContext(ioDispatcher) {
            try {
                val cursor = context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    MediaStoreMapper.projection(Build.VERSION.SDK_INT),
                    MediaStoreMapper.selection,
                    null,
                    null,
                ) ?: return@withContext emptyList()
                cursor.use { MediaStoreMapper.read(it, storageRoot) }
            } catch (_: SecurityException) {
                emptyList()
            }
        }
    }

    override suspend fun rescan() {
        refreshes.emit(Unit)
        scanMusicFolder()
        refreshes.emit(Unit)
    }

    private suspend fun scanMusicFolder() {
        val paths = withContext(ioDispatcher) {
            @Suppress("DEPRECATION")
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
                .walkTopDown()
                .filter { it.isFile && it.extension.lowercase(Locale.ROOT) in AUDIO_EXTENSIONS }
                .map { it.absolutePath }
                .toList()
        }
        if (paths.isEmpty()) return
        withTimeoutOrNull(SCAN_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                val pending = AtomicInteger(paths.size)
                MediaScannerConnection.scanFile(context, paths.toTypedArray(), null) { _, _ ->
                    if (pending.decrementAndGet() == 0 && continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }
            }
        }
    }

    private companion object {
        const val SCAN_TIMEOUT_MS = 30_000L
        const val REFRESH_DEBOUNCE_MS = 300L
        const val SUBSCRIBE_TIMEOUT_MS = 5_000L
        val AUDIO_EXTENSIONS = setOf(
            "mp3",
            "m4a",
            "aac",
            "flac",
            "ogg",
            "opus",
            "wav",
            "wma",
            "amr",
            "3gp",
            "mka",
            "mid",
            "midi",
            "mp4",
        )
    }
}
