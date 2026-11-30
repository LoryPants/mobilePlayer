package com.lorypants.musicplayer.domain.port.out

import com.lorypants.musicplayer.domain.model.PersistedQueueSnapshot
import com.lorypants.musicplayer.domain.model.PlaybackModePreferences

interface PlaybackQueueStoragePort {
    fun loadSnapshot(): PersistedQueueSnapshot?
    fun saveSnapshot(snapshot: PersistedQueueSnapshot)
    fun clearSnapshot()
    fun loadPlaybackModes(): PlaybackModePreferences
    fun savePlaybackModes(modes: PlaybackModePreferences)
}
