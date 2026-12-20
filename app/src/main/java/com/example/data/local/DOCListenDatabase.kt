package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 2,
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

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `idx_episodes_inbox_played_pub` ON `episodes` (`isInInbox`, `isPlayed`, `publishedAt`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `idx_episodes_dl_pub` ON `episodes` (`downloadStatus`, `publishedAt`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `idx_episodes_progress` ON `episodes` (`isPlayed`, `positionMs`, `lastPlayedAt`)"
                )
            }
        }

        fun getInstance(context: Context): DOCListenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DOCListenDatabase::class.java,
                    "doclisten_local.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
