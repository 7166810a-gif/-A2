package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackAnalysisEntity::class,
        TrackBehaviorEntity::class,
        ArtistPrefEntity::class,
        TagOverrideEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        LyricsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class RhythmDatabase : RoomDatabase() {
    abstract fun rhythmDao(): RhythmDao

    companion object {
        @Volatile
        private var INSTANCE: RhythmDatabase? = null

        fun getInstance(context: Context): RhythmDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RhythmDatabase::class.java,
                    "rhythm_local.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
