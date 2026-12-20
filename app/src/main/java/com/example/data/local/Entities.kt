package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "radio_stations")
data class RadioStationEntity(
    @PrimaryKey val stationUuid: String,
    val name: String,
    val streamUrl: String,
    val country: String = "",
    val language: String = "",
    val tags: String = "",
    val faviconUrl: String = "",
    val bitrate: Int = 0,
    val codec: String = "",
    val isFavorite: Boolean = false,
    val isCustom: Boolean = false,
    val lastPlayedAt: Long = 0L
)

@Immutable
@Entity(tableName = "podcasts")
data class PodcastEntity(
    @PrimaryKey val feedUrl: String,
    val title: String,
    val author: String = "",
    val description: String = "",
    val artworkUrl: String = "",
    val websiteUrl: String = "",
    val preferredSpeed: Float? = null,
    val introSkipSec: Int = 0,
    val autoDownload: Boolean = false,
    val autoAddToQueue: Boolean = true,
    val subscribedAt: Long = System.currentTimeMillis(),
    val lastRefreshedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "episodes",
    foreignKeys = [
        ForeignKey(
            entity = PodcastEntity::class,
            parentColumns = ["feedUrl"],
            childColumns = ["podcastFeedUrl"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("podcastFeedUrl"),
        Index("publishedAt"),
        Index(value = ["isInInbox", "isPlayed", "publishedAt"], name = "idx_episodes_inbox_played_pub"),
        Index(value = ["downloadStatus", "publishedAt"], name = "idx_episodes_dl_pub"),
        Index(value = ["isPlayed", "positionMs", "lastPlayedAt"], name = "idx_episodes_progress")
    ]
)
data class EpisodeEntity(
    @PrimaryKey val guid: String,
    val podcastFeedUrl: String,
    val podcastTitle: String,
    val title: String,
    val descriptionHtml: String = "",
    val audioUrl: String,
    val artworkUrl: String = "",
    val publishedAt: Long = 0L,
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val isPlayed: Boolean = false,
    val isInInbox: Boolean = true,
    val isFavorite: Boolean = false,
    val downloadStatus: String = "NONE",
    val downloadProgress: Int = 0,
    val localFilePath: String? = null,
    val chaptersUrl: String? = null,
    val embeddedChaptersJson: String? = null,
    val transcriptUrl: String? = null,
    val lastPlayedAt: Long = 0L
)

@Immutable
@Entity(tableName = "audiobooks")
data class AudiobookEntity(
    @PrimaryKey val id: String,
    val sourceType: String, // LOCAL_SAF or LIBRIVOX
    val title: String,
    val author: String = "",
    val description: String = "",
    val artworkUri: String = "",
    val rootUriOrRss: String = "",
    val totalDurationMs: Long = 0L,
    val currentChapterIndex: Int = 0,
    val currentPositionMs: Long = 0L,
    val preferredSpeed: Float? = null,
    val isCompleted: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L
)

@Immutable
@Entity(
    tableName = "audiobook_chapters",
    foreignKeys = [
        ForeignKey(
            entity = AudiobookEntity::class,
            parentColumns = ["id"],
            childColumns = ["audiobookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("audiobookId")]
)
data class AudiobookChapterEntity(
    @PrimaryKey val chapterId: String,
    val audiobookId: String,
    val chapterIndex: Int,
    val title: String,
    val audioUri: String,
    val localFilePath: String? = null,
    val downloadStatus: String = "NONE",
    val durationMs: Long = 0L,
    val startOffsetMs: Long = 0L
)

@Immutable
@Entity(tableName = "queue_items")
data class QueueItemEntity(
    @PrimaryKey val mediaId: String,
    val positionOrder: Int,
    val format: String, // PODCAST or AUDIOBOOK
    val title: String,
    val subtitle: String,
    val streamUrl: String,
    val localFilePath: String? = null,
    val artworkUrl: String = "",
    val durationMs: Long = 0L,
    val parentId: String = "",
    val addedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "bookmarks", indices = [Index("mediaId")])
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaId: String,
    val format: String,
    val itemTitle: String,
    val positionMs: Long,
    val label: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "listening_stats",
    primaryKeys = ["dateEpochDay", "format"]
)
data class ListeningStatEntity(
    val dateEpochDay: Long,
    val format: String, // RADIO, PODCAST, AUDIOBOOK
    val listenedSeconds: Long = 0L,
    val savedSeconds: Long = 0L
)
