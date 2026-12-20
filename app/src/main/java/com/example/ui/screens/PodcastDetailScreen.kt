package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.EpisodeEntity
import com.example.data.local.PodcastEntity
import com.example.data.remote.RssAndOpmlParser
import com.example.designsystem.InkCompactTag
import com.example.designsystem.InkDialog
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkHairlineDivider
import com.example.designsystem.InkIconButton
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkScreenScaffold
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkSwitchRow
import com.example.designsystem.InkTheme
import com.example.ui.components.InkMediaArtwork
import java.util.Locale

private enum class EpisodeDetailFilter { ALL, UNPLAYED, DOWNLOADED, WITH_NOTES }

@Composable
fun PodcastDetailScreen(
    podcast: PodcastEntity?,
    episodes: List<EpisodeEntity>,
    activeMediaId: String?,
    fullEpisodeTitles: Boolean,
    noteCounts: Map<String, Int> = emptyMap(),
    onBack: () -> Unit,
    onPlayEpisode: (EpisodeEntity) -> Unit,
    onEnqueueEpisode: (EpisodeEntity, Boolean) -> Unit,
    onDownloadEpisode: (EpisodeEntity) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onExportEpisode: (EpisodeEntity) -> Unit,
    onToggleEpisodePlayed: (EpisodeEntity) -> Unit,
    onBatchMarkPlayed: (List<String>, Boolean) -> Unit,
    onBatchEnqueue: (List<EpisodeEntity>) -> Unit,
    onBatchDownload: (List<EpisodeEntity>) -> Unit,
    onBatchDeleteDownloads: (List<String>) -> Unit,
    onUpdateSettings: (Float?, Int, Boolean, Boolean) -> Unit,
    onUnsubscribe: () -> Unit
) {
    val spacing = InkTheme.spacing
    val colors = InkTheme.colors
    var filterMode by remember { mutableStateOf(EpisodeDetailFilter.ALL) }
    var sortOldestFirst by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    LaunchedEffect(searchQuery) {
        if (searchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(180)
            debouncedQuery = searchQuery
        }
    }
    var expandDescription by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var selectedGuids by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedGuids.isNotEmpty()

    BackHandler(enabled = selectionMode) {
        selectedGuids = emptySet()
    }

    val unplayedCount = remember(episodes) { episodes.count { !it.isPlayed } }
    val downloadedCount = remember(episodes) { episodes.count { it.downloadStatus == "COMPLETED" } }
    val withNotesCount = remember(episodes, noteCounts) {
        episodes.count { (noteCounts[it.guid] ?: 0) > 0 }
    }

    val filtered = remember(episodes, filterMode, sortOldestFirst, debouncedQuery, noteCounts) {
        val base = when (filterMode) {
            EpisodeDetailFilter.ALL -> episodes
            EpisodeDetailFilter.UNPLAYED -> episodes.filter { !it.isPlayed }
            EpisodeDetailFilter.DOWNLOADED -> episodes.filter { it.downloadStatus == "COMPLETED" }
            EpisodeDetailFilter.WITH_NOTES -> episodes.filter { (noteCounts[it.guid] ?: 0) > 0 }
        }.let { list ->
            val q = debouncedQuery.trim()
            if (q.isBlank()) list
            else list.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.descriptionHtml.contains(q, ignoreCase = true)
            }
        }
        if (sortOldestFirst) base.sortedBy { it.publishedAt } else base.sortedByDescending { it.publishedAt }
    }

    InkScreenScaffold(
        topBar = {
            InkPageHeader(
                title = podcast?.title ?: "Podcast",
                onBackClick = onBack,
                trailing = {
                    if (podcast != null) {
                        InkIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "Ajustes por podcast",
                            bordered = false,
                            onClick = { showSettingsDialog = true },
                            modifier = Modifier.testTag("podcast_detail_settings_btn")
                        )
                        InkIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Cancelar suscripción",
                            bordered = false,
                            onClick = {
                                onUnsubscribe()
                                onBack()
                            }
                        )
                    }
                }
            )
        }
    ) { contentModifier ->
        if (podcast == null) {
            InkEmptyState(
                title = "Podcast no encontrado",
                subtitle = "Esta suscripción ya no está en tu biblioteca.",
                icon = Icons.Rounded.Podcasts
            )
        } else {
            val selectedList = remember(filtered, selectedGuids) {
                filtered.filter { it.guid in selectedGuids }
            }
            Column(modifier = contentModifier.fillMaxSize()) {
                if (selectionMode) {
                    EpisodeMultiSelectBar(
                        selectedCount = selectedList.size,
                        totalCount = filtered.size,
                        showArchive = false,
                        showMarkUnplayed = true,
                        hasDownloadedSelected = selectedList.any { it.downloadStatus == "COMPLETED" },
                        onSelectAllToggle = {
                            selectedGuids = if (selectedList.size == filtered.size) {
                                emptySet()
                            } else {
                                filtered.map { it.guid }.toSet()
                            }
                        },
                        onClear = { selectedGuids = emptySet() },
                        onMarkPlayed = {
                            onBatchMarkPlayed(selectedList.map { it.guid }, true)
                            selectedGuids = emptySet()
                        },
                        onMarkUnplayed = {
                            onBatchMarkPlayed(selectedList.map { it.guid }, false)
                            selectedGuids = emptySet()
                        },
                        onEnqueue = {
                            onBatchEnqueue(selectedList)
                            selectedGuids = emptySet()
                        },
                        onDownload = {
                            onBatchDownload(selectedList)
                            selectedGuids = emptySet()
                        },
                        onDeleteDownloads = {
                            onBatchDeleteDownloads(selectedList.filter { it.downloadStatus == "COMPLETED" }.map { it.guid })
                            selectedGuids = emptySet()
                        },
                        onArchive = {}
                    )
                }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("podcast_detail_screen"),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                item {
                    val cleanDescription = remember(podcast.description) {
                        RssAndOpmlParser.stripHtml(podcast.description)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.screenHorizontal, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InkMediaArtwork(
                                url = podcast.artworkUrl,
                                fallbackIcon = Icons.Rounded.Podcasts,
                                size = 80.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = podcast.title,
                                    style = InkTheme.typography.title.copy(fontWeight = FontWeight.Bold)
                                )
                                if (podcast.author.isNotBlank()) {
                                    Text(
                                        text = podcast.author,
                                        style = InkTheme.typography.subtitle,
                                        color = colors.inkSecondary
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${episodes.size} episodios • Velocidad: ${podcast.preferredSpeed?.let { String.format(Locale.US, "%.2fx", it) } ?: "Global"}",
                                    style = InkTheme.typography.caption,
                                    color = colors.inkMuted
                                )
                            }
                        }
                        if (cleanDescription.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = cleanDescription,
                                style = InkTheme.typography.subtitle,
                                color = colors.inkSecondary,
                                maxLines = if (expandDescription) Int.MAX_VALUE else 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (cleanDescription.length > 130) {
                                Text(
                                    text = if (expandDescription) "Mostrar menos" else "Leer descripción completa",
                                    style = InkTheme.typography.caption.copy(fontWeight = FontWeight.Bold),
                                    color = colors.ink,
                                    modifier = Modifier
                                        .clickable { expandDescription = !expandDescription }
                                        .padding(top = 6.dp, bottom = 2.dp)
                                )
                            }
                        }
                    }
                    InkHairlineDivider(modifier = Modifier.padding(horizontal = spacing.screenHorizontal))
                }

                item {
                    InkSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Buscar episodio en este podcast...",
                        modifier = Modifier
                            .padding(horizontal = spacing.screenHorizontal, vertical = 8.dp)
                            .testTag("podcast_detail_search")
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            InkCompactTag(
                                label = "Todos (${episodes.size})",
                                selected = filterMode == EpisodeDetailFilter.ALL,
                                onClick = { filterMode = EpisodeDetailFilter.ALL }
                            )
                        }
                        item {
                            InkCompactTag(
                                label = "Sin escuchar ($unplayedCount)",
                                selected = filterMode == EpisodeDetailFilter.UNPLAYED,
                                onClick = { filterMode = EpisodeDetailFilter.UNPLAYED }
                            )
                        }
                        item {
                            InkCompactTag(
                                label = "Offline ($downloadedCount)",
                                selected = filterMode == EpisodeDetailFilter.DOWNLOADED,
                                onClick = { filterMode = EpisodeDetailFilter.DOWNLOADED }
                            )
                        }
                        if (withNotesCount > 0) {
                            item {
                                InkCompactTag(
                                    label = "Con notas ($withNotesCount)",
                                    selected = filterMode == EpisodeDetailFilter.WITH_NOTES,
                                    onClick = { filterMode = EpisodeDetailFilter.WITH_NOTES },
                                    modifier = Modifier.testTag("podcast_detail_filter_notes")
                                )
                            }
                        }
                        item {
                            InkCompactTag(
                                label = if (sortOldestFirst) "Antiguos ↑" else "Recientes ↓",
                                selected = sortOldestFirst,
                                onClick = { sortOldestFirst = !sortOldestFirst },
                                modifier = Modifier.testTag("podcast_detail_sort_btn")
                            )
                        }
                    }
                }

                item(contentType = "section_header") { InkSectionHeader(title = "Episodios (${filtered.size})") }

                items(filtered, key = { it.guid }, contentType = { "podcast_episode" }) { ep ->
                    PodcastEpisodeCard(
                        episode = ep,
                        isPlayingHere = ep.guid == activeMediaId,
                        showArchiveButton = false,
                        fullTitle = fullEpisodeTitles,
                        noteCount = noteCounts[ep.guid] ?: 0,
                        selectionMode = selectionMode,
                        isSelected = ep.guid in selectedGuids,
                        onToggleSelect = {
                            selectedGuids = if (ep.guid in selectedGuids) selectedGuids - ep.guid else selectedGuids + ep.guid
                        },
                        onStartMultiSelect = { selectedGuids = selectedGuids + ep.guid },
                        onPlay = { onPlayEpisode(ep) },
                        onEnqueue = { onEnqueueEpisode(ep, false) },
                        onEnqueueNext = { onEnqueueEpisode(ep, true) },
                        onDownload = { onDownloadEpisode(ep) },
                        onDeleteDownload = { onDeleteDownload(ep.guid) },
                        onExport = { onExportEpisode(ep) },
                        onTogglePlayed = { onToggleEpisodePlayed(ep) },
                        onArchive = {}
                    )
                }
            }
            }
        }
    }

    if (showSettingsDialog && podcast != null) {
        var customSpeed by remember { mutableFloatStateOf(podcast.preferredSpeed ?: 1.0f) }
        var useCustomSpeed by remember { mutableStateOf(podcast.preferredSpeed != null) }
        var introSkip by remember { mutableIntStateOf(podcast.introSkipSec) }
        var autoDl by remember { mutableStateOf(podcast.autoDownload) }
        var autoQueue by remember { mutableStateOf(podcast.autoAddToQueue) }

        InkDialog(
            title = "Ajustes del programa",
            onDismissRequest = { showSettingsDialog = false },
            dismissText = "Cancelar",
            confirmText = "Guardar",
            onConfirm = {
                onUpdateSettings(
                    if (useCustomSpeed) customSpeed else null,
                    introSkip,
                    autoDl,
                    autoQueue
                )
                showSettingsDialog = false
            }
        ) {
            InkSwitchRow(
                title = "Velocidad específica",
                subtitle = if (useCustomSpeed) String.format(Locale.US, "%.2fx para este podcast", customSpeed) else "Usar velocidad global",
                checked = useCustomSpeed,
                onCheckedChange = { useCustomSpeed = it }
            )
            if (useCustomSpeed) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { sp ->
                        InkFilterChip(
                            label = "${sp}x",
                            selected = customSpeed == sp,
                            onClick = { customSpeed = sp }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text("Saltar intro (segundos): ${introSkip}s", style = InkTheme.typography.body)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(0, 15, 30, 60, 90).forEach { s ->
                    InkFilterChip(
                        label = "${s}s",
                        selected = introSkip == s,
                        onClick = { introSkip = s }
                    )
                }
            }
            InkSwitchRow(
                title = "Descarga automática",
                subtitle = "Descargar nuevos episodios en Wi-Fi",
                checked = autoDl,
                onCheckedChange = { autoDl = it }
            )
            InkSwitchRow(
                title = "Añadir a cola automáticamente",
                checked = autoQueue,
                onCheckedChange = { autoQueue = it }
            )
        }
    }
}
