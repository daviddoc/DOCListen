package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.EpisodeEntity
import com.example.data.local.PodcastEntity
import com.example.data.model.PodcastSearchResult
import com.example.designsystem.InkBadge
import com.example.designsystem.InkCard
import com.example.designsystem.InkDialog
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkOutlinedButton
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkTheme
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.InkProgressBar
import com.example.ui.components.formatDurationMs
import com.example.ui.viewmodel.AsyncLoadState

private enum class PodcastTabMode(val label: String) {
    INBOX("Bandeja"),
    SUBS("Suscripciones"),
    DOWNLOADS("Descargas"),
    DISCOVER("Descubrir")
}

private val podcastTopicChips = listOf(
    "Tecnología",
    "Ciencia",
    "Historia",
    "Noticias",
    "Cultura",
    "Software Libre",
    "Filosofía"
)

@Composable
fun PodcastsScreen(
    subscriptions: List<PodcastEntity>,
    inboxEpisodes: List<EpisodeEntity>,
    downloadedEpisodes: List<EpisodeEntity>,
    discoveryState: AsyncLoadState<List<PodcastSearchResult>>,
    activeMediaId: String?,
    isBusy: Boolean,
    onSearchPodcasts: (String) -> Unit,
    onSubscribeRss: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onOpenPodcastDetail: (String) -> Unit,
    onPlayEpisode: (EpisodeEntity) -> Unit,
    onEnqueueEpisode: (EpisodeEntity, Boolean) -> Unit,
    onDownloadEpisode: (EpisodeEntity) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onArchiveInbox: (String) -> Unit,
    onTriggerOpmlImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    var selectedMode by remember(subscriptions.isEmpty()) {
        mutableStateOf(if (subscriptions.isEmpty()) PodcastTabMode.DISCOVER else PodcastTabMode.INBOX)
    }
    var searchQuery by remember { mutableStateOf("") }
    var showAddRssDialog by remember { mutableStateOf(false) }

    val subscribedUrls = remember(subscriptions) { subscriptions.map { it.feedUrl }.toSet() }

    Column(modifier = modifier.fillMaxSize().testTag("podcasts_screen")) {
        // Horizontal sub-tabs + RSS/Refresh actions
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(PodcastTabMode.entries) { mode ->
                val suffix = when (mode) {
                    PodcastTabMode.INBOX -> if (inboxEpisodes.isNotEmpty()) " (${inboxEpisodes.size})" else ""
                    PodcastTabMode.SUBS -> if (subscriptions.isNotEmpty()) " (${subscriptions.size})" else ""
                    PodcastTabMode.DOWNLOADS -> if (downloadedEpisodes.isNotEmpty()) " (${downloadedEpisodes.size})" else ""
                    PodcastTabMode.DISCOVER -> ""
                }
                InkFilterChip(
                    label = "${mode.label}$suffix",
                    selected = selectedMode == mode,
                    onClick = { selectedMode = mode },
                    modifier = Modifier.testTag("podcast_mode_${mode.name.lowercase()}")
                )
            }
        }

        // Utility Action Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkOutlinedButton(
                text = "RSS URL",
                icon = Icons.Rounded.Add,
                onClick = { showAddRssDialog = true },
                modifier = Modifier.weight(1f).testTag("podcast_add_rss_btn")
            )
            InkOutlinedButton(
                text = "OPML",
                icon = Icons.Rounded.UploadFile,
                onClick = onTriggerOpmlImport,
                modifier = Modifier.weight(1f).testTag("podcast_opml_btn")
            )
            InkIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Actualizar todos los feeds",
                enabled = !isBusy,
                onClick = onRefreshAll,
                modifier = Modifier.testTag("podcast_refresh_btn")
            )
        }

        when (selectedMode) {
            PodcastTabMode.INBOX -> {
                if (inboxEpisodes.isEmpty()) {
                    InkEmptyState(
                        title = "Bandeja de entrada al día",
                        subtitle = if (subscriptions.isEmpty()) {
                            "Suscríbete a un podcast por RSS, explora el directorio o importa tu OPML de AntennaPod."
                        } else {
                            "No hay episodios nuevos pendientes. Pulsa refrescar para consultar nuevos feeds."
                        },
                        icon = Icons.Rounded.Podcasts,
                        actionLabel = if (subscriptions.isEmpty()) "Descubrir podcasts" else "Actualizar feeds",
                        onActionClick = {
                            if (subscriptions.isEmpty()) selectedMode = PodcastTabMode.DISCOVER else onRefreshAll()
                        }
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { InkSectionHeader(title = "Bandeja estilo AntennaPod") }
                        items(inboxEpisodes, key = { it.guid }) { ep ->
                            PodcastEpisodeCard(
                                episode = ep,
                                isPlayingHere = ep.guid == activeMediaId,
                                showArchiveButton = true,
                                onPlay = { onPlayEpisode(ep) },
                                onEnqueue = { onEnqueueEpisode(ep, false) },
                                onDownload = { onDownloadEpisode(ep) },
                                onDeleteDownload = { onDeleteDownload(ep.guid) },
                                onArchive = { onArchiveInbox(ep.guid) }
                            )
                        }
                    }
                }
            }

            PodcastTabMode.SUBS -> {
                if (subscriptions.isEmpty()) {
                    InkEmptyState(
                        title = "Sin suscripciones",
                        subtitle = "Añade feeds RSS abiertos o importa un archivo .opml para empezar.",
                        icon = Icons.Rounded.Podcasts,
                        actionLabel = "Explorar directorio",
                        onActionClick = { selectedMode = PodcastTabMode.DISCOVER }
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { InkSectionHeader(title = "Mis suscripciones RSS") }
                        items(subscriptions, key = { it.feedUrl }) { pod ->
                            Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
                                InkCard(onClick = { onOpenPodcastDetail(pod.feedUrl) }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        InkMediaArtwork(
                                            url = pod.artworkUrl,
                                            fallbackIcon = Icons.Rounded.Podcasts,
                                            size = 56.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = pod.title,
                                                style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (pod.author.isNotBlank()) {
                                                Text(
                                                    text = pod.author,
                                                    style = InkTheme.typography.caption,
                                                    color = colors.inkMuted,
                                                    maxLines = 1
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (pod.preferredSpeed != null) {
                                                    InkBadge(text = "${pod.preferredSpeed}x", inverted = false)
                                                }
                                                if (pod.autoDownload) {
                                                    InkBadge(text = "AUTO-DL", inverted = true)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            PodcastTabMode.DOWNLOADS -> {
                if (downloadedEpisodes.isEmpty()) {
                    InkEmptyState(
                        title = "Sin episodios descargados",
                        subtitle = "Descarga episodios para escuchar en avión o sin cobertura; se limpian automáticamente al terminar.",
                        icon = Icons.Rounded.Download
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                        item { InkSectionHeader(title = "Almacenamiento offline") }
                        items(downloadedEpisodes, key = { it.guid }) { ep ->
                            PodcastEpisodeCard(
                                episode = ep,
                                isPlayingHere = ep.guid == activeMediaId,
                                showArchiveButton = false,
                                onPlay = { onPlayEpisode(ep) },
                                onEnqueue = { onEnqueueEpisode(ep, false) },
                                onDownload = { onDownloadEpisode(ep) },
                                onDeleteDownload = { onDeleteDownload(ep.guid) },
                                onArchive = {}
                            )
                        }
                    }
                }
            }

            PodcastTabMode.DISCOVER -> {
                InkSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar podcast por título o tema...",
                    onSearch = { onSearchPodcasts(searchQuery) },
                    modifier = Modifier
                        .padding(horizontal = spacing.screenHorizontal, vertical = 6.dp)
                        .testTag("podcast_search_bar")
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(podcastTopicChips) { topic ->
                        InkFilterChip(
                            label = topic,
                            selected = searchQuery.equals(topic, ignoreCase = true),
                            onClick = {
                                searchQuery = topic
                                onSearchPodcasts(topic)
                            }
                        )
                    }
                }

                when (discoveryState) {
                    is AsyncLoadState.Idle, is AsyncLoadState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.ink, strokeWidth = 2.dp)
                        }
                    }
                    is AsyncLoadState.Error -> {
                        InkEmptyState(
                            title = "Error al buscar podcasts",
                            subtitle = discoveryState.message,
                            icon = Icons.Rounded.Podcasts,
                            actionLabel = "Reintentar",
                            onActionClick = { onSearchPodcasts(searchQuery.ifBlank { "tecnología" }) }
                        )
                    }
                    is AsyncLoadState.Success -> {
                        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                            item { InkSectionHeader(title = "Directorio abierto RSS") }
                            items(discoveryState.data, key = { it.feedUrl }) { result ->
                                val isSub = result.feedUrl in subscribedUrls
                                Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
                                    InkCard(
                                        emphasized = isSub,
                                        onClick = {
                                            if (isSub) onOpenPodcastDetail(result.feedUrl)
                                            else onSubscribeRss(result.feedUrl)
                                        }
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            InkMediaArtwork(
                                                url = result.artworkUrl,
                                                fallbackIcon = Icons.Rounded.Podcasts,
                                                size = 54.dp
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                if (result.genre.isNotBlank()) {
                                                    InkBadge(text = result.genre, inverted = false)
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                }
                                                Text(
                                                    text = result.title,
                                                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${result.author} • ${result.trackCount} eps",
                                                    style = InkTheme.typography.caption,
                                                    color = colors.inkMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            InkIconButton(
                                                icon = if (isSub) Icons.Rounded.Check else Icons.Rounded.Add,
                                                contentDescription = if (isSub) "Abrir podcast" else "Suscribirse",
                                                inverted = isSub,
                                                onClick = {
                                                    if (isSub) onOpenPodcastDetail(result.feedUrl)
                                                    else onSubscribeRss(result.feedUrl)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRssDialog) {
        var rssUrl by remember { mutableStateOf("") }
        InkDialog(
            title = "Suscribir por URL RSS",
            onDismissRequest = { showAddRssDialog = false },
            dismissText = "Cancelar",
            confirmText = "Suscribir",
            onConfirm = {
                onSubscribeRss(rssUrl)
                showAddRssDialog = false
            }
        ) {
            Text(
                text = "Pega cualquier enlace RSS 2.0, Atom o compatible con Podcasting 2.0 (capítulos y transcripciones).",
                style = InkTheme.typography.subtitle
            )
            Spacer(modifier = Modifier.height(10.dp))
            InkSearchBar(
                query = rssUrl,
                onQueryChange = { rssUrl = it },
                placeholder = "https://ejemplo.com/feed.xml"
            )
        }
    }
}

@Composable
fun PodcastEpisodeCard(
    episode: EpisodeEntity,
    isPlayingHere: Boolean,
    showArchiveButton: Boolean,
    onPlay: () -> Unit,
    onEnqueue: () -> Unit,
    onDownload: () -> Unit,
    onDeleteDownload: () -> Unit,
    onArchive: () -> Unit
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors
    val progress = if (episode.durationMs > 0) (episode.positionMs.toFloat() / episode.durationMs).coerceIn(0f, 1f) else 0f

    Column(modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 5.dp)) {
        InkCard(
            emphasized = isPlayingHere,
            onClick = onPlay
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                InkMediaArtwork(
                    url = episode.artworkUrl,
                    fallbackIcon = Icons.Rounded.Podcasts,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (episode.downloadStatus == "COMPLETED") {
                            InkBadge(text = "OFFLINE", inverted = true)
                        } else if (episode.downloadStatus == "DOWNLOADING") {
                            InkBadge(text = "DL ${episode.downloadProgress}%", inverted = false)
                        }
                        if (!episode.chaptersUrl.isNullOrBlank() || !episode.embeddedChaptersJson.isNullOrBlank()) {
                            InkBadge(text = "CAPÍTULOS", inverted = false)
                        }
                        if (!episode.transcriptUrl.isNullOrBlank()) {
                            InkBadge(text = "TRANSCRIP.", inverted = false)
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = episode.title,
                        style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                        color = if (episode.isPlayed) colors.inkMuted else colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${episode.podcastTitle} • ${formatDurationMs(episode.durationMs)}",
                        style = InkTheme.typography.caption,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (progress > 0f && !episode.isPlayed) {
                Spacer(modifier = Modifier.height(8.dp))
                InkProgressBar(progress = progress)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showArchiveButton) {
                    InkIconButton(
                        icon = Icons.Rounded.DoneAll,
                        contentDescription = "Archivar de bandeja",
                        bordered = false,
                        onClick = onArchive
                    )
                }
                InkIconButton(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    contentDescription = "Añadir a la cola",
                    bordered = false,
                    onClick = onEnqueue
                )
                if (episode.downloadStatus == "COMPLETED") {
                    InkIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar descarga",
                        bordered = false,
                        onClick = onDeleteDownload
                    )
                } else {
                    InkIconButton(
                        icon = if (episode.downloadStatus == "DOWNLOADING") Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        contentDescription = "Descargar offline",
                        bordered = false,
                        onClick = onDownload
                    )
                }
                InkIconButton(
                    icon = Icons.Rounded.PlayArrow,
                    contentDescription = "Reproducir episodio",
                    inverted = true,
                    onClick = onPlay
                )
            }
        }
    }
}
