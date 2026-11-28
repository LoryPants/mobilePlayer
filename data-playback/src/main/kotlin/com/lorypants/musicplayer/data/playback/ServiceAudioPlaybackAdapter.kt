package com.lorypants.musicplayer.data.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.lorypants.musicplayer.domain.model.PlaybackState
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
    private var currentQueue: List<Track> = emptyList()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updatePlaybackState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updatePlaybackState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            updatePlaybackState()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            updatePlaybackState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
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
                    ctrl.addListener(playerListener)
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

    private fun updatePlaybackState() {
        val ctrl = controller ?: return
        val currentIdx = ctrl.currentMediaItemIndex
        val currentTrack = currentQueue.getOrNull(currentIdx)

        val repeatMode = when (ctrl.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }

        _playbackState.value = PlaybackState(
            currentTrack = currentTrack,
            queue = currentQueue,
            isPlaying = ctrl.isPlaying,
            positionMs = ctrl.currentPosition.coerceAtLeast(0L),
            durationMs = ctrl.duration.takeIf { it > 0 } ?: (currentTrack?.durationMs ?: 0L),
            repeatMode = repeatMode,
            shuffleEnabled = ctrl.shuffleModeEnabled
        )
    }

    override fun playQueue(tracks: List<Track>, startIndex: Int): Result<Unit> = runCatching {
        currentQueue = tracks
        val mediaItems = tracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id.value)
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

        val ctrl = controller
        if (ctrl != null) {
            ctrl.setMediaItems(mediaItems, startIndex.coerceIn(0, tracks.size - 1), 0L)
            ctrl.prepare()
            ctrl.play()
            updatePlaybackState()
        } else {
            // If controller is still connecting, we ensure state has the queue
            _playbackState.value = _playbackState.value.copy(
                queue = tracks,
                currentTrack = tracks.getOrNull(startIndex)
            )
        }
    }

    override fun playOrTogglePause(): Result<Unit> = runCatching {
        val ctrl = controller ?: return@runCatching
        if (ctrl.isPlaying) {
            ctrl.pause()
        } else {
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
        controller?.shuffleModeEnabled = enabled
        updatePlaybackState()
    }

    override fun release(): Result<Unit> = runCatching {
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
