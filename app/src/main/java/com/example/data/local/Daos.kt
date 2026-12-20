package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RadioDao {
    @Query("SELECT * FROM radio_stations WHERE isFavorite = 1 ORDER BY name ASC")
    fun observeFavorites(): Flow<List<RadioStationEntity>>

    @Query("SELECT * FROM radio_stations WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 12")
    fun observeRecent(): Flow<List<RadioStationEntity>>

    @Query("SELECT * FROM radio_stations WHERE stationUuid = :uuid LIMIT 1")
    suspend fun getByUuid(uuid: String): RadioStationEntity?

    @Query("SELECT * FROM radio_stations")
    suspend fun getAllOnce(): List<RadioStationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(station: RadioStationEntity)

    @Query("UPDATE radio_stations SET isFavorite = :favorite WHERE stationUuid = :uuid")
    suspend fun setFavorite(uuid: String, favorite: Boolean)

    @Query("UPDATE radio_stations SET lastPlayedAt = :timestamp WHERE stationUuid = :uuid")
    suspend fun updateLastPlayed(uuid: String, timestamp: Long)

    @Query("DELETE FROM radio_stations WHERE stationUuid = :uuid")
    suspend fun deleteByUuid(uuid: String)
}

@Dao
interface PodcastDao {
    @Query("SELECT * FROM podcasts ORDER BY title ASC")
    fun observeAll(): Flow<List<PodcastEntity>>

    @Query("SELECT * FROM podcasts WHERE feedUrl = :feedUrl LIMIT 1")
    fun observeByUrl(feedUrl: String): Flow<PodcastEntity?>

    @Query("SELECT * FROM podcasts WHERE feedUrl = :feedUrl LIMIT 1")
    suspend fun getByUrl(feedUrl: String): PodcastEntity?

    @Query("SELECT * FROM podcasts")
    suspend fun getAllOnce(): List<PodcastEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(podcast: PodcastEntity)

    @Update
    suspend fun update(podcast: PodcastEntity)

    @Query("DELETE FROM podcasts WHERE feedUrl = :feedUrl")
    suspend fun deleteByUrl(feedUrl: String)
}

@Dao
interface EpisodeDao {
    @Query("SELECT * FROM episodes WHERE podcastFeedUrl = :feedUrl ORDER BY publishedAt DESC")
    fun observeByPodcast(feedUrl: String): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE isInInbox = 1 AND isPlayed = 0 ORDER BY publishedAt DESC LIMIT 100")
    fun observeInbox(): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE downloadStatus IN ('COMPLETED', 'DOWNLOADING', 'QUEUED') ORDER BY publishedAt DESC")
    fun observeDownloads(): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE positionMs > 0 AND isPlayed = 0 ORDER BY lastPlayedAt DESC LIMIT 10")
    fun observeInProgress(): Flow<List<EpisodeEntity>>

    @Query("SELECT * FROM episodes WHERE guid = :guid LIMIT 1")
    fun observeByGuid(guid: String): Flow<EpisodeEntity?>

    @Query("SELECT * FROM episodes WHERE guid = :guid LIMIT 1")
    suspend fun getByGuid(guid: String): EpisodeEntity?

    @Query("SELECT * FROM episodes WHERE title LIKE '%' || :query || '%' OR podcastTitle LIKE '%' || :query || '%' ORDER BY publishedAt DESC LIMIT 40")
    suspend fun searchLocal(query: String): List<EpisodeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(episodes: List<EpisodeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(episode: EpisodeEntity)

    @Query("UPDATE episodes SET positionMs = :positionMs, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END, lastPlayedAt = :timestamp, isInInbox = 0 WHERE guid = :guid")
    suspend fun updateProgress(guid: String, positionMs: Long, durationMs: Long, timestamp: Long)

    @Query("UPDATE episodes SET isPlayed = :played, isInInbox = 0, positionMs = CASE WHEN :played = 1 THEN 0 ELSE positionMs END WHERE guid = :guid")
    suspend fun setPlayed(guid: String, played: Boolean)

    @Query("UPDATE episodes SET isInInbox = :inInbox WHERE guid = :guid")
    suspend fun setInInbox(guid: String, inInbox: Boolean)

    @Query("UPDATE episodes SET isFavorite = :favorite WHERE guid = :guid")
    suspend fun setFavorite(guid: String, favorite: Boolean)

    @Query("SELECT guid FROM episodes WHERE podcastFeedUrl = :feedUrl")
    suspend fun getGuidsByPodcast(feedUrl: String): List<String>

    @Query("SELECT localFilePath FROM episodes WHERE guid IN (:guids) AND localFilePath IS NOT NULL")
    suspend fun getLocalPathsByGuids(guids: List<String>): List<String>

    @Query("UPDATE episodes SET isInInbox = :inInbox WHERE guid IN (:guids)")
    suspend fun setInInboxBatch(guids: List<String>, inInbox: Boolean)

    @Query("UPDATE episodes SET isPlayed = :played, isInInbox = 0, positionMs = CASE WHEN :played = 1 THEN 0 ELSE positionMs END WHERE guid IN (:guids)")
    suspend fun setPlayedBatch(guids: List<String>, played: Boolean)

    @Query("UPDATE episodes SET downloadStatus = 'NONE', downloadProgress = 0, localFilePath = NULL WHERE guid IN (:guids)")
    suspend fun clearDownloadsBatch(guids: List<String>)

    @Query("UPDATE episodes SET downloadStatus = :status, downloadProgress = :progress, localFilePath = :localPath WHERE guid = :guid")
    suspend fun updateDownload(guid: String, status: String, progress: Int, localPath: String?)
}

@Dao
interface AudiobookDao {
    @Query("SELECT * FROM audiobooks ORDER BY lastPlayedAt DESC, addedAt DESC")
    fun observeAll(): Flow<List<AudiobookEntity>>

    @Query("SELECT * FROM audiobooks WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<AudiobookEntity?>

    @Query("SELECT * FROM audiobooks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AudiobookEntity?

    @Query("SELECT * FROM audiobooks")
    suspend fun getAllOnce(): List<AudiobookEntity>

    @Query("SELECT * FROM audiobook_chapters WHERE audiobookId = :bookId ORDER BY chapterIndex ASC")
    fun observeChapters(bookId: String): Flow<List<AudiobookChapterEntity>>

    @Query("SELECT * FROM audiobook_chapters WHERE audiobookId = :bookId ORDER BY chapterIndex ASC")
    suspend fun getChaptersOnce(bookId: String): List<AudiobookChapterEntity>

    @Query("SELECT * FROM audiobook_chapters WHERE chapterId = :chapterId LIMIT 1")
    suspend fun getChapterById(chapterId: String): AudiobookChapterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: AudiobookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChapters(chapters: List<AudiobookChapterEntity>)

    @Query("UPDATE audiobooks SET currentChapterIndex = :chapterIndex, currentPositionMs = :positionMs, lastPlayedAt = :timestamp WHERE id = :bookId")
    suspend fun updateProgress(bookId: String, chapterIndex: Int, positionMs: Long, timestamp: Long)

    @Query("UPDATE audiobooks SET preferredSpeed = :speed WHERE id = :bookId")
    suspend fun updateSpeed(bookId: String, speed: Float?)

    @Query("UPDATE audiobook_chapters SET downloadStatus = :status, localFilePath = :localPath WHERE chapterId = :chapterId")
    suspend fun updateChapterDownload(chapterId: String, status: String, localPath: String?)

    @Query("DELETE FROM audiobooks WHERE id = :id")
    suspend fun deleteBook(id: String)
}

@Dao
interface QueueDao {
    @Query("SELECT * FROM queue_items ORDER BY positionOrder ASC")
    fun observeQueue(): Flow<List<QueueItemEntity>>

    @Query("SELECT * FROM queue_items ORDER BY positionOrder ASC")
    suspend fun getQueueOnce(): List<QueueItemEntity>

    @Query("SELECT COALESCE(MAX(positionOrder), -1) FROM queue_items")
    suspend fun getMaxOrder(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: QueueItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<QueueItemEntity>)

    @Query("DELETE FROM queue_items WHERE mediaId = :mediaId")
    suspend fun remove(mediaId: String)

    @Query("DELETE FROM queue_items")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceOrder(orderedIds: List<String>) {
        val current = getQueueOnce().associateBy { it.mediaId }
        val updated = orderedIds.mapIndexedNotNull { idx, id ->
            current[id]?.copy(positionOrder = idx)
        }
        upsertAll(updated)
    }
}

data class MediaNoteCount(
    val mediaId: String,
    val noteCount: Int
)

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE mediaId = :mediaId ORDER BY positionMs ASC")
    fun observeForMedia(mediaId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC LIMIT 500")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Query("SELECT mediaId, COUNT(*) AS noteCount FROM bookmarks GROUP BY mediaId")
    fun observeNoteCountsByMedia(): Flow<List<MediaNoteCount>>

    @Query(
        """
        SELECT c.audiobookId AS mediaId, COUNT(b.id) AS noteCount
        FROM bookmarks b
        INNER JOIN audiobook_chapters c ON b.mediaId = c.chapterId
        GROUP BY c.audiobookId
        """
    )
    fun observeNoteCountsByAudiobook(): Flow<List<MediaNoteCount>>

    @Query(
        """
        SELECT * FROM bookmarks
        WHERE label LIKE '%' || :query || '%'
           OR note LIKE '%' || :query || '%'
           OR itemTitle LIKE '%' || :query || '%'
        ORDER BY createdAt DESC
        LIMIT 60
        """
    )
    suspend fun searchNotes(query: String): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BookmarkEntity?

    @Query("SELECT * FROM bookmarks")
    suspend fun getAllOnce(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Update
    suspend fun update(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface StatsDao {
    @Query("SELECT * FROM listening_stats ORDER BY dateEpochDay DESC")
    fun observeAll(): Flow<List<ListeningStatEntity>>

    @Query("SELECT * FROM listening_stats WHERE dateEpochDay = :day AND format = :format LIMIT 1")
    suspend fun getForDayAndFormat(day: Long, format: String): ListeningStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: ListeningStatEntity)

    @Transaction
    suspend fun addListeningDelta(day: Long, format: String, listenedSec: Long, savedSec: Long) {
        val existing = getForDayAndFormat(day, format)
        if (existing == null) {
            upsert(ListeningStatEntity(day, format, listenedSec, savedSec))
        } else {
            upsert(
                existing.copy(
                    listenedSeconds = existing.listenedSeconds + listenedSec,
                    savedSeconds = existing.savedSeconds + savedSec
                )
            )
        }
    }
}
