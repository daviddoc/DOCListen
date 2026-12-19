package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.example.designsystem.InkDashedDivider
import com.example.designsystem.InkDialog
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkListRow
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkPrimaryButton
import com.example.designsystem.InkScreenScaffold
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkSwitchRow
import com.example.designsystem.InkTheme
import com.example.player.PlaybackUiState
import com.example.player.SleepTimerState
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.formatDurationMs
import java.util.Locale

private enum class PlayerPanel(val label: String) {
    CONTROLS("Reproductor"),
    AUDIO_FX("Voz / Vel."),
    SLEEP("Temporiz."),
    CHAPTERS("Capít. / Marc."),
    NOTES("Notas / Transc."),
    QUEUE("Cola")
}

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackUiState,
    sleepState: SleepTimerState,
    prefs: UserPreferences,
    bookmarks: List<BookmarkEntity>,
    queueItems: List<QueueItemEntity>,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onRewind: () -> Unit,
    onForward: () -> Unit,
    onSeekTo: (Long) -> Unit,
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
    BackHandler(onBack = onClose)

    val item = playbackState.currentItem
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    var activePanel by remember { mutableStateOf(PlayerPanel.CONTROLS) }
    var showBookmarkDialog by remember { mutableStateOf(false) }
    var transcriptFilter by remember { mutableStateOf("") }

    InkScreenScaffold(
        topBar = {
            InkPageHeader(
                title = item?.format?.label ?: "Reproductor",
                onBackClick = onClose,
                backContentDescription = "Cerrar reproductor",
                trailing = {
                    if (item != null && item.format != MediaFormat.RADIO) {
                        InkIconButton(
                            icon = Icons.Rounded.BookmarkAdd,
                            contentDescription = "Guardar marcador",
                            onClick = { showBookmarkDialog = true },
                            modifier = Modifier.testTag("player_add_bookmark_btn")
                        )
                    }
                    InkIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Cerrar",
                        bordered = false,
                        onClick = onClose
                    )
                }
            )
        }
    ) { contentModifier ->
        if (item == null) {
            InkEmptyState(
                title = "Nada en reproducción",
                subtitle = "Elige una emisora de radio, un episodio de podcast o un audiolibro.",
                icon = Icons.Rounded.PlayArrow
            )
        } else {
            val isRadio = item.format == MediaFormat.RADIO
            val fallbackIcon = when (item.format) {
                MediaFormat.RADIO -> Icons.Rounded.Radio
                MediaFormat.PODCAST -> Icons.Rounded.Podcasts
                MediaFormat.AUDIOBOOK -> Icons.AutoMirrored.Rounded.MenuBook
            }

            val cleanNotes = remember(item.showNotesHtml) { RssAndOpmlParser.stripHtml(item.showNotesHtml) }
            val timestamps = remember(cleanNotes) { RssAndOpmlParser.extractTimestampsFromNotes(cleanNotes) }

            Column(modifier = contentModifier.fillMaxSize().testTag("now_playing_screen")) {
                // Panel Selector Strip
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PlayerPanel.entries) { panel ->
                        InkFilterChip(
                            label = panel.label,
                            selected = activePanel == panel,
                            onClick = { activePanel = panel },
                            modifier = Modifier.testTag("player_panel_${panel.name.lowercase()}")
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    when (activePanel) {
                        PlayerPanel.CONTROLS -> {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    InkMediaArtwork(
                                        url = item.artworkUrl,
                                        fallbackIcon = fallbackIcon,
                                        size = 210.dp
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        InkBadge(
                                            text = if (isRadio) "EN VIVO" else item.format.label,
                                            inverted = true
                                        )
                                        if (!isRadio) {
                                            InkBadge(
                                                text = String.format(Locale.US, "%.2fx", playbackState.speed),
                                                inverted = false
                                            )
                                        }
                                        if (playbackState.skipSilence && !isRadio) {
                                            InkBadge(text = "SIN SILENCIOS", inverted = false)
                                        }
                                        if (playbackState.voiceBoost) {
                                            InkBadge(text = "VOZ+", inverted = false)
                                        }
                                        if (sleepState.isActive) {
                                            InkBadge(
                                                text = if (sleepState.mode == SleepTimerMode.END_OF_ITEM) "FIN EP." else formatDurationMs(sleepState.remainingSeconds * 1000L),
                                                inverted = true
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = item.title,
                                        style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                                        color = colors.ink,
                                        textAlign = TextAlign.Center,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = playbackState.liveIcyTitle ?: playbackState.activeChapter?.title ?: item.subtitle,
                                        style = InkTheme.typography.subtitle,
                                        color = colors.inkSecondary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (!playbackState.errorMessage.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        InkCard(emphasized = true) {
                                            Text(
                                                text = playbackState.errorMessage,
                                                style = InkTheme.typography.subtitle,
                                                color = colors.error
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(18.dp))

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
                                            val rem = ((maxDur - sliderPos) / playbackState.speed).toLong().coerceAtLeast(0L)
                                            Text(
                                                text = "-${formatDurationMs(rem)}",
                                                style = InkTheme.typography.caption,
                                                color = colors.inkMuted
                                            )
                                        }
                                    } else {
                                        InkDashedDivider()
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "TRANSMISIÓN CONTINUA EN DIRECTO",
                                            style = InkTheme.typography.badge,
                                            color = colors.inkMuted
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(20.dp))

                                    // Main Transport Controls
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!isRadio) {
                                            InkOutlinedButton(
                                                text = "-${prefs.rewindSeconds}s",
                                                icon = Icons.Rounded.Replay10,
                                                onClick = onRewind,
                                                modifier = Modifier.testTag("player_rewind_btn")
                                            )
                                        }
                                        if (playbackState.isBuffering) {
                                            CircularProgressIndicator(color = colors.ink, strokeWidth = 2.5.dp)
                                        } else {
                                            InkPrimaryButton(
                                                text = if (playbackState.isPlaying) "Pausar" else "Reproducir",
                                                icon = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                onClick = onTogglePlayPause,
                                                modifier = Modifier.testTag("player_play_pause_btn")
                                            )
                                        }
                                        if (!isRadio) {
                                            InkOutlinedButton(
                                                text = "+${prefs.forwardSeconds}s",
                                                icon = Icons.Rounded.Forward30,
                                                onClick = onForward,
                                                modifier = Modifier.testTag("player_forward_btn")
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        PlayerPanel.AUDIO_FX -> {
                            item { InkSectionHeader(title = "Motor de audio y voz") }
                            item {
                                Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal)) {
                                    InkCard {
                                        Text(
                                            text = if (isRadio) "Velocidad fijada en 1.0x para radio en directo"
                                            else "Velocidad actual: ${String.format(Locale.US, "%.2fx", playbackState.speed)}",
                                            style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold)
                                        )
                                        if (!isRadio) {
                                            Slider(
                                                value = playbackState.speed,
                                                onValueChange = { onSetSpeed(it) },
                                                valueRange = 0.5f..3.0f,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = colors.ink,
                                                    activeTrackColor = colors.ink,
                                                    inactiveTrackColor = colors.hairline
                                                )
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { sp ->
                                                    InkFilterChip(
                                                        label = "${sp}x",
                                                        selected = kotlin.math.abs(playbackState.speed - sp) < 0.03f,
                                                        onClick = { onSetSpeed(sp) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                InkSwitchRow(
                                    title = "Recorte de silencios",
                                    subtitle = "Elimina pausas largas automáticamente (ExoPlayer Skip Silence)",
                                    checked = playbackState.skipSilence,
                                    enabled = !isRadio,
                                    onCheckedChange = onSetSkipSilence,
                                    modifier = Modifier.testTag("player_skip_silence_switch")
                                )
                                InkSwitchRow(
                                    title = "Mejora y refuerzo de voz",
                                    subtitle = "Normaliza y amplifica diálogos con LoudnessEnhancer",
                                    checked = playbackState.voiceBoost,
                                    onCheckedChange = onSetVoiceBoost,
                                    modifier = Modifier.testTag("player_voice_boost_switch")
                                )
                            }
                        }

                        PlayerPanel.SLEEP -> {
                            item { InkSectionHeader(title = "Temporizador de apagado") }
                            item {
                                Column(
                                    modifier = Modifier.padding(horizontal = spacing.screenHorizontal),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    InkCard(emphasized = sleepState.isActive) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = when (sleepState.mode) {
                                                        SleepTimerMode.OFF -> "Temporizador desactivado"
                                                        SleepTimerMode.END_OF_ITEM -> "Pausar al terminar episodio/capítulo"
                                                        SleepTimerMode.MINUTES -> "Apagado en ${formatDurationMs(sleepState.remainingSeconds * 1000L)}"
                                                    },
                                                    style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold)
                                                )
                                                Text(
                                                    text = if (sleepState.shakeToResetEnabled) "Agita el teléfono para reiniciar el contador (fundido final de 10s)."
                                                    else "Fundido de volumen suave en los últimos 10 segundos.",
                                                    style = InkTheme.typography.caption,
                                                    color = colors.inkMuted
                                                )
                                            }
                                            InkIconButton(
                                                icon = Icons.Rounded.Timer,
                                                contentDescription = "Temporizador",
                                                inverted = sleepState.isActive,
                                                onClick = { if (sleepState.isActive) onCancelSleep() else onStartSleepMinutes(prefs.defaultSleepMinutes) }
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
                                        InkOutlinedButton(
                                            text = "Al terminar episodio o capítulo actual",
                                            onClick = onStartSleepEndOfItem,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        PlayerPanel.CHAPTERS -> {
                            item { InkSectionHeader(title = "Capítulos (${playbackState.chapters.size})") }
                            if (playbackState.chapters.isEmpty()) {
                                item {
                                    Text(
                                        text = "Este audio no incluye marcas de capítulos incrustadas ni JSON Chapters.",
                                        style = InkTheme.typography.subtitle,
                                        color = colors.inkMuted,
                                        modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)
                                    )
                                }
                            } else {
                                items(playbackState.chapters, key = { "ch_${it.index}_${it.startMs}" }) { ch ->
                                    val isCurrent = playbackState.activeChapter?.index == ch.index
                                    InkListRow(
                                        title = "${ch.index + 1}. ${ch.title}",
                                        subtitle = if (ch.startMs > 0) formatDurationMs(ch.startMs) else formatDurationMs(ch.durationMs),
                                        accentBar = isCurrent,
                                        onClick = { onSelectChapter(ch) }
                                    )
                                }
                            }

                            item { InkSectionHeader(title = "Marcadores con notas (${bookmarks.size})") }
                            if (!isRadio) {
                                item {
                                    Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 4.dp)) {
                                        InkOutlinedButton(
                                            text = "Añadir marcador en ${formatDurationMs(playbackState.positionMs)}",
                                            icon = Icons.Rounded.BookmarkAdd,
                                            onClick = { showBookmarkDialog = true },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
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

                        PlayerPanel.NOTES -> {
                            item { InkSectionHeader(title = "Notas del episodio / libro") }
                            if (timestamps.isNotEmpty() && !isRadio) {
                                item {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(timestamps) { (label, ms) ->
                                            InkFilterChip(
                                                label = "⏱ $label",
                                                selected = false,
                                                onClick = { onSeekTo(ms) }
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp)) {
                                    InkCard {
                                        Text(
                                            text = cleanNotes.ifBlank { "No hay descripción disponible para este contenido." },
                                            style = InkTheme.typography.body,
                                            color = colors.inkSecondary
                                        )
                                    }
                                }
                            }

                            item { InkSectionHeader(title = "Transcripción sincronizada") }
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
                                        text = "Este feed no proporciona etiqueta <podcast:transcript> (SRT/VTT/JSON).",
                                        style = InkTheme.typography.subtitle,
                                        color = colors.inkMuted,
                                        modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)
                                    )
                                }
                            } else {
                                item {
                                    InkSearchBar(
                                        query = transcriptFilter,
                                        onQueryChange = { transcriptFilter = it },
                                        placeholder = "Buscar texto en la transcripción...",
                                        modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp)
                                    )
                                }
                                val filteredCues = playbackState.transcriptCues.filter {
                                    transcriptFilter.isBlank() || it.text.contains(transcriptFilter, ignoreCase = true)
                                }
                                items(filteredCues, key = { "cue_${it.startMs}_${it.text.hashCode()}" }) { cue ->
                                    val isActiveCue = playbackState.positionMs in cue.startMs..cue.endMs
                                    InkListRow(
                                        title = cue.text,
                                        subtitle = buildString {
                                            append(formatDurationMs(cue.startMs))
                                            if (!cue.speaker.isNullOrBlank()) append(" • ${cue.speaker}")
                                        },
                                        accentBar = isActiveCue,
                                        onClick = { onSeekTo(cue.startMs) }
                                    )
                                }
                            }
                        }

                        PlayerPanel.QUEUE -> {
                            item { InkSectionHeader(title = "Cola siguiente (${queueItems.size})") }
                            if (queueItems.isEmpty()) {
                                item {
                                    InkEmptyState(
                                        title = "La cola está vacía",
                                        subtitle = "Añade episodios desde Podcasts para encadenar tu sesión de escucha.",
                                        icon = Icons.AutoMirrored.Rounded.QueueMusic
                                    )
                                }
                            } else {
                                items(queueItems, key = { "pq_${it.mediaId}" }) { q ->
                                    InkListRow(
                                        title = q.title,
                                        subtitle = "${q.subtitle} • ${formatDurationMs(q.durationMs)}",
                                        onClick = { onPlayQueueItem(q) }
                                    )
                                }
                            }
                        }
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
