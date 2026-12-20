package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.data.local.BookmarkEntity
import com.example.data.local.QueueItemEntity
import com.example.data.model.ChapterItem
import com.example.data.model.DoctextCatalog
import com.example.data.model.MediaFormat
import com.example.data.model.SleepTimerMode
import com.example.data.model.UserPreferences
import com.example.designsystem.InkBadge
import com.example.designsystem.InkBottomSheetFrame
import com.example.designsystem.InkCard
import com.example.designsystem.InkCompactTag
import com.example.designsystem.InkDashedDivider
import com.example.designsystem.InkDialog
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkPrimaryButton
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkTheme
import com.example.player.PlaybackUiState
import com.example.player.SleepTimerState
import com.example.ui.components.DoctextNoteEditor
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.formatDurationMs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    sleepState: SleepTimerState,
    prefs: UserPreferences,
    doctextCatalog: DoctextCatalog = DoctextCatalog(),
    bookmarks: List<BookmarkEntity>,
    queueItems: List<QueueItemEntity>,
    isCurrentEpisodeDownloaded: Boolean,
    isCurrentRadioFavorite: Boolean,
    onClose: () -> Unit,
    onOpenPodcastSubscription: (String) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onRetry: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleDownload: () -> Unit,
    onExportCurrentPodcast: () -> Unit = {},
    onToggleRadioFavorite: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSkipSilence: (Boolean) -> Unit,
    onSetVoiceBoost: (Boolean) -> Unit,
    onStartSleepMinutes: (Int) -> Unit,
    onStartSleepEndOfItem: (Int) -> Unit,
    onExtendSleep: () -> Unit,
    onCancelSleep: () -> Unit,
    onSelectChapter: (ChapterItem) -> Unit,
    onAddBookmark: (label: String, note: String) -> Unit,
    onAddStudyNote: (positionMs: Long, label: String, note: String) -> Unit = { _, label, note -> onAddBookmark(label, note) },
    onUpdateStudyNote: (BookmarkEntity) -> Unit = {},
    onDeleteBookmark: (Long) -> Unit,
    onExportStudyNotesMd: () -> Unit = {},
    onExportStudyBundle: () -> Unit = {},
    onPlayQueueItem: (QueueItemEntity) -> Unit,
    onCancelAutoNext: () -> Unit,
    onPlayAutoNextNow: () -> Unit
) {
    var activeSheet by remember { mutableStateOf<PlayerToolSheet?>(null) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var editingBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var capturedNotePositionMs by remember { mutableLongStateOf(0L) }
    var autoPauseWhileWriting by remember { mutableStateOf(true) }
    var resumeAfterNoteDialog by remember { mutableStateOf(false) }

    val openNewStudyNote: () -> Unit = {
        editingBookmark = null
        capturedNotePositionMs = playbackState.positionMs
        if (autoPauseWhileWriting && playbackState.isPlaying) {
            onTogglePlayPause()
            resumeAfterNoteDialog = true
        } else {
            resumeAfterNoteDialog = false
        }
        showBookmarkDialog = true
    }

    val openEditStudyNote: (BookmarkEntity) -> Unit = { bm ->
        editingBookmark = bm
        capturedNotePositionMs = bm.positionMs
        resumeAfterNoteDialog = false
        showBookmarkDialog = true
    }

    val closeNoteDialog: (Boolean) -> Unit = { rewindOnResume ->
        showBookmarkDialog = false
        editingBookmark = null
        if (resumeAfterNoteDialog) {
            resumeAfterNoteDialog = false
            if (rewindOnResume) {
                onSeekTo((capturedNotePositionMs - 2000L).coerceAtLeast(0L))
            }
            if (!playbackState.isPlaying) {
                onTogglePlayPause()
            }
        }
    }

    BackHandler(onBack = {
        if (activeSheet != null) {
            activeSheet = null
        } else {
            onClose()
        }
    })

    val item = playbackState.currentItem
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val maxVolume = remember(audioManager) {
        (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
    }
    var volumeLevel by remember {
        mutableFloatStateOf((audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 8).toFloat())
    }

    LaunchedEffect(item?.mediaId) {
        audioManager?.let {
            volumeLevel = it.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
        }
    }

    val volumePercent = ((volumeLevel / maxVolume.toFloat()) * 100f)
        .roundToInt()
        .coerceIn(0, 100)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper)
            .statusBarsPadding()
            .displayCutoutPadding()
            .navigationBarsPadding()
            .testTag("now_playing_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        val swipeDownThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
        val swipeDownModifier = if (prefs.swipeDownToMinimizePlayer) {
            Modifier.pointerInput(prefs.swipeDownToMinimizePlayer) {
                var dragSum = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragSum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) dragSum += dragAmount
                    },
                    onDragEnd = {
                        if (dragSum >= swipeDownThresholdPx) {
                            onClose()
                        }
                        dragSum = 0f
                    },
                    onDragCancel = { dragSum = 0f }
                )
            }
        } else {
            Modifier
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Minimal, spacious top bar with large, unmistakable collapse chevron + swipe-down gesture
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(swipeDownModifier)
                    .padding(horizontal = spacing.screenHorizontal - 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerTransportIcon(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimizar reproductor",
                    iconSize = 34.dp,
                    touchSize = 50.dp,
                    onClick = onClose,
                    modifier = Modifier.testTag("player_collapse_btn")
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val formatLabel = when (item?.format) {
                        MediaFormat.RADIO -> "RADIO EN VIVO"
                        MediaFormat.PODCAST -> "PODCAST"
                        MediaFormat.AUDIOBOOK -> "AUDIOLIBRO"
                        null -> "REPRODUCTOR"
                    }
                    Text(
                        text = formatLabel,
                        style = InkTheme.typography.sectionHeader,
                        color = colors.ink,
                        maxLines = 1
                    )
                    val statusText = when {
                        item == null -> ""
                        playbackState.isBuffering -> "CONECTANDO..."
                        item.format == MediaFormat.PODCAST && isCurrentEpisodeDownloaded -> "OFFLINE"
                        item.format == MediaFormat.PODCAST -> "STREAMING"
                        playbackState.isPlaying -> "EN REPRODUCCIÓN"
                        else -> "EN PAUSA"
                    }
                    if (statusText.isNotEmpty()) {
                        Text(
                            text = statusText,
                            style = InkTheme.typography.badge,
                            color = colors.inkMuted,
                            maxLines = 1
                        )
                    }
                }

                if (item != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.format != MediaFormat.RADIO) {
                            PlayerTransportIcon(
                                icon = Icons.Rounded.NoteAdd,
                                contentDescription = "Añadir nota de estudio en este segundo",
                                iconSize = 25.dp,
                                touchSize = 48.dp,
                                onClick = openNewStudyNote,
                                modifier = Modifier.testTag("player_add_bookmark_btn")
                            )
                        } else {
                            PlayerTransportIcon(
                                icon = Icons.Rounded.Refresh,
                                contentDescription = "Reconectar emisora",
                                iconSize = 25.dp,
                                touchSize = 48.dp,
                                onClick = onRetry,
                                modifier = Modifier.testTag("player_reconnect_btn")
                            )
                        }
                        PlayerTransportIcon(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Más opciones (Información, Exportar y Descargas)",
                            iconSize = 26.dp,
                            touchSize = 48.dp,
                            onClick = { activeSheet = PlayerToolSheet.MORE },
                            modifier = Modifier.testTag("player_more_btn")
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(50.dp))
                }
            }

            if (item == null) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    InkEmptyState(
                        title = "Nada en reproducción",
                        subtitle = "Elige una emisora de radio, un episodio de podcast o un audiolibro.",
                        icon = Icons.Rounded.PlayArrow
                    )
                }
            } else {
                val isRadio = item.format == MediaFormat.RADIO
                val isPodcast = item.format == MediaFormat.PODCAST
                val isAudiobook = item.format == MediaFormat.AUDIOBOOK
                val fallbackIcon = when (item.format) {
                    MediaFormat.RADIO -> Icons.Rounded.Radio
                    MediaFormat.PODCAST -> Icons.Rounded.Podcasts
                    MediaFormat.AUDIOBOOK -> Icons.AutoMirrored.Rounded.MenuBook
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val compactHeight = maxHeight < 520.dp
                    val artworkSize = when {
                        maxHeight < 460.dp -> 148.dp
                        maxHeight < 560.dp -> 196.dp
                        else -> 244.dp
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = spacing.screenHorizontal),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = if (compactHeight) Arrangement.spacedBy(10.dp) else Arrangement.SpaceEvenly
                    ) {
                        // 1. Editorial Artwork Frame (also supports swipe-down to minimize)
                        Box(modifier = swipeDownModifier) {
                            InkMediaArtwork(
                                url = item.artworkUrl,
                                fallbackIcon = fallbackIcon,
                                size = artworkSize
                            )
                        }

                        // 2. Title + Format-specific Subtitle/Chapter + Inline Quick Action
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (isAudiobook) {
                                    // Book title above + LARGE bold Chapter title as main hero
                                    val chapterTitle = playbackState.activeChapter?.title ?: item.subtitle
                                    Text(
                                        text = item.title,
                                        style = InkTheme.typography.subtitle.copy(fontWeight = FontWeight.Medium),
                                        color = colors.inkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = chapterTitle,
                                        style = InkTheme.typography.title.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 22.sp,
                                            lineHeight = 27.sp
                                        ),
                                        color = colors.ink,
                                        maxLines = if (prefs.fullEpisodeTitles) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Text(
                                        text = item.title,
                                        style = InkTheme.typography.title.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp,
                                            lineHeight = 25.sp
                                        ),
                                        color = colors.ink,
                                        maxLines = if (prefs.fullEpisodeTitles) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    if (isPodcast && item.parentId.isNotBlank()) {
                                        // Tappable Podcast subscription link -> navigates to subscription & description
                                        val linkShape = InkTheme.shapes.control(roundedRadius = 8.dp, pillRadius = 16.dp)
                                        Row(
                                            modifier = Modifier
                                                .defaultMinSize(minHeight = 36.dp)
                                                .clip(linkShape)
                                                .clickable { onOpenPodcastSubscription(item.parentId) }
                                                .padding(end = 6.dp, top = 2.dp, bottom = 2.dp)
                                                .testTag("player_podcast_title_link"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Podcasts,
                                                contentDescription = null,
                                                tint = colors.ink,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = item.subtitle.ifBlank { "Ver suscripción" },
                                                style = InkTheme.typography.body.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 15.sp
                                                ),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = "Ir a la suscripción del podcast",
                                                tint = colors.inkSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        val activeCh = playbackState.activeChapter?.title
                                        if (!activeCh.isNullOrBlank()) {
                                            Text(
                                                text = activeCh,
                                                style = InkTheme.typography.caption,
                                                color = colors.inkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = playbackState.liveIcyTitle ?: item.subtitle,
                                            style = InkTheme.typography.subtitle.copy(fontSize = 15.sp),
                                            color = colors.inkSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (item.format == MediaFormat.RADIO) {
                                Spacer(modifier = Modifier.width(8.dp))
                                InkIconButton(
                                    icon = if (isCurrentRadioFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = if (isCurrentRadioFavorite) "Quitar de favoritos" else "Guardar emisora en favoritos",
                                    inverted = isCurrentRadioFavorite,
                                    bordered = true,
                                    onClick = onToggleRadioFavorite,
                                    modifier = Modifier.testTag("player_radio_fav_btn")
                                )
                            }
                        }

                        // Inline recoverable error banner
                        if (!playbackState.errorMessage.isNullOrBlank()) {
                            InkCard(emphasized = true, contentPadding = 12.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = playbackState.errorMessage,
                                        style = InkTheme.typography.caption,
                                        color = colors.error,
                                        modifier = Modifier.weight(1f)
                                    )
                                    InkOutlinedButton(
                                        text = "Reintentar",
                                        onClick = onRetry
                                    )
                                }
                            }
                        }

                        // 3-second silence Auto-Next countdown banner
                        val autoNextSec = playbackState.pendingAutoNextCountdownSec
                        if (autoNextSec != null) {
                            InkCard(
                                emphasized = true,
                                contentPadding = 12.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_auto_next_banner")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    InkBadge(
                                        text = "SILENCIO • ${autoNextSec}s",
                                        inverted = true
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Siguiente: ${playbackState.pendingAutoNextTitle.orEmpty()}",
                                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                        color = colors.ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    InkOutlinedButton(
                                        text = "Cancelar",
                                        onClick = onCancelAutoNext,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("player_auto_next_cancel_btn")
                                    )
                                    InkPrimaryButton(
                                        text = "Reproducir ya",
                                        onClick = onPlayAutoNextNow,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("player_auto_next_now_btn")
                                    )
                                }
                            }
                        }

                        // 3. Progress Scrubber or Live Indicator (with Live Synchronized Study Note Pill & Timeline Ticks)
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (!isRadio) {
                                val sortedBookmarks = remember(bookmarks) {
                                    bookmarks.sortedBy { it.positionMs }
                                }
                                val liveActiveNote = remember(sortedBookmarks, playbackState.positionMs) {
                                    sortedBookmarks.lastOrNull {
                                        playbackState.positionMs >= it.positionMs &&
                                            playbackState.positionMs <= it.positionMs + 15_000L
                                    }
                                }
                                if (liveActiveNote != null) {
                                    val pillShape = InkTheme.shapes.control(roundedRadius = 10.dp, pillRadius = 16.dp)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 6.dp)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(pillShape)
                                            .background(colors.ink.copy(alpha = 0.06f), pillShape)
                                            .border(InkTheme.spacing.strokeStrong, colors.borderStrong, pillShape)
                                            .clickable { activeSheet = PlayerToolSheet.STUDY }
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                            .testTag("player_live_active_note_pill"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        InkBadge(
                                            text = "● ${formatDurationMs(liveActiveNote.positionMs)}",
                                            inverted = true
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = liveActiveNote.label,
                                                style = InkTheme.typography.caption.copy(fontWeight = FontWeight.Bold),
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (liveActiveNote.note.isNotBlank()) {
                                                Text(
                                                    text = liveActiveNote.note,
                                                    style = InkTheme.typography.caption,
                                                    color = colors.inkSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = "Ver notas sincronizadas",
                                            tint = colors.ink,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                val maxDur = playbackState.durationMs.coerceAtLeast(1L)
                                val sliderPos = playbackState.positionMs.coerceIn(0L, maxDur)
                                Slider(
                                    value = sliderPos.toFloat(),
                                    onValueChange = { onSeekTo(it.toLong()) },
                                    valueRange = 0f..maxDur.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = colors.ink,
                                        activeTrackColor = colors.ink,
                                        inactiveTrackColor = colors.hairline
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("player_scrubber")
                                )
                                if (playbackState.durationMs > 0L && sortedBookmarks.isNotEmpty()) {
                                    val tickColor = colors.ink
                                    val railColor = colors.hairline
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp)
                                            .height(7.dp)
                                            .testTag("player_scrubber_note_ticks")
                                    ) {
                                        drawLine(
                                            color = railColor,
                                            start = Offset(0f, size.height / 2f),
                                            end = Offset(size.width, size.height / 2f),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                        sortedBookmarks.forEach { bm ->
                                            val frac = (bm.positionMs.toFloat() / maxDur.toFloat()).coerceIn(0f, 1f)
                                            val x = frac * size.width
                                            drawLine(
                                                color = tickColor,
                                                start = Offset(x, 0f),
                                                end = Offset(x, size.height),
                                                strokeWidth = 2.5.dp.toPx()
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = formatDurationMs(playbackState.positionMs),
                                        style = InkTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                                        color = colors.inkSecondary
                                    )
                                    val rem = ((maxDur - sliderPos) / playbackState.speed)
                                        .toLong()
                                        .coerceAtLeast(0L)
                                    Text(
                                        text = "-${formatDurationMs(rem)}",
                                        style = InkTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                                        color = colors.inkMuted
                                    )
                                }
                            } else {
                                InkDashedDivider()
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InkBadge(text = "EN DIRECTO", inverted = true)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Transmisión continua",
                                        style = InkTheme.typography.caption,
                                        color = colors.inkMuted
                                    )
                                }
                            }
                        }

                        // 4. Primary Enlarged Icon Transport Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isRadio) {
                                PlayerTransportIcon(
                                    icon = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Capítulo anterior o inicio",
                                    iconSize = 34.dp,
                                    touchSize = 52.dp,
                                    onClick = onPrevious,
                                    modifier = Modifier.testTag("player_prev_btn")
                                )
                                PlayerTransportIcon(
                                    icon = if (prefs.rewindSeconds >= 25) Icons.Rounded.Replay30 else Icons.Rounded.Replay10,
                                    contentDescription = "Retroceder ${prefs.rewindSeconds} segundos",
                                    iconSize = 38.dp,
                                    touchSize = 56.dp,
                                    onClick = onRewind,
                                    modifier = Modifier.testTag("player_rewind_btn")
                                )
                            }

                            // Central high-contrast Play/Pause circle
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .clip(CircleShape)
                                    .background(colors.ink, CircleShape)
                                    .border(spacing.strokeStrong, colors.borderStrong, CircleShape)
                                    .clickable(onClick = onTogglePlayPause)
                                    .testTag("player_play_pause_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (playbackState.isBuffering) {
                                    CircularProgressIndicator(
                                        color = colors.paper,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(30.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (playbackState.isPlaying) "Pausar" else "Reproducir",
                                        tint = colors.paper,
                                        modifier = Modifier.size(42.dp)
                                    )
                                }
                            }

                            if (!isRadio) {
                                PlayerTransportIcon(
                                    icon = if (prefs.forwardSeconds <= 15) Icons.Rounded.Forward10 else Icons.Rounded.Forward30,
                                    contentDescription = "Avanzar ${prefs.forwardSeconds} segundos",
                                    iconSize = 38.dp,
                                    touchSize = 56.dp,
                                    onClick = onForward,
                                    modifier = Modifier.testTag("player_forward_btn")
                                )
                                PlayerTransportIcon(
                                    icon = Icons.Rounded.SkipNext,
                                    contentDescription = "Siguiente capítulo o cola",
                                    iconSize = 34.dp,
                                    touchSize = 52.dp,
                                    onClick = onNext,
                                    modifier = Modifier.testTag("player_next_btn")
                                )
                            }
                        }

                        // 5. Enlarged Device Volume Control Row + Live Percentage Readout
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerTransportIcon(
                                icon = Icons.AutoMirrored.Rounded.VolumeDown,
                                contentDescription = "Bajar volumen",
                                iconSize = 28.dp,
                                touchSize = 48.dp,
                                onClick = {
                                    val next = (volumeLevel.roundToInt() - 1).coerceAtLeast(0)
                                    volumeLevel = next.toFloat()
                                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                }
                            )
                            Slider(
                                value = volumeLevel,
                                onValueChange = { value ->
                                    volumeLevel = value
                                    audioManager?.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        value.roundToInt().coerceIn(0, maxVolume),
                                        0
                                    )
                                },
                                valueRange = 0f..maxVolume.toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = colors.ink,
                                    activeTrackColor = colors.ink,
                                    inactiveTrackColor = colors.hairline
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp)
                                    .testTag("player_volume_slider")
                            )
                            PlayerTransportIcon(
                                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Subir volumen",
                                iconSize = 28.dp,
                                touchSize = 48.dp,
                                onClick = {
                                    val next = (volumeLevel.roundToInt() + 1).coerceAtMost(maxVolume)
                                    volumeLevel = next.toFloat()
                                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                }
                            )
                            Text(
                                text = "$volumePercent%",
                                style = InkTheme.typography.caption.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = colors.ink,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                modifier = Modifier
                                    .width(42.dp)
                                    .testTag("player_volume_percent")
                            )
                        }
                    }
                }

                // 6. Floating Accessible Labeled Bottom Dock
                PlayerBottomIconDock(
                    speed = playbackState.speed,
                    isRadio = isRadio,
                    hasAudioFxActive = (!isRadio && (kotlin.math.abs(playbackState.speed - 1.0f) > 0.02f || playbackState.skipSilence)) || playbackState.voiceBoost,
                    sleepActive = sleepState.isActive,
                    sleepLabel = when (sleepState.mode) {
                        SleepTimerMode.MINUTES -> "${(sleepState.remainingSeconds + 59) / 60}m"
                        SleepTimerMode.END_OF_ITEM -> if (sleepState.remainingItems > 1) "${sleepState.remainingItems} cap" else "Fin"
                        SleepTimerMode.OFF -> null
                    },
                    studyNotesCount = bookmarks.size,
                    hasChapters = playbackState.chapters.isNotEmpty(),
                    hasQueueItems = queueItems.isNotEmpty(),
                    onOpenSheet = { activeSheet = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
                )
            }
        }
    }

    // Modal Bottom Sheet with RectangleShape so InkBottomSheetFrame's custom corners/border are NEVER clipped
    val openSheet = activeSheet
    if (openSheet != null && item != null) {
        val isRadio = item.format == MediaFormat.RADIO
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            shape = RectangleShape,
            containerColor = Color.Transparent,
            scrimColor = colors.ink.copy(alpha = 0.4f),
            dragHandle = null
        ) {
            InkBottomSheetFrame(title = openSheet.title) {
                when (openSheet) {
                    PlayerToolSheet.QUEUE -> {
                        PlayerQueueSheetContent(
                            queueItems = queueItems,
                            onPlayQueueItem = {
                                onPlayQueueItem(it)
                                activeSheet = null
                            }
                        )
                    }
                    PlayerToolSheet.STUDY -> {
                        PlayerStudySheetContent(
                            playbackState = playbackState,
                            bookmarks = bookmarks,
                            onTogglePlayPause = onTogglePlayPause,
                            onRewind = onRewind,
                            onForward = onForward,
                            onSeekTo = onSeekTo,
                            onPreviousTrack = onPrevious,
                            onNextTrack = onNext,
                            onSelectChapter = onSelectChapter,
                            onOpenAddStudyNote = openNewStudyNote,
                            onEditBookmark = openEditStudyNote,
                            onDeleteBookmark = onDeleteBookmark,
                            onExportStudyNotesMd = onExportStudyNotesMd,
                            onExportStudyBundle = onExportStudyBundle
                        )
                    }
                    PlayerToolSheet.CHAPTERS -> {
                        PlayerChaptersSheetContent(
                            playbackState = playbackState,
                            onSelectChapter = {
                                onSelectChapter(it)
                                activeSheet = null
                            }
                        )
                    }
                    PlayerToolSheet.INFO -> {
                        PlayerInfoSheetContent(
                            playbackState = playbackState,
                            isCurrentEpisodeDownloaded = isCurrentEpisodeDownloaded,
                            notesCount = bookmarks.size,
                            onSeekTo = {
                                onSeekTo(it)
                                activeSheet = null
                            },
                            onOpenPodcastSubscription = { feedUrl ->
                                activeSheet = null
                                onOpenPodcastSubscription(feedUrl)
                            }
                        )
                    }
                    PlayerToolSheet.MORE -> {
                        PlayerMoreSheetContent(
                            playbackState = playbackState,
                            isCurrentEpisodeDownloaded = isCurrentEpisodeDownloaded,
                            isCurrentRadioFavorite = isCurrentRadioFavorite,
                            notesCount = bookmarks.size,
                            onOpenInfo = { activeSheet = PlayerToolSheet.INFO },
                            onOpenStudy = { activeSheet = PlayerToolSheet.STUDY },
                            onExportStudyBundle = {
                                activeSheet = null
                                onExportStudyBundle()
                            },
                            onExportCurrentPodcast = {
                                activeSheet = null
                                onExportCurrentPodcast()
                            },
                            onToggleDownload = {
                                activeSheet = null
                                onToggleDownload()
                            },
                            onOpenPodcastSubscription = { feedUrl ->
                                activeSheet = null
                                onOpenPodcastSubscription(feedUrl)
                            },
                            onToggleRadioFavorite = {
                                activeSheet = null
                                onToggleRadioFavorite()
                            },
                            onRetry = {
                                activeSheet = null
                                onRetry()
                            }
                        )
                    }
                    PlayerToolSheet.AUDIO_FX -> {
                        PlayerAudioFxSheetContent(
                            playbackState = playbackState,
                            isRadio = isRadio,
                            onSetSpeed = onSetSpeed,
                            onSetSkipSilence = onSetSkipSilence,
                            onSetVoiceBoost = onSetVoiceBoost
                        )
                    }
                    PlayerToolSheet.SLEEP -> {
                        PlayerSleepSheetContent(
                            sleepState = sleepState,
                            prefs = prefs,
                            mediaFormat = item.format,
                            onStartSleepMinutes = onStartSleepMinutes,
                            onStartSleepEndOfItem = onStartSleepEndOfItem,
                            onExtendSleep = onExtendSleep,
                            onCancelSleep = onCancelSleep
                        )
                    }
                }
            }
        }
    }

    if (showBookmarkDialog && item != null) {
        val existingBm = editingBookmark
        var timestampText by remember(showBookmarkDialog, existingBm?.id, capturedNotePositionMs) {
            mutableStateOf(formatDurationMs(existingBm?.positionMs ?: capturedNotePositionMs))
        }
        var bmTitle by remember(showBookmarkDialog, existingBm?.id, capturedNotePositionMs) {
            mutableStateOf(existingBm?.label.orEmpty())
        }
        var bmNoteValue by remember(showBookmarkDialog, existingBm?.id, capturedNotePositionMs) {
            val initial = existingBm?.note.orEmpty()
            mutableStateOf(TextFieldValue(text = initial, selection = TextRange(initial.length)))
        }
        val quickStudyTags = remember {
            listOf("Idea", "Definición", "Clave", "Duda", "Repasar", "Cita")
        }
        InkDialog(
            title = if (existingBm != null) "Editar nota de estudio" else "Nueva nota de estudio",
            onDismissRequest = { closeNoteDialog(false) },
            dismissText = "Cancelar",
            confirmText = if (existingBm != null) "Actualizar" else "Guardar",
            onConfirm = {
                val baseMs = existingBm?.positionMs ?: capturedNotePositionMs
                val targetMs = parseTimestampToMs(timestampText) ?: baseMs
                val finalTitle = bmTitle.trim().ifBlank { "Apunte ${formatDurationMs(targetMs)}" }
                val finalNote = bmNoteValue.text.trim()
                if (existingBm != null) {
                    onUpdateStudyNote(
                        existingBm.copy(
                            positionMs = targetMs,
                            label = finalTitle,
                            note = finalNote
                        )
                    )
                    closeNoteDialog(false)
                } else {
                    onAddStudyNote(targetMs, finalTitle, finalNote)
                    closeNoteDialog(true)
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Se sincroniza en tiempo real y genera automáticamente su archivo transcript (.vtt). Usa #, @ o / con tu carpeta .doctext.",
                    style = InkTheme.typography.caption,
                    color = colors.inkMuted
                )
                if (existingBm == null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    InkCompactTag(
                        label = if (autoPauseWhileWriting) "Pausa al escribir: Sí" else "Pausa al escribir: No",
                        selected = autoPauseWhileWriting,
                        onClick = { autoPauseWhileWriting = !autoPauseWhileWriting },
                        modifier = Modifier.testTag("study_note_autopause_toggle")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "MINUTO Y SEGUNDO (MM:SS)",
                    style = InkTheme.typography.badge,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InkCompactTag(
                        label = "-5s",
                        selected = false,
                        onClick = {
                            val cur = parseTimestampToMs(timestampText) ?: capturedNotePositionMs
                            timestampText = formatDurationMs((cur - 5_000L).coerceAtLeast(0L))
                        },
                        modifier = Modifier.testTag("study_note_minus_5s")
                    )
                    InkSearchBar(
                        query = timestampText,
                        onQueryChange = { timestampText = it },
                        placeholder = "MM:SS",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("study_note_timestamp_input")
                    )
                    InkCompactTag(
                        label = "+5s",
                        selected = false,
                        onClick = {
                            val cur = parseTimestampToMs(timestampText) ?: capturedNotePositionMs
                            val maxDur = playbackState.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                            timestampText = formatDurationMs((cur + 5_000L).coerceAtMost(maxDur))
                        },
                        modifier = Modifier.testTag("study_note_plus_5s")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                // Quick 1-tap study tags
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickStudyTags) { tag ->
                        val prefix = "[$tag]"
                        val active = bmTitle.startsWith(prefix, ignoreCase = true)
                        InkCompactTag(
                            label = tag,
                            selected = active,
                            onClick = {
                                bmTitle = if (active) {
                                    bmTitle.removePrefix(prefix).trimStart()
                                } else {
                                    val stripped = bmTitle.replace(Regex("^\\[[^\\]]+]\\s*"), "")
                                    if (stripped.isBlank()) "$prefix " else "$prefix $stripped"
                                }
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                InkSearchBar(
                    query = bmTitle,
                    onQueryChange = { bmTitle = it },
                    placeholder = "Título o concepto clave",
                    modifier = Modifier.testTag("study_note_title_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                DoctextNoteEditor(
                    value = bmNoteValue,
                    onValueChange = { bmNoteValue = it },
                    catalog = doctextCatalog,
                    placeholder = "Escribe tu nota (# etiqueta, @ persona, / snippet)...",
                    inputTestTag = "study_note_body_input"
                )
            }
        }
    }
}

@Composable
private fun PlayerTransportIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 30.dp,
    touchSize: Dp = 48.dp
) {
    val colors = InkTheme.colors
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = touchSize, minHeight = touchSize)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.ink,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun PlayerBottomIconDock(
    speed: Float,
    isRadio: Boolean,
    hasAudioFxActive: Boolean,
    sleepActive: Boolean,
    sleepLabel: String?,
    studyNotesCount: Int,
    hasChapters: Boolean,
    hasQueueItems: Boolean,
    onOpenSheet: (PlayerToolSheet) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val dockShape = InkTheme.shapes.container(roundedRadius = 24.dp, pillRadius = 32.dp)

    Column(
        modifier = modifier
            .clip(dockShape)
            .background(colors.paper, dockShape)
            .border(spacing.strokeStrong, colors.borderStrong, dockShape)
            .padding(top = 8.dp, bottom = 6.dp, start = 6.dp, end = 6.dp)
            .testTag("player_bottom_dock"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(3.dp)
                .background(colors.inkMuted, CircleShape)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Queue
            LabeledDockButton(
                label = "Cola",
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Cola de reproducción",
                highlighted = hasQueueItems,
                onClick = { onOpenSheet(PlayerToolSheet.QUEUE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dock_queue_btn")
            )

            if (isRadio) {
                // 2 (Radio). Station Info
                LabeledDockButton(
                    label = "Info",
                    icon = Icons.Outlined.Info,
                    contentDescription = "Información de la emisora",
                    highlighted = false,
                    onClick = { onOpenSheet(PlayerToolSheet.INFO) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dock_info_btn")
                )
                // 3 (Radio). Voice FX
                LabeledDockButton(
                    label = "Voz",
                    icon = Icons.Rounded.GraphicEq,
                    contentDescription = "Mejora y refuerzo de voz",
                    inverted = hasAudioFxActive,
                    onClick = { onOpenSheet(PlayerToolSheet.AUDIO_FX) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dock_speed_btn")
                )
            } else {
                // 2 (Podcast / Audiobook). Study (Notes & Transcript)
                LabeledDockButton(
                    label = "Estudio",
                    icon = Icons.Rounded.EditNote,
                    contentDescription = if (studyNotesCount > 0) "Estudio y transcripción ($studyNotesCount notas)" else "Estudio y transcripción",
                    badgeText = if (studyNotesCount > 0) "$studyNotesCount" else null,
                    highlighted = studyNotesCount > 0,
                    onClick = { onOpenSheet(PlayerToolSheet.STUDY) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dock_notes_btn")
                )
                // 3 (Podcast / Audiobook). Chapters
                LabeledDockButton(
                    label = "Capítulos",
                    icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
                    contentDescription = "Índice de capítulos",
                    highlighted = hasChapters,
                    onClick = { onOpenSheet(PlayerToolSheet.CHAPTERS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dock_chapters_btn")
                )
                // 4 (Podcast / Audiobook). Speed & Voice FX
                val speedText = formatSpeedLabel(speed)
                val pillShape = InkTheme.shapes.badge(roundedRadius = 10.dp)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
                        .clip(InkTheme.shapes.control(roundedRadius = 12.dp, pillRadius = 18.dp))
                        .clickable { onOpenSheet(PlayerToolSheet.AUDIO_FX) }
                        .padding(vertical = 4.dp)
                        .testTag("dock_speed_btn"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .height(28.dp)
                            .then(
                                if (hasAudioFxActive) {
                                    Modifier
                                        .background(colors.ink, pillShape)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                } else {
                                    Modifier.padding(horizontal = 4.dp)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = speedText,
                            style = InkTheme.typography.button.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = if (hasAudioFxActive) colors.paper else colors.ink,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Ritmo",
                        style = InkTheme.typography.badge.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.sp
                        ),
                        color = if (hasAudioFxActive) colors.ink else colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Last. Sleep Timer
            LabeledDockButton(
                label = if (sleepActive && !sleepLabel.isNullOrBlank()) sleepLabel else "Dormir",
                icon = Icons.Rounded.Bedtime,
                contentDescription = if (sleepActive) "Temporizador activo ($sleepLabel)" else "Temporizador de apagado",
                inverted = sleepActive,
                onClick = { onOpenSheet(PlayerToolSheet.SLEEP) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dock_sleep_btn")
            )
        }
    }
}

@Composable
private fun LabeledDockButton(
    label: String,
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    inverted: Boolean = false,
    badgeText: String? = null
) {
    val colors = InkTheme.colors
    val itemShape = InkTheme.shapes.control(roundedRadius = 12.dp, pillRadius = 18.dp)
    val pillShape = InkTheme.shapes.badge(roundedRadius = 10.dp)
    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 56.dp)
            .clip(itemShape)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            modifier = Modifier
                .height(28.dp)
                .then(
                    when {
                        inverted -> Modifier
                            .background(colors.ink, pillShape)
                            .padding(horizontal = 8.dp)
                        highlighted && badgeText == null -> Modifier
                            .border(1.2.dp, colors.borderStrong, pillShape)
                            .padding(horizontal = 7.dp)
                        else -> Modifier.padding(horizontal = 4.dp)
                    }
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (inverted) colors.paper else colors.ink,
                modifier = Modifier.size(23.dp)
            )
            if (!badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .background(colors.ink, CircleShape)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeText,
                        style = InkTheme.typography.badge.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = colors.paper,
                        maxLines = 1
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = InkTheme.typography.badge.copy(
                fontSize = 11.sp,
                fontWeight = if (inverted || highlighted) FontWeight.Bold else FontWeight.SemiBold,
                letterSpacing = 0.sp
            ),
            color = if (inverted || highlighted) colors.ink else colors.inkSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
