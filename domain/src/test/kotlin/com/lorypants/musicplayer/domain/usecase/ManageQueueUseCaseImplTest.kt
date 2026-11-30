package com.lorypants.musicplayer.domain.usecase

import com.lorypants.musicplayer.domain.model.AlbumId
import com.lorypants.musicplayer.domain.model.ArtistId
import com.lorypants.musicplayer.domain.model.PlaybackState
import com.lorypants.musicplayer.domain.model.RepeatMode
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.model.TrackId
import com.lorypants.musicplayer.domain.port.out.AudioPlaybackPort
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ManageQueueUseCaseImplTest {

    private class FakeAudioPlaybackPort : AudioPlaybackPort {
        override val playbackState: StateFlow<PlaybackState> = MutableStateFlow(PlaybackState())
        override val catalogDesyncEvents: SharedFlow<Unit> = MutableSharedFlow()

        val calls = mutableListOf<String>()
        var lastTracks: List<Track> = emptyList()
        var lastStartIndex: Int = -1
        var lastIndex: Int = -1
        var lastFromIndex: Int = -1
        var lastToIndex: Int = -1
        var lastPreserveStartTrackOnShuffle: Boolean = false

        override fun playQueue(
            tracks: List<Track>,
            startIndex: Int,
            preserveStartTrackOnShuffle: Boolean
        ): Result<Unit> {
            calls.add("playQueue")
            lastTracks = tracks
            lastStartIndex = startIndex
            lastPreserveStartTrackOnShuffle = preserveStartTrackOnShuffle
            return Result.success(Unit)
        }

        override fun shufflePlayQueue(tracks: List<Track>): Result<Unit> {
            calls.add("shufflePlayQueue")
            lastTracks = tracks
            return Result.success(Unit)
        }

        override fun enqueueTracks(tracks: List<Track>): Result<Unit> {
            calls.add("enqueueTracks")
            lastTracks = tracks
            return Result.success(Unit)
        }

        override fun enqueueTracksNext(tracks: List<Track>): Result<Unit> {
            calls.add("enqueueTracksNext")
            lastTracks = tracks
            return Result.success(Unit)
        }

        override fun playQueueItemAt(index: Int): Result<Unit> {
            calls.add("playQueueItemAt")
            lastIndex = index
            return Result.success(Unit)
        }

        override fun removeFromQueue(index: Int): Result<Unit> {
            calls.add("removeFromQueue")
            lastIndex = index
            return Result.success(Unit)
        }

        override fun moveQueueItem(fromIndex: Int, toIndex: Int): Result<Unit> {
            calls.add("moveQueueItem")
            lastFromIndex = fromIndex
            lastToIndex = toIndex
            return Result.success(Unit)
        }

        override fun clearQueue(): Result<Unit> {
            calls.add("clearQueue")
            return Result.success(Unit)
        }

        override fun restoreQueue(availableTracks: List<Track>): Result<Unit> = Result.success(Unit)
        override fun syncQueueWithCatalog(availableTracks: List<Track>): Result<Unit> = Result.success(Unit)

        override fun playOrTogglePause(): Result<Unit> = Result.success(Unit)
        override fun pause(): Result<Unit> = Result.success(Unit)
        override fun seekTo(positionMs: Long): Result<Unit> = Result.success(Unit)
        override fun skipNext(): Result<Unit> = Result.success(Unit)
        override fun skipPrevious(): Result<Unit> = Result.success(Unit)
        override fun setRepeatMode(mode: RepeatMode): Result<Unit> = Result.success(Unit)
        override fun setShuffleEnabled(enabled: Boolean): Result<Unit> = Result.success(Unit)
    }

    private fun track(id: String) = Track(
        id = TrackId(id),
        title = "Title $id",
        artistId = ArtistId("artist-1"),
        artistName = "Artist",
        albumId = AlbumId("album-1"),
        albumTitle = "Album",
        durationMs = 120_000L,
        sourceRef = "content://track/$id"
    )

    @Test
    fun `delegates all queue operations to AudioPlaybackPort`() {
        val port = FakeAudioPlaybackPort()
        val useCase = ManageQueueUseCaseImpl(port)
        val t1 = track("1")
        val t2 = track("2")

        assertTrue(useCase.playTracks(listOf(t1, t2), startIndex = 1).isSuccess)
        assertEquals(listOf(t1, t2), port.lastTracks)
        assertEquals(1, port.lastStartIndex)

        assertTrue(useCase.shufflePlayTracks(listOf(t1, t2)).isSuccess)
        assertEquals(listOf(t1, t2), port.lastTracks)

        assertTrue(useCase.addTrackToQueue(t1).isSuccess)
        assertEquals(listOf(t1), port.lastTracks)

        assertTrue(useCase.addTracksToQueue(listOf(t1, t2)).isSuccess)
        assertEquals(listOf(t1, t2), port.lastTracks)

        assertTrue(useCase.playTrackNext(t2).isSuccess)
        assertEquals(listOf(t2), port.lastTracks)

        assertTrue(useCase.playTracksNext(listOf(t1, t2)).isSuccess)
        assertEquals(listOf(t1, t2), port.lastTracks)

        assertTrue(useCase.playQueueItemAt(3).isSuccess)
        assertEquals(3, port.lastIndex)

        assertTrue(useCase.removeFromQueue(2).isSuccess)
        assertEquals(2, port.lastIndex)

        assertTrue(useCase.moveQueueItem(1, 4).isSuccess)
        assertEquals(1, port.lastFromIndex)
        assertEquals(4, port.lastToIndex)

        assertTrue(useCase.clearQueue().isSuccess)

        assertEquals(
            listOf(
                "playQueue",
                "shufflePlayQueue",
                "enqueueTracks",
                "enqueueTracks",
                "enqueueTracksNext",
                "enqueueTracksNext",
                "playQueueItemAt",
                "removeFromQueue",
                "moveQueueItem",
                "clearQueue"
            ),
            port.calls
        )
    }

    @Test
    fun `empty track lists for shufflePlay, add, and insertNext do not call port`() {
        val port = FakeAudioPlaybackPort()
        val useCase = ManageQueueUseCaseImpl(port)

        assertTrue(useCase.shufflePlayTracks(emptyList()).isSuccess)
        assertTrue(useCase.addTracksToQueue(emptyList()).isSuccess)
        assertTrue(useCase.playTracksNext(emptyList()).isSuccess)
        assertTrue(port.calls.isEmpty())
    }
}
