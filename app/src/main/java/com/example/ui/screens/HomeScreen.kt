package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AudiobookEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.QueueItemEntity
import com.example.data.local.RadioStationEntity
import com.example.data.model.ListeningSummary
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkDashedDivider
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkListRow
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkTheme
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.InkProgressBar
import com.example.ui.components.RootTab
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatSecondsHuman

@Composable
fun HomeScreen(
    inProgressEpisodes: List<EpisodeEntity>,
    audiobooks: List<AudiobookEntity>,
    favoriteRadios: List<RadioStationEntity>,
    recentRadios: List<RadioStationEntity>,
    queueItems: List<QueueItemEntity>,
    inboxEpisodes: List<EpisodeEntity>,
    summary: ListeningSummary,
    fullEpisodeTitles: Boolean = false,
    onPlayEpisode: (EpisodeEntity) -> Unit,
    onOpenAudiobook: (String) -> Unit,
    onPlayRadio: (RadioStationEntity) -> Unit,
    onPlayQueueItem: (QueueItemEntity) -> Unit,
    onNavigateTab: (RootTab) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onTriggerOpmlImport: () -> Unit,
    onTriggerLocalFolderImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val activeBooks = remember(audiobooks) {
        audiobooks.filter { it.currentPositionMs > 0 || it.lastPlayedAt > 0 }.take(4)
    }
    val quickRadios = remember(favoriteRadios, recentRadios) {
        (favoriteRadios + recentRadios).distinctBy { it.stationUuid }.take(8)
    }
    val isLibraryEmpty = inProgressEpisodes.isEmpty() && audiobooks.isEmpty() && quickRadios.isEmpty() && inboxEpisodes.isEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize().testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // Editorial Masthead Summary Card
        item(contentType = "masthead") {
            Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)) {
                InkCard(emphasized = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            InkBadge(text = "ESTUDIO LOCAL • 100% PRIVADO", inverted = true)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "DOCListen",
                                style = InkTheme.typography.display,
                                color = colors.ink
                            )
                            Text(
                                text = "Radio abierta, podcasts RSS y audiolibros en un solo lugar.",
                                style = InkTheme.typography.subtitle,
                                color = colors.inkSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    InkDashedDivider()
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        HomeStatMini(
                            label = "ESCUCHADO",
                            value = formatSecondsHuman(summary.totalSeconds),
                            modifier = Modifier.weight(1f)
                        )
                        HomeStatMini(
                            label = "AHORRADO",
                            value = formatSecondsHuman(summary.savedSeconds),
                            modifier = Modifier.weight(1f)
                        )
                        HomeStatMini(
                            label = "EN COLA",
                            value = "${queueItems.size}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Zero-State Quick Launch Actions
        if (isLibraryEmpty) {
            item {
                InkSectionHeader(title = "Primeros pasos")
            }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = spacing.screenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionCard(
                        badge = "RADIO",
                        title = "Explorar radios por internet",
                        subtitle = "Miles de emisoras abiertas de todo el mundo vía Radio Browser.",
                        icon = Icons.Rounded.Radio,
                        tag = "home_cta_radio",
                        onClick = { onNavigateTab(RootTab.RADIO) }
                    )
                    QuickActionCard(
                        badge = "PODCASTS",
                        title = "Descubrir o importar OPML",
                        subtitle = "Trae tus suscripciones de AntennaPod o añade cualquier feed RSS.",
                        icon = Icons.Rounded.UploadFile,
                        tag = "home_cta_opml",
                        onClick = onTriggerOpmlImport
                    )
                    QuickActionCard(
                        badge = "AUDIOLIBROS",
                        title = "Añadir carpeta local o LibriVox",
                        subtitle = "Importa carpetas M4B/MP3 con SAF o explora audiolibros gratuitos.",
                        icon = Icons.Rounded.FolderOpen,
                        tag = "home_cta_books",
                        onClick = onTriggerLocalFolderImport
                    )
                }
            }
        }

        // Continue Listening (Podcasts & Audiobooks)
        if (inProgressEpisodes.isNotEmpty() || activeBooks.isNotEmpty()) {
            item(contentType = "section_header") { InkSectionHeader(title = "Seguir escuchando") }
            items(inProgressEpisodes.take(3), key = { "prog_ep_${it.guid}" }, contentType = { "progress_episode" }) { ep ->
                val progress = if (ep.durationMs > 0) ep.positionMs.toFloat() / ep.durationMs else 0f
                Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
                    InkCard(onClick = { onPlayEpisode(ep) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InkMediaArtwork(
                                url = ep.artworkUrl,
                                fallbackIcon = Icons.Rounded.Podcasts,
                                size = 50.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                InkBadge(text = "PODCAST", inverted = false)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = ep.title,
                                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                    maxLines = if (fullEpisodeTitles) Int.MAX_VALUE else 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${ep.podcastTitle} • ${formatDurationMs(ep.positionMs)} / ${formatDurationMs(ep.durationMs)}",
                                    style = InkTheme.typography.caption,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            InkIconButton(
                                icon = Icons.Rounded.PlayArrow,
                                contentDescription = "Reanudar episodio",
                                inverted = true,
                                onClick = { onPlayEpisode(ep) }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        InkProgressBar(progress = progress)
                    }
                }
            }
            items(activeBooks.take(2), key = { "prog_book_${it.id}" }, contentType = { "progress_book" }) { book ->
                Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
                    InkCard(onClick = { onOpenAudiobook(book.id) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InkMediaArtwork(
                                url = book.artworkUri,
                                fallbackIcon = Icons.AutoMirrored.Rounded.MenuBook,
                                size = 50.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                InkBadge(text = "AUDIOLIBRO • CAP ${book.currentChapterIndex + 1}", inverted = false)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = book.title,
                                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = book.author,
                                    style = InkTheme.typography.caption,
                                    color = colors.inkMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Radio Strip
        if (quickRadios.isNotEmpty()) {
            item { InkSectionHeader(title = "Radio rápida") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(quickRadios, key = { "home_radio_${it.stationUuid}" }) { station ->
                        InkCard(
                            onClick = { onPlayRadio(station) },
                            contentPadding = 10.dp,
                            modifier = Modifier.width(168.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                InkMediaArtwork(
                                    url = station.faviconUrl,
                                    fallbackIcon = Icons.Rounded.Radio,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                InkBadge(
                                    text = if (station.isFavorite) "FAV" else "EN VIVO",
                                    inverted = station.isFavorite
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = station.name,
                                style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = station.country.ifBlank { station.tags.ifBlank { "Radio" } },
                                style = InkTheme.typography.caption,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Queue Preview
        if (queueItems.isNotEmpty()) {
            item { InkSectionHeader(title = "Próximos en la cola (${queueItems.size})") }
            items(queueItems.take(3), key = { "home_q_${it.mediaId}" }) { q ->
                InkListRow(
                    title = q.title,
                    subtitle = "${q.subtitle} • ${formatDurationMs(q.durationMs)}",
                    leadingIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                    titleMaxLines = if (fullEpisodeTitles) Int.MAX_VALUE else 2,
                    onClick = { onPlayQueueItem(q) }
                )
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    InkOutlinedButton(
                        text = "Ver cola completa",
                        onClick = onOpenQueue,
                        modifier = Modifier.testTag("home_open_queue_btn")
                    )
                }
            }
        }

        // New Inbox Episodes Preview
        if (inboxEpisodes.isNotEmpty()) {
            item { InkSectionHeader(title = "Nuevos en bandeja (${inboxEpisodes.size})") }
            items(inboxEpisodes.take(4), key = { "home_inbox_${it.guid}" }) { ep ->
                InkListRow(
                    title = ep.title,
                    subtitle = "${ep.podcastTitle} • ${formatDurationMs(ep.durationMs)}",
                    leadingIcon = Icons.Rounded.Podcasts,
                    titleMaxLines = if (fullEpisodeTitles) Int.MAX_VALUE else 2,
                    onClick = { onPlayEpisode(ep) }
                )
            }
        }

        // Quick Shortcuts Row
        item { InkSectionHeader(title = "Herramientas") }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InkOutlinedButton(
                    text = "Estadísticas",
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f).testTag("home_stats_btn")
                )
                InkOutlinedButton(
                    text = "Importar OPML",
                    onClick = onTriggerOpmlImport,
                    modifier = Modifier.weight(1f).testTag("home_import_opml_btn")
                )
            }
        }
    }
}

@Composable
private fun HomeStatMini(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = InkTheme.typography.badge,
            color = InkTheme.colors.inkMuted
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
            color = InkTheme.colors.ink
        )
    }
}

@Composable
private fun QuickActionCard(
    badge: String,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    InkCard(
        onClick = onClick,
        modifier = Modifier.testTag(tag)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                InkBadge(text = badge, inverted = false)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = title,
                    style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                    color = InkTheme.colors.ink
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = InkTheme.typography.subtitle,
                    color = InkTheme.colors.inkSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            InkIconButton(
                icon = icon,
                contentDescription = title,
                inverted = true,
                onClick = onClick
            )
        }
    }
}
