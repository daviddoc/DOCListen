package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.model.TranscriptCue
import com.example.data.model.UserPreferences
import com.example.data.remote.RssAndOpmlParser
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkCompactTag
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkHairlineDivider
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkListRow
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkPrimaryButton
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkSwitchRow
import com.example.designsystem.InkTheme
import com.example.player.PlaybackUiState
import com.example.player.SleepTimerState
import com.example.ui.components.formatDurationMs
import kotlinx.coroutines.launch
import java.util.Locale

internal enum class PlayerToolSheet(val title: String) {
    QUEUE("Cola de reproducción"),
    STUDY("Estudio y transcripción"),
    CHAPTERS("Capítulos"),
    INFO("Información"),
    MORE("Opciones"),
    AUDIO_FX("Velocidad y voz"),
    SLEEP("Temporizador de apagado")
}

private sealed interface StudyTimelineEntry {
    val sortMs: Long
    val key: String

    data class Note(val bookmark: BookmarkEntity) : StudyTimelineEntry {
        override val sortMs: Long get() = bookmark.positionMs
        override val key: String get() = "note_${bookmark.id}"
    }

    data class Cue(val index: Int, val cue: TranscriptCue) : StudyTimelineEntry {
        override val sortMs: Long get() = cue.startMs
        override val key: String get() = "cue_${index}_${cue.startMs}_${cue.text.hashCode()}"
    }
}

internal fun parseTimestampToMs(raw: String): Long? {
    val clean = raw.trim()
    if (clean.isEmpty()) return null
    val parts = clean.split(":").map { it.trim() }
    if (parts.any { it.isEmpty() || it.any { ch -> !ch.isDigit() } }) return null
    return when (parts.size) {
        1 -> {
            val seconds = parts[0].toLongOrNull() ?: return null
            seconds * 1000L
        }
        2 -> {
            val minutes = parts[0].toLongOrNull() ?: return null
            val seconds = parts[1].toLongOrNull() ?: return null
            if (seconds >= 60L) return null
            (minutes * 60L + seconds) * 1000L
        }
        3 -> {
            val hours = parts[0].toLongOrNull() ?: return null
            val minutes = parts[1].toLongOrNull() ?: return null
            val seconds = parts[2].toLongOrNull() ?: return null
            if (minutes >= 60L || seconds >= 60L) return null
            (hours * 3600L + minutes * 60L + seconds) * 1000L
        }
        else -> null
    }
}

@Composable
internal fun PlayerQueueSheetContent(
    queueItems: List<QueueItemEntity>,
    onPlayQueueItem: (QueueItemEntity) -> Unit
) {
    if (queueItems.isEmpty()) {
        InkEmptyState(
            title = "La cola está vacía",
            subtitle = "Añade episodios desde Podcasts para encadenar tu sesión de escucha.",
            icon = Icons.AutoMirrored.Rounded.QueueMusic
        )
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 380.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(queueItems, key = { "pq_${it.mediaId}" }) { q ->
                InkListRow(
                    title = q.title,
                    subtitle = "${q.subtitle} • ${formatDurationMs(q.durationMs)}",
                    horizontalPadding = 0.dp,
                    onClick = { onPlayQueueItem(q) }
                )
            }
        }
    }
}

@Composable
internal fun PlayerStudySheetContent(
    playbackState: PlaybackUiState,
    bookmarks: List<BookmarkEntity>,
    onTogglePlayPause: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    onSelectChapter: (ChapterItem) -> Unit,
    onOpenAddStudyNote: () -> Unit,
    onEditBookmark: (BookmarkEntity) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onExportStudyNotesMd: () -> Unit,
    onExportStudyBundle: () -> Unit
) {
    val colors = InkTheme.colors
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var transcriptFilter by remember { mutableStateOf("") }
    var autoFollow by remember { mutableStateOf(true) }
    var showTimeJump by remember { mutableStateOf(false) }
    var timeJumpQuery by remember { mutableStateOf("") }
    var timeJumpError by remember { mutableStateOf<String?>(null) }
    // 0 = Todo (notas + transcripción), 1 = Mis notas, 2 = Transcripción
    var viewFilter by remember { mutableIntStateOf(0) }

    val sortedBookmarks = remember(bookmarks) { bookmarks.sortedBy { it.positionMs } }
    val hasTimedCues = remember(playbackState.transcriptCues) {
        playbackState.transcriptCues.any { it.startMs > 0L || it.endMs > 0L }
    }
    val canAutoFollow = hasTimedCues || sortedBookmarks.isNotEmpty()

    // Active study note: binary search for latest note with positionMs <= current position (+0.5s tolerance)
    val activeNoteId = remember(sortedBookmarks, playbackState.positionMs) {
        if (sortedBookmarks.isEmpty()) {
            null
        } else {
            val targetMs = playbackState.positionMs + 500L
            var lo = 0
            var hi = sortedBookmarks.lastIndex
            var best = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (sortedBookmarks[mid].positionMs <= targetMs) {
                    best = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            if (best >= 0) sortedBookmarks[best].id else null
        }
    }

    val timelineEntries = remember(playbackState.transcriptCues, sortedBookmarks, transcriptFilter, viewFilter, hasTimedCues) {
        val query = transcriptFilter.trim()
        val noteItems = if (viewFilter == 0 || viewFilter == 1) {
            sortedBookmarks
                .filter { bm ->
                    query.isBlank() ||
                        bm.label.contains(query, ignoreCase = true) ||
                        bm.note.contains(query, ignoreCase = true)
                }
                .map { StudyTimelineEntry.Note(it) }
        } else {
            emptyList()
        }
        val cueItems = if (viewFilter == 0 || viewFilter == 2) {
            playbackState.transcriptCues
                .mapIndexedNotNull { idx, cue ->
                    if (query.isBlank() ||
                        cue.text.contains(query, ignoreCase = true) ||
                        (cue.speaker?.contains(query, ignoreCase = true) == true)
                    ) {
                        StudyTimelineEntry.Cue(idx, cue)
                    } else {
                        null
                    }
                }
        } else {
            emptyList()
        }
        when (viewFilter) {
            1 -> noteItems.sortedBy { it.sortMs }
            2 -> cueItems
            else -> {
                if (hasTimedCues || cueItems.isEmpty()) {
                    (noteItems + cueItems).sortedBy { it.sortMs }
                } else {
                    noteItems.sortedBy { it.sortMs } + cueItems
                }
            }
        }
    }

    val activeTimelineIndex = remember(timelineEntries, playbackState.positionMs, hasTimedCues, activeNoteId, viewFilter) {
        if (timelineEntries.isEmpty()) {
            -1
        } else if (viewFilter == 1 || !hasTimedCues) {
            if (activeNoteId == null) -1
            else timelineEntries.indexOfFirst { it is StudyTimelineEntry.Note && it.bookmark.id == activeNoteId }
        } else {
            val pos = playbackState.positionMs
            // Binary search for the last entry with sortMs <= pos
            var lo = 0
            var hi = timelineEntries.lastIndex
            var upperIdx = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (timelineEntries[mid].sortMs <= pos) {
                    upperIdx = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            if (upperIdx < 0) {
                -1
            } else {
                // Scan a tiny local window backward (usually 1-4 items) for a note within 4s or matching cue span
                var nearNoteIdx = -1
                var cueIdx = -1
                var i = upperIdx
                while (i >= 0 && pos - timelineEntries[i].sortMs <= 120_000L) {
                    val entry = timelineEntries[i]
                    if (entry is StudyTimelineEntry.Note &&
                        pos in entry.bookmark.positionMs..(entry.bookmark.positionMs + 4000L)
                    ) {
                        nearNoteIdx = i
                        break
                    }
                    if (cueIdx < 0 && entry is StudyTimelineEntry.Cue &&
                        entry.cue.endMs > entry.cue.startMs &&
                        pos in entry.cue.startMs..entry.cue.endMs
                    ) {
                        cueIdx = i
                    }
                    i--
                }
                if (nearNoteIdx >= 0) nearNoteIdx else cueIdx
            }
        }
    }

    val timelineHeaderOffset = remember(playbackState.transcriptCues.size, sortedBookmarks.size) {
        if (playbackState.transcriptCues.isNotEmpty() || sortedBookmarks.isNotEmpty()) 1 else 0
    }

    LaunchedEffect(activeTimelineIndex, autoFollow, transcriptFilter, viewFilter) {
        if (autoFollow && transcriptFilter.isBlank() && activeTimelineIndex >= 0) {
            runCatching {
                listState.animateScrollToItem((timelineHeaderOffset + activeTimelineIndex).coerceAtLeast(0))
            }
        }
    }

    fun jumpToAdjacentNote(forward: Boolean) {
        if (sortedBookmarks.isEmpty()) return
        val pos = playbackState.positionMs
        val target = if (forward) {
            sortedBookmarks.firstOrNull { it.positionMs > pos + 1000L } ?: sortedBookmarks.first()
        } else {
            sortedBookmarks.lastOrNull { it.positionMs < pos - 2000L } ?: sortedBookmarks.last()
        }
        onSeekTo(target.positionMs)
        val entryIdx = timelineEntries.indexOfFirst { it is StudyTimelineEntry.Note && it.bookmark.id == target.id }
        if (entryIdx >= 0) {
            scope.launch {
                runCatching { listState.animateScrollToItem(timelineHeaderOffset + entryIdx) }
            }
        }
    }

    fun executeTimeJump() {
        val ms = parseTimestampToMs(timeJumpQuery)
        if (ms == null) {
            timeJumpError = "Usa formato MM:SS o HH:MM:SS (ej. 12:30)"
            return
        }
        val clamped = if (playbackState.durationMs > 0L) ms.coerceIn(0L, playbackState.durationMs) else ms
        timeJumpError = null
        onSeekTo(clamped)
        val nearestIdx = timelineEntries.indexOfFirst { it.sortMs >= clamped }
            .takeIf { it >= 0 }
            ?: (timelineEntries.lastIndex.takeIf { it >= 0 })
        if (nearestIdx != null) {
            scope.launch {
                runCatching { listState.animateScrollToItem(timelineHeaderOffset + nearestIdx) }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Compact Built-In Study Playback Strip (control audio + create note with ZERO friction)
        val barShape = InkTheme.shapes.control(roundedRadius = 12.dp, pillRadius = 24.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(barShape)
                .background(colors.ink.copy(alpha = 0.06f), barShape)
                .border(InkTheme.spacing.strokeDefault, colors.hairline, barShape)
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InkIconButton(
                    icon = Icons.Rounded.Replay10,
                    contentDescription = "Retroceder",
                    bordered = false,
                    onClick = onRewind,
                    modifier = Modifier.testTag("study_rewind_btn")
                )
                InkIconButton(
                    icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playbackState.isPlaying) "Pausar audio" else "Reanudar audio",
                    inverted = true,
                    bordered = true,
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("study_play_pause_btn")
                )
                InkIconButton(
                    icon = Icons.Rounded.Forward10,
                    contentDescription = "Avanzar",
                    bordered = false,
                    onClick = onForward,
                    modifier = Modifier.testTag("study_forward_btn")
                )
                Text(
                    text = formatDurationMs(playbackState.positionMs),
                    style = InkTheme.typography.caption.copy(fontWeight = FontWeight.Bold),
                    color = colors.ink,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 2.dp)
                )
            }

            InkPrimaryButton(
                text = "+ Nota",
                icon = Icons.Rounded.EditNote,
                onClick = onOpenAddStudyNote,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("transcript_add_study_note_btn")
            )
        }

        // 2. Sticky Navigation Bar: Top, MM:SS Jump, Prev/Next Track, Prev/Next Note
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                InkIconButton(
                    icon = Icons.Rounded.VerticalAlignTop,
                    contentDescription = "Volver arriba",
                    bordered = true,
                    onClick = {
                        autoFollow = false
                        scope.launch { listState.animateScrollToItem(0) }
                    },
                    modifier = Modifier.testTag("transcript_scroll_top_btn")
                )
                InkIconButton(
                    icon = Icons.Rounded.Schedule,
                    contentDescription = "Ir a minuto y segundo concreto",
                    bordered = showTimeJump,
                    inverted = showTimeJump,
                    onClick = {
                        showTimeJump = !showTimeJump
                        timeJumpError = null
                    },
                    modifier = Modifier.testTag("transcript_time_jump_toggle")
                )
                InkIconButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Episodio o capítulo anterior",
                    bordered = false,
                    onClick = onPreviousTrack,
                    modifier = Modifier.testTag("transcript_prev_btn")
                )
                InkIconButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Episodio o capítulo siguiente",
                    bordered = false,
                    onClick = onNextTrack,
                    modifier = Modifier.testTag("transcript_next_btn")
                )
            }

            if (sortedBookmarks.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    InkIconButton(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Nota anterior",
                        bordered = false,
                        onClick = { jumpToAdjacentNote(forward = false) },
                        modifier = Modifier.testTag("study_prev_note_btn")
                    )
                    Text(
                        text = "Notas",
                        style = InkTheme.typography.badge.copy(fontWeight = FontWeight.Bold),
                        color = colors.inkSecondary
                    )
                    InkIconButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Nota siguiente",
                        bordered = false,
                        onClick = { jumpToAdjacentNote(forward = true) },
                        modifier = Modifier.testTag("study_next_note_btn")
                    )
                }
            }
        }

        // Inline Jump to MM:SS / HH:MM:SS bar
        if (showTimeJump) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InkSearchBar(
                        query = timeJumpQuery,
                        onQueryChange = {
                            timeJumpQuery = it
                            timeJumpError = null
                        },
                        placeholder = "MM:SS o HH:MM:SS (ej. 14:35)",
                        onSearch = { executeTimeJump() },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("transcript_time_jump_input")
                    )
                    InkPrimaryButton(
                        text = "Ir",
                        onClick = { executeTimeJump() },
                        modifier = Modifier.testTag("transcript_time_jump_go_btn")
                    )
                }
                if (timeJumpError != null) {
                    Text(
                        text = timeJumpError.orEmpty(),
                        style = InkTheme.typography.caption,
                        color = colors.error
                    )
                }
            }
        }

        // Quick chapter pills right inside Study sheet when chapters exist
        if (playbackState.chapters.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(playbackState.chapters, key = { "tr_ch_${it.index}_${it.startMs}" }) { ch ->
                    val isCurrent = playbackState.activeChapter?.index == ch.index
                    InkCompactTag(
                        label = "${ch.index + 1}. ${ch.title.take(26)}",
                        selected = isCurrent,
                        onClick = { onSelectChapter(ch) },
                        modifier = Modifier.testTag("transcript_chapter_pill_${ch.index}")
                    )
                }
            }
        }

        // Pure Study filter strip (no mixed Info/Synopsis)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                InkCompactTag(
                    label = "Todo",
                    selected = viewFilter == 0,
                    onClick = { viewFilter = 0 },
                    modifier = Modifier.testTag("study_filter_all")
                )
            }
            item {
                InkCompactTag(
                    label = "Mis notas (${sortedBookmarks.size})",
                    selected = viewFilter == 1,
                    onClick = { viewFilter = 1 },
                    modifier = Modifier.testTag("study_filter_notes")
                )
            }
            item {
                InkCompactTag(
                    label = "Transcripción (${playbackState.transcriptCues.size})",
                    selected = viewFilter == 2,
                    onClick = { viewFilter = 2 },
                    modifier = Modifier.testTag("study_filter_transcript")
                )
            }
            if (canAutoFollow) {
                item {
                    InkCompactTag(
                        label = "Auto-seguir",
                        selected = autoFollow,
                        onClick = { autoFollow = !autoFollow },
                        modifier = Modifier.testTag("transcript_autofollow_chip")
                    )
                }
            }
        }

        InkHairlineDivider()

        // Scrollable Synchronized Study Timeline
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 310.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (playbackState.transcriptCues.isNotEmpty() || sortedBookmarks.isNotEmpty()) {
                item(key = "timeline_search") {
                    InkSearchBar(
                        query = transcriptFilter,
                        onQueryChange = { transcriptFilter = it },
                        placeholder = "Buscar en notas o transcripción...",
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }

            if (playbackState.isLoadingTranscript) {
                item(key = "loading_tr") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = colors.ink, strokeWidth = 2.dp)
                    }
                }
            } else if (timelineEntries.isEmpty()) {
                item(key = "empty_timeline") {
                    InkEmptyState(
                        title = when (viewFilter) {
                            1 -> "Sin notas de estudio todavía"
                            2 -> "Sin transcripción en el feed"
                            else -> "Sin transcripción ni notas aquí"
                        },
                        subtitle = "Pulsa «+ Nota» para crear tu primera nota sincronizada: se genera automáticamente su transcript .vtt y podrás editarla o exportarla en .md, .vtt o ZIP.",
                        icon = Icons.Rounded.EditNote
                    )
                }
            } else {
                itemsIndexed(timelineEntries, key = { _, entry -> entry.key }) { idx, entry ->
                    when (entry) {
                        is StudyTimelineEntry.Note -> {
                            val bm = entry.bookmark
                            val isActiveNote = bm.id == activeNoteId
                            val noteShape = InkTheme.shapes.control(roundedRadius = 10.dp, pillRadius = 16.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(noteShape)
                                    .background(
                                        if (isActiveNote) colors.ink.copy(alpha = 0.13f) else colors.ink.copy(alpha = 0.05f),
                                        noteShape
                                    )
                                    .border(
                                        width = if (isActiveNote) 2.dp else InkTheme.spacing.strokeDefault,
                                        color = if (isActiveNote) colors.ink else colors.border,
                                        shape = noteShape
                                    )
                                    .clickable { onSeekTo(bm.positionMs) }
                                    .padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp)
                                    .testTag("study_note_item_${bm.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InkBadge(
                                        text = if (isActiveNote) "● ${formatDurationMs(bm.positionMs)}" else formatDurationMs(bm.positionMs),
                                        inverted = isActiveNote
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = bm.label,
                                        style = InkTheme.typography.body.copy(
                                            fontWeight = if (isActiveNote) FontWeight.ExtraBold else FontWeight.Bold
                                        ),
                                        color = colors.ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    InkIconButton(
                                        icon = Icons.Rounded.Edit,
                                        contentDescription = "Editar nota",
                                        bordered = false,
                                        onClick = { onEditBookmark(bm) },
                                        modifier = Modifier.testTag("study_note_edit_${bm.id}")
                                    )
                                    InkIconButton(
                                        icon = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Borrar nota",
                                        bordered = false,
                                        onClick = { onDeleteBookmark(bm.id) }
                                    )
                                }
                                if (bm.note.isNotBlank()) {
                                    Text(
                                        text = bm.note,
                                        style = InkTheme.typography.body,
                                        color = colors.inkSecondary,
                                        modifier = Modifier.padding(top = 4.dp, end = 10.dp)
                                    )
                                }
                            }
                        }

                        is StudyTimelineEntry.Cue -> {
                            val cue = entry.cue
                            val isTimed = cue.startMs > 0L || cue.endMs > 0L
                            val isActiveCue = isTimed && idx == activeTimelineIndex
                            val subtitleText = buildString {
                                if (isTimed) append(formatDurationMs(cue.startMs))
                                if (!cue.speaker.isNullOrBlank()) {
                                    if (isNotEmpty()) append(" • ")
                                    append(cue.speaker)
                                }
                            }.ifBlank { null }
                            InkListRow(
                                title = cue.text,
                                subtitle = subtitleText,
                                accentBar = isActiveCue,
                                horizontalPadding = 4.dp,
                                onClick = if (isTimed) ({ onSeekTo(cue.startMs) }) else null
                            )
                        }
                    }
                }
            }
        }

        // Sticky Unified Export Bar (.md, .vtt, audio separado o ZIP)
        InkHairlineDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InkOutlinedButton(
                text = "Solo .md",
                icon = Icons.Rounded.Description,
                onClick = onExportStudyNotesMd,
                modifier = Modifier
                    .weight(0.9f)
                    .testTag("export_study_md_btn")
            )
            InkPrimaryButton(
                text = "Exportar / ZIP",
                icon = Icons.Rounded.IosShare,
                onClick = onExportStudyBundle,
                modifier = Modifier
                    .weight(1.1f)
                    .testTag("export_study_bundle_btn")
            )
        }
    }
}

@Composable
internal fun PlayerChaptersSheetContent(
    playbackState: PlaybackUiState,
    onSelectChapter: (ChapterItem) -> Unit
) {
    if (playbackState.chapters.isEmpty()) {
        InkEmptyState(
            title = "Sin capítulos disponibles",
            subtitle = "Este audio no incluye marcas de capítulos incrustadas ni índice de capítulos.",
            icon = Icons.AutoMirrored.Rounded.FormatListBulleted
        )
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            item {
                InkSectionHeader(
                    title = "Índice (${playbackState.chapters.size})",
                    horizontalPadding = 0.dp
                )
            }
            items(playbackState.chapters, key = { "ch_${it.index}_${it.startMs}" }) { ch ->
                val isCurrent = playbackState.activeChapter?.index == ch.index
                InkListRow(
                    title = "${ch.index + 1}. ${ch.title}",
                    subtitle = if (ch.startMs > 0) formatDurationMs(ch.startMs) else formatDurationMs(ch.durationMs),
                    accentBar = isCurrent,
                    horizontalPadding = 4.dp,
                    onClick = { onSelectChapter(ch) }
                )
            }
        }
    }
}

@Composable
internal fun PlayerInfoSheetContent(
    playbackState: PlaybackUiState,
    isCurrentEpisodeDownloaded: Boolean,
    notesCount: Int,
    onSeekTo: (Long) -> Unit,
    onOpenPodcastSubscription: (String) -> Unit
) {
    val colors = InkTheme.colors
    val item = playbackState.currentItem ?: return
    val isRadio = item.format == MediaFormat.RADIO
    val isPodcast = item.format == MediaFormat.PODCAST
    val cleanNotes = remember(item.showNotesHtml) { RssAndOpmlParser.stripHtml(item.showNotesHtml) }
    val timestamps = remember(cleanNotes) { RssAndOpmlParser.extractTimestampsFromNotes(cleanNotes) }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 440.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "info_header") {
            InkCard {
                Text(
                    text = item.title,
                    style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                    color = colors.ink
                )
                if (item.subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.subtitle,
                        style = InkTheme.typography.subtitle,
                        color = colors.inkSecondary
                    )
                }
                if (isRadio && !playbackState.liveIcyTitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Sonando ahora: ${playbackState.liveIcyTitle}",
                        style = InkTheme.typography.caption.copy(fontWeight = FontWeight.Bold),
                        color = colors.ink
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        InkBadge(
                            text = when (item.format) {
                                MediaFormat.RADIO -> "RADIO EN DIRECTO"
                                MediaFormat.PODCAST -> "PODCAST"
                                MediaFormat.AUDIOBOOK -> "AUDIOLIBRO"
                            },
                            inverted = true
                        )
                    }
                    if (!isRadio && playbackState.durationMs > 0L) {
                        item {
                            InkBadge(text = formatDurationMs(playbackState.durationMs), inverted = false)
                        }
                    }
                    if (isPodcast) {
                        item {
                            InkBadge(
                                text = if (isCurrentEpisodeDownloaded) "OFFLINE" else "STREAMING",
                                inverted = false
                            )
                        }
                    }
                    if (!isRadio && notesCount > 0) {
                        item {
                            InkBadge(
                                text = if (notesCount == 1) "1 NOTA" else "$notesCount NOTAS",
                                inverted = false
                            )
                        }
                    }
                }
                if (isPodcast && item.parentId.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    InkOutlinedButton(
                        text = "Ver ficha del podcast",
                        icon = Icons.Rounded.Podcasts,
                        onClick = { onOpenPodcastSubscription(item.parentId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("info_open_podcast_btn")
                    )
                }
            }
        }

        if (timestamps.isNotEmpty() && !isRadio) {
            item(key = "info_timestamps") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "MARCAS DE TIEMPO EN LA DESCRIPCIÓN",
                        style = InkTheme.typography.badge,
                        color = colors.inkSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(timestamps.size) { idx ->
                            val (label, ms) = timestamps[idx]
                            InkCompactTag(
                                label = "⏱ $label",
                                selected = false,
                                onClick = { onSeekTo(ms) }
                            )
                        }
                    }
                }
            }
        }

        item(key = "info_description") {
            if (cleanNotes.isNotBlank()) {
                InkCard {
                    Text(
                        text = "DESCRIPCIÓN",
                        style = InkTheme.typography.badge,
                        color = colors.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = cleanNotes,
                        style = InkTheme.typography.body,
                        color = colors.inkSecondary
                    )
                }
            } else {
                InkEmptyState(
                    title = "Sin descripción adicional",
                    subtitle = if (isRadio) {
                        "Esta emisora no publica texto descriptivo adicional."
                    } else {
                        "Este archivo o feed no incluye notas descriptivas."
                    },
                    icon = Icons.Outlined.Info
                )
            }
        }
    }
}

@Composable
internal fun PlayerMoreSheetContent(
    playbackState: PlaybackUiState,
    isCurrentEpisodeDownloaded: Boolean,
    isCurrentRadioFavorite: Boolean,
    notesCount: Int,
    onOpenInfo: () -> Unit,
    onOpenStudy: () -> Unit,
    onExportStudyBundle: () -> Unit,
    onExportCurrentPodcast: () -> Unit,
    onToggleDownload: () -> Unit,
    onOpenPodcastSubscription: (String) -> Unit,
    onToggleRadioFavorite: () -> Unit,
    onRetry: () -> Unit
) {
    val item = playbackState.currentItem ?: return
    val isRadio = item.format == MediaFormat.RADIO
    val isPodcast = item.format == MediaFormat.PODCAST

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        InkListRow(
            title = "Información y descripción",
            subtitle = "Sinopsis, ficha técnica y detalles del audio",
            leadingIcon = Icons.Outlined.Info,
            horizontalPadding = 4.dp,
            onClick = onOpenInfo,
            modifier = Modifier.testTag("more_action_info")
        )

        if (!isRadio) {
            InkListRow(
                title = if (notesCount > 0) "Estudio y transcripción ($notesCount)" else "Estudio y transcripción",
                subtitle = "Notas sincronizadas, búsqueda y lectura en vivo",
                leadingIcon = Icons.Rounded.EditNote,
                horizontalPadding = 4.dp,
                onClick = onOpenStudy,
                modifier = Modifier.testTag("more_action_study")
            )
            InkListRow(
                title = "Exportar estudio (Audio / .md / .vtt / ZIP)",
                subtitle = "Empaqueta en ZIP o guarda los archivos por separado",
                leadingIcon = Icons.Rounded.FolderZip,
                horizontalPadding = 4.dp,
                onClick = onExportStudyBundle,
                modifier = Modifier.testTag("more_action_export_study")
            )
        }

        if (isPodcast) {
            InkListRow(
                title = "Exportar solo archivo de audio",
                subtitle = "Guarda el episodio en Música/DOCListen o en tu carpeta",
                leadingIcon = Icons.Rounded.MusicNote,
                horizontalPadding = 4.dp,
                onClick = onExportCurrentPodcast,
                modifier = Modifier.testTag("more_action_export_audio")
            )
            InkListRow(
                title = if (isCurrentEpisodeDownloaded) "Eliminar descarga offline" else "Descargar episodio offline",
                subtitle = if (isCurrentEpisodeDownloaded) "Guardado en el dispositivo" else "Escúchalo sin conexión a internet",
                leadingIcon = if (isCurrentEpisodeDownloaded) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                horizontalPadding = 4.dp,
                onClick = onToggleDownload,
                modifier = Modifier.testTag("more_action_download")
            )
            if (item.parentId.isNotBlank()) {
                InkListRow(
                    title = "Ir a la suscripción del podcast",
                    subtitle = item.subtitle.ifBlank { "Ver todos los episodios y ajustes" },
                    leadingIcon = Icons.Rounded.Podcasts,
                    horizontalPadding = 4.dp,
                    onClick = { onOpenPodcastSubscription(item.parentId) },
                    modifier = Modifier.testTag("more_action_subscription")
                )
            }
        }

        if (isRadio) {
            InkListRow(
                title = if (isCurrentRadioFavorite) "Quitar de emisoras favoritas" else "Guardar emisora en favoritos",
                subtitle = item.title,
                leadingIcon = if (isCurrentRadioFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                horizontalPadding = 4.dp,
                onClick = onToggleRadioFavorite,
                modifier = Modifier.testTag("more_action_radio_fav")
            )
            InkListRow(
                title = "Reconectar emisora",
                subtitle = "Reinicia el flujo de audio en directo",
                leadingIcon = Icons.Rounded.Refresh,
                horizontalPadding = 4.dp,
                onClick = onRetry,
                modifier = Modifier.testTag("more_action_reconnect")
            )
        }
    }
}

@Composable
internal fun PlayerAudioFxSheetContent(
    playbackState: PlaybackUiState,
    isRadio: Boolean,
    onSetSpeed: (Float) -> Unit,
    onSetSkipSilence: (Boolean) -> Unit,
    onSetVoiceBoost: (Boolean) -> Unit
) {
    val colors = InkTheme.colors
    val profileLabel = when (playbackState.currentItem?.format) {
        MediaFormat.PODCAST -> "PERFIL INDEPENDIENTE: PODCASTS"
        MediaFormat.AUDIOBOOK -> "PERFIL INDEPENDIENTE: AUDIOLIBROS"
        MediaFormat.RADIO -> "PERFIL INDEPENDIENTE: RADIO"
        null -> "PERFIL DE AUDIO"
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        InkBadge(text = profileLabel, inverted = false)
        InkCard {
            Text(
                text = if (isRadio) "Velocidad fija en 1× para radio en directo"
                else "Velocidad actual: ${formatSpeedLabel(playbackState.speed)}",
                style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold)
            )
            if (!isRadio) {
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = playbackState.speed,
                    onValueChange = onSetSpeed,
                    valueRange = 0.5f..3.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.ink,
                        activeTrackColor = colors.ink,
                        inactiveTrackColor = colors.hairline
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        listOf(0.8f, 1.0f, 1.25f),
                        listOf(1.5f, 1.75f, 2.0f)
                    ).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPresets.forEach { sp ->
                                InkFilterChip(
                                    label = formatSpeedLabel(sp),
                                    selected = kotlin.math.abs(playbackState.speed - sp) < 0.03f,
                                    onClick = { onSetSpeed(sp) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
        InkSwitchRow(
            title = "Recorte de silencios",
            subtitle = "Elimina pausas largas automáticamente",
            checked = playbackState.skipSilence,
            enabled = !isRadio,
            onCheckedChange = onSetSkipSilence,
            modifier = Modifier.testTag("player_skip_silence_switch")
        )
        InkSwitchRow(
            title = "Mejora y refuerzo de voz",
            subtitle = "Normaliza y amplifica diálogos",
            checked = playbackState.voiceBoost,
            onCheckedChange = onSetVoiceBoost,
            modifier = Modifier.testTag("player_voice_boost_switch")
        )
    }
}

@Composable
internal fun PlayerSleepSheetContent(
    sleepState: SleepTimerState,
    prefs: UserPreferences,
    mediaFormat: MediaFormat?,
    onStartSleepMinutes: (Int) -> Unit,
    onStartSleepEndOfItem: (Int) -> Unit,
    onExtendSleep: () -> Unit,
    onCancelSleep: () -> Unit
) {
    val colors = InkTheme.colors
    val isRadio = mediaFormat == MediaFormat.RADIO
    val isAudiobook = mediaFormat == MediaFormat.AUDIOBOOK

    var selectedMinutes by remember {
        mutableIntStateOf(
            if (sleepState.mode == SleepTimerMode.MINUTES && sleepState.configuredMinutes > 0) {
                sleepState.configuredMinutes.coerceIn(5, 180)
            } else {
                prefs.defaultSleepMinutes.coerceIn(5, 180)
            }
        )
    }
    var selectedItems by remember {
        mutableIntStateOf(
            if (sleepState.mode == SleepTimerMode.END_OF_ITEM && sleepState.remainingItems > 0) {
                sleepState.remainingItems.coerceIn(1, 10)
            } else {
                1
            }
        )
    }

    val unitSingular = if (isAudiobook) "capítulo" else "episodio"
    val unitPlural = if (isAudiobook) "capítulos" else "episodios"
    val itemSelectionLabel = if (selectedItems == 1) {
        "Al terminar este $unitSingular"
    } else {
        "Tras $selectedItems $unitPlural"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active status banner card
        InkCard(emphasized = sleepState.isActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (sleepState.mode) {
                            SleepTimerMode.OFF -> "Temporizador desactivado"
                            SleepTimerMode.END_OF_ITEM -> if (sleepState.remainingItems <= 1) {
                                "Pausar al terminar este $unitSingular"
                            } else {
                                "Pausar tras ${sleepState.remainingItems} $unitPlural"
                            }
                            SleepTimerMode.MINUTES -> "Apagado en ${formatDurationMs(sleepState.remainingSeconds * 1000L)}"
                        },
                        style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                        color = colors.ink
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append("Fundido suave en los últimos 10s")
                            if (prefs.sleepTimerTactileWarning) append(" + aviso táctil")
                            if (sleepState.shakeToResetEnabled) append(" • Agita para extender")
                        },
                        style = InkTheme.typography.caption,
                        color = colors.inkMuted
                    )
                }
                InkIconButton(
                    icon = Icons.Rounded.Timer,
                    contentDescription = if (sleepState.isActive) "Cancelar temporizador" else "Activar temporizador",
                    inverted = sleepState.isActive,
                    onClick = {
                        if (sleepState.isActive) onCancelSleep()
                        else onStartSleepMinutes(selectedMinutes)
                    }
                )
            }
            if (sleepState.isActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (sleepState.mode == SleepTimerMode.MINUTES) {
                        InkOutlinedButton(
                            text = "+10 min",
                            onClick = onExtendSleep,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sleep_extend_10m_btn")
                        )
                    }
                    InkPrimaryButton(
                        text = "Cancelar",
                        onClick = onCancelSleep,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_cancel_btn")
                    )
                }
            }
        }

        // 1. Adjustable Minutes Stepper + Quick Short Presets
        InkCard {
            Text(
                text = "POR TIEMPO (MINUTOS)",
                style = InkTheme.typography.badge,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                InkIconButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Restar 5 minutos",
                    bordered = true,
                    onClick = { selectedMinutes = (selectedMinutes - 5).coerceAtLeast(5) },
                    modifier = Modifier.testTag("sleep_minutes_minus_btn")
                )
                Text(
                    text = "$selectedMinutes min",
                    style = InkTheme.typography.title.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    ),
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("sleep_minutes_value")
                )
                InkIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Sumar 5 minutos",
                    bordered = true,
                    onClick = { selectedMinutes = (selectedMinutes + 5).coerceAtMost(180) },
                    modifier = Modifier.testTag("sleep_minutes_plus_btn")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(15, 30, 45, 60).forEach { mins ->
                    InkFilterChip(
                        label = "${mins}m",
                        selected = sleepState.mode == SleepTimerMode.MINUTES && sleepState.configuredMinutes == mins,
                        onClick = {
                            selectedMinutes = mins
                            onStartSleepMinutes(mins)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_preset_${mins}m")
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            InkPrimaryButton(
                text = "Activar ($selectedMinutes min)",
                icon = Icons.Rounded.Timer,
                onClick = { onStartSleepMinutes(selectedMinutes) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sleep_apply_minutes_btn")
            )
        }

        // 2. Adjustable Chapters / Episodes Stepper (Zero Truncation, Full-Width Text)
        if (!isRadio) {
            InkCard {
                Text(
                    text = if (isAudiobook) "POR CAPÍTULOS" else "POR EPISODIOS",
                    style = InkTheme.typography.badge,
                    color = colors.inkSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    InkIconButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Disminuir $unitPlural",
                        bordered = true,
                        onClick = { selectedItems = (selectedItems - 1).coerceAtLeast(1) },
                        modifier = Modifier.testTag("sleep_items_minus_btn")
                    )
                    Text(
                        text = itemSelectionLabel,
                        style = InkTheme.typography.body.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        ),
                        color = colors.ink,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                            .testTag("sleep_items_value")
                    )
                    InkIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Aumentar $unitPlural",
                        bordered = true,
                        onClick = { selectedItems = (selectedItems + 1).coerceAtMost(10) },
                        modifier = Modifier.testTag("sleep_items_plus_btn")
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                val isEndOfItemActive = sleepState.mode == SleepTimerMode.END_OF_ITEM &&
                    sleepState.remainingItems == selectedItems
                if (isEndOfItemActive) {
                    InkPrimaryButton(
                        text = "Activo: $itemSelectionLabel",
                        onClick = { onStartSleepEndOfItem(selectedItems) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sleep_apply_items_btn")
                    )
                } else {
                    InkOutlinedButton(
                        text = "Pausar: $itemSelectionLabel",
                        onClick = { onStartSleepEndOfItem(selectedItems) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sleep_apply_items_btn")
                    )
                }
            }
        }
    }
}

internal fun formatSpeedLabel(speed: Float): String {
    val formatted = String.format(Locale.US, "%.2f", speed)
        .trimEnd('0')
        .trimEnd('.')
    return "${formatted}×"
}
