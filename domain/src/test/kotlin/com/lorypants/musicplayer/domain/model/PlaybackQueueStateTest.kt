package com.lorypants.musicplayer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PlaybackQueueStateTest {

    private fun track(id: String, title: String = "Track $id"): Track = Track(
        id = TrackId(id),
        title = title,
        artistId = ArtistId("artist-1"),
        artistName = "Artist",
        albumId = AlbumId("album-1"),
        albumTitle = "Album",
        durationMs = 180_000L,
        sourceRef = "content://track/$id"
    )

    private fun sequentialIds(): () -> String {
        var next = 0
        return { "q-${++next}" }
    }

    @Test
    fun `replaceWith sets items and clamps startIndex`() {
        val gen = sequentialIds()
        val tracks = listOf(track("1"), track("2"), track("3"))

        val normal = PlaybackQueueState().replaceWith(tracks, startIndex = 1, idGenerator = gen)
        assertEquals(listOf("q-1", "q-2", "q-3"), normal.items.map { it.id })
        assertEquals(1, normal.currentIndex)
        assertEquals(TrackId("2"), normal.currentItem?.track?.id)

        val clampedHigh = PlaybackQueueState().replaceWith(tracks, startIndex = 99, idGenerator = gen)
        assertEquals(2, clampedHigh.currentIndex)

        val clampedLow = PlaybackQueueState().replaceWith(tracks, startIndex = -5, idGenerator = gen)
        assertEquals(0, clampedLow.currentIndex)
    }

    @Test
    fun `replaceWith empty list clears queue`() {
        val initial = PlaybackQueueState().replaceWith(listOf(track("1")))
        val cleared = initial.replaceWith(emptyList())

        assertEquals(emptyList<QueueItem>(), cleared.items)
        assertEquals(-1, cleared.currentIndex)
        assertNull(cleared.currentItem)
    }

    @Test
    fun `append on empty sets currentIndex to 0 and preserves duplicate tracks with unique ids`() {
        val gen = sequentialIds()
        val t1 = track("1")
        val state = PlaybackQueueState()
            .append(listOf(t1), idGenerator = gen)
            .append(listOf(t1, track("2")), idGenerator = gen)

        assertEquals(3, state.items.size)
        assertEquals(0, state.currentIndex)
        assertEquals(listOf("q-1", "q-2", "q-3"), state.items.map { it.id })
        assertNotEquals(state.items[0].id, state.items[1].id)
        assertEquals(t1.id, state.items[0].track.id)
        assertEquals(t1.id, state.items[1].track.id)
    }

    @Test
    fun `append empty list is a no-op`() {
        val initial = PlaybackQueueState().replaceWith(listOf(track("1")), idGenerator = sequentialIds())
        val result = initial.append(emptyList())
        assertSame(initial, result)
    }

    @Test
    fun `insertNext handles empty queue, middle, and end`() {
        val gen = sequentialIds()

        val (fromEmpty, emptyInsertIdx) = PlaybackQueueState().insertNext(listOf(track("1")), idGenerator = gen)
        assertEquals(0, emptyInsertIdx)
        assertEquals(0, fromEmpty.currentIndex)
        assertEquals(listOf("1"), fromEmpty.items.map { it.track.id.value })

        val base = PlaybackQueueState().replaceWith(
            listOf(track("1"), track("2"), track("3")),
            startIndex = 0,
            idGenerator = gen
        )
        val (inMiddle, middleInsertIdx) = base.insertNext(listOf(track("9"), track("10")), idGenerator = gen)
        assertEquals(1, middleInsertIdx)
        assertEquals(0, inMiddle.currentIndex)
        assertEquals(listOf("1", "9", "10", "2", "3"), inMiddle.items.map { it.track.id.value })

        val atEndBase = base.selectIndex(2)
        val (atEnd, endInsertIdx) = atEndBase.insertNext(listOf(track("11")), idGenerator = gen)
        assertEquals(3, endInsertIdx)
        assertEquals(2, atEnd.currentIndex)
        assertEquals(listOf("1", "2", "3", "11"), atEnd.items.map { it.track.id.value })
    }

    @Test
    fun `insertNext with empty list is a no-op`() {
        val base = PlaybackQueueState().replaceWith(listOf(track("1")), idGenerator = sequentialIds())
        val (updated, insertIdx) = base.insertNext(emptyList())
        assertSame(base, updated)
        assertEquals(-1, insertIdx)
    }

    @Test
    fun `removeAt updates currentIndex correctly across all positions`() {
        val gen = sequentialIds()
        val base = PlaybackQueueState().replaceWith(
            listOf(track("1"), track("2"), track("3"), track("4")),
            startIndex = 2,
            idGenerator = gen
        )

        // Remove before current -> currentIndex shifts left
        val removedBefore = base.removeAt(0)
        assertEquals(listOf("2", "3", "4"), removedBefore.items.map { it.track.id.value })
        assertEquals(1, removedBefore.currentIndex)
        assertEquals("3", removedBefore.currentItem?.track?.id?.value)

        // Remove after current -> currentIndex stays same
        val removedAfter = base.removeAt(3)
        assertEquals(listOf("1", "2", "3"), removedAfter.items.map { it.track.id.value })
        assertEquals(2, removedAfter.currentIndex)

        // Remove current in middle -> currentIndex stays at same index (pointing to next item)
        val removedCurrentMiddle = base.removeAt(2)
        assertEquals(listOf("1", "2", "4"), removedCurrentMiddle.items.map { it.track.id.value })
        assertEquals(2, removedCurrentMiddle.currentIndex)
        assertEquals("4", removedCurrentMiddle.currentItem?.track?.id?.value)

        // Remove current at last -> currentIndex clamps to new lastIndex
        val atLast = base.selectIndex(3)
        val removedCurrentLast = atLast.removeAt(3)
        assertEquals(listOf("1", "2", "3"), removedCurrentLast.items.map { it.track.id.value })
        assertEquals(2, removedCurrentLast.currentIndex)
        assertEquals("3", removedCurrentLast.currentItem?.track?.id?.value)

        // Remove only item -> empty
        val single = PlaybackQueueState().replaceWith(listOf(track("1")), idGenerator = gen)
        val removedOnly = single.removeAt(0)
        assertEquals(emptyList<QueueItem>(), removedOnly.items)
        assertEquals(-1, removedOnly.currentIndex)

        // Out of bounds -> no-op
        assertSame(base, base.removeAt(-1))
        assertSame(base, base.removeAt(99))
    }

    @Test
    fun `move updates order and currentIndex for upward, downward, and current moves`() {
        val gen = sequentialIds()
        val base = PlaybackQueueState().replaceWith(
            listOf(track("A"), track("B"), track("C"), track("D")),
            startIndex = 1, // B is current
            idGenerator = gen
        )

        // Move current item (B: 1 -> 3)
        val movedCurrent = base.move(1, 3)
        assertEquals(listOf("A", "C", "D", "B"), movedCurrent.items.map { it.track.id.value })
        assertEquals(3, movedCurrent.currentIndex)

        // Move item from before current to after current (A: 0 -> 2)
        val movedAcrossDown = base.move(0, 2)
        assertEquals(listOf("B", "C", "A", "D"), movedAcrossDown.items.map { it.track.id.value })
        assertEquals(0, movedAcrossDown.currentIndex)
        assertEquals("B", movedAcrossDown.currentItem?.track?.id?.value)

        // Move item from after current to before current (D: 3 -> 0)
        val movedAcrossUp = base.move(3, 0)
        assertEquals(listOf("D", "A", "B", "C"), movedAcrossUp.items.map { it.track.id.value })
        assertEquals(2, movedAcrossUp.currentIndex)
        assertEquals("B", movedAcrossUp.currentItem?.track?.id?.value)

        // Move within after-current range (C: 2 -> 3) -> currentIndex unchanged
        val movedAfter = base.move(2, 3)
        assertEquals(listOf("A", "B", "D", "C"), movedAfter.items.map { it.track.id.value })
        assertEquals(1, movedAfter.currentIndex)

        // No-op & out of bounds
        assertSame(base, base.move(1, 1))
        assertSame(base, base.move(-1, 2))
        assertSame(base, base.move(1, 10))
    }

    @Test
    fun `selectIndex and clear behave properly`() {
        val gen = sequentialIds()
        val base = PlaybackQueueState().replaceWith(listOf(track("1"), track("2")), idGenerator = gen)

        val selected = base.selectIndex(1)
        assertEquals(1, selected.currentIndex)
        assertSame(base, base.selectIndex(5))

        val cleared = selected.clear()
        assertEquals(emptyList<QueueItem>(), cleared.items)
        assertEquals(-1, cleared.currentIndex)
        assertNull(cleared.originalOrderIds)
    }

    @Test
    fun `replaceWithShuffled without startIndex creates full permutation and saves originalOrderIds`() {
        val gen = sequentialIds()
        val tracks = (1..6).map { track(it.toString()) }
        val shuffled = PlaybackQueueState().replaceWithShuffled(
            tracks = tracks,
            startIndex = null,
            random = Random(42),
            idGenerator = gen
        )

        assertEquals(0, shuffled.currentIndex)
        assertEquals(listOf("q-1", "q-2", "q-3", "q-4", "q-5", "q-6"), shuffled.originalOrderIds)
        assertEquals(
            tracks.map { it.id.value }.toSet(),
            shuffled.items.map { it.track.id.value }.toSet()
        )
        assertEquals(6, shuffled.items.size)
        assertNotEquals(listOf("1", "2", "3", "4", "5", "6"), shuffled.items.map { it.track.id.value })

        val emptyShuffled = shuffled.replaceWithShuffled(emptyList())
        assertEquals(emptyList<QueueItem>(), emptyShuffled.items)
        assertEquals(-1, emptyShuffled.currentIndex)
        assertNull(emptyShuffled.originalOrderIds)
    }

    @Test
    fun `replaceWithShuffled with startIndex pins selected track at 0 and permutes rest`() {
        val gen = sequentialIds()
        val tracks = (1..6).map { track(it.toString()) }
        val shuffled = PlaybackQueueState().replaceWithShuffled(
            tracks = tracks,
            startIndex = 3, // Track "4"
            random = Random(7),
            idGenerator = gen
        )

        assertEquals(0, shuffled.currentIndex)
        assertEquals("4", shuffled.items.first().track.id.value)
        assertEquals(listOf("q-1", "q-2", "q-3", "q-4", "q-5", "q-6"), shuffled.originalOrderIds)
        assertEquals(6, shuffled.items.size)
        assertEquals(
            tracks.map { it.id.value }.toSet(),
            shuffled.items.map { it.track.id.value }.toSet()
        )
        assertNotEquals(listOf("4", "1", "2", "3", "5", "6"), shuffled.items.map { it.track.id.value })
    }

    @Test
    fun `shuffleRemaining keeps prefix untouched and permutes only unplayed tail`() {
        val gen = sequentialIds()
        val tracks = (1..7).map { track(it.toString()) }
        val base = PlaybackQueueState().replaceWith(tracks, startIndex = 2, idGenerator = gen)

        val shuffled = base.shuffleRemaining(random = Random(99))
        assertEquals(2, shuffled.currentIndex)
        // Prefix 0..2 untouched: tracks 1, 2, 3
        assertEquals(listOf("1", "2", "3"), shuffled.items.take(3).map { it.track.id.value })
        // Tail 3..6 contains exact same items 4..7 in permuted order
        val tailIds = shuffled.items.drop(3).map { it.track.id.value }
        assertEquals(setOf("4", "5", "6", "7"), tailIds.toSet())
        assertEquals(4, tailIds.size)
        assertNotEquals(listOf("4", "5", "6", "7"), tailIds)
        assertEquals(listOf("q-1", "q-2", "q-3", "q-4", "q-5", "q-6", "q-7"), shuffled.originalOrderIds)

        // Edge case: current is last item -> prefix untouched, no crash
        val atLast = base.selectIndex(6).shuffleRemaining(random = Random(99))
        assertEquals(6, atLast.currentIndex)
        assertEquals(tracks.map { it.id.value }, atLast.items.map { it.track.id.value })
    }

    @Test
    fun `restoreRemainingOrder restores original tail order and keeps newly appended tracks`() {
        val gen = sequentialIds()
        val tracks = (1..6).map { track(it.toString()) }
        val base = PlaybackQueueState().replaceWith(tracks, startIndex = 1, idGenerator = gen)

        val shuffledWithExtra = base
            .shuffleRemaining(random = Random(123))
            .append(listOf(track("7")), idGenerator = gen)

        val restored = shuffledWithExtra.restoreRemainingOrder()
        assertEquals(1, restored.currentIndex)
        assertNull(restored.originalOrderIds)
        // Prefix 0..1 untouched
        assertEquals(listOf("1", "2"), restored.items.take(2).map { it.track.id.value })
        // Tail restored in original order 3..6 + newly appended 7 at the end
        assertEquals(listOf("3", "4", "5", "6", "7"), restored.items.drop(2).map { it.track.id.value })
    }

    @Test
    fun `toSnapshot and restoreFromSnapshot preserve duplicates, order, and originalOrderIds`() {
        val gen = sequentialIds()
        val t1 = track("1")
        val t2 = track("2")
        val t3 = track("3")
        val state = PlaybackQueueState()
            .replaceWithShuffled(listOf(t1, t2, t3, t1), startIndex = 1, random = Random(11), idGenerator = gen)
            .selectIndex(2)

        val snapshot = state.toSnapshot(
            positionMs = 42_500L,
            repeatMode = RepeatMode.ALL,
            shuffleEnabled = true
        )
        assertEquals(2, snapshot.currentIndex)
        assertEquals(42_500L, snapshot.positionMs)
        assertEquals(RepeatMode.ALL, snapshot.repeatMode)
        assertEquals(true, snapshot.shuffleEnabled)
        assertEquals(4, snapshot.items.size)

        val restored = PlaybackQueueState.restoreFromSnapshot(snapshot, listOf(t1, t2, t3))
        assertEquals(state.items.map { it.id }, restored.items.map { it.id })
        assertEquals(state.items.map { it.track.id }, restored.items.map { it.track.id })
        assertEquals(2, restored.currentIndex)
        assertEquals(state.originalOrderIds, restored.originalOrderIds)
    }

    @Test
    fun `restoreFromSnapshot adjusts index when tracks are missing and returns empty when none exist`() {
        val t1 = track("1")
        val t2 = track("2")
        val t3 = track("3")
        val snapshot = PersistedQueueSnapshot(
            items = listOf(
                PersistedQueueItem("q-1", "missing-before"),
                PersistedQueueItem("q-2", "1"),
                PersistedQueueItem("q-3", "2"), // was currentIndex = 2
                PersistedQueueItem("q-4", "missing-after"),
                PersistedQueueItem("q-5", "3")
            ),
            currentIndex = 2,
            positionMs = 15_000L,
            originalOrderIds = listOf("q-1", "q-2", "q-3", "q-4", "q-5")
        )

        val restored = PlaybackQueueState.restoreFromSnapshot(snapshot, listOf(t1, t2, t3))
        assertEquals(listOf("q-2", "q-3", "q-5"), restored.items.map { it.id })
        assertEquals(1, restored.currentIndex)
        assertEquals(TrackId("2"), restored.currentItem?.track?.id)
        assertEquals(listOf("q-2", "q-3", "q-5"), restored.originalOrderIds)

        // When the current track itself is missing at index 2, index shifts to surviving item at same slot
        val restoredCurrentMissing = PlaybackQueueState.restoreFromSnapshot(snapshot, listOf(t1, t3))
        assertEquals(listOf("q-2", "q-5"), restoredCurrentMissing.items.map { it.id })
        assertEquals(1, restoredCurrentMissing.currentIndex)
        assertEquals(TrackId("3"), restoredCurrentMissing.currentItem?.track?.id)

        // When no tracks exist anymore, return empty queue
        val restoredEmpty = PlaybackQueueState.restoreFromSnapshot(snapshot, emptyList())
        assertEquals(emptyList<QueueItem>(), restoredEmpty.items)
        assertEquals(-1, restoredEmpty.currentIndex)
        assertNull(restoredEmpty.originalOrderIds)
    }

    @Test
    fun `reconcileWithCatalog updates metadata, drops deleted tracks, and detects no-op`() {
        val gen = sequentialIds()
        val t1 = track("1", title = "Old Title 1")
        val t2 = track("2", title = "Title 2")
        val t3 = track("3", title = "Title 3")
        val state = PlaybackQueueState()
            .replaceWithShuffled(listOf(t1, t2, t3), startIndex = 1, random = Random(5), idGenerator = gen)

        // Exact same tracks -> no changes
        val noOp = state.reconcileWithCatalog(listOf(t1, t2, t3))
        assertFalse(noOp.hasChanges)
        assertEquals(emptyList<Int>(), noOp.removedIndices)
        assertFalse(noOp.metadataChanged)

        // Updated metadata for t1 + deleted t3
        val updatedT1 = t1.copy(title = "New Title 1")
        val t3Idx = state.items.indexOfFirst { it.track.id == TrackId("3") }
        val reconciled = state.reconcileWithCatalog(listOf(updatedT1, t2))

        assertTrue(reconciled.hasChanges)
        assertTrue(reconciled.metadataChanged)
        assertEquals(listOf(t3Idx), reconciled.removedIndices)
        assertEquals(2, reconciled.state.items.size)
        assertEquals(
            "New Title 1",
            reconciled.state.items.first { it.track.id == TrackId("1") }.track.title
        )
        assertEquals(
            state.items.filter { it.track.id != TrackId("3") }.map { it.id }.toSet(),
            reconciled.state.originalOrderIds?.toSet()
        )

        // Empty catalog (e.g., folder switched with no matching tracks) -> empties queue
        val emptied = state.reconcileWithCatalog(emptyList())
        assertTrue(emptied.hasChanges)
        assertEquals(listOf(0, 1, 2), emptied.removedIndices)
        assertEquals(emptyList<QueueItem>(), emptied.state.items)
        assertEquals(-1, emptied.state.currentIndex)
    }
}
