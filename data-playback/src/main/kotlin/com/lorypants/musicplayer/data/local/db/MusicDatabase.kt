package com.lorypants.musicplayer.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.lorypants.musicplayer.data.local.prefs.FolderPreferences
import com.lorypants.musicplayer.domain.model.PlaylistFolderScope

@Database(
    entities = [
        FavoriteTrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        CachedTrackEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile
        private var instance: MusicDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN customArtworkUri TEXT")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS cached_tracks (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        artistName TEXT NOT NULL,
                        albumTitle TEXT NOT NULL,
                        durationMs INTEGER NOT NULL,
                        contentUri TEXT NOT NULL,
                        artworkUri TEXT,
                        year TEXT,
                        trackNumber INTEGER,
                        relativePath TEXT,
                        individualArtists TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private fun buildMigration3To4(context: Context): Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN folderUri TEXT")
                val fallbackFolderUri = PlaylistFolderScope.normalizeFolderUri(
                    FolderPreferences(context).getSelectedFolderUri()
                )

                val playlistIds = mutableListOf<String>()
                db.query("SELECT playlistId FROM playlists WHERE folderUri IS NULL").use { cursor ->
                    while (cursor.moveToNext()) {
                        playlistIds.add(cursor.getString(0))
                    }
                }

                for (playlistId in playlistIds) {
                    val trackIds = mutableListOf<String>()
                    db.query(
                        "SELECT trackId FROM playlist_tracks WHERE playlistId = ? ORDER BY position ASC",
                        arrayOf(playlistId)
                    ).use { trackCursor ->
                        while (trackCursor.moveToNext()) {
                            trackIds.add(trackCursor.getString(0))
                        }
                    }

                    val inferred = PlaylistFolderScope.inferFolderUriFromTracks(trackIds, fallbackFolderUri)
                    if (inferred != null) {
                        db.execSQL(
                            "UPDATE playlists SET folderUri = ? WHERE playlistId = ?",
                            arrayOf<Any>(inferred, playlistId)
                        )
                    }
                }
            }
        }

        fun getInstance(context: Context): MusicDatabase {
            return instance ?: synchronized(this) {
                val appContext = context.applicationContext
                instance ?: Room.databaseBuilder(
                    appContext,
                    MusicDatabase::class.java,
                    "music_player.db"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, buildMigration3To4(appContext))
                .fallbackToDestructiveMigration(true)
                .build().also { instance = it }
            }
        }
    }
}
