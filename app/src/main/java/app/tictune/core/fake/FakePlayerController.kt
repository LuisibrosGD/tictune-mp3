package app.tictune.core.fake

import app.tictune.core.contract.PlayerController
import app.tictune.core.model.PlaybackState
import app.tictune.core.model.QueueEntry
import app.tictune.core.model.QueueSource
import app.tictune.core.model.RepeatMode
import app.tictune.core.model.Song
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class FakePlayerController : PlayerController {

    private val queueState = MutableStateFlow<List<QueueEntry>>(emptyList())
    private val playbackStateState = MutableStateFlow(PlaybackState())

    override val playbackState: StateFlow<PlaybackState> = playbackStateState.asStateFlow()
    override val queue: StateFlow<List<QueueEntry>> = queueState.asStateFlow()

    override fun playSongs(
        songs: List<Song>,
        startIndex: Int,
        shuffle: Boolean,
        keepShuffle: Boolean,
        source: QueueSource?,
    ) {
        if (songs.isEmpty()) {
            queueState.value = emptyList()
            playbackStateState.value = PlaybackState()
            return
        }
        val shuffleMode = if (keepShuffle) playbackStateState.value.shuffleEnabled else shuffle
        val randomStart = shuffle && !keepShuffle
        val ordered = if (randomStart) songs.shuffled() else songs
        queueState.value = ordered.map { QueueEntry(UUID.randomUUID().toString(), it) }
        val index = if (randomStart) 0 else startIndex.coerceIn(0, ordered.lastIndex)
        playbackStateState.update { it.copy(shuffleEnabled = shuffleMode, source = source) }
        publish(index, isPlaying = true)
    }

    override fun restoreQueue(
        songs: List<Song>,
        startIndex: Int,
        positionMs: Long,
        shuffle: Boolean,
        repeatMode: RepeatMode,
        source: QueueSource?,
    ) {
        if (songs.isEmpty() || queueState.value.isNotEmpty()) return
        queueState.value = songs.map { QueueEntry(UUID.randomUUID().toString(), it) }
        playbackStateState.update { it.copy(shuffleEnabled = shuffle, repeatMode = repeatMode, source = source) }
        publish(startIndex.coerceIn(0, songs.lastIndex), isPlaying = false)
        playbackStateState.update { it.copy(positionMs = positionMs) }
    }

    override fun play() {
        if (playbackStateState.value.currentSong != null) {
            playbackStateState.update { it.copy(isPlaying = true) }
        }
    }

    override fun pause() {
        playbackStateState.update { it.copy(isPlaying = false) }
    }

    override fun togglePlayPause() {
        val state = playbackStateState.value
        if (state.currentSong == null) return
        playbackStateState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    override fun skipToNext() {
        val state = playbackStateState.value
        val lastIndex = queueState.value.lastIndex
        when {
            state.currentIndex < lastIndex -> publish(state.currentIndex + 1, isPlaying = true)
            state.repeatMode == RepeatMode.ALL -> publish(0, isPlaying = true)
            else -> pause()
        }
    }

    override fun skipToPrevious() {
        val state = playbackStateState.value
        if (state.positionMs > 3_000L) {
            seekTo(0)
        } else if (state.currentIndex > 0) {
            publish(state.currentIndex - 1, isPlaying = true)
        } else {
            seekTo(0)
        }
    }

    override fun seekTo(positionMs: Long) {
        playbackStateState.update {
            it.copy(positionMs = positionMs.coerceIn(0, it.durationMs))
        }
    }

    override fun skipToQueueIndex(index: Int) {
        if (queueState.value.isEmpty()) return
        publish(index.coerceIn(0, queueState.value.lastIndex), isPlaying = true)
    }

    override fun setShuffleEnabled(enabled: Boolean) {
        playbackStateState.update { it.copy(shuffleEnabled = enabled) }
    }

    override fun setRepeatMode(mode: RepeatMode) {
        playbackStateState.update { it.copy(repeatMode = mode) }
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val currentQueue = queueState.value
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices) return
        val currentEntryId = currentQueue.getOrNull(playbackStateState.value.currentIndex)?.entryId
        val reordered = currentQueue.toMutableList()
        val item = reordered.removeAt(fromIndex)
        reordered.add(toIndex, item)
        queueState.value = reordered
        val newIndex = reordered.indexOfFirst { it.entryId == currentEntryId }
        publish(if (newIndex >= 0) newIndex else 0, playbackStateState.value.isPlaying)
    }

    override fun removeQueueItem(index: Int) {
        val currentQueue = queueState.value
        if (index !in currentQueue.indices) return
        val reordered = currentQueue.toMutableList().apply { removeAt(index) }
        queueState.value = reordered
        if (reordered.isEmpty()) {
            playbackStateState.value = PlaybackState()
            return
        }
        val newIndex = when {
            index < playbackStateState.value.currentIndex -> playbackStateState.value.currentIndex - 1
            index == playbackStateState.value.currentIndex -> index.coerceAtMost(reordered.lastIndex)
            else -> playbackStateState.value.currentIndex
        }
        publish(newIndex, playbackStateState.value.isPlaying)
    }

    private fun publish(index: Int, isPlaying: Boolean) {
        val entries = queueState.value
        val entry = entries.getOrNull(index)
        val previousId = playbackStateState.value.currentSong?.id
        playbackStateState.value = PlaybackState(
            currentSong = entry?.song,
            isPlaying = entry != null && isPlaying,
            isBuffering = false,
            positionMs = if (entry?.song?.id == previousId) playbackStateState.value.positionMs else 0L,
            durationMs = entry?.song?.durationMs ?: 0L,
            currentIndex = if (entry != null) index else -1,
            shuffleEnabled = playbackStateState.value.shuffleEnabled,
            repeatMode = playbackStateState.value.repeatMode,
            source = playbackStateState.value.source,
            hasNext = index < entries.lastIndex,
            hasPrevious = index > 0,
        )
    }
}