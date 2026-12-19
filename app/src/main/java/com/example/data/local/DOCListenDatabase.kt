package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        RadioStationEntity::class,
        PodcastEntity::class,
        EpisodeEntity::class,
        AudiobookEntity::class,
        AudiobookChapterEntity::class,
        QueueItemEntity::class,
        BookmarkEntity::class,
        ListeningStatEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DOCListenDatabase : RoomDatabase() {
    abstract fun radioDao(): RadioDao
    abstract fun podcastDao(): PodcastDao
    abstract fun episodeDao(): EpisodeDao
    abstract fun audiobookDao(): AudiobookDao
    abstract fun queueDao(): QueueDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun statsDao(): StatsDao

    companion object {
        @Volatile
        private var INSTANCE: DOCListenDatabase? = null

        fun getInstance(context: Context): DOCListenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DOCListenDatabase::class.java,
                    "doclisten_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
