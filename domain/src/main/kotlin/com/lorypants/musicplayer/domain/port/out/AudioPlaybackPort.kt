package com.lorypants.musicplayer.domain.port.out

import com.lorypants.musicplayer.domain.model.PlaybackState
import com.lorypants.musicplayer.domain.model.RepeatMode
import com.lorypants.musicplayer.domain.model.Track
import kotlinx.coroutines.flow.StateFlow

interface AudioPlaybackPort {
    val playbackState: StateFlow<PlaybackState>
    fun playQueue(tracks: List<Track>, startIndex: Int = 0): Result<Unit>
    fun playOrTogglePause(): Result<Unit>
    fun pause(): Result<Unit>
    fun seekTo(positionMs: Long): Result<Unit>
    fun skipNext(): Result<Unit>
    fun skipPrevious(): Result<Unit>
    fun setRepeatMode(mode: RepeatMode): Result<Unit>
    fun setShuffleEnabled(enabled: Boolean): Result<Unit>
    fun release(): Result<Unit> = Result.success(Unit)
}
