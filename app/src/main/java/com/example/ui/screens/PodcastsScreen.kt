package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import com.example.data.model.InboxSwipeAction
import com.example.data.model.PodcastDefaultSection
import com.example.data.model.PodcastDirectorySource
import com.example.data.model.PodcastSearchResult
import com.example.designsystem.InkBadge
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkHairlineDivider
import com.example.designsystem.InkIconButton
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodcastsScreen(
    defaultSection: PodcastDefaultSection,
    selectedDirectory: PodcastDirectorySource,
    inboxSwipeRightAction: InboxSwipeAction,
    inboxSwipeLeftAction: InboxSwipeAction,
    subscriptions: List<PodcastEntity>,
    inboxEpisodes: List<EpisodeEntity>,
    downloadedEpisodes: List<EpisodeEntity>,
    discoveryState: AsyncLoadState<List<PodcastSearchResult>>,
    activeMediaId: String?,
    isBusy: Boolean,
    onSearchPodcasts: (String, PodcastDirectorySource) -> Unit,
    onSubscribeRss: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onOpenPodcastDetail: (String) -> Unit,
    onPlayEpisode: (EpisodeEntity) -> Unit,
    onEnqueueEpisode: (EpisodeEntity, Boolean) -> Unit,
    onDownloadEpisode: (EpisodeEntity) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onArchiveInbox: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val initialMode = remember(defaultSection) {
        when (defaultSection) {
            PodcastDefaultSection.INBOX -> PodcastTabMode.INBOX
            PodcastDefaultSection.SUBS -> PodcastTabMode.SUBS
            PodcastDefaultSection.DOWNLOADS -> PodcastTabMode.DOWNLOADS
            PodcastDefaultSection.DISCOVER -> PodcastTabMode.DISCOVER
        }
    }
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    var searchQuery by remember { mutableStateOf("") }

    val subscribedUrls = remember(subscriptions) { subscriptions.map { it.feedUrl }.toSet() }

    Column(modifier = modifier.fillMaxSize().testTag("podcasts_screen")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacing.screenHorizontal, end = spacing.screenHorizontal - 8.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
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
            Spacer(modifier = Modifier.width(4.dp))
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
                            val swipeEnabled = inboxSwipeRightAction != InboxSwipeAction.NONE ||
                                inboxSwipeLeftAction != InboxSwipeAction.NONE
                            if (swipeEnabled) {
                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        val action = when (value) {
                                            SwipeToDismissBoxValue.StartToEnd -> inboxSwipeRightAction
                                            SwipeToDismissBoxValue.EndToStart -> inboxSwipeLeftAction
                                            SwipeToDismissBoxValue.Settled -> InboxSwipeAction.NONE
                                        }
                                        when (action) {
                                            InboxSwipeAction.QUEUE -> {
                                                onEnqueueEpisode(ep, false)
                                                false
                                            }
                                            InboxSwipeAction.DOWNLOAD -> {
                                                onDownloadEpisode(ep)
                                                false
                                            }
                                            InboxSwipeAction.ARCHIVE -> {
                                                onArchiveInbox(ep.guid)
                                                true
                                            }
                                            InboxSwipeAction.NONE -> false
                                        }
                                    }
                                )
                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = inboxSwipeRightAction != InboxSwipeAction.NONE,
                                    enableDismissFromEndToStart = inboxSwipeLeftAction != InboxSwipeAction.NONE,
                                    backgroundContent = {
                                        val dir = dismissState.dismissDirection
                                        val action = when (dir) {
                                            SwipeToDismissBoxValue.StartToEnd -> inboxSwipeRightAction
                                            SwipeToDismissBoxValue.EndToStart -> inboxSwipeLeftAction
                                            SwipeToDismissBoxValue.Settled -> InboxSwipeAction.NONE
                                        }
                                        val align = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                                        val icon = when (action) {
                                            InboxSwipeAction.QUEUE -> Icons.AutoMirrored.Rounded.PlaylistAdd
                                            InboxSwipeAction.ARCHIVE -> Icons.Rounded.DoneAll
                                            InboxSwipeAction.DOWNLOAD -> Icons.Rounded.Download
                                            InboxSwipeAction.NONE -> Icons.Rounded.DoneAll
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(if (action == InboxSwipeAction.NONE) colors.paper else colors.ink)
                                                .padding(horizontal = 24.dp),
                                            contentAlignment = align
                                        ) {
                                            if (action != InboxSwipeAction.NONE) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = action.label,
                                                        tint = colors.paper,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                    Text(
                                                        text = action.label.uppercase(),
                                                        style = InkTheme.typography.button.copy(fontWeight = FontWeight.Bold),
                                                        color = colors.paper
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) {
                                    Box(modifier = Modifier.background(colors.paper)) {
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
                            } else {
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
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenPodcastDetail(pod.feedUrl) }
                                        .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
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
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (pod.preferredSpeed != null || pod.autoDownload) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                if (pod.preferredSpeed != null) {
                                                    InkBadge(text = "${pod.preferredSpeed}x", inverted = false)
                                                }
                                                if (pod.autoDownload) {
                                                    InkBadge(text = "AUTO-DL", inverted = false)
                                                }
                                            }
                                        }
                                    }
                                }
                                InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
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
                LazyRow(
                    contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(PodcastDirectorySource.entries) { dir ->
                        InkFilterChip(
                            label = dir.label,
                            selected = selectedDirectory == dir,
                            onClick = { onSearchPodcasts(searchQuery, dir) },
                            modifier = Modifier.testTag("podcast_dir_${dir.name.lowercase()}")
                        )
                    }
                }
                InkSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Buscar en ${selectedDirectory.label}...",
                    onSearch = { onSearchPodcasts(searchQuery, selectedDirectory) },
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
                                onSearchPodcasts(topic, selectedDirectory)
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
                            title = "Aviso de ${selectedDirectory.label}",
                            subtitle = discoveryState.message,
                            icon = Icons.Rounded.Podcasts,
                            actionLabel = "Reintentar",
                            onActionClick = { onSearchPodcasts(searchQuery, selectedDirectory) }
                        )
                    }
                    is AsyncLoadState.Success -> {
                        if (discoveryState.data.isEmpty()) {
                            InkEmptyState(
                                title = "Sin resultados en ${selectedDirectory.label}",
                                subtitle = "Prueba con otro tema o cambia de directorio abierto arriba.",
                                icon = Icons.Rounded.Podcasts
                            )
                        } else {
                            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                                item { InkSectionHeader(title = "Directorio ${selectedDirectory.label}") }
                                items(discoveryState.data, key = { it.feedUrl }) { result ->
                                    val isSub = result.feedUrl in subscribedUrls
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    if (isSub) onOpenPodcastDetail(result.feedUrl)
                                                    else onSubscribeRss(result.feedUrl)
                                                }
                                                .padding(
                                                    start = spacing.screenHorizontal,
                                                    end = spacing.screenHorizontal - 8.dp,
                                                    top = 11.dp,
                                                    bottom = 11.dp
                                                ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            InkMediaArtwork(
                                                url = result.artworkUrl,
                                                fallbackIcon = Icons.Rounded.Podcasts,
                                                size = 52.dp
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    InkBadge(text = result.source.label.uppercase(), inverted = false)
                                                    if (result.genre.isNotBlank()) {
                                                        InkBadge(text = result.genre, inverted = false)
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = result.title,
                                                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val metaText = buildString {
                                                    append(result.author)
                                                    if (result.trackCount > 0) append(" • ${result.trackCount} eps")
                                                }
                                                Text(
                                                    text = metaText,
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
                                                bordered = !isSub,
                                                onClick = {
                                                    if (isSub) onOpenPodcastDetail(result.feedUrl)
                                                    else onSubscribeRss(result.feedUrl)
                                                }
                                            )
                                        }
                                        InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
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

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onPlay)
                .padding(
                    start = if (isPlayingHere) 0.dp else spacing.screenHorizontal,
                    end = spacing.screenHorizontal - 8.dp,
                    top = 12.dp,
                    bottom = 6.dp
                )
        ) {
            Row(verticalAlignment = Alignment.Top) {
                if (isPlayingHere) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(56.dp)
                            .background(colors.ink)
                    )
                    Spacer(modifier = Modifier.width(spacing.screenHorizontal - 4.dp))
                }
                InkMediaArtwork(
                    url = episode.artworkUrl,
                    fallbackIcon = Icons.Rounded.Podcasts,
                    size = 48.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val hasTags = isPlayingHere ||
                        episode.downloadStatus == "COMPLETED" ||
                        episode.downloadStatus == "DOWNLOADING" ||
                        !episode.chaptersUrl.isNullOrBlank() ||
                        !episode.embeddedChaptersJson.isNullOrBlank() ||
                        !episode.transcriptUrl.isNullOrBlank()
                    if (hasTags) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isPlayingHere) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "Reproduciendo",
                                    tint = colors.ink,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "SONANDO",
                                    style = InkTheme.typography.badge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.ink
                                )
                            }
                            if (episode.downloadStatus == "COMPLETED") {
                                InkBadge(text = "OFFLINE", inverted = false)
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
                        Spacer(modifier = Modifier.height(3.dp))
                    }
                    Text(
                        text = episode.title,
                        style = InkTheme.typography.body.copy(
                            fontWeight = if (isPlayingHere) FontWeight.ExtraBold else FontWeight.SemiBold
                        ),
                        color = if (episode.isPlayed) colors.inkMuted else colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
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
                InkProgressBar(
                    progress = progress,
                    modifier = Modifier.padding(
                        start = if (isPlayingHere) spacing.screenHorizontal else 0.dp,
                        end = 8.dp
                    )
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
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
                    icon = if (isPlayingHere) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                    contentDescription = "Reproducir episodio",
                    bordered = false,
                    onClick = onPlay
                )
            }
        }
        InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
    }
}
