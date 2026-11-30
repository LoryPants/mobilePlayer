package com.lorypants.musicplayer.domain.port.out

import com.lorypants.musicplayer.domain.model.LibrarySortPreferences

interface SortPreferencesPort {
    fun getSortPreferences(): LibrarySortPreferences
    fun saveSortPreferences(preferences: LibrarySortPreferences)
}
