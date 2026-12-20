package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.local.AudiobookChapterEntity
import com.example.data.local.AudiobookEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.PreferencesRepository
import com.example.data.model.AudiobookSource
import com.example.data.model.ChapterItem
import com.example.data.model.MediaFormat
import com.example.data.model.PlayableAudio
import com.example.data.model.RadioStationPreview
import com.example.data.model.TranscriptCue
import com.example.data.model.UserPreferences
import com.example.data.repository.DOCListenRepository
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackUiState(
    val currentItem: PlayableAudio? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val skipSilence: Boolean = false,
    val voiceBoost: Boolean = false,
    val liveIcyTitle: String? = null,
    val chapters: List<ChapterItem> = emptyList(),
    val currentChapterIndex: Int = 0,
    val transcriptCues: List<TranscriptCue> = emptyList(),
    val isLoadingTranscript: Boolean = false,
    val errorMessage: String? = null,
    val pendingAutoNextCountdownSec: Int? = null,
    val pendingAutoNextTitle: String? = null
) {
    val activeChapter: ChapterItem?
        get() {
            if (chapters.isEmpty()) return null
            if (currentItem?.format == MediaFormat.AUDIOBOOK) {
                return chapters.getOrNull(currentChapterIndex)
            }
            return chapters.lastOrNull { it.startMs <= positionMs } ?: chapters.firstOrNull()
        }
}

class AudioEngineController(
    private val context: Context,
    private val repository: DOCListenRepository,
    private val prefsRepo: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playbackState = MutableStateFlow(PlaybackUiState())
    val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingPlayAction: (() -> Unit)? = null
    private var positionTickerJob: Job? = null
    private var autoNextJob: Job? = null
    private var pendingAutoNextExecutor: (() -> Unit)? = null
    private var lastPausedAtMs: Long = 0L
    private var secondsAccumulator: Int = 0
    private var currentPrefs: UserPreferences = UserPreferences()
    private var currentAudiobookChapters: List<AudiobookChapterEntity> = emptyList()

    val sleepTimer = SleepTimerController(
        context = context,
        scope = scope,
        onVolumeScale = { scale -> controller?.volume = scale },
        onTimerExpired = { pause() }
    )

    init {
        scope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                currentPrefs = prefs
                sleepTimer.setShakeEnabled(prefs.shakeToResetSleepTimer)
                sleepTimer.setTactileWarningEnabled(prefs.sleepTimerTactileWarning)
            }
        }
        connectToService()
    }

    private fun connectToService() {
        val token = SessionToken(context, ComponentName(context, DOCListenPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val mc = future.get()
                controller = mc
                mc.addListener(playerListener)
                pendingPlayAction?.invoke()
                pendingPlayAction = null
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playbackState.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) {
                startPositionTicker()
            } else {
                lastPausedAtMs = System.currentTimeMillis()
                stopPositionTicker()
                persistCurrentPosition()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            val dur = controller?.duration?.takeIf { it > 0 } ?: _playbackState.value.durationMs
            _playbackState.update { it.copy(isBuffering = buffering, durationMs = dur) }
            if (playbackState == Player.STATE_ENDED) {
                handlePlaybackEnded()
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val item = _playbackState.value.currentItem ?: return
            if (item.format == MediaFormat.RADIO) {
                val live = mediaMetadata.title?.toString()?.trim()
                    ?: mediaMetadata.displayTitle?.toString()?.trim()
                if (!live.isNullOrBlank() && live != item.title) {
                    _playbackState.update { it.copy(liveIcyTitle = live) }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Error de reproducción: ${error.errorCodeName}"
                )
            }
        }
    }

    fun playRadio(station: RadioStationPreview) {
        scope.launch { repository.recordRadioPlayed(station) }
        val playable = repository.radioToPlayable(station)
        currentAudiobookChapters = emptyList()
        startPlayable(playable, chapterIndex = 0)
    }

    fun playEpisode(episode: EpisodeEntity, overridePositionMs: Long? = null) {
        scope.launch {
            val podcast = repository.observePodcast(episode.podcastFeedUrl).first()
            val basePlayable = repository.episodeToPlayable(episode, podcast)
            val playable = if (overridePositionMs != null) {
                basePlayable.copy(positionMs = overridePositionMs.coerceAtLeast(0L))
            } else {
                basePlayable
            }
            currentAudiobookChapters = emptyList()
            startPlayable(playable, chapterIndex = 0)
            // Fetch chapters & transcript in background
            val fetchedChapters = repository.fetchChaptersForEpisode(episode)
            if (fetchedChapters.isNotEmpty() && _playbackState.value.currentItem?.mediaId == episode.guid) {
                _playbackState.update { it.copy(chapters = fetchedChapters) }
            }
            if (!episode.transcriptUrl.isNullOrBlank()) {
                _playbackState.update { it.copy(isLoadingTranscript = true) }
                val cues = repository.fetchTranscript(episode.transcriptUrl)
                if (_playbackState.value.currentItem?.mediaId == episode.guid) {
                    _playbackState.update { it.copy(transcriptCues = cues, isLoadingTranscript = false) }
                }
            }
        }
    }

    fun playAudiobook(
        book: AudiobookEntity,
        chapters: List<AudiobookChapterEntity>,
        startChapterIndex: Int? = null,
        overridePositionMs: Long? = null
    ) {
        if (chapters.isEmpty()) return
        currentAudiobookChapters = chapters.sortedBy { it.chapterIndex }
        val idx = (startChapterIndex ?: book.currentChapterIndex).coerceIn(0, currentAudiobookChapters.lastIndex)
        val ch = currentAudiobookChapters[idx]
        val startPos = when {
            overridePositionMs != null -> overridePositionMs.coerceAtLeast(0L)
            startChapterIndex == null || startChapterIndex == book.currentChapterIndex -> book.currentPositionMs
            else -> 0L
        }
        val chapterItems = currentAudiobookChapters.map {
            ChapterItem(
                index = it.chapterIndex,
                title = it.title,
                startMs = it.startOffsetMs,
                durationMs = it.durationMs,
                audioUrl = it.localFilePath ?: it.audioUri
            )
        }
        val playable = PlayableAudio(
            mediaId = ch.chapterId,
            format = MediaFormat.AUDIOBOOK,
            title = book.title,
            subtitle = ch.title,
            streamUrl = ch.audioUri,
            localFilePath = ch.localFilePath,
            artworkUrl = book.artworkUri.ifBlank { null },
            durationMs = ch.durationMs,
            positionMs = startPos,
            parentId = book.id,
            showNotesHtml = book.description,
            chapters = chapterItems,
            preferredSpeed = book.preferredSpeed
        )
        startPlayable(playable, chapterIndex = idx)
        // Prefetch next online audiobook chapter automatically in background on Wi-Fi
        if (currentPrefs.autoDownloadNextAudiobookChapter && book.sourceType != AudiobookSource.LOCAL_SAF.name) {
            val nextChapter = currentAudiobookChapters.getOrNull(idx + 1)
            if (nextChapter != null && nextChapter.downloadStatus == "NONE") {
                scope.launch {
                    repository.enqueueAudiobookChapterDownload(nextChapter, wifiOnly = currentPrefs.wifiOnlyDownloads)
                }
            }
        }
    }

    fun playPlayable(item: PlayableAudio) {
        currentAudiobookChapters = emptyList()
        startPlayable(item, chapterIndex = 0)
        if (item.format == MediaFormat.PODCAST) {
            scope.launch {
                if (item.chapters.isEmpty() && !item.chaptersUrl.isNullOrBlank()) {
                    val fetched = repository.fetchChaptersForEpisode(
                        EpisodeEntity(
                            guid = item.mediaId,
                            podcastFeedUrl = item.parentId,
                            podcastTitle = item.subtitle,
                            title = item.title,
                            audioUrl = item.streamUrl,
                            chaptersUrl = item.chaptersUrl
                        )
                    )
                    if (fetched.isNotEmpty() && _playbackState.value.currentItem?.mediaId == item.mediaId) {
                        _playbackState.update { it.copy(chapters = fetched) }
                    }
                }
                if (!item.transcriptUrl.isNullOrBlank()) {
                    _playbackState.update { it.copy(isLoadingTranscript = true) }
                    val cues = repository.fetchTranscript(item.transcriptUrl)
                    if (_playbackState.value.currentItem?.mediaId == item.mediaId) {
                        _playbackState.update { it.copy(transcriptCues = cues, isLoadingTranscript = false) }
                    }
                }
            }
        }
    }

    private fun startPlayable(item: PlayableAudio, chapterIndex: Int) {
        cancelAutoNext()
        val action: () -> Unit = action@{
            val mc = controller
            if (mc != null) {
                val effectiveUri = resolveMediaUri(item)
                if (effectiveUri == Uri.EMPTY) {
                    _playbackState.update {
                        it.copy(
                            currentItem = item,
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "Este episodio no tiene una URL de audio válida."
                        )
                    }
                    return@action
                }
                val mediaMetadata = MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setArtist(item.subtitle)
                    .apply {
                        item.artworkUrl?.takeIf { it.isNotBlank() }?.let {
                            setArtworkUri(Uri.parse(it))
                        }
                    }
                    .build()

                val mediaItem = MediaItem.Builder()
                    .setMediaId(item.mediaId)
                    .setUri(effectiveUri)
                    .setMediaMetadata(mediaMetadata)
                    .build()

                val isRadio = item.format == MediaFormat.RADIO
                val profileSpeed = when (item.format) {
                    MediaFormat.RADIO -> 1.0f
                    MediaFormat.PODCAST -> currentPrefs.podcastSpeed
                    MediaFormat.AUDIOBOOK -> currentPrefs.audiobookSpeed
                }
                val targetSpeed = if (isRadio) 1.0f else (item.preferredSpeed ?: profileSpeed)
                val targetSkipSilence = when (item.format) {
                    MediaFormat.RADIO -> false
                    MediaFormat.PODCAST -> currentPrefs.podcastSkipSilence
                    MediaFormat.AUDIOBOOK -> currentPrefs.audiobookSkipSilence
                }
                val targetVoiceBoost = when (item.format) {
                    MediaFormat.RADIO -> currentPrefs.radioVoiceBoost
                    MediaFormat.PODCAST -> currentPrefs.podcastVoiceBoost
                    MediaFormat.AUDIOBOOK -> currentPrefs.audiobookVoiceBoost
                }

                val startPosMs = if (isRadio) {
                    0L
                } else if (item.positionMs > 0) {
                    item.positionMs
                } else {
                    item.introSkipSec * 1000L
                }

                _playbackState.value = PlaybackUiState(
                    currentItem = item,
                    isPlaying = true,
                    isBuffering = true,
                    positionMs = startPosMs,
                    durationMs = item.durationMs,
                    speed = targetSpeed,
                    skipSilence = targetSkipSilence,
                    voiceBoost = targetVoiceBoost,
                    liveIcyTitle = null,
                    chapters = item.chapters,
                    currentChapterIndex = chapterIndex,
                    transcriptCues = emptyList(),
                    errorMessage = null
                )

                mc.volume = 1.0f
                mc.setMediaItem(mediaItem, startPosMs)
                mc.playbackParameters = PlaybackParameters(targetSpeed)
                sendAudioEffectCommand(DOCListenPlaybackService.CMD_SET_SKIP_SILENCE, targetSkipSilence)
                sendAudioEffectCommand(DOCListenPlaybackService.CMD_SET_VOICE_BOOST, targetVoiceBoost)
                mc.prepare()
                mc.play()
            }
        }
        if (controller != null) {
            action()
        } else {
            pendingPlayAction = action
        }
    }

    fun togglePlayPause() {
        cancelAutoNext()
        val mc = controller ?: return
        val item = _playbackState.value.currentItem ?: return
        if (mc.isPlaying) {
            mc.pause()
        } else {
            // Smart Rewind if paused > 30s on non-radio content
            if (currentPrefs.smartRewind &&
                item.format != MediaFormat.RADIO &&
                lastPausedAtMs > 0L &&
                System.currentTimeMillis() - lastPausedAtMs > 30_000L
            ) {
                val rewound = (mc.currentPosition - 4_000L).coerceAtLeast(0L)
                mc.seekTo(rewound)
            }
            mc.play()
        }
    }

    fun pause() {
        cancelAutoNext()
        controller?.pause()
    }

    fun stopAndDismiss() {
        cancelAutoNext()
        sleepTimer.cancel()
        val state = _playbackState.value
        val item = state.currentItem
        if (item != null && item.format != MediaFormat.RADIO) {
            val pos = controller?.currentPosition ?: state.positionMs
            val dur = (controller?.duration?.takeIf { it > 0 } ?: state.durationMs)
            val chIdx = state.currentChapterIndex
            scope.launch {
                repository.savePlaybackProgress(
                    mediaId = item.mediaId,
                    format = item.format,
                    parentId = item.parentId,
                    positionMs = pos,
                    durationMs = dur,
                    chapterIndex = chIdx
                )
            }
        }
        controller?.stop()
        controller?.clearMediaItems()
        currentAudiobookChapters = emptyList()
        _playbackState.value = PlaybackUiState()
    }

    fun seekTo(positionMs: Long) {
        cancelAutoNext()
        val mc = controller ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        mc.seekTo(clamped)
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun rewind() {
        val mc = controller ?: return
        val delta = currentPrefs.rewindSeconds * 1000L
        seekTo((mc.currentPosition - delta).coerceAtLeast(0L))
    }

    fun fastForward() {
        val mc = controller ?: return
        val delta = currentPrefs.forwardSeconds * 1000L
        val max = mc.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        seekTo((mc.currentPosition + delta).coerceAtMost(max))
    }

    fun selectChapter(chapter: ChapterItem) {
        val item = _playbackState.value.currentItem ?: return
        if (item.format == MediaFormat.AUDIOBOOK && currentAudiobookChapters.isNotEmpty()) {
            val targetIdx = chapter.index.coerceIn(0, currentAudiobookChapters.lastIndex)
            scope.launch {
                val book = repository.observeAudiobook(item.parentId).first()
                if (book != null) {
                    playAudiobook(book, currentAudiobookChapters, startChapterIndex = targetIdx)
                }
            }
        } else {
            seekTo(chapter.startMs)
        }
    }

    fun setSpeed(speed: Float) {
        val item = _playbackState.value.currentItem ?: return
        if (item.format == MediaFormat.RADIO) return
        val clamped = (Math.round(speed * 20f) / 20f).coerceIn(0.5f, 3.0f)
        controller?.playbackParameters = PlaybackParameters(clamped)
        _playbackState.update { it.copy(speed = clamped) }
        scope.launch { prefsRepo.setSpeedForFormat(item.format, clamped) }
    }

    fun setSkipSilence(enabled: Boolean) {
        val item = _playbackState.value.currentItem ?: return
        if (item.format == MediaFormat.RADIO) return
        sendAudioEffectCommand(DOCListenPlaybackService.CMD_SET_SKIP_SILENCE, enabled)
        _playbackState.update { it.copy(skipSilence = enabled) }
        scope.launch { prefsRepo.setSkipSilenceForFormat(item.format, enabled) }
    }

    fun setVoiceBoost(enabled: Boolean) {
        val item = _playbackState.value.currentItem ?: return
        sendAudioEffectCommand(DOCListenPlaybackService.CMD_SET_VOICE_BOOST, enabled)
        _playbackState.update { it.copy(voiceBoost = enabled) }
        scope.launch { prefsRepo.setVoiceBoostForFormat(item.format, enabled) }
    }

    fun previousTrackOrChapter() {
        val state = _playbackState.value
        val item = state.currentItem ?: return
        if (item.format == MediaFormat.RADIO) return

        // For audiobooks with multiple chapters, jump to previous chapter if near start, else restart chapter
        if (item.format == MediaFormat.AUDIOBOOK && currentAudiobookChapters.isNotEmpty()) {
            if (state.positionMs > 5_000L) {
                seekTo(0L)
            } else {
                val prevIdx = (state.currentChapterIndex - 1).coerceAtLeast(0)
                if (prevIdx != state.currentChapterIndex) {
                    selectChapter(state.chapters[prevIdx])
                } else {
                    seekTo(0L)
                }
            }
            return
        }

        // For podcasts with chapters, jump to previous chapter; otherwise restart from 0
        val chapters = state.chapters
        if (chapters.isNotEmpty()) {
            val prevChapter = chapters.lastOrNull { it.startMs < (state.positionMs - 4_000L) }
            if (prevChapter != null) {
                seekTo(prevChapter.startMs)
                return
            }
        }
        seekTo(0L)
    }

    fun nextTrackOrChapter() {
        val state = _playbackState.value
        val item = state.currentItem ?: return
        if (item.format == MediaFormat.RADIO) return

        if (item.format == MediaFormat.AUDIOBOOK && currentAudiobookChapters.isNotEmpty()) {
            val nextIdx = state.currentChapterIndex + 1
            if (nextIdx in currentAudiobookChapters.indices) {
                selectChapter(state.chapters[nextIdx])
                return
            }
        }

        val chapters = state.chapters
        if (chapters.isNotEmpty()) {
            val nextChapter = chapters.firstOrNull { it.startMs > state.positionMs + 1_000L }
            if (nextChapter != null) {
                seekTo(nextChapter.startMs)
                return
            }
        }

        // Otherwise advance to next item in queue if available
        scope.launch {
            val next = repository.popNextInQueue(item.mediaId)
            if (next != null) {
                playPlayable(next)
            }
        }
    }

    fun retryCurrent() {
        val state = _playbackState.value
        val item = state.currentItem ?: return
        startPlayable(item.copy(positionMs = state.positionMs), chapterIndex = state.currentChapterIndex)
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    private fun sendAudioEffectCommand(action: String, enabled: Boolean) {
        val mc = controller ?: return
        val args = Bundle().apply { putBoolean(DOCListenPlaybackService.ARG_ENABLED, enabled) }
        mc.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
    }

    fun cancelAutoNext() {
        autoNextJob?.cancel()
        autoNextJob = null
        pendingAutoNextExecutor = null
        _playbackState.update {
            if (it.pendingAutoNextCountdownSec != null || it.pendingAutoNextTitle != null) {
                it.copy(pendingAutoNextCountdownSec = null, pendingAutoNextTitle = null)
            } else {
                it
            }
        }
    }

    fun playPendingAutoNextNow() {
        val executor = pendingAutoNextExecutor ?: return
        cancelAutoNext()
        executor()
    }

    private fun scheduleAutoNextAfterSilence(nextTitle: String, onTrigger: () -> Unit) {
        cancelAutoNext()
        pendingAutoNextExecutor = onTrigger
        autoNextJob = scope.launch {
            for (sec in 3 downTo 1) {
                _playbackState.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        pendingAutoNextCountdownSec = sec,
                        pendingAutoNextTitle = nextTitle
                    )
                }
                delay(1000L)
            }
            val exec = pendingAutoNextExecutor
            cancelAutoNext()
            exec?.invoke()
        }
    }

    private fun handlePlaybackEnded() {
        val state = _playbackState.value
        val item = state.currentItem ?: return
        if (sleepTimer.onItemEnded()) return

        scope.launch {
            if (item.format == MediaFormat.PODCAST) {
                repository.markEpisodePlayed(item.mediaId, played = true, autoDeleteFile = currentPrefs.autoDeletePlayed)
                if (!currentPrefs.autoPlayNextPodcastEpisode) return@launch

                val queuedNext = repository.peekNextInQueue(item.mediaId)
                if (queuedNext != null) {
                    scheduleAutoNextAfterSilence(queuedNext.title) {
                        scope.launch {
                            val popped = repository.popNextInQueue(item.mediaId) ?: queuedNext
                            playPlayable(popped)
                        }
                    }
                } else {
                    val nextInFeed = repository.findNextEpisodeInPodcast(item.parentId, item.mediaId)
                    if (nextInFeed != null) {
                        scheduleAutoNextAfterSilence(nextInFeed.title) {
                            playPlayable(nextInFeed)
                        }
                    }
                }
            } else if (item.format == MediaFormat.AUDIOBOOK && currentAudiobookChapters.isNotEmpty()) {
                if (!currentPrefs.autoPlayNextAudiobookChapter) return@launch
                val nextIndex = state.currentChapterIndex + 1
                if (nextIndex in currentAudiobookChapters.indices) {
                    val nextChapter = currentAudiobookChapters[nextIndex]
                    scheduleAutoNextAfterSilence(nextChapter.title) {
                        scope.launch {
                            val book = repository.observeAudiobook(item.parentId).first()
                            if (book != null) {
                                playAudiobook(book, currentAudiobookChapters, startChapterIndex = nextIndex)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (true) {
                delay(1000L)
                val mc = controller ?: break
                if (!mc.isPlaying) break
                val pos = mc.currentPosition.coerceAtLeast(0L)
                val dur = mc.duration.takeIf { it > 0 } ?: _playbackState.value.durationMs
                _playbackState.update { it.copy(positionMs = pos, durationMs = dur) }
                secondsAccumulator++
                if (secondsAccumulator >= 10) {
                    val elapsed = secondsAccumulator.toLong()
                    secondsAccumulator = 0
                    val cur = _playbackState.value
                    val item = cur.currentItem
                    if (item != null) {
                        val speedSaved = if (cur.speed > 1.0f) ((elapsed * (cur.speed - 1.0f))).toLong() else 0L
                        val silenceSaved = if (cur.skipSilence && item.format != MediaFormat.RADIO) 1L else 0L
                        repository.recordListeningSeconds(item.format, elapsed, speedSaved + silenceSaved)
                        if (item.format != MediaFormat.RADIO) {
                            repository.savePlaybackProgress(
                                mediaId = item.mediaId,
                                format = item.format,
                                parentId = item.parentId,
                                positionMs = pos,
                                durationMs = dur,
                                chapterIndex = cur.currentChapterIndex
                            )
                        }
                    }
                }
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun persistCurrentPosition() {
        val cur = _playbackState.value
        val item = cur.currentItem ?: return
        if (item.format == MediaFormat.RADIO) return
        val pos = controller?.currentPosition?.coerceAtLeast(0L) ?: cur.positionMs
        val dur = controller?.duration?.takeIf { it > 0 } ?: cur.durationMs
        scope.launch {
            repository.savePlaybackProgress(
                mediaId = item.mediaId,
                format = item.format,
                parentId = item.parentId,
                positionMs = pos,
                durationMs = dur,
                chapterIndex = cur.currentChapterIndex
            )
        }
    }

    private fun resolveMediaUri(item: PlayableAudio): Uri {
        val local = item.localFilePath?.trim()
        if (!local.isNullOrBlank()) {
            if (local.startsWith("content://") || local.startsWith("file://")) {
                return Uri.parse(local)
            }
            val f = File(local)
            if (f.exists() && f.length() > 0L) return Uri.fromFile(f)
        }
        val cleanStream = item.streamUrl.trim()
        if (cleanStream.isBlank()) return Uri.EMPTY
        return Uri.parse(cleanStream)
    }
}
