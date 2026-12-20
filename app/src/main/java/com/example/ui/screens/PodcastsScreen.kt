package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.designsystem.InkBottomSheetFrame
import com.example.designsystem.InkCompactTag
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkHairlineDivider
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkListRow
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkSourceSelector
import com.example.designsystem.InkTheme
import com.example.designsystem.InkUnderlineTabs
import com.example.ui.components.InkListSkeleton
import com.example.ui.components.InkMediaArtwork
import com.example.ui.components.InkProgressBar
import com.example.ui.components.formatDurationMs
import com.example.ui.viewmodel.AsyncLoadState
import kotlinx.coroutines.launch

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
    fullEpisodeTitles: Boolean,
    subscriptions: List<PodcastEntity>,
    inboxEpisodes: List<EpisodeEntity>,
    downloadedEpisodes: List<EpisodeEntity>,
    discoveryState: AsyncLoadState<List<PodcastSearchResult>>,
    activeMediaId: String?,
    noteCounts: Map<String, Int> = emptyMap(),
    isBusy: Boolean,
    onSearchPodcasts: (String, PodcastDirectorySource) -> Unit,
    onSubscribeRss: (String) -> Unit,
    onRefreshAll: () -> Unit,
    onOpenPodcastDetail: (String) -> Unit,
    onPlayEpisode: (EpisodeEntity) -> Unit,
    onEnqueueEpisode: (EpisodeEntity, Boolean) -> Unit,
    onDownloadEpisode: (EpisodeEntity) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onExportEpisode: (EpisodeEntity) -> Unit,
    onToggleEpisodePlayed: (EpisodeEntity) -> Unit,
    onMarkInboxPlayed: (String) -> Unit,
    onArchiveInbox: (String) -> Unit,
    onBatchMarkPlayed: (List<String>, Boolean, Boolean) -> Unit,
    onBatchArchive: (List<String>) -> Unit,
    onBatchEnqueue: (List<EpisodeEntity>) -> Unit,
    onBatchDownload: (List<EpisodeEntity>) -> Unit,
    onBatchDeleteDownloads: (List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val scope = rememberCoroutineScope()
    val initialIndex = remember(defaultSection) {
        PodcastTabMode.entries.indexOf(
            when (defaultSection) {
                PodcastDefaultSection.INBOX -> PodcastTabMode.INBOX
                PodcastDefaultSection.SUBS -> PodcastTabMode.SUBS
                PodcastDefaultSection.DOWNLOADS -> PodcastTabMode.DOWNLOADS
                PodcastDefaultSection.DISCOVER -> PodcastTabMode.DISCOVER
            }
        ).coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(initialPage = initialIndex) { PodcastTabMode.entries.size }
    LaunchedEffect(initialIndex) {
        if (pagerState.currentPage != initialIndex) {
            pagerState.scrollToPage(initialIndex)
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedGuids by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedGuids.isNotEmpty()

    LaunchedEffect(pagerState.currentPage) {
        selectedGuids = emptySet()
    }

    BackHandler(enabled = selectionMode) {
        selectedGuids = emptySet()
    }

    val toggleSelect: (String) -> Unit = { guid ->
        selectedGuids = if (guid in selectedGuids) selectedGuids - guid else selectedGuids + guid
    }

    val subscribedUrls = remember(subscriptions) { subscriptions.map { it.feedUrl }.toSet() }

    val tabLabels = remember(inboxEpisodes.size, subscriptions.size, downloadedEpisodes.size) {
        PodcastTabMode.entries.map { mode ->
            val suffix = when (mode) {
                PodcastTabMode.INBOX -> if (inboxEpisodes.isNotEmpty()) " (${inboxEpisodes.size})" else ""
                PodcastTabMode.SUBS -> if (subscriptions.isNotEmpty()) " (${subscriptions.size})" else ""
                PodcastTabMode.DOWNLOADS -> if (downloadedEpisodes.isNotEmpty()) " (${downloadedEpisodes.size})" else ""
                PodcastTabMode.DISCOVER -> ""
            }
            "${mode.label}$suffix"
        }
    }

    Column(modifier = modifier.fillMaxSize().testTag("podcasts_screen")) {
        InkUnderlineTabs(
            tabs = tabLabels,
            selectedIndex = pagerState.currentPage,
            onSelect = { idx -> scope.launch { pagerState.animateScrollToPage(idx) } },
            trailing = {
                InkIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Actualizar todos los feeds",
                    bordered = false,
                    enabled = !isBusy,
                    onClick = onRefreshAll,
                    modifier = Modifier.testTag("podcast_refresh_btn")
                )
            }
        )

        // Only the tab bar scrolls horizontally; body swipe is disabled so episode swipe gestures never conflict
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = false,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            when (PodcastTabMode.entries[page]) {
                PodcastTabMode.INBOX -> {
                    val inboxPullState = rememberPullToRefreshState()
                    val selectedInboxList = remember(inboxEpisodes, selectedGuids) {
                        inboxEpisodes.filter { it.guid in selectedGuids }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (selectionMode && pagerState.currentPage == page) {
                            EpisodeMultiSelectBar(
                                selectedCount = selectedInboxList.size,
                                totalCount = inboxEpisodes.size,
                                showArchive = true,
                                showMarkUnplayed = false,
                                hasDownloadedSelected = selectedInboxList.any { it.downloadStatus == "COMPLETED" },
                                onSelectAllToggle = {
                                    selectedGuids = if (selectedInboxList.size == inboxEpisodes.size) {
                                        emptySet()
                                    } else {
                                        inboxEpisodes.map { it.guid }.toSet()
                                    }
                                },
                                onClear = { selectedGuids = emptySet() },
                                onMarkPlayed = {
                                    onBatchMarkPlayed(selectedInboxList.map { it.guid }, true, true)
                                    selectedGuids = emptySet()
                                },
                                onMarkUnplayed = {
                                    onBatchMarkPlayed(selectedInboxList.map { it.guid }, false, false)
                                    selectedGuids = emptySet()
                                },
                                onEnqueue = {
                                    onBatchEnqueue(selectedInboxList)
                                    selectedGuids = emptySet()
                                },
                                onDownload = {
                                    onBatchDownload(selectedInboxList)
                                    selectedGuids = emptySet()
                                },
                                onDeleteDownloads = {
                                    onBatchDeleteDownloads(selectedInboxList.filter { it.downloadStatus == "COMPLETED" }.map { it.guid })
                                    selectedGuids = emptySet()
                                },
                                onArchive = {
                                    onBatchArchive(selectedInboxList.map { it.guid })
                                    selectedGuids = emptySet()
                                }
                            )
                        }
                        PullToRefreshBox(
                            isRefreshing = isBusy,
                            onRefresh = onRefreshAll,
                            state = inboxPullState,
                            indicator = {
                                PullToRefreshDefaults.Indicator(
                                    state = inboxPullState,
                                    isRefreshing = isBusy,
                                    containerColor = colors.ink,
                                    color = colors.paper,
                                    modifier = Modifier.align(Alignment.TopCenter)
                                )
                            },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            if (inboxEpisodes.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    InkEmptyState(
                                        title = "Bandeja de entrada al día",
                                        subtitle = if (subscriptions.isEmpty()) {
                                            "Suscríbete a un podcast por RSS, explora el directorio o importa tu OPML de AntennaPod."
                                        } else {
                                            "No hay episodios nuevos pendientes. Desliza hacia abajo para actualizar tus feeds."
                                        },
                                        icon = Icons.Rounded.Podcasts,
                                        actionLabel = if (subscriptions.isEmpty()) "Descubrir podcasts" else "Actualizar feeds",
                                        onActionClick = {
                                            if (subscriptions.isEmpty()) {
                                                scope.launch { pagerState.animateScrollToPage(PodcastTabMode.entries.indexOf(PodcastTabMode.DISCOVER)) }
                                            } else {
                                                onRefreshAll()
                                            }
                                        }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 24.dp)
                                ) {
                                    item { InkSectionHeader(title = "Bandeja estilo AntennaPod") }
                                    items(inboxEpisodes, key = { it.guid }) { ep ->
                                        val isSelected = ep.guid in selectedGuids
                                        val swipeEnabled = !selectionMode && (
                                            inboxSwipeRightAction != InboxSwipeAction.NONE ||
                                                inboxSwipeLeftAction != InboxSwipeAction.NONE
                                            )
                                        if (swipeEnabled) {
                                            val dismissState = rememberSwipeToDismissBoxState(
                                                confirmValueChange = { value ->
                                                    val action = when (value) {
                                                        SwipeToDismissBoxValue.StartToEnd -> inboxSwipeRightAction
                                                        SwipeToDismissBoxValue.EndToStart -> inboxSwipeLeftAction
                                                        SwipeToDismissBoxValue.Settled -> InboxSwipeAction.NONE
                                                    }
                                                    when (action) {
                                                        InboxSwipeAction.QUEUE -> onEnqueueEpisode(ep, false)
                                                        InboxSwipeAction.DOWNLOAD -> onDownloadEpisode(ep)
                                                        InboxSwipeAction.ARCHIVE -> onArchiveInbox(ep.guid)
                                                        InboxSwipeAction.MARK_PLAYED -> onMarkInboxPlayed(ep.guid)
                                                        InboxSwipeAction.NONE -> Unit
                                                    }
                                                    // Always return false so the row never locks into the swiped state when Undo restores it
                                                    false
                                                }
                                            )
                                            LaunchedEffect(ep.guid, inboxEpisodes.size) {
                                                if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
                                                    dismissState.reset()
                                                }
                                            }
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
                                                        InboxSwipeAction.MARK_PLAYED -> Icons.Rounded.CheckCircleOutline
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
                                                        fullTitle = fullEpisodeTitles,
                                                        noteCount = noteCounts[ep.guid] ?: 0,
                                                        selectionMode = selectionMode,
                                                        isSelected = isSelected,
                                                        onToggleSelect = { toggleSelect(ep.guid) },
                                                        onStartMultiSelect = { selectedGuids = selectedGuids + ep.guid },
                                                        onPlay = { onPlayEpisode(ep) },
                                                        onEnqueue = { onEnqueueEpisode(ep, false) },
                                                        onEnqueueNext = { onEnqueueEpisode(ep, true) },
                                                        onDownload = { onDownloadEpisode(ep) },
                                                        onDeleteDownload = { onDeleteDownload(ep.guid) },
                                                        onExport = { onExportEpisode(ep) },
                                                        onTogglePlayed = { onToggleEpisodePlayed(ep) },
                                                        onOpenPodcast = { onOpenPodcastDetail(ep.podcastFeedUrl) },
                                                        onArchive = { onArchiveInbox(ep.guid) }
                                                    )
                                                }
                                            }
                                        } else {
                                            PodcastEpisodeCard(
                                                episode = ep,
                                                isPlayingHere = ep.guid == activeMediaId,
                                                showArchiveButton = true,
                                                fullTitle = fullEpisodeTitles,
                                                noteCount = noteCounts[ep.guid] ?: 0,
                                                selectionMode = selectionMode,
                                                isSelected = isSelected,
                                                onToggleSelect = { toggleSelect(ep.guid) },
                                                onStartMultiSelect = { selectedGuids = selectedGuids + ep.guid },
                                                onPlay = { onPlayEpisode(ep) },
                                                onEnqueue = { onEnqueueEpisode(ep, false) },
                                                onEnqueueNext = { onEnqueueEpisode(ep, true) },
                                                onDownload = { onDownloadEpisode(ep) },
                                                onDeleteDownload = { onDeleteDownload(ep.guid) },
                                                onExport = { onExportEpisode(ep) },
                                                onTogglePlayed = { onToggleEpisodePlayed(ep) },
                                                onOpenPodcast = { onOpenPodcastDetail(ep.podcastFeedUrl) },
                                                onArchive = { onArchiveInbox(ep.guid) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                PodcastTabMode.SUBS -> {
                    val subsPullState = rememberPullToRefreshState()
                    PullToRefreshBox(
                        isRefreshing = isBusy,
                        onRefresh = onRefreshAll,
                        state = subsPullState,
                        indicator = {
                            PullToRefreshDefaults.Indicator(
                                state = subsPullState,
                                isRefreshing = isBusy,
                                containerColor = colors.ink,
                                color = colors.paper,
                                modifier = Modifier.align(Alignment.TopCenter)
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (subscriptions.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.Center
                            ) {
                                InkEmptyState(
                                    title = "Sin suscripciones",
                                    subtitle = "Añade feeds RSS abiertos o importa un archivo .opml para empezar.",
                                    icon = Icons.Rounded.Podcasts,
                                    actionLabel = "Explorar directorio",
                                    onActionClick = {
                                        scope.launch { pagerState.animateScrollToPage(PodcastTabMode.entries.indexOf(PodcastTabMode.DISCOVER)) }
                                    }
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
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
                }

                PodcastTabMode.DOWNLOADS -> {
                    val selectedDownloads = remember(downloadedEpisodes, selectedGuids) {
                        downloadedEpisodes.filter { it.guid in selectedGuids }
                    }
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (selectionMode && pagerState.currentPage == page) {
                            EpisodeMultiSelectBar(
                                selectedCount = selectedDownloads.size,
                                totalCount = downloadedEpisodes.size,
                                showArchive = false,
                                showMarkUnplayed = true,
                                hasDownloadedSelected = selectedDownloads.isNotEmpty(),
                                onSelectAllToggle = {
                                    selectedGuids = if (selectedDownloads.size == downloadedEpisodes.size) {
                                        emptySet()
                                    } else {
                                        downloadedEpisodes.map { it.guid }.toSet()
                                    }
                                },
                                onClear = { selectedGuids = emptySet() },
                                onMarkPlayed = {
                                    onBatchMarkPlayed(selectedDownloads.map { it.guid }, true, false)
                                    selectedGuids = emptySet()
                                },
                                onMarkUnplayed = {
                                    onBatchMarkPlayed(selectedDownloads.map { it.guid }, false, false)
                                    selectedGuids = emptySet()
                                },
                                onEnqueue = {
                                    onBatchEnqueue(selectedDownloads)
                                    selectedGuids = emptySet()
                                },
                                onDownload = {},
                                onDeleteDownloads = {
                                    onBatchDeleteDownloads(selectedDownloads.map { it.guid })
                                    selectedGuids = emptySet()
                                },
                                onArchive = {}
                            )
                        }
                        if (downloadedEpisodes.isEmpty()) {
                            InkEmptyState(
                                title = "Sin episodios descargados",
                                subtitle = "Descarga episodios para escuchar en avión o sin cobertura; se limpian automáticamente al terminar.",
                                icon = Icons.Rounded.Download
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                item { InkSectionHeader(title = "Almacenamiento offline") }
                                items(downloadedEpisodes, key = { it.guid }) { ep ->
                                    PodcastEpisodeCard(
                                        episode = ep,
                                        isPlayingHere = ep.guid == activeMediaId,
                                        showArchiveButton = false,
                                        fullTitle = fullEpisodeTitles,
                                        noteCount = noteCounts[ep.guid] ?: 0,
                                        selectionMode = selectionMode,
                                        isSelected = ep.guid in selectedGuids,
                                        onToggleSelect = { toggleSelect(ep.guid) },
                                        onStartMultiSelect = { selectedGuids = selectedGuids + ep.guid },
                                        onPlay = { onPlayEpisode(ep) },
                                        onEnqueue = { onEnqueueEpisode(ep, false) },
                                        onEnqueueNext = { onEnqueueEpisode(ep, true) },
                                        onDownload = { onDownloadEpisode(ep) },
                                        onDeleteDownload = { onDeleteDownload(ep.guid) },
                                        onExport = { onExportEpisode(ep) },
                                        onTogglePlayed = { onToggleEpisodePlayed(ep) },
                                        onOpenPodcast = { onOpenPodcastDetail(ep.podcastFeedUrl) },
                                        onArchive = {}
                                    )
                                }
                            }
                        }
                    }
                }

                PodcastTabMode.DISCOVER -> {
                    val discoverPullState = rememberPullToRefreshState()
                    val isDiscoverRefreshing = discoveryState is AsyncLoadState.Loading
                    Column(modifier = Modifier.fillMaxSize()) {
                        InkSourceSelector(
                            prefixLabel = "Directorio",
                            options = PodcastDirectorySource.entries.map { it.label },
                            selectedIndex = PodcastDirectorySource.entries.indexOf(selectedDirectory),
                            onSelect = { idx -> onSearchPodcasts(searchQuery, PodcastDirectorySource.entries[idx]) }
                        )
                        InkSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "Buscar en ${selectedDirectory.label}...",
                            onSearch = { onSearchPodcasts(searchQuery, selectedDirectory) },
                            modifier = Modifier
                                .padding(horizontal = spacing.screenHorizontal, vertical = 4.dp)
                                .testTag("podcast_search_bar")
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(podcastTopicChips) { topic ->
                                InkCompactTag(
                                    label = topic,
                                    selected = searchQuery.equals(topic, ignoreCase = true),
                                    onClick = {
                                        searchQuery = topic
                                        onSearchPodcasts(topic, selectedDirectory)
                                    }
                                )
                            }
                        }

                        PullToRefreshBox(
                            isRefreshing = isDiscoverRefreshing,
                            onRefresh = { onSearchPodcasts(searchQuery, selectedDirectory) },
                            state = discoverPullState,
                            indicator = {
                                PullToRefreshDefaults.Indicator(
                                    state = discoverPullState,
                                    isRefreshing = isDiscoverRefreshing,
                                    containerColor = colors.ink,
                                    color = colors.paper,
                                    modifier = Modifier.align(Alignment.TopCenter)
                                )
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            when (discoveryState) {
                                is AsyncLoadState.Idle, is AsyncLoadState.Loading -> {
                                    InkListSkeleton(count = 7)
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
                                        LazyColumn(
                                            modifier = Modifier.fillMaxSize(),
                                            contentPadding = PaddingValues(bottom = 24.dp)
                                        ) {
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
        }
    }
}

@Composable
fun EpisodeMultiSelectBar(
    selectedCount: Int,
    totalCount: Int,
    showArchive: Boolean,
    showMarkUnplayed: Boolean,
    hasDownloadedSelected: Boolean,
    onSelectAllToggle: () -> Unit,
    onClear: () -> Unit,
    onMarkPlayed: () -> Unit,
    onMarkUnplayed: () -> Unit,
    onEnqueue: () -> Unit,
    onDownload: () -> Unit,
    onDeleteDownloads: () -> Unit,
    onArchive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = InkTheme.colors
    val spacing = InkTheme.spacing
    val allSelected = selectedCount >= totalCount && totalCount > 0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.ink)
            .padding(top = 4.dp, bottom = 8.dp)
            .testTag("episode_multiselect_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal - 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            InkIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Salir de selección múltiple",
                bordered = false,
                inverted = true,
                onClick = onClear
            )
            Text(
                text = "$selectedCount seleccionados",
                style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                color = colors.paper,
                modifier = Modifier.weight(1f)
            )
            InkIconButton(
                icon = Icons.Rounded.SelectAll,
                contentDescription = if (allSelected) "Deseleccionar todos" else "Seleccionar todos",
                bordered = false,
                inverted = true,
                onClick = onSelectAllToggle,
                modifier = Modifier.testTag("multiselect_all_btn")
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = spacing.screenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                MultiSelectActionChip(
                    label = "Escuchado",
                    icon = Icons.Rounded.CheckCircleOutline,
                    onClick = onMarkPlayed,
                    testTagName = "batch_mark_played_btn"
                )
            }
            if (showMarkUnplayed) {
                item {
                    MultiSelectActionChip(
                        label = "Sin escuchar",
                        icon = Icons.Rounded.RadioButtonUnchecked,
                        onClick = onMarkUnplayed,
                        testTagName = "batch_mark_unplayed_btn"
                    )
                }
            }
            if (showArchive) {
                item {
                    MultiSelectActionChip(
                        label = "Archivar",
                        icon = Icons.Rounded.DoneAll,
                        onClick = onArchive,
                        testTagName = "batch_archive_btn"
                    )
                }
            }
            item {
                MultiSelectActionChip(
                    label = "Encolar",
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    onClick = onEnqueue,
                    testTagName = "batch_enqueue_btn"
                )
            }
            if (!hasDownloadedSelected) {
                item {
                    MultiSelectActionChip(
                        label = "Descargar",
                        icon = Icons.Rounded.Download,
                        onClick = onDownload,
                        testTagName = "batch_download_btn"
                    )
                }
            } else {
                item {
                    MultiSelectActionChip(
                        label = "Borrar descarga",
                        icon = Icons.Rounded.DeleteOutline,
                        onClick = onDeleteDownloads,
                        testTagName = "batch_delete_dl_btn"
                    )
                }
            }
        }
    }
}

@Composable
private fun MultiSelectActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTagName: String
) {
    val colors = InkTheme.colors
    val shape = InkTheme.shapes.control(roundedRadius = 10.dp, pillRadius = 50.dp)
    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(colors.paper, shape)
            .border(1.dp, colors.paper, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = colors.ink,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = InkTheme.typography.button.copy(fontWeight = FontWeight.Bold),
            color = colors.ink,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PodcastEpisodeCard(
    episode: EpisodeEntity,
    isPlayingHere: Boolean,
    showArchiveButton: Boolean,
    fullTitle: Boolean = false,
    noteCount: Int = 0,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onStartMultiSelect: () -> Unit = {},
    onPlay: () -> Unit,
    onEnqueue: () -> Unit,
    onEnqueueNext: () -> Unit = onEnqueue,
    onDownload: () -> Unit,
    onDeleteDownload: () -> Unit,
    onExport: () -> Unit = {},
    onTogglePlayed: () -> Unit = {},
    onOpenPodcast: (() -> Unit)? = null,
    onArchive: () -> Unit
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors
    val haptic = LocalHapticFeedback.current
    val progress = if (episode.durationMs > 0) (episode.positionMs.toFloat() / episode.durationMs).coerceIn(0f, 1f) else 0f
    var showActionsSheet by remember(episode.guid) { mutableStateOf(false) }

    val isDownloaded = episode.downloadStatus == "COMPLETED"
    val isDownloading = episode.downloadStatus == "DOWNLOADING" || episode.downloadStatus == "QUEUED"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) colors.ink.copy(alpha = 0.08f) else colors.paper)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (selectionMode) onToggleSelect() else onPlay()
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (selectionMode) onToggleSelect() else onStartMultiSelect()
                    }
                )
                .padding(
                    start = if (isPlayingHere && !selectionMode) 0.dp else spacing.screenHorizontal,
                    end = (spacing.screenHorizontal - 10.dp).coerceAtLeast(6.dp),
                    top = 12.dp,
                    bottom = 12.dp
                )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Seleccionado" else "No seleccionado",
                        tint = colors.ink,
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .size(24.dp)
                    )
                } else if (isPlayingHere) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(52.dp)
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
                        noteCount > 0 ||
                        isDownloaded ||
                        isDownloading ||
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
                            if (noteCount > 0) {
                                InkBadge(
                                    text = if (noteCount == 1) "1 NOTA" else "$noteCount NOTAS",
                                    inverted = true
                                )
                            }
                            if (isDownloaded) {
                                InkBadge(text = "OFFLINE", inverted = false)
                            } else if (episode.downloadStatus == "DOWNLOADING") {
                                InkBadge(text = "DL ${episode.downloadProgress}%", inverted = false)
                            } else if (episode.downloadStatus == "QUEUED") {
                                InkBadge(text = "COLA DL", inverted = false)
                            }
                            if (!episode.chaptersUrl.isNullOrBlank() || !episode.embeddedChaptersJson.isNullOrBlank()) {
                                InkBadge(text = "CAP", inverted = false)
                            }
                            if (!episode.transcriptUrl.isNullOrBlank()) {
                                InkBadge(text = "TXT", inverted = false)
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
                        maxLines = if (fullTitle) Int.MAX_VALUE else 2,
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
                if (!selectionMode) {
                    Spacer(modifier = Modifier.width(4.dp))
                    InkIconButton(
                        icon = if (isDownloaded || isDownloading) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        contentDescription = if (isDownloaded) "Descargado offline (toca para borrar)" else "Descargar offline",
                        bordered = false,
                        onClick = {
                            if (isDownloaded) onDeleteDownload() else onDownload()
                        },
                        modifier = Modifier.testTag("episode_download_btn_${episode.guid.hashCode()}")
                    )
                    InkIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "Más acciones del episodio",
                        bordered = false,
                        onClick = { showActionsSheet = true },
                        modifier = Modifier.testTag("episode_more_btn_${episode.guid.hashCode()}")
                    )
                }
            }
            if (progress > 0f && !episode.isPlayed) {
                Spacer(modifier = Modifier.height(8.dp))
                InkProgressBar(
                    progress = progress,
                    modifier = Modifier.padding(
                        start = if (isPlayingHere && !selectionMode) spacing.screenHorizontal else 0.dp,
                        end = 10.dp
                    )
                )
            }
        }
        InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
    }

    if (showActionsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showActionsSheet = false },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            contentColor = colors.ink,
            shape = RectangleShape,
            dragHandle = null
        ) {
            InkBottomSheetFrame(title = "Episodio") {
                Text(
                    text = episode.title,
                    style = InkTheme.typography.body.copy(fontWeight = FontWeight.Bold),
                    color = colors.ink,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                if (episode.podcastTitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${episode.podcastTitle} • ${formatDurationMs(episode.durationMs)}",
                        style = InkTheme.typography.caption,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                InkHairlineDivider()
                Spacer(modifier = Modifier.height(4.dp))

                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    InkListRow(
                        title = if (isPlayingHere) "Reproduciendo ahora" else "Reproducir ahora",
                        leadingIcon = if (isPlayingHere) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        horizontalPadding = 0.dp,
                        onClick = {
                            showActionsSheet = false
                            onPlay()
                        }
                    )
                    InkListRow(
                        title = "Reproducir siguiente",
                        leadingIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                        horizontalPadding = 0.dp,
                        onClick = {
                            showActionsSheet = false
                            onEnqueueNext()
                        }
                    )
                    InkListRow(
                        title = "Añadir al final de la cola",
                        leadingIcon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        horizontalPadding = 0.dp,
                        onClick = {
                            showActionsSheet = false
                            onEnqueue()
                        }
                    )
                    InkListRow(
                        title = if (isDownloaded) "Eliminar descarga offline" else "Descargar para escuchar offline",
                        leadingIcon = if (isDownloaded) Icons.Rounded.DeleteOutline else Icons.Rounded.Download,
                        horizontalPadding = 0.dp,
                        onClick = {
                            showActionsSheet = false
                            if (isDownloaded) onDeleteDownload() else onDownload()
                        }
                    )
                    InkListRow(
                        title = "Exportar archivo de audio",
                        leadingIcon = Icons.Rounded.IosShare,
                        horizontalPadding = 0.dp,
                        onClick = {
                            showActionsSheet = false
                            onExport()
                        }
                    )
                    InkListRow(
                        title = if (episode.isPlayed) "Marcar como sin escuchar" else "Marcar como escuchado",
                        leadingIcon = if (episode.isPlayed) Icons.Rounded.RadioButtonUnchecked else Icons.Rounded.CheckCircleOutline,
                        horizontalPadding = 0.dp,
                        onClick = {
                            showActionsSheet = false
                            onTogglePlayed()
                        }
                    )
                    if (showArchiveButton) {
                        InkListRow(
                            title = "Archivar de la bandeja",
                            leadingIcon = Icons.Rounded.DoneAll,
                            horizontalPadding = 0.dp,
                            onClick = {
                                showActionsSheet = false
                                onArchive()
                            }
                        )
                    }
                    InkListRow(
                        title = "Seleccionar varios episodios",
                        leadingIcon = Icons.Rounded.SelectAll,
                        horizontalPadding = 0.dp,
                        onClick = {
                            showActionsSheet = false
                            onStartMultiSelect()
                        }
                    )
                    if (onOpenPodcast != null && episode.podcastFeedUrl.isNotBlank()) {
                        InkListRow(
                            title = "Ir al podcast",
                            leadingIcon = Icons.Rounded.Podcasts,
                            horizontalPadding = 0.dp,
                            onClick = {
                                showActionsSheet = false
                                onOpenPodcast()
                            }
                        )
                    }
                }
            }
        }
    }
}
