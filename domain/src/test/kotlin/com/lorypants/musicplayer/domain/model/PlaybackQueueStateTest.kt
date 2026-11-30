package com.lorypants.musicplayer.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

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
    }
}
