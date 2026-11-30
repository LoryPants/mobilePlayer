package com.lorypants.musicplayer.data.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.lorypants.musicplayer.domain.model.PlaybackModePreferences
import com.lorypants.musicplayer.domain.model.PlaybackQueueState
import com.lorypants.musicplayer.domain.model.PlaybackState
import com.lorypants.musicplayer.domain.model.QueueItem
import com.lorypants.musicplayer.domain.model.RepeatMode
import com.lorypants.musicplayer.domain.model.Track
import com.lorypants.musicplayer.domain.port.out.AudioPlaybackPort
import com.lorypants.musicplayer.domain.port.out.PlaybackQueueStoragePort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ServiceAudioPlaybackAdapter(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
    private val queueStorage: PlaybackQueueStoragePort? = null
) : AudioPlaybackPort {

    private val initialModes = queueStorage?.loadPlaybackModes() ?: PlaybackModePreferences()

    private val _playbackState = MutableStateFlow(
        PlaybackState(
            repeatMode = initialModes.repeatMode,
            shuffleEnabled = initialModes.shuffleEnabled
        )
    )
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _catalogDesyncEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val catalogDesyncEvents: SharedFlow<Unit> = _catalogDesyncEvents.asSharedFlow()

    private var controller: MediaController? = null
    private var queueState = PlaybackQueueState()
    private var pendingPlayWhenReady = false
    private var pendingPositionMs = 0L
    private var desiredRepeatMode = initialModes.repeatMode
    private var isShuffleEnabled = initialModes.shuffleEnabled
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
            if (queueState.items.isNotEmpty()) {
                persistQueueState()
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            updatePlaybackState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            desiredRepeatMode = repeatMode.toDomainRepeatMode()
            updatePlaybackState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            if (shuffleModeEnabled) {
                controller?.shuffleModeEnabled = false
            }
            updatePlaybackState()
        }

        override fun onPlayerError(error: PlaybackException) {
            syncCurrentIndexFromController()
            val failingIdx = queueState.currentIndex
            val failingTrack = queueState.items.getOrNull(failingIdx)?.track
            val isIoOrSourceError = error.errorCode in 2000..2999
            val isUnreadable = failingTrack != null && !isSourceReadable(failingTrack.sourceRef)

            if (isIoOrSourceError || isUnreadable) {
                _catalogDesyncEvents.tryEmit(Unit)
                if (failingIdx in queueState.items.indices) {
                    removeFromQueue(failingIdx)
                    return
                }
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
                    ctrl.repeatMode = desiredRepeatMode.toPlayerRepeatMode()
                    ctrl.addListener(playerListener)
                    if (queueState.items.isNotEmpty() && ctrl.mediaItemCount == 0) {
                        val mediaItems = queueState.items.map { it.toMediaItem() }
                        val startIndex = queueState.currentIndex.coerceIn(0, mediaItems.lastIndex)
                        ctrl.setMediaItems(mediaItems, startIndex, pendingPositionMs)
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

    private fun RepeatMode.toPlayerRepeatMode(): Int = when (this) {
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
    }

    private fun Int.toDomainRepeatMode(): RepeatMode = when (this) {
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        else -> RepeatMode.OFF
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

    private fun isSourceReadable(sourceRef: String): Boolean {
        return runCatching {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(sourceRef), "r")?.use { true }
                ?: false
        }.getOrDefault(false)
    }

    private fun syncCurrentIndexFromController() {
        val ctrl = controller ?: return
        val controllerIdx = ctrl.currentMediaItemIndex
        if (controllerIdx in queueState.items.indices) {
            queueState = queueState.selectIndex(controllerIdx)
        }
    }

    private fun persistPlaybackModes() {
        queueStorage?.savePlaybackModes(
            PlaybackModePreferences(
                repeatMode = desiredRepeatMode,
                shuffleEnabled = isShuffleEnabled
            )
        )
    }

    private fun persistQueueState(positionOverrideMs: Long? = null) {
        val storage = queueStorage ?: return
        if (queueState.items.isEmpty()) {
            storage.clearSnapshot()
            return
        }
        val position = (positionOverrideMs ?: controller?.currentPosition ?: pendingPositionMs)
            .coerceAtLeast(0L)
        storage.saveSnapshot(
            queueState.toSnapshot(
                positionMs = position,
                repeatMode = desiredRepeatMode,
                shuffleEnabled = isShuffleEnabled
            )
        )
    }

    private fun updatePlaybackState() {
        val ctrl = controller
        if (ctrl == null) {
            val currentItem = queueState.currentItem
            _playbackState.value = _playbackState.value.copy(
                currentTrack = currentItem?.track,
                queue = queueState.items,
                currentIndex = queueState.currentIndex,
                positionMs = pendingPositionMs,
                durationMs = currentItem?.track?.durationMs ?: 0L,
                repeatMode = desiredRepeatMode,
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
        val currentPos = ctrl.currentPosition.coerceAtLeast(0L)
        if (queueState.items.isNotEmpty() && ctrl.mediaItemCount > 0) {
            pendingPositionMs = currentPos
        }

        _playbackState.value = PlaybackState(
            currentTrack = currentTrack,
            queue = queueState.items,
            currentIndex = resolvedIndex,
            isPlaying = ctrl.isPlaying,
            positionMs = if (ctrl.mediaItemCount > 0) currentPos else pendingPositionMs,
            durationMs = ctrl.duration.takeIf { it > 0 } ?: (currentTrack?.durationMs ?: 0L),
            repeatMode = desiredRepeatMode,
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
            pendingPositionMs = 0L
            controller?.let { ctrl ->
                ctrl.stop()
                ctrl.clearMediaItems()
            }
            persistQueueState(0L)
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
        pendingPositionMs = 0L

        val selectedTrack = queueState.currentItem?.track
        if (selectedTrack != null && !isSourceReadable(selectedTrack.sourceRef)) {
            _catalogDesyncEvents.tryEmit(Unit)
        }

        val ctrl = controller
        val mediaItems = queueState.items.map { it.toMediaItem() }
        if (ctrl != null) {
            ctrl.shuffleModeEnabled = false
            ctrl.setMediaItems(mediaItems, queueState.currentIndex, 0L)
            ctrl.prepare()
            ctrl.play()
        }
        persistQueueState(0L)
        updatePlaybackState()
    }

    override fun shufflePlayQueue(tracks: List<Track>): Result<Unit> = runCatching {
        if (tracks.isEmpty()) return@runCatching
        isShuffleEnabled = true
        persistPlaybackModes()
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
                pendingPositionMs = 0L
                ctrl.setMediaItems(addedMediaItems, 0, 0L)
                ctrl.prepare()
            } else {
                ctrl.addMediaItems(addedMediaItems)
            }
        }
        persistQueueState(if (wasEmpty) 0L else null)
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
                pendingPositionMs = 0L
                ctrl.setMediaItems(addedMediaItems, 0, 0L)
                ctrl.prepare()
            } else {
                ctrl.addMediaItems(insertIndex, addedMediaItems)
            }
        }
        persistQueueState(if (wasEmpty) 0L else null)
        updatePlaybackState()
    }

    override fun playQueueItemAt(index: Int): Result<Unit> = runCatching {
        if (index !in queueState.items.indices) return@runCatching
        queueState = queueState.selectIndex(index)
        lastKnownIndex = index
        pendingPlayWhenReady = true
        pendingPositionMs = 0L
        val targetTrack = queueState.items.getOrNull(index)?.track
        if (targetTrack != null && !isSourceReadable(targetTrack.sourceRef)) {
            _catalogDesyncEvents.tryEmit(Unit)
        }
        controller?.let { ctrl ->
            ctrl.seekTo(index, 0L)
            if (ctrl.playbackState == Player.STATE_IDLE || ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.prepare()
            }
            ctrl.play()
        }
        persistQueueState(0L)
        updatePlaybackState()
    }

    override fun removeFromQueue(index: Int): Result<Unit> = runCatching {
        if (index !in queueState.items.indices) return@runCatching
        syncCurrentIndexFromController()
        val removedCurrent = index == queueState.currentIndex
        queueState = queueState.removeAt(index)
        lastKnownIndex = queueState.currentIndex
        val ctrl = controller
        if (queueState.items.isEmpty()) {
            pendingPlayWhenReady = false
            pendingPositionMs = 0L
            ctrl?.stop()
            ctrl?.clearMediaItems()
        } else {
            if (removedCurrent) pendingPositionMs = 0L
            ctrl?.removeMediaItem(index)
        }
        persistQueueState(if (removedCurrent || queueState.items.isEmpty()) 0L else null)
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
        persistQueueState()
        updatePlaybackState()
    }

    override fun clearQueue(): Result<Unit> = runCatching {
        queueState = queueState.clear()
        lastKnownIndex = -1
        pendingPlayWhenReady = false
        pendingPositionMs = 0L
        controller?.let { ctrl ->
            ctrl.stop()
            ctrl.clearMediaItems()
        }
        persistQueueState(0L)
        updatePlaybackState()
    }

    override fun restoreQueue(availableTracks: List<Track>): Result<Unit> = runCatching {
        if (queueState.items.isNotEmpty()) return@runCatching
        val snapshot = queueStorage?.loadSnapshot() ?: return@runCatching
        val restored = PlaybackQueueState.restoreFromSnapshot(snapshot, availableTracks)
        if (restored.items.isEmpty()) {
            queueStorage.clearSnapshot()
            return@runCatching
        }

        queueState = restored
        lastKnownIndex = restored.currentIndex
        pendingPlayWhenReady = false
        val maxDuration = (restored.currentItem?.track?.durationMs ?: 0L).coerceAtLeast(0L)
        pendingPositionMs = snapshot.positionMs.coerceIn(0L, maxDuration)

        val ctrl = controller
        if (ctrl != null) {
            ctrl.shuffleModeEnabled = false
            ctrl.repeatMode = desiredRepeatMode.toPlayerRepeatMode()
            ctrl.setMediaItems(
                restored.items.map { it.toMediaItem() },
                restored.currentIndex,
                pendingPositionMs
            )
            ctrl.prepare()
        }
        updatePlaybackState()
    }

    override fun syncQueueWithCatalog(availableTracks: List<Track>): Result<Unit> = runCatching {
        if (queueState.items.isEmpty()) return@runCatching
        syncCurrentIndexFromController()
        val result = queueState.reconcileWithCatalog(availableTracks)
        if (!result.hasChanges) return@runCatching

        val ctrl = controller
        if (result.state.items.isEmpty()) {
            pendingPlayWhenReady = false
            pendingPositionMs = 0L
            ctrl?.stop()
            ctrl?.clearMediaItems()
        } else if (ctrl != null) {
            result.removedIndices.sortedDescending().forEach { idx ->
                if (idx in 0 until ctrl.mediaItemCount) {
                    ctrl.removeMediaItem(idx)
                }
            }
        }

        queueState = result.state
        lastKnownIndex = queueState.currentIndex
        if (result.state.items.isEmpty()) {
            pendingPlayWhenReady = false
            pendingPositionMs = 0L
        }
        persistQueueState()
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
        persistQueueState()
        updatePlaybackState()
    }

    override fun pause(): Result<Unit> = runCatching {
        controller?.pause()
        persistQueueState()
        updatePlaybackState()
    }

    override fun seekTo(positionMs: Long): Result<Unit> = runCatching {
        val clampedPos = positionMs.coerceAtLeast(0L)
        pendingPositionMs = clampedPos
        controller?.seekTo(clampedPos)
        persistQueueState(clampedPos)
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
        desiredRepeatMode = mode
        controller?.repeatMode = mode.toPlayerRepeatMode()
        persistPlaybackModes()
        persistQueueState()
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
        persistPlaybackModes()
        persistQueueState()
        updatePlaybackState()
    }

    override fun release(): Result<Unit> = runCatching {
        if (queueState.items.isNotEmpty()) {
            persistQueueState()
        }
        queueState = queueState.clear()
        lastKnownIndex = -1
        pendingPlayWhenReady = false
        pendingPositionMs = 0L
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
