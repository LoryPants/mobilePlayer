package com.lorypants.musicplayer.data.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.lorypants.musicplayer.domain.model.PlaybackQueueState
import com.lorypants.musicplayer.domain.model.PlaybackState
import com.lorypants.musicplayer.domain.model.QueueItem
import com.lorypants.musicplayer.domain.model.RepeatMode
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.port.out.AudioPlaybackPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ServiceAudioPlaybackAdapter(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
) : AudioPlaybackPort {

    private val _playbackState = MutableStateFlow(PlaybackState())
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private var controller: MediaController? = null
    private var queueState = PlaybackQueueState()
    private var pendingPlayWhenReady = false
    private var isShuffleEnabled = false
    private var lastKnownIndex = -1

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePlaybackState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updatePlaybackState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val ctrl = controller
            if (ctrl != null &&
                isShuffleEnabled &&
                ctrl.repeatMode == Player.REPEAT_MODE_ALL &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                lastKnownIndex == queueState.items.lastIndex &&
                ctrl.currentMediaItemIndex == 0 &&
                queueState.items.size > 2
            ) {
                queueState = queueState.selectIndex(0).shuffleRemaining()
                val updatedTail = queueState.items.drop(1).map { it.toMediaItem() }
                if (ctrl.mediaItemCount >= 1) {
                    ctrl.replaceMediaItems(1, ctrl.mediaItemCount, updatedTail)
                }
            }
            updatePlaybackState()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            updatePlaybackState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            updatePlaybackState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            if (shuffleModeEnabled) {
                controller?.shuffleModeEnabled = false
            }
            updatePlaybackState()
        }
    }

    init {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, MusicPlaybackService::class.java)
        )
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                try {
                    val ctrl = controllerFuture.get()
                    controller = ctrl
                    ctrl.shuffleModeEnabled = false
                    ctrl.addListener(playerListener)
                    if (queueState.items.isNotEmpty() && ctrl.mediaItemCount == 0) {
                        val mediaItems = queueState.items.map { it.toMediaItem() }
                        val startIndex = queueState.currentIndex.coerceIn(0, mediaItems.lastIndex)
                        ctrl.setMediaItems(mediaItems, startIndex, 0L)
                        ctrl.prepare()
                        if (pendingPlayWhenReady) {
                            ctrl.play()
                        }
                    }
                    updatePlaybackState()
                } catch (_: Exception) {
                    // Controller initialization failed
                }
            },
            ContextCompat.getMainExecutor(context)
        )

        scope.launch {
            while (isActive) {
                if (controller?.isPlaying == true) {
                    updatePlaybackState()
                }
                delay(500)
            }
        }
    }

    private fun QueueItem.toMediaItem(): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(track.sourceRef))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artistName)
                    .setAlbumTitle(track.albumTitle)
                    .setArtworkUri(track.artworkUri?.let { Uri.parse(it) })
                    .build()
            )
            .build()
    }

    private fun syncCurrentIndexFromController() {
        val ctrl = controller ?: return
        val controllerIdx = ctrl.currentMediaItemIndex
        if (controllerIdx in queueState.items.indices) {
            queueState = queueState.selectIndex(controllerIdx)
        }
    }

    private fun updatePlaybackState() {
        val ctrl = controller
        if (ctrl == null) {
            val currentItem = queueState.currentItem
            _playbackState.value = _playbackState.value.copy(
                currentTrack = currentItem?.track,
                queue = queueState.items,
                currentIndex = queueState.currentIndex,
                durationMs = currentItem?.track?.durationMs ?: 0L,
                shuffleEnabled = isShuffleEnabled
            )
            return
        }

        val controllerIdx = ctrl.currentMediaItemIndex
        val resolvedIndex = if (controllerIdx in queueState.items.indices) {
            queueState = queueState.selectIndex(controllerIdx)
            controllerIdx
        } else {
            queueState.currentIndex
        }
        lastKnownIndex = resolvedIndex
        val currentTrack = queueState.items.getOrNull(resolvedIndex)?.track

        val repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }

        _playbackState.value = PlaybackState(
            currentTrack = currentTrack,
            queue = queueState.items,
            currentIndex = resolvedIndex,
            isPlaying = ctrl.isPlaying,
            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
            durationMs = ctrl.duration.takeIf { it > 0 } ?: (currentTrack?.durationMs ?: 0L),
            repeatMode = repeatMode,
            shuffleEnabled = isShuffleEnabled
        )
    }

    override fun playQueue(
        tracks: List<Track>,
        startIndex: Int,
        preserveStartTrackOnShuffle: Boolean
    ): Result<Unit> = runCatching {
        if (tracks.isEmpty()) {
            queueState = queueState.clear()
            lastKnownIndex = -1
            pendingPlayWhenReady = false
            controller?.let { ctrl ->
                ctrl.stop()
                ctrl.clearMediaItems()
            }
            updatePlaybackState()
            return@runCatching
        }

        queueState = if (isShuffleEnabled) {
            queueState.replaceWithShuffled(
                tracks = tracks,
                startIndex = if (preserveStartTrackOnShuffle) startIndex else null
            )
        } else {
            queueState.replaceWith(tracks = tracks, startIndex = startIndex)
        }
        lastKnownIndex = queueState.currentIndex
        pendingPlayWhenReady = true

        val ctrl = controller
        val mediaItems = queueState.items.map { it.toMediaItem() }
        if (ctrl != null) {
            ctrl.shuffleModeEnabled = false
            ctrl.setMediaItems(mediaItems, queueState.currentIndex, 0L)
            ctrl.prepare()
            ctrl.play()
        }
        updatePlaybackState()
    }

    override fun shufflePlayQueue(tracks: List<Track>): Result<Unit> = runCatching {
        if (tracks.isEmpty()) return@runCatching
        isShuffleEnabled = true
        playQueue(
            tracks = tracks,
            startIndex = 0,
            preserveStartTrackOnShuffle = false
        ).getOrThrow()
    }

    override fun enqueueTracks(tracks: List<Track>): Result<Unit> = runCatching {
        if (tracks.isEmpty()) return@runCatching
        syncCurrentIndexFromController()
        val wasEmpty = queueState.items.isEmpty()
        val previousSize = queueState.items.size
        queueState = queueState.append(tracks)
        val addedMediaItems = queueState.items.drop(previousSize).map { it.toMediaItem() }

        val ctrl = controller
        if (ctrl != null) {
            if (wasEmpty) {
                ctrl.setMediaItems(addedMediaItems, 0, 0L)
                ctrl.prepare()
            } else {
                ctrl.addMediaItems(addedMediaItems)
            }
        }
        updatePlaybackState()
    }

    override fun enqueueTracksNext(tracks: List<Track>): Result<Unit> = runCatching {
        if (tracks.isEmpty()) return@runCatching
        syncCurrentIndexFromController()
        val wasEmpty = queueState.items.isEmpty()
        val (updatedState, insertIndex) = queueState.insertNext(tracks)
        queueState = updatedState
        val addedMediaItems = queueState.items
            .subList(insertIndex, insertIndex + tracks.size)
            .map { it.toMediaItem() }

        val ctrl = controller
        if (ctrl != null) {
            if (wasEmpty) {
                ctrl.setMediaItems(addedMediaItems, 0, 0L)
                ctrl.prepare()
            } else {
                ctrl.addMediaItems(insertIndex, addedMediaItems)
            }
        }
        updatePlaybackState()
    }

    override fun playQueueItemAt(index: Int): Result<Unit> = runCatching {
        if (index !in queueState.items.indices) return@runCatching
        queueState = queueState.selectIndex(index)
        lastKnownIndex = index
        pendingPlayWhenReady = true
        controller?.let { ctrl ->
            ctrl.seekTo(index, 0L)
            if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.prepare()
            }
            ctrl.play()
        }
        updatePlaybackState()
    }

    override fun removeFromQueue(index: Int): Result<Unit> = runCatching {
        if (index !in queueState.items.indices) return@runCatching
        syncCurrentIndexFromController()
        queueState = queueState.removeAt(index)
        lastKnownIndex = queueState.currentIndex
        val ctrl = controller
        if (queueState.items.isEmpty()) {
            pendingPlayWhenReady = false
            ctrl?.stop()
            ctrl?.clearMediaItems()
        } else {
            ctrl?.removeMediaItem(index)
        }
        updatePlaybackState()
    }

    override fun moveQueueItem(fromIndex: Int, toIndex: Int): Result<Unit> = runCatching {
        if (fromIndex !in queueState.items.indices ||
            toIndex !in queueState.items.indices ||
            fromIndex == toIndex
        ) {
            return@runCatching
        }
        syncCurrentIndexFromController()
        queueState = queueState.move(fromIndex, toIndex)
        lastKnownIndex = queueState.currentIndex
        controller?.moveMediaItem(fromIndex, toIndex)
        updatePlaybackState()
    }

    override fun clearQueue(): Result<Unit> = runCatching {
        queueState = queueState.clear()
        lastKnownIndex = -1
        pendingPlayWhenReady = false
        controller?.let { ctrl ->
            ctrl.stop()
            ctrl.clearMediaItems()
        }
        updatePlaybackState()
    }

    override fun playOrTogglePause(): Result<Unit> = runCatching {
        val ctrl = controller ?: return@runCatching
        if (ctrl.isPlaying) {
            ctrl.pause()
        } else if (queueState.items.isNotEmpty()) {
            if (ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.seekTo(0, 0L)
            } else if (ctrl.playbackState == Player.STATE_IDLE) {
                ctrl.prepare()
            }
            ctrl.play()
        }
        updatePlaybackState()
    }

    override fun pause(): Result<Unit> = runCatching {
        controller?.pause()
        updatePlaybackState()
    }

    override fun seekTo(positionMs: Long): Result<Unit> = runCatching {
        controller?.seekTo(positionMs)
        updatePlaybackState()
    }

    override fun skipNext(): Result<Unit> = runCatching {
        controller?.let {
            if (it.hasNextMediaItem()) {
                it.seekToNextMediaItem()
            }
        }
        updatePlaybackState()
    }

    override fun skipPrevious(): Result<Unit> = runCatching {
        controller?.let {
            if (it.hasPreviousMediaItem()) {
                it.seekToPreviousMediaItem()
            }
        }
        updatePlaybackState()
    }

    override fun setRepeatMode(mode: RepeatMode): Result<Unit> = runCatching {
        val ctrl = controller ?: return@runCatching
        ctrl.repeatMode = when (mode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        }
        updatePlaybackState()
    }

    override fun setShuffleEnabled(enabled: Boolean): Result<Unit> = runCatching {
        if (enabled == isShuffleEnabled) return@runCatching
        isShuffleEnabled = enabled
        syncCurrentIndexFromController()
        queueState = if (enabled) {
            queueState.shuffleRemaining()
        } else {
            queueState.restoreRemainingOrder()
        }

        val ctrl = controller
        val tailStart = queueState.currentIndex + 1
        if (ctrl != null && tailStart >= 0 && tailStart <= ctrl.mediaItemCount) {
            val updatedTail = if (tailStart < queueState.items.size) {
                queueState.items.subList(tailStart, queueState.items.size).map { it.toMediaItem() }
            } else {
                emptyList()
            }
            ctrl.replaceMediaItems(tailStart, ctrl.mediaItemCount, updatedTail)
        }
        updatePlaybackState()
    }

    override fun release(): Result<Unit> = runCatching {
        queueState = queueState.clear()
        lastKnownIndex = -1
        pendingPlayWhenReady = false
        controller?.run {
            pause()
            stop()
            clearMediaItems()
            removeListener(playerListener)
            release()
        }
        controller = null
        updatePlaybackState()
    }
}
