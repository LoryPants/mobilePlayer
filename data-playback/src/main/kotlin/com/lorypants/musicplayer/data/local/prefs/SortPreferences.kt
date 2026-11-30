package com.lorypants.musicplayer.data.local.prefs

import android.content.Context
import com.lorypants.musicplayer.domain.model.AlbumSortField
import com.lorypants.musicplayer.domain.model.ArtistSortField
import com.lorypants.musicplayer.domain.model.LibrarySortPreferences
import com.lorypants.musicplayer.domain.model.PlaylistSortField
import com.lorypants.musicplayer.domain.model.SortConfig
import com.lorypants.musicplayer.domain.model.SortDirection
import com.lorypants.musicplayer.domain.model.TrackSortField
import com.lorypants.musicplayer.domain.port.out.SortPreferencesPort

class SortPreferences(context: Context) : SortPreferencesPort {
    private val prefs = context.getSharedPreferences("music_player_sort_prefs", Context.MODE_PRIVATE)

    override fun getSortPreferences(): LibrarySortPreferences {
        return LibrarySortPreferences(
            tracks = readConfig(KEY_TRACKS_FIELD, KEY_TRACKS_DIR, TrackSortField.ALPHABETICAL),
            albums = readConfig(KEY_ALBUMS_FIELD, KEY_ALBUMS_DIR, AlbumSortField.ALPHABETICAL),
            artists = readConfig(KEY_ARTISTS_FIELD, KEY_ARTISTS_DIR, ArtistSortField.ALPHABETICAL),
            favorites = readConfig(KEY_FAVORITES_FIELD, KEY_FAVORITES_DIR, TrackSortField.ALPHABETICAL),
            playlists = readConfig(KEY_PLAYLISTS_FIELD, KEY_PLAYLISTS_DIR, PlaylistSortField.ALPHABETICAL)
        )
    }

    override fun saveSortPreferences(preferences: LibrarySortPreferences) {
        prefs.edit().apply {
            writeConfig(KEY_TRACKS_FIELD, KEY_TRACKS_DIR, preferences.tracks)
            writeConfig(KEY_ALBUMS_FIELD, KEY_ALBUMS_DIR, preferences.albums)
            writeConfig(KEY_ARTISTS_FIELD, KEY_ARTISTS_DIR, preferences.artists)
            writeConfig(KEY_FAVORITES_FIELD, KEY_FAVORITES_DIR, preferences.favorites)
            writeConfig(KEY_PLAYLISTS_FIELD, KEY_PLAYLISTS_DIR, preferences.playlists)
            apply()
        }
    }

    private inline fun <reified T : Enum<T>> readConfig(
        fieldKey: String,
        dirKey: String,
        defaultField: T
    ): SortConfig<T> {
        val fieldName = prefs.getString(fieldKey, null)
        val dirName = prefs.getString(dirKey, null)
        val field = fieldName?.let { name ->
            runCatching { enumValueOf<T>(name) }.getOrNull()
        } ?: defaultField
        val direction = dirName?.let { name ->
            runCatching { enumValueOf<SortDirection>(name) }.getOrNull()
        } ?: SortDirection.ASCENDING
        return SortConfig(field = field, direction = direction)
    }

    private fun <T : Enum<T>> android.content.SharedPreferences.Editor.writeConfig(
        fieldKey: String,
        dirKey: String,
        config: SortConfig<T>
    ) {
        putString(fieldKey, config.field.name)
        putString(dirKey, config.direction.name)
    }

    companion object {
        private const val KEY_TRACKS_FIELD = "tracks_field"
        private const val KEY_TRACKS_DIR = "tracks_direction"
        private const val KEY_ALBUMS_FIELD = "albums_field"
        private const val KEY_ALBUMS_DIR = "albums_direction"
        private const val KEY_ARTISTS_FIELD = "artists_field"
        private const val KEY_ARTISTS_DIR = "artists_direction"
        private const val KEY_FAVORITES_FIELD = "favorites_field"
        private const val KEY_FAVORITES_DIR = "favorites_direction"
        private const val KEY_PLAYLISTS_FIELD = "playlists_field"
        private const val KEY_PLAYLISTS_DIR = "playlists_direction"
    }
}
