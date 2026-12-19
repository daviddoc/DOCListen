package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BookmarkEntity
import com.example.data.local.QueueItemEntity
import com.example.data.model.ChapterItem
import com.example.data.model.MediaFormat
import com.example.data.model.SleepTimerMode
import com.example.data.model.UserPreferences
import com.example.designsystem.InkBadge
import com.example.designsystem.InkBottomSheetFrame
import com.example.designsystem.InkCard
import com.example.designsystem.InkDashedDivider
import com.example.designsystem.InkDialog
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkTheme
import com.example.player.PlaybackUiState
import com.example.player.SleepTimerState
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.formatDurationMs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    sleepState: SleepTimerState,
    prefs: UserPreferences,
    bookmarks: List<BookmarkEntity>,
    queueItems: List<QueueItemEntity>,
    isCurrentEpisodeDownloaded: Boolean,
    isCurrentRadioFavorite: Boolean,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onRetry: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleDownload: () -> Unit,
    onToggleRadioFavorite: () -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetSkipSilence: (Boolean) -> Unit,
    onSetVoiceBoost: (Boolean) -> Unit,
    onStartSleepMinutes: (Int) -> Unit,
    onStartSleepEndOfItem: () -> Unit,
    onExtendSleep: () -> Unit,
    onCancelSleep: () -> Unit,
    onSelectChapter: (ChapterItem) -> Unit,
    onAddBookmark: (label: String, note: String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onPlayQueueItem: (QueueItemEntity) -> Unit
) {
    var activeSheet by remember { mutableStateOf<PlayerToolSheet?>(null) }
    var showBookmarkDialog by remember { mutableStateOf(false) }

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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            // Minimal, calm, intuitive top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenHorizontal - 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InkIconButton(
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimizar reproductor",
                    bordered = false,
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

                if (item != null && item.format != MediaFormat.RADIO) {
                    InkIconButton(
                        icon = Icons.Rounded.BookmarkAdd,
                        contentDescription = "Guardar marcador rápido",
                        bordered = false,
                        onClick = { showBookmarkDialog = true },
                        modifier = Modifier.testTag("player_add_bookmark_btn")
                    )
                } else if (item != null) {
                    InkIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Reconectar emisora",
                        bordered = false,
                        onClick = onRetry,
                        modifier = Modifier.testTag("player_reconnect_btn")
                    )
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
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
                        maxHeight < 460.dp -> 156.dp
                        maxHeight < 560.dp -> 208.dp
                        else -> 252.dp
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = spacing.screenHorizontal),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = if (compactHeight) Arrangement.spacedBy(12.dp) else Arrangement.SpaceEvenly
                    ) {
                        // 1. Editorial Artwork Frame
                        InkMediaArtwork(
                            url = item.artworkUrl,
                            fallbackIcon = fallbackIcon,
                            size = artworkSize
                        )

                        // 2. Title + Subtitle + Inline Quick Actions (mirroring modern audio players)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = InkTheme.typography.title.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    ),
                                    color = colors.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = playbackState.liveIcyTitle
                                        ?: playbackState.activeChapter?.title
                                        ?: item.subtitle,
                                    style = InkTheme.typography.subtitle,
                                    color = colors.inkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            when (item.format) {
                                MediaFormat.PODCAST -> {
                                    InkIconButton(
                                        icon = if (isCurrentEpisodeDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                                        contentDescription = if (isCurrentEpisodeDownloaded) "Descargado offline (toca para borrar)" else "Descargar episodio offline",
                                        inverted = isCurrentEpisodeDownloaded,
                                        bordered = true,
                                        onClick = onToggleDownload,
                                        modifier = Modifier.testTag("player_download_btn")
                                    )
                                }
                                MediaFormat.RADIO -> {
                                    InkIconButton(
                                        icon = if (isCurrentRadioFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = if (isCurrentRadioFavorite) "Quitar de favoritos" else "Guardar emisora en favoritos",
                                        inverted = isCurrentRadioFavorite,
                                        bordered = true,
                                        onClick = onToggleRadioFavorite,
                                        modifier = Modifier.testTag("player_radio_fav_btn")
                                    )
                                }
                                MediaFormat.AUDIOBOOK -> Unit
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

                        // 3. Progress Scrubber or Live Indicator
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (!isRadio) {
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = formatDurationMs(playbackState.positionMs),
                                        style = InkTheme.typography.caption,
                                        color = colors.inkSecondary
                                    )
                                    val rem = ((maxDur - sliderPos) / playbackState.speed)
                                        .toLong()
                                        .coerceAtLeast(0L)
                                    Text(
                                        text = "-${formatDurationMs(rem)}",
                                        style = InkTheme.typography.caption,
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

                        // 4. Primary Icon Transport Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isRadio) {
                                PlayerTransportIcon(
                                    icon = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Capítulo anterior o inicio",
                                    onClick = onPrevious,
                                    modifier = Modifier.testTag("player_prev_btn")
                                )
                                PlayerTransportIcon(
                                    icon = if (prefs.rewindSeconds >= 25) Icons.Rounded.Replay30 else Icons.Rounded.Replay10,
                                    contentDescription = "Retroceder ${prefs.rewindSeconds} segundos",
                                    iconSize = 30.dp,
                                    onClick = onRewind,
                                    modifier = Modifier.testTag("player_rewind_btn")
                                )
                            }

                            // Central high-contrast Play/Pause circle
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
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
                                        modifier = Modifier.size(28.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (playbackState.isPlaying) "Pausar" else "Reproducir",
                                        tint = colors.paper,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            if (!isRadio) {
                                PlayerTransportIcon(
                                    icon = if (prefs.forwardSeconds <= 15) Icons.Rounded.Forward10 else Icons.Rounded.Forward30,
                                    contentDescription = "Avanzar ${prefs.forwardSeconds} segundos",
                                    iconSize = 30.dp,
                                    onClick = onForward,
                                    modifier = Modifier.testTag("player_forward_btn")
                                )
                                PlayerTransportIcon(
                                    icon = Icons.Rounded.SkipNext,
                                    contentDescription = "Siguiente capítulo o cola",
                                    onClick = onNext,
                                    modifier = Modifier.testTag("player_next_btn")
                                )
                            }
                        }

                        // 5. Device Volume Control Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerTransportIcon(
                                icon = Icons.AutoMirrored.Rounded.VolumeDown,
                                contentDescription = "Bajar volumen",
                                iconSize = 22.dp,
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
                                iconSize = 22.dp,
                                onClick = {
                                    val next = (volumeLevel.roundToInt() + 1).coerceAtMost(maxVolume)
                                    volumeLevel = next.toFloat()
                                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                }
                            )
                        }
                    }
                }

                // 6. Floating Bottom Tool Icon Dock (monochrome Ink Design System pill)
                PlayerBottomIconDock(
                    speed = playbackState.speed,
                    isRadio = isRadio,
                    hasAudioFxActive = (!isRadio && (kotlin.math.abs(playbackState.speed - 1.0f) > 0.02f || playbackState.skipSilence)) || playbackState.voiceBoost,
                    sleepActive = sleepState.isActive,
                    sleepLabel = when (sleepState.mode) {
                        SleepTimerMode.MINUTES -> "${(sleepState.remainingSeconds + 59) / 60}m"
                        SleepTimerMode.END_OF_ITEM -> "FIN"
                        SleepTimerMode.OFF -> null
                    },
                    hasBookmarksOrChapters = bookmarks.isNotEmpty() || playbackState.chapters.isNotEmpty(),
                    hasQueueItems = queueItems.isNotEmpty(),
                    onOpenSheet = { activeSheet = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
                )
            }
        }
    }

    // Modal Bottom Sheet for the 5 bottom dock tools
    val openSheet = activeSheet
    if (openSheet != null && item != null) {
        val isRadio = item.format == MediaFormat.RADIO
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            scrimColor = colors.ink.copy(alpha = 0.35f),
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
                    PlayerToolSheet.NOTES -> {
                        PlayerNotesSheetContent(
                            playbackState = playbackState,
                            isRadio = isRadio,
                            showNotesHtml = item.showNotesHtml,
                            onSeekTo = {
                                onSeekTo(it)
                                activeSheet = null
                            }
                        )
                    }
                    PlayerToolSheet.CHAPTERS -> {
                        PlayerChaptersAndBookmarksSheetContent(
                            playbackState = playbackState,
                            isRadio = isRadio,
                            bookmarks = bookmarks,
                            onSelectChapter = {
                                onSelectChapter(it)
                                activeSheet = null
                            },
                            onSeekTo = {
                                onSeekTo(it)
                                activeSheet = null
                            },
                            onOpenAddBookmark = {
                                activeSheet = null
                                showBookmarkDialog = true
                            },
                            onDeleteBookmark = onDeleteBookmark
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
                            isRadio = isRadio,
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
        var bmTitle by remember { mutableStateOf("Momento ${formatDurationMs(playbackState.positionMs)}") }
        var bmNote by remember { mutableStateOf("") }
        InkDialog(
            title = "Nuevo marcador",
            onDismissRequest = { showBookmarkDialog = false },
            dismissText = "Cancelar",
            confirmText = "Guardar",
            onConfirm = {
                onAddBookmark(bmTitle, bmNote)
                showBookmarkDialog = false
            }
        ) {
            InkSearchBar(
                query = bmTitle,
                onQueryChange = { bmTitle = it },
                placeholder = "Título del marcador"
            )
            Spacer(modifier = Modifier.height(8.dp))
            InkSearchBar(
                query = bmNote,
                onQueryChange = { bmNote = it },
                placeholder = "Nota personal o cita (opcional)"
            )
        }
    }
}

@Composable
private fun PlayerTransportIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 26.dp
) {
    val colors = InkTheme.colors
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
    hasBookmarksOrChapters: Boolean,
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
            .padding(top = 8.dp, bottom = 6.dp, start = 8.dp, end = 8.dp)
            .testTag("player_bottom_dock"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Subtle editorial handle indicator
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(3.dp)
                .background(colors.inkMuted, CircleShape)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Queue
            DockIconButton(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Cola de reproducción",
                highlighted = hasQueueItems,
                onClick = { onOpenSheet(PlayerToolSheet.QUEUE) },
                modifier = Modifier.testTag("dock_queue_btn")
            )
            // 2. Notes & Transcript
            DockIconButton(
                icon = Icons.Outlined.Info,
                contentDescription = "Notas y transcripción",
                highlighted = false,
                onClick = { onOpenSheet(PlayerToolSheet.NOTES) },
                modifier = Modifier.testTag("dock_notes_btn")
            )
            // 3. Chapters & Bookmarks
            DockIconButton(
                icon = if (hasBookmarksOrChapters) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = "Capítulos y marcadores",
                highlighted = false,
                onClick = { onOpenSheet(PlayerToolSheet.CHAPTERS) },
                modifier = Modifier.testTag("dock_chapters_btn")
            )
            // 4. Speed & Voice FX
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable { onOpenSheet(PlayerToolSheet.AUDIO_FX) }
                    .testTag("dock_speed_btn"),
                contentAlignment = Alignment.Center
            ) {
                val pillShape = InkTheme.shapes.badge(roundedRadius = 12.dp)
                Box(
                    modifier = Modifier
                        .then(
                            if (hasAudioFxActive) {
                                Modifier
                                    .background(colors.ink, pillShape)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            } else {
                                Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isRadio) "VOZ" else formatSpeedLabel(speed),
                        style = InkTheme.typography.button.copy(fontWeight = FontWeight.Bold),
                        color = if (hasAudioFxActive) colors.paper else colors.ink,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
            // 5. Sleep Timer
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(CircleShape)
                    .clickable { onOpenSheet(PlayerToolSheet.SLEEP) }
                    .testTag("dock_sleep_btn"),
                contentAlignment = Alignment.Center
            ) {
                if (sleepActive && !sleepLabel.isNullOrBlank()) {
                    val pillShape = InkTheme.shapes.badge(roundedRadius = 12.dp)
                    Row(
                        modifier = Modifier
                            .background(colors.ink, pillShape)
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Temporizador activo",
                            tint = colors.paper,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = sleepLabel,
                            style = InkTheme.typography.badge,
                            color = colors.paper,
                            maxLines = 1
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = "Temporizador de apagado",
                        tint = colors.ink,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DockIconButton(
    icon: ImageVector,
    contentDescription: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .then(
                    if (highlighted) Modifier.border(1.5.dp, colors.borderStrong, CircleShape)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.ink,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
