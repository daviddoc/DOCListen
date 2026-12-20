package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.BookmarkEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.RadioStationEntity
import com.example.data.model.LibriVoxBookPreview
import com.example.data.model.PodcastSearchResult
import com.example.data.model.RadioStationPreview
import com.example.designsystem.InkEmptyState
import com.example.designsystem.InkFilterChip
import com.example.designsystem.InkListRow
import com.example.designsystem.InkPageHeader
import com.example.designsystem.InkScreenScaffold
import com.example.designsystem.InkSearchBar
import com.example.designsystem.InkSectionHeader
import com.example.designsystem.InkTheme
import com.example.ui.components.formatDurationMs
import com.example.ui.viewmodel.UnifiedSearchState

private enum class SearchScope(val label: String) {
    ALL("Todo"),
    NOTES("Notas"),
    RADIO("Radio"),
    PODCASTS("Podcasts"),
    BOOKS("Audiolibros")
}

@Composable
fun SearchScreen(
    state: UnifiedSearchState,
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
    onPlayLocalRadio: (RadioStationEntity) -> Unit,
    onPlayRemoteRadio: (RadioStationPreview) -> Unit,
    onPlayLocalEpisode: (EpisodeEntity) -> Unit,
    onSubscribePodcast: (PodcastSearchResult) -> Unit,
    onOpenLocalBook: (String) -> Unit,
    onImportLibriVox: (LibriVoxBookPreview) -> Unit,
    onOpenNote: (BookmarkEntity) -> Unit = {}
) {
    val spacing = InkTheme.spacing
    var scope by remember { mutableStateOf(SearchScope.ALL) }

    InkScreenScaffold(
        topBar = {
            InkPageHeader(
                title = "Búsqueda unificada",
                onBackClick = onBack
            )
        }
    ) { contentModifier ->
        Column(modifier = contentModifier.fillMaxSize().testTag("unified_search_screen")) {
            InkSearchBar(
                query = state.query,
                onQueryChange = onSearch,
                placeholder = "Radio, podcasts RSS, LibriVox o biblioteca...",
                onSearch = { onSearch(state.query) },
                modifier = Modifier.padding(horizontal = spacing.screenHorizontal, vertical = 6.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = spacing.screenHorizontal, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SearchScope.entries) { s ->
                    InkFilterChip(
                        label = s.label,
                        selected = scope == s,
                        onClick = { scope = s }
                    )
                }
            }

            if (state.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = InkTheme.colors.ink, strokeWidth = 2.dp)
                }
            } else if (state.query.trim().length < 2) {
                InkEmptyState(
                    title = "Busca en los 3 formatos a la vez",
                    subtitle = "Consulta simultáneamente tu biblioteca local, Radio Browser, directorios RSS y LibriVox.",
                    icon = Icons.Rounded.Search
                )
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
                    if (scope == SearchScope.ALL || scope == SearchScope.NOTES) {
                        if (state.localNotes.isNotEmpty()) {
                            item { InkSectionHeader(title = "Notas de estudio (${state.localNotes.size})") }
                            items(state.localNotes, key = { "sn_loc_${it.id}" }) { bm ->
                                InkListRow(
                                    title = "${formatDurationMs(bm.positionMs)} — ${bm.label}",
                                    subtitle = "${bm.itemTitle}${if (bm.note.isNotBlank()) " • ${bm.note}" else ""}",
                                    leadingIcon = Icons.Rounded.EditNote,
                                    onClick = { onOpenNote(bm) },
                                    modifier = Modifier.testTag("search_note_row_${bm.id}")
                                )
                            }
                        }
                    }

                    if (scope == SearchScope.ALL || scope == SearchScope.RADIO) {
                        if (state.localRadios.isNotEmpty() || state.remoteRadios.isNotEmpty()) {
                            item { InkSectionHeader(title = "Radio") }
                            items(state.localRadios, key = { "sr_loc_${it.stationUuid}" }) { r ->
                                InkListRow(
                                    title = r.name,
                                    subtitle = "Guardada • ${r.country}",
                                    leadingIcon = Icons.Rounded.Radio,
                                    onClick = { onPlayLocalRadio(r) }
                                )
                            }
                            items(state.remoteRadios, key = { "sr_rem_${it.stationUuid}" }) { r ->
                                InkListRow(
                                    title = r.name,
                                    subtitle = "Radio Browser • ${r.country}",
                                    leadingIcon = Icons.Rounded.Radio,
                                    onClick = { onPlayRemoteRadio(r) }
                                )
                            }
                        }
                    }

                    if (scope == SearchScope.ALL || scope == SearchScope.PODCASTS) {
                        if (state.localEpisodes.isNotEmpty() || state.remotePodcasts.isNotEmpty()) {
                            item { InkSectionHeader(title = "Podcasts") }
                            items(state.localEpisodes, key = { "sp_loc_${it.guid}" }) { ep ->
                                InkListRow(
                                    title = ep.title,
                                    subtitle = "Episodio • ${ep.podcastTitle}",
                                    leadingIcon = Icons.Rounded.Podcasts,
                                    onClick = { onPlayLocalEpisode(ep) }
                                )
                            }
                            items(state.remotePodcasts, key = { "sp_rem_${it.feedUrl}" }) { p ->
                                InkListRow(
                                    title = p.title,
                                    subtitle = "Suscribirse • ${p.author}",
                                    leadingIcon = Icons.Rounded.Podcasts,
                                    onClick = { onSubscribePodcast(p) }
                                )
                            }
                        }
                    }

                    if (scope == SearchScope.ALL || scope == SearchScope.BOOKS) {
                        if (state.localBooks.isNotEmpty() || state.remoteBooks.isNotEmpty()) {
                            item { InkSectionHeader(title = "Audiolibros") }
                            items(state.localBooks, key = { "sb_loc_${it.id}" }) { b ->
                                InkListRow(
                                    title = b.title,
                                    subtitle = "En estantería • ${b.author}",
                                    leadingIcon = Icons.AutoMirrored.Rounded.MenuBook,
                                    onClick = { onOpenLocalBook(b.id) }
                                )
                            }
                            items(state.remoteBooks, key = { "sb_rem_${it.id}" }) { b ->
                                InkListRow(
                                    title = b.title,
                                    subtitle = "LibriVox • ${b.author}",
                                    leadingIcon = Icons.AutoMirrored.Rounded.MenuBook,
                                    onClick = { onImportLibriVox(b) }
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(12.dp)) }
                }
            }
        }
    }
}
