package app.tictune.player

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TicTuneShuffleOrderTest {

    @Test
    fun `create builds full permutation with startIndex at play position 0`() {
        val order = TicTuneShuffleOrder.create(
            length = 6,
            startTimelineIndex = 4,
            random = Random(1234),
        )

        val playOrder = order.playOrderIndices()
        assertEquals(6, order.length)
        assertEquals(4, order.firstIndex)
        assertEquals(4, playOrder.first())
        assertEquals(setOf(0, 1, 2, 3, 4, 5), playOrder.toSet())
    }

    @Test
    fun `rerollAfter keeps the past and redraws only the songs after the current one`() {
        val order = TicTuneShuffleOrder.create(length = 12, startTimelineIndex = 3, random = Random(7))
        val before = order.playOrderIndices()
        val current = before[2]

        val after = order.rerollAfter(current).playOrderIndices()

        assertEquals(before.take(3), after.take(3))
        assertEquals(before.drop(3).toSet(), after.drop(3).toSet())
        assertTrue("the future must change", before.drop(3) != after.drop(3))
    }

    @Test
    fun `every song plays once before end when walking getNextIndex`() {
        val order = TicTuneShuffleOrder.create(
            length = 5,
            startTimelineIndex = 2,
            random = Random(99),
        )

        val visited = mutableListOf<Int>()
        var current = order.firstIndex
        while (current != C.INDEX_UNSET) {
            visited.add(current)
            current = order.getNextIndex(current)
        }

        assertEquals(order.playOrderIndices(), visited)
        assertEquals(5, visited.size)
        assertEquals(setOf(0, 1, 2, 3, 4), visited.toSet())

        // Walk backwards from lastIndex matches reversed play order
        val reversed = mutableListOf<Int>()
        var prev = order.lastIndex
        while (prev != C.INDEX_UNSET) {
            reversed.add(prev)
            prev = order.getPreviousIndex(prev)
        }
        assertEquals(visited.reversed(), reversed)
    }

    @Test
    fun `cloneAndInsert at end appends contiguously and preserves permutation`() {
        val initial = TicTuneShuffleOrder(intArrayOf(2, 0, 1))
        val inserted = initial.cloneAndInsert(insertionIndex = 3, insertionCount = 2) as TicTuneShuffleOrder

        assertEquals(listOf(2, 0, 1, 3, 4), inserted.playOrderIndices())
        assertEquals(5, inserted.length)
    }

    @Test
    fun `cloneAndInsert in middle shifts timeline indices and stays valid permutation`() {
        val initial = TicTuneShuffleOrder(intArrayOf(2, 0, 1))
        val inserted = initial.cloneAndInsert(insertionIndex = 1, insertionCount = 2) as TicTuneShuffleOrder

        val indices = inserted.playOrderIndices()
        assertEquals(5, indices.size)
        assertEquals(setOf(0, 1, 2, 3, 4), indices.toSet())
        // Verify reverse lookup consistency
        for (i in 0 until inserted.length - 1) {
            assertEquals(indices[i + 1], inserted.getNextIndex(indices[i]))
        }
        assertEquals(C.INDEX_UNSET, inserted.getNextIndex(indices.last()))
    }

    @Test
    fun `cloneAndRemove drops range and renumbers higher timeline indices`() {
        val initial = TicTuneShuffleOrder(intArrayOf(4, 0, 3, 1, 2))
        val removed = initial.cloneAndRemove(indexFrom = 1, indexToExclusive = 3) as TicTuneShuffleOrder

        // 1 and 2 removed; 4 -> 2, 0 -> 0, 3 -> 1
        assertEquals(listOf(2, 0, 1), removed.playOrderIndices())
    }

    @Test
    fun `empty shuffle order handles all queries safely`() {
        val empty = TicTuneShuffleOrder.create(length = 0)
        assertEquals(0, empty.length)
        assertEquals(C.INDEX_UNSET, empty.firstIndex)
        assertEquals(C.INDEX_UNSET, empty.lastIndex)

        val cleared = TicTuneShuffleOrder(intArrayOf(1, 0)).cloneAndClear()
        assertEquals(0, cleared.length)
        assertEquals(C.INDEX_UNSET, cleared.firstIndex)

        val inserted = empty.cloneAndInsert(0, 3) as TicTuneShuffleOrder
        assertEquals(3, inserted.length)
        assertEquals(setOf(0, 1, 2), inserted.playOrderIndices().toSet())
    }

    @Test
    fun `moveInPlayOrder moves item in play order without affecting other positions`() {
        val initial = TicTuneShuffleOrder(intArrayOf(3, 1, 0, 2))
        val moved = initial.moveInPlayOrder(fromPlayIndex = 3, toPlayIndex = 1)

        assertEquals(listOf(3, 2, 1, 0), moved.playOrderIndices())
        assertEquals(2, moved.getNextIndex(3))
        assertEquals(1, moved.getNextIndex(2))
        assertEquals(0, moved.getNextIndex(1))
        assertEquals(C.INDEX_UNSET, moved.getNextIndex(0))
    }

    @Test
    fun `QueueOrder maps between timeline and play order when shuffle enabled and disabled`() {
        val fakeOrder = TicTuneShuffleOrder(intArrayOf(2, 0, 3, 1))
        val timeline = FakeTimeline(itemCount = 4, shuffleOrder = fakeOrder)

        // Shuffle OFF -> timeline order
        val normalOrder = QueueOrder.buildPlayOrder(timeline, shuffleEnabled = false)
        assertEquals(listOf(0, 1, 2, 3), normalOrder)
        assertEquals(2, QueueOrder.timelineIndexToPlayIndex(normalOrder, 2))
        assertEquals(2, QueueOrder.playIndexToTimelineIndex(normalOrder, 2))

        // Shuffle ON -> shuffled play order [2, 0, 3, 1]
        val shuffledOrder = QueueOrder.buildPlayOrder(timeline, shuffleEnabled = true)
        assertEquals(listOf(2, 0, 3, 1), shuffledOrder)
        // Current song at timelineIndex=3 is at playIndex=2 (CA-R.3)
        assertEquals(2, QueueOrder.timelineIndexToPlayIndex(shuffledOrder, 3))
        // Tapping playIndex=1 jumps to timelineIndex=0
        assertEquals(0, QueueOrder.playIndexToTimelineIndex(shuffledOrder, 1))
        // Disabling shuffle while on timelineIndex=3 keeps current song at playIndex=3 (CA-R.2)
        assertEquals(3, QueueOrder.timelineIndexToPlayIndex(normalOrder, 3))
        assertNull(QueueOrder.playIndexToTimelineIndex(shuffledOrder, 99))
        assertTrue(QueueOrder.buildPlayOrder(Timeline.EMPTY, shuffleEnabled = true).isEmpty())
    }

    private class FakeTimeline(
        private val itemCount: Int,
        private val shuffleOrder: TicTuneShuffleOrder,
    ) : Timeline() {
        override fun getWindowCount(): Int = itemCount
        override fun getPeriodCount(): Int = itemCount

        override fun getFirstWindowIndex(shuffleModeEnabled: Boolean): Int {
            if (itemCount == 0) return C.INDEX_UNSET
            return if (shuffleModeEnabled) shuffleOrder.firstIndex else 0
        }

        override fun getNextWindowIndex(
            windowIndex: Int,
            repeatMode: Int,
            shuffleModeEnabled: Boolean,
        ): Int {
            if (repeatMode == Player.REPEAT_MODE_ONE) return windowIndex
            val next = if (shuffleModeEnabled) {
                shuffleOrder.getNextIndex(windowIndex)
            } else {
                if (windowIndex + 1 < itemCount) windowIndex + 1 else C.INDEX_UNSET
            }
            if (next != C.INDEX_UNSET) return next
            return if (repeatMode == Player.REPEAT_MODE_ALL) {
                getFirstWindowIndex(shuffleModeEnabled)
            } else {
                C.INDEX_UNSET
            }
        }

        override fun getWindow(windowIndex: Int, window: Window, defaultPositionProjectionUs: Long): Window =
            window.set(
                windowIndex,
                androidx.media3.common.MediaItem.Builder().setMediaId(windowIndex.toString()).build(),
                null,
                0L,
                0L,
                0L,
                true,
                false,
                null,
                0L,
                0L,
                windowIndex,
                windowIndex,
                0L,
            )

        override fun getPeriod(periodIndex: Int, period: Period, setIds: Boolean): Period =
            period.set(periodIndex, periodIndex, 0, 0L, 0L, androidx.media3.common.AdPlaybackState.NONE, false)

        override fun getIndexOfPeriod(uid: Any): Int = uid as? Int ?: C.INDEX_UNSET
        override fun getUidOfPeriod(periodIndex: Int): Any = periodIndex
    }
}
