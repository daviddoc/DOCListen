package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BookmarkEntity
import com.example.data.local.QueueItemEntity
import com.example.data.model.ChapterItem
import com.example.data.model.MediaFormat
import com.example.data.model.SleepTimerMode
import com.example.data.model.UserPreferences
import com.example.data.remote.RssAndOpmlParser
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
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
import java.util.Locale

internal enum class PlayerToolSheet(val title: String) {
    QUEUE("Cola de reproducción"),
    NOTES("Notas y transcripción"),
    CHAPTERS("Capítulos y marcadores"),
    AUDIO_FX("Velocidad y voz"),
    SLEEP("Temporizador de apagado")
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
internal fun PlayerNotesSheetContent(
    playbackState: PlaybackUiState,
    isRadio: Boolean,
    showNotesHtml: String,
    onSeekTo: (Long) -> Unit
) {
    val colors = InkTheme.colors
    var transcriptFilter by remember { mutableStateOf("") }
    var autoFollow by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()
    val cleanNotes = remember(showNotesHtml) { RssAndOpmlParser.stripHtml(showNotesHtml) }
    val timestamps = remember(cleanNotes) { RssAndOpmlParser.extractTimestampsFromNotes(cleanNotes) }
    val hasTimedCues = remember(playbackState.transcriptCues) {
        playbackState.transcriptCues.any { it.startMs > 0L || it.endMs > 0L }
    }
    val filteredCues = remember(playbackState.transcriptCues, transcriptFilter) {
        playbackState.transcriptCues.filter {
            transcriptFilter.isBlank() || it.text.contains(transcriptFilter, ignoreCase = true)
        }
    }
    val activeCueIndex = remember(filteredCues, playbackState.positionMs, hasTimedCues) {
        if (!hasTimedCues) -1
        else filteredCues.indexOfFirst { cue ->
            cue.endMs > cue.startMs && playbackState.positionMs in cue.startMs..cue.endMs
        }
    }

    LaunchedEffect(activeCueIndex, autoFollow, transcriptFilter) {
        if (autoFollow && transcriptFilter.isBlank() && activeCueIndex >= 0) {
            val headerOffset = (if (timestamps.isNotEmpty() && !isRadio) 1 else 0) + 3
            runCatching {
                listState.animateScrollToItem((headerOffset + activeCueIndex).coerceAtLeast(0))
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 430.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        if (timestamps.isNotEmpty() && !isRadio) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(timestamps.size) { idx ->
                        val (label, ms) = timestamps[idx]
                        InkFilterChip(
                            label = "⏱ $label",
                            selected = false,
                            onClick = { onSeekTo(ms) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
        item {
            InkCard {
                Text(
                    text = cleanNotes.ifBlank { "No hay notas ni descripción disponible para este audio." },
                    style = InkTheme.typography.body,
                    color = colors.inkSecondary
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InkSectionHeader(
                    title = if (hasTimedCues) "Transcripción sincronizada" else "Transcripción del episodio",
                    horizontalPadding = 0.dp,
                    modifier = Modifier.weight(1f)
                )
                if (hasTimedCues && playbackState.transcriptCues.isNotEmpty()) {
                    InkFilterChip(
                        label = "Auto-seguir",
                        selected = autoFollow,
                        onClick = { autoFollow = !autoFollow },
                        modifier = Modifier.testTag("transcript_autofollow_chip")
                    )
                }
            }
        }
        if (playbackState.isLoadingTranscript) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = colors.ink, strokeWidth = 2.dp)
                }
            }
        } else if (playbackState.transcriptCues.isEmpty()) {
            item {
                Text(
                    text = "Este feed no proporciona etiqueta <podcast:transcript> (JSON, WebVTT, SRT o texto).",
                    style = InkTheme.typography.subtitle,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        } else {
            item {
                InkSearchBar(
                    query = transcriptFilter,
                    onQueryChange = { transcriptFilter = it },
                    placeholder = "Buscar texto en la transcripción...",
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
            itemsIndexed(filteredCues, key = { idx, cue -> "cue_${idx}_${cue.startMs}_${cue.text.hashCode()}" }) { idx, cue ->
                val isTimed = cue.startMs > 0L || cue.endMs > 0L
                val isActiveCue = isTimed && idx == activeCueIndex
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

@Composable
internal fun PlayerChaptersAndBookmarksSheetContent(
    playbackState: PlaybackUiState,
    isRadio: Boolean,
    bookmarks: List<BookmarkEntity>,
    onSelectChapter: (ChapterItem) -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenAddBookmark: () -> Unit,
    onDeleteBookmark: (Long) -> Unit
) {
    val colors = InkTheme.colors
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item { InkSectionHeader(title = "Capítulos (${playbackState.chapters.size})", horizontalPadding = 0.dp) }
        if (playbackState.chapters.isEmpty()) {
            item {
                Text(
                    text = "Este audio no incluye marcas de capítulos incrustadas ni JSON Chapters.",
                    style = InkTheme.typography.subtitle,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        } else {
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

        item { InkSectionHeader(title = "Marcadores (${bookmarks.size})", horizontalPadding = 0.dp) }
        if (!isRadio) {
            item {
                InkOutlinedButton(
                    text = "Añadir marcador en ${formatDurationMs(playbackState.positionMs)}",
                    icon = Icons.Rounded.BookmarkAdd,
                    onClick = onOpenAddBookmark,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
            }
        }
        if (bookmarks.isEmpty()) {
            item {
                InkEmptyState(
                    title = "Sin marcadores aquí",
                    subtitle = "Guarda fragmentos clave o citas con tus propias notas.",
                    icon = Icons.Rounded.BookmarkBorder
                )
            }
        } else {
            items(bookmarks, key = { "bm_${it.id}" }) { bm ->
                InkListRow(
                    title = "${formatDurationMs(bm.positionMs)} — ${bm.label}",
                    subtitle = bm.note.ifBlank { null },
                    horizontalPadding = 4.dp,
                    onClick = { onSeekTo(bm.positionMs) },
                    trailing = {
                        InkIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Borrar marcador",
                            bordered = false,
                            onClick = { onDeleteBookmark(bm.id) }
                        )
                    }
                )
            }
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
    isRadio: Boolean,
    onStartSleepMinutes: (Int) -> Unit,
    onStartSleepEndOfItem: (Int) -> Unit,
    onExtendSleep: () -> Unit,
    onCancelSleep: () -> Unit
) {
    val colors = InkTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                                "Pausar al terminar actual"
                            } else {
                                "Pausar tras ${sleepState.remainingItems} capítulos/episodios"
                            }
                            SleepTimerMode.MINUTES -> "Apagado en ${formatDurationMs(sleepState.remainingSeconds * 1000L)}"
                        },
                        style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold)
                    )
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
                    contentDescription = "Temporizador",
                    inverted = sleepState.isActive,
                    onClick = {
                        if (sleepState.isActive) onCancelSleep()
                        else onStartSleepMinutes(prefs.defaultSleepMinutes)
                    }
                )
            }
            if (sleepState.isActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (sleepState.mode == SleepTimerMode.MINUTES) {
                        InkOutlinedButton(
                            text = "+10 min",
                            onClick = onExtendSleep,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    InkPrimaryButton(
                        text = "Cancelar",
                        onClick = onCancelSleep,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(15, 30, 45, 60).forEach { mins ->
                InkFilterChip(
                    label = "${mins}m",
                    selected = sleepState.mode == SleepTimerMode.MINUTES && sleepState.configuredMinutes == mins,
                    onClick = { onStartSleepMinutes(mins) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (!isRadio) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1 to "Fin actual", 2 to "En 2 cap.", 3 to "En 3 cap.").forEach { (count, label) ->
                    InkFilterChip(
                        label = label,
                        selected = sleepState.mode == SleepTimerMode.END_OF_ITEM && sleepState.remainingItems == count,
                        onClick = { onStartSleepEndOfItem(count) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sleep_end_items_$count")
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
