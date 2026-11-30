package com.lorypants.musicplayer.data.di

import android.content.Context
import com.lorypants.musicplayer.data.local.db.MusicDatabase
import com.lorypants.musicplayer.data.local.prefs.FolderPreferences
import com.lorypants.musicplayer.data.local.prefs.PlaybackQueuePreferences
import com.lorypants.musicplayer.data.local.prefs.SortPreferences
import com.lorypants.musicplayer.data.local.scanner.LocalMp3Scanner
import com.lorypants.musicplayer.data.playback.ServiceAudioPlaybackAdapter
import com.lorypants.musicplayer.data.repository.LibraryPreferencesRepositoryImpl
import com.lorypants.musicplayer.data.repository.MusicCatalogRepositoryImpl
import com.lorypants.musicplayer.domain.port.`in`.ManagePlaylistUseCase
import com.lorypants.musicplayer.domain.port.`in`.ManageQueueUseCase
import com.lorypants.musicplayer.domain.port.`in`.PlayTrackFromListUseCase
import com.lorypants.musicplayer.domain.port.`in`.ToggleFavoriteUseCase
import com.lorypants.musicplayer.domain.port.out.AudioPlaybackPort
import com.lorypants.musicplayer.domain.port.out.LibraryPreferencesPort
import com.lorypants.musicplayer.domain.port.out.MusicCatalogPort
import com.lorypants.musicplayer.domain.port.out.PlaybackQueueStoragePort
import com.lorypants.musicplayer.domain.port.out.SortPreferencesPort
import com.lorypants.musicplayer.domain.usecase.ManagePlaylistUseCaseImpl
import com.lorypants.musicplayer.domain.usecase.ManageQueueUseCaseImpl
import com.lorypants.musicplayer.domain.usecase.PlayTrackFromListUseCaseImpl
import com.lorypants.musicplayer.domain.usecase.ToggleFavoriteUseCaseImpl

class MusicPlayerContainer(context: Context) {
    private val appContext = context.applicationContext

    private val database = MusicDatabase.getInstance(appContext)
    private val libraryDao = database.libraryDao()
    val scanner = LocalMp3Scanner(appContext)
    val folderPreferences = FolderPreferences(appContext)
    val sortPreferencesPort: SortPreferencesPort = SortPreferences(appContext)
    val playbackQueueStoragePort: PlaybackQueueStoragePort = PlaybackQueuePreferences(appContext)

    val musicCatalogPort: MusicCatalogPort = MusicCatalogRepositoryImpl(scanner, libraryDao, folderPreferences)
    val libraryPreferencesPort: LibraryPreferencesPort = LibraryPreferencesRepositoryImpl(
        libraryDao = libraryDao,
        musicCatalogPort = musicCatalogPort,
        folderPreferences = folderPreferences
    )
    val audioPlaybackPort: AudioPlaybackPort = ServiceAudioPlaybackAdapter(
        context = appContext,
        queueStorage = playbackQueueStoragePort
    )

    val playTrackFromListUseCase: PlayTrackFromListUseCase = PlayTrackFromListUseCaseImpl(audioPlaybackPort)
    val manageQueueUseCase: ManageQueueUseCase = ManageQueueUseCaseImpl(audioPlaybackPort)
    val toggleFavoriteUseCase: ToggleFavoriteUseCase = ToggleFavoriteUseCaseImpl(libraryPreferencesPort)
    val managePlaylistUseCase: ManagePlaylistUseCase = ManagePlaylistUseCaseImpl(libraryPreferencesPort)
}
