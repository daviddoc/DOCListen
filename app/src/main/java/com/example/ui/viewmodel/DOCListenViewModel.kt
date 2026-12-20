package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.DOCListenContainer
import com.example.data.local.AudiobookChapterEntity
import com.example.data.local.AudiobookEntity
import com.example.data.local.BookmarkEntity
import com.example.data.local.DoctextParser
import com.example.data.local.EpisodeEntity
import com.example.data.local.PodcastEntity
import com.example.data.local.QueueItemEntity
import com.example.data.local.RadioStationEntity
import com.example.data.model.AppUpdateCheckState
import com.example.data.model.AudiobookCatalogSource
import com.example.data.model.BackgroundSyncInterval
import com.example.data.model.DoctextCatalog
import com.example.data.model.InboxSwipeAction
import com.example.data.model.InkFontChoice
import com.example.data.model.LibriVoxBookPreview
import com.example.data.model.ListeningSummary
import com.example.data.model.MediaFormat
import com.example.data.model.PlayableAudio
import com.example.data.model.PodcastDefaultSection
import com.example.data.model.PodcastDirectorySource
import com.example.data.model.PodcastSearchResult
import com.example.data.model.RadioDefaultSection
import com.example.data.model.RadioStationPreview
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.example.data.remote.OpmlFeedEntry
import com.example.data.repository.BackgroundSyncScheduler
import com.example.data.repository.StudyExportSelection
import com.example.designsystem.InkShapeStyle
import com.example.player.PlaybackUiState
import com.example.player.SleepTimerState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface AsyncLoadState<out T> {
    data object Idle : AsyncLoadState<Nothing>
    data object Loading : AsyncLoadState<Nothing>
    data class Success<T>(val data: T) : AsyncLoadState<T>
    data class Error(val message: String) : AsyncLoadState<Nothing>
}

data class UnifiedSearchState(
    val query: String = "",
    val isLoading: Boolean = false,
    val localNotes: List<BookmarkEntity> = emptyList(),
    val localRadios: List<RadioStationEntity> = emptyList(),
    val localEpisodes: List<EpisodeEntity> = emptyList(),
    val localBooks: List<AudiobookEntity> = emptyList(),
    val remoteRadios: List<RadioStationPreview> = emptyList(),
    val remotePodcasts: List<PodcastSearchResult> = emptyList(),
    val remoteBooks: List<LibriVoxBookPreview> = emptyList()
)

data class StatusBannerMessage(
    val text: String,
    val undoLabel: String? = null,
    val onUndo: (() -> Unit)? = null
)

class DOCListenViewModel(
    private val container: DOCListenContainer
) : ViewModel() {

    private val repo = container.repository
    private val prefsRepo = container.preferences
    val engine = container.audioEngine

    // --- Core Reactive Flows ---
    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val playbackState: StateFlow<PlaybackUiState> = engine.playbackState
    val sleepTimerState: StateFlow<SleepTimerState> = engine.sleepTimer.state

    // Low-frequency derived playback flows so screens don't recompose on every 1s position tick
    val activeMediaId: StateFlow<String?> = playbackState
        .map { it.currentItem?.mediaId }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val hasActivePlayback: StateFlow<Boolean> = playbackState
        .map { it.currentItem != null }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val playbackSpeed: StateFlow<Float> = playbackState
        .map { it.speed }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1.0f)

    val favoriteRadios: StateFlow<List<RadioStationEntity>> = repo.favoriteRadios
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentRadios: StateFlow<List<RadioStationEntity>> = repo.recentRadios
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val subscribedPodcasts: StateFlow<List<PodcastEntity>> = repo.subscribedPodcasts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inboxEpisodes: StateFlow<List<EpisodeEntity>> = repo.inboxEpisodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedEpisodes: StateFlow<List<EpisodeEntity>> = repo.downloadedEpisodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inProgressEpisodes: StateFlow<List<EpisodeEntity>> = repo.inProgressEpisodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audiobooks: StateFlow<List<AudiobookEntity>> = repo.audiobooks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val queueItems: StateFlow<List<QueueItemEntity>> = repo.queueItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBookmarks: StateFlow<List<BookmarkEntity>> = repo.allBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val noteCountsByMedia: StateFlow<Map<String, Int>> = repo.noteCountsByMedia
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val noteCountsByAudiobook: StateFlow<Map<String, Int>> = repo.noteCountsByAudiobook
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val listeningSummary: StateFlow<ListeningSummary> = repo.listeningSummary
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ListeningSummary())

    // --- Remote Discovery States ---
    private val _spainRadios = MutableStateFlow<AsyncLoadState<List<RadioStationPreview>>>(AsyncLoadState.Idle)
    val spainRadios: StateFlow<AsyncLoadState<List<RadioStationPreview>>> = _spainRadios.asStateFlow()

    private val _radioDiscovery = MutableStateFlow<AsyncLoadState<List<RadioStationPreview>>>(AsyncLoadState.Idle)
    val radioDiscovery: StateFlow<AsyncLoadState<List<RadioStationPreview>>> = _radioDiscovery.asStateFlow()

    private val _selectedPodcastDirectory = MutableStateFlow(PodcastDirectorySource.FYYD)
    val selectedPodcastDirectory: StateFlow<PodcastDirectorySource> = _selectedPodcastDirectory.asStateFlow()

    private val _podcastDiscovery = MutableStateFlow<AsyncLoadState<List<PodcastSearchResult>>>(AsyncLoadState.Idle)
    val podcastDiscovery: StateFlow<AsyncLoadState<List<PodcastSearchResult>>> = _podcastDiscovery.asStateFlow()

    private val _selectedAudiobookCatalog = MutableStateFlow(AudiobookCatalogSource.ARCHIVE_ES)
    val selectedAudiobookCatalog: StateFlow<AudiobookCatalogSource> = _selectedAudiobookCatalog.asStateFlow()

    private val _libriVoxDiscovery = MutableStateFlow<AsyncLoadState<List<LibriVoxBookPreview>>>(AsyncLoadState.Idle)
    val libriVoxDiscovery: StateFlow<AsyncLoadState<List<LibriVoxBookPreview>>> = _libriVoxDiscovery.asStateFlow()

    private val _searchState = MutableStateFlow(UnifiedSearchState())
    val searchState: StateFlow<UnifiedSearchState> = _searchState.asStateFlow()

    private val _statusBanner = MutableStateFlow<StatusBannerMessage?>(null)
    val statusBanner: StateFlow<StatusBannerMessage?> = _statusBanner.asStateFlow()

    private val _opmlImportCandidates = MutableStateFlow<List<OpmlFeedEntry>?>(null)
    val opmlImportCandidates: StateFlow<List<OpmlFeedEntry>?> = _opmlImportCandidates.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _doctextCatalog = MutableStateFlow(DoctextCatalog())
    val doctextCatalog: StateFlow<DoctextCatalog> = _doctextCatalog.asStateFlow()

    private val _appUpdateState = MutableStateFlow<AppUpdateCheckState>(AppUpdateCheckState.Idle)
    val appUpdateState: StateFlow<AppUpdateCheckState> = _appUpdateState.asStateFlow()

    init {
        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { it.doctextFolderUri to it.doctextFolderName }
                .distinctUntilChanged()
                .collect { (uriStr, folderName) ->
                    if (uriStr.isBlank()) {
                        _doctextCatalog.value = DoctextCatalog()
                    } else {
                        val loaded = DoctextParser.loadCatalog(
                            context = container.appContext,
                            treeUri = Uri.parse(uriStr),
                            fallbackFolderName = folderName
                        )
                        _doctextCatalog.value = loaded
                    }
                }
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun showStatus(msg: String, undoLabel: String? = null, onUndo: (() -> Unit)? = null) {
        _statusBanner.value = StatusBannerMessage(text = msg, undoLabel = undoLabel, onUndo = onUndo)
    }

    // --- Detail Observers ---
    fun observePodcast(feedUrl: String): Flow<PodcastEntity?> = repo.observePodcast(feedUrl)
    fun observeEpisodes(feedUrl: String): Flow<List<EpisodeEntity>> = repo.observeEpisodes(feedUrl)
    fun observeAudiobook(bookId: String): Flow<AudiobookEntity?> = repo.observeAudiobook(bookId)
    fun observeAudiobookChapters(bookId: String): Flow<List<AudiobookChapterEntity>> = repo.observeAudiobookChapters(bookId)
    fun observeBookmarks(mediaId: String): Flow<List<BookmarkEntity>> = repo.observeBookmarksForMedia(mediaId)

    // --- Radio Actions ---
    fun ensureSpainRadiosLoaded() {
        if (_spainRadios.value is AsyncLoadState.Idle) {
            loadSpainRadios()
        }
    }

    fun ensureTopRadiosLoaded() {
        if (_radioDiscovery.value is AsyncLoadState.Idle) {
            loadTopRadios()
        }
    }

    fun ensurePodcastDiscoveryLoaded() {
        if (_podcastDiscovery.value is AsyncLoadState.Idle) {
            searchPodcasts("", _selectedPodcastDirectory.value)
        }
    }

    fun ensureAudiobooksCatalogLoaded() {
        if (_libriVoxDiscovery.value is AsyncLoadState.Idle) {
            loadLibriVoxCatalog("", _selectedAudiobookCatalog.value)
        }
    }

    fun loadSpainRadios(query: String = "", tag: String = "") {
        viewModelScope.launch {
            _spainRadios.value = AsyncLoadState.Loading
            runCatching { repo.searchRadios(query = query, tag = tag, countryCode = "ES") }
                .onSuccess { _spainRadios.value = AsyncLoadState.Success(it) }
                .onFailure { _spainRadios.value = AsyncLoadState.Error("No se pudieron cargar las emisoras de España.") }
        }
    }

    fun loadTopRadios() {
        viewModelScope.launch {
            _radioDiscovery.value = AsyncLoadState.Loading
            runCatching { repo.fetchTopRadios() }
                .onSuccess { _radioDiscovery.value = AsyncLoadState.Success(it) }
                .onFailure { _radioDiscovery.value = AsyncLoadState.Error("No se pudo conectar con Radio Browser. Revisa tu conexión.") }
        }
    }

    fun searchRadios(query: String, tag: String = "", countryCode: String = "") {
        viewModelScope.launch {
            _radioDiscovery.value = AsyncLoadState.Loading
            runCatching { repo.searchRadios(query = query, tag = tag, countryCode = countryCode) }
                .onSuccess { _radioDiscovery.value = AsyncLoadState.Success(it) }
                .onFailure { _radioDiscovery.value = AsyncLoadState.Error("Error al buscar emisoras en Radio Browser.") }
        }
    }

    fun toggleCurrentRadioFavorite() {
        val item = playbackState.value.currentItem ?: return
        if (item.format != MediaFormat.RADIO) return
        viewModelScope.launch {
            repo.toggleRadioFavorite(
                RadioStationPreview(
                    stationUuid = item.mediaId,
                    name = item.title,
                    streamUrl = item.streamUrl,
                    country = "",
                    language = "",
                    tags = item.subtitle,
                    faviconUrl = item.artworkUrl.orEmpty(),
                    bitrate = 0,
                    codec = "",
                    votes = 0
                )
            )
        }
    }

    fun toggleCurrentEpisodeDownload() {
        val item = playbackState.value.currentItem ?: return
        if (item.format != MediaFormat.PODCAST) return
        viewModelScope.launch {
            val existing = downloadedEpisodes.value.firstOrNull { it.guid == item.mediaId }
            if (existing != null) {
                repo.deleteEpisodeDownload(item.mediaId)
                showStatus("Descarga offline eliminada")
            } else {
                val ep = inboxEpisodes.value.firstOrNull { it.guid == item.mediaId }
                    ?: inProgressEpisodes.value.firstOrNull { it.guid == item.mediaId }
                    ?: EpisodeEntity(
                        guid = item.mediaId,
                        podcastFeedUrl = item.parentId,
                        podcastTitle = item.subtitle,
                        title = item.title,
                        audioUrl = item.streamUrl,
                        artworkUrl = item.artworkUrl.orEmpty(),
                        durationMs = item.durationMs
                    )
                repo.enqueueEpisodeDownload(ep, preferences.value.wifiOnlyDownloads)
                showStatus("Descarga encolada: ${item.title}")
            }
        }
    }

    fun playRadio(station: RadioStationPreview) {
        engine.playRadio(station)
    }

    fun playRadioEntity(entity: RadioStationEntity) {
        engine.playRadio(repo.radioEntityToPreview(entity))
    }

    fun toggleRadioFavorite(station: RadioStationPreview) {
        viewModelScope.launch { repo.toggleRadioFavorite(station) }
    }

    fun toggleRadioFavoriteEntity(entity: RadioStationEntity) {
        viewModelScope.launch { repo.toggleRadioFavoriteByEntity(entity) }
    }

    fun addCustomRadio(name: String, streamUrl: String, tags: String) {
        if (name.isBlank() || streamUrl.isBlank()) {
            showStatus("Introduce un nombre y una URL de stream válida.")
            return
        }
        viewModelScope.launch {
            val saved = repo.addCustomRadio(name, streamUrl, tags.ifBlank { "Personalizada" })
            showStatus("Emisora añadida: ${saved.name}")
            playRadioEntity(saved)
        }
    }

    // --- Podcast Actions ---
    fun searchPodcasts(query: String, source: PodcastDirectorySource = _selectedPodcastDirectory.value) {
        _selectedPodcastDirectory.value = source
        viewModelScope.launch {
            _podcastDiscovery.value = AsyncLoadState.Loading
            runCatching { repo.searchPodcastsRemote(query, source) }
                .onSuccess { _podcastDiscovery.value = AsyncLoadState.Success(it) }
                .onFailure { e ->
                    _podcastDiscovery.value = AsyncLoadState.Error(
                        e.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudieron cargar podcasts desde ${source.label}."
                    )
                }
        }
    }

    fun subscribePodcast(feedUrl: String) {
        if (feedUrl.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            val wifiOnly = preferences.value.wifiOnlyDownloads
            repo.subscribeToPodcastRss(feedUrl, wifiOnly)
                .onSuccess { pod -> showStatus("Suscrito a ${pod.title}") }
                .onFailure { e -> showStatus("Error al leer RSS: ${e.message ?: "URL no válida"}") }
            _isBusy.value = false
        }
    }

    fun refreshAllPodcasts() {
        viewModelScope.launch {
            _isBusy.value = true
            val count = repo.refreshAllPodcasts(preferences.value.wifiOnlyDownloads)
            showStatus("Feeds actualizados ($count)")
            _isBusy.value = false
        }
    }

    fun unsubscribePodcast(feedUrl: String) {
        viewModelScope.launch {
            repo.unsubscribePodcast(feedUrl)
            showStatus("Suscripción eliminada")
        }
    }

    fun updatePodcastSettings(
        feedUrl: String,
        preferredSpeed: Float?,
        introSkipSec: Int,
        autoDownload: Boolean,
        autoAddToQueue: Boolean
    ) {
        viewModelScope.launch {
            repo.updatePodcastSettings(feedUrl, preferredSpeed, introSkipSec, autoDownload, autoAddToQueue)
            showStatus("Ajustes del podcast guardados")
        }
    }

    fun playEpisode(episode: EpisodeEntity) {
        engine.playEpisode(episode)
    }

    fun enqueueEpisode(episode: EpisodeEntity, playNext: Boolean = false) {
        viewModelScope.launch {
            repo.addToQueue(repo.episodeToPlayable(episode), playNext = playNext)
            showStatus(if (playNext) "Añadido para reproducir siguiente" else "Añadido a la cola")
        }
    }

    fun downloadEpisode(episode: EpisodeEntity) {
        viewModelScope.launch {
            repo.enqueueEpisodeDownload(episode, preferences.value.wifiOnlyDownloads)
            showStatus("Descarga encolada: ${episode.title}")
        }
    }

    fun deleteEpisodeDownload(guid: String) {
        viewModelScope.launch {
            repo.deleteEpisodeDownload(guid)
            showStatus("Archivo offline eliminado")
        }
    }

    fun markEpisodePlayed(guid: String, played: Boolean) {
        viewModelScope.launch {
            repo.markEpisodePlayed(guid, played, preferences.value.autoDeletePlayed)
        }
    }

    fun markInboxEpisodePlayed(guid: String) {
        viewModelScope.launch {
            repo.markEpisodePlayed(guid, true, preferences.value.autoDeletePlayed)
            showStatus(
                msg = "Marcado como escuchado",
                undoLabel = "Deshacer",
                onUndo = {
                    viewModelScope.launch {
                        repo.markEpisodePlayedFromInboxUndo(guid)
                        clearStatusBanner()
                    }
                }
            )
        }
    }

    fun batchMarkEpisodesPlayed(guids: List<String>, played: Boolean, restoreToInboxOnUndo: Boolean = false) {
        if (guids.isEmpty()) return
        viewModelScope.launch {
            repo.markEpisodesPlayedBatch(guids, played, preferences.value.autoDeletePlayed)
            val label = if (played) "${guids.size} marcados como escuchados" else "${guids.size} marcados sin escuchar"
            showStatus(
                msg = label,
                undoLabel = "Deshacer",
                onUndo = {
                    viewModelScope.launch {
                        repo.markEpisodesPlayedBatch(guids, !played, false)
                        if (played && restoreToInboxOnUndo) {
                            repo.unarchiveBatchFromInbox(guids)
                        }
                        clearStatusBanner()
                    }
                }
            )
        }
    }

    fun batchArchiveInboxEpisodes(guids: List<String>) {
        if (guids.isEmpty()) return
        viewModelScope.launch {
            repo.archiveBatchFromInbox(guids)
            showStatus(
                msg = "${guids.size} episodios archivados",
                undoLabel = "Deshacer",
                onUndo = {
                    viewModelScope.launch {
                        repo.unarchiveBatchFromInbox(guids)
                        clearStatusBanner()
                    }
                }
            )
        }
    }

    fun batchEnqueueEpisodes(episodes: List<EpisodeEntity>) {
        if (episodes.isEmpty()) return
        viewModelScope.launch {
            episodes.forEach { repo.addToQueue(repo.episodeToPlayable(it), playNext = false) }
            showStatus("${episodes.size} episodios añadidos a la cola")
        }
    }

    fun batchDownloadEpisodes(episodes: List<EpisodeEntity>) {
        if (episodes.isEmpty()) return
        viewModelScope.launch {
            val wifiOnly = preferences.value.wifiOnlyDownloads
            episodes.forEach { repo.enqueueEpisodeDownload(it, wifiOnly) }
            showStatus("Descargando ${episodes.size} episodios")
        }
    }

    fun batchDeleteEpisodeDownloads(guids: List<String>) {
        if (guids.isEmpty()) return
        viewModelScope.launch {
            repo.deleteEpisodeDownloadsBatch(guids)
            showStatus("Descargas eliminadas (${guids.size})")
        }
    }

    fun archiveInboxEpisode(guid: String) {
        viewModelScope.launch {
            repo.archiveFromInbox(guid)
            showStatus(
                msg = "Archivado de la bandeja",
                undoLabel = "Deshacer",
                onUndo = {
                    viewModelScope.launch {
                        repo.unarchiveFromInbox(guid)
                        clearStatusBanner()
                    }
                }
            )
        }
    }

    fun toggleEpisodeFavorite(episode: EpisodeEntity) {
        viewModelScope.launch { repo.toggleEpisodeFavorite(episode.guid, !episode.isFavorite) }
    }

    // --- Audiobook Actions ---
    fun loadLibriVoxCatalog(query: String, source: AudiobookCatalogSource = _selectedAudiobookCatalog.value) {
        _selectedAudiobookCatalog.value = source
        viewModelScope.launch {
            _libriVoxDiscovery.value = AsyncLoadState.Loading
            runCatching { repo.fetchLibriVoxCatalog(query = query, source = source) }
                .onSuccess { _libriVoxDiscovery.value = AsyncLoadState.Success(it) }
                .onFailure { e ->
                    _libriVoxDiscovery.value = AsyncLoadState.Error(
                        e.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudo consultar el catálogo ${source.label}."
                    )
                }
        }
    }

    fun importLibriVoxBook(preview: LibriVoxBookPreview, onImported: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.importLibriVoxBook(preview)
                .onSuccess { book ->
                    showStatus("Audiolibro añadido: ${book.title}")
                    onImported?.invoke(book.id)
                }
                .onFailure { e ->
                    showStatus("No se pudo importar: ${e.message ?: "Error de red"}")
                }
            _isBusy.value = false
        }
    }

    fun importLocalAudiobookFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.importLocalAudiobookFolder(treeUri)
                .onSuccess { book -> showStatus("Carpeta importada: ${book.title}") }
                .onFailure { e -> showStatus(e.message ?: "No se pudo leer la carpeta") }
            _isBusy.value = false
        }
    }

    fun importSingleLocalAudiobookFile(fileUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.importSingleLocalAudiobookFile(fileUri)
                .onSuccess { book -> showStatus("Archivo importado: ${book.title}") }
                .onFailure { e -> showStatus(e.message ?: "No se pudo importar el archivo") }
            _isBusy.value = false
        }
    }

    fun playAudiobook(book: AudiobookEntity, chapters: List<AudiobookChapterEntity>, chapterIndex: Int? = null) {
        engine.playAudiobook(book, chapters, chapterIndex)
    }

    fun downloadAudiobookOffline(bookId: String) {
        viewModelScope.launch {
            repo.downloadLibriVoxBook(bookId, preferences.value.wifiOnlyDownloads)
            showStatus("Descargando capítulos para escucha sin conexión")
        }
    }

    fun deleteAudiobook(bookId: String) {
        viewModelScope.launch {
            repo.deleteAudiobook(bookId)
            showStatus("Audiolibro eliminado de la estantería")
        }
    }

    // --- Queue Actions ---
    fun playQueueItem(item: QueueItemEntity) {
        viewModelScope.launch {
            val playable = repo.resolvePlayableFromQueue(item)
            engine.playPlayable(playable)
        }
    }

    fun removeFromQueue(mediaId: String) {
        viewModelScope.launch {
            val snapshot = repo.getQueueSnapshot()
            val index = snapshot.indexOfFirst { it.mediaId == mediaId }
            val removed = snapshot.getOrNull(index)
            repo.removeFromQueue(mediaId)
            if (removed != null) {
                showStatus(
                    msg = "Quitado de la cola",
                    undoLabel = "Deshacer",
                    onUndo = {
                        viewModelScope.launch {
                            repo.restoreQueueItem(removed, index)
                            clearStatusBanner()
                        }
                    }
                )
            }
        }
    }

    fun moveQueueItem(from: Int, to: Int) {
        viewModelScope.launch { repo.moveQueueItem(from, to) }
    }

    fun clearQueue() {
        viewModelScope.launch {
            val previous = repo.getQueueSnapshot()
            repo.clearQueue()
            if (previous.isNotEmpty()) {
                showStatus(
                    msg = "Cola vaciada",
                    undoLabel = "Deshacer",
                    onUndo = {
                        viewModelScope.launch {
                            repo.restoreQueue(previous)
                            clearStatusBanner()
                        }
                    }
                )
            } else {
                showStatus("Cola vaciada")
            }
        }
    }

    // --- Bookmarks & Timestamped Study Notes ---
    fun addCurrentBookmark(label: String, note: String) {
        val state = playbackState.value
        val item = state.currentItem ?: return
        addStudyNoteAt(state.positionMs, label, note)
    }

    fun addStudyNoteAt(positionMs: Long, label: String, note: String) {
        val item = playbackState.value.currentItem ?: return
        viewModelScope.launch {
            repo.addBookmark(
                mediaId = item.mediaId,
                format = item.format,
                itemTitle = item.title,
                positionMs = positionMs.coerceAtLeast(0L),
                label = label,
                note = note
            )
            showStatus("Nota guardada en ${com.example.ui.components.formatDurationMs(positionMs)}")
        }
    }

    fun updateStudyNote(bookmark: BookmarkEntity) {
        viewModelScope.launch {
            repo.updateBookmark(bookmark)
            showStatus("Nota actualizada (${com.example.ui.components.formatDurationMs(bookmark.positionMs)})")
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch { repo.deleteBookmark(id) }
    }

    fun playBookmark(bookmark: BookmarkEntity, onLaunched: () -> Unit = {}) {
        viewModelScope.launch {
            when (bookmark.format) {
                MediaFormat.PODCAST.name -> {
                    val ep = repo.getEpisodeByGuid(bookmark.mediaId)
                    if (ep != null) {
                        engine.playEpisode(ep, overridePositionMs = bookmark.positionMs)
                        onLaunched()
                    } else {
                        showStatus("El episodio de esta nota ya no está en tu biblioteca")
                    }
                }
                MediaFormat.AUDIOBOOK.name -> {
                    val chapter = repo.getAudiobookChapterById(bookmark.mediaId)
                    if (chapter != null) {
                        val book = repo.getAudiobookById(chapter.audiobookId)
                        val chapters = repo.getAudiobookChaptersOnce(chapter.audiobookId)
                        if (book != null && chapters.isNotEmpty()) {
                            engine.playAudiobook(
                                book = book,
                                chapters = chapters,
                                startChapterIndex = chapter.chapterIndex,
                                overridePositionMs = bookmark.positionMs
                            )
                            onLaunched()
                        } else {
                            showStatus("El audiolibro de esta nota ya no está disponible")
                        }
                    } else {
                        showStatus("El capítulo de esta nota ya no está disponible")
                    }
                }
                else -> showStatus("No se puede abrir esta nota")
            }
        }
    }

    // --- Unified Search ---
    fun performUnifiedSearch(query: String) {
        _searchState.update { it.copy(query = query) }
        if (query.trim().length < 2) {
            _searchState.value = UnifiedSearchState(query = query)
            return
        }
        viewModelScope.launch {
            _searchState.update { it.copy(isLoading = true) }
            val localNotes = repo.searchBookmarks(query)
            val (localR, localE, localB) = repo.searchLocalLibrary(query)
            val remoteR = runCatching { repo.searchRadios(query = query) }.getOrDefault(emptyList())
            val remoteP = runCatching { repo.searchPodcastsRemote(query) }.getOrDefault(emptyList())
            val remoteB = runCatching { repo.fetchLibriVoxCatalog(query) }.getOrDefault(emptyList())
            _searchState.value = UnifiedSearchState(
                query = query,
                isLoading = false,
                localNotes = localNotes,
                localRadios = localR,
                localEpisodes = localE,
                localBooks = localB,
                remoteRadios = remoteR.take(12),
                remotePodcasts = remoteP.take(12),
                remoteBooks = remoteB.take(12)
            )
        }
    }

    // --- OPML & Local JSON Backup ---
    fun inspectOpmlFile(uri: Uri) {
        viewModelScope.launch {
            repo.parseOpmlFromUri(uri)
                .onSuccess { entries ->
                    if (entries.isEmpty()) {
                        showStatus("El archivo OPML no contiene suscripciones RSS.")
                    } else {
                        _opmlImportCandidates.value = entries
                    }
                }
                .onFailure { e -> showStatus("Error OPML: ${e.message}") }
        }
    }

    fun dismissOpmlImport() {
        _opmlImportCandidates.value = null
    }

    fun confirmOpmlImport(entries: List<OpmlFeedEntry>) {
        _opmlImportCandidates.value = null
        viewModelScope.launch {
            _isBusy.value = true
            var ok = 0
            val wifiOnly = preferences.value.wifiOnlyDownloads
            entries.forEach { entry ->
                if (repo.subscribeToPodcastRss(entry.feedUrl, wifiOnly).isSuccess) ok++
            }
            showStatus("OPML importado: $ok de ${entries.size} podcasts añadidos")
            _isBusy.value = false
        }
    }

    fun exportOpml(uri: Uri) {
        viewModelScope.launch {
            repo.exportOpmlToUri(uri)
                .onSuccess { n -> showStatus("OPML exportado ($n podcasts)") }
                .onFailure { e -> showStatus("Error exportando OPML: ${e.message}") }
        }
    }

    fun exportJsonBackup(uri: Uri) {
        viewModelScope.launch {
            repo.exportJsonBackupToUri(uri)
                .onSuccess { msg -> showStatus(msg) }
                .onFailure { e -> showStatus("Error respaldo JSON: ${e.message}") }
        }
    }

    fun importJsonBackup(uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            repo.importJsonBackupFromUri(uri, preferences.value.wifiOnlyDownloads)
                .onSuccess { msg -> showStatus(msg) }
                .onFailure { e -> showStatus("Error restaurando JSON: ${e.message}") }
            _isBusy.value = false
        }
    }

    // --- Preferences Updates ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setShapeStyle(style: InkShapeStyle) = viewModelScope.launch { prefsRepo.setShapeStyle(style) }
    fun setFontChoice(font: InkFontChoice) = viewModelScope.launch { prefsRepo.setFontChoice(font) }
    fun setDefaultRadioSection(section: RadioDefaultSection) = viewModelScope.launch { prefsRepo.setDefaultRadioSection(section) }
    fun setDefaultPodcastSection(section: PodcastDefaultSection) = viewModelScope.launch { prefsRepo.setDefaultPodcastSection(section) }
    fun setRewindSeconds(sec: Int) = viewModelScope.launch { prefsRepo.setRewindSeconds(sec) }
    fun setForwardSeconds(sec: Int) = viewModelScope.launch { prefsRepo.setForwardSeconds(sec) }
    fun setSmartRewind(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSmartRewind(enabled) }
    fun setWifiOnlyDownloads(enabled: Boolean, context: android.content.Context) = viewModelScope.launch {
        prefsRepo.setWifiOnlyDownloads(enabled)
        BackgroundSyncScheduler.schedule(context, preferences.value.backgroundSyncInterval, enabled)
    }
    fun setAutoDeletePlayed(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoDeletePlayed(enabled) }
    fun setShakeToResetSleep(enabled: Boolean) = viewModelScope.launch { prefsRepo.setShakeToResetSleep(enabled) }
    fun setSleepTimerTactileWarning(enabled: Boolean) = viewModelScope.launch { prefsRepo.setSleepTimerTactileWarning(enabled) }
    fun setAutoPlayNextAudiobookChapter(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoPlayNextAudiobookChapter(enabled) }
    fun setAutoPlayNextPodcastEpisode(enabled: Boolean) = viewModelScope.launch { prefsRepo.setAutoPlayNextPodcastEpisode(enabled) }
    fun setBackgroundSyncInterval(interval: BackgroundSyncInterval, context: android.content.Context) = viewModelScope.launch {
        prefsRepo.setBackgroundSyncInterval(interval)
        BackgroundSyncScheduler.schedule(context, interval, preferences.value.wifiOnlyDownloads)
        showStatus(
            if (interval == BackgroundSyncInterval.OFF) "Actualización en segundo plano desactivada"
            else "Feeds programados: ${interval.label}"
        )
    }
    fun setAutoDownloadNextAudiobookChapter(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setAutoDownloadNextAudiobookChapter(enabled)
    }
    fun setSwipeDownToMinimizePlayer(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setSwipeDownToMinimizePlayer(enabled)
    }
    fun setMiniPlayerHorizontalSwipe(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setMiniPlayerHorizontalSwipe(enabled)
    }
    fun setInboxSwipeRightAction(action: InboxSwipeAction) = viewModelScope.launch {
        prefsRepo.setInboxSwipeRightAction(action)
    }
    fun setInboxSwipeLeftAction(action: InboxSwipeAction) = viewModelScope.launch {
        prefsRepo.setInboxSwipeLeftAction(action)
    }
    fun setSpeedForFormat(format: MediaFormat, speed: Float) = viewModelScope.launch {
        prefsRepo.setSpeedForFormat(format, speed)
    }
    fun setSkipSilenceForFormat(format: MediaFormat, enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setSkipSilenceForFormat(format, enabled)
    }
    fun setVoiceBoostForFormat(format: MediaFormat, enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setVoiceBoostForFormat(format, enabled)
    }
    fun setFullEpisodeTitles(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setFullEpisodeTitles(enabled)
    }

    // --- Export Podcast Episode to Audio File ---
    fun setPodcastExportFolder(treeUri: Uri, displayName: String) = viewModelScope.launch {
        prefsRepo.setPodcastExportFolder(treeUri.toString(), displayName)
        showStatus("Carpeta de exportación guardada: $displayName")
    }

    fun clearPodcastExportFolder() = viewModelScope.launch {
        prefsRepo.setPodcastExportFolder("", "")
        showStatus("Exportación restablecida a Música/DOCListen")
    }

    // --- .doctext Quick-Insert Catalog (# etiquetas, @ personas, / snippets) ---
    fun setDoctextFolder(treeUri: Uri, displayName: String) = viewModelScope.launch {
        prefsRepo.setDoctextFolder(treeUri.toString(), displayName)
        val loaded = DoctextParser.loadCatalog(
            context = container.appContext,
            treeUri = treeUri,
            fallbackFolderName = displayName
        )
        _doctextCatalog.value = loaded
        if (loaded.hasAnyItems) {
            showStatus(
                "Carpeta .doctext cargada: ${loaded.tags.size} etiquetas · ${loaded.people.size} personas · ${loaded.snippets.size} snippets"
            )
        } else {
            showStatus(
                "Carpeta seleccionada (${loaded.folderName}), pero no se encontraron etiquetas.md, personas.md ni snippets.md"
            )
        }
    }

    fun reloadDoctextCatalog() = viewModelScope.launch {
        val uriStr = preferences.value.doctextFolderUri
        if (uriStr.isBlank()) {
            showStatus("Selecciona primero tu carpeta .doctext")
            return@launch
        }
        val loaded = DoctextParser.loadCatalog(
            context = container.appContext,
            treeUri = Uri.parse(uriStr),
            fallbackFolderName = preferences.value.doctextFolderName
        )
        _doctextCatalog.value = loaded
        showStatus(
            "Actualizado: ${loaded.tags.size} etiquetas · ${loaded.people.size} personas · ${loaded.snippets.size} snippets"
        )
    }

    fun clearDoctextFolder() = viewModelScope.launch {
        prefsRepo.setDoctextFolder("", "")
        _doctextCatalog.value = DoctextCatalog()
        showStatus("Carpeta .doctext desvinculada")
    }

    // --- GitHub Rolling Release Update Check ---
    fun checkForAppUpdate() {
        viewModelScope.launch {
            _appUpdateState.value = AppUpdateCheckState.Checking
            runCatching {
                container.apis.checkLatestGitHubRelease(
                    owner = "daviddoc",
                    repo = "DOCListen",
                    currentVersionCode = BuildConfig.VERSION_CODE
                )
            }.onSuccess { info ->
                _appUpdateState.value = AppUpdateCheckState.Result(info)
                if (info.isUpdateAvailable) {
                    showStatus("Nueva compilación disponible: v${info.latestVersionName} (Build #${info.latestVersionCode})")
                } else {
                    showStatus("Tienes la última compilación instalada (Build #${BuildConfig.VERSION_CODE})")
                }
            }.onFailure { err ->
                val msg = err.message ?: "No se pudo consultar GitHub Releases"
                _appUpdateState.value = AppUpdateCheckState.Error(
                    message = msg,
                    fallbackUrl = "https://github.com/daviddoc/DOCListen/releases/latest"
                )
                showStatus(msg)
            }
        }
    }

    fun exportEpisodeAuto(episode: EpisodeEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            showStatus("Exportando audio a Música/DOCListen...")
            repo.exportEpisodeToAutomaticFolder(episode)
                .onSuccess { msg -> showStatus(msg) }
                .onFailure { e -> showStatus("Error al exportar: ${e.message ?: "No se pudo guardar"}") }
            _isBusy.value = false
        }
    }

    fun exportEpisodeToCustomFolder(episode: EpisodeEntity, treeUri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            showStatus("Exportando archivo de audio...")
            repo.exportEpisodeToCustomFolder(episode, treeUri)
                .onSuccess { msg -> showStatus(msg) }
                .onFailure { e -> showStatus("Error al exportar: ${e.message ?: "Sin permisos de carpeta"}") }
            _isBusy.value = false
        }
    }

    fun findEpisodeForExport(guid: String, onFound: (EpisodeEntity?) -> Unit) {
        viewModelScope.launch {
            onFound(repo.getEpisodeByGuid(guid))
        }
    }

    fun exportCurrentStudyNotesMarkdown(uri: Uri) {
        val state = playbackState.value
        val item = state.currentItem ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val notes = repo.getBookmarksOnceForMedia(item.mediaId)
            repo.exportStudyNotesMarkdownToUri(uri, item, notes, state.transcriptCues)
                .onSuccess { showStatus(it) }
                .onFailure { e -> showStatus("Error exportando notas: ${e.message}") }
            _isBusy.value = false
        }
    }

    fun exportCurrentStudyTranscriptVtt(uri: Uri) {
        val state = playbackState.value
        val item = state.currentItem ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val notes = repo.getBookmarksOnceForMedia(item.mediaId)
            repo.exportStudyTranscriptVttToUri(uri, item, notes, state.transcriptCues)
                .onSuccess { showStatus(it) }
                .onFailure { e -> showStatus("Error exportando transcript: ${e.message}") }
            _isBusy.value = false
        }
    }

    fun exportCurrentStudyZipToUri(uri: Uri, selection: StudyExportSelection) {
        val state = playbackState.value
        val item = state.currentItem ?: return
        viewModelScope.launch {
            _isBusy.value = true
            showStatus("Empaquetando archivo ZIP...")
            val notes = repo.getBookmarksOnceForMedia(item.mediaId)
            repo.exportStudyZipToUri(uri, item, notes, state.transcriptCues, selection)
                .onSuccess { showStatus(it) }
                .onFailure { e -> showStatus("Error creando ZIP: ${e.message}") }
            _isBusy.value = false
        }
    }

    fun exportCurrentStudyZipAuto(selection: StudyExportSelection) {
        val state = playbackState.value
        val item = state.currentItem ?: return
        viewModelScope.launch {
            _isBusy.value = true
            showStatus("Creando ZIP en Descargas/DOCListen...")
            val notes = repo.getBookmarksOnceForMedia(item.mediaId)
            repo.exportStudyZipAutomatic(item, notes, state.transcriptCues, selection)
                .onSuccess { showStatus(it) }
                .onFailure { e -> showStatus("Error creando ZIP: ${e.message}") }
            _isBusy.value = false
        }
    }

    fun exportCurrentStudyZipToFolder(treeUri: Uri, selection: StudyExportSelection) {
        val state = playbackState.value
        val item = state.currentItem ?: return
        viewModelScope.launch {
            _isBusy.value = true
            showStatus("Creando ZIP en carpeta elegida...")
            val notes = repo.getBookmarksOnceForMedia(item.mediaId)
            repo.exportStudyZipToFolder(item, notes, state.transcriptCues, selection, treeUri)
                .onSuccess { showStatus(it) }
                .onFailure { e -> showStatus("Error creando ZIP: ${e.message}") }
            _isBusy.value = false
        }
    }

    fun exportCurrentStudyFilesAuto(selection: StudyExportSelection) {
        val state = playbackState.value
        val item = state.currentItem ?: return
        viewModelScope.launch {
            _isBusy.value = true
            showStatus("Exportando archivos de estudio...")
            val notes = repo.getBookmarksOnceForMedia(item.mediaId)
            repo.exportStudyFilesAutomatic(item, notes, state.transcriptCues, selection)
                .onSuccess { showStatus(it) }
                .onFailure { e -> showStatus("Error al exportar: ${e.message}") }
            _isBusy.value = false
        }
    }

    fun exportCurrentStudyFilesToFolder(treeUri: Uri, selection: StudyExportSelection) {
        val state = playbackState.value
        val item = state.currentItem ?: return
        viewModelScope.launch {
            _isBusy.value = true
            showStatus("Exportando archivos de estudio...")
            val notes = repo.getBookmarksOnceForMedia(item.mediaId)
            repo.exportStudyFilesToFolder(item, notes, state.transcriptCues, selection, treeUri)
                .onSuccess { showStatus(it) }
                .onFailure { e -> showStatus("Error al exportar: ${e.message}") }
            _isBusy.value = false
        }
    }

    fun exportCurrentStudyBundleAuto() = exportCurrentStudyFilesAuto(
        StudyExportSelection(includeAudio = true, includeMarkdown = true, includeTranscriptVtt = false)
    )

    fun exportCurrentStudyBundleToFolder(treeUri: Uri) = exportCurrentStudyFilesToFolder(
        treeUri,
        StudyExportSelection(includeAudio = true, includeMarkdown = true, includeTranscriptVtt = false)
    )

    companion object {
        fun factory(container: DOCListenContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DOCListenViewModel(container) as T
                }
            }
    }
}
