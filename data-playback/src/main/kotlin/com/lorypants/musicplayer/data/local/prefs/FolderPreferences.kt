package com.lorypants.musicplayer.data.local.prefs

import android.content.Context

class FolderPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("music_player_folder_prefs", Context.MODE_PRIVATE)

    fun getSelectedFolderUri(): String? = prefs.getString(KEY_FOLDER_URI, null)

    fun setSelectedFolderUri(uri: String?) {
        prefs.edit().apply {
            if (uri != null) {
                putString(KEY_FOLDER_URI, uri)
            } else {
                remove(KEY_FOLDER_URI)
            }
            apply()
        }
    }

    companion object {
        private const val KEY_FOLDER_URI = "selected_folder_uri"
    }
}
