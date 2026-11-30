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

class PlayTrackFromListUseCaseImplTest {

    private class RecordingAudioPlaybackPort : AudioPlaybackPort {
        override val playbackState: StateFlow<PlaybackState> = MutableStateFlow(PlaybackState())
        override val catalogDesyncEvents: SharedFlow<Unit> = MutableSharedFlow()

        var recordedTracks: List<Track> = emptyList()
        var recordedStartIndex: Int = -1
        var recordedPreserveStartTrack: Boolean = false

        override fun playQueue(
            tracks: List<Track>,
            startIndex: Int,
            preserveStartTrackOnShuffle: Boolean
        ): Result<Unit> {
            recordedTracks = tracks
            recordedStartIndex = startIndex
            recordedPreserveStartTrack = preserveStartTrackOnShuffle
            return Result.success(Unit)
        }

        override fun shufflePlayQueue(tracks: List<Track>): Result<Unit> = Result.success(Unit)
        override fun enqueueTracks(tracks: List<Track>): Result<Unit> = Result.success(Unit)
        override fun enqueueTracksNext(tracks: List<Track>): Result<Unit> = Result.success(Unit)
        override fun playQueueItemAt(index: Int): Result<Unit> = Result.success(Unit)
        override fun removeFromQueue(index: Int): Result<Unit> = Result.success(Unit)
        override fun moveQueueItem(fromIndex: Int, toIndex: Int): Result<Unit> = Result.success(Unit)
        override fun clearQueue(): Result<Unit> = Result.success(Unit)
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
        title = "Track $id",
        artistId = ArtistId("artist-1"),
        artistName = "Artist",
        albumId = AlbumId("album-1"),
        albumTitle = "Album",
        durationMs = 150_000L,
        sourceRef = "content://track/$id"
    )

    @Test
    fun `delegates selected track index with preserveStartTrackOnShuffle true`() {
        val port = RecordingAudioPlaybackPort()
        val useCase = PlayTrackFromListUseCaseImpl(port)
        val t1 = track("1")
        val t2 = track("2")
        val t3 = track("3")

        val result = useCase(listOf(t1, t2, t3), t2)

        assertTrue(result.isSuccess)
        assertEquals(listOf(t1, t2, t3), port.recordedTracks)
        assertEquals(1, port.recordedStartIndex)
        assertTrue(port.recordedPreserveStartTrack)
    }
}
