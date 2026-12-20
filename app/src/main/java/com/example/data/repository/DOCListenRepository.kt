package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.AudiobookChapterEntity
import com.example.data.local.AudiobookEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.DOCListenDatabase
import com.example.data.local.EpisodeEntity
import com.example.data.local.PodcastEntity
import com.example.data.local.QueueItemEntity
import com.example.data.local.RadioStationEntity
import com.example.data.model.AudiobookCatalogSource
import com.example.data.model.AudiobookSource
import com.example.data.model.ChapterItem
import com.example.data.model.LibriVoxBookPreview
import com.example.data.model.ListeningSummary
import com.example.data.model.MediaFormat
import com.example.data.model.PlayableAudio
import com.example.data.model.PodcastDirectorySource
import com.example.data.model.PodcastSearchResult
import com.example.data.model.RadioStationPreview
import com.example.data.model.TranscriptCue
import kotlinx.coroutines.flow.first
import com.example.data.remote.OpenAudioApis
import com.example.data.remote.OpmlFeedEntry
import com.example.data.remote.RssAndOpmlParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class StudyExportSelection(
    val includeAudio: Boolean = true,
    val includeMarkdown: Boolean = true,
    val includeTranscriptVtt: Boolean = false
) {
    val hasAnyFile: Boolean get() = includeAudio || includeMarkdown || includeTranscriptVtt
}

class DOCListenRepository(
    private val context: Context,
    private val db: DOCListenDatabase,
    private val apis: OpenAudioApis
) {
    private val workManager = WorkManager.getInstance(context)
    private val exportHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    // --- Reactive Observations ---
    val favoriteRadios: Flow<List<RadioStationEntity>> = db.radioDao().observeFavorites()
    val recentRadios: Flow<List<RadioStationEntity>> = db.radioDao().observeRecent()
    val subscribedPodcasts: Flow<List<PodcastEntity>> = db.podcastDao().observeAll()
    val inboxEpisodes: Flow<List<EpisodeEntity>> = db.episodeDao().observeInbox()
    val downloadedEpisodes: Flow<List<EpisodeEntity>> = db.episodeDao().observeDownloads()
    val inProgressEpisodes: Flow<List<EpisodeEntity>> = db.episodeDao().observeInProgress()
    val audiobooks: Flow<List<AudiobookEntity>> = db.audiobookDao().observeAll()
    val queueItems: Flow<List<QueueItemEntity>> = db.queueDao().observeQueue()
    val allBookmarks: Flow<List<BookmarkEntity>> = db.bookmarkDao().observeAll()
    val noteCountsByMedia: Flow<Map<String, Int>> = db.bookmarkDao().observeNoteCountsByMedia()
        .map { rows -> rows.associate { it.mediaId to it.noteCount } }
    val noteCountsByAudiobook: Flow<Map<String, Int>> = db.bookmarkDao().observeNoteCountsByAudiobook()
        .map { rows -> rows.associate { it.mediaId to it.noteCount } }

    val listeningSummary: Flow<ListeningSummary> = db.statsDao().observeAll().map { rows ->
        val radioSec = rows.filter { it.format == MediaFormat.RADIO.name }.sumOf { it.listenedSeconds }
        val podSec = rows.filter { it.format == MediaFormat.PODCAST.name }.sumOf { it.listenedSeconds }
        val bookSec = rows.filter { it.format == MediaFormat.AUDIOBOOK.name }.sumOf { it.listenedSeconds }
        val savedSec = rows.sumOf { it.savedSeconds }
        val days = rows.map { it.dateEpochDay }.distinct().size
        ListeningSummary(
            totalSeconds = radioSec + podSec + bookSec,
            savedSeconds = savedSec,
            radioSeconds = radioSec,
            podcastSeconds = podSec,
            audiobookSeconds = bookSec,
            activeDays = days
        )
    }

    fun observePodcast(feedUrl: String): Flow<PodcastEntity?> = db.podcastDao().observeByUrl(feedUrl)
    fun observeEpisodes(feedUrl: String): Flow<List<EpisodeEntity>> = db.episodeDao().observeByPodcast(feedUrl)
    fun observeAudiobook(bookId: String): Flow<AudiobookEntity?> = db.audiobookDao().observeById(bookId)
    fun observeAudiobookChapters(bookId: String): Flow<List<AudiobookChapterEntity>> = db.audiobookDao().observeChapters(bookId)
    fun observeBookmarksForMedia(mediaId: String): Flow<List<BookmarkEntity>> = db.bookmarkDao().observeForMedia(mediaId)

    // --- Radio Operations ---
    suspend fun fetchTopRadios(): List<RadioStationPreview> = apis.fetchTopRadioStations()

    suspend fun searchRadios(query: String, tag: String = "", countryCode: String = ""): List<RadioStationPreview> =
        apis.searchRadioStations(query = query, tag = tag, countryCode = countryCode)

    suspend fun toggleRadioFavorite(preview: RadioStationPreview) {
        val existing = db.radioDao().getByUuid(preview.stationUuid)
        if (existing != null) {
            db.radioDao().setFavorite(preview.stationUuid, !existing.isFavorite)
        } else {
            db.radioDao().upsert(
                RadioStationEntity(
                    stationUuid = preview.stationUuid,
                    name = preview.name,
                    streamUrl = preview.streamUrl,
                    country = preview.country,
                    language = preview.language,
                    tags = preview.tags,
                    faviconUrl = preview.faviconUrl,
                    bitrate = preview.bitrate,
                    codec = preview.codec,
                    isFavorite = true
                )
            )
        }
    }

    suspend fun toggleRadioFavoriteByEntity(entity: RadioStationEntity) {
        db.radioDao().setFavorite(entity.stationUuid, !entity.isFavorite)
    }

    suspend fun addCustomRadio(name: String, streamUrl: String, tags: String = "Personalizada"): RadioStationEntity {
        val entity = RadioStationEntity(
            stationUuid = "custom_${UUID.randomUUID()}",
            name = name.trim(),
            streamUrl = streamUrl.trim(),
            country = "Local",
            tags = tags.trim(),
            isFavorite = true,
            isCustom = true
        )
        db.radioDao().upsert(entity)
        return entity
    }

    suspend fun recordRadioPlayed(station: RadioStationPreview) {
        val existing = db.radioDao().getByUuid(station.stationUuid)
        val now = System.currentTimeMillis()
        if (existing != null) {
            db.radioDao().updateLastPlayed(station.stationUuid, now)
        } else {
            db.radioDao().upsert(
                RadioStationEntity(
                    stationUuid = station.stationUuid,
                    name = station.name,
                    streamUrl = station.streamUrl,
                    country = station.country,
                    language = station.language,
                    tags = station.tags,
                    faviconUrl = station.faviconUrl,
                    bitrate = station.bitrate,
                    codec = station.codec,
                    isFavorite = false,
                    lastPlayedAt = now
                )
            )
        }
        apis.registerRadioClick(station.stationUuid)
    }

    // --- Podcast Operations ---
    suspend fun searchPodcastsRemote(
        query: String,
        source: PodcastDirectorySource = PodcastDirectorySource.FYYD
    ): List<PodcastSearchResult> = apis.searchPodcasts(query = query, source = source)

    suspend fun subscribeToPodcastRss(feedUrl: String, wifiOnly: Boolean): Result<PodcastEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanUrl = feedUrl.trim()
                val xml = apis.fetchRawText(cleanUrl)
                val parsed = RssAndOpmlParser.parsePodcastRss(cleanUrl, xml)
                val existing = db.podcastDao().getByUrl(cleanUrl)
                val mergedPodcast = if (existing != null) {
                    parsed.podcast.copy(
                        preferredSpeed = existing.preferredSpeed,
                        introSkipSec = existing.introSkipSec,
                        autoDownload = existing.autoDownload,
                        autoAddToQueue = existing.autoAddToQueue,
                        subscribedAt = existing.subscribedAt,
                        lastRefreshedAt = System.currentTimeMillis()
                    )
                } else {
                    parsed.podcast
                }
                db.podcastDao().upsert(mergedPodcast)
                val existingGuids = db.episodeDao().getGuidsByPodcast(cleanUrl).toHashSet()
                db.episodeDao().insertIgnore(parsed.episodes)
                val brandNewEpisodes = parsed.episodes.filter { it.guid !in existingGuids }

                if (mergedPodcast.autoDownload && parsed.episodes.isNotEmpty()) {
                    val newest = parsed.episodes.first()
                    if (newest.downloadStatus == "NONE") {
                        enqueueEpisodeDownload(newest, wifiOnly)
                    }
                }
                if (mergedPodcast.autoAddToQueue && brandNewEpisodes.isNotEmpty()) {
                    brandNewEpisodes.take(3).forEach { ep ->
                        addToQueue(episodeToPlayable(ep, mergedPodcast), playNext = false)
                    }
                }
                mergedPodcast
            }
        }

    suspend fun refreshAllPodcasts(wifiOnly: Boolean): Int = withContext(Dispatchers.IO) {
        val feeds = db.podcastDao().getAllOnce()
        if (feeds.isEmpty()) return@withContext 0
        val semaphore = Semaphore(permits = 5)
        coroutineScope {
            feeds.map { feed ->
                async {
                    semaphore.withPermit {
                        if (subscribeToPodcastRss(feed.feedUrl, wifiOnly).isSuccess) 1 else 0
                    }
                }
            }.awaitAll().sum()
        }
    }

    suspend fun unsubscribePodcast(feedUrl: String) {
        db.podcastDao().deleteByUrl(feedUrl)
    }

    suspend fun updatePodcastSettings(
        feedUrl: String,
        preferredSpeed: Float?,
        introSkipSec: Int,
        autoDownload: Boolean,
        autoAddToQueue: Boolean
    ) {
        val current = db.podcastDao().getByUrl(feedUrl) ?: return
        db.podcastDao().update(
            current.copy(
                preferredSpeed = preferredSpeed,
                introSkipSec = introSkipSec,
                autoDownload = autoDownload,
                autoAddToQueue = autoAddToQueue
            )
        )
    }

    suspend fun markEpisodePlayed(guid: String, played: Boolean, autoDeleteFile: Boolean) {
        db.episodeDao().setPlayed(guid, played)
        if (played && autoDeleteFile) {
            deleteEpisodeDownload(guid)
        }
    }

    suspend fun archiveFromInbox(guid: String) = db.episodeDao().setInInbox(guid, false)

    suspend fun unarchiveFromInbox(guid: String) = db.episodeDao().setInInbox(guid, true)

    suspend fun markEpisodePlayedFromInboxUndo(guid: String) {
        db.episodeDao().setPlayed(guid, false)
        db.episodeDao().setInInbox(guid, true)
    }

    suspend fun archiveBatchFromInbox(guids: List<String>) {
        if (guids.isEmpty()) return
        guids.chunked(400).forEach { chunk -> db.episodeDao().setInInboxBatch(chunk, false) }
    }

    suspend fun unarchiveBatchFromInbox(guids: List<String>) {
        if (guids.isEmpty()) return
        guids.chunked(400).forEach { chunk -> db.episodeDao().setInInboxBatch(chunk, true) }
    }

    suspend fun markEpisodesPlayedBatch(guids: List<String>, played: Boolean, autoDeleteFile: Boolean) =
        withContext(Dispatchers.IO) {
            if (guids.isEmpty()) return@withContext
            guids.chunked(400).forEach { chunk -> db.episodeDao().setPlayedBatch(chunk, played) }
            if (played && autoDeleteFile) {
                deleteEpisodeDownloadsBatch(guids)
            }
        }

    suspend fun deleteEpisodeDownloadsBatch(guids: List<String>) = withContext(Dispatchers.IO) {
        if (guids.isEmpty()) return@withContext
        guids.chunked(400).forEach { chunk ->
            db.episodeDao().getLocalPathsByGuids(chunk).forEach { path ->
                runCatching { File(path).delete() }
            }
            db.episodeDao().clearDownloadsBatch(chunk)
        }
    }

    suspend fun toggleEpisodeFavorite(guid: String, favorite: Boolean) =
        db.episodeDao().setFavorite(guid, favorite)

    suspend fun enqueueEpisodeDownload(episode: EpisodeEntity, wifiOnly: Boolean) {
        db.episodeDao().updateDownload(episode.guid, "QUEUED", 0, null)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(
                Data.Builder()
                    .putString(AudioDownloadWorker.KEY_MEDIA_ID, episode.guid)
                    .putString(AudioDownloadWorker.KEY_AUDIO_URL, episode.audioUrl)
                    .putString(AudioDownloadWorker.KEY_TARGET_TYPE, AudioDownloadWorker.TYPE_EPISODE)
                    .build()
            )
            .build()
        workManager.enqueueUniqueWork(
            "dl_ep_${episode.guid.hashCode()}",
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    suspend fun deleteEpisodeDownload(guid: String) = withContext(Dispatchers.IO) {
        val ep = db.episodeDao().getByGuid(guid)
        ep?.localFilePath?.let { path -> runCatching { File(path).delete() } }
        db.episodeDao().updateDownload(guid, "NONE", 0, null)
    }

    suspend fun fetchChaptersForEpisode(episode: EpisodeEntity): List<ChapterItem> =
        withContext(Dispatchers.IO) {
            val embedded = episode.embeddedChaptersJson?.let { RssAndOpmlParser.parseJsonChapters(it) }.orEmpty()
            if (embedded.isNotEmpty()) return@withContext embedded
            val url = episode.chaptersUrl ?: return@withContext emptyList()
            runCatching {
                val raw = apis.fetchRawText(url)
                RssAndOpmlParser.parseJsonChapters(raw)
            }.getOrDefault(emptyList())
        }

    suspend fun fetchTranscript(transcriptUrl: String?): List<TranscriptCue> =
        withContext(Dispatchers.IO) {
            if (transcriptUrl.isNullOrBlank()) return@withContext emptyList()
            runCatching {
                val raw = apis.fetchRawText(transcriptUrl)
                RssAndOpmlParser.parseTranscript(raw)
            }.getOrDefault(emptyList())
        }

    // --- Audiobooks (Local SAF + LibriVox + Internet Archive) ---
    suspend fun fetchLibriVoxCatalog(
        query: String = "",
        source: AudiobookCatalogSource = AudiobookCatalogSource.LIBRIVOX,
        offset: Int = 0
    ): List<LibriVoxBookPreview> =
        apis.fetchPublicAudiobooks(query = query, source = source, offset = offset)

    suspend fun importLibriVoxBook(preview: LibriVoxBookPreview): Result<AudiobookEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (artwork, chapters) = if (preview.source == AudiobookSource.INTERNET_ARCHIVE && preview.archiveIdentifier.isNotBlank()) {
                    apis.fetchInternetArchiveChapters(preview.id, preview.archiveIdentifier)
                } else {
                    val xml = apis.fetchRawText(preview.rssUrl)
                    RssAndOpmlParser.parseLibriVoxRssChapters(preview.id, xml)
                }
                if (chapters.isEmpty()) error("No se encontraron capítulos reproducibles en este catálogo")
                val totalMs = chapters.sumOf { it.durationMs }.takeIf { it > 0 } ?: (preview.totalTimeSecs * 1000L)
                val book = AudiobookEntity(
                    id = preview.id,
                    sourceType = preview.source.name,
                    title = preview.title,
                    author = preview.author,
                    description = preview.description,
                    artworkUri = artwork.ifBlank { preview.artworkUrl },
                    rootUriOrRss = preview.rssUrl,
                    totalDurationMs = totalMs
                )
                db.audiobookDao().upsertBook(book)
                db.audiobookDao().upsertChapters(chapters)
                book
            }
        }

    suspend fun downloadLibriVoxBook(bookId: String, wifiOnly: Boolean) {
        val chapters = db.audiobookDao().getChaptersOnce(bookId)
        chapters.filter { it.downloadStatus != "COMPLETED" }.forEach { ch ->
            enqueueAudiobookChapterDownload(ch, wifiOnly)
        }
    }

    suspend fun enqueueAudiobookChapterDownload(chapter: AudiobookChapterEntity, wifiOnly: Boolean) {
        if (chapter.downloadStatus == "COMPLETED" || chapter.downloadStatus == "DOWNLOADING" || chapter.downloadStatus == "QUEUED") {
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()
        db.audiobookDao().updateChapterDownload(chapter.chapterId, "QUEUED", null)
        val req = OneTimeWorkRequestBuilder<AudioDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(
                Data.Builder()
                    .putString(AudioDownloadWorker.KEY_MEDIA_ID, chapter.chapterId)
                    .putString(AudioDownloadWorker.KEY_AUDIO_URL, chapter.audioUri)
                    .putString(AudioDownloadWorker.KEY_TARGET_TYPE, AudioDownloadWorker.TYPE_CHAPTER)
                    .build()
            )
            .build()
        workManager.enqueueUniqueWork(
            "dl_ch_${chapter.chapterId.hashCode()}",
            ExistingWorkPolicy.KEEP,
            req
        )
    }

    suspend fun importLocalAudiobookFolder(treeUri: Uri): Result<AudiobookEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = DocumentFile.fromTreeUri(context, treeUri)
                    ?: error("No se pudo abrir la carpeta seleccionada")
                val audioFiles = collectAudioFiles(root)
                    .sortedBy { it.name.orEmpty().lowercase(Locale.ROOT) }
                if (audioFiles.isEmpty()) error("No se encontraron archivos de audio (M4B, MP3, OGG, M4A) en la carpeta")

                val bookId = "local_${treeUri.toString().hashCode().toUInt().toString(16)}"
                val folderTitle = root.name?.ifBlank { "Audiolibro local" } ?: "Audiolibro local"
                var detectedAuthor = "Biblioteca local"
                val chapters = mutableListOf<AudiobookChapterEntity>()
                var totalMs = 0L

                audioFiles.forEachIndexed { idx, doc ->
                    val meta = extractLocalAudioMeta(doc.uri, doc.name.orEmpty())
                    if (idx == 0 && !meta.artist.isNullOrBlank()) detectedAuthor = meta.artist
                    totalMs += meta.durationMs
                    chapters.add(
                        AudiobookChapterEntity(
                            chapterId = "${bookId}_ch_$idx",
                            audiobookId = bookId,
                            chapterIndex = idx,
                            title = meta.title.ifBlank { "Capítulo ${idx + 1}" },
                            audioUri = doc.uri.toString(),
                            localFilePath = doc.uri.toString(),
                            downloadStatus = "COMPLETED",
                            durationMs = meta.durationMs
                        )
                    )
                }

                val book = AudiobookEntity(
                    id = bookId,
                    sourceType = AudiobookSource.LOCAL_SAF.name,
                    title = folderTitle,
                    author = detectedAuthor,
                    description = "${chapters.size} archivos locales importados vía Storage Access Framework.",
                    artworkUri = "",
                    rootUriOrRss = treeUri.toString(),
                    totalDurationMs = totalMs
                )
                db.audiobookDao().upsertBook(book)
                db.audiobookDao().upsertChapters(chapters)
                book
            }
        }

    suspend fun importSingleLocalAudiobookFile(fileUri: Uri): Result<AudiobookEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val doc = DocumentFile.fromSingleUri(context, fileUri)
                val rawName = doc?.name ?: "Audiolibro local"
                val meta = extractLocalAudioMeta(fileUri, rawName)
                val bookId = "local_file_${fileUri.toString().hashCode().toUInt().toString(16)}"
                val book = AudiobookEntity(
                    id = bookId,
                    sourceType = AudiobookSource.LOCAL_SAF.name,
                    title = meta.title.ifBlank { rawName.substringBeforeLast('.') },
                    author = meta.artist?.ifBlank { "Archivo local" } ?: "Archivo local",
                    description = "Archivo local importado (${rawName}).",
                    rootUriOrRss = fileUri.toString(),
                    totalDurationMs = meta.durationMs
                )
                val chapter = AudiobookChapterEntity(
                    chapterId = "${bookId}_ch_0",
                    audiobookId = bookId,
                    chapterIndex = 0,
                    title = book.title,
                    audioUri = fileUri.toString(),
                    localFilePath = fileUri.toString(),
                    downloadStatus = "COMPLETED",
                    durationMs = meta.durationMs
                )
                db.audiobookDao().upsertBook(book)
                db.audiobookDao().upsertChapters(listOf(chapter))
                book
            }
        }

    suspend fun deleteAudiobook(bookId: String) = withContext(Dispatchers.IO) {
        val chapters = db.audiobookDao().getChaptersOnce(bookId)
        chapters.forEach { ch ->
            val p = ch.localFilePath
            if (p != null && p.startsWith("/")) runCatching { File(p).delete() }
        }
        db.audiobookDao().deleteBook(bookId)
    }

    // --- Smart Queue ---
    suspend fun addToQueue(item: PlayableAudio, playNext: Boolean = false) {
        if (item.format == MediaFormat.RADIO) return
        val existing = db.queueDao().getQueueOnce().filter { it.mediaId != item.mediaId }
        val newEntity = QueueItemEntity(
            mediaId = item.mediaId,
            positionOrder = 0,
            format = item.format.name,
            title = item.title,
            subtitle = item.subtitle,
            streamUrl = item.streamUrl,
            localFilePath = item.localFilePath,
            artworkUrl = item.artworkUrl.orEmpty(),
            durationMs = item.durationMs,
            parentId = item.parentId
        )
        val updated = if (playNext) {
            listOf(newEntity) + existing
        } else {
            existing + newEntity
        }.mapIndexed { index, q -> q.copy(positionOrder = index) }
        db.queueDao().clearAll()
        db.queueDao().upsertAll(updated)
    }

    suspend fun removeFromQueue(mediaId: String) = db.queueDao().remove(mediaId)
    suspend fun clearQueue() = db.queueDao().clearAll()

    suspend fun getQueueSnapshot(): List<QueueItemEntity> = db.queueDao().getQueueOnce()

    suspend fun restoreQueueItem(item: QueueItemEntity, index: Int) {
        val existing = db.queueDao().getQueueOnce().filter { it.mediaId != item.mediaId }.toMutableList()
        val targetIndex = index.coerceIn(0, existing.size)
        existing.add(targetIndex, item)
        val reindexed = existing.mapIndexed { idx, q -> q.copy(positionOrder = idx) }
        db.queueDao().clearAll()
        db.queueDao().upsertAll(reindexed)
    }

    suspend fun restoreQueue(items: List<QueueItemEntity>) {
        if (items.isEmpty()) return
        val reindexed = items.mapIndexed { idx, q -> q.copy(positionOrder = idx) }
        db.queueDao().clearAll()
        db.queueDao().upsertAll(reindexed)
    }

    suspend fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val list = db.queueDao().getQueueOnce().toMutableList()
        if (fromIndex !in list.indices || toIndex !in list.indices) return
        val item = list.removeAt(fromIndex)
        list.add(toIndex, item)
        db.queueDao().replaceOrder(list.map { it.mediaId })
    }

    suspend fun peekNextInQueue(currentMediaId: String): PlayableAudio? {
        val list = db.queueDao().getQueueOnce()
        val next = list.firstOrNull { it.mediaId != currentMediaId } ?: return null
        return resolvePlayableFromQueue(next)
    }

    suspend fun popNextInQueue(currentMediaId: String): PlayableAudio? {
        val list = db.queueDao().getQueueOnce()
        val next = list.firstOrNull { it.mediaId != currentMediaId } ?: return null
        db.queueDao().remove(next.mediaId)
        return resolvePlayableFromQueue(next)
    }

    suspend fun findNextEpisodeInPodcast(podcastFeedUrl: String, currentGuid: String): PlayableAudio? {
        if (podcastFeedUrl.isBlank()) return null
        val episodes = db.episodeDao().observeByPodcast(podcastFeedUrl).first()
        if (episodes.isEmpty()) return null
        val currentIdx = episodes.indexOfFirst { it.guid == currentGuid }
        // Episodes are sorted newest-first; pick the adjacent next unplayed episode (newer if exists, else next older)
        val candidate = if (currentIdx > 0) {
            episodes.subList(0, currentIdx).lastOrNull { !it.isPlayed }
                ?: episodes.drop(currentIdx + 1).firstOrNull { !it.isPlayed }
        } else {
            episodes.firstOrNull { it.guid != currentGuid && !it.isPlayed }
        } ?: return null
        val podcast = db.podcastDao().getByUrl(podcastFeedUrl)
        return episodeToPlayable(candidate, podcast)
    }

    suspend fun resolvePlayableFromQueue(item: QueueItemEntity): PlayableAudio {
        if (item.format == MediaFormat.PODCAST.name) {
            val ep = db.episodeDao().getByGuid(item.mediaId)
            if (ep != null) {
                val pod = db.podcastDao().getByUrl(ep.podcastFeedUrl)
                return episodeToPlayable(ep, pod)
            }
        }
        return PlayableAudio(
            mediaId = item.mediaId,
            format = runCatching { MediaFormat.valueOf(item.format) }.getOrDefault(MediaFormat.PODCAST),
            title = item.title,
            subtitle = item.subtitle,
            streamUrl = item.streamUrl,
            localFilePath = item.localFilePath,
            artworkUrl = item.artworkUrl.ifBlank { null },
            durationMs = item.durationMs,
            parentId = item.parentId
        )
    }

    // --- Progress, Bookmarks, Stats ---
    suspend fun savePlaybackProgress(
        mediaId: String,
        format: MediaFormat,
        parentId: String,
        positionMs: Long,
        durationMs: Long,
        chapterIndex: Int = 0
    ) {
        val now = System.currentTimeMillis()
        when (format) {
            MediaFormat.PODCAST -> db.episodeDao().updateProgress(mediaId, positionMs, durationMs, now)
            MediaFormat.AUDIOBOOK -> if (parentId.isNotBlank()) {
                db.audiobookDao().updateProgress(parentId, chapterIndex, positionMs, now)
            }
            MediaFormat.RADIO -> Unit
        }
    }

    suspend fun recordListeningSeconds(format: MediaFormat, listenedSec: Long, savedSec: Long) {
        if (listenedSec <= 0) return
        val epochDay = System.currentTimeMillis() / 86_400_000L
        db.statsDao().addListeningDelta(epochDay, format.name, listenedSec, savedSec.coerceAtLeast(0L))
    }

    suspend fun addBookmark(
        mediaId: String,
        format: MediaFormat,
        itemTitle: String,
        positionMs: Long,
        label: String,
        note: String
    ) {
        db.bookmarkDao().insert(
            BookmarkEntity(
                mediaId = mediaId,
                format = format.name,
                itemTitle = itemTitle,
                positionMs = positionMs,
                label = label.trim().ifBlank { "Nota" },
                note = note.trim()
            )
        )
        syncLocalStudyTranscriptFile(mediaId, itemTitle)
    }

    suspend fun updateBookmark(bookmark: BookmarkEntity) {
        val cleaned = bookmark.copy(
            positionMs = bookmark.positionMs.coerceAtLeast(0L),
            label = bookmark.label.trim().ifBlank { "Nota" },
            note = bookmark.note.trim()
        )
        db.bookmarkDao().update(cleaned)
        syncLocalStudyTranscriptFile(cleaned.mediaId, cleaned.itemTitle)
    }

    suspend fun deleteBookmark(id: Long) {
        val existing = db.bookmarkDao().getById(id)
        db.bookmarkDao().deleteById(id)
        if (existing != null) {
            syncLocalStudyTranscriptFile(existing.mediaId, existing.itemTitle)
        }
    }

    suspend fun searchBookmarks(query: String): List<BookmarkEntity> =
        withContext(Dispatchers.IO) {
            db.bookmarkDao().searchNotes(query.trim())
        }

    suspend fun getAudiobookChapterById(chapterId: String): AudiobookChapterEntity? =
        db.audiobookDao().getChapterById(chapterId)

    suspend fun getAudiobookById(bookId: String): AudiobookEntity? =
        db.audiobookDao().getById(bookId)

    suspend fun getAudiobookChaptersOnce(bookId: String): List<AudiobookChapterEntity> =
        db.audiobookDao().getChaptersOnce(bookId)

    /**
     * Automatically creates/updates a local WebVTT transcript file for any audio as soon as the user
     * saves their first study note (even when the audio has no RSS transcript).
     */
    private suspend fun syncLocalStudyTranscriptFile(mediaId: String, itemTitle: String) = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "study_transcripts").apply { mkdirs() }
            val safeKey = mediaId.hashCode().toUInt().toString(16)
            val file = File(dir, "study_$safeKey.vtt")
            val notes = db.bookmarkDao().observeForMedia(mediaId).first().sortedBy { it.positionMs }
            if (notes.isEmpty()) {
                if (file.exists()) file.delete()
                return@runCatching
            }
            val vtt = buildVttFromNotesOnly(itemTitle, notes)
            file.writeText(vtt, Charsets.UTF_8)
        }
    }

    private fun buildVttFromNotesOnly(title: String, notes: List<BookmarkEntity>): String = buildString {
        appendLine("WEBVTT")
        appendLine("NOTE DOCListen Study Transcript — $title")
        appendLine()
        notes.forEachIndexed { idx, bm ->
            val start = bm.positionMs.coerceAtLeast(0L)
            val nextStart = notes.getOrNull(idx + 1)?.positionMs
            val end = when {
                nextStart != null && nextStart > start -> (nextStart - 250L).coerceAtLeast(start + 1500L)
                else -> start + 8000L
            }
            appendLine("${idx + 1}")
            appendLine("${formatMsVtt(start)} --> ${formatMsVtt(end)}")
            appendLine("<v Nota>${bm.label.trim()}")
            if (bm.note.isNotBlank()) {
                bm.note.trim().lines().forEach { line -> appendLine(line) }
            }
            appendLine()
        }
    }

    suspend fun searchLocalLibrary(query: String): Triple<List<RadioStationEntity>, List<EpisodeEntity>, List<AudiobookEntity>> =
        withContext(Dispatchers.IO) {
            val q = query.trim().lowercase(Locale.ROOT)
            val radios = db.radioDao().getAllOnce().filter {
                it.name.lowercase(Locale.ROOT).contains(q) || it.tags.lowercase(Locale.ROOT).contains(q)
            }
            val episodes = db.episodeDao().searchLocal(query.trim())
            val books = db.audiobookDao().getAllOnce().filter {
                it.title.lowercase(Locale.ROOT).contains(q) || it.author.lowercase(Locale.ROOT).contains(q)
            }
            Triple(radios, episodes, books)
        }

    // --- OPML & Local JSON Backup ---
    suspend fun exportOpmlToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val pods = db.podcastDao().getAllOnce()
            val xml = RssAndOpmlParser.generateOpml(pods)
            context.contentResolver.openOutputStream(uri)?.use { it.write(xml.toByteArray(Charsets.UTF_8)) }
                ?: error("No se pudo escribir el archivo OPML")
            pods.size
        }
    }

    suspend fun parseOpmlFromUri(uri: Uri): Result<List<OpmlFeedEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val xml = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("No se pudo leer el archivo OPML")
            RssAndOpmlParser.parseOpml(xml)
        }
    }

    suspend fun exportJsonBackupToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject()
            root.put("app", "DOCListen")
            root.put("exportedAt", System.currentTimeMillis())

            val radiosArr = JSONArray()
            db.radioDao().getAllOnce().filter { it.isFavorite }.forEach { r ->
                radiosArr.put(JSONObject().apply {
                    put("stationUuid", r.stationUuid)
                    put("name", r.name)
                    put("streamUrl", r.streamUrl)
                    put("country", r.country)
                    put("tags", r.tags)
                    put("faviconUrl", r.faviconUrl)
                    put("isCustom", r.isCustom)
                })
            }
            root.put("radioFavorites", radiosArr)

            val podsArr = JSONArray()
            db.podcastDao().getAllOnce().forEach { p ->
                podsArr.put(JSONObject().apply {
                    put("feedUrl", p.feedUrl)
                    put("title", p.title)
                    put("author", p.author)
                    put("artworkUrl", p.artworkUrl)
                })
            }
            root.put("podcastSubscriptions", podsArr)

            val bmsArr = JSONArray()
            db.bookmarkDao().getAllOnce().forEach { b ->
                bmsArr.put(JSONObject().apply {
                    put("mediaId", b.mediaId)
                    put("format", b.format)
                    put("itemTitle", b.itemTitle)
                    put("positionMs", b.positionMs)
                    put("label", b.label)
                    put("note", b.note)
                })
            }
            root.put("bookmarks", bmsArr)

            val text = root.toString(2)
            context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                ?: error("No se pudo guardar el respaldo JSON")
            "Respaldo exportado (${radiosArr.length()} radios, ${podsArr.length()} podcasts, ${bmsArr.length()} marcadores)"
        }
    }

    suspend fun importJsonBackupFromUri(uri: Uri, wifiOnly: Boolean): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("No se pudo leer el respaldo JSON")
                val root = JSONObject(text)
                var radiosCount = 0
                val radios = root.optJSONArray("radioFavorites") ?: JSONArray()
                for (i in 0 until radios.length()) {
                    val o = radios.optJSONObject(i) ?: continue
                    val stream = o.optString("streamUrl")
                    if (stream.isBlank()) continue
                    db.radioDao().upsert(
                        RadioStationEntity(
                            stationUuid = o.optString("stationUuid").ifBlank { "custom_${stream.hashCode()}" },
                            name = o.optString("name", "Radio"),
                            streamUrl = stream,
                            country = o.optString("country"),
                            tags = o.optString("tags"),
                            faviconUrl = o.optString("faviconUrl"),
                            isFavorite = true,
                            isCustom = o.optBoolean("isCustom", false)
                        )
                    )
                    radiosCount++
                }
                var podsCount = 0
                val pods = root.optJSONArray("podcastSubscriptions") ?: JSONArray()
                for (i in 0 until pods.length()) {
                    val o = pods.optJSONObject(i) ?: continue
                    val url = o.optString("feedUrl")
                    if (url.isNotBlank() && subscribeToPodcastRss(url, wifiOnly).isSuccess) podsCount++
                }
                var bmCount = 0
                val bms = root.optJSONArray("bookmarks") ?: JSONArray()
                for (i in 0 until bms.length()) {
                    val o = bms.optJSONObject(i) ?: continue
                    db.bookmarkDao().insert(
                        BookmarkEntity(
                            mediaId = o.optString("mediaId"),
                            format = o.optString("format", MediaFormat.PODCAST.name),
                            itemTitle = o.optString("itemTitle"),
                            positionMs = o.optLong("positionMs"),
                            label = o.optString("label", "Marcador"),
                            note = o.optString("note")
                        )
                    )
                    bmCount++
                }
                "Restaurado: $radiosCount radios, $podsCount podcasts, $bmCount marcadores"
            }
        }

    // --- Export Podcast Episode Audio File (Automatic folder or Custom SAF folder) ---
    suspend fun getEpisodeByGuid(guid: String): EpisodeEntity? = db.episodeDao().getByGuid(guid)

    suspend fun exportEpisodeToAutomaticFolder(episode: EpisodeEntity): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val (ext, mime) = detectAudioExtensionAndMime(episode)
                val safePodcast = sanitizeFileName(episode.podcastTitle).ifBlank { "Podcasts" }
                val safeTitle = sanitizeFileName(episode.title).ifBlank { "episodio" }
                val fileName = "$safeTitle.$ext"

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val relativePath = "${Environment.DIRECTORY_MUSIC}/DOCListen/$safePodcast"
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Audio.Media.MIME_TYPE, mime)
                        put(MediaStore.Audio.Media.TITLE, episode.title)
                        put(MediaStore.Audio.Media.ARTIST, episode.podcastTitle)
                        put(MediaStore.Audio.Media.ALBUM, episode.podcastTitle)
                        put(MediaStore.Audio.Media.IS_PODCAST, 1)
                        put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("No se pudo crear el archivo en Música/DOCListen")
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            writeEpisodeAudioToStream(episode, out)
                        } ?: error("No se pudo abrir flujo de escritura")
                        val doneValues = ContentValues().apply {
                            put(MediaStore.Audio.Media.IS_PENDING, 0)
                        }
                        context.contentResolver.update(uri, doneValues, null, null)
                    } catch (t: Throwable) {
                        context.contentResolver.delete(uri, null, null)
                        throw t
                    }
                    "Exportado en Música/DOCListen/$safePodcast/$fileName"
                } else {
                    val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
                    val dir = File(base, "DOCListen/$safePodcast").apply { mkdirs() }
                    val outFile = File(dir, fileName)
                    FileOutputStream(outFile).use { out ->
                        writeEpisodeAudioToStream(episode, out)
                    }
                    "Exportado en ${outFile.parentFile?.name}/$fileName"
                }
            }
        }

    suspend fun exportEpisodeToCustomFolder(episode: EpisodeEntity, treeUri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val root = DocumentFile.fromTreeUri(context, treeUri)
                    ?: error("No hay acceso a la carpeta seleccionada")
                val (ext, mime) = detectAudioExtensionAndMime(episode)
                val safePodcast = sanitizeFileName(episode.podcastTitle).take(32)
                val safeTitle = sanitizeFileName(episode.title).ifBlank { "episodio" }
                val baseName = if (safePodcast.isNotBlank()) "$safePodcast - $safeTitle" else safeTitle
                val fullFileName = "$baseName.$ext"

                // Replace existing file with same name if present
                root.findFile(fullFileName)?.delete()
                val docFile = root.createFile(mime, fullFileName)
                    ?: root.createFile("application/octet-stream", fullFileName)
                    ?: error("No se pudo crear el archivo en la carpeta elegida")

                context.contentResolver.openOutputStream(docFile.uri)?.use { out ->
                    writeEpisodeAudioToStream(episode, out)
                } ?: error("No se pudo escribir en la carpeta elegida")

                val folderLabel = root.name ?: "carpeta elegida"
                "Exportado en $folderLabel/${docFile.name ?: fullFileName}"
            }
        }

    private fun writeEpisodeAudioToStream(episode: EpisodeEntity, output: OutputStream) {
        val localPath = episode.localFilePath
        if (!localPath.isNullOrBlank()) {
            val f = File(localPath)
            if (f.exists() && f.length() > 0L) {
                FileInputStream(f).use { input -> input.copyTo(output, bufferSize = 32 * 1024) }
                return
            }
        }
        val req = Request.Builder()
            .url(episode.audioUrl)
            .header("User-Agent", "DOCListen/1.0 (FOSS Android Audio Player)")
            .build()
        exportHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Error descargando audio (HTTP ${resp.code})")
            val body = resp.body ?: error("Respuesta de audio vacía")
            body.byteStream().use { input -> input.copyTo(output, bufferSize = 32 * 1024) }
        }
    }

    private fun detectAudioExtensionAndMime(episode: EpisodeEntity): Pair<String, String> {
        val candidate = (episode.localFilePath ?: episode.audioUrl)
            .substringBefore('?')
            .substringAfterLast('.', "")
            .lowercase(Locale.ROOT)
        return when (candidate) {
            "m4a", "mp4", "aac" -> "m4a" to "audio/mp4"
            "ogg", "oga" -> "ogg" to "audio/ogg"
            "opus" -> "opus" to "audio/opus"
            "wav" -> "wav" to "audio/wav"
            "flac" -> "flac" to "audio/flac"
            else -> "mp3" to "audio/mpeg"
        }
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(72)

    // --- Study Notes & Audio + Markdown Bundle Export (Podcasts & Audiobooks) ---
    suspend fun getBookmarksOnceForMedia(mediaId: String): List<BookmarkEntity> =
        db.bookmarkDao().observeForMedia(mediaId).first()

    fun buildStudyNotesMarkdown(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>,
        audioFileName: String? = null
    ): String {
        val sortedNotes = bookmarks.sortedBy { it.positionMs }
        val fmtLabel = when (item.format) {
            MediaFormat.PODCAST -> "Podcast"
            MediaFormat.AUDIOBOOK -> "Audiolibro"
            MediaFormat.RADIO -> "Radio"
        }
        val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            .format(java.util.Date())
        return buildString {
            appendLine("# ${item.title}")
            appendLine()
            if (item.subtitle.isNotBlank()) {
                appendLine("- **Programa / Capítulo:** ${item.subtitle}")
            }
            appendLine("- **Formato:** $fmtLabel")
            if (item.durationMs > 0L) {
                appendLine("- **Duración:** ${formatMsMarkdown(item.durationMs)}")
            }
            if (!audioFileName.isNullOrBlank()) {
                appendLine("- **Archivo de audio:** `$audioFileName`")
            }
            appendLine("- **Exportado:** $dateStr")
            appendLine()
            appendLine("## Notas de estudio (${sortedNotes.size})")
            appendLine()
            if (sortedNotes.isEmpty()) {
                appendLine("_Sin notas guardadas todavía._")
            } else {
                sortedNotes.forEach { bm ->
                    val ts = formatMsMarkdown(bm.positionMs)
                    appendLine("- **[$ts]** **${bm.label.trim()}**")
                    if (bm.note.isNotBlank()) {
                        bm.note.trim().lines().forEach { line ->
                            appendLine("  $line")
                        }
                    }
                }
            }
            if (transcriptCues.isNotEmpty()) {
                appendLine()
                appendLine("## Transcripción (${transcriptCues.size} segmentos)")
                appendLine()
                transcriptCues.forEach { cue ->
                    val ts = if (cue.startMs > 0L || cue.endMs > 0L) "**[${formatMsMarkdown(cue.startMs)}]** " else ""
                    val speaker = if (!cue.speaker.isNullOrBlank()) "_${cue.speaker}:_ " else ""
                    appendLine("- $ts$speaker${cue.text.trim()}")
                }
            }
        }
    }

    fun buildStudyTranscriptVtt(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>
    ): String {
        val sortedNotes = bookmarks.sortedBy { it.positionMs }
        data class VttItem(val startMs: Long, val endMs: Long, val lines: List<String>)

        val items = mutableListOf<VttItem>()
        sortedNotes.forEachIndexed { idx, bm ->
            val start = bm.positionMs.coerceAtLeast(0L)
            val nextStart = sortedNotes.getOrNull(idx + 1)?.positionMs
            val end = when {
                nextStart != null && nextStart > start -> (nextStart - 250L).coerceAtMost(start + 12000L).coerceAtLeast(start + 2000L)
                item.durationMs > start -> (start + 8000L).coerceAtMost(item.durationMs)
                else -> start + 8000L
            }
            val lines = buildList {
                add("<v Nota>[NOTA] ${bm.label.trim()}")
                if (bm.note.isNotBlank()) {
                    bm.note.trim().lines().forEach { add(it) }
                }
            }
            items.add(VttItem(start, end, lines))
        }
        transcriptCues.forEach { cue ->
            val start = cue.startMs.coerceAtLeast(0L)
            val end = if (cue.endMs > start) cue.endMs else start + 4000L
            val prefix = if (!cue.speaker.isNullOrBlank()) "<v ${cue.speaker}>" else ""
            items.add(VttItem(start, end, listOf("$prefix${cue.text.trim()}")))
        }
        val ordered = items.sortedBy { it.startMs }
        return buildString {
            appendLine("WEBVTT")
            appendLine("NOTE ${item.title}")
            if (item.subtitle.isNotBlank()) appendLine("NOTE ${item.subtitle}")
            appendLine()
            ordered.forEachIndexed { idx, entry ->
                appendLine("${idx + 1}")
                appendLine("${formatMsVtt(entry.startMs)} --> ${formatMsVtt(entry.endMs)}")
                entry.lines.forEach { appendLine(it) }
                appendLine()
            }
        }
    }

    suspend fun exportStudyNotesMarkdownToUri(
        uri: Uri,
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val md = buildStudyNotesMarkdown(item, bookmarks, transcriptCues)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(md.toByteArray(Charsets.UTF_8))
            } ?: error("No se pudo escribir el archivo Markdown")
            "Notas Markdown exportadas (${bookmarks.size} notas)"
        }
    }

    suspend fun exportStudyTranscriptVttToUri(
        uri: Uri,
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val vtt = buildStudyTranscriptVtt(item, bookmarks, transcriptCues)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(vtt.toByteArray(Charsets.UTF_8))
            } ?: error("No se pudo escribir el archivo transcript (.vtt)")
            "Transcript .vtt exportado (${bookmarks.size} notas)"
        }
    }

    suspend fun exportStudyZipToUri(
        uri: Uri,
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>,
        selection: StudyExportSelection
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(selection.hasAnyFile) { "Selecciona al menos un archivo para exportar" }
            context.contentResolver.openOutputStream(uri)?.use { out ->
                writeStudyZipToStream(item, bookmarks, transcriptCues, selection, out)
            } ?: error("No se pudo crear el archivo ZIP")
            "ZIP exportado (${describeExportSelection(selection)})"
        }
    }

    suspend fun exportStudyZipAutomatic(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>,
        selection: StudyExportSelection
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(selection.hasAnyFile) { "Selecciona al menos un archivo para exportar" }
            val safeGroup = sanitizeFileName(
                if (item.format == MediaFormat.AUDIOBOOK) item.title else item.subtitle
            ).ifBlank { "Estudio" }
            val safeBase = sanitizeFileName(
                if (item.format == MediaFormat.AUDIOBOOK) "${item.title} - ${item.subtitle}" else item.title
            ).ifBlank { "estudio" }
            val zipName = "$safeBase.zip"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/DOCListen/$safeGroup"
                writeToMediaStoreDownloads(relativePath, zipName, "application/zip") { out ->
                    writeStudyZipToStream(item, bookmarks, transcriptCues, selection, out)
                }
                "ZIP guardado en Descargas/DOCListen/$safeGroup/$zipName"
            } else {
                val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val dir = File(base, "DOCListen/$safeGroup").apply { mkdirs() }
                FileOutputStream(File(dir, zipName)).use { out ->
                    writeStudyZipToStream(item, bookmarks, transcriptCues, selection, out)
                }
                "ZIP guardado en ${dir.name}/$zipName"
            }
        }
    }

    suspend fun exportStudyZipToFolder(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>,
        selection: StudyExportSelection,
        treeUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(selection.hasAnyFile) { "Selecciona al menos un archivo para exportar" }
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("No hay acceso a la carpeta seleccionada")
            val safeBase = sanitizeFileName(
                if (item.format == MediaFormat.AUDIOBOOK) "${item.title} - ${item.subtitle}" else item.title
            ).ifBlank { "estudio" }
            val zipName = "$safeBase.zip"
            root.findFile(zipName)?.delete()
            val zipDoc = root.createFile("application/zip", zipName)
                ?: root.createFile("application/octet-stream", zipName)
                ?: error("No se pudo crear el ZIP en la carpeta elegida")
            context.contentResolver.openOutputStream(zipDoc.uri)?.use { out ->
                writeStudyZipToStream(item, bookmarks, transcriptCues, selection, out)
            } ?: error("No se pudo escribir el archivo ZIP")
            val folderLabel = root.name ?: "carpeta elegida"
            "ZIP exportado en $folderLabel/$zipName"
        }
    }

    suspend fun exportStudyFilesAutomatic(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>,
        selection: StudyExportSelection
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(selection.hasAnyFile) { "Selecciona al menos un archivo para exportar" }
            val (ext, mime) = detectPlayableExtensionAndMime(item)
            val safeGroup = sanitizeFileName(
                if (item.format == MediaFormat.AUDIOBOOK) item.title else item.subtitle
            ).ifBlank { "Estudio" }
            val safeBase = sanitizeFileName(
                if (item.format == MediaFormat.AUDIOBOOK) "${item.title} - ${item.subtitle}" else item.title
            ).ifBlank { "audio" }
            val audioFileName = "$safeBase.$ext"
            val mdFileName = "$safeBase.md"
            val vttFileName = "$safeBase.vtt"
            val mdContent = if (selection.includeMarkdown) {
                buildStudyNotesMarkdown(item, bookmarks, transcriptCues, if (selection.includeAudio) audioFileName else null)
            } else null
            val vttContent = if (selection.includeTranscriptVtt) {
                buildStudyTranscriptVtt(item, bookmarks, transcriptCues)
            } else null

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/DOCListen/$safeGroup"
                if (selection.includeAudio) {
                    writeToMediaStoreDownloads(relativePath, audioFileName, mime) { out ->
                        writePlayableAudioToStream(item, out)
                    }
                }
                if (mdContent != null) {
                    writeToMediaStoreDownloads(relativePath, mdFileName, "text/markdown") { out ->
                        out.write(mdContent.toByteArray(Charsets.UTF_8))
                    }
                }
                if (vttContent != null) {
                    writeToMediaStoreDownloads(relativePath, vttFileName, "text/vtt") { out ->
                        out.write(vttContent.toByteArray(Charsets.UTF_8))
                    }
                }
                "Guardado en Descargas/DOCListen/$safeGroup/ (${describeExportSelection(selection)})"
            } else {
                val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                val dir = File(base, "DOCListen/$safeGroup").apply { mkdirs() }
                if (selection.includeAudio) {
                    FileOutputStream(File(dir, audioFileName)).use { out -> writePlayableAudioToStream(item, out) }
                }
                if (mdContent != null) {
                    FileOutputStream(File(dir, mdFileName)).use { out -> out.write(mdContent.toByteArray(Charsets.UTF_8)) }
                }
                if (vttContent != null) {
                    FileOutputStream(File(dir, vttFileName)).use { out -> out.write(vttContent.toByteArray(Charsets.UTF_8)) }
                }
                "Guardado en ${dir.name}/ (${describeExportSelection(selection)})"
            }
        }
    }

    suspend fun exportStudyFilesToFolder(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>,
        selection: StudyExportSelection,
        treeUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(selection.hasAnyFile) { "Selecciona al menos un archivo para exportar" }
            val root = DocumentFile.fromTreeUri(context, treeUri)
                ?: error("No hay acceso a la carpeta seleccionada")
            val (ext, mime) = detectPlayableExtensionAndMime(item)
            val safeBase = sanitizeFileName(
                if (item.format == MediaFormat.AUDIOBOOK) "${item.title} - ${item.subtitle}" else item.title
            ).ifBlank { "audio" }
            val audioFileName = "$safeBase.$ext"
            val mdFileName = "$safeBase.md"
            val vttFileName = "$safeBase.vtt"

            if (selection.includeAudio) {
                root.findFile(audioFileName)?.delete()
                val audioDoc = root.createFile(mime, audioFileName)
                    ?: root.createFile("application/octet-stream", audioFileName)
                    ?: error("No se pudo crear el audio en la carpeta elegida")
                context.contentResolver.openOutputStream(audioDoc.uri)?.use { out ->
                    writePlayableAudioToStream(item, out)
                } ?: error("No se pudo escribir el archivo de audio")
            }
            if (selection.includeMarkdown) {
                val mdContent = buildStudyNotesMarkdown(
                    item,
                    bookmarks,
                    transcriptCues,
                    if (selection.includeAudio) audioFileName else null
                )
                root.findFile(mdFileName)?.delete()
                val mdDoc = root.createFile("text/markdown", mdFileName)
                    ?: root.createFile("text/plain", mdFileName)
                    ?: error("No se pudo crear el archivo .md en la carpeta elegida")
                context.contentResolver.openOutputStream(mdDoc.uri)?.use { out ->
                    out.write(mdContent.toByteArray(Charsets.UTF_8))
                } ?: error("No se pudo escribir el archivo Markdown")
            }
            if (selection.includeTranscriptVtt) {
                val vttContent = buildStudyTranscriptVtt(item, bookmarks, transcriptCues)
                root.findFile(vttFileName)?.delete()
                val vttDoc = root.createFile("text/vtt", vttFileName)
                    ?: root.createFile("text/plain", vttFileName)
                    ?: error("No se pudo crear el archivo .vtt en la carpeta elegida")
                context.contentResolver.openOutputStream(vttDoc.uri)?.use { out ->
                    out.write(vttContent.toByteArray(Charsets.UTF_8))
                } ?: error("No se pudo escribir el archivo .vtt")
            }

            val folderLabel = root.name ?: "carpeta elegida"
            "Exportado en $folderLabel/ (${describeExportSelection(selection)})"
        }
    }

    private fun writeStudyZipToStream(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>,
        selection: StudyExportSelection,
        output: OutputStream
    ) {
        val (ext, _) = detectPlayableExtensionAndMime(item)
        val safeBase = sanitizeFileName(
            if (item.format == MediaFormat.AUDIOBOOK) "${item.title} - ${item.subtitle}" else item.title
        ).ifBlank { "estudio" }
        val audioFileName = "$safeBase.$ext"

        ZipOutputStream(output).use { zip ->
            if (selection.includeMarkdown) {
                val md = buildStudyNotesMarkdown(
                    item,
                    bookmarks,
                    transcriptCues,
                    if (selection.includeAudio) audioFileName else null
                )
                zip.putNextEntry(ZipEntry("$safeBase.md"))
                zip.write(md.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            if (selection.includeTranscriptVtt) {
                val vtt = buildStudyTranscriptVtt(item, bookmarks, transcriptCues)
                zip.putNextEntry(ZipEntry("$safeBase.vtt"))
                zip.write(vtt.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            if (selection.includeAudio) {
                zip.putNextEntry(ZipEntry(audioFileName))
                writePlayableAudioToStream(item, zip)
                zip.closeEntry()
            }
        }
    }

    private fun describeExportSelection(selection: StudyExportSelection): String = buildList {
        if (selection.includeAudio) add("audio")
        if (selection.includeMarkdown) add(".md")
        if (selection.includeTranscriptVtt) add(".vtt")
    }.joinToString(" + ")

    private fun formatMsVtt(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val totalSec = clamped / 1000L
        val millis = clamped % 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d.%03d", h, m, s, millis)
    }

    suspend fun exportStudyBundleAutomatic(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>
    ): Result<String> = exportStudyFilesAutomatic(
        item = item,
        bookmarks = bookmarks,
        transcriptCues = transcriptCues,
        selection = StudyExportSelection(includeAudio = true, includeMarkdown = true, includeTranscriptVtt = false)
    )

    suspend fun exportStudyBundleToCustomFolder(
        item: PlayableAudio,
        bookmarks: List<BookmarkEntity>,
        transcriptCues: List<TranscriptCue>,
        treeUri: Uri
    ): Result<String> = exportStudyFilesToFolder(
        item = item,
        bookmarks = bookmarks,
        transcriptCues = transcriptCues,
        selection = StudyExportSelection(includeAudio = true, includeMarkdown = true, includeTranscriptVtt = false),
        treeUri = treeUri
    )

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun writeToMediaStoreDownloads(
        relativePath: String,
        fileName: String,
        mimeType: String,
        writer: (OutputStream) -> Unit
    ) {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("No se pudo crear $fileName en Descargas")
        try {
            context.contentResolver.openOutputStream(uri)?.use(writer)
                ?: error("No se pudo abrir flujo para $fileName")
            val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
            context.contentResolver.update(uri, done, null, null)
        } catch (t: Throwable) {
            context.contentResolver.delete(uri, null, null)
            throw t
        }
    }

    private fun writePlayableAudioToStream(item: PlayableAudio, output: OutputStream) {
        val local = item.localFilePath
        if (!local.isNullOrBlank()) {
            if (local.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(local))?.use { input ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                    return
                }
            } else {
                val f = File(local)
                if (f.exists() && f.length() > 0L) {
                    FileInputStream(f).use { input -> input.copyTo(output, bufferSize = 32 * 1024) }
                    return
                }
            }
        }
        if (item.streamUrl.startsWith("content://")) {
            context.contentResolver.openInputStream(Uri.parse(item.streamUrl))?.use { input ->
                input.copyTo(output, bufferSize = 32 * 1024)
                return
            }
        }
        val req = Request.Builder()
            .url(item.streamUrl)
            .header("User-Agent", "DOCListen/1.0 (FOSS Android Audio Player)")
            .build()
        exportHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Error descargando audio (HTTP ${resp.code})")
            val body = resp.body ?: error("Respuesta de audio vacía")
            body.byteStream().use { input -> input.copyTo(output, bufferSize = 32 * 1024) }
        }
    }

    private fun detectPlayableExtensionAndMime(item: PlayableAudio): Pair<String, String> {
        val candidate = (item.localFilePath ?: item.streamUrl)
            .substringBefore('?')
            .substringAfterLast('.', "")
            .lowercase(Locale.ROOT)
        return when (candidate) {
            "m4b" -> "m4b" to "audio/mp4"
            "m4a", "mp4", "aac" -> "m4a" to "audio/mp4"
            "ogg", "oga" -> "ogg" to "audio/ogg"
            "opus" -> "opus" to "audio/opus"
            "wav" -> "wav" to "audio/wav"
            "flac" -> "flac" to "audio/flac"
            else -> "mp3" to "audio/mpeg"
        }
    }

    private fun formatMsMarkdown(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    // --- Helpers ---
    fun episodeToPlayable(ep: EpisodeEntity, podcast: PodcastEntity? = null): PlayableAudio =
        PlayableAudio(
            mediaId = ep.guid,
            format = MediaFormat.PODCAST,
            title = ep.title,
            subtitle = ep.podcastTitle,
            streamUrl = ep.audioUrl,
            localFilePath = ep.localFilePath,
            artworkUrl = ep.artworkUrl.ifBlank { podcast?.artworkUrl },
            durationMs = ep.durationMs,
            positionMs = ep.positionMs,
            parentId = ep.podcastFeedUrl,
            showNotesHtml = ep.descriptionHtml,
            chaptersUrl = ep.chaptersUrl,
            transcriptUrl = ep.transcriptUrl,
            chapters = ep.embeddedChaptersJson?.let { RssAndOpmlParser.parseJsonChapters(it) }.orEmpty(),
            preferredSpeed = podcast?.preferredSpeed,
            introSkipSec = podcast?.introSkipSec ?: 0
        )

    fun radioToPlayable(station: RadioStationPreview): PlayableAudio =
        PlayableAudio(
            mediaId = station.stationUuid,
            format = MediaFormat.RADIO,
            title = station.name,
            subtitle = listOf(station.country, station.tags.split(",").firstOrNull().orEmpty())
                .filter { it.isNotBlank() }
                .joinToString(" • ")
                .ifBlank { "Radio en vivo" },
            streamUrl = station.streamUrl,
            artworkUrl = station.faviconUrl.ifBlank { null },
            parentId = station.stationUuid
        )

    fun radioEntityToPreview(entity: RadioStationEntity): RadioStationPreview =
        RadioStationPreview(
            stationUuid = entity.stationUuid,
            name = entity.name,
            streamUrl = entity.streamUrl,
            country = entity.country,
            language = entity.language,
            tags = entity.tags,
            faviconUrl = entity.faviconUrl,
            bitrate = entity.bitrate,
            codec = entity.codec,
            votes = 0
        )

    private fun collectAudioFiles(dir: DocumentFile): List<DocumentFile> {
        val allowed = setOf("m4b", "mp3", "m4a", "ogg", "opus", "flac", "wav", "aac")
        val result = mutableListOf<DocumentFile>()
        for (child in dir.listFiles()) {
            if (child.isDirectory) {
                result.addAll(collectAudioFiles(child))
            } else if (child.isFile) {
                val ext = child.name.orEmpty().substringAfterLast('.', "").lowercase(Locale.ROOT)
                if (ext in allowed) result.add(child)
            }
        }
        return result
    }

    private data class LocalAudioMeta(val title: String, val artist: String?, val durationMs: Long)

    private fun extractLocalAudioMeta(uri: Uri, fallbackName: String): LocalAudioMeta {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()
                ?.ifBlank { fallbackName.substringBeforeLast('.') }
                ?: fallbackName.substringBeforeLast('.')
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            LocalAudioMeta(title = title, artist = artist?.trim(), durationMs = durationMs)
        } catch (_: Throwable) {
            LocalAudioMeta(title = fallbackName.substringBeforeLast('.'), artist = null, durationMs = 0L)
        } finally {
            runCatching { retriever.release() }
        }
    }
}
