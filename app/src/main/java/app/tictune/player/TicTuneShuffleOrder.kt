package app.tictune.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.ShuffleOrder
import kotlin.random.Random

/**
 * Immutable [ShuffleOrder] preserving contiguous insertions and supporting
 * direct play-order reordering (`moveInPlayOrder`) without altering ExoPlayer's
 * underlying timeline order.
 */
@OptIn(UnstableApi::class)
class TicTuneShuffleOrder(
    private val shuffled: IntArray,
    private val random: Random = Random.Default,
) : ShuffleOrder {

    private val indexInShuffled = IntArray(shuffled.size).also { reverse ->
        for (playPos in shuffled.indices) {
            val timelineIndex = shuffled[playPos]
            require(timelineIndex in shuffled.indices) {
                "Invalid timeline index $timelineIndex for size ${shuffled.size}"
            }
            reverse[timelineIndex] = playPos
        }
    }

    override fun getLength(): Int = shuffled.size

    override fun getNextIndex(index: Int): Int {
        if (index !in indexInShuffled.indices) return C.INDEX_UNSET
        val nextPlayPos = indexInShuffled[index] + 1
        return if (nextPlayPos < shuffled.size) shuffled[nextPlayPos] else C.INDEX_UNSET
    }

    override fun getPreviousIndex(index: Int): Int {
        if (index !in indexInShuffled.indices) return C.INDEX_UNSET
        val prevPlayPos = indexInShuffled[index] - 1
        return if (prevPlayPos >= 0) shuffled[prevPlayPos] else C.INDEX_UNSET
    }

    override fun getLastIndex(): Int =
        if (shuffled.isEmpty()) C.INDEX_UNSET else shuffled[shuffled.lastIndex]

    override fun getFirstIndex(): Int =
        if (shuffled.isEmpty()) C.INDEX_UNSET else shuffled[0]

    override fun cloneAndInsert(insertionIndex: Int, insertionCount: Int): ShuffleOrder {
        if (insertionCount <= 0) return TicTuneShuffleOrder(shuffled.copyOf(), random)
        if (shuffled.isEmpty()) {
            return create(insertionCount, startTimelineIndex = C.INDEX_UNSET, random = random)
        }
        val clampedInsertion = insertionIndex.coerceIn(0, shuffled.size)
        val out = IntArray(shuffled.size + insertionCount)
        val pivot = if (clampedInsertion < shuffled.size) indexInShuffled[clampedInsertion] else shuffled.size
        for (i in shuffled.indices) {
            val shiftedTimelineIndex = if (shuffled[i] >= clampedInsertion) {
                shuffled[i] + insertionCount
            } else {
                shuffled[i]
            }
            val targetPlayPos = if (i <= pivot) i else i + insertionCount
            out[targetPlayPos] = shiftedTimelineIndex
        }
        val insertStartPlayPos = if (clampedInsertion < shuffled.size) pivot + 1 else pivot
        for (i in 0 until insertionCount) {
            out[insertStartPlayPos + i] = clampedInsertion + i
        }
        return TicTuneShuffleOrder(out, random)
    }

    override fun cloneAndRemove(indexFrom: Int, indexToExclusive: Int): ShuffleOrder {
        val removedCount = (indexToExclusive - indexFrom).coerceAtLeast(0)
        if (removedCount == 0 || shuffled.isEmpty()) {
            return TicTuneShuffleOrder(shuffled.copyOf(), random)
        }
        val out = IntArray((shuffled.size - removedCount).coerceAtLeast(0))
        var writeIdx = 0
        for (timelineIndex in shuffled) {
            if (timelineIndex in indexFrom until indexToExclusive) continue
            out[writeIdx++] = if (timelineIndex >= indexToExclusive) {
                timelineIndex - removedCount
            } else {
                timelineIndex
            }
        }
        return TicTuneShuffleOrder(out, random)
    }

    override fun cloneAndClear(): ShuffleOrder = TicTuneShuffleOrder(IntArray(0), random)

    fun moveInPlayOrder(fromPlayIndex: Int, toPlayIndex: Int): TicTuneShuffleOrder {
        if (fromPlayIndex !in shuffled.indices || toPlayIndex !in shuffled.indices || fromPlayIndex == toPlayIndex) {
            return this
        }
        val reordered = shuffled.toMutableList()
        val moved = reordered.removeAt(fromPlayIndex)
        reordered.add(toPlayIndex, moved)
        return TicTuneShuffleOrder(reordered.toIntArray(), random)
    }

    /**
     * Keeps everything up to and including [currentTimelineIndex] and draws the rest again at random,
     * so the next song is a new draw each time the current one changes.
     */
    fun rerollAfter(currentTimelineIndex: Int): TicTuneShuffleOrder {
        if (currentTimelineIndex !in indexInShuffled.indices) return this
        val keep = indexInShuffled[currentTimelineIndex] + 1
        if (keep >= shuffled.size - 1) return this
        val out = shuffled.copyOf()
        for (i in out.lastIndex downTo keep + 1) {
            val swap = keep + random.nextInt(i - keep + 1)
            out[i] = out[swap].also { out[swap] = out[i] }
        }
        return TicTuneShuffleOrder(out, random)
    }

    fun playOrderIndices(): List<Int> = shuffled.toList()

    companion object {
        fun create(
            length: Int,
            startTimelineIndex: Int = C.INDEX_UNSET,
            random: Random = Random.Default,
        ): TicTuneShuffleOrder {
            if (length <= 0) return TicTuneShuffleOrder(IntArray(0), random)
            val shuffled = IntArray(length)
            for (i in 0 until length) {
                val swap = random.nextInt(i + 1)
                shuffled[i] = shuffled[swap]
                shuffled[swap] = i
            }
            if (startTimelineIndex in 0 until length) {
                val pos = shuffled.indexOf(startTimelineIndex)
                if (pos > 0) {
                    shuffled[pos] = shuffled[0].also { shuffled[0] = shuffled[pos] }
                }
            }
            return TicTuneShuffleOrder(shuffled, random)
        }
    }
}

/**
 * Pure mapping utilities between Media3 timeline indices and UI play-order indices.
 */
object QueueOrder {

    fun buildPlayOrder(timeline: Timeline, shuffleEnabled: Boolean): List<Int> {
        val count = timeline.windowCount
        if (count <= 0) return emptyList()
        val order = ArrayList<Int>(count)
        val visited = BooleanArray(count)
        var current = timeline.getFirstWindowIndex(shuffleEnabled)
        while (current != C.INDEX_UNSET && current in 0 until count && !visited[current]) {
            visited[current] = true
            order.add(current)
            current = timeline.getNextWindowIndex(current, Player.REPEAT_MODE_OFF, shuffleEnabled)
        }
        // Fallback if a partial/remote timeline did not expose every index via shuffle walk
        if (order.size < count) {
            for (i in 0 until count) {
                if (!visited[i]) order.add(i)
            }
        }
        return order
    }

    fun timelineIndexToPlayIndex(playOrder: List<Int>, timelineIndex: Int): Int? {
        if (timelineIndex < 0) return null
        val index = playOrder.indexOf(timelineIndex)
        return index.takeIf { it >= 0 }
    }

    fun playIndexToTimelineIndex(playOrder: List<Int>, playIndex: Int): Int? =
        playOrder.getOrNull(playIndex)
}
