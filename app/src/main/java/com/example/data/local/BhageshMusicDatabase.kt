package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DownloadedSongEntity::class,
        LocalAudioEntity::class,
        OfflinePlaylistEntity::class,
        OfflinePlaylistTrackEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BhageshMusicDatabase : RoomDatabase() {
    abstract fun musicDao(): MusicDao

    companion object {
        @Volatile
        private var INSTANCE: BhageshMusicDatabase? = null

        fun getInstance(context: Context): BhageshMusicDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BhageshMusicDatabase::class.java,
                    "bhagesh_music_offline.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
